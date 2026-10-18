// Talks to the German agent on the server and keeps the chat in the local database.
// The chat needs the internet; reading old messages works offline.
package com.tejesh.growup.data

import com.tejesh.growup.data.auth.SessionStore
import com.tejesh.growup.data.local.ConversationEntity
import com.tejesh.growup.data.local.GrowUpDatabase
import com.tejesh.growup.data.local.MessageEntity
import com.tejesh.growup.data.remote.AgentRequest
import com.tejesh.growup.data.remote.AgentResponse
import com.tejesh.growup.data.remote.ErrorResponse
import com.tejesh.growup.data.remote.GrowUpApi
import com.tejesh.growup.data.remote.SyncChanges
import com.tejesh.growup.sync.SyncEngine
import com.tejesh.growup.sync.SyncScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class ChatSnapshot(val conversation: ConversationEntity, val messages: List<MessageEntity>)

/** What one agent call gave back, for the screen. */
data class TurnOutcome(val notice: String?, val germanTaskDone: Boolean)

@Singleton
class ChatRepository @Inject constructor(
    private val api: GrowUpApi,
    private val db: GrowUpDatabase,
    private val store: SessionStore,
    private val engine: SyncEngine,
    private val sync: SyncScheduler,
    private val json: Json,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeDay(date: String): Flow<ChatSnapshot?> = db.chat().observeLatest(date).flatMapLatest { conv ->
        if (conv == null) flowOf(null) else db.chat().observeMessages(conv.id).map { ChatSnapshot(conv, it) }
    }

    suspend fun start(date: String) = call { t -> api.agentStart(t, AgentRequest(date)) }
    suspend fun send(date: String, text: String) = call { t -> api.agentMessage(t, AgentRequest(date, text)) }
    suspend fun end(date: String) = call { t -> api.agentEnd(t, AgentRequest(date)) }

    private suspend fun call(block: suspend (String) -> AgentResponse): Result<TurnOutcome> {
        val token = store.token() ?: return Result.failure(Exception("Please log in again."))
        return try {
            val res = block("Bearer $token")
            engine.apply(SyncChanges(conversations = listOfNotNull(res.conversation), messages = res.messages))
            sync.syncSoon() // brings down new words and the ticked German task
            Result.success(TurnOutcome(res.notice, res.german_task_done))
        } catch (e: HttpException) {
            val body = runCatching { json.decodeFromString<ErrorResponse>(e.response()?.errorBody()?.string() ?: "") }.getOrNull()
            Result.failure(Exception(body?.message ?: "Server error (${e.code()}). Try again."))
        } catch (e: IOException) {
            Result.failure(Exception("No connection. The conversation needs the internet."))
        }
    }
}
