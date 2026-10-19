// Which permissions the alarm and the lock need, whether each is granted, and how to ask (a dialog or a system settings page).
package com.example.levelingup.ui.permissions

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.levelingup.lock.LockAccessibilityService

enum class Need(val title: String, val why: String) {
    NOTIFICATIONS(
        "Notifications",
        "The alarm runs as a notification. Without this, Android hides it and you may not hear it.",
    ),
    FULL_SCREEN(
        "Full-screen alarm",
        "Lets the alarm page open over the lock screen when the alarm rings, like a normal alarm clock.",
    ),
    EXACT_ALARM(
        "Alarms on time",
        "Lets the alarm ring at the exact minute you set, even when the phone is sleeping.",
    ),
    CAMERA(
        "Camera",
        "Reads your printed QR code to stop the alarm. No photo is saved and nothing leaves the phone.",
    ),
    ACCESSIBILITY(
        "Accessibility (for the lock)",
        "Lets the lock see which app you open in the morning, so it can cover blocked apps. It reads no screen content " +
            "and sends nothing anywhere. In the list, open \"Downloaded apps\" → Leveling Up → turn it on. If Android says " +
            "\"Restricted setting\": open App info for Leveling Up → ⋮ menu → \"Allow restricted settings\", then try again.",
    ),
    BATTERY(
        "No battery limits",
        "Stops Android from pausing the lock and the alarm to save battery.",
    ),
}

object Permissions {
    /** Permissions that apply to this Android version. */
    fun applicable(): List<Need> = Need.entries.filter {
        when (it) {
            Need.NOTIFICATIONS -> Build.VERSION.SDK_INT >= 33
            Need.FULL_SCREEN -> Build.VERSION.SDK_INT >= 34
            Need.EXACT_ALARM -> Build.VERSION.SDK_INT >= 31
            Need.CAMERA, Need.ACCESSIBILITY, Need.BATTERY -> true
        }
    }

    fun granted(context: Context, need: Need): Boolean = when (need) {
        Need.NOTIFICATIONS -> Build.VERSION.SDK_INT < 33 || has(context, Manifest.permission.POST_NOTIFICATIONS)
        Need.FULL_SCREEN -> Build.VERSION.SDK_INT < 34 || context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
        Need.EXACT_ALARM -> Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        Need.CAMERA -> has(context, Manifest.permission.CAMERA)
        Need.ACCESSIBILITY -> accessibilityOn(context)
        Need.BATTERY -> context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    }

    /** Is our lock service switched on in Android's accessibility settings? */
    fun accessibilityOn(context: Context): Boolean {
        val me = ComponentName(context, LockAccessibilityService::class.java).flattenToString()
        val on = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return on.split(':').any { it.equals(me, ignoreCase = true) }
    }

    fun missing(context: Context): List<Need> = applicable().filterNot { granted(context, it) }

    /** A runtime permission to request with a dialog, or null if this one needs a settings page. */
    fun runtimePermission(need: Need): String? = when (need) {
        Need.NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS else null
        Need.CAMERA -> Manifest.permission.CAMERA
        else -> null
    }

    /** The system settings page for permissions that have no dialog. */
    fun settingsIntent(context: Context, need: Need): Intent {
        val pkg = Uri.parse("package:${context.packageName}")
        return when {
            need == Need.FULL_SCREEN && Build.VERSION.SDK_INT >= 34 -> Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg)
            need == Need.EXACT_ALARM && Build.VERSION.SDK_INT >= 31 -> Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg)
            need == Need.ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            need == Need.BATTERY -> @Suppress("BatteryLife") Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg)
            else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun has(context: Context, p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
}
