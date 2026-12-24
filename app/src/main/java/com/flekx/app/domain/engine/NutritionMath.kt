package com.flekx.app.domain.engine

import com.flekx.app.data.local.model.GoalType
import com.flekx.app.domain.model.UnitConverter
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

data class MacroTotals(
    val kcal: Double = 0.0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    val fiberG: Double = 0.0,
) {
    operator fun plus(other: MacroTotals): MacroTotals = MacroTotals(
        kcal = kcal + other.kcal,
        proteinG = proteinG + other.proteinG,
        carbsG = carbsG + other.carbsG,
        fatG = fatG + other.fatG,
        fiberG = fiberG + other.fiberG,
    )
}

data class DailyEnergyPoint(
    val date: String,
    val intakeKcal: Double?,
    val trendWeightKg: Double?,
    val isPartialOrUntracked: Boolean = false,
)

object NutritionMath {
    const val KCAL_PER_KG_TISSUE = 7700.0
    private const val MAX_SINGLE_WINDOW_DELTA_KCAL = 400.0

    fun macrosForGrams(
        kcalPer100g: Double,
        proteinPer100g: Double,
        carbsPer100g: Double,
        fatPer100g: Double,
        fiberPer100g: Double,
        grams: Double,
    ): MacroTotals {
        val factor = grams / 100.0
        return MacroTotals(
            kcal = kcalPer100g * factor,
            proteinG = proteinPer100g * factor,
            carbsG = carbsPer100g * factor,
            fatG = fatPer100g * factor,
            fiberG = fiberPer100g * factor,
        )
    }

    /**
     * Computes Exponentially Weighted Moving Average (EWMA) trend weights from sparse or daily
     * scale weigh-ins. Handles multi-day gaps cleanly by compounding decay across skipped days.
     */
    fun computeEwmaTrendWeights(
        dailyScaleWeightsKg: List<Pair<String, Double>>,
        alpha: Double = 0.12,
    ): Map<String, Double> {
        if (dailyScaleWeightsKg.isEmpty()) return emptyMap()
        val sorted = dailyScaleWeightsKg.sortedBy { it.first }
        val result = linkedMapOf<String, Double>()

        var prevDate = LocalDate.parse(sorted.first().first)
        var currentTrend = sorted.first().second
        result[sorted.first().first] = currentTrend

        for (i in 1 until sorted.size) {
            val (dateStr, scaleKg) = sorted[i]
            val date = LocalDate.parse(dateStr)
            val daysElapsed = max(1L, ChronoUnit.DAYS.between(prevDate, date))
            // Effective smoothing increases smoothly if weigh-ins were missed for a few days.
            val effectiveAlpha = 1.0 - (1.0 - alpha).pow(daysElapsed.toDouble())
            currentTrend += effectiveAlpha * (scaleKg - currentTrend)
            result[dateStr] = currentTrend
            prevDate = date
        }

        return result
    }

    /**
     * MacroFactor-style rolling energy balance TDEE estimator.
     * Skips partial/untracked days, blends smoothly with [priorTdeeKcal] when fewer than 14
     * tracked days are present, and clamps single-window swings to ±400 kcal.
     */
    fun estimateDynamicTdee(
        points: List<DailyEnergyPoint>,
        priorTdeeKcal: Double,
        minLoggedDays: Int = 7,
    ): Double {
        val sorted = points.sortedBy { it.date }
        val validIntakeDays = sorted.filter {
            !it.isPartialOrUntracked && it.intakeKcal != null && it.intakeKcal > 0.0
        }
        val trendPoints = sorted.filter { it.trendWeightKg != null }

        if (validIntakeDays.size < minLoggedDays || trendPoints.size < 2) {
            return priorTdeeKcal
        }

        val firstTrend = trendPoints.first()
        val lastTrend = trendPoints.last()
        val deltaDays = ChronoUnit.DAYS.between(
            LocalDate.parse(firstTrend.date),
            LocalDate.parse(lastTrend.date),
        )
        if (deltaDays < 5) {
            return priorTdeeKcal
        }

        val meanIntake = validIntakeDays.mapNotNull { it.intakeKcal }.average()
        val deltaTrendKg = lastTrend.trendWeightKg!! - firstTrend.trendWeightKg!!
        val observedTdee = meanIntake - ((deltaTrendKg * KCAL_PER_KG_TISSUE) / deltaDays.toDouble())

        val confidenceWeight = min(1.0, validIntakeDays.size / 14.0)
        val blended = priorTdeeKcal + confidenceWeight * (observedTdee - priorTdeeKcal)

        return blended.coerceIn(
            priorTdeeKcal - MAX_SINGLE_WINDOW_DELTA_KCAL,
            priorTdeeKcal + MAX_SINGLE_WINDOW_DELTA_KCAL,
        )
    }

    /**
     * Calculates daily macro targets from estimated TDEE, bodyweight, goal type, and weekly rate.
     * Anchors protein at 2.0 g/kg, enforces a 0.7 g/kg fat floor, and assigns remaining kcal to carbs.
     */
    fun calculateMacroTargets(
        estimatedTdeeKcal: Double,
        bodyweightKg: Double,
        goalType: GoalType,
        weeklyRatePct: Double,
    ): MacroTotals {
        val safeWeightKg = max(40.0, bodyweightKg)
        val absRatePct = kotlin.math.abs(weeklyRatePct)
        val weeklyDeltaKg = safeWeightKg * (absRatePct / 100.0)
        val dailyKcalAdjustment = when (goalType) {
            GoalType.CUT -> -(weeklyDeltaKg * KCAL_PER_KG_TISSUE) / 7.0
            GoalType.LEAN_BULK -> (weeklyDeltaKg * KCAL_PER_KG_TISSUE) / 7.0
            GoalType.MAINTAIN, GoalType.RECOMP -> 0.0
        }

        val targetKcal = max(1200.0, estimatedTdeeKcal + dailyKcalAdjustment)
        val proteinG = (safeWeightKg * 2.0).roundToInt().toDouble()
        val fatFloorG = (safeWeightKg * 0.7).roundToInt().toDouble()

        val proteinKcal = proteinG * 4.0
        val minFatKcal = fatFloorG * 9.0
        val remainingForFatAndCarbs = max(0.0, targetKcal - proteinKcal)

        val actualFatG: Double
        val actualCarbsG: Double
        if (remainingForFatAndCarbs <= minFatKcal) {
            actualFatG = (remainingForFatAndCarbs / 9.0).roundToInt().toDouble()
            actualCarbsG = 0.0
        } else {
            // Allocate ~25% of total calories to fat when above the floor, leaving carbs ample for lifting.
            val targetFatG = max(fatFloorG, (targetKcal * 0.25) / 9.0).roundToInt().toDouble()
            val clampedFatG = min(targetFatG, (remainingForFatAndCarbs / 9.0))
            actualFatG = clampedFatG.roundToInt().toDouble()
            val remainingCarbKcal = max(0.0, targetKcal - proteinKcal - (actualFatG * 9.0))
            actualCarbsG = (remainingCarbKcal / 4.0).roundToInt().toDouble()
        }

        val roundedKcal = (proteinG * 4.0 + actualCarbsG * 4.0 + actualFatG * 9.0).roundToInt().toDouble()
        val fiberTarget = max(25.0, (roundedKcal / 1000.0) * 14.0).roundToInt().toDouble()

        return MacroTotals(
            kcal = roundedKcal,
            proteinG = proteinG,
            carbsG = actualCarbsG,
            fatG = actualFatG,
            fiberG = fiberTarget,
        )
    }

    fun initialPriorTdeeKcal(bodyweightKg: Double): Double {
        val bwLb = UnitConverter.kgToLb(bodyweightKg)
        return (bwLb * 14.5).roundToInt().toDouble().coerceIn(1600.0, 4200.0)
    }
}
