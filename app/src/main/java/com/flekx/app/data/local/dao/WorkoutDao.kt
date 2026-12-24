package com.flekx.app.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import com.flekx.app.data.local.entity.ExerciseEntity
import com.flekx.app.data.local.entity.LoggedSetEntity
import com.flekx.app.data.local.entity.ProgramEntity
import com.flekx.app.data.local.entity.TemplateExerciseEntity
import com.flekx.app.data.local.entity.WorkoutSessionEntity
import com.flekx.app.data.local.entity.WorkoutTemplateEntity
import kotlinx.coroutines.flow.Flow

data class TemplateExerciseWithDetails(
    @Embedded val templateExercise: TemplateExerciseEntity,
    @Relation(
        parentColumn = "exerciseId",
        entityColumn = "id",
    )
    val exercise: ExerciseEntity,
)

data class TemplateWithExercises(
    @Embedded val template: WorkoutTemplateEntity,
    @Relation(
        entity = TemplateExerciseEntity::class,
        parentColumn = "id",
        entityColumn = "templateId",
    )
    val exercises: List<TemplateExerciseWithDetails>,
)

data class SessionWithSets(
    @Embedded val session: WorkoutSessionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "sessionId",
    )
    val sets: List<LoggedSetEntity>,
)

@Dao
interface WorkoutDao {
    @Query("SELECT COUNT(*) FROM exercises")
    suspend fun exerciseCount(): Int

    @Query("SELECT * FROM exercises ORDER BY name ASC")
    fun observeAllExercises(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises ORDER BY name ASC")
    suspend fun getAllExercises(): List<ExerciseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercises(exercises: List<ExerciseEntity>): List<Long>

    @Query("SELECT * FROM programs WHERE isActive = 1 ORDER BY id DESC LIMIT 1")
    fun observeActiveProgram(): Flow<ProgramEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgram(program: ProgramEntity): Long

    @Transaction
    @Query("SELECT * FROM workout_templates WHERE programId = :programId ORDER BY dayOrder ASC")
    fun observeTemplatesWithExercises(programId: Long): Flow<List<TemplateWithExercises>>

    @Query("SELECT * FROM workout_templates ORDER BY dayOrder ASC")
    suspend fun getAllTemplates(): List<WorkoutTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: WorkoutTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplateExercises(items: List<TemplateExerciseEntity>)

    @Query("SELECT * FROM workout_sessions ORDER BY startedAt DESC")
    suspend fun getAllSessions(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM workout_sessions ORDER BY startedAt DESC LIMIT :limit")
    fun observeRecentSessions(limit: Int = 20): Flow<List<WorkoutSessionEntity>>

    @Query("SELECT * FROM workout_sessions WHERE startedAt >= :startMillis AND startedAt <= :endMillis ORDER BY startedAt ASC")
    fun observeSessionsInRange(startMillis: Long, endMillis: Long): Flow<List<WorkoutSessionEntity>>

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE startedAt >= :startMillis AND startedAt <= :endMillis ORDER BY startedAt ASC")
    fun observeSessionsWithSetsInRange(startMillis: Long, endMillis: Long): Flow<List<SessionWithSets>>

    @Query("DELETE FROM logged_sets WHERE sessionId = :sessionId")
    suspend fun deleteSetsForSession(sessionId: Long)

    @Query("DELETE FROM workout_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Query("SELECT * FROM workout_sessions ORDER BY startedAt DESC LIMIT :limit")
    suspend fun getRecentSessions(limit: Int = 15): List<WorkoutSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoggedSets(sets: List<LoggedSetEntity>)

    @Query("SELECT * FROM logged_sets WHERE sessionId = :sessionId ORDER BY setIndex ASC")
    suspend fun getSetsForSession(sessionId: Long): List<LoggedSetEntity>

    @Query(
        """
        SELECT logged_sets.* FROM logged_sets
        JOIN workout_sessions ON logged_sets.sessionId = workout_sessions.id
        WHERE logged_sets.exerciseId = :exerciseId AND logged_sets.isCompleted = 1
        ORDER BY workout_sessions.startedAt DESC, logged_sets.setIndex ASC
        LIMIT :limit
        """,
    )
    suspend fun getLatestCompletedSetsForExercise(exerciseId: Long, limit: Int = 10): List<LoggedSetEntity>

    @Transaction
    @Query("SELECT * FROM workout_templates WHERE id = :templateId LIMIT 1")
    suspend fun getTemplateWithExercisesById(templateId: Long): TemplateWithExercises?

    @Query("SELECT * FROM exercises WHERE LOWER(name) LIKE '%' || LOWER(:query) || '%' LIMIT 1")
    suspend fun findExerciseByNameLike(query: String): ExerciseEntity?

    @Query("SELECT * FROM logged_sets ORDER BY id ASC")
    suspend fun getAllLoggedSets(): List<LoggedSetEntity>
}
