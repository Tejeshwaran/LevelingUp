// Login screen state: email, password, log in or create account, error text.
package com.example.levelingup.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.levelingup.data.auth.AuthRepository
import com.example.levelingup.sync.SyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginState(
    val email: String = "",
    val password: String = "",
    val creating: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val sync: SyncScheduler,
) : ViewModel() {
    private val _state = MutableStateFlow(LoginState())
    val state: StateFlow<LoginState> = _state

    fun setEmail(v: String) = _state.update { it.copy(email = v, error = null) }
    fun setPassword(v: String) = _state.update { it.copy(password = v, error = null) }
    fun toggleMode() = _state.update { it.copy(creating = !it.creating, error = null) }

    fun submit() {
        val s = _state.value
        if (s.busy) return
        if (s.email.isBlank() || s.password.isBlank()) {
            _state.update { it.copy(error = "Enter your email and password.") }
            return
        }
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val result = if (s.creating) auth.register(s.email, s.password) else auth.login(s.email, s.password)
            result.onSuccess { sync.syncSoon() }
            // On success the session flow changes and the app moves to Home by itself.
            _state.update { it.copy(busy = false, error = result.exceptionOrNull()?.message, password = if (result.isSuccess) "" else it.password) }
        }
    }
}
