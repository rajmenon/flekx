package com.flekx.app.ui.trends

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flekx.app.domain.model.UnitConverter
import com.flekx.app.domain.model.WeightUnit
import com.flekx.app.ui.components.FlekxCard
import com.flekx.app.ui.theme.MacroCoral
import com.flekx.app.ui.theme.NeonCyan
import com.flekx.app.ui.theme.NeonLime
import com.flekx.app.ui.theme.OledBlack
import com.flekx.app.ui.theme.SuccessGreen
import com.flekx.app.ui.theme.Surface2
import com.flekx.app.ui.theme.Surface3
import com.flekx.app.ui.theme.TextSecondary
import com.flekx.app.ui.theme.tabular
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TrendsScreen(
    viewModel: TrendsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val syncFormatter = remember {
        DateTimeFormatter.ofPattern("MMM d, h:mm a").withZone(ZoneId.systemDefault())
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = "TRENDS & SETTINGS",
                style = MaterialTheme.typography.labelMedium,
                color = NeonLime,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Expenditure, Volume & Cloud",
                style = MaterialTheme.typography.headlineSmall,
            )
        }

        // Cloud Sync Card (Firestore Enterprise `flekx-db`)
        item {
            FlekxCard(
                containerColor = Surface2,
                borderColor = NeonCyan.copy(alpha = 0.45f),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (state.cloudUser != null) Icons.Rounded.CloudDone else Icons.Rounded.CloudSync,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(20.dp),
                        )
                        Text("Cloud Sync", style = MaterialTheme.typography.titleMedium)
                    }
                    Surface(color = Surface3, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = "flekx-db · Enterprise",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                val user = state.cloudUser
                if (user == null) {
                    Text(
                        text = "Sign in with Google to sync your food logs, workouts, bodyweight trends, and Coach Memory to Cloud Firestore (owner-only rules).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.signInWithGoogle(context) },
                        enabled = !state.isSyncing,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonCyan,
                            contentColor = OledBlack,
                        ),
                    ) {
                        if (state.isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = OledBlack)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (state.isSyncing) "Signing in..." else "Sign in with Google", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.email.ifBlank { user.uid }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            val syncLabel = if (state.lastCloudSyncAt > 0L) {
                                "Last synced ${syncFormatter.format(Instant.ofEpochMilli(state.lastCloudSyncAt))}"
                            } else {
                                "Not synced yet"
                            }
                            Text(syncLabel, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        TextButton(onClick = viewModel::signOut) {
                            Text("Sign Out", color = TextSecondary)
                        }
                    }

                    state.cloudSummary?.let { summary ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Cloud Pipeline: ${summary.cloudFoodLogsCount} food logs (${summary.cloudTotalKcal.roundToInt()} kcal) · ${summary.cloudWorkoutsCount} workouts",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = NeonLime,
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = viewModel::syncNow,
                            enabled = !state.isSyncing,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonLime,
                                contentColor = OledBlack,
                            ),
                        ) {
                            Text(if (state.isSyncing) "Syncing..." else "Sync Now", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = viewModel::restoreFromCloud,
                            enabled = !state.isSyncing,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Restore")
                        }
                    }
                }

                state.syncStatusMessage?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Text(msg, style = MaterialTheme.typography.labelSmall, color = SuccessGreen)
                }
                state.syncErrorMessage?.let { err ->
                    Spacer(Modifier.height(8.dp))
                    Text(err, style = MaterialTheme.typography.labelSmall, color = MacroCoral)
                }
            }
        }

        // Weight & Expenditure Card
        item {
            FlekxCard(containerColor = Surface2) {
                Text("Weight & Adaptive TDEE", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MetricBlock(
                        label = "Scale Weight",
                        value = state.latestScaleWeightKg?.let {
                            UnitConverter.formatWeight(it, state.weightUnit)
                        } ?: "--",
                        modifier = Modifier.weight(1f),
                    )
                    MetricBlock(
                        label = "EWMA Trend",
                        value = state.latestTrendWeightKg?.let {
                            UnitConverter.formatWeight(it, state.weightUnit)
                        } ?: "--",
                        valueColor = NeonCyan,
                        modifier = Modifier.weight(1f),
                    )
                    MetricBlock(
                        label = "Est. TDEE",
                        value = "${(state.estimatedTdeeKcal ?: state.targetKcal).roundToInt()} kcal",
                        valueColor = NeonLime,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Planned Weekly Muscle Volume
        item {
            FlekxCard {
                Text("Planned Weekly Muscle Volume", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Hard sets/week from active split (1.0 primary, 0.5 secondary)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(12.dp))
                val maxSets = (state.weeklyPlannedVolume.maxOfOrNull { it.second } ?: 12.0).coerceAtLeast(12.0)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.weeklyPlannedVolume.forEach { (muscle, sets) ->
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(muscle.displayName, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = String.format(Locale.US, "%.1f sets", sets),
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    color = NeonLime,
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { (sets / maxSets).toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = NeonCyan,
                                trackColor = Surface3,
                            )
                        }
                    }
                }
            }
        }

        // Preferences & Local Backup Card
        item {
            FlekxCard(containerColor = Surface2) {
                Text("Preferences & Local Backup", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Weight Units", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WeightUnit.entries.forEach { unit ->
                            val selected = unit == state.weightUnit
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.setWeightUnit(unit) },
                                label = { Text(unit.suffix.uppercase()) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonLime,
                                    selectedLabelColor = OledBlack,
                                ),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Gemini Model", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = if (state.hasGeminiKey) "API Key Configured" else "Set API Key on Coach tab",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.hasGeminiKey) SuccessGreen else TextSecondary,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("gemini-4-neon" to "Neon", "gemini-4-hydrogen" to "Hydrogen").forEach { (id, label) ->
                            FilterChip(
                                selected = state.geminiModel == id,
                                onClick = { viewModel.setGeminiModel(id) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonCyan,
                                    selectedLabelColor = OledBlack,
                                ),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = viewModel::exportBackup,
                    enabled = !state.isExporting,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonLime,
                        contentColor = OledBlack,
                    ),
                ) {
                    Text(
                        text = if (state.isExporting) "Exporting JSON..." else "Export Local JSON Backup",
                        fontWeight = FontWeight.Bold,
                    )
                }
                state.backupStatusMessage?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = SuccessGreen,
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricBlock(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.tabular(),
            color = valueColor,
            fontWeight = FontWeight.Bold,
        )
    }
}
