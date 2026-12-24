package com.flekx.app.ui.workouts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flekx.app.data.cloud.FirestoreCloudSyncRepository
import com.flekx.app.data.local.dao.WorkoutDao
import com.flekx.app.data.local.entity.ExerciseEntity
import com.flekx.app.data.local.entity.LoggedSetEntity
import com.flekx.app.data.local.entity.WorkoutSessionEntity
import com.flekx.app.data.local.model.SetType
import com.flekx.app.domain.engine.TrainingMath
import com.flekx.app.domain.model.UnitConverter
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ActiveSetUi(
    val setIndex: Int,
    val weightText: String,
    val repsText: String,
    val rir: Double? = 2.0,
    val isCompleted: Boolean = false,
)

data class ActiveExerciseUi(
    val exercise: ExerciseEntity,
    val repMin: Int,
    val repMax: Int,
    val targetRir: Double,
    val restSeconds: Int,
    val previousHint: String,
    val sets: List<ActiveSetUi>,
    val readyToProgress: Boolean = false,
)

data class ActiveWorkoutUiState(
    val templateId: Long = 0L,
    val title: String = "Workout",
    val isTrainerDay: Boolean = false,
    val startedAt: Long = System.currentTimeMillis(),
    val exercises: List<ActiveExerciseUi> = emptyList(),
    val restRemainingSeconds: Int = 0,
    val restTotalSeconds: Int = 0,
    val isSaving: Boolean = false,
    val isLoaded: Boolean = false,
)

@HiltViewModel
class ActiveWorkoutViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val workoutDao: WorkoutDao,
    private val cloudSync: FirestoreCloudSyncRepository,
) : ViewModel() {

    private val templateId: Long = checkNotNull(savedStateHandle.get<Long>("templateId"))
    private val _uiState = MutableStateFlow(ActiveWorkoutUiState(templateId = templateId))
    val uiState: StateFlow<ActiveWorkoutUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null

    init {
        loadTemplate()
    }

    private fun loadTemplate() {
        viewModelScope.launch {
            val loaded = workoutDao.getTemplateWithExercisesById(templateId) ?: return@launch
            val sorted = loaded.exercises.sortedBy { it.templateExercise.sortOrder }

            val exerciseCards = sorted.map { item ->
                val latestSets = workoutDao.getLatestCompletedSetsForExercise(item.exercise.id, limit = 8)
                val latestSessionId = latestSets.firstOrNull()?.sessionId
                val prevSessionSets = if (latestSessionId != null) {
                    latestSets.filter { it.sessionId == latestSessionId }.sortedBy { it.setIndex }
                } else {
                    emptyList()
                }

                val defaultWeightLb = prevSessionSets.firstOrNull()?.let {
                    UnitConverter.kgToLb(it.weightKg)
                } ?: item.exercise.baselineWeightLb ?: 0.0

                val weightStr = formatWeightInput(defaultWeightLb)
                val defaultReps = item.templateExercise.repMin.toString()

                val sets = List(item.templateExercise.targetSets) { idx ->
                    val prev = prevSessionSets.getOrNull(idx)
                    ActiveSetUi(
                        setIndex = idx + 1,
                        weightText = prev?.let { formatWeightInput(UnitConverter.kgToLb(it.weightKg)) } ?: weightStr,
                        repsText = prev?.reps?.toString() ?: defaultReps,
                        rir = item.templateExercise.targetRir,
                        isCompleted = false,
                    )
                }

                val hint = if (prevSessionSets.isNotEmpty()) {
                    "Last: ${prevSessionSets.joinToString(", ") { "${formatWeightInput(UnitConverter.kgToLb(it.weightKg))}×${it.reps}" }}"
                } else if (item.exercise.baselineWeightLb != null) {
                    "Baseline: ${formatWeightInput(item.exercise.baselineWeightLb)} lb (${item.exercise.loadBasis.shortLabel})"
                } else {
                    "No prior log yet"
                }

                ActiveExerciseUi(
                    exercise = item.exercise,
                    repMin = item.templateExercise.repMin,
                    repMax = item.templateExercise.repMax,
                    targetRir = item.templateExercise.targetRir,
                    restSeconds = item.templateExercise.restSeconds,
                    previousHint = hint,
                    sets = sets,
                )
            }

            _uiState.update {
                it.copy(
                    title = loaded.template.name,
                    isTrainerDay = loaded.template.isTrainerDay,
                    startedAt = System.currentTimeMillis(),
                    exercises = exerciseCards,
                    isLoaded = true,
                )
            }
        }
    }

    fun updateSetWeight(exerciseId: Long, setIndex: Int, value: String) {
        updateExerciseSets(exerciseId) { sets ->
            sets.map { if (it.setIndex == setIndex) it.copy(weightText = value) else it }
        }
    }

    fun updateSetReps(exerciseId: Long, setIndex: Int, value: String) {
        updateExerciseSets(exerciseId) { sets ->
            sets.map { if (it.setIndex == setIndex) it.copy(repsText = value) else it }
        }
    }

    fun cycleSetRir(exerciseId: Long, setIndex: Int) {
        val cycle = listOf<Double?>(2.0, 1.0, 0.0, 3.0, null)
        updateExerciseSets(exerciseId) { sets ->
            sets.map { s ->
                if (s.setIndex == setIndex) {
                    val nextIdx = (cycle.indexOf(s.rir) + 1) % cycle.size
                    s.copy(rir = cycle[nextIdx])
                } else {
                    s
                }
            }
        }
    }

    fun toggleSetCompleted(exerciseId: Long, setIndex: Int) {
        var startedRestSeconds: Int? = null
        _uiState.update { state ->
            val updatedExercises = state.exercises.map { ex ->
                if (ex.exercise.id != exerciseId) ex
                else {
                    val newSets = ex.sets.map { s ->
                        if (s.setIndex == setIndex) {
                            val nowCompleted = !s.isCompleted
                            if (nowCompleted) startedRestSeconds = ex.restSeconds
                            s.copy(isCompleted = nowCompleted)
                        } else {
                            s
                        }
                    }
                    val completedReps = newSets.filter { it.isCompleted }.mapNotNull { it.repsText.toIntOrNull() }
                    val ready = completedReps.size >= ex.sets.size &&
                        TrainingMath.shouldProgressDoubleProgression(completedReps, ex.repMax)
                    ex.copy(sets = newSets, readyToProgress = ready)
                }
            }
            state.copy(exercises = updatedExercises)
        }
        startedRestSeconds?.let { startRestTimer(it) }
    }

    fun addSet(exerciseId: Long) {
        updateExerciseSets(exerciseId) { sets ->
            val last = sets.lastOrNull()
            sets + ActiveSetUi(
                setIndex = sets.size + 1,
                weightText = last?.weightText ?: "0",
                repsText = last?.repsText ?: "10",
                rir = last?.rir ?: 2.0,
                isCompleted = false,
            )
        }
    }

    fun adjustRestTimer(deltaSeconds: Int) {
        val next = (_uiState.value.restRemainingSeconds + deltaSeconds).coerceAtLeast(0)
        if (next == 0) {
            skipRestTimer()
        } else {
            startRestTimer(next)
        }
    }

    fun skipRestTimer() {
        timerJob?.cancel()
        _uiState.update { it.copy(restRemainingSeconds = 0, restTotalSeconds = 0) }
    }

    private fun startRestTimer(seconds: Int) {
        timerJob?.cancel()
        _uiState.update { it.copy(restRemainingSeconds = seconds, restTotalSeconds = seconds) }
        timerJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _uiState.update { it.copy(restRemainingSeconds = remaining) }
            }
            _uiState.update { it.copy(restTotalSeconds = 0) }
        }
    }

    fun finishWorkout(onFinished: () -> Unit) {
        val current = _uiState.value
        if (current.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val sessionId = workoutDao.insertSession(
                WorkoutSessionEntity(
                    templateId = current.templateId,
                    title = current.title,
                    startedAt = current.startedAt,
                    endedAt = System.currentTimeMillis(),
                ),
            )

            val setsToSave = mutableListOf<LoggedSetEntity>()
            for (ex in current.exercises) {
                val history = workoutDao.getLatestCompletedSetsForExercise(ex.exercise.id, 30)
                    .map { it.weightKg to it.reps }

                ex.sets.filter { it.isCompleted }.forEach { s ->
                    val weightLb = s.weightText.toDoubleOrNull() ?: 0.0
                    val reps = s.repsText.toIntOrNull() ?: 0
                    if (reps > 0) {
                        val weightKg = UnitConverter.lbToKg(weightLb)
                        val pr = TrainingMath.isNewPr(weightKg, reps, history)
                        setsToSave.add(
                            LoggedSetEntity(
                                sessionId = sessionId,
                                exerciseId = ex.exercise.id,
                                setIndex = s.setIndex,
                                setType = SetType.WORKING,
                                weightKg = weightKg,
                                reps = reps,
                                rir = s.rir,
                                isCompleted = true,
                                e1rmKg = TrainingMath.estimateE1rm(weightKg, reps),
                                isPr = pr.anyPr,
                            ),
                        )
                    }
                }
            }
            if (setsToSave.isNotEmpty()) {
                workoutDao.insertLoggedSets(setsToSave)
            }
            cloudSync.triggerBackgroundPush()
            timerJob?.cancel()
            onFinished()
        }
    }

    private fun updateExerciseSets(exerciseId: Long, transform: (List<ActiveSetUi>) -> List<ActiveSetUi>) {
        _uiState.update { state ->
            state.copy(
                exercises = state.exercises.map { ex ->
                    if (ex.exercise.id != exerciseId) ex
                    else {
                        val newSets = transform(ex.sets)
                        val completedReps = newSets.filter { it.isCompleted }.mapNotNull { it.repsText.toIntOrNull() }
                        val ready = completedReps.size >= newSets.size &&
                            TrainingMath.shouldProgressDoubleProgression(completedReps, ex.repMax)
                        ex.copy(sets = newSets, readyToProgress = ready)
                    }
                },
            )
        }
    }

    private fun formatWeightInput(lb: Double): String =
        if (lb % 1.0 == 0.0) lb.toInt().toString() else String.format(Locale.US, "%.1f", lb)
}
