// XP, levels and streaks: the shared cases (same file the server and the PC check), so the numbers match everywhere.
package com.example.levelingup

import com.example.levelingup.data.db.TaskRow
import com.example.levelingup.domain.Level
import com.example.levelingup.domain.SharedConfig
import com.example.levelingup.domain.Streaks
import com.example.levelingup.domain.XpRules
import com.example.levelingup.domain.XpSummary
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import java.time.LocalDate

class XpRulesTest {
    private val xp = XpRules(SharedConfig.rules(sharedFile("rules.json")), rules)
    private val v = Json.parseToJsonElement(sharedFile("test-vectors/xp.json")).jsonObject

    private fun cases(key: String) = v.getValue(key).jsonArray.map { it.jsonObject }
    private fun JsonObject.str(k: String) = getValue(k).jsonPrimitive.content
    private fun JsonObject.num(k: String) = getValue(k).jsonPrimitive.int

    private fun tasks(rows: JsonArray, date: String = "2026-10-20") = rows.mapIndexed { i, r ->
        val a = r.jsonArray
        val done = a[2].jsonPrimitive.boolean
        TaskRow("id-$date-$i", date, a[0].jsonPrimitive.content, "t", a[1].jsonPrimitive.boolean, done, if (done) 1L else null, i, 1L,
            if (a.size > 3) a[3].jsonPrimitive.boolean else false)
    }

    @Test
    fun dayXp() = cases("day_xp").forEach { c ->
        assertWithMessage(c.str("name")).that(xp.dayXp(tasks(c.getValue("tasks").jsonArray))).isEqualTo(c.num("xp"))
    }

    @Test
    fun levels() {
        assertThat(cases("levels")).isNotEmpty()
        cases("levels").forEach { c ->
            assertWithMessage("${c.num("total")} XP").that(xp.levelFor(c.num("total"))).isEqualTo(Level(c.num("level"), c.num("into"), c.num("next")))
        }
    }

    @Test
    fun streaks() = cases("streaks").forEach { c ->
        val days = c.getValue("complete").jsonArray.map { LocalDate.parse(it.jsonPrimitive.content) }
        assertWithMessage(c.str("name")).that(xp.streaks(days, LocalDate.parse(c.str("today")))).isEqualTo(Streaks(c.num("current"), c.num("best")))
    }

    @Test
    fun summary() = cases("summary").forEach { c ->
        val all = c.getValue("days").jsonObject.flatMap { (date, rows) -> tasks(rows.jsonArray, date) }
        assertWithMessage(c.str("name")).that(xp.summary(all, LocalDate.parse(c.str("today"))))
            .isEqualTo(XpSummary(c.num("total"), c.num("today_xp"), c.num("level"), c.num("into"), c.num("next"), c.num("current"), c.num("best")))
    }
}
