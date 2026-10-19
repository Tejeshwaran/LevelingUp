// The lock's brain while the app runs: works out "locked or not" every few seconds from the phone's own clock,
// settings and mission (never the server), logs lock events, and starts or stops the lock notification service.
package com.example.levelingup.lock

import android.content.Context
import android.util.Log
import com.example.levelingup.BuildConfig
import com.example.levelingup.alarm.AlarmService
import com.example.levelingup.alarm.AlarmState
import com.example.levelingup.data.MissionRepository
import com.example.levelingup.data.MissionState
import com.example.levelingup.data.db.AppDatabase
import com.example.levelingup.data.db.LockEventRow
import com.example.levelingup.data.settings.AppSettings
import com.example.levelingup.data.settings.SettingsStore
import com.example.levelingup.di.Clock
import com.example.levelingup.domain.AlarmTimes
import com.example.levelingup.domain.EmergencyExit
import com.example.levelingup.domain.LockInput
import com.example.levelingup.domain.LockRules
import com.example.levelingup.domain.LockState
import com.example.levelingup.domain.Rules
import com.example.levelingup.sync.SyncScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

data class LockStatus(
    val state: LockState = LockState.OFF,
    val date: String = "",
    val minUnlock: String = "07:00",
    val mission: MissionState? = null,
    val exitsLeft: Int = 0,
) {
    val locked: Boolean get() = state == LockState.LOCKED
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class LockController @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settings: SettingsStore,
    private val missions: MissionRepository,
    private val db: AppDatabase,
    private val rules: Rules,
    private val sync: SyncScheduler,
    private val clock: Clock,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val poke = MutableStateFlow(0)
    private val started = AtomicBoolean(false)

    /** Every 10 seconds, or at once when poked (alarm fired, boot, emergency exit). */
    private val now = merge(
        flow { while (true) { emit(Unit); delay(TICK_MS) } },
        poke.map { },
    ).map { LocalDateTime.now() }

    private val today = now.map { it.toLocalDate().toString() }.distinctUntilChanged()

    val status: StateFlow<LockStatus> = combine(
        now,
        settings.settings,
        today.flatMapLatest { missions.observe(it) },
        today.flatMapLatest { db.lockEvents().observeCount(it, EMERGENCY_EXIT) },
    ) { t, s, m, exits -> compute(t, s, m, exits) }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, LockStatus())

    private fun compute(t: LocalDateTime, s: AppSettings, m: MissionState, exits: Int): LockStatus {
        val date = t.toLocalDate().toString()
        val input = LockInput(
            now = t,
            alarmEnabled = s.alarmEnabled,
            days = s.alarmDays,
            wake = AlarmTimes.parse(s.wakeTime),
            minUnlock = AlarmTimes.parse(s.minUnlockTime),
            missionComplete = m.complete,
            emergencyExitsUsedToday = exits,
            forcedToday = BuildConfig.DEBUG && s.debugLockDate == date,
        )
        return LockStatus(LockRules.state(input), date, s.minUnlockTime, m, EmergencyExit.exitsLeft(exits, rules.emergency_exits_per_day))
    }

    /** Called once when the app process starts. Watches for the lock starting and ending. */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            var last: LockStatus? = null
            status.collect { st ->
                val prev = last
                last = st
                if (st.date.isEmpty()) return@collect // first, empty value
                // Make sure today's mission exists, so "complete" can be judged.
                missions.ensureMission(st.date)
                when {
                    st.locked && prev?.locked != true -> onLocked(st)
                    !st.locked && prev?.locked == true -> onUnlocked(st, prev)
                    !st.locked && prev == null -> LockService.stop(context)
                }
            }
        }
    }

    fun refresh() {
        poke.value++
    }

    private suspend fun onLocked(st: LockStatus) {
        Log.i(TAG, "Lock on (${st.date})")
        if (db.lockEvents().count(st.date, LOCK_ON) == 0) logEvent(st.date, LOCK_ON, "")
        LockService.start(context)
        // If a blocked app is already open, cover it now.
        val front = ForegroundApp.last
        if (front != null && front != context.packageName) LockActivity.show(context)
    }

    private suspend fun onUnlocked(st: LockStatus, prev: LockStatus) {
        val reason = when {
            st.state == LockState.UNLOCKED_EMERGENCY -> "emergency_exit"
            st.state == LockState.UNLOCKED_DONE -> "mission_done"
            st.date != prev.date -> "midnight"
            else -> "settings"
        }
        Log.i(TAG, "Lock off: $reason")
        logEvent(prev.date, UNLOCKED, reason)
        LockService.stop(context) // the lock page watches the status and closes itself
    }

    /** Uses today's emergency exit: ends the lock for the day and stops a ringing alarm. False if none is left. */
    suspend fun useEmergencyExit(typedSentence: String): Boolean {
        val date = LocalDateTime.now().toLocalDate().toString()
        if (db.lockEvents().count(date, EMERGENCY_EXIT) >= rules.emergency_exits_per_day) return false
        logEvent(date, EMERGENCY_EXIT, typedSentence.trim())
        if (AlarmState.ringing.value || AlarmState.wasRinging(context)) AlarmService.stop(context)
        refresh()
        return true
    }

    private suspend fun logEvent(date: String, type: String, detail: String) {
        val now = clock.now()
        db.lockEvents().upsert(listOf(LockEventRow(UUID.randomUUID().toString(), date, type, now, detail, now, false, dirty = true)))
        sync.syncSoon()
    }

    companion object {
        private const val TAG = "LockController"
        private const val TICK_MS = 10_000L
        const val LOCK_ON = "lock_on"
        const val UNLOCKED = "unlocked"
        const val EMERGENCY_EXIT = "emergency_exit"
    }
}

/** The last app the accessibility service saw in front. */
object ForegroundApp {
    @Volatile var last: String? = null
}
