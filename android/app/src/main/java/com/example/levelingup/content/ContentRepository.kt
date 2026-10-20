// The German scenarios the app uses: a downloaded pack saved on the phone, or else the pack built into the app
// (shared/content, so it works offline from day one). A saved pack is dropped when the app itself was updated with
// other built-in scenarios; the next update check then offers the server's newest pack again if it differs.
package com.example.levelingup.content

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContentRepository @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val file = File(context.filesDir, "content-pack.json")

    @Serializable
    private data class SavedPack(
        val version: Int,
        val sha256: String,
        val scenarios: List<Scenario>,
        val topics: List<TopicInfo>,
        /** The built-in fingerprint when this pack was saved. */
        @SerialName("builtin_sha256") val builtinSha256: String,
    )

    /** The pack inside the app. */
    val builtin: ContentPack by lazy {
        val files = context.assets.list(SCENARIO_DIR).orEmpty().filter { it.endsWith(".json") }.sorted()
        val scenarios = files.mapNotNull { f -> runCatching { json.decodeFromString<Scenario>(read("$SCENARIO_DIR/$f")) }.getOrNull() }
        val topics = json.decodeFromString<TopicsFile>(read("content/topics.json")).topics
        ContentPack(0, json.decodeFromString<BuiltinManifest>(read("content/builtin-pack.json")).sha256, scenarios, topics)
    }

    private val state: MutableStateFlow<ContentPack> by lazy { MutableStateFlow(loadSaved() ?: builtin) }

    /** The scenarios in use now. A running scenario keeps its own copy (see encode/decode), so a new pack can't swap it. */
    val pack: StateFlow<ContentPack> get() = state

    /** Version of the content in use. 0 = the pack built into the app. */
    val packVersion: Int get() = state.value.version
    val scenarios: List<Scenario> get() = state.value.scenarios
    val topics: List<TopicInfo> get() = topicsFor(state.value)

    fun byId(id: String): Scenario? = scenarios.firstOrNull { it.id == id }

    fun topicName(id: String): TopicInfo? = topics.firstOrNull { it.id == id }

    /** Saves a downloaded pack and starts using it. Call off the main thread. */
    fun save(p: ContentPack) {
        if (p.sha256 == builtin.sha256) {
            file.delete() // same content as built in: nothing to keep
        } else {
            val tmp = File(file.path + ".tmp")
            tmp.writeText(json.encodeToString(SavedPack.serializer(), SavedPack(p.version, p.sha256, p.scenarios, p.topics, builtin.sha256)))
            tmp.renameTo(file)
        }
        state.value = p
    }

    private fun loadSaved(): ContentPack? = runCatching {
        if (!file.exists()) return null
        val s = json.decodeFromString(SavedPack.serializer(), file.readText())
        if (s.builtinSha256 != builtin.sha256 || s.scenarios.isEmpty() || !s.scenarios.all { it.looksValid() }) return null
        ContentPack(s.version, s.sha256, s.scenarios, s.topics)
    }.getOrNull()

    /** The scenario exactly as stored, so a running scenario keeps its own copy (never swapped mid-way). */
    fun encode(s: Scenario): String = json.encodeToString(Scenario.serializer(), s)
    fun decode(text: String): Scenario = json.decodeFromString(Scenario.serializer(), text)

    private fun read(path: String) = context.assets.open(path).bufferedReader().use { it.readText() }

    companion object {
        private const val SCENARIO_DIR = "content/scenarios"

        /** Topics for every scenario: the pack's topics, plus a plain entry for any topic it doesn't name. */
        fun topicsFor(p: ContentPack): List<TopicInfo> {
            val known = p.topics.map { it.id }.toSet()
            return p.topics + p.scenarios.map { it.topic }.distinct().filter { it !in known }.map { TopicInfo(it, it, "") }
        }
    }
}
