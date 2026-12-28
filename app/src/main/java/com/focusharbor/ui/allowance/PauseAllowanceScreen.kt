package com.focusharbor.ui.allowance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusharbor.R
import com.focusharbor.data.db.entity.PauseLogEntity
import com.focusharbor.data.repository.PauseAllowanceRepository
import com.focusharbor.data.repository.PauseAllowanceSnapshot
import com.focusharbor.ui.components.WheelTimePickerDialog
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme
import java.text.DateFormat as JavaDateFormat
import java.util.Date
import kotlin.math.ceil

@Composable
fun PauseAllowanceRouteScreen(
    snapshot: PauseAllowanceSnapshot?,
    protectionEnabled: Boolean,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onStartQuickPause: (Int) -> Unit,
    onEndPause: (Long) -> Unit,
    onSetDailyAllowance: (Int) -> Unit,
    onSetResetTime: (String) -> Unit,
    onClearHistory: () -> Unit,
    onCompleteOff: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    var showCustomDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showResetPicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .border(1.dp, colors.outline, RoundedCornerShape(11.dp))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                FocusHarborIcon(
                    key = FocusHarborIcons.ACTION_BACK,
                    contentDescription = stringResource(R.string.setup_back),
                    size = 18.dp,
                    tint = colors.primaryText,
                )
            }
            Text(
                text = stringResource(R.string.allowance_screen_title),
                style = typography.h3,
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(
                    start = FocusHarborTheme.metrics.screenHorizontalPadding,
                    end = FocusHarborTheme.metrics.screenHorizontalPadding,
                    bottom = contentPadding.calculateBottomPadding(),
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (snapshot == null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.7f)),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(color = colors.primarySage, strokeWidth = 3.dp)
                        Text(
                            text = stringResource(R.string.allowance_loading),
                            style = typography.sm,
                            color = colors.secondaryText,
                        )
                    }
                }
            } else {
                val activeQuickPause = snapshot.activePauses.firstOrNull {
                    it.sourceAction == PauseAllowanceRepository.SOURCE_PROTECTION_PAUSE
                }
                SummaryCard(
                    snapshot = snapshot,
                    protectionEnabled = protectionEnabled,
                    activeQuickPause = activeQuickPause,
                    onEndPause = onEndPause,
                )
                QuickPauseSection(
                    snapshot = snapshot,
                    protectionEnabled = protectionEnabled,
                    activeQuickPause = activeQuickPause,
                    onStart = onStartQuickPause,
                    onCustom = { showCustomDialog = true },
                )
                if (snapshot.activePauses.isNotEmpty()) {
                    ActivePausesCard(
                        snapshot = snapshot,
                        onEndPause = onEndPause,
                    )
                }
                AllowanceSettingsCard(
                    snapshot = snapshot,
                    onSetDailyAllowance = onSetDailyAllowance,
                    onOpenResetPicker = { showResetPicker = true },
                )
                EmergencyGrantsSection(snapshot = snapshot)
                CompleteOffSection(
                    protectionEnabled = protectionEnabled,
                    onCompleteOff = onCompleteOff,
                )
                PauseHistoryCard(
                    history = snapshot.history,
                    onClear = { showClearDialog = true },
                )
            }
        }
    }

    if (showCustomDialog && snapshot != null) {
        CustomPauseDialog(
            maximumMinutes = (snapshot.availableSecondsToday / 60).coerceAtMost(180),
            onDismiss = { showCustomDialog = false },
            onStart = { minutes ->
                showCustomDialog = false
                onStartQuickPause(minutes)
            },
        )
    }

    if (showResetPicker && snapshot != null) {
        WheelTimePickerDialog(
            title = stringResource(R.string.allowance_reset_picker_title),
            initialTime24 = snapshot.resetTime,
            hoursLabel = stringResource(R.string.wheel_hours_label),
            minutesLabel = stringResource(R.string.wheel_minutes_label),
            cancelLabel = stringResource(R.string.action_cancel),
            doneLabel = stringResource(R.string.wheel_done),
            onDismiss = { showResetPicker = false },
            onConfirm = { time ->
                showResetPicker = false
                onSetResetTime(time)
            },
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.allowance_clear_title)) },
            text = { Text(stringResource(R.string.allowance_clear_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearHistory()
                    },
                ) {
                    Text(stringResource(R.string.allowance_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.pin_modal_cancel))
                }
            },
        )
    }
}

@Composable
private fun SummaryCard(
    snapshot: PauseAllowanceSnapshot,
    protectionEnabled: Boolean,
    activeQuickPause: PauseLogEntity?,
    onEndPause: (Long) -> Unit,
) {
    val typography = FocusHarborTheme.typography
    val available = (snapshot.availableSecondsToday / 60).coerceAtLeast(0)
    val pool = snapshot.dailyAllowanceMinutes.coerceAtLeast(1)
    val used = (pool - available).coerceIn(0, pool)
    val fraction = (available.toFloat() / pool).coerceIn(0f, 1f)
    val empty = available <= 0
    val gradient = if (empty) {
        Brush.linearGradient(listOf(Color(0xFFE2E8DC), Color(0xFFD3DDCD)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF3A5A41), Color(0xFF2F4A35)))
    }
    val mainText = if (empty) Color(0xFF5E725F) else Color(0xFFF4F1E8)
    val softText = if (empty) Color(0xFF70846F) else Color(0xFFC9D8C4)
    val fillColor = if (empty) Color.Transparent else Color(0xFFA9C8A0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(gradient)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.allowance_shared_pool).uppercase(),
                style = typography.tinyLabel,
                color = softText,
            )
            Text(
                text = stringResource(R.string.allowance_hero_reset, to12HourLabel(snapshot.resetTime)),
                style = typography.xs.copy(fontWeight = FontWeight.SemiBold),
                color = mainText,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(mainText.copy(alpha = 0.12f))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            )
        }
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = available.toString(),
                style = typography.h3.copy(fontSize = 48.sp, fontWeight = FontWeight.ExtraBold),
                color = mainText,
            )
            Text(
                text = stringResource(R.string.allowance_hero_unit),
                style = typography.btn,
                color = softText,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(mainText.copy(alpha = 0.16f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(fillColor),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.allowance_hero_used, used, pool),
                style = typography.xs,
                color = softText,
            )
            Text(
                text = stringResource(R.string.allowance_hero_grants, snapshot.grantsAvailable),
                style = typography.xs.copy(fontWeight = FontWeight.SemiBold),
                color = mainText,
            )
        }
    }
}

@Composable
private fun SectionHeadingIcon(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String? = null,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.primarySage.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
        Column {
            Text(
                text = title,
                style = typography.h3,
                color = colors.forestText,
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
}

@Composable
private fun QuickPauseSection(
    snapshot: PauseAllowanceSnapshot,
    protectionEnabled: Boolean,
    activeQuickPause: PauseLogEntity?,
    onStart: (Int) -> Unit,
    onCustom: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val canStart = protectionEnabled && activeQuickPause == null
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeadingIcon(
            icon = {
                FocusHarborIcon(
                    key = FocusHarborIcons.TIMER,
                    contentDescription = "",
                    size = 16.dp,
                    tint = colors.forestText,
                )
            },
            title = stringResource(R.string.allowance_quick_pause_title),
            subtitle = stringResource(R.string.allowance_quick_pause_subtitle),
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.7f)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(1, 5, 10).forEach { minutes ->
                    QuickTile(
                        value = minutes.toString(),
                        unit = stringResource(R.string.allowance_min_unit),
                        enabled = canStart,
                        onClick = { onStart(minutes) },
                        modifier = Modifier.weight(1f),
                    )
                }
                QuickTile(
                    value = "+",
                    unit = stringResource(R.string.allowance_custom),
                    enabled = canStart,
                    onClick = onCustom,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun QuickTile(
    value: String,
    unit: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (enabled) colors.primarySage.copy(alpha = 0.14f) else Color.Transparent)
            .border(
                1.dp,
                if (enabled) colors.primarySage else colors.outline.copy(alpha = 0.4f),
                RoundedCornerShape(14.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = typography.h3,
            color = if (enabled) colors.forestText else colors.disabled,
        )
        Text(
            text = unit,
            style = typography.xs,
            color = colors.secondaryText,
        )
    }
}

@Composable
private fun TileCard(
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    iconKey: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (iconKey != null) {
                    FocusHarborIcon(
                        key = iconKey,
                        contentDescription = "",
                        size = 14.dp,
                        tint = colors.forestText,
                    )
                }
                Text(
                    text = label.uppercase(),
                    style = typography.tinyLabel,
                    color = colors.secondaryText,
                )
            }
            content()
        }
    }
}

@Composable
private fun AllowanceSettingsCard(
    snapshot: PauseAllowanceSnapshot,
    onSetDailyAllowance: (Int) -> Unit,
    onOpenResetPicker: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TileCard(
            label = stringResource(R.string.allowance_daily_setting_label),
            modifier = Modifier.weight(1f),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                StepperButton(
                    text = "-",
                    enabled = snapshot.dailyAllowanceMinutes > 1,
                    onClick = { onSetDailyAllowance((snapshot.dailyAllowanceMinutes - 5).coerceAtLeast(1)) },
                )
                Text(
                    text = stringResource(R.string.allowance_minutes_short, snapshot.dailyAllowanceMinutes),
                    style = typography.btn,
                    color = colors.forestText,
                )
                StepperButton(
                    text = "+",
                    enabled = snapshot.dailyAllowanceMinutes < 180,
                    onClick = { onSetDailyAllowance((snapshot.dailyAllowanceMinutes + 5).coerceAtMost(180)) },
                )
            }
        }
        TileCard(
            label = stringResource(R.string.allowance_reset_time_title),
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primarySage.copy(alpha = 0.22f))
                    .clickable(onClick = onOpenResetPicker)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = to12HourLabel(snapshot.resetTime),
                    style = typography.btn,
                    color = colors.forestText,
                )
            }
        }
    }
}

@Composable
private fun EmergencyGrantsSection(snapshot: PauseAllowanceSnapshot) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    TileCard(
        label = "${stringResource(R.string.allowance_grants_title)} · ${snapshot.grantsAvailable} / 2",
        iconKey = FocusHarborIcons.PLUS,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GrantPill(
                label = stringResource(if (snapshot.extraGrant1Available) R.string.allowance_grant_one_available else R.string.allowance_grant_one_used),
                available = snapshot.extraGrant1Available,
                modifier = Modifier.weight(1f),
            )
            GrantPill(
                label = stringResource(if (snapshot.extraGrant2Available) R.string.allowance_grant_two_available else R.string.allowance_grant_two_used),
                available = snapshot.extraGrant2Available,
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = stringResource(R.string.allowance_grants_subtitle),
            style = typography.xs,
            color = colors.secondaryText,
        )
    }
}

@Composable
private fun GrantPill(
    label: String,
    available: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val tint = if (available) colors.success else colors.error
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(tint),
            contentAlignment = Alignment.Center,
        ) {
            FocusHarborIcon(
                key = if (available) FocusHarborIcons.ACTION_CHECK else FocusHarborIcons.X,
                contentDescription = label,
                size = 12.dp,
                tint = Color.White,
            )
        }
        Text(
            text = label,
            style = typography.xs.copy(fontWeight = FontWeight.SemiBold),
            color = colors.primaryText,
            maxLines = 2,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CompleteOffSection(
    protectionEnabled: Boolean,
    onCompleteOff: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    TileCard(
        label = stringResource(R.string.allowance_complete_off_title),
        iconKey = FocusHarborIcons.PROTECTION_OFF,
    ) {
        Button(
            onClick = onCompleteOff,
            enabled = protectionEnabled,
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.error,
                contentColor = Color.White,
                disabledContainerColor = colors.error.copy(alpha = 0.3f),
                disabledContentColor = Color.White.copy(alpha = 0.8f),
            ),
        ) {
            Text(
                text = stringResource(R.string.allowance_complete_off_button),
                style = typography.btn,
            )
        }
        Text(
            text = stringResource(R.string.allowance_complete_off_subtitle),
            style = typography.xs,
            color = colors.secondaryText,
        )
    }
}

@Composable
private fun PauseHistoryCard(
    history: List<PauseLogEntity>,
    onClear: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    var expanded by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.7f)),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.primarySage.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    FocusHarborIcon(
                        key = FocusHarborIcons.CLOCK,
                        contentDescription = "",
                        size = 16.dp,
                        tint = colors.forestText,
                    )
                }
                Text(
                    text = stringResource(R.string.allowance_history_title),
                    style = typography.btn,
                    color = colors.forestText,
                    modifier = Modifier.weight(1f),
                )
                Box(modifier = Modifier.rotate(if (expanded) 270f else 90f)) {
                    FocusHarborIcon(
                        key = FocusHarborIcons.CHEVRON_RIGHT,
                        contentDescription = "",
                        size = 18.dp,
                        tint = colors.secondaryText,
                    )
                }
            }
            if (expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (history.isEmpty()) {
                        Text(
                            text = stringResource(R.string.allowance_history_empty),
                            style = typography.xs,
                            color = colors.secondaryText,
                        )
                    } else {
                        history.forEach { entry -> HistoryRow(entry = entry) }
                        TextButton(onClick = onClear) {
                            Text(
                                text = stringResource(R.string.allowance_clear),
                                style = typography.btn,
                                color = colors.error,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun to12HourLabel(hhmm: String): String {
    val hour = hhmm.substringBefore(":").toIntOrNull() ?: return hhmm
    val minute = hhmm.substringAfter(":", "00").padStart(2, '0')
    val hour12 = if (hour % 12 == 0) 12 else hour % 12
    return "$hour12:$minute ${if (hour >= 12) "PM" else "AM"}"
}

@Composable
private fun SectionHeading(title: String, subtitle: String? = null) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = typography.h3, color = colors.forestText)
        if (subtitle != null) {
            Text(subtitle, style = typography.xs, color = colors.secondaryText)
        }
    }
}

@Composable
private fun ActivePausesCard(
    snapshot: PauseAllowanceSnapshot,
    onEndPause: (Long) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionHeading(
                title = stringResource(R.string.allowance_active_title),
                subtitle = stringResource(R.string.allowance_actual_usage_note),
            )
            snapshot.activePauses.forEachIndexed { index, entry ->
                if (index > 0) HorizontalDivider(color = colors.outline.copy(alpha = 0.45f))
                ActivePauseRow(
                    entry = entry,
                    snapshot = snapshot,
                    onEnd = { onEndPause(entry.id) },
                )
            }
        }
    }
}

@Composable
private fun ActivePauseRow(
    entry: PauseLogEntity,
    snapshot: PauseAllowanceSnapshot,
    onEnd: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val remainingMs = if (entry.startedBootCount == snapshot.currentBootCount) {
        (entry.startedElapsedRealtimeMs + entry.durationMinutes * 60_000L - snapshot.nowElapsedRealtimeMs).coerceAtLeast(0L)
    } else {
        0L
    }
    val remainingMinutes = ceil(remainingMs / 60_000.0).toInt()
    val label = when (entry.sourceAction) {
        PauseAllowanceRepository.SOURCE_PROTECTION_PAUSE -> stringResource(R.string.allowance_scope_protection)
        PauseAllowanceRepository.SOURCE_APP_BLOCKER -> entry.scopeDescription
        PauseAllowanceRepository.SOURCE_FOCUS_PROFILE -> entry.scopeDescription
        PauseAllowanceRepository.SOURCE_REELS_SHORTS -> entry.scopeDescription
        PauseAllowanceRepository.SOURCE_FOCUS_SESSION_EARLY_EXIT -> entry.scopeDescription
        else -> entry.scopeDescription
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FocusHarborIcon(
            key = "pause",
            contentDescription = null,
            size = 18.dp,
            tint = colors.forestText,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = typography.sm.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText)
            Text(
                text = stringResource(R.string.allowance_active_remaining, remainingMinutes),
                style = typography.xs,
                color = colors.secondaryText,
            )
        }
        TextButton(onClick = onEnd) {
            Text(stringResource(R.string.allowance_end_now), color = colors.forestText)
        }
    }
}

@Composable
private fun HistoryRow(entry: PauseLogEntity) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val timestamp = remember(entry.startedAt) {
        JavaDateFormat.getDateTimeInstance(JavaDateFormat.SHORT, JavaDateFormat.SHORT).format(Date(entry.startedAt))
    }
    val fundingLabel = when (entry.drawnFrom) {
        PauseAllowanceRepository.DRAWN_FROM_EXTRA_GRANT_1 -> stringResource(R.string.allowance_grant_history_one)
        PauseAllowanceRepository.DRAWN_FROM_EXTRA_GRANT_2 -> stringResource(R.string.allowance_grant_history_two)
        else -> stringResource(R.string.allowance_shared_pool)
    }
    val selectedDuration = stringResource(R.string.allowance_minutes_short, entry.durationMinutes)
    val usedSeconds = entry.actualUsedSeconds.coerceAtLeast(0)
    val usedMinutes = usedSeconds / 60
    val remainingSeconds = usedSeconds % 60
    val actualDuration = if (usedMinutes > 0) {
        stringResource(R.string.allowance_used_minutes_seconds, usedMinutes, remainingSeconds)
    } else {
        stringResource(R.string.allowance_used_seconds, remainingSeconds)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = if (entry.sourceAction == PauseAllowanceRepository.SOURCE_PROTECTION_PAUSE) {
                stringResource(R.string.allowance_scope_protection)
            } else {
                entry.scopeDescription
            },
            style = typography.sm.copy(fontWeight = FontWeight.SemiBold),
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = stringResource(R.string.allowance_history_detail, timestamp, selectedDuration, actualDuration, fundingLabel),
            style = typography.xs,
            color = colors.secondaryText,
        )
    }
}

@Composable
private fun CustomPauseDialog(
    maximumMinutes: Int,
    onDismiss: () -> Unit,
    onStart: (Int) -> Unit,
) {
    val safeMax = maximumMinutes.coerceIn(1, 180)
    var selectedMinutes by remember(safeMax) { mutableIntStateOf(minOf(15, safeMax)) }
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.allowance_custom_title), color = colors.primaryText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.allowance_custom_subtitle, safeMax),
                    style = typography.xs,
                    color = colors.secondaryText,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StepperButton(
                        text = "−",
                        enabled = selectedMinutes > 1,
                        onClick = { selectedMinutes = (selectedMinutes - 1).coerceAtLeast(1) },
                    )
                    Text(
                        text = stringResource(R.string.allowance_minutes_short, selectedMinutes),
                        style = typography.h3,
                        color = colors.primaryText,
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                    StepperButton(
                        text = "+",
                        enabled = selectedMinutes < safeMax,
                        onClick = { selectedMinutes = (selectedMinutes + 1).coerceAtMost(safeMax) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onStart(selectedMinutes) }) {
                Text(stringResource(R.string.allowance_start_pause), color = colors.forestText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.pin_modal_cancel), color = colors.secondaryText)
            }
        },
    )
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = typography.h3, color = colors.primaryText)
        Text(subtitle, style = typography.xs, color = colors.secondaryText)
    }
}

@Composable
private fun InfoBanner(text: String, isError: Boolean) {
    val colors = FocusHarborTheme.colors
    val color = if (isError) colors.error else colors.info
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FocusHarborIcon(
                key = if (isError) FocusHarborIcons.STATE_WARNING else FocusHarborIcons.HEALTH,
                contentDescription = null,
                size = 16.dp,
                tint = color,
            )
            Text(text, style = FocusHarborTheme.typography.xs, color = colors.primaryText)
        }
    }
}

@Composable
private fun StepperButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(
                1.dp,
                if (enabled) colors.outline else colors.outline.copy(alpha = 0.4f),
                RoundedCornerShape(10.dp),
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = FocusHarborTheme.typography.h3,
            color = if (enabled) colors.primaryText else colors.disabled,
        )
    }
}

private fun formatReset(epochMs: Long): String =
    JavaDateFormat.getTimeInstance(JavaDateFormat.SHORT).format(Date(epochMs))
