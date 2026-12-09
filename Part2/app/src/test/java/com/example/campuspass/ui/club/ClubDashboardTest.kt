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
        val card = ClubDashboardViewModel.toCard(event("r", 3, EventStatus.REJECTED, reason = "Too many points"), "Careers Service", now)
        assertEquals("Rejected · Not published", card.statusLine)
        assertEquals("Too many points", card.rejectionReason)
    }

    @Test
    fun cardLines_matchFigmaWording() {
        val approved = ClubDashboardViewModel.toCard(event("a", 2, EventStatus.APPROVED), "Photography Club", now)
        assertEquals("Approved · Published · Locked", approved.statusLine)
        assertNull(approved.rejectionReason)
        assertEquals("Pending approval · Not published", ClubDashboardViewModel.statusLine(event("p", 5, EventStatus.PENDING), now))
        assertEquals("Draft · Not submitted", ClubDashboardViewModel.statusLine(event("d", 5, EventStatus.DRAFT), now))
    }

    @Test
    fun eventCode_followsFigmaPattern() {
        // 27 Oct -> PH-027 and 3 Nov -> PH-103, as in the club Figma
        val oct27 = event("x", 0, EventStatus.APPROVED).copy(start = LocalDateTime.of(2026, 10, 27, 14, 0))
        val nov3 = event("y", 0, EventStatus.APPROVED).copy(start = LocalDateTime.of(2026, 11, 3, 14, 0))
        assertEquals("PH-027", ClubDashboardViewModel.eventCode(oct27, "Photography Club"))
        assertEquals("PH-103", ClubDashboardViewModel.eventCode(nov3, "Photography Club"))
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
