package com.seatatthetable.app.navigation

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.res.painterResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.seatatthetable.app.R
import com.seatatthetable.app.core.data.Role
import com.seatatthetable.app.core.data.User
import com.seatatthetable.app.core.ui.LocalSnackbarHostState
import com.seatatthetable.app.feature.auth.OnboardingRoute
import com.seatatthetable.app.feature.auth.SessionState
import com.seatatthetable.app.feature.auth.SessionViewModel
import com.seatatthetable.app.feature.auth.SignInRoute
import com.seatatthetable.app.feature.profile.ApprovalsRoute
import com.seatatthetable.app.feature.profile.ProfileRoute
import com.seatatthetable.app.feature.profile.SafetyRoute
import com.seatatthetable.app.feature.requests.RequestsRoute
import com.seatatthetable.app.feature.seats.PostSeatRoute
import com.seatatthetable.app.feature.seats.SeatDetailRoute
import com.seatatthetable.app.feature.seats.SeatsRoute
import kotlinx.serialization.Serializable

// Type-safe Navigation 3 keys. They are serializable so the back stack survives process death.
@Serializable data object SeatsKey : NavKey
@Serializable data object RequestsKey : NavKey
@Serializable data object ProfileKey : NavKey
@Serializable data class SeatDetailKey(val seatId: String) : NavKey
@Serializable data object PostSeatKey : NavKey
@Serializable data object ApprovalsKey : NavKey
@Serializable data object SafetyKey : NavKey

private enum class TopLevel(val key: NavKey, @DrawableRes val icon: Int, @DrawableRes val selectedIcon: Int) {
    SEATS(SeatsKey, R.drawable.ic_home, R.drawable.ic_home_filled),
    REQUESTS(RequestsKey, R.drawable.ic_inbox, R.drawable.ic_inbox_filled),
    PROFILE(ProfileKey, R.drawable.ic_person, R.drawable.ic_person_filled),
    ;

    fun label(user: User) = when (this) {
        SEATS -> "Iftars"
        REQUESTS -> if (user.role == Role.HOST) "Requests" else "My requests"
        PROFILE -> "Profile"
    }
}

/** Root: signed out, profile setup, or the main app. */
@Composable
fun SeatApp(session: SessionViewModel = hiltViewModel()) {
    val state by session.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(session) {
        session.messages.collect {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(it)
        }
    }

    CompositionLocalProvider(LocalSnackbarHostState provides snackbar) {
        AnimatedContent(
            targetState = state,
            contentKey = { s -> if (s is SessionState.SignedIn) "main:${s.user.id}" else s::class.simpleName },
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "session",
        ) { s ->
            when (s) {
                SessionState.SignedOut -> SignInRoute()
                is SessionState.NeedsProfile -> OnboardingRoute()
                is SessionState.SignedIn -> key(s.user.id) { MainShell(s.user) }
            }
        }
    }
}

@Composable
private fun MainShell(user: User) {
    val backStack = rememberNavBackStack(SeatsKey)
    val current = backStack.lastOrNull()
    val currentTab = TopLevel.entries.firstOrNull { it.key == current }

    fun navigate(key: NavKey) {
        backStack.add(key)
    }

    fun back() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    fun selectTab(tab: TopLevel) {
        if (current == tab.key) return
        backStack.clear()
        backStack.add(tab.key)
    }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            TopLevel.entries.forEach { tab ->
                val selected = currentTab == tab
                item(
                    selected = selected,
                    onClick = { selectTab(tab) },
                    icon = { Icon(painterResource(if (selected) tab.selectedIcon else tab.icon), contentDescription = null) },
                    label = { Text(tab.label(user)) },
                )
            }
        },
        // Bottom bar on phones, rail on tablets; hidden on detail screens.
        layoutType = if (currentTab != null) {
            NavigationSuiteScaffoldDefaults.navigationSuiteType(currentWindowAdaptiveInfoV2())
        } else {
            NavigationSuiteType.None
        },
    ) {
        NavDisplay(
            backStack = backStack,
            onBack = ::back,
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<SeatsKey> {
                    SeatsRoute(onOpenSeat = { navigate(SeatDetailKey(it)) }, onOfferSeats = { navigate(PostSeatKey) })
                }
                entry<RequestsKey> { RequestsRoute(onOpenSeat = { navigate(SeatDetailKey(it)) }) }
                entry<ProfileKey> {
                    ProfileRoute(onApprovals = { navigate(ApprovalsKey) }, onSafety = { navigate(SafetyKey) })
                }
                entry<SeatDetailKey> { key ->
                    SeatDetailRoute(key.seatId, onBack = ::back, onSafety = { navigate(SafetyKey) })
                }
                entry<PostSeatKey> { PostSeatRoute(onBack = ::back) }
                entry<ApprovalsKey> { ApprovalsRoute(onBack = ::back) }
                entry<SafetyKey> { SafetyRoute(onBack = ::back) }
            },
        )
    }
}
