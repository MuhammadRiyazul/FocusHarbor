package com.focusharbor.ui.home

import com.focusharbor.R
import com.focusharbor.data.repository.DashboardGreetingState
import com.focusharbor.data.repository.PrototypeDefaults
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardGreetingTest {

    @Test
    fun malformedJsonFallsBackToEmptyGreetingDefaults() {
        assertEquals(
            PrototypeDefaults.defaultDashboardGreetingState(),
            dashboardGreetingFromJson("not-json"),
        )
    }

    @Test
    fun parsedGreetingIsTrimmedAndBounded() {
        val raw = """{"line":"  Salaam  ","name":"  Guest  "}"""
        assertEquals(
            DashboardGreetingState(line = "Salaam", name = "Guest"),
            dashboardGreetingFromJson(raw),
        )

        val longGreeting = """{"line":"${"l".repeat(100)}","name":"${"n".repeat(50)}"}"""
        val bounded = dashboardGreetingFromJson(longGreeting)
        assertEquals(80, bounded.line.length)
        assertEquals(36, bounded.name.length)
    }

    @Test
    fun greetingChangesAcrossMorningAfternoonEveningAndNight() {
        assertEquals(R.string.qa_time_greeting_night, homeGreetingTimeResource(4))
        assertEquals(R.string.qa_time_greeting_morning, homeGreetingTimeResource(5))
        assertEquals(R.string.qa_time_greeting_morning, homeGreetingTimeResource(11))
        assertEquals(R.string.qa_time_greeting_afternoon, homeGreetingTimeResource(12))
        assertEquals(R.string.qa_time_greeting_afternoon, homeGreetingTimeResource(16))
        assertEquals(R.string.qa_time_greeting_evening, homeGreetingTimeResource(17))
        assertEquals(R.string.qa_time_greeting_evening, homeGreetingTimeResource(20))
        assertEquals(R.string.qa_time_greeting_night, homeGreetingTimeResource(21))
        assertEquals(R.string.qa_time_greeting_night, homeGreetingTimeResource(23))
    }

    @Test
    fun dateIsFormattedInEnglishOrBengaliWithBengaliNumerals() {
        val date = LocalDate.of(2026, 12, 17)
        assertEquals("Thursday, December 17", formatHomeGreetingDate(date, "en"))

        val bengali = formatHomeGreetingDate(date, "bn")
        assertTrue(bengali.contains("বৃহস্পতিবার"))
        assertTrue(bengali.contains("ডিসেম্বর"))
        assertTrue(bengali.any { it in '০'..'৯' })
        assertFalse(bengali.any { it in '0'..'9' })
    }
}
