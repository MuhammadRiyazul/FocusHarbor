package com.focusharbor.ui.calm

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.focusharbor.R
import com.focusharbor.data.db.entity.AppPreferencesEntity
import com.focusharbor.data.db.entity.WorryJournalEntryEntity
import com.focusharbor.data.db.entity.WorryTimeScheduleEntity
import com.focusharbor.service.media.WavePlaybackKind
import com.focusharbor.service.media.WavePlaybackState
import com.focusharbor.ui.components.WheelTimePickerDialog
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme
import java.text.DateFormat
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

private data class CalmActivityCardSpec(
    val icon: String,
    val titleRes: Int,
    val descriptionRes: Int,
    val onClick: () -> Unit,
)

@Composable
fun CalmSpaceHomeScreen(
    preferences: AppPreferencesEntity,
    wavePlayback: WavePlaybackState,
    onToggleCalmSound: () -> Unit,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenPanicMode: () -> Unit,
    onOpenBreathing: () -> Unit,
    onOpenMindfulPause: (Int) -> Unit,
    onOpenGrounding: () -> Unit,
    onOpenBrainDump: () -> Unit,
    onOpenThoughtLabeling: () -> Unit,
    onOpenWorryTime: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    var chooseMindfulDuration by remember { mutableStateOf(false) }
    val activityCards = listOfNotNull(
        CalmActivityCardSpec(
            icon = FocusHarborIcons.CALM_BREATHING,
            titleRes = R.string.calm_breathing_title,
            descriptionRes = R.string.calm_breathing_desc,
            onClick = onOpenBreathing,
        ),
        CalmActivityCardSpec(
            icon = "pause",
            titleRes = R.string.calm_mindful_title,
            descriptionRes = R.string.calm_mindful_desc,
            onClick = { chooseMindfulDuration = true },
        ),
        CalmActivityCardSpec(
            icon = FocusHarborIcons.CALM_GROUNDING,
            titleRes = R.string.calm_grounding_title,
            descriptionRes = R.string.calm_grounding_desc,
            onClick = onOpenGrounding,
        ),
        CalmActivityCardSpec(
            icon = "notebook-pen",
            titleRes = R.string.calm_brain_dump_title,
            descriptionRes = R.string.calm_brain_dump_desc,
            onClick = onOpenBrainDump,
        ),
        if (preferences.calmSpaceThoughtLabelingEnabled) {
            CalmActivityCardSpec(
                icon = "tag",
                titleRes = R.string.calm_thought_title,
                descriptionRes = R.string.calm_thought_desc,
                onClick = onOpenThoughtLabeling,
            )
        } else null,
        if (preferences.calmSpaceWorryTimeEnabled) {
            CalmActivityCardSpec(
                icon = "alarm-clock",
                titleRes = R.string.calm_worry_title,
                descriptionRes = R.string.calm_worry_desc,
                onClick = onOpenWorryTime,
            )
        } else null,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 8.dp)) {
            CalmHeader(
                title = stringResource(R.string.qa_calm_title),
                onBack = onBack,
                icon = FocusHarborIcons.CALM_SPACE,
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(top = 4.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        Text(
            text = stringResource(R.string.calm_intro),
            style = FocusHarborTheme.typography.sm,
            color = colors.secondaryText,
            modifier = Modifier.padding(horizontal = 2.dp),
        )

        PanicModeCard(onClick = onOpenPanicMode)

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            activityCards.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    rowItems.forEach { item ->
                        CalmActivityGridCard(
                            item = item,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        CalmSoundCard(wavePlayback = wavePlayback, onClick = onToggleCalmSound)

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.calm_home_optional_activities_hint),
                style = FocusHarborTheme.typography.xs,
                color = colors.secondaryText,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onOpenSettings) {
                Text(
                    text = stringResource(R.string.calm_settings_link),
                    style = FocusHarborTheme.typography.btn,
                    color = colors.forestText,
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.72f)),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                FocusHarborIcon(
                    key = "lock",
                    contentDescription = null,
                    size = 16.dp,
                    tint = colors.secondaryText,
                    modifier = Modifier.padding(top = 1.dp),
                )
                Text(
                    text = stringResource(R.string.calm_privacy_note),
                    style = FocusHarborTheme.typography.xs,
                    color = colors.secondaryText,
                )
            }
        }
        }
    }

    if (chooseMindfulDuration) {
        AlertDialog(
            onDismissRequest = { chooseMindfulDuration = false },
            title = {
                Text(
                    stringResource(R.string.calm_mindful_choose_title),
                    style = FocusHarborTheme.typography.h3,
                    color = colors.primaryText,
                )
            },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(1, 3, 5).forEach { minutes ->
                        OutlinedButton(
                            onClick = {
                                chooseMindfulDuration = false
                                onOpenMindfulPause(minutes)
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(
                                text = "$minutes ${stringResource(R.string.calm_min_short)}",
                                style = FocusHarborTheme.typography.btn,
                                color = colors.forestText,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { chooseMindfulDuration = false }) {
                    Text(stringResource(R.string.calm_cancel), color = colors.secondaryText)
                }
            },
            containerColor = colors.elevatedSurface,
        )
    }
}

@Composable
fun CalmSpaceSettingsScreen(
    preferences: AppPreferencesEntity,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onThoughtLabelingChanged: (Boolean) -> Unit,
    onWorryTimeEnabledChanged: (Boolean) -> Unit,
    onWorryTimeChanged: (String) -> Unit,
    onWorryDurationChanged: (Int) -> Unit,
    onReminderChanged: (Boolean) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showTimePicker by remember { mutableStateOf(false) }
    var notificationPermissionGranted by remember(context) {
        mutableStateOf(hasWorryReminderNotificationPermission(context))
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationPermissionGranted = granted
        onReminderChanged(granted)
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationPermissionGranted = hasWorryReminderNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val locale = LocalConfiguration.current.locales[0]
    val worryTimeLabel = remember(preferences.worryTime, locale) { formatWorryTime(preferences.worryTime, locale) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 8.dp)) {
            CalmHeader(
                title = stringResource(R.string.calm_settings_title),
                onBack = onBack,
                icon = FocusHarborIcons.CALM_SPACE,
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(top = 4.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        Text(
            text = stringResource(R.string.calm_settings_intro),
            style = FocusHarborTheme.typography.sm,
            color = colors.secondaryText,
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.7f)),
        ) {
            Column {
                SettingToggleRow(
                    icon = "tag",
                    title = stringResource(R.string.calm_thought_toggle_title),
                    subtitle = stringResource(R.string.calm_thought_toggle_desc),
                    checked = preferences.calmSpaceThoughtLabelingEnabled,
                    onCheckedChange = onThoughtLabelingChanged,
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .height(1.dp)
                        .background(colors.outline.copy(alpha = 0.55f)),
                )
                SettingToggleRow(
                    icon = "alarm-clock",
                    title = stringResource(R.string.calm_worry_toggle_title),
                    subtitle = stringResource(R.string.calm_worry_toggle_desc),
                    checked = preferences.calmSpaceWorryTimeEnabled,
                    onCheckedChange = onWorryTimeEnabledChanged,
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = colors.glass,
            border = BorderStroke(1.dp, colors.glassBorder),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.calm_daily_worry_time),
                    style = FocusHarborTheme.typography.h3,
                    color = colors.primaryText,
                )
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Surface(
                        modifier = Modifier
                            .widthIn(min = 132.dp)
                            .clickable { showTimePicker = true },
                        shape = RoundedCornerShape(16.dp),
                        color = colors.primarySage.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, colors.outline),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = stringResource(R.string.calm_time_label),
                                style = FocusHarborTheme.typography.xs,
                                color = colors.secondaryText,
                            )
                            Text(
                                text = worryTimeLabel,
                                style = FocusHarborTheme.typography.h2.copy(
                                    fontFamily = FocusHarborTheme.typography.numericFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 26.sp,
                                ),
                                color = colors.primaryText,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.calm_duration),
                        style = FocusHarborTheme.typography.body,
                        color = colors.primaryText,
                    )
                    DurationStepper(
                        minutes = preferences.worryDurationMinutes,
                        onMinutesChanged = onWorryDurationChanged,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.calm_reminder_toggle),
                            style = FocusHarborTheme.typography.sm,
                            color = colors.primaryText,
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationPermissionGranted) {
                            Text(
                                text = stringResource(R.string.calm_notification_permission_helper),
                                style = FocusHarborTheme.typography.xs,
                                color = colors.secondaryText,
                            )
                            TextButton(
                                onClick = {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.calm_notification_permission_action),
                                    style = FocusHarborTheme.typography.btn,
                                    color = colors.forestText,
                                )
                            }
                        }
                    }
                    Switch(
                        checked = preferences.worryReminderEnabled,
                        onCheckedChange = { enabled ->
                            if (
                                enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !notificationPermissionGranted
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onReminderChanged(enabled)
                            }
                        },
                    )
                }
            }
        }
        }
    }

    if (showTimePicker) {
        WheelTimePickerDialog(
            title = stringResource(R.string.calm_picker_title),
            initialTime24 = preferences.worryTime,
            hoursLabel = stringResource(R.string.wheel_hours_label),
            minutesLabel = stringResource(R.string.wheel_minutes_label),
            cancelLabel = stringResource(R.string.calm_cancel),
            doneLabel = stringResource(R.string.calm_done),
            onDismiss = { showTimePicker = false },
            onConfirm = { selected ->
                showTimePicker = false
                onWorryTimeChanged(selected)
            },
        )
    }
}

@Composable
fun BrainDumpScreen(
    entries: List<WorryJournalEntryEntity>,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onCreate: (String) -> Unit,
    onUpdate: (Long, String) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    var editingId by remember { mutableStateOf<Long?>(null) }
    var draft by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<WorryJournalEntryEntity?>(null) }
    val title = stringResource(R.string.calm_brain_dump_title)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 8.dp)) {
            CalmHeader(
                title = title,
                onBack = onBack,
                icon = "notebook-pen",
                trailingBadge = stringResource(R.string.calm_local_only_badge),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(top = 4.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.fillMaxWidth(),
            minLines = 5,
            maxLines = 12,
            shape = RoundedCornerShape(18.dp),
            placeholder = {
                Text(
                    text = stringResource(R.string.calm_brain_dump_prompt),
                    color = colors.secondaryText,
                )
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.primarySage,
                unfocusedBorderColor = colors.outline,
                focusedTextColor = colors.primaryText,
                unfocusedTextColor = colors.primaryText,
                cursorColor = colors.forestText,
            ),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CalmPrimaryButton(
                text = stringResource(if (editingId == null) R.string.calm_brain_dump_save else R.string.calm_brain_dump_update),
                enabled = draft.isNotBlank(),
                onClick = {
                    val id = editingId
                    if (id == null) onCreate(draft) else onUpdate(id, draft)
                    draft = ""
                    editingId = null
                },
                modifier = Modifier.weight(1f),
            )
            if (editingId != null || draft.isNotEmpty()) {
                OutlinedButton(
                    onClick = { editingId = null; draft = "" },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Text(stringResource(R.string.calm_cancel), color = colors.forestText)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.calm_brain_dump_entries),
                style = FocusHarborTheme.typography.h3,
                color = colors.primaryText,
            )
            TextButton(
                onClick = { editingId = null; draft = "" },
            ) {
                FocusHarborIcon(
                    key = "plus",
                    contentDescription = null,
                    size = 16.dp,
                    tint = colors.forestText,
                )
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.calm_brain_dump_new), color = colors.forestText)
            }
        }
        if (entries.isEmpty()) {
            Text(
                text = stringResource(R.string.calm_brain_dump_empty),
                style = FocusHarborTheme.typography.sm,
                color = colors.secondaryText,
                modifier = Modifier.padding(vertical = 6.dp),
            )
        } else {
            entries.forEach { entry ->
                BrainDumpEntryCard(
                    entry = entry,
                    onEdit = { editingId = entry.id; draft = entry.text },
                    onDelete = { pendingDelete = entry },
                )
            }
        }
        Text(
            text = stringResource(R.string.calm_brain_dump_local),
            style = FocusHarborTheme.typography.xs,
            color = colors.secondaryText,
        )
        }
    }

    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.calm_brain_dump_delete_title)) },
            text = { Text(stringResource(R.string.calm_brain_dump_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(entry.id)
                    if (editingId == entry.id) { editingId = null; draft = "" }
                    pendingDelete = null
                }) {
                    Text(stringResource(R.string.calm_delete), color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.calm_cancel), color = colors.secondaryText)
                }
            },
            containerColor = colors.elevatedSurface,
        )
    }
}

@Composable
fun WorryTimeScreen(
    preferences: AppPreferencesEntity,
    schedule: WorryTimeScheduleEntity?,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onSaveWorry: (String?) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val savedWorry = schedule?.savedWorryText.orEmpty()
    var draft by remember(savedWorry) { mutableStateOf(savedWorry) }
    val locale = LocalConfiguration.current.locales[0]
    val timeLabel = remember(preferences.worryTime, locale) { formatWorryTime(preferences.worryTime, locale) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 8.dp)) {
            CalmHeader(
                title = stringResource(R.string.calm_worry_title),
                onBack = onBack,
                icon = "alarm-clock",
                trailingBadge = stringResource(R.string.calm_local_only_badge),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(top = 4.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = colors.glass,
            border = BorderStroke(1.dp, colors.glassBorder),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.calm_worry_today),
                    style = FocusHarborTheme.typography.xs,
                    color = colors.secondaryText,
                )
                Text(
                    text = timeLabel,
                    style = FocusHarborTheme.typography.h1.copy(
                        fontFamily = FocusHarborTheme.typography.numericFamily,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = colors.primaryText,
                )
                Text(
                    text = "${preferences.worryDurationMinutes} ${stringResource(R.string.calm_min_short)} · " +
                        stringResource(if (preferences.worryReminderEnabled) R.string.calm_worry_reminder_before else R.string.calm_worry_no_reminder),
                    style = FocusHarborTheme.typography.sm,
                    color = colors.secondaryText,
                )
            }
        }
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.fillMaxWidth(),
            minLines = 4,
            maxLines = 10,
            shape = RoundedCornerShape(18.dp),
            placeholder = {
                Text(
                    stringResource(R.string.calm_worry_prompt),
                    color = colors.secondaryText,
                )
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.primarySage,
                unfocusedBorderColor = colors.outline,
                focusedTextColor = colors.primaryText,
                unfocusedTextColor = colors.primaryText,
                cursorColor = colors.forestText,
            ),
        )
        CalmPrimaryButton(
            text = stringResource(if (savedWorry.isEmpty()) R.string.calm_worry_save else R.string.calm_worry_update),
            enabled = draft.isNotBlank(),
            onClick = { onSaveWorry(draft) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (savedWorry.isNotEmpty()) {
            OutlinedButton(
                onClick = { draft = ""; onSaveWorry(null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(stringResource(R.string.calm_worry_clear), color = colors.forestText)
            }
        }
        if (savedWorry.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = colors.primarySage.copy(alpha = 0.10f),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = stringResource(R.string.calm_worry_saved),
                        style = FocusHarborTheme.typography.xs,
                        color = colors.forestText,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(savedWorry, style = FocusHarborTheme.typography.body, color = colors.primaryText)
                }
            }
        }
        Text(
            text = stringResource(R.string.calm_worry_local),
            style = FocusHarborTheme.typography.xs,
            color = colors.secondaryText,
        )
        }
    }
}

@Composable
private fun CalmHeader(
    title: String,
    onBack: () -> Unit,
    icon: String,
    trailingBadge: String? = null,
) {
    val colors = FocusHarborTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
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
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(colors.primarySage.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            FocusHarborIcon(key = icon, contentDescription = null, size = 18.dp, tint = colors.forestText)
        }
        Text(
            text = title,
            style = FocusHarborTheme.typography.h3,
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        trailingBadge?.let { CalmHeaderBadge(text = it) }
    }
}

@Composable
private fun CalmHeaderBadge(text: String) {
    val colors = FocusHarborTheme.colors
    Surface(
        shape = CircleShape,
        color = colors.surfaceVariant.copy(alpha = if (colors.isDark) 0.78f else 0.72f),
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.7f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FocusHarborIcon(key = "lock", contentDescription = null, size = 12.dp, tint = colors.secondaryText)
            Text(
                text = text,
                style = FocusHarborTheme.typography.xs.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                color = colors.secondaryText,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PanicModeCard(onClick: () -> Unit) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = colors.clay.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, colors.clay.copy(alpha = 0.38f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(colors.clay.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                FocusHarborIcon(
                    key = FocusHarborIcons.PANIC_MODE,
                    contentDescription = null,
                    size = 21.dp,
                    tint = colors.clay,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = stringResource(R.string.calm_panic_mode_title),
                    style = FocusHarborTheme.typography.h3,
                    color = colors.primaryText,
                )
                Text(
                    text = stringResource(R.string.calm_panic_mode_desc),
                    style = FocusHarborTheme.typography.xs,
                    color = colors.secondaryText,
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.primaryForest,
            ) {
                Text(
                    text = stringResource(R.string.calm_panic_mode_action),
                    style = FocusHarborTheme.typography.btn,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@Composable
private fun CalmActivityGridCard(
    item: CalmActivityCardSpec,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Surface(
        modifier = modifier.clickable(onClick = item.onClick),
        shape = RoundedCornerShape(17.dp),
        color = colors.glass,
        border = BorderStroke(1.dp, colors.glassBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 118.dp)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.primarySage.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                FocusHarborIcon(
                    key = item.icon,
                    contentDescription = null,
                    size = 19.dp,
                    tint = colors.forestText,
                )
            }
            Text(
                text = stringResource(item.titleRes),
                style = typography.focusHubCardTitle.copy(
                    fontSize = 13.5.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = colors.primaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(item.descriptionRes),
                style = typography.xs.copy(fontSize = 11.5.sp, lineHeight = 14.sp),
                color = colors.secondaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CalmActivityRow(
    icon: String,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(17.dp),
        color = colors.glass,
        border = BorderStroke(1.dp, colors.glassBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconTile(icon)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = FocusHarborTheme.typography.h3.copy(fontSize = 15.sp),
                    color = colors.primaryText,
                )
                Text(
                    text = description,
                    style = FocusHarborTheme.typography.xs,
                    color = colors.secondaryText,
                )
            }
            FocusHarborIcon(
                key = FocusHarborIcons.CHEVRON_RIGHT,
                contentDescription = null,
                size = 18.dp,
                tint = colors.secondaryText,
            )
        }
    }
}

@Composable
private fun IconTile(icon: String) {
    val colors = FocusHarborTheme.colors
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(colors.primarySage.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        FocusHarborIcon(key = icon, contentDescription = null, size = 21.dp, tint = colors.forestText)
    }
}

@Composable
private fun CalmSoundCard(wavePlayback: WavePlaybackState, onClick: () -> Unit) {
    val colors = FocusHarborTheme.colors
    val forestWalkLoaded = wavePlayback.kind == WavePlaybackKind.AMBIENT && wavePlayback.title == "Forest Walk"
    val forestWalkPlaying = forestWalkLoaded && wavePlayback.isPlaying
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (forestWalkLoaded) colors.primarySage.copy(alpha = 0.16f) else colors.glass,
        border = BorderStroke(1.dp, if (forestWalkLoaded) colors.waveAccentGreen.copy(alpha = 0.5f) else colors.glassBorder),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconTile(icon = if (forestWalkPlaying) FocusHarborIcons.WAVE_VOLUME else FocusHarborIcons.NAV_WAVE)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = stringResource(if (forestWalkPlaying) R.string.calm_sound_playing else R.string.calm_sound_title),
                    style = FocusHarborTheme.typography.h3.copy(fontSize = 15.sp),
                    color = colors.primaryText,
                )
                Text(
                    text = stringResource(R.string.calm_sound_preset),
                    style = FocusHarborTheme.typography.xs,
                    color = colors.secondaryText,
                )
                if (forestWalkLoaded) {
                    Text(
                        text = stringResource(if (forestWalkPlaying) R.string.calm_sound_playing_status else R.string.calm_sound_paused_status),
                        style = FocusHarborTheme.typography.xs,
                        color = colors.waveAccentGreen,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (forestWalkLoaded) colors.waveAccentGreen.copy(alpha = 0.14f) else colors.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                FocusHarborIcon(
                    key = if (forestWalkPlaying) FocusHarborIcons.WAVE_PAUSE_FILLED else FocusHarborIcons.WAVE_PLAY_FILLED,
                    contentDescription = stringResource(if (forestWalkPlaying) R.string.wave_pause else R.string.wave_play),
                    size = 16.dp,
                    tint = if (forestWalkLoaded) colors.waveAccentGreen else colors.forestText,
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    icon: String,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(icon)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = FocusHarborTheme.typography.h3.copy(fontSize = 14.sp), color = colors.primaryText)
            Text(subtitle, style = FocusHarborTheme.typography.xs, color = colors.secondaryText)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun DurationStepper(minutes: Int, onMinutesChanged: (Int) -> Unit) {
    val colors = FocusHarborTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        IconButton(
            onClick = { onMinutesChanged((minutes - 5).coerceAtLeast(5)) },
            enabled = minutes > 5,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(colors.surfaceVariant),
        ) {
            FocusHarborIcon(key = "minus", contentDescription = null, size = 17.dp, tint = colors.forestText)
        }
        Text(
            text = "$minutes ${stringResource(R.string.calm_min_short)}",
            style = FocusHarborTheme.typography.btn.copy(
                fontFamily = FocusHarborTheme.typography.numericFamily,
                fontWeight = FontWeight.SemiBold,
            ),
            color = colors.primaryText,
            modifier = Modifier.widthIn(min = 46.dp),
        )
        IconButton(
            onClick = { onMinutesChanged((minutes + 5).coerceAtMost(60)) },
            enabled = minutes < 60,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(colors.surfaceVariant),
        ) {
            FocusHarborIcon(key = "plus", contentDescription = null, size = 17.dp, tint = colors.forestText)
        }
    }
}

@Composable
private fun CalmPrimaryButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 13.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primaryForest,
            contentColor = Color.White,
            disabledContainerColor = colors.disabled.copy(alpha = 0.35f),
            disabledContentColor = colors.secondaryText,
        ),
    ) {
        Text(text = text, style = FocusHarborTheme.typography.btn)
    }
}

@Composable
private fun BrainDumpEntryCard(
    entry: WorryJournalEntryEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.glass,
        border = BorderStroke(1.dp, colors.glassBorder),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, end = 6.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f).clickable(onClick = onEdit),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = entry.text,
                    style = FocusHarborTheme.typography.sm,
                    color = colors.primaryText,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault())
                        .format(Date(entry.updatedAt)),
                    style = FocusHarborTheme.typography.xs,
                    color = colors.secondaryText,
                )
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(38.dp)) {
                FocusHarborIcon(key = "pencil", contentDescription = stringResource(R.string.calm_edit), size = 17.dp, tint = colors.secondaryText)
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(38.dp)) {
                FocusHarborIcon(key = "x", contentDescription = stringResource(R.string.calm_delete), size = 17.dp, tint = colors.secondaryText)
            }
        }
    }
}

private fun formatWorryTime(time: String, locale: Locale): String = runCatching {
    LocalTime.parse(time).format(DateTimeFormatter.ofPattern("h:mm a", locale))
}.getOrDefault(time)

private fun hasWorryReminderNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
