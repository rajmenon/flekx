package com.flekx.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.flekx.app.data.local.model.CoachMemoryCategory
import com.flekx.app.data.local.model.ProposalStatus
import com.flekx.app.data.local.model.ProposalType
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "coach_memory")
data class CoachMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: CoachMemoryCategory,
    val content: String,
    val updatedAt: Long = System.currentTimeMillis(),
    val isActive: Boolean = true,
)

@Serializable
@Entity(tableName = "coach_messages")
data class CoachMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // USER | ASSISTANT | SYSTEM_BRIEF
    val content: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(tableName = "coach_proposals")
data class CoachProposalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: ProposalType,
    val title: String,
    val rationale: String,
    val payloadJson: String,
    val status: ProposalStatus = ProposalStatus.PENDING,
    val createdAt: Long = System.currentTimeMillis(),
)
