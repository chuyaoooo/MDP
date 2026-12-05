package com.example.campuspass.ui.student.eventdetails

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.BookingResult
import com.example.campuspass.data.model.BookingRules
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.repository.BookingRepository
import com.example.campuspass.data.repository.EventRepository
import com.example.campuspass.ui.common.EventFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/** What the main button at the bottom of Event details should offer. */
sealed interface BookingButtonState {
    data object Available : BookingButtonState
    data object InProgress : BookingButtonState
    data class Booked(val reference: String) : BookingButtonState
    data object Full : BookingButtonState
    data object Started : BookingButtonState
    /** Overlaps an event the student already booked. */
    data class Clash(val existing: Event) : BookingButtonState
}

/** Event details already formatted for the screen. */
data class EventDetailsUi(
    val title: String,
    val dateLine: String,
    val location: String,
    val pointsLine: String,
    val description: String,
    val organiserLine: String,
    /** Empty when every course qualifies. */
    val qualifyingCourses: List<String>,
    val attendanceNote: String
)

data class EventDetailsUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val event: EventDetailsUi? = null,
    /** Course the student filtered the marketplace by, highlighted in the course list. */
    val selectedCourse: String? = null,
    val button: BookingButtonState = BookingButtonState.Available
)

/**
 * Loads one event and handles booking it (R2). Figma frames "04 Course eligibility" and "07 Event details".
 */
class EventDetailsViewModel(
    savedStateHandle: SavedStateHandle,
    private val events: EventRepository = AppContainer.eventRepository,
    private val bookings: BookingRepository = AppContainer.bookingRepository,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : ViewModel() {

    private val eventId: String = checkNotNull(savedStateHandle.get<String>(ARG_EVENT_ID)) { "eventId missing" }
    private val selectedCourse: String? = savedStateHandle.get<String>(ARG_COURSE)
    private val bookingInProgress = MutableStateFlow(false)

    /** Set to the new booking reference after a successful booking, so the screen can open the confirmation. */
    private val _confirmedReference = MutableStateFlow<String?>(null)
    val confirmedReference: StateFlow<String?> = _confirmedReference

    val uiState: StateFlow<EventDetailsUiState> =
        combine(
            events.event(eventId),
            events.approvedEvents(),
            bookings.bookings(),
            bookingInProgress
        ) { event, allEvents, allBookings, inProgress ->
            if (event == null) {
                EventDetailsUiState(isLoading = false, notFound = true)
            } else {
                val active = allBookings.filter { it.status == BookingStatus.BOOKED }
                val myBooking = active.firstOrNull { it.eventId == event.id }
                val bookedEvents = allEvents.filter { e -> active.any { it.eventId == e.id } }
                EventDetailsUiState(
                    isLoading = false,
                    event = toUi(event),
                    selectedCourse = selectedCourse,
                    button = when {
                        myBooking != null -> BookingButtonState.Booked(myBooking.reference)
                        inProgress -> BookingButtonState.InProgress
                        else -> buttonFor(BookingRules.check(event, bookedEvents, now()))
                    }
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EventDetailsUiState())

    fun onBookClick() {
        if (bookingInProgress.value) return
        viewModelScope.launch {
            bookingInProgress.value = true
            val result = bookings.book(eventId)
            bookingInProgress.value = false
            if (result is BookingResult.Success) _confirmedReference.value = result.booking.reference
        }
    }

    /** Called once the screen has opened the confirmation, so it does not open again on rotation. */
    fun onConfirmationShown() { _confirmedReference.value = null }

    fun onCancelBooking(reference: String) {
        viewModelScope.launch { bookings.cancel(reference) }
    }

    companion object {
        const val ARG_EVENT_ID = "eventId"
        const val ARG_COURSE = "course"

        /** Builds the ViewModel with the navigation arguments (event id and optional course). */
        val Factory = viewModelFactory {
            initializer { EventDetailsViewModel(createSavedStateHandle()) }
        }

        private fun buttonFor(blocked: BookingResult?): BookingButtonState = when (blocked) {
            null -> BookingButtonState.Available
            BookingResult.Full -> BookingButtonState.Full
            BookingResult.AlreadyStarted -> BookingButtonState.Started
            is BookingResult.Clash -> BookingButtonState.Clash(blocked.existing)
            else -> BookingButtonState.Available
        }

        fun toUi(event: Event): EventDetailsUi {
            val points = EventFormat.points(event.cpdPoints)
            val restricted = !event.isOpenToAllCourses
            return EventDetailsUi(
                title = event.title,
                dateLine = EventFormat.longDateTime(event),
                location = event.location,
                pointsLine = if (restricted) "$points · Qualifying courses only" else "$points · Open to all courses",
                description = event.description,
                organiserLine = "Organised by ${event.organiser} · ${EventFormat.places(event)}",
                qualifyingCourses = event.eligibleCourses,
                attendanceNote = if (restricted) "On a qualifying course? Attend and scan the event QR code to earn $points."
                else "Attend and scan the event QR code to earn $points."
            )
        }
    }
}
