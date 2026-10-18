// One sync run: send changed to-dos, receive new ones page by page, merge with last-write-wins.
package com.tejesh.growup.sync

import com.tejesh.growup.data.auth.SessionStore
import com.tejesh.growup.data.local.GrowUpDatabase
import com.tejesh.growup.data.local.TodoEntity
import com.tejesh.growup.data.local.toEntity
import com.tejesh.growup.data.local.toDomain
import com.tejesh.growup.data.remote.GrowUpApi
import com.tejesh.growup.data.remote.SyncChanges
import com.tejesh.growup.data.remote.SyncRequest
import com.tejesh.growup.data.remote.TodoDto
import com.tejesh.growup.data.remote.toDomain
import com.tejesh.growup.data.remote.toDto
import com.tejesh.growup.di.Clock
import androidx.room.withTransaction
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SyncResult {
    data object Ok : SyncResult
    data object NotLoggedIn : SyncResult
    data object Offline : SyncResult
    data class Failed(val message: String) : SyncResult
}

/** Pure merge step: which incoming records should overwrite the local cache. */
fun mergeIncoming(local: Map<String, TodoEntity>, incoming: List<TodoDto>): List<TodoEntity> =
    incoming.filter { SyncMerge.takeIncoming(local[it.id]?.updatedAt, it.updated_at) }
        .map { it.toDomain().toEntity(dirty = false) }

@Singleton
class SyncEngine @Inject constructor(
    private val api: GrowUpApi,
    private val db: GrowUpDatabase,
    private val store: SessionStore,
    private val clock: Clock,
) {
    private val mutex = Mutex()

    suspend fun run(): SyncResult = mutex.withLock {
        val token = store.token() ?: return SyncResult.NotLoggedIn
        try {
            var since = store.cursor()
            var push = db.todos().dirty().map { it.toDomain().toDto() }
            repeat(MAX_PAGES) {
                val res = api.sync("Bearer $token", SyncRequest(since, SyncChanges(push)))
                push = emptyList() // send our changes only once
                db.withTransaction {
                    val ids = res.changes.todo_items.map { it.id }
                    val local = db.todos().getMany(ids).associateBy { it.id }
                    db.todos().upsert(mergeIncoming(local, res.changes.todo_items))
                }
                since = res.cursor
                store.saveSync(since, clock.now())
                if (!res.has_more) return SyncResult.Ok
            }
            SyncResult.Ok
        } catch (e: HttpException) {
            if (e.code() == 401) {
                store.clear() // token expired or revoked: back to the login screen, cache stays
                SyncResult.NotLoggedIn
            } else {
                SyncResult.Failed("Server error ${e.code()}")
            }
        } catch (e: IOException) {
            SyncResult.Offline
        }
    }

    private companion object {
        const val MAX_PAGES = 50
    }
}
