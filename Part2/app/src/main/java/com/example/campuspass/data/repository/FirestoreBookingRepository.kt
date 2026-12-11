package com.example.campuspass.data.repository

import com.example.campuspass.data.model.Account
import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.BookingResult
import com.example.campuspass.data.model.BookingRules
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.CancelResult
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.PointsStatus
import com.example.campuspass.data.remote.BookingDocs
import com.example.campuspass.data.remote.EventDocs
import com.example.campuspass.data.remote.signedInUser
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.WriteBatch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import java.time.LocalDateTime

/**
 * The signed-in student's bookings, stored in Firestore (R2, R4, stories S-03, S-04, S-12).
 *
 * Every change is one batched write: the booking and the event's place or waitlist counts change
 * together or not at all. firestore.rules checks the whole batch on the server, so a place can
 * never be double booked or go over capacity, even when two students book the last place at once.
 *
 * Offline, Firestore keeps the batch on the phone and sends it when the connection returns
 * (story S-12). Until the server accepts it the booking shows as pending; if the server refuses it
 * (for example the event filled up meanwhile) it shows as not confirmed, with the reason.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreBookingRepository(
    private val events: EventStore,
    private val eventRepository: EventRepository,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    /** The signed-in student's university record, for the name and ID the club sees. */
    private val student: () -> Account? = { null },
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : BookingStore {

    private val bookings get() = db.collection(BookingDocs.COLLECTION)
    private fun eventDoc(id: String) = db.collection(EventDocs.COLLECTION).document(id)
    private fun bookingDoc(uid: String, eventId: String) = bookings.document(BookingDocs.id(uid, eventId))

    /** Latest bookings, used for the clash and waitlist checks. */
    private val cache = MutableStateFlow<List<Booking>>(emptyList())

    /** Offline bookings the server refused, kept on this phone so the student can see why. */
    private val rejected = MutableStateFlow<List<Booking>>(emptyList())

    /** Check-ins the server refused (wrong or forged code), by event id, with the reason (S-07, S-08). */
    private val rejectedCheckIns = MutableStateFlow<Map<String, String>>(emptyMap())

    override fun bookings(): Flow<List<Booking>> = auth.signedInUser().flatMapLatest { uid ->
        if (uid == null) flowOf(emptyList())
        else combine(stored(uid), eventRepository.approvedEvents(), rejected, rejectedCheckIns) { mine, allEvents, refused, refusedCheckIns ->
            BookingDocs.withRejected(BookingDocs.withQueueInfo(mine, allEvents, uid), refused).map { b ->
                val reason = refusedCheckIns[b.eventId]
                if (reason != null && b.status == BookingStatus.BOOKED) b.copy(rejectedReason = reason) else b
            }
        }
    }.onEach { cache.value = it }

    /** The student's booking documents, including writes still waiting to reach the server. */
    private fun stored(uid: String): Flow<List<Booking>> = callbackFlow {
        val registration = bookings.whereEqualTo(BookingDocs.UID, uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, error ->
                if (error != null || snap == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                trySend(snap.documents.mapNotNull { BookingDocs.fromMap(it.data, pending = it.metadata.hasPendingWrites()) })
            }
        awaitClose { registration.remove() }
    }

    override fun snapshot(): List<Booking> = cache.value

    override suspend fun book(eventId: String): BookingResult {
        val uid = auth.currentUser?.uid ?: return BookingResult.NotFound
        val allEvents = events.snapshot()
        val target = allEvents.firstOrNull { it.id == eventId } ?: return BookingResult.NotFound
        if (cache.value.any { it.eventId == eventId && it.status in QUEUED }) return BookingResult.AlreadyBooked
        BookingRules.check(target, heldEvents(allEvents), now())?.let { return it }

        val booking = Booking(BookingDocs.reference(uid, eventId), eventId, now().withNano(0))
        commit(booking, "The event filled up before your booking reached the server.") {
            set(bookingDoc(uid, eventId), studentMap(booking, uid))
            update(eventDoc(eventId), EventDocs.BOOKED_COUNT, FieldValue.increment(1))
        }
        return BookingResult.Success(booking.copy(syncPending = true))
    }

    override suspend fun joinWaitlist(eventId: String): BookingResult {
        val uid = auth.currentUser?.uid ?: return BookingResult.NotFound
        val allEvents = events.snapshot()
        val target = allEvents.firstOrNull { it.id == eventId } ?: return BookingResult.NotFound
        if (cache.value.any { it.eventId == eventId && it.status in QUEUED }) return BookingResult.AlreadyBooked
        BookingRules.checkWaitlist(target, heldEvents(allEvents), now())?.let { return it }

        val booking = Booking(
            reference = BookingDocs.reference(uid, eventId),
            eventId = eventId,
            bookedAt = now().withNano(0),
            status = BookingStatus.WAITLISTED,
            waitlistPosition = target.waitlistCount + 1
        )
        commit(booking, "A place came free before your waitlist request reached the server. Try booking instead.") {
            set(bookingDoc(uid, eventId), studentMap(booking, uid))
            update(
                eventDoc(eventId), mapOf(
                    EventDocs.WAITLIST to FieldValue.arrayUnion(uid),
                    EventDocs.WAITLIST_COUNT to FieldValue.increment(1)
                )
            )
        }
        return BookingResult.Waitlisted(booking.copy(syncPending = true))
    }

    override suspend fun leaveWaitlist(reference: String) {
        val uid = auth.currentUser?.uid ?: return
        val booking = cache.value.firstOrNull { it.reference == reference && it.status in QUEUED } ?: return
        val event = events.snapshot().firstOrNull { it.id == booking.eventId } ?: return
        commit(booking, null) {
            update(bookingDoc(uid, event.id), BookingDocs.STATUS, BookingStatus.CANCELLED.name)
            if (booking.status == BookingStatus.WAITLISTED) {
                update(
                    eventDoc(event.id), mapOf(
                        EventDocs.WAITLIST to FieldValue.arrayRemove(uid),
                        EventDocs.WAITLIST_COUNT to FieldValue.increment(-1)
                    )
                )
            } else {
                // Declining an offer hands the held place to the next student, or frees it
                passPlaceOn(event, leaving = uid)
            }
        }
    }

    override suspend fun acceptOffer(reference: String): BookingResult {
        val uid = auth.currentUser?.uid ?: return BookingResult.NotFound
        val booking = cache.value.firstOrNull { it.reference == reference && it.status == BookingStatus.OFFERED }
            ?: return BookingResult.NotFound
        val allEvents = events.snapshot()
        val event = allEvents.firstOrNull { it.id == booking.eventId } ?: return BookingResult.NotFound
        // The offered place is held for this student, so only time and clashes are checked here
        if (!event.start.isAfter(now())) return BookingResult.AlreadyStarted
        BookingRules.findClash(event, heldEvents(allEvents))?.let { return BookingResult.Clash(it) }

        commit(booking, "The offer was no longer available when your answer reached the server.") {
            update(bookingDoc(uid, event.id), BookingDocs.STATUS, BookingStatus.BOOKED.name)
            update(eventDoc(event.id), EventDocs.OFFERS, FieldValue.arrayRemove(uid))
        }
        return BookingResult.Success(booking.copy(status = BookingStatus.BOOKED, waitlistPosition = null, syncPending = true))
    }

    override suspend fun cancel(reference: String): CancelResult {
        val uid = auth.currentUser?.uid ?: return CancelResult.NotFound
        val booking = cache.value.firstOrNull { it.reference == reference && it.status == BookingStatus.BOOKED }
            ?: return CancelResult.NotFound
        val event = events.snapshot().firstOrNull { it.id == booking.eventId } ?: return CancelResult.NotFound
        if (!BookingRules.canCancel(event, now())) return CancelResult.TooLate

        commit(booking, null) {
            update(bookingDoc(uid, event.id), BookingDocs.STATUS, BookingStatus.CANCELLED.name)
            passPlaceOn(event, leaving = uid)
        }
        return CancelResult.Cancelled
    }

    /** The student's booking for [eventId] that is booked or attended, ignoring cancelled ones. */
    fun bookingFor(eventId: String): Booking? =
        cache.value.lastOrNull { it.eventId == eventId && it.status != BookingStatus.CANCELLED }

    /**
     * Records a check-in with the code the student scanned or typed. The server accepts it only if
     * the code matches the club's code for that 10-second slot (firestore.rules), and only once.
     * Offline, the record waits on the phone and is verified when it syncs (story S-07).
     */
    fun recordCheckIn(eventId: String, slot: Long, code: String): Task<Void>? {
        val uid = auth.currentUser?.uid ?: return null
        rejectedCheckIns.update { it - eventId }
        val task = bookingDoc(uid, eventId).update(
            mapOf(
                BookingDocs.STATUS to BookingStatus.ATTENDED.name,
                BookingDocs.ATTENDED_AT to now().withNano(0).toString(),
                BookingDocs.POINTS_STATUS to PointsStatus.CREDITED.name,
                BookingDocs.CHECK_IN_SLOT to slot,
                BookingDocs.CHECK_IN_CODE to code.uppercase()
            )
        )
        task.addOnFailureListener {
            rejectedCheckIns.update { it + (eventId to CHECK_IN_REJECTED) }
        }
        return task
    }

    /** Not used with Firestore: a check-in must carry its code ([recordCheckIn]) or the server refuses it. */
    override fun markAttended(eventId: String) {
        val uid = auth.currentUser?.uid ?: return
        bookingDoc(uid, eventId).update(
            mapOf(
                BookingDocs.STATUS to BookingStatus.ATTENDED.name,
                BookingDocs.ATTENDED_AT to now().withNano(0).toString(),
                BookingDocs.POINTS_STATUS to PointsStatus.CREDITED.name
            )
        )
    }

    /**
     * Loads the demo booking history for every student account, so Points and My Bookings have
     * something to show. Only the s-CPD office account may do this (firestore.rules).
     */
    suspend fun loadDemoBookings(sample: List<Booking>): Int {
        val students = db.collection(UserRecords.COLLECTION).whereEqualTo("role", "student").get().await()
        if (students.isEmpty) return 0
        val batch = db.batch()
        students.documents.forEach { student ->
            val name = student.getString("name") ?: SampleData.student.name
            val studentId = student.getString("studentId") ?: SampleData.student.studentId
            sample.forEach { b -> batch.set(bookingDoc(student.id, b.eventId), BookingDocs.toMap(b, student.id, name, studentId)) }
        }
        batch.commit().await()
        return students.size()
    }

    /**
     * A place this student held is given up: the first student on the waitlist is offered it
     * (the "invitation" in story S-04), or the place goes back to the pool if nobody is waiting.
     */
    private fun WriteBatch.passPlaceOn(event: Event, leaving: String) {
        val next = event.waitlist.firstOrNull { it != leaving }
        val changes = mutableMapOf<String, Any>()
        if (leaving in event.offers) changes[EventDocs.OFFERS] = event.offers - leaving
        if (next != null) {
            changes[EventDocs.OFFERS] = (changes[EventDocs.OFFERS] as? List<*> ?: event.offers) + next
            changes[EventDocs.WAITLIST] = event.waitlist - next
            changes[EventDocs.WAITLIST_COUNT] = FieldValue.increment(-1)
        } else {
            changes[EventDocs.BOOKED_COUNT] = FieldValue.increment(-1)
        }
        update(eventDoc(event.id), changes)
    }

    /** Events the student currently holds a place at, for the clash check. */
    private fun heldEvents(allEvents: List<Event>): List<Event> {
        val ids = cache.value.filter { it.status == BookingStatus.BOOKED }.map { it.eventId }.toSet()
        return allEvents.filter { it.id in ids }
    }

    /**
     * Sends one batch. It is saved on the phone at once and uploaded when online; if the server
     * refuses it and [rejectReason] is set, the booking is shown as not confirmed with that reason.
     */
    private fun commit(booking: Booking, rejectReason: String?, writes: WriteBatch.() -> Unit) {
        rejected.update { list -> list.filterNot { it.reference == booking.reference } }
        db.batch().apply(writes).commit().addOnFailureListener {
            if (rejectReason != null) {
                rejected.update { list ->
                    list + booking.copy(status = BookingStatus.CANCELLED, syncPending = false, rejectedReason = rejectReason)
                }
            }
        }
    }

    private fun studentMap(booking: Booking, uid: String): Map<String, Any?> {
        val account = student()
        val name = account?.name?.ifBlank { null } ?: BookingDocs.nameFromEmail(account?.email ?: auth.currentUser?.email.orEmpty())
        // Without a student ID on the record, a short form of the account id still tells students apart
        val studentId = account?.studentId?.ifBlank { null } ?: uid.take(6).uppercase()
        return BookingDocs.toMap(booking, uid, name, studentId)
    }

    companion object {
        private val QUEUED = setOf(BookingStatus.WAITLISTED, BookingStatus.OFFERED)
        const val CHECK_IN_REJECTED = "Check-in rejected: the code could not be verified, so no points were added."
    }
}
