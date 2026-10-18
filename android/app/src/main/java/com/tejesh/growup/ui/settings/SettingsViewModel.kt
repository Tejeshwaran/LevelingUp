// Settings state: who is logged in, sync status, "sync now" and "log out".
package com.tejesh.growup.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tejesh.growup.BuildConfig
import com.tejesh.growup.data.auth.AuthRepository
import com.tejesh.growup.data.auth.SessionStore
import com.tejesh.growup.data.local.GrowUpDatabase
import com.tejesh.growup.sync.SyncEngine
import com.tejesh.growup.sync.SyncResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsState(
    val email: String = "",
    val server: String = BuildConfig.SERVER_URL,
    val version: String = BuildConfig.VERSION_NAME,
    val lastSyncAt: Long? = null,
    val unsynced: Int = 0,
    val message: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    store: SessionStore,
    db: GrowUpDatabase,
    private val engine: SyncEngine,
    private val auth: AuthRepository,
) : ViewModel() {
    private val message = MutableStateFlow<String?>(null)

    val state: StateFlow<SettingsState> =
        combine(store.session, store.lastSyncAt, db.todos().observeDirtyCount(), message) { s, last, dirty, msg ->
            SettingsState(email = s?.email ?: "", lastSyncAt = last, unsynced = dirty, message = msg)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsState())

    fun syncNow() = viewModelScope.launch {
        message.value = "Syncing…"
        message.value = when (val r = engine.run()) {
            SyncResult.Ok -> "Synced."
            SyncResult.Offline -> "No connection to the server. Your changes are saved on the phone."
            SyncResult.NotLoggedIn -> "Please log in again."
            is SyncResult.Failed -> r.message
        }
    }

    fun logout() = viewModelScope.launch { auth.logout() }
}
