package com.seatatthetable.app.core.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.util.UUID

/**
 * In-memory repository with demo data. Data resets when the app restarts.
 * All the business rules live here so they can be unit tested and copied into the real backend.
 */
class FakeRepository(
    private val today: () -> LocalDate = { LocalDate.now() },
    seed: Boolean = true,
) : AppRepository {

    private val _currentUser = MutableStateFlow<User?>(null)
    private val _users = MutableStateFlow<List<User>>(emptyList())
    private val _mosques = MutableStateFlow<List<Mosque>>(emptyList())
    private val _seats = MutableStateFlow<List<Seat>>(emptyList())
    private val _requests = MutableStateFlow<List<SeatRequest>>(emptyList())
    private val _reports = MutableStateFlow<List<Report>>(emptyList())

    override val currentUser: StateFlow<User?> = _currentUser.asStateFlow()
    override val users: StateFlow<List<User>> = _users.asStateFlow()
    override val mosques: StateFlow<List<Mosque>> = _mosques.asStateFlow()
    override val seats: StateFlow<List<Seat>> = _seats.asStateFlow()
    override val requests: StateFlow<List<SeatRequest>> = _requests.asStateFlow()
    override val reports: StateFlow<List<Report>> = _reports.asStateFlow()

    init {
        if (seed) seedDemoData()
    }

    // ---------- Auth and profile ----------

    override suspend fun signIn(email: String): Result<SignInResult> = runCatching {
        val clean = email.trim().lowercase()
        require(clean.contains("@") && clean.contains(".")) { "Please enter a valid email." }
        val existing = _users.value.firstOrNull { it.email.lowercase() == clean }
        if (existing != null) {
            _currentUser.value = existing
            SignInResult.Existing(existing)
        } else {
            SignInResult.NeedsProfile
        }
    }

    override suspend fun signInAs(userId: String): Result<User> = runCatching {
        val user = requireNotNull(_users.value.firstOrNull { it.id == userId }) { "User not found." }
        _currentUser.value = user
        user
    }

    override suspend fun createProfile(
        name: String,
        email: String,
        role: Role,
        area: String,
        mosqueId: String?,
        hostType: HostType?,
    ): Result<User> = runCatching {
        require(name.isNotBlank()) { "Please enter your name." }
        require(area.isNotBlank()) { "Please choose your area." }
        require(_users.value.none { it.email.equals(email.trim(), ignoreCase = true) }) {
            "An account with this email already exists."
        }
        if (role == Role.HOST) {
            requireNotNull(mosqueId) { "Hosts must choose a partner mosque." }
            requireNotNull(hostType) { "Please choose what kind of host you are." }
        }
        val user = User(
            id = newId(),
            name = name.trim(),
            email = email.trim(),
            role = role,
            area = area,
            mosqueId = mosqueId,
            hostType = if (role == Role.HOST) hostType else null,
            // Hosts wait for their mosque to approve them. Guests can start right away.
            approval = if (role == Role.HOST) Approval.PENDING else Approval.APPROVED,
        )
        _users.update { it + user }
        _currentUser.value = user
        user
    }

    override fun signOut() {
        _currentUser.value = null
    }

    override suspend fun setMosqueIftarOnly(enabled: Boolean): Result<Unit> = runCatching {
        val me = requireSignedIn()
        replaceUser(me.copy(mosqueIftarOnly = enabled))
    }

    override suspend fun setApproval(hostId: String, approval: Approval): Result<Unit> = runCatching {
        val me = requireSignedIn()
        check(me.isMosqueAdmin) { "Only a mosque admin can approve hosts." }
        val host = requireNotNull(_users.value.firstOrNull { it.id == hostId }) { "Host not found." }
        check(host.role == Role.HOST) { "Only hosts need approval." }
        check(host.mosqueId == me.mosqueId) { "This host chose a different mosque." }
        replaceUser(host.copy(approval = approval))
    }

    // ---------- Seats ----------

    override suspend fun postSeat(draft: SeatDraft): Result<Seat> = runCatching {
        val me = requireSignedIn()
        check(me.role == Role.HOST) { "Only hosts can post seats." }
        check(me.approval == Approval.APPROVED) { "Your mosque has not approved you yet." }
        require(draft.totalSeats in 1..MAX_SEATS) { "Seats must be between 1 and $MAX_SEATS." }
        require(!draft.date.isBefore(today())) { "The date can't be in the past." }
        require(draft.address.isNotBlank()) { "Please add the address." }
        require(draft.area.isNotBlank()) { "Please add the area." }
        val seat = Seat(
            id = newId(),
            hostId = me.id,
            hostName = me.name,
            hostType = me.hostType ?: HostType.FAMILY,
            mosqueId = requireNotNull(me.mosqueId),
            date = draft.date,
            iftarTime = draft.iftarTime.ifBlank { "At Maghrib" },
            area = draft.area.trim(),
            address = draft.address.trim(),
            totalSeats = draft.totalSeats,
            seatsLeft = draft.totalSeats,
            notes = draft.notes.trim(),
            sistersOnly = draft.sistersOnly,
            familyFriendly = draft.familyFriendly,
        )
        _seats.update { it + seat }
        seat
    }

    // ---------- Requests ----------

    override suspend fun requestSeat(seatId: String, partySize: Int, message: String): Result<SeatRequest> =
        runCatching {
            val me = requireSignedIn()
            check(me.role == Role.GUEST) { "Only guests can request seats." }
            val seat = findSeat(seatId)
            check(seat.hostId != me.id) { "You can't request your own seat." }
            check(!seat.date.isBefore(today())) { "This iftar has already passed." }
            require(partySize in 1..MAX_PARTY) { "You can bring up to $MAX_PARTY people (including you)." }
            check(seat.seatsLeft >= partySize) { "Not enough seats left." }
            check(_requests.value.none { it.seatId == seatId && it.guestId == me.id && it.isActive }) {
                "You already asked for this seat."
            }
            val request = SeatRequest(
                id = newId(),
                seatId = seatId,
                guestId = me.id,
                guestName = me.name,
                partySize = partySize,
                message = message.trim(),
            )
            _requests.update { it + request }
            request
        }

    override suspend fun respondToRequest(requestId: String, accept: Boolean): Result<Unit> = runCatching {
        val me = requireSignedIn()
        val request = findRequest(requestId)
        val seat = findSeat(request.seatId)
        check(seat.hostId == me.id) { "Only the host can answer this request." }
        check(request.status == RequestStatus.PENDING) { "This request was already answered." }
        if (accept) {
            check(seat.seatsLeft >= request.partySize) { "Not enough seats left to accept this." }
            replaceSeat(seat.copy(seatsLeft = seat.seatsLeft - request.partySize))
            replaceRequest(request.copy(status = RequestStatus.ACCEPTED))
        } else {
            replaceRequest(request.copy(status = RequestStatus.DECLINED))
        }
    }

    override suspend fun cancelRequest(requestId: String): Result<Unit> = runCatching {
        val me = requireSignedIn()
        val request = findRequest(requestId)
        check(request.guestId == me.id) { "You can only cancel your own request." }
        check(request.isActive) { "This request is already closed." }
        if (request.status == RequestStatus.ACCEPTED) {
            // Give the seats back so someone else can use them.
            val seat = findSeat(request.seatId)
            replaceSeat(seat.copy(seatsLeft = (seat.seatsLeft + request.partySize).coerceAtMost(seat.totalSeats)))
        }
        replaceRequest(request.copy(status = RequestStatus.CANCELLED))
    }

    override suspend fun reportSeat(seatId: String, reason: String): Result<Unit> = runCatching {
        val me = requireSignedIn()
        findSeat(seatId)
        require(reason.isNotBlank()) { "Please tell us what happened." }
        _reports.update { it + Report(newId(), seatId, me.id, reason.trim()) }
    }

    // ---------- Helpers ----------

    private fun requireSignedIn(): User =
        checkNotNull(_currentUser.value?.let { cur -> _users.value.firstOrNull { it.id == cur.id } }) {
            "Please sign in first."
        }

    private fun findSeat(id: String) =
        requireNotNull(_seats.value.firstOrNull { it.id == id }) { "Seat not found." }

    private fun findRequest(id: String) =
        requireNotNull(_requests.value.firstOrNull { it.id == id }) { "Request not found." }

    private fun replaceUser(user: User) {
        _users.update { list -> list.map { if (it.id == user.id) user else it } }
        if (_currentUser.value?.id == user.id) _currentUser.value = user
    }

    private fun replaceSeat(seat: Seat) {
        _seats.update { list -> list.map { if (it.id == seat.id) seat else it } }
    }

    private fun replaceRequest(request: SeatRequest) {
        _requests.update { list -> list.map { if (it.id == request.id) request else it } }
    }

    private fun newId() = UUID.randomUUID().toString()

    private fun seedDemoData() {
        val d0 = today()
        val d1 = d0.plusDays(1)
        val d2 = d0.plusDays(2)

        _mosques.value = listOf(
            Mosque("m1", "Al-Noor Community Masjid", "Downtown"),
            Mosque("m2", "Eastgate Islamic Centre", "Eastgate"),
            Mosque("m3", "Northside Masjid", "Northside"),
        )
        _users.value = listOf(
            User("u-aisha", "Aisha", "aisha@demo.app", Role.GUEST, "Downtown"),
            User("u-omar", "Omar", "omar@demo.app", Role.GUEST, "Eastgate"),
            User(
                "u-rahman", "The Rahman family", "rahman@demo.app", Role.HOST, "Downtown",
                mosqueId = "m1", hostType = HostType.FAMILY,
            ),
            User(
                "u-alnoor", "Al-Noor Community Iftar", "iftar@alnoor.demo", Role.HOST, "Downtown",
                mosqueId = "m1", hostType = HostType.MOSQUE,
            ),
            User(
                "u-msa", "City University MSA", "msa@demo.app", Role.HOST, "Eastgate",
                mosqueId = "m2", hostType = HostType.MSA,
            ),
            User(
                "u-ali", "The Ali family", "ali@demo.app", Role.HOST, "Northside",
                mosqueId = "m1", hostType = HostType.FAMILY, approval = Approval.PENDING,
            ),
            User(
                "u-admin", "Imam Yusuf (Al-Noor admin)", "admin@alnoor.demo", Role.HOST, "Downtown",
                mosqueId = "m1", hostType = HostType.MOSQUE, isMosqueAdmin = true,
            ),
        )
        _seats.value = listOf(
            Seat(
                "s1", "u-rahman", "The Rahman family", HostType.FAMILY, "m1", d0, "4:48 PM",
                "Downtown", "12 Cedar Lane, Unit 3", totalSeats = 3, seatsLeft = 2,
                notes = "Home-cooked biryani. We have two kids and a cat.", familyFriendly = true,
            ),
            Seat(
                "s2", "u-alnoor", "Al-Noor Community Iftar", HostType.MOSQUE, "m1", d0, "4:48 PM",
                "Downtown", "Al-Noor Community Masjid, main hall", totalSeats = 40, seatsLeft = 26,
                notes = "Everyone welcome. Sisters' section available.", familyFriendly = true,
            ),
            Seat(
                "s3", "u-msa", "City University MSA", HostType.MSA, "m2", d1, "4:49 PM",
                "Eastgate", "Student Union, Room 204", totalSeats = 15, seatsLeft = 15,
                notes = "Students and new arrivals. Pizza and dates.",
            ),
            Seat(
                "s4", "u-alnoor", "Al-Noor Community Iftar", HostType.MOSQUE, "m1", d1, "4:49 PM",
                "Downtown", "Al-Noor Community Masjid, sisters' hall", totalSeats = 20, seatsLeft = 20,
                notes = "Sisters only iftar and halaqa.", sistersOnly = true,
            ),
            Seat(
                "s5", "u-rahman", "The Rahman family", HostType.FAMILY, "m1", d2, "4:50 PM",
                "Downtown", "12 Cedar Lane, Unit 3", totalSeats = 4, seatsLeft = 4,
                notes = "Converts and newcomers especially welcome.", familyFriendly = true,
            ),
        )
        _requests.value = listOf(
            SeatRequest("r1", "s1", "u-omar", "Omar", 1, "Salaam! First Ramadan in the city. Can I bring dates?"),
        )
    }

    companion object {
        const val MAX_SEATS = 50
        const val MAX_PARTY = 4
    }
}
