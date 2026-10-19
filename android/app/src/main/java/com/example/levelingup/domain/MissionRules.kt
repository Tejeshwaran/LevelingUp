// Morning mission rules with no Android code: the default list, ticking, the productive pick, custom tasks, "complete?".
package com.example.levelingup.domain

import com.example.levelingup.data.db.MissionDayRow
import com.example.levelingup.data.db.TaskRow
import java.util.UUID

object TaskKinds {
    const val QR = "qr"
    const val WATER = "water"
    const val GERMAN = "german"
    const val VOCAB = "vocab"
    const val PRODUCTIVE = "productive"
    const val CUSTOM = "custom"

    /** Ticked by the app itself (scan, finished scenario, finished review), not by tapping. */
    val AUTOMATIC = setOf(QR, GERMAN, VOCAB)
}

class MissionRules(private val config: MissionConfig, private val ids: Ids) {
    val requiredKinds: List<String> = config.tasks.filter { it.required }.map { it.kind }
    val productiveKinds: List<ProductiveKind> = config.productive_kinds

    fun dayId(userId: String, date: String): String = ids.missionDay(userId, date)

    /** The day and its 5 tasks. They get the oldest time, so a late copy never beats a real tick. */
    fun defaultMission(userId: String, date: String): Pair<MissionDayRow, List<TaskRow>> {
        val day = MissionDayRow(ids.missionDay(userId, date), date, null, null, CREATED_AT, false)
        val tasks = config.tasks.map {
            TaskRow(ids.task(userId, date, it.kind), date, it.kind, it.title, it.required, false, null, it.sort_order, CREATED_AT, false)
        }
        return day to tasks
    }

    /** Required kinds not ticked yet. Custom tasks never count. */
    fun missingRequired(tasks: List<TaskRow>): List<String> =
        requiredKinds.filter { k -> tasks.none { it.kind == k && it.required && it.done && !it.deleted } }

    fun isComplete(tasks: List<TaskRow>): Boolean = missingRequired(tasks).isEmpty()

    fun setDone(task: TaskRow, done: Boolean, now: Long): TaskRow =
        if (task.done == done) task else task.copy(done = done, doneAt = if (done) now else null, updatedAt = now)

    /** Picking a productive kind renames the task; switching kinds unticks it. */
    fun chooseProductive(day: MissionDayRow, task: TaskRow, kind: String, now: Long): Pair<MissionDayRow, TaskRow>? {
        val pick = productiveKinds.firstOrNull { it.kind == kind } ?: return null
        if (day.productiveKind == kind) return null
        return day.copy(productiveKind = kind, updatedAt = now) to
            task.copy(title = pick.title, done = false, doneAt = null, updatedAt = now)
    }

    /** A task of your own, after everything else. Never required. Null if the title is blank. */
    fun newCustom(title: String, date: String, existing: List<TaskRow>, now: Long): TaskRow? {
        val clean = title.trim().take(MAX_TITLE)
        if (clean.isEmpty()) return null
        val sort = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        return TaskRow(UUID.randomUUID().toString(), date, TaskKinds.CUSTOM, clean, false, false, null, sort, now, false)
    }

    /** Only your own tasks can be deleted. */
    fun delete(task: TaskRow, now: Long): TaskRow? =
        if (task.kind == TaskKinds.CUSTOM) task.copy(deleted = true, updatedAt = now) else null

    fun visible(tasks: List<TaskRow>): List<TaskRow> = tasks.filter { !it.deleted }.sortedWith(compareBy({ it.sortOrder }, { it.title }))

    /** Keeps day.completedAt in step with the tasks. Returns null when nothing changes. */
    fun updateCompletion(day: MissionDayRow, tasks: List<TaskRow>, now: Long): MissionDayRow? {
        val complete = isComplete(tasks)
        return when {
            complete && day.completedAt == null -> day.copy(completedAt = now, updatedAt = now)
            !complete && day.completedAt != null -> day.copy(completedAt = null, updatedAt = now)
            else -> null
        }
    }

    companion object {
        const val CREATED_AT = 1L
        const val MAX_TITLE = 500
    }
}
