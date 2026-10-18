// Remembers who is logged in (encrypted token, user id, email) and the sync cursor, using DataStore.
package com.tejesh.growup.data.auth

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.sessionStore by preferencesDataStore(name = "session")

data class Session(val userId: String, val email: String)

@Singleton
class SessionStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val cipher: TokenCipher,
) {
    private object Keys {
        val token = stringPreferencesKey("token_enc")
        val userId = stringPreferencesKey("user_id")
        val email = stringPreferencesKey("email")
        val cursor = longPreferencesKey("sync_cursor")
        val lastSync = longPreferencesKey("last_sync_at")
    }

    private val prefs: Flow<Preferences> get() = context.sessionStore.data

    val session: Flow<Session?> = prefs.map { p ->
        val id = p[Keys.userId]
        val email = p[Keys.email]
        if (id != null && email != null && p[Keys.token] != null) Session(id, email) else null
    }

    val lastSyncAt: Flow<Long?> = prefs.map { it[Keys.lastSync] }

    suspend fun currentSession(): Session? = session.first()

    suspend fun token(): String? = prefs.first()[Keys.token]?.let(cipher::decrypt)

    suspend fun cursor(): Long = prefs.first()[Keys.cursor] ?: 0L

    suspend fun saveLogin(token: String, userId: String, email: String) {
        context.sessionStore.edit {
            it[Keys.token] = cipher.encrypt(token)
            it[Keys.userId] = userId
            it[Keys.email] = email
            it[Keys.cursor] = 0L
        }
    }

    suspend fun saveSync(cursor: Long, at: Long) {
        context.sessionStore.edit {
            it[Keys.cursor] = cursor
            it[Keys.lastSync] = at
        }
    }

    suspend fun clear() {
        context.sessionStore.edit { it.clear() }
    }
}
