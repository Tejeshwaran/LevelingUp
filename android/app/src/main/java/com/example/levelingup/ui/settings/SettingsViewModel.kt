// Settings state and actions: alarm, unlock time, QR code, sync status, log out.
package com.example.levelingup.ui.settings

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.levelingup.BuildConfig
import com.example.levelingup.alarm.AlarmActivity
import com.example.levelingup.alarm.AlarmScheduler
import com.example.levelingup.alarm.AlarmService
import com.example.levelingup.alarm.AlarmState
import com.example.levelingup.data.ReviewRepository
import com.example.levelingup.data.auth.AuthRepository
import com.example.levelingup.data.auth.SessionStore
import com.example.levelingup.data.db.AppDatabase
import com.example.levelingup.data.settings.AppSettings
import com.example.levelingup.data.settings.SettingsStore
import com.example.levelingup.lock.LockController
import com.example.levelingup.sync.SyncEngine
import com.example.levelingup.sync.SyncResult
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.ZonedDateTime
import javax.inject.Inject

data class SettingsUi(
    val email: String = "",
    val settings: AppSettings? = null,
    val nextAlarm: ZonedDateTime? = null,
    val ringing: Boolean = false,
    /** While the morning lock is on, alarm, unlock and QR settings and log out are frozen. */
    val locked: Boolean = false,
    val debugLockOn: Boolean = false,
    val lastSyncAt: Long? = null,
    val unsynced: Int = 0,
    val message: String? = null,
    val server: String = BuildConfig.SERVER_URL,
    val version: String = BuildConfig.VERSION_NAME,
)

private data class Sync(val last: Long?, val dirty: Int)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val store: SettingsStore,
    session: SessionStore,
    db: AppDatabase,
    private val scheduler: AlarmScheduler,
    private val engine: SyncEngine,
    private val auth: AuthRepository,
    private val lock: LockController,
    private val reviews: ReviewRepository,
) : ViewModel() {
    private val message = MutableStateFlow<String?>(null)
    private val nextAlarm = MutableStateFlow<ZonedDateTime?>(null)

    private val sync = combine(session.lastSyncAt, db.missionDays().observeDirty(), db.tasks().observeDirty()) { last, a, b -> Sync(last, a + b) }

    val state: StateFlow<SettingsUi> = combine(session.session, store.settings, nextAlarm, AlarmState.ringing, sync) { s, set, next, ring, sy ->
        SettingsUi(email = s?.email ?: "", settings = set, nextAlarm = next, ringing = ring, lastSyncAt = sy.last, unsynced = sy.dirty)
    }.combine(message) { ui, msg -> ui.copy(message = msg) }
        .combine(lock.status) { ui, st -> ui.copy(locked = st.locked, debugLockOn = ui.settings?.debugLockDate == st.date) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUi())

    init {
        viewModelScope.launch {
            store.ensureQrValue()
            nextAlarm.value = scheduler.schedule()
        }
    }

    /** Settings that could end the lock early can't change while it is on. */
    private fun frozen(): Boolean {
        if (!lock.status.value.locked) return false
        message.value = "This can't change during the morning lock. Finish your mission first."
        return true
    }

    private fun changeAlarm(block: suspend () -> Unit) = viewModelScope.launch {
        if (frozen()) return@launch
        block()
        nextAlarm.value = scheduler.schedule()
        lock.refresh()
    }

    fun setAlarmEnabled(on: Boolean) = changeAlarm { store.setAlarmEnabled(on) }
    fun setWakeTime(hhmm: String) = changeAlarm { store.setWakeTime(hhmm) }
    fun toggleDay(day: DayOfWeek) = changeAlarm {
        val days = store.current().alarmDays
        store.setAlarmDays(if (day in days) days - day else days + day)
    }
    fun setMinUnlockTime(hhmm: String) = viewModelScope.launch {
        if (frozen()) return@launch
        store.setMinUnlockTime(hhmm)
        lock.refresh()
    }

    /** A new QR code means printing a new one. Not allowed while the alarm rings (no escape that way). */
    fun newQrCode() = viewModelScope.launch {
        if (AlarmState.ringing.value) {
            message.value = "You can't change the QR code while the alarm is ringing."
            return@launch
        }
        if (frozen()) return@launch
        store.setQrValue(SettingsStore.newQrValue())
        message.value = "New QR code made. Print it again: the old one no longer works."
    }

    /**
     * Rings now, like the real alarm. Scan the QR code to stop it.
     * Opens the alarm page directly: while you use the phone, Android would only show a small banner.
     */
    fun testAlarm() {
        AlarmState.set(context, true) // before the page opens: it checks this flag
        AlarmService.start(context)
        context.startActivity(Intent(context, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Debug builds only: books a real alarm one minute from now, to test the whole path (screen off, lock screen). */
    fun debugRingInOneMinute() {
        if (!BuildConfig.DEBUG) return
        scheduler.ringSoon(60_000)
        message.value = "Alarm booked for one minute from now. Lock the screen and wait."
    }

    fun syncNow() = viewModelScope.launch {
        message.value = "Syncing…"
        message.value = when (val r = engine.run()) {
            SyncResult.Ok -> "Synced."
            SyncResult.Offline -> "No connection to the server. Everything is saved on the phone."
            SyncResult.NotLoggedIn -> "Please log in again."
            is SyncResult.Failed -> r.message
        }
    }

    fun logout() = viewModelScope.launch {
        if (frozen()) return@launch
        auth.logout()
    }

    /** Debug builds only: starts today's lock now, whatever the time, to test it. Finish the mission or use the exit to end it. */
    fun debugStartLock() = viewModelScope.launch {
        if (!BuildConfig.DEBUG) return@launch
        store.setDebugLockDate(java.time.LocalDate.now().toString())
        lock.refresh()
        message.value = "Test lock is on for today. Open another app to see it."
    }

    /** Debug builds only: turns the test lock off again. */
    fun debugStopLock() = viewModelScope.launch {
        if (!BuildConfig.DEBUG) return@launch
        store.setDebugLockDate(null)
        lock.refresh()
    }

    /** Debug builds only: every word becomes due today and the word review is unticked, to try a review now. */
    fun debugWordsDueNow() = viewModelScope.launch {
        if (!BuildConfig.DEBUG) return@launch
        reviews.debugMakeAllDue(reviews.today())
        message.value = "All words are due now. Open the Words tab."
    }
}
