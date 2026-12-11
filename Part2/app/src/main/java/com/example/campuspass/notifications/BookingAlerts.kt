package com.example.campuspass.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.example.campuspass.MainActivity
import com.example.campuspass.R
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.PointsStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

enum class AlertType { POINTS_REMOVED, PLACE_OFFERED }

/** Something that changed on the server and the student must be told about. */
data class BookingAlert(val key: String, val type: AlertType, val booking: Booking, val event: Event?)

/**
 * Decides which notifications to show when the student's bookings change on the server.
 * Pure Kotlin, so it is unit tested.
 *
 *  - Points removed (story S-10): the s-CPD office marked an attendance record INVALIDATED (A-02).
 *  - Place offered (story S-04): someone cancelled and the student is first on the waitlist.
 *
 * Each alert has a key, and keys already notified are remembered, so a change is announced once.
 * A key is forgotten when its condition stops being true (for example demo data is reloaded), so
 * it can be announced again if it happens again.
 */
object BookingAlertPlanner {

    /** Keys for every condition that is true right now. */
    fun currentKeys(bookings: List<Booking>): Set<String> = bookings.mapNotNull(::keyFor).toSet()

    /** Alerts not announced yet. */
    fun newAlerts(bookings: List<Booking>, events: List<Event>, alreadySent: Set<String>): List<BookingAlert> =
        bookings.mapNotNull { b ->
            val key = keyFor(b) ?: return@mapNotNull null
            if (key in alreadySent) return@mapNotNull null
            val type = if (key.startsWith(REMOVED)) AlertType.POINTS_REMOVED else AlertType.PLACE_OFFERED
            BookingAlert(key, type, b, events.firstOrNull { it.id == b.eventId })
        }

    fun title(alert: BookingAlert): String = when (alert.type) {
        AlertType.POINTS_REMOVED -> "s-CPD points removed"
        AlertType.PLACE_OFFERED -> "A place is free for you"
    }

    fun body(alert: BookingAlert): String {
        val name = alert.event?.title ?: "Your event"
        return when (alert.type) {
            AlertType.POINTS_REMOVED -> {
                val points = alert.event?.cpdPoints?.let { "$it points" } ?: "The points"
                "$name: $points removed by the s-CPD office. Reason: ${alert.booking.invalidReason ?: "did not meet the criteria"}"
            }
            AlertType.PLACE_OFFERED -> "$name: someone cancelled and you are first on the waitlist. Open My Bookings to accept or decline."
        }
    }

    private fun keyFor(b: Booking): String? = when {
        b.status == BookingStatus.ATTENDED && b.pointsStatus == PointsStatus.INVALIDATED -> "$REMOVED${b.reference}"
        b.status == BookingStatus.OFFERED -> "$OFFERED${b.reference}"
        else -> null
    }

    private const val REMOVED = "removed:"
    private const val OFFERED = "offered:"
}

/**
 * Watches the signed-in student's bookings while the app is running and shows a notification
 * when the office removes points (S-10) or a waitlist place is offered (S-04).
 *
 * Firestore pushes the change to the phone within seconds while the app is open or in the
 * background. A real deployment would add Firebase Cloud Messaging so the alert also arrives when
 * the app has been closed; that needs Cloud Functions on the paid plan, so it is out of scope here.
 */
class BookingAlertWatcher(private val context: Context) {

    private val prefs = context.getSharedPreferences("booking_alerts", Context.MODE_PRIVATE)

    fun start(scope: CoroutineScope) {
        createChannel(context)
        scope.launch {
            combine(AppContainer.bookingRepository.bookings(), AppContainer.eventRepository.approvedEvents()) { b, e -> b to e }
                .collect { (bookings, events) ->
                    // Nothing loaded yet (or signed out): keep what was already announced
                    if (bookings.isEmpty() || events.isEmpty()) return@collect
                    val sent = prefs.getStringSet(KEY_SENT, emptySet()).orEmpty()
                    BookingAlertPlanner.newAlerts(bookings, events, sent).forEach { show(it) }
                    prefs.edit { putStringSet(KEY_SENT, BookingAlertPlanner.currentKeys(bookings)) }
                }
        }
    }

    private fun show(alert: BookingAlert) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val openIntent = Intent(context, MainActivity::class.java)
            .putExtra(ReminderNotifications.EXTRA_EVENT_ID, alert.booking.eventId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pendingIntent = PendingIntent.getActivity(
            context, alert.key.hashCode(), openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = BookingAlertPlanner.body(alert)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setSubText("s-CPD")
            .setContentTitle(BookingAlertPlanner.title(alert))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(alert.key.hashCode(), notification)
        } catch (e: SecurityException) {
            // Permission removed in the meantime; nothing to show
        }
    }

    companion object {
        const val CHANNEL_ID = "account_updates"
        private const val KEY_SENT = "sent"

        fun createChannel(context: Context) {
            val channel = NotificationChannel(CHANNEL_ID, "Points and waitlist updates", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "When s-CPD points are removed, or a waitlist place is offered to you"
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}
