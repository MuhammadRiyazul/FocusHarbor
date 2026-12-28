package com.focusharbor.ui.reports

import com.focusharbor.data.db.entity.BlockedAttemptLogEntity
import com.focusharbor.data.db.entity.PomodoroSessionEntity
import com.focusharbor.data.db.entity.StudySessionEntity
import com.focusharbor.data.db.entity.TodoTaskEntity
import com.focusharbor.data.db.entity.TrackedAppEntity
import com.focusharbor.data.repository.AppBlockRulesRepository
import com.focusharbor.data.repository.StudyDataRepository
import com.focusharbor.platform.AppUsageSummaryItem
import com.focusharbor.platform.DailyUsageBreakdown
import com.focusharbor.platform.HomeUsageSummary
import com.focusharbor.platform.RawUsageEvent
import com.focusharbor.platform.UsageHistoryDay
import com.focusharbor.platform.UsageHistorySnapshot
import com.focusharbor.platform.UsageStatsReader
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportsInsightsTest {

    private val zone = ZoneId.of("Asia/Dhaka")

    @Test
    fun usageIntervalsAreSplitAtLocalMidnight() {
        val firstDate = LocalDate.of(2026, 12, 1)
        val secondDate = firstDate.plusDays(1)
        val intervalStart = firstDate.atTime(23, 59, 30).atZone(zone).toInstant().toEpochMilli()
        val intervalEnd = secondDate.atTime(0, 0, 30).atZone(zone).toInstant().toEpochMilli()
        val rangeStart = firstDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val rangeEnd = secondDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

        val byDate = UsageStatsReader.accumulateForegroundSecondsByDate(
            events = listOf(
                RawUsageEvent(
                    packageName = "com.example.reader",
                    timestampMillis = intervalStart,
                    isForegroundResumed = true,
                    isForegroundPaused = false,
                ),
                RawUsageEvent(
                    packageName = "com.example.reader",
                    timestampMillis = intervalEnd,
                    isForegroundResumed = false,
                    isForegroundPaused = true,
                ),
            ),
            rangeStartMillis = rangeStart,
            rangeEndMillis = rangeEnd,
            excludedPackageName = "com.focusharbor",
            zoneId = zone,
        )

        assertEquals(30L, byDate[firstDate]?.get("com.example.reader") ?: -1L)
        assertEquals(30L, byDate[secondDate]?.get("com.example.reader") ?: -1L)
        assertEquals(60L, byDate.values.sumOf { it.values.sum() })
    }

    @Test
    fun hourlyUsageSplitsIntervalsAtLocalClockHours() {
        val date = LocalDate.of(2026, 12, 1)
        val start = date.atTime(9, 30).atZone(zone).toInstant().toEpochMilli()
        val end = date.atTime(10, 15).atZone(zone).toInstant().toEpochMilli()
        val rangeStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val rangeEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

        val byHour = UsageStatsReader.accumulateForegroundSecondsByHour(
            events = listOf(
                RawUsageEvent("com.example.reader", start, isForegroundResumed = true, isForegroundPaused = false),
                RawUsageEvent("com.example.reader", end, isForegroundResumed = false, isForegroundPaused = true),
            ),
            rangeStartMillis = rangeStart,
            rangeEndMillis = rangeEnd,
            excludedPackageName = "com.focusharbor",
            zoneId = zone,
        )

        val hours = byHour.getValue(date)
        assertEquals(24, hours.size)
        assertEquals(1_800L, hours[9])
        assertEquals(900L, hours[10])
        assertEquals(2_700L, hours.sum())
    }

    @Test
    fun weeklyAggregationUsesRollingSevenDayWindowAndDoesNotDoubleCountLivePomodoro() {
        val monday = LocalDate.of(2026, 11, 30)
        val tuesday = monday.plusDays(1)
        val now = tuesday.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val app = "com.example.reader"
        val liveStartedAt = tuesday.atTime(11, 0).atZone(zone).toInstant().toEpochMilli()
        val pomodoroStartedAt = tuesday.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val mondayFocusStartedAt = monday.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val manualStartedAt = monday.atTime(13, 0).atZone(zone).toInstant().toEpochMilli()
        val rollingStart = tuesday.minusDays(6)

        val result = buildReportsDashboardData(
            period = ReportsPeriod.WEEKLY,
            currentTimeMillis = now,
            usageSummary = HomeUsageSummary(
                usageAccessGranted = true,
                todayScreenTimeSeconds = 1_800L,
                yesterdayScreenTimeSeconds = 2_400L,
                timeSavedThisMonthSeconds = 0L,
                isFirstRun = false,
                trendPercent = 25,
            ),
            dailyUsage = DailyUsageBreakdown(
                usageAccessGranted = true,
                todayTotalSeconds = 1_800L,
                yesterdayTotalSeconds = 3_600L,
                topApps = listOf(AppUsageSummaryItem(app, "Reader", 1_200L)),
            ),
            usageHistory = UsageHistorySnapshot(
                usageAccessGranted = true,
                days = listOf(
                    UsageHistoryDay(
                        date = monday,
                        totalSeconds = 3_600L,
                        apps = listOf(AppUsageSummaryItem(app, "Reader", 3_000L)),
                    ),
                    UsageHistoryDay(
                        date = tuesday,
                        totalSeconds = 1_800L,
                        apps = listOf(AppUsageSummaryItem(app, "Reader", 1_200L)),
                    ),
                ),
            ),
            blockedAttemptLogs = listOf(
                BlockedAttemptLogEntity(
                    packageName = "com.example.blocked",
                    attemptNumber = 1,
                    occurredAt = monday.atTime(9, 0).atZone(zone).toInstant().toEpochMilli(),
                ),
                BlockedAttemptLogEntity(
                    packageName = "com.example.blocked",
                    attemptNumber = 2,
                    occurredAt = tuesday.atTime(9, 0).atZone(zone).toInstant().toEpochMilli(),
                ),
                BlockedAttemptLogEntity(
                    packageName = "com.example.reels",
                    shortFormSubType = "reels",
                    attemptNumber = 3,
                    occurredAt = monday.minusDays(1).atTime(9, 0).atZone(zone).toInstant().toEpochMilli(),
                ),
            ),
            manualStudySessions = listOf(
                StudySessionEntity(
                    durationSeconds = 3_600,
                    startedAt = manualStartedAt,
                    endedAt = manualStartedAt + 3_600_000L,
                    source = StudyDataRepository.SOURCE_MANUAL,
                ),
            ),
            pomodoroHistory = listOf(
                PomodoroSessionEntity(
                    segmentType = "focus",
                    plannedDurationSeconds = 600,
                    actualDurationSeconds = 600,
                    status = "completed",
                    startedAt = mondayFocusStartedAt,
                    endedAt = mondayFocusStartedAt + 600_000L,
                    cycleIndex = 1,
                ),
                PomodoroSessionEntity(
                    segmentType = "focus",
                    plannedDurationSeconds = 1_800,
                    actualDurationSeconds = 1_800,
                    status = "completed",
                    startedAt = pomodoroStartedAt,
                    endedAt = pomodoroStartedAt + 1_800_000L,
                    cycleIndex = 1,
                ),
                PomodoroSessionEntity(
                    segmentType = "break",
                    plannedDurationSeconds = 300,
                    actualDurationSeconds = 300,
                    status = "completed",
                    startedAt = pomodoroStartedAt + 1_800_000L,
                    endedAt = pomodoroStartedAt + 2_100_000L,
                    cycleIndex = 1,
                ),
                // The running database row is ignored; its live elapsed time is added once below.
                PomodoroSessionEntity(
                    segmentType = "focus",
                    plannedDurationSeconds = 1_500,
                    actualDurationSeconds = null,
                    status = "running",
                    startedAt = liveStartedAt,
                    cycleIndex = 2,
                ),
            ),
            todoTasks = listOf(
                TodoTaskEntity(id = "one", title = "Read", isCompleted = true),
                TodoTaskEntity(id = "two", title = "Review", isCompleted = false),
            ),
            dailyStudyGoalMinutes = 60,
            trackedApps = listOf(
                TrackedAppEntity(
                    packageName = app,
                    displayName = "Reader",
                    blockMode = AppBlockRulesRepository.BLOCK_MODE_TIME_LIMIT,
                    dailyLimitMinutes = 30,
                ),
            ),
            liveFocusSeconds = 900,
            liveFocusStartedAtMillis = liveStartedAt,
            zoneId = zone,
        )

        assertEquals(rollingStart, result.startDate)
        assertEquals(tuesday, result.endDate)
        assertEquals(7, result.days.size)
        assertEquals(5_400L, result.totalScreenTimeSeconds)
        assertEquals(771L, result.averageScreenTimeSeconds)
        assertEquals(55, result.totalFocusMinutes)
        assertEquals(3, result.focusSessionCount)
        assertEquals(115, result.totalStudyMinutes)
        assertEquals(60, result.manualStudyMinutes)
        assertEquals(3, result.blockedAttempts)
        assertEquals(1, result.blockedReelsAttempts)
        assertEquals(2, result.blockedAppAttempts)
        assertEquals(420, result.studyGoalMinutes)
        assertEquals(2, result.focusDays)
        assertEquals(2, result.focusStreakDays)
        assertEquals(2, result.bestFocusStreakDays)
        assertEquals(1, result.completedTodos)
        assertEquals(2, result.totalTodos)
        assertEquals(1, result.topApps.size)
        assertEquals(4_200L, result.topApps.single().foregroundSeconds)
        assertTrue(result.topApps.single().isLimited)
        // Locked time past the 30 minute limit on Monday (3000s - 1800s) plus 3 minutes per blocked attempt.
        assertEquals(1_200L + 3 * 180L, result.timeSavedSeconds)
        assertTrue(result.hourlyScreenTimeSeconds.isEmpty())
        assertTrue(result.usageAccessGranted)
    }

    @Test
    fun dailyFocusTotalsFollowTheFourAmStudyDayBoundary() {
        val calendarDate = LocalDate.of(2026, 12, 1)
        val now = calendarDate.atTime(3, 30).atZone(zone).toInstant().toEpochMilli()
        val priorStudyDay = calendarDate.minusDays(1)
        val focusStartedAt = calendarDate.atTime(2, 45).atZone(zone).toInstant().toEpochMilli()

        val result = buildReportsDashboardData(
            period = ReportsPeriod.DAILY,
            currentTimeMillis = now,
            usageSummary = HomeUsageSummary(true, 0L, 0L, 0L, false, null),
            dailyUsage = DailyUsageBreakdown(true, 0L, 0L, emptyList()),
            usageHistory = UsageHistorySnapshot(true, emptyList()),
            blockedAttemptLogs = emptyList(),
            manualStudySessions = emptyList(),
            pomodoroHistory = listOf(
                PomodoroSessionEntity(
                    segmentType = "focus",
                    plannedDurationSeconds = 1_200,
                    actualDurationSeconds = 1_200,
                    status = "completed",
                    startedAt = focusStartedAt,
                    endedAt = focusStartedAt + 1_200_000L,
                    cycleIndex = 1,
                ),
            ),
            todoTasks = emptyList(),
            dailyStudyGoalMinutes = 60,
            zoneId = zone,
        )

        assertEquals(calendarDate, result.startDate)
        assertEquals(24, result.hourlyScreenTimeSeconds.size)
        assertEquals(20, result.totalFocusMinutes)
        assertEquals(20, result.totalStudyMinutes)
        assertEquals(1, result.focusDays)
        assertEquals(1, result.focusStreakDays)
        assertEquals(60, result.studyGoalMinutes)
        assertEquals(priorStudyDay, LocalDate.parse(StudyDataRepository.studyDayKey(now, zone)))
    }

    @Test
    fun historicalUsageIsHiddenWhenUsageAccessIsNotGranted() {
        val today = LocalDate.of(2026, 12, 1)
        val now = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val app = AppUsageSummaryItem("com.example.private", "Private", 3_600L)
        val result = buildReportsDashboardData(
            period = ReportsPeriod.DAILY,
            currentTimeMillis = now,
            usageSummary = HomeUsageSummary(false, 3_600L, 1_800L, 0L, false, null),
            dailyUsage = DailyUsageBreakdown(false, 3_600L, 1_800L, listOf(app)),
            usageHistory = UsageHistorySnapshot(
                usageAccessGranted = false,
                days = listOf(UsageHistoryDay(today, 3_600L, listOf(app))),
            ),
            blockedAttemptLogs = emptyList(),
            manualStudySessions = emptyList(),
            pomodoroHistory = emptyList(),
            todoTasks = emptyList(),
            dailyStudyGoalMinutes = 60,
            zoneId = zone,
        )

        assertFalse(result.usageAccessGranted)
        assertEquals(0L, result.totalScreenTimeSeconds)
        assertTrue(result.topApps.isEmpty())
        assertTrue(result.hourlyScreenTimeSeconds.isEmpty())
    }

    @Test
    fun homeLauncherTimeIsNotListedAsAppUsage() {
        val today = LocalDate.of(2026, 12, 1)
        val now = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val result = buildReportsDashboardData(
            period = ReportsPeriod.DAILY,
            currentTimeMillis = now,
            usageSummary = HomeUsageSummary(true, 2_400L, 0L, 0L, false, null),
            dailyUsage = DailyUsageBreakdown(
                usageAccessGranted = true,
                todayTotalSeconds = 2_400L,
                yesterdayTotalSeconds = 0L,
                topApps = listOf(
                    AppUsageSummaryItem("com.home.launcher", "Home", 1_800L),
                    AppUsageSummaryItem("com.example.reader", "Reader", 600L),
                ),
            ),
            usageHistory = UsageHistorySnapshot(true, emptyList()),
            blockedAttemptLogs = emptyList(),
            manualStudySessions = emptyList(),
            pomodoroHistory = emptyList(),
            todoTasks = emptyList(),
            dailyStudyGoalMinutes = 60,
            launcherPackages = setOf("com.home.launcher"),
            zoneId = zone,
        )

        assertEquals(listOf("com.example.reader"), result.topApps.map { it.packageName })
        // Live total 2400s minus the launcher's 1800s leaves only the reader's 600s.
        assertEquals(600L, result.totalScreenTimeSeconds)
    }
}
