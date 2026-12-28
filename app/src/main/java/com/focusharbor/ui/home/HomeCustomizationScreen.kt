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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import com.focusharbor.R
import com.focusharbor.data.repository.AppPreferencesRepository
import com.focusharbor.data.repository.DashboardGreetingState
import com.focusharbor.data.repository.PrototypeDefaults
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.serialization.decodeFromString

fun dashboardGreetingFromJson(raw: String?): DashboardGreetingState {
    val decoded = runCatching {
        PrototypeDefaults.json.decodeFromString<DashboardGreetingState>(raw.orEmpty())
    }.getOrElse { PrototypeDefaults.defaultDashboardGreetingState() }
    return DashboardGreetingState(
        line = decoded.line.trim().take(MAX_GREETING_LINE_LENGTH),
        name = decoded.name.trim().take(MAX_GREETING_NAME_LENGTH),
    )
}

internal fun homeGreetingTimeResource(hour: Int): Int = when (hour) {
    in 5..11 -> R.string.qa_time_greeting_morning
    in 12..16 -> R.string.qa_time_greeting_afternoon
    in 17..20 -> R.string.qa_time_greeting_evening
    else -> R.string.qa_time_greeting_night
}

internal fun formatHomeGreetingDate(date: LocalDate, language: String): String {
    val isBengali = language == "bn"
    val locale = if (isBengali) Locale.forLanguageTag("bn-BD") else Locale.US
    val pattern = if (isBengali) "EEEE, d MMMM" else "EEEE, MMMM d"
    val localizedDate = DateTimeFormatter.ofPattern(pattern, locale).format(date)
    if (!isBengali) return localizedDate

    return buildString(localizedDate.length) {
        localizedDate.forEach { character ->
            append(if (character in '0'..'9') BENGALI_DIGITS[character - '0'] else character)
        }
    }
}

@Composable
fun HomeGreetingCard(
    greeting: DashboardGreetingState,
    language: String,
    currentTimeMillis: Long,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val metrics = FocusHarborTheme.metrics
    val currentDateTime = remember(currentTimeMillis) {
        Instant.ofEpochMilli(currentTimeMillis).atZone(ZoneId.systemDefault())
    }
    val locale = remember(language) {
        if (language == "bn") Locale.forLanguageTag("bn-BD") else Locale.US
    }
    val timeOfDay = stringResource(homeGreetingTimeResource(currentDateTime.hour)).uppercase(locale)
    val date = remember(currentDateTime.toLocalDate(), language) {
        formatHomeGreetingDate(currentDateTime.toLocalDate(), language)
    }
    val line = greeting.line.ifBlank { stringResource(R.string.qa_greeting_default_line) }
    val name = greeting.name.ifBlank { stringResource(R.string.qa_greeting_default_name) }
    val personalizedGreeting = "$line $name"

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(metrics.cardCornerRadius),
        color = colors.glass,
        border = BorderStroke(1.dp, colors.glassBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 88.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = timeOfDay,
                style = typography.tinyLabel.copy(fontSize = 11.sp, letterSpacing = 1.sp),
                color = colors.forestText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = personalizedGreeting,
                style = typography.h2.copy(fontSize = 19.sp, lineHeight = 23.sp),
                color = colors.primaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = date,
                style = typography.sub.copy(fontSize = 12.sp),
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun HomeCustomizationScreen(
    dashboardCardOrder: String,
    dashboardTopCard: String,
    dashboardGreetingJson: String,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onSaveDashboardHeader: (String, DashboardGreetingState) -> Unit,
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
    // Keep editor state local after initialization: Room echoes each write asynchronously, and a
    // remember key tied to that echo could replace a newer keystroke or drag with an older save.
    var currentOrder by remember { mutableStateOf(initialOrder) }
    var topCard by remember {
        mutableStateOf(if (dashboardTopCard == "greet") "greet" else "hero")
    }
    var greeting by remember {
        mutableStateOf(dashboardGreetingFromJson(dashboardGreetingJson))
    }

    fun saveGreeting(next: DashboardGreetingState) {
        val safeGreeting = DashboardGreetingState(
            line = next.line.take(MAX_GREETING_LINE_LENGTH),
            name = next.name.take(MAX_GREETING_NAME_LENGTH),
        )
        greeting = safeGreeting
        onSaveDashboardHeader(topCard, safeGreeting)
    }

    fun swapDashboardCard() {
        topCard = if (topCard == "hero") "greet" else "hero"
        onSaveDashboardHeader(topCard, greeting)
    }

    fun resetHomeCustomization() {
        topCard = PrototypeDefaults.DASHBOARD_TOP_CARD
        greeting = PrototypeDefaults.defaultDashboardGreetingState()
        currentOrder = PrototypeDefaults.QA_DEFAULT
        onSaveDashboardHeader(topCard, greeting)
        onUpdateOrder(currentOrder)
    }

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

    val horizontalPadding = FocusHarborTheme.metrics.screenHorizontalPadding
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            // The list scrolls behind the floating navbar; the bottom space is added inside the list.
            .padding(
                start = horizontalPadding,
                end = horizontalPadding,
                top = contentPadding.calculateTopPadding(),
            )
            .padding(top = 4.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .clickable(onClick = onBack)
                    .testTag("home_customize_back"),
                shape = RoundedCornerShape(11.dp),
                color = colors.background.copy(alpha = 0.06f),
                border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.8f)),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    FocusHarborIcon(
                        FocusHarborIcons.ACTION_BACK,
                        stringResource(R.string.setup_back),
                        size = 20.dp,
                        tint = colors.primaryText,
                    )
                }
            }
            Text(
                text = stringResource(R.string.qa_customize_title),
                style = typography.h2.copy(fontSize = 18.sp, lineHeight = 22.sp),
                color = colors.primaryText,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 3.dp),
            )
            Text(
                text = stringResource(R.string.qa_reset),
                style = typography.sm.copy(fontWeight = FontWeight.SemiBold),
                color = colors.forestText,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = ::resetHomeCustomization)
                    .padding(horizontal = 7.dp, vertical = 9.dp)
                    .testTag("home_customize_reset"),
            )
        }

        Spacer(Modifier.height(14.dp))
        HomeCustomizationSectionLabel(R.string.qa_dashboard_card_section)
        Spacer(Modifier.height(8.dp))
        DashboardCardPicker(
            selectedCard = topCard,
            onSwap = ::swapDashboardCard,
        )

        Spacer(Modifier.height(18.dp))
        HomeCustomizationSectionLabel(R.string.qa_greeting_section)
        Spacer(Modifier.height(8.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = colors.surface,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HomeGreetingInput(
                    value = greeting.line,
                    placeholder = stringResource(R.string.qa_greeting_line_hint),
                    maxLength = MAX_GREETING_LINE_LENGTH,
                    testTag = "home_greeting_line",
                    onValueChange = { saveGreeting(greeting.copy(line = it)) },
                )
                HomeGreetingInput(
                    value = greeting.name,
                    placeholder = stringResource(R.string.qa_greeting_name_hint),
                    maxLength = MAX_GREETING_NAME_LENGTH,
                    testTag = "home_greeting_name",
                    onValueChange = { saveGreeting(greeting.copy(name = it)) },
                )
                Text(
                    text = stringResource(R.string.qa_greeting_helper),
                    style = typography.sub.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
                    color = colors.secondaryText,
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomeCustomizationSectionLabel(R.string.qa_quick_access_order)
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
        Text(
            text = stringResource(R.string.qa_quick_access_note),
            style = typography.sub.copy(fontSize = 11.5.sp),
            color = colors.secondaryText,
            modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp),
        )
        Spacer(Modifier.height(8.dp))
        Spacer(Modifier.height(contentPadding.calculateBottomPadding()))
    }
}

@Composable
private fun HomeCustomizationSectionLabel(resourceId: Int) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Text(
        text = stringResource(resourceId),
        style = typography.tinyLabel,
        color = colors.secondaryText,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun DashboardCardPicker(
    selectedCard: String,
    onSwap: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val isGreeting = selectedCard == "greet"
    val title = stringResource(if (isGreeting) R.string.qa_dashboard_greeting_title else R.string.qa_dashboard_hero_title)
    val description = stringResource(if (isGreeting) R.string.qa_dashboard_greeting_description else R.string.qa_dashboard_hero_description)
    val actionLabel = stringResource(R.string.qa_dashboard_swap)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.primarySage.copy(alpha = 0.24f)),
                contentAlignment = Alignment.Center,
            ) {
                FocusHarborIcon(
                    FocusHarborIcons.REPORTS,
                    null,
                    size = 21.dp,
                    tint = colors.forestText,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = typography.focusHubCardTitle.copy(fontSize = 13.5.sp, lineHeight = 17.sp),
                    color = colors.primaryText,
                )
                Text(
                    text = description,
                    style = typography.focusHubDesc.copy(fontSize = 11.5.sp),
                    color = colors.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(13.dp))
                    .clickable(onClick = onSwap)
                    .testTag("home_dashboard_card_swap"),
                shape = RoundedCornerShape(13.dp),
                color = colors.primarySage.copy(alpha = 0.19f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FocusHarborIcon(
                        FocusHarborIcons.ACTION_RECHECK,
                        null,
                        size = 18.dp,
                        tint = colors.forestText,
                    )
                    Text(
                        text = actionLabel,
                        style = typography.chip.copy(fontSize = 11.5.sp),
                        color = colors.forestText,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeGreetingInput(
    value: String,
    placeholder: String,
    maxLength: Int,
    testTag: String,
    onValueChange: (String) -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    Surface(
        modifier = Modifier.fillMaxWidth(0.64f).testTag(testTag),
        shape = RoundedCornerShape(15.dp),
        color = colors.background.copy(alpha = 0.24f),
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f)),
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp)) {
            BasicTextField(
                value = value,
                onValueChange = { onValueChange(it.take(maxLength)) },
                singleLine = true,
                textStyle = typography.sm.copy(color = colors.primaryText, fontSize = 13.sp),
                cursorBrush = SolidColor(colors.primarySage),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { innerTextField ->
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = typography.sm.copy(fontSize = 13.sp),
                            color = colors.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                },
            )
        }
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

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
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
        Text(
            text = title,
            style = typography.focusHubCardTitle.copy(fontSize = 13.5.sp, lineHeight = 17.sp),
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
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

private const val MAX_GREETING_LINE_LENGTH = 80
private const val MAX_GREETING_NAME_LENGTH = 36
private const val BENGALI_DIGITS = "০১২৩৪৫৬৭৮৯"
