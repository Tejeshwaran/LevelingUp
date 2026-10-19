// Listens to one German sentence with the phone's ON-DEVICE speech recogniser (no audio leaves the phone).
// If on-device German recognition isn't available, the mic button is hidden and you tap an option instead.
package com.example.levelingup.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton

enum class SpeechSupport { CHECKING, READY, NEEDS_DOWNLOAD, UNAVAILABLE }

@Singleton
class SpeechInput @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val _support = MutableStateFlow(SpeechSupport.CHECKING)
    val support: StateFlow<SpeechSupport> = _support
    private var recognizer: SpeechRecognizer? = null

    private fun intent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, LANG)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
    }

    /** Finds out whether German on-device recognition is ready, can be downloaded, or isn't possible. Main thread. */
    fun check() {
        if (Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            _support.value = SpeechSupport.UNAVAILABLE
            return
        }
        if (Build.VERSION.SDK_INT < 33) {
            _support.value = SpeechSupport.READY // can't ask about languages before Android 13: just try
            return
        }
        checkLanguages()
    }

    @RequiresApi(33)
    private fun checkLanguages() {
        val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        r.checkRecognitionSupport(intent(), Executors.newSingleThreadExecutor(), object : android.speech.RecognitionSupportCallback {
            override fun onSupportResult(s: android.speech.RecognitionSupport) {
                _support.value = when {
                    s.installedOnDeviceLanguages.any { it.startsWith("de") } -> SpeechSupport.READY
                    s.supportedOnDeviceLanguages.any { it.startsWith("de") } || s.pendingOnDeviceLanguages.any { it.startsWith("de") } -> SpeechSupport.NEEDS_DOWNLOAD
                    else -> SpeechSupport.UNAVAILABLE
                }
                r.destroy()
            }

            override fun onError(error: Int) {
                _support.value = SpeechSupport.UNAVAILABLE
                r.destroy()
            }
        })
    }

    /** Asks the phone to download the German on-device speech model (Android 13+). */
    fun downloadGerman() {
        if (Build.VERSION.SDK_INT < 33) return
        val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        r.triggerModelDownload(intent())
        r.destroy()
    }

    /** Listens once. Calls [onResult] with what was heard (best guesses first), or [onError] with a plain message. Main thread. */
    fun listen(onListening: () -> Unit, onResult: (List<String>) -> Unit, onError: (String) -> Unit) {
        if (Build.VERSION.SDK_INT < 31) return onError("Speech input needs Android 12 or newer.")
        cancel()
        val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = onListening()
            override fun onResults(results: Bundle?) {
                val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                if (heard.isEmpty()) onError("I didn't catch that. Try again or tap an answer.") else onResult(heard)
                cancel()
            }
            override fun onError(error: Int) {
                onError(
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I didn't catch that. Try again or tap an answer."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "The microphone permission is needed."
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                            "German speech recognition isn't installed on this phone."
                        else -> "Speech recognition didn't work. Tap an answer instead."
                    },
                )
                cancel()
            }
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        r.startListening(intent())
    }

    fun cancel() {
        recognizer?.run { cancel(); destroy() }
        recognizer = null
    }

    private companion object {
        const val LANG = "de-DE"
    }
}
