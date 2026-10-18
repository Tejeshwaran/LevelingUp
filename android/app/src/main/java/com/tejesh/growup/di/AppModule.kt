// Hilt wiring: how to build the database, JSON settings, the Retrofit API and the clock.
package com.tejesh.growup.di

import android.content.Context
import androidx.room.Room
import com.tejesh.growup.BuildConfig
import com.tejesh.growup.data.local.GrowUpDatabase
import com.tejesh.growup.data.remote.GrowUpApi
import com.tejesh.growup.domain.DefaultTodos
import com.tejesh.growup.domain.Topics
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

/** The time source. Tests swap in a fake. */
fun interface Clock {
    fun now(): Long
}

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun json(): Json = Json { ignoreUnknownKeys = true; explicitNulls = true; encodeDefaults = true }

    @Provides @Singleton
    fun database(@ApplicationContext context: Context): GrowUpDatabase =
        Room.databaseBuilder(context, GrowUpDatabase::class.java, "growup.db").build()

    @Provides @Singleton
    fun api(json: Json): GrowUpApi {
        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            // A sleeping free Render server can take ~1 minute to wake up.
            .readTimeout(90, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder()
            .baseUrl(BuildConfig.SERVER_URL.trimEnd('/') + "/")
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(GrowUpApi::class.java)
    }

    @Provides @Singleton
    fun defaultTodos(@ApplicationContext context: Context): DefaultTodos =
        DefaultTodos(context.assets.open("default-todos.json").bufferedReader().use { it.readText() })

    @Provides @Singleton
    fun topics(@ApplicationContext context: Context): Topics =
        Topics(context.assets.open("topics.json").bufferedReader().use { it.readText() })

    @Provides @Singleton
    fun clock(): Clock = Clock { System.currentTimeMillis() }
}
