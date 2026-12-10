@file:UseSerializers(LocalDateAsString::class, LocalTimeAsString::class, LocalDateTimeAsString::class)

package com.seatatthetable.app.core.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

enum class Role { GUEST, HOST }

enum class HostType(val label: String) {
    FAMILY("Family"),
    MOSQUE("Mosque"),
    MSA("Student group (MSA)"),
}

/** A host must be approved by a partner mosque before they can post seats. */
enum class Approval { PENDING, APPROVED, REJECTED }

/**
 * HOST_CANCELLED: the host (or the mosque team) removed the iftar after the guest asked.
 * WAITLISTED: the iftar was full. When seats free up, the first who fit move to PENDING and the host decides.
 */
enum class RequestStatus { PENDING, ACCEPTED, DECLINED, CANCELLED, HOST_CANCELLED, WAITLISTED }

/** Food the host can offer. All food is expected to be halal. */
enum class FoodTag(val label: String) {
    VEGETARIAN("Vegetarian options"),
    NUT_FREE("Nut-free"),
    GLUTEN_FREE("Gluten-free options"),
    DAIRY_FREE("Dairy-free options"),
}

/** Languages spoken at the table. Helps newcomers feel at home. */
enum class Language(val label: String) {
    ENGLISH("English"),
    ARABIC("Arabic"),
    URDU("Urdu"),
    SOMALI("Somali"),
    BENGALI("Bengali"),
    FRENCH("French"),
    TURKISH("Turkish"),
}

/** Things about the home a guest may need to know first (allergies, wheelchairs, little ones). */
enum class HomeTag(val label: String) {
    STEP_FREE("Step-free entry"),
    PETS("Pets at home"),
    SMALL_KIDS("Small kids at home"),
}

@Serializable
data class Mosque(
    val id: String,
    val name: String,
    val area: String,
)

@Serializable
data class User(
    val id: String,
    val name: String,
    val email: String,
    val role: Role,
    val area: String,
    val mosqueId: String? = null,
    val hostType: HostType? = null,
    val approval: Approval = Approval.APPROVED,
    /** Guest safety option: only show iftars hosted by a mosque. */
    val mosqueIftarOnly: Boolean = false,
    /** Demo stand-in for a mosque admin who approves hosts. */
    val isMosqueAdmin: Boolean = false,
    /** People this user blocked. They don't see each other's iftars or rides and can't ask each other. */
    val blockedIds: Set<String> = emptySet(),
) {
    val canPostSeats: Boolean get() = role == Role.HOST && approval == Approval.APPROVED
}

/** True if either person blocked the other. Blocking works both ways. */
fun blockedBetween(a: User?, b: User?): Boolean =
    a != null && b != null && (b.id in a.blockedIds || a.id in b.blockedIds)

@Serializable
data class Seat(
    val id: String,
    val hostId: String,
    val hostName: String,
    val hostType: HostType,
    val mosqueId: String,
    val date: LocalDate,
    val iftarTime: LocalTime,
    /** Shown to everyone. */
    val area: String,
    /** Shown only to the host and to guests whose request was accepted. */
    val address: String,
    val totalSeats: Int,
    val seatsLeft: Int,
    val notes: String = "",
    val sistersOnly: Boolean = false,
    val familyFriendly: Boolean = false,
    /** Removed by the host or the mosque team. Kept so guests can see what happened. */
    val removed: Boolean = false,
    val foods: Set<FoodTag> = emptySet(),
    val languages: Set<Language> = emptySet(),
    val home: Set<HomeTag> = emptySet(),
) {
    val isMosqueIftar: Boolean get() = hostType == HostType.MOSQUE
    val startsAt: LocalDateTime get() = date.atTime(iftarTime)
    /** Seats already given to accepted guests. */
    val taken: Int get() = totalSeats - seatsLeft
}

@Serializable
data class SeatRequest(
    val id: String,
    val seatId: String,
    val guestId: String,
    val guestName: String,
    val partySize: Int,
    val message: String,
    val status: RequestStatus = RequestStatus.PENDING,
    /** The guest's thank-you note after the iftar, if they sent one. */
    val thankYou: String? = null,
    /** Allergies or food needs, for the host. */
    val foodNeeds: String = "",
    /** The guest shared their plans with someone they trust. They get a "home safe?" reminder after. */
    val sharedPlans: Boolean = false,
) {
    val isActive: Boolean
        get() = status == RequestStatus.PENDING || status == RequestStatus.ACCEPTED || status == RequestStatus.WAITLISTED
}

@Serializable
data class Report(
    val id: String,
    val seatId: String,
    val reporterId: String,
    val reporterName: String,
    val reason: String,
    val createdAt: LocalDateTime,
    val resolved: Boolean = false,
)

/** In-app update for one user ("Your request was accepted", "Aisha says thank you"). */
@Serializable
data class Notice(
    val id: String,
    val userId: String,
    val kind: NoticeKind,
    val text: String,
    val seatId: String?,
    val createdAt: LocalDateTime,
    val read: Boolean = false,
    /** Set for carpool updates: the prayer place to open. */
    val placeId: String? = null,
)

enum class NoticeKind {
    NEW_REQUEST, CANCELLED, ACCEPTED, DECLINED, SEAT_CHANGED, SEAT_REMOVED, THANK_YOU, REPORT, APPROVAL,
    SEAT_OPENED,
    RIDE_REQUEST, RIDE_ACCEPTED, RIDE_DECLINED, RIDE_CANCELLED, RIDE_REMOVED,
}

/** What a host fills in to offer seats. */
data class SeatDraft(
    val date: LocalDate,
    val iftarTime: LocalTime,
    val area: String,
    val address: String,
    val totalSeats: Int,
    val notes: String,
    val sistersOnly: Boolean,
    val familyFriendly: Boolean,
    val foods: Set<FoodTag> = emptySet(),
    val languages: Set<Language> = emptySet(),
    val home: Set<HomeTag> = emptySet(),
)

/** How a host is doing, from past iftars. Thank-you notes are the trust signal guests see. */
data class HostStats(val guestsHosted: Int, val thankYous: Int) {
    val trusted: Boolean get() = thankYous >= TRUSTED_THANK_YOUS

    companion object {
        /** Thank-you notes needed for the "Trusted host" badge. */
        const val TRUSTED_THANK_YOUS = 3
    }
}

/** Guests welcomed (accepted, iftar already passed) and thank-you notes received by this host. */
fun hostStats(hostId: String, seats: List<Seat>, requests: List<SeatRequest>, today: LocalDate): HostStats {
    val pastSeatIds = seats.filter { it.hostId == hostId && it.date.isBefore(today) }.map { it.id }.toSet()
    val mine = seats.filter { it.hostId == hostId }.map { it.id }.toSet()
    return HostStats(
        guestsHosted = requests.filter { it.seatId in pastSeatIds && it.status == RequestStatus.ACCEPTED }.sumOf { it.partySize },
        thankYous = requests.count { it.seatId in mine && it.thankYou != null },
    )
}

/** Place in the waitlist (1 is next), or null if this request is not waiting. */
fun waitlistPosition(request: SeatRequest, requests: List<SeatRequest>): Int? {
    if (request.status != RequestStatus.WAITLISTED) return null
    val queue = requests.filter { it.seatId == request.seatId && it.status == RequestStatus.WAITLISTED }
    return queue.indexOfFirst { it.id == request.id }.takeIf { it >= 0 }?.plus(1)
}

sealed interface SignInResult {
    data class Existing(val user: User) : SignInResult
    data object NeedsProfile : SignInResult
}
