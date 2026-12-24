package com.flekx.app.ui.workouts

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flekx.app.ui.components.FlekxCard
import com.flekx.app.ui.theme.MacroAmber
import com.flekx.app.ui.theme.NeonCyan
import com.flekx.app.ui.theme.NeonLime
import com.flekx.app.ui.theme.OledBlack
import com.flekx.app.ui.theme.SuccessGreen
import com.flekx.app.ui.theme.Surface1
import com.flekx.app.ui.theme.Surface2
import com.flekx.app.ui.theme.Surface3
import com.flekx.app.ui.theme.TextSecondary
import com.flekx.app.ui.theme.tabular

@Composable
fun ActiveWorkoutScreen(
    onBack: () -> Unit,
    viewModel: ActiveWorkoutViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val completedCount = state.exercises.sumOf { ex -> ex.sets.count { it.isCompleted } }
    val totalCount = state.exercises.sumOf { it.sets.size }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            Surface(color = Surface1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(state.title, style = MaterialTheme.typography.titleMedium)
                                if (state.isTrainerDay) {
                                    Surface(color = NeonCyan.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            "TRAINER",
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonCyan,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "$completedCount / $totalCount sets completed",
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = NeonLime,
                            )
                        }
                    }

                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.finishWorkout(onBack)
                        },
                        enabled = !state.isSaving,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonLime,
                            contentColor = OledBlack,
                        ),
                    ) {
                        Text(if (state.isSaving) "Saving..." else "Finish", fontWeight = FontWeight.Bold)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = if (state.restRemainingSeconds > 0) 96.dp else 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.exercises, key = { it.exercise.id }) { item ->
                    FlekxCard(containerColor = Surface2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.exercise.name, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(color = Surface3, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = item.exercise.loadBasis.shortLabel,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonCyan,
                                        )
                                    }
                                    item.exercise.machineStation?.let { station ->
                                        Surface(color = Surface3, shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                text = station,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = "${item.repMin}–${item.repMax} reps",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = NeonLime,
                            )
                        }

                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = item.previousHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )

                        if (item.readyToProgress) {
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                color = SuccessGreen.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.TrendingUp,
                                        contentDescription = null,
                                        tint = SuccessGreen,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "All sets hit ${item.repMax} reps — bump weight next session!",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SuccessGreen,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Header Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("SET", style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.width(30.dp))
                            Text("LB (${item.exercise.loadBasis.shortLabel})", style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.weight(1.1f))
                            Text("REPS", style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.weight(0.9f))
                            Text("RIR", style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.width(56.dp))
                            Spacer(Modifier.width(42.dp))
                        }
                        Spacer(Modifier.height(6.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            item.sets.forEach { set ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${set.setIndex}",
                                        style = MaterialTheme.typography.titleMedium.tabular(),
                                        color = if (set.isCompleted) NeonLime else TextSecondary,
                                        modifier = Modifier.width(30.dp),
                                    )
                                    OutlinedTextField(
                                        value = set.weightText,
                                        onValueChange = { viewModel.updateSetWeight(item.exercise.id, set.setIndex, it) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        textStyle = MaterialTheme.typography.bodyMedium.tabular(),
                                        modifier = Modifier.weight(1.1f),
                                    )
                                    OutlinedTextField(
                                        value = set.repsText,
                                        onValueChange = { viewModel.updateSetReps(item.exercise.id, set.setIndex, it) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        textStyle = MaterialTheme.typography.bodyMedium.tabular(),
                                        modifier = Modifier.weight(0.9f),
                                    )
                                    Surface(
                                        onClick = { viewModel.cycleSetRir(item.exercise.id, set.setIndex) },
                                        color = Surface3,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.width(56.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 12.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = set.rir?.let {
                                                    if (it % 1.0 == 0.0) "${it.toInt()}" else "$it"
                                                } ?: "—",
                                                style = MaterialTheme.typography.labelMedium.tabular(),
                                                color = MacroAmber,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    FilledIconToggleButton(
                                        checked = set.isCompleted,
                                        onCheckedChange = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.toggleSetCompleted(item.exercise.id, set.setIndex)
                                        },
                                        colors = IconButtonDefaults.filledIconToggleButtonColors(
                                            containerColor = Surface3,
                                            checkedContainerColor = NeonLime,
                                            checkedContentColor = OledBlack,
                                        ),
                                        modifier = Modifier.size(42.dp),
                                    ) {
                                        Icon(Icons.Rounded.Check, contentDescription = "Complete set", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        TextButton(
                            onClick = { viewModel.addSet(item.exercise.id) },
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = NeonCyan)
                            Spacer(Modifier.width(4.dp))
                            Text("Add Set", color = NeonCyan)
                        }
                    }
                }
            }
        }

        // Bottom Rest Timer Bar
        if (state.restRemainingSeconds > 0) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                color = Surface1,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = NeonLime)
                        val mins = state.restRemainingSeconds / 60
                        val secs = state.restRemainingSeconds % 60
                        Text(
                            text = String.format(java.util.Locale.US, "Rest %d:%02d", mins, secs),
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            color = NeonLime,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { viewModel.adjustRestTimer(-15) }) {
                            Text("-15s", color = TextSecondary)
                        }
                        TextButton(onClick = { viewModel.adjustRestTimer(15) }) {
                            Text("+15s", color = NeonCyan)
                        }
                        Button(
                            onClick = viewModel::skipRestTimer,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Surface3,
                                contentColor = NeonLime,
                            ),
                        ) {
                            Text("Skip")
                        }
                    }
                }
            }
        }
    }
}
