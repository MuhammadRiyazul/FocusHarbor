package com.focusharbor.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReflectPauseStateTest {
    @Test
    fun missingSavedValueGivesDefaults() {
        val defaults = FocusToolsPolicy.parseReflectPause("")
        assertEquals(ReflectPauseState(), defaults)
        assertFalse(defaults.on)
        assertEquals(10, defaults.minutes)
        assertEquals(10, defaults.messages.size)
        assertTrue(defaults.messages.all { it.on && !it.custom })
    }

    @Test
    fun invalidStyleAndMinutesFallBackAndAppsAreCleaned() {
        val state = FocusToolsPolicy.normaliseReflectPause(
            ReflectPauseState(on = true, apps = listOf(" instagram ", "instagram", ""), style = "popup", minutes = 7),
        )
        assertEquals(listOf("instagram"), state.apps)
        assertEquals("card", state.style)
        assertEquals(7, state.minutes)
        assertTrue(state.on)
    }

    @Test
    fun minutesOutsideAllowedRangeFallBackToTen() {
        val tooHigh = FocusToolsPolicy.normaliseReflectPause(ReflectPauseState(on = true, apps = listOf("youtube"), minutes = 500))
        val tooLow = FocusToolsPolicy.normaliseReflectPause(ReflectPauseState(on = true, apps = listOf("youtube"), minutes = 0))
        assertEquals(10, tooHigh.minutes)
        assertEquals(10, tooLow.minutes)
    }

    @Test
    fun onIsForcedOffWhenNoAppIsPicked() {
        val state = FocusToolsPolicy.normaliseReflectPause(ReflectPauseState(on = true, apps = emptyList()))
        assertFalse(state.on)
    }

    @Test
    fun messagesAreTrimmedDedupedAndKeepOneOn() {
        val state = FocusToolsPolicy.normaliseReflectPause(
            ReflectPauseState(
                apps = listOf("youtube"),
                messages = listOf(
                    ReflectPauseMessage(text = "  hello  ", on = false, custom = true),
                    ReflectPauseMessage(text = "hello", on = true, custom = true),
                    ReflectPauseMessage(text = "   ", on = true, custom = true),
                ),
            ),
        )
        assertEquals(listOf(ReflectPauseMessage(text = "hello", on = true, custom = true)), state.messages)
    }

    @Test
    fun savedChoicesRoundTrip() {
        val original = ReflectPauseState(
            on = true,
            apps = listOf("youtube"),
            style = "banner",
            minutes = 30,
            messages = listOf(ReflectPauseMessage(text = "pause", on = true, custom = true)),
        )
        assertEquals(original, FocusToolsPolicy.parseReflectPause(FocusToolsPolicy.encodeReflectPause(original)))
    }
}
