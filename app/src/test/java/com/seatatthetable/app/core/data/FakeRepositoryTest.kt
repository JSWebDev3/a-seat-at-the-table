package com.seatatthetable.app.core.data

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class FakeRepositoryTest {

    private val today = LocalDate.of(2027, 2, 20)
    private var now: LocalDateTime = today.atTime(12, 0)
    private val repo = FakeRepository(clock = { now })

    private fun draft(seats: Int = 3, date: LocalDate = today) = SeatDraft(
        date = date, iftarTime = LocalTime.of(17, 30), area = "Downtown", address = "1 Main St",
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
        val me = repo.createProfile("Kareem family", "kareem@demo.app", Role.HOST, "Downtown", "m1", HostType.FAMILY, isAdult = true).getOrThrow()
        assertEquals(Approval.PENDING, me.approval)
        assertTrue(repo.postSeat(draft()).isFailure)

        repo.signInAs("u-admin")
        repo.setApproval(me.id, Approval.APPROVED).getOrThrow()

        repo.signInAs(me.id)
        assertTrue(repo.postSeat(draft()).isSuccess)
    }

    @Test
    fun `new guest is approved right away`() = runTest {
        val guest = repo.createProfile("Sam", "sam@demo.app", Role.GUEST, "Eastgate", null, null, isAdult = true).getOrThrow()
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
        assertEquals(1, repo.reports.value.count { it.seatId == "s1" })
    }

    @Test
    fun `host can edit a seat but not below the seats already given out`() = runTest {
        repo.signInAs("u-rahman")
        val seat = repo.postSeat(draft(seats = 3)).getOrThrow()
        repo.signInAs("u-aisha")
        val r = repo.requestSeat(seat.id, 2, "").getOrThrow()
        repo.signInAs("u-rahman")
        repo.respondToRequest(r.id, accept = true).getOrThrow()

        assertTrue(repo.updateSeat(seat.id, draft(seats = 1)).isFailure)
        val updated = repo.updateSeat(seat.id, draft(seats = 5)).getOrThrow()
        assertEquals(3, updated.seatsLeft)
        assertTrue(repo.notices.value.any { it.userId == "u-aisha" && it.kind == NoticeKind.SEAT_CHANGED })

        repo.signInAs("u-msa")
        assertTrue(repo.updateSeat(seat.id, draft(seats = 6)).isFailure)
    }

    @Test
    fun `removing a seat closes active requests and tells the guests`() = runTest {
        repo.signInAs("u-aisha")
        val r = repo.requestSeat("s1", 1, "").getOrThrow()
        repo.signInAs("u-msa")
        assertTrue(repo.removeSeat("s1").isFailure)

        repo.signInAs("u-rahman")
        repo.removeSeat("s1").getOrThrow()
        assertTrue(repo.seats.value.first { it.id == "s1" }.removed)
        assertEquals(RequestStatus.HOST_CANCELLED, repo.requests.value.first { it.id == r.id }.status)
        assertEquals(RequestStatus.HOST_CANCELLED, repo.requests.value.first { it.id == "r1" }.status)
        assertTrue(repo.notices.value.any { it.userId == "u-aisha" && it.kind == NoticeKind.SEAT_REMOVED })
        assertTrue(repo.notices.value.any { it.userId == "u-omar" && it.kind == NoticeKind.SEAT_REMOVED })

        repo.signInAs("u-aisha")
        assertTrue(repo.requestSeat("s1", 1, "").isFailure)
    }

    @Test
    fun `mosque admin can remove a seat from their mosque only`() = runTest {
        repo.signInAs("u-admin")
        assertTrue(repo.removeSeat("s3").isFailure) // MSA seat belongs to mosque m2
        assertTrue(repo.removeSeat("s5").isSuccess)
        assertTrue(repo.notices.value.any { it.userId == "u-rahman" && it.kind == NoticeKind.SEAT_REMOVED })
    }

    @Test
    fun `guest can thank the host once, only after the iftar`() = runTest {
        repo.signInAs("u-rahman")
        val seat = repo.postSeat(draft(seats = 2)).getOrThrow()
        repo.signInAs("u-aisha")
        val r = repo.requestSeat(seat.id, 1, "").getOrThrow()
        assertTrue(repo.thankHost(r.id, "Thanks").isFailure) // not accepted yet
        repo.signInAs("u-rahman")
        repo.respondToRequest(r.id, accept = true).getOrThrow()

        repo.signInAs("u-aisha")
        assertTrue(repo.thankHost(r.id, "Thanks").isFailure) // 12:00, iftar is at 17:30
        now = today.atTime(19, 0)
        assertTrue(repo.thankHost(r.id, " ").isFailure)
        assertTrue(repo.thankHost(r.id, "JazakAllah khair!").isSuccess)
        assertTrue(repo.thankHost(r.id, "Again").isFailure)
        assertTrue(repo.notices.value.any { it.userId == "u-rahman" && it.kind == NoticeKind.THANK_YOU })
    }

    @Test
    fun `reports reach the mosque admin, who can close them`() = runTest {
        repo.signInAs("u-aisha")
        repo.reportSeat("s1", "Wrong address").getOrThrow()
        assertTrue(repo.notices.value.any { it.userId == "u-admin" && it.kind == NoticeKind.REPORT && it.seatId == "s1" })
        val report = repo.reports.value.first { it.seatId == "s1" }
        assertEquals("Aisha", report.reporterName)
        assertTrue(repo.resolveReport(report.id).isFailure)

        repo.signInAs("u-admin")
        repo.resolveReport(report.id).getOrThrow()
        assertTrue(repo.reports.value.first { it.id == report.id }.resolved)
    }

    @Test
    fun `requests and answers create notices, and they can be marked read`() = runTest {
        repo.signInAs("u-aisha")
        val r = repo.requestSeat("s2", 2, "").getOrThrow()
        assertTrue(repo.notices.value.any { it.userId == "u-alnoor" && it.kind == NoticeKind.NEW_REQUEST && !it.read })
        repo.signInAs("u-alnoor")
        repo.respondToRequest(r.id, accept = true).getOrThrow()
        repo.markNoticesRead().getOrThrow()
        assertTrue(repo.notices.value.filter { it.userId == "u-alnoor" }.all { it.read })
        assertTrue(repo.notices.value.any { it.userId == "u-aisha" && it.kind == NoticeKind.ACCEPTED && !it.read })
    }

    @Test
    fun `accounts are for people 18 or older`() = runTest {
        assertTrue(repo.createProfile("Young", "young@demo.app", Role.GUEST, "Downtown", null, null, isAdult = false).isFailure)
        assertTrue(repo.users.value.none { it.email == "young@demo.app" })
    }

    @Test
    fun `blocking closes open requests and stops new ones both ways`() = runTest {
        repo.signInAs("u-rahman") // Omar has a pending request (r1) on s1
        repo.blockUser("u-omar").getOrThrow()
        assertEquals(RequestStatus.DECLINED, repo.requests.value.first { it.id == "r1" }.status)

        repo.signInAs("u-omar") // Omar did not block, but Rahman did
        assertTrue(repo.requestSeat("s1", 1, "").isFailure)
        assertTrue(repo.requestSeat("s2", 1, "").isSuccess) // other hosts still fine
    }

    @Test
    fun `blocked hosts are hidden from the list until unblocked`() = runTest {
        repo.signInAs("u-aisha")
        repo.blockUser("u-rahman").getOrThrow()
        val me = repo.currentUser.value!!
        assertTrue(visibleSeats(repo.seats.value, me, SeatFilters(), today).none { it.hostId == "u-rahman" })

        repo.unblockUser("u-rahman").getOrThrow()
        val after = repo.currentUser.value!!
        assertTrue(visibleSeats(repo.seats.value, after, SeatFilters(), today).any { it.hostId == "u-rahman" })
    }

    @Test
    fun `cannot block yourself`() = runTest {
        repo.signInAs("u-aisha")
        assertTrue(repo.blockUser("u-aisha").isFailure)
    }
}
