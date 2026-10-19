// The camera plus a status line and (debug builds only) a "Simulate scan" button. Used by the alarm page and the mission.
package com.example.levelingup.ui.qr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.levelingup.BuildConfig

@Composable
fun ScanPanel(onDone: () -> Unit, modifier: Modifier = Modifier, vm: ScanViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(s.done) { if (s.done) onDone() }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            QrScanner(onCode = vm::onCode, enabled = !s.done, modifier = Modifier.fillMaxSize())
        }
        Text(
            when {
                s.done -> "Got it. Guten Morgen!"
                s.checking -> "Checking…"
                s.wrongCode -> "That's not your wake-up code. Find the printed one."
                else -> "Point the camera at your printed QR code."
            },
            color = if (s.wrongCode) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        if (BuildConfig.DEBUG) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                OutlinedButton(onClick = vm::simulateScan) { Text("Simulate scan (debug only)") }
            }
        }
    }
}
