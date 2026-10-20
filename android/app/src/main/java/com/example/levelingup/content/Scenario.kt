// The scenario format (same as shared/content/scenarios/*.json and the server's validator).
@file:Suppress("PropertyName")

package com.example.levelingup.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Partner(val name: String, val role: String)

@Serializable
data class VocabItem(val de: String, val en: String, val example: String)

/** One turn: a line from the other person ("partner") or your choice of three ("user"). */
@Serializable
data class Turn(
    val type: String,
    // partner turn
    val de: String? = null,
    val en: String? = null,
    // user turn
    val correct: String? = null,
    val wrong: List<String> = emptyList(),
    @SerialName("note_en") val noteEn: String? = null,
) {
    val isPartner: Boolean get() = type == "partner"
    val isUser: Boolean get() = type == "user"
}

@Serializable
data class Scenario(
    val id: String,
    val status: String,
    val topic: String,
    val title: String,
    val level: String,
    @SerialName("goal_en") val goalEn: String,
    val partner: Partner,
    val vocabulary: List<VocabItem>,
    val turns: List<Turn>,
) {
    val userTurns: Int get() = turns.count { it.isUser }
}

@Serializable
data class TopicInfo(val id: String, val de: String, val en: String)

@Serializable
data class TopicsFile(val topics: List<TopicInfo>)

/** A whole set of scenarios. version 0 = the one built into the app. sha256 = its fingerprint (same as the server's). */
@Serializable
data class ContentPack(val version: Int, val sha256: String, val scenarios: List<Scenario>, val topics: List<TopicInfo>)

/** shared/content/builtin-pack.json: the fingerprint of the built-in scenarios, made by the server's validator. */
@Serializable
data class BuiltinManifest(val sha256: String, val scenarios: Int)

/** A light shape check for scenarios from the server (the server checked them fully when publishing). */
fun Scenario.looksValid(): Boolean =
    id.isNotBlank() && title.isNotBlank() && topic.isNotBlank() && (level == "B2" || level == "C1") && turns.isNotEmpty() &&
        turns.all { (it.isPartner && !it.de.isNullOrBlank()) || (it.isUser && !it.correct.isNullOrBlank() && it.wrong.size == 2) }
