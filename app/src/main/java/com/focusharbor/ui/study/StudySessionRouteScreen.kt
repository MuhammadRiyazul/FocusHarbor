package com.focusharbor.ui.study

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.focusharbor.R
import com.focusharbor.data.db.entity.PomodoroSessionEntity
import com.focusharbor.data.db.entity.StudySessionEntity
import com.focusharbor.data.repository.StudyDataRepository
import com.focusharbor.study.PomodoroPhase
import com.focusharbor.study.StudyEarlyExitPolicy
import com.focusharbor.study.StudySessionUiState
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.max

private val SessionBackground = Color(0xFF1B2B21)
private val SessionSage = Color(0xFFA6B99D)
private val SessionText = Color(0xFFF1F0E6)
private val SessionSecondary = Color(0xFFB8C2B3)
private val SessionClay = Color(0xFFD0A58A)
private const val SESSION_CONTROL_TIMEOUT_MS = 6_000L
private const val SESSION_END_HOLD_MS = 3_000

@Composable
fun StudySessionRouteScreen(
    sessionState: StudySessionUiState,
    subjectName: String?,
    manualSessions: List<StudySessionEntity>,
    pomodoroHistory: List<PomodoroSessionEntity>,
    sessionBackgroundOption: Int,
    canUseStrictBypassToday: Boolean,
    studyAudioIsPlaying: Boolean,
    onToggleStudyAudio: () -> Unit,
    onGoHome: () -> Unit,
    onSessionBackgroundSelected: (Int) -> Unit,
    onBack: () -> Unit,
    onPauseOrBlockedClick: () -> Unit,
    onResume: () -> Unit,
    onCompleteFocusToBreak: () -> Unit,
    onStopUnrestrictedFocusEarly: () -> Unit,
    onRequestStrictBypass: () -> Unit,
    onRequestBreakEarlyExit: (remainingMinutes: Int, scopeDescription: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    val activity = remember(context) { context.findStudySessionActivity() }
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    var showThemePicker by rememberSaveable { mutableStateOf(false) }
    val currentStudyDay = LocalDate.parse(StudyDataRepository.studyDayKey(System.currentTimeMillis()))
    val currentStudyDayKey = currentStudyDay.toString()
    val displaySubject = subjectName?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.study_session_title_freeform)
    val stats = remember(
        manualSessions,
        pomodoroHistory,
        sessionState.elapsedSeconds,
        sessionState.phase,
        sessionState.linkedSubjectId,
        currentStudyDayKey,
    ) {
        buildLiveSessionStats(
            state = sessionState,
            manualSessions = manualSessions,
            pomodoroHistory = pomodoroHistory,
            studyDayKey = currentStudyDayKey,
        )
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var interactionVersion by remember { mutableIntStateOf(0) }
    var previouslyRunning by remember { mutableStateOf(sessionState.isRunning) }

    LaunchedEffect(sessionState.isRunning) {
        if (previouslyRunning && !sessionState.isRunning) onBack()
        previouslyRunning = sessionState.isRunning
    }
    LaunchedEffect(controlsVisible, sessionState.paused, interactionVersion) {
        if (controlsVisible && !sessionState.paused && sessionState.isRunning) {
            kotlinx.coroutines.delay(SESSION_CONTROL_TIMEOUT_MS)
            controlsVisible = false
        }
    }

    val strictFocus = sessionState.phase == PomodoroPhase.FOCUS && sessionState.strict
    val phaseLabel = when {
        sessionState.paused -> stringResource(R.string.study_session_paused)
        sessionState.phase == PomodoroPhase.FOCUS -> stringResource(R.string.study_session_focusing)
        sessionState.phase == PomodoroPhase.SHORT_BREAK -> stringResource(R.string.study_phase_short_break)
        sessionState.phase == PomodoroPhase.LONG_BREAK -> stringResource(R.string.study_phase_long_break)
        else -> ""
    }
    val sessionEvery = sessionState.longBreakEverySetting.coerceAtLeast(1)
    val sessionPosition = if (sessionState.isBreakPhase) {
        ((sessionState.completedFocusCount - 1).coerceAtLeast(0) % sessionEvery) + 1
    } else {
        ((sessionState.cycleIndex - 1).coerceAtLeast(0) % sessionEvery) + 1
    }
    val topSubtitle = when {
        strictFocus -> null
        sessionState.isBreakPhase -> stringResource(R.string.study_session_break_subtitle, sessionPosition, sessionEvery)
        else -> stringResource(R.string.study_session_focus_subtitle, sessionPosition, sessionEvery)
    }
    val breakScopeDescription = stringResource(
        R.string.study_break_early_exit_scope,
        stringResource(if (sessionState.phase == PomodoroPhase.LONG_BREAK) R.string.study_phase_long_break else R.string.study_phase_short_break),
    )

    val holdAction: () -> Unit = {
        when {
            strictFocus && canUseStrictBypassToday -> onRequestStrictBypass()
            sessionState.isBreakPhase -> {
                val remaining = StudyEarlyExitPolicy.remainingBreakMinutes(sessionState.remainingSeconds)
                if (remaining != null) onRequestBreakEarlyExit(remaining, breakScopeDescription)
            }
            sessionState.phase == PomodoroPhase.FOCUS && !strictFocus -> onStopUnrestrictedFocusEarly()
        }
    }
    val holdLabel = when {
        strictFocus && canUseStrictBypassToday -> stringResource(R.string.study_strict_bypass_btn)
        strictFocus -> stringResource(R.string.study_strict_bypass_used)
        else -> stringResource(R.string.study_session_hold_end)
    }

    if (!sessionState.isRunning) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .sessionBackground(isBreak = false),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(R.string.study_no_session_running),
                    style = FocusHarborTheme.typography.h3.copy(fontWeight = FontWeight.SemiBold),
                    color = SessionSecondary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(R.string.study_session_start_from_study),
                    style = FocusHarborTheme.typography.xs,
                    color = SessionSecondary.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                )
                Button(onClick = onBack) { Text(stringResource(R.string.study_back_to_study)) }
            }
        }
        return
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .sessionBackground(isBreak = sessionState.isBreakPhase)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                controlsVisible = !controlsVisible
                interactionVersion += 1
            },
    ) {
        val compact = maxHeight < 700.dp
        if (showThemePicker) {
            SessionThemePickerDialog(
                selectedOptionNumber = sessionBackgroundOption,
                onSelect = { option ->
                    interactionVersion += 1
                    onSessionBackgroundSelected(option)
                    showThemePicker = false
                },
                onDismiss = { showThemePicker = false },
            )
        }
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxWidth().height(if (isLandscape) 62.dp else 76.dp)) {
                SessionControlsVisibility(
                    visible = controlsVisible,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = if (isLandscape) 6.dp else 20.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (strictFocus) StrictFocusBadge()
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    displaySubject,
                                    style = FocusHarborTheme.typography.h2.copy(
                                        fontSize = if (isLandscape) 20.sp else 26.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        lineHeight = if (isLandscape) 22.sp else 29.sp,
                                    ),
                                    color = SessionText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (topSubtitle != null) {
                                    Text(
                                        topSubtitle,
                                        style = FocusHarborTheme.typography.xs.copy(fontWeight = FontWeight.SemiBold),
                                        color = SessionSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (!strictFocus) {
                                SessionCircleButton(
                                    iconKey = FocusHarborIcons.NAV_HOME,
                                    contentDescription = stringResource(R.string.nav_home),
                                    onClick = {
                                        interactionVersion += 1
                                        onGoHome()
                                    },
                                    size = 42.dp,
                                    iconSize = 18.dp,
                                )
                            }
                            SessionCircleButton(
                                iconKey = FocusHarborIcons.SESSION_THEME,
                                contentDescription = stringResource(R.string.study_session_background_pick),
                                onClick = {
                                    interactionVersion += 1
                                    showThemePicker = true
                                },
                                size = 42.dp,
                                iconSize = 18.dp,
                            )
                            SessionCircleButton(
                                iconKey = if (studyAudioIsPlaying) FocusHarborIcons.WAVE_VOLUME else FocusHarborIcons.NAV_WAVE,
                                contentDescription = stringResource(R.string.study_session_music),
                                onClick = {
                                    interactionVersion += 1
                                    onToggleStudyAudio()
                                },
                                active = studyAudioIsPlaying,
                                size = 42.dp,
                                iconSize = 18.dp,
                            )
                            SessionCircleButton(
                                iconKey = if (sessionState.paused) "play" else "pause",
                                contentDescription = stringResource(
                                    when {
                                        sessionState.paused -> R.string.study_resume_btn
                                        strictFocus -> R.string.study_session_strict_pause
                                        else -> R.string.study_pause_btn
                                    },
                                ),
                                onClick = {
                                    interactionVersion += 1
                                    if (sessionState.paused) onResume() else onPauseOrBlockedClick()
                                },
                                modifier = Modifier.alpha(if (strictFocus) 0.5f else 1f),
                                size = 42.dp,
                                iconSize = 18.dp,
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(42.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            SessionBackgroundIllustration(sessionBackgroundOption, Modifier.size(220.dp, 190.dp))
                        }
                        SessionCenterDetails(
                            modifier = Modifier.weight(1f),
                            state = sessionState,
                            subjectName = displaySubject,
                            phaseLabel = phaseLabel,
                            stats = stats,
                            onCompleteFocusToBreak = onCompleteFocusToBreak,
                            controlsVisible = controlsVisible,
                            isLandscape = true,
                            compact = compact,
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 14.dp),
                    ) {
                        SessionBackgroundIllustration(sessionBackgroundOption, Modifier.size(210.dp, if (compact) 142.dp else 180.dp))
                        SessionCenterDetails(
                            modifier = Modifier.fillMaxWidth(),
                            state = sessionState,
                            subjectName = displaySubject,
                            phaseLabel = phaseLabel,
                            stats = stats,
                            onCompleteFocusToBreak = onCompleteFocusToBreak,
                            controlsVisible = controlsVisible,
                            isLandscape = false,
                            compact = compact,
                        )
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().height(if (isLandscape) 104.dp else 136.dp)) {
                SessionControlsVisibility(
                    visible = controlsVisible,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 22.dp, end = 22.dp, bottom = if (isLandscape) 16.dp else 32.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SessionCircleButton(
                            iconKey = "device-rotate",
                            contentDescription = stringResource(R.string.study_session_rotate),
                            onClick = {
                                activity?.requestedOrientation = if (isLandscape) {
                                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                                }
                                interactionVersion += 1
                            },
                            modifier = Modifier.alpha(0.45f),
                            size = if (isLandscape) 44.dp else 52.dp,
                            iconSize = if (isLandscape) 18.dp else 22.dp,
                        )
                        Spacer(Modifier.weight(1f))
                        SessionHoldEndButton(
                            strict = strictFocus,
                            landscape = isLandscape,
                            label = holdLabel,
                            enabled = !strictFocus || canUseStrictBypassToday,
                            onHold = {
                                interactionVersion += 1
                                holdAction()
                            },
                        )
                        Spacer(Modifier.weight(1f))
                        if (strictFocus) {
                            Spacer(Modifier.size(if (isLandscape) 44.dp else 52.dp))
                        } else {
                            SessionCircleButton(
                                iconKey = "chevron-down",
                                contentDescription = stringResource(R.string.study_session_minimize),
                                onClick = {
                                    interactionVersion += 1
                                    onBack()
                                },
                                modifier = Modifier.alpha(0.45f),
                                size = if (isLandscape) 44.dp else 52.dp,
                                iconSize = if (isLandscape) 18.dp else 22.dp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionControlsVisibility(
    visible: Boolean,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(animationSpec = tween(350)),
        exit = fadeOut(animationSpec = tween(350)),
    ) {
        content()
    }
}

@Composable
private fun SessionCenterDetails(
    modifier: Modifier,
    state: StudySessionUiState,
    subjectName: String,
    phaseLabel: String,
    stats: LiveSessionStats,
    onCompleteFocusToBreak: () -> Unit,
    controlsVisible: Boolean,
    isLandscape: Boolean,
    compact: Boolean,
) {
    val isBreak = state.isBreakPhase
    val progress = if (state.plannedDurationSeconds > 0) {
        (state.elapsedSeconds.toFloat() / state.plannedDurationSeconds.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val timerText = formatSessionClock(state.remainingSeconds)
    val breakNote = stringResource(R.string.study_session_break_note)
    val textGap = if (compact) 8.dp else 12.dp

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        Text(
            phaseLabel,
            modifier = Modifier.padding(top = if (isLandscape) 0.dp else if (compact) 10.dp else 22.dp),
            style = FocusHarborTheme.typography.body.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
            color = SessionSecondary,
            textAlign = TextAlign.Center,
        )
        Text(
            timerText,
            modifier = Modifier.padding(top = 5.dp),
            style = FocusHarborTheme.typography.h1.copy(
                fontFamily = FocusHarborTheme.typography.numericFamily,
                fontSize = if (isLandscape) 76.sp else if (compact) 60.sp else 74.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-3).sp,
                lineHeight = if (isLandscape) 68.sp else if (compact) 64.sp else 80.sp,
                fontFeatureSettings = "tnum",
            ),
            color = SessionText,
            maxLines = 1,
            softWrap = false,
        )
        Box(
            modifier = Modifier
                .padding(top = if (compact) 10.dp else 16.dp)
                .width(180.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.1f)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(progress)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(2.dp))
                    .background(SessionSage),
            )
        }
        Row(
            modifier = Modifier.padding(top = if (compact) 16.dp else if (isLandscape) 10.dp else 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            SessionStat(
                label = subjectName,
                value = formatSessionClock(stats.subjectSeconds),
                modifier = Modifier.widthIn(min = 120.dp, max = 180.dp).padding(horizontal = if (isLandscape) 20.dp else 28.dp),
            )
            Box(Modifier.width(1.dp).height(48.dp).background(Color.White.copy(alpha = 0.16f)))
            SessionStat(
                label = stringResource(R.string.study_today),
                value = formatSessionClock(stats.todaySeconds),
                modifier = Modifier.widthIn(min = 100.dp, max = 160.dp).padding(horizontal = if (isLandscape) 20.dp else 28.dp),
            )
        }
        if (state.phase == PomodoroPhase.FOCUS && !state.strict) {
            TextButton(
                onClick = onCompleteFocusToBreak,
                enabled = controlsVisible,
                modifier = Modifier.padding(top = textGap).alpha(if (controlsVisible) 1f else 0f),
            ) {
                Text(
                    stringResource(R.string.study_finish_focus_start_break),
                    style = FocusHarborTheme.typography.xs.copy(fontWeight = FontWeight.SemiBold),
                    color = SessionSage,
                )
            }
        }
        if (isBreak) {
            Text(
                breakNote,
                modifier = Modifier.widthIn(max = 300.dp).padding(top = textGap),
                style = FocusHarborTheme.typography.xs,
                color = SessionSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SessionStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            label,
            style = FocusHarborTheme.typography.xs.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = SessionSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            value,
            style = FocusHarborTheme.typography.body.copy(
                fontFamily = FocusHarborTheme.typography.numericFamily,
                fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum",
            ),
            color = SessionText,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun StrictFocusBadge() {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SessionSage.copy(alpha = 0.16f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FocusHarborIcon(FocusHarborIcons.STRICT_FOCUS, null, size = 16.dp, tint = SessionSage)
        Text(
            stringResource(R.string.study_strict_badge),
            style = FocusHarborTheme.typography.tinyLabel.copy(fontWeight = FontWeight.ExtraBold),
            color = SessionSage,
            maxLines = 1,
        )
    }
}

@Composable
private fun SessionCircleButton(
    iconKey: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 52.dp,
    iconSize: androidx.compose.ui.unit.Dp = 22.dp,
    active: Boolean = false,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (active) SessionSage.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.06f))
            .border(1.dp, if (active) SessionSage.copy(alpha = 0.52f) else Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        FocusHarborIcon(iconKey, contentDescription, size = iconSize, tint = SessionText)
    }
}

@Composable
private fun SessionHoldEndButton(
    strict: Boolean,
    landscape: Boolean,
    label: String,
    enabled: Boolean,
    onHold: () -> Unit,
) {
    val holdAnimation = remember { Animatable(0f) }
    val holdProgress = holdAnimation.value
    val buttonSize = if (landscape) 64.dp else 88.dp
    val outerSize = buttonSize + 18.dp
    val ringColor = if (strict) SessionSage else SessionText
    val buttonColor = if (strict) Color.White.copy(alpha = 0.1f) else SessionText
    val iconTint = if (strict) SessionText else SessionBackground
    val holdModifier = Modifier
        .semantics {
            contentDescription = label
            if (enabled) {
                onLongClick(label) {
                    onHold()
                    true
                }
            }
        }
        .then(
            if (enabled) {
                Modifier.pointerInput(strict, landscape, label) {
                    detectTapGestures(
                        onPress = {
                            holdAnimation.snapTo(0f)
                            val completed = coroutineScope {
                                val animationJob = launch {
                                    holdAnimation.animateTo(
                                        targetValue = 1f,
                                        animationSpec = tween(SESSION_END_HOLD_MS, easing = LinearEasing),
                                    )
                                }
                                val released = tryAwaitRelease()
                                val heldLongEnough = holdAnimation.value >= 0.999f
                                animationJob.cancelAndJoin()
                                released && heldLongEnough
                            }
                            holdAnimation.snapTo(0f)
                            if (completed) onHold()
                        },
                    )
                }
            } else {
                Modifier
            },
        )

    Box(
        modifier = Modifier.size(outerSize).then(holdModifier),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val strokeWidth = 2.5.dp.toPx()
            val inset = strokeWidth / 2f
            val ringSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val origin = Offset(inset, inset)
            drawArc(
                color = Color.White.copy(alpha = 0.08f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = origin,
                size = ringSize,
                style = Stroke(width = strokeWidth),
            )
            if (holdProgress > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * holdProgress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = origin,
                    size = ringSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
        }
        Box(
            modifier = Modifier
                .size(buttonSize)
                .clip(CircleShape)
                .background(buttonColor)
                .border(1.dp, Color.White.copy(alpha = if (strict) 0.12f else 0f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            FocusHarborIcon(
                key = if (strict) "lock" else FocusHarborIcons.X,
                contentDescription = null,
                size = if (landscape) 26.dp else 34.dp,
                tint = iconTint,
            )
        }
    }
}

@Composable
private fun SessionBackgroundIllustration(optionNumber: Int, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(sessionBackgroundOption(optionNumber).drawableRes),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
}

private data class LiveSessionStats(
    val subjectSeconds: Int,
    val todaySeconds: Int,
)

private fun buildLiveSessionStats(
    state: StudySessionUiState,
    manualSessions: List<StudySessionEntity>,
    pomodoroHistory: List<PomodoroSessionEntity>,
    studyDayKey: String,
): LiveSessionStats {
    val manualToday = manualSessions.filter { session ->
        session.source == StudyDataRepository.SOURCE_MANUAL &&
            StudyDataRepository.studyDayKey(session.startedAt) == studyDayKey
    }
    val focusToday = pomodoroHistory.filter { session ->
        session.segmentType == "focus" &&
            session.status != "running" &&
            StudyDataRepository.studyDayKey(session.startedAt) == studyDayKey
    }
    val manualSeconds = manualToday.sumOf { it.durationSeconds.coerceAtLeast(0) }
    val focusSeconds = focusToday.sumOf { session ->
        session.actualDurationSeconds ?: if (session.status == "completed") session.plannedDurationSeconds else 0
    }.coerceAtLeast(0)
    val currentFocusSeconds = if (state.phase == PomodoroPhase.FOCUS) state.elapsedSeconds.coerceAtLeast(0) else 0
    val todaySeconds = manualSeconds + focusSeconds + currentFocusSeconds

    val subjectId = state.linkedSubjectId
    val subjectManualSeconds = manualToday
        .filter { it.subjectId == subjectId }
        .sumOf { it.durationSeconds.coerceAtLeast(0) }
    val subjectFocusSeconds = focusToday
        .filter { it.linkedSubjectId == subjectId }
        .sumOf { session ->
            session.actualDurationSeconds ?: if (session.status == "completed") session.plannedDurationSeconds else 0
        }
        .coerceAtLeast(0)
    val currentSubjectSeconds = if (state.phase == PomodoroPhase.FOCUS) {
        state.elapsedSeconds.coerceAtLeast(0)
    } else {
        0
    }
    return LiveSessionStats(
        subjectSeconds = subjectManualSeconds + subjectFocusSeconds + currentSubjectSeconds,
        todaySeconds = todaySeconds,
    )
}

private fun formatSessionClock(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val hours = safe / 3_600
    val minutes = (safe % 3_600) / 60
    val seconds = safe % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}

private fun Modifier.sessionBackground(isBreak: Boolean): Modifier = drawBehind {
    val colorStops = if (isBreak) {
        arrayOf(
            0f to Color(0xFF2E4636),
            0.48f to Color(0xFF1F3126),
            1f to Color(0xFF15211A),
        )
    } else {
        arrayOf(
            0f to Color(0xFF27402F),
            0.48f to SessionBackground,
            1f to Color(0xFF121C16),
        )
    }
    drawRect(
        brush = Brush.radialGradient(
            colorStops = colorStops,
            center = Offset(size.width * 0.5f, -size.height * 0.1f),
            radius = max(size.width, size.height) * 1.15f,
        ),
    )
}

private tailrec fun Context.findStudySessionActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findStudySessionActivity()
    else -> null
}

@Composable
private fun SessionThemePickerDialog(
    selectedOptionNumber: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val cardShape = RoundedCornerShape(14.dp)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.92f)
                .clip(RoundedCornerShape(24.dp))
                .background(SessionBackground)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.study_session_background_pick),
                style = FocusHarborTheme.typography.xs.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp),
                color = SessionText,
            )
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 118.dp),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items = sessionBackgroundOptions, key = { it.number }) { option ->
                    val selected = option.number == selectedOptionNumber
                    Column(
                        modifier = Modifier
                            .clip(cardShape)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) SessionText else Color.White.copy(alpha = 0.12f),
                                shape = cardShape,
                            )
                            .clickable { onSelect(option.number) },
                    ) {
                        Image(
                            painter = painterResource(option.drawableRes),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.3f),
                        )
                        Text(
                            option.number.toString().padStart(2, '0'),
                            style = FocusHarborTheme.typography.xs.copy(fontWeight = FontWeight.SemiBold),
                            color = if (selected) SessionText else SessionSecondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SessionBackground)
                                .padding(vertical = 4.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
