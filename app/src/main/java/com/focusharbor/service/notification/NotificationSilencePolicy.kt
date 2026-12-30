package com.focusharbor.service.notification

import com.focusharbor.FocusHarborApplication

object NotificationSilencePolicy {

    /**
     * Returns the epoch-ms time until which a notification from [packageName] should be held back,
     * or null when it should be shown now.
     *
     * Rules:
     * - Master switch off: nothing is silenced.
     * - Silencing only happens while a Focus session is running (and before its planned end).
     * - During a Focus session, every other app is silenced when "Silence during Focus" is on.
     * - Otherwise, only apps in the silence list are silenced.
     */
    suspend fun silencedUntilMs(app: FocusHarborApplication, packageName: String, nowMs: Long): Long? {
        val prefs = app.appPreferencesRepository.getSnapshot()
        if (!prefs.notifMasterEnabled) return null

        val session = app.database.pomodoroSessionDao().getRunningFocus() ?: return null
        val endMs = session.startedAt + session.plannedDurationSeconds * 1000L
        if (endMs <= nowMs) return null

        val inSilenceList = app.notificationSilenceRepository.isSilenced(packageName)
        return if (prefs.silenceDuringFocusSessionEnabled || inSilenceList) endMs else null
    }
}
