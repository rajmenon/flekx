package com.flekx.app.ui.nutrition

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flekx.app.data.local.entity.FoodItemEntity
import com.flekx.app.domain.engine.NutritionMath
import com.flekx.app.ui.components.FlekxCard
import com.flekx.app.ui.theme.MacroAmber
import com.flekx.app.ui.theme.MacroCoral
import com.flekx.app.ui.theme.NeonCyan
import com.flekx.app.ui.theme.NeonLime
import com.flekx.app.ui.theme.OledBlack
import com.flekx.app.ui.theme.Surface1
import com.flekx.app.ui.theme.Surface2
import com.flekx.app.ui.theme.Surface3
import com.flekx.app.ui.theme.TextSecondary
import com.flekx.app.ui.theme.tabular
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NutritionScreen(
    openSearchOnLaunch: Boolean = false,
    onSearchHandled: () -> Unit = {},
    viewModel: NutritionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    var showSearchSheet by remember { mutableStateOf(false) }
    var showAiScanSheet by remember { mutableStateOf(false) }
    var showQuickAddDialog by remember { mutableStateOf(false) }
    var showApiKeyDialog by remember { mutableStateOf(false) }
    var selectedFoodToLog by remember { mutableStateOf<FoodItemEntity?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview(),
    ) { bitmap ->
        if (bitmap != null) {
            viewModel.attachCapturedBitmap(bitmap)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.attachGalleryUri(uri)
        }
    }

    LaunchedEffect(openSearchOnLaunch) {
        if (openSearchOnLaunch) {
            showSearchSheet = true
            onSearchHandled()
        }
    }

    val dateLabel = remember(state.selectedDate) {
        val today = LocalDate.now()
        when (state.selectedDate) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> state.selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d"))
        }
    }

    val timeFormatter = remember {
        DateTimeFormatter.ofPattern("h:mm a").withZone(ZoneId.systemDefault())
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky Macro Header
            Surface(color = Surface1) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { viewModel.shiftDate(-1) }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous day")
                        }
                        Text(dateLabel, style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = { viewModel.shiftDate(1) }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next day")
                        }
                    }

                    val targetKcal = state.target?.kcalTarget ?: 2400.0
                    val targetP = state.target?.proteinG ?: 185.0
                    val targetC = state.target?.carbsG ?: 255.0
                    val targetF = state.target?.fatG ?: 71.0

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${state.totals.kcal.roundToInt()} / ${targetKcal.roundToInt()} kcal",
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            color = NeonLime,
                        )
                        Text(
                            text = "P ${state.totals.proteinG.roundToInt()}/${targetP.roundToInt()}g · " +
                                "C ${state.totals.carbsG.roundToInt()}/${targetC.roundToInt()}g · " +
                                "F ${state.totals.fatG.roundToInt()}/${targetF.roundToInt()}g",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = TextSecondary,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (state.totals.kcal / targetKcal).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = NeonLime,
                        trackColor = Surface3,
                    )
                }
            }

            // Timeline Food Log
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.logs.isEmpty()) {
                    item {
                        FlekxCard {
                            Text("No foods logged for $dateLabel", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Use Search, AI Scan (meal photo/label/text), or Quick Add below.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                    }
                } else {
                    items(state.logs, key = { it.id }) { entry ->
                        FlekxCard(containerColor = Surface2) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${timeFormatter.format(Instant.ofEpochMilli(entry.timestamp))} · ${entry.servingDescription}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                    )
                                    Text(
                                        text = entry.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = "${entry.kcal.roundToInt()} kcal · " +
                                            "P ${entry.proteinG.roundToInt()}g · " +
                                            "C ${entry.carbsG.roundToInt()}g · " +
                                            "F ${entry.fatG.roundToInt()}g",
                                        style = MaterialTheme.typography.labelMedium.tabular(),
                                        color = NeonCyan,
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteEntry(entry.id) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete entry",
                                        tint = TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom-Docked One-Handed Quick Action Bar
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            color = Surface1,
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { showSearchSheet = true },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonLime,
                        contentColor = OledBlack,
                    ),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Search", fontWeight = FontWeight.Bold)
                }
                FilledTonalButton(
                    onClick = { showAiScanSheet = true },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = NeonCyan.copy(alpha = 0.2f),
                        contentColor = NeonCyan,
                    ),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("AI Scan", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { showQuickAddDialog = true },
                    modifier = Modifier.weight(0.85f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Quick")
                }
            }
        }
    }

    if (showSearchSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSearchSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Surface1,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::updateSearchQuery,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search staples (chicken, rice, whey, eggs...)") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.searchResults, key = { it.id }) { food ->
                        val servingMacros = NutritionMath.macrosForGrams(
                            food.kcalPer100g,
                            food.proteinPer100g,
                            food.carbsPer100g,
                            food.fatPer100g,
                            food.fiberPer100g,
                            food.servingSizeG,
                        )
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedFoodToLog = food },
                            shape = RoundedCornerShape(14.dp),
                            color = Surface2,
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(food.name, style = MaterialTheme.typography.titleMedium)
                                    val servingDisplay = if (food.servingLabel.contains("g)")) {
                                        food.servingLabel
                                    } else {
                                        "${food.servingLabel} (${food.servingSizeG.roundToInt()}g)"
                                    }
                                    Text(
                                        text = "$servingDisplay · " +
                                            "${servingMacros.kcal.roundToInt()} kcal · " +
                                            "P ${servingMacros.proteinG.roundToInt()}g · " +
                                            "C ${servingMacros.carbsG.roundToInt()}g · " +
                                            "F ${servingMacros.fatG.roundToInt()}g",
                                        style = MaterialTheme.typography.labelMedium.tabular(),
                                        color = TextSecondary,
                                    )
                                }
                                Icon(Icons.Rounded.Add, contentDescription = "Select", tint = NeonLime)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showAiScanSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAiScanSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Surface1,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonCyan)
                        Text("AI Meal & Label Scanner", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                    }
                    if (!state.hasGeminiApiKey) {
                        TextButton(onClick = { showApiKeyDialog = true }) {
                            Text("Set API Key", color = NeonLime)
                        }
                    }
                }

                if (!state.hasGeminiApiKey) {
                    FlekxCard(containerColor = Surface2, borderColor = MacroAmber.copy(alpha = 0.5f)) {
                        Text("Gemini API key needed", style = MaterialTheme.typography.labelMedium, color = MacroAmber, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Add your personal Gemini API key to analyze meal plates, nutrition labels, or natural-language meal descriptions with Gemini 4 Neon.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Button(onClick = { showApiKeyDialog = true }) {
                            Text("Enter Gemini API Key")
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { cameraLauncher.launch(null) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Take Photo")
                    }
                    OutlinedButton(
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Photo")
                    }
                }

                state.aiScan.imagePreviewBitmap?.let { bmp ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Attached meal photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                        IconButton(
                            onClick = viewModel::clearAiImage,
                            modifier = Modifier.align(Alignment.TopEnd),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove photo", tint = NeonLime)
                        }
                    }
                }

                OutlinedTextField(
                    value = state.aiScan.description,
                    onValueChange = viewModel::updateAiDescription,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Describe meal or add context") },
                    placeholder = { Text("e.g., 6 oz grilled chicken, 1.5 cups jasmine rice, 1 tbsp olive oil") },
                    maxLines = 3,
                )

                Button(
                    onClick = viewModel::analyzeMealWithAi,
                    enabled = !state.aiScan.isAnalyzing,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonCyan,
                        contentColor = OledBlack,
                    ),
                ) {
                    if (state.aiScan.isAnalyzing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = OledBlack)
                        Spacer(Modifier.width(8.dp))
                        Text("Analyzing with Gemini 4 Neon...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Analyze with Gemini 4 Neon", fontWeight = FontWeight.Bold)
                    }
                }

                state.aiScan.errorMessage?.let { err ->
                    Text(err, style = MaterialTheme.typography.labelMedium, color = MacroCoral)
                }

                state.aiScan.parsedMeal?.let { meal ->
                    Text(meal.mealSummary, style = MaterialTheme.typography.titleMedium, color = NeonLime)
                    meal.items.forEachIndexed { idx, item ->
                        FlekxCard(containerColor = Surface2) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${item.servingDescription} (${item.grams.roundToInt()}g) · ${item.confidence} confidence",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                    )
                                    Text(
                                        "${item.kcal.roundToInt()} kcal · P ${item.proteinG.roundToInt()}g · C ${item.carbsG.roundToInt()}g · F ${item.fatG.roundToInt()}g",
                                        style = MaterialTheme.typography.labelMedium.tabular(),
                                        color = NeonCyan,
                                    )
                                }
                                IconButton(onClick = { viewModel.removeParsedAiItem(idx) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = TextSecondary)
                                }
                            }
                        }
                    }

                    if (meal.items.isNotEmpty()) {
                        Button(
                            onClick = {
                                viewModel.logAllAiItems {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    showAiScanSheet = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonLime,
                                contentColor = OledBlack,
                            ),
                        ) {
                            Text("Log All (${meal.items.size} items)", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showApiKeyDialog) {
        var keyInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showApiKeyDialog = false },
            title = { Text("Gemini API Key") },
            text = {
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    label = { Text("Paste Gemini API key") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveApiKey(keyInput)
                        showApiKeyDialog = false
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showApiKeyDialog = false }) { Text("Cancel") }
            },
        )
    }

    selectedFoodToLog?.let { food ->
        FoodPortionDialog(
            food = food,
            onDismiss = { selectedFoodToLog = null },
            onConfirm = { grams, desc ->
                viewModel.logFoodItem(food, grams, desc)
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                selectedFoodToLog = null
                showSearchSheet = false
            },
        )
    }

    if (showQuickAddDialog) {
        QuickAddDialog(
            onDismiss = { showQuickAddDialog = false },
            onConfirm = { label, kcal, p, c, f ->
                viewModel.logQuickAdd(label, kcal, p, c, f)
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                showQuickAddDialog = false
            },
        )
    }
}

@Composable
private fun FoodPortionDialog(
    food: FoodItemEntity,
    onDismiss: () -> Unit,
    onConfirm: (grams: Double, servingDesc: String) -> Unit,
) {
    var gramsText by remember(food) { mutableStateOf(food.servingSizeG.roundToInt().toString()) }
    val grams = gramsText.toDoubleOrNull() ?: 0.0
    val preview = NutritionMath.macrosForGrams(
        food.kcalPer100g,
        food.proteinPer100g,
        food.carbsPer100g,
        food.fatPer100g,
        food.fiberPer100g,
        grams,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(food.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.5 to "0.5×", 1.0 to "1×", 1.5 to "1.5×", 2.0 to "2×").forEach { (mult, label) ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                gramsText = (food.servingSizeG * mult).roundToInt().toString()
                            },
                            label = { Text(label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = gramsText,
                    onValueChange = { gramsText = it },
                    label = { Text("Amount (grams) · 1 serving = ${food.servingSizeG.roundToInt()}g") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                Text(
                    text = "${preview.kcal.roundToInt()} kcal · P ${preview.proteinG.roundToInt()}g · C ${preview.carbsG.roundToInt()}g · F ${preview.fatG.roundToInt()}g",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = NeonLime,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (grams > 0.0) {
                        onConfirm(grams, "${grams.roundToInt()}g")
                    }
                },
            ) {
                Text("Log Food")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun QuickAddDialog(
    onDismiss: () -> Unit,
    onConfirm: (label: String, kcal: Double, p: Double, c: Double, f: Double) -> Unit,
) {
    var label by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick Add Macros") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label (optional)") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = kcal,
                    onValueChange = { kcal = it },
                    label = { Text("Calories (auto if blank)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = protein,
                        onValueChange = { protein = it },
                        label = { Text("P (g)", color = NeonCyan) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = carbs,
                        onValueChange = { carbs = it },
                        label = { Text("C (g)", color = MacroAmber) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = fat,
                        onValueChange = { fat = it },
                        label = { Text("F (g)", color = MacroCoral) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        label,
                        kcal.toDoubleOrNull() ?: 0.0,
                        protein.toDoubleOrNull() ?: 0.0,
                        carbs.toDoubleOrNull() ?: 0.0,
                        fat.toDoubleOrNull() ?: 0.0,
                    )
                },
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
