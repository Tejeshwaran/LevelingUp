// Builds the lock's allow list on this phone: finds the real package names of the phone app, clock, camera and keyboards.
package com.example.levelingup.lock

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager
import com.example.levelingup.domain.AllowList
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppAllowList @Inject constructor(@param:ApplicationContext private val context: Context) {

    private var cached: AllowList? = null
    private var builtAt = 0L

    /** Rebuilt at most once a minute: keyboards or the default phone app may change. */
    @Synchronized
    fun build(): AllowList {
        val now = android.os.SystemClock.elapsedRealtime()
        cached?.let { if (now - builtAt < 60_000) return it }
        return compute().also { cached = it; builtAt = now }
    }

    private fun compute(): AllowList {
        val pm = context.packageManager
        fun handlers(intent: Intent): Set<String> =
            pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY).map { it.activityInfo.packageName }.toSet()

        val allowed = buildSet {
            add(context.packageName)
            add(WHATSAPP)
            // Phone and emergency calls.
            context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let(::add)
            addAll(handlers(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))))
            addAll(PHONE_PACKAGES)
            // Clock / alarm app.
            addAll(handlers(Intent(AlarmClock.ACTION_SHOW_ALARMS)))
            addAll(CLOCK_PACKAGES)
            // Camera app.
            addAll(handlers(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)))
            addAll(handlers(Intent(MediaStore.ACTION_IMAGE_CAPTURE)))
        }
        val neutral = buildSet {
            addAll(SYSTEM_PACKAGES)
            context.getSystemService(InputMethodManager::class.java)?.enabledInputMethodList?.forEach { add(it.packageName) }
        }
        return AllowList(allowed, neutral - SETTINGS_PACKAGES)
    }

    companion object {
        const val WHATSAPP = "com.whatsapp"
        private val PHONE_PACKAGES = setOf("com.android.phone", "com.android.server.telecom", "com.android.emergency")
        private val CLOCK_PACKAGES = setOf("com.google.android.deskclock", "com.android.deskclock")
        /** Parts of Android, not apps you open: notification shade, system dialogs, permission dialogs. */
        private val SYSTEM_PACKAGES = setOf(
            "com.android.systemui", "android",
            "com.google.android.permissioncontroller", "com.android.permissioncontroller",
        )
        /** Never neutral, even if a phone maker bundles them oddly. */
        private val SETTINGS_PACKAGES = setOf("com.android.settings", "com.google.android.settings")
    }
}
