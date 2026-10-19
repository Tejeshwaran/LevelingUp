// Phone-only settings (DataStore): alarm on/off, wake time, alarm days, minimum unlock time, the expected QR value.
package com.example.levelingup.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.levelingup.domain.Rules
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.SecureRandom
import java.time.DayOfWeek
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsStore by preferencesDataStore(name = "settings")

data class AppSettings(
    val alarmEnabled: Boolean,
    val wakeTime: String,
    val alarmDays: Set<DayOfWeek>,
    val minUnlockTime: String,
    /** The text inside the printed QR code. Empty until first read. */
    val qrValue: String,
    /** Debug builds only: the lock window counts as started on this date. */
    val debugLockDate: String? = null,
)

@Singleton
class SettingsStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val rules: Rules,
) {
    private object Keys {
        val alarmEnabled = booleanPreferencesKey("alarm_enabled")
        val wakeTime = stringPreferencesKey("wake_time")
        val alarmDays = stringSetPreferencesKey("alarm_days")
        val minUnlock = stringPreferencesKey("min_unlock_time")
        val qrValue = stringPreferencesKey("qr_value")
        val debugLockDate = stringPreferencesKey("debug_lock_date")
    }

    val settings: Flow<AppSettings> = context.settingsStore.data.map { p ->
        AppSettings(
            alarmEnabled = p[Keys.alarmEnabled] ?: true,
            wakeTime = p[Keys.wakeTime] ?: rules.default_wake_time,
            alarmDays = p[Keys.alarmDays]?.mapNotNull { runCatching { DayOfWeek.valueOf(it) }.getOrNull() }?.toSet()
                ?: DayOfWeek.entries.toSet(),
            minUnlockTime = p[Keys.minUnlock] ?: rules.default_min_unlock_time,
            qrValue = p[Keys.qrValue] ?: "",
            debugLockDate = p[Keys.debugLockDate],
        )
    }

    suspend fun current(): AppSettings = settings.first()

    /** Makes the QR value on first use. Stays the same until you ask for a new code. */
    suspend fun ensureQrValue(): String {
        current().qrValue.takeIf { it.isNotEmpty() }?.let { return it }
        val v = newQrValue()
        context.settingsStore.edit { it[Keys.qrValue] = v }
        return v
    }

    suspend fun setAlarmEnabled(on: Boolean) = context.settingsStore.edit { it[Keys.alarmEnabled] = on }
    suspend fun setWakeTime(hhmm: String) = context.settingsStore.edit { it[Keys.wakeTime] = hhmm }
    suspend fun setAlarmDays(days: Set<DayOfWeek>) = context.settingsStore.edit { p -> p[Keys.alarmDays] = days.map { it.name }.toSet() }
    suspend fun setMinUnlockTime(hhmm: String) = context.settingsStore.edit { it[Keys.minUnlock] = hhmm }
    suspend fun setQrValue(v: String) = context.settingsStore.edit { it[Keys.qrValue] = v }
    suspend fun setDebugLockDate(date: String?) = context.settingsStore.edit { if (date == null) it.remove(Keys.debugLockDate) else it[Keys.debugLockDate] = date }

    companion object {
        private const val LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        /** e.g. "LEVELINGUP-7K2QX9MD4R". Long and random, so no other QR code matches by chance. */
        fun newQrValue(): String {
            val r = SecureRandom()
            return "LEVELINGUP-" + (1..10).map { LETTERS[r.nextInt(LETTERS.length)] }.joinToString("")
        }
    }
}
