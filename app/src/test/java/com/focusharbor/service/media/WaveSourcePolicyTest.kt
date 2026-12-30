package com.focusharbor.service.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveSourcePolicyTest {

    @Test
    fun ownAppAndTrustedSystemControllersMayConnect() {
        assertTrue(WaveSourcePolicy.isAllowedController("com.focusharbor", "com.focusharbor", isTrusted = false))
        assertTrue(WaveSourcePolicy.isAllowedController("com.focusharbor", "com.android.systemui", isTrusted = true))
    }

    @Test
    fun untrustedOtherAppsMayNotConnect() {
        assertFalse(WaveSourcePolicy.isAllowedController("com.focusharbor", "com.attacker", isTrusted = false))
        assertFalse(WaveSourcePolicy.isAllowedController("com.focusharbor", null, isTrusted = false))
    }

    @Test
    fun commandNeedsTheExactProcessToken() {
        assertTrue(WaveSourcePolicy.isAuthorizedCommand("token-123", "token-123"))
        assertFalse(WaveSourcePolicy.isAuthorizedCommand("token-123", "guess"))
        assertFalse(WaveSourcePolicy.isAuthorizedCommand("token-123", null))
    }

    @Test
    fun missingExpectedTokenNeverAuthorises() {
        // A null token on both sides must not count as a match.
        assertFalse(WaveSourcePolicy.isAuthorizedCommand(null, null))
        assertFalse(WaveSourcePolicy.isAuthorizedCommand("", ""))
    }

    @Test
    fun quranAcceptsApprovedHttpsHosts() {
        val url = "https://everyayah.com/data/Alafasy_128kbps/001001.mp3"
        assertNull(WaveSourcePolicy.sourceRejection(WavePlaybackKind.QURAN, url))
        assertNull(WaveSourcePolicy.sourceRejection(WavePlaybackKind.QURAN, "https://cdn.everyayah.com/a.mp3"))
    }

    @Test
    fun quranRejectsOtherHostsAndSchemes() {
        assertEquals(
            "Quran source host is not approved",
            WaveSourcePolicy.sourceRejection(WavePlaybackKind.QURAN, "https://evil.example/a.mp3"),
        )
        assertEquals(
            "Quran sources must use https",
            WaveSourcePolicy.sourceRejection(WavePlaybackKind.QURAN, "http://everyayah.com/a.mp3"),
        )
        assertEquals(
            "Quran sources must use https",
            WaveSourcePolicy.sourceRejection(WavePlaybackKind.QURAN, "file:///data/data/com.focusharbor/files/a.mp3"),
        )
    }

    @Test
    fun quranRejectsUserinfoTrick() {
        // The real host is evil.example, so the approved-host text in front of @ must not pass.
        assertEquals(
            "Quran source host is not approved",
            WaveSourcePolicy.sourceRejection(WavePlaybackKind.QURAN, "https://everyayah.com@evil.example/a.mp3"),
        )
    }

    @Test
    fun mySourceOnlyAcceptsContentUris() {
        assertNull(WaveSourcePolicy.sourceRejection(WavePlaybackKind.MY_AUDIO, "content://com.android.providers.media.documents/document/audio%3A12"))
        assertNotNull(WaveSourcePolicy.sourceRejection(WavePlaybackKind.MY_AUDIO, "https://evil.example/a.mp3"))
        assertNotNull(WaveSourcePolicy.sourceRejection(WavePlaybackKind.MY_AUDIO, "file:///sdcard/a.mp3"))
    }

    @Test
    fun ambientKindIsNeverAcceptedAsCommandSource() {
        assertNotNull(WaveSourcePolicy.sourceRejection(WavePlaybackKind.AMBIENT, "https://everyayah.com/a.mp3"))
    }
}
