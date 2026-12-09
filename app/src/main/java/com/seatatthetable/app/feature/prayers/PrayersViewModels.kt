package com.seatatthetable.app.feature.prayers

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seatatthetable.app.core.data.AppRepository
import com.seatatthetable.app.core.data.Carpool
import com.seatatthetable.app.core.data.CommunityRepository
import com.seatatthetable.app.core.data.FakeCommunityRepository
import com.seatatthetable.app.core.data.PrayerKind
import com.seatatthetable.app.core.data.PrayerPlace
import com.seatatthetable.app.core.data.RequestStatus
import com.seatatthetable.app.core.data.RideDraft
import com.seatatthetable.app.core.data.RideRequest
import com.seatatthetable.app.core.data.User
import com.seatatthetable.app.core.data.canOfferRides
import com.seatatthetable.app.core.data.canSeePickup
import com.seatatthetable.app.core.data.hiddenFor
import com.seatatthetable.app.core.data.rideDays
import com.seatatthetable.app.core.data.upcomingRides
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
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject

// ---------------------------------------------------------------------------------------------
// List of places
// ---------------------------------------------------------------------------------------------

data class PlaceItem(val place: PrayerPlace, val rides: Int, val seatsLeft: Int)

data class PrayersUiState(
    val loading: Boolean = true,
    val kind: PrayerKind = PrayerKind.TARAWEEH,
    val items: List<PlaceItem> = emptyList(),
)

@HiltViewModel
class PrayersViewModel @Inject constructor(
    app: AppRepository,
    community: CommunityRepository,
) : ViewModel() {
    private val kind = MutableStateFlow(PrayerKind.TARAWEEH)

    val state: StateFlow<PrayersUiState> =
        combine(app.currentUser, app.users, community.places, community.carpools, kind) { user, users, places, carpools, k ->
            val now = LocalDateTime.now()
            val hidden = hiddenFor(user, users)
            val items = places.filter { it.kind == k && (it.eidDate == null || !it.eidDate.isBefore(now.toLocalDate())) }
                .map { place ->
                    val rides = upcomingRides(carpools, place.id, now, hidden)
                    PlaceItem(place, rides.size, rides.sumOf { it.seatsLeft })
                }
                // Places in the person's own area first.
                .sortedWith(compareBy<PlaceItem> { it.place.area != user?.area }.thenBy { it.place.name })
            PrayersUiState(loading = false, kind = k, items = items)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PrayersUiState())

    fun setKind(k: PrayerKind) = kind.update { k }
}

// ---------------------------------------------------------------------------------------------
// One place and its rides
// ---------------------------------------------------------------------------------------------

data class RideItem(
    val carpool: Carpool,
    val showPickup: Boolean,
    /** The signed-in person's latest request for this ride, if any. */
    val myRequest: RideRequest?,
    /** Requests the driver sees (empty for everyone else). */
    val driverRequests: List<RideRequest>,
)

sealed interface RideBusy {
    data class Request(val carpoolId: String) : RideBusy
    data class Cancel(val requestId: String) : RideBusy
    data class Answer(val requestId: String) : RideBusy
    data class Remove(val carpoolId: String) : RideBusy
}

data class PlaceDetailUiState(
    val loading: Boolean = true,
    val user: User? = null,
    val place: PrayerPlace? = null,
    val rides: List<RideItem> = emptyList(),
    val busy: RideBusy? = null,
) {
    val canOffer: Boolean get() = canOfferRides(user) && place != null && rideDays(place, LocalDate.now()).isNotEmpty()
    fun isDriver(c: Carpool) = c.driverId == user?.id
}

@HiltViewModel(assistedFactory = PlaceDetailViewModel.Factory::class)
class PlaceDetailViewModel @AssistedInject constructor(
    @Assisted private val placeId: String,
    app: AppRepository,
    private val community: CommunityRepository,
    private val messenger: Messenger,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(placeId: String): PlaceDetailViewModel
    }

    private val busy = MutableStateFlow<RideBusy?>(null)

    /** The signed-in person and everyone hidden from them by a block. */
    private val viewer = combine(app.currentUser, app.users) { user, users -> user to hiddenFor(user, users) }

    val state: StateFlow<PlaceDetailUiState> =
        combine(viewer, community.places, community.carpools, community.rideRequests, busy) { (user, hidden), places, carpools, requests, b ->
            val rides = upcomingRides(carpools, placeId, LocalDateTime.now(), hidden).map { c ->
                val forRide = requests.filter { it.carpoolId == c.id && it.riderId !in hidden }
                RideItem(
                    carpool = c,
                    showPickup = canSeePickup(user, c, requests),
                    myRequest = forRide.lastOrNull { it.riderId == user?.id },
                    driverRequests = if (c.driverId == user?.id) forRide.sortedBy { it.status.ordinal } else emptyList(),
                )
            }
            PlaceDetailUiState(loading = false, user = user, place = places.firstOrNull { it.id == placeId }, rides = rides, busy = b)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlaceDetailUiState())

    private fun run(what: RideBusy, block: suspend () -> Unit) {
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

    fun request(carpoolId: String, seats: Int, message: String) = run(RideBusy.Request(carpoolId)) {
        community.requestRide(carpoolId, seats, message).reportTo(messenger, "Request sent. The driver will reply soon.")
    }

    fun cancel(requestId: String) = run(RideBusy.Cancel(requestId)) {
        community.cancelRide(requestId).reportTo(messenger, "Ride request cancelled.")
    }

    fun answer(requestId: String, accept: Boolean, onAccepted: () -> Unit = {}) = run(RideBusy.Answer(requestId)) {
        community.answerRide(requestId, accept)
            .reportTo(messenger, if (accept) "Accepted. The rider can now see the pickup point." else "Declined.")
            .onSuccess { if (accept) onAccepted() }
    }

    fun remove(carpoolId: String) = run(RideBusy.Remove(carpoolId)) {
        community.removeRide(carpoolId).reportTo(messenger, "Ride removed. Riders who asked have been told.")
    }

    fun report(carpoolId: String, aboutUserId: String, reason: String) = viewModelScope.launch {
        community.reportRide(carpoolId, aboutUserId, reason).reportTo(messenger, "Thank you. The mosque team will look at this.")
    }

    fun block(userId: String, name: String) = viewModelScope.launch {
        community.blockUser(userId).reportTo(messenger, "$name is blocked.")
    }
}

// ---------------------------------------------------------------------------------------------
// Offer a ride
// ---------------------------------------------------------------------------------------------

data class OfferRideUiState(
    val place: PrayerPlace? = null,
    val days: List<LocalDate> = emptyList(),
    val dayIndex: Int = 0,
    val time: LocalTime = LocalTime.of(19, 45),
    val seats: Int = 3,
    val sistersOnly: Boolean = false,
    val returnRide: Boolean = true,
    val licenceAndInsurance: Boolean = false,
    val busy: Boolean = false,
)

@HiltViewModel(assistedFactory = OfferRideViewModel.Factory::class)
class OfferRideViewModel @AssistedInject constructor(
    @Assisted private val placeId: String,
    app: AppRepository,
    private val community: CommunityRepository,
    private val messenger: Messenger,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(placeId: String): OfferRideViewModel
    }

    val fromArea = TextFieldState()
    val pickup = TextFieldState()
    val notes = TextFieldState()

    private val _state = MutableStateFlow(OfferRideUiState())
    val state: StateFlow<OfferRideUiState> = _state.asStateFlow()

    init {
        val place = community.places.value.firstOrNull { it.id == placeId }
        app.currentUser.value?.let { fromArea.setTextAndPlaceCursorAtEnd(it.area) }
        if (place != null) {
            // Leave a little before the first prayer: longer for Eid, when parking is hard.
            val lead = when (place.kind) {
                PrayerKind.TARAWEEH -> 25L
                PrayerKind.JUMUAH -> 35L
                PrayerKind.EID -> 45L
            }
            _state.value = OfferRideUiState(
                place = place,
                days = rideDays(place, LocalDate.now()),
                time = place.times.first().minusMinutes(lead),
            )
        }
    }

    fun setDay(i: Int) = _state.update { it.copy(dayIndex = i) }
    fun setTime(t: LocalTime) = _state.update { it.copy(time = t) }
    fun setSeats(n: Int) = _state.update { it.copy(seats = n.coerceIn(1, FakeCommunityRepository.MAX_RIDE_SEATS)) }
    fun setSisters(v: Boolean) = _state.update { it.copy(sistersOnly = v) }
    fun setReturn(v: Boolean) = _state.update { it.copy(returnRide = v) }
    fun setLicence(v: Boolean) = _state.update { it.copy(licenceAndInsurance = v) }

    fun save(onDone: () -> Unit) {
        val s = _state.value
        if (s.busy || s.days.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val result = community.offerRide(
                RideDraft(
                    placeId = placeId,
                    date = s.days[s.dayIndex],
                    leaveAt = s.time,
                    fromArea = fromArea.text.toString(),
                    pickupPoint = pickup.text.toString(),
                    totalSeats = s.seats,
                    sistersOnly = s.sistersOnly,
                    returnRide = s.returnRide,
                    notes = notes.text.toString(),
                    licenceAndInsurance = s.licenceAndInsurance,
                ),
            ).reportTo(messenger, "Ride offered. You'll get an update when someone asks.")
            _state.update { it.copy(busy = false) }
            result.onSuccess {
                pickup.clearText()
                onDone()
            }
        }
    }
}

/** Pending requests waiting for this driver, for the Prayers tab badge. */
fun pendingForDriver(userId: String?, carpools: List<Carpool>, requests: List<RideRequest>): Int {
    if (userId == null) return 0
    val mine = carpools.filter { it.driverId == userId && !it.removed }.map { it.id }.toSet()
    return requests.count { it.carpoolId in mine && it.status == RequestStatus.PENDING }
}
