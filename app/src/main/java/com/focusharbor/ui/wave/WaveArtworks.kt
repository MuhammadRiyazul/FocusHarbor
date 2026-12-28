package com.focusharbor.ui.wave

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.focusharbor.R
import com.focusharbor.service.media.WavePlaybackKind
import com.focusharbor.service.media.WavePlaybackState

/** Local preset art copied from the approved Wave prototype artwork set. */
internal object WaveArtworks {
    @DrawableRes
    fun forPreset(name: String): Int = when (name) {
        "Deep Focus" -> R.drawable.wave_art_deep_focus
        "Rainy Café" -> R.drawable.wave_art_rainy_cafe
        "Late-night Coding" -> R.drawable.wave_art_late_night_coding
        "Monsoon Night" -> R.drawable.wave_art_monsoon_night
        "Thunderstorm" -> R.drawable.wave_art_thunderstorm
        "Forest Walk" -> R.drawable.wave_art_forest_walk
        "Beach" -> R.drawable.wave_art_beach
        "Cozy Cabin" -> R.drawable.wave_art_cozy_cabin
        "Study Hall" -> R.drawable.wave_art_study_hall
        "Night Train" -> R.drawable.wave_art_night_train
        "Garden Dawn" -> R.drawable.wave_art_garden_dawn
        "Riverside" -> R.drawable.wave_art_riverside
        "Rainy Window" -> R.drawable.wave_art_rainy_window
        else -> R.drawable.wave_art_default
    }

    @DrawableRes
    fun forState(state: WavePlaybackState): Int =
        presetForState(state)?.let { forPreset(it.name) } ?: R.drawable.wave_art_default

    private fun presetForState(state: WavePlaybackState): WaveCatalog.Preset? {
        val candidateName = when (state.kind) {
            WavePlaybackKind.AMBIENT -> state.title
            WavePlaybackKind.QURAN, WavePlaybackKind.MY_AUDIO -> state.ambientTitle
            WavePlaybackKind.NONE -> ""
        }
        return WaveCatalog.presets.firstOrNull { preset ->
            preset.name == candidateName && state.layers.keys == preset.layers.keys
        }
    }

    /** The hero overlay follows the matching preset photo's darkest bottom tone. */
    fun heroBottomShade(state: WavePlaybackState): Color = when (presetForState(state)?.name) {
        "Deep Focus" -> Color(0xFF3D291D)
        "Rainy Café" -> Color(0xFF1B1410)
        "Late-night Coding" -> Color(0xFF0B1316)
        "Monsoon Night" -> Color(0xFF0F1213)
        "Thunderstorm" -> Color(0xFF101311)
        "Forest Walk" -> Color(0xFF343626)
        "Beach" -> Color(0xFF26272A)
        "Cozy Cabin" -> Color(0xFF1B1712)
        "Study Hall" -> Color(0xFF271E18)
        "Night Train" -> Color(0xFF362011)
        "Garden Dawn" -> Color(0xFF343019)
        "Riverside" -> Color(0xFF292B2E)
        "Rainy Window" -> Color(0xFF21231C)
        else -> Color(0xFF292A1A)
    }
}
