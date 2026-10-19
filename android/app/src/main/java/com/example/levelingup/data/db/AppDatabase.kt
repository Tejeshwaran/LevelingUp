// The phone's local database: the offline copy of everything. The lock and alarm decide from this, never from the server.
package com.example.levelingup.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Database(
    entities = [
        MissionDayRow::class, TaskRow::class, ScenarioProgressRow::class, VocabRow::class,
        ReviewLogRow::class, LockEventRow::class, XpEventRow::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun missionDays(): MissionDayDao
    abstract fun tasks(): TaskDao
    abstract fun scenarioProgress(): ScenarioProgressDao
    abstract fun vocab(): VocabDao
    abstract fun reviewLogs(): ReviewLogDao
    abstract fun lockEvents(): LockEventDao
    abstract fun xpEvents(): XpEventDao

    /** Removes everything cached on the phone (log out, or another account logs in). */
    suspend fun clearAll() = withContext(Dispatchers.IO) { clearAllTables() }
}
