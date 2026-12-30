package com.focusharbor.ui.wave

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.focusharbor.R
import com.focusharbor.service.media.WavePlaybackKind
import com.focusharbor.service.media.WavePlaybackState
import com.focusharbor.ui.theme.FocusHarborIcon
import com.focusharbor.ui.theme.FocusHarborIcons
import com.focusharbor.ui.theme.FocusHarborTheme

/** Persistent Wave transport shared by the Wave and Home tabs. */
@Composable
internal fun WaveMiniPlayerBar(
    state: WavePlaybackState,
    onPlayPause: () -> Unit,
    onShuffle: () -> Unit,
    onClear: () -> Unit,
    onOpenMixer: () -> Unit,
    mixerOpen: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = FocusHarborTheme.colors
    val hasAmbientMix = state.layers.isNotEmpty()
    val displayTitle = if (hasAmbientMix) {
        state.ambientTitle.ifBlank { WaveCatalog.titleForLayers(state.layers) }
    } else {
        state.title
    }
    val title = displayTitle.ifBlank { stringResource(R.string.wave_idle_title) }
    val rawSubtitle = if (hasAmbientMix) {
        listOfNotNull(
            if (state.layers.size == 1) stringResource(R.string.wave_one_sound)
            else stringResource(R.string.wave_many_sounds, state.layers.size),
            stringResource(if (state.ambientIsPlaying) R.string.wave_status_playing else R.string.wave_status_paused),
            when (state.kind) {
                WavePlaybackKind.QURAN -> stringResource(R.string.wave_state_quran)
                WavePlaybackKind.MY_AUDIO -> stringResource(R.string.wave_my_audio)
                else -> null
            },
        ).joinToString(" · ")
    } else {
        when (state.kind) {
            WavePlaybackKind.NONE -> stringResource(R.string.wave_idle_hint)
            WavePlaybackKind.AMBIENT -> if (state.layers.size == 1) {
                stringResource(R.string.wave_one_sound)
            } else {
                stringResource(R.string.wave_many_sounds, state.layers.size)
            }
            WavePlaybackKind.QURAN -> stringResource(R.string.wave_quran_stream_label)
            WavePlaybackKind.MY_AUDIO -> stringResource(R.string.wave_my_audio_local_label)
        }
    }
    val subtitle = when {
        state.error -> stringResource(R.string.wave_playback_error)
        !hasAmbientMix && state.kind != WavePlaybackKind.NONE && !state.isPlaying ->
            "$rawSubtitle · ${stringResource(R.string.wave_status_paused)}"
        else -> rawSubtitle
    }
    val artwork = if (hasAmbientMix) {
        WaveArtworks.forPreset(state.ambientTitle.ifBlank { displayTitle })
    } else {
        WaveArtworks.forState(state)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = FocusHarborTheme.metrics.bottomNavHorizontalMargin)
            .height(44.dp),
        shape = RoundedCornerShape(13.dp),
        color = if (colors.isDark) colors.glass else colors.elevatedSurface.copy(alpha = 0.95f),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (colors.isDark) colors.glassBorder else colors.outline),
        shadowElevation = 7.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(9.dp))
                    .clickable(onClick = onOpenMixer),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(modifier = Modifier.size(30.dp)) {
                    Image(
                        painter = painterResource(artwork),
                        contentDescription = null,
                        modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    if (state.kind == WavePlaybackKind.QURAN || state.kind == WavePlaybackKind.MY_AUDIO) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 4.dp, y = (-5).dp)
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (state.isPlaying) colors.waveAccentGreen else colors.surface),
                            contentAlignment = Alignment.Center,
                        ) {
                            FocusHarborIcon(
                                if (state.kind == WavePlaybackKind.QURAN) FocusHarborIcons.WAVE_QURAN_BADGE else FocusHarborIcons.WAVE_MY_AUDIO_BADGE,
                                null,
                                size = 9.dp,
                                tint = if (state.isPlaying) Color.White else colors.secondaryText,
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 1.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            title,
                            modifier = Modifier.weight(1f, fill = false),
                            style = FocusHarborTheme.typography.xs.copy(fontWeight = FontWeight.Bold),
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        FocusHarborIcon(
                            if (mixerOpen) "chevron-up" else "chevron-down",
                            contentDescription = stringResource(if (mixerOpen) R.string.wave_close else R.string.wave_mixer),
                            modifier = Modifier.size(14.dp),
                            size = 14.dp,
                            tint = colors.forestText,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (hasAmbientMix) {
                            FocusHarborIcon(
                                FocusHarborIcons.NAV_WAVE,
                                contentDescription = null,
                                size = 11.dp,
                                tint = colors.forestText,
                            )
                        }
                        Text(
                            subtitle,
                            style = FocusHarborTheme.typography.desc.copy(fontWeight = FontWeight.Medium),
                            color = if (state.error) colors.error else colors.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(27.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.waveAccentGreen)
                    .clickable(onClick = onPlayPause),
                contentAlignment = Alignment.Center,
            ) {
                FocusHarborIcon(
                    if (state.isPlaying) FocusHarborIcons.WAVE_PAUSE_FILLED else FocusHarborIcons.WAVE_PLAY_FILLED,
                    contentDescription = stringResource(if (state.isPlaying) R.string.wave_pause else R.string.wave_play),
                    size = 16.dp,
                    tint = Color.White,
                )
            }
            Box(
                modifier = Modifier
                    .size(25.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.primarySage.copy(alpha = 0.28f))
                    .border(1.dp, colors.outline.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                    .clickable(onClick = onShuffle),
                contentAlignment = Alignment.Center,
            ) {
                FocusHarborIcon(
                    FocusHarborIcons.WAVE_SHUFFLE,
                    contentDescription = stringResource(R.string.wave_shuffle),
                    size = 17.dp,
                    tint = colors.forestText,
                )
            }
            Box(
                modifier = Modifier
                    .size(25.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.primarySage.copy(alpha = if (state.kind == WavePlaybackKind.NONE) 0.14f else 0.28f))
                    .clickable(enabled = state.kind != WavePlaybackKind.NONE, onClick = onClear),
                contentAlignment = Alignment.Center,
            ) {
                FocusHarborIcon(
                    "stop",
                    contentDescription = stringResource(R.string.wave_clear_all),
                    size = 17.dp,
                    tint = if (state.kind == WavePlaybackKind.NONE) colors.outline else colors.forestText,
                )
            }
        }
    }
}
