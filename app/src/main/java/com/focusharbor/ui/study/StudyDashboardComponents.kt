package com.focusharbor.ui.study

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusharbor.R
import com.focusharbor.data.db.entity.AppPreferencesEntity
import com.focusharbor.data.db.entity.PomodoroSessionEntity
import com.focusharbor.data.db.entity.StudySessionEntity
import com.focusharbor.data.db.entity.SubjectEntity
import com.focusharbor.data.db.entity.TodoTaskEntity
import com.focusharbor.data.repository.AppPreferencesRepository
import com.focusharbor.data.repository.StudyDataRepository
import com.focusharbor.platform.LaunchableAppInfo
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import androidx.compose.runtime.withFrameNanos

/** Prototype-matched Study dashboard. The timer engine itself stays in StudySessionController. */
@Composable
internal fun StudyHeader(onOpenSettings: () -> Unit) {
    val colors = FocusHarborTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.screen_study_mode),
            style = FocusHarborTheme.typography.h2,
            color = colors.primaryText,
        )
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.primarySage.copy(alpha = 0.14f))
                .clickable(onClick = onOpenSettings),
            contentAlignment = Alignment.Center,
        ) {
            FocusHarborIcon(
                key = FocusHarborIcons.NAV_SETTINGS,
                contentDescription = stringResource(R.string.study_settings_title),
                size = 20.dp,
                tint = colors.forestText,
            )
        }
    }
}

@Composable
internal fun StudySummaryHero(
    todayMinutes: Int,
    goalMinutes: Int,
    subjectMinutes: Map<String?, Int>,
    subjectMap: Map<String, SubjectEntity>,
) {
    val colors = FocusHarborTheme.colors
    val progress = if (goalMinutes > 0) (todayMinutes.toFloat() / goalMinutes).coerceIn(0f, 1f) else 0f
    val percent = (progress * 100).roundToInt()
    val totalBySubject = subjectMinutes.values.sum()
    val arcs = subjectMinutes.entries
        .filter { it.value > 0 }
        .sortedByDescending { it.value }
        .map { (id, minutes) ->
            val color = id?.let { subjectMap[it]?.color }?.let(::parseColor) ?: colors.tertiaryMoss
            color to (if (totalBySubject > 0) minutes.toFloat() / totalBySubject else 0f)
        }
    val freeformLabel = stringResource(R.string.study_freeform)
    val splitParts = subjectMinutes.entries
        .filter { it.value > 0 }
        .sortedByDescending { it.value }
        .map { (id, minutes) ->
            val name = id?.let { subjectMap[it]?.name } ?: freeformLabel
            "${name.ifBlank { freeformLabel }} ${formatMinutes(minutes)}"
        }
    val split = splitParts.joinToString(" · ")

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.glass,
        border = BorderStroke(1.dp, colors.glassBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = stringResource(R.string.study_summary_today),
                    style = FocusHarborTheme.typography.tinyLabel,
                    color = colors.secondaryText,
                )
                Text(
                    text = if (todayMinutes > 0) {
                        stringResource(R.string.study_summary_studied, formatMinutes(todayMinutes))
                    } else {
                        stringResource(R.string.study_summary_empty)
                    },
                    style = FocusHarborTheme.typography.h3.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = split.ifBlank { stringResource(R.string.study_summary_empty_detail) },
                    style = FocusHarborTheme.typography.xs,
                    color = colors.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            StudyGoalRing(
                progress = progress,
                arcs = arcs,
                size = 46.dp,
                centerText = "$percent%",
                centerSubtext = null,
                centerFontSize = 10.5.sp,
                centerBackground = colors.background,
            )
        }
    }
}

@Composable
internal fun StudyPomodoroCard(
    preferences: AppPreferencesEntity,
    selectedSubject: SubjectEntity?,
    todaySubjectMinutes: Map<String?, Int>,
    onChooseSubject: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleNotificationBlock: (Boolean) -> Unit,
    onUpdatePomodoroSettings: (focus: Int, shortBreak: Int, longBreak: Int, longBreakEvery: Int) -> Unit,
    onStartFocusSession: (focusMinutes: Int) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val (focusMinutes, updateFocusMinutes) = rememberOptimisticRulerValue(
        sourceValue = preferences.pomodoroFocusMinutes,
        minValue = 5,
        maxValue = 90,
        onCommit = { focus ->
            onUpdatePomodoroSettings(
                focus,
                preferences.pomodoroShortBreakMinutes,
                preferences.pomodoroLongBreakMinutes,
                preferences.pomodoroLongBreakEvery,
            )
        },
    )
    val allowedCount = AppPreferencesRepository.parseStudyAllowedApps(preferences.studyAllowedAppsJson).size
    val subjectName = selectedSubject?.name ?: stringResource(R.string.study_freeform)
    val subjectMinutes = selectedSubject?.let { todaySubjectMinutes[it.id] ?: 0 } ?: (todaySubjectMinutes[null] ?: 0)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.study_pomodoro_title),
                style = typography.sm.copy(fontWeight = FontWeight.Bold),
                color = colors.secondaryText,
            )
            Text(
                text = String.format(Locale.ROOT, "%02d:00", focusMinutes),
                style = typography.pomoBig.copy(fontSize = 42.sp, fontWeight = FontWeight.ExtraBold),
                color = colors.primaryText,
            )
            StudyRuler(
                minValue = 5,
                maxValue = 90,
                step = 1,
                selectedValue = focusMinutes,
                majorStep = 5,
                // The prototype ruler selects every minute, even though settings +/- steps by five.
                selectionStep = 1,
                tickWidth = 9.dp,
                accessibilityLabel = stringResource(R.string.study_setting_focus),
                onValueChange = updateFocusMinutes,
            )
            Text(
                text = stringResource(
                    R.string.study_pomodoro_caption,
                    subjectName,
                    focusMinutes,
                    preferences.pomodoroShortBreakMinutes,
                ),
                style = typography.xs.copy(fontWeight = FontWeight.SemiBold),
                color = colors.secondaryText,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StudyDurationChip(
                    modifier = Modifier.weight(1f),
                    minutes = 25,
                    title = stringResource(R.string.study_preset_pomodoro),
                    selected = focusMinutes == 25,
                    onClick = { updateFocusMinutes(25) },
                )
                StudyDurationChip(
                    modifier = Modifier.weight(1f),
                    minutes = 50,
                    title = stringResource(R.string.study_preset_focus),
                    selected = focusMinutes == 50,
                    onClick = { updateFocusMinutes(50) },
                )
                StudyDurationChip(
                    modifier = Modifier.weight(1f),
                    minutes = 90,
                    title = stringResource(R.string.study_preset_deep),
                    selected = focusMinutes == 90,
                    onClick = { updateFocusMinutes(90) },
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                StudyFeatureRow(
                    iconKey = FocusHarborIcons.NAV_STUDY,
                    title = stringResource(R.string.study_subject_row_title),
                    subtitle = if (selectedSubject == null) {
                        stringResource(R.string.study_no_subject_freeform)
                    } else {
                        stringResource(R.string.study_subject_today_time, formatMinutes(subjectMinutes))
                    },
                    onClick = onChooseSubject,
                )
                StudyFeatureRow(
                    iconKey = "grid",
                    title = stringResource(R.string.study_allowed_apps),
                    subtitle = if (allowedCount > 0) {
                        stringResource(R.string.study_allowed_apps_usable_count, allowedCount)
                    } else {
                        stringResource(R.string.study_allowed_apps_none_yet)
                    },
                    onClick = onOpenSettings,
                )
                StudyFeatureRow(
                    iconKey = FocusHarborIcons.BELL_OFF,
                    title = stringResource(R.string.study_notification_block),
                    subtitle = stringResource(
                        if (preferences.silenceDuringFocusSessionEnabled) R.string.study_notification_muted
                        else R.string.study_notification_arrive,
                    ),
                    onClick = null,
                    trailing = {
                        Switch(
                            checked = preferences.silenceDuringFocusSessionEnabled,
                            onCheckedChange = onToggleNotificationBlock,
                            colors = SwitchDefaults.colors(checkedThumbColor = colors.background, checkedTrackColor = colors.forestText),
                        )
                    },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                Button(
                    onClick = { onStartFocusSession(focusMinutes) },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.forestText, contentColor = colors.background),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FocusHarborIcon(FocusHarborIcons.PLAY, null, size = 16.dp, tint = colors.background)
                        Text(stringResource(R.string.study_start_session), style = typography.btn)
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyFeatureRow(
    iconKey: String,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = FocusHarborTheme.colors
    val rowModifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(colors.elevatedSurface.copy(alpha = if (colors.isDark) 0.72f else 0.55f))
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    Row(
        modifier = rowModifier.padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(
            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(colors.primarySage.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            FocusHarborIcon(iconKey, null, size = 17.dp, tint = colors.forestText)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = FocusHarborTheme.typography.xs, color = colors.secondaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) {
            trailing()
        } else {
            FocusHarborIcon(FocusHarborIcons.CHEVRON_RIGHT, null, size = 17.dp, tint = colors.secondaryText)
        }
    }
}

@Composable
private fun StudyDurationChip(
    modifier: Modifier,
    minutes: Int,
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = modifier.height(52.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) colors.primarySage.copy(alpha = 0.15f) else colors.background.copy(alpha = 0.28f),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) colors.primaryText else colors.outline),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(stringResource(R.string.study_minutes_short, minutes), style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.ExtraBold), color = if (selected) colors.primaryText else colors.secondaryText)
            Text(title, style = FocusHarborTheme.typography.tinyLabel, color = if (selected) colors.primaryText else colors.secondaryText, maxLines = 1)
        }
    }
}

/** Keeps an in-progress ruler choice visible while its asynchronous preference/Room write settles. */
@Composable
private fun rememberOptimisticRulerValue(
    sourceValue: Int,
    minValue: Int,
    maxValue: Int,
    onCommit: (Int) -> Unit,
): Pair<Int, (Int) -> Unit> {
    val initialValue = sourceValue.coerceIn(minValue, maxValue)
    var selectedValue by remember(minValue, maxValue) { mutableIntStateOf(initialValue) }
    var pendingValue by remember(minValue, maxValue) { mutableStateOf<Int?>(null) }
    val latestSourceValue by rememberUpdatedState(sourceValue.coerceIn(minValue, maxValue))
    val latestOnCommit by rememberUpdatedState(onCommit)

    LaunchedEffect(sourceValue, pendingValue, minValue, maxValue) {
        val incoming = sourceValue.coerceIn(minValue, maxValue)
        val pending = pendingValue
        if (pending == null) {
            selectedValue = incoming
        } else if (pending == incoming) {
            // Let any already queued stale persistence emission land before accepting the echo.
            delay(750)
            if (pendingValue == pending && latestSourceValue == pending) {
                selectedValue = pending
                pendingValue = null
            }
        }
    }
    LaunchedEffect(pendingValue, sourceValue, minValue, maxValue) {
        val requested = pendingValue ?: return@LaunchedEffect
        delay(10_000)
        if (pendingValue == requested && latestSourceValue != requested) {
            selectedValue = latestSourceValue
            pendingValue = null
        }
    }

    val updateValue: (Int) -> Unit = { requested ->
        val safe = requested.coerceIn(minValue, maxValue)
        if (safe != selectedValue) {
            selectedValue = safe
            // Keep the latest gesture authoritative until storage echoes it back.
            pendingValue = safe
            latestOnCommit(safe)
        }
    }
    return selectedValue to updateValue
}

@Composable
private fun StudyRuler(
    minValue: Int,
    maxValue: Int,
    step: Int,
    selectedValue: Int,
    majorStep: Int,
    selectionStep: Int = step,
    tickWidth: Dp,
    accessibilityLabel: String,
    hourLabels: Boolean = false,
    enabled: Boolean = true,
    onValueChange: (Int) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val safeStep = step.coerceAtLeast(1)
    val selectionSteps = (selectionStep.toFloat() / safeStep).roundToInt().coerceAtLeast(1)
    val safeSelectionStep = selectionSteps * safeStep
    val itemCount = ((maxValue - minValue) / safeStep) + 1
    val lastTickValue = minValue + (itemCount - 1).coerceAtLeast(0) * safeStep
    val lastSelectableValue = minValue + ((lastTickValue - minValue) / safeSelectionStep) * safeSelectionStep
    fun snapToSelectionStep(value: Int): Int {
        val boundedValue = value.coerceIn(minValue, lastSelectableValue)
        val snappedOffset = ((boundedValue - minValue).toFloat() / safeSelectionStep).roundToInt() * safeSelectionStep
        return (minValue + snappedOffset).coerceIn(minValue, lastSelectableValue)
    }

    val safeValue = snapToSelectionStep(selectedValue)
    var displayedValue by remember(minValue, maxValue, step, selectionStep) { mutableIntStateOf(safeValue) }
    var dragOffsetPx by remember(minValue, maxValue, step, selectionStep) { mutableFloatStateOf(0f) }
    var dragStartValue by remember(minValue, maxValue, step, selectionStep) { mutableIntStateOf(safeValue) }
    var dragSourceValueAtStart by remember(minValue, maxValue, step, selectionStep) { mutableIntStateOf(safeValue) }
    var isDragging by remember(minValue, maxValue, step, selectionStep) { mutableStateOf(false) }
    var isSettling by remember(minValue, maxValue, step, selectionStep) { mutableStateOf(false) }
    var settleAnimationToken by remember(minValue, maxValue, step, selectionStep) { mutableIntStateOf(0) }
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val density = LocalDensity.current
    val tickWidthPx = with(density) { tickWidth.toPx() }.coerceAtLeast(1f)
    val dragOffsetDp = with(density) { dragOffsetPx.toDp() }
    val latestDisplayedValue by rememberUpdatedState(displayedValue)
    val latestDragOffsetPx by rememberUpdatedState(dragOffsetPx)

    fun beginSettleAnimation() {
        if (kotlin.math.abs(dragOffsetPx) < 0.5f) {
            dragOffsetPx = 0f
            isSettling = false
        } else {
            isSettling = true
            settleAnimationToken += 1
        }
    }

    fun commitValue(value: Int) {
        val next = snapToSelectionStep(value)
        if (next != displayedValue) {
            displayedValue = next
            dragOffsetPx = 0f
            isSettling = false
            settleAnimationToken += 1
            latestOnValueChange(next)
        } else if (isSettling || kotlin.math.abs(dragOffsetPx) >= 0.5f) {
            // A tap/semantics action during a settle cancels it cleanly instead of leaving the
            // selected marker visibly between ticks.
            dragOffsetPx = 0f
            isSettling = false
            settleAnimationToken += 1
        }
    }

    LaunchedEffect(settleAnimationToken, minValue, maxValue, step, selectionStep) {
        if (!isSettling) return@LaunchedEffect
        val startOffset = dragOffsetPx
        val startNanos = withFrameNanos { it }
        while (true) {
            var frameNanos = startNanos
            withFrameNanos { frameNanos = it }
            val progress = ((frameNanos - startNanos) / 180_000_000f).coerceIn(0f, 1f)
            val smooth = progress * progress * (3f - 2f * progress)
            dragOffsetPx = startOffset * (1f - smooth)
            if (progress >= 1f) break
        }
        dragOffsetPx = 0f
        isSettling = false
    }

    LaunchedEffect(safeValue, isDragging, isSettling, minValue, maxValue, step, selectionStep) {
        if (!isDragging && !isSettling && safeValue != displayedValue) {
            displayedValue = safeValue
            dragOffsetPx = 0f
        }
    }

    val dragState = rememberDraggableState { delta ->
        if (enabled && isDragging) {
            val unconsumedDrag = dragOffsetPx + delta
            val movedTicks = (-unconsumedDrag / tickWidthPx).roundToInt()
            if (movedTicks == 0) {
                dragOffsetPx = unconsumedDrag
            } else {
                val next = snapToSelectionStep(displayedValue + movedTicks * safeStep)
                val actualTicks = (next - displayedValue) / safeStep
                if (actualTicks != 0) {
                    displayedValue = next
                    // Keep the sub-tick remainder, so slow drags remain continuous.
                    dragOffsetPx = unconsumedDrag + actualTicks * tickWidthPx
                } else {
                    // At either end of the range, don't accumulate hidden drag that can jump later.
                    dragOffsetPx = 0f
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(64.dp)) {
        // Capture the outer ruler width before entering the nested BoxScope below.
        val rulerWidth = maxWidth
        val rulerModifier = Modifier
            .fillMaxSize()
            .pointerInput(enabled, minValue, maxValue, safeStep, safeSelectionStep, tickWidthPx) {
                detectTapGestures { tap ->
                    if (enabled) {
                        val deltaTicks = ((tap.x - size.width / 2f - latestDragOffsetPx) / tickWidthPx).roundToInt()
                        commitValue(latestDisplayedValue + deltaTicks * safeStep)
                    }
                }
            }
            .semantics {
                contentDescription = accessibilityLabel
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = displayedValue.toFloat(),
                    range = minValue.toFloat()..lastSelectableValue.toFloat(),
                    steps = ((lastSelectableValue - minValue) / safeSelectionStep - 1).coerceAtLeast(0),
                )
                setProgress { requestedValue ->
                    if (enabled) {
                        commitValue(requestedValue.roundToInt())
                        true
                    } else {
                        false
                    }
                }
            }
            .draggable(
                state = dragState,
                orientation = Orientation.Horizontal,
                enabled = enabled,
                onDragStarted = {
                    // If a finger lands during the 180 ms settle, rebase the ruler at the tick
                    // actually under the centre marker. This cancels the animation without moving
                    // the drawn ticks, and lets the new drag continue from the visible position.
                    val sourceValue = displayedValue
                    if (isSettling) {
                        val visualTicks = (dragOffsetPx / tickWidthPx).roundToInt()
                        val visualCenterValue = snapToSelectionStep(sourceValue - visualTicks * safeStep)
                        val rebasedTicks = (visualCenterValue - sourceValue) / safeStep
                        displayedValue = visualCenterValue
                        dragOffsetPx += rebasedTicks * tickWidthPx
                        if (kotlin.math.abs(dragOffsetPx) < 0.5f) dragOffsetPx = 0f
                        isSettling = false
                        settleAnimationToken += 1
                    }
                    dragSourceValueAtStart = sourceValue
                    dragStartValue = displayedValue
                    isDragging = true
                },
                onDragStopped = { velocity ->
                    // Project at most four ticks, then animate the visual remainder back to the
                    // centre. The logical value is committed immediately; only the ruler artwork
                    // settles, so persistence never races the animation.
                    val currentValue = displayedValue
                    val offsetBeforeSettle = dragOffsetPx
                    val projectedTicks = (-velocity / tickWidthPx * 0.04f).roundToInt().coerceIn(-4, 4)
                    val settledValue = snapToSelectionStep(currentValue + projectedTicks * safeStep)
                    val projectedValueTicks = (settledValue - currentValue) / safeStep
                    displayedValue = settledValue
                    dragOffsetPx = offsetBeforeSettle + projectedValueTicks * tickWidthPx
                    isDragging = false
                    if (settledValue != dragStartValue || settledValue != dragSourceValueAtStart) {
                        latestOnValueChange(settledValue)
                    }
                    beginSettleAnimation()
                },
            )

        Box(modifier = rulerModifier) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerX = size.width / 2f
                val tickSizePx = tickWidth.toPx()
                val selectedIndex = ((displayedValue - minValue) / safeStep).coerceIn(0, itemCount - 1)
                for (index in 0 until itemCount) {
                    val value = minValue + index * safeStep
                    val x = centerX + (index - selectedIndex) * tickSizePx + dragOffsetPx
                    if (x < -tickSizePx || x > size.width + tickSizePx) continue
                    val major = value % majorStep == 0
                    val selected = value == displayedValue
                    val tickHeight = when {
                        selected -> 22.dp
                        major -> 18.dp
                        else -> 10.dp
                    }.toPx()
                    val stroke = when {
                        selected -> 2.5.dp
                        major -> 2.dp
                        else -> 1.5.dp
                    }.toPx()
                    val color = when {
                        selected -> colors.primaryText
                        major -> colors.secondaryText
                        else -> colors.outline
                    }
                    drawLine(
                        color = color,
                        start = Offset(x, size.height),
                        end = Offset(x, size.height - tickHeight),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }

            for (index in 0 until itemCount) {
                val value = minValue + index * safeStep
                if (value % majorStep != 0) continue
                val tickOffset = ((value - displayedValue) / safeStep).toFloat()
                val labelX = rulerWidth / 2 + tickWidth * tickOffset + dragOffsetDp - 18.dp
                Text(
                    text = if (hourLabels) stringResource(R.string.study_hours_short, value / 60) else value.toString(),
                    modifier = Modifier.offset(x = labelX, y = 7.dp).requiredWidth(36.dp),
                    style = FocusHarborTheme.typography.tinyLabel.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                    color = if (value == displayedValue) colors.primaryText else colors.secondaryText,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val x = size.width / 2f
                drawLine(
                    color = colors.forestText,
                    start = Offset(x, 6.dp.toPx()),
                    end = Offset(x, size.height - 6.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
internal fun StudyManualLogAction(onClick: () -> Unit) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = colors.glass,
        border = BorderStroke(1.dp, colors.glassBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(colors.primarySage.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                FocusHarborIcon(FocusHarborIcons.PENCIL, null, size = 17.dp, tint = colors.forestText)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.study_manual_log_action), style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText)
                Text(stringResource(R.string.study_manual_log_subtitle), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
            }
            FocusHarborIcon(FocusHarborIcons.CHEVRON_RIGHT, null, size = 18.dp, tint = colors.secondaryText)
        }
    }
}

@Composable
internal fun StudySegmentedTabs(selected: String, onSelect: (String) -> Unit) {
    val colors = FocusHarborTheme.colors
    val tabs = listOf(
        "insights" to R.string.study_tab_insights,
        "goals" to R.string.study_tab_goals,
        "subjects" to R.string.study_tab_subjects,
        "todo" to R.string.study_tab_todo,
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.6f)),
    ) {
        Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            tabs.forEach { (key, labelRes) ->
                val isSelected = selected == key
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (isSelected) colors.forestText else Color.Transparent)
                        .clickable { onSelect(key) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(labelRes),
                        style = FocusHarborTheme.typography.tab.copy(fontWeight = FontWeight.Bold),
                        color = if (isSelected) colors.background else colors.secondaryText,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
internal fun StudyInsightsTab(
    todayStudyDate: LocalDate,
    range: String,
    onRangeChange: (String) -> Unit,
    insightRecords: List<StudyRecord>,
    weekPoints: List<StudyDayPoint>,
    weekMinutes: Int,
    timelineRecords: List<StudyTimelineRecord>,
    subjectMap: Map<String, SubjectEntity>,
    onEditManualLog: (StudySessionEntity) -> Unit,
    onDeleteManualLog: (Long) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val locale = Locale.getDefault()
    val dateText = todayStudyDate.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale))
    val rangeLabel = stringResource(
        when (range) {
            "7d" -> R.string.study_range_last_7_days
            "30d" -> R.string.study_range_last_30_days
            else -> R.string.study_range_today
        },
    )
    val totalMinutes = insightRecords.sumOf { it.minutes }
    val timedMinutes = insightRecords.filterNot { it.isManual }.sumOf { it.minutes }
    val manualMinutes = insightRecords.filter { it.isManual }.sumOf { it.minutes }
    val subjectMinutes = insightRecords
        .groupBy { it.subjectId }
        .mapValues { (_, records) -> records.sumOf { it.minutes } }
        .filterValues { it > 0 }
        .toList()
        .sortedByDescending { it.second }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = dateText,
                modifier = Modifier.weight(1f),
                style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.SemiBold),
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            StudyRangeSelector(selected = range, onSelect = onRangeChange)
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StudyStatCard(
                modifier = Modifier.weight(1f),
                iconKey = FocusHarborIcons.TIMER,
                title = stringResource(R.string.study_time_title),
                value = formatMinutes(totalMinutes),
                subtitle = stringResource(R.string.study_timed_manual_split, formatMinutes(timedMinutes), formatMinutes(manualMinutes)),
            )
            StudyWeeklyLogCard(modifier = Modifier.weight(1f), points = weekPoints, weekMinutes = weekMinutes)
        }
        StudySubjectShareCard(parts = subjectMinutes, totalMinutes = totalMinutes, rangeLabel = rangeLabel, subjectMap = subjectMap)
        StudyTimelineCard(
            records = timelineRecords,
            todayStudyDate = todayStudyDate,
            subjectMap = subjectMap,
            onEditManualLog = onEditManualLog,
            onDeleteManualLog = onDeleteManualLog,
        )
    }
}

@Composable
private fun StudyRangeSelector(selected: String, onSelect: (String) -> Unit) {
    val colors = FocusHarborTheme.colors
    val options = listOf(
        "today" to R.string.study_range_today,
        "7d" to R.string.study_range_last_7_days,
        "30d" to R.string.study_range_last_30_days,
    )
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.surface)
            .border(1.dp, colors.outline.copy(alpha = 0.75f), CircleShape)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        options.forEach { (key, labelRes) ->
            val active = selected == key
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (active) colors.primarySage.copy(alpha = 0.2f) else Color.Transparent)
                    .clickable { onSelect(key) }
                    .padding(horizontal = 7.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(labelRes),
                    style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = FontWeight.Bold),
                    color = if (active) colors.primaryText else colors.secondaryText,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun StudyStatCard(modifier: Modifier, iconKey: String, title: String, value: String, subtitle: String) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = modifier.fillMaxHeight().heightIn(min = 116.dp),
        shape = RoundedCornerShape(16.dp),
        color = colors.glass,
        border = BorderStroke(1.dp, colors.glassBorder),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                FocusHarborIcon(iconKey, null, size = 15.dp, tint = colors.secondaryText)
                Text(title, style = FocusHarborTheme.typography.tinyLabel, color = colors.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(value, style = FocusHarborTheme.typography.h1, color = colors.primaryText, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = FocusHarborTheme.typography.tinyLabel, color = colors.secondaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun StudyWeeklyLogCard(modifier: Modifier = Modifier, points: List<StudyDayPoint>, weekMinutes: Int) {
    val colors = FocusHarborTheme.colors
    val maxMinutes = maxOf(points.maxOfOrNull { it.minutes } ?: 0, 60)
    Surface(
        modifier = modifier.fillMaxHeight().heightIn(min = 116.dp),
        shape = RoundedCornerShape(16.dp),
        color = colors.glass,
        border = BorderStroke(1.dp, colors.glassBorder),
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                FocusHarborIcon("bar-chart", null, size = 15.dp, tint = colors.secondaryText)
                Text(stringResource(R.string.study_weekly_log), style = FocusHarborTheme.typography.tinyLabel, color = colors.secondaryText, maxLines = 1)
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(58.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                points.forEachIndexed { index, point ->
                    val fraction = (point.minutes.toFloat() / maxMinutes).coerceIn(0f, 1f)
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Text(
                            text = formatStudyChartMinutes(point.minutes),
                            style = FocusHarborTheme.typography.tinyLabel.copy(fontSize = 9.sp),
                            color = colors.secondaryText,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp).height(35.dp),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(5.dp)).background(colors.outline.copy(alpha = 0.28f)))
                            if (fraction > 0f) {
                                Box(
                                    Modifier.fillMaxWidth()
                                        .height((35f * fraction).coerceAtLeast(4f).dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(if (index == points.lastIndex) colors.forestText else colors.primarySage),
                                )
                            }
                        }
                        Text(
                            point.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                            style = FocusHarborTheme.typography.tinyLabel.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp),
                            color = if (index == points.lastIndex) colors.forestText else colors.secondaryText,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
            Text(
                stringResource(R.string.study_week_chart_caption, formatStudySummaryMinutes(weekMinutes)),
                style = FocusHarborTheme.typography.xs.copy(fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
                color = colors.secondaryText,
                softWrap = true,
            )
        }
    }
}

@Composable
private fun StudySubjectShareCard(
    parts: List<Pair<String?, Int>>,
    totalMinutes: Int,
    rangeLabel: String,
    subjectMap: Map<String, SubjectEntity>,
) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.study_subject_share), modifier = Modifier.weight(1f), style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                Text(rangeLabel, style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
            }
            if (parts.isEmpty() || totalMinutes <= 0) {
                Text(stringResource(R.string.study_subject_share_empty, rangeLabel), style = FocusHarborTheme.typography.xs, color = colors.secondaryText, modifier = Modifier.padding(top = 8.dp))
            } else {
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    StudySubjectDonut(parts = parts, totalMinutes = totalMinutes, rangeLabel = rangeLabel, subjectMap = subjectMap)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        parts.forEach { (subjectId, minutes) ->
                            val subject = subjectId?.let { subjectMap[it] }
                            val name = subject?.name ?: stringResource(R.string.study_freeform)
                            val color = subject?.color?.let(::parseColor) ?: colors.tertiaryMoss
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Box(Modifier.size(9.dp).clip(CircleShape).background(color))
                                Text(name, modifier = Modifier.weight(1f), style = FocusHarborTheme.typography.xs, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${(minutes * 100 / totalMinutes).coerceIn(0, 100)}%", style = FocusHarborTheme.typography.xs.copy(fontWeight = FontWeight.SemiBold), color = colors.secondaryText)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudySubjectDonut(
    parts: List<Pair<String?, Int>>,
    totalMinutes: Int,
    rangeLabel: String,
    subjectMap: Map<String, SubjectEntity>,
) {
    val colors = FocusHarborTheme.colors
    Box(modifier = Modifier.size(108.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val strokeWidth = 17.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = androidx.compose.ui.geometry.Size(size.width - strokeWidth, size.height - strokeWidth)
            drawArc(
                color = colors.outline.copy(alpha = 0.35f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth),
            )
            var start = -90f
            parts.forEach { (subjectId, minutes) ->
                val sweep = 360f * minutes / totalMinutes.coerceAtLeast(1)
                if (sweep > 0f) {
                    val color = subjectId?.let { subjectMap[it]?.color }?.let(::parseColor) ?: colors.tertiaryMoss
                    drawArc(
                        color = color,
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                    )
                    start += sweep
                }
            }
        }
        Column(
            modifier = Modifier.size(74.dp).clip(CircleShape).background(colors.surface),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(formatMinutes(totalMinutes), style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.ExtraBold), color = colors.primaryText, maxLines = 1, softWrap = false)
            Text(rangeLabel, style = FocusHarborTheme.typography.tinyLabel.copy(fontSize = 9.sp), color = colors.secondaryText, maxLines = 1)
        }
    }
}

@Composable
private fun StudyTimelineCard(
    records: List<StudyTimelineRecord>,
    todayStudyDate: LocalDate,
    subjectMap: Map<String, SubjectEntity>,
    onEditManualLog: (StudySessionEntity) -> Unit,
    onDeleteManualLog: (Long) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    var expanded by rememberSaveable { mutableStateOf(false) }
    val groups = records
        .groupBy { StudyDataRepository.studyDayKey(it.startedAtMs) }
        .toList()
        .sortedByDescending { it.first }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.glass,
        border = BorderStroke(1.dp, colors.glassBorder),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    stringResource(R.string.study_timeline_title),
                    modifier = Modifier.weight(1f),
                    style = FocusHarborTheme.typography.h3,
                    color = colors.primaryText,
                )
                Box(
                    modifier = Modifier.size(36.dp).clip(CircleShape).background(colors.primarySage.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    FocusHarborIcon(
                        key = if (expanded) "chevron-up" else "chevron-down",
                        contentDescription = stringResource(
                            if (expanded) R.string.study_timeline_collapse else R.string.study_timeline_expand,
                        ),
                        size = 18.dp,
                        tint = colors.forestText,
                    )
                }
            }
            if (expanded) {
                Text(stringResource(R.string.study_timeline_subtitle), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
                if (groups.isEmpty()) {
                    Text(stringResource(R.string.study_timeline_empty), style = FocusHarborTheme.typography.sm, color = colors.secondaryText, modifier = Modifier.padding(vertical = 8.dp))
                } else {
                    groups.forEach { (dayKey, dayRecords) ->
                        val date = LocalDate.parse(dayKey)
                        val dayLabel = when (date) {
                            todayStudyDate -> stringResource(R.string.study_today)
                            todayStudyDate.minusDays(1) -> stringResource(R.string.study_yesterday)
                            else -> date.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()))
                        }
                        Text(dayLabel, style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = FontWeight.Bold), color = colors.secondaryText, modifier = Modifier.padding(top = 4.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(colors.background.copy(alpha = if (colors.isDark) 0.48f else 0.45f)),
                        ) {
                            dayRecords.forEachIndexed { index, record ->
                                StudyTimelineRow(
                                    record = record,
                                    subjectMap = subjectMap,
                                    isToday = date == todayStudyDate,
                                    onEditManualLog = onEditManualLog,
                                    onDeleteManualLog = onDeleteManualLog,
                                )
                                if (index != dayRecords.lastIndex) {
                                    Box(Modifier.fillMaxWidth().padding(start = 48.dp, end = 12.dp).height(1.dp).background(colors.outline.copy(alpha = 0.4f)))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyTimelineRow(
    record: StudyTimelineRecord,
    subjectMap: Map<String, SubjectEntity>,
    isToday: Boolean,
    onEditManualLog: (StudySessionEntity) -> Unit,
    onDeleteManualLog: (Long) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val isBreak = record.kind == "short_break" || record.kind == "long_break"
    val isManual = record.kind == "manual"
    val manualEntity = record.manualEntity
    val subjectName = record.subjectId?.let { subjectMap[it]?.name } ?: stringResource(R.string.study_freeform)
    val title = when (record.kind) {
        "short_break" -> stringResource(R.string.study_phase_short_break)
        "long_break" -> stringResource(R.string.study_phase_long_break)
        "manual" -> record.subjectId?.let { subjectMap[it]?.name } ?: stringResource(R.string.study_manual_log)
        else -> stringResource(R.string.study_timeline_focus_title, subjectName)
    }
    val time = Instant.ofEpochMilli(record.startedAtMs)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
    val earlySuffix = if (record.status == "stopped_early") " · ${stringResource(R.string.study_stopped_early)}" else ""
    val plannedSuffix = if (isBreak && record.plannedMinutes != null && record.plannedMinutes > 0) {
        " · ${stringResource(R.string.study_planned_minutes, formatMinutes(record.plannedMinutes))}"
    } else {
        ""
    }
    val detail = "${time} · ${formatMinutes(record.minutes)}$earlySuffix$plannedSuffix"
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(
                if (isManual) colors.clay.copy(alpha = 0.18f) else colors.primarySage.copy(alpha = 0.16f),
            ),
            contentAlignment = Alignment.Center,
        ) {
            FocusHarborIcon(
                key = when {
                    isBreak -> "coffee"
                    isManual -> FocusHarborIcons.PENCIL
                    else -> FocusHarborIcons.TIMER
                },
                contentDescription = null,
                size = 16.dp,
                tint = if (isManual) colors.clay else colors.forestText,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, style = FocusHarborTheme.typography.tinyLabel, color = colors.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        when {
            isManual && isToday && manualEntity != null -> {
                TimelineIconAction(icon = FocusHarborIcons.PENCIL, tint = colors.forestText, onClick = { onEditManualLog(manualEntity) })
                TimelineIconAction(icon = FocusHarborIcons.X, tint = colors.error, onClick = { onDeleteManualLog(manualEntity.id) })
            }
            isBreak -> StudyTimelineBadge(text = stringResource(R.string.study_break_badge), color = colors.secondaryText)
            isManual -> StudyTimelineBadge(text = stringResource(R.string.study_manual_badge), color = colors.secondaryText)
            else -> StudyTimelineBadge(text = stringResource(R.string.study_timed_badge), color = colors.forestText)
        }
    }
}

@Composable
private fun TimelineIconAction(icon: String, tint: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(tint.copy(alpha = 0.12f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        FocusHarborIcon(icon, null, size = 15.dp, tint = tint)
    }
}

@Composable
private fun StudyTimelineBadge(text: String, color: Color) {
    Text(
        text,
        modifier = Modifier.clip(CircleShape).background(color.copy(alpha = 0.1f)).padding(horizontal = 7.dp, vertical = 4.dp),
        style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = FontWeight.SemiBold),
        color = color,
        maxLines = 1,
    )
}

@Composable
internal fun StudyGoalsTab(
    todayMinutes: Int,
    goalMinutes: Int,
    weekMinutes: Int,
    points: List<StudyDayPoint>,
    weekSubjectMinutes: Map<String?, Int>,
    subjectMap: Map<String, SubjectEntity>,
    focusMinutes: Int,
    onChangeGoal: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val progress = if (goalMinutes > 0) (todayMinutes.toFloat() / goalMinutes).coerceIn(0f, 1f) else 0f
    val percent = (progress * 100).roundToInt()
    val remaining = (goalMinutes - todayMinutes).coerceAtLeast(0)
    val sessions = if (remaining > 0) ceil(remaining.toDouble() / focusMinutes.coerceAtLeast(1)).toInt() else 0
    val goalDays = points.count { it.minutes >= goalMinutes }
    val weekGoal = goalMinutes * 7

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f)),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    StudyGoalRing(
                        progress = progress,
                        arcs = listOf(colors.forestText to 1f),
                        size = 72.dp,
                        centerText = "$percent%",
                        centerSubtext = stringResource(R.string.study_today),
                        centerFontSize = 15.sp,
                        centerBackground = colors.surface,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(stringResource(R.string.study_goal_card_title), style = FocusHarborTheme.typography.sm, color = colors.primaryText)
                        Text(
                            stringResource(R.string.study_goal_of, formatMinutes(todayMinutes), formatMinutes(goalMinutes)),
                            style = FocusHarborTheme.typography.h1.copy(fontSize = 24.sp),
                            color = colors.primaryText,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (remaining > 0) stringResource(R.string.study_goal_to_go, formatMinutes(remaining), sessions, focusMinutes)
                            else stringResource(R.string.study_goal_reached),
                            style = FocusHarborTheme.typography.xs,
                            color = colors.secondaryText,
                        )
                        TextButton(onClick = onChangeGoal, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(stringResource(R.string.study_change_goal), style = FocusHarborTheme.typography.xs, color = colors.forestText)
                                FocusHarborIcon(FocusHarborIcons.CHEVRON_RIGHT, null, size = 13.dp, tint = colors.forestText)
                            }
                        }
                    }
                }
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.glass,
            border = BorderStroke(1.dp, colors.glassBorder),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.study_days_hit_goal), modifier = Modifier.weight(1f), style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                    FocusHarborIcon("flame", null, size = 16.dp, tint = colors.forestText)
                    Text(" $goalDays", style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.Bold), color = colors.forestText)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    points.forEachIndexed { index, point ->
                        val hit = point.minutes >= goalMinutes
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(if (hit) colors.forestText else colors.primaryText.copy(alpha = 0.07f))
                                    .then(if (index == points.lastIndex) Modifier.border(1.5.dp, colors.secondaryText, CircleShape) else Modifier),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (hit) Box(Modifier.size(18.dp).clip(CircleShape).border(2.dp, colors.surface, CircleShape))
                            }
                            Text(
                                point.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                                style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = FontWeight.Bold),
                                color = colors.secondaryText,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.surface,
            border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f)),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.study_range_last_7_days), modifier = Modifier.weight(1f), style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                    Text(stringResource(R.string.study_goal_week_of, formatMinutes(weekMinutes), formatMinutes(weekGoal)), style = FocusHarborTheme.typography.xs.copy(fontWeight = FontWeight.SemiBold), color = colors.secondaryText)
                }
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { (weekMinutes.toFloat() / weekGoal.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                    color = colors.primarySage,
                    trackColor = colors.outline.copy(alpha = 0.35f),
                )
                Text(stringResource(R.string.study_weekly_target_note), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
            }
        }
        StudyWeeklySubjectsCard(weekSubjectMinutes = weekSubjectMinutes, subjectMap = subjectMap)
    }
}

@Composable
private fun StudyWeeklySubjectsCard(weekSubjectMinutes: Map<String?, Int>, subjectMap: Map<String, SubjectEntity>) {
    val colors = FocusHarborTheme.colors
    val parts = weekSubjectMinutes.entries.filter { it.value > 0 }.sortedByDescending { it.value }
    Surface(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.study_subjects_this_week), style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
            if (parts.isEmpty()) {
                Text(stringResource(R.string.study_no_week_subjects), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
            } else {
                val maxMinutes = parts.first().value.coerceAtLeast(1)
                parts.forEach { (id, minutes) ->
                    val subject = id?.let { subjectMap[it] }
                    val color = subject?.color?.let(::parseColor) ?: colors.tertiaryMoss
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
                        Text(subject?.name ?: stringResource(R.string.study_freeform), modifier = Modifier.weight(1f), style = FocusHarborTheme.typography.xs, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(formatMinutes(minutes), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
                    }
                    Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(colors.outline.copy(alpha = 0.35f))) {
                        Box(Modifier.fillMaxWidth((minutes.toFloat() / maxMinutes).coerceIn(0f, 1f)).height(7.dp).clip(CircleShape).background(color))
                    }
                }
            }
        }
    }
}

@Composable
internal fun StudySubjectsTab(
    subjects: List<SubjectEntity>,
    todaySubjectMinutes: Map<String?, Int>,
    todayMinutes: Int,
    onAddSubject: () -> Unit,
    onEditSubject: (SubjectEntity) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.study_subject_hint), style = FocusHarborTheme.typography.xs, color = colors.secondaryText, modifier = Modifier.padding(horizontal = 2.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.glass,
            border = BorderStroke(1.dp, colors.glassBorder),
        ) {
            Column {
                if (subjects.isEmpty()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        FocusHarborIcon(FocusHarborIcons.NAV_STUDY, null, size = 22.dp, tint = colors.secondaryText)
                        Text(stringResource(R.string.study_subjects_empty_title), style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                        Text(stringResource(R.string.study_subjects_empty), style = FocusHarborTheme.typography.xs, color = colors.secondaryText, textAlign = TextAlign.Center)
                    }
                } else {
                    subjects.forEachIndexed { index, subject ->
                        val minutes = todaySubjectMinutes[subject.id] ?: 0
                        val share = if (todayMinutes > 0) (minutes * 100 / todayMinutes).coerceIn(0, 100) else 0
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            Box(Modifier.size(24.dp).clip(CircleShape).background(parseColor(subject.color)))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(subject.name, style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(stringResource(R.string.study_subject_today_share, formatMinutes(minutes), share), style = FocusHarborTheme.typography.xs, color = colors.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Box(
                                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(colors.primarySage.copy(alpha = 0.14f)).clickable { onEditSubject(subject) },
                                contentAlignment = Alignment.Center,
                            ) {
                                FocusHarborIcon(FocusHarborIcons.PENCIL, stringResource(R.string.study_edit_subject_title), size = 16.dp, tint = colors.forestText)
                            }
                        }
                        if (index != subjects.lastIndex) Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(1.dp).background(colors.outline.copy(alpha = 0.4f)))
                    }
                }
            }
        }
        OutlinedButton(onClick = onAddSubject, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
            FocusHarborIcon(FocusHarborIcons.PLUS, null, size = 17.dp, tint = colors.forestText)
            Spacer(Modifier.width(7.dp))
            Text(stringResource(R.string.study_add_subject), color = colors.forestText)
        }
    }
}

@Composable
internal fun StudyTodoTab(
    tasks: List<TodoTaskEntity>,
    draft: String,
    onDraftChange: (String) -> Unit,
    onAddTask: () -> Unit,
    onToggleTask: (String, Boolean) -> Unit,
    onDeleteTask: (String) -> Unit,
    onClearCompleted: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val completedCount = tasks.count { it.isCompleted }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp), color = colors.glass,
            border = BorderStroke(1.dp, colors.glassBorder),
        ) {
            Row(modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FocusHarborIcon("check", null, size = 17.dp, tint = colors.secondaryText)
                BasicTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                    singleLine = true,
                    textStyle = FocusHarborTheme.typography.sm.copy(color = colors.primaryText),
                    cursorBrush = SolidColor(colors.forestText),
                    decorationBox = { innerTextField ->
                        Box {
                            if (draft.isEmpty()) Text(stringResource(R.string.study_add_task_hint), style = FocusHarborTheme.typography.sm, color = colors.secondaryText)
                            innerTextField()
                        }
                    },
                )
                Box(
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(colors.success).clickable(onClick = onAddTask),
                    contentAlignment = Alignment.Center,
                ) {
                    FocusHarborIcon(FocusHarborIcons.PLUS, stringResource(R.string.study_add_task), size = 17.dp, tint = Color.White)
                }
            }
        }
        if (tasks.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.study_todo_done_count, completedCount, tasks.size), modifier = Modifier.weight(1f), style = FocusHarborTheme.typography.xs.copy(fontWeight = FontWeight.SemiBold), color = colors.secondaryText)
                if (completedCount > 0) {
                    TextButton(onClick = onClearCompleted, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)) {
                        Text(stringResource(R.string.study_clear_completed), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
                    }
                }
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.glass,
            border = BorderStroke(1.dp, colors.glassBorder),
        ) {
            if (tasks.isEmpty()) {
                Column(modifier = Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    FocusHarborIcon("check", null, size = 22.dp, tint = colors.secondaryText)
                    Text(stringResource(R.string.study_todo_empty_title), style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                    Text(stringResource(R.string.study_todo_empty), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
                }
            } else {
                Column {
                    tasks.forEachIndexed { index, task ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(24.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (task.isCompleted) colors.success else Color.Transparent)
                                    .border(1.7.dp, if (task.isCompleted) colors.success else colors.secondaryText.copy(alpha = 0.75f), RoundedCornerShape(5.dp))
                                    .clickable { onToggleTask(task.id, !task.isCompleted) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (task.isCompleted) FocusHarborIcon(FocusHarborIcons.ACTION_CHECK, null, size = 15.dp, tint = Color.White)
                            }
                            Text(
                                task.title,
                                modifier = Modifier.weight(1f),
                                style = FocusHarborTheme.typography.sm.copy(textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None),
                                color = if (task.isCompleted) colors.secondaryText else colors.primaryText,
                            )
                            Box(
                                modifier = Modifier.size(30.dp).clip(CircleShape).clickable { onDeleteTask(task.id) },
                                contentAlignment = Alignment.Center,
                            ) {
                                FocusHarborIcon(FocusHarborIcons.X, stringResource(R.string.study_delete_task), size = 15.dp, tint = colors.secondaryText)
                            }
                        }
                        if (index != tasks.lastIndex) Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(1.dp).background(colors.outline.copy(alpha = 0.4f)))
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyGoalRing(
    progress: Float,
    arcs: List<Pair<Color, Float>>,
    size: Dp,
    centerText: String,
    centerSubtext: String?,
    centerFontSize: androidx.compose.ui.unit.TextUnit,
    centerBackground: Color,
) {
    val colors = FocusHarborTheme.colors
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val strokeWidth = if (size.value >= 60f) 8.dp.toPx() else 6.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            drawArc(
                color = colors.outline.copy(alpha = 0.5f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth),
            )
            var startAngle = -90f
            arcs.forEach { (color, share) ->
                val sweep = (360f * progress.coerceIn(0f, 1f) * share.coerceIn(0f, 1f)).coerceAtMost(360f)
                if (sweep > 0f) {
                    drawArc(
                        color = color,
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                    )
                    startAngle += sweep
                }
            }
        }
        Column(
            modifier = Modifier.size(if (size.value >= 60f) 54.dp else 34.dp).clip(CircleShape).background(centerBackground),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(centerText, style = FocusHarborTheme.typography.sm.copy(fontSize = centerFontSize, fontWeight = FontWeight.ExtraBold), color = colors.primaryText, maxLines = 1, softWrap = false)
            if (centerSubtext != null) {
                Text(centerSubtext, style = FocusHarborTheme.typography.tinyLabel.copy(fontSize = 9.sp), color = colors.secondaryText, maxLines = 1)
            }
        }
    }
}

@Composable
private fun formatStudySummaryMinutes(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    val hours = safe / 60
    val remainder = safe % 60
    return when {
        hours > 0 && remainder > 0 -> stringResource(R.string.study_hours_minutes_compact, hours, remainder)
        hours > 0 -> stringResource(R.string.study_hours_short, hours)
        else -> stringResource(R.string.study_minutes_short, safe)
    }
}

@Composable
private fun formatStudyChartMinutes(minutes: Int): String = when {
    minutes <= 0 -> stringResource(R.string.study_minutes_short, 0)
    minutes < 60 -> stringResource(R.string.study_minutes_short, minutes)
    else -> stringResource(R.string.study_hours_short, minutes / 60)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StudySubjectPickerDialog(
    subjects: List<SubjectEntity>,
    selectedSubjectId: String?,
    todaySubjectMinutes: Map<String?, Int>,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
    onAddSubject: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.primaryText,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                stringResource(R.string.study_subject_row_title),
                style = typography.h3.copy(fontSize = 17.sp),
                color = colors.primaryText,
            )
            Column(
                modifier = Modifier.heightIn(max = 410.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                subjects.forEach { subject ->
                    val selected = selectedSubjectId == subject.id
                    val minutes = todaySubjectMinutes[subject.id] ?: 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) colors.primarySage.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable { onSelect(subject.id) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(Modifier.size(24.dp).clip(CircleShape).background(parseColor(subject.color)))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                subject.name,
                                style = typography.sm.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                color = colors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                stringResource(R.string.study_subject_today_time, formatMinutes(minutes)),
                                style = typography.xs,
                                color = colors.secondaryText,
                            )
                        }
                        if (selected) {
                            FocusHarborIcon(FocusHarborIcons.ACTION_CHECK, null, size = 18.dp, tint = colors.forestText)
                        }
                    }
                }

                val noSubjectSelected = selectedSubjectId == null
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (noSubjectSelected) colors.primarySage.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable { onSelect(null) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(24.dp).clip(CircleShape).background(colors.outline))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            stringResource(R.string.study_no_subject),
                            style = typography.sm.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            color = colors.primaryText,
                        )
                        Text(stringResource(R.string.study_no_subject_freeform), style = typography.xs, color = colors.secondaryText)
                    }
                    if (noSubjectSelected) {
                        FocusHarborIcon(FocusHarborIcons.ACTION_CHECK, null, size = 18.dp, tint = colors.forestText)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onAddSubject)
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(colors.primarySage.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        FocusHarborIcon(FocusHarborIcons.PLUS, null, size = 17.dp, tint = colors.forestText)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(stringResource(R.string.study_add_subject), style = typography.sm.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), color = colors.primaryText)
                        Text(stringResource(R.string.study_subject_add_hint), style = typography.xs, color = colors.secondaryText)
                    }
                    FocusHarborIcon(FocusHarborIcons.CHEVRON_RIGHT, null, size = 17.dp, tint = colors.secondaryText)
                }
            }
        }
    }
}

@Composable
fun StudySettingsRouteScreen(
    preferences: AppPreferencesEntity,
    dailyGoalMinutes: Int,
    installedApps: List<LaunchableAppInfo>,
    sessionRunning: Boolean,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onSetDailyGoal: (Int) -> Unit,
    onUpdatePomodoroSettings: (focus: Int, shortBreak: Int, longBreak: Int, longBreakEvery: Int) -> Unit,
    onUpdateStudyAllowedApps: (List<String>) -> Unit,
    onResetStudySettings: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    var showAllowedAppsDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    val goal = dailyGoalMinutes.coerceIn(StudyDataRepository.MIN_DAILY_GOAL_MINUTES, StudyDataRepository.MAX_DAILY_GOAL_MINUTES)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(
                start = FocusHarborTheme.metrics.screenHorizontalPadding,
                top = 8.dp,
                end = FocusHarborTheme.metrics.screenHorizontalPadding,
                bottom = contentPadding.calculateBottomPadding(),
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(colors.primarySage.copy(alpha = 0.14f)).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                FocusHarborIcon(FocusHarborIcons.ACTION_BACK, stringResource(R.string.calm_back), size = 19.dp, tint = colors.forestText)
            }
            Text(stringResource(R.string.study_settings_title), style = FocusHarborTheme.typography.h2, color = colors.primaryText)
        }
        DailyGoalSettingsCard(goalMinutes = goal, onGoalChange = onSetDailyGoal)
        StudyTimerSettingsCard(
            preferences = preferences,
            sessionRunning = sessionRunning,
            onUpdatePomodoroSettings = onUpdatePomodoroSettings,
        )
        StudyAllowedAppsSettingsCard(
            preferences = preferences,
            installedApps = installedApps,
            onManage = { showAllowedAppsDialog = true },
        )
        StudyResetSettingsCard(onReset = { showResetDialog = true })
    }

    if (showAllowedAppsDialog) {
        val selectedApps = AppPreferencesRepository.parseStudyAllowedApps(preferences.studyAllowedAppsJson)
        AllowedAppsDialog(
            installedApps = installedApps,
            selectedApps = selectedApps,
            onDismiss = { showAllowedAppsDialog = false },
            onSave = {
                onUpdateStudyAllowedApps(it)
                showAllowedAppsDialog = false
            },
        )
    }
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.study_reset_title)) },
            text = { Text(stringResource(R.string.study_reset_body)) },
            confirmButton = {
                TextButton(onClick = {
                    onResetStudySettings()
                    showResetDialog = false
                }) { Text(stringResource(R.string.study_reset_action)) }
            },
            dismissButton = { TextButton(onClick = { showResetDialog = false }) { Text(stringResource(R.string.calm_cancel)) } },
        )
    }
}

@Composable
private fun DailyGoalSettingsCard(goalMinutes: Int, onGoalChange: (Int) -> Unit) {
    val colors = FocusHarborTheme.colors
    val (selectedGoal, updateSelectedGoal) = rememberOptimisticRulerValue(
        sourceValue = goalMinutes,
        minValue = StudyDataRepository.MIN_DAILY_GOAL_MINUTES,
        maxValue = StudyDataRepository.MAX_DAILY_GOAL_MINUTES,
        onCommit = onGoalChange,
    )
    Surface(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.study_daily_goal), modifier = Modifier.weight(1f), style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = FontWeight.Bold), color = colors.secondaryText)
                Text(formatMinutes(selectedGoal), style = FocusHarborTheme.typography.body.copy(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold), color = colors.forestText)
            }
            StudyRuler(
                minValue = 60,
                maxValue = 960,
                step = 15,
                selectedValue = selectedGoal,
                majorStep = 60,
                selectionStep = 15,
                tickWidth = 11.dp,
                accessibilityLabel = stringResource(R.string.study_daily_goal),
                hourLabels = true,
                onValueChange = updateSelectedGoal,
            )
        }
    }
}

@Composable
private fun StudyTimerSettingsCard(
    preferences: AppPreferencesEntity,
    sessionRunning: Boolean,
    onUpdatePomodoroSettings: (focus: Int, shortBreak: Int, longBreak: Int, longBreakEvery: Int) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.study_timer_settings_title), modifier = Modifier.weight(1f), style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                if (sessionRunning) Text(stringResource(R.string.study_timer_running), style = FocusHarborTheme.typography.tinyLabel, color = colors.secondaryText)
            }
            StudySettingStepper(
                label = stringResource(R.string.study_setting_focus), value = preferences.pomodoroFocusMinutes, unit = stringResource(R.string.study_minutes_unit), enabled = !sessionRunning,
                onMinus = { onUpdatePomodoroSettings((preferences.pomodoroFocusMinutes - 5).coerceAtLeast(5), preferences.pomodoroShortBreakMinutes, preferences.pomodoroLongBreakMinutes, preferences.pomodoroLongBreakEvery) },
                onPlus = { onUpdatePomodoroSettings((preferences.pomodoroFocusMinutes + 5).coerceAtMost(90), preferences.pomodoroShortBreakMinutes, preferences.pomodoroLongBreakMinutes, preferences.pomodoroLongBreakEvery) },
            )
            StudySettingStepper(
                label = stringResource(R.string.study_setting_short_break), value = preferences.pomodoroShortBreakMinutes, unit = stringResource(R.string.study_minutes_unit), enabled = !sessionRunning,
                onMinus = { onUpdatePomodoroSettings(preferences.pomodoroFocusMinutes, (preferences.pomodoroShortBreakMinutes - 1).coerceAtLeast(1), preferences.pomodoroLongBreakMinutes, preferences.pomodoroLongBreakEvery) },
                onPlus = { onUpdatePomodoroSettings(preferences.pomodoroFocusMinutes, (preferences.pomodoroShortBreakMinutes + 1).coerceAtMost(14), preferences.pomodoroLongBreakMinutes, preferences.pomodoroLongBreakEvery) },
            )
            StudySettingStepper(
                label = stringResource(R.string.study_setting_long_break), value = preferences.pomodoroLongBreakMinutes, unit = stringResource(R.string.study_minutes_unit), enabled = !sessionRunning,
                onMinus = { onUpdatePomodoroSettings(preferences.pomodoroFocusMinutes, preferences.pomodoroShortBreakMinutes, (preferences.pomodoroLongBreakMinutes - 1).coerceAtLeast(15), preferences.pomodoroLongBreakEvery) },
                onPlus = { onUpdatePomodoroSettings(preferences.pomodoroFocusMinutes, preferences.pomodoroShortBreakMinutes, (preferences.pomodoroLongBreakMinutes + 1).coerceAtMost(30), preferences.pomodoroLongBreakEvery) },
            )
            StudySettingStepper(
                label = stringResource(R.string.study_setting_long_every), value = preferences.pomodoroLongBreakEvery, unit = stringResource(R.string.study_sessions_unit), enabled = !sessionRunning,
                onMinus = { onUpdatePomodoroSettings(preferences.pomodoroFocusMinutes, preferences.pomodoroShortBreakMinutes, preferences.pomodoroLongBreakMinutes, (preferences.pomodoroLongBreakEvery - 1).coerceAtLeast(2)) },
                onPlus = { onUpdatePomodoroSettings(preferences.pomodoroFocusMinutes, preferences.pomodoroShortBreakMinutes, preferences.pomodoroLongBreakMinutes, (preferences.pomodoroLongBreakEvery + 1).coerceAtMost(6)) },
            )
        }
    }
}

@Composable
private fun StudyAllowedAppsSettingsCard(
    preferences: AppPreferencesEntity,
    installedApps: List<LaunchableAppInfo>,
    onManage: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val selectedCount = AppPreferencesRepository.parseStudyAllowedApps(preferences.studyAllowedAppsJson).size
    Surface(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.study_allowed_apps), style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                    Text(stringResource(R.string.study_allowed_apps_count, selectedCount), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
                }
                OutlinedButton(onClick = onManage, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)) {
                    Text(stringResource(R.string.study_manage), style = FocusHarborTheme.typography.xs, color = colors.forestText)
                }
            }
            Text(stringResource(R.string.study_always_allowed_apps), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
            Text(stringResource(R.string.study_settings_allowed_apps_note, installedApps.size), style = FocusHarborTheme.typography.tinyLabel, color = colors.secondaryText)
        }
    }
}

@Composable
private fun StudyResetSettingsCard(onReset: () -> Unit) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f)),
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(stringResource(R.string.study_reset_action), style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                Text(stringResource(R.string.study_reset_summary), style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
            }
            OutlinedButton(onClick = onReset, shape = RoundedCornerShape(10.dp)) {
                Text(stringResource(R.string.study_reset_action), style = FocusHarborTheme.typography.xs, color = colors.error)
            }
        }
    }
}

internal data class StudyTimelineRecord(
    val startedAtMs: Long,
    val minutes: Int,
    val subjectId: String?,
    val kind: String,
    val status: String,
    val plannedMinutes: Int? = null,
    val manualEntity: StudySessionEntity? = null,
)

internal fun buildStudyTimelineRecords(
    manualSessions: List<StudySessionEntity>,
    pomodoroHistory: List<PomodoroSessionEntity>,
): List<StudyTimelineRecord> {
    val manual = manualSessions.mapNotNull { session ->
        if (session.source != StudyDataRepository.SOURCE_MANUAL || session.durationSeconds <= 0) return@mapNotNull null
        StudyTimelineRecord(
            startedAtMs = session.startedAt,
            minutes = (session.durationSeconds / 60).coerceAtLeast(1),
            subjectId = session.subjectId,
            kind = "manual",
            status = "completed",
            manualEntity = session,
        )
    }
    val timer = pomodoroHistory.mapNotNull { session ->
        if (session.status == "running") return@mapNotNull null
        val kind = when (session.segmentType) {
            "focus" -> "focus"
            "short_break" -> "short_break"
            "long_break" -> "long_break"
            else -> return@mapNotNull null
        }
        val seconds = session.actualDurationSeconds
            ?: if (session.status == "completed") session.plannedDurationSeconds else 0
        if (seconds <= 0) return@mapNotNull null
        StudyTimelineRecord(
            startedAtMs = session.startedAt,
            minutes = (seconds / 60).coerceAtLeast(1),
            subjectId = session.linkedSubjectId.takeIf { kind == "focus" },
            kind = kind,
            status = session.status,
            plannedMinutes = (session.plannedDurationSeconds / 60).takeIf { kind != "focus" },
        )
    }
    return (manual + timer).sortedByDescending { it.startedAtMs }
}
