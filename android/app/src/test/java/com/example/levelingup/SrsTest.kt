// Spaced repetition: the shared cases (same file the server checks), so phone and PC compute the same dates.
package com.example.levelingup

import com.example.levelingup.data.db.VocabRow
import com.example.levelingup.domain.SharedConfig
import com.example.levelingup.domain.Srs
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Test
import java.time.LocalDate

class SrsTest {
    private val config = SharedConfig.rules(sharedFile("rules.json"))
    private val srs = Srs(config.srs_intervals_days, config.review_session_max)
    private val v = Json.parseToJsonElement(sharedFile("test-vectors/srs.json")).jsonObject

    private fun cases(key: String) = v.getValue(key).jsonArray.map { it.jsonObject }
    private fun JsonObject.str(k: String) = getValue(k).jsonPrimitive.content
    private fun JsonObject.date(k: String) = LocalDate.parse(str(k))

    private fun word(id: String, due: String, createdAt: Long, deleted: Boolean) =
        VocabRow(id, "wort", "word", "", 0, due, null, null, createdAt, createdAt, deleted)

    @Test
    fun newWordsAreDueTheNextDay() = cases("new_word").forEach { c ->
        assertWithMessage(c.str("name")).that(srs.firstDue(c.date("today"))).isEqualTo(c.date("due"))
    }

    @Test
    fun reviewMovesTheWordToTheRightStageAndDate() {
        assertThat(cases("review")).isNotEmpty()
        cases("review").forEach { c ->
            val step = srs.review(c.getValue("stage").jsonPrimitive.int, c.getValue("correct").jsonPrimitive.boolean, c.date("today"))
            assertWithMessage(c.str("name")).that(step).isEqualTo(Srs.Step(c.getValue("stage_after").jsonPrimitive.int, c.date("due")))
        }
    }

    @Test
    fun sessionPicksTheRightWordsInOrder() = cases("session").forEach { c ->
        val words = c.getValue("words").jsonArray.map { w ->
            val a = w.jsonArray
            word(a[0].jsonPrimitive.content, a[1].jsonPrimitive.content, a[2].jsonPrimitive.long, a[3].jsonPrimitive.boolean)
        }
        val picked = srs.pickSession(words, c.date("today"), c.getValue("max").jsonPrimitive.int).map { it.id }
        assertWithMessage(c.str("name")).that(picked).isEqualTo(c.getValue("picked").jsonArray.map { it.jsonPrimitive.content })
    }

    @Test
    fun sessionSizeComesFromTheRules() = assertThat(srs.sessionMax).isEqualTo(10)
}
