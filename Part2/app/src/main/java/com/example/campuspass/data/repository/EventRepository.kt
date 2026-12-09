package com.example.campuspass.data.repository

import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventDraft
import kotlinx.coroutines.flow.Flow

/**
 * Where the app gets approved events from.
 * The UI only talks to this interface, so the in-memory version can be swapped
 * for a Firebase implementation without changing any screen.
 */
interface EventRepository {
    /** All approved events (past and upcoming), updated live. Students only ever see these. */
    fun approvedEvents(): Flow<List<Event>>

    /** Every event a club has created, whatever its status (club dashboard). */
    fun clubEvents(clubId: String): Flow<List<Event>>

    /**
     * Sends a club's request to the s-CPD office. The event starts as PENDING and only
     * appears to students once the office approves it (R1).
     */
    suspend fun submitRequest(draft: EventDraft, clubId: String, organiser: String): Event =
        saveRequest(draft, clubId, organiser, submit = true, draftId = null, submittedBy = "")

    /**
     * Saves a club's event. With [submit] false it stays a DRAFT only the club can see; with
     * [submit] true it becomes PENDING for the s-CPD office. [draftId] updates an existing draft.
     */
    suspend fun saveRequest(
        draft: EventDraft,
        clubId: String,
        organiser: String,
        submit: Boolean,
        draftId: String?,
        submittedBy: String = ""
    ): Event

    /** Club opens or closes check-in for one of its events (story C-05). */
    suspend fun setAttendance(eventId: String, state: AttendanceState)

    /** A single event, or null if it does not exist. */
    fun event(id: String): Flow<Event?>
}
