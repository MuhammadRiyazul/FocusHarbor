package com.focusharbor.service.accessibility

import com.focusharbor.data.db.dao.BlockedAttemptLogDao
import com.focusharbor.data.db.entity.BlockedAttemptLogEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AttemptCounterTest {

    @Test
    fun fiveAttemptsProduceFourBlockCardsThenHardLockAndResetCounterToZero() = runTest {
        var now = 1_000L
        val dao = InMemoryBlockedAttemptLogDao()
        val counter = AttemptCounter(blockedAttemptLogDao = dao, clockMillis = { now })
        val pkg = AccessibilitySurfaceDetector.PACKAGE_INSTAGRAM

        for (attempt in 1..4) {
            now = 1_000L * attempt
            val decision = counter.onSurfaceDetected(
                packageName = pkg,
                surface = DetectedSurface.INSTAGRAM_REELS,
                blockEnabled = true,
                reason = "ig_clips_view_or_class",
            )
            assertEquals(
                AttemptDecision.BlockCardRequest(
                    attemptNumber = attempt,
                    maxAttempts = 5,
                    packageName = pkg,
                    platform = AppPlatform.INSTAGRAM,
                    surface = DetectedSurface.INSTAGRAM_REELS,
                    reason = "ig_clips_view_or_class",
                ),
                decision,
            )
            // Survives the block card
            assertEquals(attempt, counter.currentAttemptCount(pkg))
        }

        now = 5_000L
        val fifth = counter.onSurfaceDetected(
            packageName = pkg,
            surface = DetectedSurface.INSTAGRAM_REELS,
            blockEnabled = true,
            reason = "ig_clips_view_or_class",
        )
        assertEquals(
            AttemptDecision.HardLockRequest(
                packageName = pkg,
                platform = AppPlatform.INSTAGRAM,
                surface = DetectedSurface.INSTAGRAM_REELS,
                attemptNumber = 5,
                lockDurationSeconds = 10,
                sourceLabel = "Reels & Shorts",
                reason = "ig_clips_view_or_class",
            ),
            fifth,
        )
        assertEquals(0, counter.currentAttemptCount(pkg))
        assertNull(counter.activeAttemptedPackage())

        assertEquals(listOf(1, 2, 3, 4, 5), dao.inserted.map { it.attemptNumber })
        assertEquals(listOf(1_000L, 2_000L, 3_000L, 4_000L, 5_000L), dao.inserted.map { it.occurredAt })
        assertTrue(dao.inserted.all {
            it.packageName == pkg && it.shortFormSubType == "instagram_reels"
        })
    }

    @Test
    fun instagramReelsThenStoriesSharesOnePerAppCount() = runTest {
        var now = 5_000L
        val dao = InMemoryBlockedAttemptLogDao()
        val counter = AttemptCounter(blockedAttemptLogDao = dao, clockMillis = { now })

        val d1 = counter.onSurfaceDetected(
            packageName = AccessibilitySurfaceDetector.PACKAGE_INSTAGRAM,
            surface = DetectedSurface.INSTAGRAM_REELS,
            blockEnabled = true,
            reason = "ig_clips_view_or_class",
        )
        assertEquals(1, (d1 as AttemptDecision.BlockCardRequest).attemptNumber)

        now = 6_000L
        val d2 = counter.onSurfaceDetected(
            packageName = AccessibilitySurfaceDetector.PACKAGE_INSTAGRAM,
            surface = DetectedSurface.INSTAGRAM_STORIES,
            blockEnabled = true,
            reason = "ig_story_viewer",
        )
        assertEquals(2, (d2 as AttemptDecision.BlockCardRequest).attemptNumber)
        assertEquals(2, counter.currentAttemptCount(AccessibilitySurfaceDetector.PACKAGE_INSTAGRAM))
        assertEquals(listOf("instagram_reels", "instagram_stories"), dao.inserted.map { it.shortFormSubType })
        assertEquals(listOf(1, 2), dao.inserted.map { it.attemptNumber })
    }

    @Test
    fun facebookAndFacebookLiteKeepSeparateCountsAndResetOnDifferentApp() = runTest {
        val dao = InMemoryBlockedAttemptLogDao()
        val counter = AttemptCounter(blockedAttemptLogDao = dao, clockMillis = { 10_000L })

        val fb1 = counter.onSurfaceDetected(
            packageName = AccessibilitySurfaceDetector.PACKAGE_FACEBOOK,
            surface = DetectedSurface.FACEBOOK_SHORT_VIDEO,
            blockEnabled = true,
            reason = "fb_reels_viewer",
        )
        assertEquals(1, (fb1 as AttemptDecision.BlockCardRequest).attemptNumber)
        assertEquals(1, counter.currentAttemptCount(AccessibilitySurfaceDetector.PACKAGE_FACEBOOK))

        // Different app (Facebook Lite) resets Facebook's count and starts Lite at attempt 1
        val fbl1 = counter.onSurfaceDetected(
            packageName = AccessibilitySurfaceDetector.PACKAGE_FACEBOOK_LITE,
            surface = DetectedSurface.FACEBOOK_LITE_SHORT_VIDEO,
            blockEnabled = true,
            reason = "fbl_reels_viewer",
        )
        assertEquals(1, (fbl1 as AttemptDecision.BlockCardRequest).attemptNumber)
        assertEquals(0, counter.currentAttemptCount(AccessibilitySurfaceDetector.PACKAGE_FACEBOOK))
        assertEquals(1, counter.currentAttemptCount(AccessibilitySurfaceDetector.PACKAGE_FACEBOOK_LITE))

        // Switching back to Facebook resets Lite and starts Facebook fresh at 1
        val fbFresh = counter.onSurfaceDetected(
            packageName = AccessibilitySurfaceDetector.PACKAGE_FACEBOOK,
            surface = DetectedSurface.FACEBOOK_FULL_VIDEO,
            blockEnabled = true,
            reason = "fb_full_video",
        )
        assertEquals(1, (fbFresh as AttemptDecision.BlockCardRequest).attemptNumber)
        assertEquals(0, counter.currentAttemptCount(AccessibilitySurfaceDetector.PACKAGE_FACEBOOK_LITE))
        assertEquals(1, counter.currentAttemptCount(AccessibilitySurfaceDetector.PACKAGE_FACEBOOK))
    }

    @Test
    fun youTubeCommentsNeverCountsNeverWritesLogAndPreservesActiveAppCount() = runTest {
        val dao = InMemoryBlockedAttemptLogDao()
        val counter = AttemptCounter(blockedAttemptLogDao = dao, clockMillis = { 20_000L })

        // Seed an active Instagram attempt first
        counter.onSurfaceDetected(
            packageName = AccessibilitySurfaceDetector.PACKAGE_INSTAGRAM,
            surface = DetectedSurface.INSTAGRAM_REELS,
            blockEnabled = true,
            reason = "ig_clips_view_or_class",
        )
        assertEquals(1, dao.inserted.size)

        val commentsDecision = counter.onSurfaceDetected(
            packageName = AccessibilitySurfaceDetector.PACKAGE_YOUTUBE,
            surface = DetectedSurface.YOUTUBE_COMMENTS,
            blockEnabled = true,
            reason = "yt_comments_panel",
        )
        assertEquals(
            AttemptDecision.NonCountedBlockCardRequest(
                packageName = AccessibilitySurfaceDetector.PACKAGE_YOUTUBE,
                platform = AppPlatform.YOUTUBE,
                surface = DetectedSurface.YOUTUBE_COMMENTS,
                reason = "yt_comments_panel",
            ),
            commentsDecision,
        )
        assertEquals(0, counter.currentAttemptCount(AccessibilitySurfaceDetector.PACKAGE_YOUTUBE))
        assertEquals(1, counter.currentAttemptCount(AccessibilitySurfaceDetector.PACKAGE_INSTAGRAM))
        assertEquals(1, dao.inserted.size)
    }

    @Test
    fun disabledToggleNeverCountsNeverWritesLogAndPreservesCount() = runTest {
        val dao = InMemoryBlockedAttemptLogDao()
        val counter = AttemptCounter(blockedAttemptLogDao = dao, clockMillis = { 30_000L })

        val ignored = counter.onSurfaceDetected(
            packageName = AccessibilitySurfaceDetector.PACKAGE_INSTAGRAM,
            surface = DetectedSurface.INSTAGRAM_STORIES,
            blockEnabled = false,
            reason = "ig_story_viewer",
        )
        assertEquals(AttemptDecision.Ignored("toggle_off"), ignored)
        assertEquals(0, counter.currentAttemptCount(AccessibilitySurfaceDetector.PACKAGE_INSTAGRAM))
        assertTrue(dao.inserted.isEmpty())
    }

    @Test
    fun temporaryBypassActiveNeverCountsNeverWritesLogAndPreservesExistingCount() = runTest {
        val dao = InMemoryBlockedAttemptLogDao()
        val counter = AttemptCounter(blockedAttemptLogDao = dao, clockMillis = { 40_000L })

        counter.onSurfaceDetected(
            packageName = AccessibilitySurfaceDetector.PACKAGE_YOUTUBE,
            surface = DetectedSurface.YOUTUBE_SHORTS,
            blockEnabled = true,
            reason = "yt_reel_view_or_class",
        )
        assertEquals(1, counter.currentAttemptCount(AccessibilitySurfaceDetector.PACKAGE_YOUTUBE))

        val bypassed = counter.onSurfaceDetected(
            packageName = AccessibilitySurfaceDetector.PACKAGE_YOUTUBE,
            surface = DetectedSurface.YOUTUBE_SHORTS,
            blockEnabled = true,
            reason = "yt_reel_view_or_class",
            bypassActive = true,
        )
        assertEquals(AttemptDecision.Ignored("bypass_active"), bypassed)
        assertEquals(1, counter.currentAttemptCount(AccessibilitySurfaceDetector.PACKAGE_YOUTUBE))
        assertEquals(1, dao.inserted.size)
    }

    @Test
    fun temporaryBypassCannotSkipOrShortenAnAlreadyRunningHardLock() = runTest {
        var wallNow = 100_000L
        var elapsedNow = 10_000L
        val dao = InMemoryBlockedAttemptLogDao()
        val counter = AttemptCounter(
            blockedAttemptLogDao = dao,
            clockMillis = { wallNow },
            elapsedRealtimeMillis = { elapsedNow },
        )

        repeat(AttemptDecision.MAX_ATTEMPTS - 1) {
            counter.onSurfaceDetected(
                packageName = AccessibilitySurfaceDetector.PACKAGE_INSTAGRAM,
                surface = DetectedSurface.INSTAGRAM_REELS,
                blockEnabled = true,
                reason = "ig_clips_view_or_class",
            )
        }
        val locked = counter.onSurfaceDetected(
            packageName = AccessibilitySurfaceDetector.PACKAGE_INSTAGRAM,
            surface = DetectedSurface.INSTAGRAM_REELS,
            blockEnabled = true,
            reason = "ig_clips_view_or_class",
        )
        assertTrue(locked is AttemptDecision.HardLockRequest)
        assertEquals(10, counter.hardLockRemainingSeconds())

        wallNow += 5_000L
        elapsedNow = 15_500L
        val duringLock = counter.onSurfaceDetected(
            packageName = AccessibilitySurfaceDetector.PACKAGE_INSTAGRAM,
            surface = DetectedSurface.INSTAGRAM_REELS,
            blockEnabled = true,
            reason = "ig_clips_view_or_class",
            bypassActive = true,
        )
        assertEquals(AttemptDecision.HardLockInProgress(5, 20_000L), duringLock)
        assertEquals(5, counter.hardLockRemainingSeconds())
        assertEquals(AttemptDecision.MAX_ATTEMPTS, dao.inserted.size)

        elapsedNow = 20_000L
        assertEquals(0, counter.hardLockRemainingSeconds())
        val afterLock = counter.onSurfaceDetected(
            packageName = AccessibilitySurfaceDetector.PACKAGE_INSTAGRAM,
            surface = DetectedSurface.INSTAGRAM_REELS,
            blockEnabled = true,
            reason = "ig_clips_view_or_class",
            bypassActive = true,
        )
        assertEquals(AttemptDecision.Ignored("bypass_active"), afterLock)
        assertEquals(AttemptDecision.MAX_ATTEMPTS, dao.inserted.size)
    }

    @Test
    fun protectionTurnedOffResetsActiveAttemptCounter() = runTest {
        val dao = InMemoryBlockedAttemptLogDao()
        val counter = AttemptCounter(blockedAttemptLogDao = dao, clockMillis = { 60_000L })

        counter.onSurfaceDetected(
            packageName = AccessibilitySurfaceDetector.PACKAGE_INSTAGRAM,
            surface = DetectedSurface.INSTAGRAM_REELS,
            blockEnabled = true,
            reason = "ig_clips_view_or_class",
        )
        assertEquals(1, counter.currentAttemptCount(AccessibilitySurfaceDetector.PACKAGE_INSTAGRAM))

        counter.onProtectionEnabledChanged(false)
        assertEquals(0, counter.currentAttemptCount(AccessibilitySurfaceDetector.PACKAGE_INSTAGRAM))
        assertNull(counter.activeAttemptedPackage())

        val offEvent = counter.onSurfaceDetected(
            packageName = AccessibilitySurfaceDetector.PACKAGE_INSTAGRAM,
            surface = DetectedSurface.INSTAGRAM_REELS,
            blockEnabled = true,
            reason = "ig_clips_view_or_class",
            protectionEnabled = false,
        )
        assertEquals(AttemptDecision.Ignored("protection_off"), offEvent)
        assertEquals(1, dao.inserted.size)
    }

    private class InMemoryBlockedAttemptLogDao : BlockedAttemptLogDao {
        val inserted = mutableListOf<BlockedAttemptLogEntity>()
        private val flow = MutableStateFlow<List<BlockedAttemptLogEntity>>(emptyList())

        override suspend fun insert(entry: BlockedAttemptLogEntity): Long {
            val saved = entry.copy(id = (inserted.size + 1).toLong())
            inserted.add(saved)
            flow.value = inserted.reversed()
            return saved.id
        }

        override fun observeAll(): Flow<List<BlockedAttemptLogEntity>> = flow

        override suspend fun getSince(sinceEpochMs: Long): List<BlockedAttemptLogEntity> =
            inserted.filter { it.occurredAt >= sinceEpochMs }
    }
}
