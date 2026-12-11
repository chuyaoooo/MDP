package com.example.campuspass.data.remote

import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.PointsStatus
import com.example.campuspass.data.repository.Attendee
import java.time.LocalDateTime
import kotlin.math.abs

/**
 * How a [Booking] is stored in the Firestore `bookings` collection, plus the pure logic around it.
 * Free of Firebase classes so it is unit tested.
 *
 * Each student has at most one document per event, with the id "<uid>_<eventId>". That makes a
 * double booking of the same event impossible on the server, and rebooking reuses the document.
 */
object BookingDocs {
    const val COLLECTION = "bookings"
    const val UID = "uid"
    const val STATUS = "status"
    const val ATTENDED_AT = "attendedAt"
    const val POINTS_STATUS = "pointsStatus"
    const val EVENT_ID = "eventId"
    const val CHECK_IN_SLOT = "checkInSlot"
    const val CHECK_IN_CODE = "checkInCode"
    const val STUDENT_NAME = "studentName"
    const val STUDENT_ID = "studentId"

    fun id(uid: String, eventId: String): String = "${uid}_$eventId"

    /** Short code shown to the student, the same every time they book this event. */
    fun reference(uid: String, eventId: String): String = "SCPD-${abs(id(uid, eventId).hashCode()) % 9000 + 1000}"

    /** [studentName] and [studentId] let the club see who booked and checked in (story C-06). */
    fun toMap(b: Booking, uid: String, studentName: String = "", studentId: String = ""): Map<String, Any?> = mapOf(
        UID to uid,
        STUDENT_NAME to studentName,
        STUDENT_ID to studentId,
        EVENT_ID to b.eventId,
        "reference" to b.reference,
        "bookedAt" to b.bookedAt.toString(),
        STATUS to b.status.name,
        POINTS_STATUS to b.pointsStatus.name,
        "invalidReason" to b.invalidReason,
        ATTENDED_AT to b.attendedAt?.toString()
    )

    fun fromMap(d: Map<String, Any?>?, pending: Boolean = false): Booking? {
        if (d == null) return null
        val eventId = d[EVENT_ID] as? String ?: return null
        val status = (d[STATUS] as? String)?.let { s -> BookingStatus.entries.firstOrNull { it.name == s.uppercase() } } ?: return null
        return Booking(
            reference = d["reference"] as? String ?: return null,
            eventId = eventId,
            bookedAt = time(d["bookedAt"]) ?: return null,
            status = status,
            // A check-in still on the phone has not been verified, so its points are Pending (S-07, S-09)
            pointsStatus = if (pending && status == BookingStatus.ATTENDED) PointsStatus.PENDING
            else (d[POINTS_STATUS] as? String)?.let { s -> PointsStatus.entries.firstOrNull { it.name == s.uppercase() } }
                ?: PointsStatus.CREDITED,
            invalidReason = (d["invalidReason"] as? String)?.takeIf { it.isNotBlank() },
            attendedAt = time(d[ATTENDED_AT]),
            syncPending = pending
        )
    }

    /**
     * A checked-in student as the club sees them (story C-06), or null if this booking has no check-in.
     * Records the s-CPD office invalidated show as system-invalid with the office's reason.
     */
    fun attendee(d: Map<String, Any?>?): Attendee? {
        val booking = fromMap(d) ?: return null
        if (booking.status != BookingStatus.ATTENDED) return null
        return Attendee(
            name = (d?.get(STUDENT_NAME) as? String)?.takeIf { it.isNotBlank() } ?: "Student",
            checkedInAt = booking.attendedAt ?: booking.bookedAt,
            studentId = (d?.get(STUDENT_ID) as? String).orEmpty(),
            bookingReference = booking.reference,
            invalidReason = if (booking.pointsStatus == PointsStatus.INVALIDATED) booking.invalidReason ?: "Invalidated by the s-CPD office" else null
        )
    }

    /** Readable name from a university email when the record has no name: "alex.morgan@…" → "Alex Morgan". */
    fun nameFromEmail(email: String): String =
        email.substringBefore('@').split('.', '_', '-').filter { it.isNotBlank() }
            .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }

    /**
     * Fills in what is stored on the event rather than the booking: a waitlisted student who has
     * been offered a place shows as OFFERED, and everyone else gets their place in the queue.
     */
    fun withQueueInfo(bookings: List<Booking>, events: List<Event>, uid: String): List<Booking> = bookings.map { b ->
        if (b.status != BookingStatus.WAITLISTED) return@map b
        val event = events.firstOrNull { it.id == b.eventId } ?: return@map b
        when {
            uid in event.offers -> b.copy(status = BookingStatus.OFFERED, waitlistPosition = null)
            uid in event.waitlist -> {
                // Students queued before the app kept names (the demo numbers) are ahead of everyone in the list
                val ahead = (event.waitlistCount - event.waitlist.size).coerceAtLeast(0)
                b.copy(waitlistPosition = ahead + event.waitlist.indexOf(uid) + 1)
            }
            else -> b
        }
    }

    /**
     * Adds bookings the server refused after they were made offline. A refused booking is shown
     * until the student books that event again successfully.
     */
    fun withRejected(stored: List<Booking>, rejected: List<Booking>): List<Booking> {
        val stillRejected = rejected.filter { r -> stored.none { it.reference == r.reference && it.status != BookingStatus.CANCELLED } }
        val rejectedRefs = stillRejected.map { it.reference }.toSet()
        return stored.filterNot { it.reference in rejectedRefs } + stillRejected
    }

    private fun time(v: Any?): LocalDateTime? = (v as? String)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
}
