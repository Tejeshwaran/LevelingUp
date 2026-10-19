// Lock release rules: wake time, unlock time × mission, midnight, alarm days, emergency exit, debug test lock.
package com.example.levelingup

import com.example.levelingup.domain.LockInput
import com.example.levelingup.domain.LockRules
import com.example.levelingup.domain.LockState
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

class LockRulesTest {
    // Monday 19 October 2026.
    private fun input(
        time: String,
        date: String = "2026-10-19",
        complete: Boolean = false,
        exits: Int = 0,
        enabled: Boolean = true,
        days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
        wake: String = "06:00",
        unlock: String = "07:00",
        forced: Boolean = false,
    ) = LockInput(
        LocalDateTime.parse("${date}T$time"), enabled, days, LocalTime.parse(wake), LocalTime.parse(unlock), complete, exits, forced,
    )

    private fun state(i: LockInput) = LockRules.state(i)

    @Test fun beforeWakeTimeIsNotLocked() = assertThat(state(input("05:59"))).isEqualTo(LockState.OFF)

    @Test fun atWakeTimeTheLockStarts() = assertThat(state(input("06:00"))).isEqualTo(LockState.LOCKED)

    @Test fun missionDoneBeforeUnlockTimeStaysLocked() = assertThat(state(input("06:40", complete = true))).isEqualTo(LockState.LOCKED)

    @Test fun unlockTimePassedButMissionOpenStaysLocked() = assertThat(state(input("09:30", complete = false))).isEqualTo(LockState.LOCKED)

    @Test fun bothDoneUnlocks() {
        assertThat(state(input("07:00", complete = true))).isEqualTo(LockState.UNLOCKED_DONE)
        assertThat(state(input("08:15", complete = true))).isEqualTo(LockState.UNLOCKED_DONE)
    }

    @Test fun lateEveningStillLockedIfMissionOpen() = assertThat(state(input("23:59", complete = false))).isEqualTo(LockState.LOCKED)

    @Test
    fun midnightEndsTheLock() {
        // Next day, 00:00 to before wake time: off, even though yesterday's mission was never done.
        assertThat(state(input("00:00", date = "2026-10-20"))).isEqualTo(LockState.OFF)
        assertThat(state(input("05:30", date = "2026-10-20"))).isEqualTo(LockState.OFF)
    }

    @Test
    fun onlyOnAlarmDays() {
        val weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
        assertThat(state(input("06:30", days = weekend))).isEqualTo(LockState.OFF) // Monday
        assertThat(state(input("06:30", date = "2026-10-24", days = weekend))).isEqualTo(LockState.LOCKED) // Saturday
    }

    @Test fun alarmOffMeansNoLock() = assertThat(state(input("06:30", enabled = false))).isEqualTo(LockState.OFF)

    @Test
    fun emergencyExitEndsTheLockForTheDay() {
        assertThat(state(input("06:30", exits = 1))).isEqualTo(LockState.UNLOCKED_EMERGENCY)
        assertThat(state(input("23:00", exits = 1))).isEqualTo(LockState.UNLOCKED_EMERGENCY)
        // Tomorrow the count starts at 0 again.
        assertThat(state(input("06:30", date = "2026-10-20", exits = 0))).isEqualTo(LockState.LOCKED)
    }

    @Test
    fun wakeAfterUnlockTimeLocksUntilMissionDone() {
        assertThat(state(input("08:30", wake = "08:00", unlock = "07:00"))).isEqualTo(LockState.LOCKED)
        assertThat(state(input("08:30", wake = "08:00", unlock = "07:00", complete = true))).isEqualTo(LockState.UNLOCKED_DONE)
    }

    @Test
    fun debugTestLockStartsAnyTimeButFollowsTheSameEndRules() {
        assertThat(state(input("03:00", forced = true))).isEqualTo(LockState.LOCKED)
        assertThat(state(input("21:00", forced = true, complete = true))).isEqualTo(LockState.UNLOCKED_DONE)
        assertThat(state(input("03:00", forced = true, complete = true))).isEqualTo(LockState.LOCKED) // before 07:00
    }

    @Test fun isLockedMatchesState() = assertThat(LockRules.isLocked(input("06:30"))).isTrue()
}
