// Practice list state: all scenarios grouped by topic, which ones you finished, the level filter, today's suggestion,
// and the "New scenarios available" banner.
package com.example.levelingup.ui.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.levelingup.content.ContentRepository
import com.example.levelingup.content.Scenario
import com.example.levelingup.content.TopicInfo
import com.example.levelingup.data.ContentUpdate
import com.example.levelingup.data.PracticeRepository
import com.example.levelingup.data.UpdateChecker
import com.example.levelingup.domain.PlayerRules
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class TopicGroup(val topic: TopicInfo, val scenarios: List<Scenario>)

data class PracticeUi(
    val level: String? = null,
    val suggestion: Scenario? = null,
    val groups: List<TopicGroup> = emptyList(),
    val finished: Set<String> = emptySet(),
    val total: Int = 0,
    val doneInPack: Int = 0,
    /** 0 = the scenarios built into the app. */
    val packVersion: Int = 0,
    val contentUpdate: ContentUpdate? = null,
)

/** What the banner says after a download. */
data class DownloadState(val busy: Boolean = false, val message: String? = null, val ok: Boolean = true)

@HiltViewModel
class PracticeViewModel @Inject constructor(
    content: ContentRepository,
    practice: PracticeRepository,
    private val updates: UpdateChecker,
) : ViewModel() {
    private val level = MutableStateFlow<String?>(null)
    val download = MutableStateFlow(DownloadState())

    val state: StateFlow<PracticeUi> = combine(level, practice.finishedIds(), content.pack, updates.state) { lvl, done, pack, upd ->
        val all = pack.scenarios
        val pool = all.filter { lvl == null || it.level == lvl }
        val groups = ContentRepository.topicsFor(pack).mapNotNull { t ->
            pool.filter { it.topic == t.id }.sortedBy { it.id }.takeIf { it.isNotEmpty() }?.let { TopicGroup(t, it) }
        }
        PracticeUi(
            lvl, PlayerRules.suggest(all, done, lvl, LocalDate.now()), groups, done, all.size,
            all.count { it.id in done }, pack.version, upd.content,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PracticeUi())

    init {
        viewModelScope.launch { updates.checkIfDue() }
    }

    fun setLevel(l: String?) {
        level.value = l
    }

    /** "Download" on the banner. */
    fun downloadContent() {
        if (download.value.busy) return
        download.value = DownloadState(busy = true)
        viewModelScope.launch {
            updates.downloadContent()
                .onSuccess { download.value = DownloadState(message = "Updated: ${it.scenarios.size} scenarios (pack v${it.version}).") }
                .onFailure {
                    val msg = if (it is IllegalArgumentException) it.message else "Can't reach the server. Try again later."
                    download.value = DownloadState(message = msg, ok = false)
                }
        }
    }
}
