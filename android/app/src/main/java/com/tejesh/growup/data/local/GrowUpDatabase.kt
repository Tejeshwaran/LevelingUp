// The phone's local database. Version 2 added conversations, messages and vocabulary.
package com.tejesh.growup.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.withTransaction

@Database(
    entities = [TodoEntity::class, ConversationEntity::class, MessageEntity::class, VocabEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class GrowUpDatabase : RoomDatabase() {
    abstract fun todos(): TodoDao
    abstract fun chat(): ChatDao
    abstract fun vocab(): VocabDao

    /** Removes everything cached on the phone (used on log out or when another account logs in). */
    suspend fun clearAll() = withTransaction {
        todos().clear()
        chat().clearMessages()
        chat().clearConversations()
        vocab().clear()
    }
}
