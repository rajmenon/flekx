package com.flekx.app.ui.today

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flekx.app.data.health.StepSourceResolver
import com.flekx.app.domain.engine.WeekDaySummary
import com.flekx.app.domain.model.UnitConverter
import com.flekx.app.domain.model.WeightUnit
import com.flekx.app.ui.theme.LimeTonal
import com.flekx.app.ui.theme.MacroCoral
import com.flekx.app.ui.theme.NeonCyan
import com.flekx.app.ui.theme.NeonLime
import com.flekx.app.ui.theme.OledBlack
import com.flekx.app.ui.theme.OnLime
import com.flekx.app.ui.theme.OutlineSoft
import com.flekx.app.ui.theme.Surface1
import com.flekx.app.ui.theme.Surface2
import com.flekx.app.ui.theme.TextMuted
import com.flekx.app.ui.theme.TextPrimary
import com.flekx.app.ui.theme.TextSecondary
import com.flekx.app.ui.theme.tabular

@Composable
fun TodayScreen(
    onQuickLogFood: () -> Unit,
    onStartWorkout: (Long) -> Unit,
    onOpenWorkouts: () -> Unit,
    onOpenCoach: () -> Unit,
    onOpenPushUpCounter: () -> Unit = {},
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var showWeightDialog by remember { mutableStateOf(false) }
    var showStepSourcesDialog by remember { mutableStateOf(false) }
    var showManualStepsDialog by remember { mutableStateOf(false) }
    var showLogPushUpsDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract(),
    ) { granted ->
        viewModel.onHealthConnectPermissionsResult(granted)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshCurrentDateIfNeeded()
                viewModel.refreshHealthConnectState(autoSyncIfGranted = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 12
        }
    }
    val fabExpanded by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 80
        }
    }

    val launchHealthConnectPermissions = {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        permissionLauncher.launch(viewModel.healthConnectRepo.requiredPermissions)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky Expressive Top App Bar
            Surface(
                color = if (isScrolled) Surface1.copy(alpha = 0.94f) else OledBlack,
                tonalElevation = if (isScrolled) 2.dp else 0.dp,
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "FLEKX · WEEK ${state.weekNumber}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.6.sp,
                                color = NeonLime,
                            )
                            Text(
                                text = state.weekRangeLabel,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold).tabular(),
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.previousWeek()
                                },
                                enabled = state.weekOffset > -12,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Previous week",
                                    tint = if (state.weekOffset > -12) TextSecondary else TextMuted.copy(alpha = 0.35f),
                                )
                            }
                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.nextWeek()
                                },
                                enabled = state.weekOffset < 0,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Next week",
                                    tint = if (state.weekOffset < 0) TextSecondary else TextMuted.copy(alpha = 0.35f),
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(NeonLime, NeonCyan)))
                                    .clickable { showWeightDialog = true },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "R",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = OnLime,
                                )
                            }
                        }
                    }
                    if (isScrolled) {
                        androidx.compose.material3.HorizontalDivider(color = OutlineSoft)
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Contextual Back to this week chip + 7-day morphing pill strip
                item(key = "day_strip") {
                    Column {
                        AnimatedVisibility(visible = state.weekOffset < 0) {
                            Surface(
                                modifier = Modifier
                                    .padding(start = 4.dp, bottom = 8.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.backToThisWeek()
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = LimeTonal,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = NeonLime,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Back to this week",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NeonLime,
                                    )
                                }
                            }
                        }

                        WeekDayStrip(
                            days = state.weekDays,
                            selectedDayIndex = state.selectedDayIndex,
                            isCurrentWeek = state.weekOffset == 0,
                            todayIndex = state.todayDayIndexInCurrentWeek,
                            onSelectDay = { idx ->
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.selectDay(idx)
                            },
                        )
                    }
                }

                // 1. Hero Summary Card
                item(key = "hero") {
                    val isToday = state.weekOffset == 0 && state.selectedDayIndex == state.todayDayIndexInCurrentWeek
                    val workoutAction: (() -> Unit)? = if (isToday) {
                        {
                            val sched = state.scheduledTemplate
                            if (sched != null && !state.isRestDay) {
                                onStartWorkout(sched.template.id)
                            } else {
                                onOpenWorkouts()
                            }
                        }
                    } else {
                        null
                    }

                    HeroSummaryCard(
                        day = state.selectedDay,
                        isToday = isToday,
                        macroMode = state.macroMode,
                        targetKcal = state.targetKcal,
                        targetProteinG = state.targetProteinG,
                        targetCarbsG = state.targetCarbsG,
                        targetFatG = state.targetFatG,
                        onSelectMacroMode = { mode ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setMacroMode(mode)
                        },
                        onStartWorkoutClick = workoutAction,
                    )
                }

                // 2. Neon Coach Card
                item(key = "coach") {
                    NeonCoachCard(
                        brief = state.coachBrief,
                        onAskCoach = onOpenCoach,
                    )
                }

                // 3. Weekly Macro Tracking Card
                item(key = "weekly_intake") {
                    WeeklyIntakeCard(
                        weekDays = state.weekDays,
                        selectedDayIndex = state.selectedDayIndex,
                        metric = state.chartMetric,
                        targetKcal = state.targetKcal,
                        targetProteinG = state.targetProteinG,
                        targetCarbsG = state.targetCarbsG,
                        targetFatG = state.targetFatG,
                        onSelectMetric = { m ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setChartMetric(m)
                        },
                        onSelectDay = { idx ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectDay(idx)
                        },
                    )
                }

                // 4. Insights Card
                item(key = "insights") {
                    InsightsCard(insights = state.insights)
                }

                // 5. Fitbit Steps & Activity via Health Connect
                item(key = "steps") {
                    StepsActivityCard(
                        weekDays = state.weekDays,
                        selectedDayIndex = state.selectedDayIndex,
                        stepGoal = state.dailyStepGoal,
                        healthConnect = state.healthConnect,
                        onSelectDay = { idx ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectDay(idx)
                        },
                        onRequestPermissions = launchHealthConnectPermissions,
                        onSyncNow = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.syncHealthConnectSteps()
                        },
                        onOpenSources = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showStepSourcesDialog = true
                        },
                    )
                }

                // 6. Push-Ups Tracker & AI Counter (Home Log)
                item(key = "pushups") {
                    PushUpsActivityCard(
                        weekDays = state.weekDays,
                        selectedDayIndex = state.selectedDayIndex,
                        goalReps = 100,
                        onSelectDay = { idx ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectDay(idx)
                        },
                        onOpenAiCounter = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenPushUpCounter()
                        },
                        onManualLogClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showLogPushUpsDialog = true
                        },
                        onDeleteEntry = { sessionId ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.deletePushUpLog(sessionId)
                        },
                    )
                }

                // 7. Habits Tracker Card
                item(key = "habits") {
                    HabitsCard(
                        habits = state.habits,
                        selectedDayShort = state.selectedDay?.dayShort ?: "Today",
                        selectedDayIndex = state.selectedDayIndex,
                        onToggleHabit = { id ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.toggleHabit(id)
                        },
                    )
                }

                // 7. Weight Trend & 12-Month (4-Weekly-Dots) Consistency Grid
                item(key = "weight") {
                    WeightConsistencyCard(
                        year = state.currentYear,
                        unit = state.weightUnit,
                        latestTrendKg = state.latestTrendWeightKg,
                        latestScaleKg = state.latestScaleWeightKg,
                        sixWeekDeltaKg = state.sixWeekWeightDeltaKg,
                        weightChartPoints = state.weightChartPoints,
                        months = state.monthsConsistency,
                        selectedMonthIndex = state.selectedMonthIndex,
                        onSelectMonth = { mIdx ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectMonth(mIdx)
                        },
                        onLogWeightClick = { showWeightDialog = true },
                    )
                }
            }
        }

        // Scroll-collapsing Expressive FAB
        ExtendedFloatingActionButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onQuickLogFood()
            },
            expanded = fabExpanded,
            icon = { Icon(Icons.Rounded.Add, contentDescription = "Log food") },
            text = { Text("Log food", fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            containerColor = NeonLime,
            contentColor = OnLime,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp),
        )
    }

    if (showWeightDialog) {
        val currentDisplay = state.latestScaleWeightKg?.let {
            UnitConverter.toDisplayWeight(it, state.weightUnit)
        }
        LogWeightDialog(
            unit = state.weightUnit,
            initialWeight = currentDisplay,
            dateLabel = state.selectedDay?.formattedHeaderDate ?: "Today",
            onDismiss = { showWeightDialog = false },
            onConfirm = { weight ->
                viewModel.logWeight(weight)
                showWeightDialog = false
            },
        )
    }

    if (showStepSourcesDialog) {
        StepSourcesDialog(
            healthConnect = state.healthConnect,
            onSelectSource = { key ->
                viewModel.setPreferredStepsSource(key)
                showStepSourcesDialog = false
            },
            onOpenHealthConnect = {
                runCatching { context.startActivity(viewModel.healthConnectRepo.createManageDataIntent()) }
            },
            onSyncNow = {
                viewModel.syncHealthConnectSteps()
            },
            onDisconnect = {
                viewModel.disconnectHealthConnect()
                showStepSourcesDialog = false
            },
            onManualLog = {
                showStepSourcesDialog = false
                showManualStepsDialog = true
            },
            onDismiss = { showStepSourcesDialog = false },
        )
    }

    if (showManualStepsDialog) {
        LogStepsDialog(
            initialSteps = state.selectedDay?.steps ?: 0,
            dateLabel = state.selectedDay?.formattedHeaderDate ?: "Today",
            onDismiss = { showManualStepsDialog = false },
            onConfirm = { steps ->
                viewModel.logManualSteps(steps)
                showManualStepsDialog = false
            },
        )
    }

    if (showLogPushUpsDialog) {
        LogPushUpsDialog(
            dateLabel = state.selectedDay?.formattedHeaderDate ?: "Today",
            onDismiss = { showLogPushUpsDialog = false },
            onConfirm = { sets ->
                viewModel.logManualPushUps(sets)
                showLogPushUpsDialog = false
            },
        )
    }
}

@Composable
private fun WeekDayStrip(
    days: List<WeekDaySummary>,
    selectedDayIndex: Int,
    isCurrentWeek: Boolean,
    todayIndex: Int,
    onSelectDay: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        days.forEachIndexed { idx, day ->
            val selected = idx == selectedDayIndex
            val isToday = isCurrentWeek && idx == todayIndex
            val cornerRadius by animateDpAsState(
                targetValue = if (selected) 16.dp else 22.dp,
                animationSpec = tween(250),
                label = "day_pill_radius",
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(72.dp)
                    .clip(RoundedCornerShape(cornerRadius))
                    .background(if (selected) NeonLime else Surface1)
                    .clickable { onSelectDay(idx) },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = day.dayInitial,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) OnLime else TextSecondary,
                    )
                    Text(
                        text = "${day.dayOfMonth}",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            selected -> OnLime
                            isToday -> NeonLime
                            else -> TextPrimary
                        },
                        style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold).tabular(),
                    )
                    val dotModifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .then(
                            when {
                                selected && day.targetsMet -> Modifier.background(OnLime)
                                selected -> Modifier.border(1.5.dp, OnLime.copy(alpha = 0.55f), CircleShape)
                                day.targetsMet -> Modifier.background(NeonLime)
                                else -> Modifier.border(1.5.dp, TextMuted, CircleShape)
                            },
                        )
                    Box(modifier = dotModifier)
                }
            }
        }
    }
}

@Composable
private fun LogWeightDialog(
    unit: WeightUnit,
    initialWeight: Double?,
    dateLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit,
) {
    var input by remember {
        mutableStateOf(
            if (initialWeight != null) String.format("%.1f", initialWeight) else "",
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text("Log Weight ($dateLabel)", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Scale weight updates your EWMA trend weight, adaptive TDEE, and monthly consistency dots.",
                    fontSize = 13.sp,
                    color = TextSecondary,
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Weight (${unit.suffix})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = input.toDoubleOrNull()
                    if (parsed != null && parsed > 0.0) {
                        onConfirm(parsed)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnLime),
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        },
    )
}

@Composable
private fun StepSourcesDialog(
    healthConnect: HealthConnectUiState,
    onSelectSource: (String) -> Unit,
    onOpenHealthConnect: () -> Unit,
    onSyncNow: () -> Unit,
    onDisconnect: () -> Unit,
    onManualLog: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text("Step Data Sources", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Surface2,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Today in Health Connect: ${healthConnect.todayRecordsCount} records",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                        )
                        if (healthConnect.todayTimeSpanLabel.isNotEmpty()) {
                            Text(
                                text = "Time window: ${healthConnect.todayTimeSpanLabel} · Merged: %,d".format(healthConnect.mergedTodaySteps),
                                fontSize = 11.5.sp,
                                color = TextSecondary,
                            )
                        }
                    }
                }

                StepSourceOptionRow(
                    title = "Pixel Watch Only (No Merge)",
                    subtitle = "Uses only watch-recorded steps · ignores phone pedometer",
                    selected = healthConnect.preferredSource == StepSourceResolver.SOURCE_AUTO,
                    onClick = { onSelectSource(StepSourceResolver.SOURCE_AUTO) },
                )

                StepSourceOptionRow(
                    title = "Health Connect (Merged)",
                    subtitle = "Today: %,d steps · uses HC priority order".format(healthConnect.mergedTodaySteps),
                    selected = healthConnect.preferredSource == StepSourceResolver.SOURCE_MERGED,
                    onClick = { onSelectSource(StepSourceResolver.SOURCE_MERGED) },
                )

                healthConnect.detectedSources.forEach { src ->
                    StepSourceOptionRow(
                        title = src.displayName,
                        subtitle = "Today: %,d · 7d avg: %,d (${src.packageName})".format(
                            src.todaySteps,
                            src.sevenDayAvgSteps,
                        ),
                        selected = healthConnect.preferredSource == src.packageName,
                        onClick = { onSelectSource(src.packageName) },
                    )
                }

                if (healthConnect.detectedSources.none {
                        it.packageName.contains("fitbit", ignoreCase = true) ||
                            it.packageName.contains("health", ignoreCase = true)
                    }
                ) {
                    Text(
                        "Only Pixel/Android steps found in Health Connect. Open Google Health → Connections → Partner apps → Health Connect and allow Steps write, then pull down in Google Health to sync.",
                        fontSize = 12.sp,
                        color = NeonCyan,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(onClick = onOpenHealthConnect) {
                        Text("HC Settings", color = NeonCyan)
                    }
                    TextButton(onClick = onManualLog) {
                        Text("Edit Steps", color = TextPrimary)
                    }
                    TextButton(onClick = onDisconnect) {
                        Text("Disconnect", color = MacroCoral, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSyncNow,
                colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnLime),
            ) {
                Text("Sync Now", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = TextSecondary)
            }
        },
    )
}

@Composable
private fun StepSourceOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) LimeTonal else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = NeonLime,
                unselectedColor = TextSecondary,
            ),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Text(subtitle, fontSize = 11.5.sp, color = TextSecondary)
        }
    }
}

@Composable
private fun LogStepsDialog(
    initialSteps: Int,
    dateLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var input by remember { mutableStateOf(if (initialSteps > 0) initialSteps.toString() else "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text("Set Steps ($dateLabel)", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Manually set your daily step count if Health Connect hasn't synced yet.",
                    fontSize = 13.sp,
                    color = TextSecondary,
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.filter(Char::isDigit) },
                    label = { Text("Steps") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = input.toIntOrNull()
                    if (parsed != null && parsed >= 0) onConfirm(parsed)
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnLime),
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        },
    )
}

@Composable
private fun LogPushUpsDialog(
    dateLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (List<Int>) -> Unit,
) {
    var set1 by remember { mutableStateOf("") }
    var set2 by remember { mutableStateOf("") }
    var set3 by remember { mutableStateOf("") }
    val parsedSets = listOfNotNull(set1.toIntOrNull(), set2.toIntOrNull(), set3.toIntOrNull()).filter { it > 0 }
    val total = parsedSets.sum()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        title = { Text("Log Push-Ups ($dateLabel)", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Enter up to 3 sets. Total: $total / 100 reps",
                    fontSize = 13.sp,
                    color = if (total >= 100) NeonLime else TextSecondary,
                    fontWeight = if (total >= 100) FontWeight.SemiBold else FontWeight.Normal,
                    style = TextStyle(fontSize = 13.sp).tabular(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        Triple("Set 1", set1) { v: String -> set1 = v.filter(Char::isDigit).take(3) },
                        Triple("Set 2", set2) { v: String -> set2 = v.filter(Char::isDigit).take(3) },
                        Triple("Set 3", set3) { v: String -> set3 = v.filter(Char::isDigit).take(3) },
                    ).forEach { (label, value, onChange) ->
                        OutlinedTextField(
                            value = value,
                            onValueChange = onChange,
                            label = { Text(label) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        Triple(35, 35, 30),
                        Triple(34, 33, 33),
                        Triple(25, 25, 25),
                    ).forEach { (a, b, c) ->
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    set1 = a.toString()
                                    set2 = b.toString()
                                    set3 = c.toString()
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = Surface2,
                        ) {
                            Text(
                                text = "$a·$b·$c",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NeonCyan,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (parsedSets.isNotEmpty()) onConfirm(parsedSets) },
                enabled = parsedSets.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnLime),
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        },
    )
}
