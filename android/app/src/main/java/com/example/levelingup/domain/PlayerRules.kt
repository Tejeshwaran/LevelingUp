// Scenario player rules with no Android code: option order, walking through the turns, score, the next suggestion.
package com.example.levelingup.domain

import com.example.levelingup.content.Scenario
import com.example.levelingup.content.Turn
import java.time.LocalDate
import kotlin.random.Random

/** How a user turn was answered. Only the first answer counts for the score. */
data class Answer(val chosen: String, val correct: Boolean, val bySpeech: Boolean = false, val overridden: Boolean = false)

object PlayerRules {
    /** The three options of a user turn, shuffled the same way every time for this scenario and turn. */
    fun options(scenarioId: String, index: Int, turn: Turn): List<String> {
        val all = listOfNotNull(turn.correct) + turn.wrong
        return all.shuffled(Random((scenarioId + "#" + index).hashCode()))
    }

    fun isCorrect(turn: Turn, chosen: String): Boolean = turn.correct?.trim() == chosen.trim()

    /** From [from], skips over partner lines and returns the index of the next user turn (or the end). */
    fun nextUserTurn(s: Scenario, from: Int): Int {
        var i = from
        while (i < s.turns.size && !s.turns[i].isUser) i++
        return i
    }

    /** Partner lines that become visible when moving from [from] to the next user turn. */
    fun partnerLinesBetween(s: Scenario, from: Int): List<Int> = (from until nextUserTurn(s, from)).toList()

    fun score(answers: Map<Int, Answer>): Int = answers.values.count { it.correct }

    fun finished(s: Scenario, index: Int): Boolean = index >= s.turns.size

    /**
     * Which scenario to suggest: one you haven't finished, at the chosen level (null = any).
     * The topic rotates with the date, so you don't get the same kind of scene every day.
     * When everything is done, it starts over with the oldest one.
     */
    fun suggest(all: List<Scenario>, finishedIds: Set<String>, level: String?, date: LocalDate): Scenario? {
        val pool = all.filter { level == null || it.level == level }.ifEmpty { return null }
        val fresh = pool.filter { it.id !in finishedIds }.ifEmpty { pool }
        val topics = fresh.map { it.topic }.distinct().sorted()
        val topic = topics[Math.floorMod(date.toEpochDay(), topics.size.toLong()).toInt()]
        return fresh.filter { it.topic == topic }.minByOrNull { it.id }
    }
}
