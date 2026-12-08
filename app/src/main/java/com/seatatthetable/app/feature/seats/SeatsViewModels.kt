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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

// ---------------------------------------------------------------------------------------------
// List
// ---------------------------------------------------------------------------------------------

data class SeatItem(val seat: Seat, val myStatus: RequestStatus?, val newRequests: Int)

data class SeatsUiState(
    val user: User? = null,
    val filters: SeatFilters = SeatFilters(),
    val items: List<SeatItem> = emptyList(),
    val pendingMosqueName: String? = null,
    val rejected: Boolean = false,
)

@HiltViewModel
class SeatsViewModel @Inject constructor(
    private val repo: AppRepository,
    private val messenger: Messenger,
) : ViewModel() {
    private val filters = MutableStateFlow(SeatFilters())

    val state: StateFlow<SeatsUiState> =
        combine(repo.currentUser, repo.seats, repo.requests, repo.mosques, filters) { user, seats, requests, mosques, f ->
            if (user == null) return@combine SeatsUiState(filters = f)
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

data class SeatDetailUiState(
    val loading: Boolean = true,
    val user: User? = null,
    val seat: Seat? = null,
    val mosque: Mosque? = null,
    val showAddress: Boolean = false,
    val myActiveRequest: SeatRequest? = null,
    val hostRequests: List<SeatRequest> = emptyList(),
) {
    val isMine: Boolean get() = seat != null && seat.hostId == user?.id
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

    val state: StateFlow<SeatDetailUiState> =
        combine(repo.currentUser, repo.seats, repo.requests, repo.mosques) { user, seats, requests, mosques ->
            val seat = seats.firstOrNull { it.id == seatId }
            SeatDetailUiState(
                loading = false,
                user = user,
                seat = seat,
                mosque = mosques.firstOrNull { it.id == seat?.mosqueId },
                showAddress = seat != null && canSeeAddress(user, seat, requests),
                myActiveRequest = requests.lastOrNull { it.seatId == seatId && it.guestId == user?.id && it.isActive },
                hostRequests = if (seat != null && seat.hostId == user?.id) {
                    requests.filter { it.seatId == seatId }.sortedBy { it.status.ordinal }
                } else {
                    emptyList()
                },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SeatDetailUiState())

    fun setPartySize(n: Int) {
        partySize.value = n.coerceIn(1, maxOf(1, state.value.maxParty))
    }

    fun request() = viewModelScope.launch {
        repo.requestSeat(seatId, partySize.value, message.text.toString())
            .reportTo(messenger, "Request sent. The host will reply soon.")
            .onSuccess { message.clearText() }
    }

    fun cancel(requestId: String) = viewModelScope.launch {
        repo.cancelRequest(requestId).reportTo(messenger, "Request cancelled.")
    }

    fun respond(requestId: String, accept: Boolean) = viewModelScope.launch {
        repo.respondToRequest(requestId, accept)
            .reportTo(messenger, if (accept) "Accepted. The guest can now see your address." else "Declined.")
    }

    fun report(reason: String) = viewModelScope.launch {
        repo.reportSeat(seatId, reason).reportTo(messenger, "Thank you. The mosque team will look at this.")
    }
}

// ---------------------------------------------------------------------------------------------
// Post seats
// ---------------------------------------------------------------------------------------------

data class PostSeatUiState(
    val days: List<LocalDate> = emptyList(),
    val dayIndex: Int = 0,
    val seats: Int = 3,
    val sistersOnly: Boolean = false,
    val familyFriendly: Boolean = true,
)

@HiltViewModel
class PostSeatViewModel @Inject constructor(
    private val repo: AppRepository,
    private val messenger: Messenger,
) : ViewModel() {
    val time = TextFieldState("At Maghrib")
    val area = TextFieldState()
    val address = TextFieldState()
    val notes = TextFieldState()

    private val _state = MutableStateFlow(
        PostSeatUiState(days = (0L..6L).map { LocalDate.now().plusDays(it) }),
    )
    val state: StateFlow<PostSeatUiState> = _state

    init {
        repo.currentUser.value?.let { user ->
            area.setTextAndPlaceCursorAtEnd(user.area)
            if (user.hostType != HostType.FAMILY) _state.update { it.copy(seats = 20) }
        }
    }

    fun setDay(i: Int) = _state.update { it.copy(dayIndex = i) }
    fun setSeats(n: Int) = _state.update { it.copy(seats = n.coerceIn(1, FakeRepository.MAX_SEATS)) }
    fun setSisters(v: Boolean) = _state.update { it.copy(sistersOnly = v) }
    fun setFamily(v: Boolean) = _state.update { it.copy(familyFriendly = v) }

    fun post(onDone: () -> Unit) = viewModelScope.launch {
        val s = _state.value
        repo.postSeat(
            SeatDraft(
                date = s.days[s.dayIndex],
                iftarTime = time.text.toString(),
                area = area.text.toString(),
                address = address.text.toString(),
                totalSeats = s.seats,
                notes = notes.text.toString(),
                sistersOnly = s.sistersOnly,
                familyFriendly = s.familyFriendly,
            ),
        ).reportTo(messenger, "Seats posted.").onSuccess { onDone() }
    }
}
