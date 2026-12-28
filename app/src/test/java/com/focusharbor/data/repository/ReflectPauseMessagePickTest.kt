package com.focusharbor.data.repository

import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReflectPauseMessagePickTest {
    private fun state(vararg on: Pair<String, Boolean>) = ReflectPauseState(
        on = true,
        apps = listOf("instagram"),
        messages = on.map { ReflectPauseMessage(text = it.first, on = it.second) },
    )

    @Test
    fun onlyPicksMessagesThatAreOn() {
        val s = state("a" to true, "b" to false, "c" to true)
        val random = Random(7)
        repeat(50) {
            val picked = FocusToolsPolicy.pickReflectPauseMessage(s, previous = null, random = random)
            assertTrue(picked == "a" || picked == "c")
        }
    }

    @Test
    fun neverRepeatsPreviousWhenAnotherIsAvailable() {
        val s = state("a" to true, "b" to true)
        val random = Random(3)
        var previous: String? = null
        repeat(100) {
            val picked = FocusToolsPolicy.pickReflectPauseMessage(s, previous, random)
            assertFalse(picked == previous)
            previous = picked
        }
    }

    @Test
    fun singleMessageIsAllowedToRepeat() {
        val s = state("only" to true)
        assertEquals("only", FocusToolsPolicy.pickReflectPauseMessage(s, previous = "only"))
    }

    @Test
    fun noMessageOnReturnsNull() {
        val s = state("a" to false)
        assertNull(FocusToolsPolicy.pickReflectPauseMessage(s, previous = null))
    }

    @Test
    fun pickedAppMustBeOnAndListed() {
        val on = ReflectPauseState(on = true, apps = listOf("instagram"))
        assertTrue(FocusToolsPolicy.reflectPauseAppPicked(on, "com.instagram.android", "Instagram"))
        assertFalse(FocusToolsPolicy.reflectPauseAppPicked(on, "com.google.android.youtube", "YouTube"))
        assertFalse(FocusToolsPolicy.reflectPauseAppPicked(on.copy(on = false), "com.instagram.android", "Instagram"))
    }

    @Test
    fun presetsFollowTheLanguageSetting() {
        val bn = PrototypeDefaults.REFLECT_PAUSE_PRESET_TEXTS[0]
        val en = PrototypeDefaults.REFLECT_PAUSE_PRESET_TEXTS_EN[0]
        assertEquals(en, PrototypeDefaults.localizeReflectPauseMessage(bn, "en"))
        assertEquals(bn, PrototypeDefaults.localizeReflectPauseMessage(en, "bn"))
        assertEquals(bn, PrototypeDefaults.localizeReflectPauseMessage(bn, "bn"))
    }

    @Test
    fun customMessagesAreNotTranslated() {
        assertEquals("My own note", PrototypeDefaults.localizeReflectPauseMessage("My own note", "en"))
        assertEquals("My own note", PrototypeDefaults.localizeReflectPauseMessage("My own note", "bn"))
    }
}
