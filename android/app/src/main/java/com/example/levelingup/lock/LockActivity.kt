// The full-screen lock page shown over blocked apps: unlock rule, today's mission, emergency call and emergency exit.
// Back does nothing; Home shows this page again. It closes by itself when the lock ends.
package com.example.levelingup.lock

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.levelingup.MainActivity
import com.example.levelingup.ui.theme.AppTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@AndroidEntryPoint
class LockActivity : ComponentActivity() {
    @Inject lateinit var controller: LockController
    @Inject lateinit var sentences: EmergencySentences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })
        setContent {
            AppTheme(dark = true) {
                val st by controller.status.collectAsStateWithLifecycle()
                LaunchedEffect(st.locked, st.date) { if (st.date.isNotEmpty() && !st.locked) finish() }
                LockScreen(
                    st = st,
                    sentence = sentences.forDate(LocalDate.now()),
                    onOpenMission = {
                        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    },
                    onEmergencyCall = {
                        startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    },
                    onEmergencyExit = { controller.useEmergencyExit(it) },
                )
            }
        }
    }

    companion object {
        fun show(context: Context) {
            context.startActivity(
                Intent(context, LockActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
            )
        }
    }
}

@Composable
private fun LockScreen(
    st: LockStatus,
    sentence: String,
    onOpenMission: () -> Unit,
    onEmergencyCall: () -> Unit,
    onEmergencyExit: suspend (String) -> Boolean,
) {
    var exitOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val m = st.mission
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(20.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp).padding(top = 8.dp))
        Text("Morning lock", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Text(
            "Your phone unlocks after ${st.minUnlock}, once all 5 mission tasks are done.",
            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${m?.requiredDone ?: 0} of ${m?.requiredTotal ?: 5} done", style = MaterialTheme.typography.titleMedium)
                m?.tasks?.filter { it.required }?.forEach { t ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (t.done) Icons.Filled.CheckCircle else Icons.Outlined.Circle, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(t.title, color = if (t.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        Button(onClick = onOpenMission, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Open my mission") }
        OutlinedButton(onClick = onEmergencyCall, modifier = Modifier.fillMaxWidth()) { Text("Emergency call") }
        Text("WhatsApp, phone, clock and camera still work.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = { exitOpen = true }) {
            Text(if (st.exitsLeft > 0) "Emergency exit (${st.exitsLeft} left today)" else "Emergency exit (used today)")
        }
    }
    if (exitOpen) {
        EmergencyExitDialog(
            sentence = sentence,
            exitsLeft = st.exitsLeft,
            onExit = { typed -> scope.launch { if (onEmergencyExit(typed)) exitOpen = false } },
            onDismiss = { exitOpen = false },
        )
    }
}
