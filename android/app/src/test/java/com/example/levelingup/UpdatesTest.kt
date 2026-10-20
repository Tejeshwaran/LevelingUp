// Update rules on the phone: the shared version cases, and reading a content pack the way the server sends it.
package com.example.levelingup

import com.example.levelingup.content.BuiltinManifest
import com.example.levelingup.content.ContentPack
import com.example.levelingup.content.ContentRepository
import com.example.levelingup.content.Scenario
import com.example.levelingup.content.TopicInfo
import com.example.levelingup.content.looksValid
import com.example.levelingup.data.remote.ContentResponse
import com.example.levelingup.domain.Versions
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import java.io.File

class UpdatesTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val v = Json.parseToJsonElement(sharedFile("test-vectors/versions.json")).jsonObject
    private val scenarios = File("../../shared/content/scenarios").listFiles { f -> f.name.endsWith(".json") }!!
        .sortedBy { it.name }.map { json.decodeFromString(Scenario.serializer(), it.readText()) }

    @Test
    fun compareVersions() = v.getValue("compare").jsonArray.map { it.jsonObject }.forEach { c ->
        val a = c.getValue("a").jsonPrimitive.content
        val b = c.getValue("b").jsonPrimitive.content
        assertWithMessage("$a vs $b").that(Versions.compare(a, b)).isEqualTo(c.getValue("result").jsonPrimitive.int)
    }

    @Test
    fun updateOfferedOrRequired() = v.getValue("update").jsonArray.map { it.jsonObject }.forEach { c ->
        val s = Versions.updateState(c.getValue("current").jsonPrimitive.content, c.getValue("latest").jsonPrimitive.content, c.getValue("min").jsonPrimitive.content)
        assertWithMessage(c.getValue("name").jsonPrimitive.content)
            .that(s).isEqualTo(Versions.UpdateState(c.getValue("available").jsonPrimitive.boolean, c.getValue("required").jsonPrimitive.boolean))
    }

    @Test
    fun debugVersionNamesStillCompare() = assertThat(Versions.compare("0.1.0-debug", "0.1.0")).isEqualTo(0)

    @Test
    fun theBuiltInFingerprintIsThere() {
        val m = json.decodeFromString<BuiltinManifest>(sharedFile("content/builtin-pack.json"))
        assertThat(m.sha256).matches("[0-9a-f]{64}")
        assertThat(m.scenarios).isEqualTo(scenarios.size)
    }

    @Test
    fun aServerPackIsReadAndChecked() {
        // The server sends the scenarios plus fields the phone doesn't use; both must be fine.
        val body = """{"up_to_date":false,"version":3,"created_at":1,"sha256":"${"a".repeat(64)}","count":1,
            "topics":[{"id":"baeckerei","de":"Bäckerei","en":"Bakery"}],
            "scenarios":[${File("../../shared/content/scenarios/baeckerei-01.json").readText()}]}"""
        val r = json.decodeFromString<ContentResponse>(body)
        assertThat(r.upToDate).isFalse()
        assertThat(r.scenarios!!.single().looksValid()).isTrue()
        assertThat(json.decodeFromString<ContentResponse>("""{"up_to_date":true,"version":3,"sha256":"x"}""").scenarios).isNull()
    }

    @Test
    fun brokenScenariosAreRejected() {
        val s = scenarios.first()
        assertThat(scenarios.all { it.looksValid() }).isTrue()
        assertThat(s.copy(level = "A1").looksValid()).isFalse()
        assertThat(s.copy(turns = emptyList()).looksValid()).isFalse()
        val userTurn = s.turns.first { it.isUser }
        assertThat(s.copy(turns = listOf(userTurn.copy(wrong = listOf("x")))).looksValid()).isFalse()
    }

    @Test
    fun scenariosWithAnUnknownTopicStillShow() {
        val s = scenarios.first().copy(topic = "neu")
        val topics = ContentRepository.topicsFor(ContentPack(3, "x", listOf(s), listOf(TopicInfo("baeckerei", "Bäckerei", "Bakery"))))
        assertThat(topics.map { it.id }).containsExactly("baeckerei", "neu").inOrder()
    }
}
