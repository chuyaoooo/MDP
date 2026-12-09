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
import com.example.campuspass.MainActivity
import com.example.campuspass.R
import com.example.campuspass.data.model.Event
import com.example.campuspass.ui.common.EventFormat
import java.time.LocalDate

/** Builds and shows the event reminder notification. Figma frame "11 Event reminder". */
object ReminderNotifications {
    const val CHANNEL_ID = "event_reminders"
    const val EXTRA_EVENT_ID = "open_event_id"

    /** Android needs a channel before any notification can be shown. Safe to call more than once. */
    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "Event reminders", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Reminders before your booked s-CPD events"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun title(type: ReminderType): String = when (type) {
        ReminderType.DAY_BEFORE -> "Your event is tomorrow"
        ReminderType.HOUR_BEFORE -> "Your event starts soon"
        ReminderType.CHECK_IN_OPENS -> "Check-in is open"
    }

    /** "Starts in 1 hour · Today, 14:00–15:30" */
    fun timingLine(event: Event, type: ReminderType, today: LocalDate = LocalDate.now()): String {
        val day = when (event.start.toLocalDate()) {
            today -> "Today"
            today.plusDays(1) -> "Tomorrow"
            else -> EventFormat.dayAndMonth(event)
        }
        val lead = when (type) {
            ReminderType.DAY_BEFORE -> "Starts tomorrow"
            ReminderType.HOUR_BEFORE -> "Starts in 1 hour"
            ReminderType.CHECK_IN_OPENS -> "Scan the event QR code to earn your points"
        }
        return "$lead · $day, ${EventFormat.timeRange(event)}"
    }

    /** "Student Hub · Room 2.14 · 10 s-CPD points" */
    fun detailsLine(event: Event): String = "${event.location} · ${EventFormat.points(event.cpdPoints)}"

    fun show(context: Context, event: Event, type: ReminderType) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        // Android 13+ needs the user's permission to post notifications
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        // Tapping the notification (or "View booking") opens the app on this event
        val openIntent = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_EVENT_ID, event.id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pendingIntent = PendingIntent.getActivity(
            context, (event.id + type.id).hashCode(), openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val timing = timingLine(event, type)
        val details = detailsLine(event)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setSubText("s-CPD")
            .setContentTitle(title(type))
            .setContentText(event.title)
            .setStyle(NotificationCompat.BigTextStyle().bigText("${event.title}\n$timing\n$details"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC) // visible on the lock screen, as in Figma
            .setContentIntent(pendingIntent)
            .addAction(0, "View booking", pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            manager.notify((event.id + type.id).hashCode(), notification)
        } catch (e: SecurityException) {
            // Notification permission was removed in the meantime; nothing to show
        }
    }
}
