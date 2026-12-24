package com.flekx.app

import com.flekx.app.data.local.entity.DailyMetricsEntity
import com.flekx.app.data.local.entity.FoodLogEntryEntity
import com.flekx.app.data.local.entity.WorkoutSessionEntity
import com.flekx.app.domain.engine.SnapshotAnalytics
import com.flekx.app.domain.model.UnitConverter
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapshotAnalyticsTest {
    @Test
    fun `buildDaySnapshots tracks allMet on training vs rest days and summarizePeriod computes averages`() {
        val zone = ZoneId.of("UTC")
        // Mon Dec 7 (training day), Tue Dec 8 (training day), Wed Dec 9 (rest day)
        val mon = LocalDate.of(2026, 12, 7)
        val tue = LocalDate.of(2026, 12, 8)
        val wed = LocalDate.of(2026, 12, 9)

        val logs = listOf(
            // Mon: 2350 kcal (within 85-110% of 2400), 190g P (>=85% of 185) -> nutritionMet
            FoodLogEntryEntity(
                date = mon.toString(),
                timestamp = 1000L,
                displayName = "Chicken & Rice",
                servingDescription = "1 meal",
                grams = 500.0,
                kcal = 2350.0,
                proteinG = 190.0,
                carbsG = 240.0,
                fatG = 70.0,
            ),
            // Tue: low protein 120g -> nutrition NOT met
            FoodLogEntryEntity(
                date = tue.toString(),
                timestamp = 2000L,
                displayName = "Pasta",
                servingDescription = "1 meal",
                grams = 400.0,
                kcal = 2200.0,
                proteinG = 120.0,
                carbsG = 300.0,
                fatG = 55.0,
            ),
            // Wed (Rest day): 2400 kcal, 185g P -> nutritionMet, workoutMet=true automatically
            FoodLogEntryEntity(
                date = wed.toString(),
                timestamp = 3000L,
                displayName = "Meals",
                servingDescription = "Full day",
                grams = 600.0,
                kcal = 2400.0,
                proteinG = 185.0,
                carbsG = 255.0,
                fatG = 71.0,
            ),
        )

        val metrics = listOf(
            DailyMetricsEntity(date = mon.toString(), scaleWeightKg = UnitConverter.lbToKg(185.0), trendWeightKg = UnitConverter.lbToKg(185.0)),
            DailyMetricsEntity(date = tue.toString(), scaleWeightKg = UnitConverter.lbToKg(184.6), trendWeightKg = UnitConverter.lbToKg(184.8)),
            DailyMetricsEntity(date = wed.toString(), scaleWeightKg = UnitConverter.lbToKg(184.2), trendWeightKg = UnitConverter.lbToKg(184.5)),
        )

        val sessions = listOf(
            // Mon Pull logged; Tue Push missed
            WorkoutSessionEntity(
                title = "Pull",
                startedAt = mon.atTime(17, 0).atZone(zone).toInstant().toEpochMilli(),
            ),
        )

        val days = SnapshotAnalytics.buildDaySnapshots(
            startDate = mon,
            endDate = wed,
            foodLogs = logs,
            metrics = metrics,
            sessions = sessions,
            targetKcal = 2400.0,
            targetProteinG = 185.0,
            zoneId = zone,
        )

        assertEquals(3, days.size)
        assertTrue(days[0].allMet) // Mon: nutritionMet + workoutMet + weighInLogged
        assertFalse(days[1].allMet) // Tue: missed workout + low protein
        assertTrue(days[2].allMet) // Wed: rest day + nutritionMet + weighInLogged

        val summary = SnapshotAnalytics.summarizePeriod(days)
        assertEquals(3, summary.totalDays)
        assertEquals(2, summary.allMetDays)
        assertEquals(2, summary.nutritionMetDays)
        assertEquals(3, summary.foodLoggedDays)
        assertEquals(1, summary.workoutsCompleted)
        assertEquals(3, summary.weighInDays)
        assertEquals((2350.0 + 2200.0 + 2400.0) / 3.0, summary.avgKcal ?: 0.0, 0.01)
        assertEquals(-0.5, UnitConverter.kgToLb(summary.trendWeightDeltaKg ?: 0.0), 0.05)
    }
}
