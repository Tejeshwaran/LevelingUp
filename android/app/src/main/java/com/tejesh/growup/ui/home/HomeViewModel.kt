// Home screen state: today's to-dos, how many are left, and actions to tick, add and delete.
package com.tejesh.growup.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tejesh.growup.data.TodoRepository
import com.tejesh.growup.domain.Todo
import com.tejesh.growup.domain.TodoRules
import com.tejesh.growup.sync.SyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeState(val date: String = "", val todos: List<Todo> = emptyList(), val remaining: Int = 0)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repo: TodoRepository,
    private val sync: SyncScheduler,
) : ViewModel() {
    private val date = MutableStateFlow(repo.today())

    val state: StateFlow<HomeState> = date
        .flatMapLatest { d -> repo.observeDay(d).map { HomeState(d, it, TodoRules.remaining(it)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    /** Called when the screen shows. Catches a new day if the app stayed open past midnight. */
    fun onShown() {
        date.value = repo.today()
        viewModelScope.launch { repo.ensureDefaults(date.value) }
        sync.syncSoon()
    }

    fun toggle(todo: Todo) = viewModelScope.launch { repo.setDone(todo, !todo.done) }
    fun add(title: String) = viewModelScope.launch { repo.add(title, date.value) }
    fun delete(todo: Todo) = viewModelScope.launch { repo.delete(todo) }
}
