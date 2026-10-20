// The server's HTTP endpoints, described for Retrofit.
package com.example.levelingup.data.remote

import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface Api {
    @POST("auth/login")
    suspend fun login(@Body body: Credentials): AuthResponse

    @POST("auth/register")
    suspend fun register(@Body body: Credentials): AuthResponse

    @POST("sync")
    suspend fun sync(@Header("Authorization") bearer: String, @Body body: SyncRequest): SyncResponse

    /** The newest content pack, or "up to date" when sha matches. meta = 1: only version and count. No login needed. */
    @GET("content/latest")
    suspend fun latestContent(@Query("have") have: Int, @Query("sha") sha: String, @Query("meta") meta: Int? = null): ContentResponse

    /** The newest app version for this platform. 404 when none was published. No login needed. */
    @GET("app-version")
    suspend fun appVersion(@Query("platform") platform: String = "android"): AppVersionResponse
}
