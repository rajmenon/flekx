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
        // Gravity-consistent image coords (+y downward): shoulder above elbow
        val shoulder = Landmark2D(0f, -1f, 0.99f)
        val elbow = Landmark2D(0f, 0f, 0.99f)
        val wrist = Landmark2D(sin(rad).toFloat(), -cos(rad).toFloat(), 0.99f)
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

    @Test
    fun `default EMA smoothing counts brisk touch-and-go reps without missing depth`() {
        val engine = PushUpCounterEngine() // real defaults: down=104, up=140, ema=0.58, minInterval=550ms
        var t = 0L
        engine.processFrame(snapshotAtAngle(t, 168f))

        repeat(5) {
            t += 180L; engine.processFrame(snapshotAtAngle(t, 130f))
            t += 180L; engine.processFrame(snapshotAtAngle(t, 92f))
            t += 180L; engine.processFrame(snapshotAtAngle(t, 90f))
            t += 180L; engine.processFrame(snapshotAtAngle(t, 128f))
            t += 180L; engine.processFrame(snapshotAtAngle(t, 162f))
        }

        assertEquals(5, engine.currentState().currentSetReps)
    }

    @Test
    fun `occluded far arm does not cancel valid rep on clear near arm`() {
        val engine = PushUpCounterEngine(emaAlpha = 1.0f)

        fun dualArmSnapshot(tMs: Long, nearDeg: Float, nearVis: Float, farDeg: Float, farVis: Float): PoseFrameSnapshot {
            val nr = Math.toRadians(nearDeg.toDouble())
            val fr = Math.toRadians(farDeg.toDouble())
            return PoseFrameSnapshot(
                timestampMs = tMs,
                leftShoulder = Landmark2D(0f, -1f, nearVis),
                leftElbow = Landmark2D(0f, 0f, nearVis),
                leftWrist = Landmark2D(sin(nr).toFloat(), -cos(nr).toFloat(), nearVis),
                rightShoulder = Landmark2D(1f, -1f, farVis),
                rightElbow = Landmark2D(1f, 0f, farVis),
                rightWrist = Landmark2D(1f + sin(fr).toFloat(), -cos(fr).toFloat(), farVis),
            )
        }

        assertNull(engine.processFrame(dualArmSnapshot(0L, 165f, 0.95f, 160f, 0.55f)))
        assertNull(engine.processFrame(dualArmSnapshot(400L, 88f, 0.95f, 145f, 0.55f)))
        assertEquals(RepEvent.REP_COMPLETED, engine.processFrame(dualArmSnapshot(900L, 162f, 0.95f, 150f, 0.55f)))
        assertEquals(1, engine.currentState().currentSetReps)
    }

    @Test
    fun `front-facing wrist-free vertical shoulder drop counts reps without upright false positives`() {
        val engine = PushUpCounterEngine(emaAlpha = 1.0f)

        fun wristFree(tMs: Long, shoulderY: Float, elbowY: Float, elbowX: Float = 0.25f): PoseFrameSnapshot {
            return PoseFrameSnapshot(
                timestampMs = tMs,
                leftShoulder = Landmark2D(0f, shoulderY, 0.92f),
                leftElbow = Landmark2D(elbowX, elbowY, 0.92f),
                leftWrist = null,
                rightWrist = null,
            )
        }

        // Standing upright: shoulder far above elbow (ratio ~ 1.0 -> virtual ~170°)
        assertNull(engine.processFrame(wristFree(0L, shoulderY = 0.0f, elbowY = 1.0f, elbowX = 0.0f)))
        assertEquals(PushUpPhase.READY_UP, engine.currentState().phase)
        assertEquals(0, engine.currentState().currentSetReps)

        // Slight sway upright stays READY_UP (no false trigger)
        assertNull(engine.processFrame(wristFree(300L, shoulderY = 0.1f, elbowY = 1.0f, elbowX = 0.1f)))
        assertEquals(PushUpPhase.READY_UP, engine.currentState().phase)

        // Drop down so shoulder reaches elbow height (ratio = 0.0 -> virtual ~98°)
        assertNull(engine.processFrame(wristFree(600L, shoulderY = 1.0f, elbowY = 1.0f, elbowX = 0.35f)))
        assertEquals(PushUpPhase.BOTTOM, engine.currentState().phase)

        // Press back up
        assertEquals(RepEvent.REP_COMPLETED, engine.processFrame(wristFree(1_100L, shoulderY = 0.0f, elbowY = 1.0f, elbowX = 0.1f)))
        assertEquals(1, engine.currentState().currentSetReps)
    }

    @Test
    fun `prepareForNewAttempt resets stale angle while preserving banked sets`() {
        val engine = PushUpCounterEngine(emaAlpha = 1.0f)
        engine.processFrame(snapshotAtAngle(0L, 165f))
        engine.processFrame(snapshotAtAngle(400L, 90f))
        engine.processFrame(snapshotAtAngle(900L, 165f))
        assertEquals(1, engine.currentState().currentSetReps)
        engine.bankCurrentSet(1_000L)
        assertEquals(1, engine.currentState().completedSets.size)

        // Simulate stale pre-countdown dip
        engine.processFrame(snapshotAtAngle(1_500L, 88f))
        engine.prepareForNewAttempt()
        assertEquals(PushUpPhase.SEARCHING, engine.currentState().phase)
        assertEquals(1, engine.currentState().completedSets.size)
        assertEquals(1, engine.currentState().totalReps)
    }

    @Test
    fun `counts consecutive brisk reps without skipping reps 2 and 4 on soft lockout`() {
        val engine = PushUpCounterEngine(emaAlpha = 1.0f)
        var t = 0L
        // Establish top baseline around 162°
        engine.processFrame(snapshotAtAngle(t, 162f))

        // Rep 1 (full lockout 160°)
        t += 300L; engine.processFrame(snapshotAtAngle(t, 92f))
        t += 400L; engine.processFrame(snapshotAtAngle(t, 160f))
        assertEquals(1, engine.currentState().currentSetReps)

        // Rep 2 (soft lockout peaks at 134° then drops into Rep 3!)
        t += 350L; engine.processFrame(snapshotAtAngle(t, 90f))
        t += 400L; engine.processFrame(snapshotAtAngle(t, 134f))
        t += 200L; engine.processFrame(snapshotAtAngle(t, 120f)) // reversal >= 12° down from 134°
        assertEquals(2, engine.currentState().currentSetReps)

        // Rep 3 (full lockout 156°)
        t += 300L; engine.processFrame(snapshotAtAngle(t, 88f))
        t += 400L; engine.processFrame(snapshotAtAngle(t, 156f))
        assertEquals(3, engine.currentState().currentSetReps)

        // Rep 4 (soft lockout peaks at 133° then drops straight into Rep 5!)
        t += 350L; engine.processFrame(snapshotAtAngle(t, 94f))
        t += 400L; engine.processFrame(snapshotAtAngle(t, 133f))
        t += 200L; engine.processFrame(snapshotAtAngle(t, 118f)) // reversal completes Rep 4
        assertEquals(4, engine.currentState().currentSetReps)

        // Rep 5 (full lockout 158°)
        t += 300L; engine.processFrame(snapshotAtAngle(t, 91f))
        t += 400L; engine.processFrame(snapshotAtAngle(t, 158f))
        assertEquals(5, engine.currentState().currentSetReps)
    }

    @Test
    fun `bottom jitter does not cause false double-counts under reversal detection`() {
        val engine = PushUpCounterEngine(emaAlpha = 1.0f)
        engine.processFrame(snapshotAtAngle(0L, 160f))
        engine.processFrame(snapshotAtAngle(300L, 90f))
        // Small noise/jitter near bottom must NOT trigger soft-lockout reversal
        engine.processFrame(snapshotAtAngle(500L, 98f))
        engine.processFrame(snapshotAtAngle(700L, 91f))
        engine.processFrame(snapshotAtAngle(900L, 102f))
        engine.processFrame(snapshotAtAngle(1_100L, 92f))
        assertEquals(0, engine.currentState().currentSetReps)

        // Pressing up to lockout counts strictly 1 rep
        assertEquals(RepEvent.REP_COMPLETED, engine.processFrame(snapshotAtAngle(1_500L, 152f)))
        assertEquals(1, engine.currentState().currentSetReps)
    }

    @Test
    fun `previewElbowAngleDeg reads live angle without mutating rep count or phase`() {
        val engine = PushUpCounterEngine(emaAlpha = 1.0f)
        val preview = engine.previewElbowAngleDeg(snapshotAtAngle(0L, 90f))
        assertEquals(90f, preview!!, 0.5f)
        assertEquals(PushUpPhase.SEARCHING, engine.currentState().phase)
        assertEquals(0, engine.currentState().currentSetReps)
    }

    @Test
    fun `single-frame landmark glitch does not trigger false rep`() {
        val engine = PushUpCounterEngine() // default emaAlpha = 0.58f
        engine.processFrame(snapshotAtAngle(0L, 165f))
        // Single noisy frame drops to 85° (smoothed ~118.6° > 104°) then snaps right back
        engine.processFrame(snapshotAtAngle(150L, 85f))
        assertNull(engine.processFrame(snapshotAtAngle(300L, 165f)))
        assertEquals(0, engine.currentState().currentSetReps)
    }

    @Test
    fun `rapid bounce under minRepIntervalMs does not double-count`() {
        val engine = PushUpCounterEngine(emaAlpha = 1.0f)
        engine.processFrame(snapshotAtAngle(0L, 165f))
        engine.processFrame(snapshotAtAngle(500L, 90f))
        assertEquals(RepEvent.REP_COMPLETED, engine.processFrame(snapshotAtAngle(1_000L, 165f)))
        assertEquals(1, engine.currentState().currentSetReps)

        // Rapid synthetic bounce 350ms after Rep 1 (< 550ms minRepIntervalMs)
        engine.processFrame(snapshotAtAngle(1_150L, 90f))
        assertNull(engine.processFrame(snapshotAtAngle(1_350L, 165f)))
        assertEquals(1, engine.currentState().currentSetReps)
    }
}
