// Tests the to-do rules: ticking, adding, deleting, counting what is left.
package com.tejesh.growup

import com.google.common.truth.Truth.assertThat
import com.tejesh.growup.domain.Todo
import com.tejesh.growup.domain.TodoKind
import com.tejesh.growup.domain.TodoRules
import org.junit.Test

class TodoRulesTest {
    private fun todo(kind: TodoKind = TodoKind.CUSTOM, done: Boolean = false, sort: Int = 0, deleted: Boolean = false) =
        Todo("id-$kind-$sort", "2026-10-18", kind, "t$sort", done, if (done) 1L else null, sort, 1L, deleted)

    @Test
    fun tickingSetsDoneTimeAndBumpsUpdatedAt() {
        val t = TodoRules.setDone(todo(), true, now = 500)
        assertThat(t.done).isTrue()
        assertThat(t.doneAt).isEqualTo(500)
        assertThat(t.updatedAt).isEqualTo(500)
    }

    @Test
    fun untickingClearsDoneTime() {
        val t = TodoRules.setDone(todo(done = true), false, now = 600)
        assertThat(t.done).isFalse()
        assertThat(t.doneAt).isNull()
    }

    @Test
    fun tickingAnAlreadyDoneTaskChangesNothing() {
        val before = todo(done = true)
        assertThat(TodoRules.setDone(before, true, now = 999)).isSameInstanceAs(before)
    }

    @Test
    fun newCustomTaskGoesLastAndIgnoresBlankTitles() {
        val existing = listOf(todo(TodoKind.WATER, sort = 0), todo(TodoKind.GERMAN, sort = 1), todo(TodoKind.VOCAB, sort = 2))
        val t = TodoRules.newCustom("  Call mum  ", "2026-10-18", existing, now = 10)!!
        assertThat(t.title).isEqualTo("Call mum")
        assertThat(t.sortOrder).isEqualTo(3)
        assertThat(t.kind).isEqualTo(TodoKind.CUSTOM)
        assertThat(TodoRules.newCustom("   ", "2026-10-18", existing, now = 10)).isNull()
    }

    @Test
    fun onlyCustomTasksCanBeDeleted() {
        assertThat(TodoRules.delete(todo(TodoKind.WATER), now = 5)).isNull()
        assertThat(TodoRules.delete(todo(TodoKind.CUSTOM), now = 5)!!.deleted).isTrue()
    }

    @Test
    fun remainingIgnoresDoneAndDeleted() {
        val list = listOf(todo(sort = 0), todo(done = true, sort = 1), todo(deleted = true, sort = 2), todo(sort = 3))
        assertThat(TodoRules.remaining(list)).isEqualTo(2)
        assertThat(TodoRules.allDone(list)).isFalse()
        assertThat(TodoRules.allDone(listOf(todo(done = true), todo(deleted = true, sort = 1)))).isTrue()
        assertThat(TodoRules.allDone(emptyList())).isFalse()
    }

    @Test
    fun visibleHidesDeletedAndSortsByOrder() {
        val list = listOf(todo(sort = 2), todo(deleted = true, sort = 1), todo(sort = 0))
        assertThat(TodoRules.visible(list).map { it.sortOrder }).containsExactly(0, 2).inOrder()
    }
}
