// The emergency exit: type today's German sentence by hand (no pasting) to end the lock for the rest of the day.
package com.example.levelingup.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.levelingup.domain.EmergencyExit

/** A text toolbar that never shows: no Paste (or Copy) menu on the sentence field. */
private object NoPasteToolbar : TextToolbar {
    override val status: TextToolbarStatus = TextToolbarStatus.Hidden
    override fun hide() = Unit
    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
    ) = Unit
}

@Composable
fun EmergencyExitDialog(sentence: String, exitsLeft: Int, onExit: (String) -> Unit, onDismiss: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    var pasteWarning by remember { mutableStateOf(false) }
    val ok = EmergencyExit.matches(typed, sentence)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Emergency exit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (exitsLeft > 0) "This ends the lock for the rest of today. You have $exitsLeft left today. It is logged and shows on your PC."
                    else "You already used today's emergency exit.",
                )
                if (exitsLeft > 0) {
                    Text("Type this sentence exactly (capital letters and punctuation count):")
                    Text(sentence, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    CompositionLocalProvider(LocalTextToolbar provides NoPasteToolbar) {
                        OutlinedTextField(
                            value = typed,
                            onValueChange = { new ->
                                if (EmergencyExit.looksPasted(typed, new)) pasteWarning = true else { typed = new; pasteWarning = false }
                            },
                            label = { Text("Type it here") },
                            isError = pasteWarning,
                            supportingText = { if (pasteWarning) Text("Pasting is turned off. Please type it.") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (exitsLeft > 0) TextButton(onClick = { onExit(typed) }, enabled = ok) { Text("End the lock") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
