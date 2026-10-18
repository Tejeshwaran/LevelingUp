// Room tables for conversations, chat messages and vocabulary (all filled by sync and the agent).
package com.tejesh.growup.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "conversations", indices = [Index("date")])
data class ConversationEntity(
    @PrimaryKey val id: String,
    val date: String,
    val topicId: String,
    val exchangeCount: Int,
    val ended: Boolean,
    /** JSON { new_words, mistakes } or null. */
    val summaryJson: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val deleted: Boolean,
)

@Entity(tableName = "messages", indices = [Index("conversationId")])
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String,
    val text: String,
    /** JSON array of { wrong, right, why }. */
    val correctionsJson: String,
    /** JSON array of German words saved with this reply. */
    val newWordsJson: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deleted: Boolean,
)

@Entity(tableName = "vocabulary_items", indices = [Index("dueDate"), Index("dirty")])
data class VocabEntity(
    @PrimaryKey val id: String,
    val german: String,
    val english: String,
    val example: String,
    val stage: Int,
    val dueDate: String,
    val lastReviewedAt: Long?,
    val sourceConversationId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val deleted: Boolean,
    val dirty: Boolean,
)
