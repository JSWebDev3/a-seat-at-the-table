package com.seatatthetable.app.core.data

import com.seatatthetable.app.core.reminders.planReminders
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Table details, repeat iftars, the waitlist, sharing plans and trusted hosts. */
class TableFeaturesTest {

    private val today = LocalDate.of(2027, 2, 20) // a Saturday
    private var now: LocalDateTime = today.atTime(12, 0)
    private val repo = FakeRepository(clock = { now })

    private fun draft(date: LocalDate = today, seats: Int = 3) = SeatDraft(
        date = date, iftarTime = LocalTime.of(17, 56), area = "Downtown", address = "1 Main St",
        totalSeats = seats, notes = "", sistersOnly = false, familyFriendly = true,
        foods = setOf(FoodTag.VEGETARIAN), languages = setOf(Language.SOMALI), home = setOf(HomeTag.STEP_FREE),
    )

    private fun request(id: String) = repo.requests.value.first { it.id == id }
    private fun aisha() = repo.users.value.first { it.id == "u-aisha" }

    // ---------- Table details and filters ----------

    @Test
    fun `filters match languages, food and home`() {
        val all = repo.seats.value
        val user = aisha()
        val somali = visibleSeats(all, user, SeatFilters(languages = setOf(Language.SOMALI)), today)
        assertTrue(somali.isNotEmpty() && somali.all { Language.SOMALI in it.languages })
        val glutenFree = visibleSeats(all, user, SeatFilters(foods = setOf(FoodTag.GLUTEN_FREE, FoodTag.VEGETARIAN)), today)
        assertTrue(glutenFree.isNotEmpty() && glutenFree.all { it.foods.containsAll(setOf(FoodTag.GLUTEN_FREE, FoodTag.VEGETARIAN)) })
        val noPets = visibleSeats(all, user, SeatFilters(noPets = true, stepFree = true), today)
        assertTrue(noPets.isNotEmpty() && noPets.none { HomeTag.PETS in it.home } && noPets.all { HomeTag.STEP_FREE in it.home })
        assertEquals(4, SeatFilters(languages = setOf(Language.URDU), foods = setOf(FoodTag.NUT_FREE), stepFree = true, noPets = true).moreCount)
    }

    @Test
    fun `table details are saved with the seat and the guest's food needs with the request`() = runTest {
        repo.signInAs("u-rahman")
        val seat = repo.postSeat(draft()).getOrThrow()
        assertEquals(setOf(Language.SOMALI), seat.languages)
        assertEquals(setOf(HomeTag.STEP_FREE), seat.home)
        repo.signInAs("u-aisha")
        val r = repo.requestSeat(seat.id, 1, "Salaam", foodNeeds = "  Allergic to peanuts ").getOrThrow()
        assertEquals("Allergic to peanuts", r.foodNeeds)
        assertTrue(repo.requestSeat("s5", 1, "", foodNeeds = "x".repeat(201)).isFailure)
    }

    // ---------- Repeat ----------

    @Test
    fun `a host can post the same iftar on several days at once`() = runTest {
        repo.signInAs("u-rahman")
        val days = listOf(today.plusDays(6), today.plusDays(13), today.plusDays(4)) // Fridays and a Wednesday
        val posted = repo.postSeats(days.map { draft(date = it) }).getOrThrow()
        assertEquals(days.sorted(), posted.map { it.date })
        assertTrue(repo.postSeats(listOf(draft(), draft())).isFailure) // same day twice
    }

    @Test
    fun `nothing is posted if one of the days is wrong`() = runTest {
        repo.signInAs("u-rahman")
        val before = repo.seats.value.size
        assertTrue(repo.postSeats(listOf(draft(today.plusDays(1)), draft(today.minusDays(1)))).isFailure)
        assertEquals(before, repo.seats.value.size)
    }

    // ---------- Waitlist ----------

    @Test
    fun `a full iftar has a waitlist, and adding seats moves people up`() = runTest {
        repo.signInAs("u-aisha")
        assertTrue(repo.requestSeat("s6", 1, "").isFailure) // full
        assertTrue(repo.joinWaitlist("s5", 1, "").isFailure) // seats left: ask instead
        val waiting = repo.joinWaitlist("s6", 2, "Salaam", "Vegetarian please").getOrThrow()
        assertEquals(RequestStatus.WAITLISTED, waiting.status)
        assertEquals(1, waitlistPosition(waiting, repo.requests.value))
        assertTrue(repo.joinWaitlist("s6", 1, "").isFailure) // already waiting

        repo.signInAs("u-rahman")
        val s6 = repo.seats.value.first { it.id == "s6" }
        repo.updateSeat("s6", SeatDraft(s6.date, s6.iftarTime, s6.area, s6.address, 3, s6.notes, false, true)).getOrThrow()
        // Only 1 seat came free, Aisha needs 2: she keeps waiting.
        assertEquals(RequestStatus.WAITLISTED, request(waiting.id).status)
        repo.updateSeat("s6", SeatDraft(s6.date, s6.iftarTime, s6.area, s6.address, 4, s6.notes, false, true)).getOrThrow()
        assertEquals(RequestStatus.PENDING, request(waiting.id).status)
        assertTrue(repo.notices.value.any { it.userId == "u-aisha" && it.kind == NoticeKind.SEAT_OPENED })
        assertNull(waitlistPosition(request(waiting.id), repo.requests.value))
    }

    @Test
    fun `a cancelled guest's seats go to the next person on the waitlist`() = runTest {
        repo.signInAs("u-rahman")
        val seat = repo.postSeat(draft(seats = 1)).getOrThrow()
        repo.signInAs("u-omar")
        val omar = repo.requestSeat(seat.id, 1, "").getOrThrow()
        repo.signInAs("u-rahman")
        repo.respondToRequest(omar.id, accept = true).getOrThrow()
        repo.signInAs("u-aisha")
        val aishaWait = repo.joinWaitlist(seat.id, 1, "").getOrThrow()
        repo.signInAs("u-omar")
        repo.cancelRequest(omar.id).getOrThrow()
        assertEquals(RequestStatus.PENDING, request(aishaWait.id).status)
    }

    @Test
    fun `leaving the waitlist does not tell the host`() = runTest {
        repo.signInAs("u-aisha")
        val w = repo.joinWaitlist("s6", 1, "").getOrThrow()
        val before = repo.notices.value.count { it.userId == "u-rahman" }
        repo.cancelRequest(w.id).getOrThrow()
        assertEquals(before, repo.notices.value.count { it.userId == "u-rahman" })
    }

    // ---------- Share my plans ----------

    @Test
    fun `sharing plans turns on the home-safe reminder`() = runTest {
        now = today.minusDays(1).atTime(9, 0) // the morning of Aisha's accepted iftar (s0)
        val repo = FakeRepository(clock = { now })
        repo.signInAs("u-aisha")
        assertTrue(planReminders(repo).none { it.name.startsWith("home-") })
        assertTrue(repo.markPlansShared("r1").isFailure) // not hers
        repo.markPlansShared("r0").getOrThrow()
        val home = planReminders(repo).first { it.name == "home-s0" }
        val s0 = repo.seats.value.first { it.id == "s0" }
        assertEquals(s0.startsAt.plusHours(3), home.at)
    }

    @Test
    fun `plans can only be shared once accepted`() = runTest {
        repo.signInAs("u-aisha")
        val pending = repo.requestSeat("s5", 1, "").getOrThrow()
        assertTrue(repo.markPlansShared(pending.id).isFailure)
    }

    // ---------- Trusted host ----------

    @Test
    fun `thank-you notes make a trusted host`() = runTest {
        val rahman = hostStats("u-rahman", repo.seats.value, repo.requests.value, today)
        assertEquals(2, rahman.thankYous)
        assertFalse(rahman.trusted)
        assertEquals(4, rahman.guestsHosted) // 2 + 1 from older iftars, and Aisha yesterday
        assertTrue(hostStats("u-alnoor", repo.seats.value, repo.requests.value, today).trusted)

        repo.signInAs("u-aisha")
        repo.thankHost("r0", "Thank you!").getOrThrow()
        assertTrue(hostStats("u-rahman", repo.seats.value, repo.requests.value, today).trusted)
    }
}
