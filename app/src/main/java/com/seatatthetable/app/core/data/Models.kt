package com.seatatthetable.app.core.data

import java.time.LocalDate

enum class Role { GUEST, HOST }

enum class HostType(val label: String) {
    FAMILY("Family"),
    MOSQUE("Mosque"),
    MSA("Student group (MSA)"),
}

/** A host must be approved by a partner mosque before they can post seats. */
enum class Approval { PENDING, APPROVED, REJECTED }

enum class RequestStatus { PENDING, ACCEPTED, DECLINED, CANCELLED }

data class Mosque(
    val id: String,
    val name: String,
    val area: String,
)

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
) {
    val canPostSeats: Boolean get() = role == Role.HOST && approval == Approval.APPROVED
}

data class Seat(
    val id: String,
    val hostId: String,
    val hostName: String,
    val hostType: HostType,
    val mosqueId: String,
    val date: LocalDate,
    val iftarTime: String,
    /** Shown to everyone. */
    val area: String,
    /** Shown only to the host and to guests whose request was accepted. */
    val address: String,
    val totalSeats: Int,
    val seatsLeft: Int,
    val notes: String = "",
    val sistersOnly: Boolean = false,
    val familyFriendly: Boolean = false,
) {
    val isMosqueIftar: Boolean get() = hostType == HostType.MOSQUE
}

data class SeatRequest(
    val id: String,
    val seatId: String,
    val guestId: String,
    val guestName: String,
    val partySize: Int,
    val message: String,
    val status: RequestStatus = RequestStatus.PENDING,
) {
    val isActive: Boolean get() = status == RequestStatus.PENDING || status == RequestStatus.ACCEPTED
}

data class Report(
    val id: String,
    val seatId: String,
    val reporterId: String,
    val reason: String,
)

/** What a host fills in to offer seats. */
data class SeatDraft(
    val date: LocalDate,
    val iftarTime: String,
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
