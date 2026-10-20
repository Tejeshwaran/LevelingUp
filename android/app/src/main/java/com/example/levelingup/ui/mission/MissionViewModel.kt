// Mission screen state: today's tasks, progress, the unlock time, and actions (tick, pick, add, delete).
package com.example.levelingup.ui.mission

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.levelingup.BuildConfig
import com.example.levelingup.data.MissionRepository
import com.example.levelingup.data.MissionState
import com.example.levelingup.data.ReviewRepository
import com.example.levelingup.data.UpdateChecker
import com.example.levelingup.data.db.TaskRow
import com.example.levelingup.data.settings.SettingsStore
import com.example.levelingup.domain.MissionRules
import com.example.levelingup.domain.ProductiveKind
import com.example.levelingup.domain.TaskKinds
import com.example.levelingup.domain.XpSummary
import com.example.levelingup.lock.LockController
import com.example.levelingup.lock.LockStatus
import com.example.levelingup.sync.SyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MissionUi(
    val mission: MissionState? = null,
    val lock: LockStatus = LockStatus(),
    val minUnlockTime: String = "07:00",
    val productiveKinds: List<ProductiveKind> = emptyList(),
    /** Words due for review today (task 4). */
    val dueWords: Int = 0,
    val xp: XpSummary = XpSummary(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MissionViewModel @Inject constructor(
    private val repo: MissionRepository,
    private val rules: MissionRules,
    settings: SettingsStore,
    private val sync: SyncScheduler,
    lock: LockController,
    reviews: ReviewRepository,
    private val checker: UpdateChecker,
) : ViewModel() {
    /** The app update banner (and the content one, shown on Practice). */
    val updates = checker.state

    private val date = MutableStateFlow(repo.today())

    val state: StateFlow<MissionUi> =
        combine(
            date.flatMapLatest { repo.observe(it) }, settings.settings, lock.status,
            date.flatMapLatest { reviews.observeDueCount(it) }, date.flatMapLatest { repo.observeXp(it) },
        ) { m, s, l, due, xp ->
            MissionUi(m, l, s.minUnlockTime, rules.productiveKinds, due, xp)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MissionUi())

    /** Called when the screen shows. Catches a new day if the app stayed open past midnight. */
    fun onShown() {
        date.value = repo.today()
        viewModelScope.launch { repo.ensureMission(date.value) }
        viewModelScope.launch { checker.checkIfDue() } // on start, then once a day
        sync.syncSoon()
    }

    /** Tapping only works for tasks you tick yourself. Automatic ones tick when you do the thing. */
    fun toggle(task: TaskRow) {
        if (task.kind in TaskKinds.AUTOMATIC) return
        if (task.kind == TaskKinds.PRODUCTIVE && state.value.mission?.day?.productiveKind == null) return
        viewModelScope.launch { repo.setDone(task, !task.done) }
    }

    /** Debug builds only: tick automatic tasks by hand, to test the lock before scenarios and reviews exist. */
    fun debugToggle(task: TaskRow) {
        if (!BuildConfig.DEBUG) return
        viewModelScope.launch {
            if (task.kind == TaskKinds.PRODUCTIVE && state.value.mission?.day?.productiveKind == null) {
                repo.chooseProductive(task.date, rules.productiveKinds.first().kind)
            }
            repo.setDone(task, !task.done)
        }
    }

    /** "Later" on the app update banner. */
    fun dismissAppUpdate() = checker.dismissApp()

    fun chooseProductive(kind: String) = viewModelScope.launch { repo.chooseProductive(date.value, kind) }
    fun add(title: String) = viewModelScope.launch { repo.addCustom(date.value, title) }
    fun delete(task: TaskRow) = viewModelScope.launch { repo.delete(task) }
}
