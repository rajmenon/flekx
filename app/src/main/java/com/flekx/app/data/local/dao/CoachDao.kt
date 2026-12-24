package com.flekx.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.flekx.app.data.local.entity.CoachMemoryEntity
import com.flekx.app.data.local.entity.CoachMessageEntity
import com.flekx.app.data.local.entity.CoachProposalEntity
import com.flekx.app.data.local.model.ProposalStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface CoachDao {
    @Query("SELECT * FROM coach_memory WHERE isActive = 1 ORDER BY updatedAt DESC")
    fun observeActiveMemories(): Flow<List<CoachMemoryEntity>>

    @Query("SELECT * FROM coach_memory ORDER BY updatedAt DESC")
    suspend fun getAllMemories(): List<CoachMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: CoachMemoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemories(memories: List<CoachMemoryEntity>)

    @Query("DELETE FROM coach_memory WHERE id = :id")
    suspend fun deleteMemory(id: Long)

    @Query("SELECT * FROM coach_messages ORDER BY createdAt ASC")
    fun observeMessages(): Flow<List<CoachMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: CoachMessageEntity): Long

    @Query("DELETE FROM coach_messages")
    suspend fun clearMessages()

    @Query("SELECT * FROM coach_proposals ORDER BY createdAt DESC")
    fun observeProposals(): Flow<List<CoachProposalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProposal(proposal: CoachProposalEntity): Long

    @Query("UPDATE coach_proposals SET status = :status WHERE id = :id")
    suspend fun updateProposalStatus(id: Long, status: ProposalStatus)
}
