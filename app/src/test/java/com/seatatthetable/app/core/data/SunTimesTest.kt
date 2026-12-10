package com.seatatthetable.app.core.data

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class SunTimesTest {
    private val toronto = ZoneId.of("America/Toronto")

    private fun near(actual: LocalTime?, expected: LocalTime, minutes: Long = 3) {
        requireNotNull(actual)
        val diff = Duration.between(expected, actual).abs()
        assertTrue("expected about $expected, got $actual", diff <= Duration.ofMinutes(minutes))
    }

    @Test
    fun `toronto sunset matches published times`() {
        // Published: 21 Dec about 4:43 PM, 21 Jun about 9:03 PM, 20 Feb 2027 about 5:55 PM.
        near(SunTimes.sunset(LocalDate.of(2026, 12, 21), 43.6532, -79.3832, toronto), LocalTime.of(16, 43))
        near(SunTimes.sunset(LocalDate.of(2026, 6, 21), 43.6532, -79.3832, toronto), LocalTime.of(21, 3))
        near(SunTimes.sunset(LocalDate.of(2027, 2, 20), 43.6532, -79.3832, toronto), LocalTime.of(17, 55))
    }

    @Test
    fun `iftar is never before sunset and lands on a whole minute`() {
        val date = LocalDate.of(2027, 2, 20)
        val sunset = SunTimes.sunset(date, 43.6532, -79.3832, toronto)!!
        val iftar = SunTimes.iftar(date, 43.6532, -79.3832, toronto)!!
        assertTrue(!iftar.isBefore(sunset))
        assertTrue(iftar.second == 0 && Duration.between(sunset, iftar) < Duration.ofMinutes(1))
    }

    @Test
    fun `no sunset in the polar summer`() {
        assertNull(SunTimes.sunset(LocalDate.of(2026, 6, 21), 78.2, 15.6, ZoneId.of("Arctic/Longyearbyen")))
    }
}
