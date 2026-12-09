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

/** HOST_CANCELLED: the host (or the mosque team) removed the iftar after the guest asked. */
enum class RequestStatus { PENDING, ACCEPTED, DECLINED, CANCELLED, HOST_CANCELLED }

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
) {
    val isActive: Boolean get() = status == RequestStatus.PENDING || status == RequestStatus.ACCEPTED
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
)

sealed interface SignInResult {
    data class Existing(val user: User) : SignInResult
    data object NeedsProfile : SignInResult
}
