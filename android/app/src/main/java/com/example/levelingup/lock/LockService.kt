// Foreground service during the lock: keeps the app alive and shows "Locked until … + mission" in the notifications.
package com.example.levelingup.lock

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.levelingup.MainActivity
import com.example.levelingup.R
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class LockService : Service() {
    @Inject lateinit var controller: LockController

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val st = controller.status.value
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Morning lock is on")
            .setContentText("Unlocks after ${st.minUnlock} when your mission is done.")
            .setOngoing(true)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, n,
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
        )
        controller.start()
        controller.refresh()
        return START_STICKY
    }

    companion object {
        private const val TAG = "LockService"
        const val CHANNEL_ID = "lock"
        private const val NOTIFICATION_ID = 7002

        fun createChannel(context: Context) {
            val ch = NotificationChannel(CHANNEL_ID, "Morning lock", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows while the morning lock is on."
                setShowBadge(false)
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }

        /** Android may refuse to start it from the background; the lock still works through the accessibility service. */
        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, LockService::class.java))
            } catch (e: Exception) {
                Log.w(TAG, "Could not start the lock service now", e)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LockService::class.java))
        }
    }
}
