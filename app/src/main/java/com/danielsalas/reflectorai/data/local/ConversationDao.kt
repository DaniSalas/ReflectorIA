package com.danielsalas.reflectorai.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversation_messages ORDER BY createdAt, id")
    fun observeMessages(): Flow<List<ConversationMessage>>

    @Query("SELECT * FROM conversation_messages ORDER BY id DESC LIMIT :limit")
    suspend fun getRecentMessages(limit: Int): List<ConversationMessage>

    @Insert
    suspend fun insert(message: ConversationMessage)

    @Query("DELETE FROM conversation_messages")
    suspend fun deleteAll()
}
