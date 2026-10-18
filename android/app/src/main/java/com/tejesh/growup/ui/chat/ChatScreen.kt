// Conversation screen: start today's topic, chat with Funke, see feedback, end the session.
package com.tejesh.growup.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tejesh.growup.data.remote.summary
import com.tejesh.growup.ui.util.OnResume

/** Same number the server uses (shared/rules.json). */
private const val GOAL = 8

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(vm: ChatViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    OnResume { vm.onShown() }

    Scaffold(topBar = {
        TopAppBar(
            title = {
                Column {
                    Text("Talk with Funke")
                    s.topic?.let { Text("${it.de} · ${it.en}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            },
            actions = { if (s.open) TextButton(onClick = vm::end, enabled = !s.busy) { Text("End") } },
        )
    }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).imePadding()) {
            if (s.open) {
                val n = s.chat!!.conversation.exchangeCount
                Column(Modifier.padding(horizontal = 16.dp)) {
                    LinearProgressIndicator(progress = { (n.toFloat() / GOAL).coerceAtMost(1f) }, modifier = Modifier.fillMaxWidth())
                    Text(
                        if (n >= GOAL) "$n exchanges · German task done" else "$n / $GOAL exchanges",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            (s.error ?: s.notice)?.let {
                Text(
                    it, color = if (s.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
            if (s.open || (s.chat != null && s.busy)) {
                Messages(s, Modifier.weight(1f), onSpeak = vm.voice::say)
                if (s.open) Composer(enabled = !s.busy, onSend = vm::send)
            } else {
                StartPanel(s, Modifier.weight(1f), onStart = vm::start)
            }
        }
    }
}

@Composable
private fun Messages(s: ChatUi, modifier: Modifier, onSpeak: (String) -> Unit) {
    val list = rememberLazyListState()
    val messages = s.chat?.messages.orEmpty()
    val count = messages.size + (if (s.pending != null) 1 else 0) + (if (s.busy) 1 else 0)
    LaunchedEffect(count) { if (count > 0) list.animateScrollToItem(count - 1) }
    LazyColumn(modifier.padding(horizontal = 16.dp), state = list, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Spacer(Modifier.height(4.dp)) }
        items(messages, key = { it.id }) { m ->
            if (m.role == "assistant") AssistantBubble(m, onSpeak) else UserBubble(m.text)
        }
        s.pending?.let { item { UserBubble(it, faded = true) } }
        if (s.busy) item { Thinking() }
    }
}

@Composable
private fun Composer(enabled: Boolean, onSend: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val send = {
        if (text.isNotBlank()) {
            onSend(text)
            text = ""
        }
    }
    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text, onValueChange = { text = it }, placeholder = { Text("Auf Deutsch antworten…") },
            maxLines = 4, modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { send() }),
        )
        Spacer(Modifier.width(8.dp))
        FilledIconButton(onClick = send, enabled = enabled && text.isNotBlank()) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
        }
    }
}

@Composable
private fun StartPanel(s: ChatUi, modifier: Modifier, onStart: () -> Unit) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val ended = s.chat?.conversation?.takeIf { it.ended }
        ended?.summary()?.let { sum ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Today's session", style = MaterialTheme.typography.titleMedium)
                    Text("${ended.exchangeCount} exchanges")
                    if (sum.new_words.isNotEmpty()) Text("New words: " + sum.new_words.joinToString(", "))
                    sum.mistakes.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
        s.topic?.let { t ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Today's topic", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(t.de, style = MaterialTheme.typography.headlineSmall)
                    Text(t.en, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(t.scene, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Text("Talk for about ten minutes. After $GOAL exchanges, the German task ticks itself.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onStart, enabled = !s.busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(if (s.busy) "Starting…" else if (ended != null) "Start another session" else "Start today's conversation")
        }
    }
}
