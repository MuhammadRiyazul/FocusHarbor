package com.focusharbor.platform

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

data class HomeUsageSummary(
    val usageAccessGranted: Boolean,
    val todayScreenTimeSeconds: Long,
    val yesterdayScreenTimeSeconds: Long,
    val timeSavedThisMonthSeconds: Long,
    val isFirstRun: Boolean,
    val trendPercent: Int?,
)

data class AppUsageSummaryItem(
    val packageName: String,
    val appLabel: String,
    val foregroundSeconds: Long,
)

data class DailyUsageBreakdown(
    val usageAccessGranted: Boolean,
    val todayTotalSeconds: Long,
    val yesterdayTotalSeconds: Long,
    val topApps: List<AppUsageSummaryItem>,
)

data class UsageHistoryDay(
    val date: LocalDate,
    val totalSeconds: Long,
    /** All apps for this day so weekly/monthly rankings can aggregate without daily top-10 truncation. */
    val apps: List<AppUsageSummaryItem>,
    /** Foreground seconds for each local clock hour (0 to 23) of this day; empty when unknown. */
    val hourlySeconds: List<Long> = emptyList(),
)

data class UsageHistorySnapshot(
    val usageAccessGranted: Boolean,
    val days: List<UsageHistoryDay>,
)

data class RawUsageEvent(
    val packageName: String,
    val timestampMillis: Long,
    val isForegroundResumed: Boolean,
    val isForegroundPaused: Boolean,
)

/**
 * Reads genuine on-device screen time from Android's `UsageStatsManager` (`02_AppFlow.md` §2b, §2h, §13).
 * When Usage Access (`PACKAGE_USAGE_STATS`) is not granted, never fabricates stats and returns a clean
 * ungranted summary so Home and Reports show the lazy inline prompt.
 */
object UsageStatsReader {

    private const val MAX_HISTORY_DAYS = 62
    private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1_000L

    fun readTodayAndYesterdayUsage(
        context: Context,
        timeSavedThisMonthSeconds: Long = 0L,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Pair<HomeUsageSummary, DailyUsageBreakdown> {
        val granted = ProtectionStatusChecker.isUsageAccessGranted(context)
        if (!granted) {
            return Pair(
                computeHeroUsageSummary(
                    usageAccessGranted = false,
                    todaySeconds = 0L,
                    yesterdaySeconds = 0L,
                    timeSavedThisMonthSeconds = timeSavedThisMonthSeconds,
                    hasAnyRecordedUsage = false,
                ),
                DailyUsageBreakdown(
                    usageAccessGranted = false,
                    todayTotalSeconds = 0L,
                    yesterdayTotalSeconds = 0L,
                    topApps = emptyList(),
                ),
            )
        }

        val todayDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val todayStartMillis = todayDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val yesterdayStartMillis = todayDate.minusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

        val events = queryRawEvents(
            context = context,
            beginMillis = yesterdayStartMillis,
            endMillis = nowMillis,
        )

        val yesterdayByPackage = accumulateForegroundSecondsByPackage(
            events = events,
            windowStartMillis = yesterdayStartMillis,
            windowEndMillis = todayStartMillis,
            excludedPackageName = context.packageName,
        )
        val todayByPackage = accumulateForegroundSecondsByPackage(
            events = events,
            windowStartMillis = todayStartMillis,
            windowEndMillis = nowMillis,
            excludedPackageName = context.packageName,
        )

        val todayTotalSeconds = todayByPackage.values.sum()
        val yesterdayTotalSeconds = yesterdayByPackage.values.sum()
        val hasAnyUsage = todayByPackage.isNotEmpty() || yesterdayByPackage.isNotEmpty()

        val packageManager = context.packageManager
        val topApps = todayByPackage.entries
            .sortedByDescending { it.value }
            .take(10)
            .map { (pkg, seconds) ->
                val label = runCatching {
                    val info = packageManager.getApplicationInfo(pkg, 0)
                    packageManager.getApplicationLabel(info).toString()
                }.getOrElse { pkg }
                AppUsageSummaryItem(
                    packageName = pkg,
                    appLabel = label,
                    foregroundSeconds = seconds,
                )
            }

        val heroSummary = computeHeroUsageSummary(
            usageAccessGranted = true,
            todaySeconds = todayTotalSeconds,
            yesterdaySeconds = yesterdayTotalSeconds,
            timeSavedThisMonthSeconds = timeSavedThisMonthSeconds,
            hasAnyRecordedUsage = hasAnyUsage,
        )
        val breakdown = DailyUsageBreakdown(
            usageAccessGranted = true,
            todayTotalSeconds = todayTotalSeconds,
            yesterdayTotalSeconds = yesterdayTotalSeconds,
            topApps = topApps,
        )
        return Pair(heroSummary, breakdown)
    }

    /** Package of the default home launcher. Its foreground time is not reported as app usage in Reports. */
    fun homeLauncherPackages(context: Context): Set<String> = runCatching {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        setOfNotNull(resolved?.activityInfo?.packageName).filterNot { it == "android" }.toSet()
    }.getOrDefault(emptySet())

    /** Reads per-day screen-time history for the Reports period tabs without inventing data. */
    fun readHistory(
        context: Context,
        dayCount: Int = 31,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): UsageHistorySnapshot {
        if (!ProtectionStatusChecker.isUsageAccessGranted(context)) {
            return UsageHistorySnapshot(usageAccessGranted = false, days = emptyList())
        }

        val safeDayCount = dayCount.coerceIn(1, MAX_HISTORY_DAYS)
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val firstDate = today.minusDays((safeDayCount - 1).toLong())
        val rangeStartMillis = firstDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val queryStartMillis = (rangeStartMillis - MILLIS_PER_DAY).coerceAtLeast(0L)
        // The home launcher's foreground time is not app usage, so it is removed before any totals are built.
        val launcherPackages = homeLauncherPackages(context)
        val events = queryRawEvents(context, queryStartMillis, nowMillis)
            .filterNot { it.packageName in launcherPackages }
        val usageByDate = accumulateForegroundSecondsByDate(
            events = events,
            rangeStartMillis = rangeStartMillis,
            rangeEndMillis = nowMillis,
            excludedPackageName = context.packageName,
            zoneId = zoneId,
        )
        val hourlyByDate = accumulateForegroundSecondsByHour(
            events = events,
            rangeStartMillis = rangeStartMillis,
            rangeEndMillis = nowMillis,
            excludedPackageName = context.packageName,
            zoneId = zoneId,
        )
        val packageManager = context.packageManager
        val labelCache = mutableMapOf<String, String>()
        val days = (0 until safeDayCount).map { offset ->
            val date = firstDate.plusDays(offset.toLong())
            val perPackage = usageByDate[date].orEmpty()
            val apps = perPackage.entries
                .sortedByDescending { it.value }
                .map { (packageName, seconds) ->
                    val label = labelCache.getOrPut(packageName) {
                        runCatching {
                            val info = packageManager.getApplicationInfo(packageName, 0)
                            packageManager.getApplicationLabel(info).toString()
                        }.getOrElse { packageName }
                    }
                    AppUsageSummaryItem(packageName, label, seconds)
                }
            UsageHistoryDay(
                date = date,
                totalSeconds = perPackage.values.sum(),
                apps = apps,
                hourlySeconds = hourlyByDate[date]?.toList() ?: List(24) { 0L },
            )
        }
        return UsageHistorySnapshot(usageAccessGranted = true, days = days)
    }

    /**
     * Pure calculation matching `prototype/parts/views1.js` L77 & L93:
     * - `isFirstRun` only while granted and zero usage has been seen yet across today/yesterday
     * - `trendPercent = round((1 - today / yesterday) * 100)` when `yesterday > 0`
     *   (>= 0 means less screen time than yesterday -> green down-arrow pill; < 0 -> red up-arrow pill)
     */
    fun computeHeroUsageSummary(
        usageAccessGranted: Boolean,
        todaySeconds: Long,
        yesterdaySeconds: Long,
        timeSavedThisMonthSeconds: Long,
        hasAnyRecordedUsage: Boolean,
    ): HomeUsageSummary {
        val safeSaved = timeSavedThisMonthSeconds.coerceAtLeast(0L)
        if (!usageAccessGranted) {
            return HomeUsageSummary(
                usageAccessGranted = false,
                todayScreenTimeSeconds = 0L,
                yesterdayScreenTimeSeconds = 0L,
                timeSavedThisMonthSeconds = safeSaved,
                isFirstRun = false,
                trendPercent = null,
            )
        }

        val safeToday = todaySeconds.coerceAtLeast(0L)
        val safeYesterday = yesterdaySeconds.coerceAtLeast(0L)
        val firstRun = !hasAnyRecordedUsage && safeToday == 0L && safeYesterday == 0L
        val trend = if (!firstRun && safeYesterday > 0L) {
            Math.round((1.0 - safeToday.toDouble() / safeYesterday.toDouble()) * 100.0).toInt()
        } else {
            null
        }

        return HomeUsageSummary(
            usageAccessGranted = true,
            todayScreenTimeSeconds = safeToday,
            yesterdayScreenTimeSeconds = safeYesterday,
            timeSavedThisMonthSeconds = safeSaved,
            isFirstRun = firstRun,
            trendPercent = trend,
        )
    }

    /**
     * Accumulates foreground seconds per package inside `[windowStartMillis, windowEndMillis]`.
     * Excludes Focus Harbor itself (`excludedPackageName`) and unclosed noise before the first resume.
     */
    fun accumulateForegroundSecondsByPackage(
        events: List<RawUsageEvent>,
        windowStartMillis: Long,
        windowEndMillis: Long,
        excludedPackageName: String,
    ): Map<String, Long> {
        if (windowEndMillis <= windowStartMillis) return emptyMap()

        val millisByPackage = LinkedHashMap<String, Long>()
        val openStartByPackage = LinkedHashMap<String, Long>()

        val sorted = events.sortedBy { it.timestampMillis }
        for (event in sorted) {
            if (event.timestampMillis < windowStartMillis || event.timestampMillis > windowEndMillis) {
                continue
            }
            val pkg = event.packageName
            if (pkg.isBlank() || pkg == excludedPackageName) continue

            if (event.isForegroundResumed) {
                openStartByPackage.putIfAbsent(pkg, event.timestampMillis)
            } else if (event.isForegroundPaused) {
                val start = openStartByPackage.remove(pkg) ?: continue
                val delta = (event.timestampMillis - start).coerceAtLeast(0L)
                if (delta > 0L) {
                    millisByPackage[pkg] = (millisByPackage[pkg] ?: 0L) + delta
                }
            }
        }

        for ((pkg, start) in openStartByPackage) {
            val delta = (windowEndMillis - start).coerceAtLeast(0L)
            if (delta > 0L) {
                millisByPackage[pkg] = (millisByPackage[pkg] ?: 0L) + delta
            }
        }

        return millisByPackage
            .mapValues { (_, millis) -> millis / 1000L }
            .filterValues { it > 0L }
    }

    /** Splits foreground intervals at local midnight for accurate daily trend buckets. */
    fun accumulateForegroundSecondsByDate(
        events: List<RawUsageEvent>,
        rangeStartMillis: Long,
        rangeEndMillis: Long,
        excludedPackageName: String,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Map<LocalDate, Map<String, Long>> {
        if (rangeEndMillis <= rangeStartMillis) return emptyMap()

        val millisByDateAndPackage = linkedMapOf<LocalDate, LinkedHashMap<String, Long>>()
        val openStartByPackage = LinkedHashMap<String, Long>()

        fun addForegroundInterval(packageName: String, intervalStart: Long, intervalEnd: Long) {
            var cursor = maxOf(intervalStart, rangeStartMillis)
            val clippedEnd = minOf(intervalEnd, rangeEndMillis)
            while (cursor < clippedEnd) {
                val date = Instant.ofEpochMilli(cursor).atZone(zoneId).toLocalDate()
                val nextMidnight = date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
                val segmentEnd = minOf(clippedEnd, nextMidnight)
                val byPackage = millisByDateAndPackage.getOrPut(date) { linkedMapOf() }
                byPackage[packageName] = (byPackage[packageName] ?: 0L) + (segmentEnd - cursor)
                cursor = segmentEnd
            }
        }

        for (event in events.sortedBy { it.timestampMillis }) {
            if (event.timestampMillis > rangeEndMillis) continue
            val packageName = event.packageName
            if (packageName.isBlank() || packageName == excludedPackageName) continue

            if (event.isForegroundResumed) {
                openStartByPackage.putIfAbsent(packageName, event.timestampMillis)
            } else if (event.isForegroundPaused) {
                val startedAt = openStartByPackage.remove(packageName) ?: continue
                if (event.timestampMillis > startedAt) {
                    addForegroundInterval(packageName, startedAt, event.timestampMillis)
                }
            }
        }
        openStartByPackage.forEach { (packageName, startedAt) ->
            addForegroundInterval(packageName, startedAt, rangeEndMillis)
        }

        return millisByDateAndPackage.mapValues { (_, byPackage) ->
            byPackage.mapValues { (_, millis) -> millis / 1_000L }.filterValues { it > 0L }
        }.filterValues { it.isNotEmpty() }
    }

    /** Splits foreground intervals at local clock-hour boundaries, returning seconds per hour (0 to 23) per date. */
    fun accumulateForegroundSecondsByHour(
        events: List<RawUsageEvent>,
        rangeStartMillis: Long,
        rangeEndMillis: Long,
        excludedPackageName: String,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Map<LocalDate, List<Long>> {
        if (rangeEndMillis <= rangeStartMillis) return emptyMap()

        val millisByDate = linkedMapOf<LocalDate, LongArray>()
        val openStartByPackage = LinkedHashMap<String, Long>()

        fun addForegroundInterval(intervalStart: Long, intervalEnd: Long) {
            var cursor = maxOf(intervalStart, rangeStartMillis)
            val clippedEnd = minOf(intervalEnd, rangeEndMillis)
            while (cursor < clippedEnd) {
                val zoned = Instant.ofEpochMilli(cursor).atZone(zoneId)
                val nextHour = zoned.truncatedTo(ChronoUnit.HOURS).plusHours(1L).toInstant().toEpochMilli()
                val segmentEnd = minOf(clippedEnd, nextHour)
                val buckets = millisByDate.getOrPut(zoned.toLocalDate()) { LongArray(24) }
                buckets[zoned.hour] += segmentEnd - cursor
                cursor = segmentEnd
            }
        }

        for (event in events.sortedBy { it.timestampMillis }) {
            if (event.timestampMillis > rangeEndMillis) continue
            val packageName = event.packageName
            if (packageName.isBlank() || packageName == excludedPackageName) continue

            if (event.isForegroundResumed) {
                openStartByPackage.putIfAbsent(packageName, event.timestampMillis)
            } else if (event.isForegroundPaused) {
                val startedAt = openStartByPackage.remove(packageName) ?: continue
                if (event.timestampMillis > startedAt) {
                    addForegroundInterval(startedAt, event.timestampMillis)
                }
            }
        }
        openStartByPackage.values.forEach { startedAt ->
            addForegroundInterval(startedAt, rangeEndMillis)
        }

        return millisByDate.mapValues { (_, buckets) ->
            buckets.map { millis -> millis / 1_000L }
        }
    }

    /**
     * Exact equivalent of `fmtHM(sec)` in `prototype/parts/core.js` L21.
     */
    fun formatHoursMinutes(totalSeconds: Long): String {
        val clamped = totalSeconds.coerceAtLeast(0L)
        var hours = clamped / 3600L
        var minutes = ((clamped % 3600L).toDouble() / 60.0).roundToInt()
        if (minutes >= 60) {
            hours += 1L
            minutes -= 60
        }
        return when {
            hours > 0L && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0L -> "${hours}h"
            else -> "${minutes}m"
        }
    }

    private fun queryRawEvents(
        context: Context,
        beginMillis: Long,
        endMillis: Long,
    ): List<RawUsageEvent> = runCatching {
        val usageStatsManager =
            context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return@runCatching emptyList()
        val usageEvents = usageStatsManager.queryEvents(beginMillis, endMillis)
            ?: return@runCatching emptyList()

        val result = ArrayList<RawUsageEvent>()
        val event = UsageEvents.Event()
        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            val isResumed = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            val isPaused = event.eventType == UsageEvents.Event.ACTIVITY_PAUSED ||
                event.eventType == UsageEvents.Event.ACTIVITY_STOPPED
            if (isResumed || isPaused) {
                result.add(
                    RawUsageEvent(
                        packageName = event.packageName.orEmpty(),
                        timestampMillis = event.timeStamp,
                        isForegroundResumed = isResumed,
                        isForegroundPaused = isPaused,
                    ),
                )
            }
        }
        result
    }.getOrDefault(emptyList())
}
