// Practice list state: all scenarios grouped by topic, which ones you finished, the level filter, today's suggestion.
package com.example.levelingup.ui.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.levelingup.content.ContentRepository
import com.example.levelingup.content.Scenario
import com.example.levelingup.content.TopicInfo
import com.example.levelingup.data.PracticeRepository
import com.example.levelingup.domain.PlayerRules
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

data class TopicGroup(val topic: TopicInfo, val scenarios: List<Scenario>)

data class PracticeUi(
    val level: String? = null,
    val suggestion: Scenario? = null,
    val groups: List<TopicGroup> = emptyList(),
    val finished: Set<String> = emptySet(),
    val total: Int = 0,
)

@HiltViewModel
class PracticeViewModel @Inject constructor(
    private val content: ContentRepository,
    practice: PracticeRepository,
) : ViewModel() {
    private val level = MutableStateFlow<String?>(null)

    val state: StateFlow<PracticeUi> = combine(level, practice.finishedIds()) { lvl, done ->
        val pool = content.scenarios.filter { lvl == null || it.level == lvl }
        val groups = content.topics.mapNotNull { t ->
            pool.filter { it.topic == t.id }.sortedBy { it.id }.takeIf { it.isNotEmpty() }?.let { TopicGroup(t, it) }
        }
        PracticeUi(lvl, PlayerRules.suggest(content.scenarios, done, lvl, LocalDate.now()), groups, done, content.scenarios.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PracticeUi())

    fun setLevel(l: String?) {
        level.value = l
    }
}
