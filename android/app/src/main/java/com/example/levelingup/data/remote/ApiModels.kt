// JSON shapes sent to and received from the server. Field names match the server exactly.
package com.example.levelingup.data.remote

import com.example.levelingup.content.Scenario
import com.example.levelingup.content.TopicInfo
import com.example.levelingup.data.db.LockEventRow
import com.example.levelingup.data.db.MissionDayRow
import com.example.levelingup.data.db.ReviewLogRow
import com.example.levelingup.data.db.ScenarioProgressRow
import com.example.levelingup.data.db.TaskRow
import com.example.levelingup.data.db.VocabRow
import com.example.levelingup.data.db.XpEventRow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class Credentials(val email: String, val password: String)

@Serializable
data class UserDto(val id: String, val email: String, val settings: JsonObject = JsonObject(emptyMap()))

@Serializable
data class AuthResponse(val token: String, val user: UserDto)

@Serializable
data class ErrorResponse(val error: String = "unknown", val message: String? = null)

/** Changed records of every synced table. The table rows are the JSON shapes (see data/db/Rows.kt). */
@Serializable
data class SyncChanges(
    @SerialName("mission_days") val missionDays: List<MissionDayRow> = emptyList(),
    @SerialName("task_completions") val tasks: List<TaskRow> = emptyList(),
    @SerialName("scenario_progress") val scenarioProgress: List<ScenarioProgressRow> = emptyList(),
    @SerialName("vocabulary_items") val vocab: List<VocabRow> = emptyList(),
    @SerialName("review_logs") val reviewLogs: List<ReviewLogRow> = emptyList(),
    @SerialName("lock_events") val lockEvents: List<LockEventRow> = emptyList(),
    @SerialName("xp_events") val xpEvents: List<XpEventRow> = emptyList(),
) {
    val isEmpty: Boolean
        get() = missionDays.isEmpty() && tasks.isEmpty() && scenarioProgress.isEmpty() && vocab.isEmpty() &&
            reviewLogs.isEmpty() && lockEvents.isEmpty() && xpEvents.isEmpty()
}

@Serializable
data class SyncRequest(val since: Long, val changes: SyncChanges)

@Serializable
data class SyncResponse(val changes: SyncChanges, val cursor: Long, @SerialName("has_more") val hasMore: Boolean)

/** GET /content/latest: "up to date", or the newest pack (only version and count when asked with meta=1). */
@Serializable
data class ContentResponse(
    @SerialName("up_to_date") val upToDate: Boolean,
    val version: Int,
    val sha256: String = "",
    val count: Int = 0,
    val topics: List<TopicInfo>? = null,
    val scenarios: List<Scenario>? = null,
)

/** GET /app-version: the newest app version published for this platform. */
@Serializable
data class AppVersionResponse(
    val version: String,
    @SerialName("min_version") val minVersion: String,
    val changelog: String = "",
    @SerialName("download_url") val downloadUrl: String,
)
