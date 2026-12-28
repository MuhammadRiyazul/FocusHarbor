package com.focusharbor.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReflectPausePolicyTest {
    @Test
    fun unknownSecondsRoundUpToNextPauseStep() {
        val state = FocusToolsPolicy.normaliseHonestyReminder(
            HonestyReminderState(on = true, seconds = 7),
        )
        assertEquals(10, state.seconds)
        assertTrue(state.on)
    }

    @Test
    fun secondsAboveLadderFallBackToThirty() {
        val state = FocusToolsPolicy.normaliseHonestyReminder(
            HonestyReminderState(on = true, seconds = 99),
        )
        assertEquals(30, state.seconds)
    }

    @Test
    fun unknownAfterFallsBackToQuestion() {
        val state = FocusToolsPolicy.normaliseHonestyReminder(
            HonestyReminderState(on = true, after = "sheet"),
        )
        assertEquals("question", state.after)
    }

    @Test
    fun autoAfterIsKept() {
        val state = FocusToolsPolicy.normaliseHonestyReminder(
            HonestyReminderState(on = true, after = "auto"),
        )
        assertEquals("auto", state.after)
    }

    @Test
    fun invalidOverlayThemeFallsBackToGreen() {
        val state = FocusToolsPolicy.normaliseHonestyReminder(
            HonestyReminderState(on = true, overlayTheme = "red"),
        )
        assertEquals("green", state.overlayTheme)
    }

    @Test
    fun purpleOverlayThemeIsKept() {
        val state = FocusToolsPolicy.normaliseHonestyReminder(
            HonestyReminderState(on = true, overlayTheme = "purple"),
        )
        assertEquals("purple", state.overlayTheme)
    }

    @Test
    fun noPickedAppsMeansReminderOff() {
        val state = FocusToolsPolicy.normaliseHonestyReminder(
            HonestyReminderState(on = true, apps = emptyList()),
        )
        assertFalse(state.on)
    }

    @Test
    fun blankAndDuplicateAppsAreRemoved() {
        val state = FocusToolsPolicy.normaliseHonestyReminder(
            HonestyReminderState(on = true, apps = listOf(" instagram ", "", "instagram", "youtube")),
        )
        assertEquals(listOf("instagram", "youtube"), state.apps)
    }

    @Test
    fun savedJsonWithoutNewKeysStillParses() {
        val state = FocusToolsPolicy.parseHonestyReminder("""{"on":true,"apps":["youtube"]}""")
        assertEquals("question", state.after)
        assertEquals("green", state.overlayTheme)
        assertEquals(5, state.seconds)
        assertEquals(listOf("youtube"), state.apps)
        assertTrue(state.on)
    }

    @Test
    fun brokenJsonFallsBackToOffDefaults() {
        val state = FocusToolsPolicy.parseHonestyReminder("not json")
        assertFalse(state.on)
    }
}
