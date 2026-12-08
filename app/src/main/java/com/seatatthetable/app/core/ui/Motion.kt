package com.seatatthetable.app.core.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.navigation3.ui.LocalNavAnimatedContentScope

/**
 * Shared element support. The app shell puts a [SharedTransitionScope] here; it is null on
 * two-pane (tablet) layouts, where the list and detail are on screen together.
 */
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/** Shared keys so a seat card and its detail screen can morph into each other. */
object SharedKeys {
    fun seatCard(seatId: String) = "seat-card-$seatId"
    fun seatBadge(seatId: String) = "seat-badge-$seatId"
    fun seatTitle(seatId: String) = "seat-title-$seatId"
}

/**
 * Container transform between screens (card bounds grow into the detail section).
 * Does nothing when there is no shared transition scope.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.morphBounds(key: String): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val animated = LocalNavAnimatedContentScope.current
    return with(shared) {
        this@morphBounds.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = animated,
            boundsTransform = ExpressiveBounds,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
        )
    }
}

/** The same element (for example the host badge) flies from the list to the detail screen. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.morphElement(key: String): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val animated = LocalNavAnimatedContentScope.current
    return with(shared) {
        this@morphElement.sharedElement(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = animated,
            boundsTransform = ExpressiveBounds,
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
private val ExpressiveBounds = BoundsTransform { _, _ -> spring(dampingRatio = 0.8f, stiffness = 380f) }

/**
 * Screen transitions, Material "shared axis X" style, driven by the expressive motion scheme:
 * forward slides in from the right, back slides out to the right, predictive back shrinks the
 * page while the user drags.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
class ScreenTransitions(private val motion: MotionScheme) {
    private fun offset(): FiniteAnimationSpec<IntOffset> = motion.defaultSpatialSpec()
    private fun <T> fade(): FiniteAnimationSpec<T> = motion.defaultEffectsSpec()

    private val slideIn: EnterTransition get() = slideInHorizontally(offset()) { it / 4 } + fadeIn(fade())
    private val slideOut: ExitTransition get() = slideOutHorizontally(offset()) { -it / 4 } + fadeOut(fade())

    fun <S> push(): AnimatedContentTransitionScope<S>.() -> ContentTransform = { slideIn togetherWith slideOut }

    fun <S> pop(): AnimatedContentTransitionScope<S>.() -> ContentTransform = {
        (slideInHorizontally(offset()) { -it / 4 } + fadeIn(fade())) togetherWith
            (slideOutHorizontally(offset()) { it / 4 } + fadeOut(fade()))
    }

    fun <S> predictivePop(): AnimatedContentTransitionScope<S>.(Int) -> ContentTransform = {
        (fadeIn(fade()) + scaleIn(fade(), initialScale = 1.05f)) togetherWith
            (scaleOut(fade(), targetScale = 0.9f) + fadeOut(fade()))
    }

    /** Switching tabs: fade through, no sideways motion. */
    fun <S> fadeThrough(): AnimatedContentTransitionScope<S>.() -> ContentTransform = {
        (fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.fastEffectsSpec(), initialScale = 0.97f)) togetherWith
            fadeOut(motion.fastEffectsSpec())
    }
}
