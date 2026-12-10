package com.seatatthetable.app.core.reminders

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.seatatthetable.app.MainActivity
import com.seatatthetable.app.R
import com.seatatthetable.app.core.data.AppRepository
import com.seatatthetable.app.core.data.RequestStatus
import com.seatatthetable.app.core.data.Role
import com.seatatthetable.app.core.ui.canPostNotifications
import com.seatatthetable.app.core.ui.timeLabel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** One reminder the app wants on the phone. */
data class PlannedReminder(
    val name: String,
    val at: LocalDateTime,
    val title: String,
    val body: String,
    val seatId: String,
)

/**
 * Works out which reminders the signed-in person needs. Pure, so it is easy to test:
 * - accepted guest: 30 minutes before iftar (with the address), and a thank-you nudge 2 hours after
 * - accepted guest who shared their plans: "home safe?" 3 hours after, to tell the person they told
 * - host with accepted guests: 1 hour before iftar
 */
fun planReminders(repo: AppRepository): List<PlannedReminder> {
    val me = repo.currentUser.value ?: return emptyList()
    val seats = repo.seats.value.filter { !it.removed }.associateBy { it.id }
    val requests = repo.requests.value
    return if (me.role == Role.GUEST) {
        requests.filter { it.guestId == me.id && it.status == RequestStatus.ACCEPTED }.flatMap { r ->
            val seat = seats[r.seatId] ?: return@flatMap emptyList()
            buildList {
                add(
                    PlannedReminder(
                        "iftar-${seat.id}", seat.startsAt.minusMinutes(30),
                        "Iftar with ${seat.hostName} at ${timeLabel(seat.iftarTime)}",
                        "${seat.address}. Bring dates if you like, and tell a friend where you are going.",
                        seat.id,
                    ),
                )
                if (r.sharedPlans) {
                    add(
                        PlannedReminder(
                            "home-${seat.id}", seat.startsAt.plusHours(3),
                            "Home safe?",
                            "Let the person you told know you are back from iftar with ${seat.hostName}.",
                            seat.id,
                        ),
                    )
                }
                if (r.thankYou == null) {
                    add(
                        PlannedReminder(
                            "thanks-${seat.id}", seat.startsAt.plusHours(2),
                            "How was iftar with ${seat.hostName}?",
                            "Say thank you. A short note means a lot to your host.",
                            seat.id,
                        ),
                    )
                }
            }
        }
    } else {
        seats.values.filter { it.hostId == me.id }.mapNotNull { seat ->
            val coming = requests.filter { it.seatId == seat.id && it.status == RequestStatus.ACCEPTED }.sumOf { it.partySize }
            if (coming == 0) return@mapNotNull null
            PlannedReminder(
                "host-${seat.id}", seat.startsAt.minusHours(1),
                "$coming ${if (coming == 1) "guest is" else "guests are"} coming to your iftar",
                "Iftar is at ${timeLabel(seat.iftarTime)}. Open the app to see who is coming.",
                seat.id,
            )
        }
    }
}

@Singleton
class ReminderSettings @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)
    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY, true))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    fun setEnabled(value: Boolean) {
        prefs.edit { putBoolean(KEY, value) }
        _enabled.value = value
    }

    private companion object {
        const val KEY = "enabled"
    }
}

/**
 * Keeps WorkManager in step with the data: every change to the signed-in person, their seats or
 * requests re-plans the reminders. Old ones are cancelled, new or moved ones are (re)scheduled.
 */
@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repo: AppRepository,
    private val settings: ReminderSettings,
) {
    private val work get() = WorkManager.getInstance(context)
    private var scheduled = emptyMap<String, PlannedReminder>()

    fun start(scope: CoroutineScope) {
        Notifications.createChannel(context)
        combine(repo.currentUser, repo.seats, repo.requests, settings.enabled) { _, _, _, on ->
            if (on) planReminders(repo).filter { it.at.isAfter(LocalDateTime.now()) } else emptyList()
        }
            .distinctUntilChanged()
            .onEach(::apply)
            .launchIn(scope)
    }

    private fun apply(wanted: List<PlannedReminder>) {
        val byName = wanted.associateBy { it.name }
        (scheduled.keys - byName.keys).forEach { work.cancelUniqueWork(it) }
        byName.values.filter { scheduled[it.name] != it }.forEach { r ->
            val delay = Duration.between(LocalDateTime.now(), r.at).toMillis().coerceAtLeast(0)
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(KEY_TITLE to r.title, KEY_BODY to r.body, KEY_SEAT to r.seatId))
                .addTag(TAG)
                .build()
            work.enqueueUniqueWork(r.name, ExistingWorkPolicy.REPLACE, request)
        }
        scheduled = byName
    }

    /** For the demo: show the next reminder right now. */
    fun showPreview(): Boolean {
        val next = planReminders(repo).minByOrNull { it.at }
            ?: PlannedReminder("preview", LocalDateTime.now(), "Iftar reminder", "This is how your iftar reminders will look.", "")
        return Notifications.show(context, next.title, next.body, next.seatId.ifBlank { null })
    }

    companion object {
        const val TAG = "iftar-reminders"
        const val KEY_TITLE = "title"
        const val KEY_BODY = "body"
        const val KEY_SEAT = "seatId"
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        Notifications.show(
            applicationContext,
            inputData.getString(ReminderScheduler.KEY_TITLE) ?: return Result.failure(),
            inputData.getString(ReminderScheduler.KEY_BODY).orEmpty(),
            inputData.getString(ReminderScheduler.KEY_SEAT),
        )
        return Result.success()
    }
}

object Notifications {
    private const val CHANNEL = "iftar-reminders"
    const val EXTRA_SEAT_ID = "seatId"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "Iftar reminders", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "A reminder before iftar, and a nudge to thank your host after."
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Returns false if the person has not allowed notifications. */
    @SuppressLint("MissingPermission") // Checked by canPostNotifications().
    fun show(context: Context, title: String, body: String, seatId: String?): Boolean {
        if (!context.canPostNotifications()) return false
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            seatId?.let { putExtra(EXTRA_SEAT_ID, it) }
        }
        val pending = PendingIntent.getActivity(
            context, seatId.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(seatId.hashCode(), notification)
        return true
    }
}
