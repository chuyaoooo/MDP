package com.example.campuspass.notifications

import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.repository.ReminderSettings
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ReminderPlannerTest {

    private val start = LocalDateTime.of(2026, 12, 10, 14, 0)
    private val event = Event(
        id = "workshop", title = "Career Ready Workshop", category = EventCategory.CAREERS,
        start = start, end = start.plusMinutes(90), cpdPoints = 10, capacity = 30, bookedCount = 0,
        location = "Student Hub · Room 2.14", organiser = "Club", description = ""
    )
    private val allOn = ReminderSettings(dayBefore = true, hourBefore = true, checkInOpens = true)

    @Test
    fun allThreeReminders_atTheRightTimes() {
        val plan = ReminderPlanner.plan(listOf(event), allOn, start.minusDays(3))
        assertEquals(
            listOf(start.minusDays(1), start.minusHours(1), start.minusMinutes(15)),
            plan.map { it.triggerAt }
        )
    }

    @Test
    fun switchedOffReminders_areNotPlanned() {
        val plan = ReminderPlanner.plan(listOf(event), ReminderSettings(dayBefore = false, hourBefore = true, checkInOpens = false), start.minusDays(3))
        assertEquals(listOf(ReminderType.HOUR_BEFORE), plan.map { it.type })
    }

    @Test
    fun remindersInThePast_areSkipped() {
        val plan = ReminderPlanner.plan(listOf(event), allOn, start.minusMinutes(30))
        assertEquals(listOf(ReminderType.CHECK_IN_OPENS), plan.map { it.type })
    }

    @Test
    fun notificationText_matchesFigma() {
        assertEquals("Your event starts soon", ReminderNotifications.title(ReminderType.HOUR_BEFORE))
        assertEquals(
            "Starts in 1 hour · Today, 14:00–15:30",
            ReminderNotifications.timingLine(event, ReminderType.HOUR_BEFORE, today = LocalDate.of(2026, 12, 10))
        )
        assertEquals("Student Hub · Room 2.14 · 10 s-CPD points", ReminderNotifications.detailsLine(event))
    }
}
