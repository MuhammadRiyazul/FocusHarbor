package com.focusharbor.ui.focushub

import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.focusharbor.R
import com.focusharbor.data.db.entity.AppPreferencesEntity
import com.focusharbor.data.db.entity.TrackedAppEntity
import com.focusharbor.data.repository.FocusToolsPolicy
import com.focusharbor.data.repository.HonestyReminderState
import com.focusharbor.data.repository.ReflectPauseMessage
import com.focusharbor.data.repository.ReflectPauseState
import com.focusharbor.data.repository.KeepMeOutEntry
import com.focusharbor.data.repository.PrototypeDefaults
import com.focusharbor.platform.AccessibilityBlockingGuard
import com.focusharbor.platform.AccessibilityGateState
import com.focusharbor.platform.LaunchableAppInfo
import com.focusharbor.platform.ProtectionEnvironmentStatus
import com.focusharbor.ui.components.AppIcon
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.delay

// Break lengths offered when an app is picked. Tapping one locks that app for the chosen time.
private val KEEP_ME_OUT_MINUTE_CHOICES = listOf(5, 10, 15, 20, 30, 45, 60, 90, 120, 180)

@Composable
fun KeepMeOutRouteScreen(
    entries: List<KeepMeOutEntry>,
    installedApps: List<LaunchableAppInfo>,
    protectionEnabled: Boolean,
    environment: ProtectionEnvironmentStatus,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onUpdateEntries: (List<KeepMeOutEntry>) -> Unit,
    onOpenQuickFix: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val activeEntries = remember(entries, now / 1_000L) { entries.filter { it.startedAt <= now && now < it.until } }
    val enforceable = canEnforce(protectionEnabled, environment)
    var query by rememberSaveable { mutableStateOf("") }
    var pickedApp by remember { mutableStateOf<LaunchableAppInfo?>(null) }

    // Locked apps come first, the one that ends soonest at the top. Other apps keep their alphabetical order.
    val shown = installedApps
        .filter { it.displayName.contains(query.trim(), ignoreCase = true) }
        .sortedWith(
            compareBy<LaunchableAppInfo> { app -> activeEntries.none { it.appPackage == app.packageName } }
                .thenBy { app ->
                    activeEntries.filter { it.appPackage == app.packageName }.minOfOrNull { it.until } ?: Long.MAX_VALUE
                },
        )

    ToolPage(
        title = stringResource(R.string.focus_hub_keepmeout_title),
        subtitle = stringResource(R.string.focus_tools_keepmeout_intro),
        contentPadding = contentPadding,
        onBack = onBack,
        modifier = modifier,
    ) {
        FocusToolProtectionNotice(protectionEnabled, environment, onOpenQuickFix)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().testTag("keepmeout_search"),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            placeholder = {
                Text(stringResource(R.string.focus_tools_keepmeout_search_hint), style = typography.xs, color = colors.secondaryText)
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.primarySage,
                unfocusedBorderColor = colors.outline,
                cursorColor = colors.primarySage,
            ),
        )
        Spacer(Modifier.height(6.dp))
        shown.forEach { app ->
            val entry = activeEntries.filter { it.appPackage == app.packageName }.maxByOrNull { it.until }
            KeepMeOutAppRow(
                app = app,
                detail = entry?.let { stringResource(R.string.focus_tools_keepmeout_active, countdownLabel(it.until - now)) },
                // Once a break has started it cannot be cancelled from here.
                enabled = entry == null && enforceable,
                onClick = { pickedApp = app },
                tag = "keepmeout_${app.packageName.hashCode()}",
            )
        }
        if (query.isNotBlank() && shown.isEmpty()) {
            Text(stringResource(R.string.focus_tools_keepmeout_search_empty), style = typography.xs, color = colors.secondaryText)
        }
        if (installedApps.isEmpty()) {
            FocusToolStatusCard(FocusHarborIcons.INFO, stringResource(R.string.focus_tools_no_apps_title), stringResource(R.string.focus_tools_no_apps_body))
        }
    }

    pickedApp?.let { app ->
        KeepMeOutDurationSheet(
            app = app,
            onPick = { minutes ->
                onUpdateEntries(FocusToolsPolicy.addKeepMeOutEntry(activeEntries, app.packageName, now, minutes))
                pickedApp = null
            },
            onDismiss = { pickedApp = null },
        )
    }
}

@Composable
private fun KeepMeOutAppRow(
    app: LaunchableAppInfo,
    detail: String?,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (detail != null) colors.surfaceVariant else colors.surface)
            .border(1.dp, colors.outline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .alpha(if (enabled || detail != null) 1f else 0.5f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(12.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppIcon(
            packageName = app.packageName,
            size = 36.dp,
            cornerRadius = 11.dp,
            fallbackAbbr = app.displayName.take(1).uppercase(Locale.ROOT),
            contentDescription = app.displayName,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.displayName,
                style = typography.sub,
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = detail ?: stringResource(R.string.focus_tools_keepmeout_row_hint),
                style = typography.xs,
                color = if (detail != null) colors.forestText else colors.secondaryText,
            )
        }
    }
}

// Bottom sheet: pick the break length. One tap locks the app for that many minutes in this session.
@Composable
private fun KeepMeOutDurationSheet(
    app: LaunchableAppInfo,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    // Tapping a time only selects it. The app locks when the confirm button is pressed.
    var selectedMinutes by remember { mutableStateOf<Int?>(null) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x73000000))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(colors.background)
                    .navigationBarsPadding()
                    .pointerInput(Unit) { detectTapGestures(onTap = {}) }
                    .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AppIcon(
                        packageName = app.packageName,
                        size = 40.dp,
                        cornerRadius = 12.dp,
                        fallbackAbbr = app.displayName.take(1).uppercase(Locale.ROOT),
                        contentDescription = app.displayName,
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.focus_tools_keepmeout_pick_title),
                            style = typography.h3,
                            color = colors.primaryText,
                        )
                        Text(
                            text = stringResource(R.string.focus_tools_keepmeout_pick_body, app.displayName),
                            style = typography.xs,
                            color = colors.secondaryText,
                        )
                    }
                }
                KEEP_ME_OUT_MINUTE_CHOICES.chunked(5).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { minutes ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selectedMinutes == minutes) colors.primaryForest else colors.surfaceVariant)
                                    .border(1.dp, colors.outline.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                                    .clickable { selectedMinutes = minutes }
                                    .testTag("keepmeout_minutes_$minutes"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.focus_tools_keepmeout_minutes_chip, minutes),
                                    style = typography.sub,
                                    color = if (selectedMinutes == minutes) colors.background else colors.primaryText,
                                )
                            }
                        }
                    }
                }
                KeepMeOutHoldButton(
                    enabled = selectedMinutes != null,
                    label = selectedMinutes?.let { stringResource(R.string.focus_tools_keepmeout_hold, it) }
                        ?: stringResource(R.string.focus_tools_keepmeout_pick_first),
                    onComplete = { selectedMinutes?.let(onPick) },
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.focus_tools_keepmeout_not_now),
                        style = typography.sub,
                        color = colors.secondaryText,
                    )
                }
            }
        }
    }
}

private data class HonestyAppItem(val id: String, val packageName: String?, val label: String)

// The six Honesty Reminder apps, in the approved order. Always shown, so a saved selection is never hidden.
private val HONESTY_FIXED_APPS = listOf(
    "facebook" to R.string.focus_tools_social_facebook,
    "instagram" to R.string.focus_tools_social_instagram,
    "tiktok" to R.string.focus_tools_social_tiktok,
    "x" to R.string.focus_tools_social_x,
    "youtube" to R.string.focus_tools_social_youtube,
    "reddit" to R.string.focus_tools_social_reddit,
)

@Composable
fun HonestyReminderRouteScreen(
    state: HonestyReminderState,
    installedApps: List<LaunchableAppInfo>,
    protectionEnabled: Boolean,
    environment: ProtectionEnvironmentStatus,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onSave: (HonestyReminderState) -> Unit,
    onOpenQuickFix: () -> Unit,
    usedMinutesFor: (String) -> Int = { 0 },
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    var enabled by remember(state.on) { mutableStateOf(state.on) }
    var frequency by remember(state.frequency) { mutableStateOf(state.frequency) }
    var seconds by remember(state.seconds) { mutableStateOf(state.seconds) }
    var after by remember(state.after) { mutableStateOf(state.after) }
    var prompt by remember(state.text) { mutableStateOf(state.text) }
    var overlayTheme by remember(state.overlayTheme) { mutableStateOf(state.overlayTheme) }
    val selected = remember(state.apps) { mutableStateListOf<String>().apply { addAll(state.apps) } }
    var showOffBreath by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }

    val installedById = remember(installedApps) {
        installedApps.distinctBy { honestyAppId(it) }.associateBy { honestyAppId(it) }
    }
    val fixedItems = HONESTY_FIXED_APPS.map { (id, labelRes) ->
        val installed = installedById[id]
        HonestyAppItem(
            id = id,
            packageName = installed?.packageName,
            label = installed?.displayName ?: stringResource(labelRes),
        )
    }
    // Apps picked from the full phone list that are not one of the six defaults.
    val extraItems = selected
        .filter { id -> HONESTY_FIXED_APPS.none { it.first == id } }
        .map { id ->
            val installed = installedById[id]
            HonestyAppItem(id = id, packageName = installed?.packageName, label = installed?.displayName ?: id)
        }
    val appItems = fixedItems + extraItems
    val activeIds = selected.toList().distinct().filter { it.isNotBlank() }
    val toggleApp: (String) -> Unit = { id -> if (id in selected) selected.remove(id) else selected.add(id) }
    val setMany: (List<String>, Boolean) -> Unit = { ids, on ->
        ids.forEach { id -> if (on) { if (id !in selected) selected.add(id) } else selected.remove(id) }
    }
    // Selected apps that are not installed still need a row, so they can be unselected.
    val placeholderApps = selected
        .filter { installedById[it] == null }
        .map { id -> LaunchableAppInfo(packageName = id, displayName = (fixedItems + extraItems).firstOrNull { it.id == id }?.label ?: id) }
    val pickerApps = installedApps + placeholderApps

    // Settings save automatically. Nothing is saved while the reminder is on with no app chosen,
    // or while enforcement is not available.
    val draft = FocusToolsPolicy.normaliseHonestyReminder(
        state.copy(
            on = enabled,
            frequency = frequency,
            apps = activeIds,
            seconds = seconds,
            after = after,
            text = prompt,
            overlayTheme = overlayTheme,
        ),
    )
    val canSave = !enabled || (activeIds.isNotEmpty() && canEnforce(protectionEnabled, environment))
    LaunchedEffect(draft, canSave, state) {
        if (!canSave) return@LaunchedEffect
        if (draft == FocusToolsPolicy.normaliseHonestyReminder(state)) return@LaunchedEffect
        delay(400)
        onSave(draft)
    }

    val today = remember { LocalDate.now(ZoneId.systemDefault()).toString() }
    val isToday = state.day == today
    val completedToday = if (isToday) state.dayCompleted else 0
    val shownToday = if (isToday) state.count else 0
    val opensToday = if (isToday) state.dayOpens.values.sum() else 0
    val pauseMinutes = if (isToday) (state.dayPausedMs / 60_000L).toInt() else 0

    ToolPage(
        title = stringResource(R.string.focus_hub_honesty_title),
        subtitle = stringResource(R.string.focus_tools_honesty_intro),
        contentPadding = contentPadding,
        onBack = onBack,
        modifier = modifier,
    ) {
        FocusToolProtectionNotice(protectionEnabled, environment, onOpenQuickFix)

        HonestySection(stringResource(R.string.focus_tools_honesty_enable)) {
            HonestySegmented(
                choices = listOf(true, false),
                selected = enabled,
                label = { on ->
                    if (on) stringResource(R.string.focus_tools_honesty_seg_on) else stringResource(R.string.focus_tools_honesty_seg_off)
                },
                tag = { on -> if (on) "honesty_switch_on" else "honesty_switch_off" },
                onSelect = { on -> if (on) enabled = true else if (enabled) showOffBreath = true },
            )
            Text(stringResource(R.string.focus_tools_honesty_off_hint), style = typography.xs, color = colors.secondaryText)
            if (enabled && activeIds.isEmpty()) {
                Text(stringResource(R.string.focus_tools_honesty_pick_app_hint), style = typography.xs, color = colors.secondaryText)
            }
        }

        HonestySection(stringResource(R.string.focus_tools_honesty_pause)) {
            HonestyPauseBars(selected = seconds, onSelect = { seconds = it })
        }

        HonestySection(stringResource(R.string.focus_tools_honesty_reminder_label)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.elevatedSurface),
            ) {
                Box(Modifier.width(3.dp).fillMaxHeight().background(colors.primarySage))
                Box(Modifier.weight(1f).padding(14.dp)) {
                    if (prompt.isBlank()) {
                        Text(
                            "\u201C${stringResource(R.string.focus_tools_honesty_headline)}\u201D",
                            style = typography.sub.copy(fontStyle = FontStyle.Italic),
                            color = colors.secondaryText,
                        )
                    }
                    BasicTextField(
                        value = prompt,
                        onValueChange = { prompt = it.take(240) },
                        textStyle = typography.sub.copy(color = colors.primaryText, fontStyle = FontStyle.Italic),
                        modifier = Modifier.fillMaxWidth().testTag("honesty_prompt_input"),
                    )
                }
            }
            Text(stringResource(R.string.focus_tools_honesty_reminder_hint), style = typography.xs, color = colors.secondaryText)
        }

        HonestySection(stringResource(R.string.focus_tools_honesty_after_label)) {
            ChoiceChips(
                choices = listOf(FocusToolsPolicy.HONESTY_AFTER_QUESTION, FocusToolsPolicy.HONESTY_AFTER_AUTO),
                selected = after,
                label = {
                    stringResource(
                        if (it == FocusToolsPolicy.HONESTY_AFTER_AUTO) R.string.focus_tools_honesty_after_auto else R.string.focus_tools_honesty_after_question,
                    )
                },
                onSelect = { after = it },
                tagPrefix = "honesty_after",
            )
            Text(stringResource(R.string.focus_tools_honesty_after_hint), style = typography.xs, color = colors.secondaryText)
        }

        HonestySection(stringResource(R.string.focus_tools_honesty_when_label)) {
            HonestySegmented(
                choices = listOf(
                    FocusToolsPolicy.HONESTY_FREQUENCY_ALWAYS,
                    FocusToolsPolicy.HONESTY_FREQUENCY_HOURLY,
                    FocusToolsPolicy.HONESTY_FREQUENCY_STUDY,
                ),
                selected = frequency,
                label = { choice ->
                    stringResource(
                        when (choice) {
                            FocusToolsPolicy.HONESTY_FREQUENCY_HOURLY -> R.string.focus_tools_honesty_when_hourly
                            FocusToolsPolicy.HONESTY_FREQUENCY_STUDY -> R.string.focus_tools_honesty_when_study
                            else -> R.string.focus_tools_honesty_when_always
                        },
                    )
                },
                tag = { choice -> "honesty_frequency_$choice" },
                onSelect = { frequency = it },
            )
        }

        HonestySection(stringResource(R.string.focus_tools_honesty_theme_label)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HonestyColorTile(
                    label = stringResource(R.string.focus_tools_honesty_theme_green),
                    color = Color(0xFF405D46),
                    selected = overlayTheme == "green",
                    tag = "honesty_overlay_theme_green",
                    modifier = Modifier.weight(1f),
                    onClick = { overlayTheme = "green" },
                )
                HonestyColorTile(
                    label = stringResource(R.string.focus_tools_honesty_theme_purple),
                    color = Color(0xFF3B2F5E),
                    selected = overlayTheme == "purple",
                    tag = "honesty_overlay_theme_purple",
                    modifier = Modifier.weight(1f),
                    onClick = { overlayTheme = "purple" },
                )
            }
        }

        HonestySection(stringResource(R.string.focus_tools_honesty_apps)) {
            HonestyAppsRow(
                items = appItems.filter { it.id in selected },
                count = activeIds.size,
                onOpen = { showAppPicker = true },
            )
            Text(stringResource(R.string.focus_tools_honesty_apps_hint), style = typography.xs, color = colors.secondaryText)
        }

        HonestySection(stringResource(R.string.focus_tools_honesty_stats_title)) {
            HonestyStatsStrip(
                cells = listOf(
                    completedToday.toString() to stringResource(R.string.focus_tools_honesty_stat_pauses),
                    shownToday.toString() to stringResource(R.string.focus_tools_honesty_stat_shown),
                    opensToday.toString() to stringResource(R.string.focus_tools_honesty_stat_opens),
                    stringResource(R.string.focus_tools_honesty_mins, pauseMinutes) to stringResource(R.string.focus_tools_honesty_stat_in_pauses),
                ),
            )
        }

        Spacer(Modifier.height(4.dp))
    }

    if (showOffBreath) {
        HonestyOffBreathDialog(
            onConfirm = {
                enabled = false
                showOffBreath = false
            },
            onDismiss = { showOffBreath = false },
        )
    }

    if (showAppPicker) {
        HonestyAppPickerDialog(
            apps = pickerApps,
            selectedIds = selected.toList(),
            onToggle = toggleApp,
            onSetMany = setMany,
            minutesFor = usedMinutesFor,
            onDismiss = { showAppPicker = false },
        )
    }
}

private fun honestyAppId(app: LaunchableAppInfo): String =
    FocusToolsPolicy.appIdForPackage(app.packageName, app.displayName) ?: app.packageName

/** Flat section: a bold title over its content, no card around it. */
@Composable
private fun HonestySection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = FocusHarborTheme.typography.h3, color = FocusHarborTheme.colors.primaryText)
        content()
    }
    Spacer(Modifier.height(22.dp))
}

/** Pause ladder drawn as bars that grow with the length. */
@Composable
private fun HonestyPauseBars(selected: Int, onSelect: (Int) -> Unit) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val heights = listOf(44.dp, 58.dp, 72.dp, 86.dp, 100.dp)
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FocusToolsPolicy.HONESTY_PAUSE_LADDER.forEachIndexed { index, seconds ->
            val isSelected = seconds == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(heights[index.coerceAtMost(heights.lastIndex)])
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) colors.primarySage else colors.elevatedSurface)
                    .clickable { onSelect(seconds) }
                    .testTag("honesty_seconds_$seconds"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.focus_tools_seconds, seconds),
                    style = typography.xs.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
                    color = if (isSelected) colors.forestText else colors.secondaryText,
                )
            }
        }
    }
}

@Composable
private fun HonestyColorTile(
    label: String,
    color: Color,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    Box(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(color)
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) colors.primarySage else colors.outline,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (selected) "\u2713  $label" else label,
            style = FocusHarborTheme.typography.sm.copy(fontWeight = FontWeight.Bold),
            color = Color(0xFFF1F0E6),
        )
    }
}

/** Segmented track: the selected segment is filled with the accent colour. */
@Composable
private fun <T> HonestySegmented(
    choices: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    tag: (T) -> String,
    onSelect: (T) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.elevatedSurface)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        choices.forEach { choice ->
            val isSelected = choice == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isSelected) colors.primarySage else Color.Transparent)
                    .clickable { onSelect(choice) }
                    .padding(vertical = 10.dp)
                    .testTag(tag(choice)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(choice),
                    style = typography.sm.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
                    color = if (isSelected) colors.background else colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Closed Apps row: overlapping icons of the selected apps, the count, and a "+" button. Tap to open the picker. */
@Composable
private fun HonestyAppsRow(
    items: List<HonestyAppItem>,
    count: Int,
    onOpen: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val shown = items.take(6)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.elevatedSurface)
            .border(1.dp, colors.outline.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("honesty_apps_row"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (shown.isNotEmpty()) {
            Box(Modifier.width((36 + 26 * (shown.size - 1)).dp).height(36.dp)) {
                shown.forEachIndexed { index, item ->
                    AppIcon(
                        packageName = item.packageName,
                        size = 36.dp,
                        cornerRadius = 18.dp,
                        fallbackAbbr = item.label.take(2).uppercase(Locale.ROOT),
                        contentDescription = item.label,
                        modifier = Modifier.offset(x = (26 * index).dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
        }
        Text(
            stringResource(R.string.focus_tools_honesty_selected, count),
            style = typography.sub.copy(fontWeight = FontWeight.Bold),
            color = colors.primaryText,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(colors.glass)
                .testTag("honesty_apps_more"),
            contentAlignment = Alignment.Center,
        ) {
            Text("+", style = typography.h3, color = colors.primarySage)
        }
    }
}

/** Full-screen picker of every launchable phone app: search, select all, and a checkbox per app. */
@Composable
private fun HonestyAppPickerDialog(
    apps: List<LaunchableAppInfo>,
    selectedIds: List<String>,
    onToggle: (String) -> Unit,
    onSetMany: (List<String>, Boolean) -> Unit,
    minutesFor: (String) -> Int,
    onDismiss: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    var query by remember { mutableStateOf("") }
    // Apps selected when the popup opens are listed first. Their order stays put while ticking.
    val openSelected = remember { selectedIds.toSet() }
    val rows = remember(apps) {
        apps
            .map { app -> app to honestyAppId(app) }
            .distinctBy { it.second }
            .sortedWith(
                compareBy<Pair<LaunchableAppInfo, String>>(
                    { it.second !in openSelected },
                    { it.first.displayName.lowercase(Locale.ROOT) },
                ),
            )
    }
    val shown = rows.filter { (app, _) ->
        query.isBlank() || app.displayName.contains(query.trim(), ignoreCase = true)
    }
    val shownIds = shown.map { it.second }
    val selectedCount = selectedIds.distinct().size
    val allShownSelected = shownIds.isNotEmpty() && shownIds.all { it in selectedIds }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f).fillMaxHeight(0.8f),
            shape = RoundedCornerShape(24.dp),
            color = colors.background,
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.focus_tools_honesty_sheet_title),
                        style = typography.h3,
                        color = colors.primaryText,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDismiss, modifier = Modifier.testTag("honesty_apps_done")) {
                        Text(
                            stringResource(R.string.focus_tools_honesty_done),
                            style = typography.sub.copy(fontWeight = FontWeight.Bold),
                            color = colors.primarySage,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.elevatedSurface)
                            .clickable(onClick = onDismiss)
                            .testTag("honesty_apps_close"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("\u2715", style = typography.sm, color = colors.primaryText)
                    }
                }
                Spacer(Modifier.height(12.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = typography.sub.copy(color = colors.primaryText),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.elevatedSurface)
                        .padding(12.dp)
                        .testTag("honesty_apps_search"),
                    decorationBox = { inner ->
                        Box {
                            if (query.isEmpty()) {
                                Text(
                                    stringResource(R.string.focus_tools_honesty_search),
                                    style = typography.sub,
                                    color = colors.secondaryText,
                                )
                            }
                            inner()
                        }
                    },
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, colors.outline.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.focus_tools_honesty_selected, selectedCount),
                        style = typography.sm.copy(fontWeight = FontWeight.Bold),
                        color = colors.forestText,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.primarySage.copy(alpha = 0.24f))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("honesty_apps_count"),
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = { onSetMany(shownIds, !allShownSelected) },
                        enabled = shownIds.isNotEmpty(),
                        modifier = Modifier.testTag("honesty_apps_select_all"),
                    ) {
                        Text(
                            stringResource(R.string.focus_tools_honesty_select_all),
                            style = typography.sm.copy(fontWeight = FontWeight.Bold),
                            color = colors.primarySage,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    items(shown, key = { it.second }) { (app, id) ->
                        val on = id in selectedIds
                        val minutes = remember(app.packageName) { minutesFor(app.packageName) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggle(id) }
                                .padding(vertical = 10.dp)
                                .testTag("honesty_app_row_$id"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(
                                packageName = app.packageName,
                                size = 40.dp,
                                cornerRadius = 10.dp,
                                fallbackAbbr = app.displayName.take(2).uppercase(Locale.ROOT),
                                contentDescription = app.displayName,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    app.displayName,
                                    style = typography.sub.copy(fontWeight = FontWeight.Medium),
                                    color = colors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    stringResource(R.string.focus_tools_honesty_mins, minutes),
                                    style = typography.xs,
                                    color = colors.secondaryText,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(if (on) colors.primarySage else Color.Transparent)
                                    .border(2.dp, if (on) colors.primarySage else colors.outline, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (on) {
                                    Text("\u2713", style = typography.xs.copy(fontWeight = FontWeight.Bold), color = colors.background)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Four today numbers on one track, separated by thin dividers. */
@Composable
private fun HonestyStatsStrip(cells: List<Pair<String, String>>) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.elevatedSurface)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        cells.forEachIndexed { index, (value, label) ->
            if (index > 0) Box(Modifier.width(1.dp).height(36.dp).background(colors.glassBorder))
            Column(
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(value, style = typography.h3, color = colors.primaryText, maxLines = 1)
                Text(label, style = typography.tinyLabel, color = colors.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HonestyOffBreathDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val typography = FocusHarborTheme.typography
    var remaining by remember { mutableIntStateOf(15) }
    LaunchedEffect(Unit) {
        while (remaining > 0) {
            delay(1_000L)
            remaining -= 1
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.focus_tools_honesty_breath_title), style = typography.h3) },
        text = { Text(stringResource(R.string.focus_tools_honesty_off_hint), style = typography.sub) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = remaining == 0,
                modifier = Modifier.testTag("honesty_turn_off_confirm"),
            ) {
                Text(
                    if (remaining > 0) {
                        stringResource(R.string.focus_tools_honesty_turn_off_wait, remaining)
                    } else {
                        stringResource(R.string.focus_tools_honesty_turn_off)
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.focus_tools_honesty_keep_active))
            }
        },
    )
}

@Composable
fun MindfulScrollRouteScreen(
    preferences: AppPreferencesEntity,
    installedApps: List<LaunchableAppInfo>,
    trackedApps: List<TrackedAppEntity>,
    protectionEnabled: Boolean,
    environment: ProtectionEnvironmentStatus,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onSaveSettings: (Boolean, Int, Int) -> Unit,
    onSetAppTarget: (String, String, Boolean) -> Unit,
    onOpenQuickFix: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    var enabled by remember(preferences.scrollDelayEnabled) { mutableStateOf(preferences.scrollDelayEnabled) }
    var threshold by remember(preferences.scrollDelayThreshold) { mutableStateOf(preferences.scrollDelayThreshold.coerceIn(1, 20)) }
    var duration by remember(preferences.scrollDelayMinDurationSeconds) { mutableStateOf(preferences.scrollDelayMinDurationSeconds.coerceIn(5, 180)) }
    val targetPackages = remember { mutableStateListOf<String>() }
    LaunchedEffect(trackedApps) {
        targetPackages.clear()
        targetPackages.addAll(trackedApps.filter { it.isScrollDelayTarget }.map { it.packageName })
    }

    ToolPage(
        title = stringResource(R.string.focus_hub_mindful_title),
        subtitle = stringResource(R.string.focus_tools_mindful_intro),
        contentPadding = contentPadding,
        onBack = onBack,
        modifier = modifier,
    ) {
        FocusToolProtectionNotice(protectionEnabled, environment, onOpenQuickFix)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.focus_tools_mindful_enable), style = typography.h3, color = colors.primaryText)
                Text(stringResource(R.string.focus_tools_mindful_enable_sub), style = typography.xs, color = colors.secondaryText)
            }
            Switch(checked = enabled, onCheckedChange = { enabled = it }, modifier = Modifier.testTag("mindful_scroll_switch"))
        }
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.focus_tools_mindful_threshold), style = typography.h3, color = colors.primaryText)
        Spacer(Modifier.height(6.dp))
        ChoiceChips(
            choices = listOf(3, 5, 8),
            selected = threshold,
            label = { stringResource(R.string.focus_tools_swipes, it) },
            onSelect = { threshold = it },
            tagPrefix = "mindful_threshold",
        )
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.focus_tools_mindful_duration), style = typography.h3, color = colors.primaryText)
        Spacer(Modifier.height(6.dp))
        ChoiceChips(
            choices = listOf(15, 30, 60),
            selected = duration,
            label = { stringResource(R.string.focus_tools_seconds, it) },
            onSelect = { duration = it },
            tagPrefix = "mindful_duration",
        )
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.focus_tools_mindful_apps), style = typography.h3, color = colors.primaryText)
        Spacer(Modifier.height(6.dp))
        installedApps.forEach { app ->
            AppSelectionRow(
                app = app,
                checked = app.packageName in targetPackages,
                onCheckedChange = { checked ->
                    if (checked && app.packageName !in targetPackages) targetPackages.add(app.packageName)
                    else if (!checked) targetPackages.remove(app.packageName)
                    onSetAppTarget(app.packageName, app.displayName, checked)
                },
            )
        }
        if (installedApps.isEmpty()) {
            Text(stringResource(R.string.focus_tools_no_apps_body), style = typography.xs, color = colors.secondaryText)
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { onSaveSettings(enabled, threshold, duration) },
            enabled = !enabled || (targetPackages.isNotEmpty() && canEnforce(protectionEnabled, environment)),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("mindful_scroll_save"),
            shape = RoundedCornerShape(14.dp),
        ) { Text(stringResource(R.string.focus_tools_save), style = typography.btn) }
    }
}

@Composable
internal fun ToolPage(
    title: String,
    subtitle: String,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** Optional action pinned under the scrolling content, above the bottom navigation. */
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(contentPadding)
            .padding(top = 8.dp),
    ) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Surface(
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onBack),
                shape = RoundedCornerShape(12.dp),
                color = colors.glass,
                border = BorderStroke(1.dp, colors.glassBorder),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    FocusHarborIcon(FocusHarborIcons.ACTION_BACK, stringResource(R.string.setup_back), size = 18.dp, tint = colors.primaryText)
                }
            }
            Text(title, style = typography.h2, color = colors.primaryText, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(4.dp))
        Text(subtitle, style = typography.sub, color = colors.secondaryText)
        Spacer(Modifier.height(12.dp))
        content()
        Spacer(Modifier.height(12.dp))
    }
        bottomBar?.invoke()
    }
}

@Composable
internal fun FocusToolProtectionNotice(
    protectionEnabled: Boolean,
    environment: ProtectionEnvironmentStatus,
    onOpenQuickFix: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val operational = AccessibilityBlockingGuard.classifyAccessibilityState(environment) == AccessibilityGateState.OPERATIONAL
    if (!protectionEnabled || !operational) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = colors.warning.copy(alpha = 0.1f),
            border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.35f)),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(stringResource(R.string.focus_tools_protection_needed_title), style = typography.sm.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                Text(stringResource(R.string.focus_tools_protection_needed_body), style = typography.xs, color = colors.secondaryText)
                Text(
                    text = stringResource(R.string.focus_tools_open_quickfix),
                    style = typography.xs.copy(fontWeight = FontWeight.Bold),
                    color = colors.forestText,
                    modifier = Modifier.clickable(onClick = onOpenQuickFix).padding(vertical = 3.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
internal fun FocusToolStatusCard(icon: String, title: String, body: String) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        color = colors.glass,
        border = BorderStroke(1.dp, colors.glassBorder),
    ) {
        Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FocusHarborIcon(icon, null, size = 24.dp, tint = colors.forestText)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = typography.sm.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                Text(body, style = typography.xs, color = colors.secondaryText)
            }
        }
    }
}

@Composable
private fun AppSelectionRow(
    app: LaunchableAppInfo,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        AppIcon(
            packageName = app.packageName,
            size = 34.dp,
            cornerRadius = 10.dp,
            fallbackAbbr = app.displayName.take(2).uppercase(Locale.ROOT),
            contentDescription = app.displayName,
        )
        Text(app.displayName, color = colors.primaryText, style = FocusHarborTheme.typography.sm, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Checkbox(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.testTag("app_choice_${app.packageName.hashCode()}"))
    }
}

@Composable
private fun AppActionRow(
    app: LaunchableAppInfo,
    detail: String?,
    actionLabel: String,
    actionEnabled: Boolean,
    onAction: () -> Unit,
    actionTag: String,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        shape = RoundedCornerShape(14.dp),
        color = colors.glass,
        border = BorderStroke(1.dp, colors.glassBorder),
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            AppIcon(
                packageName = app.packageName,
                size = 34.dp,
                cornerRadius = 10.dp,
                fallbackAbbr = app.displayName.take(2).uppercase(Locale.ROOT),
                contentDescription = app.displayName,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(app.displayName, style = typography.sm, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!detail.isNullOrBlank()) Text(detail, style = typography.tinyLabel, color = colors.forestText)
            }
            Text(
                text = actionLabel,
                style = typography.tinyLabel.copy(fontWeight = FontWeight.Bold),
                color = if (actionEnabled) colors.forestText else colors.disabled,
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .clickable(enabled = actionEnabled, onClick = onAction)
                    .padding(horizontal = 7.dp, vertical = 8.dp)
                    .testTag(actionTag),
            )
        }
    }
}

@Composable
private fun SelectableNamedRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    val colors = FocusHarborTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = FocusHarborTheme.typography.sm, color = colors.primaryText, modifier = Modifier.weight(1f))
        Checkbox(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.testTag(tag))
    }
}

@Composable
private fun <T> ChoiceChips(
    choices: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
    tag: ((T) -> String)? = null,
) {
    val colors = FocusHarborTheme.colors
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        choices.forEach { choice ->
            val checked = choice == selected
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onSelect(choice) }
                    .testTag(tag?.invoke(choice) ?: "${tagPrefix}_${choice.toString().lowercase()}"),
                shape = RoundedCornerShape(999.dp),
                color = if (checked) colors.primarySage.copy(alpha = 0.24f) else colors.glass,
                border = BorderStroke(1.dp, if (checked) colors.primarySage else colors.glassBorder),
            ) {
                Text(
                    text = label(choice),
                    style = FocusHarborTheme.typography.xs.copy(fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium),
                    color = if (checked) colors.forestText else colors.secondaryText,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}

internal fun canEnforce(protectionEnabled: Boolean, environment: ProtectionEnvironmentStatus): Boolean =
    protectionEnabled && AccessibilityBlockingGuard.classifyAccessibilityState(environment) == AccessibilityGateState.OPERATIONAL

internal fun countdownLabel(milliseconds: Long): String {
    val totalSeconds = (milliseconds.coerceAtLeast(0L) + 999L) / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = totalSeconds % 3_600L / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}

private const val KEEP_ME_OUT_HOLD_MILLIS = 1_200

// Press and hold for about 1.2 s to lock. Lifting the finger early locks nothing and shows a hint.
@Composable
private fun KeepMeOutHoldButton(
    enabled: Boolean,
    label: String,
    onComplete: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var hint by remember { mutableStateOf<String?>(null) }
    val keepHolding = stringResource(R.string.lock_ui_hold_keep)
    val latestOnComplete by rememberUpdatedState(onComplete)

    LaunchedEffect(hint) {
        if (hint != null) {
            delay(1_500L)
            hint = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) colors.primaryForest else colors.outline)
            .pointerInput(enabled) {
                awaitEachGesture {
                    awaitFirstDown()
                    if (!enabled) return@awaitEachGesture
                    var completed = false
                    val job = scope.launch {
                        progress.animateTo(1f, animationSpec = tween(KEEP_ME_OUT_HOLD_MILLIS))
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
            .testTag("keepmeout_confirm"),
        contentAlignment = Alignment.Center,
    ) {
        if (progress.value > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.value)
                    .background(colors.background.copy(alpha = 0.25f)),
            ) {}
        }
        Text(
            text = hint ?: label,
            style = typography.btn,
            color = colors.background,
        )
    }
}

@Composable
fun ReflectPauseRouteScreen(
    state: ReflectPauseState,
    installedApps: List<LaunchableAppInfo>,
    protectionEnabled: Boolean,
    environment: ProtectionEnvironmentStatus,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onSave: (ReflectPauseState) -> Unit,
    onOpenQuickFix: () -> Unit,
    usedMinutesFor: (String) -> Int = { 0 },
    modifier: Modifier = Modifier,
) {
    var on by remember(state.on) { mutableStateOf(state.on) }
    var style by remember(state.style) { mutableStateOf(state.style) }
    var minutes by remember(state.minutes) { mutableStateOf(state.minutes) }
    var messages by remember(state.messages) { mutableStateOf(state.messages) }
    val selected = remember(state.apps) { mutableStateListOf<String>().apply { addAll(state.apps) } }
    var showAppPicker by remember { mutableStateOf(false) }
    var showMessages by remember { mutableStateOf(false) }
    var customMode by remember(state.minutes) {
        mutableStateOf(state.minutes !in FocusToolsPolicy.REFLECT_PAUSE_MINUTE_CHOICES)
    }

    val installedById = remember(installedApps) {
        installedApps.distinctBy { honestyAppId(it) }.associateBy { honestyAppId(it) }
    }
    val fixedItems = HONESTY_FIXED_APPS.map { (id, labelRes) ->
        val installed = installedById[id]
        HonestyAppItem(
            id = id,
            packageName = installed?.packageName,
            label = installed?.displayName ?: stringResource(labelRes),
        )
    }
    val extraItems = selected
        .filter { id -> HONESTY_FIXED_APPS.none { it.first == id } }
        .map { id ->
            val installed = installedById[id]
            HonestyAppItem(id = id, packageName = installed?.packageName, label = installed?.displayName ?: id)
        }
    val appItems = fixedItems + extraItems
    val activeIds = selected.toList().distinct().filter { it.isNotBlank() }
    val isOn = on && activeIds.isNotEmpty()
    val toggleApp: (String) -> Unit = { id -> if (id in selected) selected.remove(id) else selected.add(id) }
    val setMany: (List<String>, Boolean) -> Unit = { ids, add ->
        ids.forEach { id ->
            if (add) {
                if (id !in selected) selected.add(id)
            } else {
                selected.remove(id)
            }
        }
    }
    val placeholderApps = selected
        .filter { installedById[it] == null }
        .map { id -> LaunchableAppInfo(packageName = id, displayName = appItems.firstOrNull { it.id == id }?.label ?: id) }
    val pickerApps = installedApps + placeholderApps

    // Saves automatically, like the other focus tools. Nothing here blocks an app.
    val draft = FocusToolsPolicy.normaliseReflectPause(
        ReflectPauseState(on = isOn, apps = activeIds, style = style, minutes = minutes, messages = messages),
    )
    LaunchedEffect(draft, state) {
        if (draft == FocusToolsPolicy.normaliseReflectPause(state)) return@LaunchedEffect
        delay(400)
        onSave(draft)
    }

    val styleLabel = stringResource(
        if (style == FocusToolsPolicy.REFLECT_PAUSE_STYLE_CARD) R.string.focus_tools_reflect_style_card
        else R.string.focus_tools_reflect_style_banner,
    )
    ToolPage(
        title = stringResource(R.string.focus_hub_reflectpause_title),
        subtitle = stringResource(R.string.focus_tools_reflect_intro),
        contentPadding = contentPadding,
        onBack = onBack,
        modifier = modifier,
    ) {
        FocusToolProtectionNotice(protectionEnabled, environment, onOpenQuickFix)

        ReflectPauseStatusCard(
            isOn = isOn,
            enabled = activeIds.isNotEmpty(),
            summary = stringResource(R.string.focus_tools_reflect_summary, minutes, activeIds.size, styleLabel),
            offLine = stringResource(R.string.focus_tools_reflect_off_line),
            onCheckedChange = { on = it },
        )
        Spacer(Modifier.height(22.dp))

        HonestySection(stringResource(R.string.focus_tools_reflect_apps)) {
            HonestyAppsRow(
                items = appItems.filter { it.id in selected },
                count = activeIds.size,
                onOpen = { showAppPicker = true },
            )
        }

        HonestySection(stringResource(R.string.focus_tools_reflect_minutes_label)) {
            Text(
                stringResource(R.string.focus_tools_reflect_minutes_hint),
                style = FocusHarborTheme.typography.xs,
                color = FocusHarborTheme.colors.secondaryText,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FocusToolsPolicy.REFLECT_PAUSE_MINUTE_CHOICES.forEach { choice ->
                    ReflectPauseMinuteTile(
                        text = stringResource(R.string.focus_tools_duration_minutes, choice),
                        selected = !customMode && minutes == choice,
                        tag = "reflect_minutes_$choice",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            customMode = false
                            minutes = choice
                        },
                    )
                }
                ReflectPauseMinuteTile(
                    text = stringResource(R.string.focus_tools_reflect_custom_short),
                    selected = customMode,
                    tag = "reflect_minutes_custom",
                    modifier = Modifier.weight(1f),
                    onClick = { customMode = true },
                )
            }
            if (customMode) {
                ReflectPauseCustomStepper(
                    minutes = minutes,
                    onChange = { minutes = it },
                )
            }
        }

        HonestySection(stringResource(R.string.focus_tools_reflect_messages_label)) {
            ReflectPauseMessagesRow(messages = messages, onOpen = { showMessages = true })
            Text(
                stringResource(R.string.focus_tools_reflect_messages_intro),
                style = FocusHarborTheme.typography.xs,
                color = FocusHarborTheme.colors.secondaryText,
            )
        }

        HonestySection(stringResource(R.string.focus_tools_reflect_style_label)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ReflectPauseStyleCard(
                    title = stringResource(R.string.focus_tools_reflect_style_card),
                    description = stringResource(R.string.focus_tools_reflect_style_card_desc),
                    selected = style == FocusToolsPolicy.REFLECT_PAUSE_STYLE_CARD,
                    bannerOnTop = false,
                    tag = "reflect_style_card",
                    modifier = Modifier.weight(1f),
                    onClick = { style = FocusToolsPolicy.REFLECT_PAUSE_STYLE_CARD },
                )
                ReflectPauseStyleCard(
                    title = stringResource(R.string.focus_tools_reflect_style_banner),
                    description = stringResource(R.string.focus_tools_reflect_style_banner_desc),
                    selected = style == FocusToolsPolicy.REFLECT_PAUSE_STYLE_BANNER,
                    bannerOnTop = true,
                    tag = "reflect_style_banner",
                    modifier = Modifier.weight(1f),
                    onClick = { style = FocusToolsPolicy.REFLECT_PAUSE_STYLE_BANNER },
                )
            }
        }
    }

    if (showAppPicker) {
        HonestyAppPickerDialog(
            apps = pickerApps,
            selectedIds = selected.toList(),
            onToggle = toggleApp,
            onSetMany = setMany,
            minutesFor = usedMinutesFor,
            onDismiss = { showAppPicker = false },
        )
    }
    if (showMessages) {
        ReflectPauseMessagesDialog(
            messages = messages,
            onChange = { messages = it },
            onDismiss = { showMessages = false },
        )
    }
}

@Composable
private fun ReflectPauseStatusCard(
    isOn: Boolean,
    enabled: Boolean,
    summary: String,
    offLine: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.elevatedSurface)
            .border(1.dp, colors.outline.copy(alpha = 0.7f), shape)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("reflect_status_card"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(if (isOn) R.string.focus_tools_reflect_on else R.string.focus_tools_reflect_off),
                style = typography.h3,
                color = colors.primaryText,
            )
            Text(
                if (isOn) summary else offLine,
                style = typography.xs.copy(fontWeight = if (isOn) FontWeight.SemiBold else FontWeight.Normal),
                color = if (isOn) colors.primarySage else colors.secondaryText,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Switch(
            checked = isOn,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.background,
                checkedTrackColor = colors.primarySage,
            ),
            modifier = Modifier.testTag("reflect_toggle"),
        )
    }
}

@Composable
private fun ReflectPauseMinuteTile(
    text: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colors.primarySage.copy(alpha = 0.24f) else colors.glass)
            .border(1.dp, if (selected) colors.primarySage else colors.glassBorder, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 2.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = FocusHarborTheme.typography.xs.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) colors.forestText else colors.secondaryText,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

@Composable
private fun ReflectPauseCustomStepper(minutes: Int, onChange: (Int) -> Unit) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val shape = RoundedCornerShape(14.dp)
    val min = FocusToolsPolicy.REFLECT_PAUSE_MINUTE_MIN
    val max = FocusToolsPolicy.REFLECT_PAUSE_MINUTE_MAX
    var text by remember(minutes) { mutableStateOf(minutes.toString()) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.elevatedSurface)
            .border(1.dp, colors.outline.copy(alpha = 0.7f), shape)
            .padding(14.dp)
            .testTag("reflect_custom_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.focus_tools_reflect_custom_card),
            style = typography.xs,
            color = colors.secondaryText,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ReflectPauseStepButton(label = "−", enabled = minutes > min, tag = "reflect_custom_minus") {
                onChange(minutes - 1)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = text,
                    onValueChange = { raw ->
                        val digits = raw.filter(Char::isDigit).take(3)
                        text = digits
                        digits.toIntOrNull()?.let { if (it in min..max) onChange(it) }
                    },
                    singleLine = true,
                    textStyle = typography.h2.copy(color = colors.primaryText, textAlign = TextAlign.Center),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .width(96.dp)
                        .testTag("reflect_custom_input"),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.focus_tools_reflect_custom_unit),
                    style = typography.sub,
                    color = colors.secondaryText,
                )
            }
            ReflectPauseStepButton(label = "+", enabled = minutes < max, tag = "reflect_custom_plus") {
                onChange(minutes + 1)
            }
        }
    }
}

@Composable
private fun ReflectPauseStepButton(label: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    val colors = FocusHarborTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .size(52.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .background(colors.glass)
            .border(1.dp, colors.glassBorder, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = FocusHarborTheme.typography.h2, color = colors.primaryText)
    }
}

@Composable
private fun ReflectPauseStyleCard(
    title: String,
    description: String,
    selected: Boolean,
    bannerOnTop: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colors.primarySage.copy(alpha = 0.18f) else colors.glass)
            .border(1.dp, if (selected) colors.primarySage else colors.glassBorder, shape)
            .clickable(onClick = onClick)
            .padding(10.dp)
            .testTag(tag),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(70.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.background.copy(alpha = 0.6f)),
        ) {
            if (bannerOnTop) {
                Spacer(
                    Modifier
                        .padding(6.dp)
                        .fillMaxWidth()
                        .height(18.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.primarySage),
                )
                Spacer(
                    Modifier
                        .padding(start = 10.dp, end = 40.dp, top = 38.dp)
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.secondaryText.copy(alpha = 0.5f)),
                )
            } else {
                Spacer(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .fillMaxWidth()
                        .height(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.primarySage),
                )
                Spacer(
                    Modifier
                        .padding(start = 10.dp, end = 40.dp, top = 12.dp)
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.secondaryText.copy(alpha = 0.5f)),
                )
            }
        }
        Text(title, style = typography.sub.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
        Text(description, style = typography.xs, color = colors.secondaryText)
    }
}

@Composable
private fun ReflectPauseMessagesRow(messages: List<ReflectPauseMessage>, onOpen: () -> Unit) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val onMessages = messages.filter { it.on }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.elevatedSurface)
            .border(1.dp, colors.outline.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("reflect_messages_row"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.focus_tools_reflect_messages_count, onMessages.size),
                style = typography.sub.copy(fontWeight = FontWeight.Bold),
                color = colors.primaryText,
            )
            Text(
                onMessages.firstOrNull()?.text.orEmpty(),
                style = typography.xs,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            stringResource(R.string.focus_tools_reflect_manage),
            style = typography.xs.copy(fontWeight = FontWeight.Bold),
            color = colors.primarySage,
        )
    }
}

@Composable
private fun ReflectPauseMessagesDialog(
    messages: List<ReflectPauseMessage>,
    onChange: (List<ReflectPauseMessage>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    var draftText by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf<String?>(null) }
    val minOneHint = stringResource(R.string.focus_tools_reflect_messages_min_one)
    val emptyHint = stringResource(R.string.focus_tools_reflect_messages_empty)
    val duplicateHint = stringResource(R.string.focus_tools_reflect_messages_duplicate)
    val maxHint = stringResource(R.string.focus_tools_reflect_messages_max)
    val customTag = stringResource(R.string.focus_tools_reflect_messages_custom_tag)
    val deleteLabel = stringResource(R.string.focus_tools_reflect_messages_delete)
    val addLabel = stringResource(R.string.focus_tools_reflect_messages_add)
    val addHint = stringResource(R.string.focus_tools_reflect_messages_add_hint)
    val doneLabel = stringResource(R.string.focus_tools_reflect_messages_done)
    val onCount = messages.count { it.on }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = colors.surface,
        ) {
            Column(
                Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    stringResource(R.string.focus_tools_reflect_messages_label),
                    style = typography.h3,
                    color = colors.primaryText,
                )
                Text(
                    stringResource(R.string.focus_tools_reflect_messages_intro),
                    style = typography.xs,
                    color = colors.secondaryText,
                )
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    messages.forEachIndexed { index, message ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = message.on,
                                onCheckedChange = { checked ->
                                    if (!checked && onCount <= 1) {
                                        hint = minOneHint
                                    } else {
                                        hint = null
                                        onChange(messages.toMutableList().also { it[index] = message.copy(on = checked) })
                                    }
                                },
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    PrototypeDefaults.localizeReflectPauseMessage(
                                        message.text,
                                        if (LocalConfiguration.current.locales[0].language == "bn") "bn" else "en",
                                    ),
                                    style = typography.sm,
                                    color = if (message.on) colors.primaryText else colors.secondaryText,
                                )
                                if (message.custom) {
                                    Text(customTag, style = typography.xs, color = colors.secondaryText)
                                }
                            }
                            if (message.custom) {
                                TextButton(onClick = {
                                    if (message.on && onCount <= 1) {
                                        hint = minOneHint
                                    } else {
                                        hint = null
                                        onChange(messages.toMutableList().also { it.removeAt(index) })
                                    }
                                }) {
                                    Text(deleteLabel)
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = draftText,
                    onValueChange = {
                        if (it.length <= FocusToolsPolicy.REFLECT_PAUSE_MESSAGE_MAX_LENGTH) draftText = it
                    },
                    placeholder = { Text(addHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        val text = draftText.trim()
                        if (text.isEmpty()) {
                            hint = emptyHint
                        } else if (messages.any { it.text == text }) {
                            hint = duplicateHint
                        } else {
                            hint = null
                            draftText = ""
                            onChange(messages + ReflectPauseMessage(text = text, on = true, custom = true))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(addLabel)
                }
                Text(hint ?: maxHint, style = typography.xs, color = colors.secondaryText)
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text(doneLabel)
                }
            }
        }
    }
}
