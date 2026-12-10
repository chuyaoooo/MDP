package com.example.campuspass.data

import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.model.PointsStatus
import com.example.campuspass.data.remote.BookingDocs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class BookingDocsTest {

    private val now = LocalDateTime.of(2026, 12, 10, 20, 0)
    private val event = Event(
        id = "data-viz", title = "Data Viz", category = EventCategory.SKILLS,
        start = now.plusDays(3), end = now.plusDays(3).plusHours(1), cpdPoints = 5, capacity = 20, bookedCount = 20,
        location = "Lab", organiser = "CS Society", description = "",
        waitlistCount = 4, waitlist = listOf("ben", "alex"), offers = listOf("chen")
    )

    @Test
    fun bookingSurvivesARoundTrip_andKnowsWhenItIsStillOnThePhone() {
        val booking = Booking(
            "SCPD-1001", "mock-interviews", now, BookingStatus.ATTENDED,
            pointsStatus = PointsStatus.INVALIDATED, invalidReason = "Left early", attendedAt = now.plusMinutes(5)
        )
        assertEquals(booking, BookingDocs.fromMap(BookingDocs.toMap(booking, "alex")))
        assertTrue(BookingDocs.fromMap(BookingDocs.toMap(booking, "alex"), pending = true)!!.syncPending)
        assertNull(BookingDocs.fromMap(BookingDocs.toMap(booking, "alex") - "eventId"))
    }

    @Test
    fun oneDocumentPerStudentPerEvent_withAStableReference() {
        assertEquals("alex_data-viz", BookingDocs.id("alex", "data-viz"))
        assertEquals(BookingDocs.reference("alex", "data-viz"), BookingDocs.reference("alex", "data-viz"))
        assertTrue(BookingDocs.reference("alex", "data-viz").matches(Regex("SCPD-\\d{4}")))
    }

    @Test
    fun waitlistPositionAndOffersComeFromTheEvent() {
        val waiting = Booking("R1", "data-viz", now, BookingStatus.WAITLISTED)
        // Two demo students are ahead of the named queue, then ben, then alex
        assertEquals(4, BookingDocs.withQueueInfo(listOf(waiting), listOf(event), "alex").single().waitlistPosition)
        assertEquals(BookingStatus.OFFERED, BookingDocs.withQueueInfo(listOf(waiting), listOf(event), "chen").single().status)
    }

    @Test
    fun refusedOfflineBooking_isShownUntilTheEventIsBookedAgain() {
        val refused = Booking("R1", "data-viz", now, BookingStatus.CANCELLED, rejectedReason = "Full")
        val revertedOnServer = Booking("R1", "data-viz", now, BookingStatus.CANCELLED)
        assertEquals(listOf(refused), BookingDocs.withRejected(listOf(revertedOnServer), listOf(refused)))
        val bookedLater = Booking("R1", "data-viz", now, BookingStatus.BOOKED)
        assertEquals(listOf(bookedLater), BookingDocs.withRejected(listOf(bookedLater), listOf(refused)))
    }
}
