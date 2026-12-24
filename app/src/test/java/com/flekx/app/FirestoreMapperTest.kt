package com.flekx.app

import com.flekx.app.data.cloud.FirestoreMappers
import com.flekx.app.data.local.entity.CoachMemoryEntity
import com.flekx.app.data.local.entity.DailyMetricsEntity
import com.flekx.app.data.local.entity.FoodLogEntryEntity
import com.flekx.app.data.local.entity.LoggedSetEntity
import com.flekx.app.data.local.entity.NutritionTargetEntity
import com.flekx.app.data.local.entity.WorkoutSessionEntity
import com.flekx.app.data.local.model.CoachMemoryCategory
import com.flekx.app.data.local.model.DayType
import com.flekx.app.data.local.model.GoalType
import com.flekx.app.data.local.model.SetType
import com.flekx.app.data.local.model.TargetSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class FirestoreMapperTest {

    @Test
    fun `foodLog round-trip preserves fields and exact allowed keys`() {
        val entry = FoodLogEntryEntity(
            id = 7L,
            date = "2026-12-14",
            timestamp = 1797250000000L,
            displayName = "Chicken Breast",
            servingDescription = "8 oz cooked",
            grams = 226.8,
            kcal = 374.0,
            proteinG = 70.3,
            carbsG = 0.0,
            fatG = 8.2,
            fiberG = 0.0,
            mealTag = "Lunch",
            isQuickAdd = false,
            isPartialDayMarker = false,
        )

        val map = FirestoreMappers.foodLogToMap(entry, updatedAt = 1797250001000L)
        assertEquals(
            setOf(
                "localId", "date", "timestamp", "displayName", "servingDescription",
                "grams", "kcal", "proteinG", "carbsG", "fatG", "fiberG",
                "mealTag", "isQuickAdd", "isPartialDayMarker", "updatedAt",
            ),
            map.keys,
        )

        val restored = FirestoreMappers.mapToFoodLog(map)
        assertNotNull(restored)
        assertEquals(entry.date, restored!!.date)
        assertEquals(entry.timestamp, restored.timestamp)
        assertEquals(entry.displayName, restored.displayName)
        assertEquals(entry.kcal, restored.kcal, 0.01)
        assertEquals(entry.proteinG, restored.proteinG, 0.01)
    }

    @Test
    fun `nutritionTarget and dailyMetrics round-trip preserves exact keys`() {
        val target = NutritionTargetEntity(
            id = 2L,
            effectiveFromDate = "2026-12-14",
            goalType = GoalType.CUT,
            targetRatePctPerWeek = -0.75,
            dayType = DayType.TRAINING,
            kcalTarget = 2200.0,
            proteinG = 190.0,
            carbsG = 210.0,
            fatG = 66.0,
            fiberG = 32.0,
            source = TargetSource.COACH_APPROVED,
        )
        val tMap = FirestoreMappers.targetToMap(target, updatedAt = 1797250001000L)
        assertEquals(12, tMap.size)
        val tRestored = FirestoreMappers.mapToTarget(tMap)
        assertNotNull(tRestored)
        assertEquals(GoalType.CUT, tRestored!!.goalType)
        assertEquals(TargetSource.COACH_APPROVED, tRestored.source)
        assertEquals(2200.0, tRestored.kcalTarget, 0.01)

        val metrics = DailyMetricsEntity(
            date = "2026-12-14",
            scaleWeightKg = 83.9,
            trendWeightKg = 84.1,
            estimatedTdeeKcal = 2550.0,
            steps = 9200,
        )
        val mMap = FirestoreMappers.dailyMetricsToMap(metrics, updatedAt = 1797250001000L)
        assertEquals(12, mMap.size)
        val mRestored = FirestoreMappers.mapToDailyMetrics(mMap)
        assertNotNull(mRestored)
        assertEquals("2026-12-14", mRestored!!.date)
        assertEquals(83.9, mRestored.scaleWeightKg ?: 0.0, 0.01)
        assertEquals(9200, mRestored.steps)
    }

    @Test
    fun `workoutSession with sets and coachMemory round-trip cleanly`() {
        val session = WorkoutSessionEntity(
            id = 3L,
            templateId = 1L,
            title = "Pull",
            startedAt = 1797251000000L,
            endedAt = 1797254600000L,
            notes = "Strong T-Bar row day",
        )
        val sets = listOf(
            LoggedSetEntity(
                id = 10L,
                sessionId = 3L,
                exerciseId = 1L,
                setIndex = 1,
                setType = SetType.WORKING,
                weightKg = 36.287,
                reps = 12,
                rir = 1.5,
                isCompleted = true,
                e1rmKg = 50.8,
                isPr = true,
            ),
        )

        val wMap = FirestoreMappers.workoutSessionToMap(
            session = session,
            sets = sets,
            exerciseNamesById = mapOf(1L to "Lying T-Bar Row"),
            updatedAt = 1797254700000L,
        )
        assertEquals(11, wMap.size)

        val restoredPair = FirestoreMappers.mapToWorkoutSessionAndSets(
            data = wMap,
            exerciseIdsByName = mapOf("lying t-bar row" to 99L),
        )
        assertNotNull(restoredPair)
        assertEquals("Pull", restoredPair!!.first.title)
        assertEquals(1, restoredPair.second.size)
        assertEquals(99L, restoredPair.second[0].exerciseId)
        assertEquals(12, restoredPair.second[0].reps)

        val memory = CoachMemoryEntity(
            id = 5L,
            category = CoachMemoryCategory.EQUIPMENT,
            content = "Machine Incline Chest Press at Main Gym",
            updatedAt = 1797254700000L,
            isActive = true,
        )
        val cMap = FirestoreMappers.coachMemoryToMap(memory)
        assertEquals(5, cMap.size)
        val cRestored = FirestoreMappers.mapToCoachMemory(cMap)
        assertNotNull(cRestored)
        assertEquals(CoachMemoryCategory.EQUIPMENT, cRestored!!.category)
        assertEquals(memory.content, cRestored.content)
    }
}
