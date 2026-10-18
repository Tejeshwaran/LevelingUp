// Checks the phone makes the same default to-do IDs as the server (shared test vectors).
package com.tejesh.growup

import com.google.common.truth.Truth.assertThat
import com.tejesh.growup.domain.DefaultTodos
import com.tejesh.growup.domain.TodoKind
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Test
import java.io.File

@Serializable
private data class Vectors(val cases: List<Case>)

@Serializable
private data class Case(val user_id: String, val date: String, val kind: String, val id: String)

/** Unit tests run from android/app, so /shared is two folders up. */
internal fun sharedFile(path: String) = File("../../shared/$path").readText()

class DefaultTodosTest {
    private val defaults = DefaultTodos(sharedFile("default-todos.json"))

    @Test
    fun idsMatchSharedVectors() {
        val v = Json { ignoreUnknownKeys = true }.decodeFromString<Vectors>(sharedFile("test-vectors/default-todo-ids.json"))
        assertThat(v.cases).isNotEmpty()
        v.cases.forEach { assertThat(defaults.idFor(it.user_id, it.date, it.kind)).isEqualTo(it.id) }
    }

    @Test
    fun makesWaterGermanVocabInOrder() {
        val items = defaults.forDay("u1", "2026-10-18")
        assertThat(items.map { it.kind }).containsExactly(TodoKind.WATER, TodoKind.GERMAN, TodoKind.VOCAB).inOrder()
        assertThat(items.none { it.done || it.deleted }).isTrue()
    }

    @Test
    fun defaultsUseTheOldestTimeSoTheyNeverBeatARealTick() {
        assertThat(defaults.forDay("u1", "2026-10-18").map { it.updatedAt }.toSet()).containsExactly(DefaultTodos.CREATED_AT)
    }

    @Test
    fun aNewDayGetsNewIds() {
        val today = defaults.forDay("u1", "2026-10-18").map { it.id }
        val tomorrow = defaults.forDay("u1", "2026-10-19").map { it.id }
        assertThat(today.intersect(tomorrow.toSet())).isEmpty()
    }
}
