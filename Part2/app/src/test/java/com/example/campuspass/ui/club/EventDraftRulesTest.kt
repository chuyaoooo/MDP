package com.example.campuspass.ui.club

import com.example.campuspass.data.model.EventDraft
import com.example.campuspass.data.model.EventDraftRules
import com.example.campuspass.data.model.EventStatus
import com.example.campuspass.data.repository.InMemoryEventRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class EventDraftRulesTest {

    private val now = LocalDateTime.of(2026, 12, 9, 12, 0)
    private val valid = EventDraft(
        title = "LinkedIn Profile Clinic",
        description = "Feedback on your profile.",
        date = LocalDate.of(2026, 12, 20),
        startTime = LocalTime.of(13, 0),
        endTime = LocalTime.of(14, 0),
        location = "Room F1A23",
        capacity = "30",
        points = "5"
    )

    @Test
    fun completeDraft_isValid() = assertNull(EventDraftRules.validate(valid, now))

    @Test
    fun missingTitle_isRejected() =
        assertEquals("Enter a title.", EventDraftRules.validate(valid.copy(title = " "), now))

    @Test
    fun endBeforeStart_isRejected() =
        assertEquals("The event must end after it starts.", EventDraftRules.validate(valid.copy(endTime = LocalTime.of(12, 0)), now))

    @Test
    fun pastDate_isRejected() =
        assertEquals("The event must be in the future.", EventDraftRules.validate(valid.copy(date = LocalDate.of(2026, 12, 1)), now))

    @Test
    fun tooManyPoints_isRejected() =
        assertEquals("You can request at most 50 points.", EventDraftRules.validate(valid.copy(points = "60"), now))

    @Test
    fun zeroCapacity_isRejected() =
        assertEquals("Capacity must be at least 1.", EventDraftRules.validate(valid.copy(capacity = "0"), now))

    @Test
    fun submittedRequest_isPending_andHiddenFromStudents() = runBlocking {
        val repo = InMemoryEventRepository(emptyList())
        val event = repo.submitRequest(valid, clubId = "careers", organiser = "Careers Service")
        assertEquals(EventStatus.PENDING, event.status)
        assertEquals(listOf(event.id), repo.clubEvents("careers").first().map { it.id })
        assertTrue(repo.approvedEvents().first().isEmpty())
    }

    @Test
    fun draft_canBeSavedWithJustATitle_andStaysHidden() = runBlocking {
        val repo = InMemoryEventRepository(emptyList())
        assertNull(EventDraftRules.validateForSave(EventDraft(title = "Editing Clinic")))
        val draft = repo.saveRequest(EventDraft(title = "Editing Clinic"), "careers", "Careers Service", submit = false, draftId = null)
        assertEquals(EventStatus.DRAFT, draft.status)
        assertTrue(repo.approvedEvents().first().isEmpty())
    }

    @Test
    fun submittingADraft_updatesTheSameEvent() = runBlocking {
        val repo = InMemoryEventRepository(emptyList())
        val draft = repo.saveRequest(EventDraft(title = "Editing Clinic"), "careers", "Careers Service", submit = false, draftId = null)
        val submitted = repo.saveRequest(valid, "careers", "Careers Service", submit = true, draftId = draft.id)
        assertEquals(draft.id, submitted.id)
        assertEquals(EventStatus.PENDING, submitted.status)
        assertEquals(1, repo.clubEvents("careers").first().size)
    }
}
