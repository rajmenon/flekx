package com.flekx.app

import com.flekx.app.data.health.RawStepEntry
import com.flekx.app.data.health.StepSourceResolver
import com.flekx.app.data.local.entity.DailyMetricsEntity
import com.flekx.app.data.local.entity.FoodLogEntryEntity
import com.flekx.app.data.local.entity.HabitLogEntity
import com.flekx.app.data.local.entity.LoggedSetEntity
import com.flekx.app.data.local.entity.WorkoutSessionEntity
import com.flekx.app.domain.engine.HomeDashboardAnalytics
import com.flekx.app.domain.engine.isPushUpSession
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDashboardAnalyticsTest {

    @Test
    fun `buildMonthlyConsistency detects 4-dot consistent months and partial months`() {
        val metrics = listOf(
            // January: all 4 weekly buckets logged -> consistent
            DailyMetricsEntity(date = "2026-01-03", scaleWeightKg = 88.0),
            DailyMetricsEntity(date = "2026-01-10", scaleWeightKg = 87.6),
            DailyMetricsEntity(date = "2026-01-18", scaleWeightKg = 87.2),
            DailyMetricsEntity(date = "2026-01-25", scaleWeightKg = 86.8),
            // February: missing week 3 -> 3/4 not consistent
            DailyMetricsEntity(date = "2026-02-02", scaleWeightKg = 86.4),
            DailyMetricsEntity(date = "2026-02-09", scaleWeightKg = 86.2),
            DailyMetricsEntity(date = "2026-02-23", scaleWeightKg = 85.8),
        )

        val result = HomeDashboardAnalytics.buildMonthlyConsistency(year = 2026, metrics = metrics)
        assertEquals(12, result.size)

        val jan = result[0]
        assertEquals("Jan", jan.shortName)
        assertTrue(jan.isConsistent)
        assertEquals(4, jan.weeksLoggedCount)
        assertEquals(listOf(true, true, true, true), jan.weekLoggedFlags)
        assertNotNull(jan.monthlyAvgWeightKg)
        assertEquals(87.4, jan.monthlyAvgWeightKg!!, 0.01)

        val feb = result[1]
        assertEquals("Feb", feb.shortName)
        assertFalse(feb.isConsistent)
        assertEquals(3, feb.weeksLoggedCount)
        assertEquals(listOf(true, true, false, true), feb.weekLoggedFlags)

        val mar = result[2]
        assertEquals(0, mar.weeksLoggedCount)
        assertFalse(mar.isConsistent)
    }

    @Test
    fun `buildWeeklyHabits combines auto-derived metrics with manual overrides`() {
        val monday = LocalDate.of(2026, 12, 7)
        val zone = ZoneId.of("UTC")
        val tuesdayMillis = monday.plusDays(1).atStartOfDay(zone).plusHours(12).toInstant().toEpochMilli()

        val foodLogs = listOf(
            FoodLogEntryEntity(
                date = monday.toString(),
                timestamp = 1000L,
                displayName = "Steak & Rice",
                servingDescription = "1 meal",
                grams = 500.0,
                kcal = 2250.0,
                proteinG = 190.0,
                carbsG = 220.0,
                fatG = 65.0,
            ),
        )
        val metrics = listOf(
            DailyMetricsEntity(date = monday.toString(), scaleWeightKg = 84.5, steps = 10_400),
        )
        val sessions = listOf(
            WorkoutSessionEntity(
                title = "Push (Trainer)",
                startedAt = tuesdayMillis,
                endedAt = tuesdayMillis + 3_600_000L,
            ),
        )
        val overrides = listOf(
            HabitLogEntity(date = monday.toString(), habitId = "water", completed = true),
            // Override auto-detected steps back to false for Monday
            HabitLogEntity(date = monday.toString(), habitId = "steps", completed = false),
        )

        val weekDays = HomeDashboardAnalytics.buildWeekDaySummaries(
            weekStartMonday = monday,
            foodLogs = foodLogs,
            metrics = metrics,
            sessions = sessions,
            targetKcal = 2300.0,
            targetProteinG = 185.0,
            scheduledSplitByDay = mapOf(DayOfWeek.MONDAY to "Pull", DayOfWeek.TUESDAY to "Push"),
            zoneId = zone,
        )

        val habits = HomeDashboardAnalytics.buildWeeklyHabits(
            weekDays = weekDays,
            selectedDayIndex = 0,
            habitOverrides = overrides,
            proteinTargetG = 185.0,
            stepGoal = 10_000,
            metricsByDate = metrics.associateBy { it.date },
        )

        val byId = habits.associateBy { it.id }
        assertTrue(byId.getValue("protein").isDoneOnSelectedDay)
        assertTrue(byId.getValue("weighin").isDoneOnSelectedDay)
        assertTrue(byId.getValue("water").isDoneOnSelectedDay)
        assertFalse(byId.getValue("steps").isDoneOnSelectedDay) // manual override won
        assertTrue(byId.getValue("lift").weekFlags[1]) // Tuesday workout detected
    }

    @Test
    fun `computeInsights calculates all-met count and safe sparse defaults`() {
        val monday = LocalDate.of(2026, 12, 7)
        val foodLogs = listOf(
            FoodLogEntryEntity(
                date = monday.toString(),
                timestamp = 1000L,
                displayName = "Chicken Bowl",
                servingDescription = "1 bowl",
                grams = 450.0,
                kcal = 2200.0,
                proteinG = 185.0,
                carbsG = 210.0,
                fatG = 60.0,
            ),
        )
        val weekDays = HomeDashboardAnalytics.buildWeekDaySummaries(
            weekStartMonday = monday,
            foodLogs = foodLogs,
            metrics = emptyList(),
            sessions = emptyList(),
            targetKcal = 2300.0,
            targetProteinG = 185.0,
            scheduledSplitByDay = emptyMap(),
        )

        val insights = HomeDashboardAnalytics.computeInsights(
            weekDays = weekDays,
            recentMetrics = emptyList(),
            recentFoodLogs = foodLogs,
            targetKcal = 2300.0,
            targetProteinG = 185.0,
        )

        assertEquals(1, insights.allMetCount)
        assertEquals(100, insights.proteinFloorPct)
        assertTrue(insights.tdeeKcal > 1500)
    }

    @Test
    fun `StepSourceResolver picks Google Health 11100 over merged 111 in AUTO mode without double counting`() {
        val d1 = "2026-12-13"
        val d2 = "2026-12-14"
        val merged = mapOf(d1 to 9200, d2 to 111)
        val perSource = mapOf(
            "com.google.android.apps.wellbeing" to mapOf(d1 to 300, d2 to 111),
            "com.fitbit.FitbitMobile" to mapOf(d1 to 9200, d2 to 11100),
        )

        val autoResolved = StepSourceResolver.resolveDailySteps(
            dates = listOf(d1, d2),
            mergedByDate = merged,
            perSourceByDate = perSource,
            preferredSource = StepSourceResolver.SOURCE_AUTO,
        )
        assertEquals(9200, autoResolved[d1])
        assertEquals(11100, autoResolved[d2])

        val mergedOnly = StepSourceResolver.resolveDailySteps(
            dates = listOf(d1, d2),
            mergedByDate = merged,
            perSourceByDate = perSource,
            preferredSource = StepSourceResolver.SOURCE_MERGED,
        )
        assertEquals(111, mergedOnly[d2])

        val pixelOnly = StepSourceResolver.resolveDailySteps(
            dates = listOf(d1, d2),
            mergedByDate = merged,
            perSourceByDate = perSource,
            preferredSource = "com.google.android.apps.wellbeing",
        )
        assertEquals(300, pixelOnly[d1])
        assertEquals(111, pixelOnly[d2])

        assertEquals("Google Health / Fitbit", StepSourceResolver.friendlySourceName("com.fitbit.FitbitMobile"))
        assertEquals("Google Health", StepSourceResolver.friendlySourceName("com.google.android.apps.healthdata"))
        assertEquals("Pixel / Android", StepSourceResolver.friendlySourceName("com.google.android.apps.wellbeing"))
    }

    @Test
    fun `StepSourceResolver AUTO prefers exact Fitbit count over inflated merged count`() {
        val d = "2026-12-24"
        val merged = mapOf(d to 4510) // Fitbit + extra phone pedometer steps
        val perSource = mapOf(
            "com.fitbit.FitbitMobile" to mapOf(d to 4200),
            "com.google.android.apps.wellbeing" to mapOf(d to 980),
        )
        val resolved = StepSourceResolver.resolveDailySteps(
            dates = listOf(d),
            mergedByDate = merged,
            perSourceByDate = perSource,
            preferredSource = StepSourceResolver.SOURCE_AUTO,
        )
        assertEquals(4200, resolved[d])
    }

    @Test
    fun `computeWatchOnlyStepsByDate isolates Pixel Watch 3 and ignores phone steps`() {
        val d = "2026-12-24"
        val entries = listOf(
            // Watch record 1 (09:00-09:10): 600 steps
            RawStepEntry(d, 1000L, 2000L, 600L, "com.fitbit.FitbitMobile", isWatchDevice = true, isPhoneDevice = false, deviceModel = "Pixel Watch 3"),
            // Duplicate / strictly contained watch interval (should be deduplicated)
            RawStepEntry(d, 1100L, 1900L, 200L, "com.fitbit.FitbitMobile", isWatchDevice = true, isPhoneDevice = false, deviceModel = "Pixel Watch 3"),
            // Watch record 2 (10:00-10:15): 900 steps
            RawStepEntry(d, 3000L, 4000L, 900L, "com.fitbit.FitbitMobile", isWatchDevice = true, isPhoneDevice = false, deviceModel = "Pixel Watch 3"),
            // Phone record (should be COMPLETELY ignored, never merged)
            RawStepEntry(d, 1000L, 5000L, 1200L, "com.google.android.apps.wellbeing", isWatchDevice = false, isPhoneDevice = true, deviceModel = "Pixel 11 Pro Max"),
        )

        val extraction = StepSourceResolver.computeWatchOnlyStepsByDate(entries, listOf(d))
        assertEquals("Pixel Watch 3", extraction.detectedWatchModel)
        assertEquals(1500, extraction.stepsByDate[d])

        // Ensure resolveDailySteps uses exact watchOnlyByDate even if merged stream is higher
        val resolved = StepSourceResolver.resolveDailySteps(
            dates = listOf(d),
            mergedByDate = mapOf(d to 2700),
            perSourceByDate = mapOf("com.fitbit.FitbitMobile" to mapOf(d to 1900)),
            preferredSource = StepSourceResolver.SOURCE_AUTO,
            watchOnlyByDate = extraction.stepsByDate,
        )
        assertEquals(1500, resolved[d])
    }

    @Test
    fun `push-up sessions aggregate separately from gym workouts and auto-check 100 push-ups habit`() {
        val monday = LocalDate.of(2026, 12, 7)
        val zone = ZoneId.of("UTC")
        val monNoon = monday.atStartOfDay(zone).plusHours(12).toInstant().toEpochMilli()

        val pushUpSession = WorkoutSessionEntity(
            id = 42L,
            templateId = null,
            title = "Push-Ups · 100/100 (3 Sets)",
            startedAt = monNoon,
            endedAt = monNoon + 600_000L,
            notes = "AI Counter · S1:35 · S2:35 · S3:30 · 100/100 reps · Photo: content://media/1",
        )
        val setsBySessionId = mapOf(
            42L to listOf(
                LoggedSetEntity(sessionId = 42L, exerciseId = 99L, setIndex = 1, reps = 35, weightKg = 0.0, isCompleted = true),
                LoggedSetEntity(sessionId = 42L, exerciseId = 99L, setIndex = 2, reps = 35, weightKg = 0.0, isCompleted = true),
                LoggedSetEntity(sessionId = 42L, exerciseId = 99L, setIndex = 3, reps = 30, weightKg = 0.0, isCompleted = true),
            ),
        )

        assertTrue(pushUpSession.isPushUpSession())

        val weekDays = HomeDashboardAnalytics.buildWeekDaySummaries(
            weekStartMonday = monday,
            foodLogs = emptyList(),
            metrics = emptyList(),
            sessions = listOf(pushUpSession),
            targetKcal = 2400.0,
            targetProteinG = 185.0,
            scheduledSplitByDay = mapOf(DayOfWeek.MONDAY to "Pull"),
            zoneId = zone,
            setsBySessionId = setsBySessionId,
        )

        val mon = weekDays[0]
        assertEquals(100, mon.pushUpReps)
        assertEquals(listOf(35, 35, 30), mon.pushUpSets)
        assertEquals(1, mon.pushUpEntries.size)
        assertTrue(mon.pushUpEntries[0].isAiCounted)
        assertTrue(mon.pushUpEntries[0].hasPhoto)
        // Push-up logs must NOT mark the gym lifting session done or overwrite the split label
        assertFalse(mon.workoutDone)
        assertEquals("4-Day Split · Pull", mon.splitLabel)

        val habits = HomeDashboardAnalytics.buildWeeklyHabits(
            weekDays = weekDays,
            selectedDayIndex = 0,
            habitOverrides = emptyList(),
            proteinTargetG = 185.0,
            stepGoal = 10_000,
            metricsByDate = emptyMap(),
        )
        val byId = habits.associateBy { it.id }
        assertTrue(byId.getValue("pushups").isDoneOnSelectedDay)
        assertFalse(byId.getValue("lift").isDoneOnSelectedDay)
    }
}
