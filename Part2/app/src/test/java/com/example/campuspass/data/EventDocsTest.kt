package com.example.campuspass.data

import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.model.EventStatus
import com.example.campuspass.data.remote.EventDocs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class EventDocsTest {

    private val start = LocalDateTime.of(2026, 12, 11, 14, 0)
    private val event = Event(
        id = "walk", title = "Campus Photo Walk", category = EventCategory.CREATIVE,
        start = start, end = start.plusMinutes(90), cpdPoints = 10, capacity = 30, bookedCount = 12,
        location = "Student Hub · Room 2.14", organiser = "Photography Club", description = "Bring a phone.",
        eligibleCourses = listOf("BSc Computer Science"), checkInSecret = "s", waitlistCount = 2, clubId = "photo",
        status = EventStatus.APPROVED, attendance = AttendanceState.OPEN,
        submittedAt = LocalDateTime.of(2026, 12, 6, 9, 40), submittedBy = "Maya Tan",
        approverName = "Dr Lim", approvedAt = LocalDateTime.of(2026, 12, 6, 10, 15), approvalNote = "Venue and capacity verified."
    )

    @Test
    fun eventSurvivesARoundTripThroughFirestore_withoutItsSecret() {
        // Students can read events, so the check-in secret is kept in eventKeys instead
        assertEquals(false, EventDocs.toMap(event).containsKey("checkInSecret"))
        assertEquals(event.copy(checkInSecret = ""), EventDocs.fromMap("walk", EventDocs.toMap(event)))
    }

    @Test
    fun readsDocumentsTheOfficeEditedByHandInTheConsole() {
        // Firestore returns whole numbers as Long; the office may type lowercase or text numbers
        val edited = EventDocs.toMap(event.copy(status = EventStatus.PENDING)).toMutableMap().apply {
            put("status", "approved")
            put("cpdPoints", "8")
            put("capacity", 30L)
            put("approvedAt", "2026-12-06T10:15")
            remove("approvalNote")
        }
        val read = EventDocs.fromMap("walk", edited)!!
        assertEquals(EventStatus.APPROVED, read.status)
        assertEquals(8, read.cpdPoints)
        assertEquals(30, read.capacity)
        assertEquals(LocalDateTime.of(2026, 12, 6, 10, 15), read.approvedAt)
        assertNull(read.approvalNote)
    }

    @Test
    fun documentsMissingRequiredFields_areSkipped() {
        assertNull(EventDocs.fromMap("x", null))
        assertNull(EventDocs.fromMap("x", EventDocs.toMap(event) - "title"))
        assertNull(EventDocs.fromMap("x", EventDocs.toMap(event) + ("start" to "next Tuesday")))
        assertNull(EventDocs.fromMap("x", EventDocs.toMap(event) + ("status" to "maybe")))
    }
}
