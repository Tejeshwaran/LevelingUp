// Reads German lines aloud with the phone's text-to-speech engine (de-DE). Works offline with the phone's German voice.
package com.example.levelingup.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class VoiceStatus { LOADING, READY, MISSING }

@Singleton
class GermanVoice @Inject constructor(@param:ApplicationContext private val context: Context) {
    private var tts: TextToSpeech? = null
    private val waiting = mutableListOf<String>()
    private val _status = MutableStateFlow(VoiceStatus.LOADING)

    /** MISSING = the phone has no German voice (install one in the phone's text-to-speech settings). */
    val status: StateFlow<VoiceStatus> = _status

    private fun ensure() {
        if (tts != null) return
        tts = TextToSpeech(context) { code ->
            val t = tts ?: return@TextToSpeech
            val result = if (code == TextToSpeech.SUCCESS) t.setLanguage(Locale.GERMANY) else TextToSpeech.LANG_NOT_SUPPORTED
            val ok = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
            _status.value = if (ok) VoiceStatus.READY else VoiceStatus.MISSING
            if (ok) {
                t.setSpeechRate(0.95f)
                waiting.forEach { speakNow(it, TextToSpeech.QUEUE_ADD) }
            }
            waiting.clear()
        }
    }

    /** Starts the engine early, so the first line isn't delayed. */
    fun warmUp() = ensure()

    /** Says [text]. queue = true waits for the line before it; false interrupts. */
    fun say(text: String, queue: Boolean = false) {
        ensure()
        if (_status.value != VoiceStatus.READY) {
            if (!queue) waiting.clear()
            waiting += text
            return
        }
        speakNow(text, if (queue) TextToSpeech.QUEUE_ADD else TextToSpeech.QUEUE_FLUSH)
    }

    private fun speakNow(text: String, mode: Int) {
        tts?.speak(text, mode, null, "lu-${text.hashCode()}")
    }

    fun stop() {
        waiting.clear()
        tts?.stop()
    }
}
