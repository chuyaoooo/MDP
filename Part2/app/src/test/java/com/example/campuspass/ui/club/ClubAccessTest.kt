package com.example.campuspass.ui.club

import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.model.EventStatus
import com.example.campuspass.data.repository.Attendee
import com.example.campuspass.ui.club.access.AuditEntryUi
import com.example.campuspass.ui.club.access.ClubAccessViewModel
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class ClubAccessTest {

    private val start = LocalDateTime.of(2026, 10, 27, 14, 0)
    private val event = Event(
        id = "walk", title = "Campus Photo Walk", category = EventCategory.CREATIVE,
        start = start, end = start.plusMinutes(90), cpdPoints = 10, capacity = 30, bookedCount = 30,
        location = "Student Hub · Room 2.14", organiser = "Photography Club", description = "", clubId = "photo",
        submittedAt = LocalDateTime.of(2026, 10, 24, 9, 40), submittedBy = "Maya Tan",
        approverName = "Dr Lim", approvedAt = LocalDateTime.of(2026, 10, 24, 10, 15),
        approvalNote = "Venue and capacity verified."
    )

    @Test
    fun auditLog_matchesFigma() {
        val aisha = Attendee("Aisha Rahman", LocalDateTime.of(2026, 10, 27, 15, 35), "S1042", "N-030")
        assertEquals(
            listOf(
                AuditEntryUi("24 Oct 09:40 · Maya Tan", "Event submitted · 10 points requested"),
                AuditEntryUi("24 Oct 10:15 · Dr Lim", "Event approved · “Venue and capacity verified.”"),
                AuditEntryUi("27 Oct 15:35 · Attendance service", "Aisha auto-validated · +10 points · N-030")
            ),
            ClubAccessViewModel.auditLog(event, "Photography Club", listOf(aisha))
        )
    }

    @Test
    fun auditLog_leavesOutPendingAndShowsRejectedCheckIns() {
        val pending = Attendee("Ben Lee", start.plusMinutes(7), "S1043", "N-031", offlinePending = true)
        val invalid = Attendee("Chen Wong", start.plusMinutes(8), "S1044", "N-032", invalidReason = "Invalid venue signature")
        val log = ClubAccessViewModel.auditLog(event, "Photography Club", listOf(pending, invalid))
        assertEquals(3, log.size)
        assertEquals("Chen rejected · Invalid venue signature · 0 points · N-032", log.last().detail)
    }

    @Test
    fun rejectedRequest_isLoggedWithItsReason() {
        val rejected = event.copy(status = EventStatus.REJECTED, approvedAt = null, rejectionReason = "Room unavailable")
        val log = ClubAccessViewModel.auditLog(rejected, "Photography Club", emptyList())
        assertEquals("Event rejected · “Room unavailable”", log.last().detail)
    }

    @Test
    fun auditedEvent_fallsBackToTheLatestSubmittedRequest() {
        val future = event.copy(id = "future", start = start.plusDays(10), end = start.plusDays(10).plusHours(1), status = EventStatus.PENDING,
            submittedAt = start.minusDays(1))
        val draft = event.copy(id = "draft", status = EventStatus.DRAFT, start = start.plusDays(20), end = start.plusDays(20).plusHours(1))
        // Before anything has started, the latest submitted request is shown, never a draft
        assertEquals("future", ClubAccessViewModel.auditedEvent(listOf(event.copy(start = start.plusDays(2), end = start.plusDays(2).plusHours(1)), future, draft), start)?.id)
        // Once an event has started it is the one audited
        assertEquals("walk", ClubAccessViewModel.auditedEvent(listOf(event, future, draft), start.plusHours(3))?.id)
    }
}
