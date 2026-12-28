package com.focusharbor.service.notification

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.focusharbor.FocusHarborApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Holds back other apps' notifications during a Focus session. A held notification is snoozed
 * until the session's planned end, then it returns to the tray.
 */
class FocusNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn ?: return
        val sourcePackage = notification.packageName ?: return
        // Never touch our own notifications, or ongoing ones such as music playback and calls.
        if (sourcePackage == packageName || notification.isOngoing) return
        val key = notification.key ?: return
        val app = applicationContext as? FocusHarborApplication ?: return

        scope.launch {
            val now = System.currentTimeMillis()
            val untilMs = NotificationSilencePolicy.silencedUntilMs(app, sourcePackage, now) ?: return@launch
            val durationMs = untilMs - now
            if (durationMs > 0) {
                runCatching { snoozeNotification(key, durationMs) }
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
