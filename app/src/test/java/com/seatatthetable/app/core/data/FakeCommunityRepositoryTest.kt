package com.seatatthetable.app.core.data

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class FakeCommunityRepositoryTest {

    private val today = LocalDate.of(2027, 2, 20) // a Saturday
    private var now: LocalDateTime = today.atTime(12, 0)
    private val app = FakeRepository(clock = { now })
    private val repo = FakeCommunityRepository(app, clock = { now })

    private fun draft(placeId: String = "p-t1", date: LocalDate = today, seats: Int = 3) = RideDraft(
        placeId = placeId, date = date, leaveAt = LocalTime.of(19, 50), fromArea = "Downtown",
        pickupPoint = "Front of the library", totalSeats = seats, sistersOnly = false, returnRide = true, notes = "",
        licenceAndInsurance = true,
    )

    private fun ride(id: String) = repo.carpools.value.first { it.id == id }
    private fun notices(userId: String) = app.notices.value.filter { it.userId == userId }

    @Test
    fun `seeded places cover all three prayers`() {
        assertEquals(PrayerKind.entries.toSet(), repo.places.value.map { it.kind }.toSet())
    }

    @Test
    fun `only approved hosts or mosque admins can offer rides`() = runTest {
        app.signInAs("u-aisha")
        assertTrue(repo.offerRide(draft()).isFailure) // guest
        app.signInAs("u-ali")
        assertTrue(repo.offerRide(draft()).isFailure) // host still waiting for approval
        app.signInAs("u-rahman")
        assertTrue(repo.offerRide(draft(date = today.plusDays(1))).isSuccess)
        app.signInAs("u-admin")
        assertTrue(repo.offerRide(draft()).isSuccess)
    }

    @Test
    fun `jumuah rides must be on a friday and eid rides on eid`() = runTest {
        app.signInAs("u-rahman")
        assertTrue(repo.offerRide(draft("p-j1", date = today)).isFailure)
        val friday = today.plusDays(6)
        assertEquals(DayOfWeek.FRIDAY, friday.dayOfWeek)
        assertTrue(repo.offerRide(draft("p-j1", date = friday)).isSuccess)

        app.signInAs("u-admin") // a different driver, in case Eid falls on that Friday
        val eid = repo.places.value.first { it.id == "p-e1" }.eidDate!!
        assertTrue(repo.offerRide(draft("p-e1", date = eid.minusDays(1))).isFailure)
        assertTrue(repo.offerRide(draft("p-e1", date = eid)).isSuccess)
    }

    @Test
    fun `cannot offer a ride that already left or has too many seats`() = runTest {
        app.signInAs("u-rahman")
        now = today.atTime(20, 0)
        assertTrue(repo.offerRide(draft()).isFailure) // 7:50 PM today has passed
        assertTrue(repo.offerRide(draft(date = today.plusDays(1), seats = FakeCommunityRepository.MAX_RIDE_SEATS + 1)).isFailure)
    }

    @Test
    fun `request, accept, and the pickup point unlocks`() = runTest {
        app.signInAs("u-aisha")
        val aisha = app.currentUser.value
        assertFalse(canSeePickup(aisha, ride("c1"), repo.rideRequests.value))
        val req = repo.requestRide("c1", 2, "Salaam").getOrThrow()
        assertTrue(notices("u-rahman").any { it.kind == NoticeKind.RIDE_REQUEST && it.placeId == "p-t1" })

        app.signInAs("u-rahman")
        repo.answerRide(req.id, accept = true).getOrThrow()
        assertEquals(1, ride("c1").seatsLeft)
        assertTrue(canSeePickup(aisha, ride("c1"), repo.rideRequests.value))
        assertTrue(notices("u-aisha").any { it.kind == NoticeKind.RIDE_ACCEPTED })
    }

    @Test
    fun `cannot ask twice, ask for your own ride, or ask for more seats than left`() = runTest {
        app.signInAs("u-aisha")
        repo.requestRide("c1", 1, "").getOrThrow()
        assertTrue(repo.requestRide("c1", 1, "").isFailure)
        assertTrue(repo.requestRide("c3", 7, "").isFailure)

        app.signInAs("u-rahman")
        assertTrue(repo.requestRide("c1", 1, "").isFailure)
    }

    @Test
    fun `only the driver answers, and only once`() = runTest {
        app.signInAs("u-aisha")
        assertTrue(repo.answerRide("rr1", true).isFailure)
        app.signInAs("u-rahman")
        repo.answerRide("rr1", false).getOrThrow()
        assertTrue(repo.answerRide("rr1", true).isFailure)
        assertEquals(3, ride("c1").seatsLeft)
    }

    @Test
    fun `cancelling an accepted ride gives the seats back and tells the driver`() = runTest {
        app.signInAs("u-aisha")
        assertEquals(3, ride("c2").seatsLeft) // Aisha already has 1 of 4
        repo.cancelRide("rr2").getOrThrow()
        assertEquals(4, ride("c2").seatsLeft)
        assertTrue(notices("u-msa").any { it.kind == NoticeKind.RIDE_CANCELLED })
    }

    @Test
    fun `removing a ride cancels requests and tells riders`() = runTest {
        app.signInAs("u-msa")
        repo.removeRide("c2").getOrThrow()
        assertTrue(ride("c2").removed)
        assertEquals(RequestStatus.HOST_CANCELLED, repo.rideRequests.value.first { it.id == "rr2" }.status)
        assertTrue(notices("u-aisha").any { it.kind == NoticeKind.RIDE_REMOVED })
        assertTrue(upcomingRides(repo.carpools.value, "p-j1", now).isEmpty())
    }

    @Test
    fun `another driver cannot remove a ride, but the mosque admin can`() = runTest {
        app.signInAs("u-rahman")
        assertTrue(repo.removeRide("c2").isFailure)
        app.signInAs("u-admin") // Al-Noor admin, and c2 goes to Al-Noor's Jumuah
        assertTrue(repo.removeRide("c2").isSuccess)
    }

    @Test
    fun `drivers must confirm licence and insurance`() = runTest {
        app.signInAs("u-rahman")
        assertTrue(repo.offerRide(draft(date = today.plusDays(1)).copy(licenceAndInsurance = false)).isFailure)
    }

    @Test
    fun `one ride per driver per day`() = runTest {
        app.signInAs("u-rahman") // already drives to Taraweeh today (seed c1)
        assertTrue(repo.offerRide(draft("p-t2", date = today)).isFailure)
        assertTrue(repo.offerRide(draft("p-t2", date = today.plusDays(1))).isSuccess)
    }

    @Test
    fun `ride days follow the prayer`() {
        val places = repo.places.value
        assertEquals(14, rideDays(places.first { it.kind == PrayerKind.TARAWEEH }, today).size)
        val fridays = rideDays(places.first { it.kind == PrayerKind.JUMUAH }, today)
        assertEquals(3, fridays.size)
        assertTrue(fridays.all { it.dayOfWeek == DayOfWeek.FRIDAY })
        val eid = places.first { it.kind == PrayerKind.EID }
        assertEquals(listOf(eid.eidDate), rideDays(eid, today))
        assertTrue(rideDays(eid, eid.eidDate!!.plusDays(1)).isEmpty())
    }

    @Test
    fun `rider reports the driver and the mosque team can close it`() = runTest {
        app.signInAs("u-omar")
        repo.reportRide("c1", "u-rahman", "Drove too fast.").getOrThrow()
        val report = repo.rideReports.value.single()
        assertEquals("The Rahman family", report.aboutName)
        assertTrue(notices("u-admin").any { it.kind == NoticeKind.REPORT && it.placeId == "p-t1" })

        assertTrue(repo.resolveRideReport(report.id).isFailure) // a guest can't close it
        app.signInAs("u-admin")
        repo.resolveRideReport(report.id).getOrThrow()
        assertTrue(repo.rideReports.value.single().resolved)
    }

    @Test
    fun `only the driver can report a rider, and only one who asked`() = runTest {
        app.signInAs("u-aisha")
        assertTrue(repo.reportRide("c1", "u-omar", "Rude.").isFailure)
        app.signInAs("u-rahman")
        assertTrue(repo.reportRide("c1", "u-aisha", "Never asked.").isFailure)
        assertTrue(repo.reportRide("c1", "u-omar", "Did not show up.").isSuccess)
        assertTrue(repo.reportRide("c1", "u-omar", "   ").isFailure)
    }

    @Test
    fun `the team of the driver's mosque can remove a ride to another mosque`() = runTest {
        app.signInAs("u-rahman") // approved by Al-Noor (m1)
        val ride = repo.offerRide(draft("p-t2", date = today.plusDays(1))).getOrThrow() // Eastgate (m2)
        app.signInAs("u-admin") // Al-Noor admin
        assertTrue(repo.removeRide(ride.id).isSuccess)
    }

    @Test
    fun `blocking hides the driver and closes open ride requests`() = runTest {
        app.signInAs("u-rahman")
        repo.blockUser("u-omar").getOrThrow()
        assertEquals(RequestStatus.DECLINED, repo.rideRequests.value.first { it.id == "rr1" }.status)

        app.signInAs("u-omar")
        assertTrue(repo.requestRide("c1", 1, "").isFailure)
        val hidden = hiddenFor(app.currentUser.value, app.users.value)
        assertTrue(upcomingRides(repo.carpools.value, "p-t1", now, hidden).none { it.id == "c1" })
    }

    @Test
    fun `blocking a driver gives back an accepted seat`() = runTest {
        app.signInAs("u-aisha") // accepted on c2 (3 of 4 left)
        repo.blockUser("u-msa").getOrThrow()
        assertEquals(RequestStatus.CANCELLED, repo.rideRequests.value.first { it.id == "rr2" }.status)
        assertEquals(4, ride("c2").seatsLeft)
    }
}
