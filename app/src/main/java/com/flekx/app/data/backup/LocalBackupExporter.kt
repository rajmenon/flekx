package com.flekx.app.data.backup

import android.content.Context
import android.os.Environment
import com.flekx.app.data.local.dao.BiometricsDao
import com.flekx.app.data.local.dao.CoachDao
import com.flekx.app.data.local.dao.NutritionDao
import com.flekx.app.data.local.dao.WorkoutDao
import com.flekx.app.data.local.entity.CoachMemoryEntity
import com.flekx.app.data.local.entity.DailyMetricsEntity
import com.flekx.app.data.local.entity.FoodItemEntity
import com.flekx.app.data.local.entity.FoodLogEntryEntity
import com.flekx.app.data.local.entity.LoggedSetEntity
import com.flekx.app.data.local.entity.NutritionTargetEntity
import com.flekx.app.data.local.entity.WorkoutSessionEntity
import com.flekx.app.data.local.entity.WorkoutTemplateEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class FlekxBackupSnapshot(
    val exportedAt: String,
    val schemaVersion: Int = 1,
    val foods: List<FoodItemEntity>,
    val foodLogs: List<FoodLogEntryEntity>,
    val nutritionTargets: List<NutritionTargetEntity>,
    val workoutTemplates: List<WorkoutTemplateEntity>,
    val workoutSessions: List<WorkoutSessionEntity>,
    val loggedSets: List<LoggedSetEntity>,
    val dailyMetrics: List<DailyMetricsEntity>,
    val coachMemories: List<CoachMemoryEntity>,
)

@Singleton
class LocalBackupExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val nutritionDao: NutritionDao,
    private val workoutDao: WorkoutDao,
    private val biometricsDao: BiometricsDao,
    private val coachDao: CoachDao,
) {
    private val json = Json { prettyPrint = true }

    suspend fun exportBackup(): String = withContext(Dispatchers.IO) {
        val now = LocalDateTime.now()
        val snapshot = FlekxBackupSnapshot(
            exportedAt = now.toString(),
            foods = nutritionDao.getAllFoods(),
            foodLogs = nutritionDao.getAllFoodLogs(),
            nutritionTargets = nutritionDao.getAllTargets(),
            workoutTemplates = workoutDao.getAllTemplates(),
            workoutSessions = workoutDao.getAllSessions(),
            loggedSets = workoutDao.getAllLoggedSets(),
            dailyMetrics = biometricsDao.getAllDailyMetrics(),
            coachMemories = coachDao.getAllMemories(),
        )

        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            ?: context.filesDir
        val backupDir = File(baseDir, "FlekxBackups").apply { mkdirs() }
        val stamp = now.format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
        val outFile = File(backupDir, "flekx-backup-$stamp.json")
        outFile.writeText(json.encodeToString(snapshot))
        outFile.absolutePath
    }
}
