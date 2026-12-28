package com.focusharbor.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.focusharbor.R
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme

/** Language modes stored in `AppPreferences.language`. */
@Composable
fun LanguagePickerRouteScreen(
    selectedLanguage: String,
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
                    .testTag("language_picker_back"),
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
                text = stringResource(R.string.settings_language_picker_title),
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
                .padding(
                    start = metrics.screenHorizontalPadding,
                    end = metrics.screenHorizontalPadding,
                    top = 8.dp,
                    bottom = contentPadding.calculateBottomPadding(),
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsChoiceCard(
                title = stringResource(R.string.settings_lang_en),
                description = stringResource(R.string.settings_lang_en_desc),
                selected = selectedLanguage == "en",
                onClick = { onSelect("en") },
                testTag = "language_option_en",
                preview = { TextSwatchPreview(listOf("EN", "বা")) },
            )
            SettingsChoiceCard(
                title = stringResource(R.string.settings_lang_bn),
                description = stringResource(R.string.settings_lang_bn_desc),
                selected = selectedLanguage == "bn",
                onClick = { onSelect("bn") },
                testTag = "language_option_bn",
                preview = { TextSwatchPreview(listOf("বা", "EN")) },
            )
            SettingsChoiceCard(
                title = stringResource(R.string.settings_lang_system),
                description = stringResource(R.string.settings_lang_system_desc),
                selected = selectedLanguage == "system",
                onClick = { onSelect("system") },
                testTag = "language_option_system",
                preview = { TextSwatchPreview(listOf("EN", "বা")) },
            )
            Text(
                text = stringResource(R.string.settings_language_picker_description),
                style = typography.xs,
                color = colors.secondaryText,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
