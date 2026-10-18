// Tests the phone's last-write-wins merge of records coming from the server.
package com.tejesh.growup

import com.google.common.truth.Truth.assertThat
import com.tejesh.growup.data.local.TodoEntity
import com.tejesh.growup.data.remote.TodoDto
import com.tejesh.growup.sync.SyncMerge
import com.tejesh.growup.sync.mergeIncoming
import org.junit.Test

class SyncMergeTest {
    private fun local(id: String, updatedAt: Long, dirty: Boolean = true) =
        TodoEntity(id, "2026-10-18", "custom", "local", false, null, 0, updatedAt, false, dirty)

    private fun incoming(id: String, updatedAt: Long, title: String = "server") =
        TodoDto(id, "2026-10-18", "custom", title, true, updatedAt, 0, updatedAt, false)

    @Test
    fun rule() {
        assertThat(SyncMerge.takeIncoming(null, 1)).isTrue()
        assertThat(SyncMerge.takeIncoming(1, 2)).isTrue()
        assertThat(SyncMerge.takeIncoming(2, 2)).isTrue() // tie: server's choice wins on both sides
        assertThat(SyncMerge.takeIncoming(3, 2)).isFalse()
    }

    @Test
    fun newRecordsAreAddedAndMarkedClean() {
        val out = mergeIncoming(emptyMap(), listOf(incoming("a", 10)))
        assertThat(out).hasSize(1)
        assertThat(out[0].dirty).isFalse()
        assertThat(out[0].title).isEqualTo("server")
    }

    @Test
    fun theEchoOfOurOwnPushClearsDirty() {
        val out = mergeIncoming(mapOf("a" to local("a", 10)), listOf(incoming("a", 10, title = "local")))
        assertThat(out.single().dirty).isFalse()
    }

    @Test
    fun aLocalEditMadeDuringSyncIsKept() {
        val out = mergeIncoming(mapOf("a" to local("a", 20)), listOf(incoming("a", 10)))
        assertThat(out).isEmpty() // stays dirty, goes up next time
    }

    @Test
    fun theServerWinnerReplacesAnOlderLocalCopy() {
        val out = mergeIncoming(mapOf("a" to local("a", 5)), listOf(incoming("a", 10)))
        assertThat(out.single().done).isTrue()
    }
}
