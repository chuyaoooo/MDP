package com.example.campuspass.ui.club

import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.model.EventStatus
import com.example.campuspass.data.model.Role
import com.example.campuspass.data.repository.InMemoryAuthRepository
import com.example.campuspass.data.repository.InMemoryEventRepository
import com.example.campuspass.ui.club.dashboard.ClubDashboardViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class ClubDashboardTest {

    private val now = LocalDateTime.of(2026, 12, 9, 12, 0)

    private fun event(id: String, daysAhead: Long, status: EventStatus, club: String = "careers", reason: String? = null) = Event(
        id = id, title = id, category = EventCategory.CAREERS,
        start = now.plusDays(daysAhead), end = now.plusDays(daysAhead).plusHours(1),
        cpdPoints = 10, capacity = 40, bookedCount = 28, location = "Room", organiser = "Careers Service",
        description = "", clubId = club, status = status, rejectionReason = reason
    )

    @Test
    fun endedApprovedEvent_showsAsCompleted() {
        assertEquals("Completed", ClubDashboardViewModel.displayStatus(event("a", -1, EventStatus.APPROVED), now))
        assertEquals("Approved", ClubDashboardViewModel.displayStatus(event("b", 2, EventStatus.APPROVED), now))
    }

    @Test
    fun rejectedEvent_showsTheReason() {
        val card = ClubDashboardViewModel.toCard(event("r", 3, EventStatus.REJECTED, reason = "Too many points"), now)
        assertEquals("Rejected", card.statusLabel)
        assertEquals("Too many points", card.rejectionReason)
    }

    @Test
    fun approvedEvent_isMarkedLocked() {
        val card = ClubDashboardViewModel.toCard(event("a", 2, EventStatus.APPROVED), now)
        assertEquals("28 / 40 booked · Details locked", card.detailLine)
        assertNull(card.rejectionReason)
    }

    @Test
    fun summary_countsEachStatus() {
        val events = listOf(event("a", 2, EventStatus.APPROVED), event("p", 5, EventStatus.PENDING), event("r", 3, EventStatus.REJECTED))
        assertEquals("1 approved · 1 pending approval · 1 rejected", ClubDashboardViewModel.summary(events, now))
    }

    @Test
    fun studentsOnlySeeApprovedEvents_clubsSeeAllTheirOwn() = runBlocking {
        val repo = InMemoryEventRepository(
            listOf(event("a", 2, EventStatus.APPROVED), event("p", 5, EventStatus.PENDING), event("other", 2, EventStatus.APPROVED, club = "green"))
        )
        assertEquals(listOf("a", "other"), repo.approvedEvents().first().map { it.id })
        assertEquals(setOf("a", "p"), repo.clubEvents("careers").first().map { it.id }.toSet())
    }

    @Test
    fun clubEmail_getsClubRole_othersAreStudents() = runBlocking {
        val auth = InMemoryAuthRepository()
        val club = auth.signIn("club.careers@nottingham.edu.my", "secret123").getOrThrow()
        assertEquals(Role.CLUB, club.role)
        assertEquals("careers", club.clubId)
        assertEquals(Role.STUDENT, auth.signIn("alex.morgan@nottingham.edu.my", "secret123").getOrThrow().role)
    }
}
