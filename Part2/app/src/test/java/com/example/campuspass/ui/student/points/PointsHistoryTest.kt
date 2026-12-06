package com.example.campuspass.ui.student.points

import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.model.PointsStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class PointsHistoryTest {

    private val base = LocalDateTime.of(2026, 10, 1, 10, 0)

    private fun event(id: String, title: String, day: Int, points: Int) = Event(
        id = id, title = title, category = EventCategory.SKILLS, start = base.withDayOfMonth(day), end = base.withDayOfMonth(day).plusHours(1),
        cpdPoints = points, capacity = 10, bookedCount = 0, location = "Room", organiser = "Club", description = ""
    )

    private val events = listOf(event("cv", "CV Essentials", 20, 10), event("int", "Interview Practice", 15, 15), event("team", "Teamwork Workshop", 8, 10))

    @Test
    fun history_isNewestFirst_withStatusText() {
        val bookings = listOf(
            Booking("R1", "team", base, BookingStatus.ATTENDED, PointsStatus.INVALIDATED, "Left after 10 minutes"),
            Booking("R2", "cv", base, BookingStatus.ATTENDED),
            Booking("R3", "int", base, BookingStatus.ATTENDED, PointsStatus.PENDING)
        )
        val history = PointsViewModel.history(bookings, events)
        assertEquals(listOf("CV Essentials", "Interview Practice", "Teamwork Workshop"), history.map { it.title })
        assertEquals("20 Oct 2026 · Attended", history[0].subtitle)
        assertEquals("+10", history[0].pointsText)
        assertEquals("15 Oct 2026 · Pending verification", history[1].subtitle)
        assertEquals("8 Oct 2026 · Removed: Left after 10 minutes", history[2].subtitle)
        assertEquals("0", history[2].pointsText)
    }

    @Test
    fun summary_showsPercentAndPointsLeft() {
        assertEquals("35% complete · 65 points to your target", PointsUiState(earned = 35, target = 100).summaryLine)
        assertEquals("100% complete · Target reached", PointsUiState(earned = 120, target = 100).summaryLine)
    }
}
