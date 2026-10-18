// Checks the app picks the same topic of the day as the server (shared test vectors).
package com.tejesh.growup

import com.google.common.truth.Truth.assertThat
import com.tejesh.growup.domain.Topics
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Test

@Serializable
private data class TopicCase(val date: String, val topic_id: String)

@Serializable
private data class TopicVectors(val cases: List<TopicCase>)

class TopicsTest {
    private val topics = Topics(sharedFile("topics.json"))

    @Test
    fun matchesSharedVectors() {
        val v = Json { ignoreUnknownKeys = true }.decodeFromString<TopicVectors>(sharedFile("test-vectors/topics.json"))
        assertThat(v.cases).isNotEmpty()
        v.cases.forEach { assertThat(topics.forDate(it.date).id).isEqualTo(it.topic_id) }
    }

    @Test
    fun unknownIdFallsBackToFirstTopic() {
        assertThat(topics.byId("nope")).isEqualTo(topics.all.first())
    }
}
