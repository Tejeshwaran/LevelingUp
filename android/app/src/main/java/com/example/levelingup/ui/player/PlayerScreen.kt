// The scenario player: the dialogue so far, your three options (or the mic), feedback with an English note, and the result.
package com.example.levelingup.ui.player

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.levelingup.content.Turn
import com.example.levelingup.domain.Answer
import com.example.levelingup.speech.SpeechSupport
import com.example.levelingup.speech.VoiceStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(onClose: () -> Unit, vm: PlayerViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val voiceStatus by vm.voice.status.collectAsStateWithLifecycle()
    val support by vm.speechInput.support.collectAsStateWithLifecycle()
    var confirmClose by remember { mutableStateOf(false) }
    val sc = s.scenario ?: run {
        Text("This scenario could not be loaded.", modifier = Modifier.padding(24.dp))
        return
    }
    val list = rememberLazyListState()
    LaunchedEffect(s.shown, s.phase) { list.animateScrollToItem(maxOf(0, list.layoutInfo.totalItemsCount - 1)) }

    Scaffold(topBar = {
        TopAppBar(
            title = {
                Column {
                    Text(sc.title, maxLines = 1)
                    Text("${sc.partner.name} · ${sc.partner.role} · ${sc.level}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            navigationIcon = {
                IconButton(onClick = { if (s.phase == Phase.DONE) onClose() else confirmClose = true }) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            },
        )
    }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            LinearProgressIndicator(progress = { s.shown.toFloat() / sc.turns.size }, modifier = Modifier.fillMaxWidth())
            LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp), state = list, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text("Goal: ${sc.goalEn}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
                    if (voiceStatus == VoiceStatus.MISSING) {
                        Text("No German voice on this phone: lines are shown but not read aloud.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
                for (i in 0 until s.shown) {
                    val t = sc.turns[i]
                    item(key = i) {
                        if (t.isPartner) PartnerLine(t, onSpeak = { vm.repeat(i) }) else UserLine(t, s.answers[i])
                    }
                }
                item(key = "panel") {
                    when (s.phase) {
                        Phase.ASK -> if (s.index < sc.turns.size) AskPanel(vm, s, support)
                        Phase.FEEDBACK -> FeedbackPanel(sc.turns[s.index], s.answers[s.index], onNext = vm::next)
                        Phase.DONE -> DonePanel(s, onClose)
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    if (confirmClose) {
        AlertDialog(
            onDismissRequest = { confirmClose = false },
            title = { Text("Leave this scenario?") },
            text = { Text("It won't count as finished. You can start it again any time.") },
            confirmButton = { TextButton(onClick = { confirmClose = false; onClose() }) { Text("Leave") } },
            dismissButton = { TextButton(onClick = { confirmClose = false }) { Text("Keep going") } },
        )
    }
}

@Composable
private fun PartnerLine(t: Turn, onSpeak: () -> Unit) {
    var showEn by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.widthIn(max = 340.dp).clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)).background(c.surface).padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f, fill = false).padding(vertical = 10.dp)) {
            Text(t.de.orEmpty(), style = MaterialTheme.typography.bodyLarge)
            if (showEn) Text(t.en.orEmpty(), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            else TextButton(onClick = { showEn = true }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                Text("Show English", style = MaterialTheme.typography.labelSmall)
            }
        }
        IconButton(onClick = onSpeak) { Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = "Read aloud", tint = c.onSurfaceVariant) }
    }
}

@Composable
private fun UserLine(t: Turn, a: Answer?) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Column(
            Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)).background(c.primary.copy(alpha = 0.9f)).padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(t.correct.orEmpty(), color = c.onPrimary, style = MaterialTheme.typography.bodyLarge)
            Text(if (a?.correct == true) "✓ " + if (a.bySpeech) "said" else "chosen" else "✗ you picked another answer", color = c.onPrimary.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AskPanel(vm: PlayerViewModel, s: PlayerUi, support: SpeechSupport) {
    val context = LocalContext.current
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) vm.listen() }
    val c = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Your turn – what do you say?", style = MaterialTheme.typography.titleSmall, color = c.primary)
        vm.options().forEach { opt ->
            OutlinedButton(onClick = { vm.choose(opt) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Text(opt, modifier = Modifier.fillMaxWidth())
            }
        }
        when (support) {
            SpeechSupport.READY -> FilledTonalButton(
                onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.listen()
                    else askMic.launch(Manifest.permission.RECORD_AUDIO)
                },
                enabled = !s.speech.listening,
            ) {
                Icon(Icons.Filled.Mic, contentDescription = null)
                Text(if (s.speech.listening) "  Listening…" else "  Or say the right answer")
            }
            SpeechSupport.NEEDS_DOWNLOAD -> TextButton(onClick = { vm.speechInput.downloadGerman() }) { Text("Download German speech recognition (for the mic)") }
            else -> Unit
        }
        s.speech.error?.let { Text(it, color = c.error, style = MaterialTheme.typography.bodySmall) }
        s.speech.match?.let { m ->
            Card(colors = CardDefaults.cardColors(containerColor = c.surfaceVariant)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("I heard: “${s.speech.heard}”", style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        m.words.forEach { w ->
                            Text(
                                w.text,
                                color = when (w.ok) { true -> c.secondary; false -> c.error; null -> c.onSurfaceVariant },
                                fontWeight = if (w.ok == false) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                    Text("Red words were not heard. Try again, tap an answer, or:", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = vm::overrideSpeech) { Text("I said it right") }
                }
            }
        }
    }
}

@Composable
private fun FeedbackPanel(t: Turn, a: Answer?, onNext: () -> Unit) {
    val ok = a?.correct == true
    val c = MaterialTheme.colorScheme
    Card(colors = CardDefaults.cardColors(containerColor = (if (ok) c.secondary else c.tertiary).copy(alpha = 0.18f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (ok) "Richtig!" else "Not quite.", style = MaterialTheme.typography.titleMedium, color = if (ok) c.secondary else c.tertiary)
            if (!ok && a != null) {
                Text(
                    buildAnnotatedString {
                        append("You picked: ")
                        withStyle(SpanStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough)) { append(a.chosen) }
                    },
                    style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                )
            }
            Text(t.correct.orEmpty(), fontWeight = FontWeight.SemiBold)
            Text(t.noteEn.orEmpty(), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onNext, modifier = Modifier.fillMaxWidth()) { Text("Weiter") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DonePanel(s: PlayerUi, onClose: () -> Unit) {
    val r = s.result
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Geschafft!", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            if (r == null) Text("Saving…") else {
                Text("${r.correct} of ${r.total} right the first time.")
                Text("German practice is ticked for today.", color = MaterialTheme.colorScheme.secondary)
                if (r.newWords.isNotEmpty()) {
                    Text("New words in your deck (review tomorrow):", style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { r.newWords.forEach { AssistChip(onClick = {}, label = { Text(it) }) } }
                }
            }
            Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Done") }
        }
    }
}
