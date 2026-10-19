// When does the alarm ring next? Pure date maths, easy to test.
package com.example.levelingup.domain

import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

object AlarmTimes {
    private val HHMM = DateTimeFormatter.ofPattern("HH:mm")

    fun parse(hhmm: String): LocalTime = LocalTime.parse(hhmm, HHMM)
    fun format(t: LocalTime): String = t.format(HHMM)

    /**
     * The next moment after [now] at [wake] on one of [days]. Null when no day is chosen.
     * "After" is strict: an alarm set for exactly now goes to the next chosen day.
     */
    fun next(now: ZonedDateTime, wake: LocalTime, days: Set<DayOfWeek>): ZonedDateTime? {
        if (days.isEmpty()) return null
        for (offset in 0..7L) {
            val date = now.toLocalDate().plusDays(offset)
            if (date.dayOfWeek !in days) continue
            // atZone handles daylight-saving gaps by moving the time forward.
            val candidate = date.atTime(wake).atZone(now.zone)
            if (candidate.isAfter(now)) return candidate
        }
        return null
    }
}
