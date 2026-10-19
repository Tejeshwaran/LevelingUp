// Word review state: one session of up to 10 due words, one card at a time. Each answer is saved at once.
// The session's word list is kept in SavedStateHandle, so a screen rotation can't swap the words half-way.
package com.example.levelingup.ui.review

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.levelingup.data.ReviewRepository
import com.example.levelingup.data.db.VocabRow
import com.example.levelingup.speech.GermanVoice
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class ReviewUi(
    val loading: Boolean = true,
    val words: List<VocabRow> = emptyList(),
    val index: Int = 0,
    val flipped: Boolean = false,
    val known: Int = 0,
    /** All words in the session have an answer and task 4 is ticked. */
    val done: Boolean = false,
    /** Words still due after this session (more than 10 were due). */
    val moreDue: Int = 0,
) {
    val current: VocabRow? get() = words.getOrNull(index)
    val empty: Boolean get() = !loading && words.isEmpty()
}

@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val repo: ReviewRepository,
    val voice: GermanVoice,
) : ViewModel() {
    private val _state = MutableStateFlow(ReviewUi())
    val state: StateFlow<ReviewUi> = _state
    /** Answers are saved one after another, and the session ends only after the last one is saved. */
    private var lastSave: Job? = null
    private val date: LocalDate = saved.get<String>(KEY_DATE)?.let(LocalDate::parse) ?: repo.today().also { saved[KEY_DATE] = it.toString() }

    init {
        voice.warmUp()
        viewModelScope.launch {
            val ids = saved.get<ArrayList<String>>(KEY_IDS)
            if (ids == null) start() else {
                val index = saved.get<Int>(KEY_INDEX) ?: 0
                val words = repo.words(ids)
                _state.value = ReviewUi(loading = false, words = words, index = index, known = saved.get<Int>(KEY_KNOWN) ?: 0)
                if (words.isNotEmpty() && index >= words.size) finish()
            }
        }
    }

    private suspend fun start() {
        val words = repo.pickSession(date)
        saved[KEY_IDS] = ArrayList(words.map { it.id })
        saved[KEY_INDEX] = 0
        saved[KEY_KNOWN] = 0
        _state.value = ReviewUi(loading = false, words = words)
    }

    fun flip() = _state.update { if (it.current != null) it.copy(flipped = true) else it }

    fun say(text: String) = voice.say(text)

    /** "Knew it" or "Missed it". Works only after the card is flipped, so a double tap can't skip a word. */
    fun answer(knew: Boolean) {
        val st = _state.value
        val word = st.current ?: return
        if (!st.flipped || st.done) return
        val next = st.copy(index = st.index + 1, flipped = false, known = st.known + if (knew) 1 else 0)
        _state.value = next
        saved[KEY_INDEX] = next.index
        saved[KEY_KNOWN] = next.known
        val before = lastSave
        lastSave = viewModelScope.launch {
            before?.join()
            repo.answer(word.id, knew, date)
            if (next.index >= next.words.size) finish()
        }
    }

    private fun finish() = viewModelScope.launch {
        repo.finishSession(date)
        _state.update { it.copy(done = true, moreDue = repo.dueCount(date)) }
    }

    /** More than 10 were due: start the next session. */
    fun reviewMore() = viewModelScope.launch {
        lastSave?.join()
        start()
    }

    override fun onCleared() = voice.stop()

    private companion object {
        const val KEY_IDS = "review_ids"
        const val KEY_INDEX = "review_index"
        const val KEY_KNOWN = "review_known"
        const val KEY_DATE = "review_date"
    }
}
