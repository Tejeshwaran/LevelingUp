// Log in, create an account, log out. Turns server errors into plain-English messages.
package com.tejesh.growup.data.auth

import com.tejesh.growup.data.local.GrowUpDatabase
import com.tejesh.growup.data.remote.Credentials
import com.tejesh.growup.data.remote.ErrorResponse
import com.tejesh.growup.data.remote.GrowUpApi
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val api: GrowUpApi,
    private val store: SessionStore,
    private val db: GrowUpDatabase,
    private val json: Json,
) {
    suspend fun login(email: String, password: String): Result<Unit> =
        call { api.login(Credentials(email.trim(), password)) }

    suspend fun register(email: String, password: String): Result<Unit> =
        call { api.register(Credentials(email.trim(), password)) }

    suspend fun logout() {
        store.clear()
        db.todos().clear()
    }

    private suspend fun call(block: suspend () -> com.tejesh.growup.data.remote.AuthResponse): Result<Unit> = try {
        val res = block()
        // A different account than before? Start with an empty cache.
        if (store.currentSession()?.userId != res.user.id) db.todos().clear()
        store.saveLogin(res.token, res.user.id, res.user.email)
        Result.success(Unit)
    } catch (e: HttpException) {
        val code = runCatching { json.decodeFromString<ErrorResponse>(e.response()?.errorBody()?.string() ?: "") }.getOrNull()
        Result.failure(Exception(messageFor(e.code(), code?.error)))
    } catch (e: IOException) {
        Result.failure(Exception("Can't reach the server. Check your internet and that the server is running."))
    }

    private fun messageFor(status: Int, error: String?): String = when (error) {
        "wrong_email_or_password" -> "Wrong email or password."
        "email_taken" -> "That email already has an account. Log in instead."
        "registration_closed" -> "New accounts are turned off on the server."
        "invalid_input" -> "Use a real email and a password with at least 8 characters."
        else -> if (status == 429) "Too many tries. Wait 15 minutes." else "Server error ($status). Try again."
    }
}
