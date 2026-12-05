package com.example.campuspass.ui.student.eventdetails

import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

/** Checks the "Booking blocked" dialog reads like the Figma 08 example. */
class ClashDialogTextTest {

    private val day = LocalDateTime.of(2026, 10, 27, 0, 0)

    private fun event(id: String, title: String, sh: Int, sm: Int, eh: Int, em: Int, location: String, points: Int) = Event(
        id = id, title = title, category = EventCategory.SKILLS,
        start = day.withHour(sh).withMinute(sm), end = day.withHour(eh).withMinute(em),
        cpdPoints = points, capacity = 10, bookedCount = 0,
        location = location, organiser = "Club", description = ""
    )

    private val workshop = event("w", "Career Ready Workshop", 14, 0, 15, 30, "Student Hub · Room 2.14", 10)
    private val lab = event("l", "Leadership Lab", 15, 0, 16, 0, "Business School · Room B.03", 15)

    @Test
    fun dialogText_matchesFigma() {
        val ui = EventDetailsViewModel.clashUi(target = lab, existing = workshop)
        assertEquals("Leadership Lab, 15:00–16:00 on 27 Oct, overlaps with your existing booking.", ui.message)
        assertEquals("Career Ready Workshop", ui.existingTitle)
        assertEquals("Tue 27 Oct 2026 · 14:00–15:30", ui.existingDateLine)
        assertEquals("Student Hub · Room 2.14 · 10 s-CPD points", ui.existingDetails)
        assertEquals("Overlap: 15:00–15:30. You cannot book both events.", ui.overlapLine)
        assertEquals("w", ui.existingEventId)
    }
}
