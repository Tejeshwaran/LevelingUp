// Practice tab: "Suggested for you", a B2/C1 filter, and every Unterwegs scenario grouped by topic.
package com.example.levelingup.ui.practice

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.levelingup.content.Scenario

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeScreen(onOpen: (String) -> Unit, vm: PracticeViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val download by vm.download.collectAsStateWithLifecycle()
    Scaffold(topBar = {
        TopAppBar(title = {
            Column {
                Text("Unterwegs")
                Text(
                    "${s.doneInPack} of ${s.total} scenarios done" + if (s.packVersion > 0) " · pack v${s.packVersion}" else "",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        })
    }) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            download.message?.let { msg ->
                item {
                    Text(msg, color = if (download.ok) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error)
                }
            }
            s.contentUpdate?.let { c ->
                if (download.message == null) item { ContentUpdateBanner(c.version, c.count, download.busy, vm::downloadContent) }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(null to "All", "B2" to "B2", "C1" to "C1").forEach { (lvl, label) ->
                        FilterChip(selected = s.level == lvl, onClick = { vm.setLevel(lvl) }, label = { Text(label) })
                    }
                }
            }
            s.suggestion?.let { sug ->
                item {
                    Card(
                        Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Suggested for you", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(sug.title, style = MaterialTheme.typography.titleLarge)
                            Text(sug.goalEn, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(onClick = { onOpen(sug.id) }) { Text("Start (${sug.level})") }
                        }
                    }
                }
            }
            s.groups.forEach { g ->
                item {
                    Column(Modifier.padding(top = 12.dp)) {
                        Text(g.topic.de, style = MaterialTheme.typography.titleMedium)
                        Text(g.topic.en, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(g.scenarios, key = { it.id }) { sc -> ScenarioRow(sc, done = sc.id in s.finished, onClick = { onOpen(sc.id) }) }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ScenarioRow(s: Scenario, done: Boolean, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    "${s.level} · ${s.partner.role}" + if (s.status == "draft") " · draft" else "",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (done) Icon(Icons.Filled.CheckCircle, contentDescription = "Done", tint = MaterialTheme.colorScheme.secondary)
        }
    }
}

/** "New scenarios available": tapping Download gets the pack and uses it right away. Your progress stays. */
@Composable
private fun ContentUpdateBanner(version: Int, count: Int, busy: Boolean, onDownload: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("New scenarios available", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Pack v$version with $count scenarios. Your progress stays.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(onClick = onDownload, enabled = !busy) { Text(if (busy) "Downloading…" else "Download") }
        }
    }
}
