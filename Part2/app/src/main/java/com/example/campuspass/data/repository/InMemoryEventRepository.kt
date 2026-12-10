package com.example.campuspass.data.repository

import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventDraft
import com.example.campuspass.data.model.EventStatus
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Event store that lives in memory for the demo.
 * The app now uses [FirestoreEventRepository]; this one is kept for the unit tests.
 */
class InMemoryEventRepository(initial: List<Event> = SampleData.allEvents) : EventRepository, EventStore {

    private val state = MutableStateFlow(initial)

    override fun approvedEvents(): Flow<List<Event>> = state.map { list -> list.filter { it.status == EventStatus.APPROVED } }

    override fun clubEvents(clubId: String): Flow<List<Event>> =
        state.map { list -> list.filter { it.clubId == clubId }.sortedByDescending { it.start } }

    override suspend fun saveRequest(
        draft: EventDraft,
        clubId: String,
        organiser: String,
        submit: Boolean,
        draftId: String?,
        submittedBy: String
    ): Event {
        // A draft may not have a date or numbers yet: use placeholders until it is submitted
        val date = draft.date ?: java.time.LocalDate.now().plusDays(7)
        val startTime = draft.startTime ?: java.time.LocalTime.of(14, 0)
        val endTime = draft.endTime ?: startTime.plusHours(1)
        val existing = draftId?.let { id -> state.value.firstOrNull { it.id == id && it.status == EventStatus.DRAFT } }
        val event = Event(
            id = existing?.id ?: ("evt-" + UUID.randomUUID().toString().take(8)),
            title = draft.title.trim(),
            category = draft.category,
            start = LocalDateTime.of(date, startTime),
            end = LocalDateTime.of(date, endTime),
            cpdPoints = draft.points.trim().toIntOrNull() ?: 0,
            capacity = draft.capacity.trim().toIntOrNull() ?: 0,
            bookedCount = 0,
            location = draft.location.trim(),
            organiser = organiser,
            description = draft.description.trim(),
            eligibleCourses = draft.eligibleCourses.toList(),
            checkInSecret = existing?.checkInSecret ?: UUID.randomUUID().toString(),
            clubId = clubId,
            status = if (submit) EventStatus.PENDING else EventStatus.DRAFT,
            submittedAt = if (submit) LocalDateTime.now() else null,
            submittedBy = if (submit) submittedBy.ifBlank { null } else null,
            // The office assigns a reviewer; the demo always uses the same one
            approverName = if (submit) "Dr Lim" else null
        )
        state.update { list -> if (existing != null) list.map { if (it.id == existing.id) event else it } else list + event }
        return event
    }

    override suspend fun setAttendance(eventId: String, state: AttendanceState) {
        this.state.update { list -> list.map { if (it.id == eventId) it.copy(attendance = state) else it } }
    }

    override fun event(id: String): Flow<Event?> = state.map { list -> list.firstOrNull { it.id == id } }

    /** Current snapshot, used by the booking repository to apply its rules. */
    override fun snapshot(): List<Event> = state.value

    /** Adjusts how many students are on the waitlist. */
    override fun changeWaitlistCount(eventId: String, delta: Int) {
        state.update { list ->
            list.map { if (it.id == eventId) it.copy(waitlistCount = (it.waitlistCount + delta).coerceAtLeast(0)) else it }
        }
    }

    /** Adjusts how many places are taken, e.g. +1 on booking and -1 on cancelling. */
    override fun changeBookedCount(eventId: String, delta: Int) {
        state.update { list ->
            list.map {
                if (it.id == eventId) it.copy(bookedCount = (it.bookedCount + delta).coerceIn(0, it.capacity)) else it
            }
        }
    }
}
