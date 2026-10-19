// Is the alarm ringing? Kept in memory for the screens and on disk, so a restart or a killed app keeps ringing.
package com.example.levelingup.alarm

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object AlarmState {
    private const val PREFS = "alarm_state"
    private const val KEY = "ringing_since"

    private val _ringing = MutableStateFlow(false)
    val ringing: StateFlow<Boolean> = _ringing

    fun set(context: Context, on: Boolean) {
        _ringing.value = on
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            if (on) putLong(KEY, System.currentTimeMillis()) else remove(KEY)
        }.apply()
    }

    fun wasRinging(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).contains(KEY)

    /** On app start: restore the in-memory flag from disk. */
    fun restore(context: Context) {
        _ringing.value = wasRinging(context)
    }
}
