// App start-up: Hilt, WorkManager with Hilt workers, the alarm channel, booking the next alarm, and syncing
// (every 5 min while open, every 15 min in the background).
package com.example.levelingup

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.work.Configuration
import com.example.levelingup.alarm.AlarmScheduler
import com.example.levelingup.alarm.AlarmService
import com.example.levelingup.alarm.AlarmState
import com.example.levelingup.lock.LockController
import com.example.levelingup.lock.LockService
import com.example.levelingup.sync.SyncEngine
import com.example.levelingup.sync.SyncScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class LevelingUpApp : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var syncEngine: SyncEngine
    @Inject lateinit var syncScheduler: SyncScheduler
    @Inject lateinit var alarmScheduler: AlarmScheduler
    @Inject lateinit var lockController: LockController

    override fun onCreate() {
        super.onCreate()
        AlarmService.createChannel(this)
        LockService.createChannel(this)
        AlarmState.restore(this)
        lockController.start() // the lock is decided here, from the phone's own data
        syncScheduler.schedulePeriodic()
        val process = ProcessLifecycleOwner.get()
        process.lifecycleScope.launch { alarmScheduler.schedule() }
        process.lifecycleScope.launch {
            process.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    syncEngine.run()
                    delay(FOREGROUND_SYNC_MS)
                }
            }
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    private companion object {
        const val FOREGROUND_SYNC_MS = 5 * 60 * 1000L
    }
}
