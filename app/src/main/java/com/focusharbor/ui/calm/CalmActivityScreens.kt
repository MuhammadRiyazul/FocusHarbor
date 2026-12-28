package com.focusharbor.ui.calm

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusharbor.R
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.max

private const val BREATHING_DURATION_MS = 10 * 60 * 1000L
private const val PANIC_DURATION_MS = 60 * 1000L

private data class BreathingPhase(
    val durationSeconds: Int,
    val promptRes: Int,
    val targetScale: Float,
)

private data class BreathingPattern(
    val titleRes: Int,
    val summaryRes: Int,
    val phases: List<BreathingPhase>,
)

private val BREATHING_PATTERNS = listOf(
    BreathingPattern(
        titleRes = R.string.calm_breathing_pattern_steady,
        summaryRes = R.string.calm_breathe_loop,
        phases = listOf(
            BreathingPhase(4, R.string.calm_breathe_in, 1f),
            BreathingPhase(4, R.string.calm_breathe_out, 0.76f),
        ),
    ),
    BreathingPattern(
        titleRes = R.string.calm_breathing_pattern_box,
        summaryRes = R.string.calm_breathe_box_summary,
        phases = listOf(
            BreathingPhase(4, R.string.calm_breathe_in, 1f),
            BreathingPhase(4, R.string.calm_breathe_hold, 1f),
            BreathingPhase(4, R.string.calm_breathe_out, 0.76f),
            BreathingPhase(4, R.string.calm_breathe_hold, 0.76f),
        ),
    ),
    BreathingPattern(
        titleRes = R.string.calm_breathing_pattern_478,
        summaryRes = R.string.calm_breathe_478_summary,
        phases = listOf(
            BreathingPhase(4, R.string.calm_breathe_in, 1f),
            BreathingPhase(7, R.string.calm_breathe_hold, 1f),
            BreathingPhase(8, R.string.calm_breathe_out, 0.76f),
        ),
    ),
)

private data class BreathingPosition(val index: Int, val msIntoPhase: Long)

private fun breathingPositionAt(pattern: BreathingPattern, elapsedMs: Long): BreathingPosition {
    val cycleMs = pattern.phases.sumOf { it.durationSeconds.toLong() * 1_000L }
    var positionMs = elapsedMs.coerceAtLeast(0L) % cycleMs
    pattern.phases.forEachIndexed { index, phase ->
        val phaseMs = phase.durationSeconds * 1_000L
        if (positionMs < phaseMs) return BreathingPosition(index, positionMs)
        positionMs -= phaseMs
    }
    return BreathingPosition(pattern.phases.lastIndex, 0L)
}

@Composable
fun BreathingExerciseScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    var startedAt by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var elapsed by remember(startedAt) { mutableLongStateOf(0L) }
    var selectedPatternIndex by remember { mutableIntStateOf(0) }
    var showPatternPicker by remember { mutableStateOf(false) }
    LaunchedEffect(startedAt) {
        while (elapsed < BREATHING_DURATION_MS) {
            elapsed = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
            if (elapsed >= BREATHING_DURATION_MS) break
            delay(200L)
        }
        elapsed = BREATHING_DURATION_MS
    }

    val remainingSeconds = max(0L, (BREATHING_DURATION_MS - elapsed + 999L) / 1000L).toInt()
    val isComplete = elapsed >= BREATHING_DURATION_MS
    val pattern = BREATHING_PATTERNS[selectedPatternIndex]
    val position = breathingPositionAt(pattern, elapsed)
    val phase = pattern.phases[position.index]
    val previousScale =
        pattern.phases[(position.index - 1 + pattern.phases.size) % pattern.phases.size].targetScale
    // Animated by hand so every phase starts from the size the previous phase ended at. The first inhale
    // therefore grows too (before, it began at full size and only shrank).
    val scaleAnim = remember { Animatable(previousScale) }
    LaunchedEffect(startedAt, selectedPatternIndex, position.index, isComplete) {
        if (isComplete) {
            scaleAnim.animateTo(1f, tween(durationMillis = 600))
            return@LaunchedEffect
        }
        if (position.msIntoPhase == 0L) scaleAnim.snapTo(previousScale)
        // Only the time left in this phase, so the circle lands on the same beat as the text.
        val remainingMs = (phase.durationSeconds * 1_000L - position.msIntoPhase).toInt().coerceAtLeast(1)
        scaleAnim.animateTo(
            targetValue = phase.targetScale,
            animationSpec = tween(durationMillis = remainingMs, easing = FastOutSlowInEasing),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        colors.primarySage.copy(alpha = 0.20f),
                        colors.primarySage.copy(alpha = 0.06f),
                        colors.background,
                    ),
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        CalmActivityTopBar(
            onClose = onClose,
            badgeText = stringResource(R.string.calm_activity_not_tracked),
            modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = 80.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.calm_breathing_title),
                style = typography.tinyLabel,
                color = colors.secondaryText,
                textAlign = TextAlign.Center,
            )
            OutlinedButton(
                onClick = { showPatternPicker = true },
                modifier = Modifier.padding(top = 7.dp),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, colors.outline),
                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 5.dp),
            ) {
                Text(
                    text = stringResource(R.string.calm_breathe_pattern_button, stringResource(pattern.titleRes)),
                    style = typography.xs,
                    color = colors.forestText,
                )
                FocusHarborIcon(
                    key = "chevron-down",
                    contentDescription = null,
                    size = 15.dp,
                    tint = colors.forestText,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = formatCountdown(remainingSeconds),
                style = typography.h1.copy(
                    fontFamily = typography.numericFamily,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = colors.primaryText,
                modifier = Modifier.padding(top = 8.dp, bottom = 10.dp),
            )
            Box(
                modifier = Modifier
                    .size(210.dp)
                    .graphicsLayer(scaleX = scaleAnim.value, scaleY = scaleAnim.value)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(colors.tertiaryMoss, colors.primarySage),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(phase.promptRes),
                    style = typography.h3.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(18.dp),
                )
            }
            Text(
                text = stringResource(if (isComplete) R.string.calm_breathe_complete else pattern.summaryRes),
                style = typography.sm,
                color = colors.secondaryText,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp),
            )
            if (isComplete) {
                CalmPrimaryAction(
                    text = stringResource(R.string.calm_breathe_restart),
                    onClick = { startedAt = SystemClock.elapsedRealtime() },
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                )
            } else {
                Button(
                    onClick = onClose,
                    modifier = Modifier.padding(top = 16.dp).height(44.dp),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primarySage.copy(alpha = 0.24f),
                        contentColor = colors.forestText,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.calm_breathe_end),
                        style = typography.btn,
                        color = colors.forestText,
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.calm_breathe_exit_hint),
            style = typography.xs,
            color = colors.secondaryText,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
        )
    }

    if (showPatternPicker) {
        AlertDialog(
            onDismissRequest = { showPatternPicker = false },
            title = {
                Text(
                    stringResource(R.string.calm_breathing_pattern_choose_title),
                    style = typography.h3,
                    color = colors.primaryText,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BREATHING_PATTERNS.forEachIndexed { index, option ->
                        OutlinedButton(
                            onClick = {
                                selectedPatternIndex = index
                                showPatternPicker = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (index == selectedPatternIndex) colors.primarySage else colors.outline,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        stringResource(option.titleRes),
                                        style = typography.btn,
                                        color = colors.primaryText,
                                    )
                                    Text(
                                        stringResource(option.summaryRes),
                                        style = typography.xs,
                                        color = colors.secondaryText,
                                    )
                                }
                                if (index == selectedPatternIndex) {
                                    FocusHarborIcon(
                                        key = FocusHarborIcons.ACTION_CHECK,
                                        contentDescription = null,
                                        size = 18.dp,
                                        tint = colors.forestText,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPatternPicker = false }) {
                    Text(stringResource(R.string.calm_done), color = colors.forestText)
                }
            },
            containerColor = colors.elevatedSurface,
        )
    }
}

@Composable
fun MindfulPauseScreen(minutes: Int, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val totalMs = minutes.coerceIn(1, 5) * 60_000L
    var startedAt by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var elapsed by remember(startedAt) { mutableLongStateOf(0L) }
    LaunchedEffect(startedAt, totalMs) {
        while (elapsed < totalMs) {
            elapsed = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
            if (elapsed >= totalMs) break
            delay(200L)
        }
        elapsed = totalMs
    }
    val remaining = max(0L, (totalMs - elapsed + 999L) / 1000L).toInt()
    val isComplete = elapsed >= totalMs
    val progress = (elapsed.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to colors.primarySage.copy(alpha = 0.28f),
                            0.62f to Color.Transparent,
                            1f to Color.Transparent,
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.45f),
                        radius = max(size.width, size.height) * 0.62f,
                    ),
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        CalmActivityTopBar(
            onClose = onClose,
            badgeText = stringResource(R.string.calm_activity_not_tracked),
            modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = stringResource(R.string.calm_mindful_title_short).uppercase(Locale.ROOT),
                style = typography.tinyLabel,
                color = colors.secondaryText,
                textAlign = TextAlign.Center,
            )
            Box(
                modifier = Modifier.padding(vertical = 14.dp).size(190.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 8.dp.toPx()
                    drawArc(
                        color = colors.outline.copy(alpha = 0.65f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke),
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                    )
                    drawArc(
                        color = colors.primarySage,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formatCountdown(remaining),
                        style = typography.h1.copy(
                            fontFamily = typography.numericFamily,
                            fontSize = 40.sp,
                            lineHeight = 40.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-1).sp,
                        ),
                        color = colors.primaryText,
                    )
                    Text(
                        text = stringResource(R.string.calm_mindful_just_stop),
                        style = typography.xs.copy(
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp,
                        ),
                        color = colors.secondaryText,
                    )
                }
            }
            Text(
                text = stringResource(if (isComplete) R.string.calm_mindful_complete else R.string.calm_mindful_still_here),
                style = typography.sm.copy(
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                ),
                color = colors.secondaryText,
                textAlign = TextAlign.Center,
            )
            if (isComplete) {
                CalmPrimaryAction(
                    text = stringResource(R.string.calm_done),
                    onClick = onClose,
                    modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                )
            } else {
                Button(
                    onClick = onClose,
                    modifier = Modifier.padding(top = 16.dp).height(44.dp),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primarySage.copy(alpha = 0.24f),
                        contentColor = colors.forestText,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.calm_mindful_end_early),
                        style = typography.btn,
                        color = colors.forestText,
                    )
                }
            }
        }
    }
}

@Composable
fun GroundingExerciseScreen(onClose: () -> Unit, onBackToCalm: () -> Unit) {
    BackHandler(onBack = onClose)
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    var stepIndex by remember { mutableIntStateOf(0) }
    var foundCount by remember { mutableIntStateOf(0) }
    val counts = listOf(5, 4, 3, 2, 1)
    val prompts = listOf(
        R.string.calm_grounding_see,
        R.string.calm_grounding_feel,
        R.string.calm_grounding_hear,
        R.string.calm_grounding_smell,
        R.string.calm_grounding_taste,
    )

    if (stepIndex >= counts.size) {
        var pop by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { pop = true }
        val scale by animateFloatAsState(
            targetValue = if (pop) 1f else 0.55f,
            animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
            label = "grounding-complete-pop",
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            CalmExitButton(onClose = onClose, modifier = Modifier.align(Alignment.Start))
            Spacer(Modifier.weight(0.5f))
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .graphicsLayer(scaleX = scale, scaleY = scale)
                    .border(1.5.dp, colors.primarySage.copy(alpha = 0.5f), CircleShape)
                    .clip(CircleShape)
                    .background(colors.primarySage.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                FocusHarborIcon(
                    key = FocusHarborIcons.CALM_GROUNDING,
                    contentDescription = null,
                    size = 36.dp,
                    tint = colors.forestText,
                )
            }
            Text(
                text = stringResource(R.string.calm_ground_complete_title),
                style = typography.h2,
                color = colors.primaryText,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp),
            )
            Text(
                text = stringResource(R.string.calm_ground_complete_body),
                style = typography.sm,
                color = colors.secondaryText,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )
            Row(
                modifier = Modifier.padding(top = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(5) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(colors.forestText))
                }
            }
            Button(
                onClick = onBackToCalm,
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primarySage.copy(alpha = 0.24f),
                    contentColor = colors.forestText,
                ),
            ) {
                Text(stringResource(R.string.calm_back_to_space), color = colors.forestText)
            }
            Spacer(Modifier.weight(0.5f))
        }
        return
    }

    val target = counts[stepIndex]
    val allFound = foundCount >= target
    val nextLabel = when {
        !allFound -> R.string.calm_ground_skip
        stepIndex == counts.lastIndex -> R.string.calm_ground_done
        else -> R.string.calm_ground_next
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CalmActivityTopBar(
            onClose = onClose,
            badgeText = stringResource(R.string.calm_activity_not_tracked),
        )
        Spacer(Modifier.weight(0.25f))
        Text(
            text = stringResource(R.string.calm_grounding_header),
            style = typography.tinyLabel,
            color = colors.secondaryText,
        )
        Text(
            text = target.toString(),
            style = typography.h1.copy(
                fontFamily = typography.numericFamily,
                fontSize = 92.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 100.sp,
            ),
            color = colors.forestText,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            text = "${target} ${stringResource(prompts[stepIndex])}",
            style = typography.h3,
            color = colors.primaryText,
            textAlign = TextAlign.Center,
        )
        Row(
            modifier = Modifier.padding(top = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(target) { index ->
                Box(
                    Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(if (index < foundCount) colors.primaryForest else colors.outline),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { if (foundCount < target) foundCount += 1 },
                enabled = foundCount < target,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primarySage.copy(alpha = 0.24f),
                    contentColor = colors.forestText,
                    disabledContainerColor = colors.disabled.copy(alpha = 0.18f),
                    disabledContentColor = colors.disabled,
                ),
            ) {
                Text(stringResource(R.string.calm_ground_found_one), textAlign = TextAlign.Center)
            }
            OutlinedButton(
                onClick = {
                    stepIndex += 1
                    foundCount = 0
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 14.dp),
                border = BorderStroke(1.dp, colors.outline),
            ) {
                Text(
                    text = stringResource(nextLabel),
                    color = colors.forestText,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Text(
            text = stringResource(R.string.calm_ground_footer, stepIndex + 1),
            style = typography.xs,
            color = colors.secondaryText,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp),
        )
        Spacer(Modifier.weight(0.45f))
    }
}

@Composable
fun ThoughtLabelingScreen(
    contentPadding: PaddingValues,
    onClose: () -> Unit,
    onBackToCalm: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    var step by remember { mutableIntStateOf(0) }
    var thought by remember { mutableStateOf("") }
    var evidence by remember { mutableStateOf("") }
    var otherExplanation by remember { mutableStateOf("") }
    var isFact by remember { mutableStateOf(false) }
    val privacyBadge = if (step == 0) stringResource(R.string.calm_nothing_saved_badge) else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 8.dp)) {
            CalmPageHeader(
                title = stringResource(R.string.calm_thought_title),
                onBack = onClose,
                badgeText = privacyBadge,
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (step < 4) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = colors.glass,
                    border = BorderStroke(1.dp, colors.glassBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.calm_thought_step, step + 1),
                            style = typography.tinyLabel,
                            color = colors.secondaryText,
                        )
                        when (step) {
                            0 -> {
                                Text(stringResource(R.string.calm_thought_what), style = typography.h3, color = colors.primaryText)
                                OutlinedTextField(
                                    value = thought,
                                    onValueChange = { thought = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    minLines = 3,
                                    shape = RoundedCornerShape(14.dp),
                                    placeholder = { Text(stringResource(R.string.calm_thought_plainly)) },
                                )
                                CalmPrimaryAction(
                                    text = stringResource(R.string.calm_thought_next),
                                    onClick = { step = 1 },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = thought.isNotBlank(),
                                )
                                Text(stringResource(R.string.calm_thought_nothing_saved), style = typography.xs, color = colors.secondaryText)
                            }
                            1 -> {
                                Text(stringResource(R.string.calm_thought_fact_or_worry), style = typography.h3, color = colors.primaryText)
                                if (thought.isNotBlank()) {
                                    Text("“$thought”", style = typography.sm, color = colors.secondaryText)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { isFact = true; step = 4 },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                    ) { Text(stringResource(R.string.calm_thought_fact), color = colors.forestText) }
                                    CalmPrimaryAction(
                                        text = stringResource(R.string.calm_thought_worry),
                                        onClick = { isFact = false; step = 2 },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            2 -> {
                                Text(stringResource(R.string.calm_thought_evidence), style = typography.h3, color = colors.primaryText)
                                OutlinedTextField(
                                    value = evidence,
                                    onValueChange = { evidence = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    minLines = 3,
                                    shape = RoundedCornerShape(14.dp),
                                    placeholder = { Text(stringResource(R.string.calm_thought_evidence_hint)) },
                                )
                                CalmPrimaryAction(
                                    text = stringResource(R.string.calm_thought_next),
                                    onClick = { step = 3 },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            else -> {
                                Text(stringResource(R.string.calm_thought_other), style = typography.h3, color = colors.primaryText)
                                OutlinedTextField(
                                    value = otherExplanation,
                                    onValueChange = { otherExplanation = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    minLines = 3,
                                    shape = RoundedCornerShape(14.dp),
                                    placeholder = { Text(stringResource(R.string.calm_thought_other_hint)) },
                                )
                                CalmPrimaryAction(
                                    text = stringResource(R.string.calm_thought_finish),
                                    onClick = { step = 4 },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = colors.glass,
                    border = BorderStroke(1.dp, colors.glassBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        FocusHarborIcon(key = "tag", contentDescription = null, size = 36.dp, tint = colors.forestText)
                        Text(stringResource(R.string.calm_thought_thanks), style = typography.h3, color = colors.primaryText)
                        Text(
                            stringResource(if (isFact) R.string.calm_thought_fact_finish else R.string.calm_thought_worry_finish),
                            style = typography.sm,
                            color = colors.secondaryText,
                            textAlign = TextAlign.Center,
                        )
                        Text(stringResource(R.string.calm_thought_nothing_saved), style = typography.xs, color = colors.secondaryText)
                        CalmPrimaryAction(
                            text = stringResource(R.string.calm_back_to_space),
                            onClick = onBackToCalm,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(onClick = {
                            step = 0
                            thought = ""
                            evidence = ""
                            otherExplanation = ""
                            isFact = false
                        }) {
                            Text(stringResource(R.string.calm_thought_label_another), color = colors.forestText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PanicModeScreen(onComplete: () -> Unit) {
    BackHandler(enabled = true) { /* Panic Mode intentionally has no dismiss or skip action. */ }
    val startedAt = remember { SystemClock.elapsedRealtime() }
    var remaining by remember { mutableIntStateOf(60) }
    LaunchedEffect(startedAt) {
        while (remaining > 0) {
            val elapsed = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
            remaining = ((PANIC_DURATION_MS - elapsed + 999L) / 1000L).toInt().coerceAtLeast(0)
            if (remaining <= 0) break
            delay(200L)
        }
        onComplete()
    }

    val typography = FocusHarborTheme.typography
    val offWhite = Color(0xFFF4F6F1)
    val mint = Color(0xFF96F6CA)
    val transition = rememberInfiniteTransition(label = "panic-breathing")
    val orbScale by transition.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "panic-orb-scale",
    )
    val orbAlpha by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "panic-orb-alpha",
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to Color(0xFF2E4A37),
                        0.35f to Color(0xFF243B2C),
                        0.76f to Color(0xFF1B2B21),
                        1f to Color(0xFF1B2B21),
                    ),
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(160.dp)
                .graphicsLayer(scaleX = orbScale, scaleY = orbScale, alpha = orbAlpha)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to mint.copy(alpha = 0.48f),
                            0.35f to mint.copy(alpha = 0.26f),
                            0.72f to mint.copy(alpha = 0.025f),
                            0.76f to Color.Transparent,
                            1f to Color.Transparent,
                        ),
                    ),
                ),
        )
        Text(
            text = remaining.toString(),
            style = typography.h1.copy(
                fontFamily = typography.numericFamily,
                fontSize = 58.sp,
                lineHeight = 58.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-2).sp,
            ),
            color = offWhite,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            text = stringResource(R.string.calm_panic_copy),
            style = typography.h2,
            color = offWhite,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(
            text = stringResource(R.string.calm_panic_return_copy),
            style = typography.sm.copy(lineHeight = 18.85.sp),
            color = offWhite.copy(alpha = 0.82f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 7.dp),
        )
        Row(
            modifier = Modifier.padding(top = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FocusHarborIcon(
                key = "lock",
                contentDescription = null,
                size = 14.dp,
                tint = offWhite.copy(alpha = 0.71f),
            )
            Text(
                text = stringResource(R.string.calm_panic_no_skip),
                style = typography.xs,
                color = offWhite.copy(alpha = 0.71f),
            )
        }
    }
}

@Composable
private fun CalmExitButton(onClose: () -> Unit, modifier: Modifier = Modifier) {
    val colors = FocusHarborTheme.colors
    IconButton(onClick = onClose, modifier = modifier.size(44.dp)) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .border(1.5.dp, colors.outline, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            FocusHarborIcon(
                key = "x",
                contentDescription = stringResource(R.string.calm_cancel),
                size = 18.dp,
                tint = colors.secondaryText,
            )
        }
    }
}

@Composable
private fun CalmActivityTopBar(
    onClose: () -> Unit,
    badgeText: String? = null,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth().height(44.dp)) {
        CalmExitButton(onClose = onClose, modifier = Modifier.align(Alignment.CenterStart))
        if (badgeText != null) {
            CalmPrivacyBadge(
                text = badgeText,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

@Composable
private fun CalmPageHeader(
    title: String,
    onBack: () -> Unit,
    badgeText: String? = null,
) {
    val colors = FocusHarborTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(42.dp)) {
            // Same outlined frame as the close button on the breathing and mindful screens.
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .border(1.5.dp, colors.outline, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                FocusHarborIcon(
                    key = FocusHarborIcons.ACTION_BACK,
                    contentDescription = stringResource(R.string.calm_back),
                    size = 20.dp,
                    tint = colors.primaryText,
                )
            }
        }
        Text(
            text = title,
            style = FocusHarborTheme.typography.h3,
            color = colors.primaryText,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        badgeText?.let { CalmPrivacyBadge(text = it) }
    }
}

@Composable
private fun CalmPrivacyBadge(text: String, modifier: Modifier = Modifier) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = colors.surfaceVariant.copy(alpha = if (colors.isDark) 0.78f else 0.72f),
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.72f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FocusHarborIcon(
                key = "lock",
                contentDescription = null,
                size = 12.dp,
                tint = colors.secondaryText,
            )
            Text(
                text = text,
                style = FocusHarborTheme.typography.xs.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = colors.secondaryText,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CalmPrimaryAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = FocusHarborTheme.colors
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primaryForest,
            contentColor = Color.White,
            disabledContainerColor = colors.disabled.copy(alpha = 0.35f),
            disabledContentColor = colors.secondaryText,
        ),
    ) {
        Text(text, color = if (enabled) Color.White else colors.secondaryText)
    }
}

private fun formatCountdown(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return "%02d:%02d".format(safe / 60, safe % 60)
}
