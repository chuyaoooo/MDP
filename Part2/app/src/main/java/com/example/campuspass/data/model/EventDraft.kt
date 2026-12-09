package com.example.campuspass.data.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** What a club fills in when requesting s-CPD points for a new event (story C-02). */
data class EventDraft(
    val title: String = "",
    val description: String = "",
    val category: EventCategory = EventCategory.SKILLS,
    val date: LocalDate? = null,
    val startTime: LocalTime? = null,
    val endTime: LocalTime? = null,
    val location: String = "",
    val capacity: String = "",
    val points: String = "",
    /** Empty means every course qualifies. */
    val eligibleCourses: Set<String> = emptySet()
)

/** Checks a draft before it is sent to the s-CPD office. Pure Kotlin, so it is unit tested. */
object EventDraftRules {
    const val MAX_CAPACITY = 1000
    const val MAX_POINTS = 50

    /** A draft can be saved with just a title; everything else is checked on submission. */
    fun validateForSave(draft: EventDraft): String? = when {
        draft.title.isBlank() -> "Enter a title."
        draft.title.trim().length < 3 -> "The title is too short."
        else -> null
    }

    /** Returns the first problem with the draft, or null when it can be submitted. */
    fun validate(draft: EventDraft, now: LocalDateTime): String? {
        val capacity = draft.capacity.toIntOrNull()
        val points = draft.points.toIntOrNull()
        val start = if (draft.date != null && draft.startTime != null) LocalDateTime.of(draft.date, draft.startTime) else null
        return when {
            draft.title.isBlank() -> "Enter a title."
            draft.title.trim().length < 3 -> "The title is too short."
            draft.date == null -> "Choose a date."
            draft.startTime == null || draft.endTime == null -> "Choose a start and end time."
            !draft.endTime.isAfter(draft.startTime) -> "The event must end after it starts."
            start == null || !start.isAfter(now) -> "The event must be in the future."
            draft.location.isBlank() -> "Enter a venue."
            capacity == null || capacity < 1 -> "Capacity must be at least 1."
            capacity > MAX_CAPACITY -> "Capacity can be at most $MAX_CAPACITY."
            points == null || points < 1 -> "Request at least 1 s-CPD point."
            points > MAX_POINTS -> "You can request at most $MAX_POINTS points."
            else -> null
        }
    }
}
