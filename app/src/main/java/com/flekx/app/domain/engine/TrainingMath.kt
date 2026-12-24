package com.flekx.app.domain.engine

import com.flekx.app.data.local.model.MuscleGroup
import com.flekx.app.data.local.model.SetType

data class PrResult(
    val weightPr: Boolean,
    val repPrAtWeight: Boolean,
    val e1rmPr: Boolean,
) {
    val anyPr: Boolean get() = weightPr || repPrAtWeight || e1rmPr
}

data class VolumeSetInput(
    val primaryMuscle: MuscleGroup,
    val secondaryMuscles: List<MuscleGroup>,
    val setType: SetType,
)

object TrainingMath {
    private const val EPSILON = 1e-4

    fun estimateE1rm(weightKg: Double, reps: Int): Double {
        if (weightKg <= 0.0 || reps <= 0) return 0.0
        if (reps == 1) return weightKg
        return weightKg * (1.0 + reps / 30.0)
    }

    fun isNewPr(
        candidateWeightKg: Double,
        candidateReps: Int,
        historicalSets: List<Pair<Double, Int>>,
    ): PrResult {
        if (candidateWeightKg <= 0.0 || candidateReps <= 0) {
            return PrResult(weightPr = false, repPrAtWeight = false, e1rmPr = false)
        }
        if (historicalSets.isEmpty()) {
            return PrResult(weightPr = true, repPrAtWeight = true, e1rmPr = true)
        }

        val maxHistoricalWeight = historicalSets.maxOf { it.first }
        val maxHistoricalE1rm = historicalSets.maxOf { estimateE1rm(it.first, it.second) }
        val maxRepsAtOrAboveWeight = historicalSets
            .filter { it.first >= candidateWeightKg - EPSILON }
            .maxOfOrNull { it.second } ?: 0

        val candidateE1rm = estimateE1rm(candidateWeightKg, candidateReps)

        return PrResult(
            weightPr = candidateWeightKg > maxHistoricalWeight + EPSILON,
            repPrAtWeight = candidateReps > maxRepsAtOrAboveWeight,
            e1rmPr = candidateE1rm > maxHistoricalE1rm + EPSILON,
        )
    }

    /**
     * Counts weekly hard sets per muscle group:
     * 1.0 for primary muscle, 0.5 for each secondary muscle, and 0.0 for warmup sets.
     */
    fun calculateMuscleVolume(sets: List<VolumeSetInput>): Map<MuscleGroup, Double> {
        val totals = linkedMapOf<MuscleGroup, Double>()
        for (set in sets) {
            if (set.setType == SetType.WARMUP) continue
            totals[set.primaryMuscle] = (totals[set.primaryMuscle] ?: 0.0) + 1.0
            for (secondary in set.secondaryMuscles) {
                if (secondary != set.primaryMuscle) {
                    totals[secondary] = (totals[secondary] ?: 0.0) + 0.5
                }
            }
        }
        return totals
    }

    /**
     * Double progression rule: returns true when at least one working set is logged
     * and every working set meets or exceeds [repMax].
     */
    fun shouldProgressDoubleProgression(workingSetReps: List<Int>, repMax: Int): Boolean {
        if (workingSetReps.isEmpty() || repMax <= 0) return false
        return workingSetReps.all { it >= repMax }
    }
}
