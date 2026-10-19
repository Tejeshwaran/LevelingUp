// When does the alarm ring next? Later today, tomorrow, skipped days, no days, daylight saving.
package com.example.levelingup

import com.example.levelingup.domain.AlarmTimes
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class AlarmTimesTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val all = DayOfWeek.entries.toSet()
    private val six = LocalTime.of(6, 0)
    private fun at(s: String) = ZonedDateTime.of(LocalDateTime.parse(s), berlin)

    @Test
    fun laterToday() = assertThat(AlarmTimes.next(at("2026-10-19T05:00"), six, all)).isEqualTo(at("2026-10-19T06:00"))

    @Test
    fun alreadyPassedGoesToTomorrow() = assertThat(AlarmTimes.next(at("2026-10-19T07:00"), six, all)).isEqualTo(at("2026-10-20T06:00"))

    @Test
    fun exactlyNowGoesToTomorrow() = assertThat(AlarmTimes.next(at("2026-10-19T06:00"), six, all)).isEqualTo(at("2026-10-20T06:00"))

    @Test
    fun skipsDaysThatAreOff() {
        // Friday 23 Oct after the alarm time. The next weekday alarm is Monday 26 Oct.
        val weekdays = all - DayOfWeek.SATURDAY - DayOfWeek.SUNDAY
        assertThat(AlarmTimes.next(at("2026-10-23T09:00"), six, weekdays)).isEqualTo(at("2026-10-26T06:00"))
    }

    @Test
    fun oneChosenDayCanBeAWeekAway() =
        assertThat(AlarmTimes.next(at("2026-10-19T08:00"), six, setOf(DayOfWeek.MONDAY))).isEqualTo(at("2026-10-26T06:00"))

    @Test
    fun noDaysMeansNoAlarm() = assertThat(AlarmTimes.next(at("2026-10-19T05:00"), six, emptySet())).isNull()

    @Test
    fun daylightSavingGapMovesForward() {
        // 28 March 2027 in Berlin: 02:00 jumps to 03:00. An alarm at 02:30 rings at 03:30 that day.
        val next = AlarmTimes.next(at("2027-03-28T00:00"), LocalTime.of(2, 30), all)!!
        assertThat(next.toLocalDate().toString()).isEqualTo("2027-03-28")
        assertThat(next.hour).isEqualTo(3)
    }

    @Test
    fun parseAndFormat() = assertThat(AlarmTimes.format(AlarmTimes.parse("07:05"))).isEqualTo("07:05")
}
