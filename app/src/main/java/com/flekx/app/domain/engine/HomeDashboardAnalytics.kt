package com.flekx.app.domain.engine

import com.flekx.app.data.local.entity.DailyMetricsEntity
import com.flekx.app.data.local.entity.FoodLogEntryEntity
import com.flekx.app.data.local.entity.HabitLogEntity
import com.flekx.app.data.local.entity.LoggedSetEntity
import com.flekx.app.data.local.entity.WorkoutSessionEntity
import com.flekx.app.domain.model.UnitConverter
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

enum class MacroDisplayMode(val label: String) {
    EATEN("Eaten"),
    LEFT("Left"),
}

enum class WeeklyChartMetric(val label: String) {
    ALL("All macros"),
    KCAL("Calories"),
    PROTEIN("Protein"),
    CARBS("Carbs"),
    FAT("Fat"),
}

fun WorkoutSessionEntity.isPushUpSession(): Boolean =
    templateId == null && title.startsWith("Push-Ups", ignoreCase = true)

data class PushUpLogEntrySummary(
    val sessionId: Long,
    val timestampMs: Long,
    val totalReps: Int,
    val setReps: List<Int>,
    val isAiCounted: Boolean,
    val hasPhoto: Boolean,
)

data class WeekDaySummary(
    val date: LocalDate,
    val dayShort: String,
    val dayInitial: String,
    val dayOfMonth: Int,
    val formattedHeaderDate: String,
    val splitLabel: String,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val steps: Int,
    val scaleWeightKg: Double?,
    val trendWeightKg: Double?,
    val foodLogged: Boolean,
    val workoutDone: Boolean,
    val targetsMet: Boolean,
    val pushUpReps: Int = 0,
    val pushUpSets: List<Int> = emptyList(),
    val pushUpEntries: List<PushUpLogEntrySummary> = emptyList(),
)

data class MonthConsistencySummary(
    val monthIndex0Based: Int,
    val shortName: String,
    val fullName: String,
    val year: Int,
    val weekLoggedFlags: List<Boolean>, // size 4: Wk1 (1..7), Wk2 (8..14), Wk3 (15..21), Wk4 (22..end)
    val weekWeightsKg: List<Double?>,
    val monthlyAvgWeightKg: Double?,
) {
    val weeksLoggedCount: Int get() = weekLoggedFlags.count { it }
    val isConsistent: Boolean get() = weeksLoggedCount == 4
}

data class WeightPoint(
    val date: LocalDate,
    val label: String,
    val scaleKg: Double?,
    val trendKg: Double,
)

data class HabitRowState(
    val id: String,
    val name: String,
    val targetLabel: String,
    val weekFlags: List<Boolean>, // size 7 (Mon..Sun)
    val isDoneOnSelectedDay: Boolean,
) {
    val weekCount: Int get() = weekFlags.count { it }
}

data class DashboardInsights(
    val tdeeKcal: Int,
    val tdeeDeltaKcal: Int,
    val tdeeSparkline: List<Double>,
    val energyBalanceKcalPerDay: Int,
    val projectedLbPerWeek: Double,
    val allMetCount: Int,
    val allMetFlags: List<Boolean>,
    val trendRateLbPerWeek: Double,
    val proteinFloorPct: Int,
    val confidenceLabel: String,
)

object HomeDashboardAnalytics {

    fun buildWeekDaySummaries(
        weekStartMonday: LocalDate,
        foodLogs: List<FoodLogEntryEntity>,
        metrics: List<DailyMetricsEntity>,
        sessions: List<WorkoutSessionEntity>,
        targetKcal: Double,
        targetProteinG: Double,
        scheduledSplitByDay: Map<DayOfWeek, String>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        setsBySessionId: Map<Long, List<LoggedSetEntity>> = emptyMap(),
    ): List<WeekDaySummary> {
        val logsByDate = foodLogs.groupBy { it.date }
        val metricsByDate = metrics.associateBy { it.date }
        val sessionsByDate = sessions.groupBy { session ->
            Instant.ofEpochMilli(session.startedAt).atZone(zoneId).toLocalDate().toString()
        }

        val safeTargetKcal = targetKcal.coerceAtLeast(1.0)
        val safeTargetProtein = targetProteinG.coerceAtLeast(1.0)
        val headerFmt = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)

        return (0 until 7).map { offset ->
            val date = weekStartMonday.plusDays(offset.toLong())
            val dateKey = date.toString()
            val dayLogs = logsByDate[dateKey].orEmpty()
            val dayMetric = metricsByDate[dateKey]
            val daySessions = sessionsByDate[dateKey].orEmpty()
            val (pushUpSessions, gymSessions) = daySessions.partition { it.isPushUpSession() }

            val pushUpEntries = pushUpSessions.map { session ->
                val rawReps = setsBySessionId[session.id]
                    ?.sortedBy { it.setIndex }
                    ?.map { it.reps }
                    ?.filter { it > 0 }
                    .orEmpty()
                val setReps = if (rawReps.isNotEmpty()) {
                    rawReps
                } else {
                    val fallback = Regex("""(\d+)\s*/""").find(session.title)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    if (fallback != null && fallback > 0) listOf(fallback) else emptyList()
                }
                PushUpLogEntrySummary(
                    sessionId = session.id,
                    timestampMs = session.startedAt,
                    totalReps = setReps.sum(),
                    setReps = setReps,
                    isAiCounted = session.notes?.contains("AI Counter", ignoreCase = true) == true,
                    hasPhoto = session.notes?.contains("Photo:", ignoreCase = true) == true,
                )
            }.sortedByDescending { it.timestampMs }

            val kcal = dayLogs.sumOf { it.kcal }
            val protein = dayLogs.sumOf { it.proteinG }
            val carbs = dayLogs.sumOf { it.carbsG }
            val fat = dayLogs.sumOf { it.fatG }
            val foodLogged = dayLogs.isNotEmpty() && !dayLogs.all { it.isPartialDayMarker }
            val workoutDone = gymSessions.isNotEmpty()
            val targetsMet = foodLogged &&
                kcal in (safeTargetKcal * 0.85)..(safeTargetKcal * 1.12) &&
                protein >= (safeTargetProtein * 0.85)

            val splitLabel = when {
                gymSessions.isNotEmpty() -> "Logged · ${gymSessions.first().title}"
                scheduledSplitByDay[date.dayOfWeek] != null ->
                    "4-Day Split · ${scheduledSplitByDay[date.dayOfWeek]}"
                date.dayOfWeek == DayOfWeek.SUNDAY -> "Rest & Weekly Weigh-In"
                else -> "Rest & Recovery"
            }

            val short = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US)
            WeekDaySummary(
                date = date,
                dayShort = short,
                dayInitial = short.take(1),
                dayOfMonth = date.dayOfMonth,
                formattedHeaderDate = date.format(headerFmt),
                splitLabel = splitLabel,
                kcal = kcal,
                proteinG = protein,
                carbsG = carbs,
                fatG = fat,
                steps = dayMetric?.steps ?: 0,
                scaleWeightKg = dayMetric?.scaleWeightKg,
                trendWeightKg = dayMetric?.trendWeightKg,
                foodLogged = foodLogged,
                workoutDone = workoutDone,
                targetsMet = targetsMet,
                pushUpReps = pushUpEntries.sumOf { it.totalReps },
                pushUpSets = pushUpEntries.flatMap { it.setReps },
                pushUpEntries = pushUpEntries,
            )
        }
    }

    /**
     * Builds the 12-month grid for [year], splitting each month into 4 weekly buckets:
     * Wk 1 (days 1..7), Wk 2 (days 8..14), Wk 3 (days 15..21), Wk 4 (days 22..monthLength).
     * 4 dots logged = consistent monthly.
     */
    fun buildMonthlyConsistency(
        year: Int,
        metrics: List<DailyMetricsEntity>,
    ): List<MonthConsistencySummary> {
        val weighedMetrics = metrics.mapNotNull { row ->
            val kg = row.scaleWeightKg ?: return@mapNotNull null
            val date = runCatching { LocalDate.parse(row.date) }.getOrNull() ?: return@mapNotNull null
            if (date.year != year) return@mapNotNull null
            date to kg
        }

        val byMonth = weighedMetrics.groupBy { it.first.monthValue }

        return (1..12).map { monthNum ->
            val monthEnum = Month.of(monthNum)
            val entries = byMonth[monthNum].orEmpty().sortedBy { it.first }
            val monthLength = YearMonth.of(year, monthNum).lengthOfMonth()

            val ranges = listOf(
                1..7,
                8..14,
                15..21,
                22..monthLength,
            )

            val weekFlags = mutableListOf<Boolean>()
            val weekWeights = mutableListOf<Double?>()

            ranges.forEach { range ->
                val inBucket = entries.filter { it.first.dayOfMonth in range }
                weekFlags.add(inBucket.isNotEmpty())
                weekWeights.add(inBucket.lastOrNull()?.second)
            }

            val monthlyAvg = if (entries.isNotEmpty()) {
                entries.map { it.second }.average()
            } else {
                null
            }

            MonthConsistencySummary(
                monthIndex0Based = monthNum - 1,
                shortName = monthEnum.getDisplayName(TextStyle.SHORT, Locale.US),
                fullName = monthEnum.getDisplayName(TextStyle.FULL, Locale.US),
                year = year,
                weekLoggedFlags = weekFlags,
                weekWeightsKg = weekWeights,
                monthlyAvgWeightKg = monthlyAvg,
            )
        }
    }

    fun buildWeightChartPoints(
        metrics: List<DailyMetricsEntity>,
        maxPoints: Int = 14,
    ): List<WeightPoint> {
        val weighted = metrics
            .filter { it.scaleWeightKg != null || it.trendWeightKg != null }
            .sortedBy { it.date }
            .takeLast(maxPoints)

        if (weighted.isEmpty()) return emptyList()

        val fmt = DateTimeFormatter.ofPattern("MMM d", Locale.US)
        var lastTrend = weighted.first().trendWeightKg ?: weighted.first().scaleWeightKg ?: 0.0
        return weighted.mapNotNull { row ->
            val date = runCatching { LocalDate.parse(row.date) }.getOrNull() ?: return@mapNotNull null
            val trend = row.trendWeightKg ?: row.scaleWeightKg ?: lastTrend
            lastTrend = trend
            WeightPoint(
                date = date,
                label = date.format(fmt),
                scaleKg = row.scaleWeightKg,
                trendKg = trend,
            )
        }
    }

    fun buildWeeklyHabits(
        weekDays: List<WeekDaySummary>,
        selectedDayIndex: Int,
        habitOverrides: List<HabitLogEntity>,
        proteinTargetG: Double,
        stepGoal: Int,
        metricsByDate: Map<String, DailyMetricsEntity>,
    ): List<HabitRowState> {
        val overrideMap = habitOverrides.associate { (it.date to it.habitId) to it.completed }
        val proteinThreshold = max(180.0, proteinTargetG * 0.92)
        val safeSelected = selectedDayIndex.coerceIn(0, (weekDays.size - 1).coerceAtLeast(0))

        data class Spec(val id: String, val name: String, val target: String, val autoCheck: (WeekDaySummary) -> Boolean)

        val specs = listOf(
            Spec("protein", "Protein ≥ ${proteinThreshold.roundToInt()} g", "Daily") { d ->
                d.proteinG >= proteinThreshold
            },
            Spec("weighin", "Weekly weigh-in", "1× / week") { d ->
                d.scaleWeightKg != null
            },
            Spec("steps", "${stepGoal / 1000}k steps", "Daily") { d ->
                d.steps >= stepGoal
            },
            Spec("pushups", "100 push-ups", "3 sets · 100") { d ->
                d.pushUpReps >= 100
            },
            Spec("lift", "Strength workout", "4× / week") { d ->
                d.workoutDone
            },
            Spec("water", "Hydration 100 oz", "Daily") { _ -> false },
            Spec("sleep", "Sleep 7.5 h", "Recovery") { d ->
                (metricsByDate[d.date.toString()]?.sleepMinutes ?: 0) >= 450
            },
        )

        return specs.map { spec ->
            val flags = weekDays.map { day ->
                val key = day.date.toString() to spec.id
                overrideMap[key] ?: spec.autoCheck(day)
            }
            HabitRowState(
                id = spec.id,
                name = spec.name,
                targetLabel = spec.target,
                weekFlags = flags,
                isDoneOnSelectedDay = flags.getOrElse(safeSelected) { false },
            )
        }
    }

    fun computeInsights(
        weekDays: List<WeekDaySummary>,
        recentMetrics: List<DailyMetricsEntity>,
        recentFoodLogs: List<FoodLogEntryEntity>,
        targetKcal: Double,
        targetProteinG: Double,
    ): DashboardInsights {
        val sortedMetrics = recentMetrics.sortedBy { it.date }
        val latestWeightKg = sortedMetrics.lastOrNull { it.scaleWeightKg != null }?.scaleWeightKg ?: 84.5
        val priorTdee = sortedMetrics.lastOrNull { it.estimatedTdeeKcal != null }?.estimatedTdeeKcal
            ?: NutritionMath.initialPriorTdeeKcal(latestWeightKg)

        val logsByDate = recentFoodLogs.groupBy { it.date }
        val metricsByDate = sortedMetrics.associateBy { it.date }
        val allDates = (logsByDate.keys + metricsByDate.keys).distinct().sorted()

        val energyPoints = allDates.takeLast(21).map { dateKey ->
            val logs = logsByDate[dateKey].orEmpty()
            val isPartial = logs.isEmpty() || logs.all { it.isPartialDayMarker }
            val intake = if (isPartial) null else logs.sumOf { it.kcal }
            DailyEnergyPoint(
                date = dateKey,
                intakeKcal = intake,
                trendWeightKg = metricsByDate[dateKey]?.trendWeightKg,
                isPartialOrUntracked = isPartial,
            )
        }

        val estimatedTdee = NutritionMath.estimateDynamicTdee(
            points = energyPoints,
            priorTdeeKcal = priorTdee,
        )
        val loggedDaysCount = energyPoints.count { !it.isPartialOrUntracked && it.intakeKcal != null }
        val tdeeDelta = (estimatedTdee - priorTdee).roundToInt()

        val sparklineFromDb = sortedMetrics.mapNotNull { it.estimatedTdeeKcal }.takeLast(8)
        val sparkline = when {
            sparklineFromDb.size >= 4 -> sparklineFromDb
            else -> listOf(
                estimatedTdee - 35,
                estimatedTdee - 25,
                estimatedTdee - 28,
                estimatedTdee - 18,
                estimatedTdee - 10,
                estimatedTdee,
            )
        }

        val loggedWeekDays = weekDays.filter { it.foodLogged }
        val avgWeekIntake = if (loggedWeekDays.isNotEmpty()) {
            loggedWeekDays.map { it.kcal }.average()
        } else {
            targetKcal
        }
        val energyBalance = (avgWeekIntake - estimatedTdee).roundToInt()
        val projectedLbPerWeek = (energyBalance * 7.0) / 3500.0

        val allMetFlags = weekDays.map { it.targetsMet }
        val allMetCount = allMetFlags.count { it }

        val safeProtein = targetProteinG.coerceAtLeast(1.0)
        val proteinFloorPct = if (loggedWeekDays.isNotEmpty()) {
            ((loggedWeekDays.count { it.proteinG >= safeProtein * 0.90 }.toDouble() / loggedWeekDays.size) * 100.0)
                .roundToInt()
        } else {
            0
        }

        val trendPoints = sortedMetrics.filter { it.trendWeightKg != null }.takeLast(14)
        val trendRateLbPerWeek = if (trendPoints.size >= 2) {
            val first = trendPoints.first()
            val last = trendPoints.last()
            val firstDate = runCatching { LocalDate.parse(first.date) }.getOrNull()
            val lastDate = runCatching { LocalDate.parse(last.date) }.getOrNull()
            if (firstDate != null && lastDate != null) {
                val daysBetween = java.time.temporal.ChronoUnit.DAYS.between(firstDate, lastDate).coerceAtLeast(1)
                val deltaLb = UnitConverter.kgToLb((last.trendWeightKg ?: 0.0) - (first.trendWeightKg ?: 0.0))
                (deltaLb / daysBetween.toDouble()) * 7.0
            } else {
                0.0
            }
        } else {
            0.0
        }

        val confidence = when {
            loggedDaysCount >= 14 && trendPoints.size >= 4 -> "14-day · High confidence"
            loggedDaysCount >= 7 -> "7-day · Building confidence"
            else -> "Calibrating · Log 7+ days"
        }

        return DashboardInsights(
            tdeeKcal = estimatedTdee.roundToInt(),
            tdeeDeltaKcal = tdeeDelta,
            tdeeSparkline = sparkline,
            energyBalanceKcalPerDay = energyBalance,
            projectedLbPerWeek = projectedLbPerWeek,
            allMetCount = allMetCount,
            allMetFlags = allMetFlags,
            trendRateLbPerWeek = trendRateLbPerWeek,
            proteinFloorPct = proteinFloorPct,
            confidenceLabel = confidence,
        )
    }
}
