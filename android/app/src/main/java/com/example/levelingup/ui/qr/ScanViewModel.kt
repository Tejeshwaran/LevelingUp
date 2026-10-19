// State for any screen that scans the wake-up QR code: checking, wrong code, done.
package com.example.levelingup.ui.qr

import android.util.Log
import androidx.lifecycle.ViewModel
import com.example.levelingup.BuildConfig
import androidx.lifecycle.viewModelScope
import com.example.levelingup.alarm.QrCheck
import com.example.levelingup.data.settings.SettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ScanState(val checking: Boolean = false, val wrongCode: Boolean = false, val done: Boolean = false)

@HiltViewModel
class ScanViewModel @Inject constructor(
    private val check: QrCheck,
    private val settings: SettingsStore,
) : ViewModel() {
    private val _state = MutableStateFlow(ScanState())
    val state: StateFlow<ScanState> = _state
    private var lastWrong: String? = null

    fun onCode(code: String) {
        if (BuildConfig.DEBUG) Log.d("ScanViewModel", "code seen: ${code.take(40)}")
        val s = _state.value
        if (s.checking || s.done) return
        if (code == lastWrong) return // the camera sees the same wrong code many times a second
        _state.value = s.copy(checking = true)
        viewModelScope.launch {
            val ok = check.onScanned(code)
            if (!ok) lastWrong = code
            _state.value = ScanState(checking = false, wrongCode = !ok, done = ok)
        }
    }

    /** Debug builds only: acts as if the right code was scanned (the emulator has no real camera). */
    fun simulateScan() {
        if (BuildConfig.DEBUG) Log.d("ScanViewModel", "simulate scan pressed")
        viewModelScope.launch { onCode(settings.ensureQrValue()) }
    }

    fun dismissWrong() = _state.update { it.copy(wrongCode = false) }
}
