package com.example.campuspass.data.repository

import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.BookingResult
import com.example.campuspass.data.model.BookingRules
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.CancelResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicInteger

/**
 * Bookings kept in memory for the demo, applying [BookingRules] before every booking.
 * TODO: replace with the Firebase-backed repository.
 */
class InMemoryBookingRepository(
    private val events: InMemoryEventRepository,
    seed: List<Booking> = SampleData.bookings,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : BookingRepository {

    private val state = MutableStateFlow(seed)
    private val nextReference = AtomicInteger(1027)

    override fun bookings(): Flow<List<Booking>> = state

    /** Current snapshot, used by check-in. */
    fun snapshot(): List<Booking> = state.value

    /** Marks the student's active booking for [eventId] as attended after a valid check-in. */
    fun markAttended(eventId: String) {
        state.update { list ->
            list.map { if (it.eventId == eventId && it.status == BookingStatus.BOOKED) it.copy(status = BookingStatus.ATTENDED) else it }
        }
    }

    override suspend fun book(eventId: String): BookingResult {
        val allEvents = events.snapshot()
        val target = allEvents.firstOrNull { it.id == eventId } ?: return BookingResult.NotFound
        val activeEventIds = state.value.filter { it.status == BookingStatus.BOOKED }.map { it.eventId }
        val bookedEvents = allEvents.filter { it.id in activeEventIds }

        BookingRules.check(target, bookedEvents, now())?.let { return it }

        val booking = Booking(
            reference = "SCPD-${nextReference.getAndIncrement()}",
            eventId = eventId,
            bookedAt = now()
        )
        state.update { it + booking }
        events.changeBookedCount(eventId, +1)
        return BookingResult.Success(booking)
    }

    override suspend fun cancel(reference: String): CancelResult {
        val booking = state.value.firstOrNull { it.reference == reference && it.status == BookingStatus.BOOKED }
            ?: return CancelResult.NotFound
        val event = events.snapshot().firstOrNull { it.id == booking.eventId } ?: return CancelResult.NotFound
        if (!BookingRules.canCancel(event, now())) return CancelResult.TooLate
        state.update { list -> list.map { if (it.reference == reference) it.copy(status = BookingStatus.CANCELLED) else it } }
        events.changeBookedCount(booking.eventId, -1)
        return CancelResult.Cancelled
    }
}
