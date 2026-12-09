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
 * TODO: replace with the Firebase-backed repository.
 */
class InMemoryEventRepository(initial: List<Event> = SampleData.allEvents) : EventRepository {

    private val state = MutableStateFlow(initial)

    override fun approvedEvents(): Flow<List<Event>> = state.map { list -> list.filter { it.status == EventStatus.APPROVED } }

    override fun clubEvents(clubId: String): Flow<List<Event>> =
        state.map { list -> list.filter { it.clubId == clubId }.sortedByDescending { it.start } }

    override suspend fun submitRequest(draft: EventDraft, clubId: String, organiser: String): Event {
        val date = requireNotNull(draft.date)
        val event = Event(
            id = "evt-" + UUID.randomUUID().toString().take(8),
            title = draft.title.trim(),
            category = draft.category,
            start = LocalDateTime.of(date, requireNotNull(draft.startTime)),
            end = LocalDateTime.of(date, requireNotNull(draft.endTime)),
            cpdPoints = draft.points.trim().toInt(),
            capacity = draft.capacity.trim().toInt(),
            bookedCount = 0,
            location = draft.location.trim(),
            organiser = organiser,
            description = draft.description.trim(),
            eligibleCourses = draft.eligibleCourses.toList(),
            checkInSecret = UUID.randomUUID().toString(),
            clubId = clubId,
            status = EventStatus.PENDING
        )
        state.update { it + event }
        return event
    }

    override suspend fun setAttendance(eventId: String, state: AttendanceState) {
        this.state.update { list -> list.map { if (it.id == eventId) it.copy(attendance = state) else it } }
    }

    override fun event(id: String): Flow<Event?> = state.map { list -> list.firstOrNull { it.id == id } }

    /** Current snapshot, used by the booking repository to apply its rules. */
    fun snapshot(): List<Event> = state.value

    /** Adjusts how many students are on the waitlist. */
    fun changeWaitlistCount(eventId: String, delta: Int) {
        state.update { list ->
            list.map { if (it.id == eventId) it.copy(waitlistCount = (it.waitlistCount + delta).coerceAtLeast(0)) else it }
        }
    }

    /** Adjusts how many places are taken, e.g. +1 on booking and -1 on cancelling. */
    fun changeBookedCount(eventId: String, delta: Int) {
        state.update { list ->
            list.map {
                if (it.id == eventId) it.copy(bookedCount = (it.bookedCount + delta).coerceIn(0, it.capacity)) else it
            }
        }
    }
}
