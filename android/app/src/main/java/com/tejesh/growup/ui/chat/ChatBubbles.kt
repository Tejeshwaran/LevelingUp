// Chat bubbles: Funke's German reply (bold new words, speaker button), English feedback, saved words, and the learner's own bubble.
package com.tejesh.growup.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.tejesh.growup.data.local.MessageEntity
import com.tejesh.growup.data.remote.CorrectionDto
import com.tejesh.growup.data.remote.corrections
import com.tejesh.growup.data.remote.newWords

/** Turns **bold** markers into bold text, in the accent colour. */
@Composable
fun boldMarkdown(text: String): AnnotatedString {
    val accent = MaterialTheme.colorScheme.primary
    return buildAnnotatedString {
        text.split("**").forEachIndexed { i, part ->
            if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = accent)) { append(part) } else append(part)
        }
    }
}

@Composable
fun AssistantBubble(m: MessageEntity, onSpeak: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
        Row(
            Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)).background(c.surface).padding(start = 14.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(boldMarkdown(m.text), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false).padding(vertical = 8.dp))
            IconButton(onClick = { onSpeak(m.text) }) {
                Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = "Read aloud", tint = c.onSurfaceVariant)
            }
        }
        val corrections = m.corrections()
        if (corrections.isNotEmpty()) Feedback(corrections)
        val words = m.newWords()
        if (words.isNotEmpty()) {
            FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                words.forEach { AssistChip(onClick = {}, label = { Text("+ $it") }) }
            }
        }
    }
}

@Composable
private fun Feedback(items: List<CorrectionDto>) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.padding(top = 6.dp).widthIn(max = 320.dp).clip(RoundedCornerShape(12.dp)).background(c.surfaceVariant.copy(alpha = 0.5f)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Feedback", style = MaterialTheme.typography.labelMedium, color = c.secondary)
        items.forEach { f ->
            if (f.wrong.isBlank()) {
                Text(f.why, style = MaterialTheme.typography.bodyMedium, color = c.secondary)
            } else {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = c.onSurfaceVariant)) { append(f.wrong) }
                        append("  →  ")
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = c.secondary)) { append(f.right) }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (f.why.isNotBlank()) Text(f.why, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun UserBubble(text: String, faded: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Text(
            text,
            color = c.onPrimary.copy(alpha = if (faded) 0.7f else 1f),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp))
                .background(c.primary.copy(alpha = if (faded) 0.6f else 1f)).padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@Composable
fun Thinking() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        Text("  Funke is thinking…", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}
