package com.focusharbor.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReflectPausePolicyTest {
    @Test
    fun styleAndMinutesFallBackToSafeChoices() {
        val state = FocusToolsPolicy.normaliseHonestyReminder(
            HonestyReminderState(apps = listOf("instagram"), style = "sheet", minutes = 7),
        )
        assertEquals("card", state.style)
        assertEquals(10, state.minutes)
        assertTrue(state.on)
    }

    @Test
    fun validBannerAndMinutesAreKept() {
        val state = FocusToolsPolicy.normaliseHonestyReminder(
            HonestyReminderState(apps = listOf("youtube"), style = "banner", minutes = 15),
        )
        assertEquals("banner", state.style)
        assertEquals(15, state.minutes)
    }

    @Test
    fun noPickedAppsMeansReminderOff() {
        val state = FocusToolsPolicy.normaliseHonestyReminder(HonestyReminderState(on = true, apps = emptyList()))
        assertFalse(state.on)
    }

    @Test
    fun onlyPickedAppsAreTracked() {
        val state = FocusToolsPolicy.normaliseHonestyReminder(HonestyReminderState(apps = listOf("instagram")))
        assertTrue(FocusToolsPolicy.honestyReminderTracks(state, "com.instagram.android", "Instagram"))
        assertFalse(FocusToolsPolicy.honestyReminderTracks(state, "com.google.android.youtube", "YouTube"))
    }

    @Test
    fun savedJsonWithoutNewKeysStillParses() {
        val state = FocusToolsPolicy.parseHonestyReminder("""{"on":true,"apps":["youtube"]}""")
        assertEquals("card", state.style)
        assertEquals(10, state.minutes)
        assertTrue(state.on)
    }
}
