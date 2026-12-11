package com.example.campuspass.data.repository

import com.example.campuspass.data.model.AttendanceRules
import com.example.campuspass.data.model.CheckInCodes
import com.example.campuspass.data.model.CheckInResult
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.remote.BookingDocs
import com.example.campuspass.data.remote.signedInUser
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDateTime

/**
 * Check-in through Firestore (R3, R4, stories S-05 to S-08, C-06).
 *
 * The phone runs the checks it can (booked, time window, attendance open, scan not stale), then
 * writes the check-in with the scanned or typed code. The server decides whether the code is
 * genuine: firestore.rules compares it with the club's code for that 10-second slot, so a forged,
 * guessed or replayed code earns nothing, and a booking can only be checked in once.
 *
 * With no connection the check-in is saved on the phone and shows as Pending; it is verified when
 * it syncs (story S-07). The club sees verified check-ins live on its own phone.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreAttendanceRepository(
    private val events: EventStore,
    private val bookings: FirestoreBookingRepository,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    /** Demo-only check-ins shown alongside real ones, so the club screens look like the Figma. */
    private val demoCheckIns: Map<String, List<Attendee>> = SampleData.otherCheckIns,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : AttendanceRepository {

    override suspend fun checkInWithQr(qrText: String): CheckInResult {
        val scanned = CheckInCodes.parse(qrText) ?: return CheckInResult.NotACheckInCode
        val event = events.snapshot().firstOrNull { it.id == scanned.eventId } ?: return CheckInResult.InvalidCode
        AttendanceRules.precheck(event, bookings.bookingFor(event.id), scanned.slot, now())?.let { return it }
        return submit(event, scanned.slot, scanned.code)
    }

    override suspend fun checkInWithCode(eventId: String, code: String): CheckInResult {
        val event = events.snapshot().firstOrNull { it.id == eventId } ?: return CheckInResult.InvalidCode
        val typed = code.trim().uppercase()
        if (typed.length != CODE_LENGTH) return CheckInResult.InvalidCode
        AttendanceRules.precheck(event, bookings.bookingFor(eventId), null, now())?.let { return it }
        // A typed code has no slot: send the current one, and the server also accepts the previous code
        return submit(event, CheckInCodes.slotAt(now()), typed)
    }

    private suspend fun submit(event: Event, slot: Long, code: String): CheckInResult {
        val task = bookings.recordCheckIn(event.id, slot, code) ?: return CheckInResult.NotBooked
        // Online the server answers within a second or two; no answer means the phone is offline
        val answer = withTimeoutOrNull(SERVER_WAIT_MS) { runCatching { task.await() } }
        return when {
            answer == null -> CheckInResult.SavedOffline(event.title, event.cpdPoints)
            answer.isSuccess -> CheckInResult.Success(event.title, event.cpdPoints)
            else -> CheckInResult.InvalidCode
        }
    }

    /** Students checked in to one of the club's events, verified by the server, updated live (C-06). */
    override fun attendees(eventId: String): Flow<List<Attendee>> = auth.signedInUser().flatMapLatest { uid ->
        if (uid == null) flowOf(emptyList()) else callbackFlow {
            val registration = db.collection(BookingDocs.COLLECTION)
                .whereEqualTo(BookingDocs.EVENT_ID, eventId)
                .addSnapshotListener { snap, error ->
                    trySend(if (error != null || snap == null) emptyList() else snap.documents.mapNotNull { BookingDocs.attendee(it.data) })
                }
            awaitClose { registration.remove() }
        }
    }.map { real -> (demoCheckIns[eventId].orEmpty() + real).sortedBy { it.checkedInAt } }

    private companion object {
        const val CODE_LENGTH = 6
        const val SERVER_WAIT_MS = 6_000L
    }
}
