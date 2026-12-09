package com.seatatthetable.app

import android.app.Application
import com.seatatthetable.app.core.data.DemoStore
import com.seatatthetable.app.core.reminders.ReminderScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.MainScope
import javax.inject.Inject

@HiltAndroidApp
class SeatApplication : Application() {
    @Inject lateinit var reminders: ReminderScheduler
    @Inject lateinit var store: DemoStore

    override fun onCreate() {
        super.onCreate()
        val scope = MainScope()
        // Load the saved demo data first. The splash screen waits for it (see MainActivity).
        store.start(scope)
        reminders.start(scope)
    }
}
