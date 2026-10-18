// The server's HTTP endpoints, described for Retrofit.
package com.tejesh.growup.data.remote

import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface GrowUpApi {
    @POST("auth/login")
    suspend fun login(@Body body: Credentials): AuthResponse

    @POST("auth/register")
    suspend fun register(@Body body: Credentials): AuthResponse

    @POST("sync")
    suspend fun sync(@Header("Authorization") bearer: String, @Body body: SyncRequest): SyncResponse

    @POST("agent/start")
    suspend fun agentStart(@Header("Authorization") bearer: String, @Body body: AgentRequest): AgentResponse

    @POST("agent/message")
    suspend fun agentMessage(@Header("Authorization") bearer: String, @Body body: AgentRequest): AgentResponse

    @POST("agent/end")
    suspend fun agentEnd(@Header("Authorization") bearer: String, @Body body: AgentRequest): AgentResponse
}
