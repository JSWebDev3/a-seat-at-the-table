package com.seatatthetable.app.core.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.UUID

/**
 * In-memory prayer places and carpools with demo data. All carpool rules live here so they can be
 * unit tested and copied into the real backend. Uses [app] for the signed-in user and for updates.
 */
class FakeCommunityRepository(
    private val app: AppRepository,
    private val clock: () -> LocalDateTime = { LocalDateTime.now() },
    seed: Boolean = true,
    private val latencyMs: Long = 0,
) : CommunityRepository {

    private val _places = MutableStateFlow<List<PrayerPlace>>(emptyList())
    private val _carpools = MutableStateFlow<List<Carpool>>(emptyList())
    private val _rideRequests = MutableStateFlow<List<RideRequest>>(emptyList())
    private val _rideReports = MutableStateFlow<List<RideReport>>(emptyList())

    override val places: StateFlow<List<PrayerPlace>> = _places.asStateFlow()
    override val carpools: StateFlow<List<Carpool>> = _carpools.asStateFlow()
    override val rideRequests: StateFlow<List<RideRequest>> = _rideRequests.asStateFlow()
    override val rideReports: StateFlow<List<RideReport>> = _rideReports.asStateFlow()

    init {
        if (seed) seedDemoData()
    }

    override suspend fun offerRide(draft: RideDraft): Result<Carpool> = act {
        val me = requireSignedIn()
        check(canOfferRides(me)) { "Drivers must be approved by a partner mosque first." }
        val place = findPlace(draft.placeId)
        require(draft.date in rideDays(place, today())) {
            when (place.kind) {
                PrayerKind.JUMUAH -> "Jumuah rides must be on a Friday."
                PrayerKind.EID -> "Eid rides must be on the day of Eid."
                PrayerKind.TARAWEEH -> "Please pick a night in the next two weeks."
            }
        }
        require(draft.date.atTime(draft.leaveAt).isAfter(clock())) { "That time has already passed." }
        require(draft.totalSeats in 1..MAX_RIDE_SEATS) { "Seats must be between 1 and $MAX_RIDE_SEATS." }
        require(draft.fromArea.isNotBlank()) { "Please add the area you leave from." }
        require(draft.pickupPoint.isNotBlank()) { "Please add the pickup point." }
        require(draft.licenceAndInsurance) { "Please confirm you have a valid licence and car insurance." }
        // Ontario treats a car as a carpool (not a taxi) when the driver makes one trip a day and rides are not for profit.
        check(_carpools.value.none { it.driverId == me.id && it.date == draft.date && !it.removed }) {
            "You already offer a ride that day. Drivers can offer one ride a day."
        }
        val carpool = Carpool(
            id = newId(),
            placeId = place.id,
            driverId = me.id,
            driverName = me.name,
            date = draft.date,
            leaveAt = draft.leaveAt,
            fromArea = draft.fromArea.trim(),
            pickupPoint = draft.pickupPoint.trim(),
            totalSeats = draft.totalSeats,
            seatsLeft = draft.totalSeats,
            sistersOnly = draft.sistersOnly,
            returnRide = draft.returnRide,
            notes = draft.notes.trim().take(MAX_NOTE),
        )
        _carpools.update { it + carpool }
        carpool
    }

    override suspend fun removeRide(carpoolId: String): Result<Unit> = act {
        val me = requireSignedIn()
        val carpool = findCarpool(carpoolId)
        val place = findPlace(carpool.placeId)
        check(carpool.driverId == me.id || canManageRide(me, place, user(carpool.driverId))) { "Only the driver or the mosque team can remove this ride." }
        check(!carpool.removed) { "This ride was already removed." }
        replaceCarpool(carpool.copy(removed = true))
        activeRequests(carpool.id).forEach { r ->
            replaceRequest(r.copy(status = RequestStatus.HOST_CANCELLED))
            app.addNotice(
                r.riderId, NoticeKind.RIDE_REMOVED,
                "${carpool.driverName} cancelled the ride to ${place.name} ${day(carpool.date)}.",
                placeId = place.id,
            )
        }
    }

    override suspend fun requestRide(carpoolId: String, seats: Int, message: String): Result<RideRequest> = act {
        val me = requireSignedIn()
        val carpool = findCarpool(carpoolId)
        val place = findPlace(carpool.placeId)
        check(carpool.driverId != me.id) { "This is your own ride." }
        check(!carpool.removed) { "This ride was cancelled." }
        check(carpool.leavesAt.isAfter(clock())) { "This ride has already left." }
        check(!blockedBetween(me, user(carpool.driverId))) { "This ride is not available." }
        require(seats in 1..MAX_RIDE_PARTY) { "You can ask for 1 to $MAX_RIDE_PARTY seats." }
        check(seats <= carpool.seatsLeft) {
            if (carpool.seatsLeft == 0) "This ride is full." else "Only ${carpool.seatsLeft} seats are left."
        }
        check(_rideRequests.value.none { it.carpoolId == carpoolId && it.riderId == me.id && it.isActive }) {
            "You already asked for this ride."
        }
        val request = RideRequest(newId(), carpoolId, me.id, me.name, seats, message.trim().take(MAX_NOTE))
        _rideRequests.update { it + request }
        app.addNotice(
            carpool.driverId, NoticeKind.RIDE_REQUEST,
            "${me.name} asked for ${people(seats)} in your ride to ${place.name} ${day(carpool.date)}.",
            placeId = place.id,
        )
        request
    }

    override suspend fun answerRide(requestId: String, accept: Boolean): Result<Unit> = act {
        val me = requireSignedIn()
        val request = findRequest(requestId)
        val carpool = findCarpool(request.carpoolId)
        val place = findPlace(carpool.placeId)
        check(carpool.driverId == me.id) { "Only the driver can answer this request." }
        check(request.status == RequestStatus.PENDING) { "This request was already answered." }
        check(!carpool.removed) { "This ride was cancelled." }
        if (accept) {
            check(request.seats <= carpool.seatsLeft) { "Not enough seats left in your car." }
            replaceCarpool(carpool.copy(seatsLeft = carpool.seatsLeft - request.seats))
            replaceRequest(request.copy(status = RequestStatus.ACCEPTED))
            app.addNotice(
                request.riderId, NoticeKind.RIDE_ACCEPTED,
                "${carpool.driverName} accepted you for the ride to ${place.name} ${day(carpool.date)}. You can now see the pickup point.",
                placeId = place.id,
            )
        } else {
            replaceRequest(request.copy(status = RequestStatus.DECLINED))
            app.addNotice(
                request.riderId, NoticeKind.RIDE_DECLINED,
                "${carpool.driverName} can't take you to ${place.name} ${day(carpool.date)}. Try another ride.",
                placeId = place.id,
            )
        }
    }

    override suspend fun cancelRide(requestId: String): Result<Unit> = act {
        val me = requireSignedIn()
        val request = findRequest(requestId)
        check(request.riderId == me.id) { "Only the rider can cancel this request." }
        check(request.isActive) { "This request is not active." }
        val carpool = findCarpool(request.carpoolId)
        val place = findPlace(carpool.placeId)
        if (request.status == RequestStatus.ACCEPTED) {
            // Give the seats back to the driver.
            replaceCarpool(carpool.copy(seatsLeft = (carpool.seatsLeft + request.seats).coerceAtMost(carpool.totalSeats)))
        }
        replaceRequest(request.copy(status = RequestStatus.CANCELLED))
        app.addNotice(
            carpool.driverId, NoticeKind.RIDE_CANCELLED,
            "${me.name} no longer needs the ride to ${place.name} ${day(carpool.date)}.",
            placeId = place.id,
        )
    }

    // ---------- Reports and blocking ----------

    override suspend fun reportRide(carpoolId: String, aboutUserId: String, reason: String): Result<Unit> = act {
        val me = requireSignedIn()
        val carpool = findCarpool(carpoolId)
        val place = findPlace(carpool.placeId)
        require(aboutUserId != me.id) { "You can't report yourself." }
        val aboutName = if (aboutUserId == carpool.driverId) {
            carpool.driverName
        } else {
            // Only the driver can report a rider, and only one who asked for this ride.
            check(carpool.driverId == me.id) { "You can report the driver of this ride." }
            requireNotNull(_rideRequests.value.lastOrNull { it.carpoolId == carpoolId && it.riderId == aboutUserId }) {
                "This person did not ask for your ride."
            }.riderName
        }
        val text = reason.trim()
        require(text.isNotEmpty()) { "Please tell us what happened." }
        require(text.length <= MAX_NOTE) { "Please keep it under $MAX_NOTE characters." }
        _rideReports.update { it + RideReport(newId(), carpoolId, aboutUserId, aboutName, me.id, me.name, text, clock()) }
        val driver = user(carpool.driverId)
        app.users.value.filter { canManageRide(it, place, driver) && it.id != me.id }.forEach {
            app.addNotice(it.id, NoticeKind.REPORT, "New report about a ride to ${place.name}. Please take a look.", placeId = place.id)
        }
    }

    override suspend fun resolveRideReport(reportId: String): Result<Unit> = act {
        val me = requireSignedIn()
        val report = requireNotNull(_rideReports.value.firstOrNull { it.id == reportId }) { "Report not found." }
        val carpool = findCarpool(report.carpoolId)
        check(canManageRide(me, findPlace(carpool.placeId), user(carpool.driverId))) { "Only the mosque team can close the report." }
        _rideReports.update { list -> list.map { if (it.id == reportId) it.copy(resolved = true) else it } }
    }

    override suspend fun blockUser(userId: String): Result<Unit> {
        val me = app.currentUser.value?.id ?: return Result.failure(IllegalStateException("Please sign in first."))
        return app.blockUser(userId).mapCatching {
            // Close open ride requests both ways. Nobody is told who blocked whom.
            _rideRequests.value.filter { it.isActive }.forEach { r ->
                val carpool = findCarpool(r.carpoolId)
                if (setOf(carpool.driverId, r.riderId) != setOf(me, userId)) return@forEach
                if (r.status == RequestStatus.ACCEPTED) {
                    replaceCarpool(carpool.copy(seatsLeft = (carpool.seatsLeft + r.seats).coerceAtMost(carpool.totalSeats)))
                }
                if (carpool.driverId == me) {
                    replaceRequest(r.copy(status = RequestStatus.DECLINED))
                    val place = findPlace(carpool.placeId)
                    app.addNotice(
                        r.riderId, NoticeKind.RIDE_DECLINED,
                        "${carpool.driverName} can't take you to ${place.name} ${day(carpool.date)}. Try another ride.",
                        placeId = place.id,
                    )
                } else {
                    replaceRequest(r.copy(status = RequestStatus.CANCELLED))
                }
            }
        }
    }

    // ---------- Saving on the phone ----------

    /** Every change to places and rides. [LocalStore] listens to this and saves a [snapshot]. */
    val changes: Flow<Any?> = merge(_places, _carpools, _rideRequests, _rideReports)

    fun snapshot(): CommunityData = CommunityData(
        places = _places.value,
        carpools = _carpools.value,
        rideRequests = _rideRequests.value,
        rideReports = _rideReports.value,
    )

    fun restore(data: CommunityData) {
        _places.value = data.places
        _carpools.value = data.carpools
        _rideRequests.value = data.rideRequests
        _rideReports.value = data.rideReports
    }

    /** Back to the starting demo places and rides. */
    fun resetToDemo() {
        _rideReports.value = emptyList()
        seedDemoData()
    }

    // ---------- Helpers ----------

    private suspend fun <T> act(block: () -> T): Result<T> {
        if (latencyMs > 0) delay(latencyMs)
        return runCatching(block)
    }

    private fun today(): LocalDate = clock().toLocalDate()

    private fun requireSignedIn(): User =
        checkNotNull(app.currentUser.value?.let { cur -> app.users.value.firstOrNull { it.id == cur.id } }) {
            "Please sign in first."
        }

    private fun user(id: String): User? = app.users.value.firstOrNull { it.id == id }
    private fun findPlace(id: String) = requireNotNull(_places.value.firstOrNull { it.id == id }) { "Place not found." }
    private fun findCarpool(id: String) = requireNotNull(_carpools.value.firstOrNull { it.id == id }) { "Ride not found." }
    private fun findRequest(id: String) = requireNotNull(_rideRequests.value.firstOrNull { it.id == id }) { "Request not found." }
    private fun activeRequests(carpoolId: String) = _rideRequests.value.filter { it.carpoolId == carpoolId && it.isActive }

    private fun replaceCarpool(c: Carpool) = _carpools.update { list -> list.map { if (it.id == c.id) c else it } }
    private fun replaceRequest(r: RideRequest) = _rideRequests.update { list -> list.map { if (it.id == r.id) r else it } }

    private fun day(date: LocalDate): String = when (date) {
        today() -> "today"
        today().plusDays(1) -> "tomorrow"
        else -> "on " + date.format(DAY_FORMAT)
    }

    private fun people(n: Int) = if (n == 1) "1 seat" else "$n seats"
    private fun newId() = UUID.randomUUID().toString()

    private fun seedDemoData() {
        val now = clock()
        val d0 = now.toLocalDate()
        // Tonight's Taraweeh ride, or tomorrow's if tonight's has already left.
        val taraweehDay = if (now.toLocalTime().isBefore(LocalTime.of(19, 30))) d0 else d0.plusDays(1)
        val friday = d0.with(TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY)).let {
            if (it == d0 && now.toLocalTime().isAfter(LocalTime.of(12, 30))) it.plusWeeks(1) else it
        }
        val eid = d0.plusDays(6)

        _places.value = listOf(
            PrayerPlace(
                "p-t1", PrayerKind.TARAWEEH, "Al-Noor Community Masjid", "m1", "Downtown", "250 King St W, main hall",
                listOf(LocalTime.of(20, 15)), notes = "20 rakat with a short reminder after 8. Dates and water after.",
                wheelchairAccess = true, parking = "Small lot. Street parking after 6 PM.",
            ),
            PrayerPlace(
                "p-t2", PrayerKind.TARAWEEH, "Eastgate Islamic Centre", "m2", "Eastgate", "18 Gatehouse Rd",
                listOf(LocalTime.of(20, 30)), notes = "8 rakat. Youth halaqa on Fridays after Taraweeh.",
                parking = "Large lot behind the centre.",
            ),
            PrayerPlace(
                "p-t3", PrayerKind.TARAWEEH, "Northside Masjid", "m3", "Northside", "91 Finch Ave",
                listOf(LocalTime.of(20, 20)), notes = "20 rakat. Khatm of the Quran on the 27th night.",
                wheelchairAccess = true,
            ),
            PrayerPlace(
                "p-j1", PrayerKind.JUMUAH, "Al-Noor Community Masjid", "m1", "Downtown", "250 King St W, main hall",
                listOf(LocalTime.of(13, 15), LocalTime.of(14, 15)), notes = "Two khutbahs. English, then Arabic and English.",
                wheelchairAccess = true, parking = "Very busy. Carpooling helps a lot.",
            ),
            PrayerPlace(
                "p-j2", PrayerKind.JUMUAH, "City University prayer room", null, "Eastgate", "Student Centre, Room 210",
                listOf(LocalTime.of(13, 30)), notes = "Run by the MSA. Open to everyone.", sistersSection = true,
            ),
            PrayerPlace(
                "p-j3", PrayerKind.JUMUAH, "Northside Masjid", "m3", "Northside", "91 Finch Ave",
                listOf(LocalTime.of(13, 30)),
            ),
            PrayerPlace(
                "p-e1", PrayerKind.EID, "Eid in the Park (Al-Noor)", "m1", "Downtown", "Coronation Park, south field",
                listOf(LocalTime.of(8, 0), LocalTime.of(9, 30)), eidDate = eid,
                notes = "Outdoor prayer. Bring a prayer mat. Moves to the masjid if it rains.", wheelchairAccess = true,
                parking = "Lots fill up early. Please carpool.",
            ),
            PrayerPlace(
                "p-e2", PrayerKind.EID, "Eastgate Islamic Centre", "m2", "Eastgate", "18 Gatehouse Rd",
                listOf(LocalTime.of(7, 30), LocalTime.of(9, 0), LocalTime.of(10, 30)), eidDate = eid,
                notes = "Three prayers. Breakfast for families after the second one.",
            ),
        )
        _carpools.value = listOf(
            Carpool(
                "c1", "p-t1", "u-rahman", "The Rahman family", taraweehDay, LocalTime.of(19, 55), "Downtown",
                "Corner of Cedar Lane and Bay St, by the bus shelter", totalSeats = 3, seatsLeft = 3,
                returnRide = true, notes = "Minivan. We come back right after witr.",
            ),
            Carpool(
                "c2", "p-j1", "u-msa", "City University MSA", friday, LocalTime.of(12, 40), "Eastgate",
                "Student Centre front doors", totalSeats = 4, seatsLeft = 3, returnRide = true,
                notes = "For students and staff. Back on campus by 2:30.",
            ),
            Carpool(
                "c3", "p-e1", "u-alnoor", "Al-Noor Community Iftar", eid, LocalTime.of(7, 15), "Eastgate",
                "Eastgate Library parking lot", totalSeats = 6, seatsLeft = 6, sistersOnly = true,
                notes = "Sisters' van, driven by a sister volunteer.",
            ),
        )
        _rideRequests.value = listOf(
            RideRequest("rr1", "c1", "u-omar", "Omar", 1, "Salaam! Could you pick me up on the way?"),
            RideRequest("rr2", "c2", "u-aisha", "Aisha", 1, "Thank you!", RequestStatus.ACCEPTED),
        )
    }

    companion object {
        const val MAX_RIDE_SEATS = 6
        const val MAX_RIDE_PARTY = 3
        const val MAX_NOTE = 300
        private val DAY_FORMAT = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
    }
}
