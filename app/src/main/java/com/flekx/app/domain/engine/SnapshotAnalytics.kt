package com.flekx.app.domain.engine

import com.flekx.app.data.local.entity.DailyMetricsEntity
import com.flekx.app.data.local.entity.FoodLogEntryEntity
import com.flekx.app.data.local.entity.WorkoutSessionEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DaySnapshot(
    val date: LocalDate,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val foodEntriesCount: Int,
    val workoutsCount: Int,
    val workoutTitles: List<String>,
    val scaleWeightKg: Double?,
    val trendWeightKg: Double?,
    val foodLogged: Boolean,
    val nutritionMet: Boolean,
    val workoutMet: Boolean,
    val weighInLogged: Boolean,
    val isTrainingDayScheduled: Boolean,
    val allMet: Boolean,
)

data class PeriodSummary(
    val totalDays: Int,
    val allMetDays: Int,
    val nutritionMetDays: Int,
    val foodLoggedDays: Int,
    val workoutsCompleted: Int,
    val weighInDays: Int,
    val avgKcal: Double?,
    val avgProteinG: Double?,
    val trendWeightDeltaKg: Double?,
)

object SnapshotAnalytics {
    val SCHEDULED_TRAINING_DAYS: Set<DayOfWeek> = setOf(
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY,
    )

    fun buildDaySnapshots(
        startDate: LocalDate,
        endDate: LocalDate,
        foodLogs: List<FoodLogEntryEntity>,
        metrics: List<DailyMetricsEntity>,
        sessions: List<WorkoutSessionEntity>,
        targetKcal: Double,
        targetProteinG: Double,
        scheduledDays: Set<DayOfWeek> = SCHEDULED_TRAINING_DAYS,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<DaySnapshot> {
        if (endDate.isBefore(startDate)) return emptyList()

        val logsByDate = foodLogs.groupBy { it.date }
        val metricsByDate = metrics.associateBy { it.date }
        val sessionsByDate = sessions.groupBy { session ->
            Instant.ofEpochMilli(session.startedAt).atZone(zoneId).toLocalDate().toString()
        }

        val safeTargetKcal = targetKcal.coerceAtLeast(1.0)
        val safeTargetProtein = targetProteinG.coerceAtLeast(1.0)

        val result = mutableListOf<DaySnapshot>()
        var cursor = startDate
        while (!cursor.isAfter(endDate)) {
            val dateKey = cursor.toString()
            val dayLogs = logsByDate[dateKey].orEmpty()
            val dayMetrics = metricsByDate[dateKey]
            val daySessions = sessionsByDate[dateKey].orEmpty()

            val kcal = dayLogs.sumOf { it.kcal }
            val protein = dayLogs.sumOf { it.proteinG }
            val carbs = dayLogs.sumOf { it.carbsG }
            val fat = dayLogs.sumOf { it.fatG }

            val foodLogged = dayLogs.isNotEmpty() && !dayLogs.all { it.isPartialDayMarker }
            val nutritionMet = foodLogged &&
                kcal in (safeTargetKcal * 0.85)..(safeTargetKcal * 1.10) &&
                protein >= (safeTargetProtein * 0.85)

            val isScheduled = cursor.dayOfWeek in scheduledDays
            val workoutsCount = daySessions.size
            val workoutMet = if (isScheduled) workoutsCount > 0 else true
            val weighInLogged = dayMetrics?.scaleWeightKg != null

            result.add(
                DaySnapshot(
                    date = cursor,
                    kcal = kcal,
                    proteinG = protein,
                    carbsG = carbs,
                    fatG = fat,
                    foodEntriesCount = dayLogs.size,
                    workoutsCount = workoutsCount,
                    workoutTitles = daySessions.map { it.title },
                    scaleWeightKg = dayMetrics?.scaleWeightKg,
                    trendWeightKg = dayMetrics?.trendWeightKg,
                    foodLogged = foodLogged,
                    nutritionMet = nutritionMet,
                    workoutMet = workoutMet,
                    weighInLogged = weighInLogged,
                    isTrainingDayScheduled = isScheduled,
                    allMet = nutritionMet && workoutMet && weighInLogged,
                ),
            )
            cursor = cursor.plusDays(1)
        }
        return result
    }

    fun summarizePeriod(days: List<DaySnapshot>): PeriodSummary {
        val loggedDays = days.filter { it.foodLogged }
        val trendValues = days.mapNotNull { it.trendWeightKg }
        val trendDelta = if (trendValues.size >= 2) {
            trendValues.last() - trendValues.first()
        } else {
            null
        }

        return PeriodSummary(
            totalDays = days.size,
            allMetDays = days.count { it.allMet },
            nutritionMetDays = days.count { it.nutritionMet },
            foodLoggedDays = loggedDays.size,
            workoutsCompleted = days.sumOf { it.workoutsCount },
            weighInDays = days.count { it.weighInLogged },
            avgKcal = if (loggedDays.isNotEmpty()) loggedDays.map { it.kcal }.average() else null,
            avgProteinG = if (loggedDays.isNotEmpty()) loggedDays.map { it.proteinG }.average() else null,
            trendWeightDeltaKg = trendDelta,
        )
    }
}
