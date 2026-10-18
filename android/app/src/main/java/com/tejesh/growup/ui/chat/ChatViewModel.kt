// Conversation screen state: today's topic, the messages, the exchange count, and start/send/end actions.
package com.tejesh.growup.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tejesh.growup.data.ChatRepository
import com.tejesh.growup.data.ChatSnapshot
import com.tejesh.growup.data.TodoRepository
import com.tejesh.growup.data.TurnOutcome
import com.tejesh.growup.domain.Topic
import com.tejesh.growup.domain.Topics
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChatUi(
    val date: String = "",
    val topic: Topic? = null,
    val chat: ChatSnapshot? = null,
    /** The learner's message while Funke is answering. */
    val pending: String? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
) {
    val open: Boolean get() = chat != null && !chat.conversation.ended
}

private data class Local(val pending: String? = null, val busy: Boolean = false, val error: String? = null, val notice: String? = null)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ChatViewModel @Inject constructor(
    private val repo: ChatRepository,
    private val todos: TodoRepository,
    private val topics: Topics,
    val voice: GermanVoice,
) : ViewModel() {
    private val date = MutableStateFlow(todos.today())
    private val local = MutableStateFlow(Local())

    private val chat = date.flatMapLatest { repo.observeDay(it) }

    val state: StateFlow<ChatUi> = combine(date, chat, local) { d, chat, l ->
        val topic = chat?.conversation?.topicId?.takeIf { !chat.conversation.ended }?.let(topics::byId) ?: topics.forDate(d)
        ChatUi(d, topic, chat, l.pending, l.busy, l.error, l.notice)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChatUi())

    fun onShown() {
        date.value = todos.today()
    }

    fun start() = run(null) { repo.start(date.value) }

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        run(clean) { repo.send(date.value, clean) }
    }

    fun end() = run(null) { repo.end(date.value) }

    fun dismissError() = local.update { it.copy(error = null, notice = null) }

    private fun run(pending: String?, block: suspend () -> Result<TurnOutcome>) {
        if (local.value.busy) return
        local.value = Local(pending = pending, busy = true)
        viewModelScope.launch {
            val r = block()
            local.value = Local(
                error = r.exceptionOrNull()?.message,
                notice = r.getOrNull()?.let { if (it.germanTaskDone) "German task ticked. Super!" else it.notice },
            )
        }
    }

    override fun onCleared() {
        voice.stop()
    }
}
