package com.example.campuspass.data.repository

import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventDraft
import com.example.campuspass.data.model.EventStatus
import com.example.campuspass.data.remote.EventDocs
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

/**
 * Events shared through Cloud Firestore, so every phone sees the same events live (R1, C-02 to C-05, A-01).
 *
 * What each role may read or change is enforced by firestore.rules on the server: students only
 * read approved events, clubs only their own, only the s-CPD office approves, and approved events
 * are locked apart from opening and closing attendance.
 *
 * Writes are not awaited: Firestore saves them on the phone at once and uploads them when online.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreEventRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : EventRepository, EventStore {

    private val events get() = db.collection(EventDocs.COLLECTION)

    /** Every event this phone has received, for the booking and check-in code. */
    private val cache = MutableStateFlow<Map<String, Event>>(emptyMap())

    /** Listening needs a signed-in user, so listeners restart when someone signs in or out. */
    private val signedInUser: Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    override fun approvedEvents(): Flow<List<Event>> =
        whileSignedIn { events.whereEqualTo(EventDocs.STATUS, EventStatus.APPROVED.name).live() }

    override fun clubEvents(clubId: String): Flow<List<Event>> =
        whileSignedIn { events.whereEqualTo(EventDocs.CLUB_ID, clubId).live() }
            .map { list -> list.sortedByDescending { it.start } }

    override fun event(id: String): Flow<Event?> = signedInUser.flatMapLatest { uid ->
        if (uid == null) flowOf(null) else callbackFlow {
            val registration = events.document(id).addSnapshotListener { snap, error ->
                // Not in the phone's cache yet: wait for the server rather than saying it does not exist
                if (error == null && snap != null && !snap.exists() && snap.metadata.isFromCache) return@addSnapshotListener
                val event = if (error == null && snap != null) EventDocs.fromMap(snap.id, snap.data) else null
                event?.let { remember(listOf(it)) }
                trySend(event)
            }
            awaitClose { registration.remove() }
        }
    }

    override suspend fun saveRequest(
        draft: EventDraft,
        clubId: String,
        organiser: String,
        submit: Boolean,
        draftId: String?,
        submittedBy: String
    ): Event {
        // A draft may not have a date or numbers yet: use placeholders until it is submitted
        val date = draft.date ?: LocalDate.now().plusDays(7)
        val startTime = draft.startTime ?: LocalTime.of(14, 0)
        val endTime = draft.endTime ?: startTime.plusHours(1)
        val existing = draftId?.let { cache.value[it] }?.takeIf { it.status == EventStatus.DRAFT }
        val event = Event(
            id = existing?.id ?: events.document().id,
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
            submittedAt = if (submit) LocalDateTime.now().withNano(0) else null,
            submittedBy = if (submit) submittedBy.ifBlank { null } else null
        )
        events.document(event.id).set(EventDocs.toMap(event))
        remember(listOf(event))
        return event
    }

    override suspend fun setAttendance(eventId: String, state: AttendanceState) {
        events.document(eventId).update(EventDocs.ATTENDANCE, state.name)
    }

    override fun snapshot(): List<Event> = cache.value.values.toList()

    override fun changeBookedCount(eventId: String, delta: Int) {
        events.document(eventId).update(EventDocs.BOOKED_COUNT, FieldValue.increment(delta.toLong()))
    }

    override fun changeWaitlistCount(eventId: String, delta: Int) {
        events.document(eventId).update(EventDocs.WAITLIST_COUNT, FieldValue.increment(delta.toLong()))
    }

    /**
     * Writes the sample events (with times relative to now) so a demo always has an event happening
     * now. Only the s-CPD office account is allowed to do this by the security rules.
     */
    suspend fun loadDemoData(sample: List<Event>) {
        val batch = db.batch()
        sample.forEach { batch.set(events.document(it.id), EventDocs.toMap(it)) }
        batch.commit().await()
    }

    private fun whileSignedIn(listen: () -> Flow<List<Event>>): Flow<List<Event>> =
        signedInUser.flatMapLatest { uid -> if (uid == null) flowOf(emptyList()) else listen() }

    private fun Query.live(): Flow<List<Event>> = callbackFlow {
        val registration = addSnapshotListener { snap, error ->
            if (error != null || snap == null) {
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap.documents.mapNotNull { EventDocs.fromMap(it.id, it.data) }
            remember(list)
            trySend(list)
        }
        awaitClose { registration.remove() }
    }

    private fun remember(list: List<Event>) {
        cache.update { it + list.associateBy { event -> event.id } }
    }
}
