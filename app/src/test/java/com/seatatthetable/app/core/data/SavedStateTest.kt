package com.seatatthetable.app.core.data

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** The saved file must bring back exactly what was there before the app closed. */
class SavedStateTest {

    private val today = LocalDate.of(2027, 2, 20) // a Saturday
    private val now: LocalDateTime = today.atTime(12, 0)
    private val app = FakeRepository(clock = { now })
    private val community = FakeCommunityRepository(app, clock = { now })

    private fun saveAndLoad(): Pair<FakeRepository, FakeCommunityRepository> {
        val text = SavedStateJson.encode(SavedState(SavedState.VERSION, app.snapshot(), community.snapshot()))
        val loaded = SavedStateJson.decode(text)
        val app2 = FakeRepository(clock = { now }, seed = false)
        val community2 = FakeCommunityRepository(app2, clock = { now }, seed = false)
        app2.restore(requireNotNull(loaded.app))
        community2.restore(requireNotNull(loaded.community))
        return app2 to community2
    }

    @Test
    fun `new seats, requests, rides and the signed-in person survive a restart`() = runTest {
        app.signInAs("u-rahman")
        val seat = app.postSeat(
            SeatDraft(today.plusDays(1), LocalTime.of(16, 50), "Downtown", "12 Cedar Lane", 5, "Lentil soup", false, true),
        ).getOrThrow()
        community.offerRide(
            RideDraft("p-t1", today.plusDays(3), LocalTime.of(19, 50), "Downtown", "Library", 3, false, true, "", licenceAndInsurance = true),
        ).getOrThrow()
        app.signInAs("u-aisha")
        app.requestSeat(seat.id, 2, "Salaam!").getOrThrow()
        app.blockUser("u-omar").getOrThrow()

        val (app2, community2) = saveAndLoad()

        assertEquals(app.users.value, app2.users.value)
        assertEquals(app.seats.value, app2.seats.value)
        assertEquals(app.requests.value, app2.requests.value)
        assertEquals(app.reports.value, app2.reports.value)
        assertEquals(app.notices.value, app2.notices.value)
        assertEquals(app.mosques.value, app2.mosques.value)
        assertEquals(community.places.value, community2.places.value)
        assertEquals(community.carpools.value, community2.carpools.value)
        assertEquals(community.rideRequests.value, community2.rideRequests.value)
        assertEquals("u-aisha", app2.currentUser.value?.id)
        assertTrue("u-omar" in app2.currentUser.value!!.blockedIds)
    }

    @Test
    fun `the rules still work on loaded data`() = runTest {
        val (app2, _) = saveAndLoad()
        app2.signInAs("u-aisha")
        assertTrue(app2.requestSeat("s5", 1, "Salaam").isSuccess)
        assertTrue(app2.requestSeat("s5", 1, "Again").isFailure) // already asked
    }

    @Test
    fun `reset brings back the demo data and signs out`() = runTest {
        app.signInAs("u-rahman")
        app.removeSeat("s5").getOrThrow()
        community.resetToDemo()
        app.resetToDemo()
        assertNull(app.currentUser.value)
        assertTrue(app.seats.value.none { it.removed })
        assertEquals(FakeRepository(clock = { now }).seats.value.map { it.id }, app.seats.value.map { it.id })
    }

    @Test
    fun `unknown fields in the file are skipped`() {
        val text = """{"version":1,"somethingNew":true,"app":{"currentUserId":"u-aisha","extra":[1,2]}}"""
        val loaded = SavedStateJson.decode(text)
        assertEquals("u-aisha", loaded.app?.currentUserId)
    }
}
