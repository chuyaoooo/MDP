package com.example.campuspass.ui.club

import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.model.EventStatus
import com.example.campuspass.data.repository.Attendee
import com.example.campuspass.ui.club.sync.SyncStatusViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class SyncStatusTest {

    private val start = LocalDateTime.of(2026, 10, 27, 14, 0)
    private val event = Event(
        id = "walk", title = "Campus Photo Walk", category = EventCategory.CREATIVE,
        start = start, end = start.plusMinutes(90), cpdPoints = 10, capacity = 30, bookedCount = 30,
        location = "Student Hub · Room 2.14", organiser = "Photography Club", description = "", checkInSecret = "s", clubId = "photo"
    )
    private val attendees = listOf(
        Attendee("Aisha Rahman", start.plusMinutes(6), "S1042", "D-42"),
        Attendee("Ben Lee", start.plusMinutes(7), "S1043", "D-43", offlinePending = true),
        Attendee("Chen Wong", start.plusMinutes(8), "S1044", "D-44", invalidReason = "Invalid venue signature")
    )

    @Test
    fun linesMatchFigma_afterTheEvent() {
        val ui = SyncStatusViewModel.toUi(event, "Photography Club", attendees, start.plusMinutes(95))
        assertEquals("Campus Photo Walk · PH-027", ui.titleLine)
        assertEquals("27 Oct · 15:35 · 30 booked", ui.summaryLine)
        assertEquals("1 synced · 1 pending · 1 system-invalid · 27 absent", ui.countsLine)
    }

    @Test
    fun eachRecordShowsItsSyncOutcome() {
        val records = SyncStatusViewModel.toUi(event, "Photography Club", attendees, start.plusMinutes(95)).records
        assertEquals("Aisha Rahman · S1042 · Synced", records[0].title)
        assertEquals("D-42 · 14:06 · Validated · +10 points", records[0].detail)
        assertEquals("Ben Lee · S1043 · Pending", records[1].title)
        assertEquals("D-43 · 14:07 · Upload interrupted · Auto-retry", records[1].detail)
        assertEquals("Chen Wong · S1044 · System-invalid", records[2].title)
        assertEquals("D-44 · 14:08 · Invalid venue signature · 0 points", records[2].detail)
    }

    @Test
    fun duringTheEvent_missingStudentsAreNotYetAbsent() {
        val ui = SyncStatusViewModel.toUi(event, "Photography Club", attendees, start.plusMinutes(20))
        assertEquals("1 synced · 1 pending · 1 system-invalid · 27 not checked in", ui.countsLine)
    }

    @Test
    fun picksTheOpenEvent_thenTheLatestStarted_neverAFutureOne() {
        val past = event.copy(id = "past", start = start.minusDays(3), end = start.minusDays(3).plusHours(1))
        val future = event.copy(id = "future", start = start.plusDays(5), end = start.plusDays(5).plusHours(1))
        val pending = event.copy(id = "pending", status = EventStatus.PENDING, start = start.minusDays(1))
        val now = start.plusHours(3)

        assertEquals("walk", SyncStatusViewModel.currentEvent(listOf(past, event, future, pending), now)?.id)
        val open = past.copy(attendance = AttendanceState.OPEN)
        assertEquals("past", SyncStatusViewModel.currentEvent(listOf(open, event, future), now)?.id)
        assertNull(SyncStatusViewModel.currentEvent(listOf(future, pending), now))
    }
}
