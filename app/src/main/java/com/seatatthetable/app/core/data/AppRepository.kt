package com.seatatthetable.app.core.data

import kotlinx.coroutines.flow.StateFlow

/**
 * Everything the UI needs. Day 1 uses [FakeRepository] (in memory, with demo data).
 * A Firebase version can implement the same interface later without touching the UI.
 */
interface AppRepository {
    val currentUser: StateFlow<User?>
    val users: StateFlow<List<User>>
    val mosques: StateFlow<List<Mosque>>
    val seats: StateFlow<List<Seat>>
    val requests: StateFlow<List<SeatRequest>>
    val reports: StateFlow<List<Report>>

    suspend fun signIn(email: String): Result<SignInResult>
    suspend fun signInAs(userId: String): Result<User>
    suspend fun createProfile(
        name: String,
        email: String,
        role: Role,
        area: String,
        mosqueId: String?,
        hostType: HostType?,
    ): Result<User>
    fun signOut()

    suspend fun setMosqueIftarOnly(enabled: Boolean): Result<Unit>
    suspend fun setApproval(hostId: String, approval: Approval): Result<Unit>

    suspend fun postSeat(draft: SeatDraft): Result<Seat>
    suspend fun requestSeat(seatId: String, partySize: Int, message: String): Result<SeatRequest>
    suspend fun respondToRequest(requestId: String, accept: Boolean): Result<Unit>
    suspend fun cancelRequest(requestId: String): Result<Unit>
    suspend fun reportSeat(seatId: String, reason: String): Result<Unit>
}

/** True if this user may see the exact address of this seat. */
fun canSeeAddress(user: User?, seat: Seat, requests: List<SeatRequest>): Boolean {
    if (user == null) return false
    if (seat.hostId == user.id) return true
    return requests.any {
        it.seatId == seat.id && it.guestId == user.id && it.status == RequestStatus.ACCEPTED
    }
}
