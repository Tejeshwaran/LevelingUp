// Broadcast receivers: the alarm firing, and phone restarts or clock changes (which wipe or shift booked alarms).
package com.example.levelingup.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.levelingup.lock.LockController
import com.example.levelingup.lock.LockService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Runs [block] off the main thread while keeping the receiver alive until it finishes. */
private fun BroadcastReceiver.async(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}

@AndroidEntryPoint
class AlarmReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: AlarmScheduler
    @Inject lateinit var lock: LockController

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_RING) return
        AlarmService.start(context)
        // Wake time = the lock starts. An alarm-clock alarm may start the lock service from the background.
        LockService.start(context)
        lock.start()
        lock.refresh()
        async { scheduler.schedule() } // book tomorrow's alarm
    }

    companion object {
        const val ACTION_RING = "com.example.levelingup.action.RING"
    }
}

@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: AlarmScheduler
    @Inject lateinit var lock: LockController

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            -> {
                // If the phone restarted while the alarm was ringing, ring again: only the QR code stops it.
                if (intent.action == Intent.ACTION_BOOT_COMPLETED && AlarmState.wasRinging(context)) scheduler.ringSoon()
                // Restart the lock after a reboot if today's lock is still on. (The accessibility service restarts by itself.)
                lock.start()
                lock.refresh()
                async {
                    scheduler.schedule()
                    if (lock.status.first { it.date.isNotEmpty() }.locked) LockService.start(context)
                }
            }
        }
    }
}
