package com.example.campuspass.data

import com.example.campuspass.data.model.BookingResult
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.CancelResult
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.repository.InMemoryBookingRepository
import com.example.campuspass.data.repository.InMemoryEventRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class InMemoryBookingRepositoryTest {

    private val now = LocalDateTime.of(2026, 12, 1, 9, 0)

    private fun event(id: String, daysAhead: Long, capacity: Int = 3, booked: Int = 0) = Event(
        id = id, title = id, category = EventCategory.SKILLS,
        start = now.plusDays(daysAhead), end = now.plusDays(daysAhead).plusHours(1),
        cpdPoints = 10, capacity = capacity, bookedCount = booked,
        location = "Room", organiser = "Club", description = ""
    )

    private fun repos(vararg events: Event): Pair<InMemoryEventRepository, InMemoryBookingRepository> {
        val eventRepo = InMemoryEventRepository(events.toList())
        return eventRepo to InMemoryBookingRepository(eventRepo, seed = emptyList(), now = { now })
    }

    @Test
    fun booking_takesAPlace_andGivesAReference() = runBlocking {
        val (events, bookings) = repos(event("a", 1))
        val result = bookings.book("a")
        assertTrue(result is BookingResult.Success)
        assertEquals("SCPD-1027", (result as BookingResult.Success).booking.reference)
        assertEquals(1, events.event("a").first()!!.bookedCount)
    }

    @Test
    fun cancelling_freesThePlace() = runBlocking {
        val (events, bookings) = repos(event("a", 5))
        val reference = (bookings.book("a") as BookingResult.Success).booking.reference
        assertEquals(CancelResult.Cancelled, bookings.cancel(reference))
        assertEquals(0, events.event("a").first()!!.bookedCount)
        assertEquals(BookingStatus.CANCELLED, bookings.bookings().first().single().status)
    }

    @Test
    fun bookingSameEventTwice_isRejected() = runBlocking {
        val (_, bookings) = repos(event("a", 1, capacity = 1))
        assertTrue(bookings.book("a") is BookingResult.Success)
        assertEquals(BookingResult.AlreadyBooked, bookings.book("a"))
    }

    @Test
    fun overlappingSecondBooking_isBlocked() = runBlocking {
        val first = event("first", 1)
        val second = event("second", 1).copy(start = first.start.plusMinutes(30), end = first.end.plusMinutes(30))
        val (_, bookings) = repos(first, second)
        bookings.book("first")
        assertEquals(BookingResult.Clash(first.copy(bookedCount = 1)), bookings.book("second"))
    }

    @Test
    fun cancellingWithinTwoDays_isRefused_andKeepsThePlace() = runBlocking {
        val (events, bookings) = repos(event("a", 1))
        val reference = (bookings.book("a") as BookingResult.Success).booking.reference
        assertEquals(CancelResult.TooLate, bookings.cancel(reference))
        assertEquals(1, events.event("a").first()!!.bookedCount)
        assertEquals(BookingStatus.BOOKED, bookings.bookings().first().single().status)
    }

    @Test
    fun unknownEvent_isNotFound() = runBlocking {
        val (_, bookings) = repos(event("a", 1))
        assertEquals(BookingResult.NotFound, bookings.book("missing"))
    }

    @Test
    fun fullEvent_canJoinWaitlist_withAPosition() = runBlocking {
        val (events, bookings) = repos(event("full", 5, capacity = 2, booked = 2))
        val result = bookings.joinWaitlist("full")
        assertTrue(result is BookingResult.Waitlisted)
        val booking = (result as BookingResult.Waitlisted).booking
        assertEquals(BookingStatus.WAITLISTED, booking.status)
        assertEquals(1, booking.waitlistPosition)
        assertEquals(1, events.event("full").first()!!.waitlistCount)
    }

    @Test
    fun eventWithPlaces_cannotBeWaitlisted() = runBlocking {
        val (_, bookings) = repos(event("open", 5))
        assertEquals(BookingResult.NotFull, bookings.joinWaitlist("open"))
    }

    @Test
    fun freedPlace_isOfferedToWaitlist_andCanBeAccepted() = runBlocking {
        val (events, bookings) = repos(event("full", 5, capacity = 2, booked = 2))
        val reference = (bookings.joinWaitlist("full") as BookingResult.Waitlisted).booking.reference

        // Another student cancels: the first person on the waitlist is invited
        bookings.offerNextPlace("full")
        assertEquals(BookingStatus.OFFERED, bookings.bookings().first().single().status)
        assertEquals(0, events.event("full").first()!!.waitlistCount)

        assertTrue(bookings.acceptOffer(reference) is BookingResult.Success)
        assertEquals(BookingStatus.BOOKED, bookings.bookings().first().single().status)
    }

    @Test
    fun decliningAnOffer_releasesThePlace() = runBlocking {
        val (events, bookings) = repos(event("full", 5, capacity = 2, booked = 2))
        val reference = (bookings.joinWaitlist("full") as BookingResult.Waitlisted).booking.reference
        bookings.offerNextPlace("full")
        bookings.leaveWaitlist(reference)
        assertEquals(BookingStatus.CANCELLED, bookings.bookings().first().single().status)
        // The place that was held for this student goes back (nobody else is waiting)
        assertEquals(1, events.event("full").first()!!.bookedCount)
    }
}
