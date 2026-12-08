package com.seatatthetable.app.feature.seats

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seatatthetable.app.core.data.AppRepository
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
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

// ---------------------------------------------------------------------------------------------
// List
// ---------------------------------------------------------------------------------------------

data class SeatItem(val seat: Seat, val myStatus: RequestStatus?, val newRequests: Int)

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
        val items = visibleSeats(seats, user, f, LocalDate.now()).map { seat ->
            SeatItem(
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
) {
    val isMine: Boolean get() = seat != null && seat.hostId == user?.id
    val isMosqueAdminForSeat: Boolean
        get() = seat != null && user?.isMosqueAdmin == true && user.mosqueId == seat.mosqueId
    val canEdit: Boolean get() = isMine && seat?.removed == false && !seat.date.isBefore(LocalDate.now())
    val canRemove: Boolean get() = (isMine || isMosqueAdminForSeat) && seat?.removed == false
    val maxParty: Int get() = minOf(FakeRepository.MAX_PARTY, seat?.seatsLeft ?: 0)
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
    private val busy = MutableStateFlow<Busy?>(null)

    val state: StateFlow<SeatDetailUiState> =
        combine(repo.currentUser, repo.seats, repo.requests, repo.mosques, busy) { user, seats, requests, mosques, b ->
            val seat = seats.firstOrNull { it.id == seatId }
            val mine = requests.filter { it.seatId == seatId && it.guestId == user?.id }
            SeatDetailUiState(
                loading = false,
                user = user,
                seat = seat,
                mosque = mosques.firstOrNull { it.id == seat?.mosqueId },
                showAddress = seat != null && !seat.removed && canSeeAddress(user, seat, requests),
                myActiveRequest = mine.lastOrNull { it.isActive },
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
        repo.requestSeat(seatId, partySize.value, message.text.toString())
            .reportTo(messenger, "Request sent. The host will reply soon.")
            .onSuccess { message.clearText() }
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
    val dayIndex: Int = 0,
    val time: LocalTime = LocalTime.of(16, 48),
    val seats: Int = 3,
    /** When editing: seats already given to accepted guests (the minimum). */
    val minSeats: Int = 1,
    val sistersOnly: Boolean = false,
    val familyFriendly: Boolean = true,
    val busy: Boolean = false,
)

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
                    dayIndex = s.days.indexOf(editing.date).coerceAtLeast(0),
                    time = editing.iftarTime,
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
            }
        }
    }

    fun setDay(i: Int) = _state.update { it.copy(dayIndex = i) }
    fun setTime(t: LocalTime) = _state.update { it.copy(time = t) }
    fun setSeats(n: Int) = _state.update { it.copy(seats = n.coerceIn(it.minSeats, FakeRepository.MAX_SEATS)) }
    fun setSisters(v: Boolean) = _state.update { it.copy(sistersOnly = v) }
    fun setFamily(v: Boolean) = _state.update { it.copy(familyFriendly = v) }

    fun save(onDone: () -> Unit) {
        val s = _state.value
        if (s.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val draft = SeatDraft(
                date = s.days[s.dayIndex],
                iftarTime = s.time,
                area = area.text.toString(),
                address = address.text.toString(),
                totalSeats = s.seats,
                notes = notes.text.toString(),
                sistersOnly = s.sistersOnly,
                familyFriendly = s.familyFriendly,
            )
            val result = if (editSeatId != null) {
                repo.updateSeat(editSeatId, draft).reportTo(messenger, "Changes saved. Guests who asked have been told.")
            } else {
                repo.postSeat(draft).reportTo(messenger, "Seats posted.")
            }
            _state.update { it.copy(busy = false) }
            result.onSuccess { onDone() }
        }
    }
}
