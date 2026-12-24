package com.flekx.app.ui.nutrition

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flekx.app.data.ai.AiParsedFoodItem
import com.flekx.app.data.ai.AiParsedMeal
import com.flekx.app.data.ai.FlekxAiService
import com.flekx.app.data.cloud.FirestoreCloudSyncRepository
import com.flekx.app.data.local.dao.NutritionDao
import com.flekx.app.data.local.entity.FoodItemEntity
import com.flekx.app.data.local.entity.FoodLogEntryEntity
import com.flekx.app.data.local.entity.NutritionTargetEntity
import com.flekx.app.data.preferences.UserPreferencesRepository
import com.flekx.app.domain.engine.MacroTotals
import com.flekx.app.domain.engine.NutritionMath
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AiScanState(
    val description: String = "",
    val imagePreviewBitmap: Bitmap? = null,
    val imageBase64: String? = null,
    val isAnalyzing: Boolean = false,
    val parsedMeal: AiParsedMeal? = null,
    val errorMessage: String? = null,
)

data class NutritionUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val logs: List<FoodLogEntryEntity> = emptyList(),
    val totals: MacroTotals = MacroTotals(),
    val target: NutritionTargetEntity? = null,
    val searchQuery: String = "",
    val searchResults: List<FoodItemEntity> = emptyList(),
    val hasGeminiApiKey: Boolean = false,
    val aiScan: AiScanState = AiScanState(),
)

@HiltViewModel
class NutritionViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val nutritionDao: NutritionDao,
    private val aiService: FlekxAiService,
    private val prefsRepo: UserPreferencesRepository,
    private val cloudSync: FirestoreCloudSyncRepository,
) : ViewModel() {

    private val selectedDate = MutableStateFlow(LocalDate.now())
    private val searchQuery = MutableStateFlow("")
    private val aiScanState = MutableStateFlow(AiScanState())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val logsForDate = selectedDate.flatMapLatest { date ->
        nutritionDao.observeLogsForDate(date.toString())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val searchResultsFlow = combine(
        searchQuery,
        nutritionDao.observeFrequentFoods(),
    ) { query, frequent ->
        query to frequent
    }.mapLatest { (query, frequent) ->
        val fts = buildFtsPrefixQuery(query)
        if (fts == null) frequent else nutritionDao.searchFoods(fts)
    }

    val uiState: StateFlow<NutritionUiState> = combine(
        combine(selectedDate, logsForDate, nutritionDao.observeLatestTarget()) { d, l, t -> Triple(d, l, t) },
        combine(searchQuery, searchResultsFlow) { q, r -> q to r },
        prefsRepo.geminiApiKey,
        aiScanState,
    ) { (date, logs, target), (query, results), apiKey, scan ->
        val totals = logs.fold(MacroTotals()) { acc, item ->
            acc + MacroTotals(item.kcal, item.proteinG, item.carbsG, item.fatG, item.fiberG)
        }
        NutritionUiState(
            selectedDate = date,
            logs = logs,
            totals = totals,
            target = target,
            searchQuery = query,
            searchResults = results,
            hasGeminiApiKey = apiKey.isNotBlank(),
            aiScan = scan,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NutritionUiState(),
    )

    fun shiftDate(days: Long) {
        selectedDate.value = selectedDate.value.plusDays(days)
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun updateAiDescription(text: String) {
        aiScanState.value = aiScanState.value.copy(description = text, errorMessage = null)
    }

    fun attachCapturedBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            val encoded = encodeBitmapJpegBase64(bitmap)
            aiScanState.value = aiScanState.value.copy(
                imagePreviewBitmap = bitmap,
                imageBase64 = encoded,
                errorMessage = null,
            )
        }
    }

    fun attachGalleryUri(uri: Uri) {
        viewModelScope.launch {
            val decoded = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
            if (decoded != null) {
                attachCapturedBitmap(decoded)
            } else {
                aiScanState.value = aiScanState.value.copy(errorMessage = "Could not load selected image.")
            }
        }
    }

    fun clearAiImage() {
        aiScanState.value = aiScanState.value.copy(imagePreviewBitmap = null, imageBase64 = null)
    }

    fun analyzeMealWithAi() {
        val current = aiScanState.value
        if (current.isAnalyzing) return
        viewModelScope.launch {
            aiScanState.value = current.copy(isAnalyzing = true, errorMessage = null)
            aiService.parseMeal(current.description, current.imageBase64)
                .onSuccess { parsed ->
                    aiScanState.value = aiScanState.value.copy(
                        isAnalyzing = false,
                        parsedMeal = parsed,
                        errorMessage = null,
                    )
                }
                .onFailure { err ->
                    aiScanState.value = aiScanState.value.copy(
                        isAnalyzing = false,
                        errorMessage = err.message ?: "Failed to analyze meal",
                    )
                }
        }
    }

    fun removeParsedAiItem(index: Int) {
        val meal = aiScanState.value.parsedMeal ?: return
        val updated = meal.items.toMutableList().apply {
            if (index in indices) removeAt(index)
        }
        aiScanState.value = aiScanState.value.copy(parsedMeal = meal.copy(items = updated))
    }

    fun logAllAiItems(onComplete: () -> Unit) {
        val items = aiScanState.value.parsedMeal?.items.orEmpty()
        if (items.isEmpty()) return
        viewModelScope.launch {
            val dateStr = selectedDate.value.toString()
            val baseTime = System.currentTimeMillis()
            items.forEachIndexed { idx, item: AiParsedFoodItem ->
                nutritionDao.insertFoodLog(
                    FoodLogEntryEntity(
                        date = dateStr,
                        timestamp = baseTime + idx,
                        displayName = item.name,
                        servingDescription = "${item.servingDescription} (AI ${item.confidence})",
                        grams = item.grams,
                        kcal = item.kcal,
                        proteinG = item.proteinG,
                        carbsG = item.carbsG,
                        fatG = item.fatG,
                        fiberG = item.fiberG,
                        mealTag = "AI Scan",
                    ),
                )
            }
            aiScanState.value = AiScanState()
            cloudSync.triggerBackgroundPush()
            onComplete()
        }
    }

    fun saveApiKey(key: String) {
        viewModelScope.launch {
            prefsRepo.setGeminiApiKey(key)
        }
    }

    fun logFoodItem(food: FoodItemEntity, grams: Double, servingDesc: String) {
        if (grams <= 0.0) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val macros = NutritionMath.macrosForGrams(
                kcalPer100g = food.kcalPer100g,
                proteinPer100g = food.proteinPer100g,
                carbsPer100g = food.carbsPer100g,
                fatPer100g = food.fatPer100g,
                fiberPer100g = food.fiberPer100g,
                grams = grams,
            )
            nutritionDao.insertFoodLog(
                FoodLogEntryEntity(
                    date = selectedDate.value.toString(),
                    timestamp = now,
                    foodId = food.id,
                    displayName = food.name,
                    servingDescription = servingDesc,
                    grams = grams,
                    kcal = macros.kcal,
                    proteinG = macros.proteinG,
                    carbsG = macros.carbsG,
                    fatG = macros.fatG,
                    fiberG = macros.fiberG,
                ),
            )
            nutritionDao.incrementFoodUse(food.id, now)
            cloudSync.triggerBackgroundPush()
        }
    }

    fun logQuickAdd(label: String, kcal: Double, proteinG: Double, carbsG: Double, fatG: Double) {
        val computedKcal = if (kcal > 0.0) kcal else (proteinG * 4.0 + carbsG * 4.0 + fatG * 9.0)
        if (computedKcal <= 0.0) return
        viewModelScope.launch {
            nutritionDao.insertFoodLog(
                FoodLogEntryEntity(
                    date = selectedDate.value.toString(),
                    timestamp = System.currentTimeMillis(),
                    displayName = label.ifBlank { "Quick Add" },
                    servingDescription = "Quick macros",
                    grams = 0.0,
                    kcal = computedKcal,
                    proteinG = proteinG,
                    carbsG = carbsG,
                    fatG = fatG,
                    isQuickAdd = true,
                ),
            )
            cloudSync.triggerBackgroundPush()
        }
    }

    fun deleteEntry(entryId: Long) {
        viewModelScope.launch {
            nutritionDao.deleteFoodLog(entryId)
        }
    }

    private suspend fun encodeBitmapJpegBase64(bitmap: Bitmap): String = withContext(Dispatchers.Default) {
        val maxDim = 1024
        val scale = minOf(1.0f, maxDim.toFloat() / maxOf(bitmap.width, bitmap.height).coerceAtLeast(1))
        val target = if (scale < 1.0f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            bitmap
        }
        val out = ByteArrayOutputStream()
        target.compress(Bitmap.CompressFormat.JPEG, 82, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun buildFtsPrefixQuery(raw: String): String? {
        val tokens = raw.trim()
            .split(Regex("\\s+"))
            .map { it.replace(Regex("[^A-Za-z0-9]"), "") }
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null
        return tokens.joinToString(" ") { "$it*" }
    }
}
