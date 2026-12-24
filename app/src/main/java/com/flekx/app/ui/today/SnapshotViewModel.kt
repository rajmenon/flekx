package com.flekx.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flekx.app.data.local.dao.BiometricsDao
import com.flekx.app.data.local.dao.NutritionDao
import com.flekx.app.data.local.dao.WorkoutDao
import com.flekx.app.data.preferences.UserPreferencesRepository
import com.flekx.app.domain.engine.DaySnapshot
import com.flekx.app.domain.engine.PeriodSummary
import com.flekx.app.domain.engine.SnapshotAnalytics
import com.flekx.app.domain.model.WeightUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

enum class SnapshotPeriodMode(val label: String) {
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
}

data class SnapshotUiState(
    val periodMode: SnapshotPeriodMode = SnapshotPeriodMode.WEEKLY,
    val rangeLabel: String = "",
    val startDate: LocalDate = LocalDate.now(),
    val endDate: LocalDate = LocalDate.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val weightUnit: WeightUnit = WeightUnit.LB,
    val days: List<DaySnapshot> = emptyList(),
    val summary: PeriodSummary = PeriodSummary(0, 0, 0, 0, 0, 0, null, null, null),
    val selectedDaySnapshot: DaySnapshot? = null,
    val targetKcal: Double = 2400.0,
    val targetProteinG: Double = 185.0,
)

@HiltViewModel
class SnapshotViewModel @Inject constructor(
    private val nutritionDao: NutritionDao,
    private val biometricsDao: BiometricsDao,
    private val workoutDao: WorkoutDao,
    private val prefsRepo: UserPreferencesRepository,
) : ViewModel() {

    private val today = LocalDate.now()
    private val periodMode = MutableStateFlow(SnapshotPeriodMode.WEEKLY)
    private val weekAnchorMonday = MutableStateFlow(
        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
    )
    private val monthAnchor = MutableStateFlow(YearMonth.from(today))
    private val selectedDate = MutableStateFlow(today)

    private val rangeFlow = combine(periodMode, weekAnchorMonday, monthAnchor) { mode, monday, ym ->
        val start = if (mode == SnapshotPeriodMode.WEEKLY) monday else ym.atDay(1)
        val end = if (mode == SnapshotPeriodMode.WEEKLY) monday.plusDays(6) else ym.atEndOfMonth()
        Triple(mode, start, end)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val rangeDataFlow = rangeFlow.flatMapLatest { (mode, start, end) ->
        val zone = ZoneId.systemDefault()
        val startMillis = start.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMillis = end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
        combine(
            nutritionDao.observeLogsInRange(start.toString(), end.toString()),
            biometricsDao.observeMetricsInRange(start.toString(), end.toString()),
            workoutDao.observeSessionsInRange(startMillis, endMillis),
        ) { logs, metrics, sessions ->
            SnapshotRawData(mode, start, end, logs, metrics, sessions)
        }
    }

    val uiState: StateFlow<SnapshotUiState> = combine(
        rangeDataFlow,
        nutritionDao.observeLatestTarget(),
        prefsRepo.weightUnit,
        selectedDate,
    ) { raw, target, unit, selDate ->
        val targetKcal = target?.kcalTarget ?: 2400.0
        val targetProteinG = target?.proteinG ?: 185.0
        val days = SnapshotAnalytics.buildDaySnapshots(
            startDate = raw.start,
            endDate = raw.end,
            foodLogs = raw.logs,
            metrics = raw.metrics,
            sessions = raw.sessions,
            targetKcal = targetKcal,
            targetProteinG = targetProteinG,
        )
        val summary = SnapshotAnalytics.summarizePeriod(days)
        val effectiveSelected = days.firstOrNull { it.date == selDate } ?: days.firstOrNull()

        val label = if (raw.mode == SnapshotPeriodMode.WEEKLY) {
            val fmt = DateTimeFormatter.ofPattern("MMM d")
            "${raw.start.format(fmt)} – ${raw.end.format(fmt)}"
        } else {
            raw.start.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
        }

        SnapshotUiState(
            periodMode = raw.mode,
            rangeLabel = label,
            startDate = raw.start,
            endDate = raw.end,
            selectedDate = effectiveSelected?.date ?: selDate,
            weightUnit = unit,
            days = days,
            summary = summary,
            selectedDaySnapshot = effectiveSelected,
            targetKcal = targetKcal,
            targetProteinG = targetProteinG,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SnapshotUiState(),
    )

    fun setPeriodMode(mode: SnapshotPeriodMode) {
        periodMode.value = mode
        val currentStart = if (mode == SnapshotPeriodMode.WEEKLY) weekAnchorMonday.value else monthAnchor.value.atDay(1)
        val currentEnd = if (mode == SnapshotPeriodMode.WEEKLY) weekAnchorMonday.value.plusDays(6) else monthAnchor.value.atEndOfMonth()
        selectedDate.value = if (!today.isBefore(currentStart) && !today.isAfter(currentEnd)) today else currentStart
    }

    fun shiftPeriod(delta: Long) {
        if (periodMode.value == SnapshotPeriodMode.WEEKLY) {
            val nextMonday = weekAnchorMonday.value.plusWeeks(delta)
            weekAnchorMonday.value = nextMonday
            val nextEnd = nextMonday.plusDays(6)
            selectedDate.value = if (!today.isBefore(nextMonday) && !today.isAfter(nextEnd)) today else nextMonday
        } else {
            val nextMonth = monthAnchor.value.plusMonths(delta)
            monthAnchor.value = nextMonth
            val nextStart = nextMonth.atDay(1)
            val nextEnd = nextMonth.atEndOfMonth()
            selectedDate.value = if (!today.isBefore(nextStart) && !today.isAfter(nextEnd)) today else nextStart
        }
    }

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
    }

    private data class SnapshotRawData(
        val mode: SnapshotPeriodMode,
        val start: LocalDate,
        val end: LocalDate,
        val logs: List<com.flekx.app.data.local.entity.FoodLogEntryEntity>,
        val metrics: List<com.flekx.app.data.local.entity.DailyMetricsEntity>,
        val sessions: List<com.flekx.app.data.local.entity.WorkoutSessionEntity>,
    )
}
