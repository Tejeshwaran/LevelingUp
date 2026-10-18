// The to-do item as the app sees it. Mirrors the server's todo_items table.
package com.tejesh.growup.domain

enum class TodoKind(val wire: String) {
    WATER("water"), GERMAN("german"), VOCAB("vocab"), CUSTOM("custom");

    companion object {
        fun fromWire(s: String): TodoKind = entries.firstOrNull { it.wire == s } ?: CUSTOM
    }
}

data class Todo(
    val id: String,
    /** Local day, YYYY-MM-DD. */
    val date: String,
    val kind: TodoKind,
    val title: String,
    val done: Boolean,
    val doneAt: Long?,
    val sortOrder: Int,
    /** When this device (or another) last changed it. Used for last-write-wins. */
    val updatedAt: Long,
    val deleted: Boolean,
)
