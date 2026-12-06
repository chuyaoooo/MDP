package com.example.campuspass.data

import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.model.PointsRules
import com.example.campuspass.data.model.PointsStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class PointsRulesTest {

    private val time = LocalDateTime.of(2026, 12, 1, 10, 0)

    private fun event(id: String, points: Int) = Event(
        id = id, title = id, category = EventCategory.SKILLS, start = time, end = time.plusHours(1),
        cpdPoints = points, capacity = 10, bookedCount = 0, location = "Room", organiser = "Club", description = ""
    )

    private val events = listOf(event("a", 10), event("b", 15), event("c", 5))

    @Test
    fun onlyAttendedEvents_earnPoints() {
        val bookings = listOf(
            Booking("1", "a", time, BookingStatus.ATTENDED),
            Booking("2", "b", time, BookingStatus.BOOKED),
            Booking("3", "c", time, BookingStatus.CANCELLED)
        )
        assertEquals(10, PointsRules.earnedPoints(bookings, events))
    }

    @Test
    fun noAttendance_isZero() {
        assertEquals(0, PointsRules.earnedPoints(emptyList(), events))
    }

    @Test
    fun pendingAndInvalidatedPoints_doNotCount() {
        val bookings = listOf(
            Booking("1", "a", time, BookingStatus.ATTENDED, PointsStatus.CREDITED),
            Booking("2", "b", time, BookingStatus.ATTENDED, PointsStatus.PENDING),
            Booking("3", "c", time, BookingStatus.ATTENDED, PointsStatus.INVALIDATED, "Left early")
        )
        assertEquals(10, PointsRules.earnedPoints(bookings, events))
        assertEquals(15, PointsRules.pendingPoints(bookings, events))
    }
}
