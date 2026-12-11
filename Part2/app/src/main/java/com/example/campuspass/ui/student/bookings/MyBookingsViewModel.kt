package com.example.campuspass.ui.student.bookings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.Booking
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
import java.time.LocalDateTime

enum class BookingsTab { UPCOMING, PAST }

/** One booking card, formatted like Figma 06. */
data class BookingCardUi(
    val reference: String,
    val eventId: String,
    val title: String,
    val dateLine: String,
    val detailsLine: String,
    val statusLine: String
)

data class MyBookingsUiState(
    val selectedTab: BookingsTab = BookingsTab.UPCOMING,
    val upcoming: List<BookingCardUi> = emptyList(),
    val past: List<BookingCardUi> = emptyList(),
    val isLoading: Boolean = true
) {
    val visible: List<BookingCardUi> get() = if (selectedTab == BookingsTab.UPCOMING) upcoming else past
}

/** Lists the student's bookings split into upcoming and past. Figma frame "06 My Bookings". */
class MyBookingsViewModel(
    events: EventRepository = AppContainer.eventRepository,
    bookings: BookingRepository = AppContainer.bookingRepository,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : ViewModel() {

    private val tab = MutableStateFlow(BookingsTab.UPCOMING)

    val uiState: StateFlow<MyBookingsUiState> =
        combine(bookings.bookings(), events.approvedEvents(), tab) { allBookings, allEvents, selected ->
            val (upcoming, past) = split(allBookings, allEvents, now())
            MyBookingsUiState(selectedTab = selected, upcoming = upcoming, past = past, isLoading = false)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MyBookingsUiState())

    fun onTabSelected(value: BookingsTab) { tab.value = value }

    companion object {
        /**
         * Upcoming: active bookings for events that have not ended, soonest first.
         * Past: attended events, plus booked events that ended without a check-in (missed), newest first.
         * Cancelled bookings are hidden.
         */
        fun split(
            bookings: List<Booking>,
            events: List<Event>,
            now: LocalDateTime
        ): Pair<List<BookingCardUi>, List<BookingCardUi>> {
            val pairs = bookings
                // Cancelled bookings are hidden, except offline bookings the server refused (S-12)
                .filter { it.status != BookingStatus.CANCELLED || it.rejectedReason != null }
                .mapNotNull { b -> events.firstOrNull { it.id == b.eventId }?.let { b to it } }

            val upcoming = pairs
                .filter { (b, e) -> (b.status in UPCOMING_STATUSES || b.rejectedReason != null) && e.end.isAfter(now) }
                .sortedBy { (_, e) -> e.start }
                .map { (b, e) ->
                    val status = when {
                        b.rejectedReason != null && b.status == BookingStatus.CANCELLED -> "Not confirmed: ${b.rejectedReason}"
                        // Booked, but a check-in saved offline was refused when it synced (S-07)
                        b.rejectedReason != null -> "Booked · ${b.rejectedReason}"
                        b.status == BookingStatus.WAITLISTED -> "Waitlisted" + (b.waitlistPosition?.let { " (position $it)" } ?: "")
                        b.status == BookingStatus.OFFERED -> "Place offered, open to accept"
                        else -> "Booked"
                    }
                    // Saved offline: confirmed once the server accepts it (story S-12)
                    card(b, e, if (b.syncPending) "$status · Pending sync" else status)
                }

            val past = pairs
                .filter { (b, e) -> b.status == BookingStatus.ATTENDED || (b.status == BookingStatus.BOOKED && !e.end.isAfter(now)) }
                .sortedByDescending { (_, e) -> e.start }
                .map { (b, e) -> card(b, e, if (b.status == BookingStatus.ATTENDED) "Attended" else "Missed") }

            return upcoming to past
        }

        private val UPCOMING_STATUSES = setOf(BookingStatus.BOOKED, BookingStatus.WAITLISTED, BookingStatus.OFFERED)

        private fun card(booking: Booking, event: Event, status: String) = BookingCardUi(
            reference = booking.reference,
            eventId = event.id,
            title = event.title,
            dateLine = EventFormat.shortDateTime(event),
            detailsLine = "${EventFormat.points(event.cpdPoints)} · ${event.location}",
            statusLine = "$status · ${booking.reference}"
        )
    }
}
