// Spaced repetition for the word deck: when a word is due next, and which words go into one review session.
// Same rules as server/src/vocab/srs.ts; shared/test-vectors/srs.json keeps them equal.
package com.example.levelingup.domain

import com.example.levelingup.data.db.VocabRow
import java.time.LocalDate

class Srs(val intervals: List<Int>, val sessionMax: Int) {
    private val last = intervals.lastIndex

    data class Step(val stage: Int, val dueDate: LocalDate)

    /** A new word is first due after the first interval (tomorrow). */
    fun firstDue(today: LocalDate): LocalDate = today.plusDays(intervals[0].toLong())

    /** Knew it: one step up (the last step stays). Missed it: back to the first step. The date counts from the review day. */
    fun review(stage: Int, correct: Boolean, today: LocalDate): Step {
        val current = stage.coerceIn(0, last)
        val next = if (correct) minOf(current + 1, last) else 0
        return Step(next, today.plusDays(intervals[next].toLong()))
    }

    /** Due today or earlier, and not deleted. */
    fun isDue(w: VocabRow, today: LocalDate) = !w.deleted && w.dueDate <= today.toString()

    /** One session: words due today or earlier, oldest due first, at most [max]. The rest stay due. */
    fun pickSession(words: List<VocabRow>, today: LocalDate, max: Int = sessionMax): List<VocabRow> =
        words.filter { isDue(it, today) }
            .sortedWith(compareBy<VocabRow>({ it.dueDate }, { it.createdAt }, { it.id }))
            .take(max)

    /** Days until a word at this stage comes back after "Knew it". For the word list. */
    fun intervalDays(stage: Int): Int = intervals[stage.coerceIn(0, last)]
}
