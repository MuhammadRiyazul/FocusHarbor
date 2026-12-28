package com.focusharbor.service.accessibility

import kotlinx.coroutines.delay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.focusharbor.R
import com.focusharbor.data.repository.PrototypeDefaults
import com.focusharbor.ui.theme.FocusHarborTheme

/** One Reflect Pause reminder to show over a picked app. Not a blocking action. */
data class ReflectPauseNotice(
    val packageName: String,
    val appLabel: String,
    val message: String,
    val minutes: Int,
    val bottomCard: Boolean,
    /** App language setting ("en", "bn" or "system"). Used to show the preset in the right language. */
    val language: String = "en",
    /** Minutes used in this app today. Null when usage access is off. */
    val todayMinutes: Int? = null,
)

/**
 * Reflect Pause reminder. Card style sits at the bottom with Stop and Continue buttons.
 * Banner style sits at the top with a close mark. Nothing is blocked either way.
 */
@Composable
fun ReflectPauseOverlayScreen(
    notice: ReflectPauseNotice,
    onStop: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val autoDismissContinue by rememberUpdatedState(onContinue)
    // The reminder closes on its own after a few seconds. The timer keeps running and shows the next one.
    LaunchedEffect(notice) {
        delay(REFLECT_PAUSE_AUTO_DISMISS_MS)
        autoDismissContinue()
    }
    val subtitle = notice.todayMinutes?.let { minutes ->
        stringResource(R.string.reflect_pause_overlay_sub, notice.appLabel, minutes)
    } ?: stringResource(R.string.reflect_pause_overlay_sub_plain)
    val messageText = PrototypeDefaults.localizeReflectPauseMessage(notice.message, notice.language)
    // Any swipe (left, right, up or down) on the card or banner dismisses it.
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 48.dp.toPx() }
    val currentOnContinue by rememberUpdatedState(onContinue)
    var dragTotal by remember { mutableStateOf(Offset.Zero) }
    val shape = RoundedCornerShape(if (notice.bottomCard) 22.dp else 18.dp)
    val edgePadding = if (notice.bottomCard) Modifier.navigationBarsPadding() else Modifier.statusBarsPadding()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(edgePadding)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = if (notice.bottomCard) Alignment.BottomCenter else Alignment.TopCenter,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .shadow(10.dp, shape)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { dragTotal = Offset.Zero },
                        onDrag = { _, amount -> dragTotal += amount },
                        onDragEnd = {
                            if (dragTotal.getDistance() > swipeThresholdPx) currentOnContinue()
                            dragTotal = Offset.Zero
                        },
                        onDragCancel = { dragTotal = Offset.Zero },
                    )
                }
                .testTag("reflect_pause_overlay"),
            shape = shape,
            color = colors.elevatedSurface,
            border = BorderStroke(1.dp, colors.outline),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // The reminder comes from Focus Harbor, so the card carries its own icon and name.
                    Image(
                        painter = painterResource(id = R.drawable.ic_focus_harbor_logo_128),
                        contentDescription = null,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = typography.focusHubCardTitle,
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = subtitle,
                            style = typography.focusHubDesc,
                            color = colors.secondaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Text(
                    text = messageText,
                    style = typography.focusHubCardTitle,
                    color = colors.primaryText,
                )

                if (notice.bottomCard) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onStop,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reflect_pause_stop"),
                        ) {
                            Text(stringResource(R.string.reflect_pause_overlay_stop))
                        }
                        Button(
                            onClick = onContinue,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reflect_pause_continue"),
                        ) {
                            Text(stringResource(R.string.reflect_pause_overlay_continue))
                        }
                    }
                }
            }
        }
    }
}

/** How long a Reflect Pause reminder stays on screen before it closes by itself. */
private const val REFLECT_PAUSE_AUTO_DISMISS_MS = 5_000L
