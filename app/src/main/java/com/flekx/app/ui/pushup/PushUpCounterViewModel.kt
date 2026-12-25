package com.flekx.app.ui.pushup

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flekx.app.data.camera.PushUpSnapshotSaver
import com.flekx.app.data.camera.PushUpVideoAnalyzer
import com.flekx.app.data.camera.toSnapshot
import com.flekx.app.data.cloud.FirestoreCloudSyncRepository
import com.flekx.app.data.local.dao.WorkoutDao
import com.flekx.app.data.local.entity.ExerciseEntity
import com.flekx.app.data.local.entity.LoggedSetEntity
import com.flekx.app.data.local.entity.WorkoutSessionEntity
import com.flekx.app.data.local.model.Equipment
import com.flekx.app.data.local.model.LoadBasis
import com.flekx.app.data.local.model.MovementPattern
import com.flekx.app.data.local.model.MuscleGroup
import com.flekx.app.data.local.model.SetType
import com.flekx.app.domain.engine.CompletedPushUpSet
import com.flekx.app.domain.engine.Landmark2D
import com.flekx.app.domain.engine.PushUpCounterEngine
import com.flekx.app.domain.engine.PushUpCounterState
import com.flekx.app.domain.engine.RepEvent
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseLandmark
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed class PushUpAudioCue {
    data class RepCompleted(val repNumber: Int) : PushUpAudioCue()
    data class SetBanked(val setNumber: Int, val reps: Int) : PushUpAudioCue()
    data class GoalReached(val totalReps: Int) : PushUpAudioCue()
}

enum class PushUpMode(val label: String) {
    LIVE_CAMERA("Live Camera"),
    FROM_VIDEO("From Video"),
}

data class SkeletonOverlayState(
    val points: List<Landmark2D> = emptyList(),
    val bones: List<Pair<Landmark2D, Landmark2D>> = emptyList(),
    val isFrontCamera: Boolean = true,
)

data class PushUpCounterUiState(
    val mode: PushUpMode = PushUpMode.LIVE_CAMERA,
    val counter: PushUpCounterState = PushUpCounterState(),
    val overlay: SkeletonOverlayState = SkeletonOverlayState(),
    val isFrontCamera: Boolean = true,
    val soundEnabled: Boolean = true,
    val isRecordingVideo: Boolean = false,
    val recordingElapsedSec: Int = 0,
    val lastSavedVideoUri: Uri? = null,
    val isAnalyzingVideo: Boolean = false,
    val videoProgress: Float = 0f,
    val videoStatusText: String = "",
    val analyzedVideoSets: List<CompletedPushUpSet> = emptyList(),
    val analyzedVideoTotalReps: Int = 0,
    val analyzedVideoDurationSec: Int = 0,
    val saveMessage: String? = null,
    val isSaving: Boolean = false,
    val countdownValue: Int? = null,
    val isCountingPaused: Boolean = false,
    val isLiveArmed: Boolean = false,
    val standbyElbowDeg: Float? = null,
    val lastRepFlashTimestampMs: Long = 0L,
    val goalTotalReps: Int = 100,
    val goalSetsCount: Int = 3,
    val goalCelebrated: Boolean = false,
    val capturedPreviewBitmap: Bitmap? = null,
    val savedSnapshotUri: Uri? = null,
)

@HiltViewModel
class PushUpCounterViewModel @Inject constructor(
    private val videoAnalyzer: PushUpVideoAnalyzer,
    private val snapshotSaver: PushUpSnapshotSaver,
    private val workoutDao: WorkoutDao,
    private val cloudSync: FirestoreCloudSyncRepository,
) : ViewModel() {

    private val engine = PushUpCounterEngine()
    private val _uiState = MutableStateFlow(PushUpCounterUiState())
    val uiState: StateFlow<PushUpCounterUiState> = _uiState.asStateFlow()

    private val _audioCues = MutableSharedFlow<PushUpAudioCue>(extraBufferCapacity = 8)
    val audioCues: SharedFlow<PushUpAudioCue> = _audioCues.asSharedFlow()

    private var sessionStartedAtMs: Long = System.currentTimeMillis()
    private var savedSessionId: Long? = null

    init {
        viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val current = _uiState.value
                if (current.mode == PushUpMode.LIVE_CAMERA) {
                    val (evt, updated) = synchronized(engine) {
                        val e = if (current.isLiveArmed && !current.isCountingPaused) {
                            engine.tick(System.currentTimeMillis())
                        } else {
                            null
                        }
                        e to engine.currentState()
                    }
                    if (evt == RepEvent.SET_BANKED) {
                        updated.completedSets.lastOrNull()?.let { s ->
                            _audioCues.tryEmit(PushUpAudioCue.SetBanked(s.setNumber, s.reps))
                        }
                    }
                    _uiState.update { st ->
                        st.copy(
                            counter = updated,
                            recordingElapsedSec = if (st.isRecordingVideo) st.recordingElapsedSec + 1 else 0,
                        )
                    }
                }
            }
        }
    }

    fun setCountdownState(value: Int?, pauseCounting: Boolean) {
        _uiState.update { it.copy(countdownValue = value, isCountingPaused = pauseCounting) }
    }

    fun pauseLiveCounting() {
        _uiState.update {
            it.copy(
                isLiveArmed = false,
                isCountingPaused = false,
                countdownValue = null,
            )
        }
    }

    fun onCountdownGo() {
        val updated = synchronized(engine) {
            engine.prepareForNewAttempt()
            engine.currentState()
        }
        _uiState.update {
            it.copy(
                countdownValue = 0,
                isCountingPaused = false,
                isLiveArmed = true,
                counter = updated,
            )
        }
    }

    fun setMode(mode: PushUpMode) {
        if (_uiState.value.mode != mode) {
            savedSessionId = null
        }
        _uiState.update {
            it.copy(
                mode = mode,
                saveMessage = null,
                isLiveArmed = if (mode != PushUpMode.LIVE_CAMERA) false else it.isLiveArmed,
            )
        }
    }

    fun toggleCameraFacing() {
        _uiState.update { it.copy(isFrontCamera = !it.isFrontCamera, overlay = SkeletonOverlayState()) }
    }

    fun toggleSound() {
        _uiState.update { it.copy(soundEnabled = !it.soundEnabled) }
    }

    fun onRecordingStateChanged(recording: Boolean, savedUri: Uri? = null) {
        _uiState.update {
            it.copy(
                isRecordingVideo = recording,
                recordingElapsedSec = if (recording) 0 else it.recordingElapsedSec,
                lastSavedVideoUri = savedUri ?: it.lastSavedVideoUri,
                saveMessage = if (savedUri != null) "Video saved to Movies/Flekx" else it.saveMessage,
            )
        }
    }

    fun onPoseDetected(
        pose: Pose,
        rotatedWidth: Int,
        rotatedHeight: Int,
        isFrontCamera: Boolean,
    ): RepEvent? {
        if (_uiState.value.mode != PushUpMode.LIVE_CAMERA) return null
        val nowMs = System.currentTimeMillis()
        val snap = pose.toSnapshot(nowMs)
        val shouldCount = _uiState.value.isLiveArmed && !_uiState.value.isCountingPaused
        val (event, updatedCounter, standbyDeg) = synchronized(engine) {
            if (shouldCount) {
                Triple(engine.processFrame(snap), engine.currentState(), null)
            } else {
                Triple(null, engine.currentState(), engine.previewElbowAngleDeg(snap))
            }
        }

        val safeW = rotatedWidth.coerceAtLeast(1).toFloat()
        val safeH = rotatedHeight.coerceAtLeast(1).toFloat()

        fun norm(type: Int): Landmark2D? {
            val lm = pose.getPoseLandmark(type) ?: return null
            if (lm.inFrameLikelihood < 0.45f) return null
            val nx = (lm.position.x / safeW).coerceIn(0f, 1f)
            val ny = (lm.position.y / safeH).coerceIn(0f, 1f)
            return Landmark2D(if (isFrontCamera) 1f - nx else nx, ny, lm.inFrameLikelihood)
        }

        val ls = norm(PoseLandmark.LEFT_SHOULDER)
        val rs = norm(PoseLandmark.RIGHT_SHOULDER)
        val le = norm(PoseLandmark.LEFT_ELBOW)
        val re = norm(PoseLandmark.RIGHT_ELBOW)
        val lw = norm(PoseLandmark.LEFT_WRIST)
        val rw = norm(PoseLandmark.RIGHT_WRIST)
        val lh = norm(PoseLandmark.LEFT_HIP)
        val rh = norm(PoseLandmark.RIGHT_HIP)

        val bones = buildList {
            if (ls != null && rs != null) add(ls to rs)
            if (ls != null && le != null) add(ls to le)
            if (le != null && lw != null) add(le to lw)
            if (rs != null && re != null) add(rs to re)
            if (re != null && rw != null) add(re to rw)
            if (ls != null && lh != null) add(ls to lh)
            if (rs != null && rh != null) add(rs to rh)
            if (lh != null && rh != null) add(lh to rh)
        }
        val pts = listOfNotNull(ls, rs, le, re, lw, rw, lh, rh)

        var newlyCelebrated = false
        when (event) {
            RepEvent.REP_COMPLETED -> {
                _audioCues.tryEmit(PushUpAudioCue.RepCompleted(updatedCounter.currentSetReps))
                if (!_uiState.value.goalCelebrated && updatedCounter.totalReps >= _uiState.value.goalTotalReps) {
                    newlyCelebrated = true
                    _audioCues.tryEmit(PushUpAudioCue.GoalReached(updatedCounter.totalReps))
                }
            }
            RepEvent.SET_BANKED -> {
                updatedCounter.completedSets.lastOrNull()?.let { s ->
                    _audioCues.tryEmit(PushUpAudioCue.SetBanked(s.setNumber, s.reps))
                }
            }
            null -> Unit
        }

        _uiState.update {
            it.copy(
                counter = updatedCounter,
                standbyElbowDeg = standbyDeg ?: it.standbyElbowDeg,
                overlay = SkeletonOverlayState(pts, bones, isFrontCamera),
                lastRepFlashTimestampMs = if (event == RepEvent.REP_COMPLETED) nowMs else it.lastRepFlashTimestampMs,
                goalCelebrated = it.goalCelebrated || newlyCelebrated,
            )
        }
        return event
    }

    fun onSnapshotCaptured(bitmap: Bitmap) {
        _uiState.update {
            it.copy(
                capturedPreviewBitmap = bitmap,
                saveMessage = "Proof photo captured · tap Save to save & log",
            )
        }
    }

    fun bankCurrentSet() {
        val (evt, updated) = synchronized(engine) {
            val e = engine.bankCurrentSet(System.currentTimeMillis())
            e to engine.currentState()
        }
        if (evt == RepEvent.SET_BANKED) {
            updated.completedSets.lastOrNull()?.let { s ->
                _audioCues.tryEmit(PushUpAudioCue.SetBanked(s.setNumber, s.reps))
            }
        }
        _uiState.update { it.copy(counter = updated) }
    }

    fun resetCounter() {
        val updated = synchronized(engine) {
            engine.reset()
            engine.currentState()
        }
        sessionStartedAtMs = System.currentTimeMillis()
        savedSessionId = null
        _uiState.update {
            it.copy(
                counter = updated,
                isLiveArmed = false,
                isCountingPaused = false,
                countdownValue = null,
                saveMessage = null,
                goalCelebrated = false,
                capturedPreviewBitmap = null,
                savedSnapshotUri = null,
            )
        }
    }

    fun analyzeRecordedVideo(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    mode = PushUpMode.FROM_VIDEO,
                    isAnalyzingVideo = true,
                    videoProgress = 0f,
                    videoStatusText = "Starting AI pose analysis…",
                    analyzedVideoSets = emptyList(),
                    analyzedVideoTotalReps = 0,
                    saveMessage = null,
                )
            }
            val result = videoAnalyzer.analyzeVideo(uri) { progress ->
                val curSec = (progress.currentTimeMs / 1000L).toInt()
                val durSec = (progress.durationMs / 1000L).toInt()
                _uiState.update {
                    it.copy(
                        videoProgress = progress.fraction,
                        videoStatusText = "Analyzing ${curSec}s / ${durSec}s · ${progress.repsFoundSoFar} reps (${progress.setsFoundSoFar} sets)",
                    )
                }
            }
            result.onSuccess { res ->
                _uiState.update {
                    it.copy(
                        isAnalyzingVideo = false,
                        videoProgress = 1f,
                        analyzedVideoSets = res.sets,
                        analyzedVideoTotalReps = res.totalReps,
                        analyzedVideoDurationSec = res.durationSec,
                        capturedPreviewBitmap = res.keyFrameBitmap ?: it.capturedPreviewBitmap,
                        videoStatusText = if (res.totalReps > 0) {
                            "Detected ${res.totalReps} reps across ${res.sets.size} set(s)"
                        } else {
                            "No full push-up reps detected. Try a side or 3/4 view with elbows & shoulders visible."
                        },
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isAnalyzingVideo = false,
                        videoProgress = 0f,
                        videoStatusText = err.message ?: "Failed to analyze video.",
                    )
                }
            }
        }
    }

    fun saveToWorkoutLog(fallbackBitmap: Bitmap? = null) {
        val current = _uiState.value
        if (current.isSaving) return

        val setsToSave: List<CompletedPushUpSet> = if (current.mode == PushUpMode.FROM_VIDEO) {
            current.analyzedVideoSets
        } else {
            val updated = synchronized(engine) {
                engine.bankCurrentSet(System.currentTimeMillis())
                engine.currentState()
            }
            _uiState.update { it.copy(counter = updated) }
            updated.completedSets
        }

        val totalReps = setsToSave.sumOf { it.reps }
        if (setsToSave.isEmpty() || totalReps == 0) {
            _uiState.update { it.copy(saveMessage = "No push-up reps to save yet.") }
            return
        }

        val photoBitmap = current.capturedPreviewBitmap ?: fallbackBitmap

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, saveMessage = null) }
            runCatching {
                val now = System.currentTimeMillis()
                if (savedSessionId == null && sessionStartedAtMs < now - 4 * 3_600_000L) {
                    sessionStartedAtMs = now
                }

                val savedUri: Uri? = if (photoBitmap != null) {
                    snapshotSaver.savePushUpSnapshot(
                        sourceBitmap = photoBitmap,
                        sets = setsToSave,
                        totalReps = totalReps,
                        goalReps = current.goalTotalReps,
                    ).getOrNull()
                } else {
                    null
                }

                val existing = workoutDao.findExerciseByNameLike("push-up")
                    ?: workoutDao.findExerciseByNameLike("pushup")
                val exerciseId = existing?.id ?: workoutDao.insertExercises(
                    listOf(
                        ExerciseEntity(
                            name = "Push-Up",
                            primaryMuscle = MuscleGroup.CHEST,
                            secondaryMuscles = listOf(MuscleGroup.TRICEPS, MuscleGroup.FRONT_DELTS),
                            equipment = Equipment.BODYWEIGHT,
                            movementPattern = MovementPattern.HORIZONTAL_PUSH,
                            loadBasis = LoadBasis.BODYWEIGHT,
                            notes = "Auto-counted via Flekx AI Push-Up Counter (Goal: 3 sets / 100 reps)",
                        ),
                    ),
                ).first()

                val setBreakdown = setsToSave.joinToString(" · ") { "S${it.setNumber}:${it.reps}" }
                val noteText = buildString {
                    append("AI Counter · $setBreakdown · $totalReps/${current.goalTotalReps} reps")
                    if (savedUri != null) append(" · Photo: $savedUri")
                }

                val existingSessionId = savedSessionId
                val sessionId = if (existingSessionId != null) {
                    workoutDao.deleteSetsForSession(existingSessionId)
                    workoutDao.insertSession(
                        WorkoutSessionEntity(
                            id = existingSessionId,
                            title = "Push-Ups · $totalReps/${current.goalTotalReps} (${setsToSave.size} Sets)",
                            startedAt = sessionStartedAtMs.coerceAtMost(now),
                            endedAt = now,
                            notes = noteText,
                        ),
                    )
                } else {
                    workoutDao.insertSession(
                        WorkoutSessionEntity(
                            title = "Push-Ups · $totalReps/${current.goalTotalReps} (${setsToSave.size} Sets)",
                            startedAt = sessionStartedAtMs.coerceAtMost(now),
                            endedAt = now,
                            notes = noteText,
                        ),
                    )
                }

                val loggedSets = setsToSave.mapIndexed { idx, s ->
                    LoggedSetEntity(
                        sessionId = sessionId,
                        exerciseId = exerciseId,
                        setIndex = idx + 1,
                        setType = SetType.WORKING,
                        weightKg = 0.0,
                        reps = s.reps,
                        isCompleted = true,
                    )
                }
                workoutDao.insertLoggedSets(loggedSets)
                savedSessionId = sessionId
                cloudSync.triggerBackgroundPush()
                savedUri
            }.onSuccess { savedUri ->
                val msg = if (savedUri != null) {
                    "Saved proof photo to Pictures/Flekx & logged ${setsToSave.size} sets ($totalReps reps) to Home!"
                } else {
                    "Logged ${setsToSave.size} set(s) ($totalReps reps) to Home Push-Up Log!"
                }
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        savedSnapshotUri = savedUri ?: it.savedSnapshotUri,
                        saveMessage = msg,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        saveMessage = err.message ?: "Failed to save workout.",
                    )
                }
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(saveMessage = null) }
    }
}
