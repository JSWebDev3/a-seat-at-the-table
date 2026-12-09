package com.seatatthetable.app.navigation

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.window.core.layout.WindowSizeClass
import com.seatatthetable.app.R
import com.seatatthetable.app.core.data.Role
import com.seatatthetable.app.core.data.User
import com.seatatthetable.app.core.reminders.DeepLinks
import com.seatatthetable.app.core.ui.FitText
import com.seatatthetable.app.core.ui.LocalSharedTransitionScope
import com.seatatthetable.app.core.ui.LocalSnackbarHostState
import com.seatatthetable.app.core.ui.ScreenTransitions
import com.seatatthetable.app.feature.auth.OnboardingRoute
import com.seatatthetable.app.feature.auth.SessionState
import com.seatatthetable.app.feature.auth.SessionViewModel
import com.seatatthetable.app.feature.auth.SignInRoute
import com.seatatthetable.app.feature.prayers.OfferRideRoute
import com.seatatthetable.app.feature.prayers.PlaceDetailRoute
import com.seatatthetable.app.feature.prayers.PrayersRoute
import com.seatatthetable.app.feature.profile.ApprovalsRoute
import com.seatatthetable.app.feature.profile.ProfileRoute
import com.seatatthetable.app.feature.profile.ReportsRoute
import com.seatatthetable.app.feature.profile.SafetyRoute
import com.seatatthetable.app.feature.requests.RequestsRoute
import com.seatatthetable.app.feature.seats.PostSeatRoute
import com.seatatthetable.app.feature.seats.SeatDetailRoute
import com.seatatthetable.app.feature.seats.SeatsRoute
import com.seatatthetable.app.feature.updates.UpdatesRoute
import kotlinx.serialization.Serializable

// Type-safe Navigation 3 keys. They are serializable so the back stack survives process death.
@Serializable data object SeatsKey : NavKey
@Serializable data object RequestsKey : NavKey
@Serializable data object ProfileKey : NavKey
@Serializable data class SeatDetailKey(val seatId: String) : NavKey
/** Offer new seats, or edit an existing seat when [editSeatId] is set. */
@Serializable data class PostSeatKey(val editSeatId: String? = null) : NavKey
@Serializable data object UpdatesKey : NavKey
@Serializable data object ApprovalsKey : NavKey
@Serializable data object ReportsKey : NavKey
@Serializable data object SafetyKey : NavKey
@Serializable data object PrayersKey : NavKey
@Serializable data class PrayerPlaceKey(val placeId: String) : NavKey
@Serializable data class OfferRideKey(val placeId: String) : NavKey

private enum class TopLevel(val key: NavKey, @DrawableRes val icon: Int, @DrawableRes val selectedIcon: Int) {
    SEATS(SeatsKey, R.drawable.ic_home, R.drawable.ic_home_filled),
    PRAYERS(PrayersKey, R.drawable.ic_mosque, R.drawable.ic_mosque),
    REQUESTS(RequestsKey, R.drawable.ic_inbox, R.drawable.ic_inbox_filled),
    PROFILE(ProfileKey, R.drawable.ic_person, R.drawable.ic_person_filled),
    ;

    fun label(user: User) = when (this) {
        SEATS -> "Iftars"
        PRAYERS -> "Prayers"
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
                is SessionState.SignedIn -> key(s.user.id) { MainShell(s.user, session) }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3AdaptiveApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MainShell(user: User, session: SessionViewModel) {
    val backStack = rememberNavBackStack(SeatsKey)
    val current = backStack.lastOrNull()
    val currentTab = TopLevel.entries.firstOrNull { it.key == current }
    val badges by session.badges.collectAsStateWithLifecycle()
    val adaptive = currentWindowAdaptiveInfoV2()
    // Two panes (list + detail) from medium width up: tablets, foldables, landscape.
    val wide = adaptive.windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val transitions = ScreenTransitions(MaterialTheme.motionScheme)
    val listDetail = rememberListDetailSceneStrategy<NavKey>()

    fun navigate(key: NavKey) {
        // In two-pane mode a new detail replaces the old one instead of stacking up.
        val last = backStack.lastOrNull()
        val sameDetail = (key is SeatDetailKey && last is SeatDetailKey) || (key is PrayerPlaceKey && last is PrayerPlaceKey)
        if (wide && sameDetail) backStack.removeAt(backStack.lastIndex)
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

    // A tapped reminder notification opens that iftar.
    val deepLink by DeepLinks.seat.collectAsStateWithLifecycle()
    LaunchedEffect(deepLink) {
        deepLink?.let {
            navigate(SeatDetailKey(it))
            DeepLinks.consumed()
        }
    }

    val tabMeta = NavDisplay.transitionSpec(transitions.fadeThrough())
    val placeholder = ListDetailSceneStrategy.listPane(detailPlaceholder = { DetailPlaceholder("Pick an iftar to see the details") })
    val prayerPlaceholder = ListDetailSceneStrategy.listPane(detailPlaceholder = { DetailPlaceholder("Pick a place to see its rides") })

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            TopLevel.entries.forEach { tab ->
                val selected = currentTab == tab
                val count = when (tab) {
                    TopLevel.REQUESTS -> badges.requests
                    TopLevel.PRAYERS -> badges.rides
                    else -> 0
                }
                item(
                    selected = selected,
                    onClick = { selectTab(tab) },
                    icon = {
                        BadgedBox(badge = { if (count > 0) Badge { Text(count.toString()) } }) {
                            Icon(painterResource(if (selected) tab.selectedIcon else tab.icon), contentDescription = null)
                        }
                    },
                    label = { FitText(tab.label(user)) },
                )
            }
        },
        // Bottom bar on phones, rail on tablets. On phones it hides on detail screens.
        layoutType = if (currentTab != null || wide) {
            NavigationSuiteScaffoldDefaults.navigationSuiteType(adaptive)
        } else {
            NavigationSuiteType.None
        },
    ) {
        SharedTransitionLayout {
            CompositionLocalProvider(LocalSharedTransitionScope provides if (wide) null else this) {
                NavDisplay(
                    backStack = backStack,
                    onBack = ::back,
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                    sceneStrategies = listOf(listDetail),
                    transitionSpec = transitions.push(),
                    popTransitionSpec = transitions.pop(),
                    predictivePopTransitionSpec = transitions.predictivePop(),
                    entryProvider = entryProvider {
                        entry<SeatsKey>(metadata = tabMeta + placeholder) {
                            SeatsRoute(
                                onOpenSeat = { navigate(SeatDetailKey(it)) },
                                onOfferSeats = { navigate(PostSeatKey()) },
                                onUpdates = { navigate(UpdatesKey) },
                            )
                        }
                        entry<PrayersKey>(metadata = tabMeta + prayerPlaceholder) {
                            PrayersRoute(onOpenPlace = { navigate(PrayerPlaceKey(it)) })
                        }
                        entry<PrayerPlaceKey>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
                            PlaceDetailRoute(
                                key.placeId,
                                onBack = ::back,
                                onOfferRide = { navigate(OfferRideKey(it)) },
                                onSafety = { navigate(SafetyKey) },
                            )
                        }
                        entry<OfferRideKey> { key -> OfferRideRoute(key.placeId, onBack = ::back) }
                        entry<RequestsKey>(metadata = tabMeta + placeholder) {
                            RequestsRoute(onOpenSeat = { navigate(SeatDetailKey(it)) })
                        }
                        entry<ProfileKey>(metadata = tabMeta) {
                            ProfileRoute(
                                onApprovals = { navigate(ApprovalsKey) },
                                onReports = { navigate(ReportsKey) },
                                onSafety = { navigate(SafetyKey) },
                            )
                        }
                        entry<UpdatesKey>(metadata = placeholder) {
                            UpdatesRoute(
                                onBack = ::back,
                                onOpenSeat = { navigate(SeatDetailKey(it)) },
                                onOpenPlace = { navigate(PrayerPlaceKey(it)) },
                            )
                        }
                        entry<ReportsKey>(metadata = placeholder) {
                            ReportsRoute(onBack = ::back, onOpenSeat = { navigate(SeatDetailKey(it)) }, onOpenPlace = { navigate(PrayerPlaceKey(it)) })
                        }
                        entry<SeatDetailKey>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
                            SeatDetailRoute(
                                key.seatId,
                                onBack = ::back,
                                onSafety = { navigate(SafetyKey) },
                                onEdit = { navigate(PostSeatKey(editSeatId = it)) },
                            )
                        }
                        entry<PostSeatKey> { key -> PostSeatRoute(editSeatId = key.editSeatId, onBack = ::back) }
                        entry<ApprovalsKey> { ApprovalsRoute(onBack = ::back) }
                        entry<SafetyKey> { SafetyRoute(onBack = ::back) }
                    },
                )
            }
        }
    }
}

/** Right-hand pane on tablets before an iftar is picked. */
@Composable
private fun DetailPlaceholder(text: String) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Icon(
            painterResource(R.drawable.ic_restaurant),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}
