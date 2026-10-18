// To-do rules with no Android code: ticking, adding, deleting, counting what is left.
package com.tejesh.growup.domain

import java.util.UUID

object TodoRules {
    const val MAX_TITLE = 500

    fun setDone(todo: Todo, done: Boolean, now: Long): Todo =
        if (todo.done == done) todo
        else todo.copy(done = done, doneAt = if (done) now else null, updatedAt = now)

    /** A new task of your own, placed after everything else on that day. Null if the title is blank. */
    fun newCustom(title: String, date: String, existing: List<Todo>, now: Long): Todo? {
        val clean = title.trim().take(MAX_TITLE)
        if (clean.isEmpty()) return null
        val nextSort = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        return Todo(UUID.randomUUID().toString(), date, TodoKind.CUSTOM, clean, false, null, nextSort, now, false)
    }

    /** Only your own tasks can be deleted. The 3 morning tasks always stay. */
    fun canDelete(todo: Todo): Boolean = todo.kind == TodoKind.CUSTOM

    fun delete(todo: Todo, now: Long): Todo? = if (canDelete(todo)) todo.copy(deleted = true, updatedAt = now) else null

    fun visible(todos: List<Todo>): List<Todo> = todos.filter { !it.deleted }.sortedWith(compareBy({ it.sortOrder }, { it.title }))

    fun remaining(todos: List<Todo>): Int = todos.count { !it.deleted && !it.done }

    fun allDone(todos: List<Todo>): Boolean = todos.any { !it.deleted } && remaining(todos) == 0
}
