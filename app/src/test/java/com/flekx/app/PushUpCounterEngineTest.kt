package com.flekx.app

import com.flekx.app.domain.engine.Landmark2D
import com.flekx.app.domain.engine.PoseFrameSnapshot
import com.flekx.app.domain.engine.PushUpCounterEngine
import com.flekx.app.domain.engine.PushUpPhase
import com.flekx.app.domain.engine.RepEvent
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PushUpCounterEngineTest {

    private fun snapshotAtAngle(tMs: Long, deg: Float): PoseFrameSnapshot {
        val rad = Math.toRadians(deg.toDouble())
        val shoulder = Landmark2D(0f, 1f, 0.99f)
        val elbow = Landmark2D(0f, 0f, 0.99f)
        val wrist = Landmark2D(sin(rad).toFloat(), cos(rad).toFloat(), 0.99f)
        return PoseFrameSnapshot(
            timestampMs = tMs,
            leftShoulder = shoulder,
            leftElbow = elbow,
            leftWrist = wrist,
        )
    }

    @Test
    fun `elbowAngleDeg calculates straight and right angles accurately`() {
        val a = Landmark2D(0f, 1f, 1f)
        val b = Landmark2D(0f, 0f, 1f)
        val cStraight = Landmark2D(0f, -1f, 1f)
        val cRight = Landmark2D(1f, 0f, 1f)

        assertEquals(180f, PushUpCounterEngine.elbowAngleDeg(a, b, cStraight), 0.1f)
        assertEquals(90f, PushUpCounterEngine.elbowAngleDeg(a, b, cRight), 0.1f)
    }

    @Test
    fun `counts valid push-up reps and rejects shallow attempts with coaching cue`() {
        val engine = PushUpCounterEngine(
            downThresholdDeg = 98f,
            upThresholdDeg = 148f,
            minRepIntervalMs = 400L,
            autoSetRestMs = 7_000L,
            emaAlpha = 1.0f, // exact angles for deterministic unit test
        )

        // Start in UP plank position
        assertNull(engine.processFrame(snapshotAtAngle(0L, 170f)))
        assertEquals(PushUpPhase.READY_UP, engine.currentState().phase)

        // Valid Rep 1: 170 -> 120 -> 88 -> 165
        assertNull(engine.processFrame(snapshotAtAngle(300L, 120f)))
        assertNull(engine.processFrame(snapshotAtAngle(600L, 88f)))
        assertEquals(PushUpPhase.BOTTOM, engine.currentState().phase)
        assertEquals(RepEvent.REP_COMPLETED, engine.processFrame(snapshotAtAngle(1_000L, 165f)))
        assertEquals(1, engine.currentState().currentSetReps)

        // Shallow attempt: 165 -> 118 -> 168 (should NOT increment)
        assertNull(engine.processFrame(snapshotAtAngle(1_400L, 118f)))
        assertNull(engine.processFrame(snapshotAtAngle(1_800L, 168f)))
        assertEquals(1, engine.currentState().currentSetReps)
        assertTrue(engine.currentState().isShallowAttempt)
        assertTrue(engine.currentState().formCue.contains("lower", ignoreCase = true))

        // Valid Rep 2
        assertNull(engine.processFrame(snapshotAtAngle(2_200L, 85f)))
        assertEquals(RepEvent.REP_COMPLETED, engine.processFrame(snapshotAtAngle(2_600L, 165f)))
        assertEquals(2, engine.currentState().currentSetReps)
    }

    @Test
    fun `auto-banks set after rest pause and starts set 2 cleanly`() {
        val engine = PushUpCounterEngine(
            downThresholdDeg = 98f,
            upThresholdDeg = 148f,
            minRepIntervalMs = 400L,
            autoSetRestMs = 7_000L,
            emaAlpha = 1.0f,
        )

        // Set 1: 3 reps
        var t = 0L
        engine.processFrame(snapshotAtAngle(t, 170f))
        repeat(3) {
            t += 400L; engine.processFrame(snapshotAtAngle(t, 90f))
            t += 500L; engine.processFrame(snapshotAtAngle(t, 168f))
        }
        assertEquals(3, engine.currentState().currentSetReps)

        // Rest for 8 seconds (no pose in frame -> tick)
        assertEquals(RepEvent.SET_BANKED, engine.tick(t + 8_000L))
        assertEquals(PushUpPhase.RESTING, engine.currentState().phase)
        assertEquals(1, engine.currentState().completedSets.size)
        assertEquals(3, engine.currentState().completedSets[0].reps)
        assertEquals(2, engine.currentState().currentSetNumber)
        assertEquals(0, engine.currentState().currentSetReps)

        // Set 2: 2 reps
        t += 9_000L
        engine.processFrame(snapshotAtAngle(t, 170f))
        repeat(2) {
            t += 400L; engine.processFrame(snapshotAtAngle(t, 86f))
            t += 500L; engine.processFrame(snapshotAtAngle(t, 166f))
        }
        assertEquals(2, engine.currentState().currentSetReps)
        assertEquals(5, engine.currentState().totalReps)
    }
}
