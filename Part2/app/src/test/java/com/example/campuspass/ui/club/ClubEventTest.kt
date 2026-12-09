package com.example.campuspass.ui.club

import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.data.model.CheckInCodes
import com.example.campuspass.data.model.Club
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

    private val club = Club("photo", "Photography Club", "club.photo@nottingham.edu.my", "Maya Tan")
    private val start = LocalDateTime.of(2026, 10, 27, 14, 0)
    private val event = Event(
        id = "walk", title = "Campus Photo Walk", category = EventCategory.CREATIVE,
        start = start, end = start.plusMinutes(90), cpdPoints = 10, capacity = 30, bookedCount = 30,
        location = "Student Hub · Room 2.14", organiser = "Photography Club", description = "", checkInSecret = "s", clubId = "photo"
    )

    @Test
    fun headerLines_matchFigma() {
        val ui = ClubEventViewModel.toUi(event.copy(attendance = AttendanceState.OPEN), club, emptyList(), start.plusMinutes(6))
        assertEquals("Campus Photo Walk · Live", ui.titleLine)
        assertEquals("University approved · PH-027 · 27 Oct 2026", ui.approvedLine)
        assertEquals("14:00–15:30 · Student Hub, Room 2.14", ui.timeVenueLine)
        assertEquals("Roster · 30 booked / 30 capacity", ui.rosterTitle)
    }

    @Test
    fun openAttendance_showsALiveCodeThatStudentsCanUse() {
        val ui = ClubEventViewModel.toUi(event.copy(attendance = AttendanceState.OPEN), club, emptyList(), start)
        assertNotNull(ui.liveCode)
        val live = ui.liveCode!!
        assertEquals(CheckInCodes.code("s", "walk", CheckInCodes.slotAt(start)), live.code)
        assertTrue(live.secondsLeft in 1..10)
    }

    @Test
    fun rosterCounts_splitValidatedAndOfflinePending() {
        val attendees = listOf(
            Attendee("Alex Morgan", start.plusMinutes(2), "2401836", "SCPD-1004"),
            Attendee("Aisha Rahman", start.plusMinutes(5), "S1042", "B-030", offlinePending = true)
        )
        val ui = ClubEventViewModel.toUi(event.copy(attendance = AttendanceState.OPEN), club, attendees, start.plusMinutes(6))
        assertEquals("1 server-validated · 1 offline pending", ui.rosterValidatedLine)
        assertEquals("28 not checked in · No manual points grant", ui.rosterMissingLine)
        assertEquals("Aisha Rahman · S1042 · Booking B-030", ui.latestAttendee)
        assertEquals("System validation: offline pending", ui.latestValidation)
    }

    @Test
    fun closedAttendance_hidesTheCode() {
        val ui = ClubEventViewModel.toUi(event.copy(attendance = AttendanceState.CLOSED), club, emptyList(), start.plusMinutes(100))
        assertNull(ui.liveCode)
        assertEquals("Campus Photo Walk · Closed", ui.titleLine)
    }
}
