// The seven synced tables. Each class is both a Room row (phone cache) and the JSON the server sends and receives.
// "dirty" = changed on this phone and not yet on the server; it is never sent over the network.
@file:Suppress("PropertyName")

package com.example.levelingup.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** What sync needs from every row. */
interface Syncable<T> {
    val id: String
    val updatedAt: Long
    val dirty: Boolean
    fun clean(): T
}

@Serializable
@Entity(tableName = "mission_days", indices = [Index("date")])
data class MissionDayRow(
    @PrimaryKey override val id: String,
    val date: String,
    @SerialName("productive_kind") val productiveKind: String?,
    @SerialName("completed_at") val completedAt: Long?,
    @SerialName("updated_at") override val updatedAt: Long,
    val deleted: Boolean,
    @Transient override val dirty: Boolean = false,
) : Syncable<MissionDayRow> {
    override fun clean() = copy(dirty = false)
}

@Serializable
@Entity(tableName = "task_completions", indices = [Index("date")])
data class TaskRow(
    @PrimaryKey override val id: String,
    val date: String,
    /** qr, water, german, vocab, productive, custom */
    val kind: String,
    val title: String,
    val required: Boolean,
    val done: Boolean,
    @SerialName("done_at") val doneAt: Long?,
    @SerialName("sort_order") val sortOrder: Int,
    @SerialName("updated_at") override val updatedAt: Long,
    val deleted: Boolean,
    @Transient override val dirty: Boolean = false,
) : Syncable<TaskRow> {
    override fun clean() = copy(dirty = false)
}

@Serializable
@Entity(tableName = "scenario_progress", indices = [Index("date")])
data class ScenarioProgressRow(
    @PrimaryKey override val id: String,
    @SerialName("scenario_id") val scenarioId: String,
    @SerialName("pack_version") val packVersion: Int,
    val date: String,
    @SerialName("started_at") val startedAt: Long,
    @SerialName("finished_at") val finishedAt: Long?,
    val correct: Int,
    val total: Int,
    @SerialName("updated_at") override val updatedAt: Long,
    val deleted: Boolean,
    @Transient override val dirty: Boolean = false,
) : Syncable<ScenarioProgressRow> {
    override fun clean() = copy(dirty = false)
}

@Serializable
@Entity(tableName = "vocabulary_items", indices = [Index("dueDate")])
data class VocabRow(
    @PrimaryKey override val id: String,
    val german: String,
    val english: String,
    val example: String,
    val stage: Int,
    @SerialName("due_date") val dueDate: String,
    @SerialName("last_reviewed_at") val lastReviewedAt: Long?,
    @SerialName("source_scenario_id") val sourceScenarioId: String?,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") override val updatedAt: Long,
    val deleted: Boolean,
    @Transient override val dirty: Boolean = false,
) : Syncable<VocabRow> {
    override fun clean() = copy(dirty = false)
}

@Serializable
@Entity(tableName = "review_logs", indices = [Index("date")])
data class ReviewLogRow(
    @PrimaryKey override val id: String,
    @SerialName("vocab_id") val vocabId: String,
    val date: String,
    @SerialName("reviewed_at") val reviewedAt: Long,
    val correct: Boolean,
    @SerialName("updated_at") override val updatedAt: Long,
    val deleted: Boolean,
    @Transient override val dirty: Boolean = false,
) : Syncable<ReviewLogRow> {
    override fun clean() = copy(dirty = false)
}

@Serializable
@Entity(tableName = "lock_events", indices = [Index("date")])
data class LockEventRow(
    @PrimaryKey override val id: String,
    val date: String,
    /** lock_on, alarm_stopped, unlocked, emergency_exit */
    val type: String,
    val at: Long,
    val detail: String,
    @SerialName("updated_at") override val updatedAt: Long,
    val deleted: Boolean,
    @Transient override val dirty: Boolean = false,
) : Syncable<LockEventRow> {
    override fun clean() = copy(dirty = false)
}

@Serializable
@Entity(tableName = "xp_events", indices = [Index("date")])
data class XpEventRow(
    @PrimaryKey override val id: String,
    val date: String,
    val reason: String,
    val xp: Int,
    @SerialName("updated_at") override val updatedAt: Long,
    val deleted: Boolean,
    @Transient override val dirty: Boolean = false,
) : Syncable<XpEventRow> {
    override fun clean() = copy(dirty = false)
}
