package com.flekx.app.ui.today

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flekx.app.domain.engine.WeekDaySummary
import com.flekx.app.domain.engine.WeeklyChartMetric
import com.flekx.app.domain.engine.WeightPoint
import com.flekx.app.domain.model.UnitConverter
import com.flekx.app.domain.model.WeightUnit
import com.flekx.app.ui.theme.MacroAmber
import com.flekx.app.ui.theme.MacroCoral
import com.flekx.app.ui.theme.NeonCyan
import com.flekx.app.ui.theme.NeonLime
import com.flekx.app.ui.theme.OledBlack
import com.flekx.app.ui.theme.OutlineSoft
import com.flekx.app.ui.theme.Surface1
import com.flekx.app.ui.theme.Surface4
import com.flekx.app.ui.theme.TextMuted
import com.flekx.app.ui.theme.TextPrimary
import com.flekx.app.ui.theme.TextSecondary
import com.flekx.app.ui.theme.WarnAmber
import com.flekx.app.ui.theme.tabular
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Material 3 Expressive wavy progress ring matching `flekx_dashboard_pixel11.html`.
 */
@Composable
fun WavyCalorieRing(
    progress: Float,
    ringColor: Color,
    bigValue: String,
    smallLabel: String,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "calorie_ring_sweep",
    )

    Box(
        modifier = modifier.size(132.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val baseRadius = size.minDimension * 0.424f // ~56/132
            val waveAmplitude = 1.7.dp.toPx()
            val waves = 18f

            drawCircle(
                color = Surface4,
                radius = baseRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 5.dp.toPx()),
            )

            if (animatedProgress > 0.005f) {
                val totalAngle = (2.0 * PI * min(animatedProgress, 0.999f)).toFloat()
                val steps = max(12, (240f * animatedProgress).roundToInt())
                val path = Path()
                for (i in 0..steps) {
                    val theta = (totalAngle * i) / steps.toFloat()
                    val r = baseRadius + waveAmplitude * sin(theta * waves)
                    val angle = theta - (PI / 2.0).toFloat()
                    val px = cx + r * cos(angle)
                    val py = cy + r * sin(angle)
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(
                    path = path,
                    color = ringColor,
                    style = Stroke(
                        width = 6.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = bigValue,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold).tabular(),
            )
            Text(
                text = smallLabel,
                fontSize = 11.5.sp,
                color = TextSecondary,
                style = TextStyle(fontSize = 11.5.sp).tabular(),
            )
        }
    }
}

@Composable
fun WeeklyIntakeChart(
    days: List<WeekDaySummary>,
    selectedDayIndex: Int,
    metric: WeeklyChartMetric,
    targetKcal: Double,
    targetProteinG: Double,
    targetCarbsG: Double,
    targetFatG: Double,
    onSelectDay: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (days.isEmpty()) return
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(196.dp)
            .pointerInput(days.size) {
                detectTapGestures { offset ->
                    val padLeft = 40.dp.toPx()
                    val plotW = (size.width - padLeft - 6.dp.toPx()).coerceAtLeast(1f)
                    val colW = plotW / days.size.coerceAtLeast(1)
                    val idx = ((offset.x - padLeft) / colW).toInt().coerceIn(0, days.lastIndex)
                    onSelectDay(idx)
                }
            },
    ) {
        val padL = 40.dp.toPx()
        val padR = 6.dp.toPx()
        val padT = 30.dp.toPx()
        val padB = 26.dp.toPx()
        val plotW = (size.width - padL - padR).coerceAtLeast(1f)
        val plotH = (size.height - padT - padB).coerceAtLeast(1f)
        val colW = plotW / days.size
        val barW = min(28.dp.toPx(), colW * 0.62f)
        val gap = 2.dp.toPx()

        val targetVal: Float
        val maxVal: Float
        when (metric) {
            WeeklyChartMetric.ALL, WeeklyChartMetric.KCAL -> {
                targetVal = targetKcal.toFloat().coerceAtLeast(1f)
                val maxDay = days.maxOfOrNull { it.kcal.toFloat() } ?: 0f
                maxVal = max(targetVal * 1.26f, maxDay * 1.12f).coerceAtLeast(2800f)
            }
            WeeklyChartMetric.PROTEIN -> {
                targetVal = targetProteinG.toFloat().coerceAtLeast(1f)
                val maxDay = days.maxOfOrNull { it.proteinG.toFloat() } ?: 0f
                maxVal = max(targetVal * 1.28f, maxDay * 1.12f).coerceAtLeast(220f)
            }
            WeeklyChartMetric.CARBS -> {
                targetVal = targetCarbsG.toFloat().coerceAtLeast(1f)
                val maxDay = days.maxOfOrNull { it.carbsG.toFloat() } ?: 0f
                maxVal = max(targetVal * 1.28f, maxDay * 1.12f).coerceAtLeast(300f)
            }
            WeeklyChartMetric.FAT -> {
                targetVal = targetFatG.toFloat().coerceAtLeast(1f)
                val maxDay = days.maxOfOrNull { it.fatG.toFloat() } ?: 0f
                maxVal = max(targetVal * 1.32f, maxDay * 1.12f).coerceAtLeast(95f)
            }
        }

        // Baseline
        val baselineY = padT + plotH
        drawLine(
            color = OutlineSoft,
            start = Offset(padL, baselineY),
            end = Offset(size.width - padR, baselineY),
            strokeWidth = 1.dp.toPx(),
        )
        val zeroLayout = textMeasurer.measure(
            "0",
            style = TextStyle(color = TextMuted, fontSize = 11.sp),
        )
        drawText(
            zeroLayout,
            topLeft = Offset(padL - zeroLayout.size.width - 8.dp.toPx(), baselineY - zeroLayout.size.height / 2f),
        )

        var selectedPillCenterX = 0f
        var selectedPillTopY = baselineY
        var selectedPillText = ""

        days.forEachIndexed { idx, day ->
            val cx = padL + colW * idx + colW / 2f
            val x = cx - barW / 2f
            val isSelected = idx == selectedDayIndex
            val alpha = if (isSelected) 1f else 0.50f

            val topY: Float
            if (metric == WeeklyChartMetric.ALL) {
                val pKcal = (day.proteinG * 4.0).toFloat()
                val cKcal = (day.carbsG * 4.0).toFloat()
                val fKcal = (day.fatG * 9.0).toFloat()
                val totMacroKcal = pKcal + cKcal + fKcal
                if (totMacroKcal > 1f) {
                    val h = (min(maxVal, totMacroKcal) / maxVal) * plotH
                    topY = baselineY - h
                    val clip = Path().apply {
                        addRoundRect(
                            RoundRect(
                                rect = Rect(x, topY, x + barW, baselineY),
                                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                            ),
                        )
                    }
                    clipPath(clip) {
                        drawRect(color = Surface4.copy(alpha = alpha), topLeft = Offset(x, topY), size = Size(barW, h))
                        var curBottom = baselineY
                        val segments = listOf(fKcal to MacroCoral, cKcal to MacroAmber, pKcal to NeonCyan)
                        segments.forEachIndexed { segIdx, (segVal, segColor) ->
                            val segH = (segVal / totMacroKcal) * h
                            val drawH = (segH - if (segIdx < 2) gap else 0f).coerceAtLeast(0f)
                            drawRect(
                                color = segColor.copy(alpha = alpha),
                                topLeft = Offset(x, curBottom - segH),
                                size = Size(barW, drawH),
                            )
                            curBottom -= segH
                        }
                    }
                } else {
                    topY = baselineY - 4.dp.toPx()
                    drawRoundRect(
                        color = Surface4.copy(alpha = alpha),
                        topLeft = Offset(x, topY),
                        size = Size(barW, 4.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    )
                }
            } else {
                val (v, barColor) = when (metric) {
                    WeeklyChartMetric.KCAL -> day.kcal.toFloat() to NeonLime
                    WeeklyChartMetric.PROTEIN -> day.proteinG.toFloat() to NeonCyan
                    WeeklyChartMetric.CARBS -> day.carbsG.toFloat() to MacroAmber
                    WeeklyChartMetric.FAT -> day.fatG.toFloat() to MacroCoral
                    WeeklyChartMetric.ALL -> 0f to NeonLime
                }
                val h = ((min(maxVal, v) / maxVal) * plotH).coerceAtLeast(if (v > 0f) 4.dp.toPx() else 3.dp.toPx())
                topY = baselineY - h
                drawRoundRect(
                    color = (if (v > 0f) barColor else Surface4).copy(alpha = alpha),
                    topLeft = Offset(x, topY),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                )
            }

            if (isSelected) {
                selectedPillCenterX = cx
                selectedPillTopY = topY
                selectedPillText = when (metric) {
                    WeeklyChartMetric.ALL, WeeklyChartMetric.KCAL -> "%,d".format(day.kcal.roundToInt())
                    WeeklyChartMetric.PROTEIN -> "${day.proteinG.roundToInt()}g"
                    WeeklyChartMetric.CARBS -> "${day.carbsG.roundToInt()}g"
                    WeeklyChartMetric.FAT -> "${day.fatG.roundToInt()}g"
                }
            }

            val dayLayout = textMeasurer.measure(
                day.dayInitial,
                style = TextStyle(
                    color = if (isSelected) TextPrimary else TextMuted,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                ),
            )
            drawText(
                dayLayout,
                topLeft = Offset(cx - dayLayout.size.width / 2f, size.height - dayLayout.size.height - 2.dp.toPx()),
            )
        }

        // Goal dashed line
        val targetY = padT + plotH * (1f - min(1f, targetVal / maxVal))
        drawLine(
            color = NeonLime.copy(alpha = 0.9f),
            start = Offset(padL, targetY),
            end = Offset(size.width - padR, targetY),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
        )
        val goalStr = if (targetVal >= 1000f) String.format("%.1fk", targetVal / 1000f) else "${targetVal.roundToInt()}g"
        val goalLayout = textMeasurer.measure(
            goalStr,
            style = TextStyle(color = NeonLime, fontSize = 11.sp, fontWeight = FontWeight.Bold),
        )
        drawText(
            goalLayout,
            topLeft = Offset(padL - goalLayout.size.width - 8.dp.toPx(), targetY - goalLayout.size.height / 2f),
        )

        // Floating pill above selected bar
        if (selectedPillText.isNotEmpty()) {
            val pillTextLayout = textMeasurer.measure(
                selectedPillText,
                style = TextStyle(color = OledBlack, fontSize = 11.5.sp, fontWeight = FontWeight.Bold).tabular(),
            )
            val pillW = pillTextLayout.size.width + 14.dp.toPx()
            val pillH = 20.dp.toPx()
            val pillX = (selectedPillCenterX - pillW / 2f).coerceIn(padL, size.width - padR - pillW)
            val pillY = (selectedPillTopY - pillH - 6.dp.toPx()).coerceAtLeast(2.dp.toPx())
            drawRoundRect(
                color = TextPrimary,
                topLeft = Offset(pillX, pillY),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillH / 2f, pillH / 2f),
            )
            drawText(
                pillTextLayout,
                topLeft = Offset(
                    pillX + (pillW - pillTextLayout.size.width) / 2f,
                    pillY + (pillH - pillTextLayout.size.height) / 2f,
                ),
            )
        }
    }
}

@Composable
fun WeeklyStepsChart(
    days: List<WeekDaySummary>,
    selectedDayIndex: Int,
    stepGoal: Int,
    onSelectDay: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (days.isEmpty()) return
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .pointerInput(days.size) {
                detectTapGestures { offset ->
                    val colW = size.width / days.size.coerceAtLeast(1).toFloat()
                    val idx = (offset.x / colW).toInt().coerceIn(0, days.lastIndex)
                    onSelectDay(idx)
                }
            },
    ) {
        val pt = 14.dp.toPx()
        val pb = 22.dp.toPx()
        val ph = (size.height - pt - pb).coerceAtLeast(1f)
        val cw = size.width / days.size
        val bw = min(30.dp.toPx(), cw * 0.62f)
        val maxSteps = max(stepGoal * 1.25f, (days.maxOfOrNull { it.steps } ?: 0) * 1.1f).coerceAtLeast(12_000f)

        days.forEachIndexed { idx, d ->
            val cx = cw * idx + cw / 2f
            val h = max(6.dp.toPx(), (d.steps.toFloat() / maxSteps) * ph)
            val topY = pt + ph - h
            val isSel = idx == selectedDayIndex
            val hit = d.steps >= stepGoal

            drawRoundRect(
                color = if (hit) NeonLime else Surface4,
                topLeft = Offset(cx - bw / 2f, topY),
                size = Size(bw, h),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
            )
            if (isSel) {
                drawRoundRect(
                    color = TextPrimary,
                    topLeft = Offset(cx - bw / 2f, topY),
                    size = Size(bw, h),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }

            val dayLayout = textMeasurer.measure(
                d.dayInitial,
                style = TextStyle(
                    color = if (isSel) TextPrimary else TextMuted,
                    fontSize = 12.sp,
                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                ),
            )
            drawText(
                dayLayout,
                topLeft = Offset(cx - dayLayout.size.width / 2f, size.height - dayLayout.size.height - 2.dp.toPx()),
            )
        }

        val gy = pt + ph * (1f - min(1f, stepGoal.toFloat() / maxSteps))
        drawLine(
            color = TextMuted,
            start = Offset(0f, gy),
            end = Offset(size.width, gy),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 10f)),
        )
        val avg = days.map { it.steps }.average().roundToInt()
        val goalLabel = "${stepGoal / 1000}k goal · avg %,d".format(avg)
        val labelLayout = textMeasurer.measure(
            goalLabel,
            style = TextStyle(color = TextSecondary, fontSize = 11.sp).tabular(),
        )
        drawText(
            labelLayout,
            topLeft = Offset(size.width - labelLayout.size.width, (gy - labelLayout.size.height - 3.dp.toPx()).coerceAtLeast(0f)),
        )
    }
}

@Composable
fun WeeklyPushUpsChart(
    days: List<WeekDaySummary>,
    selectedDayIndex: Int,
    goalReps: Int = 100,
    onSelectDay: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (days.isEmpty()) return
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .pointerInput(days.size) {
                detectTapGestures { offset ->
                    val colW = size.width / days.size.coerceAtLeast(1).toFloat()
                    val idx = (offset.x / colW).toInt().coerceIn(0, days.lastIndex)
                    onSelectDay(idx)
                }
            },
    ) {
        val pt = 14.dp.toPx()
        val pb = 22.dp.toPx()
        val ph = (size.height - pt - pb).coerceAtLeast(1f)
        val cw = size.width / days.size
        val bw = min(30.dp.toPx(), cw * 0.62f)
        val maxReps = max(goalReps * 1.25f, (days.maxOfOrNull { it.pushUpReps } ?: 0) * 1.1f).coerceAtLeast(120f)

        days.forEachIndexed { idx, d ->
            val cx = cw * idx + cw / 2f
            val h = max(6.dp.toPx(), (d.pushUpReps.toFloat() / maxReps) * ph)
            val topY = pt + ph - h
            val isSel = idx == selectedDayIndex
            val hit = d.pushUpReps >= goalReps
            val barColor = when {
                hit -> NeonLime
                d.pushUpReps > 0 -> NeonCyan
                else -> Surface4
            }

            drawRoundRect(
                color = barColor,
                topLeft = Offset(cx - bw / 2f, topY),
                size = Size(bw, h),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
            )
            if (isSel) {
                drawRoundRect(
                    color = TextPrimary,
                    topLeft = Offset(cx - bw / 2f, topY),
                    size = Size(bw, h),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }

            val dayLayout = textMeasurer.measure(
                d.dayInitial,
                style = TextStyle(
                    color = if (isSel) TextPrimary else TextMuted,
                    fontSize = 12.sp,
                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                ),
            )
            drawText(
                dayLayout,
                topLeft = Offset(cx - dayLayout.size.width / 2f, size.height - dayLayout.size.height - 2.dp.toPx()),
            )
        }

        val gy = pt + ph * (1f - min(1f, goalReps.toFloat() / maxReps))
        drawLine(
            color = TextMuted,
            start = Offset(0f, gy),
            end = Offset(size.width, gy),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 10f)),
        )
        val avg = days.map { it.pushUpReps }.average().roundToInt()
        val goalLabel = "$goalReps goal · avg $avg"
        val labelLayout = textMeasurer.measure(
            goalLabel,
            style = TextStyle(color = TextSecondary, fontSize = 11.sp).tabular(),
        )
        drawText(
            labelLayout,
            topLeft = Offset(size.width - labelLayout.size.width, (gy - labelLayout.size.height - 3.dp.toPx()).coerceAtLeast(0f)),
        )
    }
}

@Composable
fun WeightTrendChart(
    points: List<WeightPoint>,
    unit: WeightUnit,
    modifier: Modifier = Modifier,
) {
    if (points.size < 2) return
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(150.dp),
    ) {
        val pl = 38.dp.toPx()
        val pr = 10.dp.toPx()
        val pt = 14.dp.toPx()
        val pb = 24.dp.toPx()
        val pw = (size.width - pl - pr).coerceAtLeast(1f)
        val ph = (size.height - pt - pb).coerceAtLeast(1f)

        val displayPoints = points.map { p ->
            val tDisp = UnitConverter.toDisplayWeight(p.trendKg, unit)
            val sDisp = p.scaleKg?.let { UnitConverter.toDisplayWeight(it, unit) }
            Triple(p.label, tDisp, sDisp)
        }

        val allVals = displayPoints.flatMap { listOfNotNull(it.second, it.third) }
        val minVal = (allVals.minOrNull() ?: 150.0) - 1.2
        val maxVal = (allVals.maxOrNull() ?: 200.0) + 1.2
        val span = (maxVal - minVal).coerceAtLeast(2.0)

        fun mapX(i: Int): Float = pl + (pw * i) / (displayPoints.size - 1).coerceAtLeast(1)
        fun mapY(v: Double): Float = pt + ph * (1f - ((v - minVal) / span).toFloat())

        val ticks = listOf(minVal + span * 0.15, minVal + span * 0.5, maxVal - span * 0.15)
        ticks.forEach { tick ->
            val y = mapY(tick)
            drawLine(
                color = OutlineSoft,
                start = Offset(pl, y),
                end = Offset(size.width - pr, y),
                strokeWidth = 1.dp.toPx(),
            )
            val tickLayout = textMeasurer.measure(
                String.format("%.0f", tick),
                style = TextStyle(color = TextMuted, fontSize = 11.sp).tabular(),
            )
            drawText(
                tickLayout,
                topLeft = Offset(pl - tickLayout.size.width - 6.dp.toPx(), y - tickLayout.size.height / 2f),
            )
        }

        val pts = displayPoints.mapIndexed { idx, (_, tDisp, _) -> Offset(mapX(idx), mapY(tDisp)) }
        val curve = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            for (i in 0 until pts.lastIndex) {
                val p0 = pts.getOrElse(i - 1) { pts[i] }
                val p1 = pts[i]
                val p2 = pts[i + 1]
                val p3 = pts.getOrElse(i + 2) { p2 }
                cubicTo(
                    p1.x + (p2.x - p0.x) / 6f,
                    p1.y + (p2.y - p0.y) / 6f,
                    p2.x - (p3.x - p1.x) / 6f,
                    p2.y - (p3.y - p1.y) / 6f,
                    p2.x,
                    p2.y,
                )
            }
        }

        val fillPath = Path().apply {
            addPath(curve)
            lineTo(pts.last().x, pt + ph)
            lineTo(pts.first().x, pt + ph)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(NeonCyan.copy(alpha = 0.28f), Color.Transparent),
                startY = pt,
                endY = pt + ph,
            ),
        )
        drawPath(
            path = curve,
            color = NeonCyan,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
        )

        displayPoints.forEachIndexed { idx, (label, _, sDisp) ->
            val x = mapX(idx)
            if (sDisp != null) {
                val sy = mapY(sDisp)
                drawCircle(color = Surface1, radius = 3.6.dp.toPx(), center = Offset(x, sy))
                drawCircle(
                    color = TextSecondary,
                    radius = 3.6.dp.toPx(),
                    center = Offset(x, sy),
                    style = Stroke(width = 1.6.dp.toPx()),
                )
            }
            val showLabel = idx == 0 || idx == displayPoints.lastIndex ||
                (displayPoints.size <= 7 && idx % 2 == 0) ||
                (displayPoints.size > 7 && idx == displayPoints.size / 2)
            if (showLabel) {
                val lblLayout = textMeasurer.measure(
                    label,
                    style = TextStyle(color = TextMuted, fontSize = 11.sp),
                )
                val lx = when (idx) {
                    0 -> x
                    displayPoints.lastIndex -> x - lblLayout.size.width
                    else -> x - lblLayout.size.width / 2f
                }
                drawText(lblLayout, topLeft = Offset(lx, size.height - lblLayout.size.height - 2.dp.toPx()))
            }
        }

        // Glow halo on latest trend point
        val last = pts.last()
        drawCircle(color = NeonCyan.copy(alpha = 0.22f), radius = 9.dp.toPx(), center = last)
        drawCircle(color = NeonCyan, radius = 5.dp.toPx(), center = last)
        drawCircle(color = Surface1, radius = 5.dp.toPx(), center = last, style = Stroke(width = 2.dp.toPx()))
    }
}

@Composable
fun MiniExpenditureSparkline(
    values: List<Double>,
    modifier: Modifier = Modifier,
) {
    if (values.size < 2) return
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(30.dp),
    ) {
        val minV = values.minOrNull() ?: 0.0
        val maxV = values.maxOrNull() ?: 1.0
        val span = (maxV - minV).coerceAtLeast(10.0)
        val pad = 4.dp.toPx()
        val pw = (size.width - pad * 2).coerceAtLeast(1f)
        val ph = (size.height - pad * 2).coerceAtLeast(1f)

        val pts = values.mapIndexed { idx, v ->
            val x = pad + (pw * idx) / (values.size - 1)
            val y = pad + ph * (1f - ((v - minV) / span).toFloat())
            Offset(x, y)
        }

        val line = Path().apply {
            pts.forEachIndexed { idx, o ->
                if (idx == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y)
            }
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(pts.last().x, size.height)
            lineTo(pts.first().x, size.height)
            close()
        }
        drawPath(
            path = fill,
            brush = Brush.verticalGradient(
                colors = listOf(NeonLime.copy(alpha = 0.35f), Color.Transparent),
            ),
        )
        drawPath(
            path = line,
            color = NeonLime,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(color = NeonLime, radius = 3.2.dp.toPx(), center = pts.last())
    }
}
