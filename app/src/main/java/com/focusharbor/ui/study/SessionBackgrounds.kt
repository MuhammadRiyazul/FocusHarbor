package com.focusharbor.ui.study

import androidx.annotation.DrawableRes
import com.focusharbor.R

/** Selectable Study session backgrounds. Option 1 is the original desk scene. */
data class SessionBackgroundOption(
    val number: Int,
    @DrawableRes val drawableRes: Int,
    val mood: String,
) {
    /** Stable two-digit label used by the Settings picker, e.g. "01 · Desk lamp". */
    val displayName: String
        get() = "${number.toString().padStart(2, '0')} · $mood"
}

val sessionBackgroundOptions: List<SessionBackgroundOption> = listOf(
    SessionBackgroundOption(1, R.drawable.session_background_1, "Desk lamp, current design"),
    SessionBackgroundOption(2, R.drawable.session_background_2, "Harbor at dusk, boat on calm water (Focus Harbor theme)"),
    SessionBackgroundOption(3, R.drawable.session_background_3, "Rain outside a window, tea on the sill"),
    SessionBackgroundOption(4, R.drawable.session_background_4, "Sun behind rolling hills, calm and open"),
    SessionBackgroundOption(5, R.drawable.session_background_5, "Books on a shelf and a small plant"),
    SessionBackgroundOption(6, R.drawable.session_background_6, "Lit candle beside an open book"),
    SessionBackgroundOption(7, R.drawable.session_background_7, "Crescent moon, stars, and a distant ridge"),
    SessionBackgroundOption(8, R.drawable.session_background_8, "Steaming cup on a saucer, minimal"),
    SessionBackgroundOption(9, R.drawable.session_background_9, "Lighthouse on rocks with a beam over the sea"),
    SessionBackgroundOption(10, R.drawable.session_background_10, "Concentric ripples on water, most minimal option"),
    SessionBackgroundOption(11, R.drawable.session_background_11, "Stacked books forming steps, progress"),
    SessionBackgroundOption(12, R.drawable.session_background_12, "Globe on a stand, geography study"),
    SessionBackgroundOption(13, R.drawable.session_background_13, "Whiteboard with a graph and formula"),
    SessionBackgroundOption(14, R.drawable.session_background_14, "Abacus beads, maths study"),
    SessionBackgroundOption(15, R.drawable.session_background_15, "Hourglass beside a stack of books, time focus"),
    SessionBackgroundOption(16, R.drawable.session_background_16, "Small potted plant on a desk"),
    SessionBackgroundOption(17, R.drawable.session_background_17, "Test tubes in a rack with liquid"),
    SessionBackgroundOption(18, R.drawable.session_background_18, "Desk lamp with a book on the table"),
    SessionBackgroundOption(19, R.drawable.session_background_19, "Desk lamp with a dome shade"),
    SessionBackgroundOption(20, R.drawable.session_background_20, "Tea cup on the desk"),
    SessionBackgroundOption(21, R.drawable.session_background_21, "Desk lamp with a window behind"),
    SessionBackgroundOption(22, R.drawable.session_background_22, "Person resting chin on hand, thinking pose"),
    SessionBackgroundOption(23, R.drawable.session_background_23, "Desk lamp with a round clock on the desk"),
    SessionBackgroundOption(24, R.drawable.session_background_24, "Desk lamp with a pencil holder"),
    SessionBackgroundOption(25, R.drawable.session_background_25, "Desk lamp with a wall shelf and books above"),
    SessionBackgroundOption(26, R.drawable.session_background_26, "Desk lamp with paper and a ruler on the desk"),
    SessionBackgroundOption(27, R.drawable.session_background_27, "Desk lamp at night with a moon and stars"),
    SessionBackgroundOption(28, R.drawable.session_background_28, "Desk lamp, original (no table)"),
    SessionBackgroundOption(29, R.drawable.session_background_29, "Owl perched on a stack of books, original"),
    SessionBackgroundOption(30, R.drawable.session_background_30, "Small potted plant on a desk, original"),
    SessionBackgroundOption(31, R.drawable.session_background_31, "Desk lamp with a book on the table, original"),
    SessionBackgroundOption(32, R.drawable.session_background_32, "Desk lamp with a dome shade, original"),
    SessionBackgroundOption(33, R.drawable.session_background_33, "Tea cup on the desk, original"),
    SessionBackgroundOption(34, R.drawable.session_background_34, "Desk lamp with a window behind, original"),
    SessionBackgroundOption(35, R.drawable.session_background_35, "Person resting chin on hand, original"),
    SessionBackgroundOption(36, R.drawable.session_background_36, "Desk lamp with a round clock, original"),
    SessionBackgroundOption(37, R.drawable.session_background_37, "Desk lamp with a pencil holder, original"),
    SessionBackgroundOption(38, R.drawable.session_background_38, "Desk lamp with a wall shelf and books, original"),
    SessionBackgroundOption(39, R.drawable.session_background_39, "Desk lamp with paper and a ruler, original"),
    SessionBackgroundOption(40, R.drawable.session_background_40, "Desk lamp at night with a moon and stars, original"),
 
)

fun sessionBackgroundOption(number: Int): SessionBackgroundOption =
    sessionBackgroundOptions.firstOrNull { it.number == number } ?: sessionBackgroundOptions.first()
