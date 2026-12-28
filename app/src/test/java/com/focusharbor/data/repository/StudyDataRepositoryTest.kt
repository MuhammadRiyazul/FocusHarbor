package com.focusharbor.data.repository

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class StudyDataRepositoryTest {
    private val dhaka = ZoneId.of("Asia/Dhaka")

    @Test
    fun studyDayRollsOverAtFourAmLocalTime() {
        val date = LocalDate.of(2026, 12, 1)
        val atThreeFiftyNine = date.atTime(3, 59).atZone(dhaka).toInstant().toEpochMilli()
        val atFour = date.atTime(4, 0).atZone(dhaka).toInstant().toEpochMilli()

        assertEquals("2026-11-30", StudyDataRepository.studyDayKey(atThreeFiftyNine, dhaka))
        assertEquals("2026-12-01", StudyDataRepository.studyDayKey(atFour, dhaka))
    }

    @Test
    fun studyDayStartUsesFourAmForCurrentStudyDate() {
        val date = LocalDate.of(2026, 12, 1)
        val beforeBoundary = date.atTime(2, 30).atZone(dhaka).toInstant().toEpochMilli()
        val expected = date.minusDays(1).atTime(4, 0).atZone(dhaka).toInstant().toEpochMilli()

        assertEquals(expected, StudyDataRepository.studyDayStartMillis(beforeBoundary, dhaka))
    }
}
