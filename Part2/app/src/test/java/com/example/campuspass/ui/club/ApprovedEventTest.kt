package com.example.campuspass.ui.club

import com.example.campuspass.data.model.Club
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.model.EventStatus
import com.example.campuspass.ui.club.approved.ApprovedEventViewModel
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class ApprovedEventTest {

    private val club = Club("photo", "Photography Club", "club.photo@nottingham.edu.my", "Maya Tan")
    private val event = Event(
        id = "walk", title = "Campus Photo Walk", category = EventCategory.CREATIVE,
        start = LocalDateTime.of(2026, 10, 27, 14, 0), end = LocalDateTime.of(2026, 10, 27, 15, 30),
        cpdPoints = 10, capacity = 30, bookedCount = 12, location = "Student Hub · Room 2.14",
        organiser = "Photography Club", description = "", clubId = "photo", status = EventStatus.APPROVED,
        approverName = "Dr Lim", approvedAt = LocalDateTime.of(2026, 10, 24, 10, 15)
    )

    @Test
    fun approvedEvent_readsLikeFigma() {
        val ui = ApprovedEventViewModel.toUi(event, club, LocalDateTime.of(2026, 10, 25, 9, 0))
        assertEquals("Photography Club · PH-027", ui.clubLine)
        assertEquals("Capacity 30 · Creative arts · 10 s-CPD points", ui.detailsLine)
        assertEquals("Approved by Dr Lim · 24 Oct 2026, 10:15", ui.approvedLine)
        assertEquals("10 points authorised · Visible to students", ui.authorisedLine)
    }

    @Test
    fun finishedEvent_saysSo() {
        val ui = ApprovedEventViewModel.toUi(event, club, LocalDateTime.of(2026, 10, 28, 9, 0))
        assertEquals("10 points authorised · Event finished", ui.authorisedLine)
    }
}
