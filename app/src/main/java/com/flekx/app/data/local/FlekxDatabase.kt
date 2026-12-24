package com.flekx.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.flekx.app.data.local.dao.BiometricsDao
import com.flekx.app.data.local.dao.CoachDao
import com.flekx.app.data.local.dao.NutritionDao
import com.flekx.app.data.local.dao.WorkoutDao
import com.flekx.app.data.local.entity.BodyMeasurementEntity
import com.flekx.app.data.local.entity.CoachMemoryEntity
import com.flekx.app.data.local.entity.CoachMessageEntity
import com.flekx.app.data.local.entity.CoachProposalEntity
import com.flekx.app.data.local.entity.DailyMetricsEntity
import com.flekx.app.data.local.entity.ExerciseEntity
import com.flekx.app.data.local.entity.FoodItemEntity
import com.flekx.app.data.local.entity.FoodItemFtsEntity
import com.flekx.app.data.local.entity.FoodLogEntryEntity
import com.flekx.app.data.local.entity.HabitLogEntity
import com.flekx.app.data.local.entity.LoggedSetEntity
import com.flekx.app.data.local.entity.NutritionTargetEntity
import com.flekx.app.data.local.entity.ProgramEntity
import com.flekx.app.data.local.entity.RecipeEntity
import com.flekx.app.data.local.entity.RecipeIngredientEntity
import com.flekx.app.data.local.entity.TemplateExerciseEntity
import com.flekx.app.data.local.entity.WorkoutSessionEntity
import com.flekx.app.data.local.entity.WorkoutTemplateEntity

@Database(
    entities = [
        FoodItemEntity::class,
        FoodItemFtsEntity::class,
        RecipeEntity::class,
        RecipeIngredientEntity::class,
        FoodLogEntryEntity::class,
        NutritionTargetEntity::class,
        ExerciseEntity::class,
        ProgramEntity::class,
        WorkoutTemplateEntity::class,
        TemplateExerciseEntity::class,
        WorkoutSessionEntity::class,
        LoggedSetEntity::class,
        DailyMetricsEntity::class,
        BodyMeasurementEntity::class,
        HabitLogEntity::class,
        CoachMemoryEntity::class,
        CoachMessageEntity::class,
        CoachProposalEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class FlekxDatabase : RoomDatabase() {
    abstract fun nutritionDao(): NutritionDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun biometricsDao(): BiometricsDao
    abstract fun coachDao(): CoachDao
}
