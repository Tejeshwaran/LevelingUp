// Checks a scanned QR code against the one in Settings. A match ticks task 1 and stops the alarm.
package com.example.levelingup.alarm

import android.content.Context
import com.example.levelingup.data.MissionRepository
import com.example.levelingup.data.settings.SettingsStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QrCheck @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settings: SettingsStore,
    private val mission: MissionRepository,
) {
    /** True when the code is yours. Then the QR task ticks and the alarm (if ringing) stops. */
    suspend fun onScanned(code: String): Boolean {
        if (!matches(code, settings.ensureQrValue())) return false
        AlarmService.stop(context)
        mission.qrScanned()
        return true
    }

    companion object {
        fun matches(scanned: String, expected: String): Boolean =
            expected.isNotBlank() && scanned.trim() == expected.trim()
    }
}
