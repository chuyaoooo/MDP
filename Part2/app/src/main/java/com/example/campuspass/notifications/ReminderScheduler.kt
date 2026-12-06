package com.example.campuspass.notifications

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.BookingStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * Keeps the scheduled reminders in step with the student's bookings and settings.
 * Whenever either changes, all reminders are cancelled and re-planned, so cancelled bookings
 * or switched-off reminders never fire.
 */
class ReminderScheduler(private val context: Context) {

    private val workManager get() = WorkManager.getInstance(context)

    /** Starts watching bookings, events and settings for the lifetime of the app. */
    @OptIn(kotlinx.coroutines.FlowPreview::class)
    fun start(scope: CoroutineScope) {
        scope.launch {
            combine(
                AppContainer.bookingRepository.bookings(),
                AppContainer.eventRepository.approvedEvents(),
                AppContainer.reminderSettingsRepository.settings()
            ) { bookings, events, settings ->
                val bookedIds = bookings.filter { it.status == BookingStatus.BOOKED }.map { it.eventId }
                ReminderPlanner.plan(events.filter { it.id in bookedIds }, settings, LocalDateTime.now())
            }
                .debounce(500)
                .collect { plan -> schedule(plan) }
        }
    }

    private fun schedule(plan: List<PlannedReminder>) {
        workManager.cancelAllWorkByTag(TAG)
        val now = LocalDateTime.now()
        plan.forEach { reminder ->
            val delayMs = Duration.between(now, reminder.triggerAt).toMillis().coerceAtLeast(0)
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(ReminderWorker.KEY_EVENT_ID to reminder.eventId, ReminderWorker.KEY_TYPE to reminder.type.id))
                .addTag(TAG)
                .build()
            workManager.enqueueUniqueWork("reminder-${reminder.eventId}-${reminder.type.id}", ExistingWorkPolicy.REPLACE, request)
        }
    }

    private companion object {
        const val TAG = "event-reminder"
    }
}
