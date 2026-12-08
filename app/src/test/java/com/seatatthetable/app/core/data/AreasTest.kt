package com.seatatthetable.app.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class AreasTest {
    private val day = LocalDate.of(2027, 2, 20)

    private fun seat(id: String, area: String, left: Int = 4) =
        Seat(id, "h", "Host", HostType.FAMILY, "m1", day, LocalTime.of(17, 0), area, "secret address $id", 4, left)

    @Test
    fun `groups seats by area and counts seats left`() {
        val result = areaSummaries(listOf(seat("a", "Downtown", 2), seat("b", "Downtown", 3), seat("c", "Eastgate", 1)))
        assertEquals(listOf("Downtown", "Eastgate"), result.map { it.area })
        assertEquals(listOf(2, 1), result.map { it.seats.size })
        assertEquals(5, result.first().seatsLeft)
    }

    @Test
    fun `matches area names without caring about case or spaces`() {
        val result = areaSummaries(listOf(seat("a", " downtown "), seat("b", "DOWNTOWN")))
        assertEquals(1, result.size)
        assertEquals("Downtown", result.single().area)
        assertNotNull(result.single().pin)
    }

    @Test
    fun `areas the map does not know have no pin and come last`() {
        val result = areaSummaries(listOf(seat("a", "Riverside"), seat("b", "Riverside"), seat("c", "Northside")))
        assertEquals(listOf("Northside", "Riverside"), result.map { it.area })
        assertNull(result.last().pin)
    }

    @Test
    fun `busiest known area comes first`() {
        val result = areaSummaries(listOf(seat("a", "Eastgate"), seat("b", "Northside"), seat("c", "Northside")))
        assertEquals(listOf("Northside", "Eastgate"), result.map { it.area })
    }

    @Test
    fun `pins are area centres, never a seat address`() {
        val pin = Areas.find("Downtown")!!
        assertEquals("Downtown", pin.name)
        // Every demo area has its own pin, and none of them is tied to a seat.
        assertEquals(Areas.known.size, Areas.known.map { it.lat to it.lng }.toSet().size)
    }
}
