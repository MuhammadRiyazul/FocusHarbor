package com.focusharbor.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.focusharbor.R
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme

@Composable
fun AppearancePickerRouteScreen(
    selectedTheme: String,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val typography = FocusHarborTheme.typography
    val metrics = FocusHarborTheme.metrics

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
                    .testTag("appearance_picker_back"),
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
                text = stringResource(R.string.settings_appearance_picker_title),
                style = typography.h3,
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = metrics.screenHorizontalPadding,
                    end = metrics.screenHorizontalPadding,
                    top = 8.dp,
                    bottom = contentPadding.calculateBottomPadding(),
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsChoiceCard(
                title = stringResource(R.string.settings_theme_light),
                description = stringResource(R.string.settings_theme_light_desc),
                selected = selectedTheme == "light",
                onClick = { onSelect("light") },
                testTag = "appearance_option_light",
                preview = { ColorSwatchPreview(listOf(Color(0xFFF5F3E9), Color(0xFF78947B))) },
            )
            SettingsChoiceCard(
                title = stringResource(R.string.settings_theme_dark),
                description = stringResource(R.string.settings_theme_dark_desc),
                selected = selectedTheme == "dark",
                onClick = { onSelect("dark") },
                testTag = "appearance_option_dark",
                preview = { ColorSwatchPreview(listOf(Color(0xFF1B2B21), Color(0xFF26392C), Color(0xFFA6B99D))) },
            )
            SettingsChoiceCard(
                title = stringResource(R.string.settings_theme_system),
                description = stringResource(R.string.settings_theme_system_desc),
                selected = selectedTheme == "system",
                onClick = { onSelect("system") },
                testTag = "appearance_option_system",
                preview = { ColorSwatchPreview(listOf(Color(0xFFF5F3E9), Color(0xFF1B2B21))) },
            )
            SettingsChoiceCard(
                title = stringResource(R.string.settings_theme_dracula),
                description = stringResource(R.string.settings_theme_dracula_desc),
                selected = selectedTheme == "dracula",
                onClick = { onSelect("dracula") },
                testTag = "appearance_option_dracula",
                preview = { ColorSwatchPreview(listOf(Color(0xFF282A36), Color(0xFF44475A), Color(0xFFBD93F9))) },
            )
            SettingsChoiceCard(
                title = stringResource(R.string.settings_theme_mocha_light),
                description = stringResource(R.string.settings_theme_mocha_light_desc),
                selected = selectedTheme == "mocha_light",
                onClick = { onSelect("mocha_light") },
                testTag = "appearance_option_mocha_light",
                preview = { ColorSwatchPreview(listOf(Color(0xFFF4D9A0), Color(0xFF5B4632), Color(0xFFC8792C))) },
            )
            SettingsChoiceCard(
                title = stringResource(R.string.settings_theme_mocha_dark),
                description = stringResource(R.string.settings_theme_mocha_dark_desc),
                selected = selectedTheme == "mocha_dark",
                onClick = { onSelect("mocha_dark") },
                testTag = "appearance_option_mocha_dark",
                preview = { ColorSwatchPreview(listOf(Color(0xFF5B4632), Color(0xFF4A3926), Color(0xFFC8792C))) },
            )
            Text(
                text = stringResource(R.string.settings_appearance_picker_description),
                style = typography.xs,
                color = colors.secondaryText,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
