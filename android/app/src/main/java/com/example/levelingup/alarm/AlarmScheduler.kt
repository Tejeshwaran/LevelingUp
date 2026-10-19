// Books the next wake-up alarm with AlarmManager.setAlarmClock (exact, works in Doze, shows the alarm icon).
// The app is sideloaded, so it may hold USE_EXACT_ALARM: no extra permission screen on Android 13+.
package com.example.levelingup.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.levelingup.MainActivity
import com.example.levelingup.data.settings.SettingsStore
import com.example.levelingup.domain.AlarmTimes
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settings: SettingsStore,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    private fun ringIntent() = PendingIntent.getBroadcast(
        context, 1,
        Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_RING),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Books (or re-books) the next alarm from the current settings. Returns when it will ring, or null if off. */
    suspend fun schedule(now: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime? {
        val s = settings.current()
        alarmManager.cancel(ringIntent())
        if (!s.alarmEnabled) return null
        val next = AlarmTimes.next(now, AlarmTimes.parse(s.wakeTime), s.alarmDays) ?: return null
        val at = next.toInstant().toEpochMilli()
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            val show = PendingIntent.getActivity(
                context, 2, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
            )
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), ringIntent())
        } else {
            // Should not happen (USE_EXACT_ALARM), but never fail silently: ring a little late instead.
            Log.w(TAG, "Exact alarms not allowed; booking an inexact alarm")
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, ringIntent())
        }
        Log.i(TAG, "Next alarm: $next")
        return next
    }

    /**
     * Rings again in a few seconds. Used after a restart while the alarm was ringing: Android 15 does not let a
     * restart start the sound directly, but an alarm-clock alarm may.
     */
    fun ringSoon(delayMs: Long = 3_000) {
        val at = System.currentTimeMillis() + delayMs
        val show = PendingIntent.getActivity(context, 2, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val ring = PendingIntent.getBroadcast(
            context, 3,
            Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_RING),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), ring)
    }

    private companion object {
        const val TAG = "AlarmScheduler"
    }
}
