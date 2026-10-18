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
data class SyncChanges(val todo_items: List<TodoDto> = emptyList())

@Serializable
data class SyncRequest(val since: Long, val changes: SyncChanges)

@Serializable
data class SyncResponse(val changes: SyncChanges, val cursor: Long, val has_more: Boolean)

fun Todo.toDto() = TodoDto(id, date, kind.wire, title, done, doneAt, sortOrder, updatedAt, deleted)

fun TodoDto.toDomain() = Todo(id, date, TodoKind.fromWire(kind), title, done, done_at, sort_order, updated_at, deleted)
