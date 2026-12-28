package com.focusharbor.ui.focushub

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.focusharbor.data.db.entity.AppPreferencesEntity
import com.focusharbor.data.repository.AppPreferencesRepository
import com.focusharbor.data.repository.FocusToolsPolicy
import com.focusharbor.data.repository.HubLayoutState
import com.focusharbor.data.repository.PrototypeDefaults
import com.focusharbor.platform.AccessibilityGateState
import com.focusharbor.platform.ProtectionEnvironmentStatus
import com.focusharbor.ui.components.AccessibilityRevokedBanner
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme
import kotlinx.coroutines.delay
import kotlinx.serialization.decodeFromString

private data class FocusHubCardSpec(
    val id: String,
    val title: Int,
    val description: Int,
    val icon: String,
)

private data class FocusHubCardStatus(
    val label: String,
    val active: Boolean,
)

private val FOCUS_HUB_CARDS = listOf(
    FocusHubCardSpec("profiles", R.string.qa_schedule_title, R.string.focus_hub_profiles_desc, FocusHarborIcons.FOCUS_PROFILE),
    FocusHubCardSpec("strict", R.string.focus_hub_strict_title, R.string.focus_hub_strict_desc, FocusHarborIcons.STRICT_FOCUS),
    FocusHubCardSpec("calm", R.string.focus_hub_calm_title, R.string.focus_hub_calm_desc, FocusHarborIcons.CALM_SPACE),
    FocusHubCardSpec("lockphone", R.string.focus_hub_lockphone_title, R.string.focus_hub_lockphone_desc, FocusHarborIcons.LOCK_MY_PHONE),
    FocusHubCardSpec("study", R.string.focus_hub_study_title, R.string.focus_hub_study_desc, FocusHarborIcons.STUDY_MODE),
    FocusHubCardSpec("clock", R.string.qa_clock_title, R.string.focus_hub_clock_desc, FocusHarborIcons.CLOCK),
    FocusHubCardSpec("keepmeout", R.string.focus_hub_keepmeout_title, R.string.focus_hub_keepmeout_desc, FocusHarborIcons.KEEP_ME_OUT),
    FocusHubCardSpec("honesty", R.string.focus_hub_honesty_title, R.string.focus_hub_honesty_desc, FocusHarborIcons.HONESTY_REMINDER),
    FocusHubCardSpec("reflectpause", R.string.focus_hub_reflectpause_title, R.string.focus_hub_reflectpause_desc, FocusHarborIcons.STUDY_PAUSE),
    FocusHubCardSpec("mindful", R.string.focus_hub_mindful_title, R.string.focus_hub_mindful_desc, FocusHarborIcons.MINDFUL_SCROLL),
    FocusHubCardSpec("appblocker", R.string.qa_appblocker_title, R.string.focus_hub_appblocker_desc, FocusHarborIcons.APP_BLOCKER),
    FocusHubCardSpec("quickfix", R.string.focus_hub_quickfix_title, R.string.focus_hub_quickfix_desc, FocusHarborIcons.QUICK_FIX),
)

private val FOCUS_HUB_CARDS_BY_ID = FOCUS_HUB_CARDS.associateBy(FocusHubCardSpec::id)

fun focusHubLayoutFromJson(raw: String?): HubLayoutState {
    val decoded = runCatching {
        PrototypeDefaults.json.decodeFromString<HubLayoutState>(raw.orEmpty())
    }.getOrNull()
    return AppPreferencesRepository.normaliseHubLayout(decoded)
}

@Composable
fun FocusHubScreen(
    preferences: AppPreferencesEntity,
    layout: HubLayoutState,
    environment: ProtectionEnvironmentStatus,
    contentPadding: androidx.compose.foundation.layout.PaddingValues,
    customizing: Boolean,
    onBack: (() -> Unit)? = null,
    onOpenCustomization: () -> Unit = {},
    onUpdateLayout: (HubLayoutState) -> Unit,
    onFeatureClick: (String) -> Unit,
    onFixAccessibility: (AccessibilityGateState) -> Unit,
    onShowMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var currentLayout by remember(layout) { mutableStateOf(layout) }
    val mainLimitMessage = stringResource(R.string.focus_hub_main_limit)
    val emptyMainMessage = stringResource(R.string.focus_hub_empty_main)

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val lockState = remember(preferences.lockphoneJson) { FocusToolsPolicy.parseLockPhone(preferences.lockphoneJson) }
    val honestyState = remember(preferences.honestyReminderJson) { FocusToolsPolicy.parseHonestyReminder(preferences.honestyReminderJson) }
    val reflectState = remember(preferences.reflectPauseJson) { FocusToolsPolicy.parseReflectPause(preferences.reflectPauseJson) }
    val activeKeepMeOut = remember(preferences.keepMeOutJson, nowMillis / 60_000L) {
        FocusToolsPolicy.parseKeepMeOut(preferences.keepMeOutJson).count { it.startedAt <= nowMillis && nowMillis < it.until }
    }
    val lockActive = FocusToolsPolicy.isLockPhoneActive(lockState, nowMillis)

    val cardStatuses = mapOf(
        "strict" to FocusHubCardStatus(
            label = stringResource(if (preferences.strictFocusDefault) R.string.focus_tools_mode_on else R.string.focus_tools_mode_off),
            active = preferences.strictFocusDefault,
        ),
        "lockphone" to FocusHubCardStatus(
            label = stringResource(if (lockActive) R.string.focus_tools_mode_on else R.string.focus_tools_mode_off),
            active = lockActive,
        ),
        "keepmeout" to FocusHubCardStatus(
            label = stringResource(if (activeKeepMeOut > 0) R.string.focus_tools_mode_on else R.string.focus_hub_none),
            active = activeKeepMeOut > 0,
        ),
        "honesty" to FocusHubCardStatus(
            label = stringResource(if (honestyState.on) R.string.focus_tools_mode_on else R.string.focus_tools_mode_off),
            active = honestyState.on,
        ),
        "reflectpause" to FocusHubCardStatus(
            label = stringResource(if (reflectState.on) R.string.focus_tools_mode_on else R.string.focus_tools_mode_off),
            active = reflectState.on,
        ),
        "mindful" to FocusHubCardStatus(
            label = stringResource(if (preferences.scrollDelayEnabled) R.string.focus_tools_mode_on else R.string.focus_tools_mode_off),
            active = preferences.scrollDelayEnabled,
        ),
    )

    val orderedMainCards = currentLayout.order.mapNotNull { id ->
        FOCUS_HUB_CARDS_BY_ID[id]?.takeIf { id in currentLayout.main }
    }
    val orderedMoreCards = currentLayout.order.mapNotNull { id ->
        FOCUS_HUB_CARDS_BY_ID[id]?.takeIf { id !in currentLayout.main }
    }

    fun updateMainMembership(id: String, addToMain: Boolean) {
        val isCurrentlyMain = id in currentLayout.main
        if (isCurrentlyMain == addToMain) return
        if (addToMain && currentLayout.main.size >= MAX_MAIN_HUB_CARDS) {
            onShowMessage(mainLimitMessage)
            return
        }
        val nextMain = if (addToMain) currentLayout.main + id else currentLayout.main - id
        val nextLayout = currentLayout.copy(main = nextMain)
        currentLayout = nextLayout
        onUpdateLayout(nextLayout)
    }

    val moveCardByDrag: (String, Int) -> Boolean = { id, direction ->
        val from = currentLayout.order.indexOf(id)
        val to = from + direction
        if (from < 0 || to !in currentLayout.order.indices) {
            false
        } else {
            val nextOrder = currentLayout.order.toMutableList().apply {
                add(to, removeAt(from))
            }
            val nextLayout = currentLayout.copy(order = nextOrder)
            currentLayout = nextLayout
            onUpdateLayout(nextLayout)
            true
        }
    }

    val horizontalPadding = FocusHarborTheme.metrics.screenHorizontalPadding
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(
                start = horizontalPadding,
                end = horizontalPadding,
                top = contentPadding.calculateTopPadding(),
                // Customize: the list scrolls behind the floating navbar; the bottom space is added inside the list.
                bottom = if (customizing) 0.dp else contentPadding.calculateBottomPadding(),
            )
            .padding(top = if (customizing) 4.dp else 12.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        if (customizing) {
            Box(modifier = Modifier.fillMaxWidth().height(42.dp)) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.align(Alignment.CenterStart).size(38.dp).testTag("focus_hub_customize_back"),
                    ) {
                        FocusHarborIcon(
                            FocusHarborIcons.ACTION_BACK,
                            stringResource(R.string.setup_back),
                            size = 20.dp,
                            tint = colors.primaryText,
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.focus_hub_customize_title),
                    style = typography.h2,
                    color = colors.primaryText,
                    modifier = Modifier.align(Alignment.Center),
                )
                Text(
                    text = stringResource(R.string.focus_hub_reset),
                    style = typography.sm.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.forestText,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            val resetLayout = PrototypeDefaults.defaultHubLayoutState()
                            currentLayout = resetLayout
                            onUpdateLayout(resetLayout)
                        }
                        .padding(horizontal = 8.dp, vertical = 9.dp)
                        .testTag("focus_hub_reset_button"),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.focus_hub_card_order),
                    style = typography.tinyLabel,
                    color = colors.secondaryText,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.focus_hub_card_count, currentLayout.order.size, FOCUS_HUB_CARDS.size),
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
                    currentLayout.order.forEachIndexed { index, id ->
                        val card = FOCUS_HUB_CARDS_BY_ID[id] ?: return@forEachIndexed
                        val isMain = id in currentLayout.main
                        FocusHubCustomizeRow(
                            card = card,
                            isMain = isMain,
                            onMoveCategory = { updateMainMembership(id, !isMain) },
                            onMoveByDrag = moveCardByDrag,
                        )
                        if (index < currentLayout.order.lastIndex) {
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
        } else {
            Text(
                text = stringResource(R.string.screen_focus_hub),
                style = typography.h2,
                color = colors.primaryText,
            )
            Spacer(Modifier.height(22.dp))
            AccessibilityRevokedBanner(environment = environment, onFixAction = onFixAccessibility)
            Spacer(Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.focus_hub_focus_tools_section),
                style = typography.h3.copy(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
                color = colors.primaryText,
            )
            Spacer(Modifier.height(8.dp))
            if (orderedMainCards.isEmpty()) {
                Text(
                    text = emptyMainMessage,
                    style = typography.sub,
                    color = colors.secondaryText,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                FocusHubCardGrid(
                    cards = orderedMainCards,
                    statuses = cardStatuses,
                    onCardClick = { id -> onFeatureClick(if (id == "strict") "study" else id) },
                )
            }

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.focus_more_tools),
                    style = typography.h3.copy(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
                    color = colors.primaryText,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenCustomization)
                        .testTag("focus_hub_customize_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    FocusHarborIcon(
                        FocusHarborIcons.SETTINGS_CUSTOMIZE_HUB,
                        stringResource(R.string.qa_customize),
                        size = 18.dp,
                        tint = colors.primaryText,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            FocusHubCardGrid(
                cards = orderedMoreCards,
                statuses = cardStatuses,
                onCardClick = onFeatureClick,
            )
            Spacer(Modifier.height(8.dp))
        }
        if (customizing) {
            Spacer(Modifier.height(contentPadding.calculateBottomPadding()))
        }
    }
}

@Composable
private fun FocusHubCardGrid(
    cards: List<FocusHubCardSpec>,
    statuses: Map<String, FocusHubCardStatus>,
    onCardClick: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        cards.chunked(2).forEach { rowCards ->
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowCards.forEach { card ->
                    FocusHubTile(
                        card = card,
                        status = statuses[card.id],
                        onClick = { onCardClick(card.id) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .defaultMinSize(minHeight = 142.dp),
                    )
                }
                if (rowCards.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FocusHubTile(
    card: FocusHubCardSpec,
    status: FocusHubCardStatus?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val title = stringResource(card.title)
    val description = stringResource(card.description)
    val shape = RoundedCornerShape(22.dp)

    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("focus_hub_tile_${card.id}"),
        shape = shape,
        color = colors.surface,
    ) {
        Column(
            modifier = Modifier.fillMaxHeight().padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.primarySage.copy(alpha = 0.24f)),
                    contentAlignment = Alignment.Center,
                ) {
                    FocusHarborIcon(card.icon, null, size = 20.dp, tint = colors.forestText)
                }
                Spacer(Modifier.weight(1f))
                if (status != null) {
                    FocusHubStatusChip(status = status)
                }
            }
            Text(
                text = title,
                style = typography.focusHubCardTitle.copy(fontSize = 13.5.sp, lineHeight = 17.sp),
                color = colors.primaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                minLines = 1,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = description,
                style = typography.focusHubDesc.copy(fontSize = 11.5.sp, lineHeight = 14.5.sp),
                color = colors.secondaryText,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FocusHubStatusChip(status: FocusHubCardStatus) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (status.active) colors.primarySage.copy(alpha = 0.22f) else colors.background.copy(alpha = 0.66f),
    ) {
        Text(
            text = if (status.active) "✓ ${status.label}" else "○ ${status.label}",
            style = typography.tinyLabel.copy(fontSize = 9.5.sp, letterSpacing = 0.sp, lineHeight = 12.sp),
            color = if (status.active) colors.forestText else colors.secondaryText,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun FocusHubCustomizeRow(
    card: FocusHubCardSpec,
    isMain: Boolean,
    onMoveCategory: () -> Unit,
    onMoveByDrag: (String, Int) -> Boolean,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val title = stringResource(card.title)
    val category = stringResource(if (isMain) R.string.focus_hub_focus_tools_section else R.string.focus_more_tools)
    val moveLabel = stringResource(if (isMain) R.string.focus_hub_move_to_more else R.string.focus_hub_move_to_focus_tools)

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        FocusHubDragHandle(cardId = card.id, onMove = onMoveByDrag)
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.primarySage.copy(alpha = 0.24f)),
            contentAlignment = Alignment.Center,
        ) {
            FocusHarborIcon(card.icon, null, size = 20.dp, tint = colors.forestText)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = typography.focusHubCardTitle.copy(fontSize = 13.sp, lineHeight = 16.sp),
                color = colors.primaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = category,
                style = typography.focusHubDesc.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Surface(
            modifier = Modifier
                .clip(RoundedCornerShape(13.dp))
                .clickable(onClick = onMoveCategory)
                .testTag("focus_hub_move_category_${card.id}"),
            shape = RoundedCornerShape(13.dp),
            color = colors.primarySage.copy(alpha = 0.19f),
        ) {
            Text(
                text = moveLabel,
                style = typography.chip.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = colors.forestText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun FocusHubDragHandle(
    cardId: String,
    onMove: (String, Int) -> Boolean,
) {
    val colors = FocusHarborTheme.colors
    val dragLabel = stringResource(R.string.focus_hub_drag_handle)
    val density = LocalDensity.current
    val swapThresholdPx = with(density) { 72.dp.toPx() }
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

private const val MAX_MAIN_HUB_CARDS = 4
