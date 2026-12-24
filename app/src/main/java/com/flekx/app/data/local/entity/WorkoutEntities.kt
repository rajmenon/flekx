package com.flekx.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.flekx.app.data.local.model.Equipment
import com.flekx.app.data.local.model.LoadBasis
import com.flekx.app.data.local.model.MovementPattern
import com.flekx.app.data.local.model.MuscleGroup
import com.flekx.app.data.local.model.SetType
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "exercises",
    indices = [Index("primaryMuscle"), Index("name")],
)
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val primaryMuscle: MuscleGroup,
    val secondaryMuscles: List<MuscleGroup> = emptyList(),
    val equipment: Equipment,
    val movementPattern: MovementPattern,
    val progressionType: String = "DOUBLE_PROGRESSION",
    val loadBasis: LoadBasis = LoadBasis.TOTAL_STACK,
    val machineStation: String? = null,
    val baselineWeightLb: Double? = null,
    val notes: String? = null,
)

@Serializable
@Entity(tableName = "programs")
data class ProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startDate: String,
    val weeksCount: Int = 6,
    val deloadWeekIndex: Int = 6,
    val goalFocus: String = "Hypertrophy",
    val isActive: Boolean = true,
)

@Serializable
@Entity(
    tableName = "workout_templates",
    foreignKeys = [
        ForeignKey(
            entity = ProgramEntity::class,
            parentColumns = ["id"],
            childColumns = ["programId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("programId")],
)
data class WorkoutTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val programId: Long,
    val name: String,
    val dayOrder: Int,
    val dayOfWeekLabel: String? = null,
    val isTrainerDay: Boolean = false,
    val notes: String? = null,
)

@Serializable
@Entity(
    tableName = "template_exercises",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutTemplateEntity::class,
            parentColumns = ["id"],
            childColumns = ["templateId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("templateId"), Index("exerciseId")],
)
data class TemplateExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val templateId: Long,
    val exerciseId: Long,
    val sortOrder: Int,
    val targetSets: Int,
    val repMin: Int,
    val repMax: Int,
    val targetRir: Double = 2.0,
    val restSeconds: Int = 120,
    val supersetGroupId: String? = null,
)

@Serializable
@Entity(
    tableName = "workout_sessions",
    indices = [Index("startedAt"), Index("templateId")],
)
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val templateId: Long? = null,
    val title: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    val bodyweightKg: Double? = null,
    val sessionRpe: Double? = null,
    val readinessScore: Int? = null,
    val notes: String? = null,
)

@Serializable
@Entity(
    tableName = "logged_sets",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId"), Index("exerciseId")],
)
data class LoggedSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: Long,
    val setIndex: Int,
    val setType: SetType = SetType.WORKING,
    val weightKg: Double,
    val reps: Int,
    val rir: Double? = null,
    val rpe: Double? = null,
    val isCompleted: Boolean = true,
    val e1rmKg: Double = 0.0,
    val isPr: Boolean = false,
)
