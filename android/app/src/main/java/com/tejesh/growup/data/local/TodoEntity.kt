// Room table for to-dos on the phone (the offline cache), plus mapping to the domain model.
package com.tejesh.growup.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.tejesh.growup.domain.Todo
import com.tejesh.growup.domain.TodoKind

@Entity(tableName = "todo_items", indices = [Index("date"), Index("dirty")])
data class TodoEntity(
    @PrimaryKey val id: String,
    val date: String,
    val kind: String,
    val title: String,
    val done: Boolean,
    val doneAt: Long?,
    val sortOrder: Int,
    val updatedAt: Long,
    val deleted: Boolean,
    /** True when this row changed on the phone and the server has not seen it yet. */
    val dirty: Boolean,
)

fun TodoEntity.toDomain() = Todo(id, date, TodoKind.fromWire(kind), title, done, doneAt, sortOrder, updatedAt, deleted)

fun Todo.toEntity(dirty: Boolean) = TodoEntity(id, date, kind.wire, title, done, doneAt, sortOrder, updatedAt, deleted, dirty)
