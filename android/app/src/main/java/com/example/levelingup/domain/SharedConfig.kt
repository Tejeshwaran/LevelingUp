// Reads shared/rules.json and shared/mission.json (packed into the app as assets). Same files the server uses.
@file:Suppress("PropertyName")

package com.example.levelingup.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class Rules(
    val srs_intervals_days: List<Int>,
    val review_session_max: Int,
    val xp_per_required_task: Int,
    val xp_mission_bonus: Int,
    val xp_level_step: Int,
    val emergency_exits_per_day: Int,
    val default_wake_time: String,
    val default_min_unlock_time: String,
)

@Serializable
data class MissionTaskConfig(val kind: String, val title: String, val required: Boolean, val sort_order: Int)

@Serializable
data class ProductiveKind(val kind: String, val title: String)

@Serializable
data class MissionConfig(
    val id_namespace: String,
    val tasks: List<MissionTaskConfig>,
    val productive_kinds: List<ProductiveKind>,
)

object SharedConfig {
    private val json = Json { ignoreUnknownKeys = true }
    fun rules(text: String): Rules = json.decodeFromString(text)
    fun mission(text: String): MissionConfig = json.decodeFromString(text)
}
