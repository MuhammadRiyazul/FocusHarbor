package com.focusharbor.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusToolsPolicyTest {

    @Test
    fun lockPhoneOnlyBlocksSelectedAppsUntilItsDeadline() {
        val state = LockPhoneState(
            on = true,
            until = 20_000L,
            apps = listOf("com.instagram.android"),
            startedAt = 10_000L,
        )

        val exempt = setOf("com.android.dialer", "com.android.settings")

        assertFalse(FocusToolsPolicy.isLockPhoneActive(state, 9_999L))
        assertTrue(FocusToolsPolicy.isLockPhoneActive(state, 19_999L))
        // Selected app stays ON; an unselected app is blocked; exempt system apps stay open.
        assertFalse(FocusToolsPolicy.lockPhoneBlocks(state, "com.instagram.android", 19_999L, exempt))
        assertTrue(FocusToolsPolicy.lockPhoneBlocks(state, "com.google.android.youtube", 19_999L, exempt))
        assertFalse(FocusToolsPolicy.lockPhoneBlocks(state, "com.android.dialer", 19_999L, exempt))
        // Before the start and after the deadline nothing is blocked.
        assertFalse(FocusToolsPolicy.lockPhoneBlocks(state, "com.google.android.youtube", 9_999L, exempt))
        assertFalse(FocusToolsPolicy.isLockPhoneActive(state, 20_000L))
        assertFalse(FocusToolsPolicy.lockPhoneBlocks(state, "com.google.android.youtube", 20_000L, exempt))
    }

    @Test
    fun keepMeOutCreatesOneReplaceableTenMinuteEntryAndExpires() {
        val firstStartedAt = 1_000_000L
        val first = FocusToolsPolicy.addKeepMeOutEntry(
            entries = emptyList(),
            packageName = "com.instagram.android",
            nowMillis = firstStartedAt,
        )
        assertEquals(1, first.size)
        assertTrue(FocusToolsPolicy.activeKeepMeOutEntry(first, "com.instagram.android", firstStartedAt) != null)
        assertEquals(firstStartedAt + 10 * 60_000L, first.single().until)

        val replacement = FocusToolsPolicy.addKeepMeOutEntry(
            entries = first,
            packageName = "com.instagram.android",
            nowMillis = firstStartedAt + 1_000L,
        )
        assertEquals(1, replacement.size)
        assertEquals(firstStartedAt + 1_000L, replacement.single().startedAt)
        assertNull(FocusToolsPolicy.activeKeepMeOutEntry(replacement, "com.instagram.android", replacement.single().until))
    }

    @Test
    fun honestyReminderFrequencyAndCountersAreLocalAndDeterministic() {
        val now = 1_800_000_000_000L
        val hourly = HonestyReminderState(
            on = true,
            frequency = FocusToolsPolicy.HONESTY_FREQUENCY_HOURLY,
            apps = listOf("instagram"),
            lastShown = mapOf("com.instagram.android" to now - 60 * 60_000L),
        )

        assertFalse(FocusToolsPolicy.honestyReminderShouldShow(hourly, "com.instagram.android", "Instagram", now - 1L))
        assertTrue(FocusToolsPolicy.honestyReminderShouldShow(hourly, "com.instagram.android", "Instagram", now))

        val recorded = FocusToolsPolicy.recordHonestyReminderShown(hourly, "com.instagram.android", now)
        assertEquals(1, recorded.count)
        assertEquals(now, recorded.lastShown["com.instagram.android"])
        assertEquals(1, recorded.opens["com.instagram.android"])
        assertEquals(1, recorded.pauses)
        assertEquals(hourly.seconds * 1_000L, recorded.pausedMs)
        assertEquals(recorded, FocusToolsPolicy.parseHonestyReminder(FocusToolsPolicy.encodeHonestyReminder(recorded)))
    }

    @Test
    fun normalizationClampsFeatureInputsAndDropsInvalidLockState() {
        val invalidLock = FocusToolsPolicy.normaliseLockPhone(
            LockPhoneState(on = true, until = 100L, apps = emptyList(), startedAt = 10L),
        )
        assertFalse(invalidLock.on)
        assertNull(invalidLock.until)
        assertNull(invalidLock.startedAt)

        val normalizedHonesty = FocusToolsPolicy.normaliseHonestyReminder(
            HonestyReminderState(
                on = true,
                frequency = "not-a-frequency",
                apps = listOf(" instagram ", "instagram", ""),
                seconds = 99,
                text = "  What is the plan?  ",
            ),
        )
        assertTrue(normalizedHonesty.on)
        assertEquals(FocusToolsPolicy.HONESTY_FREQUENCY_ALWAYS, normalizedHonesty.frequency)
        assertEquals(listOf("instagram"), normalizedHonesty.apps)
        assertEquals(30, normalizedHonesty.seconds)
        assertEquals("What is the plan?", normalizedHonesty.text)
    }

    @Test
    fun honestyStudyOnlyShowsOnlyWhileStudyIsRunning() {
        val studyOnly = HonestyReminderState(
            on = true,
            frequency = FocusToolsPolicy.HONESTY_FREQUENCY_STUDY,
            apps = listOf("instagram"),
        )
        assertFalse(FocusToolsPolicy.honestyReminderShouldShow(studyOnly, "com.instagram.android", "Instagram", 1L, studyActive = false))
        assertTrue(FocusToolsPolicy.honestyReminderShouldShow(studyOnly, "com.instagram.android", "Instagram", 1L, studyActive = true))
    }

    @Test
    fun honestyCompletedPausesCountPerDay() {
        val now = 1_800_000_000_000L
        val first = FocusToolsPolicy.recordHonestyPauseCompleted(HonestyReminderState(on = true), now)
        val second = FocusToolsPolicy.recordHonestyPauseCompleted(first, now)
        assertEquals(1, first.dayCompleted)
        assertEquals(2, second.dayCompleted)
        val nextDay = FocusToolsPolicy.recordHonestyPauseCompleted(second, now + 2 * 86_400_000L)
        assertEquals(1, nextDay.dayCompleted)
    }
}
