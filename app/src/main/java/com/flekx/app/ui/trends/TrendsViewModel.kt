package com.flekx.app.ui.trends

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flekx.app.data.backup.LocalBackupExporter
import com.flekx.app.data.cloud.CloudAggregateSummary
import com.flekx.app.data.cloud.CloudUser
import com.flekx.app.data.cloud.FirebaseAuthRepository
import com.flekx.app.data.cloud.FirestoreCloudSyncRepository
import com.flekx.app.data.local.dao.BiometricsDao
import com.flekx.app.data.local.dao.NutritionDao
import com.flekx.app.data.local.dao.WorkoutDao
import com.flekx.app.data.local.model.MuscleGroup
import com.flekx.app.data.local.model.SetType
import com.flekx.app.data.preferences.UserPreferencesRepository
import com.flekx.app.domain.engine.TrainingMath
import com.flekx.app.domain.engine.VolumeSetInput
import com.flekx.app.domain.model.WeightUnit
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
import kotlinx.coroutines.launch

data class TrendsUiState(
    val weightUnit: WeightUnit = WeightUnit.LB,
    val geminiModel: String = "gemini-4-neon",
    val hasGeminiKey: Boolean = false,
    val latestScaleWeightKg: Double? = null,
    val latestTrendWeightKg: Double? = null,
    val estimatedTdeeKcal: Double? = null,
    val targetKcal: Double = 2400.0,
    val weeklyPlannedVolume: List<Pair<MuscleGroup, Double>> = emptyList(),
    val backupStatusMessage: String? = null,
    val isExporting: Boolean = false,
    val cloudUser: CloudUser? = null,
    val lastCloudSyncAt: Long = 0L,
    val cloudSummary: CloudAggregateSummary? = null,
    val isSyncing: Boolean = false,
    val syncStatusMessage: String? = null,
    val syncErrorMessage: String? = null,
)

private data class CloudUiMeta(
    val user: CloudUser?,
    val lastSyncAt: Long,
    val summary: CloudAggregateSummary?,
    val isSyncing: Boolean,
    val statusMsg: String?,
    val errorMsg: String?,
)

@HiltViewModel
class TrendsViewModel @Inject constructor(
    biometricsDao: BiometricsDao,
    nutritionDao: NutritionDao,
    workoutDao: WorkoutDao,
    private val prefsRepo: UserPreferencesRepository,
    private val backupExporter: LocalBackupExporter,
    private val authRepo: FirebaseAuthRepository,
    private val cloudSyncRepo: FirestoreCloudSyncRepository,
) : ViewModel() {

    private val backupMessage = MutableStateFlow<String?>(null)
    private val isExporting = MutableStateFlow(false)
    private val isSyncing = MutableStateFlow(false)
    private val syncStatusMessage = MutableStateFlow<String?>(null)
    private val syncErrorMessage = MutableStateFlow<String?>(null)
    private val cloudSummary = MutableStateFlow<CloudAggregateSummary?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val templatesFlow = workoutDao.observeActiveProgram().flatMapLatest { program ->
        if (program == null) flowOf(emptyList())
        else workoutDao.observeTemplatesWithExercises(program.id)
    }

    private val cloudMetaFlow = combine(
        combine(authRepo.currentUser, prefsRepo.lastCloudSyncAt, cloudSummary) { u, t, s ->
            Triple(u, t, s)
        },
        combine(isSyncing, syncStatusMessage, syncErrorMessage) { sy, msg, err ->
            Triple(sy, msg, err)
        },
    ) { (user, lastSync, summary), (syncing, msg, err) ->
        CloudUiMeta(user, lastSync, summary, syncing, msg, err)
    }

    val uiState: StateFlow<TrendsUiState> = combine(
        combine(prefsRepo.weightUnit, prefsRepo.geminiModel, prefsRepo.geminiApiKey) { u, m, k ->
            Triple(u, m, k)
        },
        combine(biometricsDao.observeLatestMetrics(), nutritionDao.observeLatestTarget(), templatesFlow) { bm, tg, tp ->
            Triple(bm, tg, tp)
        },
        combine(backupMessage, isExporting) { msg, exp -> msg to exp },
        cloudMetaFlow,
    ) { (unit, model, apiKey), (latestMetrics, target, templates), (msg, exp), cloud ->
        val volumeInputs = templates.flatMap { template ->
            template.exercises.flatMap { te ->
                List(te.templateExercise.targetSets) {
                    VolumeSetInput(
                        primaryMuscle = te.exercise.primaryMuscle,
                        secondaryMuscles = te.exercise.secondaryMuscles,
                        setType = SetType.WORKING,
                    )
                }
            }
        }
        val volumeMap = TrainingMath.calculateMuscleVolume(volumeInputs)
            .entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }

        TrendsUiState(
            weightUnit = unit,
            geminiModel = model,
            hasGeminiKey = apiKey.isNotBlank(),
            latestScaleWeightKg = latestMetrics?.scaleWeightKg,
            latestTrendWeightKg = latestMetrics?.trendWeightKg,
            estimatedTdeeKcal = latestMetrics?.estimatedTdeeKcal,
            targetKcal = target?.kcalTarget ?: 2400.0,
            weeklyPlannedVolume = volumeMap,
            backupStatusMessage = msg,
            isExporting = exp,
            cloudUser = cloud.user,
            lastCloudSyncAt = cloud.lastSyncAt,
            cloudSummary = cloud.summary,
            isSyncing = cloud.isSyncing,
            syncStatusMessage = cloud.statusMsg,
            syncErrorMessage = cloud.errorMsg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TrendsUiState(),
    )

    init {
        viewModelScope.launch {
            authRepo.currentUser.collect { user ->
                if (user != null) {
                    refreshCloudSummary()
                } else {
                    cloudSummary.value = null
                }
            }
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        viewModelScope.launch {
            isSyncing.value = true
            syncErrorMessage.value = null
            syncStatusMessage.value = null
            authRepo.signInWithGoogle(activityContext)
                .onSuccess { user ->
                    syncStatusMessage.value = "Signed in as ${user.email}. Syncing..."
                    val syncRes = cloudSyncRepo.syncBidirectional()
                    syncRes.onSuccess { stats ->
                        syncStatusMessage.value = "Synced: ${stats.pushedCount} pushed · ${stats.pulledCount} restored"
                        refreshCloudSummary()
                    }.onFailure { err ->
                        syncErrorMessage.value = err.message ?: "Cloud sync failed"
                    }
                }
                .onFailure { err ->
                    syncErrorMessage.value = err.message ?: "Google Sign-In failed"
                }
            isSyncing.value = false
        }
    }

    fun syncNow() {
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            syncErrorMessage.value = null
            cloudSyncRepo.syncBidirectional()
                .onSuccess { stats ->
                    syncStatusMessage.value = "Synced (${stats.pushedCount} pushed · ${stats.pulledCount} pulled)"
                    refreshCloudSummary()
                }
                .onFailure { err ->
                    syncErrorMessage.value = err.message ?: "Sync failed"
                }
            isSyncing.value = false
        }
    }

    fun restoreFromCloud() {
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            syncErrorMessage.value = null
            cloudSyncRepo.pullCloudToLocal()
                .onSuccess { stats ->
                    syncStatusMessage.value = "Restored ${stats.pulledCount} records from flekx-db"
                    refreshCloudSummary()
                }
                .onFailure { err ->
                    syncErrorMessage.value = err.message ?: "Restore failed"
                }
            isSyncing.value = false
        }
    }

    fun signOut() {
        authRepo.signOut()
        cloudSummary.value = null
        syncStatusMessage.value = null
        syncErrorMessage.value = null
    }

    private suspend fun refreshCloudSummary() {
        cloudSyncRepo.fetchCloudAggregateSummary()
            .onSuccess { cloudSummary.value = it }
    }

    fun setWeightUnit(unit: WeightUnit) {
        viewModelScope.launch {
            prefsRepo.setWeightUnit(unit)
        }
    }

    fun setGeminiModel(model: String) {
        viewModelScope.launch {
            prefsRepo.setGeminiModel(model)
        }
    }

    fun exportBackup() {
        viewModelScope.launch {
            isExporting.value = true
            backupMessage.value = null
            runCatching { backupExporter.exportBackup() }
                .onSuccess { path -> backupMessage.value = "Exported to: $path" }
                .onFailure { err -> backupMessage.value = "Backup failed: ${err.message}" }
            isExporting.value = false
        }
    }
}
