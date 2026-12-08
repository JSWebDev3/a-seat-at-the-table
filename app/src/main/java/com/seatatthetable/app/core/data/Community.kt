package com.seatatthetable.app.core.data

import kotlinx.coroutines.flow.StateFlow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/** Prayers people gather for, beyond iftar. */
enum class PrayerKind(val label: String) {
    TARAWEEH("Taraweeh"),
    JUMUAH("Jumuah"),
    EID("Eid Salah"),
}

/**
 * A place where a prayer is held. Mosques and Eid grounds are public places, so the address is shown to everyone.
 * [times] are the start times (Jumuah and Eid often have more than one).
 */
data class PrayerPlace(
    val id: String,
    val kind: PrayerKind,
    val name: String,
    val mosqueId: String?,
    val area: String,
    val address: String,
    val times: List<LocalTime>,
    /** Only for Eid: the day of the prayer. */
    val eidDate: LocalDate? = null,
    val notes: String = "",
    val sistersSection: Boolean = true,
    val wheelchairAccess: Boolean = false,
    val parking: String = "",
)

/**
 * A free ride to a prayer place, offered by a driver their mosque has approved.
 * [pickupPoint] is shared only with the driver and accepted riders, like a host's address.
 */
data class Carpool(
    val id: String,
    val placeId: String,
    val driverId: String,
    val driverName: String,
    val date: LocalDate,
    val leaveAt: LocalTime,
    /** Shown to everyone. */
    val fromArea: String,
    /** Shown only to the driver and accepted riders. */
    val pickupPoint: String,
    val totalSeats: Int,
    val seatsLeft: Int,
    val sistersOnly: Boolean = false,
    val returnRide: Boolean = false,
    val notes: String = "",
    val removed: Boolean = false,
) {
    val leavesAt: LocalDateTime get() = date.atTime(leaveAt)
    val taken: Int get() = totalSeats - seatsLeft
}

data class RideRequest(
    val id: String,
    val carpoolId: String,
    val riderId: String,
    val riderName: String,
    val seats: Int,
    val message: String,
    val status: RequestStatus = RequestStatus.PENDING,
) {
    val isActive: Boolean get() = status == RequestStatus.PENDING || status == RequestStatus.ACCEPTED
}

/** What a driver fills in to offer a ride. */
data class RideDraft(
    val placeId: String,
    val date: LocalDate,
    val leaveAt: LocalTime,
    val fromArea: String,
    val pickupPoint: String,
    val totalSeats: Int,
    val sistersOnly: Boolean,
    val returnRide: Boolean,
    val notes: String,
    /** The driver confirms a valid licence and car insurance. Required. */
    val licenceAndInsurance: Boolean = false,
)

/** Prayer places and carpools. Kept apart from iftars so each part stays small. */
interface CommunityRepository {
    val places: StateFlow<List<PrayerPlace>>
    val carpools: StateFlow<List<Carpool>>
    val rideRequests: StateFlow<List<RideRequest>>

    suspend fun offerRide(draft: RideDraft): Result<Carpool>
    /** The driver, or the admin of the place's mosque, can remove a ride. Riders who asked are told. */
    suspend fun removeRide(carpoolId: String): Result<Unit>
    suspend fun requestRide(carpoolId: String, seats: Int, message: String): Result<RideRequest>
    suspend fun answerRide(requestId: String, accept: Boolean): Result<Unit>
    suspend fun cancelRide(requestId: String): Result<Unit>
}

/** Drivers are checked the same way as hosts: an approved host, or a mosque admin. */
fun canOfferRides(user: User?): Boolean = user != null && (user.canPostSeats || user.isMosqueAdmin)

/** True if this user may see where the ride picks people up. */
fun canSeePickup(user: User?, carpool: Carpool, requests: List<RideRequest>): Boolean {
    if (user == null) return false
    if (carpool.driverId == user.id) return true
    return requests.any { it.carpoolId == carpool.id && it.riderId == user.id && it.status == RequestStatus.ACCEPTED }
}

/**
 * Days a driver can pick for a ride to [place]:
 * Taraweeh any of the next 14 nights, Jumuah the next 3 Fridays, Eid only the Eid day.
 */
fun rideDays(place: PrayerPlace, today: LocalDate): List<LocalDate> = when (place.kind) {
    PrayerKind.TARAWEEH -> (0L..13L).map { today.plusDays(it) }
    PrayerKind.JUMUAH -> {
        val first = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY))
        (0L..2L).map { first.plusWeeks(it) }
    }
    PrayerKind.EID -> listOfNotNull(place.eidDate?.takeIf { !it.isBefore(today) })
}

/** Rides still worth showing: not removed and not left yet, soonest first. */
fun upcomingRides(carpools: List<Carpool>, placeId: String, now: LocalDateTime): List<Carpool> =
    carpools.filter { it.placeId == placeId && !it.removed && it.leavesAt.isAfter(now) }
        .sortedBy { it.leavesAt }
