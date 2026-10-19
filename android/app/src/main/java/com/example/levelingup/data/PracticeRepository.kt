// Scenario progress on the phone: start a run, finish it (ticks task 3 and adds the words to your deck).
package com.example.levelingup.data

import androidx.room.withTransaction
import com.example.levelingup.content.Scenario
import com.example.levelingup.data.auth.SessionStore
import com.example.levelingup.data.db.AppDatabase
import com.example.levelingup.data.db.ScenarioProgressRow
import com.example.levelingup.data.db.VocabRow
import com.example.levelingup.di.Clock
import com.example.levelingup.domain.Ids
import com.example.levelingup.domain.Rules
import com.example.levelingup.domain.TaskKinds
import com.example.levelingup.sync.SyncScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class FinishResult(val correct: Int, val total: Int, val newWords: List<String>)

@Singleton
class PracticeRepository @Inject constructor(
    private val db: AppDatabase,
    private val ids: Ids,
    private val rules: Rules,
    private val store: SessionStore,
    private val missions: MissionRepository,
    private val sync: SyncScheduler,
    private val clock: Clock,
) {
    /** Ids of scenarios you have finished at least once. */
    fun finishedIds(): Flow<Set<String>> = db.scenarioProgress().observeFinished().map { it.toSet() }

    /** Starts a run. Returns its id. */
    suspend fun start(s: Scenario, packVersion: Int): String {
        val now = clock.now()
        val row = ScenarioProgressRow(
            UUID.randomUUID().toString(), s.id, packVersion, LocalDate.now().toString(), now, null, 0, s.userTurns, now, false, dirty = true,
        )
        db.scenarioProgress().upsert(listOf(row))
        return row.id
    }

    /**
     * Finishes a run: saves the score, adds the scenario's words to your deck (due tomorrow; words you already
     * have keep their review schedule) and ticks task 3, "German practice". Then asks for a sync.
     */
    suspend fun finish(progressId: String, s: Scenario, correct: Int): FinishResult {
        val now = clock.now()
        val today = LocalDate.now()
        val userId = store.lastUserId()
        val added = mutableListOf<String>()
        db.withTransaction {
            db.scenarioProgress().get(progressId)?.let {
                db.scenarioProgress().upsert(listOf(it.copy(finishedAt = now, correct = correct, updatedAt = now, dirty = true)))
            }
            if (userId != null) {
                val words = s.vocabulary.map { v ->
                    VocabRow(
                        id = ids.vocab(userId, v.de), german = v.de, english = v.en, example = v.example, stage = 0,
                        dueDate = today.plusDays(rules.srs_intervals_days.first().toLong()).toString(),
                        lastReviewedAt = null, sourceScenarioId = s.id, createdAt = now, updatedAt = now, deleted = false, dirty = true,
                    )
                }
                val existing = db.vocab().getMany(words.map { it.id }).filter { !it.deleted }.map { it.id }.toSet()
                val fresh = words.filter { it.id !in existing }
                if (fresh.isNotEmpty()) db.vocab().upsert(fresh)
                added += fresh.map { it.german }
            }
        }
        missions.completeTask(today.toString(), TaskKinds.GERMAN)
        sync.syncSoon()
        return FinishResult(correct, s.userTurns, added)
    }
}
