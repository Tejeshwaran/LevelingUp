// The lock rules (PLAN.md §5) with no Android code, so every case can be tested.
//
// Starts at wake time on alarm days. Ends when BOTH: the time is at least the minimum unlock time AND the
// mission is complete. Each day's lock ends at midnight at the latest. The emergency exit ends it for the day.
package com.example.levelingup.domain

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

data class LockInput(
    val now: LocalDateTime,
    val alarmEnabled: Boolean,
    val days: Set<DayOfWeek>,
    val wake: LocalTime,
    val minUnlock: LocalTime,
    val missionComplete: Boolean,
    val emergencyExitsUsedToday: Int,
    /** Debug builds only: the lock window counts as started today, whatever the time. */
    val forcedToday: Boolean = false,
)

enum class LockState {
    /** Not a lock day, or before wake time. */
    OFF,
    LOCKED,
    /** Lock window today, but unlocked: mission done after the unlock time. */
    UNLOCKED_DONE,
    /** Lock window today, but unlocked with the emergency exit. */
    UNLOCKED_EMERGENCY,
}

object LockRules {
    /** Today's lock window has started (it always ends at midnight, when the date changes). */
    fun inWindow(i: LockInput): Boolean =
        i.forcedToday || (i.alarmEnabled && i.now.dayOfWeek in i.days && !i.now.toLocalTime().isBefore(i.wake))

    fun state(i: LockInput): LockState = when {
        !inWindow(i) -> LockState.OFF
        i.emergencyExitsUsedToday > 0 -> LockState.UNLOCKED_EMERGENCY
        i.missionComplete && !i.now.toLocalTime().isBefore(i.minUnlock) -> LockState.UNLOCKED_DONE
        else -> LockState.LOCKED
    }

    fun isLocked(i: LockInput): Boolean = state(i) == LockState.LOCKED
}

object EmergencyExit {
    fun exitsLeft(usedToday: Int, perDay: Int): Int = (perDay - usedToday).coerceAtLeast(0)

    /** The sentence of the day: the same all day, a different one tomorrow. */
    fun sentenceFor(date: java.time.LocalDate, sentences: List<String>): String =
        sentences[Math.floorMod(date.toEpochDay(), sentences.size.toLong()).toInt()]

    /** Must match exactly: capital letters, umlauts and punctuation count. Only spaces at the very ends are ignored. */
    fun matches(typed: String, sentence: String): Boolean = typed.trim() == sentence.trim()

    /**
     * True when a text change looks like pasting: more than a few characters appeared at once.
     * Pasting is not allowed for the emergency sentence.
     */
    fun looksPasted(before: String, after: String): Boolean = after.length - before.length > 3
}

enum class AppAccess { ALLOWED, NEUTRAL, BLOCKED }

/**
 * Which apps may open during the lock.
 * ALLOWED: WhatsApp, phone, emergency calls, clock, camera, this app.
 * NEUTRAL: parts of Android the phone needs (notification shade, keyboard, permission dialogs). Ignored.
 * Everything else, including Settings, the home screen and the uninstall dialog: BLOCKED.
 */
class AllowList(private val allowed: Set<String>, private val neutral: Set<String>) {
    fun classify(pkg: String): AppAccess = when (pkg) {
        in allowed -> AppAccess.ALLOWED
        in neutral -> AppAccess.NEUTRAL
        else -> AppAccess.BLOCKED
    }
}
