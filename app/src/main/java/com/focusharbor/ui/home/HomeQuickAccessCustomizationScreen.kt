package com.focusharbor.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusharbor.R
import com.focusharbor.data.repository.AppPreferencesRepository
import com.focusharbor.data.repository.PrototypeDefaults
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme

@Composable
fun HomeQuickAccessCustomizationScreen(
    dashboardCardOrder: String,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onUpdateOrder: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val initialOrder = remember(dashboardCardOrder) {
        AppPreferencesRepository.normaliseDashboardOrder(
            dashboardCardOrder.split(',').map(String::trim).filter(String::isNotEmpty),
        )
    }
    var currentOrder by remember(initialOrder) { mutableStateOf(initialOrder) }

    val moveCardByDrag: (String, Int) -> Boolean = { id, direction ->
        val from = currentOrder.indexOf(id)
        val to = from + direction
        if (from < 0 || to !in currentOrder.indices) {
            false
        } else {
            val nextOrder = currentOrder.toMutableList().apply {
                add(to, removeAt(from))
            }
            currentOrder = nextOrder
            onUpdateOrder(nextOrder)
            true
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(contentPadding)
            .padding(top = 4.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(42.dp)) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.align(Alignment.CenterStart).size(38.dp).testTag("qa_customize_back"),
            ) {
                FocusHarborIcon(
                    FocusHarborIcons.ACTION_BACK,
                    stringResource(R.string.setup_back),
                    size = 20.dp,
                    tint = colors.primaryText,
                )
            }
            Text(
                text = stringResource(R.string.qa_customize_title),
                style = typography.h2,
                color = colors.primaryText,
                modifier = Modifier.align(Alignment.Center),
            )
            Text(
                text = stringResource(R.string.qa_reset),
                style = typography.sm.copy(fontWeight = FontWeight.SemiBold),
                color = colors.forestText,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        val resetOrder = PrototypeDefaults.QA_DEFAULT
                        currentOrder = resetOrder
                        onUpdateOrder(resetOrder)
                    }
                    .padding(horizontal = 8.dp, vertical = 9.dp)
                    .testTag("qa_customize_reset"),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.qa_card_order),
                style = typography.tinyLabel,
                color = colors.secondaryText,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.qa_card_count, currentOrder.size, QUICK_ACCESS_SPECS.size),
                style = typography.sub,
                color = colors.secondaryText,
            )
        }
        Spacer(Modifier.height(8.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = colors.surface,
        ) {
            Column {
                currentOrder.forEachIndexed { index, id ->
                    val card = QUICK_ACCESS_SPECS.getValue(id)
                    QuickAccessCustomizeRow(card = card, onMoveByDrag = moveCardByDrag)
                    if (index < currentOrder.lastIndex) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 50.dp, end = 12.dp)
                                .height(1.dp)
                                .background(colors.primaryText.copy(alpha = 0.045f)),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun QuickAccessCustomizeRow(
    card: QuickAccessCardSpec,
    onMoveByDrag: (String, Int) -> Boolean,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val title = stringResource(card.titleRes)
    val description = stringResource(card.descRes)

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        QuickAccessDragHandle(cardId = card.id, onMove = onMoveByDrag)
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.primarySage.copy(alpha = 0.24f)),
            contentAlignment = Alignment.Center,
        ) {
            FocusHarborIcon(card.iconKey, null, size = 20.dp, tint = colors.forestText)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = typography.focusHubCardTitle.copy(fontSize = 13.sp, lineHeight = 16.sp),
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = description,
                style = typography.focusHubDesc.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = colors.secondaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QuickAccessDragHandle(
    cardId: String,
    onMove: (String, Int) -> Boolean,
) {
    val colors = FocusHarborTheme.colors
    val dragLabel = stringResource(R.string.qa_drag_handle)
    val density = LocalDensity.current
    val swapThresholdPx = with(density) { 68.dp.toPx() }
    val latestOnMove by rememberUpdatedState(onMove)

    Canvas(
        modifier = Modifier
            .size(width = 22.dp, height = 38.dp)
            .semantics { contentDescription = dragLabel }
            .pointerInput(cardId, swapThresholdPx) {
                var accumulatedDrag = 0f
                detectDragGesturesAfterLongPress(
                    onDragStart = { accumulatedDrag = 0f },
                    onDragEnd = { accumulatedDrag = 0f },
                    onDragCancel = { accumulatedDrag = 0f },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        accumulatedDrag += dragAmount.y
                        while (accumulatedDrag >= swapThresholdPx) {
                            if (latestOnMove(cardId, 1)) {
                                accumulatedDrag -= swapThresholdPx
                            } else {
                                accumulatedDrag = 0f
                                break
                            }
                        }
                        while (accumulatedDrag <= -swapThresholdPx) {
                            if (latestOnMove(cardId, -1)) {
                                accumulatedDrag += swapThresholdPx
                            } else {
                                accumulatedDrag = 0f
                                break
                            }
                        }
                    },
                )
            },
    ) {
        val radius = 1.5.dp.toPx()
        val columnGap = 5.dp.toPx()
        val rowGap = 6.dp.toPx()
        val centerX = size.width / 2f
        val centerY = size.height / 2f
        for (row in 0..2) {
            for (column in 0..1) {
                drawCircle(
                    color = colors.secondaryText.copy(alpha = 0.76f),
                    radius = radius,
                    center = Offset(
                        x = centerX + (column - 0.5f) * columnGap,
                        y = centerY + (row - 1f) * rowGap,
                    ),
                )
            }
        }
    }
}
