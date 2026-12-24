package com.flekx.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.flekx.app.data.local.model.GoalType
import com.flekx.app.domain.model.WeightUnit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.flekxDataStore: DataStore<Preferences> by preferencesDataStore(name = "flekx_prefs")

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val WEIGHT_UNIT = stringPreferencesKey("weight_unit")
        val GOAL_TYPE = stringPreferencesKey("goal_type")
        val COACH_STYLE = stringPreferencesKey("coach_style")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val LAST_CLOUD_SYNC_AT = longPreferencesKey("last_cloud_sync_at")
        val LAST_HEALTH_CONNECT_SYNC_AT = longPreferencesKey("last_health_connect_sync_at")
        val DAILY_STEP_GOAL = intPreferencesKey("daily_step_goal")
        val PREFERRED_STEPS_SOURCE = stringPreferencesKey("preferred_steps_source")
    }

    val weightUnit: Flow<WeightUnit> = context.flekxDataStore.data.map { prefs ->
        prefs[Keys.WEIGHT_UNIT]?.let { runCatching { WeightUnit.valueOf(it) }.getOrNull() }
            ?: WeightUnit.LB
    }

    val goalType: Flow<GoalType> = context.flekxDataStore.data.map { prefs ->
        prefs[Keys.GOAL_TYPE]?.let { runCatching { GoalType.valueOf(it) }.getOrNull() }
            ?: GoalType.MAINTAIN
    }

    val coachStyle: Flow<String> = context.flekxDataStore.data.map { prefs ->
        prefs[Keys.COACH_STYLE] ?: "Evidence-Based & Direct"
    }

    val geminiApiKey: Flow<String> = context.flekxDataStore.data.map { prefs ->
        prefs[Keys.GEMINI_API_KEY] ?: ""
    }

    val geminiModel: Flow<String> = context.flekxDataStore.data.map { prefs ->
        prefs[Keys.GEMINI_MODEL] ?: "gemini-4-neon"
    }

    val lastCloudSyncAt: Flow<Long> = context.flekxDataStore.data.map { prefs ->
        prefs[Keys.LAST_CLOUD_SYNC_AT] ?: 0L
    }

    val lastHealthConnectSyncAt: Flow<Long> = context.flekxDataStore.data.map { prefs ->
        prefs[Keys.LAST_HEALTH_CONNECT_SYNC_AT] ?: 0L
    }

    val dailyStepGoal: Flow<Int> = context.flekxDataStore.data.map { prefs ->
        prefs[Keys.DAILY_STEP_GOAL] ?: 10_000
    }

    val preferredStepsSource: Flow<String> = context.flekxDataStore.data.map { prefs ->
        prefs[Keys.PREFERRED_STEPS_SOURCE] ?: ""
    }

    suspend fun getGeminiApiKeyOnce(): String = geminiApiKey.first()

    suspend fun getGeminiModelOnce(): String = geminiModel.first()

    suspend fun setWeightUnit(unit: WeightUnit) {
        context.flekxDataStore.edit { it[Keys.WEIGHT_UNIT] = unit.name }
    }

    suspend fun setGoalType(goalType: GoalType) {
        context.flekxDataStore.edit { it[Keys.GOAL_TYPE] = goalType.name }
    }

    suspend fun setCoachStyle(style: String) {
        context.flekxDataStore.edit { it[Keys.COACH_STYLE] = style }
    }

    suspend fun setGeminiApiKey(apiKey: String) {
        context.flekxDataStore.edit { it[Keys.GEMINI_API_KEY] = apiKey.trim() }
    }

    suspend fun setGeminiModel(model: String) {
        context.flekxDataStore.edit { it[Keys.GEMINI_MODEL] = model }
    }

    suspend fun setLastCloudSyncAt(epochMillis: Long) {
        context.flekxDataStore.edit { it[Keys.LAST_CLOUD_SYNC_AT] = epochMillis }
    }

    suspend fun setLastHealthConnectSyncAt(epochMillis: Long) {
        context.flekxDataStore.edit { it[Keys.LAST_HEALTH_CONNECT_SYNC_AT] = epochMillis }
    }

    suspend fun setDailyStepGoal(steps: Int) {
        context.flekxDataStore.edit { it[Keys.DAILY_STEP_GOAL] = steps.coerceAtLeast(1000) }
    }

    suspend fun setPreferredStepsSource(sourceKey: String) {
        context.flekxDataStore.edit { it[Keys.PREFERRED_STEPS_SOURCE] = sourceKey }
    }
}
