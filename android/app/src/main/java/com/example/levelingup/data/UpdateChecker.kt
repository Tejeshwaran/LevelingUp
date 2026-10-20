// Update checks: is there a newer content pack or a newer app version on the server? (On start, then once a day.)
// Nothing is installed by itself: the screens show a banner, and you decide.
package com.example.levelingup.data

import com.example.levelingup.BuildConfig
import com.example.levelingup.content.ContentPack
import com.example.levelingup.content.ContentRepository
import com.example.levelingup.content.looksValid
import com.example.levelingup.data.remote.Api
import com.example.levelingup.di.Clock
import com.example.levelingup.domain.Versions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

data class ContentUpdate(val version: Int, val count: Int)

data class AppUpdate(val version: String, val changelog: String, val url: String, val required: Boolean)

data class UpdateInfo(
    val content: ContentUpdate? = null,
    val app: AppUpdate? = null,
    val checkedAt: Long? = null,
    /** "Later" on the app banner hides it for this version (until the app restarts). */
    val dismissedAppVersion: String? = null,
) {
    val showApp: Boolean get() = app != null && (app.required || app.version != dismissedAppVersion)
}

@Singleton
class UpdateChecker @Inject constructor(
    private val api: Api,
    private val content: ContentRepository,
    private val clock: Clock,
) {
    private val _state = MutableStateFlow(UpdateInfo())
    val state: StateFlow<UpdateInfo> = _state
    private val mutex = Mutex()

    /** Checks if the last check is more than a day old (or never happened). */
    suspend fun checkIfDue() {
        val last = _state.value.checkedAt
        if (last == null || clock.now() - last > DAY_MS) check()
    }

    /** Asks the server. A failed part (offline) keeps what was known before. */
    suspend fun check() = mutex.withLock {
        val pack = content.pack.value
        val c = runCatching { api.latestContent(pack.version, pack.sha256, meta = 1) }
        val a = runCatching { api.appVersion("android") }
        var next = _state.value
        var reached = false
        c.onSuccess {
            reached = true
            next = next.copy(content = if (it.upToDate) null else ContentUpdate(it.version, it.count))
        }
        a.onSuccess {
            reached = true
            val s = Versions.updateState(BuildConfig.VERSION_NAME, it.version, it.minVersion)
            next = next.copy(app = if (s.available) AppUpdate(it.version, it.changelog, it.downloadUrl, s.required) else null)
        }.onFailure {
            if (it is HttpException && it.code() == 404) {
                reached = true
                next = next.copy(app = null) // nothing published yet
            }
        }
        if (reached) next = next.copy(checkedAt = clock.now())
        _state.value = next
    }

    /** Downloads the newest pack, checks it and starts using it. A scenario you are in keeps its own copy. */
    suspend fun downloadContent(): Result<ContentPack> = runCatching {
        val pack = content.pack.value
        val r = api.latestContent(pack.version, pack.sha256)
        if (r.upToDate) {
            _state.update { it.copy(content = null) }
            return@runCatching pack
        }
        val list = r.scenarios.orEmpty()
        require(list.isNotEmpty() && list.all { it.looksValid() }) { "The new scenarios look broken. Nothing was changed." }
        val newPack = ContentPack(r.version, r.sha256, list, r.topics ?: pack.topics)
        withContext(Dispatchers.IO) { content.save(newPack) }
        _state.update { it.copy(content = null) }
        newPack
    }

    fun dismissApp() = _state.update { it.copy(dismissedAppVersion = it.app?.version) }

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}
