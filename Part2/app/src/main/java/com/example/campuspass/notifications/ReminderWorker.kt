package com.example.campuspass.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.BookingStatus
import kotlinx.coroutines.flow.first

/** Runs at the planned time and shows the reminder, if the booking is still active. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val eventId = inputData.getString(KEY_EVENT_ID) ?: return Result.failure()
        val type = ReminderType.fromId(inputData.getString(KEY_TYPE)) ?: return Result.failure()
        val event = AppContainer.eventRepository.event(eventId).first() ?: return Result.success()
        val stillBooked = AppContainer.bookingRepository.bookings().first()
            .any { it.eventId == eventId && it.status == BookingStatus.BOOKED }
        if (stillBooked) ReminderNotifications.show(applicationContext, event, type)
        return Result.success()
    }

    companion object {
        const val KEY_EVENT_ID = "eventId"
        const val KEY_TYPE = "type"
    }
}
