// JSON shapes sent to and received from the server. Field names match the server exactly.
@file:Suppress("PropertyName")

package com.tejesh.growup.data.remote

import com.tejesh.growup.domain.Todo
import com.tejesh.growup.domain.TodoKind
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class Credentials(val email: String, val password: String)

@Serializable
data class UserDto(val id: String, val email: String, val settings: JsonObject = JsonObject(emptyMap()))

@Serializable
data class AuthResponse(val token: String, val user: UserDto)

@Serializable
data class ErrorResponse(val error: String = "unknown", val message: String? = null)

@Serializable
data class TodoDto(
    val id: String,
    val date: String,
    val kind: String,
    val title: String,
    val done: Boolean,
    val done_at: Long?,
    val sort_order: Int,
    val updated_at: Long,
    val deleted: Boolean,
)

@Serializable
data class VocabDto(
    val id: String,
    val german: String,
    val english: String,
    val example: String,
    val stage: Int,
    val due_date: String,
    val last_reviewed_at: Long?,
    val source_conversation_id: String?,
    val created_at: Long,
    val updated_at: Long,
    val deleted: Boolean,
)

@Serializable
data class SummaryDto(val new_words: List<String> = emptyList(), val mistakes: List<String> = emptyList())

@Serializable
data class ConversationDto(
    val id: String,
    val date: String,
    val topic_id: String,
    val exchange_count: Int,
    val ended: Boolean,
    val summary: SummaryDto? = null,
    val created_at: Long,
    val updated_at: Long,
    val deleted: Boolean,
)

@Serializable
data class CorrectionDto(val wrong: String = "", val right: String = "", val why: String = "")

@Serializable
data class MessageDto(
    val id: String,
    val conversation_id: String,
    val role: String,
    val text: String,
    val corrections: List<CorrectionDto> = emptyList(),
    val new_words: List<String> = emptyList(),
    val created_at: Long,
    val updated_at: Long,
    val deleted: Boolean,
)

/** Devices send to-dos and vocabulary. Conversations and messages only come down from the server. */
@Serializable
data class SyncChanges(
    val todo_items: List<TodoDto> = emptyList(),
    val vocabulary_items: List<VocabDto> = emptyList(),
    val conversations: List<ConversationDto> = emptyList(),
    val messages: List<MessageDto> = emptyList(),
)

@Serializable
data class AgentRequest(val local_date: String, val text: String? = null)

@Serializable
data class AgentResponse(
    val conversation: ConversationDto? = null,
    val messages: List<MessageDto> = emptyList(),
    val notice: String? = null,
    val german_task_done: Boolean = false,
)

@Serializable
data class SyncRequest(val since: Long, val changes: SyncChanges)

@Serializable
data class SyncResponse(val changes: SyncChanges, val cursor: Long, val has_more: Boolean)

fun Todo.toDto() = TodoDto(id, date, kind.wire, title, done, doneAt, sortOrder, updatedAt, deleted)

fun TodoDto.toDomain() = Todo(id, date, TodoKind.fromWire(kind), title, done, done_at, sort_order, updated_at, deleted)
