package com.focusharbor.ui.home

import androidx.annotation.DrawableRes
import com.focusharbor.R

/** Selectable Home backgrounds: the original illustrations followed by solid-color choices. */
data class HomeBackgroundOption(
    val number: Int,
    @DrawableRes val drawableRes: Int,
    val mood: String,
) {
    /** Stable two-digit label used by the Settings picker, e.g. "01 · feel". */
    val displayName: String
        get() = "${number.toString().padStart(2, '0')} · $mood"
}

val homeBackgroundOptions: List<HomeBackgroundOption> = listOf(
    HomeBackgroundOption(1, R.drawable.home_background_1, "feel"),
    HomeBackgroundOption(2, R.drawable.home_background_2, "warm"),
    HomeBackgroundOption(3, R.drawable.home_background_3, "mist"),
    HomeBackgroundOption(4, R.drawable.home_background_4, "dark"),
    HomeBackgroundOption(5, R.drawable.home_background_5, "water"),
    HomeBackgroundOption(6, R.drawable.home_background_6, "minimal"),
    HomeBackgroundOption(7, R.drawable.home_background_7, "monsoon"),
    HomeBackgroundOption(8, R.drawable.home_background_8, "fir grove"),
    HomeBackgroundOption(9, R.drawable.home_background_9, "bamboo"),
    HomeBackgroundOption(10, R.drawable.home_background_10, "autumn"),
    HomeBackgroundOption(11, R.drawable.home_background_11, "palm shore"),
    HomeBackgroundOption(12, R.drawable.home_background_12, "rainforest"),
    HomeBackgroundOption(13, R.drawable.home_background_13, "lakeside"),
    HomeBackgroundOption(14, R.drawable.home_background_14, "solitary tree"),
    HomeBackgroundOption(15, R.drawable.home_background_15, "blossom orchard"),
    HomeBackgroundOption(16, R.drawable.home_background_16, "terraces"),
    HomeBackgroundOption(17, R.drawable.home_background_17, "mangrove"),
    HomeBackgroundOption(18, R.drawable.home_background_18, "meadow"),
    HomeBackgroundOption(19, R.drawable.home_background_19, "alpine"),
    HomeBackgroundOption(20, R.drawable.home_background_20, "willow river"),
    HomeBackgroundOption(21, R.drawable.home_background_21, "rural fields"),
    HomeBackgroundOption(22, R.drawable.home_background_22, "coast"),
    HomeBackgroundOption(23, R.drawable.home_background_23, "park path"),
    HomeBackgroundOption(24, R.drawable.home_background_24, "amber dusk"),
    HomeBackgroundOption(25, R.drawable.home_background_25, "moon lake"),
    HomeBackgroundOption(26, R.drawable.home_background_26, "spring orchard"),
    HomeBackgroundOption(27, R.drawable.home_background_27, "waterfall glade"),
    HomeBackgroundOption(28, R.drawable.home_background_28, "sunrise hills"),
    HomeBackgroundOption(29, R.drawable.home_background_29, "mist valley"),
    HomeBackgroundOption(30, R.drawable.home_background_30, "lake reflection"),
    HomeBackgroundOption(31, R.drawable.home_background_31, "cloud hills"),
    HomeBackgroundOption(32, R.drawable.home_background_32, "bengal fields"),
    HomeBackgroundOption(33, R.drawable.home_background_33, "river bend"),
    HomeBackgroundOption(34, R.drawable.home_background_34, "sunset forest"),
    HomeBackgroundOption(35, R.drawable.home_background_35, "after rain"),
    HomeBackgroundOption(36, R.drawable.home_background_36, "alpine lake"),
    HomeBackgroundOption(37, R.drawable.home_background_37, "moonlit hills"),
    HomeBackgroundOption(38, R.drawable.home_background_38, "light · soft sage"),
    HomeBackgroundOption(39, R.drawable.home_background_39, "dark · pine shadow"),
    HomeBackgroundOption(40, R.drawable.home_background_40, "Dracula · base"),
)

fun homeBackgroundOption(number: Int): HomeBackgroundOption =
    homeBackgroundOptions.firstOrNull { it.number == number } ?: homeBackgroundOptions.first()
