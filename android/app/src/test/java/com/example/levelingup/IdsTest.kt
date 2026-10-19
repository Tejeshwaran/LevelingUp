// Checks the phone makes the same fixed ids as the server (shared/test-vectors/ids.json).
package com.example.levelingup

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test

class IdsTest {
    private val v = Json.parseToJsonElement(sharedFile("test-vectors/ids.json")).jsonObject
    private val user = v.getValue("user_id").jsonPrimitive.content

    private fun cases(name: String): List<Map<String, String>> =
        v.getValue(name).jsonArray.map { c -> c.jsonObject.mapValues { (_, x) -> x.jsonPrimitive.content } }

    @Test
    fun missionDays() = cases("mission_days").forEach {
        assertThat(ids.missionDay(user, it.getValue("date"))).isEqualTo(it.getValue("id"))
    }

    @Test
    fun tasks() = cases("tasks").forEach {
        assertThat(ids.task(user, it.getValue("date"), it.getValue("kind"))).isEqualTo(it.getValue("id"))
    }

    @Test
    fun xpEvents() = cases("xp_events").forEach {
        assertThat(ids.xpEvent(user, it.getValue("date"), it.getValue("reason"))).isEqualTo(it.getValue("id"))
    }

    @Test
    fun vocabularyIgnoresCaseAndSpaces() = cases("vocabulary").forEach {
        assertThat(ids.vocab(user, it.getValue("german"))).isEqualTo(it.getValue("id"))
    }
}
