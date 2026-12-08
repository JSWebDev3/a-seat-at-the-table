package com.seatatthetable.app

import android.app.Application
import com.seatatthetable.app.core.reminders.ReminderScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.MainScope
import javax.inject.Inject

@HiltAndroidApp
class SeatApplication : Application() {
    @Inject lateinit var reminders: ReminderScheduler

    override fun onCreate() {
        super.onCreate()
        reminders.start(MainScope())
    }
}
