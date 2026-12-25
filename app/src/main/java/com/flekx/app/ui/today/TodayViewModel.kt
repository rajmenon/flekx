package com.flekx.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flekx.app.data.cloud.FirestoreCloudSyncRepository
import com.flekx.app.data.health.HealthConnectAvailability
import com.flekx.app.data.health.HealthConnectRepository
import com.flekx.app.data.health.StepSourceResolver
import com.flekx.app.data.health.StepSourceSummary
import com.flekx.app.data.local.dao.BiometricsDao
import com.flekx.app.data.local.dao.NutritionDao
import com.flekx.app.data.local.dao.SessionWithSets
import com.flekx.app.data.local.dao.TemplateWithExercises
import com.flekx.app.data.local.dao.WorkoutDao
import com.flekx.app.data.local.entity.DailyMetricsEntity
import com.flekx.app.data.local.entity.ExerciseEntity
import com.flekx.app.data.local.entity.HabitLogEntity
import com.flekx.app.data.local.entity.LoggedSetEntity
import com.flekx.app.data.local.entity.WorkoutSessionEntity
import com.flekx.app.data.local.model.Equipment
import com.flekx.app.data.local.model.LoadBasis
import com.flekx.app.data.local.model.MovementPattern
import com.flekx.app.data.local.model.MuscleGroup
import com.flekx.app.data.local.model.SetType
import com.flekx.app.data.preferences.UserPreferencesRepository
import com.flekx.app.domain.engine.DashboardInsights
import com.flekx.app.domain.engine.HabitRowState
import com.flekx.app.domain.engine.HomeDashboardAnalytics
import com.flekx.app.domain.engine.MacroDisplayMode
import com.flekx.app.domain.engine.MonthConsistencySummary
import com.flekx.app.domain.engine.NutritionMath
import com.flekx.app.domain.engine.WeekDaySummary
import com.flekx.app.domain.engine.WeeklyChartMetric
import com.flekx.app.domain.engine.WeightPoint
import com.flekx.app.domain.model.UnitConverter
import com.flekx.app.domain.model.WeightUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class HealthConnectUiState(
    val availability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE,
    val hasPermissions: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncAt: Long = 0L,
    val statusMessage: String? = null,
    val preferredSource: String = StepSourceResolver.SOURCE_AUTO,
    val activeSourceLabel: String = "Google Health / Fitbit",
    val detectedSources: List<StepSourceSummary> = emptyList(),
    val mergedTodaySteps: Int = 0,
    val todayRecordsCount: Int = 0,
    val todayTimeSpanLabel: String = "",
)

private data class SelectionState(
    val weekOffset: Int = 0,
    val selectedDayIndex: Int = LocalDate.now().dayOfWeek.value - 1,
    val macroMode: MacroDisplayMode = MacroDisplayMode.EATEN,
    val chartMetric: WeeklyChartMetric = WeeklyChartMetric.ALL,
    val selectedMonthIndex: Int = LocalDate.now().monthValue - 1,
)

data class TodayUiState(
    val weekOffset: Int = 0,
    val weekNumber: Int = LocalDate.now().get(WeekFields.ISO.weekOfWeekBasedYear()),
    val weekRangeLabel: String = "",
    val selectedDayIndex: Int = LocalDate.now().dayOfWeek.value - 1,
    val todayDayIndexInCurrentWeek: Int = LocalDate.now().dayOfWeek.value - 1,
    val macroMode: MacroDisplayMode = MacroDisplayMode.EATEN,
    val chartMetric: WeeklyChartMetric = WeeklyChartMetric.ALL,
    val selectedMonthIndex: Int = LocalDate.now().monthValue - 1,
    val currentYear: Int = LocalDate.now().year,
    val weightUnit: WeightUnit = WeightUnit.LB,
    val dailyStepGoal: Int = 10_000,
    val targetKcal: Double = 2400.0,
    val targetProteinG: Double = 185.0,
    val targetCarbsG: Double = 255.0,
    val targetFatG: Double = 71.0,
    val weekDays: List<WeekDaySummary> = emptyList(),
    val selectedDay: WeekDaySummary? = null,
    val insights: DashboardInsights = DashboardInsights(
        tdeeKcal = 2680,
        tdeeDeltaKcal = 0,
        tdeeSparkline = listOf(2660.0, 2670.0, 2680.0, 2680.0),
        energyBalanceKcalPerDay = 0,
        projectedLbPerWeek = 0.0,
        allMetCount = 0,
        allMetFlags = List(7) { false },
        trendRateLbPerWeek = 0.0,
        proteinFloorPct = 0,
        confidenceLabel = "Calibrating · Log 7+ days",
    ),
    val weightChartPoints: List<WeightPoint> = emptyList(),
    val latestScaleWeightKg: Double? = null,
    val latestTrendWeightKg: Double? = null,
    val sixWeekWeightDeltaKg: Double? = null,
    val monthsConsistency: List<MonthConsistencySummary> = emptyList(),
    val habits: List<HabitRowState> = emptyList(),
    val healthConnect: HealthConnectUiState = HealthConnectUiState(),
    val scheduledTemplate: TemplateWithExercises? = null,
    val isRestDay: Boolean = false,
    val programName: String = "4-Day Hypertrophy Split",
    val coachBrief: String = "",
)

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val nutritionDao: NutritionDao,
    private val workoutDao: WorkoutDao,
    private val biometricsDao: BiometricsDao,
    private val prefsRepo: UserPreferencesRepository,
    private val cloudSync: FirestoreCloudSyncRepository,
    val healthConnectRepo: HealthConnectRepository,
) : ViewModel() {

    private val currentDateFlow = MutableStateFlow(LocalDate.now())
    private val selection = MutableStateFlow(SelectionState())
    private val hcState = MutableStateFlow(
        HealthConnectUiState(availability = healthConnectRepo.checkAvailability()),
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val templatesFlow = workoutDao.observeActiveProgram().flatMapLatest { program ->
        if (program == null) flowOf(null to emptyList())
        else workoutDao.observeTemplatesWithExercises(program.id).combine(flowOf(program)) { templates, prog ->
            prog to templates
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val weekDataFlow = currentDateFlow.flatMapLatest { today ->
        val currentMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        combine(
            selection,
            nutritionDao.observeLogsInRange(
                currentMonday.minusWeeks(12).toString(),
                currentMonday.plusDays(6).toString(),
            ),
            workoutDao.observeSessionsWithSetsInRange(
                currentMonday.minusWeeks(12).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                currentMonday.plusDays(7).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            ),
            biometricsDao.observeHabitLogsInRange(
                currentMonday.minusWeeks(12).toString(),
                currentMonday.plusDays(6).toString(),
            ),
            biometricsDao.observeMetricsForYear(today.year.toString()),
        ) { sel, foodLogs, sessionsWithSets, habitLogs, yearMetrics ->
            WeekBundle(today, currentMonday, sel, foodLogs, sessionsWithSets, habitLogs, yearMetrics)
        }
    }

    val uiState: StateFlow<TodayUiState> = combine(
        weekDataFlow,
        nutritionDao.observeLatestTarget(),
        biometricsDao.observeRecentMetrics(60),
        templatesFlow,
        combine(
            prefsRepo.weightUnit,
            prefsRepo.dailyStepGoal,
            prefsRepo.lastHealthConnectSyncAt,
            prefsRepo.preferredStepsSource,
            hcState,
        ) { unit, stepGoal, lastHcSync, preferredSource, hc ->
            PrefsBundle(unit, stepGoal, lastHcSync, hc.copy(preferredSource = preferredSource))
        },
    ) { bundle, target, recentMetrics, (program, templates), prefs ->
        val today = bundle.today
        val currentMonday = bundle.currentMonday
        val sel = bundle.sel
        val weekMonday = currentMonday.plusWeeks(sel.weekOffset.toLong())
        val weekSunday = weekMonday.plusDays(6)
        val weekNum = weekMonday.get(WeekFields.ISO.weekOfWeekBasedYear())
        val weekRange = formatWeekRange(weekMonday, weekSunday)

        val targetKcal = target?.kcalTarget ?: 2400.0
        val targetProteinG = target?.proteinG ?: 185.0
        val targetCarbsG = target?.carbsG ?: 255.0
        val targetFatG = target?.fatG ?: 71.0

        val splitByDay = buildScheduledSplitMap(templates)
        val mergedMetricsMap = (recentMetrics + bundle.yearMetrics).associateBy { it.date }
        val mergedMetrics = mergedMetricsMap.values.sortedBy { it.date }

        val sessions = bundle.sessionsWithSets.map { it.session }
        val setsBySessionId = bundle.sessionsWithSets.associate { it.session.id to it.sets }

        val weekDays = HomeDashboardAnalytics.buildWeekDaySummaries(
            weekStartMonday = weekMonday,
            foodLogs = bundle.foodLogs,
            metrics = mergedMetrics,
            sessions = sessions,
            targetKcal = targetKcal,
            targetProteinG = targetProteinG,
            scheduledSplitByDay = splitByDay,
            setsBySessionId = setsBySessionId,
        )

        val safeDayIdx = sel.selectedDayIndex.coerceIn(0, 6)
        val selectedDay = weekDays.getOrNull(safeDayIdx)

        val insights = HomeDashboardAnalytics.computeInsights(
            weekDays = weekDays,
            recentMetrics = mergedMetrics,
            recentFoodLogs = bundle.foodLogs,
            targetKcal = targetKcal,
            targetProteinG = targetProteinG,
        )

        val weightPoints = HomeDashboardAnalytics.buildWeightChartPoints(mergedMetrics)
        val latestWeightRow = mergedMetrics.lastOrNull { it.scaleWeightKg != null }
        val latestTrendRow = mergedMetrics.lastOrNull { it.trendWeightKg != null }
        val sixWeekCutoff = today.minusWeeks(6).toString()
        val baselineTrendKg = mergedMetrics.firstOrNull {
            it.date >= sixWeekCutoff && it.trendWeightKg != null
        }?.trendWeightKg
        val sixWeekDelta = if (baselineTrendKg != null && latestTrendRow?.trendWeightKg != null) {
            latestTrendRow.trendWeightKg - baselineTrendKg
        } else {
            null
        }

        val monthsConsistency = HomeDashboardAnalytics.buildMonthlyConsistency(
            year = today.year,
            metrics = bundle.yearMetrics,
        )

        val habits = HomeDashboardAnalytics.buildWeeklyHabits(
            weekDays = weekDays,
            selectedDayIndex = safeDayIdx,
            habitOverrides = bundle.habitLogs,
            proteinTargetG = targetProteinG,
            stepGoal = prefs.stepGoal,
            metricsByDate = mergedMetricsMap,
        )

        val (scheduled, isRestDay) = pickScheduledTemplate(today.dayOfWeek, templates)
        val coachBrief = buildCoachPulse(
            selectedDay = selectedDay,
            targetKcal = targetKcal,
            targetProteinG = targetProteinG,
            insights = insights,
            scheduled = scheduled,
            isRestDay = isRestDay,
            unit = prefs.unit,
        )

        TodayUiState(
            weekOffset = sel.weekOffset,
            weekNumber = weekNum,
            weekRangeLabel = weekRange,
            selectedDayIndex = safeDayIdx,
            todayDayIndexInCurrentWeek = today.dayOfWeek.value - 1,
            macroMode = sel.macroMode,
            chartMetric = sel.chartMetric,
            selectedMonthIndex = sel.selectedMonthIndex,
            currentYear = today.year,
            weightUnit = prefs.unit,
            dailyStepGoal = prefs.stepGoal,
            targetKcal = targetKcal,
            targetProteinG = targetProteinG,
            targetCarbsG = targetCarbsG,
            targetFatG = targetFatG,
            weekDays = weekDays,
            selectedDay = selectedDay,
            insights = insights,
            weightChartPoints = weightPoints,
            latestScaleWeightKg = latestWeightRow?.scaleWeightKg,
            latestTrendWeightKg = latestTrendRow?.trendWeightKg,
            sixWeekWeightDeltaKg = sixWeekDelta,
            monthsConsistency = monthsConsistency,
            habits = habits,
            healthConnect = prefs.hc.copy(lastSyncAt = prefs.lastHcSync),
            scheduledTemplate = scheduled,
            isRestDay = isRestDay,
            programName = program?.name ?: "4-Day Hypertrophy Split",
            coachBrief = coachBrief,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayUiState(),
    )

    init {
        refreshHealthConnectState(autoSyncIfGranted = true)
    }

    fun refreshCurrentDateIfNeeded() {
        val now = LocalDate.now()
        if (now != currentDateFlow.value) {
            currentDateFlow.value = now
            if (selection.value.weekOffset == 0) {
                selection.update { it.copy(selectedDayIndex = now.dayOfWeek.value - 1) }
            }
        }
    }

    fun selectDay(index: Int) {
        selection.update { it.copy(selectedDayIndex = index.coerceIn(0, 6)) }
    }

    fun previousWeek() {
        selection.update {
            it.copy(
                weekOffset = (it.weekOffset - 1).coerceAtLeast(-12),
            )
        }
    }

    fun nextWeek() {
        val today = currentDateFlow.value
        selection.update {
            val next = (it.weekOffset + 1).coerceAtMost(0)
            val nextDay = if (next == 0) today.dayOfWeek.value - 1 else it.selectedDayIndex
            it.copy(weekOffset = next, selectedDayIndex = nextDay)
        }
    }

    fun backToThisWeek() {
        val today = currentDateFlow.value
        selection.update {
            it.copy(weekOffset = 0, selectedDayIndex = today.dayOfWeek.value - 1)
        }
    }

    fun setMacroMode(mode: MacroDisplayMode) {
        selection.update { it.copy(macroMode = mode) }
    }

    fun setChartMetric(metric: WeeklyChartMetric) {
        selection.update { it.copy(chartMetric = metric) }
    }

    fun selectMonth(monthIndex0Based: Int) {
        selection.update { it.copy(selectedMonthIndex = monthIndex0Based.coerceIn(0, 11)) }
    }

    fun toggleHabit(habitId: String) {
        val currentState = uiState.value
        val selectedDay = currentState.selectedDay ?: return
        val habitRow = currentState.habits.firstOrNull { it.id == habitId } ?: return
        val targetCompleted = !habitRow.isDoneOnSelectedDay
        viewModelScope.launch {
            biometricsDao.upsertHabitLog(
                HabitLogEntity(
                    date = selectedDay.date.toString(),
                    habitId = habitId,
                    completed = targetCompleted,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun logWeight(displayWeight: Double) {
        if (displayWeight <= 0.0) return
        viewModelScope.launch {
            val unit = uiState.value.weightUnit
            val weightKg = UnitConverter.fromDisplayWeight(displayWeight, unit)
            val today = currentDateFlow.value
            val selectedDate = uiState.value.selectedDay?.date
            val targetDate = if (selectedDate != null && !selectedDate.isAfter(today)) {
                selectedDate.toString()
            } else {
                today.toString()
            }

            val existing = biometricsDao.getDailyMetricsByDate(targetDate)
            val updated = (existing ?: DailyMetricsEntity(date = targetDate)).copy(
                scaleWeightKg = weightKg,
            )
            biometricsDao.upsertDailyMetrics(updated)

            val allWeights = biometricsDao.getAllScaleWeights()
                .mapNotNull { row -> row.scaleWeightKg?.let { row.date to it } }
            val trendMap = NutritionMath.computeEwmaTrendWeights(allWeights)
            val priorTdee = NutritionMath.initialPriorTdeeKcal(weightKg)

            val updatedRows = biometricsDao.getAllScaleWeights().map { row ->
                row.copy(
                    trendWeightKg = trendMap[row.date] ?: row.trendWeightKg,
                    estimatedTdeeKcal = row.estimatedTdeeKcal ?: priorTdee,
                )
            }
            if (updatedRows.isNotEmpty()) {
                biometricsDao.upsertAllDailyMetrics(updatedRows)
            }
            cloudSync.triggerBackgroundPush()
        }
    }

    fun refreshHealthConnectState(autoSyncIfGranted: Boolean = false) {
        viewModelScope.launch {
            val availability = healthConnectRepo.checkAvailability()
            val granted = if (availability == HealthConnectAvailability.AVAILABLE) {
                healthConnectRepo.hasStepsPermission()
            } else {
                false
            }
            hcState.update {
                it.copy(availability = availability, hasPermissions = granted)
            }
            if (autoSyncIfGranted && granted) {
                syncHealthConnectSteps()
            }
        }
    }

    fun onHealthConnectPermissionsResult(grantedPermissions: Set<String>) {
        viewModelScope.launch {
            val hasSteps = healthConnectRepo.hasStepsPermission() ||
                healthConnectRepo.stepsPermission in grantedPermissions
            hcState.update {
                it.copy(
                    hasPermissions = hasSteps,
                    statusMessage = if (hasSteps) "Health Connect connected" else "Steps permission required",
                )
            }
            if (hasSteps) {
                syncHealthConnectSteps()
            }
        }
    }

    fun syncHealthConnectSteps() {
        viewModelScope.launch {
            hcState.update { it.copy(isSyncing = true, statusMessage = null) }
            val result = healthConnectRepo.syncRecentDays(14)
            result.onSuccess { report ->
                hcState.update {
                    it.copy(
                        isSyncing = false,
                        hasPermissions = true,
                        activeSourceLabel = report.activeSourceLabel,
                        detectedSources = report.detectedSources,
                        mergedTodaySteps = report.mergedTodaySteps,
                        todayRecordsCount = report.todayRecordsCount,
                        todayTimeSpanLabel = report.todayTimeSpanLabel,
                        statusMessage = if (report.updatedDays > 0) {
                            "Synced ${report.updatedDays} days (${report.activeSourceLabel})"
                        } else {
                            "Up to date"
                        },
                    )
                }
                if (report.updatedDays > 0) cloudSync.triggerBackgroundPush()
            }.onFailure { err ->
                val granted = healthConnectRepo.hasAllPermissions()
                hcState.update {
                    it.copy(
                        isSyncing = false,
                        hasPermissions = granted,
                        statusMessage = err.message ?: "Sync failed",
                    )
                }
            }
        }
    }

    fun setPreferredStepsSource(sourceKey: String) {
        viewModelScope.launch {
            prefsRepo.setPreferredStepsSource(sourceKey)
            syncHealthConnectSteps()
        }
    }

    fun logManualSteps(steps: Int) {
        if (steps < 0) return
        val today = currentDateFlow.value
        val selectedDate = uiState.value.selectedDay?.date
        val targetDate = if (selectedDate != null && !selectedDate.isAfter(today)) {
            selectedDate.toString()
        } else {
            today.toString()
        }
        viewModelScope.launch {
            healthConnectRepo.logManualSteps(targetDate, steps)
            hcState.update {
                it.copy(statusMessage = "Updated steps for $targetDate to %,d".format(steps))
            }
            cloudSync.triggerBackgroundPush()
        }
    }

    fun logManualPushUps(setReps: List<Int>) {
        val cleanSets = setReps.filter { it > 0 }
        if (cleanSets.isEmpty()) return
        val today = currentDateFlow.value
        val selectedDate = uiState.value.selectedDay?.date
        val targetDate = if (selectedDate != null && !selectedDate.isAfter(today)) {
            selectedDate
        } else {
            today
        }
        val startedAt = if (targetDate == today) {
            System.currentTimeMillis()
        } else {
            targetDate.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }
        val total = cleanSets.sum()
        viewModelScope.launch {
            val existing = workoutDao.findExerciseByNameLike("push-up")
                ?: workoutDao.findExerciseByNameLike("pushup")
            val exerciseId = existing?.id ?: workoutDao.insertExercises(
                listOf(
                    ExerciseEntity(
                        name = "Push-Up",
                        primaryMuscle = MuscleGroup.CHEST,
                        secondaryMuscles = listOf(MuscleGroup.TRICEPS, MuscleGroup.FRONT_DELTS),
                        equipment = Equipment.BODYWEIGHT,
                        movementPattern = MovementPattern.HORIZONTAL_PUSH,
                        loadBasis = LoadBasis.BODYWEIGHT,
                        notes = "Tracked on Home screen (Goal: 3 sets / 100 reps)",
                    ),
                ),
            ).first()
            val breakdown = cleanSets.mapIndexed { i, r -> "S${i + 1}:$r" }.joinToString(" · ")
            val sessionId = workoutDao.insertSession(
                WorkoutSessionEntity(
                    title = "Push-Ups · $total/100 (${cleanSets.size} Sets)",
                    startedAt = startedAt,
                    endedAt = startedAt,
                    notes = "Manual · $breakdown · $total/100 reps",
                ),
            )
            val loggedSets = cleanSets.mapIndexed { idx, reps ->
                LoggedSetEntity(
                    sessionId = sessionId,
                    exerciseId = exerciseId,
                    setIndex = idx + 1,
                    setType = SetType.WORKING,
                    weightKg = 0.0,
                    reps = reps,
                    isCompleted = true,
                )
            }
            workoutDao.insertLoggedSets(loggedSets)
            cloudSync.triggerBackgroundPush()
        }
    }

    fun deletePushUpLog(sessionId: Long) {
        viewModelScope.launch {
            workoutDao.deleteSetsForSession(sessionId)
            workoutDao.deleteSessionById(sessionId)
        }
    }

    fun disconnectHealthConnect() {
        viewModelScope.launch {
            healthConnectRepo.disconnect()
            hcState.update {
                it.copy(
                    hasPermissions = false,
                    isSyncing = false,
                    detectedSources = emptyList(),
                    mergedTodaySteps = 0,
                    todayRecordsCount = 0,
                    todayTimeSpanLabel = "",
                    statusMessage = "Disconnected from Health Connect",
                )
            }
        }
    }

    private fun buildScheduledSplitMap(templates: List<TemplateWithExercises>): Map<DayOfWeek, String> {
        val map = mutableMapOf<DayOfWeek, String>()
        templates.forEach { t ->
            when (t.template.dayOfWeekLabel?.lowercase(Locale.US)) {
                "mon" -> map[DayOfWeek.MONDAY] = t.template.name
                "tue" -> map[DayOfWeek.TUESDAY] = t.template.name
                "wed" -> map[DayOfWeek.WEDNESDAY] = t.template.name
                "thu" -> map[DayOfWeek.THURSDAY] = t.template.name
                "fri" -> map[DayOfWeek.FRIDAY] = t.template.name
                "sat" -> map[DayOfWeek.SATURDAY] = t.template.name
                "sun" -> map[DayOfWeek.SUNDAY] = t.template.name
            }
        }
        return map
    }

    private fun pickScheduledTemplate(
        dayOfWeek: DayOfWeek,
        templates: List<TemplateWithExercises>,
    ): Pair<TemplateWithExercises?, Boolean> {
        if (templates.isEmpty()) return null to false
        val targetDayLabel = when (dayOfWeek) {
            DayOfWeek.MONDAY -> "Mon"
            DayOfWeek.TUESDAY -> "Tue"
            DayOfWeek.THURSDAY -> "Thu"
            DayOfWeek.FRIDAY -> "Fri"
            else -> null
        }
        if (targetDayLabel != null) {
            val match = templates.firstOrNull { it.template.dayOfWeekLabel.equals(targetDayLabel, ignoreCase = true) }
            if (match != null) return match to false
        }
        val nextLabel = when (dayOfWeek) {
            DayOfWeek.WEDNESDAY -> "Thu"
            else -> "Mon"
        }
        val next = templates.firstOrNull { it.template.dayOfWeekLabel.equals(nextLabel, ignoreCase = true) }
            ?: templates.first()
        return next to (targetDayLabel == null)
    }

    private fun formatWeekRange(monday: LocalDate, sunday: LocalDate): String {
        val startFmt = DateTimeFormatter.ofPattern("MMM d", Locale.US)
        return if (monday.month == sunday.month) {
            "${monday.format(startFmt)} – ${sunday.dayOfMonth}"
        } else {
            "${monday.format(startFmt)} – ${sunday.format(startFmt)}"
        }
    }

    private fun buildCoachPulse(
        selectedDay: WeekDaySummary?,
        targetKcal: Double,
        targetProteinG: Double,
        insights: DashboardInsights,
        scheduled: TemplateWithExercises?,
        isRestDay: Boolean,
        unit: WeightUnit,
    ): String {
        val balanceStr = if (insights.energyBalanceKcalPerDay >= 0) {
            "+${insights.energyBalanceKcalPerDay}"
        } else {
            "−${-insights.energyBalanceKcalPerDay}"
        }
        val splitStr = when {
            scheduled == null -> "4-Day Split active"
            isRestDay -> "Up next: ${scheduled.template.name} (${scheduled.exercises.size} lifts)"
            else -> "Today: ${scheduled.template.name} (${scheduled.exercises.size} lifts)"
        }
        val todayKcal = selectedDay?.kcal?.roundToInt() ?: 0
        val todayProtein = selectedDay?.proteinG?.roundToInt() ?: 0
        return "7d energy balance $balanceStr kcal/day against ${insights.tdeeKcal} kcal TDEE. " +
            "Hold ${targetKcal.roundToInt()} kcal · ${targetProteinG.roundToInt()} g protein " +
            "(logged $todayKcal kcal / $todayProtein g). $splitStr."
    }

    private data class WeekBundle(
        val today: LocalDate,
        val currentMonday: LocalDate,
        val sel: SelectionState,
        val foodLogs: List<com.flekx.app.data.local.entity.FoodLogEntryEntity>,
        val sessionsWithSets: List<SessionWithSets>,
        val habitLogs: List<HabitLogEntity>,
        val yearMetrics: List<DailyMetricsEntity>,
    )

    private data class PrefsBundle(
        val unit: WeightUnit,
        val stepGoal: Int,
        val lastHcSync: Long,
        val hc: HealthConnectUiState,
    )
}
