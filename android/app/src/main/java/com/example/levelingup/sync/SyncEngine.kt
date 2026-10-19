// One sync run: send changed records of every table, receive everything new page by page, merge with last-write-wins.
// The phone never waits for this: the app works from its own database the whole time.
package com.example.levelingup.sync

import androidx.room.withTransaction
import com.example.levelingup.data.auth.SessionStore
import com.example.levelingup.data.db.AppDatabase
import com.example.levelingup.data.db.Syncable
import com.example.levelingup.data.remote.Api
import com.example.levelingup.data.remote.SyncChanges
import com.example.levelingup.data.remote.SyncRequest
import com.example.levelingup.di.Clock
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

/** Pure merge step: which incoming records should overwrite the local copy. They are stored as clean. */
fun <T : Syncable<T>> mergeIncoming(local: Map<String, T>, incoming: List<T>): List<T> =
    incoming.filter { SyncMerge.takeIncoming(local[it.id]?.updatedAt, it.updatedAt) }.map { it.clean() }

@Singleton
class SyncEngine @Inject constructor(
    private val api: Api,
    private val db: AppDatabase,
    private val store: SessionStore,
    private val clock: Clock,
) {
    private val mutex = Mutex()

    suspend fun run(): SyncResult = mutex.withLock {
        val token = store.token() ?: return SyncResult.NotLoggedIn
        try {
            var since = store.cursor()
            var push = SyncChanges(
                missionDays = db.missionDays().dirty(),
                tasks = db.tasks().dirty(),
                scenarioProgress = db.scenarioProgress().dirty(),
                vocab = db.vocab().dirty(),
                reviewLogs = db.reviewLogs().dirty(),
                lockEvents = db.lockEvents().dirty(),
                xpEvents = db.xpEvents().dirty(),
            )
            repeat(MAX_PAGES) {
                val res = api.sync("Bearer $token", SyncRequest(since, push))
                push = SyncChanges() // send our changes only once
                apply(res.changes)
                since = res.cursor
                store.saveSync(since, clock.now())
                if (!res.hasMore) return SyncResult.Ok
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

    private suspend fun apply(c: SyncChanges) = db.withTransaction {
        merge(c.missionDays, { db.missionDays().getMany(it) }, { db.missionDays().upsert(it) })
        merge(c.tasks, { db.tasks().getMany(it) }, { db.tasks().upsert(it) })
        merge(c.scenarioProgress, { db.scenarioProgress().getMany(it) }, { db.scenarioProgress().upsert(it) })
        merge(c.vocab, { db.vocab().getMany(it) }, { db.vocab().upsert(it) })
        merge(c.reviewLogs, { db.reviewLogs().getMany(it) }, { db.reviewLogs().upsert(it) })
        merge(c.lockEvents, { db.lockEvents().getMany(it) }, { db.lockEvents().upsert(it) })
        merge(c.xpEvents, { db.xpEvents().getMany(it) }, { db.xpEvents().upsert(it) })
    }

    private suspend fun <T : Syncable<T>> merge(
        incoming: List<T>,
        load: suspend (List<String>) -> List<T>,
        save: suspend (List<T>) -> Unit,
    ) {
        if (incoming.isEmpty()) return
        val local = load(incoming.map { it.id }).associateBy { it.id }
        val winners = mergeIncoming(local, incoming)
        if (winners.isNotEmpty()) save(winners)
    }

    private companion object {
        const val MAX_PAGES = 50
    }
}
