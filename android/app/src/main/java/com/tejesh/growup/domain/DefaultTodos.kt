// Builds the default morning to-dos from shared/default-todos.json.
// IDs come from user + day + kind, so phone and laptop create the very same items.
package com.tejesh.growup.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
private data class DefaultsFile(val id_namespace: String, val items: List<DefaultItem>)

@Serializable
private data class DefaultItem(val kind: String, val title: String, val sort_order: Int)

class DefaultTodos(source: String) {
    companion object {
        const val CREATED_AT = 1L
        private val json = Json { ignoreUnknownKeys = true }
    }

    private val file = DefaultTodos.json.decodeFromString<DefaultsFile>(source)
    private val namespace = UUID.fromString(file.id_namespace)

    fun idFor(userId: String, date: String, kind: String): String =
        Uuid5.from(namespace, "$userId/$date/$kind").toString()

    /**
     * Default items get the oldest possible time (1 ms after 1970), not "now".
     * So a device that makes today's list late can never overwrite a tick from another device.
     */
    fun forDay(userId: String, date: String): List<Todo> = file.items.map {
        Todo(
            id = idFor(userId, date, it.kind),
            date = date,
            kind = TodoKind.fromWire(it.kind),
            title = it.title,
            done = false,
            doneAt = null,
            sortOrder = it.sort_order,
            updatedAt = CREATED_AT,
            deleted = false,
        )
    }
}
