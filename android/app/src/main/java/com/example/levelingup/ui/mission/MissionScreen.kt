// The morning mission: progress, the unlock rule, the 5 required tasks, and your own optional tasks.
package com.example.levelingup.ui.mission

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.levelingup.BuildConfig
import com.example.levelingup.data.AppUpdate
import com.example.levelingup.data.db.TaskRow
import com.example.levelingup.domain.XpSummary
import com.example.levelingup.domain.TaskKinds
import com.example.levelingup.ui.permissions.Permissions
import com.example.levelingup.ui.util.OnResume
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MissionScreen(
    onOpenSettings: () -> Unit,
    onOpenPermissions: () -> Unit,
    onScanQr: () -> Unit,
    onPractice: () -> Unit,
    onReview: () -> Unit,
    vm: MissionViewModel = hiltViewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val updates by vm.updates.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var permissionCheck by remember { mutableIntStateOf(0) }
    OnResume {
        vm.onShown()
        permissionCheck++
    }
    val missingPermissions = remember(permissionCheck) { Permissions.missing(context) }
    val m = s.mission

    Scaffold(topBar = {
        TopAppBar(
            title = {
                Column {
                    Text("Morning mission")
                    m?.let { Text(prettyDate(it.date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            },
            actions = { IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, contentDescription = "Settings") } },
        )
    }) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).imePadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            updates.app?.takeIf { updates.showApp }?.let { app ->
                item { AppUpdateBanner(app, onDownload = { openLink(context, app.url) }, onLater = vm::dismissAppUpdate) }
            }
            item { Progress(m?.requiredDone ?: 0, m?.requiredTotal ?: 5, m?.complete == true, s.minUnlockTime) }
            item { LevelCard(s.xp) }
            if (s.lock.locked) {
                item {
                    Text(
                        "🔒 Morning lock is on. WhatsApp, phone, clock and camera still work.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (missingPermissions.isNotEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "The alarm and lock need ${missingPermissions.size} permission(s) to work.",
                                color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onOpenPermissions) { Text("Fix") }
                        }
                    }
                }
            }
            items(m?.tasks.orEmpty(), key = { it.id }) { task ->
                MissionTask(task, s, vm, onScanQr, onPractice, onReview)
            }
            item { AddTaskField(onAdd = vm::add) }
            if (BuildConfig.DEBUG) {
                item {
                    Text(
                        "Debug build: long-press any task to tick or untick it by hand.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

/** Level with its XP bar, today's XP, and the streaks. Counted from the ticked tasks, so the PC shows the same. */
@Composable
private fun LevelCard(xp: XpSummary) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("Level ${xp.level}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text("${xp.into} / ${xp.next} XP", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LinearProgressIndicator(
                progress = { xp.into.toFloat() / xp.next },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.secondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("+${xp.todayXp} XP today", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(if (xp.current == 1) " 1 day" else " ${xp.current} days", style = MaterialTheme.typography.bodyMedium)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(" best ${xp.best}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun Progress(done: Int, total: Int, complete: Boolean, unlock: String) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (complete) "Mission complete. Gut gemacht!" else "$done of $total done",
                style = MaterialTheme.typography.titleLarge,
                color = if (complete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            LinearProgressIndicator(progress = { if (total == 0) 0f else done.toFloat() / total }, modifier = Modifier.fillMaxWidth())
            Text(
                if (complete) "Your phone unlocks at $unlock (or now, if it's later)."
                else "Your phone unlocks after $unlock, once all $total tasks are done.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun MissionTask(task: TaskRow, s: MissionUi, vm: MissionViewModel, onScanQr: () -> Unit, onPractice: () -> Unit, onReview: () -> Unit) {
    val debugPress: (() -> Unit)? = if (BuildConfig.DEBUG) ({ vm.debugToggle(task) }) else null
    val pickedKind = s.mission?.day?.productiveKind
    when (task.kind) {
        TaskKinds.QR -> TaskRow(task, "Ticks when you scan your wake-up QR code", onToggle = {}, onLongPress = debugPress) {
            Button(onClick = onScanQr, modifier = Modifier.padding(top = 8.dp, start = 42.dp)) { Text("Scan now") }
        }
        TaskKinds.GERMAN -> TaskRow(task, "Ticks when you finish one Unterwegs scenario", onToggle = {}, onLongPress = debugPress) {
            Button(onClick = onPractice, modifier = Modifier.padding(top = 8.dp, start = 42.dp)) { Text("Practice now") }
        }
        TaskKinds.VOCAB -> TaskRow(
            task,
            if (s.dueWords > 0) "Ticks when you finish one word review (${s.dueWords} words due)" else "No words due today, so it ticks by itself",
            onToggle = {},
            onLongPress = debugPress,
        ) {
            if (s.dueWords > 0) Button(onClick = onReview, modifier = Modifier.padding(top = 8.dp, start = 42.dp)) { Text("Review now") }
        }
        TaskKinds.PRODUCTIVE -> TaskRow(
            task,
            if (pickedKind == null) "Pick one first:" else "Tap when it's done",
            onToggle = { vm.toggle(task) },
            onLongPress = debugPress,
        ) {
            FlowRow(Modifier.padding(top = 8.dp, start = 42.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                s.productiveKinds.forEach { k ->
                    FilterChip(selected = pickedKind == k.kind, onClick = { vm.chooseProductive(k.kind) }, label = { Text(k.title) })
                }
            }
        }
        TaskKinds.CUSTOM -> TaskRow(task, "Optional: doesn't block the unlock", onToggle = { vm.toggle(task) }, onDelete = { vm.delete(task) })
        else -> TaskRow(task, null, onToggle = { vm.toggle(task) }, onLongPress = debugPress)
    }
}

@Composable
private fun AddTaskField(onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val submit = {
        if (text.isNotBlank()) onAdd(text)
        text = ""
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text, onValueChange = { text = it }, placeholder = { Text("Add your own task (optional)") }, singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        FilledIconButton(onClick = submit, enabled = text.isNotBlank()) { Icon(Icons.Filled.Add, contentDescription = "Add task") }
    }
}

private fun prettyDate(iso: String): String =
    LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH))

/** "Leveling Up 0.2.0 is ready": Download opens the link in the browser. Nothing installs by itself. */
@Composable
private fun AppUpdateBanner(app: AppUpdate, onDownload: () -> Unit, onLater: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = (if (app.required) colors.error else colors.secondary).copy(alpha = 0.15f)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                if (app.required) "Please update: this version is too old. Leveling Up ${app.version} is ready."
                else "Leveling Up ${app.version} is ready.",
                style = MaterialTheme.typography.titleMedium,
            )
            if (app.changelog.isNotBlank()) Text(app.changelog, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Text(
                "Download opens your browser. Then open the file to install it. Your data stays.",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onDownload) { Text("Download") }
                if (!app.required) TextButton(onClick = onLater) { Text("Later") }
            }
        }
    }
}

/** Opens an https link in the browser. */
private fun openLink(context: android.content.Context, url: String) {
    if (!url.startsWith("https://")) return
    runCatching {
        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
