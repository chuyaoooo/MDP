package com.example.campuspass.ui.club

import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.data.model.CheckInCodes
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.repository.Attendee
import com.example.campuspass.ui.club.event.ClubEventViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ClubEventTest {

    private val start = LocalDateTime.of(2026, 12, 11, 14, 0)
    private val event = Event(
        id = "career-ready", title = "Career Ready Workshop", category = EventCategory.CAREERS,
        start = start, end = start.plusMinutes(90), cpdPoints = 10, capacity = 40, bookedCount = 28,
        location = "Room", organiser = "Careers Service", description = "", checkInSecret = "s", clubId = "careers"
    )

    @Test
    fun signUpLine_showsRate() {
        val ui = ClubEventViewModel.toUi(event, emptyList(), start.minusDays(1))
        assertEquals("28 / 40 booked · 70% full", ui.signUpLine)
        assertEquals(false, ui.canStart)
    }

    @Test
    fun openAttendance_showsALiveCodeThatStudentsCanUse() {
        val open = event.copy(attendance = AttendanceState.OPEN)
        val ui = ClubEventViewModel.toUi(open, emptyList(), start)
        assertNotNull(ui.liveCode)
        val live = ui.liveCode!!
        assertEquals(CheckInCodes.code("s", "career-ready", CheckInCodes.slotAt(start)), live.code)
        assertTrue(live.secondsLeft in 1..10)
    }

    @Test
    fun closedAttendance_showsAttendedAndNoShows() {
        val closed = event.copy(attendance = AttendanceState.CLOSED)
        val ui = ClubEventViewModel.toUi(closed, listOf(Attendee("Alex Morgan", start.plusMinutes(3))), start.plusMinutes(100))
        assertNull(ui.liveCode)
        assertEquals("1 attended · 27 no-shows", ui.finalCounts)
        assertEquals(listOf("Alex Morgan · 14:03"), ui.attendees)
    }
}
