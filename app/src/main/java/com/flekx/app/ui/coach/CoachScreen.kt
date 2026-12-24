package com.flekx.app.ui.coach

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.flekx.app.data.local.model.CoachMemoryCategory
import com.flekx.app.ui.components.FlekxCard
import com.flekx.app.ui.components.FlekxMarkdown
import com.flekx.app.ui.theme.MacroAmber
import com.flekx.app.ui.theme.MacroCoral
import com.flekx.app.ui.theme.NeonCyan
import com.flekx.app.ui.theme.NeonLime
import com.flekx.app.ui.theme.OledBlack
import com.flekx.app.ui.theme.SuccessGreen
import com.flekx.app.ui.theme.Surface1
import com.flekx.app.ui.theme.Surface2
import com.flekx.app.ui.theme.Surface3
import com.flekx.app.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoachScreen(
    viewModel: CoachViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var messageInput by remember { mutableStateOf("") }
    var showAddMemoryDialog by remember { mutableStateOf(false) }
    var showApiSettingsDialog by remember { mutableStateOf(false) }
    var memoryExpanded by remember { mutableStateOf(true) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "FLEKX COACH",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Gemini 4 Neon",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    }
                    FilledTonalButton(
                        onClick = { showApiSettingsDialog = true },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (state.apiKeyConfigured) Surface3 else MacroAmber.copy(alpha = 0.2f),
                            contentColor = if (state.apiKeyConfigured) NeonCyan else MacroAmber,
                        ),
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (state.apiKeyConfigured) "Key Ready" else "Set Key")
                    }
                }
            }

            // Action Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = viewModel::runWeeklyCheckIn,
                        enabled = !state.isThinking,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonCyan,
                            contentColor = OledBlack,
                        ),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Run Weekly Integrated Check-In", fontWeight = FontWeight.Bold)
                    }

                    val quickPrompts = listOf(
                        "Check my volume gaps",
                        "Log trainer Push day",
                        "Macro check-in",
                        "Why did my legs dip?",
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickPrompts) { prompt ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    if (prompt.startsWith("Log trainer")) {
                                        messageInput = "Log today's Push day: Machine Incline Press 90 lb 3x12 RIR 1, Chest Fly 5 lb/side 3x12, Lateral Raise 65 lb 3x12"
                                    } else {
                                        viewModel.sendMessage(prompt)
                                    }
                                },
                                label = { Text(prompt) },
                            )
                        }
                    }
                }
            }

            state.errorMessage?.let { err ->
                item {
                    FlekxCard(containerColor = Surface2, borderColor = MacroCoral.copy(alpha = 0.6f)) {
                        Text(err, style = MaterialTheme.typography.bodyMedium, color = MacroCoral)
                    }
                }
            }

            // Pending Proposal Cards
            items(state.pendingProposals, key = { "proposal-${it.id}" }) { proposal ->
                FlekxCard(borderColor = NeonLime.copy(alpha = 0.6f)) {
                    Text(
                        text = proposal.type.name.replace('_', ' '),
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonLime,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(proposal.title, style = MaterialTheme.typography.titleMedium)
                    if (proposal.rationale.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        FlekxMarkdown(markdown = proposal.rationale, baseColor = TextSecondary)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.rejectProposal(proposal.id) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Dismiss")
                        }
                        Button(
                            onClick = { viewModel.approveProposal(proposal) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SuccessGreen,
                                contentColor = OledBlack,
                            ),
                        ) {
                            Text("Approve", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Chat Thread
            if (state.messages.isEmpty()) {
                item {
                    FlekxCard(containerColor = Surface2, borderColor = NeonCyan.copy(alpha = 0.45f)) {
                        Text(
                            text = "Model: ${state.modelName} · ${state.coachStyle}",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Ask Flekx Coach to analyze your lift progression, spot muscle volume gaps, adjust macros, or dictate a workout to log in 1 tap.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }
            } else {
                items(state.messages, key = { "msg-${it.id}" }) { msg ->
                    val isUser = msg.role == "USER"
                    FlekxCard(
                        containerColor = if (isUser) Surface3 else Surface2,
                        borderColor = if (isUser) NeonLime.copy(alpha = 0.35f) else NeonCyan.copy(alpha = 0.35f),
                    ) {
                        Text(
                            text = if (isUser) "YOU" else "FLEKX COACH",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUser) NeonLime else NeonCyan,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        if (isUser) {
                            Text(msg.content, style = MaterialTheme.typography.bodyMedium)
                        } else {
                            FlekxMarkdown(markdown = msg.content)
                        }
                    }
                }
            }

            if (state.isThinking) {
                item {
                    Row(
                        modifier = Modifier.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = NeonCyan)
                        Text("Gemini 4 Neon is checking your logs...", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                    }
                }
            }

            // Coach Memory Header (with Modifier.weight(1f) so Add Fact stays on 1 line)
            item {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { memoryExpanded = !memoryExpanded },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Coach Memory (${state.memories.size})", style = MaterialTheme.typography.titleMedium)
                            Icon(
                                imageVector = if (memoryExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = TextSecondary,
                            )
                        }
                        Text(
                            "Persistent facts Gemini 4 Neon reads in every session",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                    FilledTonalButton(
                        onClick = { showAddMemoryDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = NeonLime,
                            contentColor = OledBlack,
                        ),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Fact", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            if (memoryExpanded) {
                items(state.memories, key = { "mem-${it.id}" }) { memory ->
                    FlekxCard(containerColor = Surface2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = memory.category.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonCyan,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(memory.content, style = MaterialTheme.typography.bodyMedium)
                            }
                            IconButton(onClick = { viewModel.deleteMemory(memory.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete memory",
                                    tint = TextSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Chat Composer
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            color = Surface1,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = messageInput,
                    onValueChange = { messageInput = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Ask Flekx Coach or dictate a session...") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                )
                FilledTonalButton(
                    onClick = {
                        val toSend = messageInput
                        messageInput = ""
                        viewModel.sendMessage(toSend)
                    },
                    enabled = messageInput.isNotBlank() && !state.isThinking,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = NeonLime,
                        contentColor = OledBlack,
                    ),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                }
            }
        }
    }

    if (showAddMemoryDialog) {
        var selectedCategory by remember { mutableStateOf(CoachMemoryCategory.PREFERENCE) }
        var content by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddMemoryDialog = false },
            title = { Text("Add Coach Memory") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CoachMemoryCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.label) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Fact (e.g., Incline press 90 lb)") },
                        maxLines = 3,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (content.isNotBlank()) {
                            viewModel.addMemory(selectedCategory, content)
                            showAddMemoryDialog = false
                        }
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddMemoryDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showApiSettingsDialog) {
        var apiKeyInput by remember { mutableStateOf("") }
        var selectedModel by remember(state.modelName) { mutableStateOf(state.modelName) }

        AlertDialog(
            onDismissRequest = { showApiSettingsDialog = false },
            title = { Text("Gemini 4 Neon Settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (state.apiKeyConfigured) {
                            "An API key is already saved on-device. Paste a new key only if you want to replace it."
                        } else {
                            "Paste your Gemini API key (stored locally on this device)."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text("Gemini API Key") },
                        singleLine = true,
                    )
                    Text("Model", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("gemini-4-neon", "gemini-4-hydrogen").forEach { modelOpt ->
                            FilterChip(
                                selected = selectedModel == modelOpt,
                                onClick = { selectedModel = modelOpt },
                                label = { Text(modelOpt) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveApiSettings(apiKeyInput, selectedModel)
                        showApiSettingsDialog = false
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showApiSettingsDialog = false }) { Text("Cancel") }
            },
        )
    }
}
