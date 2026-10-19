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
