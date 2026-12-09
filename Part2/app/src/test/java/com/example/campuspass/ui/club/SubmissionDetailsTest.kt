package com.example.campuspass.ui.club

import com.example.campuspass.data.model.Club
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.model.EventStatus
import com.example.campuspass.ui.club.submission.SubmissionDetailsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class SubmissionDetailsTest {

    private val club = Club("photo", "Photography Club", "club.photo@nottingham.edu.my", "Maya Tan")
    private val pending = Event(
        id = "walk", title = "Campus Photo Walk", category = EventCategory.CREATIVE,
        start = LocalDateTime.of(2026, 10, 27, 14, 0), end = LocalDateTime.of(2026, 10, 27, 15, 30),
        cpdPoints = 10, capacity = 30, bookedCount = 0, location = "Student Hub · Room 2.14",
        organiser = "Photography Club", description = "", clubId = "photo", status = EventStatus.PENDING,
        submittedAt = LocalDateTime.of(2026, 10, 24, 9, 40), submittedBy = "Maya Tan", approverName = "Dr Lim"
    )

    @Test
    fun pendingRequest_readsLikeFigma() {
        val ui = SubmissionDetailsViewModel.toUi(pending, club)
        assertEquals("Pending approval · Not published yet", ui.statusTitle)
        assertEquals("Photography Club · PH-027", ui.clubLine)
        assertEquals("Tue 27 Oct 2026 · 14:00–15:30", ui.dateLine)
        assertEquals("Capacity 30 · Creative arts", ui.capacityLine)
        assertEquals("Maya Tan · 24 Oct 2026, 09:40", ui.submittedLine)
        assertEquals("Assigned approver: Dr Lim", ui.approverLine)
    }

    @Test
    fun rejectedRequest_showsTheReason() {
        val ui = SubmissionDetailsViewModel.toUi(pending.copy(status = EventStatus.REJECTED, rejectionReason = "Too many points"), club)
        assertTrue(ui.isRejected)
        assertEquals("Reason: Too many points", ui.statusBody)
    }
}
