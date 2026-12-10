package com.seatatthetable.app.feature.seats

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seatatthetable.app.core.data.AppRepository
import com.seatatthetable.app.core.data.Areas
import com.seatatthetable.app.core.data.FoodTag
import com.seatatthetable.app.core.data.HomeTag
import com.seatatthetable.app.core.data.HostStats
import com.seatatthetable.app.core.data.Language
import com.seatatthetable.app.core.data.hostStats
import com.seatatthetable.app.core.data.waitlistPosition
import com.seatatthetable.app.core.data.Approval
import com.seatatthetable.app.core.data.DayFilter
import com.seatatthetable.app.core.data.FakeRepository
import com.seatatthetable.app.core.data.HostType
import com.seatatthetable.app.core.data.Mosque
import com.seatatthetable.app.core.data.RequestStatus
import com.seatatthetable.app.core.data.Role
import com.seatatthetable.app.core.data.Seat
import com.seatatthetable.app.core.data.SeatDraft
import com.seatatthetable.app.core.data.SeatFilters
import com.seatatthetable.app.core.data.SeatRequest
import com.seatatthetable.app.core.data.User
import com.seatatthetable.app.core.data.canSeeAddress
import com.seatatthetable.app.core.data.visibleSeats
import com.seatatthetable.app.core.ui.Messenger
import com.seatatthetable.app.core.ui.reportTo
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

// ---------------------------------------------------------------------------------------------
// List
// ---------------------------------------------------------------------------------------------

data class SeatItem(
    val seat: Seat,
    val myStatus: RequestStatus?,
    val newRequests: Int,
    val stats: HostStats = HostStats(0, 0),
)

data class SeatsUiState(
    val loading: Boolean = true,
    val user: User? = null,
    val filters: SeatFilters = SeatFilters(),
    val items: List<SeatItem> = emptyList(),
    val pendingMosqueName: String? = null,
    val rejected: Boolean = false,
    val unreadNotices: Int = 0,
)

@HiltViewModel
class SeatsViewModel @Inject constructor(
    private val repo: AppRepository,
    private val messenger: Messenger,
) : ViewModel() {
    private val filters = MutableStateFlow(SeatFilters())

    private val base = combine(repo.currentUser, repo.seats, repo.requests, repo.mosques, filters) { user, seats, requests, mosques, f ->
        if (user == null) return@combine SeatsUiState(loading = false, filters = f)
        val today = LocalDate.now()
        val visible = visibleSeats(seats, user, f, today)
        val statsByHost = visible.map { it.hostId }.distinct().associateWith { hostStats(it, seats, requests, today) }
        val items = visible.map { seat ->
            SeatItem(
                stats = statsByHost.getValue(seat.hostId),
                seat = seat,
                myStatus = requests.lastOrNull { it.seatId == seat.id && it.guestId == user.id }?.status,
                newRequests = if (seat.hostId == user.id) {
                    requests.count { it.seatId == seat.id && it.status == RequestStatus.PENDING }
                } else {
                    0
                },
            )
        }
        SeatsUiState(
            loading = false,
            user = user,
            filters = f,
            items = items,
            pendingMosqueName = if (user.role == Role.HOST && user.approval == Approval.PENDING) {
                mosques.firstOrNull { it.id == user.mosqueId }?.name ?: "your mosque"
            } else {
                null
            },
            rejected = user.role == Role.HOST && user.approval == Approval.REJECTED,
        )
    }

    val state: StateFlow<SeatsUiState> =
        combine(base, repo.notices) { s, notices ->
            s.copy(unreadNotices = notices.count { it.userId == s.user?.id && !it.read })
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SeatsUiState())

    fun setDay(day: DayFilter) = filters.update { it.copy(day = day) }
    fun toggleFamily() = filters.update { it.copy(familyFriendly = !it.familyFriendly) }
    fun toggleSisters() = filters.update { it.copy(sistersOnly = !it.sistersOnly) }
    fun toggleMine() = filters.update { it.copy(mineOnly = !it.mineOnly) }
    fun toggleLanguage(l: Language) = filters.update { it.copy(languages = it.languages.toggle(l)) }
    fun toggleFood(f: FoodTag) = filters.update { it.copy(foods = it.foods.toggle(f)) }
    fun toggleStepFree() = filters.update { it.copy(stepFree = !it.stepFree) }
    fun toggleNoPets() = filters.update { it.copy(noPets = !it.noPets) }
    fun clearMoreFilters() = filters.update { it.copy(languages = emptySet(), foods = emptySet(), stepFree = false, noPets = false) }

    fun toggleMosqueOnly() {
        val current = state.value.user?.mosqueIftarOnly ?: return
        viewModelScope.launch { repo.setMosqueIftarOnly(!current).reportTo(messenger) }
    }

    /** Returns true if the host may open the post screen; otherwise shows why not. */
    fun canOfferSeats(): Boolean {
        val user = state.value.user ?: return false
        if (user.canPostSeats) return true
        messenger.show(
            if (user.approval == Approval.REJECTED) "Your mosque did not approve this profile."
            else "Your mosque has not approved you yet.",
        )
        return false
    }
}

// ---------------------------------------------------------------------------------------------
// Detail
// ---------------------------------------------------------------------------------------------

/** What is running right now, so the matching button can show a loading indicator. */
sealed interface Busy {
    data object Request : Busy
    data object Cancel : Busy
    data object Remove : Busy
    data class Respond(val requestId: String) : Busy
    data object Waitlist : Busy
}

data class SeatDetailUiState(
    val loading: Boolean = true,
    val user: User? = null,
    val seat: Seat? = null,
    val mosque: Mosque? = null,
    val showAddress: Boolean = false,
    val myActiveRequest: SeatRequest? = null,
    val myLastStatus: RequestStatus? = null,
    val hostRequests: List<SeatRequest> = emptyList(),
    val busy: Busy? = null,
    val hostStats: HostStats = HostStats(0, 0),
    /** Place in the waitlist (1 is next), if the guest is waiting. */
    val waitPosition: Int? = null,
) {
    val isMine: Boolean get() = seat != null && seat.hostId == user?.id
    val isMosqueAdminForSeat: Boolean
        get() = seat != null && user?.isMosqueAdmin == true && user.mosqueId == seat.mosqueId
    val canEdit: Boolean get() = isMine && seat?.removed == false && !seat.date.isBefore(LocalDate.now())
    val canRemove: Boolean get() = (isMine || isMosqueAdminForSeat) && seat?.removed == false
    /** Seats a guest can ask for. When full, the waitlist allows a whole group. */
    val maxParty: Int
        get() = if (seat?.seatsLeft == 0) FakeRepository.MAX_PARTY else minOf(FakeRepository.MAX_PARTY, seat?.seatsLeft ?: 0)
}

@HiltViewModel(assistedFactory = SeatDetailViewModel.Factory::class)
class SeatDetailViewModel @AssistedInject constructor(
    @Assisted private val seatId: String,
    private val repo: AppRepository,
    private val messenger: Messenger,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(seatId: String): SeatDetailViewModel
    }

    val partySize = MutableStateFlow(1)
    val message = TextFieldState()
    val foodNeeds = TextFieldState()
    private val busy = MutableStateFlow<Busy?>(null)

    val state: StateFlow<SeatDetailUiState> =
        combine(repo.currentUser, repo.seats, repo.requests, repo.mosques, busy) { user, seats, requests, mosques, b ->
            val seat = seats.firstOrNull { it.id == seatId }
            val mine = requests.filter { it.seatId == seatId && it.guestId == user?.id }
            val active = mine.lastOrNull { it.isActive }
            SeatDetailUiState(
                hostStats = seat?.let { hostStats(it.hostId, seats, requests, LocalDate.now()) } ?: HostStats(0, 0),
                waitPosition = active?.let { waitlistPosition(it, requests) },
                loading = false,
                user = user,
                seat = seat,
                mosque = mosques.firstOrNull { it.id == seat?.mosqueId },
                showAddress = seat != null && !seat.removed && canSeeAddress(user, seat, requests),
                myActiveRequest = active,
                myLastStatus = mine.lastOrNull()?.status,
                hostRequests = if (seat != null && seat.hostId == user?.id) {
                    requests.filter { it.seatId == seatId }.sortedBy { it.status.ordinal }
                } else {
                    emptyList()
                },
                busy = b,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SeatDetailUiState())

    private fun run(what: Busy, block: suspend () -> Unit) {
        if (busy.value != null) return
        viewModelScope.launch {
            busy.value = what
            try {
                block()
            } finally {
                busy.value = null
            }
        }
    }

    fun setPartySize(n: Int) {
        partySize.value = n.coerceIn(1, maxOf(1, state.value.maxParty))
    }

    fun request() = run(Busy.Request) {
        repo.requestSeat(seatId, partySize.value, message.text.toString(), foodNeeds.text.toString())
            .reportTo(messenger, "Request sent. The host will reply soon.")
            .onSuccess { message.clearText(); foodNeeds.clearText() }
    }

    fun joinWaitlist() = run(Busy.Waitlist) {
        repo.joinWaitlist(seatId, partySize.value, message.text.toString(), foodNeeds.text.toString())
            .reportTo(messenger, "You're on the waitlist. We'll tell you if a seat opens.")
            .onSuccess { message.clearText(); foodNeeds.clearText() }
    }

    /** Text for the share sheet: where the guest will be, for someone they trust. */
    fun plansText(): String? {
        val s = state.value
        val seat = s.seat ?: return null
        return "Salaam! I'm going to iftar with ${seat.hostName} (approved by ${s.mosque?.name ?: "a partner mosque"}) " +
            "on ${seat.date.format(SHARE_DATE)} at ${com.seatatthetable.app.core.ui.timeLabel(seat.iftarTime)}. " +
            "Address: ${seat.address}, ${seat.area}. I'll message you when I'm home. (Sent from A Seat at the Table)"
    }

    fun plansShared() {
        val request = state.value.myActiveRequest ?: return
        viewModelScope.launch { repo.markPlansShared(request.id).reportTo(messenger, "We'll remind you to tell them when you're home.") }
    }

    fun cancel(requestId: String) = run(Busy.Cancel) {
        repo.cancelRequest(requestId).reportTo(messenger, "Request cancelled.")
    }

    fun respond(requestId: String, accept: Boolean, onAccepted: () -> Unit = {}) = run(Busy.Respond(requestId)) {
        repo.respondToRequest(requestId, accept)
            .reportTo(messenger, if (accept) "Accepted. The guest can now see your address." else "Declined.")
            .onSuccess { if (accept) onAccepted() }
    }

    fun remove(onDone: () -> Unit) = run(Busy.Remove) {
        repo.removeSeat(seatId).reportTo(messenger, "Iftar removed. Guests who asked have been told.").onSuccess { onDone() }
    }

    fun report(reason: String) = viewModelScope.launch {
        repo.reportSeat(seatId, reason).reportTo(messenger, "Thank you. The mosque team will look at this.")
    }
}

// ---------------------------------------------------------------------------------------------
// Offer or edit seats
// ---------------------------------------------------------------------------------------------

data class PostSeatUiState(
    val editing: Boolean = false,
    val days: List<LocalDate> = emptyList(),
    /** Days picked (indexes into [days]). Editing allows one; a new iftar can repeat on several. */
    val selected: Set<Int> = setOf(0),
    /** True: each day uses that day's sunset in the area. False: [time] on every day. */
    val followSunset: Boolean = true,
    val time: LocalTime = LocalTime.of(18, 0),
    val foods: Set<FoodTag> = emptySet(),
    val languages: Set<Language> = setOf(Language.ENGLISH),
    val home: Set<HomeTag> = emptySet(),
    val seats: Int = 3,
    /** When editing: seats already given to accepted guests (the minimum). */
    val minSeats: Int = 1,
    val sistersOnly: Boolean = false,
    val familyFriendly: Boolean = true,
    val busy: Boolean = false,
) {
    val pickedDates: List<LocalDate> get() = selected.sorted().mapNotNull { days.getOrNull(it) }
}

@HiltViewModel(assistedFactory = PostSeatViewModel.Factory::class)
class PostSeatViewModel @AssistedInject constructor(
    @Assisted private val editSeatId: String?,
    private val repo: AppRepository,
    private val messenger: Messenger,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(editSeatId: String?): PostSeatViewModel
    }

    val area = TextFieldState()
    val address = TextFieldState()
    val notes = TextFieldState()

    private val _state = MutableStateFlow(
        PostSeatUiState(days = (0L..13L).map { LocalDate.now().plusDays(it) }),
    )
    val state: StateFlow<PostSeatUiState> = _state.asStateFlow()

    init {
        val editing = editSeatId?.let { id -> repo.seats.value.firstOrNull { it.id == id } }
        if (editing != null) {
            area.setTextAndPlaceCursorAtEnd(editing.area)
            address.setTextAndPlaceCursorAtEnd(editing.address)
            notes.setTextAndPlaceCursorAtEnd(editing.notes)
            _state.update { s ->
                s.copy(
                    editing = true,
                    selected = setOf(s.days.indexOf(editing.date).coerceAtLeast(0)),
                    followSunset = editing.iftarTime == Areas.iftarTime(editing.date, editing.area),
                    time = editing.iftarTime,
                    foods = editing.foods,
                    languages = editing.languages,
                    home = editing.home,
                    seats = editing.totalSeats,
                    minSeats = maxOf(1, editing.taken),
                    sistersOnly = editing.sistersOnly,
                    familyFriendly = editing.familyFriendly,
                )
            }
        } else {
            repo.currentUser.value?.let { user ->
                area.setTextAndPlaceCursorAtEnd(user.area)
                if (user.hostType != HostType.FAMILY) _state.update { it.copy(seats = 20) }
                // Hosts usually repeat their table details, so start from their last iftar.
                repo.seats.value.filter { it.hostId == user.id }.maxByOrNull { it.date }?.let { last ->
                    address.setTextAndPlaceCursorAtEnd(last.address)
                    _state.update { it.copy(foods = last.foods, languages = last.languages, home = last.home) }
                }
            }
        }
    }

    /** Editing: picks the one day. New: adds or removes a day (keeps at least one). */
    fun toggleDay(i: Int) = _state.update { s ->
        when {
            s.editing -> s.copy(selected = setOf(i))
            i in s.selected && s.selected.size > 1 -> s.copy(selected = s.selected - i)
            else -> s.copy(selected = s.selected + i)
        }
    }

    fun repeatFridays() = _state.update { s ->
        s.copy(selected = s.days.indices.filter { s.days[it].dayOfWeek == DayOfWeek.FRIDAY }.toSet().ifEmpty { s.selected })
    }

    fun repeatNextWeek() = _state.update { it.copy(selected = (0 until minOf(7, it.days.size)).toSet()) }
    fun justOneDay() = _state.update { it.copy(selected = setOf(it.selected.min())) }

    /** Sunset in the typed area on the first picked day. */
    fun sunsetFor(date: LocalDate): LocalTime = Areas.iftarTime(date, area.text.toString())

    fun setTime(t: LocalTime) = _state.update { it.copy(time = t, followSunset = false) }
    fun useSunset() = _state.update { it.copy(followSunset = true) }
    fun toggleFood(f: FoodTag) = _state.update { it.copy(foods = it.foods.toggle(f)) }
    fun toggleLanguage(l: Language) = _state.update { it.copy(languages = it.languages.toggle(l)) }
    fun toggleHome(h: HomeTag) = _state.update { it.copy(home = it.home.toggle(h)) }
    fun setSeats(n: Int) = _state.update { it.copy(seats = n.coerceIn(it.minSeats, FakeRepository.MAX_SEATS)) }
    fun setSisters(v: Boolean) = _state.update { it.copy(sistersOnly = v) }
    fun setFamily(v: Boolean) = _state.update { it.copy(familyFriendly = v) }

    fun save(onDone: () -> Unit) {
        val s = _state.value
        if (s.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val drafts = s.pickedDates.map { date ->
                SeatDraft(
                    date = date,
                    iftarTime = if (s.followSunset) sunsetFor(date) else s.time,
                    area = area.text.toString(),
                    address = address.text.toString(),
                    totalSeats = s.seats,
                    notes = notes.text.toString(),
                    sistersOnly = s.sistersOnly,
                    familyFriendly = s.familyFriendly,
                    foods = s.foods,
                    languages = s.languages,
                    home = s.home,
                )
            }
            val result = if (editSeatId != null) {
                repo.updateSeat(editSeatId, drafts.first()).reportTo(messenger, "Changes saved. Guests who asked have been told.")
            } else {
                repo.postSeats(drafts).reportTo(messenger, if (drafts.size == 1) "Seats posted." else "Posted on ${drafts.size} days.")
            }
            _state.update { it.copy(busy = false) }
            result.onSuccess { onDone() }
        }
    }
}

/** "Friday 11 December": the friend may read the message on another day, so no "today" or "tomorrow". */
private val SHARE_DATE = java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM", java.util.Locale.getDefault())

/** Adds the item if missing, removes it if there. */
internal fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item
