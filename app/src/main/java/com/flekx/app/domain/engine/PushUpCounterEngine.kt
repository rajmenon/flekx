package com.flekx.app.domain.engine

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class Landmark2D(
    val x: Float,
    val y: Float,
    val visibility: Float = 1f,
)

data class PoseFrameSnapshot(
    val timestampMs: Long,
    val leftShoulder: Landmark2D? = null,
    val rightShoulder: Landmark2D? = null,
    val leftElbow: Landmark2D? = null,
    val rightElbow: Landmark2D? = null,
    val leftWrist: Landmark2D? = null,
    val rightWrist: Landmark2D? = null,
    val leftHip: Landmark2D? = null,
    val rightHip: Landmark2D? = null,
    val nose: Landmark2D? = null,
)

enum class PushUpPhase {
    SEARCHING,
    READY_UP,
    GOING_DOWN,
    BOTTOM,
    RESTING,
}

enum class RepEvent {
    REP_COMPLETED,
    SET_BANKED,
}

data class CompletedPushUpSet(
    val setNumber: Int,
    val reps: Int,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val avgMinElbowDeg: Int,
)

data class PushUpCounterState(
    val phase: PushUpPhase = PushUpPhase.SEARCHING,
    val currentSetNumber: Int = 1,
    val currentSetReps: Int = 0,
    val completedSets: List<CompletedPushUpSet> = emptyList(),
    val smoothedElbowDeg: Float = 180f,
    val restSecondsElapsed: Int = 0,
    val formCue: String = "Position phone so shoulders & elbows are visible",
    val lastRepAtMs: Long = 0L,
    val isShallowAttempt: Boolean = false,
) {
    val totalReps: Int get() = completedSets.sumOf { it.reps } + currentSetReps
}

/**
 * Pure Kotlin push-up rep & automatic set detection engine using elbow-angle hysteresis
 * with EMA smoothing, shallow-rep coaching, and automatic set banking during rest pauses.
 */
class PushUpCounterEngine(
    private val downThresholdDeg: Float = 104f,
    private val upThresholdDeg: Float = 140f,
    private val minRepIntervalMs: Long = 550L,
    private val autoSetRestMs: Long = 12_000L,
    private val minVisibility: Float = 0.52f,
    private val emaAlpha: Float = 0.58f,
) {
    private var state = PushUpCounterState()
    private var hasSmoothedAngle = false
    private var setStartMs = 0L
    private var repBottomReached = false
    private var minAngleInCurrentRep = 180f
    private var maxAngleSinceBottom = 0f
    private var observedTopDeg = 155f
    private var repTopDeg = 160f
    private var minAnglesInCurrentSet = mutableListOf<Float>()
    private var lastPersonSeenMs = 0L

    fun currentState(): PushUpCounterState = state

    fun previewElbowAngleDeg(frame: PoseFrameSnapshot): Float? = extractArmAngleDeg(frame)

    fun processFrame(frame: PoseFrameSnapshot): RepEvent? {
        val rawAngle = extractArmAngleDeg(frame)
        if (rawAngle == null) {
            return tick(frame.timestampMs)
        }

        lastPersonSeenMs = frame.timestampMs
        val smoothed = if (!hasSmoothedAngle) {
            hasSmoothedAngle = true
            rawAngle
        } else {
            state.smoothedElbowDeg + emaAlpha * (rawAngle - state.smoothedElbowDeg)
        }

        var event: RepEvent? = null

        // Auto-bank current set if user paused long enough between reps
        if (state.currentSetReps > 0 && state.lastRepAtMs > 0L &&
            (frame.timestampMs - state.lastRepAtMs) >= autoSetRestMs
        ) {
            event = bankCurrentSetInternal(state.lastRepAtMs)
            state = state.copy(smoothedElbowDeg = smoothed)
            return event
        }

        val currentPhase = state.phase
        var nextPhase = currentPhase
        var nextCue = state.formCue
        var nextReps = state.currentSetReps
        var nextLastRepMs = state.lastRepAtMs
        var nextShallow = false

        val effectiveUpThreshold = min(upThresholdDeg, (observedTopDeg - 12f).coerceIn(132f, upThresholdDeg))

        when (currentPhase) {
            PushUpPhase.SEARCHING, PushUpPhase.RESTING -> {
                if (smoothed >= effectiveUpThreshold) {
                    nextPhase = PushUpPhase.READY_UP
                    nextCue = "Locked out · start lowering"
                    repBottomReached = false
                    minAngleInCurrentRep = smoothed
                    repTopDeg = smoothed
                    maxAngleSinceBottom = 0f
                    if (smoothed >= upThresholdDeg) {
                        observedTopDeg = observedTopDeg * 0.85f + smoothed.coerceIn(132f, 175f) * 0.15f
                    }
                } else {
                    nextCue = "Extend arms to start Set ${state.currentSetNumber}"
                }
            }

            PushUpPhase.READY_UP -> {
                if (smoothed >= upThresholdDeg) {
                    observedTopDeg = observedTopDeg * 0.85f + smoothed.coerceIn(132f, 175f) * 0.15f
                }
                if (smoothed <= downThresholdDeg) {
                    nextPhase = PushUpPhase.BOTTOM
                    repBottomReached = true
                    repTopDeg = state.smoothedElbowDeg
                    minAngleInCurrentRep = smoothed
                    maxAngleSinceBottom = smoothed
                    nextCue = "Good depth · press up!"
                } else if (smoothed < effectiveUpThreshold - 8f) {
                    nextPhase = PushUpPhase.GOING_DOWN
                    repTopDeg = state.smoothedElbowDeg
                    minAngleInCurrentRep = smoothed
                    maxAngleSinceBottom = 0f
                    nextCue = "Lower chest toward floor"
                } else {
                    repTopDeg = maxOf(repTopDeg, smoothed)
                    nextCue = "Ready · lower down"
                }
            }

            PushUpPhase.GOING_DOWN -> {
                if (smoothed < minAngleInCurrentRep) minAngleInCurrentRep = smoothed
                if (smoothed <= downThresholdDeg) {
                    nextPhase = PushUpPhase.BOTTOM
                    repBottomReached = true
                    maxAngleSinceBottom = smoothed
                    nextCue = "Good depth · press up!"
                } else if (smoothed >= effectiveUpThreshold) {
                    // Returned to top without reaching bottom depth threshold
                    if (minAngleInCurrentRep <= downThresholdDeg + 24f) {
                        nextCue = "Go a bit lower (chest closer to floor)"
                        nextShallow = true
                    }
                    nextPhase = PushUpPhase.READY_UP
                    minAngleInCurrentRep = smoothed
                    repTopDeg = smoothed
                    maxAngleSinceBottom = 0f
                    repBottomReached = false
                }
            }

            PushUpPhase.BOTTOM -> {
                if (smoothed < minAngleInCurrentRep) {
                    minAngleInCurrentRep = smoothed
                    maxAngleSinceBottom = smoothed
                } else if (smoothed > maxAngleSinceBottom) {
                    maxAngleSinceBottom = smoothed
                }

                val hasFullStroke = (repTopDeg - minAngleInCurrentRep) >= 30f
                val riseFromBottom = maxAngleSinceBottom - minAngleInCurrentRep
                val softLockoutReversal = repBottomReached &&
                    hasFullStroke &&
                    riseFromBottom >= 32f &&
                    maxAngleSinceBottom >= downThresholdDeg + 24f &&
                    smoothed <= maxAngleSinceBottom - 12f

                if (smoothed >= effectiveUpThreshold) {
                    val elapsedSinceLast = frame.timestampMs - state.lastRepAtMs
                    if (repBottomReached && hasFullStroke && (state.lastRepAtMs == 0L || elapsedSinceLast >= minRepIntervalMs)) {
                        if (nextReps == 0) setStartMs = frame.timestampMs
                        nextReps++
                        nextLastRepMs = frame.timestampMs
                        minAnglesInCurrentSet.add(minAngleInCurrentRep)
                        nextCue = "Rep $nextReps! Keep core tight"
                        event = RepEvent.REP_COMPLETED
                    }
                    nextPhase = PushUpPhase.READY_UP
                    repBottomReached = false
                    minAngleInCurrentRep = smoothed
                    repTopDeg = smoothed
                    maxAngleSinceBottom = 0f
                } else if (softLockoutReversal) {
                    val elapsedSinceLast = frame.timestampMs - state.lastRepAtMs
                    if (state.lastRepAtMs == 0L || elapsedSinceLast >= minRepIntervalMs) {
                        if (nextReps == 0) setStartMs = frame.timestampMs
                        nextReps++
                        nextLastRepMs = frame.timestampMs
                        minAnglesInCurrentSet.add(minAngleInCurrentRep)
                        nextCue = "Rep $nextReps! Keep core tight"
                        event = RepEvent.REP_COMPLETED
                    }
                    repTopDeg = maxAngleSinceBottom
                    if (smoothed <= downThresholdDeg) {
                        nextPhase = PushUpPhase.BOTTOM
                        repBottomReached = true
                        minAngleInCurrentRep = smoothed
                        maxAngleSinceBottom = smoothed
                    } else {
                        nextPhase = PushUpPhase.GOING_DOWN
                        repBottomReached = false
                        minAngleInCurrentRep = smoothed
                        maxAngleSinceBottom = 0f
                    }
                }
            }
        }

        val restSec = if (nextPhase == PushUpPhase.RESTING && state.completedSets.isNotEmpty()) {
            ((frame.timestampMs - state.completedSets.last().endedAtMs).coerceAtLeast(0L) / 1000L).toInt()
        } else {
            0
        }

        state = state.copy(
            phase = nextPhase,
            currentSetReps = nextReps,
            smoothedElbowDeg = smoothed,
            restSecondsElapsed = restSec,
            formCue = nextCue,
            lastRepAtMs = nextLastRepMs,
            isShallowAttempt = nextShallow,
        )
        return event
    }

    /**
     * Advances rest timer and auto-banks an active set even when no pose is visible in frame.
     */
    fun tick(nowMs: Long): RepEvent? {
        var event: RepEvent? = null
        if (state.currentSetReps > 0 && state.lastRepAtMs > 0L &&
            (nowMs - state.lastRepAtMs) >= autoSetRestMs
        ) {
            event = bankCurrentSetInternal(state.lastRepAtMs)
        }
        val restSec = if (state.phase == PushUpPhase.RESTING && state.completedSets.isNotEmpty()) {
            ((nowMs - state.completedSets.last().endedAtMs).coerceAtLeast(0L) / 1000L).toInt()
        } else {
            0
        }
        if (restSec != state.restSecondsElapsed) {
            state = state.copy(restSecondsElapsed = restSec)
        }
        return event
    }

    fun bankCurrentSet(nowMs: Long): RepEvent? {
        if (state.currentSetReps <= 0) return null
        return bankCurrentSetInternal(nowMs)
    }

    fun prepareForNewAttempt() {
        hasSmoothedAngle = false
        repBottomReached = false
        minAngleInCurrentRep = 180f
        maxAngleSinceBottom = 0f
        repTopDeg = 160f
        state = state.copy(
            phase = PushUpPhase.SEARCHING,
            formCue = "Get into plank · arms extended",
            isShallowAttempt = false,
        )
    }

    fun reset() {
        state = PushUpCounterState()
        hasSmoothedAngle = false
        setStartMs = 0L
        repBottomReached = false
        minAngleInCurrentRep = 180f
        maxAngleSinceBottom = 0f
        observedTopDeg = 155f
        repTopDeg = 160f
        minAnglesInCurrentSet.clear()
        lastPersonSeenMs = 0L
    }

    private fun bankCurrentSetInternal(endMs: Long): RepEvent {
        val avgMin = if (minAnglesInCurrentSet.isNotEmpty()) {
            minAnglesInCurrentSet.average().roundToInt()
        } else {
            downThresholdDeg.roundToInt()
        }
        val completed = CompletedPushUpSet(
            setNumber = state.currentSetNumber,
            reps = state.currentSetReps,
            startedAtMs = if (setStartMs > 0L) setStartMs else endMs,
            endedAtMs = endMs,
            avgMinElbowDeg = avgMin,
        )
        val updatedSets = state.completedSets + completed
        minAnglesInCurrentSet.clear()
        repBottomReached = false
        maxAngleSinceBottom = 0f
        repTopDeg = 160f
        setStartMs = 0L
        state = state.copy(
            phase = PushUpPhase.RESTING,
            currentSetNumber = state.currentSetNumber + 1,
            currentSetReps = 0,
            completedSets = updatedSets,
            restSecondsElapsed = 0,
            formCue = "Set ${completed.setNumber} banked (${completed.reps} reps) · resting",
            isShallowAttempt = false,
        )
        return RepEvent.SET_BANKED
    }

    private fun extractArmAngleDeg(frame: PoseFrameSnapshot): Float? {
        val leftAngle: Float?
        val leftVis: Float
        if (
            frame.leftShoulder != null && frame.leftElbow != null && frame.leftWrist != null &&
            frame.leftShoulder.visibility >= minVisibility &&
            frame.leftElbow.visibility >= minVisibility &&
            frame.leftWrist.visibility >= minVisibility
        ) {
            leftAngle = elbowAngleDeg(frame.leftShoulder, frame.leftElbow, frame.leftWrist)
            leftVis = minOf(frame.leftShoulder.visibility, frame.leftElbow.visibility, frame.leftWrist.visibility)
        } else {
            leftAngle = null
            leftVis = 0f
        }

        val rightAngle: Float?
        val rightVis: Float
        if (
            frame.rightShoulder != null && frame.rightElbow != null && frame.rightWrist != null &&
            frame.rightShoulder.visibility >= minVisibility &&
            frame.rightElbow.visibility >= minVisibility &&
            frame.rightWrist.visibility >= minVisibility
        ) {
            rightAngle = elbowAngleDeg(frame.rightShoulder, frame.rightElbow, frame.rightWrist)
            rightVis = minOf(frame.rightShoulder.visibility, frame.rightElbow.visibility, frame.rightWrist.visibility)
        } else {
            rightAngle = null
            rightVis = 0f
        }

        val armAngle = when {
            leftAngle != null && rightAngle != null -> when {
                abs(leftVis - rightVis) >= 0.12f -> if (leftVis > rightVis) leftAngle else rightAngle
                else -> (leftAngle + rightAngle) / 2f
            }
            leftAngle != null -> leftAngle
            rightAngle != null -> rightAngle
            else -> null
        }

        return armAngle ?: extractShoulderDropVirtualAngleDeg(frame)
    }

    /**
     * Fallback virtual elbow angle derived from shoulder-to-elbow vertical drop normalized by
     * upper-arm length. Handles front-facing floor cameras where wrists leave the frame or
     * 2D foreshortening hides the true elbow bend angle.
     * In image coordinates (+y downward):
     *   - Top plank: shoulder well above elbow -> ratio ~ +0.7..+1.0 -> ~160-170°
     *   - Bottom push-up: shoulder drops to/below elbow -> ratio ~ -0.15..+0.2 -> ~85-115°
     */
    private fun extractShoulderDropVirtualAngleDeg(frame: PoseFrameSnapshot): Float? {
        fun sideAngle(shoulder: Landmark2D?, elbow: Landmark2D?): Pair<Float, Float>? {
            if (shoulder == null || elbow == null) return null
            if (shoulder.visibility < minVisibility || elbow.visibility < minVisibility) return null
            val upperArmLen = hypot(elbow.x - shoulder.x, elbow.y - shoulder.y)
            if (upperArmLen < 1e-3f) return null
            val ratio = (elbow.y - shoulder.y) / upperArmLen
            val clamped = ratio.coerceIn(-0.15f, 0.85f)
            val virtualDeg = 85f + ((clamped + 0.15f) / 1.0f) * 85f
            val vis = min(shoulder.visibility, elbow.visibility)
            return virtualDeg to vis
        }

        val left = sideAngle(frame.leftShoulder, frame.leftElbow)
        val right = sideAngle(frame.rightShoulder, frame.rightElbow)
        return when {
            left != null && right != null -> when {
                abs(left.second - right.second) >= 0.12f -> if (left.second > right.second) left.first else right.first
                else -> (left.first + right.first) / 2f
            }
            left != null -> left.first
            right != null -> right.first
            else -> null
        }
    }

    companion object {
        /**
         * Returns the interior angle at vertex [b] formed by segments b->a and b->c, in degrees [0, 180].
         */
        fun elbowAngleDeg(a: Landmark2D, b: Landmark2D, c: Landmark2D): Float {
            val bax = a.x - b.x
            val bay = a.y - b.y
            val bcx = c.x - b.x
            val bcy = c.y - b.y
            val magBa = sqrt(bax * bax + bay * bay)
            val magBc = sqrt(bcx * bcx + bcy * bcy)
            if (magBa < 1e-5f || magBc < 1e-5f) return 180f
            val cosTheta = ((bax * bcx + bay * bcy) / (magBa * magBc)).coerceIn(-1f, 1f)
            return Math.toDegrees(acos(cosTheta.toDouble())).toFloat()
        }
    }
}
