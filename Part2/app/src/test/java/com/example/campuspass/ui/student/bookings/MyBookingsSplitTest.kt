package com.example.campuspass.ui.student.bookings

import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class MyBookingsSplitTest {

    private val now = LocalDateTime.of(2026, 12, 5, 12, 0)

    private fun event(id: String, daysAhead: Long) = Event(
        id = id, title = id, category = EventCategory.SKILLS,
        start = now.plusDays(daysAhead), end = now.plusDays(daysAhead).plusHours(1),
        cpdPoints = 10, capacity = 10, bookedCount = 0,
        location = "Room", organiser = "Club", description = ""
    )

    private val events = listOf(event("soon", 1), event("later", 5), event("attended", -3), event("missed", -1), event("cancelled", 2))
    private val bookings = listOf(
        Booking("R-later", "later", now, BookingStatus.BOOKED),
        Booking("R-soon", "soon", now, BookingStatus.BOOKED),
        Booking("R-attended", "attended", now, BookingStatus.ATTENDED),
        Booking("R-missed", "missed", now, BookingStatus.BOOKED),
        Booking("R-cancelled", "cancelled", now, BookingStatus.CANCELLED)
    )

    @Test
    fun upcoming_isSoonestFirst_andHidesCancelled() {
        val (upcoming, _) = MyBookingsViewModel.split(bookings, events, now)
        assertEquals(listOf("R-soon", "R-later"), upcoming.map { it.reference })
        assertEquals("Booked · R-soon", upcoming.first().statusLine)
    }

    @Test
    fun past_showsAttendedAndMissed_newestFirst() {
        val (_, past) = MyBookingsViewModel.split(bookings, events, now)
        assertEquals(listOf("R-missed", "R-attended"), past.map { it.reference })
        assertEquals("Missed · R-missed", past[0].statusLine)
        assertEquals("Attended · R-attended", past[1].statusLine)
    }

    @Test
    fun offlineBooking_showsPendingUntilTheServerAcceptsIt() {
        val pending = listOf(Booking("R-soon", "soon", now, BookingStatus.BOOKED, syncPending = true))
        val (upcoming, _) = MyBookingsViewModel.split(pending, events, now)
        assertEquals("Booked · Pending sync · R-soon", upcoming.single().statusLine)
    }

    @Test
    fun offlineBookingTheServerRefused_showsWhy() {
        val refused = listOf(
            Booking("R-soon", "soon", now, BookingStatus.CANCELLED, rejectedReason = "The event filled up before your booking reached the server.")
        )
        val (upcoming, _) = MyBookingsViewModel.split(refused, events, now)
        assertEquals(
            "Not confirmed: The event filled up before your booking reached the server. · R-soon",
            upcoming.single().statusLine
        )
    }
}
