// One sync run: send changed to-dos and words, receive everything new page by page, merge with last-write-wins.
package com.tejesh.growup.sync

import androidx.room.withTransaction
import com.tejesh.growup.data.auth.SessionStore
import com.tejesh.growup.data.local.GrowUpDatabase
import com.tejesh.growup.data.local.TodoEntity
import com.tejesh.growup.data.local.VocabEntity
import com.tejesh.growup.data.local.toDomain
import com.tejesh.growup.data.local.toEntity
import com.tejesh.growup.data.remote.GrowUpApi
import com.tejesh.growup.data.remote.SyncChanges
import com.tejesh.growup.data.remote.SyncRequest
import com.tejesh.growup.data.remote.TodoDto
import com.tejesh.growup.data.remote.VocabDto
import com.tejesh.growup.data.remote.toDomain
import com.tejesh.growup.data.remote.toDto
import com.tejesh.growup.data.remote.toEntity
import com.tejesh.growup.di.Clock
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

/** Pure merge step: which incoming to-dos should overwrite the local cache. */
fun mergeIncoming(local: Map<String, TodoEntity>, incoming: List<TodoDto>): List<TodoEntity> =
    incoming.filter { SyncMerge.takeIncoming(local[it.id]?.updatedAt, it.updated_at) }
        .map { it.toDomain().toEntity(dirty = false) }

/** Same rule for vocabulary. */
fun mergeIncomingVocab(local: Map<String, VocabEntity>, incoming: List<VocabDto>): List<VocabEntity> =
    incoming.filter { SyncMerge.takeIncoming(local[it.id]?.updatedAt, it.updated_at) }
        .map { it.toEntity(dirty = false) }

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
            var push = SyncChanges(
                todo_items = db.todos().dirty().map { it.toDomain().toDto() },
                vocabulary_items = db.vocab().dirty().map { it.toDto() },
            )
            repeat(MAX_PAGES) {
                val res = api.sync("Bearer $token", SyncRequest(since, push))
                push = SyncChanges() // send our changes only once
                apply(res.changes)
                since = res.cursor
                store.saveSync(since, clock.now())
                if (!res.has_more) return SyncResult.Ok
            }
            SyncResult.Ok
        } catch (e: HttpException) {
            if (e.code() == 401) {
                store.expireToken() // back to the login screen; cache and unsynced changes stay
                SyncResult.NotLoggedIn
            } else {
                SyncResult.Failed("Server error ${e.code()}")
            }
        } catch (e: IOException) {
            SyncResult.Offline
        }
    }

    /** Saves records from the server. Also used for agent replies, which carry the same shapes. */
    suspend fun apply(c: SyncChanges) = db.withTransaction {
        if (c.todo_items.isNotEmpty()) {
            val local = db.todos().getMany(c.todo_items.map { it.id }).associateBy { it.id }
            db.todos().upsert(mergeIncoming(local, c.todo_items))
        }
        if (c.vocabulary_items.isNotEmpty()) {
            val local = db.vocab().getMany(c.vocabulary_items.map { it.id }).associateBy { it.id }
            db.vocab().upsert(mergeIncomingVocab(local, c.vocabulary_items))
        }
        // Conversations and messages are written only by the server: always take its copy.
        if (c.conversations.isNotEmpty()) db.chat().upsertConversations(c.conversations.map { it.toEntity() })
        if (c.messages.isNotEmpty()) db.chat().upsertMessages(c.messages.map { it.toEntity() })
    }

    private companion object {
        const val MAX_PAGES = 50
    }
}
