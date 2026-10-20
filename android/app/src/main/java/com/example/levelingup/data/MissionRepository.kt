// The one place screens use for the morning mission. Every change is saved on the phone first, then a sync is queued.
package com.example.levelingup.data

import androidx.room.withTransaction
import com.example.levelingup.data.auth.SessionStore
import com.example.levelingup.data.db.AppDatabase
import com.example.levelingup.data.db.LockEventRow
import com.example.levelingup.data.db.MissionDayRow
import com.example.levelingup.data.db.TaskRow
import com.example.levelingup.di.Clock
import com.example.levelingup.domain.MissionRules
import com.example.levelingup.domain.TaskKinds
import com.example.levelingup.domain.XpRules
import com.example.levelingup.domain.XpSummary
import com.example.levelingup.sync.SyncScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class MissionState(val date: String, val day: MissionDayRow?, val tasks: List<TaskRow>, val missing: List<String>) {
    val complete: Boolean get() = tasks.isNotEmpty() && missing.isEmpty()
    val requiredDone: Int get() = tasks.count { it.required && it.done && !it.deleted }
    val requiredTotal: Int get() = tasks.count { it.required && !it.deleted }
}

@Singleton
class MissionRepository @Inject constructor(
    private val db: AppDatabase,
    private val rules: MissionRules,
    private val xp: XpRules,
    private val store: SessionStore,
    private val sync: SyncScheduler,
    private val clock: Clock,
) {
    fun today(): String = LocalDate.now().toString()

    fun observe(date: String): Flow<MissionState> =
        combine(db.missionDays().observe(date), db.tasks().observeDay(date)) { day, tasks ->
            val visible = rules.visible(tasks)
            MissionState(date, day, visible, rules.missingRequired(tasks))
        }

    /** Level, XP and streaks, counted from all ticked tasks. Same numbers as on the PC. */
    fun observeXp(date: String): Flow<XpSummary> = db.tasks().observeAll().map { xp.summary(it, LocalDate.parse(date)) }

    /** Makes sure the day and its 5 tasks exist. Safe to call often. Returns false when logged out. */
    suspend fun ensureMission(date: String): Boolean {
        val userId = store.lastUserId() ?: return false
        val (day, tasks) = rules.defaultMission(userId, date)
        db.withTransaction {
            if (db.missionDays().get(day.id) == null) db.missionDays().upsert(listOf(day.copy(dirty = true)))
            val existing = db.tasks().getDay(date).map { it.id }.toSet()
            val missing = tasks.filter { it.id !in existing }
            if (missing.isNotEmpty()) db.tasks().upsert(missing.map { it.copy(dirty = true) })
        }
        tickReviewIfNothingDue(date)
        return true
    }

    /** Task 4 ticks itself on a day with no words due (for example day 1). Otherwise the mission could never be complete. */
    private suspend fun tickReviewIfNothingDue(date: String) {
        if (db.vocab().dueCount(date) > 0) return
        val task = db.tasks().getDay(date).firstOrNull { it.kind == TaskKinds.VOCAB && !it.deleted } ?: return
        if (task.done) return
        change(date) { listOf(rules.setDone(task, true, clock.now())) }
    }

    /** Reads the task fresh from the database, so a stale copy on screen can't undo another change. */
    suspend fun setDone(task: TaskRow, done: Boolean) = change(task.date) {
        val fresh = db.tasks().getMany(listOf(task.id)).firstOrNull() ?: return@change emptyList()
        listOf(rules.setDone(fresh, done, clock.now()))
    }

    suspend fun chooseProductive(date: String, kind: String) = change(date) {
        val userId = store.lastUserId() ?: return@change emptyList()
        val day = db.missionDays().get(rules.dayId(userId, date)) ?: return@change emptyList()
        val task = db.tasks().getDay(date).firstOrNull { it.kind == TaskKinds.PRODUCTIVE } ?: return@change emptyList()
        val (newDay, newTask) = rules.chooseProductive(day, task, kind, clock.now()) ?: return@change emptyList()
        db.missionDays().upsert(listOf(newDay.copy(dirty = true)))
        listOf(newTask)
    }

    suspend fun addCustom(date: String, title: String) = change(date) {
        listOfNotNull(rules.newCustom(title, date, db.tasks().getDay(date), clock.now()))
    }

    suspend fun delete(task: TaskRow) = change(task.date) { listOfNotNull(rules.delete(task, clock.now())) }

    /** Ticks an automatic task (German practice, word review) when you finished the thing. */
    suspend fun completeTask(date: String, kind: String) {
        ensureMission(date)
        change(date) {
            val task = db.tasks().getDay(date).firstOrNull { it.kind == kind && !it.deleted } ?: return@change emptyList()
            listOf(rules.setDone(task, true, clock.now()))
        }
    }

    /** The wake-up QR code was scanned: tick task 1 and note it in the lock log. */
    suspend fun qrScanned(date: String = today()) {
        ensureMission(date)
        val now = clock.now()
        db.lockEvents().upsert(listOf(LockEventRow(UUID.randomUUID().toString(), date, "alarm_stopped", now, "qr", now, false, dirty = true)))
        change(date) {
            val qr = db.tasks().getDay(date).firstOrNull { it.kind == TaskKinds.QR } ?: return@change emptyList()
            listOf(rules.setDone(qr, true, now))
        }
    }

    /** Saves changed tasks, keeps the day's "completed at" right, then asks for a sync. */
    private suspend fun change(date: String, block: suspend () -> List<TaskRow>) {
        db.withTransaction {
            val changed = block()
            if (changed.isNotEmpty()) db.tasks().upsert(changed.map { it.copy(dirty = true) })
            val userId = store.lastUserId() ?: return@withTransaction
            val day = db.missionDays().get(rules.dayId(userId, date)) ?: return@withTransaction
            rules.updateCompletion(day, db.tasks().getDay(date), clock.now())?.let { db.missionDays().upsert(listOf(it.copy(dirty = true))) }
        }
        sync.syncSoon()
    }
}
