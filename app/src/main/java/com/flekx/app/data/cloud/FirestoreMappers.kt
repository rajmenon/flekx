package com.flekx.app.data.cloud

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

object FirestoreMappers {

    fun userProfileToMap(email: String, displayName: String, lastSyncedAt: Long): Map<String, Any?> = mapOf(
        "email" to email.take(200),
        "displayName" to displayName.take(120),
        "lastSyncedAt" to lastSyncedAt.coerceAtLeast(0L),
    )

    fun foodLogDocId(entry: FoodLogEntryEntity): String = "food-${entry.timestamp}"

    fun foodLogToMap(entry: FoodLogEntryEntity, updatedAt: Long): Map<String, Any?> = mapOf(
        "localId" to entry.id.coerceAtLeast(0L),
        "date" to entry.date,
        "timestamp" to entry.timestamp.coerceAtLeast(0L),
        "displayName" to entry.displayName.ifBlank { "Food" }.take(200),
        "servingDescription" to entry.servingDescription.take(160),
        "grams" to entry.grams.coerceIn(0.0, 20000.0),
        "kcal" to entry.kcal.coerceIn(0.0, 50000.0),
        "proteinG" to entry.proteinG.coerceIn(0.0, 5000.0),
        "carbsG" to entry.carbsG.coerceIn(0.0, 5000.0),
        "fatG" to entry.fatG.coerceIn(0.0, 5000.0),
        "fiberG" to entry.fiberG.coerceIn(0.0, 1000.0),
        "mealTag" to entry.mealTag.take(60),
        "isQuickAdd" to entry.isQuickAdd,
        "isPartialDayMarker" to entry.isPartialDayMarker,
        "updatedAt" to updatedAt.coerceAtLeast(0L),
    )

    fun mapToFoodLog(data: Map<String, Any?>): FoodLogEntryEntity? {
        val date = data["date"] as? String ?: return null
        val timestamp = (data["timestamp"] as? Number)?.toLong() ?: return null
        val displayName = data["displayName"] as? String ?: return null
        return FoodLogEntryEntity(
            id = 0L,
            date = date,
            timestamp = timestamp,
            displayName = displayName,
            servingDescription = (data["servingDescription"] as? String).orEmpty(),
            grams = (data["grams"] as? Number)?.toDouble() ?: 0.0,
            kcal = (data["kcal"] as? Number)?.toDouble() ?: 0.0,
            proteinG = (data["proteinG"] as? Number)?.toDouble() ?: 0.0,
            carbsG = (data["carbsG"] as? Number)?.toDouble() ?: 0.0,
            fatG = (data["fatG"] as? Number)?.toDouble() ?: 0.0,
            fiberG = (data["fiberG"] as? Number)?.toDouble() ?: 0.0,
            mealTag = (data["mealTag"] as? String) ?: "Meal",
            isQuickAdd = (data["isQuickAdd"] as? Boolean) ?: false,
            isPartialDayMarker = (data["isPartialDayMarker"] as? Boolean) ?: false,
        )
    }

    fun targetDocId(target: NutritionTargetEntity): String =
        "target-${target.effectiveFromDate}-${target.goalType.name}"

    fun targetToMap(target: NutritionTargetEntity, updatedAt: Long): Map<String, Any?> = mapOf(
        "localId" to target.id.coerceAtLeast(0L),
        "effectiveFromDate" to target.effectiveFromDate,
        "goalType" to target.goalType.name,
        "targetRatePctPerWeek" to target.targetRatePctPerWeek.coerceIn(-5.0, 5.0),
        "dayType" to target.dayType.name,
        "kcalTarget" to target.kcalTarget.coerceIn(500.0, 15000.0),
        "proteinG" to target.proteinG.coerceIn(0.0, 1000.0),
        "carbsG" to target.carbsG.coerceIn(0.0, 2000.0),
        "fatG" to target.fatG.coerceIn(0.0, 1000.0),
        "fiberG" to target.fiberG.coerceIn(0.0, 300.0),
        "source" to target.source.name,
        "updatedAt" to updatedAt.coerceAtLeast(0L),
    )

    fun mapToTarget(data: Map<String, Any?>): NutritionTargetEntity? {
        val date = data["effectiveFromDate"] as? String ?: return null
        val goalStr = data["goalType"] as? String ?: "MAINTAIN"
        val dayStr = data["dayType"] as? String ?: "DEFAULT"
        val sourceStr = data["source"] as? String ?: "ALGORITHM"
        return NutritionTargetEntity(
            id = 0L,
            effectiveFromDate = date,
            goalType = runCatching { GoalType.valueOf(goalStr) }.getOrDefault(GoalType.MAINTAIN),
            targetRatePctPerWeek = (data["targetRatePctPerWeek"] as? Number)?.toDouble() ?: 0.0,
            dayType = runCatching { DayType.valueOf(dayStr) }.getOrDefault(DayType.DEFAULT),
            kcalTarget = (data["kcalTarget"] as? Number)?.toDouble() ?: 2400.0,
            proteinG = (data["proteinG"] as? Number)?.toDouble() ?: 185.0,
            carbsG = (data["carbsG"] as? Number)?.toDouble() ?: 255.0,
            fatG = (data["fatG"] as? Number)?.toDouble() ?: 71.0,
            fiberG = (data["fiberG"] as? Number)?.toDouble() ?: 34.0,
            source = runCatching { TargetSource.valueOf(sourceStr) }.getOrDefault(TargetSource.ALGORITHM),
        )
    }

    fun dailyMetricsToMap(metrics: DailyMetricsEntity, updatedAt: Long): Map<String, Any?> = mapOf(
        "date" to metrics.date,
        "scaleWeightKg" to metrics.scaleWeightKg?.coerceIn(20.0, 400.0),
        "trendWeightKg" to metrics.trendWeightKg?.coerceIn(20.0, 400.0),
        "estimatedTdeeKcal" to metrics.estimatedTdeeKcal?.coerceIn(500.0, 15000.0),
        "steps" to metrics.steps?.coerceIn(0, 200000),
        "sleepMinutes" to metrics.sleepMinutes?.coerceIn(0, 1440),
        "restingHr" to metrics.restingHr?.coerceIn(20, 220),
        "hrvMs" to metrics.hrvMs?.coerceIn(0.0, 500.0),
        "energyScore" to metrics.energyScore?.coerceIn(1, 10),
        "sorenessScore" to metrics.sorenessScore?.coerceIn(1, 10),
        "hungerScore" to metrics.hungerScore?.coerceIn(1, 10),
        "updatedAt" to updatedAt.coerceAtLeast(0L),
    )

    fun mapToDailyMetrics(data: Map<String, Any?>): DailyMetricsEntity? {
        val date = data["date"] as? String ?: return null
        return DailyMetricsEntity(
            date = date,
            scaleWeightKg = (data["scaleWeightKg"] as? Number)?.toDouble(),
            trendWeightKg = (data["trendWeightKg"] as? Number)?.toDouble(),
            estimatedTdeeKcal = (data["estimatedTdeeKcal"] as? Number)?.toDouble(),
            steps = (data["steps"] as? Number)?.toInt(),
            sleepMinutes = (data["sleepMinutes"] as? Number)?.toInt(),
            restingHr = (data["restingHr"] as? Number)?.toInt(),
            hrvMs = (data["hrvMs"] as? Number)?.toDouble(),
            energyScore = (data["energyScore"] as? Number)?.toInt(),
            sorenessScore = (data["sorenessScore"] as? Number)?.toInt(),
            hungerScore = (data["hungerScore"] as? Number)?.toInt(),
        )
    }

    fun workoutSessionDocId(session: WorkoutSessionEntity): String = "session-${session.startedAt}"

    fun workoutSessionToMap(
        session: WorkoutSessionEntity,
        sets: List<LoggedSetEntity>,
        exerciseNamesById: Map<Long, String>,
        updatedAt: Long,
    ): Map<String, Any?> {
        val serializedSets = sets.take(200).map { s ->
            mapOf(
                "exerciseId" to s.exerciseId,
                "exerciseName" to (exerciseNamesById[s.exerciseId] ?: ""),
                "setIndex" to s.setIndex,
                "setType" to s.setType.name,
                "weightKg" to s.weightKg,
                "reps" to s.reps,
                "rir" to s.rir,
                "rpe" to s.rpe,
                "isCompleted" to s.isCompleted,
                "e1rmKg" to s.e1rmKg,
                "isPr" to s.isPr,
            )
        }
        return mapOf(
            "localId" to session.id.coerceAtLeast(0L),
            "templateId" to session.templateId?.coerceAtLeast(0L),
            "title" to session.title.ifBlank { "Workout" }.take(120),
            "startedAt" to session.startedAt.coerceAtLeast(0L),
            "endedAt" to session.endedAt?.coerceAtLeast(0L),
            "bodyweightKg" to session.bodyweightKg?.coerceIn(20.0, 400.0),
            "sessionRpe" to session.sessionRpe?.coerceIn(1.0, 10.0),
            "readinessScore" to session.readinessScore?.coerceIn(1, 10),
            "notes" to session.notes?.take(2000),
            "sets" to serializedSets,
            "updatedAt" to updatedAt.coerceAtLeast(0L),
        )
    }

    @Suppress("UNCHECKED_CAST")
    fun mapToWorkoutSessionAndSets(
        data: Map<String, Any?>,
        exerciseIdsByName: Map<String, Long>,
    ): Pair<WorkoutSessionEntity, List<LoggedSetEntity>>? {
        val title = data["title"] as? String ?: return null
        val startedAt = (data["startedAt"] as? Number)?.toLong() ?: return null
        val session = WorkoutSessionEntity(
            id = 0L,
            templateId = (data["templateId"] as? Number)?.toLong(),
            title = title,
            startedAt = startedAt,
            endedAt = (data["endedAt"] as? Number)?.toLong(),
            bodyweightKg = (data["bodyweightKg"] as? Number)?.toDouble(),
            sessionRpe = (data["sessionRpe"] as? Number)?.toDouble(),
            readinessScore = (data["readinessScore"] as? Number)?.toInt(),
            notes = data["notes"] as? String,
        )
        val rawSets = (data["sets"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()
        val parsedSets = rawSets.mapNotNull { m ->
            val exName = (m["exerciseName"] as? String).orEmpty()
            val exId = exerciseIdsByName[exName.lowercase()]
                ?: (m["exerciseId"] as? Number)?.toLong()
                ?: return@mapNotNull null
            val setTypeStr = (m["setType"] as? String) ?: "WORKING"
            LoggedSetEntity(
                id = 0L,
                sessionId = 0L,
                exerciseId = exId,
                setIndex = (m["setIndex"] as? Number)?.toInt() ?: 1,
                setType = runCatching { SetType.valueOf(setTypeStr) }.getOrDefault(SetType.WORKING),
                weightKg = (m["weightKg"] as? Number)?.toDouble() ?: 0.0,
                reps = (m["reps"] as? Number)?.toInt() ?: 0,
                rir = (m["rir"] as? Number)?.toDouble(),
                rpe = (m["rpe"] as? Number)?.toDouble(),
                isCompleted = (m["isCompleted"] as? Boolean) ?: true,
                e1rmKg = (m["e1rmKg"] as? Number)?.toDouble() ?: 0.0,
                isPr = (m["isPr"] as? Boolean) ?: false,
            )
        }
        return session to parsedSets
    }

    fun coachMemoryDocId(memory: CoachMemoryEntity): String =
        "mem-${memory.category.name}-${memory.content.hashCode().toUInt()}"

    fun coachMemoryToMap(memory: CoachMemoryEntity): Map<String, Any?> = mapOf(
        "localId" to memory.id.coerceAtLeast(0L),
        "category" to memory.category.name,
        "content" to memory.content.ifBlank { "Note" }.take(1000),
        "updatedAt" to memory.updatedAt.coerceAtLeast(0L),
        "isActive" to memory.isActive,
    )

    fun mapToCoachMemory(data: Map<String, Any?>): CoachMemoryEntity? {
        val catStr = data["category"] as? String ?: return null
        val content = data["content"] as? String ?: return null
        return CoachMemoryEntity(
            id = 0L,
            category = runCatching { CoachMemoryCategory.valueOf(catStr) }
                .getOrDefault(CoachMemoryCategory.PREFERENCE),
            content = content,
            updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            isActive = (data["isActive"] as? Boolean) ?: true,
        )
    }
}
