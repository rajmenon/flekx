package com.flekx.app

import com.flekx.app.data.local.model.MuscleGroup
import com.flekx.app.data.local.model.SetType
import com.flekx.app.domain.engine.TrainingMath
import com.flekx.app.domain.engine.VolumeSetInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingMathTest {
    @Test
    fun `estimateE1rm handles 1RM and Epley multi-rep sets`() {
        assertEquals(225.0, TrainingMath.estimateE1rm(225.0, 1), 0.001)
        assertEquals(130.0, TrainingMath.estimateE1rm(100.0, 9), 0.001)
    }

    @Test
    fun `isNewPr detects weight, rep, and e1rm PRs accurately`() {
        val history = listOf(100.0 to 8, 95.0 to 10)
        val repPr = TrainingMath.isNewPr(100.0, 10, history)
        assertFalse(repPr.weightPr)
        assertTrue(repPr.repPrAtWeight)
        assertTrue(repPr.e1rmPr)

        val weightPr = TrainingMath.isNewPr(105.0, 5, history)
        assertTrue(weightPr.weightPr)
        assertTrue(weightPr.repPrAtWeight)
        assertFalse(weightPr.e1rmPr) // 105*(1+5/30)=122.5 < 100*(1+8/30)=126.67
    }

    @Test
    fun `calculateMuscleVolume counts primary 1_0, secondary 0_5, and warmup 0_0`() {
        val sets = listOf(
            VolumeSetInput(MuscleGroup.CHEST, listOf(MuscleGroup.FRONT_DELTS, MuscleGroup.TRICEPS), SetType.WARMUP),
            VolumeSetInput(MuscleGroup.CHEST, listOf(MuscleGroup.FRONT_DELTS, MuscleGroup.TRICEPS), SetType.WORKING),
            VolumeSetInput(MuscleGroup.CHEST, listOf(MuscleGroup.FRONT_DELTS, MuscleGroup.TRICEPS), SetType.WORKING),
            VolumeSetInput(MuscleGroup.TRICEPS, emptyList(), SetType.WORKING),
        )

        val volume = TrainingMath.calculateMuscleVolume(sets)
        assertEquals(2.0, volume[MuscleGroup.CHEST] ?: 0.0, 0.001)
        assertEquals(1.0, volume[MuscleGroup.FRONT_DELTS] ?: 0.0, 0.001)
        assertEquals(2.0, volume[MuscleGroup.TRICEPS] ?: 0.0, 0.001) // 0.5 + 0.5 + 1.0
    }

    @Test
    fun `shouldProgressDoubleProgression triggers only when all working sets hit repMax`() {
        assertTrue(TrainingMath.shouldProgressDoubleProgression(listOf(12, 12, 12), 12))
        assertFalse(TrainingMath.shouldProgressDoubleProgression(listOf(12, 12, 11), 12))
        assertFalse(TrainingMath.shouldProgressDoubleProgression(emptyList(), 12))
    }
}
