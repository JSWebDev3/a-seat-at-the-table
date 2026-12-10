package com.seatatthetable.app.core.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

/**
 * In-memory repository with demo data. [LocalStore] saves it on the phone, so it survives a restart.
 * All the business rules live here so they can be unit tested and copied into the real backend.
 *
 * @param latencyMs fake network delay for every write, so the app shows its loading states.
 */
class FakeRepository(
    private val clock: () -> LocalDateTime = { LocalDateTime.now() },
    seed: Boolean = true,
    private val latencyMs: Long = 0,
) : AppRepository {

    private val _currentUser = MutableStateFlow<User?>(null)
    private val _users = MutableStateFlow<List<User>>(emptyList())
    private val _mosques = MutableStateFlow<List<Mosque>>(emptyList())
    private val _seats = MutableStateFlow<List<Seat>>(emptyList())
    private val _requests = MutableStateFlow<List<SeatRequest>>(emptyList())
    private val _reports = MutableStateFlow<List<Report>>(emptyList())
    private val _notices = MutableStateFlow<List<Notice>>(emptyList())

    override val currentUser: StateFlow<User?> = _currentUser.asStateFlow()
    override val users: StateFlow<List<User>> = _users.asStateFlow()
    override val mosques: StateFlow<List<Mosque>> = _mosques.asStateFlow()
    override val seats: StateFlow<List<Seat>> = _seats.asStateFlow()
    override val requests: StateFlow<List<SeatRequest>> = _requests.asStateFlow()
    override val reports: StateFlow<List<Report>> = _reports.asStateFlow()
    override val notices: StateFlow<List<Notice>> = _notices.asStateFlow()

    private fun today(): LocalDate = clock().toLocalDate()

    init {
        if (seed) seedDemoData()
    }

    // ---------- Auth and profile ----------

    override suspend fun signIn(email: String): Result<SignInResult> = act {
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

    override suspend fun signInAs(userId: String): Result<User> = act {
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
        isAdult: Boolean,
    ): Result<User> = act {
        require(isAdult) { "You must be 18 or older to make an account. A parent or guardian can bring you along." }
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

    override suspend fun setMosqueIftarOnly(enabled: Boolean): Result<Unit> = act {
        val me = requireSignedIn()
        replaceUser(me.copy(mosqueIftarOnly = enabled))
    }

    override suspend fun blockUser(userId: String): Result<Unit> = act {
        val me = requireSignedIn()
        require(userId != me.id) { "You can't block yourself." }
        val other = requireNotNull(_users.value.firstOrNull { it.id == userId }) { "Person not found." }
        replaceUser(me.copy(blockedIds = me.blockedIds + userId))
        // Close open requests both ways. Nobody is told who blocked whom.
        _requests.value.filter { it.isActive }.forEach { r ->
            val seat = findSeat(r.seatId)
            val mineFromThem = seat.hostId == me.id && r.guestId == other.id
            val theirsFromMe = seat.hostId == other.id && r.guestId == me.id
            if (!mineFromThem && !theirsFromMe) return@forEach
            if (r.status == RequestStatus.ACCEPTED) {
                replaceSeat(seat.copy(seatsLeft = (seat.seatsLeft + r.partySize).coerceAtMost(seat.totalSeats)))
            }
            if (mineFromThem) {
                replaceRequest(r.copy(status = RequestStatus.DECLINED))
                notify(r.guestId, NoticeKind.DECLINED, seat.id, "${seat.hostName} can't host you this time. Try another iftar.")
            } else {
                replaceRequest(r.copy(status = RequestStatus.CANCELLED))
            }
            if (r.status == RequestStatus.ACCEPTED) promoteWaitlist(seat.id)
        }
    }

    override suspend fun unblockUser(userId: String): Result<Unit> = act {
        val me = requireSignedIn()
        replaceUser(me.copy(blockedIds = me.blockedIds - userId))
    }

    override suspend fun setApproval(hostId: String, approval: Approval): Result<Unit> = act {
        val me = requireSignedIn()
        check(me.isMosqueAdmin) { "Only a mosque admin can approve hosts." }
        val host = requireNotNull(_users.value.firstOrNull { it.id == hostId }) { "Host not found." }
        check(host.role == Role.HOST) { "Only hosts need approval." }
        check(host.mosqueId == me.mosqueId) { "This host chose a different mosque." }
        replaceUser(host.copy(approval = approval))
        notify(
            host.id, NoticeKind.APPROVAL, null,
            if (approval == Approval.APPROVED) "Your mosque approved you. You can now offer iftar seats."
            else "Your mosque did not approve your host profile. Please contact them.",
        )
    }

    // ---------- Seats ----------

    override suspend fun postSeat(draft: SeatDraft): Result<Seat> = postSeats(listOf(draft)).map { it.first() }

    override suspend fun postSeats(drafts: List<SeatDraft>): Result<List<Seat>> = act {
        val me = requireSignedIn()
        check(me.role == Role.HOST) { "Only hosts can post seats." }
        check(me.approval == Approval.APPROVED) { "Your mosque has not approved you yet." }
        require(drafts.isNotEmpty()) { "Please pick at least one day." }
        require(drafts.size <= MAX_REPEAT_DAYS) { "You can post up to $MAX_REPEAT_DAYS days at once." }
        require(drafts.map { it.date }.toSet().size == drafts.size) { "Each day can only be picked once." }
        // Check every day first, so nothing is posted if one day is wrong.
        drafts.forEach { validate(it, minSeats = 1) }
        val posted = drafts.sortedBy { it.date }.map { draft ->
            Seat(
                id = newId(),
                hostId = me.id,
                hostName = me.name,
                hostType = me.hostType ?: HostType.FAMILY,
                mosqueId = requireNotNull(me.mosqueId),
                date = draft.date,
                iftarTime = draft.iftarTime,
                area = draft.area.trim(),
                address = draft.address.trim(),
                totalSeats = draft.totalSeats,
                seatsLeft = draft.totalSeats,
                notes = draft.notes.trim(),
                sistersOnly = draft.sistersOnly,
                familyFriendly = draft.familyFriendly,
                foods = draft.foods,
                languages = draft.languages,
                home = draft.home,
            )
        }
        _seats.update { it + posted }
        posted
    }

    override suspend fun updateSeat(seatId: String, draft: SeatDraft): Result<Seat> = act {
        val me = requireSignedIn()
        val seat = findSeat(seatId)
        check(seat.hostId == me.id) { "Only the host can change this iftar." }
        check(!seat.removed) { "This iftar was removed." }
        validate(draft, minSeats = maxOf(1, seat.taken))
        val updated = seat.copy(
            date = draft.date,
            iftarTime = draft.iftarTime,
            area = draft.area.trim(),
            address = draft.address.trim(),
            totalSeats = draft.totalSeats,
            seatsLeft = draft.totalSeats - seat.taken,
            notes = draft.notes.trim(),
            sistersOnly = draft.sistersOnly,
            familyFriendly = draft.familyFriendly,
            foods = draft.foods,
            languages = draft.languages,
            home = draft.home,
        )
        replaceSeat(updated)
        activeRequests(seatId).forEach {
            notify(it.guestId, NoticeKind.SEAT_CHANGED, seatId, "${seat.hostName} changed the details of their iftar. Please check the time and place.")
        }
        // More seats may let people on the waitlist move up.
        promoteWaitlist(seatId)
        findSeat(seatId)
    }

    override suspend fun removeSeat(seatId: String): Result<Unit> = act {
        val me = requireSignedIn()
        val seat = findSeat(seatId)
        val isAdmin = me.isMosqueAdmin && me.mosqueId == seat.mosqueId
        check(seat.hostId == me.id || isAdmin) { "Only the host or their mosque team can remove this iftar." }
        check(!seat.removed) { "This iftar was already removed." }
        replaceSeat(seat.copy(removed = true, seatsLeft = 0))
        activeRequests(seatId).forEach {
            replaceRequest(it.copy(status = RequestStatus.HOST_CANCELLED))
            notify(
                it.guestId, NoticeKind.SEAT_REMOVED, seatId,
                "${seat.hostName} cancelled their iftar ${day(seat.date)}. We are sorry. There are other open seats.",
            )
        }
        if (seat.hostId != me.id) {
            notify(seat.hostId, NoticeKind.SEAT_REMOVED, seatId, "Your mosque team removed your iftar ${day(seat.date)}.")
        }
    }

    // ---------- Requests ----------

    override suspend fun requestSeat(seatId: String, partySize: Int, message: String, foodNeeds: String): Result<SeatRequest> = act {
        val (me, seat) = checkCanAsk(seatId, partySize)
        check(seat.seatsLeft >= partySize) { "Not enough seats left." }
        val request = newRequest(me, seat, partySize, message, foodNeeds, RequestStatus.PENDING)
        notify(seat.hostId, NoticeKind.NEW_REQUEST, seatId, "${me.name} asked for ${people(partySize)} ${day(seat.date)}.")
        request
    }

    override suspend fun joinWaitlist(seatId: String, partySize: Int, message: String, foodNeeds: String): Result<SeatRequest> = act {
        val (me, seat) = checkCanAsk(seatId, partySize)
        check(seat.seatsLeft < partySize) { "There are seats left. Ask for a seat instead." }
        newRequest(me, seat, partySize, message, foodNeeds, RequestStatus.WAITLISTED)
    }

    override suspend fun markPlansShared(requestId: String): Result<Unit> = act {
        val me = requireSignedIn()
        val request = findRequest(requestId)
        check(request.guestId == me.id) { "This is not your request." }
        check(request.status == RequestStatus.ACCEPTED) { "You can share your plans once the host accepts." }
        replaceRequest(request.copy(sharedPlans = true))
    }

    private fun checkCanAsk(seatId: String, partySize: Int): Pair<User, Seat> {
        val me = requireSignedIn()
        check(me.role == Role.GUEST) { "Only guests can request seats." }
        val seat = findSeat(seatId)
        check(!seat.removed) { "This iftar was removed." }
        check(seat.hostId != me.id) { "You can't request your own seat." }
        check(!blockedBetween(me, _users.value.firstOrNull { it.id == seat.hostId })) { "This iftar is not available." }
        check(!seat.date.isBefore(today())) { "This iftar has already passed." }
        require(partySize in 1..MAX_PARTY) { "You can bring up to $MAX_PARTY people (including you)." }
        check(_requests.value.none { it.seatId == seatId && it.guestId == me.id && it.isActive }) {
            "You already asked for this seat."
        }
        return me to seat
    }

    private fun newRequest(me: User, seat: Seat, partySize: Int, message: String, foodNeeds: String, status: RequestStatus): SeatRequest {
        val needs = foodNeeds.trim()
        require(needs.length <= MAX_FOOD_NEEDS) { "Please keep food needs under $MAX_FOOD_NEEDS characters." }
        val request = SeatRequest(
            id = newId(),
            seatId = seat.id,
            guestId = me.id,
            guestName = me.name,
            partySize = partySize,
            message = message.trim(),
            status = status,
            foodNeeds = needs,
        )
        _requests.update { it + request }
        return request
    }

    /**
     * When seats free up, people on the waitlist move up in the order they joined, if their group fits.
     * They become normal requests, so the host still decides.
     */
    private fun promoteWaitlist(seatId: String) {
        val seat = findSeat(seatId)
        if (seat.removed || seat.date.isBefore(today())) return
        var room = seat.seatsLeft
        _requests.value.filter { it.seatId == seatId && it.status == RequestStatus.WAITLISTED }.forEach { r ->
            if (r.partySize > room) return@forEach
            room -= r.partySize
            replaceRequest(r.copy(status = RequestStatus.PENDING))
            notify(
                r.guestId, NoticeKind.SEAT_OPENED, seatId,
                "A seat opened up at ${seat.hostName}'s iftar ${day(seat.date)}. Your request is now with the host.",
            )
            notify(seat.hostId, NoticeKind.NEW_REQUEST, seatId, "${r.guestName} moved up from the waitlist and asked for ${people(r.partySize)} ${day(seat.date)}.")
        }
    }

    override suspend fun respondToRequest(requestId: String, accept: Boolean): Result<Unit> = act {
        val me = requireSignedIn()
        val request = findRequest(requestId)
        val seat = findSeat(request.seatId)
        check(seat.hostId == me.id) { "Only the host can answer this request." }
        check(request.status == RequestStatus.PENDING) { "This request was already answered." }
        if (accept) {
            check(seat.seatsLeft >= request.partySize) { "Not enough seats left to accept this." }
            replaceSeat(seat.copy(seatsLeft = seat.seatsLeft - request.partySize))
            replaceRequest(request.copy(status = RequestStatus.ACCEPTED))
            notify(
                request.guestId, NoticeKind.ACCEPTED, seat.id,
                "${seat.hostName} accepted your request for the iftar ${day(seat.date)}. The address is now on the iftar page.",
            )
        } else {
            replaceRequest(request.copy(status = RequestStatus.DECLINED))
            notify(request.guestId, NoticeKind.DECLINED, seat.id, "${seat.hostName} can't host you this time. Try another iftar.")
        }
    }

    override suspend fun cancelRequest(requestId: String): Result<Unit> = act {
        val me = requireSignedIn()
        val request = findRequest(requestId)
        check(request.guestId == me.id) { "You can only cancel your own request." }
        check(request.isActive) { "This request is already closed." }
        val seat = findSeat(request.seatId)
        if (request.status == RequestStatus.ACCEPTED) {
            // Give the seats back so someone else can use them.
            replaceSeat(seat.copy(seatsLeft = (seat.seatsLeft + request.partySize).coerceAtMost(seat.totalSeats)))
        }
        replaceRequest(request.copy(status = RequestStatus.CANCELLED))
        if (request.status != RequestStatus.WAITLISTED) {
            notify(seat.hostId, NoticeKind.CANCELLED, seat.id, "${me.name} cancelled their request for the iftar ${day(seat.date)}.")
        }
        if (request.status == RequestStatus.ACCEPTED) promoteWaitlist(seat.id)
    }

    override suspend fun thankHost(requestId: String, message: String): Result<Unit> = act {
        val me = requireSignedIn()
        val request = findRequest(requestId)
        check(request.guestId == me.id) { "You can only thank a host you visited." }
        val seat = findSeat(request.seatId)
        check(request.thankYou == null) { "You already said thank you." }
        check(canThank(request, seat, clock())) { "You can say thank you after the iftar." }
        val text = message.trim()
        require(text.isNotEmpty()) { "Please write a short message." }
        require(text.length <= MAX_MESSAGE) { "Please keep it under $MAX_MESSAGE characters." }
        replaceRequest(request.copy(thankYou = text))
        notify(seat.hostId, NoticeKind.THANK_YOU, seat.id, "${me.name} says thank you: \"$text\"")
    }

    // ---------- Reports ----------

    override suspend fun reportSeat(seatId: String, reason: String): Result<Unit> = act {
        val me = requireSignedIn()
        val seat = findSeat(seatId)
        require(reason.isNotBlank()) { "Please tell us what happened." }
        _reports.update { it + Report(newId(), seatId, me.id, me.name, reason.trim(), clock()) }
        _users.value.filter { it.isMosqueAdmin && it.mosqueId == seat.mosqueId }.forEach {
            notify(it.id, NoticeKind.REPORT, seatId, "New report about ${seat.hostName}. Please take a look.")
        }
    }

    override suspend fun resolveReport(reportId: String): Result<Unit> = act {
        val me = requireSignedIn()
        val report = requireNotNull(_reports.value.firstOrNull { it.id == reportId }) { "Report not found." }
        val seat = findSeat(report.seatId)
        check(me.isMosqueAdmin && me.mosqueId == seat.mosqueId) { "Only this mosque's team can close the report." }
        _reports.update { list -> list.map { if (it.id == reportId) it.copy(resolved = true) else it } }
    }

    // ---------- Notices ----------

    override suspend fun markNoticesRead(): Result<Unit> = act {
        val me = requireSignedIn()
        _notices.update { list -> list.map { if (it.userId == me.id && !it.read) it.copy(read = true) else it } }
    }

    // ---------- Saving on the phone ----------

    /** Every change to the data. [LocalStore] listens to this and saves a [snapshot]. */
    val changes: Flow<Any?> = merge(_currentUser, _users, _mosques, _seats, _requests, _reports, _notices)

    fun snapshot(): AppData = AppData(
        currentUserId = _currentUser.value?.id,
        users = _users.value,
        mosques = _mosques.value,
        seats = _seats.value,
        requests = _requests.value,
        reports = _reports.value,
        notices = _notices.value,
    )

    fun restore(data: AppData) {
        _mosques.value = data.mosques
        _users.value = data.users
        _seats.value = data.seats
        _requests.value = data.requests
        _reports.value = data.reports
        _notices.value = data.notices
        _currentUser.value = data.users.firstOrNull { it.id == data.currentUserId }
    }

    /** Back to the starting demo data, signed out. */
    fun resetToDemo() {
        _currentUser.value = null
        seedDemoData()
    }

    // ---------- Helpers ----------

    private suspend fun <T> act(block: () -> T): Result<T> {
        if (latencyMs > 0) delay(latencyMs)
        return runCatching(block)
    }

    private fun validate(draft: SeatDraft, minSeats: Int) {
        require(draft.totalSeats in minSeats..MAX_SEATS) {
            if (minSeats > 1) "You already accepted $minSeats guests, so you need at least $minSeats seats."
            else "Seats must be between 1 and $MAX_SEATS."
        }
        require(!draft.date.isBefore(today())) { "The date can't be in the past." }
        require(draft.address.isNotBlank()) { "Please add the address." }
        require(draft.area.isNotBlank()) { "Please add the area." }
    }

    private fun requireSignedIn(): User =
        checkNotNull(_currentUser.value?.let { cur -> _users.value.firstOrNull { it.id == cur.id } }) {
            "Please sign in first."
        }

    private fun findSeat(id: String) =
        requireNotNull(_seats.value.firstOrNull { it.id == id }) { "Seat not found." }

    private fun findRequest(id: String) =
        requireNotNull(_requests.value.firstOrNull { it.id == id }) { "Request not found." }

    private fun activeRequests(seatId: String) = _requests.value.filter { it.seatId == seatId && it.isActive }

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

    private fun notify(userId: String, kind: NoticeKind, seatId: String?, text: String) {
        _notices.update { it + Notice(newId(), userId, kind, text, seatId, clock()) }
    }

    override fun addNotice(userId: String, kind: NoticeKind, text: String, seatId: String?, placeId: String?) {
        _notices.update { it + Notice(newId(), userId, kind, text, seatId, clock(), placeId = placeId) }
    }

    private fun day(date: LocalDate): String = when (date) {
        today() -> "today"
        today().plusDays(1) -> "tomorrow"
        today().minusDays(1) -> "yesterday"
        else -> "on " + date.format(DAY_FORMAT)
    }

    private fun people(n: Int) = if (n == 1) "1 seat" else "$n seats"

    private fun newId() = UUID.randomUUID().toString()

    private fun seedDemoData() {
        val now = clock()
        val d0 = today()
        val dPast = d0.minusDays(1)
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
        // Iftar times are the real sunset in each area (see SunTimes), like a host would pick.
        fun ift(d: LocalDate, area: String = "Downtown") = Areas.iftarTime(d, area)
        val rahmanHome = "12 Cedar Lane, Unit 3"
        // Past iftars with thank-you notes, so hosts show how many guests they welcomed.
        // The Rahman family has 2 notes: Aisha's thank-you in the demo makes them a "Trusted host".
        val past = listOf(
            Triple("h1", "u-rahman", 9L) to Triple("Yusra", 2, "Jazakallah khair, the biryani was amazing!"),
            Triple("h2", "u-rahman", 5L) to Triple("Daniel", 1, "Thank you for making me feel at home."),
            Triple("h3", "u-alnoor", 8L) to Triple("Hamza", 1, "Beautiful iftar, everyone was so kind."),
            Triple("h4", "u-alnoor", 7L) to Triple("Mariam", 3, "My kids loved it. Thank you!"),
            Triple("h5", "u-alnoor", 6L) to Triple("Ibrahim", 1, "First iftar in Canada. I won't forget it."),
            Triple("h6", "u-alnoor", 4L) to Triple("Fatima", 2, "So well organised, jazakallah khair."),
        )
        val history: List<Pair<Seat, SeatRequest>> = past.map { (seat, guest) ->
            val (id, hostId, daysAgo) = seat
            val (name, party, note) = guest
            val date = d0.minusDays(daysAgo)
            val host = if (hostId == "u-rahman") "The Rahman family" else "Al-Noor Community Iftar"
            val type = if (hostId == "u-rahman") HostType.FAMILY else HostType.MOSQUE
            Seat(
                id, hostId, host, type, "m1", date, ift(date), "Downtown",
                if (hostId == "u-rahman") rahmanHome else "Al-Noor Community Masjid, main hall",
                totalSeats = party + 1, seatsLeft = 1,
            ) to SeatRequest("hr-$id", id, "u-guest-${name.lowercase()}", name, party, "Salaam!", RequestStatus.ACCEPTED, thankYou = note)
        }
        _seats.value = listOf(
            // Yesterday: Aisha was accepted, so she can say thank you in the demo.
            Seat(
                "s0", "u-rahman", "The Rahman family", HostType.FAMILY, "m1", dPast, ift(dPast),
                "Downtown", rahmanHome, totalSeats = 3, seatsLeft = 2,
                notes = "Home-cooked haleem.", familyFriendly = true,
                foods = setOf(FoodTag.NUT_FREE), languages = setOf(Language.URDU, Language.ENGLISH), home = setOf(HomeTag.PETS, HomeTag.SMALL_KIDS),
            ),
            Seat(
                "s1", "u-rahman", "The Rahman family", HostType.FAMILY, "m1", d0, ift(d0),
                "Downtown", rahmanHome, totalSeats = 3, seatsLeft = 2,
                notes = "Home-cooked biryani. We have two kids and a cat.", familyFriendly = true,
                foods = setOf(FoodTag.NUT_FREE, FoodTag.VEGETARIAN), languages = setOf(Language.URDU, Language.ENGLISH), home = setOf(HomeTag.PETS, HomeTag.SMALL_KIDS),
            ),
            Seat(
                "s2", "u-alnoor", "Al-Noor Community Iftar", HostType.MOSQUE, "m1", d0, ift(d0),
                "Downtown", "Al-Noor Community Masjid, main hall", totalSeats = 40, seatsLeft = 26,
                notes = "Everyone welcome. Sisters' section available.", familyFriendly = true,
                foods = setOf(FoodTag.VEGETARIAN, FoodTag.GLUTEN_FREE), languages = setOf(Language.ENGLISH, Language.ARABIC, Language.SOMALI), home = setOf(HomeTag.STEP_FREE),
            ),
            Seat(
                "s3", "u-msa", "City University MSA", HostType.MSA, "m2", d1, ift(d1, "Eastgate"),
                "Eastgate", "Student Union, Room 204", totalSeats = 15, seatsLeft = 15,
                notes = "Students and new arrivals. Pizza and dates.",
                foods = setOf(FoodTag.VEGETARIAN), languages = setOf(Language.ENGLISH, Language.BENGALI, Language.FRENCH), home = setOf(HomeTag.STEP_FREE),
            ),
            Seat(
                "s4", "u-alnoor", "Al-Noor Community Iftar", HostType.MOSQUE, "m1", d1, ift(d1),
                "Downtown", "Al-Noor Community Masjid, sisters' hall", totalSeats = 20, seatsLeft = 20,
                notes = "Sisters only iftar and halaqa.", sistersOnly = true,
                foods = setOf(FoodTag.VEGETARIAN, FoodTag.DAIRY_FREE), languages = setOf(Language.ENGLISH, Language.ARABIC, Language.TURKISH), home = setOf(HomeTag.STEP_FREE),
            ),
            Seat(
                "s5", "u-rahman", "The Rahman family", HostType.FAMILY, "m1", d2, ift(d2),
                "Downtown", rahmanHome, totalSeats = 4, seatsLeft = 4,
                notes = "Converts and newcomers especially welcome.", familyFriendly = true,
                foods = setOf(FoodTag.NUT_FREE), languages = setOf(Language.URDU, Language.ENGLISH), home = setOf(HomeTag.PETS, HomeTag.SMALL_KIDS),
            ),
            // Tomorrow, full: try the waitlist as Aisha, then add seats as the Rahman family.
            Seat(
                "s6", "u-rahman", "The Rahman family", HostType.FAMILY, "m1", d1, ift(d1),
                "Downtown", rahmanHome, totalSeats = 2, seatsLeft = 0,
                notes = "Small table tonight: chicken karahi and fresh naan.", familyFriendly = true,
                foods = setOf(FoodTag.NUT_FREE), languages = setOf(Language.URDU, Language.ENGLISH), home = setOf(HomeTag.PETS, HomeTag.SMALL_KIDS),
            ),
        ) + history.map { it.first }
        _requests.value = listOf(
            SeatRequest("r0", "s0", "u-aisha", "Aisha", 1, "Salaam! I'm new to the city.", RequestStatus.ACCEPTED),
            SeatRequest("r1", "s1", "u-omar", "Omar", 1, "Salaam! First Ramadan in the city. Can I bring dates?"),
            SeatRequest("r2", "s6", "u-bilal", "Bilal", 2, "Salaam! My brother and I would love to come.", RequestStatus.ACCEPTED),
        ) + history.map { it.second }
        _reports.value = listOf(
            Report(
                "rep1", "s2", "u-omar", "Omar",
                "The listing says main hall but the door was locked. Maybe add which entrance to use?",
                now.minusHours(3),
            ),
        )
        _notices.value = listOf(
            Notice("n1", "u-aisha", NoticeKind.ACCEPTED, "The Rahman family accepted your request for the iftar yesterday.", "s0", now.minusDays(1), read = true),
            Notice("n2", "u-rahman", NoticeKind.NEW_REQUEST, "Omar asked for 1 seat today.", "s1", now.minusMinutes(40)),
            Notice("n3", "u-admin", NoticeKind.REPORT, "New report about Al-Noor Community Iftar. Please take a look.", "s2", now.minusHours(3)),
        )
    }

    companion object {
        const val MAX_SEATS = 50
        const val MAX_PARTY = 4
        const val MAX_MESSAGE = 300
        const val MAX_FOOD_NEEDS = 200
        /** Days a host can post at once with "repeat". */
        const val MAX_REPEAT_DAYS = 14
        private val DAY_FORMAT = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
    }
}
