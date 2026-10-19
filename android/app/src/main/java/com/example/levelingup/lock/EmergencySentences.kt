// Loads the emergency-exit sentences from shared/content/emergency-sentences.json (packed into the app).
package com.example.levelingup.lock

import android.content.Context
import com.example.levelingup.domain.EmergencyExit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class SentencesFile(val sentences: List<String>)

@Singleton
class EmergencySentences @Inject constructor(@ApplicationContext context: Context) {
    val all: List<String> = Json { ignoreUnknownKeys = true }.decodeFromString<SentencesFile>(
        context.assets.open("content/emergency-sentences.json").bufferedReader().use { it.readText() },
    ).sentences

    fun forDate(date: LocalDate): String = EmergencyExit.sentenceFor(date, all)
}
