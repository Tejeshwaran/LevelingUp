// Hilt wiring: how to build the database, JSON settings, the Retrofit API, the shared rules and the clock.
package com.example.levelingup.di

import android.content.Context
import androidx.room.Room
import com.example.levelingup.BuildConfig
import com.example.levelingup.data.db.AppDatabase
import com.example.levelingup.data.remote.Api
import com.example.levelingup.domain.Ids
import com.example.levelingup.domain.MissionConfig
import com.example.levelingup.domain.MissionRules
import com.example.levelingup.domain.Rules
import com.example.levelingup.domain.SharedConfig
import com.example.levelingup.domain.Srs
import com.example.levelingup.domain.XpRules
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
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "levelingup.db").build()

    @Provides @Singleton
    fun api(json: Json): Api {
        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            // A sleeping free Render server can take ~1 minute to wake up. Nothing waits for it.
            .readTimeout(90, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder()
            .baseUrl(BuildConfig.SERVER_URL.trimEnd('/') + "/")
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(Api::class.java)
    }

    private fun asset(context: Context, name: String) = context.assets.open(name).bufferedReader().use { it.readText() }

    @Provides @Singleton
    fun rules(@ApplicationContext context: Context): Rules = SharedConfig.rules(asset(context, "rules.json"))

    @Provides @Singleton
    fun missionConfig(@ApplicationContext context: Context): MissionConfig = SharedConfig.mission(asset(context, "mission.json"))

    @Provides @Singleton
    fun ids(config: MissionConfig): Ids = Ids(config.id_namespace)

    @Provides @Singleton
    fun missionRules(config: MissionConfig, ids: Ids): MissionRules = MissionRules(config, ids)

    @Provides @Singleton
    fun srs(rules: Rules): Srs = Srs(rules.srs_intervals_days, rules.review_session_max)

    @Provides @Singleton
    fun xpRules(rules: Rules, mission: MissionRules): XpRules = XpRules(rules, mission)

    @Provides @Singleton
    fun clock(): Clock = Clock { System.currentTimeMillis() }
}
