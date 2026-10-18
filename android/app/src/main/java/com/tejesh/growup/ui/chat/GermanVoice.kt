// Reads German text aloud with the phone's text-to-speech engine (de-DE).
package com.tejesh.growup.ui.chat

import android.content.Context
import android.speech.tts.TextToSpeech
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GermanVoice @Inject constructor(@param:ApplicationContext private val context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: String? = null

    /** False when the phone has no German voice installed. */
    var available = true
        private set

    private fun ensure() {
        if (tts != null) return
        tts = TextToSpeech(context) { status ->
            val t = tts ?: return@TextToSpeech
            val result = if (status == TextToSpeech.SUCCESS) t.setLanguage(Locale.GERMANY) else TextToSpeech.LANG_NOT_SUPPORTED
            available = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
            ready = available
            if (ready) pending?.let { say(it) }
            pending = null
        }
    }

    fun say(text: String) {
        ensure()
        val clean = text.replace("**", "")
        if (!ready) {
            pending = clean
            return
        }
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "growup-${clean.hashCode()}")
    }

    fun stop() {
        tts?.stop()
    }
}
