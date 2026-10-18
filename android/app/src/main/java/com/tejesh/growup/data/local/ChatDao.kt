// Database queries for conversations, messages and vocabulary.
package com.tejesh.growup.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    /** The newest conversation of a day (open or ended). */
    @Query("SELECT * FROM conversations WHERE date = :date AND deleted = 0 ORDER BY createdAt DESC LIMIT 1")
    fun observeLatest(date: String): Flow<ConversationEntity?>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId AND deleted = 0 ORDER BY createdAt")
    fun observeMessages(conversationId: String): Flow<List<MessageEntity>>

    @Upsert
    suspend fun upsertConversations(items: List<ConversationEntity>)

    @Upsert
    suspend fun upsertMessages(items: List<MessageEntity>)

    @Query("DELETE FROM conversations")
    suspend fun clearConversations()

    @Query("DELETE FROM messages")
    suspend fun clearMessages()
}

@Dao
interface VocabDao {
    @Query("SELECT * FROM vocabulary_items WHERE id IN (:ids)")
    suspend fun getMany(ids: List<String>): List<VocabEntity>

    @Query("SELECT * FROM vocabulary_items WHERE dirty = 1")
    suspend fun dirty(): List<VocabEntity>

    @Upsert
    suspend fun upsert(items: List<VocabEntity>)

    @Query("DELETE FROM vocabulary_items")
    suspend fun clear()
}
