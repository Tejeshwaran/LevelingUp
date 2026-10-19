// Words tab state: how many words are due today, how many sit at each step (1, 3, 7, 14 days), and the whole deck.
package com.example.levelingup.ui.words

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.levelingup.data.ReviewRepository
import com.example.levelingup.data.db.VocabRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

data class StepCount(val days: Int, val words: Int)

data class WordsUi(
    val today: LocalDate = LocalDate.now(),
    val words: List<VocabRow> = emptyList(),
    val due: Int = 0,
    val sessionMax: Int = 10,
    val steps: List<StepCount> = emptyList(),
) {
    /** The next day with words due, when nothing is due today. */
    val nextDue: LocalDate? get() = words.minOfOrNull { it.dueDate }?.let(LocalDate::parse)
}

@HiltViewModel
class WordsViewModel @Inject constructor(private val repo: ReviewRepository) : ViewModel() {
    private val today = MutableStateFlow(repo.today())

    val state: StateFlow<WordsUi> = combine(repo.observeDeck(), today) { words, day ->
        val srs = repo.srs
        val byStep = words.groupingBy { srs.intervalDays(it.stage) }.eachCount()
        val steps = srs.intervals.distinct().map { StepCount(it, byStep[it] ?: 0) }
        WordsUi(day, words, words.count { srs.isDue(it, day) }, srs.sessionMax, steps)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WordsUi())

    /** Catches a new day if the app stayed open past midnight. */
    fun onShown() {
        today.value = repo.today()
    }
}
