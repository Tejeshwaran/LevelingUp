// Database queries for each table. Every table has the three queries sync needs: getMany, dirty, upsert.
package com.example.levelingup.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MissionDayDao {
    @Query("SELECT * FROM mission_days WHERE date = :date AND deleted = 0 LIMIT 1")
    fun observe(date: String): Flow<MissionDayRow?>

    @Query("SELECT * FROM mission_days WHERE id = :id")
    suspend fun get(id: String): MissionDayRow?

    @Query("SELECT * FROM mission_days WHERE id IN (:ids)") suspend fun getMany(ids: List<String>): List<MissionDayRow>
    @Query("SELECT * FROM mission_days WHERE dirty = 1") suspend fun dirty(): List<MissionDayRow>
    @Query("SELECT COUNT(*) FROM mission_days WHERE dirty = 1") fun observeDirty(): Flow<Int>
    @Upsert suspend fun upsert(items: List<MissionDayRow>)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM task_completions WHERE date = :date")
    fun observeDay(date: String): Flow<List<TaskRow>>

    @Query("SELECT * FROM task_completions WHERE date = :date")
    suspend fun getDay(date: String): List<TaskRow>

    /** Every task of every day: XP and streaks are counted from these. */
    @Query("SELECT * FROM task_completions")
    fun observeAll(): Flow<List<TaskRow>>

    @Query("SELECT * FROM task_completions WHERE id IN (:ids)") suspend fun getMany(ids: List<String>): List<TaskRow>
    @Query("SELECT * FROM task_completions WHERE dirty = 1") suspend fun dirty(): List<TaskRow>
    @Query("SELECT COUNT(*) FROM task_completions WHERE dirty = 1") fun observeDirty(): Flow<Int>
    @Upsert suspend fun upsert(items: List<TaskRow>)
}

@Dao
interface ScenarioProgressDao {
    @Query("SELECT DISTINCT scenarioId FROM scenario_progress WHERE finishedAt IS NOT NULL AND deleted = 0")
    fun observeFinished(): Flow<List<String>>

    @Query("SELECT * FROM scenario_progress WHERE id = :id")
    suspend fun get(id: String): ScenarioProgressRow?

    @Query("SELECT * FROM scenario_progress WHERE id IN (:ids)") suspend fun getMany(ids: List<String>): List<ScenarioProgressRow>
    @Query("SELECT * FROM scenario_progress WHERE dirty = 1") suspend fun dirty(): List<ScenarioProgressRow>
    @Upsert suspend fun upsert(items: List<ScenarioProgressRow>)
}

@Dao
interface VocabDao {
    /** "Due" means due today or earlier and not deleted (same as Srs.isDue). */
    @Query("SELECT * FROM vocabulary_items WHERE deleted = 0 AND dueDate <= :date")
    suspend fun due(date: String): List<VocabRow>

    @Query("SELECT COUNT(*) FROM vocabulary_items WHERE deleted = 0 AND dueDate <= :date")
    suspend fun dueCount(date: String): Int

    @Query("SELECT COUNT(*) FROM vocabulary_items WHERE deleted = 0 AND dueDate <= :date")
    fun observeDueCount(date: String): Flow<Int>

    @Query("SELECT * FROM vocabulary_items WHERE deleted = 0 ORDER BY dueDate, createdAt, id")
    fun observeAll(): Flow<List<VocabRow>>

    @Query("SELECT * FROM vocabulary_items WHERE deleted = 0")
    suspend fun all(): List<VocabRow>

    @Query("SELECT * FROM vocabulary_items WHERE id IN (:ids)") suspend fun getMany(ids: List<String>): List<VocabRow>
    @Query("SELECT * FROM vocabulary_items WHERE dirty = 1") suspend fun dirty(): List<VocabRow>
    @Upsert suspend fun upsert(items: List<VocabRow>)
}

@Dao
interface ReviewLogDao {
    @Query("SELECT * FROM review_logs WHERE id IN (:ids)") suspend fun getMany(ids: List<String>): List<ReviewLogRow>
    @Query("SELECT * FROM review_logs WHERE dirty = 1") suspend fun dirty(): List<ReviewLogRow>
    @Upsert suspend fun upsert(items: List<ReviewLogRow>)
}

@Dao
interface LockEventDao {
    @Query("SELECT * FROM lock_events WHERE date = :date AND deleted = 0 ORDER BY at")
    suspend fun forDay(date: String): List<LockEventRow>

    @Query("SELECT COUNT(*) FROM lock_events WHERE date = :date AND type = :type AND deleted = 0")
    fun observeCount(date: String, type: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM lock_events WHERE date = :date AND type = :type AND deleted = 0")
    suspend fun count(date: String, type: String): Int

    @Query("SELECT * FROM lock_events WHERE id IN (:ids)") suspend fun getMany(ids: List<String>): List<LockEventRow>
    @Query("SELECT * FROM lock_events WHERE dirty = 1") suspend fun dirty(): List<LockEventRow>
    @Upsert suspend fun upsert(items: List<LockEventRow>)
}

@Dao
interface XpEventDao {
    @Query("SELECT * FROM xp_events WHERE id IN (:ids)") suspend fun getMany(ids: List<String>): List<XpEventRow>
    @Query("SELECT * FROM xp_events WHERE dirty = 1") suspend fun dirty(): List<XpEventRow>
    @Upsert suspend fun upsert(items: List<XpEventRow>)
}
