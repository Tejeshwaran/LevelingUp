// Sees which app comes to the front (and nothing else: it reads no screen content).
// During the lock, a blocked app gets covered by the full-screen lock page. Reused from MorningRoutine's narrow design.
package com.example.levelingup.lock

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import com.example.levelingup.domain.AppAccess
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class LockAccessibilityService : AccessibilityService() {
    @Inject lateinit var controller: LockController
    @Inject lateinit var allowList: AppAllowList

    private var lastShown = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        running = true
        // The system starts this service after a reboot, so this also restarts the lock.
        controller.start()
        controller.refresh()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = e.packageName?.toString() ?: return
        val access = allowList.build().classify(pkg)
        if (access == AppAccess.NEUTRAL) return // shade, keyboard, permission dialogs: not "an app in front"
        ForegroundApp.last = pkg
        if (access == AppAccess.BLOCKED && controller.status.value.locked) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastShown < 400) return // one blocked app can fire several events at once
            lastShown = now
            LockActivity.show(this)
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        running = false
        super.onDestroy()
    }

    companion object {
        @Volatile var running = false
            private set
    }
}
