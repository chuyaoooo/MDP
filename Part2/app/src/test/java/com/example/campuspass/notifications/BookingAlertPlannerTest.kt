package com.example.campuspass.notifications

import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.model.PointsStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class BookingAlertPlannerTest {

    private val now = LocalDateTime.of(2026, 12, 11, 23, 0)
    private val event = Event(
        id = "mock-interviews", title = "Mock Interview Day", category = EventCategory.CAREERS,
        start = now.minusDays(20), end = now.minusDays(20).plusHours(3), cpdPoints = 10, capacity = 30, bookedCount = 30,
        location = "Block F1", organiser = "Careers Service", description = ""
    )
    private val credited = Booking("SCPD-1001", "mock-interviews", now.minusDays(25), BookingStatus.ATTENDED)
    private val removed = credited.copy(pointsStatus = PointsStatus.INVALIDATED, invalidReason = "Left after 10 minutes")

    @Test
    fun removedPoints_areAnnouncedOnceWithTheReason() {
        val alerts = BookingAlertPlanner.newAlerts(listOf(removed), listOf(event), alreadySent = emptySet())
        assertEquals(AlertType.POINTS_REMOVED, alerts.single().type)
        assertEquals("s-CPD points removed", BookingAlertPlanner.title(alerts.single()))
        assertEquals(
            "Mock Interview Day: 10 points removed by the s-CPD office. Reason: Left after 10 minutes",
            BookingAlertPlanner.body(alerts.single())
        )
        // Already announced: not shown again
        val sent = BookingAlertPlanner.currentKeys(listOf(removed))
        assertTrue(BookingAlertPlanner.newAlerts(listOf(removed), listOf(event), sent).isEmpty())
    }

    @Test
    fun creditedPoints_needNoAlert_andAResetRecordCanBeAnnouncedAgain() {
        assertTrue(BookingAlertPlanner.newAlerts(listOf(credited), listOf(event), emptySet()).isEmpty())
        // After a reset the record is credited again, so its key is forgotten
        assertTrue(BookingAlertPlanner.currentKeys(listOf(credited)).isEmpty())
    }

    @Test
    fun offeredWaitlistPlace_isAnnounced() {
        val offered = Booking("SCPD-2001", "mock-interviews", now, BookingStatus.OFFERED)
        val alert = BookingAlertPlanner.newAlerts(listOf(offered), listOf(event), emptySet()).single()
        assertEquals(AlertType.PLACE_OFFERED, alert.type)
        assertTrue(BookingAlertPlanner.body(alert).contains("first on the waitlist"))
    }
}
