package com.focusharbor.ui.allowance

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusharbor.R
import com.focusharbor.ui.theme.FocusHarborTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlin.math.abs

private val WHEEL_ITEM_HEIGHT = 44.dp
private val WHEEL_HEIGHT = WHEEL_ITEM_HEIGHT * 3

/**
 * Daily reset time picker in the same style as the Focus Profile time picker:
 * a centred dialog with a big readout, an AM / PM segment, and HOURS and MINUTES
 * wheels. The result is returned as 24-hour "HH:mm", the format the app stores.
 */
@Composable
fun ResetTimeWheelDialog(
    initialTime: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val parts = initialTime.split(":")
    val initialHour24 = (parts.getOrNull(0)?.toIntOrNull() ?: 0).coerceIn(0, 23)
    val initialMinute = (parts.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, 59)

    var isPm by remember { mutableStateOf(initialHour24 >= 12) }
    var hour12 by remember { mutableIntStateOf(to12Hour(initialHour24)) }
    var minute by remember { mutableIntStateOf(initialMinute) }

    val amLabel = "AM"
    val pmLabel = "PM"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.allowance_reset_picker_title),
                style = typography.h3,
                color = colors.primaryText,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.primarySage.copy(alpha = 0.16f))
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = String.format("%02d:%02d %s", hour12, minute, if (isPm) pmLabel else amLabel),
                        style = typography.h3.copy(fontSize = 34.sp, fontWeight = FontWeight.Bold),
                        color = colors.forestText,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface.copy(alpha = 0.6f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(false to amLabel, true to pmLabel).forEach { (pm, label) ->
                        val selected = isPm == pm
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (selected) colors.primarySage.copy(alpha = 0.45f) else colors.surface.copy(alpha = 0f))
                                .clickable { isPm = pm }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = typography.btn,
                                color = if (selected) colors.forestText else colors.secondaryText,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    WheelColumn(
                        label = stringResource(R.string.wheel_hours_label),
                        values = (1..12).toList(),
                        selected = hour12,
                        format = { String.format("%02d", it) },
                        onSelected = { hour12 = it },
                        modifier = Modifier.weight(1f),
                    )
                    WheelColumn(
                        label = stringResource(R.string.wheel_minutes_label),
                        values = (0..59).toList(),
                        selected = minute,
                        format = { String.format("%02d", it) },
                        onSelected = { minute = it },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val hour24 = (hour12 % 12) + if (isPm) 12 else 0
                    onConfirm(String.format("%02d:%02d", hour24, minute))
                },
            ) {
                Text(stringResource(R.string.wheel_done), color = colors.forestText, style = typography.btn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.pin_modal_cancel), color = colors.secondaryText, style = typography.btn)
            }
        },
    )
}

@Composable
private fun WheelColumn(
    label: String,
    values: List<Int>,
    selected: Int,
    format: (Int) -> String,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val initialIndex = values.indexOf(selected).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)

    // Put the chosen value in the middle once the list is laid out.
    LaunchedEffect(selected) {
        val index = values.indexOf(selected)
        if (index >= 0 && !listState.isScrollInProgress && centredIndex(listState) != index) {
            listState.scrollToItem(index)
        }
    }

    // When a scroll settles, snap the nearest value to the middle and report it.
    LaunchedEffect(listState) {
        snapshotFlow { if (listState.isScrollInProgress) null else centredIndex(listState) }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { index ->
                val value = values.getOrNull(index) ?: return@collect
                if (centredIndex(listState) != index) {
                    listState.animateScrollToItem(index)
                }
                onSelected(value)
            }
    }

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label.uppercase(),
            style = typography.tinyLabel,
            color = colors.primarySage,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(WHEEL_HEIGHT)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surface.copy(alpha = 0.6f)),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(WHEEL_ITEM_HEIGHT)
                    .padding(horizontal = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primarySage.copy(alpha = 0.32f)),
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = WHEEL_ITEM_HEIGHT),
            ) {
                items(values) { value ->
                    val isSelected = value == selected
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(WHEEL_ITEM_HEIGHT),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = format(value),
                            style = typography.h3.copy(
                                fontSize = if (isSelected) 22.sp else 18.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            ),
                            color = if (isSelected) colors.forestText else colors.secondaryText.copy(alpha = 0.55f),
                        )
                    }
                }
            }
        }
    }
}

private fun centredIndex(state: LazyListState): Int? {
    val info = state.layoutInfo
    val visible = info.visibleItemsInfo
    if (visible.isEmpty()) return null
    val viewportCentre = (info.viewportEndOffset - info.viewportStartOffset) / 2
    return visible.minByOrNull { abs(it.offset + it.size / 2 - viewportCentre) }?.index
}

private fun to12Hour(hour24: Int): Int {
    val h = hour24 % 12
    return if (h == 0) 12 else h
}
