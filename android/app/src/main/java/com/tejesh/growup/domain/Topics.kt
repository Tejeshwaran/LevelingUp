// Daily conversation topics from shared/topics.json. Same rotation as the server: epoch day mod count.
package com.tejesh.growup.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

@Serializable
data class Topic(val id: String, val de: String, val en: String, val scene: String)

@Serializable
private data class TopicsFile(val topics: List<Topic>)

class Topics(source: String) {
    val all: List<Topic> = Json { ignoreUnknownKeys = true }.decodeFromString<TopicsFile>(source).topics

    fun forDate(date: String): Topic = all[Math.floorMod(LocalDate.parse(date).toEpochDay(), all.size.toLong()).toInt()]

    fun byId(id: String): Topic = all.firstOrNull { it.id == id } ?: all.first()
}
