// QR matching, QR value format, the sync merge rule, and the JSON shape of rows (snake_case, "dirty" never sent).
package com.example.levelingup

import com.example.levelingup.alarm.QrCheck
import com.example.levelingup.data.db.TaskRow
import com.example.levelingup.data.remote.SyncChanges
import com.example.levelingup.data.remote.SyncResponse
import com.example.levelingup.data.settings.SettingsStore
import com.example.levelingup.sync.SyncMerge
import com.example.levelingup.sync.mergeIncoming
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import org.junit.Test

class QrAndSyncTest {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = true; encodeDefaults = true }

    @Test
    fun qrMatching() {
        assertThat(QrCheck.matches("LEVELINGUP-ABC", "LEVELINGUP-ABC")).isTrue()
        assertThat(QrCheck.matches(" LEVELINGUP-ABC\n", "LEVELINGUP-ABC")).isTrue()
        assertThat(QrCheck.matches("levelingup-abc", "LEVELINGUP-ABC")).isFalse()
        assertThat(QrCheck.matches("https://shop.example/123", "LEVELINGUP-ABC")).isFalse()
        assertThat(QrCheck.matches("", "")).isFalse() // no code set yet: nothing matches
    }

    @Test
    fun newQrValuesLookRightAndDiffer() {
        val a = SettingsStore.newQrValue()
        assertThat(a).matches("LEVELINGUP-[A-Z2-9]{10}")
        assertThat(SettingsStore.newQrValue()).isNotEqualTo(a)
    }

    private fun task(id: String, updatedAt: Long, dirty: Boolean = false, done: Boolean = false) =
        TaskRow(id, "2026-10-19", "water", "Drink", true, done, null, 1, updatedAt, false, dirty)

    @Test
    fun mergeRule() {
        assertThat(SyncMerge.takeIncoming(null, 1)).isTrue()
        assertThat(SyncMerge.takeIncoming(1, 2)).isTrue()
        assertThat(SyncMerge.takeIncoming(2, 2)).isTrue() // tie: the server's choice wins on both sides
        assertThat(SyncMerge.takeIncoming(3, 2)).isFalse()
    }

    @Test
    fun mergeKeepsNewerLocalEditsAndCleansWhatItTakes() {
        val local = mapOf("a" to task("a", 20, dirty = true), "b" to task("b", 5, dirty = true))
        val out = mergeIncoming(local, listOf(task("a", 10, done = true), task("b", 10, done = true), task("c", 1)))
        assertThat(out.map { it.id }).containsExactly("b", "c")
        assertThat(out.none { it.dirty }).isTrue()
    }

    @Test
    fun rowsUseServerFieldNamesAndNeverSendDirty() {
        val text = json.encodeToString(TaskRow.serializer(), task("a", 7, dirty = true))
        assertThat(text).contains("\"updated_at\":7")
        assertThat(text).contains("\"sort_order\":1")
        assertThat(text).contains("\"done_at\":null")
        assertThat(text).doesNotContain("dirty")
    }

    @Test
    fun readsAServerReplyWithExtraFields() {
        val reply = """
            {"changes":{"task_completions":[{"id":"a","date":"2026-10-19","kind":"qr","title":"Scan","required":true,
            "done":true,"done_at":5,"sort_order":0,"updated_at":5,"deleted":false,"server_seq":42}],"mission_days":[],
            "scenario_progress":[],"vocabulary_items":[],"review_logs":[],"lock_events":[],"xp_events":[]},
            "cursor":42,"has_more":false}
        """.trimIndent()
        val r = json.decodeFromString(SyncResponse.serializer(), reply)
        assertThat(r.cursor).isEqualTo(42)
        assertThat(r.changes.tasks.single().done).isTrue()
        assertThat(r.changes.tasks.single().dirty).isFalse()
        assertThat(SyncChanges().isEmpty).isTrue()
    }
}
