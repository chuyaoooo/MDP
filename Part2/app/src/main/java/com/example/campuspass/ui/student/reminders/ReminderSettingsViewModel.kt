package com.example.campuspass.ui.student.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.repository.BookingRepository
import com.example.campuspass.data.repository.EventRepository
import com.example.campuspass.data.repository.ReminderSettings
import com.example.campuspass.data.repository.ReminderSettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDateTime

/** Reminder on/off switches (feature F-01, story S-13). Figma frame "10 Reminder settings". */
class ReminderSettingsViewModel(
    private val repository: ReminderSettingsRepository = AppContainer.reminderSettingsRepository,
    events: EventRepository = AppContainer.eventRepository,
    bookings: BookingRepository = AppContainer.bookingRepository,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : ViewModel() {

    val settings: StateFlow<ReminderSettings> =
        repository.settings().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), repository.current())

    /** The student's next booked event, used for "Send a test reminder". */
    val nextBookedEvent: StateFlow<Event?> =
        combine(events.approvedEvents(), bookings.bookings()) { allEvents, allBookings ->
            val bookedIds = allBookings.filter { it.status == BookingStatus.BOOKED }.map { it.eventId }
            allEvents.filter { it.id in bookedIds && it.end.isAfter(now()) }.minByOrNull { it.start }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onDayBeforeChange(enabled: Boolean) = repository.setDayBefore(enabled)

    fun onHourBeforeChange(enabled: Boolean) = repository.setHourBefore(enabled)

    fun onCheckInOpensChange(enabled: Boolean) = repository.setCheckInOpens(enabled)
}
