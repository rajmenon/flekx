package com.flekx.app

import com.flekx.app.data.local.model.GoalType
import com.flekx.app.domain.engine.DailyEnergyPoint
import com.flekx.app.domain.engine.NutritionMath
import com.flekx.app.domain.model.UnitConverter
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NutritionMathTest {
    @Test
    fun `macrosForGrams scales linearly from per-100g values`() {
        val totals = NutritionMath.macrosForGrams(
            kcalPer100g = 165.0,
            proteinPer100g = 31.0,
            carbsPer100g = 0.0,
            fatPer100g = 3.6,
            fiberPer100g = 0.0,
            grams = 200.0,
        )
        assertEquals(330.0, totals.kcal, 0.01)
        assertEquals(62.0, totals.proteinG, 0.01)
        assertEquals(7.2, totals.fatG, 0.01)
    }

    @Test
    fun `computeEwmaTrendWeights damps a single-day 4 lb water spike`() {
        val start = LocalDate.of(2026, 11, 1)
        val baseKg = UnitConverter.lbToKg(180.0)
        val spikeKg = UnitConverter.lbToKg(184.0)

        val entries = (0 until 7).map { day ->
            val date = start.plusDays(day.toLong()).toString()
            val weight = if (day == 4) spikeKg else baseKg
            date to weight
        }

        val trends = NutritionMath.computeEwmaTrendWeights(entries, alpha = 0.12)
        val spikeDayTrendLb = UnitConverter.kgToLb(trends[start.plusDays(4).toString()]!!)

        // Trend should stay well below the +4 lb transient spike
        assertTrue("Expected damped trend < 181.0 lb, was $spikeDayTrendLb", spikeDayTrendLb < 181.0)
        assertTrue("Expected damped trend > 180.0 lb, was $spikeDayTrendLb", spikeDayTrendLb > 180.0)
    }

    @Test
    fun `estimateDynamicTdee converges near true TDEE across 14-day cut with skipped days`() {
        // True TDEE = 2600 kcal, eating 2100 kcal/day -> ~500 kcal/day deficit
        val start = LocalDate.of(2026, 11, 1)
        val dailyLossKg = 500.0 / NutritionMath.KCAL_PER_KG_TISSUE
        val startKg = UnitConverter.lbToKg(190.0)

        val points = (0 until 15).map { day ->
            val date = start.plusDays(day.toLong()).toString()
            val trendKg = startKg - (dailyLossKg * day)
            val isUntracked = day == 5 || day == 11
            DailyEnergyPoint(
                date = date,
                intakeKcal = if (isUntracked) null else 2100.0,
                trendWeightKg = trendKg,
                isPartialOrUntracked = isUntracked,
            )
        }

        // Prior started slightly low at 2400; with 13 valid days out of 14 it should move strongly toward 2600
        val estimated = NutritionMath.estimateDynamicTdee(points, priorTdeeKcal = 2400.0)
        assertTrue("Expected estimated TDEE near 2580-2600, was $estimated", estimated in 2560.0..2610.0)
    }

    @Test
    fun `calculateMacroTargets anchors protein and enforces fat floor`() {
        val bwKg = UnitConverter.lbToKg(180.0) // ~81.65 kg
        val targets = NutritionMath.calculateMacroTargets(
            estimatedTdeeKcal = 2600.0,
            bodyweightKg = bwKg,
            goalType = GoalType.CUT,
            weeklyRatePct = 0.75,
        )
        assertTrue(targets.proteinG >= bwKg * 1.95)
        assertTrue(targets.fatG >= bwKg * 0.68)
        assertTrue(targets.carbsG > 0.0)
        assertTrue(targets.kcal < 2600.0)
    }
}
