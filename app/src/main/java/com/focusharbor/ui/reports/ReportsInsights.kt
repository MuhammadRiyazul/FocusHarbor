package com.focusharbor.ui.reports

import com.focusharbor.data.db.entity.BlockedAttemptLogEntity
import com.focusharbor.data.db.entity.PomodoroSessionEntity
import com.focusharbor.data.db.entity.StudySessionEntity
import com.focusharbor.data.db.entity.TodoTaskEntity
import com.focusharbor.data.db.entity.TrackedAppEntity
import com.focusharbor.data.repository.AppBlockRulesRepository
import com.focusharbor.data.repository.StudyDataRepository
import com.focusharbor.platform.DailyUsageBreakdown
import com.focusharbor.platform.HomeUsageSummary
import com.focusharbor.platform.UsageHistorySnapshot
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Daily is today only; Weekly and Monthly are rolling windows ending today, matching the prototype. */
enum class ReportsPeriod(val windowDays: Int) {
    DAILY(1),
    WEEKLY(7),
    MONTHLY(30),
}

data class ReportsDayPoint(
    val date: LocalDate,
    val screenTimeSeconds: Long,
    val focusMinutes: Int,
    val studyMinutes: Int,
    val blockedAttempts: Int,
)

/** One row of the per-app list. [isLimited] is true when the app currently has a daily time limit. */
data class ReportsAppUsage(
    val packageName: String,
    val appLabel: String,
    val foregroundSeconds: Long,
    val isLimited: Boolean,
)

data class ReportsDashboardData(
    val period: ReportsPeriod,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val days: List<ReportsDayPoint>,
    /** Foreground seconds for each clock hour of today (0 to 23). Empty when unavailable. */
    val hourlyScreenTimeSeconds: List<Long>,
    val totalScreenTimeSeconds: Long,
    val averageScreenTimeSeconds: Long,
    /** Locked time past daily limits plus 3 minutes per blocked attempt, as described on the Home screen. */
    val timeSavedSeconds: Long,
    val totalFocusMinutes: Int,
    val focusSessionCount: Int,
    val totalStudyMinutes: Int,
    val manualStudyMinutes: Int,
    val blockedAttempts: Int,
    val blockedReelsAttempts: Int,
    val blockedAppAttempts: Int,
    val topApps: List<ReportsAppUsage>,
    val studyGoalMinutes: Int,
    val focusStreakDays: Int,
    val bestFocusStreakDays: Int,
    val focusDays: Int,
    val completedTodos: Int,
    val totalTodos: Int,
    val usageAccessGranted: Boolean,
) {
    val hasActivity: Boolean
        get() = totalScreenTimeSeconds > 0L || totalFocusMinutes > 0 || totalStudyMinutes > 0 ||
            blockedAttempts > 0 || topApps.isNotEmpty()

    val studyProgress: Float
        get() = if (studyGoalMinutes <= 0) 0f else {
            (totalStudyMinutes.toFloat() / studyGoalMinutes.toFloat()).coerceIn(0f, 1f)
        }
}

/**
 * Combines real UsageStats events with locally recorded focus, study and blocked-attempt history.
 * Ads/websites blocked counts are intentionally not fabricated: Android's Private DNS does not
 * expose a per-domain blocked-count API, so the UI marks that metric as not tracked.
 */
fun buildReportsDashboardData(
    period: ReportsPeriod,
    currentTimeMillis: Long,
    usageSummary: HomeUsageSummary,
    dailyUsage: DailyUsageBreakdown,
    usageHistory: UsageHistorySnapshot,
    blockedAttemptLogs: List<BlockedAttemptLogEntity>,
    manualStudySessions: List<StudySessionEntity>,
    pomodoroHistory: List<PomodoroSessionEntity>,
    todoTasks: List<TodoTaskEntity>,
    dailyStudyGoalMinutes: Int,
    trackedApps: List<TrackedAppEntity> = emptyList(),
    launcherPackages: Set<String> = emptySet(),
    liveFocusSeconds: Int = 0,
    liveFocusStartedAtMillis: Long? = null,
    zoneId: ZoneId = ZoneId.systemDefault(),
): ReportsDashboardData {
    val today = Instant.ofEpochMilli(currentTimeMillis).atZone(zoneId).toLocalDate()
    // Study records follow the app's 4 AM study-day boundary; UsageStats remains calendar-day based.
    val activeStudyDay = LocalDate.parse(StudyDataRepository.studyDayKey(currentTimeMillis, zoneId))
    val startDate = today.minusDays((period.windowDays - 1).toLong())
    val dates = (0 until period.windowDays).map { startDate.plusDays(it.toLong()) }
    val usageAccessGranted = usageSummary.usageAccessGranted ||
        dailyUsage.usageAccessGranted ||
        usageHistory.usageAccessGranted
    val usageByDate = if (usageHistory.usageAccessGranted) {
        usageHistory.days.associateBy { it.date }
    } else {
        emptyMap()
    }
    val focusByDate = mutableMapOf<LocalDate, Int>()
    val focusSessionsByDate = mutableMapOf<LocalDate, Int>()
    val studyByDate = mutableMapOf<LocalDate, Int>()
    val manualByDate = mutableMapOf<LocalDate, Int>()

    pomodoroHistory.forEach { session ->
        if (session.segmentType != "focus" || session.status == "running") return@forEach
        val seconds = session.actualDurationSeconds
            ?: if (session.status == "completed") session.plannedDurationSeconds else 0
        if (seconds <= 0) return@forEach
        val studyDate = runCatching {
            LocalDate.parse(StudyDataRepository.studyDayKey(session.startedAt, zoneId))
        }.getOrNull() ?: return@forEach
        val minutes = (seconds / 60).coerceAtLeast(1)
        focusByDate[studyDate] = (focusByDate[studyDate] ?: 0) + minutes
        focusSessionsByDate[studyDate] = (focusSessionsByDate[studyDate] ?: 0) + 1
        studyByDate[studyDate] = (studyByDate[studyDate] ?: 0) + minutes
    }

    manualStudySessions.asSequence()
        .filter { it.source == StudyDataRepository.SOURCE_MANUAL }
        .forEach { session ->
            val studyDate = runCatching {
                LocalDate.parse(StudyDataRepository.studyDayKey(session.startedAt, zoneId))
            }.getOrNull() ?: return@forEach
            val minutes = (session.durationSeconds / 60).coerceAtLeast(1)
            studyByDate[studyDate] = (studyByDate[studyDate] ?: 0) + minutes
            manualByDate[studyDate] = (manualByDate[studyDate] ?: 0) + minutes
        }

    if (liveFocusSeconds > 0) {
        // Match Home's study-day attribution: an active Pomodoro belongs to its start day even if
        // it crosses the 4 AM study-day boundary while still running.
        val liveStudyDate = LocalDate.parse(
            StudyDataRepository.studyDayKey(liveFocusStartedAtMillis ?: currentTimeMillis, zoneId),
        )
        val minutes = liveFocusSeconds / 60
        if (minutes > 0) {
            focusByDate[liveStudyDate] = (focusByDate[liveStudyDate] ?: 0) + minutes
            focusSessionsByDate[liveStudyDate] = (focusSessionsByDate[liveStudyDate] ?: 0) + 1
            studyByDate[liveStudyDate] = (studyByDate[liveStudyDate] ?: 0) + minutes
        }
    }

    val blockedByDate = mutableMapOf<LocalDate, Int>()
    var reelsAttempts = 0
    var appAttempts = 0
    blockedAttemptLogs.forEach { attempt ->
        val date = Instant.ofEpochMilli(attempt.occurredAt).atZone(zoneId).toLocalDate()
        blockedByDate[date] = (blockedByDate[date] ?: 0) + 1
        if (attempt.shortFormSubType != null) reelsAttempts += 1 else appAttempts += 1
    }

    // Live totals from Home still include the launcher, so they are reduced by its foreground time.
    val liveLauncherSeconds = dailyUsage.topApps
        .filter { it.packageName in launcherPackages }
        .sumOf { it.foregroundSeconds }
    val points = dates.map { date ->
        val historyDay = usageByDate[date]
        val screenSeconds = when {
            date != today -> historyDay?.totalSeconds ?: 0L
            historyDay != null -> historyDay.totalSeconds
            usageSummary.usageAccessGranted -> (usageSummary.todayScreenTimeSeconds - liveLauncherSeconds).coerceAtLeast(0L)
            dailyUsage.usageAccessGranted -> (dailyUsage.todayTotalSeconds - liveLauncherSeconds).coerceAtLeast(0L)
            else -> 0L
        }
        val studyDate = if (period == ReportsPeriod.DAILY) activeStudyDay else date
        ReportsDayPoint(
            date = date,
            screenTimeSeconds = screenSeconds,
            focusMinutes = focusByDate[studyDate] ?: 0,
            studyMinutes = studyByDate[studyDate] ?: 0,
            blockedAttempts = blockedByDate[date] ?: 0,
        )
    }

    // Per-app rankings aggregate every day in the window before the top entries are selected.
    val limitMinutesByPackage = trackedApps
        .filter { it.blockMode == AppBlockRulesRepository.BLOCK_MODE_TIME_LIMIT && it.dailyLimitMinutes != null }
        .associate { it.packageName to it.dailyLimitMinutes!! }
    val appTotals = linkedMapOf<String, Pair<String, Long>>()
    var lockedSeconds = 0L
    dates.forEach { date ->
        val dayApps = usageByDate[date]?.apps
            ?: if (date == today && dailyUsage.usageAccessGranted) dailyUsage.topApps else emptyList()
        dayApps.forEach { app ->
            if (app.packageName in launcherPackages) return@forEach
            val old = appTotals[app.packageName]
            appTotals[app.packageName] = app.appLabel to ((old?.second ?: 0L) + app.foregroundSeconds)
            limitMinutesByPackage[app.packageName]?.let { limitMinutes ->
                val overLimit = app.foregroundSeconds - limitMinutes * 60L
                lockedSeconds += overLimit.coerceIn(0L, MAX_LOCKED_SECONDS_PER_APP)
            }
        }
    }
    val topApps = appTotals.entries
        .map { (packageName, labelAndSeconds) ->
            ReportsAppUsage(
                packageName = packageName,
                appLabel = labelAndSeconds.first,
                foregroundSeconds = labelAndSeconds.second,
                isLimited = limitMinutesByPackage.containsKey(packageName),
            )
        }
        .sortedByDescending { it.foregroundSeconds }
        .take(TOP_APP_COUNT)

    val focusDayKeys = focusByDate.filterValues { it > 0 }.keys
    var streakCursor = activeStudyDay
    if (streakCursor !in focusDayKeys) streakCursor = streakCursor.minusDays(1)
    var streak = 0
    while (streakCursor in focusDayKeys && streak < MAX_FOCUS_STREAK_LOOKBACK_DAYS) {
        streak += 1
        streakCursor = streakCursor.minusDays(1)
    }

    var bestStreak = 0
    var run = 0
    var previous: LocalDate? = null
    focusDayKeys.sorted().forEach { day ->
        run = if (previous != null && previous!!.plusDays(1) == day) run + 1 else 1
        bestStreak = maxOf(bestStreak, run)
        previous = day
    }

    val totalFocus = points.sumOf { it.focusMinutes }
    val totalStudy = points.sumOf { it.studyMinutes }
    val totalManual = dates.sumOf { manualByDate[it] ?: 0 }
    val totalScreenSeconds = points.sumOf { it.screenTimeSeconds }
    val blockedTotal = points.sumOf { it.blockedAttempts }
    val goalMinutes = dailyStudyGoalMinutes.coerceAtLeast(0) * dates.size
    val timeSaved = lockedSeconds + blockedTotal * SECONDS_SAVED_PER_BLOCKED_ATTEMPT

    val hourly = if (period == ReportsPeriod.DAILY) {
        usageByDate[today]?.hourlySeconds?.takeIf { it.size == 24 }
            ?: if (dailyUsage.usageAccessGranted) List(24) { 0L } else emptyList()
    } else {
        emptyList()
    }

    val focusSessionCount = dates.sumOf { focusSessionsByDate[it] ?: 0 }

    return ReportsDashboardData(
        period = period,
        startDate = startDate,
        endDate = today,
        days = points,
        hourlyScreenTimeSeconds = hourly,
        totalScreenTimeSeconds = totalScreenSeconds,
        averageScreenTimeSeconds = totalScreenSeconds / dates.size.coerceAtLeast(1),
        timeSavedSeconds = timeSaved,
        totalFocusMinutes = totalFocus,
        focusSessionCount = focusSessionCount,
        totalStudyMinutes = totalStudy,
        manualStudyMinutes = totalManual,
        blockedAttempts = blockedTotal,
        blockedReelsAttempts = reelsAttempts,
        blockedAppAttempts = appAttempts,
        topApps = topApps,
        studyGoalMinutes = goalMinutes,
        focusStreakDays = streak,
        bestFocusStreakDays = bestStreak,
        focusDays = points.count { it.focusMinutes > 0 },
        completedTodos = todoTasks.count { it.isCompleted },
        totalTodos = todoTasks.size,
        usageAccessGranted = usageAccessGranted,
    )
}

/**
 * Time saved for the calendar month that contains [currentTimeMillis]. It uses the same rule as Reports:
 * locked time past each time-limit app's daily limit (capped per app) plus 3 minutes per blocked attempt.
 */
fun calculateMonthlyTimeSavedSeconds(
    usageHistory: UsageHistorySnapshot,
    trackedApps: List<TrackedAppEntity>,
    blockedAttemptLogs: List<BlockedAttemptLogEntity>,
    currentTimeMillis: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): Long {
    val today = Instant.ofEpochMilli(currentTimeMillis).atZone(zoneId).toLocalDate()
    val monthStart = today.withDayOfMonth(1)
    val monthStartMillis = monthStart.atStartOfDay(zoneId).toInstant().toEpochMilli()
    val limitMinutes = timeLimitMinutesByPackage(trackedApps)
    var lockedSeconds = 0L
    if (usageHistory.usageAccessGranted) {
        usageHistory.days
            .filter { !it.date.isBefore(monthStart) && !it.date.isAfter(today) }
            .forEach { day ->
                day.apps.forEach { app ->
                    val minutes = limitMinutes[app.packageName] ?: return@forEach
                    lockedSeconds += lockedSecondsFor(app.foregroundSeconds, minutes)
                }
            }
    }
    val blockedCount = blockedAttemptLogs.count { it.occurredAt in monthStartMillis..currentTimeMillis }
    return lockedSeconds + blockedCount * SECONDS_SAVED_PER_BLOCKED_ATTEMPT
}

private fun timeLimitMinutesByPackage(trackedApps: List<TrackedAppEntity>): Map<String, Int> =
    trackedApps
        .filter { it.blockMode == AppBlockRulesRepository.BLOCK_MODE_TIME_LIMIT && it.dailyLimitMinutes != null }
        .associate { it.packageName to it.dailyLimitMinutes!! }

private fun lockedSecondsFor(foregroundSeconds: Long, limitMinutes: Int): Long =
    (foregroundSeconds - limitMinutes * 60L).coerceIn(0L, MAX_LOCKED_SECONDS_PER_APP)

private const val MAX_FOCUS_STREAK_LOOKBACK_DAYS = 366
private const val TOP_APP_COUNT = 5
private const val SECONDS_SAVED_PER_BLOCKED_ATTEMPT = 180L
private const val MAX_LOCKED_SECONDS_PER_APP = 3L * 60L * 60L
