package com.flekx.app.ui.today

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flekx.app.data.health.HealthConnectAvailability
import com.flekx.app.domain.engine.DashboardInsights
import com.flekx.app.domain.engine.HabitRowState
import com.flekx.app.domain.engine.MacroDisplayMode
import com.flekx.app.domain.engine.MonthConsistencySummary
import com.flekx.app.domain.engine.WeekDaySummary
import com.flekx.app.domain.engine.WeeklyChartMetric
import com.flekx.app.domain.engine.WeightPoint
import com.flekx.app.domain.model.UnitConverter
import com.flekx.app.domain.model.WeightUnit
import com.flekx.app.ui.theme.CyanTonal
import com.flekx.app.ui.theme.HabitViolet
import com.flekx.app.ui.theme.LimeTonal
import com.flekx.app.ui.theme.MacroAmber
import com.flekx.app.ui.theme.MacroCoral
import com.flekx.app.ui.theme.NeonCyan
import com.flekx.app.ui.theme.NeonLime
import com.flekx.app.ui.theme.OledBlack
import com.flekx.app.ui.theme.OnLime
import com.flekx.app.ui.theme.OrangeTonal
import com.flekx.app.ui.theme.OutlineSoft
import com.flekx.app.ui.theme.OutlineSubtle
import com.flekx.app.ui.theme.Surface1
import com.flekx.app.ui.theme.Surface2
import com.flekx.app.ui.theme.Surface3
import com.flekx.app.ui.theme.Surface4
import com.flekx.app.ui.theme.TextMuted
import com.flekx.app.ui.theme.TextPrimary
import com.flekx.app.ui.theme.TextSecondary
import com.flekx.app.ui.theme.VioletTonal
import com.flekx.app.ui.theme.WarnAmber
import com.flekx.app.ui.theme.WarnTonal
import com.flekx.app.ui.theme.tabular
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

private val ExpressiveCardShape = RoundedCornerShape(28.dp)
private val InnerTileShape = RoundedCornerShape(20.dp)

@Composable
fun ExpressiveChip(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick) else Modifier,
        ),
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(14.dp))
            }
            Text(
                text = text,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold).tabular(),
            )
        }
    }
}

@Composable
fun HeroSummaryCard(
    day: WeekDaySummary?,
    isToday: Boolean,
    macroMode: MacroDisplayMode,
    targetKcal: Double,
    targetProteinG: Double,
    targetCarbsG: Double,
    targetFatG: Double,
    onSelectMacroMode: (MacroDisplayMode) -> Unit,
    onStartWorkoutClick: (() -> Unit)?,
) {
    val kcal = day?.kcal ?: 0.0
    val protein = day?.proteinG ?: 0.0
    val carbs = day?.carbsG ?: 0.0
    val fat = day?.fatG ?: 0.0

    val leftKcal = (targetKcal - kcal).roundToInt()
    val overKcal = leftKcal < 0
    val pct = (kcal / targetKcal.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    val ringColor = if (kcal > targetKcal + 100.0) WarnAmber else NeonLime

    val bigValue = if (macroMode == MacroDisplayMode.EATEN) {
        "%,d".format(kcal.roundToInt())
    } else {
        if (overKcal) "+%,d".format(-leftKcal) else "%,d".format(leftKcal)
    }
    val smallLabel = if (macroMode == MacroDisplayMode.EATEN) {
        "of %,d kcal".format(targetKcal.roundToInt())
    } else {
        if (overKcal) "kcal over" else "kcal left"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ExpressiveCardShape)
            .background(Brush.verticalGradient(listOf(Surface2, Surface1)))
            .padding(20.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = (if (isToday) "Today · " else "") + (day?.formattedHeaderDate ?: "Today"),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = day?.splitLabel ?: "4-Day Split",
                        fontSize = 13.sp,
                        color = if (onStartWorkoutClick != null) NeonCyan else TextSecondary,
                        modifier = if (onStartWorkoutClick != null) {
                            Modifier.clickable(onClick = onStartWorkoutClick)
                        } else {
                            Modifier
                        },
                    )
                }

                // Segmented Eaten | Left control
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Surface3,
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        MacroDisplayMode.entries.forEach { mode ->
                            val selected = mode == macroMode
                            Box(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (selected) TextPrimary else Color.Transparent)
                                    .clickable { onSelectMacroMode(mode) }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = mode.label,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) OledBlack else TextSecondary,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                WavyCalorieRing(
                    progress = pct,
                    ringColor = ringColor,
                    bigValue = bigValue,
                    smallLabel = smallLabel,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HeroMacroBar("Protein", protein, targetProteinG, NeonCyan, macroMode)
                    HeroMacroBar("Carbs", carbs, targetCarbsG, MacroAmber, macroMode)
                    HeroMacroBar("Fat", fat, targetFatG, MacroCoral, macroMode)
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = OutlineSoft)
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val met = day?.targetsMet == true
                ExpressiveChip(
                    text = if (met) "All targets met" else if (day?.foodLogged == true) "Partly met" else "Not logged",
                    containerColor = if (met) LimeTonal else WarnTonal,
                    contentColor = if (met) NeonLime else WarnAmber,
                )
                val pLeft = (targetProteinG - protein).roundToInt()
                val caption = when {
                    day?.foodLogged != true -> "Tap + Log food to start today"
                    overKcal -> "%,d kcal over target".format(-leftKcal)
                    pLeft <= 0 -> "%,d kcal left · protein locked in".format(leftKcal)
                    else -> "%,d kcal left · %d g protein to go".format(leftKcal, pLeft)
                }
                Text(
                    text = caption,
                    fontSize = 13.sp,
                    color = TextSecondary,
                    style = TextStyle(fontSize = 13.sp).tabular(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HeroMacroBar(
    name: String,
    valueG: Double,
    targetG: Double,
    color: Color,
    mode: MacroDisplayMode,
) {
    val v = valueG.roundToInt()
    val t = targetG.roundToInt().coerceAtLeast(1)
    val diff = t - v
    val fillPct = (valueG / targetG.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(color),
                )
                Text(name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            }
            val rightLabel = if (mode == MacroDisplayMode.EATEN) {
                "$v / $t g"
            } else {
                if (diff >= 0) "$diff g left" else "+${-diff} g over"
            }
            Text(
                text = rightLabel,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = if (mode == MacroDisplayMode.LEFT && diff < 0) NeonLime else TextSecondary,
                style = TextStyle(fontSize = 13.sp).tabular(),
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(Surface4),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fillPct)
                    .height(8.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(color),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 2.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
fun NeonCoachCard(
    brief: String,
    onAskCoach: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ExpressiveCardShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        NeonCyan.copy(alpha = 0.10f),
                        NeonLime.copy(alpha = 0.05f),
                        Surface1,
                    ),
                ),
            )
            .background(Color.Transparent)
            .border(1.dp, NeonCyan.copy(alpha = 0.22f), ExpressiveCardShape)
            .padding(20.dp),
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "AI Coach",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = NeonCyan,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = brief,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                color = TextSecondary,
            )
            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = onAskCoach,
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
            ) {
                Text("Ask Coach", color = NeonCyan, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Spacer(Modifier.width(4.dp))
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun WeeklyIntakeCard(
    weekDays: List<WeekDaySummary>,
    selectedDayIndex: Int,
    metric: WeeklyChartMetric,
    targetKcal: Double,
    targetProteinG: Double,
    targetCarbsG: Double,
    targetFatG: Double,
    onSelectMetric: (WeeklyChartMetric) -> Unit,
    onSelectDay: (Int) -> Unit,
) {
    val loggedDays = weekDays.filter { it.foodLogged }
    val divisor = loggedDays.size.coerceAtLeast(1)
    val avgKcal = if (loggedDays.isNotEmpty()) (loggedDays.sumOf { it.kcal } / divisor).roundToInt() else 0
    val avgP = if (loggedDays.isNotEmpty()) (loggedDays.sumOf { it.proteinG } / divisor).roundToInt() else 0
    val avgC = if (loggedDays.isNotEmpty()) (loggedDays.sumOf { it.carbsG } / divisor).roundToInt() else 0
    val avgF = if (loggedDays.isNotEmpty()) (loggedDays.sumOf { it.fatG } / divisor).roundToInt() else 0

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ExpressiveCardShape,
        color = Surface1,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text("This week's intake", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Spacer(Modifier.height(3.dp))
            Text(
                text = if (loggedDays.isNotEmpty()) {
                    "Avg %,d kcal · %d P · %d C · %d F".format(avgKcal, avgP, avgC, avgF)
                } else {
                    "No meals logged in this week yet"
                },
                fontSize = 13.sp,
                color = TextSecondary,
                style = TextStyle(fontSize = 13.sp).tabular(),
            )

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WeeklyChartMetric.entries.forEach { item ->
                    val selected = item == metric
                    val dotColor = when (item) {
                        WeeklyChartMetric.ALL -> null
                        WeeklyChartMetric.KCAL -> NeonLime
                        WeeklyChartMetric.PROTEIN -> NeonCyan
                        WeeklyChartMetric.CARBS -> MacroAmber
                        WeeklyChartMetric.FAT -> MacroCoral
                    }
                    Surface(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectMetric(item) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) Surface4 else Color.Transparent,
                        border = if (selected) null else BorderStroke(1.dp, OutlineSubtle),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (dotColor != null) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(dotColor),
                                )
                            }
                            Text(
                                text = item.label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) TextPrimary else TextSecondary,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            WeeklyIntakeChart(
                days = weekDays,
                selectedDayIndex = selectedDayIndex,
                metric = metric,
                targetKcal = targetKcal,
                targetProteinG = targetProteinG,
                targetCarbsG = targetCarbsG,
                targetFatG = targetFatG,
                onSelectDay = onSelectDay,
            )

            Spacer(Modifier.height(12.dp))

            val sel = weekDays.getOrNull(selectedDayIndex)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ReadoutTile("Cal", "%,d".format((sel?.kcal ?: 0.0).roundToInt()), NeonLime, Modifier.weight(1f))
                ReadoutTile("Protein", "${(sel?.proteinG ?: 0.0).roundToInt()}g", NeonCyan, Modifier.weight(1f))
                ReadoutTile("Carbs", "${(sel?.carbsG ?: 0.0).roundToInt()}g", MacroAmber, Modifier.weight(1f))
                ReadoutTile("Fat", "${(sel?.fatG ?: 0.0).roundToInt()}g", MacroCoral, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ReadoutTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Surface2,
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(color),
                )
                Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = value,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold).tabular(),
            )
        }
    }
}

@Composable
fun InsightsCard(insights: DashboardInsights) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ExpressiveCardShape,
        color = Surface1,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Insights", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Spacer(Modifier.height(3.dp))
                    Text("Adaptive expenditure & adherence", fontSize = 13.sp, color = TextSecondary)
                }
                ExpressiveChip(
                    text = insights.confidenceLabel,
                    containerColor = Surface3,
                    contentColor = TextSecondary,
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Tile 1: Expenditure + sparkline
                Surface(
                    modifier = Modifier.weight(1f).height(126.dp),
                    shape = InnerTileShape,
                    color = Surface2,
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Expenditure", fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
                            val deltaStr = if (insights.tdeeDeltaKcal >= 0) "+${insights.tdeeDeltaKcal}" else "${insights.tdeeDeltaKcal}"
                            Text(deltaStr, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NeonLime)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "%,d".format(insights.tdeeKcal),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                style = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold).tabular(),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text("kcal", fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(bottom = 2.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        MiniExpenditureSparkline(values = insights.tdeeSparkline)
                    }
                }

                // Tile 2: Energy balance
                Surface(
                    modifier = Modifier.weight(1f).height(126.dp),
                    shape = InnerTileShape,
                    color = Surface2,
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Energy balance", fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
                            Text("7d", fontSize = 12.sp, color = TextMuted)
                        }
                        Spacer(Modifier.height(8.dp))
                        val balStr = if (insights.energyBalanceKcalPerDay >= 0) {
                            "+${insights.energyBalanceKcalPerDay}"
                        } else {
                            "−${abs(insights.energyBalanceKcalPerDay)}"
                        }
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = balStr,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                style = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold).tabular(),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text("kcal/d", fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(bottom = 2.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        val projStr = String.format("%+.2f lb/wk", insights.projectedLbPerWeek).replace("-", "−")
                        Text(
                            text = "Projected $projStr",
                            fontSize = 12.sp,
                            color = TextSecondary,
                            style = TextStyle(fontSize = 12.sp).tabular(),
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Tile 3: All targets met
                Surface(
                    modifier = Modifier.weight(1f).height(118.dp),
                    shape = InnerTileShape,
                    color = Surface2,
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("All targets met", fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "${insights.allMetCount}",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                style = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold).tabular(),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("of 7 days", fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(bottom = 2.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            insights.allMetFlags.forEach { met ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (met) NeonLime else Surface4),
                                )
                            }
                        }
                    }
                }

                // Tile 4: Trend rate
                Surface(
                    modifier = Modifier.weight(1f).height(118.dp),
                    shape = InnerTileShape,
                    color = Surface2,
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Trend rate", fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
                            Text("Live", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NeonLime)
                        }
                        Spacer(Modifier.height(8.dp))
                        val rateFormatted = String.format("%+.2f", insights.trendRateLbPerWeek).replace("-", "−")
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = rateFormatted,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                style = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold).tabular(),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text("lb/wk", fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(bottom = 2.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "Protein floor ${insights.proteinFloorPct}% met",
                            fontSize = 12.sp,
                            color = TextSecondary,
                            style = TextStyle(fontSize = 12.sp).tabular(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StepsActivityCard(
    weekDays: List<WeekDaySummary>,
    selectedDayIndex: Int,
    stepGoal: Int,
    healthConnect: HealthConnectUiState,
    onSelectDay: (Int) -> Unit,
    onRequestPermissions: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenSources: () -> Unit,
) {
    val selectedDay = weekDays.getOrNull(selectedDayIndex)
    val steps = selectedDay?.steps ?: 0
    val pct = ((steps.toDouble() / stepGoal.coerceAtLeast(1)) * 100.0).roundToInt()
    val activeKcal = (steps * 0.04).roundToInt()
    val miles = steps / 2150.0

    val subtitle = when {
        healthConnect.availability == HealthConnectAvailability.UNAVAILABLE ->
            "Health Connect unavailable on this device"
        healthConnect.availability == HealthConnectAvailability.PROVIDER_UPDATE_REQUIRED ->
            "Update Health Connect in Play Store"
        !healthConnect.hasPermissions -> "Not connected · tap Allow access"
        healthConnect.isSyncing -> "Syncing ${healthConnect.activeSourceLabel}…"
        healthConnect.lastSyncAt > 0L -> {
            val timeStr = Instant.ofEpochMilli(healthConnect.lastSyncAt)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("h:mm a"))
            "${healthConnect.activeSourceLabel} · $timeStr"
        }
        else -> "${healthConnect.activeSourceLabel} · Connected"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ExpressiveCardShape,
        color = Surface1,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Steps & activity", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Spacer(Modifier.height(3.dp))
                    Text(subtitle, fontSize = 13.sp, color = TextSecondary)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (healthConnect.hasPermissions) {
                        ExpressiveChip(
                            text = "Source",
                            containerColor = Surface3,
                            contentColor = TextSecondary,
                            onClick = onOpenSources,
                        )
                    }
                    ExpressiveChip(
                        text = if (healthConnect.hasPermissions) {
                            if (healthConnect.isSyncing) "Syncing" else "Synced"
                        } else {
                            "Connect"
                        },
                        leadingIcon = Icons.Rounded.Favorite,
                        containerColor = if (healthConnect.hasPermissions) LimeTonal else Surface3,
                        contentColor = if (healthConnect.hasPermissions) NeonLime else TextSecondary,
                        onClick = {
                            if (healthConnect.hasPermissions) onSyncNow() else onRequestPermissions()
                        },
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            if (healthConnect.hasPermissions) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "%,d".format(steps),
                                fontSize = 38.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                style = TextStyle(fontSize = 38.sp, fontWeight = FontWeight.Bold).tabular(),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "/ ${stepGoal / 1000}k",
                                fontSize = 14.sp,
                                color = TextSecondary,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = String.format("+%d active kcal · %.1f mi", activeKcal, miles),
                            fontSize = 13.sp,
                            color = TextSecondary,
                            style = TextStyle(fontSize = 13.sp).tabular(),
                        )
                    }
                    Text(
                        text = if (pct >= 100) "Goal hit" else "$pct%",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeonLime,
                    )
                }

                Spacer(Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Surface4),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(min(1f, pct / 100f))
                            .height(12.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(NeonLime),
                    )
                }

                Spacer(Modifier.height(16.dp))

                WeeklyStepsChart(
                    days = weekDays,
                    selectedDayIndex = selectedDayIndex,
                    stepGoal = stepGoal,
                    onSelectDay = onSelectDay,
                )

                val diagText = buildString {
                    if (!healthConnect.statusMessage.isNullOrBlank()) {
                        append(healthConnect.statusMessage)
                    } else if (healthConnect.todayTimeSpanLabel.isNotEmpty()) {
                        append("HC today: ${healthConnect.todayRecordsCount} records (${healthConnect.todayTimeSpanLabel})")
                    } else {
                        append("Tap Source to pick Google Health / Fitbit or disconnect")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = diagText,
                    fontSize = 11.5.sp,
                    color = if (healthConnect.statusMessage?.contains("fail", ignoreCase = true) == true ||
                        healthConnect.statusMessage?.contains("denied", ignoreCase = true) == true ||
                        healthConnect.statusMessage?.contains("required", ignoreCase = true) == true
                    ) WarnAmber else TextMuted,
                    modifier = Modifier.clickable(onClick = onOpenSources),
                )
            } else {
                Surface(
                    shape = InnerTileShape,
                    color = Surface2,
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Connect Fitbit through Health Connect",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Fitbit writes daily StepsRecord data to Health Connect on your Pixel 11 Pro Max. Allow Flekx to read it once and steps sync automatically, with no extra sign-in.",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = TextSecondary,
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = onRequestPermissions,
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonLime,
                                contentColor = OnLime,
                            ),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Allow access", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PushUpsActivityCard(
    weekDays: List<WeekDaySummary>,
    selectedDayIndex: Int,
    goalReps: Int = 100,
    onSelectDay: (Int) -> Unit,
    onOpenAiCounter: () -> Unit,
    onManualLogClick: () -> Unit,
    onDeleteEntry: (Long) -> Unit,
) {
    val selectedDay = weekDays.getOrNull(selectedDayIndex)
    val reps = selectedDay?.pushUpReps ?: 0
    val pct = ((reps.toDouble() / goalReps.coerceAtLeast(1)) * 100.0).roundToInt()
    val sets = selectedDay?.pushUpSets.orEmpty()
    val entries = selectedDay?.pushUpEntries.orEmpty()
    val subtitle = if (sets.isNotEmpty()) {
        "${sets.size} sets logged · ${selectedDay?.dayShort ?: "Today"}"
    } else {
        "Goal: 3 sets · $goalReps reps"
    }
    val breakdownText = if (sets.isNotEmpty()) {
        sets.mapIndexed { idx, r -> "S${idx + 1}: $r" }.joinToString(" · ")
    } else {
        "3 sets totaling $goalReps reps"
    }
    val progressColor = if (pct >= 100) NeonLime else NeonCyan
    val timeFormatter = DateTimeFormatter.ofPattern("h:mm a")

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ExpressiveCardShape,
        color = Surface1,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Push-ups", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Spacer(Modifier.height(3.dp))
                    Text(subtitle, fontSize = 13.sp, color = TextSecondary)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ExpressiveChip(
                        text = "+ Log",
                        containerColor = Surface3,
                        contentColor = TextPrimary,
                        onClick = onManualLogClick,
                    )
                    ExpressiveChip(
                        text = "AI Counter",
                        leadingIcon = Icons.Rounded.Videocam,
                        containerColor = LimeTonal,
                        contentColor = NeonLime,
                        onClick = onOpenAiCounter,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "%,d".format(reps),
                            fontSize = 38.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            style = TextStyle(fontSize = 38.sp, fontWeight = FontWeight.Bold).tabular(),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "/ $goalReps reps",
                            fontSize = 14.sp,
                            color = TextSecondary,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = breakdownText,
                        fontSize = 13.sp,
                        color = TextSecondary,
                        style = TextStyle(fontSize = 13.sp).tabular(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = if (pct >= 100) "Goal hit!" else "$pct%",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = progressColor,
                )
            }

            Spacer(Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(Surface4),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(min(1f, pct / 100f))
                        .height(12.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(progressColor),
                )
            }

            Spacer(Modifier.height(16.dp))

            WeeklyPushUpsChart(
                days = weekDays,
                selectedDayIndex = selectedDayIndex,
                goalReps = goalReps,
                onSelectDay = onSelectDay,
            )

            if (entries.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    entries.forEach { entry ->
                        val timeStr = Instant.ofEpochMilli(entry.timestampMs)
                            .atZone(ZoneId.systemDefault())
                            .format(timeFormatter)
                        val setsExpr = if (entry.setReps.size > 1) {
                            "${entry.setReps.joinToString(" + ")} = ${entry.totalReps}"
                        } else {
                            "${entry.totalReps} reps"
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = Surface2,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = setsExpr,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary,
                                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold).tabular(),
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "$timeStr · ${if (entry.isAiCounted) "AI Camera" else "Manual"}",
                                            fontSize = 11.5.sp,
                                            color = if (entry.isAiCounted) NeonCyan else TextSecondary,
                                        )
                                        if (entry.hasPhoto) {
                                            Icon(
                                                Icons.Rounded.CameraAlt,
                                                contentDescription = "Proof photo saved",
                                                tint = NeonLime,
                                                modifier = Modifier.size(13.dp),
                                            )
                                            Text(
                                                text = "Photo",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = NeonLime,
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteEntry(entry.sessionId) },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Delete push-up entry",
                                        tint = TextMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HabitsCard(
    habits: List<HabitRowState>,
    selectedDayShort: String,
    selectedDayIndex: Int,
    onToggleHabit: (String) -> Unit,
) {
    val doneCount = habits.count { it.isDoneOnSelectedDay }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ExpressiveCardShape,
        color = Surface1,
    ) {
        Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column {
                    Text("Habits", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Spacer(Modifier.height(3.dp))
                    Text("Tap to check off for $selectedDayShort", fontSize = 13.sp, color = TextSecondary)
                }
                ExpressiveChip(
                    text = "$doneCount / ${habits.size}",
                    containerColor = LimeTonal,
                    contentColor = NeonLime,
                )
            }

            Spacer(Modifier.height(8.dp))

            habits.forEachIndexed { idx, habit ->
                if (idx > 0) {
                    HorizontalDivider(color = OutlineSoft)
                }
                HabitRow(
                    habit = habit,
                    selectedDayIndex = selectedDayIndex,
                    onClick = { onToggleHabit(habit.id) },
                )
            }
        }
    }
}

@Composable
private fun HabitRow(
    habit: HabitRowState,
    selectedDayIndex: Int,
    onClick: () -> Unit,
) {
    val (icon, iconColor, iconBg) = when (habit.id) {
        "protein" -> Triple(Icons.Rounded.WaterDrop, NeonCyan, CyanTonal)
        "weighin" -> Triple(Icons.Rounded.MonitorWeight, NeonLime, LimeTonal)
        "steps" -> Triple(Icons.AutoMirrored.Rounded.DirectionsWalk, NeonLime, LimeTonal)
        "pushups" -> Triple(Icons.Rounded.FitnessCenter, NeonCyan, CyanTonal)
        "lift" -> Triple(Icons.Rounded.FitnessCenter, MacroAmber, OrangeTonal)
        "water" -> Triple(Icons.Rounded.WaterDrop, NeonCyan, CyanTonal)
        else -> Triple(Icons.Rounded.Bedtime, HabitViolet, VioletTonal)
    }

    val checkBg by animateColorAsState(
        targetValue = if (habit.isDoneOnSelectedDay) NeonLime else Color.Transparent,
        animationSpec = tween(220),
        label = "habit_check_bg",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(20.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = habit.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(5.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${habit.targetLabel} · ${habit.weekCount}/7",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    style = TextStyle(fontSize = 12.sp).tabular(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    habit.weekFlags.forEachIndexed { dayIdx, on ->
                        val isCur = dayIdx == selectedDayIndex
                        Box(
                            modifier = Modifier
                                .size(if (isCur) 9.dp else 7.dp)
                                .then(
                                    if (isCur) {
                                        Modifier
                                            .clip(CircleShape)
                                            .border(1.5.dp, NeonLime, CircleShape)
                                            .padding(1.5.dp)
                                    } else {
                                        Modifier
                                    },
                                )
                                .clip(CircleShape)
                                .background(if (on) TextSecondary else Surface4),
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(checkBg)
                .then(
                    if (habit.isDoneOnSelectedDay) {
                        Modifier
                    } else {
                        Modifier.border(2.dp, OutlineSubtle, CircleShape)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (habit.isDoneOnSelectedDay) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = "Completed",
                    tint = OnLime,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
fun WeightConsistencyCard(
    year: Int,
    unit: WeightUnit,
    latestTrendKg: Double?,
    latestScaleKg: Double?,
    sixWeekDeltaKg: Double?,
    weightChartPoints: List<WeightPoint>,
    months: List<MonthConsistencySummary>,
    selectedMonthIndex: Int,
    onSelectMonth: (Int) -> Unit,
    onLogWeightClick: () -> Unit,
) {
    val consistentCount = months.count { it.isConsistent }
    val deltaText = if (sixWeekDeltaKg != null) {
        val d = UnitConverter.toDisplayWeight(sixWeekDeltaKg, unit)
        String.format("%+.1f %s · 6 wk", d, unit.suffix).replace("-", "−")
    } else {
        "Log weigh-ins"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ExpressiveCardShape,
        color = Surface1,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Weight trend", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Spacer(Modifier.height(3.dp))
                    Text("Smoothed trend vs. daily scale", fontSize = 13.sp, color = TextSecondary)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ExpressiveChip(
                        text = deltaText,
                        containerColor = CyanTonal,
                        contentColor = NeonCyan,
                    )
                    ExpressiveChip(
                        text = "Weigh in",
                        leadingIcon = Icons.Rounded.Add,
                        containerColor = Surface3,
                        contentColor = TextPrimary,
                        onClick = onLogWeightClick,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // 3 Stat tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WeightStatTile(
                    label = "Trend",
                    value = latestTrendKg?.let {
                        String.format("%.1f %s", UnitConverter.toDisplayWeight(it, unit), unit.suffix)
                    } ?: "--",
                    dotColor = NeonCyan,
                    isHollow = false,
                    modifier = Modifier.weight(1f),
                )
                WeightStatTile(
                    label = "Scale",
                    value = latestScaleKg?.let {
                        String.format("%.1f %s", UnitConverter.toDisplayWeight(it, unit), unit.suffix)
                    } ?: "--",
                    dotColor = TextSecondary,
                    isHollow = true,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = Surface2,
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text("Goal pace", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = if (latestTrendKg != null) "On track" else "Waiting",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeonLime,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (weightChartPoints.size >= 2) {
                WeightTrendChart(points = weightChartPoints, unit = unit)
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Surface2,
                ) {
                    Text(
                        text = "Log at least 2 weigh-ins to plot your EWMA smoothed weight trend.",
                        fontSize = 13.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = OutlineSoft)
            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("$year weigh-in consistency", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text("Each dot is one week · 4 dots = consistent month", fontSize = 12.5.sp, color = TextSecondary)
                }
                ExpressiveChip(
                    text = "$consistentCount / 12",
                    containerColor = LimeTonal,
                    contentColor = NeonLime,
                )
            }

            Spacer(Modifier.height(12.dp))

            // 12 Month squares (6 columns x 2 rows), each with 2x2 weekly dots
            val rows = months.chunked(6)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { monthRow ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        monthRow.forEach { m ->
                            val isSelected = m.monthIndex0Based == selectedMonthIndex
                            MonthConsistencySquare(
                                summary = m,
                                isSelected = isSelected,
                                onClick = { onSelectMonth(m.monthIndex0Based) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            val selectedMonth = months.getOrNull(selectedMonthIndex)
            if (selectedMonth != null) {
                Spacer(Modifier.height(10.dp))
                AnimatedContent(targetState = selectedMonth, label = "month_detail") { m ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = Surface2,
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${m.fullName} ${m.year}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = if (m.isConsistent) {
                                        "Consistent · 4/4"
                                    } else {
                                        "${m.weeksLoggedCount}/4 weigh-ins"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (m.isConsistent) NeonLime else WarnAmber,
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            val avgStr = m.monthlyAvgWeightKg?.let {
                                String.format("%.1f %s", UnitConverter.toDisplayWeight(it, unit), unit.suffix)
                            } ?: "No weigh-ins"
                            Text(
                                text = "Monthly average $avgStr",
                                fontSize = 12.sp,
                                color = TextSecondary,
                                style = TextStyle(fontSize = 12.sp).tabular(),
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                m.weekWeightsKg.forEachIndexed { idx, wKg ->
                                    val logged = m.weekLoggedFlags.getOrElse(idx) { false }
                                    Surface(
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (logged) Surface3 else Color.Transparent,
                                        border = if (logged) null else BorderStroke(1.dp, OutlineSubtle),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 7.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Text("Wk ${idx + 1}", fontSize = 11.sp, color = TextMuted)
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = wKg?.let {
                                                    String.format("%.1f", UnitConverter.toDisplayWeight(it, unit))
                                                } ?: "Missed",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (logged) TextPrimary else TextMuted,
                                                style = TextStyle(fontSize = 12.sp).tabular(),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeightStatTile(
    label: String,
    value: String,
    dotColor: Color,
    isHollow: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Surface2,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .then(
                            if (isHollow) {
                                Modifier.border(1.5.dp, dotColor, CircleShape)
                            } else {
                                Modifier.background(dotColor)
                            },
                        ),
                )
                Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = value,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold).tabular(),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MonthConsistencySquare(
    summary: MonthConsistencySummary,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isFull = summary.isConsistent
    Surface(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) Surface3 else Surface2,
        border = if (isSelected) BorderStroke(2.dp, NeonLime) else null,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Text(
                text = summary.shortName,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isFull || isSelected) TextPrimary else TextSecondary,
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ConsistencyDot(logged = summary.weekLoggedFlags[0], isFullMonth = isFull)
                    ConsistencyDot(logged = summary.weekLoggedFlags[1], isFullMonth = isFull)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ConsistencyDot(logged = summary.weekLoggedFlags[2], isFullMonth = isFull)
                    ConsistencyDot(logged = summary.weekLoggedFlags[3], isFullMonth = isFull)
                }
            }
        }
    }
}

@Composable
private fun ConsistencyDot(logged: Boolean, isFullMonth: Boolean) {
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .then(
                when {
                    logged && isFullMonth -> Modifier.background(NeonLime)
                    logged -> Modifier.background(TextSecondary)
                    else -> Modifier.border(1.5.dp, TextMuted, CircleShape)
                },
            ),
    )
}
