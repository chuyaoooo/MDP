package com.example.campuspass.notifications

import com.example.campuspass.data.model.AttendanceRules
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.repository.ReminderSettings
import java.time.LocalDateTime

/** The three reminder types from feature F-01 (smart reminders). */
enum class ReminderType(val id: String) {
    DAY_BEFORE("day"),
    HOUR_BEFORE("hour"),
    CHECK_IN_OPENS("checkin");

    companion object {
        fun fromId(id: String?): ReminderType? = entries.firstOrNull { it.id == id }
    }
}

/** One reminder that should fire at [triggerAt]. */
data class PlannedReminder(val eventId: String, val type: ReminderType, val triggerAt: LocalDateTime)

/**
 * Works out which reminders to schedule. Pure Kotlin, so it is unit tested.
 * Only reminders that are switched on and still in the future are planned.
 */
object ReminderPlanner {

    fun triggerTime(event: Event, type: ReminderType): LocalDateTime = when (type) {
        ReminderType.DAY_BEFORE -> event.start.minusDays(1)
        ReminderType.HOUR_BEFORE -> event.start.minusHours(1)
        ReminderType.CHECK_IN_OPENS -> AttendanceRules.opensAt(event)
    }

    fun plan(bookedEvents: List<Event>, settings: ReminderSettings, now: LocalDateTime): List<PlannedReminder> {
        val enabled = buildList {
            if (settings.dayBefore) add(ReminderType.DAY_BEFORE)
            if (settings.hourBefore) add(ReminderType.HOUR_BEFORE)
            if (settings.checkInOpens) add(ReminderType.CHECK_IN_OPENS)
        }
        return bookedEvents.flatMap { event ->
            enabled.map { type -> PlannedReminder(event.id, type, triggerTime(event, type)) }
        }.filter { it.triggerAt.isAfter(now) }
    }
}
