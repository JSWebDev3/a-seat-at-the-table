package com.seatatthetable.app.core.data

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FakeRepositoryTest {

    private val today = LocalDate.of(2027, 2, 20)
    private val repo = FakeRepository(today = { today })

    private fun draft(seats: Int = 3, date: LocalDate = today) = SeatDraft(
        date = date, iftarTime = "5:30 PM", area = "Downtown", address = "1 Main St",
        totalSeats = seats, notes = "", sistersOnly = false, familyFriendly = true,
    )

    @Test
    fun `new email needs a profile, known email signs in`() = runTest {
        assertEquals(SignInResult.NeedsProfile, repo.signIn("new@person.app").getOrThrow())
        val known = repo.signIn("AISHA@demo.app").getOrThrow()
        assertTrue(known is SignInResult.Existing)
        assertEquals("u-aisha", repo.currentUser.value?.id)
    }

    @Test
    fun `new host starts pending and cannot post until approved`() = runTest {
        val me = repo.createProfile("Kareem family", "kareem@demo.app", Role.HOST, "Downtown", "m1", HostType.FAMILY).getOrThrow()
        assertEquals(Approval.PENDING, me.approval)
        assertTrue(repo.postSeat(draft()).isFailure)

        repo.signInAs("u-admin")
        repo.setApproval(me.id, Approval.APPROVED).getOrThrow()

        repo.signInAs(me.id)
        assertTrue(repo.postSeat(draft()).isSuccess)
    }

    @Test
    fun `new guest is approved right away`() = runTest {
        val guest = repo.createProfile("Sam", "sam@demo.app", Role.GUEST, "Eastgate", null, null).getOrThrow()
        assertEquals(Approval.APPROVED, guest.approval)
    }

    @Test
    fun `only the host's own mosque admin can approve`() = runTest {
        repo.signInAs("u-aisha")
        assertTrue(repo.setApproval("u-ali", Approval.APPROVED).isFailure)
        repo.signInAs("u-admin")
        assertTrue(repo.setApproval("u-msa", Approval.APPROVED).isFailure) // MSA chose mosque m2
        assertTrue(repo.setApproval("u-ali", Approval.APPROVED).isSuccess)
    }

    @Test
    fun `cannot post a seat in the past`() = runTest {
        repo.signInAs("u-rahman")
        assertTrue(repo.postSeat(draft(date = today.minusDays(1))).isFailure)
    }

    @Test
    fun `address is hidden until the request is accepted`() = runTest {
        repo.signInAs("u-rahman")
        val seat = repo.postSeat(draft(seats = 2)).getOrThrow()
        val aisha = repo.users.value.first { it.id == "u-aisha" }
        assertFalse(canSeeAddress(aisha, seat, repo.requests.value))

        repo.signInAs("u-aisha")
        val request = repo.requestSeat(seat.id, 1, "Salaam").getOrThrow()
        assertFalse(canSeeAddress(aisha, seat, repo.requests.value))

        repo.signInAs("u-rahman")
        repo.respondToRequest(request.id, accept = true).getOrThrow()
        assertTrue(canSeeAddress(aisha, seat, repo.requests.value))
        assertEquals(1, repo.seats.value.first { it.id == seat.id }.seatsLeft)
    }

    @Test
    fun `accepting more people than seats left fails`() = runTest {
        repo.signInAs("u-rahman")
        val seat = repo.postSeat(draft(seats = 2)).getOrThrow()
        repo.signInAs("u-aisha")
        val r1 = repo.requestSeat(seat.id, 2, "").getOrThrow()
        repo.signInAs("u-omar")
        val r2 = repo.requestSeat(seat.id, 1, "").getOrThrow()

        repo.signInAs("u-rahman")
        repo.respondToRequest(r1.id, accept = true).getOrThrow()
        assertTrue(repo.respondToRequest(r2.id, accept = true).isFailure)
    }

    @Test
    fun `guest cannot request the same seat twice or more than seats left`() = runTest {
        repo.signInAs("u-rahman")
        val seat = repo.postSeat(draft(seats = 2)).getOrThrow()
        repo.signInAs("u-aisha")
        assertTrue(repo.requestSeat(seat.id, 3, "").isFailure)
        assertTrue(repo.requestSeat(seat.id, 1, "").isSuccess)
        assertTrue(repo.requestSeat(seat.id, 1, "").isFailure)
    }

    @Test
    fun `hosts cannot request seats and only the host can answer`() = runTest {
        repo.signInAs("u-msa")
        assertTrue(repo.requestSeat("s1", 1, "").isFailure)
        // r1 is Omar's request on the Rahman family's seat.
        assertTrue(repo.respondToRequest("r1", accept = true).isFailure)
    }

    @Test
    fun `cancelling an accepted request gives the seats back`() = runTest {
        repo.signInAs("u-rahman")
        val seat = repo.postSeat(draft(seats = 3)).getOrThrow()
        repo.signInAs("u-aisha")
        val r = repo.requestSeat(seat.id, 2, "").getOrThrow()
        repo.signInAs("u-rahman")
        repo.respondToRequest(r.id, accept = true).getOrThrow()
        assertEquals(1, repo.seats.value.first { it.id == seat.id }.seatsLeft)

        repo.signInAs("u-aisha")
        repo.cancelRequest(r.id).getOrThrow()
        assertEquals(3, repo.seats.value.first { it.id == seat.id }.seatsLeft)
        assertEquals(RequestStatus.CANCELLED, repo.requests.value.first { it.id == r.id }.status)
    }

    @Test
    fun `report needs a reason`() = runTest {
        repo.signInAs("u-aisha")
        assertTrue(repo.reportSeat("s1", " ").isFailure)
        assertTrue(repo.reportSeat("s1", "Host asked for money").isSuccess)
        assertEquals(1, repo.reports.value.size)
    }
}
