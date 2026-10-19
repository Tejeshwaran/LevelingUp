// Settings screen: alarm (time, days, test), unlock time, your QR code, permissions, sync, account.
package com.example.levelingup.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.levelingup.ui.qr.QrImage
import java.text.DateFormat
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenPermissions: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var picking by remember { mutableStateOf<String?>(null) } // "wake" or "unlock"
    var confirmLogout by remember { mutableStateOf(false) }
    var confirmNewQr by remember { mutableStateOf(false) }
    val set = s.settings

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Settings") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
        )
    }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            s.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            if (s.locked) {
                Text(
                    "The morning lock is on. Alarm, unlock and QR settings are frozen until it ends.",
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Section("Wake-up alarm") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Alarm on", modifier = Modifier.weight(1f))
                    Switch(checked = set?.alarmEnabled == true, onCheckedChange = vm::setAlarmEnabled)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Wake time: ${set?.wakeTime ?: "–"}", modifier = Modifier.weight(1f))
                    TextButton(onClick = { picking = "wake" }) { Text("Change") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.entries.forEach { d ->
                        FilterChip(
                            selected = set?.alarmDays?.contains(d) == true,
                            onClick = { vm.toggleDay(d) },
                            label = { Text(d.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)) },
                        )
                    }
                }
                Text(
                    s.nextAlarm?.let { "Next alarm: " + it.format(DateTimeFormatter.ofPattern("EEEE, HH:mm", Locale.ENGLISH)) } ?: "No alarm booked.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = vm::testAlarm, enabled = !s.ringing) { Text("Test the alarm now") }
                if (com.example.levelingup.BuildConfig.DEBUG) {
                    OutlinedButton(onClick = vm::debugRingInOneMinute, enabled = !s.ringing) { Text("Ring in 1 minute (debug only)") }
                }
                Text("It rings like the real one. Scan your QR code to stop it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (com.example.levelingup.BuildConfig.DEBUG) {
                Section("Lock test (debug only)") {
                    Text("Starts today's lock now, whatever the time. It ends when the mission is done (after the unlock time) or with the emergency exit.")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = vm::debugStartLock, enabled = !s.debugLockOn) { Text("Start the lock now") }
                        OutlinedButton(onClick = vm::debugStopLock, enabled = s.debugLockOn) { Text("Stop test lock") }
                    }
                }
                Section("Word review test (debug only)") {
                    Text("Makes every word due today and unticks the word review, so you can try a review now.")
                    OutlinedButton(onClick = vm::debugWordsDueNow) { Text("Make all words due now") }
                }
            }

            Section("Unlock") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Earliest unlock: ${set?.minUnlockTime ?: "–"}", modifier = Modifier.weight(1f))
                    TextButton(onClick = { picking = "unlock" }) { Text("Change") }
                }
                Text(
                    "The phone unlocks when this time has passed AND the mission is done. (The lock itself comes in the next update.)",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Section("Your QR code") {
                val value = set?.qrValue.orEmpty()
                val bmp = remember(value) { if (value.isEmpty()) null else QrImage.bitmap(value, 480) }
                Text("Print this and stick it away from your bed, for example in the kitchen.")
                bmp?.let {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Image(it.asImageBitmap(), contentDescription = "Your wake-up QR code", modifier = Modifier.size(200.dp).background(Color.White))
                    }
                }
                Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { QrImage.share(context, value) }, enabled = value.isNotEmpty()) { Text("Share to print") }
                    OutlinedButton(onClick = { confirmNewQr = true }, enabled = !s.ringing) { Text("New code") }
                }
            }

            Section("Permissions") {
                Text("See what the alarm needs and why.")
                OutlinedButton(onClick = onOpenPermissions) { Text("Open permissions") }
            }

            Section("Sync") {
                Text("Last sync: " + (s.lastSyncAt?.let { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it)) } ?: "never"))
                Text(if (s.unsynced == 0) "Everything is on the server." else "${s.unsynced} change(s) waiting to sync.")
                Text("Server: ${s.server}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = vm::syncNow) { Text("Sync now") }
            }

            Section("Account") {
                Text(s.email)
                OutlinedButton(onClick = { confirmLogout = true }) { Text("Log out") }
            }
            Text("Leveling Up ${s.version}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    when (picking) {
        "wake" -> TimePickerDialog("Wake time", set?.wakeTime ?: "06:00", onConfirm = { vm.setWakeTime(it); picking = null }, onDismiss = { picking = null })
        "unlock" -> TimePickerDialog("Earliest unlock", set?.minUnlockTime ?: "07:00", onConfirm = { vm.setMinUnlockTime(it); picking = null }, onDismiss = { picking = null })
    }
    if (confirmNewQr) {
        AlertDialog(
            onDismissRequest = { confirmNewQr = false },
            title = { Text("Make a new QR code?") },
            text = { Text("Your printed code stops working. You need to print the new one.") },
            confirmButton = { TextButton(onClick = { confirmNewQr = false; vm.newQrCode() }) { Text("Make new code") } },
            dismissButton = { TextButton(onClick = { confirmNewQr = false }) { Text("Cancel") } },
        )
    }
    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Log out?") },
            text = { Text(if (s.unsynced > 0) "${s.unsynced} change(s) are not on the server yet. They will be lost." else "Your data stays on the server.") },
            confirmButton = { TextButton(onClick = { confirmLogout = false; vm.logout() }) { Text("Log out") } },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
