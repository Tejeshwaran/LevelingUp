// The one place screens use for to-dos. Every change is saved locally first, then a sync is queued.
package com.tejesh.growup.data

import com.tejesh.growup.data.auth.SessionStore
import com.tejesh.growup.data.local.GrowUpDatabase
import com.tejesh.growup.data.local.toDomain
import com.tejesh.growup.data.local.toEntity
import com.tejesh.growup.di.Clock
import com.tejesh.growup.domain.DefaultTodos
import com.tejesh.growup.domain.Todo
import com.tejesh.growup.domain.TodoRules
import com.tejesh.growup.sync.SyncScheduler
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TodoRepository @Inject constructor(
    private val db: GrowUpDatabase,
    private val defaults: DefaultTodos,
    private val store: SessionStore,
    private val sync: SyncScheduler,
    private val clock: Clock,
) {
    fun today(): String = LocalDate.now().toString()

    fun observeDay(date: String): Flow<List<Todo>> =
        db.todos().observeDay(date).map { rows -> TodoRules.visible(rows.map { it.toDomain() }) }

    /** Makes sure the 3 morning tasks exist for this day. Safe to call often. */
    suspend fun ensureDefaults(date: String) {
        val userId = store.currentSession()?.userId ?: return
        db.withTransaction {
            val existing = db.todos().getDay(date).map { it.id }.toSet()
            val missing = defaults.forDay(userId, date).filter { it.id !in existing }
            if (missing.isNotEmpty()) db.todos().upsert(missing.map { it.toEntity(dirty = true) })
        }
    }

    suspend fun setDone(todo: Todo, done: Boolean) = save(TodoRules.setDone(todo, done, clock.now()))

    suspend fun add(title: String, date: String) {
        val existing = db.todos().getDay(date).map { it.toDomain() }
        TodoRules.newCustom(title, date, existing, clock.now())?.let { save(it) }
    }

    suspend fun delete(todo: Todo) {
        TodoRules.delete(todo, clock.now())?.let { save(it) }
    }

    private suspend fun save(todo: Todo) {
        db.todos().upsert(listOf(todo.toEntity(dirty = true)))
        sync.syncSoon()
    }
}
