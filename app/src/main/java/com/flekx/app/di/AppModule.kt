package com.flekx.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.flekx.app.data.local.FlekxDatabase
import com.flekx.app.data.local.dao.BiometricsDao
import com.flekx.app.data.local.dao.CoachDao
import com.flekx.app.data.local.dao.NutritionDao
import com.flekx.app.data.local.dao.WorkoutDao
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import okhttp3.OkHttpClient

data class FirebaseServices(
    val auth: FirebaseAuth?,
    val db: FirebaseFirestore?,
)

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `habit_logs` (
                    `date` TEXT NOT NULL,
                    `habitId` TEXT NOT NULL,
                    `completed` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`date`, `habitId`)
                )
                """.trimIndent(),
            )
        }
    }

    @Provides
    @Singleton
    fun provideFlekxDatabase(@ApplicationContext context: Context): FlekxDatabase =
        Room.databaseBuilder(
            context,
            FlekxDatabase::class.java,
            "flekx.db",
        )
            .addMigrations(MIGRATION_2_3)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

    @Provides
    fun provideNutritionDao(db: FlekxDatabase): NutritionDao = db.nutritionDao()

    @Provides
    fun provideWorkoutDao(db: FlekxDatabase): WorkoutDao = db.workoutDao()

    @Provides
    fun provideBiometricsDao(db: FlekxDatabase): BiometricsDao = db.biometricsDao()

    @Provides
    fun provideCoachDao(db: FlekxDatabase): CoachDao = db.coachDao()

    @Provides
    @Singleton
    fun provideFirebaseServices(@ApplicationContext context: Context): FirebaseServices {
        if (FirebaseApp.getApps(context).isEmpty()) {
            return FirebaseServices(auth = null, db = null)
        }
        val auth = runCatching { FirebaseAuth.getInstance() }.getOrNull()
        val db = runCatching { FirebaseFirestore.getInstance("flekx-db") }.getOrNull()
        return FirebaseServices(auth = auth, db = db)
    }
}
