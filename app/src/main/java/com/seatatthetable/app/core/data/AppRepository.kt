package com.seatatthetable.app.core.data

import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDateTime

/**
 * Everything the UI needs. Day 1 uses [FakeRepository] (in memory, with demo data, saved on the phone by [LocalStore]).
 * A Firebase version can implement the same interface later without touching the UI.
 */
interface AppRepository {
    val currentUser: StateFlow<User?>
    val users: StateFlow<List<User>>
    val mosques: StateFlow<List<Mosque>>
    val seats: StateFlow<List<Seat>>
    val requests: StateFlow<List<SeatRequest>>
    val reports: StateFlow<List<Report>>
    /** In-app updates for every user. Screens filter to the signed-in user. */
    val notices: StateFlow<List<Notice>>

    suspend fun signIn(email: String): Result<SignInResult>
    suspend fun signInAs(userId: String): Result<User>
    suspend fun createProfile(
        name: String,
        email: String,
        role: Role,
        area: String,
        mosqueId: String?,
        hostType: HostType?,
        /** Accounts are for adults only. Children come along with a parent or guardian. */
        isAdult: Boolean,
    ): Result<User>
    fun signOut()

    suspend fun setMosqueIftarOnly(enabled: Boolean): Result<Unit>
    suspend fun setApproval(hostId: String, approval: Approval): Result<Unit>

    /**
     * Blocks another person. Open iftar requests between the two are closed. Carpools are handled by
     * [CommunityRepository.blockUser], which calls this.
     */
    suspend fun blockUser(userId: String): Result<Unit>
    suspend fun unblockUser(userId: String): Result<Unit>

    suspend fun postSeat(draft: SeatDraft): Result<Seat>
    /** Posts the same iftar on several days at once ("every Friday"). All or nothing. */
    suspend fun postSeats(drafts: List<SeatDraft>): Result<List<Seat>>
    suspend fun updateSeat(seatId: String, draft: SeatDraft): Result<Seat>
    /** The host, or the admin of the seat's mosque, can remove a seat. Guests who asked are told. */
    suspend fun removeSeat(seatId: String): Result<Unit>
    suspend fun requestSeat(seatId: String, partySize: Int, message: String, foodNeeds: String = ""): Result<SeatRequest>
    /** For a full iftar. The guest moves up to a normal request when seats free up. */
    suspend fun joinWaitlist(seatId: String, partySize: Int, message: String, foodNeeds: String = ""): Result<SeatRequest>
    /** The guest shared their iftar plans with someone they trust (turns on the "home safe?" reminder). */
    suspend fun markPlansShared(requestId: String): Result<Unit>
    suspend fun respondToRequest(requestId: String, accept: Boolean): Result<Unit>
    suspend fun cancelRequest(requestId: String): Result<Unit>
    suspend fun thankHost(requestId: String, message: String): Result<Unit>
    suspend fun reportSeat(seatId: String, reason: String): Result<Unit>
    suspend fun resolveReport(reportId: String): Result<Unit>
    suspend fun markNoticesRead(): Result<Unit>

    /** Adds an in-app update for a user. Used by other parts of the app, such as carpools. */
    fun addNotice(userId: String, kind: NoticeKind, text: String, seatId: String? = null, placeId: String? = null)
}

/** A guest can say thank you once, after the iftar has started, if they were accepted. */
fun canThank(request: SeatRequest, seat: Seat?, now: LocalDateTime): Boolean =
    seat != null &&
        request.status == RequestStatus.ACCEPTED &&
        request.thankYou == null &&
        !now.isBefore(seat.startsAt)

/** True if this user may see the exact address of this seat. */
fun canSeeAddress(user: User?, seat: Seat, requests: List<SeatRequest>): Boolean {
    if (user == null) return false
    if (seat.hostId == user.id) return true
    return requests.any {
        it.seatId == seat.id && it.guestId == user.id && it.status == RequestStatus.ACCEPTED
    }
}
