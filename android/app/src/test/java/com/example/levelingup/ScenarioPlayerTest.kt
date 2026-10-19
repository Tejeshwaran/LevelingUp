// The app reads all shared scenario files, and the player rules walk through every one of them correctly.
package com.example.levelingup

import com.example.levelingup.content.Scenario
import com.example.levelingup.domain.Answer
import com.example.levelingup.domain.PlayerRules
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import org.junit.Test
import java.io.File
import java.time.LocalDate

class ScenarioPlayerTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val scenarios: List<Scenario> = File("../../shared/content/scenarios").listFiles { f -> f.name.endsWith(".json") }!!
        .sortedBy { it.name }.map { json.decodeFromString(Scenario.serializer(), it.readText()) }

    @Test
    fun allThirtyScenariosLoadInTheApp() {
        assertThat(scenarios).hasSize(30)
        scenarios.forEach { s ->
            s.turns.filter { it.isUser }.forEach { t ->
                assertThat(t.correct).isNotEmpty()
                assertThat(t.wrong).hasSize(2)
                assertThat(t.noteEn).isNotEmpty()
            }
            s.turns.filter { it.isPartner }.forEach { assertThat(it.de).isNotEmpty() }
        }
    }

    @Test
    fun optionsAreTheThreeAnswersInAStableShuffledOrder() {
        val s = scenarios.first()
        val i = s.turns.indexOfFirst { it.isUser }
        val t = s.turns[i]
        val opts = PlayerRules.options(s.id, i, t)
        assertThat(opts).containsExactlyElementsIn(listOf(t.correct!!) + t.wrong)
        assertThat(PlayerRules.options(s.id, i, t)).isEqualTo(opts) // same every time
        // Over all turns, the correct answer is not always in the same place.
        val positions = scenarios.flatMap { sc ->
            sc.turns.mapIndexedNotNull { idx, turn -> if (turn.isUser) PlayerRules.options(sc.id, idx, turn).indexOf(turn.correct) else null }
        }.toSet()
        assertThat(positions).containsExactly(0, 1, 2)
    }

    @Test
    fun walkingThroughEveryScenarioVisitsEveryUserTurnOnce() {
        scenarios.forEach { s ->
            val answers = mutableMapOf<Int, Answer>()
            var index = PlayerRules.nextUserTurn(s, 0)
            var steps = 0
            while (!PlayerRules.finished(s, index)) {
                val t = s.turns[index]
                assertThat(t.isUser).isTrue()
                answers[index] = Answer(t.correct!!, PlayerRules.isCorrect(t, t.correct!!))
                index = PlayerRules.nextUserTurn(s, index + 1)
                steps++
                check(steps <= s.turns.size)
            }
            assertThat(answers.size).isEqualTo(s.userTurns)
            assertThat(PlayerRules.score(answers)).isEqualTo(s.userTurns)
        }
    }

    @Test
    fun wrongOptionsAreMarkedWrong() {
        val s = scenarios.first()
        val t = s.turns.first { it.isUser }
        assertThat(PlayerRules.isCorrect(t, t.wrong[0])).isFalse()
        assertThat(PlayerRules.isCorrect(t, " ${t.correct} ")).isTrue()
    }

    @Test
    fun partnerLinesBeforeTheFirstQuestionAreRevealed() {
        val s = scenarios.first { it.turns.first().isPartner }
        assertThat(PlayerRules.partnerLinesBetween(s, 0)).containsExactly(0)
    }

    @Test
    fun suggestionPrefersUnfinishedScenariosAtTheChosenLevel() {
        val day = LocalDate.parse("2026-10-20")
        val s = PlayerRules.suggest(scenarios, emptySet(), "C1", day)!!
        assertThat(s.level).isEqualTo("C1")
        val allButOne = scenarios.filter { it.level == "C1" }.drop(1).map { it.id }.toSet()
        assertThat(PlayerRules.suggest(scenarios, allButOne, "C1", day)!!.id).isEqualTo(scenarios.filter { it.level == "C1" }.first().id)
        // Everything done: start over instead of suggesting nothing.
        assertThat(PlayerRules.suggest(scenarios, scenarios.map { it.id }.toSet(), null, day)).isNotNull()
    }

    @Test
    fun suggestionTopicChangesFromDayToDay() {
        val topics = (0L until 10L).map { PlayerRules.suggest(scenarios, emptySet(), null, LocalDate.parse("2026-10-20").plusDays(it))!!.topic }.toSet()
        assertThat(topics.size).isEqualTo(10)
    }
}
