package com.focusharbor.ui.focushub

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import com.focusharbor.platform.LockPhoneAllowList
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.Intent
import android.provider.ContactsContract
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.focusharbor.FocusHarborApplication
import com.focusharbor.service.media.WavePlaybackState
import com.focusharbor.ui.wave.WaveArtworks
import com.focusharbor.ui.wave.WaveCatalog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusharbor.R
import com.focusharbor.data.repository.FocusToolsPolicy
import com.focusharbor.data.repository.LockPhoneState
import com.focusharbor.platform.LaunchableAppInfo
import com.focusharbor.platform.InstalledAppsResolver
import com.focusharbor.platform.ProtectionEnvironmentStatus
import com.focusharbor.ui.components.AppIcon
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme
import com.focusharbor.ui.theme.NotoSansBengaliFontFamily
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

// Lock Phone setup and lock screens, styled after Lock-My-Phone-Fruit-Designs.html.
// Setup: mascot picker (10 bonsai), clock-box slider (15 min to 3 h, 5 min steps),
//        up to 3 apps, fixed always-open chips, and a hold-to-lock button.
// Lock:  mascot and timer stay centred. Controls hide after 3 s; a tap brings them back.
//        Leaving early needs a slide plus the PIN. The screen stays on.
// All text comes from string resources (values and values-bn).

private const val LOCK_MIN_MINUTES = 15
private const val LOCK_MAX_MINUTES = 180
private const val LOCK_STEP_MINUTES = 5
private const val HOLD_TO_LOCK_MILLIS = 1_200
private const val LOCK_CONTROLS_HIDE_MILLIS = 3_000L
private const val HINT_VISIBLE_MILLIS = 1_500L
private const val SLIDE_EXIT_THRESHOLD = 0.9f
// Opens-at and Wave tiles share this height, so they match.
private val LOCK_TILE_HEIGHT = 104.dp


@Composable
private fun lockDurationLabel(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0 -> stringResource(R.string.lock_ui_minutes, rest)
        rest == 0 -> stringResource(R.string.lock_ui_hours, hours)
        else -> stringResource(R.string.lock_ui_hours_minutes, hours, rest)
    }
}

@Composable
private fun lockMascotLabel(id: String): String = stringResource(
    when (id) {
        "maple" -> R.string.lock_ui_mascot_maple
        "cherry" -> R.string.lock_ui_mascot_cherry
        "juniper" -> R.string.lock_ui_mascot_juniper
        "leaning" -> R.string.lock_ui_mascot_leaning
        "ginkgo" -> R.string.lock_ui_mascot_ginkgo
        "rockgarden" -> R.string.lock_ui_mascot_rockgarden
        "grove" -> R.string.lock_ui_mascot_grove
        "slim" -> R.string.lock_ui_mascot_slim
        "snow" -> R.string.lock_ui_mascot_snow
        else -> R.string.lock_ui_mascot_pine
    },
)

private tailrec fun Context.findLockActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findLockActivity()
    else -> null
}

// Setup palette: follows the app theme colours (light or dark).
private data class SetupPalette(
    val Bg: Color,
    val Tile: Color,
    val Ink: Color,
    val Mute: Color,
    val Accent: Color,
    val OnAccent: Color,
    val Line: Color,
)

@Composable
private fun setupPalette(): SetupPalette {
    val colors = FocusHarborTheme.colors
    val onAccent = if (colors.primaryForest.luminance() > 0.5f) Color(0xFF1B2B21) else Color.White
    return SetupPalette(
        Bg = colors.background,
        Tile = colors.surfaceVariant,
        Ink = colors.primaryText,
        Mute = colors.secondaryText,
        Accent = colors.primaryForest,
        OnAccent = onAccent,
        Line = colors.outline,
    )
}

private val SlotColors = listOf(
    0xFF6E9A78L, 0xFFC2A35EL, 0xFF5B7FA0L, 0xFF6B6F80L,
    0xFFA0566BL, 0xFF8A6BA0L, 0xFF5E8E8AL, 0xFF4C7C5AL,
)

private fun setupText(sizeSp: Float, bold: Boolean = false, tabular: Boolean = false): TextStyle = TextStyle(
    fontFamily = NotoSansBengaliFontFamily,
    fontSize = sizeSp.sp,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    fontFeatureSettings = if (tabular) "tnum" else null,
)

private fun clockLabel(millis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    return String.format(Locale.ROOT, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
}

private fun hoursMinutesLabel(minutes: Int): String =
    String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60)

@Composable
fun LockPhoneRouteScreen(
    state: LockPhoneState,
    installedApps: List<LaunchableAppInfo>,
    protectionEnabled: Boolean,
    environment: ProtectionEnvironmentStatus,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onStart: (LockPhoneState) -> Unit,
    onRequestExit: () -> Unit,
    onOpenRunningSession: () -> Unit,
    onOpenQuickFix: () -> Unit,
    onSelectMascot: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = setupPalette()
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val maxApps = FocusToolsPolicy.MAX_LOCK_PHONE_APPS
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var minutes by remember { mutableIntStateOf(FocusToolsPolicy.DEFAULT_LOCK_PHONE_MINUTES) }
    var pickerOpen by remember { mutableStateOf(false) }
    var confirmOpen by remember { mutableStateOf(false) }
    val selected = remember(state.apps, state.on) {
        mutableStateListOf<String>().apply { addAll(state.apps.take(maxApps)) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val active = FocusToolsPolicy.isLockPhoneActive(state, now)
    val usableApps = installedApps.filter {
        it.packageName.isNotBlank() && it.packageName !in LockPhoneAllowList.GOOGLE_ALWAYS_OPEN_PACKAGES
    }
    val canStart = selected.isNotEmpty() && canEnforce(protectionEnabled, environment)
    val disabledHint = if (selected.isEmpty()) {
        stringResource(R.string.lock_ui_pick_first)
    } else {
        stringResource(R.string.lock_ui_protection_first)
    }
    val endClock = clockLabel(now + minutes * 60_000L)

    Box(modifier = modifier.fillMaxSize()) {
        ToolPage(
            title = stringResource(R.string.focus_hub_lockphone_title),
            subtitle = stringResource(R.string.focus_tools_lockphone_intro),
            contentPadding = contentPadding,
            onBack = onBack,
            modifier = Modifier.fillMaxSize(),
        ) {
            FocusToolProtectionNotice(
                protectionEnabled = protectionEnabled,
                environment = environment,
                onOpenQuickFix = onOpenQuickFix,
            )
            if (active) {
                FocusToolStatusCard(
                    icon = FocusHarborIcons.LOCK_MY_PHONE,
                    title = stringResource(R.string.focus_tools_lockphone_active),
                    body = stringResource(
                        R.string.focus_tools_lockphone_active_body,
                        countdownLabel((state.until ?: now) - now),
                        state.apps.size,
                    ),
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onOpenRunningSession,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("lockphone_open_session"),
                    shape = RoundedCornerShape(14.dp),
                ) { Text(stringResource(R.string.focus_tools_open_countdown), style = typography.btn) }
                OutlinedButton(
                    onClick = onRequestExit,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                ) { Text(stringResource(R.string.focus_tools_end_early), color = colors.secondaryText) }
            } else {
                // Big time tile (hours : minutes)
                LockSetupTile {
                    Text(
                        text = hoursMinutesLabel(minutes),
                        style = setupText(56f, bold = true, tabular = true),
                        color = palette.Ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("lockphone_duration_value"),
                    )
                    Text(
                        text = stringResource(R.string.lock_ui_time_unit),
                        style = setupText(11f),
                        color = palette.Mute,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(10.dp))
                LockTimeTrack(
                    minutes = minutes,
                    onMinutesChange = { minutes = it },
                )
                Spacer(Modifier.height(10.dp))
                // End time tile
                LockSetupTile {
                    Text(
                        text = stringResource(R.string.lock_ui_eta),
                        style = setupText(11f),
                        color = palette.Mute,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = endClock,
                        style = setupText(22f, bold = true, tabular = true),
                        color = palette.Ink,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(10.dp))
                // App slots (max 3). Tapping any slot opens the picker sheet.
                LockSetupTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.lock_ui_apps_header),
                            style = setupText(13f, bold = true),
                            color = palette.Ink,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.Accent)
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "${selected.size}/$maxApps",
                                style = setupText(11f),
                                color = palette.OnAccent,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(maxApps) { index ->
                            val pkg = selected.getOrNull(index)
                            if (pkg != null) {
                                val label = usableApps.firstOrNull { it.packageName == pkg }?.displayName ?: pkg
                                AppIcon(
                                    packageName = pkg,
                                    size = 56.dp,
                                    cornerRadius = 17.dp,
                                    fallbackAbbr = label.take(1).uppercase(Locale.ROOT),
                                    fallbackColorArgb = SlotColors[abs(pkg.hashCode()) % SlotColors.size],
                                    contentDescription = label,
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp)
                                        .testTag("lockphone_slot_$index")
                                        .clickable { pickerOpen = true },
                                )
                            } else if (index == selected.size) {
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp)
                                        .size(56.dp)
                                        .dashedRoundBorder(palette.Mute, 17.dp)
                                        .clickable { pickerOpen = true }
                                        .testTag("lockphone_slot_add"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(text = "+", style = setupText(22f), color = palette.Mute)
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp)
                                        .size(56.dp)
                                        .dashedRoundBorder(palette.Line, 17.dp),
                                ) {}
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.lock_ui_always_title),
                        style = setupText(11f),
                        color = palette.Mute,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                    ) {
                        val alwaysPackages = rememberAlwaysOpenPackages()
                        AlwaysOpenSlot.values().forEach { slot ->
                            val label = stringResource(slot.labelRes)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                AlwaysOpenIcon(slot = slot, packageName = alwaysPackages[slot])
                                Text(text = label, style = setupText(10.5f), color = palette.Mute)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                LockMascotPicker(
                    selectedId = state.mascot,
                    onSelect = onSelectMascot,
                )
                Spacer(Modifier.height(12.dp))
                HoldToLockButton(
                    enabled = canStart,
                    disabledHint = disabledHint,
                    onComplete = { confirmOpen = true },
                )
            }
        }

        LockSheetOverlay(visible = pickerOpen, centered = true, onDismiss = { pickerOpen = false }) {
            LockPickerSheet(
                installedApps = usableApps,
                selected = selected,
                maxApps = maxApps,
                onToggle = { packageName, wantChecked -> setPickedApp(selected, maxApps, packageName, wantChecked) },
                onDone = { pickerOpen = false },
            )
        }

        LockSheetOverlay(visible = confirmOpen, onDismiss = { confirmOpen = false }) {
            LockConfirmSheet(
                minutes = minutes,
                endClock = endClock,
                appCount = selected.size,
                onCancel = { confirmOpen = false },
                onStart = {
                    confirmOpen = false
                    val started = System.currentTimeMillis()
                    onStart(
                        LockPhoneState(
                            on = true,
                            until = started + minutes * 60_000L,
                            apps = selected.toList(),
                            startedAt = started,
                            mascot = state.mascot,
                        ),
                    )
                },
            )
        }
    }
}

// Adds or removes one picker choice, never going past the slot limit.
private fun setPickedApp(selected: MutableList<String>, maxApps: Int, packageName: String, wantChecked: Boolean) {
    if (wantChecked) {
        if (packageName !in selected && selected.size < maxApps) selected.add(packageName)
    } else {
        selected.remove(packageName)
    }
}

// Night palette: the dark locked view from Lock-My-Phone-Fruit-Designs.html (.phone.night).
private object NightPalette {
    val Bg = Color(0xFF1B2B21)
    val Tile = Color(0xFF304535)
    val Ink = Color(0xFFF1F0E6)
    val Mute = Color(0xFFB8C2B3)
    val Accent = Color(0xFFA6B99D)
    val OnAccent = Color(0xFF1B2B21)
    val Line = Color(0xFF526352)
}

@Composable
fun LockPhoneSessionScreen(
    state: LockPhoneState,
    installedApps: List<LaunchableAppInfo>,
    onBack: () -> Unit,
    onRequestExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var interactions by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val active = FocusToolsPolicy.isLockPhoneActive(state, now)

    // Controls hide 3 s after the last tap. The mascot and the countdown always stay.
    var controlsVisible by remember { mutableStateOf(true) }
    LaunchedEffect(interactions, active) {
        controlsVisible = true
        if (active) {
            delay(LOCK_CONTROLS_HIDE_MILLIS)
            controlsVisible = false
        }
    }
    val showControls = controlsVisible || !active

    // Keep the screen on while the lock screen is open.
    DisposableEffect(Unit) {
        val window = context.findLockActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    val breath by rememberInfiniteTransition(label = "lockBreath").animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(animation = tween(8_000), repeatMode = RepeatMode.Reverse),
        label = "lockBreathScale",
    )

    val startedAt = state.startedAt ?: now
    val until = state.until ?: now
    val total = (until - startedAt).coerceAtLeast(1L)
    val left = (until - now).coerceAtLeast(0L)
    val pct = if (active) (total - left).toFloat() / total.toFloat() * 100f else 100f
    val openAt = if (active) clockLabel(until) else "--:--"
    val countdown = if (active) countdownLabel(left) else stringResource(R.string.focus_tools_session_done)

    val tileBg by animateColorAsState(
        targetValue = if (showControls) NightPalette.Tile else Color.Transparent,
        label = "lockTileBg",
    )
    val tileBorder by animateColorAsState(
        targetValue = if (showControls) NightPalette.Line else Color.Transparent,
        label = "lockTileBorder",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(NightPalette.Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { interactions++ })
            },
    ) {
        val viewportHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .heightIn(min = viewportHeight - 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn(tween(400)) + expandVertically(tween(400)),
                exit = fadeOut(tween(400)) + shrinkVertically(tween(400)),
            ) {
                Row(
                    modifier = Modifier.padding(bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.lock_ui_locked_title),
                        style = setupText(14f, bold = true),
                        color = NightPalette.Ink,
                        textAlign = TextAlign.Center,
                    )
                    Image(
                        painter = painterResource(R.drawable.ic_lock_small),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        colorFilter = ColorFilter.tint(NightPalette.Ink),
                    )
                }
            }

            BonsaiMascot(
                id = state.mascot,
                sizeDp = 150.dp,
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = breath
                        scaleY = breath
                    }
                    .testTag("lockphone_mascot"),
            )
            Spacer(Modifier.height(12.dp))

            // Countdown tile. Once the controls hide, its box and label fade out too.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(tileBg)
                    .border(1.dp, tileBorder, RoundedCornerShape(18.dp))
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = countdown,
                    style = setupText(56f, bold = true, tabular = true),
                    color = NightPalette.Ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("lockphone_countdown"),
                )
                AnimatedVisibility(
                    visible = showControls && active,
                    enter = fadeIn(tween(400)) + expandVertically(tween(400)),
                    exit = fadeOut(tween(400)) + shrinkVertically(tween(400)),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.lock_ui_remaining),
                            style = setupText(11f),
                            color = NightPalette.Mute,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(9.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(NightPalette.Line),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                                    .background(NightPalette.Accent),
                            ) {}
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn(tween(400)) + expandVertically(tween(400)),
                exit = fadeOut(tween(400)) + shrinkVertically(tween(400)),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LockNightTile(
                            label = stringResource(R.string.lock_ui_open_at),
                            modifier = Modifier.weight(1f).height(LOCK_TILE_HEIGHT),
                        ) {
                            Text(
                                text = openAt,
                                style = setupText(22f, bold = true, tabular = true),
                                color = NightPalette.Ink,
                            )
                        }
                        LockWaveTile(modifier = Modifier.weight(1f).height(LOCK_TILE_HEIGHT))
                    }

                    // The "Open now" card is shown only during the countdown.
                    if (active) LockNightTile(
                        label = stringResource(R.string.lock_ui_now_open),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            repeat(3) { index ->
                                val pkg = state.apps.getOrNull(index)
                                if (pkg != null) {
                                    val label = installedApps.firstOrNull { it.packageName == pkg }?.displayName ?: pkg
                                    AppIcon(
                                        packageName = pkg,
                                        size = 56.dp,
                                        cornerRadius = 17.dp,
                                        fallbackAbbr = label.take(1).uppercase(Locale.ROOT),
                                        fallbackColorArgb = SlotColors[abs(pkg.hashCode()) % SlotColors.size],
                                        contentDescription = label,
                                        modifier = Modifier
                                            .padding(horizontal = 4.dp)
                                            .clickable { openLockApp(context, context.packageManager.getLaunchIntentForPackage(pkg)) }
                                            .testTag("lockphone_open_$index"),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 4.dp)
                                            .size(56.dp)
                                            .dashedRoundBorder(NightPalette.Line, 17.dp),
                                    ) {}
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround,
                        ) {
                            val alwaysPackages = rememberAlwaysOpenPackages()
                            AlwaysOpenSlot.values().forEach { slot ->
                                val label = stringResource(slot.labelRes)
                                Column(
                                    modifier = Modifier
                                        .clickable { openLockApp(context, alwaysOpenIntent(slot)) }
                                        .testTag("lockphone_always_${slot.key}"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    AlwaysOpenIcon(slot = slot, packageName = alwaysPackages[slot])
                                    Text(text = label, style = setupText(10.5f), color = NightPalette.Mute)
                                }
                            }
                        }
                    }

                    // After the countdown ends, this button replaces the "Open now" card.
                    if (!active) {
                        LockCloseButton(onClick = onBack)
                    }
                    if (active) {
                        LockSlideToExit(onSlideComplete = onRequestExit)
                    }
                }
            }
        }
    }
}

@Composable
private fun LockCloseButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(NightPalette.Accent)
            .clickable(onClick = onClick)
            .testTag("lockphone_close"),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.lock_ui_close),
            style = setupText(15f, bold = true),
            color = NightPalette.OnAccent,
        )
    }
}

@Composable
private fun LockNightTile(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(NightPalette.Tile)
            .border(1.dp, NightPalette.Line, RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically),
    ) {
        Text(text = label, style = setupText(11f), color = NightPalette.Mute, textAlign = TextAlign.Center)
        content()
    }
}

// Slide the knob to the end, then the PIN prompt opens. Releasing early snaps it back.
@Composable
private fun LockSlideToExit(onSlideComplete: () -> Unit) {
    val density = LocalDensity.current
    val knobSize = 46.dp
    val insetPx = with(density) { 5.dp.toPx() }
    val knobPx = with(density) { knobSize.toPx() }
    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    var dragPx by remember { mutableFloatStateOf(0f) }
    val animatedDrag by animateFloatAsState(targetValue = dragPx, label = "slideExitDrag")
    val maxPx = (trackWidthPx - knobPx - insetPx * 2f).coerceAtLeast(1f)
    val latestOnSlideComplete by rememberUpdatedState(onSlideComplete)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(NightPalette.Tile)
            .border(1.dp, NightPalette.Line, RoundedCornerShape(18.dp))
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .testTag("lockphone_slide_exit"),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = stringResource(R.string.lock_ui_slide_exit),
            style = setupText(12f),
            color = NightPalette.Mute,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Box(
            modifier = Modifier
                .offset { IntOffset((insetPx + animatedDrag).roundToInt(), 0) }
                .size(knobSize)
                .clip(RoundedCornerShape(14.dp))
                .background(NightPalette.Accent)
                .pointerInput(maxPx) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragPx >= maxPx * SLIDE_EXIT_THRESHOLD) {
                                dragPx = 0f
                                latestOnSlideComplete()
                            } else {
                                dragPx = 0f
                            }
                        },
                        onDragCancel = { dragPx = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dragPx = (dragPx + dragAmount).coerceIn(0f, maxPx)
                        },
                    )
                },
        ) {}
    }
}

@Composable
private fun LockSetupTile(content: @Composable ColumnScope.() -> Unit) {
    val palette = setupPalette()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.Tile)
            .border(1.dp, palette.Line, RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

// Slider track in the design: 60 dp tile, faint fill, centred hint, green clock knob (84 x 50).
// Tap or drag anywhere on the track to set the time, snapped to 5 minutes from 15 min to 3 h.
@Composable
private fun LockTimeTrack(minutes: Int, onMinutesChange: (Int) -> Unit) {
    val palette = setupPalette()
    val density = LocalDensity.current
    val knobWidth = 84.dp
    val knobHeight = 50.dp
    val knobPx = with(density) { knobWidth.toPx() }
    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    val fraction = (minutes - LOCK_MIN_MINUTES).toFloat() / (LOCK_MAX_MINUTES - LOCK_MIN_MINUTES).toFloat()

    fun valueAt(x: Float): Int {
        val usable = (trackWidthPx - knobPx).coerceAtLeast(1f)
        val f = ((x - knobPx / 2f) / usable).coerceIn(0f, 1f)
        val raw = LOCK_MIN_MINUTES + f * (LOCK_MAX_MINUTES - LOCK_MIN_MINUTES)
        val snapped = (raw / LOCK_STEP_MINUTES).roundToInt() * LOCK_STEP_MINUTES
        return snapped.coerceIn(LOCK_MIN_MINUTES, LOCK_MAX_MINUTES)
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(palette.Tile)
                .border(1.dp, palette.Line, RoundedCornerShape(18.dp))
                .onSizeChanged { trackWidthPx = it.width.toFloat() }
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { onMinutesChange(valueAt(it.x)) })
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { onMinutesChange(valueAt(it.x)) },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            onMinutesChange(valueAt(change.position.x))
                        },
                    )
                }
                .testTag("lockphone_duration_slider"),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .background(palette.Line.copy(alpha = 0.6f)),
            ) {}
            Text(
                text = stringResource(R.string.lock_ui_slider_hint),
                style = setupText(11.5f),
                color = palette.Mute,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 18.dp),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset(((trackWidthPx - knobPx) * fraction).roundToInt(), 0) }
                    .size(width = knobWidth, height = knobHeight)
                    .shadow(elevation = 2.dp, shape = RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.Accent),
                contentAlignment = Alignment.Center,
            ) {
                LockClockIcon(color = palette.Bg)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(lockDurationLabel(LOCK_MIN_MINUTES), style = setupText(10.5f), color = palette.Mute)
            Text(lockDurationLabel(minutes), style = setupText(10.5f), color = palette.Mute)
            Text(lockDurationLabel(LOCK_MAX_MINUTES), style = setupText(10.5f), color = palette.Mute)
        }
    }
}

@Composable
private fun LockClockIcon(color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val s = size.minDimension / 24f
        val strokeWidth = 2.4f * s
        drawCircle(
            color = color,
            radius = 8.5f * s,
            center = Offset(12f * s, 12f * s),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
        val hands = Path().apply {
            moveTo(12f * s, 7.5f * s)
            lineTo(12f * s, 12f * s)
            lineTo(15f * s, 14f * s)
        }
        drawPath(hands, color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
    }
}

private fun Modifier.dashedRoundBorder(color: Color, radius: Dp): Modifier = this.drawBehind {
    val strokePx = 2.dp.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(strokePx / 2f, strokePx / 2f),
        size = Size(size.width - strokePx, size.height - strokePx),
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(
            width = strokePx,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
        ),
    )
}

@Composable
private fun LockMascotPicker(selectedId: String, onSelect: (String) -> Unit) {
    val palette = setupPalette()
    var expanded by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.Tile)
            .border(1.dp, palette.Line, RoundedCornerShape(18.dp))
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .testTag("lockphone_mascot_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BonsaiMascot(id = selectedId, sizeDp = 36.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.lock_ui_mascot_title),
                    style = setupText(13f, bold = true),
                    color = palette.Ink,
                )
                Text(
                    text = lockMascotLabel(selectedId),
                    style = setupText(11f),
                    color = palette.Mute,
                )
            }
            Text(
                text = if (expanded) "▲" else "▼",
                style = setupText(11f),
                color = palette.Mute,
            )
        }
        AnimatedVisibility(visible = expanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BONSAI_MASCOTS.forEach { mascot ->
                    val isSelected = mascot.id == selectedId
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(84.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.Bg)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) palette.Accent else palette.Line,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable { onSelect(mascot.id) }
                            .padding(vertical = 6.dp)
                            .testTag("lockphone_mascot_${mascot.id}"),
                    ) {
                        BonsaiMascot(id = mascot.id, sizeDp = 56.dp)
                        Text(
                            text = lockMascotLabel(mascot.id),
                            style = setupText(10.5f),
                            color = palette.Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

// Bottom sheet: dims the page, slides up from the bottom, and slides down when closed.
// Popups are Dialogs, so they draw in their own window over the whole screen, including the bottom nav bar.
// The picker is centred. The confirm sheet sits at the bottom and clears the navigation bar.
@Composable
private fun LockSheetOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    centered: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!visible) return
    val palette = setupPalette()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x73000000))
                .clickable(onClick = onDismiss)
                .padding(if (centered) 16.dp else 0.dp),
            contentAlignment = if (centered) Alignment.Center else Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(if (centered) 0.94f else 1f)
                    .then(if (centered) Modifier.heightIn(max = 560.dp) else Modifier)
                    .clip(
                        if (centered) RoundedCornerShape(20.dp)
                        else RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    )
                    .background(palette.Bg)
                    .then(if (centered) Modifier else Modifier.navigationBarsPadding())
                    .pointerInput(Unit) { detectTapGestures(onTap = {}) }
                    .verticalScroll(rememberScrollState())
                    .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun ColumnScope.LockSheetGrab() {
    val palette = setupPalette()
    Box(
        modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .width(42.dp)
            .height(5.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(palette.Line),
    ) {}
}

@Composable
private fun ColumnScope.LockPickerSheet(
    installedApps: List<LaunchableAppInfo>,
    selected: List<String>,
    maxApps: Int,
    onToggle: (String, Boolean) -> Unit,
    onDone: () -> Unit,
) {
    val palette = setupPalette()
    val full = selected.size >= maxApps
    var query by rememberSaveable { mutableStateOf("") }
    // Search filters by name. Selected apps come first, in the order they were picked.
    val shown = installedApps
        .filter { it.displayName.contains(query.trim(), ignoreCase = true) }
        .sortedBy { app -> selected.indexOf(app.packageName).let { if (it >= 0) it else Int.MAX_VALUE } }
    LockSheetGrab()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.lock_ui_apps_title),
            style = setupText(17f, bold = true),
            color = palette.Accent,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(palette.Accent)
                .padding(horizontal = 9.dp, vertical = 3.dp),
        ) {
            Text(text = "${selected.size}/$maxApps", style = setupText(11f), color = palette.OnAccent)
        }
        Text(
            text = "✕",
            style = setupText(18f),
            color = palette.Ink,
            modifier = Modifier
                .clickable(onClick = onDone)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        textStyle = setupText(13.5f).copy(color = palette.Ink),
        placeholder = {
            Text(text = stringResource(R.string.lock_ui_search_hint), style = setupText(13f), color = palette.Mute)
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.Accent,
            unfocusedBorderColor = palette.Line,
            cursorColor = palette.Accent,
            focusedContainerColor = palette.Tile,
            unfocusedContainerColor = palette.Tile,
        ),
    )
    Text(
        text = stringResource(R.string.lock_ui_pick_note),
        style = setupText(12f),
        color = palette.Mute,
    )
    if (full) {
        Text(
            text = stringResource(R.string.lock_ui_pick_full),
            style = setupText(12f),
            color = palette.Accent,
        )
    }
    if (installedApps.isEmpty()) {
        Text(
            text = stringResource(R.string.focus_tools_no_apps_title),
            style = setupText(13f),
            color = palette.Ink,
        )
    }
    if (query.isNotBlank() && shown.isEmpty()) {
        Text(text = stringResource(R.string.lock_ui_search_empty), style = setupText(13f), color = palette.Mute)
    }
    shown.forEach { app ->
        val checked = app.packageName in selected
        val enabled = checked || !full
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else 0.4f)
                .clickable(enabled = enabled) { onToggle(app.packageName, !checked) }
                .padding(vertical = 8.dp, horizontal = 2.dp)
                .testTag("lock_app_${app.packageName.hashCode()}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppIcon(
                packageName = app.packageName,
                size = 28.dp,
                cornerRadius = 9.dp,
                fallbackAbbr = app.displayName.take(1).uppercase(Locale.ROOT),
                fallbackColorArgb = SlotColors[abs(app.packageName.hashCode()) % SlotColors.size],
                contentDescription = app.displayName,
            )
            Text(
                text = app.displayName,
                style = setupText(13.5f),
                color = palette.Ink,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (checked) palette.Accent else Color.Transparent)
                    .border(2.dp, if (checked) palette.Accent else palette.Mute, RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (checked) {
                    Text(text = "✓", style = setupText(13f, bold = true), color = palette.OnAccent)
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.Line),
        ) {}
    }
    LockSetupButton(text = stringResource(R.string.lock_ui_pick_done), onClick = onDone)
}

@Composable
private fun ColumnScope.LockConfirmSheet(
    minutes: Int,
    endClock: String,
    appCount: Int,
    onCancel: () -> Unit,
    onStart: () -> Unit,
) {
    val palette = setupPalette()
    LockSheetGrab()
    Text(
        text = stringResource(R.string.lock_ui_confirm_title),
        style = setupText(17f, bold = true),
        color = palette.Accent,
    )
    LockKeyValueRow(stringResource(R.string.lock_ui_confirm_time), lockDurationLabel(minutes))
    LockKeyValueRow(stringResource(R.string.lock_ui_eta), endClock)
    LockKeyValueRow(
        stringResource(R.string.lock_ui_confirm_apps),
        stringResource(R.string.lock_ui_confirm_apps_count, appCount),
    )
    LockSetupButton(text = stringResource(R.string.lock_ui_confirm_start), onClick = onStart)
    LockGhostButton(text = stringResource(R.string.lock_ui_cancel), onClick = onCancel)
}

@Composable
private fun LockKeyValueRow(label: String, value: String) {
    val palette = setupPalette()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = setupText(13f), color = palette.Ink)
        Text(text = value, style = setupText(13f, bold = true), color = palette.Accent)
    }
}

@Composable
private fun LockSetupButton(text: String, onClick: () -> Unit) {
    val palette = setupPalette()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(palette.Accent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = setupText(15f, bold = true), color = palette.OnAccent)
    }
}

@Composable
private fun LockGhostButton(text: String, onClick: () -> Unit) {
    val palette = setupPalette()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, palette.Line, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = setupText(15f), color = palette.Ink)
    }
}

// Press and hold for about 1.2 s. A completed hold opens the confirm sheet, not the lock itself.
// A short press shows a hint and does nothing.
@Composable
private fun HoldToLockButton(
    enabled: Boolean,
    disabledHint: String,
    onComplete: () -> Unit,
) {
    val palette = setupPalette()
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var hint by remember { mutableStateOf<String?>(null) }
    val keepHolding = stringResource(R.string.lock_ui_hold_keep)
    val startLabel = stringResource(R.string.lock_ui_hold_start)
    val latestOnComplete by rememberUpdatedState(onComplete)

    LaunchedEffect(hint) {
        if (hint != null) {
            delay(HINT_VISIBLE_MILLIS)
            hint = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (enabled) palette.Accent else palette.Line)
            .pointerInput(enabled, disabledHint, keepHolding) {
                awaitEachGesture {
                    awaitFirstDown()
                    if (!enabled) {
                        hint = disabledHint
                        return@awaitEachGesture
                    }
                    var completed = false
                    val job = scope.launch {
                        progress.animateTo(1f, animationSpec = tween(HOLD_TO_LOCK_MILLIS))
                        completed = true
                        latestOnComplete()
                        progress.snapTo(0f)
                    }
                    val up = waitForUpOrCancellation()
                    if (!completed) {
                        job.cancel()
                        if (up != null) hint = keepHolding
                        scope.launch { progress.animateTo(0f, animationSpec = tween(200)) }
                    }
                }
            }
            .testTag("lockphone_hold_button"),
        contentAlignment = Alignment.Center,
    ) {
        if (progress.value > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.value)
                    .background(Color.White.copy(alpha = 0.3f)),
            ) {}
        }
        Text(
            text = hint ?: if (enabled) startLabel else disabledHint,
            style = setupText(15f, bold = true),
            color = if (enabled) palette.OnAccent else palette.Mute,
        )
    }
}

// Wave preset tile. It shows the preset artwork. Full opacity means this preset is playing; reduced opacity means
// sound is off. Tap plays or pauses. Swipe left or right changes the preset, and the new preset plays if sound is on.
@Composable
private fun LockWaveTile(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember(context) { (context.applicationContext as? FocusHarborApplication)?.wavePlaybackController }
    val waveState = controller?.state?.collectAsStateWithLifecycle()?.value ?: WavePlaybackState()
    val presets = WaveCatalog.presets
    var presetIndex by rememberSaveable { mutableStateOf(0) }
    val preset = presets[presetIndex.mod(presets.size)]
    val presetPlaying = waveState.ambientIsPlaying && waveState.layers.isNotEmpty() && waveState.layers == preset.layers
    val tileAlpha by animateFloatAsState(
        targetValue = if (presetPlaying) 1f else 0.4f,
        label = "lockWaveAlpha",
    )
    val hint = stringResource(R.string.lock_ui_wave_hint)
    val latestWave by rememberUpdatedState(waveState)
    val latestIndex by rememberUpdatedState(presetIndex)

    fun togglePreset() {
        val wave = latestWave
        val current = presets[latestIndex.mod(presets.size)]
        val c = controller ?: return
        if (wave.layers.isNotEmpty() && wave.layers == current.layers) {
            c.toggleAmbientPlayback()
        } else {
            scope.launch { c.playAmbient(current.layers, current.name, wave.masterVolume) }
        }
    }

    fun stepPreset(delta: Int) {
        val next = (latestIndex + delta).mod(presets.size)
        presetIndex = next
        val wave = latestWave
        val c = controller ?: return
        if (wave.ambientIsPlaying) {
            val target = presets[next]
            scope.launch { c.playAmbient(target.layers, target.name, wave.masterVolume) }
        }
    }

    Box(
        modifier = modifier
            .graphicsLayer { alpha = tileAlpha }
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, NightPalette.Line, RoundedCornerShape(18.dp))
            .background(NightPalette.Tile)
            .semantics { contentDescription = hint }
            .pointerInput(Unit) { detectTapGestures(onTap = { togglePreset() }) }
            .pointerInput(Unit) {
                var totalDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
                    onDragEnd = {
                        if (abs(totalDrag) > 60f) stepPreset(if (totalDrag < 0f) 1 else -1)
                    },
                )
            }
            .testTag("lockphone_wave_tile"),
    ) {
        Image(
            painter = painterResource(WaveArtworks.forPreset(preset.name)),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
        )
        Text(
            text = stringResource(R.string.lock_ui_wave_label),
            style = setupText(11f, bold = true),
            color = Color.White,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
        )
        Text(
            text = preset.name,
            style = setupText(12.5f, bold = true),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Color(0x99000000))
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

// The four always-open apps. Each one opens its own app from the intent that the system resolves.
private enum class AlwaysOpenSlot(val key: String, val labelRes: Int) {
    PHONE("phone", R.string.lock_ui_always_calls),
    CONTACTS("contacts", R.string.lock_ui_always_contacts),
    MESSAGES("messages", R.string.lock_ui_always_messages),
    CAMERA("camera", R.string.lock_ui_always_camera),
}

// Package names of the device's own phone, messages, contacts and camera apps (for their icons).
@Composable
private fun rememberAlwaysOpenPackages(): Map<AlwaysOpenSlot, String?> {
    val context = LocalContext.current
    return remember(context) {
        val identities = InstalledAppsResolver.resolveSystemApps(context)
        val phonePackage = identities.firstOrNull { it.slot == AlwaysOpenSlot.PHONE.key }?.packageName
        AlwaysOpenSlot.values().associateWith { slot ->
            val pkg = identities.firstOrNull { it.slot == slot.key }?.packageName
            // Many phones show contacts inside the Phone app. Then there is no separate icon to use.
            if (slot == AlwaysOpenSlot.CONTACTS && pkg == phonePackage) null else pkg
        }
    }
}

// Real app icon. Falls back to the first letter only when the device exposes no icon for that app.
@Composable
private fun AlwaysOpenIcon(slot: AlwaysOpenSlot, packageName: String?) {
    val label = stringResource(slot.labelRes)
    if (packageName == null && slot == AlwaysOpenSlot.CONTACTS) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF5B7FA0)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_lock_contacts),
                contentDescription = label,
                modifier = Modifier.size(20.dp),
            )
        }
        return
    }
    AppIcon(
        packageName = packageName,
        size = 34.dp,
        cornerRadius = 12.dp,
        fallbackAbbr = label.take(1).uppercase(Locale.ROOT),
        fallbackColorArgb = SlotColors[slot.ordinal % SlotColors.size],
        contentDescription = label,
    )
}

private fun alwaysOpenIntent(slot: AlwaysOpenSlot): Intent = when (slot) {
    AlwaysOpenSlot.PHONE -> Intent(Intent.ACTION_DIAL)
    AlwaysOpenSlot.MESSAGES -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)
    AlwaysOpenSlot.CONTACTS -> Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI)
    AlwaysOpenSlot.CAMERA -> Intent(MediaStore.ACTION_IMAGE_CAPTURE)
}

// Starts an app from the lock screen. Selected apps and the always-open apps are the only ones allowed.
private fun openLockApp(context: Context, intent: Intent?) {
    val launch = intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val opened = launch != null && runCatching { context.startActivity(launch) }.isSuccess
    if (!opened) Toast.makeText(context, R.string.lock_ui_open_failed, Toast.LENGTH_SHORT).show()
}
