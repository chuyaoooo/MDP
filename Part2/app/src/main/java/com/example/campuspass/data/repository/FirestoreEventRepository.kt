package com.example.campuspass.data.repository

import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventDraft
import com.example.campuspass.data.model.EventStatus
import com.example.campuspass.data.model.CheckInCodes
import com.example.campuspass.data.remote.EventDocs
import com.example.campuspass.data.remote.EventKeys
import com.google.firebase.firestore.SetOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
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
    private val keys get() = db.collection(EventKeys.COLLECTION)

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
        if (uid == null) flowOf(null)
        else combine(eventDocument(id), secretOf(id)) { event, secret ->
            // Only the event's club can read the secret it needs to show the QR code
            event?.let { if (secret != null) it.copy(checkInSecret = secret) else it }
                ?.also { remember(listOf(it)) }
        }
    }

    private fun eventDocument(id: String): Flow<Event?> = callbackFlow {
        val registration = events.document(id).addSnapshotListener { snap, error ->
            // Not in the phone's cache yet: wait for the server rather than saying it does not exist
            if (error == null && snap != null && !snap.exists() && snap.metadata.isFromCache) return@addSnapshotListener
            trySend(if (error == null && snap != null) EventDocs.fromMap(snap.id, snap.data) else null)
        }
        awaitClose { registration.remove() }
    }

    /** The event's check-in secret, or null for anyone who is not allowed to read it (students). */
    private fun secretOf(id: String): Flow<String?> = callbackFlow {
        trySend(null)
        val registration = keys.document(id).addSnapshotListener { snap, error ->
            trySend(if (error == null) snap?.getString(EventKeys.SECRET) else null)
        }
        awaitClose { registration.remove() }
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
        // The event and its private check-in secret are saved together
        db.batch()
            .set(events.document(event.id), EventDocs.toMap(event))
            .set(keys.document(event.id), mapOf(EventKeys.CLUB_ID to clubId, EventKeys.SECRET to event.checkInSecret), SetOptions.merge())
            .commit()
        remember(listOf(event))
        return event
    }

    /**
     * Opening attendance writes every check-in code for the rest of the event to `eventKeys`, so the
     * server can verify check-ins (C-05, S-05, S-06). Closing keeps only the codes already shown.
     */
    override suspend fun setAttendance(eventId: String, state: AttendanceState) {
        val event = cache.value[eventId] ?: return
        val stored = runCatching { keys.document(eventId).get().await() }.getOrNull()
        val secret = stored?.getString(EventKeys.SECRET) ?: event.checkInSecret.ifBlank { UUID.randomUUID().toString() }
        @Suppress("UNCHECKED_CAST")
        val existing = (stored?.get(EventKeys.CODES) as? Map<String, String>).orEmpty()
        val nowSlot = CheckInCodes.slotAt(LocalDateTime.now())
        val codes = when (state) {
            AttendanceState.OPEN -> existing + EventKeys.codes(secret, eventId, nowSlot - 1, lastSlot(event))
            AttendanceState.CLOSED -> EventKeys.afterClosing(existing, nowSlot)
            AttendanceState.NOT_STARTED -> existing
        }
        db.batch()
            .update(events.document(eventId), EventDocs.ATTENDANCE, state.name)
            .set(keys.document(eventId), EventKeys.toMap(event.clubId, secret, codes))
            .commit()
    }

    /** Codes run until 15 minutes after the end, matching how long students can still check in. */
    private fun lastSlot(event: Event): Long = CheckInCodes.slotAt(event.end.plusMinutes(15))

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
        val nowSlot = CheckInCodes.slotAt(LocalDateTime.now())
        val batch = db.batch()
        sample.forEach { event ->
            batch.set(events.document(event.id), EventDocs.toMap(event))
            // Events that start with attendance open (Study Skills Clinic) get their codes straight away
            val codes = if (event.attendance == AttendanceState.OPEN) {
                EventKeys.codes(event.checkInSecret, event.id, nowSlot - 1, lastSlot(event))
            } else emptyMap()
            batch.set(keys.document(event.id), EventKeys.toMap(event.clubId, event.checkInSecret, codes))
        }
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
