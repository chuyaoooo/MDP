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
 * The app now uses [FirestoreBookingRepository]; this one is kept for the unit tests.
 */
class InMemoryBookingRepository(
    private val events: EventStore,
    seed: List<Booking> = SampleData.bookings,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : BookingStore {

    private val state = MutableStateFlow(seed)
    private val nextReference = AtomicInteger(1027)

    override fun bookings(): Flow<List<Booking>> = state

    /** Current snapshot, used by check-in. */
    override fun snapshot(): List<Booking> = state.value

    /** Marks the student's active booking for [eventId] as attended after a valid check-in. */
    override fun markAttended(eventId: String) {
        state.update { list ->
            list.map {
                if (it.eventId == eventId && it.status == BookingStatus.BOOKED) it.copy(status = BookingStatus.ATTENDED, attendedAt = now())
                else it
            }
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

    /** Events the student currently holds a place at, used for the clash check. */
    private fun bookedEvents(allEvents: List<com.example.campuspass.data.model.Event>) =
        state.value.filter { it.status == BookingStatus.BOOKED }.map { it.eventId }
            .let { ids -> allEvents.filter { it.id in ids } }

    override suspend fun joinWaitlist(eventId: String): BookingResult {
        val allEvents = events.snapshot()
        val target = allEvents.firstOrNull { it.id == eventId } ?: return BookingResult.NotFound
        val alreadyQueued = state.value.any { it.eventId == eventId && it.status in QUEUED }
        if (alreadyQueued) return BookingResult.AlreadyBooked
        BookingRules.checkWaitlist(target, bookedEvents(allEvents), now())?.let { return it }

        val booking = Booking(
            reference = "SCPD-${nextReference.getAndIncrement()}",
            eventId = eventId,
            bookedAt = now(),
            status = BookingStatus.WAITLISTED,
            waitlistPosition = target.waitlistCount + 1
        )
        state.update { it + booking }
        events.changeWaitlistCount(eventId, +1)
        return BookingResult.Waitlisted(booking)
    }

    override suspend fun leaveWaitlist(reference: String) {
        val booking = state.value.firstOrNull { it.reference == reference && it.status in QUEUED } ?: return
        state.update { list -> list.map { if (it.reference == reference) it.copy(status = BookingStatus.CANCELLED) else it } }
        if (booking.status == BookingStatus.WAITLISTED) events.changeWaitlistCount(booking.eventId, -1)
        // Declining an offer hands the place to the next person in the queue
        if (booking.status == BookingStatus.OFFERED) {
            events.changeBookedCount(booking.eventId, -1) // release the place held for this student
            offerNextPlace(booking.eventId)
        }
    }

    override suspend fun acceptOffer(reference: String): BookingResult {
        val booking = state.value.firstOrNull { it.reference == reference && it.status == BookingStatus.OFFERED }
            ?: return BookingResult.NotFound
        val allEvents = events.snapshot()
        val event = allEvents.firstOrNull { it.id == booking.eventId } ?: return BookingResult.NotFound
        // The offered place is held for this student, so only time and clashes are checked here
        if (!event.start.isAfter(now())) return BookingResult.AlreadyStarted
        BookingRules.findClash(event, bookedEvents(allEvents))?.let { return BookingResult.Clash(it) }
        val accepted = booking.copy(status = BookingStatus.BOOKED, waitlistPosition = null)
        state.update { list -> list.map { if (it.reference == reference) accepted else it } }
        return BookingResult.Success(accepted)
    }

    /**
     * Called when a place frees up: the first student on the waitlist is offered it
     * (the "invitation" in story S-04). With one demo student this only happens in tests;
     * with Firebase it happens when another student cancels.
     */
    fun offerNextPlace(eventId: String) {
        val next = state.value.filter { it.eventId == eventId && it.status == BookingStatus.WAITLISTED }
            .minByOrNull { it.waitlistPosition ?: Int.MAX_VALUE } ?: return
        state.update { list -> list.map { if (it.reference == next.reference) it.copy(status = BookingStatus.OFFERED) else it } }
        events.changeWaitlistCount(eventId, -1)
        events.changeBookedCount(eventId, +1) // the place is held for the invited student
    }

    override suspend fun cancel(reference: String): CancelResult {
        val booking = state.value.firstOrNull { it.reference == reference && it.status == BookingStatus.BOOKED }
            ?: return CancelResult.NotFound
        val event = events.snapshot().firstOrNull { it.id == booking.eventId } ?: return CancelResult.NotFound
        if (!BookingRules.canCancel(event, now())) return CancelResult.TooLate
        state.update { list -> list.map { if (it.reference == reference) it.copy(status = BookingStatus.CANCELLED) else it } }
        events.changeBookedCount(booking.eventId, -1)
        offerNextPlace(booking.eventId)
        return CancelResult.Cancelled
    }

    private companion object {
        val QUEUED = setOf(BookingStatus.WAITLISTED, BookingStatus.OFFERED)
    }
}
