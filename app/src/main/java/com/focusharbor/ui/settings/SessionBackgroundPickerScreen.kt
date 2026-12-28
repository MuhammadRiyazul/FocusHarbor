package com.focusharbor.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusharbor.R
import com.focusharbor.ui.study.SessionBackgroundOption
import com.focusharbor.ui.study.sessionBackgroundOption
import com.focusharbor.ui.study.sessionBackgroundOptions
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme

@Composable
fun SessionBackgroundPickerRouteScreen(
    selectedOptionNumber: Int,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val metrics = FocusHarborTheme.metrics
    val selectedOption = sessionBackgroundOption(selectedOptionNumber)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = metrics.screenHorizontalPadding, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, colors.outline, RoundedCornerShape(12.dp))
                    .clickable(onClick = onBack)
                    .testTag("session_background_picker_back"),
                contentAlignment = Alignment.Center,
            ) {
                FocusHarborIcon(
                    key = FocusHarborIcons.ACTION_BACK,
                    contentDescription = stringResource(R.string.setup_back),
                    size = 18.dp,
                    tint = colors.primaryText,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.settings_session_background_picker_title),
                    style = typography.h3,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.settings_session_background_picker_selected,
                        selectedOption.displayName,
                    ),
                    style = typography.xs,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Text(
            text = stringResource(R.string.settings_session_background_description),
            style = typography.xs,
            color = colors.secondaryText,
            modifier = Modifier.padding(
                start = metrics.screenHorizontalPadding,
                end = metrics.screenHorizontalPadding,
                bottom = 4.dp,
            ),
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(contentPadding)
                .selectableGroup(),
            contentPadding = PaddingValues(top = 10.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items = sessionBackgroundOptions, key = { it.number }) { option ->
                SessionBackgroundOptionCard(
                    option = option,
                    selected = option.number == selectedOption.number,
                    onSelect = { onSelect(option.number) },
                )
            }
        }
    }
}

@Composable
private fun SessionBackgroundOptionCard(
    option: SessionBackgroundOption,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val cardShape = RoundedCornerShape(16.dp)
    val imageShape = RoundedCornerShape(11.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onSelect,
            )
            .testTag("session_background_option_${option.number}"),
        shape = cardShape,
        color = if (selected) colors.primarySage.copy(alpha = 0.13f) else colors.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) colors.primarySage else colors.outline.copy(alpha = 0.7f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(7.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box {
                Image(
                    painter = painterResource(option.drawableRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .background(Color(0xFF203028))
                        .clip(imageShape),
                )
                if (selected) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(7.dp),
                        shape = RoundedCornerShape(999.dp),
                        color = colors.surface.copy(alpha = 0.94f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FocusHarborIcon(
                                key = FocusHarborIcons.ACTION_CHECK,
                                contentDescription = null,
                                size = 12.dp,
                                tint = colors.forestText,
                            )
                            Text(
                                text = stringResource(R.string.settings_session_background_selected),
                                style = typography.tinyLabel.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                                color = colors.forestText,
                            )
                        }
                    }
                }
            }
            Text(
                text = option.displayName,
                style = typography.xs.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) colors.forestText else colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 3.dp, vertical = 2.dp),
            )
        }
    }
}
