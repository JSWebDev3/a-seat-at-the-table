package com.seatatthetable.app.core.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class SeatFilteringTest {
    private val today = LocalDate.of(2027, 2, 20)
    private val guest = User("g", "Guest", "g@x.app", Role.GUEST, "Downtown")
    private val host = User("h", "Host", "h@x.app", Role.HOST, "Downtown", mosqueId = "m1", hostType = HostType.FAMILY)

    private fun seat(id: String, date: LocalDate, type: HostType = HostType.FAMILY, hostId: String = "other", time: LocalTime = LocalTime.of(17, 0),
                     family: Boolean = false, sisters: Boolean = false) =
        Seat(id, hostId, "Host $id", type, "m1", date, time, "Downtown", "addr", 4, 4, familyFriendly = family, sistersOnly = sisters)

    private val seats = listOf(
        seat("past", today.minusDays(1)),
        seat("tomorrow", today.plusDays(1)),
        seat("today-late", today, time = LocalTime.of(17, 30)),
        seat("today-mosque", today, type = HostType.MOSQUE, time = LocalTime.of(17, 0), family = true),
        seat("mine", today.plusDays(2), hostId = "h", sisters = true),
    )

    private fun ids(user: User, f: SeatFilters = SeatFilters()) = visibleSeats(seats, user, f, today).map { it.id }

    @Test
    fun `hides removed seats`() {
        val removed = seat("gone", today).copy(removed = true)
        assertEquals(emptyList<String>(), visibleSeats(listOf(removed), guest, SeatFilters(), today).map { it.id })
    }

    @Test
    fun `hides past seats and sorts by date then time`() {
        assertEquals(listOf("today-mosque", "today-late", "tomorrow", "mine"), ids(guest))
    }

    @Test
    fun `day filters`() {
        assertEquals(listOf("today-mosque", "today-late"), ids(guest, SeatFilters(day = DayFilter.TODAY)))
        assertEquals(listOf("tomorrow"), ids(guest, SeatFilters(day = DayFilter.TOMORROW)))
    }

    @Test
    fun `tag filters`() {
        assertEquals(listOf("today-mosque"), ids(guest, SeatFilters(familyFriendly = true)))
        assertEquals(listOf("mine"), ids(guest, SeatFilters(sistersOnly = true)))
    }

    @Test
    fun `mosque iftars only applies to guests who turned it on`() {
        assertEquals(listOf("today-mosque"), ids(guest.copy(mosqueIftarOnly = true)))
    }

    @Test
    fun `my seats filter for hosts`() {
        assertEquals(listOf("mine"), ids(host, SeatFilters(mineOnly = true)))
    }
}
