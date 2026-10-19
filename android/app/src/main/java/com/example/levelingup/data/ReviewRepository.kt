// Word review on the phone: the deck, the words due today, saving each answer, and ticking task 4 when a session is done.
package com.example.levelingup.data

import androidx.room.withTransaction
import com.example.levelingup.data.db.AppDatabase
import com.example.levelingup.data.db.ReviewLogRow
import com.example.levelingup.data.db.VocabRow
import com.example.levelingup.di.Clock
import com.example.levelingup.domain.Srs
import com.example.levelingup.domain.TaskKinds
import com.example.levelingup.sync.SyncScheduler
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReviewRepository @Inject constructor(
    private val db: AppDatabase,
    val srs: Srs,
    private val missions: MissionRepository,
    private val sync: SyncScheduler,
    private val clock: Clock,
) {
    fun today(): LocalDate = LocalDate.now()

    /** Every word, soonest due first. */
    fun observeDeck(): Flow<List<VocabRow>> = db.vocab().observeAll()

    fun observeDueCount(date: String): Flow<Int> = db.vocab().observeDueCount(date)

    suspend fun dueCount(date: LocalDate): Int = db.vocab().dueCount(date.toString())

    /** The words for one session (at most 10), oldest due first. */
    suspend fun pickSession(today: LocalDate): List<VocabRow> = srs.pickSession(db.vocab().due(today.toString()), today)

    /** Loads words by id, in the same order. */
    suspend fun words(ids: List<String>): List<VocabRow> {
        val byId = db.vocab().getMany(ids).associateBy { it.id }
        return ids.mapNotNull { byId[it] }
    }

    /** Saves one answer right away: the word moves to its next date, and the review log gets a line. */
    suspend fun answer(wordId: String, correct: Boolean, today: LocalDate) {
        val now = clock.now()
        db.withTransaction {
            val w = db.vocab().getMany(listOf(wordId)).firstOrNull() ?: return@withTransaction
            val step = srs.review(w.stage, correct, today)
            db.vocab().upsert(listOf(w.copy(stage = step.stage, dueDate = step.dueDate.toString(), lastReviewedAt = now, updatedAt = now, dirty = true)))
            db.reviewLogs().upsert(listOf(ReviewLogRow(UUID.randomUUID().toString(), w.id, today.toString(), now, correct, now, false, dirty = true)))
        }
        sync.syncSoon()
    }

    /** Every word in the session has an answer: tick task 4, "Review due vocabulary". */
    suspend fun finishSession(today: LocalDate) = missions.completeTask(today.toString(), TaskKinds.VOCAB)

    /** Debug builds only: every word becomes due today and task 4 is unticked, to try a review without waiting a day. */
    suspend fun debugMakeAllDue(today: LocalDate) {
        val now = clock.now()
        val date = today.toString()
        db.vocab().upsert(db.vocab().all().map { it.copy(dueDate = date, updatedAt = now, dirty = true) })
        db.tasks().getDay(date).firstOrNull { it.kind == TaskKinds.VOCAB && !it.deleted }?.let { missions.setDone(it, false) }
        sync.syncSoon()
    }
}
