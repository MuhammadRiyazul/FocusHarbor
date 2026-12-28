package com.focusharbor.ui.clock

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusharbor.R
import com.focusharbor.data.repository.ClockStyleState
import com.focusharbor.data.repository.PrototypeDefaults
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborPalette
import com.focusharbor.ui.theme.FocusHarborTheme
import kotlin.math.abs
import kotlin.math.sin
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.serialization.decodeFromString

private val LANDSCAPE_CONTROLS_WIDTH = 240.dp
private const val STYLE_GRID_COLUMNS = 3
private val FLIP_PORTRAIT_MAX_CARD = 320.dp
private val FLIP_SCREEN_BG = Color(0xFF0A0B0E)
// Flip card colour and a soft perspective distance (dp) so the falling flap widens toward the viewer, as in the reference.
private val FLIP_CARD_COLOR = Color(0xFF17181C)
// Landscape flip digits use the same size as the digital clock digits in landscape (82sp).
// Flip sizes, matched to the 22 Dec reference screenshots: square cards, 22 dp gap,
// digit ink about 69% of the card height. Font size is a share of the card side, so it grows with the card.
private val FLIP_CARD_GAP = 22.dp
private const val FLIP_DIGIT_EM = 0.92f
// Two-digit values are a little narrower than the default font, as in the reference.
private const val FLIP_DIGIT_SCALE_X = 0.78f
private const val FLIP_CAMERA_DISTANCE = 320f
private const val SHEET_SETTINGS = "settings"
private const val SHEET_LAPS = "laps"
private const val STYLE_DIGITAL = "digital"
private const val STYLE_ANALOG = "analog"
private const val STYLE_FLIP = "flip"
private const val STYLE_RING = "ring"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClockRouteScreen(
    clockStyleJson: String,
    onClockStylesChanged: (ClockStyleState) -> Unit,
    viewModel: ClockViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val now = remember(viewModel.pulseElapsedRealtime) { LocalDateTime.now() }
    val activeMode = viewModel.mode

    var styles by remember(clockStyleJson) {
        mutableStateOf(parseClockStyles(clockStyleJson))
    }
    val selectedStyle = styleFor(styles, activeMode)
    var controlsVisible by rememberSaveable { mutableStateOf(false) }
    var controlsInteraction by remember { mutableIntStateOf(0) }
    var activeSheet by rememberSaveable { mutableStateOf<String?>(null) }
    var customTimerEditor by rememberSaveable { mutableStateOf(false) }

    // Time of the last tap on the screen or a control. One physical tap can reach both the face and the
    // screen-level listener, so a toggle is ignored if it follows another tap within 300 ms.
    val lastTap = remember { LongArray(1) }

    fun revealControls() {
        lastTap[0] = System.currentTimeMillis()
        controlsVisible = true
        controlsInteraction += 1
    }

    // Tap on the digits or on empty space: hide the controls if they are showing, show them if not.
    // While a sheet, the custom timer editor, or a completion acknowledgement is open, the controls stay visible.
    fun toggleControls() {
        val now = System.currentTimeMillis()
        if (now - lastTap[0] < 300L) return
        if (activeSheet != null || customTimerEditor || viewModel.timerNeedsCompletionAcknowledgement) {
            revealControls()
            return
        }
        if (controlsVisible) {
            lastTap[0] = now
            controlsVisible = false
        } else {
            revealControls()
        }
    }

    fun setStyle(targetMode: String, targetStyle: String, revealAfter: Boolean = true) {
        val updated = when (targetMode) {
            ClockViewModel.MODE_CLOCK -> styles.copy(clock = targetStyle)
            ClockViewModel.MODE_TIMER -> styles.copy(timer = targetStyle)
            else -> styles.copy(stopwatch = targetStyle)
        }
        styles = updated
        onClockStylesChanged(updated)
        if (revealAfter) revealControls()
    }

    fun stepCurrentStyle(forward: Boolean, revealAfter: Boolean = true) {
        val choices = styleChoices(activeMode)
        val index = choices.indexOf(selectedStyle).coerceAtLeast(0)
        val step = if (forward) 1 else -1
        val nextIndex = (index + step + choices.size) % choices.size
        setStyle(activeMode, choices[nextIndex], revealAfter)
    }

    fun cycleCurrentStyle() = stepCurrentStyle(forward = true)

    // Swipe changes the style but keeps the controls in their current state: hidden stays hidden.
    fun swipeCurrentStyle(forward: Boolean) = stepCurrentStyle(forward, revealAfter = false)

    LaunchedEffect(
        controlsVisible,
        controlsInteraction,
        activeSheet,
        customTimerEditor,
        viewModel.timerNeedsCompletionAcknowledgement,
    ) {
        if (
            controlsVisible &&
            activeSheet == null &&
            !customTimerEditor &&
            !viewModel.timerNeedsCompletionAcknowledgement
        ) {
            delay(2_000L)
            controlsVisible = false
        }
    }

    LaunchedEffect(activeMode, viewModel.timerNeedsCompletionAcknowledgement) {
        if (activeMode == ClockViewModel.MODE_TIMER && viewModel.timerNeedsCompletionAcknowledgement) {
            revealControls()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                if (selectedStyle == STYLE_FLIP) SolidColor(FLIP_SCREEN_BG)
                else designScreenBrush(selectedStyle, colors.background),
            )
            .imePadding()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { toggleControls() })
            },
    ) {
        if (isLandscape && selectedStyle == STYLE_ANALOG) {
            // Analog keeps its earlier landscape layout: the dial and readout on the left, controls on the right.
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    ClockUtilityDisplay(
                        mode = activeMode,
                        style = selectedStyle,
                        now = now,
                        viewModel = viewModel,
                        isLandscape = true,
                        locale = configuration.locales[0] ?: Locale.getDefault(),
                        onFaceTap = ::toggleControls,
                        onLongPress = ::cycleCurrentStyle,
                        onSwipeStyle = ::swipeCurrentStyle,
                        onShowLaps = {
                            activeSheet = SHEET_LAPS
                            revealControls()
                        },
                    )
                }
                AnimatedVisibility(
                    visible = controlsVisible && activeMode != ClockViewModel.MODE_CLOCK,
                    enter = fadeIn() + slideInVertically { it / 8 },
                    exit = fadeOut() + slideOutVertically { it / 8 },
                    modifier = Modifier
                        .weight(0.72f)
                        .fillMaxHeight(),
                ) {
                    ClockControlsPanel(
                        mode = activeMode,
                        viewModel = viewModel,
                        customTimerEditor = customTimerEditor,
                        onCustomTimerEditorChange = { customTimerEditor = it },
                        onOpenLaps = {
                            activeSheet = SHEET_LAPS
                            revealControls()
                        },
                        onInteraction = ::revealControls,
                    )
                }
            }
        } else if (isLandscape) {
            // Equal padding on both sides keeps the face centred whether or not the controls are shown.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            ) {
                Box(
                    // The face uses the full width in every mode, so timer and stopwatch match the clock size.
                    // The controls panel overlays the right edge only while it is shown.
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    ClockUtilityDisplay(
                        mode = activeMode,
                        style = selectedStyle,
                        now = now,
                        viewModel = viewModel,
                        isLandscape = true,
                        locale = configuration.locales[0] ?: Locale.getDefault(),
                        onFaceTap = ::toggleControls,
                        onLongPress = ::cycleCurrentStyle,
                        onSwipeStyle = ::swipeCurrentStyle,
                        onShowLaps = {
                            activeSheet = SHEET_LAPS
                            revealControls()
                        },
                    )
                }
                AnimatedVisibility(
                    visible = controlsVisible && activeMode != ClockViewModel.MODE_CLOCK,
                    enter = fadeIn(animationSpec = tween(260)) + slideInVertically(animationSpec = tween(260)) { it / 6 },
                    exit = fadeOut(animationSpec = tween(200)) + slideOutVertically(animationSpec = tween(200)) { it / 6 },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(LANDSCAPE_CONTROLS_WIDTH)
                        .fillMaxHeight(),
                ) {
                    ClockControlsPanel(
                        mode = activeMode,
                        viewModel = viewModel,
                        customTimerEditor = customTimerEditor,
                        onCustomTimerEditorChange = { customTimerEditor = it },
                        onOpenLaps = {
                            activeSheet = SHEET_LAPS
                            revealControls()
                        },
                        onInteraction = ::revealControls,
                    )
                }
            }
        } else {
            // The face is centred on the full screen; controls float over the bottom edge so the face never moves.
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    ClockUtilityDisplay(
                        mode = activeMode,
                        style = selectedStyle,
                        now = now,
                        viewModel = viewModel,
                        isLandscape = false,
                        locale = configuration.locales[0] ?: Locale.getDefault(),
                        onFaceTap = ::toggleControls,
                        onLongPress = ::cycleCurrentStyle,
                        onSwipeStyle = ::swipeCurrentStyle,
                        onShowLaps = {
                            activeSheet = SHEET_LAPS
                            revealControls()
                        },
                    )
                }
                AnimatedVisibility(
                    visible = controlsVisible && activeMode != ClockViewModel.MODE_CLOCK,
                    enter = fadeIn(animationSpec = tween(260)) + slideInVertically(animationSpec = tween(260)) { it / 6 },
                    exit = fadeOut(animationSpec = tween(200)) + slideOutVertically(animationSpec = tween(200)) { it / 6 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                ) {
                    ClockControlsPanel(
                        mode = activeMode,
                        viewModel = viewModel,
                        customTimerEditor = customTimerEditor,
                        onCustomTimerEditorChange = { customTimerEditor = it },
                        onOpenLaps = {
                            activeSheet = SHEET_LAPS
                            revealControls()
                        },
                        onInteraction = ::revealControls,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn() + slideInVertically { -it / 8 },
            exit = fadeOut() + slideOutVertically { -it / 8 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
        ) {
            ClockTopControls(
                mode = activeMode,
                onBack = onBack,
                onSelectMode = {
                    viewModel.selectMode(it)
                    customTimerEditor = false
                    revealControls()
                },
                onRotate = {
                    activity?.requestedOrientation = if (isLandscape) {
                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    }
                    revealControls()
                },
                onSettings = {
                    activeSheet = SHEET_SETTINGS
                    revealControls()
                },
                onInteraction = ::revealControls,
            )
        }
    }

    if (activeSheet != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                activeSheet = null
                revealControls()
            },
            sheetState = sheetState,
            containerColor = colors.surface,
            contentColor = colors.primaryText,
            dragHandle = {
                Surface(
                    modifier = Modifier.padding(top = 10.dp, bottom = 6.dp),
                    color = colors.outline,
                    shape = RoundedCornerShape(50),
                ) {
                    Spacer(modifier = Modifier.width(34.dp).height(4.dp))
                }
            },
        ) {
            if (activeSheet == SHEET_SETTINGS) {
                ClockSettingsSheet(
                    styles = styles,
                    onStyleSelected = ::setStyle,
                    onDone = {
                        activeSheet = null
                        revealControls()
                    },
                )
            } else {
                StopwatchLapsSheet(
                    lapTotalsMillis = viewModel.lapTotalsMillis,
                    onDone = {
                        activeSheet = null
                        revealControls()
                    },
                )
            }
        }
    }
}

@Composable
private fun ClockUtilityDisplay(
    mode: String,
    style: String,
    now: LocalDateTime,
    viewModel: ClockViewModel,
    isLandscape: Boolean,
    locale: Locale,
    onFaceTap: () -> Unit,
    onLongPress: () -> Unit,
    onSwipeStyle: (Boolean) -> Unit,
    onShowLaps: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val swipeThresholdPx = with(LocalDensity.current) { 48.dp.toPx() }
    val faceGesture = Modifier
        .pointerInput(mode, style) {
            detectTapGestures(
                onTap = { onFaceTap() },
                onLongPress = { onLongPress() },
            )
        }
        .pointerInput(mode, style) {
            var totalDrag = 0f
            detectHorizontalDragGestures(
                onDragStart = { totalDrag = 0f },
                onHorizontalDrag = { change, dragAmount ->
                    totalDrag += dragAmount
                    change.consume()
                },
                onDragEnd = {
                    when {
                        totalDrag <= -swipeThresholdPx -> onSwipeStyle(true)
                        totalDrag >= swipeThresholdPx -> onSwipeStyle(false)
                    }
                },
                onDragCancel = { totalDrag = 0f },
            )
        }

    if (isDesignStyle(style)) {
        DesignClockFace(
            style = style,
            data = designClockData(mode = mode, now = now, viewModel = viewModel, locale = locale),
            modifier = faceGesture,
            isLandscape = isLandscape,
        )
        return
    }

    when (mode) {
        ClockViewModel.MODE_CLOCK -> {
            val date = now.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
            when (style) {
                STYLE_ANALOG -> {
                    if (isLandscape) {
                        Row(
                            modifier = faceGesture.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            AnalogDial(
                                size = 220.dp,
                                hour = now.hour,
                                minute = now.minute,
                                second = now.second + now.nano / 1_000_000_000f,
                                showSecondHand = true,
                            )
                            Spacer(modifier = Modifier.width(26.dp))
                            ClockExactReadout(now = now, date = date, compact = false)
                        }
                    } else {
                        Column(
                            modifier = faceGesture.fillMaxWidth().padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            AnalogDial(
                                size = 210.dp,
                                hour = now.hour,
                                minute = now.minute,
                                second = now.second + now.nano / 1_000_000_000f,
                                showSecondHand = true,
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            ClockExactReadout(now = now, date = date, compact = true)
                        }
                    }
                }
                STYLE_FLIP -> {
                    val flipDate = now.format(DateTimeFormatter.ofPattern("MMM d, EEE", locale))
                    FlipClockDisplay(
                        hour = pad(now.hour),
                        minute = pad(now.minute),
                        label = flipDate,
                        isLandscape = isLandscape,
                        modifier = faceGesture,
                    )
                }
                else -> {
                    Column(
                        modifier = faceGesture.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "${pad(now.hour)}:${pad(now.minute)}",
                                fontSize = if (isLandscape) 82.sp else 88.sp,
                                lineHeight = if (isLandscape) 92.sp else 98.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = colors.forestText,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Text(
                                text = pad(now.second),
                                modifier = Modifier.padding(start = 5.dp, bottom = 11.dp),
                                fontSize = 27.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = colors.secondaryText,
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = date,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.secondaryText,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        ClockViewModel.MODE_TIMER -> {
            val selectedMillis = viewModel.timerTotalMillis.takeIf { viewModel.timerHasStarted }
                ?: viewModel.selectedTimerSeconds * 1_000L
            val remaining = viewModel.timerRemainingMillis
            val fraction = if (selectedMillis > 0L) {
                (remaining.toFloat() / selectedMillis.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            val formatted = formatTimer(remaining)
            val totalFormatted = formatTimer(selectedMillis)
            val completionText = if (viewModel.timerNeedsCompletionAcknowledgement) {
                stringResource(R.string.clock_timer_complete, totalFormatted)
            } else {
                null
            }
            when (style) {
                STYLE_DIGITAL -> {
                    Column(
                        modifier = faceGesture.fillMaxWidth().padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = formatted,
                            fontSize = if (isLandscape) 82.sp else 84.sp,
                            lineHeight = 92.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = colors.forestText,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (viewModel.timerHasStarted) {
                                stringResource(R.string.clock_timer_of, totalFormatted)
                            } else {
                                stringResource(R.string.clock_ready)
                            },
                            fontSize = 14.sp,
                            color = colors.secondaryText,
                        )
                        TimerProgressBar(fraction = fraction, modifier = Modifier.padding(top = 20.dp))
                        completionText?.let {
                            CompletionReadout(text = it, modifier = Modifier.padding(top = 16.dp))
                        }
                    }
                }
                STYLE_FLIP -> {
                    Column(
                        // Landscape uses the full face area, the same as the clock flip, so the card size matches.
                        modifier = if (isLandscape) faceGesture.fillMaxSize()
                        else faceGesture.fillMaxWidth().padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        TimerFlipDisplay(
                            remainingMillis = remaining,
                            hasHours = selectedMillis >= 3_600_000L,
                            landscape = isLandscape,
                        )
                        completionText?.let {
                            CompletionReadout(text = it, modifier = Modifier.padding(top = 12.dp))
                        }
                    }
                }
                else -> {
                    Column(
                        modifier = faceGesture.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            TimerRing(
                                fraction = fraction,
                                size = if (isLandscape) 210.dp else 230.dp,
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = formatted,
                                    fontSize = if (isLandscape) 38.sp else 42.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    color = colors.primaryText,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Text(
                                    text = if (viewModel.timerHasStarted) {
                                        stringResource(R.string.clock_timer_of, totalFormatted)
                                    } else {
                                        stringResource(R.string.clock_ready)
                                    },
                                    modifier = Modifier.padding(top = 4.dp),
                                    fontSize = 12.sp,
                                    color = colors.secondaryText,
                                )
                            }
                        }
                        completionText?.let {
                            CompletionReadout(text = it, modifier = Modifier.padding(top = 12.dp))
                        }
                    }
                }
            }
        }
        else -> {
            val elapsed = viewModel.stopwatchElapsedMillis
            val formatted = formatStopwatch(elapsed)
            when (style) {
                STYLE_ANALOG -> {
                    Column(
                        modifier = faceGesture.fillMaxWidth().padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        AnalogDial(
                            size = if (isLandscape) 196.dp else 200.dp,
                            hour = (elapsed / 3_600_000L).toInt(),
                            minute = ((elapsed / 60_000L) % 60L).toInt(),
                            second = (elapsed % 60_000L) / 1_000f,
                            showSecondHand = true,
                        )
                        Text(
                            text = formatted,
                            modifier = Modifier.padding(top = 12.dp),
                            fontSize = 35.sp,
                            lineHeight = 42.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = colors.forestText,
                        )
                    }
                }
                STYLE_FLIP -> {
                    StopwatchFlipDisplay(
                        elapsedMillis = elapsed,
                        lapTotalsMillis = viewModel.lapTotalsMillis,
                        onShowLaps = onShowLaps,
                        landscape = isLandscape,
                        modifier = faceGesture,
                    )
                }
                else -> {
                    Column(
                        modifier = faceGesture.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        MeasuredBox(modifier = Modifier.fillMaxWidth()) {
                            val fontScale = LocalConfiguration.current.fontScale.coerceAtLeast(0.5f)
                            val maxFittingFontSizeSp = maxWidth.value /
                                (formatted.length.toFloat() * 0.68f * fontScale)
                            val maximumFontSizeSp = 82f
                            val fontSize = minOf(maxFittingFontSizeSp, maximumFontSizeSp)
                                .coerceAtLeast(30f)
                                .sp
                            Text(
                                text = formatted,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center,
                                fontSize = fontSize,
                                lineHeight = fontSize * 1.08f,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = colors.forestText,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        LatestLapButton(
                            lapTotalsMillis = viewModel.lapTotalsMillis,
                            onClick = onShowLaps,
                            modifier = Modifier.padding(top = 14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun designClockData(
    mode: String,
    now: LocalDateTime,
    viewModel: ClockViewModel,
    locale: Locale,
): DesignClockData {
    return when (mode) {
        ClockViewModel.MODE_CLOCK -> DesignClockData(
            isClock = true,
            hh = pad(now.hour),
            mm = pad(now.minute),
            label = stringResource(R.string.clock_mode_clock),
            sub = now.format(DateTimeFormatter.ofPattern("MMM d, EEE", locale)),
            fraction = (now.hour * 3_600 + now.minute * 60 + now.second) / 86_400f,
            analogHour = now.hour,
            analogMinute = now.minute,
            analogSecond = now.second + now.nano / 1_000_000_000f,
            running = true,
        )
        ClockViewModel.MODE_TIMER -> {
            val selectedMillis = viewModel.timerTotalMillis.takeIf { viewModel.timerHasStarted }
                ?: viewModel.selectedTimerSeconds * 1_000L
            val remaining = viewModel.timerRemainingMillis.coerceAtLeast(0L)
            val seconds = (remaining + 999L) / 1_000L
            DesignClockData(
                isClock = false,
                hh = pad(((seconds / 60L) % 100L).toInt()),
                mm = pad((seconds % 60L).toInt()),
                label = stringResource(R.string.clock_mode_timer),
                sub = if (viewModel.timerHasStarted) {
                    stringResource(R.string.clock_timer_of, formatTimer(selectedMillis))
                } else {
                    stringResource(R.string.clock_ready)
                },
                fraction = if (selectedMillis > 0L) {
                    (remaining.toFloat() / selectedMillis.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                },
                analogHour = (seconds / 3_600L).toInt(),
                analogMinute = ((seconds / 60L) % 60L).toInt(),
                analogSecond = (seconds % 60L).toFloat(),
                running = viewModel.timerRunning,
            )
        }
        else -> {
            val elapsed = viewModel.stopwatchElapsedMillis.coerceAtLeast(0L)
            val totalSeconds = elapsed / 1_000L
            DesignClockData(
                isClock = false,
                hh = pad(((totalSeconds / 60L) % 100L).toInt()),
                mm = pad((totalSeconds % 60L).toInt()),
                label = stringResource(R.string.clock_mode_stopwatch),
                sub = "",
                fraction = (elapsed % 60_000L) / 60_000f,
                analogHour = (totalSeconds / 3_600L).toInt(),
                analogMinute = ((totalSeconds / 60L) % 60L).toInt(),
                analogSecond = (elapsed % 60_000L) / 1_000f,
                running = viewModel.stopwatchRunning,
            )
        }
    }
}

@Composable
private fun ClockExactReadout(now: LocalDateTime, date: String, compact: Boolean) {
    val colors = FocusHarborTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "${pad(now.hour)}:${pad(now.minute)}",
                fontSize = if (compact) 32.sp else 40.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                color = colors.forestText,
            )
            Text(
                text = pad(now.second),
                modifier = Modifier.padding(start = 5.dp, bottom = if (compact) 3.dp else 5.dp),
                fontSize = 18.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                color = colors.secondaryText,
            )
        }
        Text(
            text = date,
            modifier = Modifier.padding(top = 4.dp),
            fontSize = 12.sp,
            color = colors.secondaryText,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun AnalogDial(
    size: Dp,
    hour: Int,
    minute: Int,
    second: Float,
    showSecondHand: Boolean,
) {
    val colors = FocusHarborTheme.colors
    Canvas(modifier = Modifier.size(size)) {
        val side = minOf(this.size.width, this.size.height)
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val radius = side * 0.47f
        drawCircle(color = colors.surface, radius = radius, center = center)
        drawCircle(color = colors.outline, radius = radius, center = center, style = Stroke(width = 2.dp.toPx()))
        for (index in 0 until 60) {
            val angle = Math.toRadians(index * 6.0 - 90.0)
            val major = index % 5 == 0
            val startRadius = radius * if (major) 0.80f else 0.86f
            val endRadius = radius * 0.93f
            val start = Offset(
                x = center.x + kotlin.math.cos(angle).toFloat() * startRadius,
                y = center.y + kotlin.math.sin(angle).toFloat() * startRadius,
            )
            val end = Offset(
                x = center.x + kotlin.math.cos(angle).toFloat() * endRadius,
                y = center.y + kotlin.math.sin(angle).toFloat() * endRadius,
            )
            drawLine(
                color = colors.secondaryText.copy(alpha = if (major) 0.86f else 0.56f),
                start = start,
                end = end,
                strokeWidth = if (major) 2.2.dp.toPx() else 1.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        val hourAngle = ((hour % 12) + minute / 60f) * 30f - 90f
        val minuteAngle = (minute + second / 60f) * 6f - 90f
        val secondAngle = second * 6f - 90f
        drawHand(center, hourAngle, radius * 0.52f, 5.dp.toPx(), colors.primaryForest)
        drawHand(center, minuteAngle, radius * 0.73f, 3.dp.toPx(), colors.primaryForest)
        if (showSecondHand) {
            drawHand(center, secondAngle, radius * 0.81f, 1.6.dp.toPx(), colors.error)
        }
        drawCircle(color = colors.primaryForest, radius = 4.dp.toPx(), center = center)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHand(
    center: Offset,
    degrees: Float,
    length: Float,
    strokeWidth: Float,
    color: Color,
) {
    val radians = Math.toRadians(degrees.toDouble())
    val end = Offset(
        x = center.x + kotlin.math.cos(radians).toFloat() * length,
        y = center.y + kotlin.math.sin(radians).toFloat() * length,
    )
    drawLine(color = color, start = center, end = end, strokeWidth = strokeWidth, cap = StrokeCap.Round)
}

/** The size a [MeasuredBox] content reads, like BoxWithConstraintsScope.maxWidth / maxHeight. */
private class MeasuredScope(val maxWidth: Dp, val maxHeight: Dp)

/**
 * Same job as BoxWithConstraints: the content is given the maximum size it can use.
 * Built on SubcomposeLayout, which measures the content with those limits and sizes the box to fit it.
 */
@Composable
private fun MeasuredBox(
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable MeasuredScope.() -> Unit,
) {
    SubcomposeLayout(modifier = modifier) { constraints ->
        val scope = MeasuredScope(constraints.maxWidth.toDp(), constraints.maxHeight.toDp())
        val placeables = subcompose(Unit) { scope.content() }
            .map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val width = placeables.maxOfOrNull { it.width } ?: 0
        val height = placeables.maxOfOrNull { it.height } ?: 0
        layout(width, height) {
            placeables.forEach { placeable ->
                placeable.placeRelative(
                    contentAlignment.align(
                        IntSize(placeable.width, placeable.height),
                        IntSize(width, height),
                        layoutDirection,
                    ),
                )
            }
        }
    }
}

@Composable
private fun SquareFlipRow(
    modifier: Modifier = Modifier,
    count: Int = 2,
    content: @Composable (side: Dp) -> Unit,
) {
    // Landscape: square cards side by side, sized to the available height (or width, if narrower).
    MeasuredBox(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        val side = minOf(maxHeight * 0.91f, (maxWidth - FLIP_CARD_GAP * (count - 1)) / count)
        Row(
            horizontalArrangement = Arrangement.spacedBy(FLIP_CARD_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            content(side)
        }
    }
}

/** Portrait card height: as tall as the space allows, up to a maximum, with the cards stacked and 12dp apart. */
private fun flipPortraitCardHeight(maxWidth: Dp, maxHeight: Dp, count: Int, reserved: Dp): Dp =
    minOf(maxWidth * 0.94f, (maxHeight - reserved - FLIP_CARD_GAP * (count - 1)) / count, FLIP_PORTRAIT_MAX_CARD)

@Composable
private fun FlipClockDisplay(
    hour: String,
    minute: String,
    label: String,
    isLandscape: Boolean,
    modifier: Modifier = Modifier,
) {
    val labelDot = Color(0xFF4CAF50)
    if (isLandscape) {
        SquareFlipRow(modifier = modifier) { side ->
            TimerFlipCard(
                value = hour,
                height = side,
                fontSize = (side.value * FLIP_DIGIT_EM).sp,
                modifier = Modifier.width(side),
                label = label,
                labelDot = labelDot,
            )
            TimerFlipCard(
                value = minute,
                height = side,
                fontSize = (side.value * FLIP_DIGIT_EM).sp,
                modifier = Modifier.width(side),
            )
        }
    } else {
        MeasuredBox(
            modifier = modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            val cardHeight = flipPortraitCardHeight(maxWidth, maxHeight, count = 2, reserved = 0.dp)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(FLIP_CARD_GAP),
            ) {
                TimerFlipCard(
                    value = hour,
                    height = cardHeight,
                    fontSize = (cardHeight.value * FLIP_DIGIT_EM).sp,
                    label = label,
                    labelDot = labelDot,
                )
                TimerFlipCard(
                    value = minute,
                    height = cardHeight,
                    fontSize = (cardHeight.value * FLIP_DIGIT_EM).sp,
                )
            }
        }
    }
}

@Composable
private fun TimerFlipDisplay(remainingMillis: Long, hasHours: Boolean, landscape: Boolean) {
    val totalSeconds = (remainingMillis + 999L) / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds / 60L) % 60L
    val seconds = totalSeconds % 60L
    val values = buildList {
        if (hasHours) add(pad(hours.toInt()))
        add(pad(if (hasHours) minutes.toInt() else (totalSeconds / 60L).toInt()))
        add(pad(seconds.toInt()))
    }
    val timerLabel = stringResource(R.string.clock_mode_timer)
    val timerDot = Color(0xFFF5A623)
    if (landscape) {
        SquareFlipRow(count = values.size) { side ->
            values.forEachIndexed { index, value ->
                TimerFlipCard(
                    value = value,
                    height = side,
                    fontSize = (side.value * FLIP_DIGIT_EM).sp,
                    modifier = Modifier.width(side),
                    label = if (index == 0) timerLabel else null,
                    labelDot = timerDot,
                )
            }
        }
    } else {
        // Reserve room below the cards for the "of 10:00" line and the completion message.
        MeasuredBox(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        ) {
            val cardHeight = flipPortraitCardHeight(maxWidth, maxHeight, count = values.size, reserved = 80.dp)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(FLIP_CARD_GAP),
            ) {
                values.forEachIndexed { index, value ->
                    TimerFlipCard(
                        value = value,
                        height = cardHeight,
                        fontSize = (cardHeight.value * FLIP_DIGIT_EM).sp,
                        label = if (index == 0) timerLabel else null,
                        labelDot = timerDot,
                    )
                }
            }
        }
    }
}

/** One dark flip card: digit split by a dark centre line, optional "● label" on the top card. */
@Composable
private fun TimerFlipCard(
    value: String,
    height: Dp,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    label: String? = null,
    labelDot: Color = Color(0xFFF5A623),
) {
    Box(
        modifier = modifier
            .size(height)
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xFF17181C)),
        contentAlignment = Alignment.Center,
    ) {
        FlipDigit(value = value, fontSize = fontSize)
        if (label != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(labelDot),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF8A8D93),
                )
            }
        }
    }
}

@Composable
private fun StopwatchFlipDisplay(
    elapsedMillis: Long,
    lapTotalsMillis: List<Long>,
    onShowLaps: () -> Unit,
    landscape: Boolean,
    modifier: Modifier = Modifier,
) {
    val totalSeconds = elapsedMillis / 1_000L
    val minuteText = pad(((totalSeconds / 60L) % 100L).toInt())
    val secondText = pad((totalSeconds % 60L).toInt())
    val stopwatchLabel = stringResource(R.string.clock_mode_stopwatch)
    val labelDot = Color(0xFF4CAF50)
    if (landscape) {
        SquareFlipRow(modifier = modifier) { side ->
            TimerFlipCard(
                value = minuteText,
                height = side,
                fontSize = (side.value * FLIP_DIGIT_EM).sp,
                modifier = Modifier.width(side),
                label = stopwatchLabel,
                labelDot = labelDot,
            )
            TimerFlipCard(
                value = secondText,
                height = side,
                fontSize = (side.value * FLIP_DIGIT_EM).sp,
                modifier = Modifier.width(side),
            )
        }
    } else {
        MeasuredBox(
            modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
        ) {
            val cardHeight = flipPortraitCardHeight(maxWidth, maxHeight,
                count = 2,
                reserved = if (lapTotalsMillis.isNotEmpty()) 64.dp else 0.dp,
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(FLIP_CARD_GAP),
            ) {
                TimerFlipCard(
                    value = minuteText,
                    height = cardHeight,
                    fontSize = (cardHeight.value * FLIP_DIGIT_EM).sp,
                    label = stopwatchLabel,
                    labelDot = labelDot,
                )
                TimerFlipCard(
                    value = secondText,
                    height = cardHeight,
                    fontSize = (cardHeight.value * FLIP_DIGIT_EM).sp,
                )
                if (lapTotalsMillis.isNotEmpty()) {
                    LatestLapButton(lapTotalsMillis, onShowLaps)
                }
            }
        }
    }

}

@Composable
private fun FlipDigit(value: String, modifier: Modifier = Modifier, fontSize: TextUnit = 55.sp) {
    // `from` is what the lower half still shows, `to` is the new value. The upper half already shows `to`
    // and the falling top flap shows `from` on its front and `to` (lower half) on its back.
    var from by remember { mutableStateOf(value) }
    var to by remember { mutableStateOf(value) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(value) {
        if (value == to) return@LaunchedEffect
        if (progress.value > 0f) {
            // A new value arrived mid-flip: finish the previous flip instantly, then start this one.
            from = to
            progress.snapTo(0f)
        }
        to = value
        progress.animateTo(1f, tween(durationMillis = 300, easing = LinearEasing))
        from = to
        progress.snapTo(0f)
    }

    val angle = 180f * progress.value
    val showBackFace = angle >= 90f

    // The split and the centre seam sit at the visible middle of the digit's ink, not the middle of its text box.
    val textMeasurer = rememberTextMeasurer()
    val digitStyle = TextStyle(
        fontSize = fontSize,
        lineHeight = fontSize * 1.1f,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        color = FocusHarborPalette.PrimaryTextDark,
        textAlign = TextAlign.Center,
    )
    val toLayout = remember(to, digitStyle) { textMeasurer.measure(to, digitStyle) }
    val fromLayout = remember(from, digitStyle) { textMeasurer.measure(from, digitStyle) }
    val toMid = digitInkMiddle(toLayout, to.length)
    val fromMid = digitInkMiddle(fromLayout, from.length)
    val toHeight = toLayout.size.height.toFloat()

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithContent {
                drawContent()
                // Centre seam at the digit's visible middle. The digit is centred in the card, so its text box starts at (height - textHeight) / 2.
                val seamY = (size.height - toHeight) / 2f + toMid
                val seamHalf = 2.dp.toPx()
                drawRect(
                    color = Color(0xFF060708),
                    topLeft = Offset(0f, seamY - seamHalf),
                    size = Size(size.width, seamHalf * 2f),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        FlipDigitHalf(text = to, upperHalf = true, fontSize = fontSize, splitPx = toMid)
        FlipDigitHalf(text = from, upperHalf = false, fontSize = fontSize, splitPx = fromMid)
        // Shade grows as the flap turns and is darkest edge-on (90 degrees), like the reference flap.
        val shade = 0.7f * abs(sin(Math.toRadians(angle.toDouble()))).toFloat()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationX = angle
                    cameraDistance = FLIP_CAMERA_DISTANCE * density
                }
                .drawWithContent {
                    // Everything is drawn in the flap's own top-half coordinates; the flap is the top half of the card.
                    val half = size.height / 2f
                    drawRect(color = FLIP_CARD_COLOR, size = Size(size.width, half))
                    drawContent()
                    drawRect(color = Color.Black.copy(alpha = shade), size = Size(size.width, half))
                },
            contentAlignment = Alignment.Center,
        ) {
            if (showBackFace) {
                // Back face of the flap: the lower half of the new digit, pre-flipped so it lands upright.
                FlipDigitHalf(
                    text = to,
                    upperHalf = false,
                    fontSize = fontSize,
                    splitPx = toMid,
                    modifier = Modifier.graphicsLayer { rotationX = 180f },
                )
            } else {
                FlipDigitHalf(text = from, upperHalf = true, fontSize = fontSize, splitPx = fromMid)
            }
        }
    }
}

/** Vertical centre of the digit's ink (its visible glyph), measured from the top of the text layout. */
private fun digitInkMiddle(layout: TextLayoutResult, length: Int): Float {
    if (length == 0) return layout.size.height / 2f
    val bounds = layout.getPathForRange(0, length).getBounds()
    return if (bounds.height > 0f) (bounds.top + bounds.bottom) / 2f else layout.size.height / 2f
}

/** Draws the same digit once per half, split at the digit's visible middle (`splitPx`, from the text top). */
@Composable
private fun FlipDigitHalf(
    text: String,
    upperHalf: Boolean,
    fontSize: TextUnit,
    splitPx: Float,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        // Unbounded width: a two-digit value must never wrap onto a second line (that hid the first digit).
        modifier = modifier
            .wrapContentWidth(unbounded = true)
            .graphicsLayer { scaleX = FLIP_DIGIT_SCALE_X }
            .drawWithContent {
            clipRect(
                left = 0f,
                top = if (upperHalf) 0f else splitPx,
                right = size.width,
                bottom = if (upperHalf) splitPx else size.height,
            ) {
                this@drawWithContent.drawContent()
            }
        },
        fontSize = fontSize,
        lineHeight = fontSize * 1.1f,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        color = FocusHarborPalette.PrimaryTextDark,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
    )
}

@Composable
private fun TimerRing(fraction: Float, size: Dp) {
    val colors = FocusHarborTheme.colors
    Canvas(modifier = Modifier.size(size)) {
        val stroke = 6.dp.toPx()
        val arcSize = androidx.compose.ui.geometry.Size(
            width = this.size.width - stroke,
            height = this.size.height - stroke,
        )
        val topLeft = Offset(stroke / 2f, stroke / 2f)
        drawArc(
            color = colors.outline,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawArc(
            color = colors.primarySage,
            startAngle = -90f,
            sweepAngle = 360f * fraction.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun TimerProgressBar(fraction: Float, modifier: Modifier = Modifier) {
    val colors = FocusHarborTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth(0.68f)
            .height(4.dp)
            .clip(CircleShape)
            .background(colors.outline),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(CircleShape)
                .background(colors.primarySage),
        )
    }
}

@Composable
private fun CompletionReadout(text: String, modifier: Modifier = Modifier) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = modifier.widthIn(max = 340.dp),
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceVariant,
        border = BorderStroke(1.dp, colors.outline),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.primaryText,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LatestLapButton(
    lapTotalsMillis: List<Long>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (lapTotalsMillis.isEmpty()) return
    val previous = lapTotalsMillis.getOrNull(lapTotalsMillis.lastIndex - 1) ?: 0L
    val lapMillis = (lapTotalsMillis.last() - previous).coerceAtLeast(0L)
    val label = stringResource(R.string.clock_latest_lap, lapTotalsMillis.size, formatStopwatch(lapMillis))
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = FocusHarborTheme.colors.surfaceVariant,
        border = BorderStroke(1.dp, FocusHarborTheme.colors.outline),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            fontSize = 12.sp,
            color = FocusHarborTheme.colors.primaryText,
            maxLines = 1,
        )
    }
}

@Composable
private fun ClockControlsPanel(
    mode: String,
    viewModel: ClockViewModel,
    customTimerEditor: Boolean,
    onCustomTimerEditorChange: (Boolean) -> Unit,
    onOpenLaps: () -> Unit,
    onInteraction: () -> Unit,
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (isLandscape) 2.dp else 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when (mode) {
            ClockViewModel.MODE_TIMER -> TimerControls(
                viewModel = viewModel,
                customTimerEditor = customTimerEditor,
                onCustomTimerEditorChange = onCustomTimerEditorChange,
                onInteraction = onInteraction,
            )
            ClockViewModel.MODE_STOPWATCH -> StopwatchControls(
                viewModel = viewModel,
                onOpenLaps = onOpenLaps,
                onInteraction = onInteraction,
            )
            else -> Unit
        }
    }
}

@Composable
private fun TimerControls(
    viewModel: ClockViewModel,
    customTimerEditor: Boolean,
    onCustomTimerEditorChange: (Boolean) -> Unit,
    onInteraction: () -> Unit,
) {
    val selectedMinutes = (viewModel.selectedTimerSeconds / 60L).toInt()
    val presets = listOf(1, 5, 10, 25)
    var customMinutesDraft by rememberSaveable { mutableStateOf(selectedMinutes.toString()) }
    var editingCustomMinutes by rememberSaveable { mutableStateOf(false) }
    val minutesFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val canChooseDuration = !viewModel.timerRunning && !viewModel.timerPaused

    LaunchedEffect(selectedMinutes, editingCustomMinutes, customTimerEditor) {
        if (!editingCustomMinutes) customMinutesDraft = selectedMinutes.toString()
        if (!customTimerEditor) editingCustomMinutes = false
    }
    LaunchedEffect(editingCustomMinutes) {
        if (editingCustomMinutes) minutesFocusRequester.requestFocus()
    }

    fun finishCustomMinutesEdit() {
        val typedMinutes = customMinutesDraft.toIntOrNull()?.takeIf { it in 1..180 }
        val minutes = typedMinutes ?: selectedMinutes
        viewModel.setTimerDurationSeconds(minutes.toLong() * 60L)
        customMinutesDraft = minutes.toString()
        editingCustomMinutes = false
        keyboardController?.hide()
        focusManager.clearFocus()
        onInteraction()
    }
    if (canChooseDuration) {
        if (customTimerEditor) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SmallRoundAction(
                    icon = "minus",
                    label = stringResource(R.string.clock_decrease_minutes),
                    enabled = selectedMinutes > 1,
                    onClick = {
                        viewModel.setTimerDurationSeconds((selectedMinutes.toLong() - 1L).coerceAtLeast(1L) * 60L)
                        onInteraction()
                    },
                )
                if (editingCustomMinutes) {
                    OutlinedTextField(
                        value = customMinutesDraft,
                        onValueChange = { input ->
                            val numericAndInRange = input.isEmpty() || (
                                input.length <= 3 && input.all { it.isDigit() } &&
                                    (input.toIntOrNull()?.let { it <= 180 } == true)
                                )
                            if (numericAndInRange) {
                                customMinutesDraft = input
                                val minutes = input.toIntOrNull()
                                if (minutes != null && minutes in 1..180) {
                                    viewModel.setTimerDurationSeconds(minutes.toLong() * 60L)
                                    onInteraction()
                                }
                            }
                        },
                        modifier = Modifier.width(88.dp).focusRequester(minutesFocusRequester),
                        shape = RoundedCornerShape(18.dp),
                        textStyle = TextStyle(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { finishCustomMinutesEdit() },
                        ),
                    )
                    Text(
                        text = stringResource(R.string.clock_unit_minutes_short),
                        modifier = Modifier.padding(start = 4.dp, end = 8.dp),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FocusHarborTheme.colors.primaryText,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.clock_custom_minutes, selectedMinutes),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                customMinutesDraft = selectedMinutes.toString()
                                editingCustomMinutes = true
                                onInteraction()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FocusHarborTheme.colors.primaryText,
                    )
                }
                SmallRoundAction(
                    icon = "plus",
                    label = stringResource(R.string.clock_increase_minutes),
                    enabled = selectedMinutes < 180,
                    onClick = {
                        viewModel.setTimerDurationSeconds((selectedMinutes.toLong() + 1L).coerceAtMost(180L) * 60L)
                        onInteraction()
                    },
                )
                Spacer(modifier = Modifier.width(10.dp))
                StylePill(
                    text = stringResource(R.string.clock_done),
                    selected = true,
                    onClick = {
                        if (editingCustomMinutes) finishCustomMinutesEdit()
                        onCustomTimerEditorChange(false)
                        onInteraction()
                    },
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                presets.forEach { minutes ->
                    StylePill(
                        text = stringResource(R.string.clock_minutes_short, minutes),
                        selected = selectedMinutes == minutes,
                        modifier = Modifier.padding(horizontal = 3.dp),
                        onClick = {
                            viewModel.setTimerDurationSeconds(minutes.toLong() * 60L)
                            onInteraction()
                        },
                    )
                }
                StylePill(
                    text = stringResource(R.string.clock_custom),
                    selected = selectedMinutes !in presets,
                    modifier = Modifier.padding(horizontal = 3.dp),
                    onClick = {
                        onCustomTimerEditorChange(true)
                        onInteraction()
                    },
                )
            }
        }
    }

    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActionControl(
            icon = "rotate-ccw",
            label = stringResource(R.string.clock_reset),
            enabled = viewModel.timerHasStarted || selectedMinutes != ClockViewModel.DEFAULT_TIMER_SECONDS.toInt() / 60,
            onClick = {
                viewModel.resetTimer()
                onInteraction()
            },
        )
        Spacer(modifier = Modifier.width(16.dp))
        ActionControl(
            icon = if (viewModel.timerRunning) "pause" else "play",
            label = when {
                viewModel.timerRunning -> stringResource(R.string.clock_pause)
                viewModel.timerPaused -> stringResource(R.string.clock_resume)
                else -> stringResource(R.string.clock_start)
            },
            primary = true,
            onClick = {
                viewModel.startOrResumeTimer()
                onInteraction()
            },
        )
        if (viewModel.timerNeedsCompletionAcknowledgement) {
            Spacer(modifier = Modifier.width(16.dp))
            ActionControl(
                icon = "check",
                label = stringResource(R.string.clock_dismiss),
                onClick = {
                    viewModel.dismissTimerCompletion()
                    onInteraction()
                },
            )
        }
    }
}

@Composable
private fun StopwatchControls(
    viewModel: ClockViewModel,
    onOpenLaps: () -> Unit,
    onInteraction: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActionControl(
            icon = "rotate-ccw",
            label = stringResource(R.string.clock_reset),
            enabled = viewModel.stopwatchHasStarted || viewModel.lapTotalsMillis.isNotEmpty(),
            onClick = {
                viewModel.resetStopwatch()
                onInteraction()
            },
        )
        Spacer(modifier = Modifier.width(12.dp))
        ActionControl(
            icon = "flag",
            label = stringResource(R.string.clock_lap),
            enabled = viewModel.stopwatchRunning,
            onClick = {
                viewModel.addStopwatchLap()
                onInteraction()
            },
        )
        Spacer(modifier = Modifier.width(12.dp))
        ActionControl(
            icon = if (viewModel.stopwatchRunning) "pause" else "play",
            label = if (viewModel.stopwatchRunning) {
                stringResource(R.string.clock_pause)
            } else if (viewModel.stopwatchHasStarted) {
                stringResource(R.string.clock_resume)
            } else {
                stringResource(R.string.clock_start)
            },
            primary = true,
            onClick = {
                viewModel.startOrResumeStopwatch()
                onInteraction()
            },
        )
    }
    if (viewModel.lapTotalsMillis.isNotEmpty()) {
        StylePill(
            text = stringResource(R.string.clock_laps_count, viewModel.lapTotalsMillis.size),
            selected = false,
            modifier = Modifier.padding(top = 10.dp),
            onClick = {
                onOpenLaps()
                onInteraction()
            },
        )
    }
}

@Composable
private fun ActionControl(
    icon: String,
    label: String,
    enabled: Boolean = true,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            modifier = Modifier
                .size(if (primary) 62.dp else 54.dp)
                .clip(shape)
                .clickable(enabled = enabled, onClick = onClick)
                .semantics { contentDescription = label },
            shape = shape,
            color = if (primary) colors.primaryForest else colors.surface,
            border = if (primary) null else BorderStroke(1.dp, colors.outline),
            shadowElevation = if (primary) 5.dp else 0.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                FocusHarborIcon(
                    key = icon,
                    contentDescription = null,
                    size = if (primary) 24.dp else 21.dp,
                    tint = when {
                        !enabled -> colors.disabled
                        primary -> if (colors.isDark) colors.primaryText else Color.White
                        else -> colors.primaryText
                    },
                )
            }
        }
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) colors.secondaryText else colors.disabled,
            maxLines = 1,
        )
    }
}

@Composable
private fun SmallRoundAction(
    icon: String,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label },
        shape = CircleShape,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline),
    ) {
        Box(contentAlignment = Alignment.Center) {
            FocusHarborIcon(
                key = icon,
                contentDescription = null,
                size = 16.dp,
                tint = if (enabled) colors.primaryText else colors.disabled,
            )
        }
    }
}

@Composable
private fun ClockTopControls(
    mode: String,
    onBack: () -> Unit,
    onSelectMode: (String) -> Unit,
    onRotate: () -> Unit,
    onSettings: () -> Unit,
    onInteraction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        TopIconButton(
            icon = FocusHarborIcons.X,
            label = stringResource(R.string.clock_exit),
            onClick = {
                onBack()
                onInteraction()
            },
        )
        ModeSwitcher(mode = mode, onSelectMode = onSelectMode)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            TopIconButton(
                icon = "refresh-cw",
                label = stringResource(R.string.clock_rotate),
                onClick = {
                    onRotate()
                    onInteraction()
                },
            )
            TopIconButton(
                icon = "settings",
                label = stringResource(R.string.clock_settings),
                onClick = {
                    onSettings()
                    onInteraction()
                },
            )
        }
    }
}

@Composable
private fun ModeSwitcher(mode: String, onSelectMode: (String) -> Unit) {
    val colors = FocusHarborTheme.colors
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = colors.glass,
        border = BorderStroke(1.dp, colors.glassBorder),
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                ClockViewModel.MODE_CLOCK to R.string.clock_mode_clock,
                ClockViewModel.MODE_TIMER to R.string.clock_mode_timer,
                ClockViewModel.MODE_STOPWATCH to R.string.clock_mode_stopwatch,
            ).forEach { (value, labelRes) ->
                val selected = mode == value
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) colors.primaryForest else Color.Transparent)
                        .clickable { onSelectMode(value) }
                        .padding(horizontal = 9.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(labelRes),
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) {
                            if (colors.isDark) colors.primaryText else Color.White
                        } else {
                            colors.secondaryText
                        },
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun TopIconButton(icon: String, label: String, onClick: () -> Unit) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        shape = CircleShape,
        color = colors.glass,
        border = BorderStroke(1.dp, colors.glassBorder),
    ) {
        Box(contentAlignment = Alignment.Center) {
            FocusHarborIcon(icon, contentDescription = null, size = 18.dp, tint = colors.primaryText)
        }
    }
}

@Composable
private fun ClockSettingsSheet(
    styles: ClockStyleState,
    onStyleSelected: (String, String) -> Unit,
    onDone: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = stringResource(R.string.clock_settings_title),
            style = FocusHarborTheme.typography.h2,
            color = colors.primaryText,
        )
        StyleSettingsRow(
            title = stringResource(R.string.clock_settings_clock_style),
            choices = styleChoices(ClockViewModel.MODE_CLOCK),
            selected = styles.clock,
            onSelect = { onStyleSelected(ClockViewModel.MODE_CLOCK, it) },
        )
        StyleSettingsRow(
            title = stringResource(R.string.clock_settings_timer_style),
            choices = styleChoices(ClockViewModel.MODE_TIMER),
            selected = styles.timer,
            onSelect = { onStyleSelected(ClockViewModel.MODE_TIMER, it) },
        )
        StyleSettingsRow(
            title = stringResource(R.string.clock_settings_stopwatch_style),
            choices = styleChoices(ClockViewModel.MODE_STOPWATCH),
            selected = styles.stopwatch,
            onSelect = { onStyleSelected(ClockViewModel.MODE_STOPWATCH, it) },
        )
        StylePill(
            text = stringResource(R.string.clock_done),
            selected = true,
            modifier = Modifier.fillMaxWidth(),
            onClick = onDone,
        )
    }
}

@Composable
private fun StyleSettingsRow(
    title: String,
    choices: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = FocusHarborTheme.colors.secondaryText,
        )
        // Every option is shown in a 3-column grid, so the last designs are never hidden off the end of a scroll row.
        choices.chunked(STYLE_GRID_COLUMNS).forEach { rowChoices ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                rowChoices.forEach { choice ->
                    StylePill(
                        text = stringResource(styleLabelResource(choice)),
                        selected = selected == choice,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelect(choice) },
                    )
                }
                repeat(STYLE_GRID_COLUMNS - rowChoices.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun StopwatchLapsSheet(lapTotalsMillis: List<Long>, onDone: () -> Unit) {
    val colors = FocusHarborTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 20.dp),
    ) {
        Text(
            text = stringResource(R.string.clock_laps),
            style = FocusHarborTheme.typography.h2,
            color = colors.primaryText,
        )
        if (lapTotalsMillis.isEmpty()) {
            Text(
                text = stringResource(R.string.clock_no_laps),
                modifier = Modifier.padding(vertical = 18.dp),
                fontSize = 14.sp,
                color = colors.secondaryText,
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 12.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                lapTotalsMillis.forEachIndexed { index, total ->
                    val previousTotal = lapTotalsMillis.getOrNull(index - 1) ?: 0L
                    val split = (total - previousTotal).coerceAtLeast(0L)
                    val newest = index == lapTotalsMillis.lastIndex
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (newest) colors.primarySage.copy(alpha = 0.19f) else colors.surfaceVariant,
                        border = BorderStroke(1.dp, if (newest) colors.primarySage else colors.outline),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.clock_lap_number, index + 1),
                                fontSize = 13.sp,
                                fontWeight = if (newest) FontWeight.Bold else FontWeight.Medium,
                                color = colors.primaryText,
                            )
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatStopwatch(split),
                                    fontSize = 14.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.primaryText,
                                )
                                Text(
                                    text = stringResource(R.string.clock_total_time, formatStopwatch(total)),
                                    fontSize = 10.sp,
                                    color = colors.secondaryText,
                                )
                            }
                        }
                    }
                }
            }
        }
        StylePill(
            text = stringResource(R.string.clock_done),
            selected = true,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            onClick = onDone,
        )
    }
}

@Composable
private fun StylePill(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) colors.primaryForest else colors.surface,
        border = if (selected) null else BorderStroke(1.dp, colors.outline),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = when {
                    selected && !colors.isDark -> Color.White
                    selected -> colors.primaryText
                    else -> colors.primaryText
                },
                maxLines = 2,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun parseClockStyles(json: String): ClockStyleState {
    val decoded = runCatching { PrototypeDefaults.json.decodeFromString<ClockStyleState>(json) }
        .getOrDefault(ClockStyleState())
    return ClockStyleState(
        clock = decoded.clock.takeIf { it in styleChoices(ClockViewModel.MODE_CLOCK) } ?: STYLE_DIGITAL,
        timer = decoded.timer.takeIf { it in styleChoices(ClockViewModel.MODE_TIMER) } ?: STYLE_RING,
        stopwatch = decoded.stopwatch.takeIf { it in styleChoices(ClockViewModel.MODE_STOPWATCH) } ?: STYLE_DIGITAL,
    )
}

private fun styleFor(styles: ClockStyleState, mode: String): String = when (mode) {
    ClockViewModel.MODE_CLOCK -> styles.clock
    ClockViewModel.MODE_TIMER -> styles.timer
    else -> styles.stopwatch
}

private fun styleChoices(mode: String): List<String> = when (mode) {
    ClockViewModel.MODE_TIMER -> listOf(STYLE_RING, STYLE_DIGITAL, STYLE_FLIP) + CLOCK_DESIGN_STYLES
    else -> listOf(STYLE_DIGITAL, STYLE_ANALOG, STYLE_FLIP) + CLOCK_DESIGN_STYLES
}

private fun styleLabelResource(style: String): Int = designLabelResource(style) ?: when (style) {
    STYLE_ANALOG -> R.string.clock_style_analog
    STYLE_FLIP -> R.string.clock_style_flip
    STYLE_RING -> R.string.clock_style_ring
    else -> R.string.clock_style_digital
}

private fun unitLabelResource(unit: String): Int = when (unit) {
    "h" -> R.string.clock_unit_hours_short
    "m" -> R.string.clock_unit_minutes_short
    else -> R.string.clock_unit_seconds_short
}

private fun formatTimer(milliseconds: Long): String {
    val seconds = ((milliseconds.coerceAtLeast(0L) + 999L) / 1_000L)
    val hours = seconds / 3_600L
    val minutes = (seconds / 60L) % 60L
    val remainder = seconds % 60L
    return if (hours > 0L) {
        "${hours}:${pad(minutes.toInt())}:${pad(remainder.toInt())}"
    } else {
        "${pad((seconds / 60L).toInt())}:${pad(remainder.toInt())}"
    }
}

private fun formatStopwatch(milliseconds: Long): String {
    val safe = milliseconds.coerceAtLeast(0L)
    val totalSeconds = safe / 1_000L
    val centiseconds = (safe % 1_000L) / 10L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds / 60L) % 60L
    val seconds = totalSeconds % 60L
    val time = if (hours > 0L) {
        "${hours}:${pad(minutes.toInt())}:${pad(seconds.toInt())}"
    } else {
        "${pad((totalSeconds / 60L).toInt())}:${pad(seconds.toInt())}"
    }
    return "$time.${pad(centiseconds.toInt())}"
}

private fun pad(value: Int): String = value.coerceAtLeast(0).toString().padStart(2, '0')

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
