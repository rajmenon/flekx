package com.flekx.app.ui.coach

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flekx.app.data.ai.FlekxAiService
import com.flekx.app.data.cloud.FirestoreCloudSyncRepository
import com.flekx.app.data.local.dao.CoachDao
import com.flekx.app.data.local.entity.CoachMemoryEntity
import com.flekx.app.data.local.entity.CoachMessageEntity
import com.flekx.app.data.local.entity.CoachProposalEntity
import com.flekx.app.data.local.model.CoachMemoryCategory
import com.flekx.app.data.local.model.ProposalStatus
import com.flekx.app.data.preferences.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CoachUiState(
    val coachStyle: String = "Evidence-Based & Direct",
    val modelName: String = "gemini-4-neon",
    val apiKeyConfigured: Boolean = false,
    val memories: List<CoachMemoryEntity> = emptyList(),
    val messages: List<CoachMessageEntity> = emptyList(),
    val pendingProposals: List<CoachProposalEntity> = emptyList(),
    val isThinking: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class CoachViewModel @Inject constructor(
    private val coachDao: CoachDao,
    private val prefsRepo: UserPreferencesRepository,
    private val aiService: FlekxAiService,
    private val cloudSync: FirestoreCloudSyncRepository,
) : ViewModel() {

    private val isThinking = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<CoachUiState> = combine(
        combine(prefsRepo.coachStyle, prefsRepo.geminiModel, prefsRepo.geminiApiKey) { s, m, k ->
            Triple(s, m, k)
        },
        combine(coachDao.observeActiveMemories(), coachDao.observeMessages(), coachDao.observeProposals()) { mem, msg, prop ->
            Triple(mem, msg, prop)
        },
        combine(isThinking, errorMessage) { t, e -> t to e },
    ) { (style, model, apiKey), (memories, messages, proposals), (thinking, err) ->
        CoachUiState(
            coachStyle = style,
            modelName = model,
            apiKeyConfigured = apiKey.isNotBlank(),
            memories = memories,
            messages = messages,
            pendingProposals = proposals.filter { it.status == ProposalStatus.PENDING },
            isThinking = thinking,
            errorMessage = err,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CoachUiState(),
    )

    fun sendMessage(text: String) {
        if (text.isBlank() || isThinking.value) return
        viewModelScope.launch {
            isThinking.value = true
            errorMessage.value = null
            aiService.sendCoachMessage(text)
                .onFailure { err -> errorMessage.value = err.message }
            isThinking.value = false
        }
    }

    fun runWeeklyCheckIn() {
        if (isThinking.value) return
        viewModelScope.launch {
            isThinking.value = true
            errorMessage.value = null
            aiService.runWeeklyCheckIn()
                .onFailure { err -> errorMessage.value = err.message }
            isThinking.value = false
        }
    }

    fun approveProposal(proposal: CoachProposalEntity) {
        viewModelScope.launch {
            aiService.approveProposal(proposal)
            cloudSync.triggerBackgroundPush()
        }
    }

    fun rejectProposal(proposalId: Long) {
        viewModelScope.launch {
            aiService.rejectProposal(proposalId)
        }
    }

    fun saveApiSettings(apiKey: String, model: String) {
        viewModelScope.launch {
            if (apiKey.isNotBlank()) {
                prefsRepo.setGeminiApiKey(apiKey)
            }
            prefsRepo.setGeminiModel(model)
            errorMessage.value = null
        }
    }

    fun addMemory(category: CoachMemoryCategory, content: String) {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            coachDao.insertMemory(
                CoachMemoryEntity(
                    category = category,
                    content = trimmed,
                ),
            )
            cloudSync.triggerBackgroundPush()
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            coachDao.deleteMemory(id)
        }
    }
}
