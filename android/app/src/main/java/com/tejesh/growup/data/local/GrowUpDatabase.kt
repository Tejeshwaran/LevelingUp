// The phone's local database. Later milestones add vocabulary, conversations and messages.
package com.tejesh.growup.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [TodoEntity::class], version = 1, exportSchema = true)
abstract class GrowUpDatabase : RoomDatabase() {
    abstract fun todos(): TodoDao
}
