// Scenario player state: walks through the turns, reads partner lines aloud, checks answers (tap or speech), finishes.
// The scenario is copied when the run starts, so new content can never swap it out half-way.
package com.example.levelingup.ui.player

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.levelingup.content.ContentRepository
import com.example.levelingup.content.Scenario
import com.example.levelingup.data.FinishResult
import com.example.levelingup.data.PracticeRepository
import com.example.levelingup.domain.Answer
import com.example.levelingup.domain.Match
import com.example.levelingup.domain.PlayerRules
import com.example.levelingup.domain.SpeechMatch
import com.example.levelingup.speech.GermanVoice
import com.example.levelingup.speech.SpeechInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class Phase { ASK, FEEDBACK, DONE }

data class SpeechState(
    val listening: Boolean = false,
    val heard: String? = null,
    val match: Match? = null,
    val error: String? = null,
)

data class PlayerUi(
    val scenario: Scenario? = null,
    /** The current turn: a user turn waiting for an answer, or the end. */
    val index: Int = 0,
    val phase: Phase = Phase.ASK,
    val answers: Map<Int, Answer> = emptyMap(),
    val speech: SpeechState = SpeechState(),
    val result: FinishResult? = null,
) {
    /** Turns shown in the dialogue so far (partner lines before the current turn, and answered user turns). */
    val shown: Int get() = if (phase == Phase.ASK) index else minOf(index + 1, scenario?.turns?.size ?: 0)
}

@HiltViewModel
class PlayerViewModel @Inject constructor(
    saved: SavedStateHandle,
    content: ContentRepository,
    private val practice: PracticeRepository,
    val voice: GermanVoice,
    val speechInput: SpeechInput,
) : ViewModel() {
    private val _state = MutableStateFlow(PlayerUi())
    val state: StateFlow<PlayerUi> = _state
    private var progressId: String? = null
    private var finishing = false

    init {
        // Keep the run's own copy of the scenario (survives screen rotation and process restarts).
        val snapshot = saved.get<String>(KEY_SNAPSHOT) ?: content.byId(saved.get<String>("scenarioId").orEmpty())?.let(content::encode)?.also { saved[KEY_SNAPSHOT] = it }
        val s = snapshot?.let(content::decode)
        if (s != null) {
            voice.warmUp()
            speechInput.check()
            val first = PlayerRules.nextUserTurn(s, 0)
            _state.value = PlayerUi(scenario = s, index = first)
            sayPartnerLines(s, 0)
            viewModelScope.launch { progressId = practice.start(s, content.packVersion) }
            if (first >= s.turns.size) finish()
        }
    }

    private fun sayPartnerLines(s: Scenario, from: Int) {
        PlayerRules.partnerLinesBetween(s, from).forEachIndexed { i, idx -> s.turns[idx].de?.let { voice.say(it, queue = i > 0) } }
    }

    fun repeat(index: Int) {
        val t = _state.value.scenario?.turns?.getOrNull(index) ?: return
        (t.de ?: t.correct)?.let { voice.say(it) }
    }

    fun options(): List<String> {
        val s = _state.value.scenario ?: return emptyList()
        val t = s.turns.getOrNull(_state.value.index)?.takeIf { it.isUser } ?: return emptyList()
        return PlayerRules.options(s.id, _state.value.index, t)
    }

    /** Tapped an option. */
    fun choose(option: String) = answer(option, bySpeech = false, overridden = false)

    private fun answer(chosen: String, bySpeech: Boolean, overridden: Boolean) {
        val st = _state.value
        val s = st.scenario ?: return
        if (st.phase != Phase.ASK) return
        val turn = s.turns[st.index]
        val correct = overridden || PlayerRules.isCorrect(turn, chosen)
        speechInput.cancel()
        _state.value = st.copy(
            phase = Phase.FEEDBACK,
            answers = st.answers + (st.index to Answer(chosen, correct, bySpeech, overridden)),
            speech = SpeechState(),
        )
        turn.correct?.let { voice.say(it) } // hear the right line once more
    }

    /** Mic: listen once and compare with the correct line. */
    fun listen() {
        val st = _state.value
        val s = st.scenario ?: return
        if (st.phase != Phase.ASK) return
        val correctLine = s.turns[st.index].correct ?: return
        voice.stop()
        _state.update { it.copy(speech = SpeechState(listening = true)) }
        speechInput.listen(
            onListening = { _state.update { it.copy(speech = it.speech.copy(listening = true)) } },
            onResult = { heard ->
                val best = heard.map { it to SpeechMatch.match(correctLine, it) }.maxBy { it.second.score }
                if (best.second.pass) answer(correctLine, bySpeech = true, overridden = false)
                else _state.update { it.copy(speech = SpeechState(heard = best.first, match = best.second)) }
            },
            onError = { msg -> _state.update { it.copy(speech = SpeechState(error = msg)) } },
        )
    }

    /** "I said it right": the recogniser misheard. Counts as correct. */
    fun overrideSpeech() {
        val s = _state.value.scenario ?: return
        s.turns[_state.value.index].correct?.let { answer(it, bySpeech = true, overridden = true) }
    }

    /** After the feedback: show the next partner lines and the next question (or finish). */
    fun next() {
        val st = _state.value
        val s = st.scenario ?: return
        if (st.phase != Phase.FEEDBACK) return
        val from = st.index + 1
        sayPartnerLines(s, from)
        val nextIndex = PlayerRules.nextUserTurn(s, from)
        _state.value = st.copy(index = nextIndex, phase = Phase.ASK)
        if (PlayerRules.finished(s, nextIndex)) finish()
    }

    private fun finish() {
        if (finishing) return
        finishing = true
        val s = _state.value.scenario ?: return
        viewModelScope.launch {
            val id = progressId ?: practice.start(s, 0).also { progressId = it }
            val result = practice.finish(id, s, PlayerRules.score(_state.value.answers))
            _state.update { it.copy(phase = Phase.DONE, result = result) }
        }
    }

    override fun onCleared() {
        voice.stop()
        speechInput.cancel()
    }

    private companion object {
        const val KEY_SNAPSHOT = "scenario_snapshot"
    }
}
