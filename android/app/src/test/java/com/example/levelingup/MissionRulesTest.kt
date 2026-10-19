// Mission rules: the shared "is it complete?" cases, the default list, picking the productive task, custom tasks.
package com.example.levelingup

import com.example.levelingup.data.db.TaskRow
import com.example.levelingup.domain.MissionRules
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test

class MissionRulesTest {
    private fun task(kind: String, required: Boolean = kind != "custom", done: Boolean = false, deleted: Boolean = false, sort: Int = 0) =
        TaskRow("id-$kind-$sort", "2026-10-19", kind, kind, required, done, if (done) 1L else null, sort, 1L, deleted)

    @Test
    fun sharedCompletionCases() {
        val cases = Json.parseToJsonElement(sharedFile("test-vectors/mission-complete.json")).jsonObject.getValue("cases").jsonArray
        assertThat(cases).isNotEmpty()
        cases.forEach { c ->
            val o = c.jsonObject
            val tasks = o.getValue("tasks").jsonArray.mapIndexed { i, t ->
                val a = t.jsonArray
                val deleted = if (a.size > 3) a[3].jsonPrimitive.boolean else false
                task(a[0].jsonPrimitive.content, a[1].jsonPrimitive.boolean, a[2].jsonPrimitive.boolean, deleted, i)
            }
            val name = o.getValue("name").jsonPrimitive.content
            val missing = o.getValue("missing").jsonArray.map { it.jsonPrimitive.content }
            assertWithMessage(name).that(rules.isComplete(tasks)).isEqualTo(o.getValue("complete").jsonPrimitive.boolean)
            assertWithMessage(name).that(rules.missingRequired(tasks)).isEqualTo(missing)
        }
    }

    @Test
    fun defaultMissionHasFiveRequiredTasksWithTheOldestTime() {
        val (day, tasks) = rules.defaultMission("u1", "2026-10-19")
        assertThat(tasks.map { it.kind }).containsExactly("qr", "water", "german", "vocab", "productive").inOrder()
        assertThat(tasks.all { it.required && !it.done && it.updatedAt == MissionRules.CREATED_AT }).isTrue()
        assertThat(day.productiveKind).isNull()
        assertThat(day.id).isEqualTo(ids.missionDay("u1", "2026-10-19"))
    }

    @Test
    fun tickingSetsAndClearsDoneTime() {
        val t = rules.setDone(task("water"), true, 500)
        assertThat(t.doneAt).isEqualTo(500)
        assertThat(t.updatedAt).isEqualTo(500)
        assertThat(rules.setDone(t, false, 600).doneAt).isNull()
        assertThat(rules.setDone(t, true, 999)).isSameInstanceAs(t)
    }

    @Test
    fun pickingAProductiveKindRenamesAndUnticksTheTask() {
        val (day, tasks) = rules.defaultMission("u1", "2026-10-19")
        val prod = rules.setDone(tasks.first { it.kind == "productive" }, true, 10)
        val (newDay, newTask) = rules.chooseProductive(day, prod, "job_application", 20)!!
        assertThat(newDay.productiveKind).isEqualTo("job_application")
        assertThat(newTask.title).isEqualTo("Send a job application")
        assertThat(newTask.done).isFalse()
        assertThat(rules.chooseProductive(newDay, newTask, "job_application", 30)).isNull() // same pick: no change
        assertThat(rules.chooseProductive(newDay, newTask, "astrology", 30)).isNull() // unknown kind
    }

    @Test
    fun customTasksAreOptionalAndDeletable() {
        val existing = rules.defaultMission("u1", "2026-10-19").second
        val c = rules.newCustom("  Call mum ", "2026-10-19", existing, 10)!!
        assertThat(c.title).isEqualTo("Call mum")
        assertThat(c.required).isFalse()
        assertThat(c.sortOrder).isEqualTo(5)
        assertThat(rules.newCustom("   ", "2026-10-19", existing, 10)).isNull()
        assertThat(rules.delete(c, 20)!!.deleted).isTrue()
        assertThat(rules.delete(existing.first(), 20)).isNull() // required tasks can't be deleted
    }

    @Test
    fun completedAtFollowsTheTasks() {
        val (day, tasks) = rules.defaultMission("u1", "2026-10-19")
        val allDone = tasks.map { rules.setDone(it, true, 5) }
        val done = rules.updateCompletion(day, allDone, 100)!!
        assertThat(done.completedAt).isEqualTo(100)
        assertThat(rules.updateCompletion(done, allDone, 200)).isNull() // already right
        assertThat(rules.updateCompletion(done, tasks, 300)!!.completedAt).isNull()
    }
}
