package com.flekx.app.ui.workouts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flekx.app.data.local.dao.TemplateWithExercises
import com.flekx.app.data.local.dao.WorkoutDao
import com.flekx.app.data.local.entity.ExerciseEntity
import com.flekx.app.data.local.entity.ProgramEntity
import com.flekx.app.data.local.entity.WorkoutSessionEntity
import com.flekx.app.data.local.model.MuscleGroup
import com.flekx.app.domain.engine.isPushUpSession
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

enum class MuscleFilterGroup(val label: String, val muscles: Set<MuscleGroup>) {
    ALL("All", emptySet()),
    CHEST("Chest", setOf(MuscleGroup.CHEST)),
    BACK("Back", setOf(MuscleGroup.LATS, MuscleGroup.UPPER_BACK)),
    QUADS("Quads", setOf(MuscleGroup.QUADS)),
    HAMSTRINGS("Hamstrings", setOf(MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES)),
    SHOULDERS("Shoulders", setOf(MuscleGroup.FRONT_DELTS, MuscleGroup.SIDE_DELTS, MuscleGroup.REAR_DELTS)),
    ARMS("Arms", setOf(MuscleGroup.BICEPS, MuscleGroup.TRICEPS, MuscleGroup.FOREARMS)),
    CORE("Core & Calves", setOf(MuscleGroup.ABS, MuscleGroup.CALVES)),
}

data class WorkoutsUiState(
    val activeProgram: ProgramEntity? = null,
    val templates: List<TemplateWithExercises> = emptyList(),
    val recentSessions: List<WorkoutSessionEntity> = emptyList(),
    val selectedFilter: MuscleFilterGroup = MuscleFilterGroup.ALL,
    val filteredExercises: List<ExerciseEntity> = emptyList(),
)

@HiltViewModel
class WorkoutsViewModel @Inject constructor(
    workoutDao: WorkoutDao,
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(MuscleFilterGroup.ALL)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val templatesFlow = workoutDao.observeActiveProgram().flatMapLatest { program ->
        if (program == null) flowOf(null to emptyList())
        else workoutDao.observeTemplatesWithExercises(program.id).combine(flowOf(program)) { templates, prog ->
            prog to templates
        }
    }

    val uiState: StateFlow<WorkoutsUiState> = combine(
        templatesFlow,
        workoutDao.observeRecentSessions(10),
        workoutDao.observeAllExercises(),
        selectedFilter,
    ) { (program, templates), sessions, exercises, filter ->
        val filtered = if (filter == MuscleFilterGroup.ALL) {
            exercises
        } else {
            exercises.filter { it.primaryMuscle in filter.muscles }
        }
        WorkoutsUiState(
            activeProgram = program,
            templates = templates,
            recentSessions = sessions.filterNot { it.isPushUpSession() },
            selectedFilter = filter,
            filteredExercises = filtered,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WorkoutsUiState(),
    )

    fun selectFilter(filter: MuscleFilterGroup) {
        selectedFilter.value = filter
    }
}
