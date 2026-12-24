package com.flekx.app.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flekx.app.domain.engine.DaySnapshot
import com.flekx.app.domain.model.UnitConverter
import com.flekx.app.domain.model.WeightUnit
import com.flekx.app.ui.components.FlekxCard
import com.flekx.app.ui.theme.MacroAmber
import com.flekx.app.ui.theme.MacroCoral
import com.flekx.app.ui.theme.NeonCyan
import com.flekx.app.ui.theme.NeonLime
import com.flekx.app.ui.theme.OledBlack
import com.flekx.app.ui.theme.OutlineSubtle
import com.flekx.app.ui.theme.SuccessGreen
import com.flekx.app.ui.theme.Surface1
import com.flekx.app.ui.theme.Surface2
import com.flekx.app.ui.theme.Surface3
import com.flekx.app.ui.theme.TextMuted
import com.flekx.app.ui.theme.TextPrimary
import com.flekx.app.ui.theme.TextSecondary
import com.flekx.app.ui.theme.tabular
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SnapshotSection(
    viewModel: SnapshotViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Period Mode + Navigator Header
        item {
            FlekxCard(containerColor = Surface2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SnapshotPeriodMode.entries.forEach { mode ->
                        val selected = mode == state.periodMode
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setPeriodMode(mode) },
                            label = {
                                Text(
                                    text = mode.label,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonLime,
                                selectedLabelColor = OledBlack,
                            ),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { viewModel.shiftPeriod(-1) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous period")
                    }
                    Text(
                        text = state.rangeLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    IconButton(onClick = { viewModel.shiftPeriod(1) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next period")
                    }
                }
            }
        }

        // Weekly Adherence Strip OR Monthly Logging Spots Calendar
        item {
            if (state.periodMode == SnapshotPeriodMode.WEEKLY) {
                WeeklyAdherenceCard(
                    days = state.days,
                    selectedDate = state.selectedDate,
                    onSelectDate = viewModel::selectDate,
                )
            } else {
                MonthlySpotsCalendarCard(
                    days = state.days,
                    selectedDate = state.selectedDate,
                    onSelectDate = viewModel::selectDate,
                )
            }
        }

        // Period Summary Metrics
        item {
            PeriodSummaryCard(state = state)
        }

        // Selected Day Breakdown
        state.selectedDaySnapshot?.let { day ->
            item {
                SelectedDayCard(
                    day = day,
                    targetKcal = state.targetKcal,
                    targetProteinG = state.targetProteinG,
                    weightUnit = state.weightUnit,
                )
            }
        }
    }
}

@Composable
private fun WeeklyAdherenceCard(
    days: List<DaySnapshot>,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
) {
    val weekdayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
    FlekxCard {
        Text("Weekly Adherence", style = MaterialTheme.typography.titleMedium)
        Text(
            text = "All Met = Nutrition target (85–110% kcal & ≥85% protein) + Workout + Weigh-In",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            days.forEachIndexed { idx, day ->
                val isSelected = day.date == selectedDate
                val hasAnyLog = day.foodLogged || day.workoutsCount > 0 || day.weighInLogged
                val borderColor = when {
                    isSelected -> NeonCyan
                    day.allMet -> NeonLime.copy(alpha = 0.65f)
                    else -> OutlineSubtle
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectDate(day.date) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) Surface3 else Surface2,
                    border = BorderStroke(1.dp, borderColor),
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = weekdayLetters.getOrElse(idx) { "" },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                        Text(
                            text = day.date.dayOfMonth.toString(),
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = if (isSelected) NeonCyan else TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        // Status ring / check
                        Surface(
                            modifier = Modifier.size(26.dp),
                            shape = CircleShape,
                            color = if (day.allMet) NeonLime else Color.Transparent,
                            border = BorderStroke(
                                width = 1.5.dp,
                                color = when {
                                    day.allMet -> NeonLime
                                    hasAnyLog -> NeonCyan
                                    else -> OutlineSubtle
                                },
                            ),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (day.allMet) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "All met",
                                        tint = OledBlack,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                        // Logging spots
                        LoggingSpotsRow(day = day)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        LoggingLegendRow()
    }
}

@Composable
private fun MonthlySpotsCalendarCard(
    days: List<DaySnapshot>,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
) {
    if (days.isEmpty()) return
    val firstDay = days.first().date
    // Monday = 0 .. Sunday = 6
    val leadingEmpty = (firstDay.dayOfWeek.value - DayOfWeek.MONDAY.value + 7) % 7
    val cells: List<DaySnapshot?> = List(leadingEmpty) { null } + days
    val rows = cells.chunked(7)

    FlekxCard {
        Text("Monthly Logging Spots", style = MaterialTheme.typography.titleMedium)
        Text(
            text = "Tap any day to inspect macros, lifts, and weigh-ins",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
        )
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                Text(
                    text = d,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.forEach { weekRow ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    for (col in 0 until 7) {
                        val day = weekRow.getOrNull(col)
                        if (day == null) {
                            Spacer(modifier = Modifier.weight(1f).height(48.dp))
                        } else {
                            val isSelected = day.date == selectedDate
                            val borderColor = when {
                                isSelected -> NeonCyan
                                day.allMet -> NeonLime.copy(alpha = 0.7f)
                                else -> OutlineSubtle.copy(alpha = 0.6f)
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectDate(day.date) },
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    isSelected -> Surface3
                                    day.allMet -> NeonLime.copy(alpha = 0.12f)
                                    else -> Surface2
                                },
                                border = BorderStroke(1.dp, borderColor),
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = day.date.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelMedium.tabular(),
                                        color = when {
                                            isSelected -> NeonCyan
                                            day.allMet -> NeonLime
                                            else -> TextPrimary
                                        },
                                        fontWeight = if (isSelected || day.allMet) FontWeight.Bold else FontWeight.Medium,
                                    )
                                    LoggingSpotsRow(day = day)
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        LoggingLegendRow()
    }
}

@Composable
private fun LoggingSpotsRow(day: DaySnapshot) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        SpotDot(
            color = when {
                day.nutritionMet -> NeonLime
                day.foodLogged -> NeonLime.copy(alpha = 0.45f)
                else -> Surface1
            },
        )
        SpotDot(
            color = if (day.workoutsCount > 0) NeonCyan else Surface1,
        )
        SpotDot(
            color = if (day.weighInLogged) MacroAmber else Surface1,
        )
    }
}

@Composable
private fun SpotDot(color: Color) {
    Box(
        modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
private fun LoggingLegendRow() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegendItem(color = NeonLime, label = "Food")
        LegendItem(color = NeonCyan, label = "Workout")
        LegendItem(color = MacroAmber, label = "Weigh-In")
        Text("· Lime border = All Met", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SpotDot(color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
private fun PeriodSummaryCard(state: SnapshotUiState) {
    val s = state.summary
    val trendDeltaText = s.trendWeightDeltaKg?.let { deltaKg ->
        val deltaDisplay = UnitConverter.toDisplayWeight(deltaKg, state.weightUnit)
        val sign = if (deltaDisplay >= 0) "+" else ""
        String.format(Locale.US, "%s%.1f %s", sign, deltaDisplay, state.weightUnit.suffix)
    } ?: "--"

    val avgText = if (s.avgKcal != null && s.avgProteinG != null) {
        "${s.avgKcal.roundToInt()} kcal · ${s.avgProteinG.roundToInt()}g P"
    } else {
        "--"
    }

    FlekxCard(containerColor = Surface2) {
        Text(
            text = "${state.periodMode.label} Summary",
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SummaryStat("All Met", "${s.allMetDays} / ${s.totalDays}", NeonLime, Modifier.weight(1f))
            SummaryStat("Food Logged", "${s.foodLoggedDays} d", NeonLime, Modifier.weight(1f))
            SummaryStat("Workouts", "${s.workoutsCompleted}", NeonCyan, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SummaryStat("Weigh-Ins", "${s.weighInDays} d", MacroAmber, Modifier.weight(1f))
            SummaryStat("Avg Intake", avgText, TextPrimary, Modifier.weight(1f))
            SummaryStat("Trend Δ", trendDeltaText, NeonCyan, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SummaryStat(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.tabular(),
            color = color,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun SelectedDayCard(
    day: DaySnapshot,
    targetKcal: Double,
    targetProteinG: Double,
    weightUnit: WeightUnit,
) {
    val dateTitle = day.date.format(DateTimeFormatter.ofPattern("EEEE, MMM d"))
    FlekxCard(borderColor = NeonCyan.copy(alpha = 0.45f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(dateTitle, style = MaterialTheme.typography.titleMedium)
            if (day.allMet) {
                Surface(color = NeonLime, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "ALL MET",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = OledBlack,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StatusChip(
                text = when {
                    day.nutritionMet -> "Nutrition Met"
                    day.foodLogged -> "Food Logged"
                    else -> "No Food"
                },
                color = when {
                    day.nutritionMet -> SuccessGreen
                    day.foodLogged -> MacroAmber
                    else -> TextMuted
                },
            )
            StatusChip(
                text = when {
                    day.workoutsCount > 0 -> "Workout Done"
                    day.isTrainingDayScheduled -> "Workout Planned"
                    else -> "Rest Day"
                },
                color = when {
                    day.workoutsCount > 0 -> NeonCyan
                    day.isTrainingDayScheduled -> MacroCoral
                    else -> TextSecondary
                },
            )
            StatusChip(
                text = if (day.weighInLogged) "Weighed In" else "No Weigh-In",
                color = if (day.weighInLogged) MacroAmber else TextMuted,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (day.foodLogged) {
                "Nutrition: ${day.kcal.roundToInt()} / ${targetKcal.roundToInt()} kcal · " +
                    "P ${day.proteinG.roundToInt()}/${targetProteinG.roundToInt()}g · " +
                    "C ${day.carbsG.roundToInt()}g · F ${day.fatG.roundToInt()}g"
            } else {
                "Nutrition: No food entries logged"
            },
            style = MaterialTheme.typography.bodyMedium.tabular(),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (day.workoutTitles.isNotEmpty()) {
                "Workouts: ${day.workoutTitles.joinToString(", ")}"
            } else if (day.isTrainingDayScheduled) {
                "Workouts: Scheduled training day (not logged yet)"
            } else {
                "Workouts: Scheduled rest day"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
        Spacer(Modifier.height(4.dp))
        val weightLine = if (day.scaleWeightKg != null) {
            val scale = UnitConverter.formatWeight(day.scaleWeightKg, weightUnit)
            val trend = day.trendWeightKg?.let { UnitConverter.formatWeight(it, weightUnit) } ?: "--"
            "Weight: $scale (EWMA trend $trend)"
        } else {
            "Weight: Not logged"
        }
        Text(weightLine, style = MaterialTheme.typography.bodyMedium.tabular(), color = TextSecondary)
    }
}

@Composable
private fun StatusChip(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
