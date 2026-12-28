package com.focusharbor.service.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.res.Configuration
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.focusharbor.FocusHarborApplication
import com.focusharbor.R
import com.focusharbor.data.db.entity.AppPreferencesEntity
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Schedules only the local Worry Time reminder; disabling the activity cancels its unique work. */
object WorryTimeReminderScheduler {
    private const val UNIQUE_WORK_NAME = "calm_space_worry_time_reminder"

    fun sync(context: Context, preferences: AppPreferencesEntity) {
        val manager = WorkManager.getInstance(context.applicationContext)
        if (!preferences.calmSpaceWorryTimeEnabled || !preferences.worryReminderEnabled) {
            manager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }
        manager.enqueueUniqueWork(
            UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            requestFor(preferences.worryTime),
        )
    }

    private fun requestFor(time: String) = OneTimeWorkRequestBuilder<WorryTimeReminderWorker>()
        .setInitialDelay(delayUntilNextReminder(time), TimeUnit.MILLISECONDS)
        .build()

    private fun delayUntilNextReminder(time: String, now: LocalDateTime = LocalDateTime.now()): Long {
        val worryTime = runCatching { LocalTime.parse(time) }.getOrDefault(LocalTime.of(18, 0))
        val reminderTime = worryTime.minusMinutes(5)
        var next = now.toLocalDate().atTime(reminderTime)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next).toMillis().coerceAtLeast(0L)
    }

    internal fun enqueueNext(context: Context, time: String) {
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            UNIQUE_WORK_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            requestFor(time),
        )
    }
}

class WorryTimeReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? FocusHarborApplication ?: return Result.failure()
        val preferences = app.appPreferencesRepository.getSnapshot()
        if (!preferences.calmSpaceWorryTimeEnabled || !preferences.worryReminderEnabled) {
            return Result.success()
        }

        if (preferences.notifCalmAlertsEnabled) {
            postReminderIfAllowed(preferences)
        }
        WorryTimeReminderScheduler.enqueueNext(applicationContext, preferences.worryTime)
        return Result.success()
    }

    private fun postReminderIfAllowed(preferences: AppPreferencesEntity) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val locale = when (preferences.language) {
            "bn" -> Locale.forLanguageTag("bn")
            "en" -> Locale.ENGLISH
            else -> Locale.getDefault()
        }
        val notificationContext = if (preferences.language == "system") {
            applicationContext
        } else {
            val configuration = Configuration(applicationContext.resources.configuration).apply {
                setLocale(locale)
            }
            applicationContext.createConfigurationContext(configuration)
        }
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    notificationContext.getString(R.string.calm_worry_notification_channel),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ),
            )
        }

        val launchIntent = applicationContext.packageManager.getLaunchIntentForPackage(applicationContext.packageName)
        val contentIntent = launchIntent?.let {
            PendingIntent.getActivity(
                applicationContext,
                NOTIFICATION_ID,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
        val timeLabel = runCatching {
            LocalTime.parse(preferences.worryTime)
                .format(DateTimeFormatter.ofPattern("h:mm a", locale))
        }.getOrDefault(preferences.worryTime)
        val body = notificationContext.getString(
            R.string.calm_worry_notification_body,
            timeLabel,
            preferences.worryDurationMinutes,
        )
        val notification = NotificationCompat.Builder(notificationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(notificationContext.getString(R.string.calm_worry_notification_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(notificationContext).notify(NOTIFICATION_ID, notification) }
    }

    private companion object {
        const val CHANNEL_ID = "calm_space_worry_time"
        const val NOTIFICATION_ID = 3107
    }
}
