package com.flekx.app.ui.workouts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flekx.app.ui.components.FlekxCard
import com.flekx.app.ui.theme.NeonCyan
import com.flekx.app.ui.theme.NeonLime
import com.flekx.app.ui.theme.OledBlack
import com.flekx.app.ui.theme.Surface2
import com.flekx.app.ui.theme.Surface3
import com.flekx.app.ui.theme.TextSecondary
import com.flekx.app.ui.theme.tabular
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun WorkoutsScreen(
    onStartWorkout: (Long) -> Unit = {},
    viewModel: WorkoutsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var expandedTemplateId by remember { mutableStateOf<Long?>(null) }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d").withZone(ZoneId.systemDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text(
                    text = "ACTIVE MESOCYCLE",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonLime,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = state.activeProgram?.name ?: "4-Day Hypertrophy Split",
                    style = MaterialTheme.typography.headlineSmall,
                )
                state.activeProgram?.let { prog ->
                    Text(
                        text = "${prog.weeksCount} weeks · Deload Week ${prog.deloadWeekIndex} · ${prog.goalFocus}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }
        }

        items(state.templates, key = { "template-${it.template.id}" }) { item ->
            val isExpanded = expandedTemplateId == item.template.id
            val sortedExercises = item.exercises.sortedBy { it.templateExercise.sortOrder }
            val totalSets = sortedExercises.sumOf { it.templateExercise.targetSets }

            FlekxCard(
                modifier = Modifier.clickable {
                    expandedTemplateId = if (isExpanded) null else item.template.id
                },
                containerColor = Surface2,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            item.template.dayOfWeekLabel?.let { day ->
                                Surface(color = NeonLime.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = day.uppercase(),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonLime,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Text(item.template.name, style = MaterialTheme.typography.titleMedium)
                            if (item.template.isTrainerDay) {
                                Surface(color = NeonCyan.copy(alpha = 0.18f), shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = "TRAINER",
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonCyan,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${sortedExercises.size} exercises · $totalSets working sets" +
                                (item.template.notes?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                    }
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                        tint = NeonLime,
                    )
                }

                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onStartWorkout(item.template.id) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonLime,
                        contentColor = OledBlack,
                    ),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Start Workout", fontWeight = FontWeight.Bold)
                }

                AnimatedVisibility(visible = isExpanded) {
                    Column(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        sortedExercises.forEach { te ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = te.exercise.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    val baseText = te.exercise.baselineWeightLb?.let {
                                        val clean = if (it % 1.0 == 0.0) it.toInt().toString() else "$it"
                                        "$clean lb ${te.exercise.loadBasis.shortLabel}"
                                    } ?: te.exercise.loadBasis.shortLabel
                                    val stationText = te.exercise.machineStation?.let { " · $it" } ?: ""
                                    Text(
                                        text = "$baseText$stationText",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonCyan,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${te.templateExercise.targetSets} × ${te.templateExercise.repMin}–${te.templateExercise.repMax}",
                                        style = MaterialTheme.typography.labelMedium.tabular(),
                                        color = NeonLime,
                                    )
                                    Text(
                                        text = "RIR ${te.templateExercise.targetRir} · ${te.templateExercise.restSeconds}s",
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.recentSessions.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Recent Sessions (${state.recentSessions.size})",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            items(state.recentSessions.take(4), key = { "session-${it.id}" }) { session ->
                FlekxCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(session.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = dateFmt.format(Instant.ofEpochMilli(session.startedAt)),
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonLime,
                        )
                    }
                    session.notes?.let {
                        Spacer(Modifier.height(2.dp))
                        Text(it, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Exercise Library (${state.filteredExercises.size})",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MuscleFilterGroup.entries) { group ->
                    val selected = group == state.selectedFilter
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.selectFilter(group) },
                        label = { Text(group.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonLime,
                            selectedLabelColor = OledBlack,
                        ),
                    )
                }
            }
        }

        items(state.filteredExercises, key = { "exercise-${it.id}" }) { exercise ->
            FlekxCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(exercise.name, style = MaterialTheme.typography.titleMedium)
                        val secondaryText = if (exercise.secondaryMuscles.isEmpty()) {
                            ""
                        } else {
                            " + " + exercise.secondaryMuscles.joinToString { it.displayName }
                        }
                        Text(
                            text = "${exercise.primaryMuscle.displayName}$secondaryText",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan,
                        )
                        val meta = buildString {
                            append(exercise.loadBasis.shortLabel)
                            exercise.baselineWeightLb?.let { append(" · ${if (it % 1.0 == 0.0) it.toInt() else it} lb") }
                            exercise.machineStation?.let { append(" · $it") }
                        }
                        Text(meta, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Surface(color = Surface3, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = exercise.equipment.displayName,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }
    }
}
