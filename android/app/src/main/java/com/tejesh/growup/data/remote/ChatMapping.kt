// Converts conversation, message and vocabulary JSON from the server into Room rows and back.
package com.tejesh.growup.data.remote

import com.tejesh.growup.data.local.ConversationEntity
import com.tejesh.growup.data.local.MessageEntity
import com.tejesh.growup.data.local.VocabEntity
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

private val json = Json { ignoreUnknownKeys = true }

fun ConversationDto.toEntity() = ConversationEntity(
    id, date, topic_id, exchange_count, ended,
    summary?.let { json.encodeToString(SummaryDto.serializer(), it) },
    created_at, updated_at, deleted,
)

fun MessageDto.toEntity() = MessageEntity(
    id, conversation_id, role, text,
    json.encodeToString(ListSerializer(CorrectionDto.serializer()), corrections),
    json.encodeToString(ListSerializer(String.serializer()), new_words),
    created_at, updated_at, deleted,
)

fun MessageEntity.corrections(): List<CorrectionDto> =
    runCatching { json.decodeFromString(ListSerializer(CorrectionDto.serializer()), correctionsJson) }.getOrDefault(emptyList())

fun MessageEntity.newWords(): List<String> =
    runCatching { json.decodeFromString(ListSerializer(String.serializer()), newWordsJson) }.getOrDefault(emptyList())

fun ConversationEntity.summary(): SummaryDto? =
    summaryJson?.let { runCatching { json.decodeFromString(SummaryDto.serializer(), it) }.getOrNull() }

fun VocabDto.toEntity(dirty: Boolean) = VocabEntity(
    id, german, english, example, stage, due_date, last_reviewed_at, source_conversation_id, created_at, updated_at, deleted, dirty,
)

fun VocabEntity.toDto() = VocabDto(
    id, german, english, example, stage, dueDate, lastReviewedAt, sourceConversationId, createdAt, updatedAt, deleted,
)
