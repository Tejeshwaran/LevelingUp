// XP, levels and streaks, counted from the ticked tasks. Same rules as server/src/mission/xp.ts and the PC;
// shared/test-vectors/xp.json keeps them equal. Two devices with the same tasks always show the same numbers.
package com.example.levelingup.domain

import com.example.levelingup.data.db.TaskRow
import java.time.LocalDate

data class Level(val level: Int, val into: Int, val next: Int)

data class Streaks(val current: Int, val best: Int)

data class XpSummary(
    val total: Int = 0,
    val todayXp: Int = 0,
    val level: Int = 1,
    val into: Int = 0,
    val next: Int = 100,
    val current: Int = 0,
    val best: Int = 0,
)

class XpRules(private val rules: Rules, private val mission: MissionRules) {
    /** 10 XP per ticked required task, +50 when all 5 are done. Your own tasks give no XP. */
    fun dayXp(tasks: List<TaskRow>): Int {
        val missing = mission.missingRequired(tasks).size
        val done = mission.requiredKinds.size - missing
        return done * rules.xp_per_required_task + if (missing == 0) rules.xp_mission_bonus else 0
    }

    /** Level 1 starts at 0 XP. Going from level L to L+1 costs 100 × L XP. */
    fun levelFor(total: Int): Level {
        var level = 1
        var start = 0
        while (total >= start + rules.xp_level_step * level) {
            start += rules.xp_level_step * level
            level++
        }
        return Level(level, total - start, rules.xp_level_step * level)
    }

    /**
     * Days in a row with a complete mission. Today counts once it is complete; until then, yesterday's streak shows.
     * Best = the longest run ever. Days after today are ignored.
     */
    fun streaks(completeDates: Collection<LocalDate>, today: LocalDate): Streaks {
        val days = completeDates.filter { !it.isAfter(today) }.toSortedSet()
        var current = 0
        var d = if (today in days) today else today.minusDays(1)
        while (d in days) {
            current++
            d = d.minusDays(1)
        }
        var best = 0
        var run = 0
        var prev: LocalDate? = null
        for (day in days) {
            run = if (prev != null && prev.plusDays(1) == day) run + 1 else 1
            best = maxOf(best, run)
            prev = day
        }
        return Streaks(current, best)
    }

    /** Everything the screens show, from all task rows (any days). */
    fun summary(tasks: List<TaskRow>, today: LocalDate): XpSummary {
        val byDate = tasks.filter { !LocalDate.parse(it.date).isAfter(today) }.groupBy { it.date }
        val total = byDate.values.sumOf { dayXp(it) }
        val complete = byDate.filterValues { mission.isComplete(it) }.keys.map(LocalDate::parse)
        val level = levelFor(total)
        val s = streaks(complete, today)
        return XpSummary(total, dayXp(byDate[today.toString()].orEmpty()), level.level, level.into, level.next, s.current, s.best)
    }
}
