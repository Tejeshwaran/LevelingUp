// Word review: a flashcard (German → tap → English and example), then "Missed it" or "Knew it". At the end, the result.
package com.example.levelingup.ui.review

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.levelingup.data.db.VocabRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(onClose: () -> Unit, vm: ReviewViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    Scaffold(topBar = {
        TopAppBar(
            title = {
                Column {
                    Text("Word review")
                    if (s.words.isNotEmpty() && !s.done) {
                        Text(
                            "${minOf(s.index + 1, s.words.size)} of ${s.words.size}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            // Each answer is already saved, so closing early loses nothing. Task 4 ticks only after the last card.
            navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close") } },
        )
    }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            if (s.words.isNotEmpty()) LinearProgressIndicator(progress = { s.index.toFloat() / s.words.size }, modifier = Modifier.fillMaxWidth())
            Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                val word = s.current
                when {
                    s.loading -> CircularProgressIndicator()
                    s.empty -> Empty(onClose)
                    s.done -> Result(s, onMore = vm::reviewMore, onClose = onClose)
                    word != null -> Flashcard(word, s.flipped, vm)
                    else -> CircularProgressIndicator() // last answer is being saved
                }
            }
        }
    }
}

@Composable
private fun Flashcard(w: VocabRow, flipped: Boolean, vm: ReviewViewModel) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Card(Modifier.fillMaxWidth().weight(1f).clickable(enabled = !flipped, onClick = vm::flip)) {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(w.german, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                    IconButton(onClick = { vm.say(w.german) }) { Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = "Say it") }
                }
                if (!flipped) {
                    Text("Do you know what it means?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    HorizontalDivider()
                    Text(w.english, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                    if (w.example.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(w.example, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
                            IconButton(onClick = { vm.say(w.example) }) { Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = "Say the example") }
                        }
                    }
                }
            }
        }
        if (!flipped) {
            Button(onClick = vm::flip, modifier = Modifier.fillMaxWidth()) { Text("Show the meaning") }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { vm.answer(knew = false) }, modifier = Modifier.weight(1f)) { Text("Missed it") }
                Button(onClick = { vm.answer(knew = true) }, modifier = Modifier.weight(1f)) { Text("Knew it") }
            }
        }
    }
}

@Composable
private fun Result(s: ReviewUi, onMore: () -> Unit, onClose: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Fertig!", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Text("You knew ${s.known} of ${s.words.size} words.")
            Text("Word review is ticked for today.", color = MaterialTheme.colorScheme.secondary)
            Text(
                "Words you knew come back later. Words you missed come back tomorrow.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (s.moreDue > 0) {
                Text("${s.moreDue} more words are due. You can do them now or later.")
                OutlinedButton(onClick = onMore, modifier = Modifier.fillMaxWidth()) { Text("Review more") }
            }
            Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Done") }
        }
    }
}

@Composable
private fun Empty(onClose: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Nothing to review right now.", style = MaterialTheme.typography.titleMedium)
        Text(
            "New words come from finished Unterwegs scenarios. Each word comes back after 1, 3, 7 and then every 14 days.",
            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onClose) { Text("Back") }
    }
}
