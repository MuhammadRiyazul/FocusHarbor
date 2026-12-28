package com.focusharbor.service.accessibility

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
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
    val subtitle = notice.todayMinutes?.let { minutes ->
        stringResource(R.string.reflect_pause_overlay_sub, notice.appLabel, minutes)
    } ?: stringResource(R.string.reflect_pause_overlay_sub_plain)
    val messageText = PrototypeDefaults.localizeReflectPauseMessage(notice.message, notice.language)
    val closeLabel = stringResource(R.string.reflect_pause_overlay_close_cd)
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
                    if (!notice.bottomCard) {
                        Text(
                            text = "\u00D7",
                            style = typography.focusHubCardTitle,
                            color = colors.secondaryText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clickable(onClick = onContinue)
                                .semantics { contentDescription = closeLabel }
                                .testTag("reflect_pause_close"),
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
