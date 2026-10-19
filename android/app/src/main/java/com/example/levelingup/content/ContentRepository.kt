// The German scenarios the app uses. Built into the app (shared/content), so they work offline from day one.
// (Milestone h adds downloading newer content packs and caching them.)
package com.example.levelingup.content

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContentRepository @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Version of the content the app is using. 0 = the pack built into the app. */
    val packVersion: Int = 0

    val topics: List<TopicInfo> by lazy {
        json.decodeFromString<TopicsFile>(read("content/topics.json")).topics
    }

    val scenarios: List<Scenario> by lazy {
        val files = context.assets.list(SCENARIO_DIR).orEmpty().filter { it.endsWith(".json") }.sorted()
        files.mapNotNull { f -> runCatching { json.decodeFromString<Scenario>(read("$SCENARIO_DIR/$f")) }.getOrNull() }
    }

    fun byId(id: String): Scenario? = scenarios.firstOrNull { it.id == id }

    fun topicName(id: String): TopicInfo? = topics.firstOrNull { it.id == id }

    /** The scenario exactly as stored, so a running scenario keeps its own copy (never swapped mid-way). */
    fun encode(s: Scenario): String = json.encodeToString(Scenario.serializer(), s)
    fun decode(text: String): Scenario = json.decodeFromString(Scenario.serializer(), text)

    private fun read(path: String) = context.assets.open(path).bufferedReader().use { it.readText() }

    private companion object {
        const val SCENARIO_DIR = "content/scenarios"
    }
}
