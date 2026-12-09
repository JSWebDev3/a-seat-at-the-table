package com.seatatthetable.app.feature.auth

import androidx.compose.foundation.text.input.TextFieldState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seatatthetable.app.core.data.AppRepository
import com.seatatthetable.app.core.data.CommunityRepository
import com.seatatthetable.app.feature.prayers.pendingForDriver
import com.seatatthetable.app.core.data.HostType
import com.seatatthetable.app.core.data.Mosque
import com.seatatthetable.app.core.data.Role
import com.seatatthetable.app.core.data.SignInResult
import com.seatatthetable.app.core.data.User
import com.seatatthetable.app.core.data.RequestStatus
import com.seatatthetable.app.core.data.canThank
import java.time.LocalDateTime
import com.seatatthetable.app.core.ui.Messenger
import com.seatatthetable.app.core.ui.reportTo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** Email typed on sign-in that has no account yet. Shared by sign-in and onboarding. */
@Singleton
class SignUpDraft @Inject constructor() {
    val email = MutableStateFlow<String?>(null)
}

sealed interface SessionState {
    data object SignedOut : SessionState
    data class NeedsProfile(val email: String) : SessionState
    data class SignedIn(val user: User) : SessionState
}

@HiltViewModel
class SessionViewModel @Inject constructor(
    repo: AppRepository,
    community: CommunityRepository,
    draft: SignUpDraft,
    messenger: Messenger,
) : ViewModel() {
    val state: StateFlow<SessionState> = combine(repo.currentUser, draft.email) { user, email ->
        when {
            user != null -> SessionState.SignedIn(user)
            email != null -> SessionState.NeedsProfile(email)
            else -> SessionState.SignedOut
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SessionState.SignedOut)

    val messages = messenger.messages

    /** Number on the Requests tab: requests to answer (hosts) or hosts to thank (guests). */
    val badges: StateFlow<NavBadges> = combine(
        repo.currentUser, repo.seats, repo.requests, community.carpools, community.rideRequests,
    ) { user, seats, requests, carpools, rideRequests ->
        if (user == null) return@combine NavBadges()
        val byId = seats.associateBy { it.id }
        val count = if (user.role == Role.HOST) {
            requests.count { byId[it.seatId]?.hostId == user.id && it.status == RequestStatus.PENDING }
        } else {
            val now = LocalDateTime.now()
            requests.count { it.guestId == user.id && canThank(it, byId[it.seatId], now) }
        }
        NavBadges(requests = count, rides = pendingForDriver(user.id, carpools, rideRequests))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NavBadges())
}

/** [rides]: ride requests waiting for this driver (Prayers tab). */
data class NavBadges(val requests: Int = 0, val rides: Int = 0)

@HiltViewModel
class SignInViewModel @Inject constructor(
    private val repo: AppRepository,
    private val draft: SignUpDraft,
    private val messenger: Messenger,
) : ViewModel() {
    val email = TextFieldState()

    fun continueWithEmail() {
        val typed = email.text.toString().trim()
        viewModelScope.launch {
            repo.signIn(typed).reportTo(messenger).onSuccess {
                if (it is SignInResult.NeedsProfile) draft.email.value = typed
            }
        }
    }

    fun demoSignIn(userId: String) {
        viewModelScope.launch { repo.signInAs(userId).reportTo(messenger) }
    }
}

data class OnboardingUiState(
    val email: String = "",
    val mosques: List<Mosque> = emptyList(),
    val role: Role? = null,
    val area: String? = null,
    val hostType: HostType? = null,
    val mosqueId: String? = null,
    /** The person confirms they are 18 or older. Required. */
    val isAdult: Boolean = false,
) {
    val areas: List<String> get() = mosques.map { it.area }.distinct()
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val repo: AppRepository,
    private val draft: SignUpDraft,
    private val messenger: Messenger,
) : ViewModel() {
    val name = TextFieldState()
    private val choices = MutableStateFlow(OnboardingUiState())

    val state: StateFlow<OnboardingUiState> =
        combine(choices, repo.mosques, draft.email) { c, mosques, email ->
            c.copy(mosques = mosques, email = email.orEmpty())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OnboardingUiState())

    fun setRole(role: Role) = choices.update { it.copy(role = role) }
    fun setArea(area: String) = choices.update { it.copy(area = area) }
    fun setHostType(type: HostType) = choices.update { it.copy(hostType = type) }
    fun setMosque(id: String) = choices.update { it.copy(mosqueId = id) }
    fun setAdult(v: Boolean) = choices.update { it.copy(isAdult = v) }

    fun canSubmit(s: OnboardingUiState): Boolean =
        name.text.isNotBlank() && s.role != null && s.area != null && s.isAdult &&
            (s.role == Role.GUEST || (s.hostType != null && s.mosqueId != null))

    fun submit() {
        val s = state.value
        val role = s.role ?: return
        val area = s.area ?: return
        viewModelScope.launch {
            repo.createProfile(name.text.toString(), s.email, role, area, s.mosqueId, s.hostType, s.isAdult)
                .reportTo(
                    messenger,
                    if (role == Role.HOST) "Profile created. Your mosque will review it." else "Welcome!",
                )
                .onSuccess { draft.email.value = null }
        }
    }

    fun back() {
        draft.email.value = null
    }
}
