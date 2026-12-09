package com.example.campuspass.data.model

import java.time.LocalDateTime

/** Outcome of trying to book an event. */
sealed interface BookingResult {
    data class Success(val booking: Booking) : BookingResult
    /** The new event overlaps [existing], which the student has already booked (R2 clash rule). */
    data class Clash(val existing: Event) : BookingResult
    data object Full : BookingResult
    data object AlreadyBooked : BookingResult
    data object AlreadyStarted : BookingResult
    data object NotFound : BookingResult
    /** Joined the waitlist of a full event. */
    data class Waitlisted(val booking: Booking) : BookingResult
    /** Tried to join the waitlist of an event that still has places: book it instead. */
    data object NotFull : BookingResult
}

/** Outcome of trying to cancel a booking. */
sealed interface CancelResult {
    data object Cancelled : CancelResult
    /** Less than [BookingRules.CANCEL_DEADLINE_DAYS] days before the event (story S-04). */
    data object TooLate : CancelResult
    data object NotFound : CancelResult
}

/**
 * Booking rules from the Part 1 design, kept free of Android code so they can be unit tested.
 * Any backend (in-memory now, Firebase later) applies the same rules.
 */
object BookingRules {

    /** Bookings can only be cancelled at least this many days before the event starts (story S-04). */
    const val CANCEL_DEADLINE_DAYS = 2L

    /** True while the event is still at least 2 days away. */
    fun canCancel(event: Event, now: LocalDateTime): Boolean =
        !event.start.isBefore(now.plusDays(CANCEL_DEADLINE_DAYS))

    /** Two events overlap when each one starts before the other ends. Back-to-back events do not clash. */
    fun overlaps(a: Event, b: Event): Boolean = a.start.isBefore(b.end) && b.start.isBefore(a.end)

    /** First already-booked event that overlaps [target], or null if there is no clash. */
    fun findClash(target: Event, bookedEvents: List<Event>): Event? =
        bookedEvents.firstOrNull { it.id != target.id && overlaps(target, it) }

    /** Start and end of the overlapping period between two events. Only meaningful when they overlap. */
    fun overlapWindow(a: Event, b: Event): Pair<LocalDateTime, LocalDateTime> {
        val start = if (a.start.isAfter(b.start)) a.start else b.start
        val end = if (a.end.isBefore(b.end)) a.end else b.end
        return start to end
    }

    /**
     * Checks whether a student who already holds [bookedEvents] may book [target] at [now].
     * Returns the reason it is blocked, or null when booking is allowed.
     */
    /**
     * Checks whether the student may join the waitlist for [target]: same rules as booking,
     * except the event must be full.
     */
    fun checkWaitlist(target: Event, bookedEvents: List<Event>, now: LocalDateTime): BookingResult? = when {
        bookedEvents.any { it.id == target.id } -> BookingResult.AlreadyBooked
        !target.start.isAfter(now) -> BookingResult.AlreadyStarted
        !target.isFull -> BookingResult.NotFull
        else -> findClash(target, bookedEvents)?.let { BookingResult.Clash(it) }
    }

    fun check(target: Event, bookedEvents: List<Event>, now: LocalDateTime): BookingResult? = when {
        bookedEvents.any { it.id == target.id } -> BookingResult.AlreadyBooked
        !target.start.isAfter(now) -> BookingResult.AlreadyStarted
        target.isFull -> BookingResult.Full
        else -> findClash(target, bookedEvents)?.let { BookingResult.Clash(it) }
    }
}
