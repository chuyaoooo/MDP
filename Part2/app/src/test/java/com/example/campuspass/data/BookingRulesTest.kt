package com.example.campuspass.data

import com.example.campuspass.data.model.BookingResult
import com.example.campuspass.data.model.BookingRules
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class BookingRulesTest {

    private val day = LocalDateTime.of(2026, 12, 10, 0, 0)
    private val now = day.minusDays(1)

    private fun event(id: String, startHour: Int, startMin: Int, endHour: Int, endMin: Int, booked: Int = 0) = Event(
        id = id, title = id, category = EventCategory.SKILLS,
        start = day.withHour(startHour).withMinute(startMin), end = day.withHour(endHour).withMinute(endMin),
        cpdPoints = 10, capacity = 5, bookedCount = booked,
        location = "Room", organiser = "Club", description = ""
    )

    private val workshop = event("workshop", 14, 0, 15, 30)   // 14:00-15:30
    private val lab = event("lab", 15, 0, 16, 0)              // 15:00-16:00, overlaps workshop
    private val talk = event("talk", 15, 30, 16, 30)          // starts exactly when workshop ends

    @Test
    fun overlappingEvents_areDetected() {
        assertTrue(BookingRules.overlaps(workshop, lab))
        assertTrue(BookingRules.overlaps(lab, workshop))
    }

    @Test
    fun backToBackEvents_doNotClash() {
        assertFalse(BookingRules.overlaps(workshop, talk))
    }

    @Test
    fun clash_blocksBooking_andNamesExistingEvent() {
        assertEquals(BookingResult.Clash(workshop), BookingRules.check(lab, listOf(workshop), now))
    }

    @Test
    fun overlapWindow_isTheSharedPeriod() {
        val (start, end) = BookingRules.overlapWindow(lab, workshop)
        assertEquals(15, start.hour); assertEquals(0, start.minute)
        assertEquals(15, end.hour); assertEquals(30, end.minute)
    }

    @Test
    fun fullEvent_cannotBeBooked() {
        assertEquals(BookingResult.Full, BookingRules.check(event("full", 9, 0, 10, 0, booked = 5), emptyList(), now))
    }

    @Test
    fun sameEventTwice_isAlreadyBooked() {
        assertEquals(BookingResult.AlreadyBooked, BookingRules.check(workshop, listOf(workshop), now))
    }

    @Test
    fun startedEvent_cannotBeBooked() {
        assertEquals(BookingResult.AlreadyStarted, BookingRules.check(workshop, emptyList(), day.withHour(14).withMinute(5)))
    }

    @Test
    fun cancelling_isAllowedUntilTwoDaysBefore() {
        assertTrue(BookingRules.canCancel(workshop, workshop.start.minusDays(2)))
        assertFalse(BookingRules.canCancel(workshop, workshop.start.minusDays(2).plusMinutes(1)))
        assertFalse(BookingRules.canCancel(workshop, workshop.start.minusHours(5)))
    }

    @Test
    fun freeEvent_withNoClash_isAllowed() {
        assertNull(BookingRules.check(talk, listOf(workshop), now))
    }
}
