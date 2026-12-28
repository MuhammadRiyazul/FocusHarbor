package com.focusharbor.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeBackgroundOptionsTest {

    @Test
    fun optionsKeepTheOriginalOrderAndAddThreeSolidColors() {
        assertEquals((1..40).toList(), homeBackgroundOptions.map { it.number })
        assertEquals(40, homeBackgroundOptions.size)
        assertTrue(homeBackgroundOptions.all { it.mood.isNotBlank() })
        assertEquals(40, homeBackgroundOptions.map { it.displayName }.distinct().size)
    }

    @Test
    fun pickerNamesUseTwoDigitNumbersAndNames() {
        assertEquals("01 · feel", homeBackgroundOption(1).displayName)
        assertEquals("02 · warm", homeBackgroundOption(2).displayName)
        assertEquals("18 · meadow", homeBackgroundOption(18).displayName)
        assertEquals("37 · moonlit hills", homeBackgroundOption(37).displayName)
        assertEquals("38 · light · soft sage", homeBackgroundOption(38).displayName)
        assertEquals("39 · dark · pine shadow", homeBackgroundOption(39).displayName)
        assertEquals("40 · Dracula · base", homeBackgroundOption(40).displayName)
        assertFalse(homeBackgroundOptions.any { it.displayName.startsWith("Option ") })
    }

    @Test
    fun optionLookupFallsBackForUnknownIds() {
        assertSame(homeBackgroundOptions.first(), homeBackgroundOption(0))
        assertSame(homeBackgroundOptions.first(), homeBackgroundOption(41))
    }
}
