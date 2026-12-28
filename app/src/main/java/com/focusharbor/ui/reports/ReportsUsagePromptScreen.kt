package com.focusharbor.ui.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusharbor.R
import com.focusharbor.data.db.entity.BlockedAttemptLogEntity
import com.focusharbor.data.db.entity.PomodoroSessionEntity
import com.focusharbor.data.db.entity.StudySessionEntity
import com.focusharbor.data.db.entity.TodoTaskEntity
import com.focusharbor.data.db.entity.TrackedAppEntity
import com.focusharbor.platform.DailyUsageBreakdown
import com.focusharbor.platform.HomeUsageSummary
import com.focusharbor.platform.UsageHistorySnapshot
import com.focusharbor.platform.UsageStatsReader
import com.focusharbor.ui.components.AppIcon
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Daily / Weekly / Monthly Productivity Overview, with metrics derived only from on-device records. */
@Composable
fun ReportsRouteScreen(
    summary: HomeUsageSummary,
    breakdown: DailyUsageBreakdown,
    usageHistory: UsageHistorySnapshot,
    blockedAttemptLogs: List<BlockedAttemptLogEntity>,
    manualStudySessions: List<StudySessionEntity>,
    pomodoroHistory: List<PomodoroSessionEntity>,
    todoTasks: List<TodoTaskEntity>,
    trackedApps: List<TrackedAppEntity>,
    dailyStudyGoalMinutes: Int,
    liveFocusSeconds: Int,
    liveFocusStartedAtMillis: Long?,
    languagePreference: String,
    currentTimeMillis: Long,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onRequestUsageAccess: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    val launcherPackages = remember(context) { UsageStatsReader.homeLauncherPackages(context) }
    val language = when (languagePreference) {
        "bn" -> "bn"
        "en" -> "en"
        else -> if (configuration.locales[0]?.language.equals("bn", ignoreCase = true)) "bn" else "en"
    }
    val locale = remember(language) {
        if (language == "bn") Locale.forLanguageTag("bn-BD") else Locale.US
    }
    var selectedPeriodKey by rememberSaveable { mutableStateOf(ReportsPeriod.DAILY.name) }
    val selectedPeriod = remember(selectedPeriodKey) {
        runCatching { ReportsPeriod.valueOf(selectedPeriodKey) }.getOrDefault(ReportsPeriod.DAILY)
    }
    val reportData = remember(
        selectedPeriod,
        currentTimeMillis,
        summary,
        breakdown,
        usageHistory,
        blockedAttemptLogs,
        manualStudySessions,
        pomodoroHistory,
        todoTasks,
        trackedApps,
        launcherPackages,
        dailyStudyGoalMinutes,
        liveFocusSeconds,
        liveFocusStartedAtMillis,
    ) {
        buildReportsDashboardData(
            period = selectedPeriod,
            currentTimeMillis = currentTimeMillis,
            usageSummary = summary,
            dailyUsage = breakdown,
            usageHistory = usageHistory,
            blockedAttemptLogs = blockedAttemptLogs,
            manualStudySessions = manualStudySessions,
            pomodoroHistory = pomodoroHistory,
            todoTasks = todoTasks,
            dailyStudyGoalMinutes = dailyStudyGoalMinutes,
            trackedApps = trackedApps,
            launcherPackages = launcherPackages,
            liveFocusSeconds = liveFocusSeconds,
            liveFocusStartedAtMillis = liveFocusStartedAtMillis,
        )
    }
    val periodLabel = when (selectedPeriod) {
        ReportsPeriod.DAILY -> stringResource(
            R.string.reports_range_today,
            formatLongDate(reportData.endDate, language, locale),
        )
        ReportsPeriod.WEEKLY, ReportsPeriod.MONTHLY -> stringResource(
            R.string.reports_range_week,
            formatShortDate(reportData.startDate, language, locale),
            formatShortDate(reportData.endDate, language, locale),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ReportsHeader(onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ReportsPeriodSelector(
                selected = selectedPeriod,
                onSelect = { selectedPeriodKey = it.name },
            )
            if (selectedPeriod != ReportsPeriod.MONTHLY) {
                Text(
                    text = periodLabel,
                    style = FocusHarborTheme.typography.sub,
                    color = colors.secondaryText,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }

            if (!reportData.usageAccessGranted) {
                UsageAccessPromptCard(onRequestUsageAccess = onRequestUsageAccess)
            }

            ReportsStatGrid(data = reportData, locale = locale)

            if (reportData.usageAccessGranted && !reportData.hasActivity) {
                ReportsEmptyState()
            }

            if (selectedPeriod == ReportsPeriod.DAILY) {
                HourlyUsageCard(data = reportData, locale = locale)
            } else {
                DailyUsageCard(data = reportData, locale = locale)
            }

            PerAppUsageCard(
                apps = reportData.topApps,
                usageAccessGranted = reportData.usageAccessGranted,
                locale = locale,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BlockedAttemptsCard(
                    data = reportData,
                    locale = locale,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                FocusStreakCard(
                    data = reportData,
                    locale = locale,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
            Text(
                text = stringResource(R.string.reports_dns_count_unavailable),
                style = FocusHarborTheme.typography.xs,
                color = colors.secondaryText,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            StudyProgressCard(data = reportData, locale = locale)
            TodoProgressCard(data = reportData, locale = locale)

            Text(
                text = stringResource(R.string.reports_time_saved_formula),
                style = FocusHarborTheme.typography.xs,
                color = colors.secondaryText,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun ReportsHeader(onBack: () -> Unit) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Surface(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onBack),
            shape = RoundedCornerShape(10.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, colors.outline),
        ) {
            Box(contentAlignment = Alignment.Center) {
                FocusHarborIcon(
                    key = FocusHarborIcons.ACTION_BACK,
                    contentDescription = stringResource(R.string.setup_back),
                    size = 18.dp,
                    tint = colors.primaryText,
                )
            }
        }
        Text(
            text = stringResource(R.string.reports_title),
            style = typography.h3.copy(fontSize = 19.sp),
            color = colors.primaryText,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        )
        Spacer(Modifier.size(36.dp))
    }
}

@Composable
private fun ReportsPeriodSelector(
    selected: ReportsPeriod,
    onSelect: (ReportsPeriod) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        color = colors.surface,
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ReportsPeriod.values().forEach { period ->
                val isSelected = period == selected
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(13.dp))
                        .clickable { onSelect(period) },
                    shape = RoundedCornerShape(13.dp),
                    color = if (isSelected) colors.primaryForest else Color.Transparent,
                ) {
                    Text(
                        text = stringResource(periodTitleResource(period)),
                        style = typography.sm.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
                        color = if (isSelected) Color.White else colors.secondaryText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportsStatGrid(
    data: ReportsDashboardData,
    locale: Locale,
) {
    val granted = data.usageAccessGranted
    val screenValue = if (granted) {
        UsageStatsReader.formatHoursMinutes(data.totalScreenTimeSeconds)
    } else {
        stringResource(R.string.reports_not_tracked)
    }
    val screenSubtitle = when {
        !granted -> null
        data.period == ReportsPeriod.DAILY -> stringResource(R.string.reports_sub_today)
        else -> stringResource(
            R.string.reports_sub_daily_average,
            UsageStatsReader.formatHoursMinutes(data.averageScreenTimeSeconds),
        )
    }
    val studyTimed = (data.totalStudyMinutes - data.manualStudyMinutes).coerceAtLeast(0)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ReportsStatCard(
                label = stringResource(R.string.reports_card_screen_time),
                value = screenValue,
                subtitle = screenSubtitle?.let { localizeDigits(it, locale) },
                valueIsPlaceholder = !granted,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            ReportsStatCard(
                label = stringResource(R.string.reports_card_time_saved),
                value = UsageStatsReader.formatHoursMinutes(data.timeSavedSeconds),
                subtitle = stringResource(R.string.reports_sub_time_saved),
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ReportsStatCard(
                label = stringResource(R.string.reports_focus_time),
                value = UsageStatsReader.formatHoursMinutes(data.totalFocusMinutes * 60L),
                subtitle = localizeDigits(
                    stringResource(R.string.reports_sub_pomodoro_sessions, data.focusSessionCount),
                    locale,
                ),
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            ReportsStatCard(
                label = stringResource(R.string.reports_study_time),
                value = UsageStatsReader.formatHoursMinutes(data.totalStudyMinutes * 60L),
                subtitle = stringResource(
                    R.string.reports_sub_study_split,
                    UsageStatsReader.formatHoursMinutes(studyTimed * 60L),
                    UsageStatsReader.formatHoursMinutes(data.manualStudyMinutes * 60L),
                ),
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun ReportsStatCard(
    label: String,
    value: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    valueIsPlaceholder: Boolean = false,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    ReportsCardShell(modifier = modifier) {
        Text(
            text = label.uppercase(),
            style = typography.xs.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp),
            color = colors.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = typography.h3.copy(
                fontSize = if (valueIsPlaceholder) 15.sp else 24.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = typography.xs,
                color = colors.secondaryText,
            )
        }
    }
}

@Composable
private fun ReportsCardShell(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = content,
        )
    }
}

@Composable
private fun HourlyUsageCard(data: ReportsDashboardData, locale: Locale) {
    val colors = FocusHarborTheme.colors
    ReportsChartCard(
        title = stringResource(R.string.reports_hour_chart_title),
        subtitle = stringResource(R.string.reports_sub_today),
    ) {
        if (!data.usageAccessGranted) {
            Text(
                text = stringResource(R.string.reports_usage_access_explainer),
                style = FocusHarborTheme.typography.sm,
                color = colors.secondaryText,
            )
        } else {
            ReportsBarChart(
                values = data.hourlyScreenTimeSeconds,
                labels = List(24) { hour ->
                    if (hour % 3 == 0) localizeDigits("%02d".format(hour), locale) else ""
                },
                barColor = colors.primarySage,
                compactLabels = true,
                locale = locale,
            )
        }
    }
}

@Composable
private fun DailyUsageCard(data: ReportsDashboardData, locale: Locale) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val averageText = UsageStatsReader.formatHoursMinutes(data.averageScreenTimeSeconds)
    val savedText = UsageStatsReader.formatHoursMinutes(data.timeSavedSeconds)
    ReportsChartCard(
        title = stringResource(R.string.reports_day_chart_title),
        subtitle = stringResource(
            if (data.period == ReportsPeriod.WEEKLY) R.string.reports_last_7_days else R.string.reports_last_30_days,
        ),
    ) {
        if (!data.usageAccessGranted) {
            Text(
                text = stringResource(R.string.reports_usage_access_explainer),
                style = typography.sm,
                color = colors.secondaryText,
            )
        } else {
            ReportsBarChart(
                values = data.days.map { it.screenTimeSeconds },
                labels = data.days.map { barLabel(it.date, data.period, locale) },
                barColor = colors.primarySage,
                compactLabels = data.period == ReportsPeriod.MONTHLY,
                locale = locale,
            )
            Text(
                text = localizeDigits(stringResource(R.string.reports_summary_line, averageText, savedText), locale),
                style = typography.sm,
                color = colors.primaryText,
            )
        }
    }
}

@Composable
private fun ReportsChartCard(
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = typography.sm.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                    color = colors.primaryText,
                )
                Text(
                    text = subtitle,
                    style = typography.xs,
                    color = colors.secondaryText,
                )
            }
            content()
        }
    }
}

private val CHART_HEIGHT = 140.dp
private val CHART_AXIS_WIDTH = 24.dp

private data class UsageAxis(val maxSeconds: Long, val ticks: List<Long>)

private val AXIS_STEP_OPTIONS_SECONDS = longArrayOf(
    15L * 60L, 30L * 60L, 60L * 60L, 2L * 60L * 60L, 3L * 60L * 60L, 4L * 60L * 60L, 6L * 60L * 60L, 8L * 60L * 60L,
)
private const val AXIS_MAX_TICKS = 4L

/**
 * Picks a tick step so the axis has at most [AXIS_MAX_TICKS] lines. The top of the axis is the
 * largest value rounded up to a whole step, so a 2 hour peak ends at 2h and an 8 hour peak at 8h.
 */
private fun chooseUsageAxis(maxUsageSeconds: Long): UsageAxis {
    if (maxUsageSeconds <= 0L) return UsageAxis(maxSeconds = 3_600L, ticks = listOf(3_600L))
    val step = AXIS_STEP_OPTIONS_SECONDS.firstOrNull { option ->
        (maxUsageSeconds + option - 1L) / option <= AXIS_MAX_TICKS
    } ?: AXIS_STEP_OPTIONS_SECONDS.last()
    val count = (maxUsageSeconds + step - 1L) / step
    return UsageAxis(
        maxSeconds = count * step,
        ticks = (1L..count).map { it * step },
    )
}

@Composable
private fun ReportsBarChart(
    values: List<Long>,
    labels: List<String>,
    barColor: Color,
    compactLabels: Boolean,
    locale: Locale,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val axis = remember(values) { chooseUsageAxis(values.maxOrNull() ?: 0L) }
    val axisMax = axis.maxSeconds.toFloat()
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(CHART_HEIGHT),
        ) {
            // Left axis: hour / minute labels aligned with the dashed guide lines.
            Box(
                modifier = Modifier
                    .width(CHART_AXIS_WIDTH)
                    .fillMaxHeight(),
            ) {
                axis.ticks.forEach { tickSeconds ->
                    val fromTop = CHART_HEIGHT * (1f - tickSeconds.toFloat() / axisMax)
                    Text(
                        text = localizeDigits(UsageStatsReader.formatHoursMinutes(tickSeconds), locale),
                        style = typography.xs.copy(fontSize = 9.sp),
                        color = colors.secondaryText,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-4).dp, y = fromTop - 6.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                // Vertical axis line and dashed horizontal guides at every tick.
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 1.dp.toPx()
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
                    axis.ticks.forEach { tickSeconds ->
                        val y = size.height * (1f - tickSeconds.toFloat() / axisMax)
                        drawLine(
                            color = colors.outline,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = strokePx,
                            pathEffect = dash,
                        )
                    }
                    drawLine(
                        color = colors.secondaryText.copy(alpha = 0.5f),
                        start = Offset(0f, 0f),
                        end = Offset(0f, size.height),
                        strokeWidth = strokePx,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(if (compactLabels) 1.dp else 2.dp),
                ) {
                    values.forEach { value ->
                        val isActive = value > 0L
                        val barHeight: Dp = if (isActive) {
                            (CHART_HEIGHT * (value.toFloat() / axisMax)).coerceAtLeast(4.dp)
                        } else {
                            2.dp
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(barHeight)
                                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                .background(if (isActive) barColor else colors.outline),
                        )
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(CHART_AXIS_WIDTH))
            ReportsBarLabels(
                labels = labels,
                compact = compactLabels,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ReportsBarLabels(
    labels: List<String>,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val typography = FocusHarborTheme.typography
    val colors = FocusHarborTheme.colors
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 2.dp),
    ) {
        labels.forEach { label ->
            Text(
                text = label,
                style = typography.xs.copy(fontSize = if (compact) 8.sp else 11.sp),
                color = colors.secondaryText,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .weight(1f)
                    .wrapContentWidth(unbounded = true),
            )
        }
    }
}

/** Weekly bars show the weekday name (e.g. FRI); monthly bars show the day of the month. */
private fun barLabel(date: LocalDate, period: ReportsPeriod, locale: Locale): String {
    return if (period == ReportsPeriod.MONTHLY) {
        localizeDigits(date.dayOfMonth.toString(), locale)
    } else {
        DateTimeFormatter.ofPattern("EEE", locale).format(date).uppercase()
    }
}

@Composable
private fun PerAppUsageCard(
    apps: List<ReportsAppUsage>,
    usageAccessGranted: Boolean,
    locale: Locale,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.reports_daily_app_usage),
                style = typography.sm.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                color = colors.primaryText,
            )
            Text(
                text = localizeDigits(stringResource(R.string.reports_top_apps, TOP_APP_LIMIT), locale),
                style = typography.xs,
                color = colors.secondaryText,
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f)),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (apps.isEmpty()) {
                    Text(
                        text = stringResource(
                            if (usageAccessGranted) R.string.reports_no_app_usage else R.string.reports_usage_access_explainer,
                        ),
                        style = typography.sm,
                        color = colors.secondaryText,
                    )
                } else {
                    val maxSeconds = apps.maxOf { it.foregroundSeconds }.coerceAtLeast(1L)
                    apps.forEach { app ->
                        PerAppUsageRow(app = app, maxSeconds = maxSeconds, locale = locale)
                    }
                }
            }
        }
    }
}

@Composable
private fun PerAppUsageRow(app: ReportsAppUsage, maxSeconds: Long, locale: Locale) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val fraction = (app.foregroundSeconds.toFloat() / maxSeconds.toFloat()).coerceIn(0.02f, 1f)
    val barColor = if (app.isLimited) colors.warning else colors.primarySage
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppIcon(
            packageName = app.packageName,
            size = 38.dp,
            cornerRadius = 11.dp,
            fallbackAbbr = app.appLabel.take(2),
            contentDescription = null,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = app.appLabel,
                    style = typography.sm.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = localizeDigits(UsageStatsReader.formatHoursMinutes(app.foregroundSeconds), locale),
                        style = typography.xs,
                        color = colors.secondaryText,
                    )
                    if (app.isLimited) {
                        Text(
                            text = " · ",
                            style = typography.xs,
                            color = colors.secondaryText,
                        )
                        Text(
                            text = stringResource(R.string.reports_limited_tag),
                            style = typography.xs.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.warning,
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.outline.copy(alpha = 0.6f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(barColor),
                )
            }
        }
    }
}

@Composable
private fun BlockedAttemptsCard(
    data: ReportsDashboardData,
    locale: Locale,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    ReportsCardShell(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.reports_blocked_attempts).uppercase(),
                style = typography.xs.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp),
                color = colors.secondaryText,
                modifier = Modifier.weight(1f),
            )
            FocusHarborIcon(
                key = FocusHarborIcons.PROTECTION_ON,
                contentDescription = null,
                size = 20.dp,
                tint = colors.primaryForest,
            )
        }
        Text(
            text = localizeDigits(data.blockedAttempts.toString(), locale),
            style = typography.h3.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
            color = colors.primaryText,
        )
        Text(
            text = localizeDigits(
                stringResource(
                    R.string.reports_blocked_breakdown,
                    data.blockedReelsAttempts,
                    data.blockedAppAttempts,
                ),
                locale,
            ),
            style = typography.xs,
            color = colors.secondaryText,
        )
    }
}

@Composable
private fun FocusStreakCard(
    data: ReportsDashboardData,
    locale: Locale,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    ReportsCardShell(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.reports_focus_streak).uppercase(),
                style = typography.xs.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp),
                color = colors.secondaryText,
                modifier = Modifier.weight(1f),
            )
            FocusHarborIcon(
                key = FocusHarborIcons.TRENDING_UP,
                contentDescription = null,
                size = 20.dp,
                tint = colors.clay,
            )
        }
        Text(
            text = localizeDigits(
                stringResource(R.string.reports_focus_streak_days, data.focusStreakDays),
                locale,
            ),
            style = typography.h3.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
            color = colors.primaryText,
        )
        Text(
            text = localizeDigits(
                stringResource(R.string.reports_best_streak, data.bestFocusStreakDays),
                locale,
            ),
            style = typography.xs,
            color = colors.secondaryText,
        )
    }
}

@Composable
private fun StudyProgressCard(data: ReportsDashboardData, locale: Locale) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    ReportsCardShell(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.reports_study_progress),
                style = typography.sm.copy(fontWeight = FontWeight.SemiBold),
                color = colors.primaryText,
            )
            Text(
                text = localizeDigits("${(data.studyProgress * 100f).toInt()}%", locale),
                style = typography.sm.copy(fontWeight = FontWeight.Bold),
                color = colors.primaryForest,
            )
        }
        Text(
            text = localizeDigits(
                stringResource(
                    R.string.reports_goal_progress,
                    UsageStatsReader.formatHoursMinutes(data.totalStudyMinutes * 60L),
                    UsageStatsReader.formatHoursMinutes(data.studyGoalMinutes * 60L),
                ),
                locale,
            ),
            style = typography.xs,
            color = colors.secondaryText,
        )
        ReportsProgressBar(progress = data.studyProgress, color = colors.primaryForest)
    }
}

@Composable
private fun TodoProgressCard(data: ReportsDashboardData, locale: Locale) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val progress = if (data.totalTodos <= 0) 0f else {
        (data.completedTodos.toFloat() / data.totalTodos.toFloat()).coerceIn(0f, 1f)
    }
    ReportsCardShell(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.reports_todo_progress),
                style = typography.sm.copy(fontWeight = FontWeight.SemiBold),
                color = colors.primaryText,
            )
            Text(
                text = localizeDigits(
                    stringResource(R.string.reports_todo_count, data.completedTodos, data.totalTodos),
                    locale,
                ),
                style = typography.xs,
                color = colors.secondaryText,
            )
        }
        ReportsProgressBar(progress = progress, color = colors.primaryForest)
    }
}

@Composable
private fun ReportsProgressBar(progress: Float, color: Color) {
    val colors = FocusHarborTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(colors.outline.copy(alpha = 0.6f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(4.dp))
                .background(color),
        )
    }
}

@Composable
private fun UsageAccessPromptCard(onRequestUsageAccess: () -> Unit) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FocusHarborTheme.metrics.cardCornerRadius),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Text(
                text = stringResource(R.string.hero_enable_usage_access),
                style = typography.h3.copy(fontSize = 15.sp),
                color = colors.primaryText,
            )
            Text(
                text = stringResource(R.string.reports_usage_access_explainer),
                style = typography.sm,
                color = colors.secondaryText,
            )
            Button(
                onClick = onRequestUsageAccess,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primaryForest,
                    contentColor = Color.White,
                ),
            ) {
                Text(text = stringResource(R.string.setup_open_settings), style = typography.btn)
            }
        }
    }
}

@Composable
private fun ReportsEmptyState() {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FocusHarborTheme.metrics.cardCornerRadius),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            FocusHarborIcon(
                key = FocusHarborIcons.REPORTS,
                contentDescription = null,
                size = 25.dp,
                tint = colors.secondaryText,
            )
            Text(
                text = stringResource(R.string.reports_empty_period),
                style = typography.sm.copy(fontWeight = FontWeight.Bold),
                color = colors.primaryText,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.reports_empty_hint),
                style = typography.xs,
                color = colors.secondaryText,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private const val TOP_APP_LIMIT = 5

private fun periodTitleResource(period: ReportsPeriod): Int = when (period) {
    ReportsPeriod.DAILY -> R.string.reports_period_daily
    ReportsPeriod.WEEKLY -> R.string.reports_period_weekly
    ReportsPeriod.MONTHLY -> R.string.reports_period_monthly
}

private fun formatLongDate(date: LocalDate, language: String, locale: Locale): String {
    val pattern = if (language == "bn") "EEEE, d MMMM" else "EEEE, MMMM d"
    return localizeDigits(DateTimeFormatter.ofPattern(pattern, locale).format(date), locale)
}

private fun formatShortDate(date: LocalDate, language: String, locale: Locale): String {
    val pattern = if (language == "bn") "d MMM" else "MMM d"
    return localizeDigits(DateTimeFormatter.ofPattern(pattern, locale).format(date), locale)
}

private fun localizeDigits(text: String, locale: Locale): String {
    if (!locale.language.equals("bn", ignoreCase = true)) return text
    val bengaliDigits = "০১২৩৪৫৬৭৮৯"
    return buildString(text.length) {
        text.forEach { character ->
            append(if (character in '0'..'9') bengaliDigits[character - '0'] else character)
        }
    }
}
