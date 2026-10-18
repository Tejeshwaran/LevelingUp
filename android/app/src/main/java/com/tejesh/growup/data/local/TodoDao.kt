// Database queries for to-dos.
package com.tejesh.growup.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TodoDao {
    @Query("SELECT * FROM todo_items WHERE date = :date")
    fun observeDay(date: String): Flow<List<TodoEntity>>

    @Query("SELECT * FROM todo_items WHERE date = :date")
    suspend fun getDay(date: String): List<TodoEntity>

    @Query("SELECT * FROM todo_items WHERE id = :id")
    suspend fun get(id: String): TodoEntity?

    @Query("SELECT * FROM todo_items WHERE id IN (:ids)")
    suspend fun getMany(ids: List<String>): List<TodoEntity>

    @Query("SELECT * FROM todo_items WHERE dirty = 1")
    suspend fun dirty(): List<TodoEntity>

    @Query("SELECT COUNT(*) FROM todo_items WHERE dirty = 1")
    fun observeDirtyCount(): Flow<Int>

    @Upsert
    suspend fun upsert(items: List<TodoEntity>)

    @Query("DELETE FROM todo_items")
    suspend fun clear()
}
