// The full-screen alarm page. Shows over the lock screen, turns the screen on, ignores Back.
// Only a matching QR scan closes it (and stops the sound).
package com.example.levelingup.alarm

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.levelingup.MainActivity
import com.example.levelingup.lock.EmergencyExitDialog
import com.example.levelingup.lock.EmergencySentences
import com.example.levelingup.lock.LockController
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject
import com.example.levelingup.ui.qr.ScanPanel
import com.example.levelingup.ui.theme.AppTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@AndroidEntryPoint
class AlarmActivity : ComponentActivity() {
    @Inject lateinit var lock: LockController
    @Inject lateinit var sentences: EmergencySentences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!AlarmState.wasRinging(this)) {
            finish() // opened from an old notification: nothing to do
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // No way out with Back. The alarm stops only with the QR code.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })
        setContent {
            AppTheme(dark = true) {
                val goToMission = {
                    startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                    finish()
                }
                val st by lock.status.collectAsStateWithLifecycle()
                val ringing by AlarmState.ringing.collectAsStateWithLifecycle()
                // The emergency exit stops the alarm from outside this page: close when it stopped.
                LaunchedEffect(ringing) { if (!ringing && !AlarmState.wasRinging(this@AlarmActivity)) goToMission() }
                AlarmScreen(
                    onStopped = goToMission,
                    exitsLeft = st.exitsLeft,
                    sentence = sentences.forDate(LocalDate.now()),
                    onEmergencyExit = { lock.useEmergencyExit(it) },
                )
            }
        }
    }
}

@Composable
private fun AlarmScreen(onStopped: () -> Unit, exitsLeft: Int, sentence: String, onEmergencyExit: suspend (String) -> Boolean) {
    var exitOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val now = remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now.value = LocalTime.now()
            delay(1_000)
        }
    }
    val time by now
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(time.format(DateTimeFormatter.ofPattern("HH:mm")), fontSize = 72.sp, fontWeight = FontWeight.Light, color = MaterialTheme.colorScheme.primary)
        Text("Guten Morgen!", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
        Text(
            "Get up and scan your QR code to stop the alarm.",
            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp),
        )
        ScanPanel(onDone = onStopped, modifier = Modifier.fillMaxWidth().weight(1f))
        if (exitsLeft > 0) TextButton(onClick = { exitOpen = true }) { Text("Emergency exit ($exitsLeft left today)") }
    }
    if (exitOpen) {
        EmergencyExitDialog(
            sentence = sentence, exitsLeft = exitsLeft,
            onExit = { typed -> scope.launch { if (onEmergencyExit(typed)) exitOpen = false } },
            onDismiss = { exitOpen = false },
        )
    }
}
