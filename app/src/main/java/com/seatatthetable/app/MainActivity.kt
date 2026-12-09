package com.seatatthetable.app

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.seatatthetable.app.core.data.DemoStore
import com.seatatthetable.app.core.reminders.DeepLinks
import com.seatatthetable.app.core.reminders.Notifications
import com.seatatthetable.app.core.ui.theme.SeatTheme
import com.seatatthetable.app.navigation.SeatApp
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var store: DemoStore

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        // Keep the splash up until the saved data has loaded (a few milliseconds), so the first screen is right.
        splashScreen.setKeepOnScreenCondition { !(::store.isInitialized && store.ready.value) }
        splashScreen.setOnExitAnimationListener { splash ->
            // The icon grows and fades while the splash slides away: a short, springy hand-off.
            val icon = splash.iconView
            AnimatorSet().apply {
                playTogether(
                    ObjectAnimator.ofFloat(icon, View.SCALE_X, 1f, 1.4f),
                    ObjectAnimator.ofFloat(icon, View.SCALE_Y, 1f, 1.4f),
                    ObjectAnimator.ofFloat(splash.view, View.ALPHA, 1f, 0f),
                )
                duration = 350L
                doOnEnd { splash.remove() }
                start()
            }
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handle(intent)
        setContent {
            SeatTheme {
                SeatApp()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        DeepLinks.openSeat(intent?.getStringExtra(Notifications.EXTRA_SEAT_ID))
    }
}
