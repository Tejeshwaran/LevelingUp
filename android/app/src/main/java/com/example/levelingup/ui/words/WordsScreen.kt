// Words tab: today's due words with a "Start review" button, how many words sit at each step, and the whole deck.
package com.example.levelingup.ui.words

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.levelingup.data.db.VocabRow
import com.example.levelingup.ui.util.OnResume
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordsScreen(onReview: () -> Unit, vm: WordsViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    OnResume { vm.onShown() }
    Scaffold(topBar = {
        TopAppBar(title = {
            Column {
                Text("Words")
                Text(
                    "${s.words.size} words in your deck",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        })
    }) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { DueCard(s, onReview) }
            if (s.words.isNotEmpty()) {
                item { Steps(s) }
                item { Text("All words", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp)) }
                items(s.words, key = { it.id }) { WordRow(it, s.today) }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun DueCard(s: WordsUi, onReview: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            when {
                s.due > 0 -> {
                    Text("${s.due} words due today", style = MaterialTheme.typography.titleLarge)
                    if (s.due > s.sessionMax) {
                        Text("One review has up to ${s.sessionMax} words. One review is enough for the mission.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(onClick = onReview) { Text("Start review") }
                }
                s.words.isEmpty() -> {
                    Text("Your deck is empty", style = MaterialTheme.typography.titleLarge)
                    Text("Finish an Unterwegs scenario. Its words come here, and you review them the next day.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> {
                    Text("Nothing due today", style = MaterialTheme.typography.titleLarge)
                    s.nextDue?.let { Text("Next review: ${dueLabel(it, s.today)}", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

@Composable
private fun Steps(s: WordsUi) {
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("How well you know them", style = MaterialTheme.typography.titleMedium)
        Text(
            "Knew it: the word moves one step right. Missed it: back to the start.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            s.steps.forEach { step ->
                OutlinedCard(Modifier.weight(1f)) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${step.words}", style = MaterialTheme.typography.titleLarge)
                        Text(
                            if (step.days == 1) "1 day" else "${step.days} days",
                            style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WordRow(w: VocabRow, today: LocalDate) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(w.german, style = MaterialTheme.typography.bodyLarge)
                Text(w.english, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val due = LocalDate.parse(w.dueDate)
            Text(
                dueLabel(due, today), style = MaterialTheme.typography.labelMedium,
                color = if (!due.isAfter(today)) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

private fun dueLabel(due: LocalDate, today: LocalDate): String = when (val days = ChronoUnit.DAYS.between(today, due)) {
    in Long.MIN_VALUE..0L -> "due today"
    1L -> "tomorrow"
    in 2L..6L -> "in $days days"
    else -> due.format(dayFormat)
}
