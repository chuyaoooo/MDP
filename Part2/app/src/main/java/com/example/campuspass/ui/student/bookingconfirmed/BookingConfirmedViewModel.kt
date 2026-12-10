package com.example.campuspass.ui.student.bookingconfirmed

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.repository.BookingRepository
import com.example.campuspass.data.repository.EventRepository
import com.example.campuspass.ui.common.EventFormat
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class BookingConfirmedUiState(
    val isLoading: Boolean = true,
    val reference: String = "",
    val title: String = "",
    val dateLine: String = "",
    val location: String = "",
    val pointsLine: String = "",
    val notFound: Boolean = false,
    /** Booked offline: the place is confirmed once the phone is back online (story S-12). */
    val isPending: Boolean = false
)

/** Shows the booking the student just made. Figma frame "05 Booking confirmed". */
class BookingConfirmedViewModel(
    savedStateHandle: SavedStateHandle,
    events: EventRepository = AppContainer.eventRepository,
    bookings: BookingRepository = AppContainer.bookingRepository
) : ViewModel() {

    private val reference: String = checkNotNull(savedStateHandle.get<String>(ARG_REFERENCE)) { "reference missing" }

    val uiState: StateFlow<BookingConfirmedUiState> =
        combine(bookings.bookings(), events.approvedEvents()) { allBookings, allEvents ->
            val booking = allBookings.firstOrNull { it.reference == reference }
            val event = booking?.let { b -> allEvents.firstOrNull { it.id == b.eventId } }
            if (booking == null || event == null) {
                BookingConfirmedUiState(isLoading = false, notFound = true, reference = reference)
            } else {
                BookingConfirmedUiState(
                    isLoading = false,
                    reference = reference,
                    title = event.title,
                    dateLine = EventFormat.longDateTime(event),
                    location = event.location,
                    pointsLine = EventFormat.points(event.cpdPoints),
                    isPending = booking.syncPending
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BookingConfirmedUiState())

    companion object {
        const val ARG_REFERENCE = "reference"

        val Factory = viewModelFactory {
            initializer { BookingConfirmedViewModel(createSavedStateHandle()) }
        }
    }
}
