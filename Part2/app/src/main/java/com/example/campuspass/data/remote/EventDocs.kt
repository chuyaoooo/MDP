package com.example.campuspass.data.remote

import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.model.EventStatus
import java.time.LocalDateTime

/**
 * How an [Event] is stored in the Firestore `events` collection. Free of Firebase classes so it is
 * unit tested. Times are local date-times written as text ("2026-12-10T14:00"), so every phone shows
 * the same clock time whatever its time zone.
 *
 * The check-in secret is not stored here, because students can read events: it lives in
 * `eventKeys`, which only the event's club can read (see [EventKeys]).
 *
 * Reading is forgiving, because the s-CPD office edits these documents by hand in the console
 * (for example typing status "approved" or a number as text).
 */
object EventDocs {
    const val COLLECTION = "events"
    const val STATUS = "status"
    const val CLUB_ID = "clubId"
    const val ATTENDANCE = "attendance"
    const val BOOKED_COUNT = "bookedCount"
    const val WAITLIST_COUNT = "waitlistCount"
    const val WAITLIST = "waitlist"
    const val OFFERS = "offers"

    fun toMap(e: Event): Map<String, Any?> = mapOf(
        "title" to e.title,
        "category" to e.category.name,
        "start" to e.start.toString(),
        "end" to e.end.toString(),
        "cpdPoints" to e.cpdPoints,
        "capacity" to e.capacity,
        BOOKED_COUNT to e.bookedCount,
        "location" to e.location,
        "organiser" to e.organiser,
        "description" to e.description,
        "eligibleCourses" to e.eligibleCourses,
        WAITLIST_COUNT to e.waitlistCount,
        CLUB_ID to e.clubId,
        STATUS to e.status.name,
        "rejectionReason" to e.rejectionReason,
        ATTENDANCE to e.attendance.name,
        "submittedAt" to e.submittedAt?.toString(),
        "submittedBy" to e.submittedBy,
        "approverName" to e.approverName,
        "approvedAt" to e.approvedAt?.toString(),
        "approvalNote" to e.approvalNote,
        WAITLIST to e.waitlist,
        OFFERS to e.offers
    )

    /** The event in a document, or null if a required field is missing or unreadable. */
    fun fromMap(id: String, d: Map<String, Any?>?): Event? {
        if (d == null) return null
        return try {
            Event(
                id = id,
                title = text(d["title"]) ?: return null,
                category = enumOf<EventCategory>(d["category"]) ?: EventCategory.SKILLS,
                start = time(d["start"]) ?: return null,
                end = time(d["end"]) ?: return null,
                cpdPoints = number(d["cpdPoints"]),
                capacity = number(d["capacity"]),
                bookedCount = number(d[BOOKED_COUNT]),
                location = text(d["location"]).orEmpty(),
                organiser = text(d["organiser"]).orEmpty(),
                description = text(d["description"]).orEmpty(),
                eligibleCourses = strings(d["eligibleCourses"]),
                checkInSecret = text(d["checkInSecret"]).orEmpty(),
                waitlistCount = number(d[WAITLIST_COUNT]),
                clubId = text(d[CLUB_ID]).orEmpty(),
                status = enumOf<EventStatus>(d[STATUS]) ?: return null,
                rejectionReason = text(d["rejectionReason"]),
                attendance = enumOf<AttendanceState>(d[ATTENDANCE]) ?: AttendanceState.NOT_STARTED,
                submittedAt = time(d["submittedAt"]),
                submittedBy = text(d["submittedBy"]),
                approverName = text(d["approverName"]),
                approvedAt = time(d["approvedAt"]),
                approvalNote = text(d["approvalNote"]),
                waitlist = strings(d[WAITLIST]),
                offers = strings(d[OFFERS])
            )
        } catch (e: RuntimeException) {
            null
        }
    }

    private fun strings(v: Any?): List<String> = (v as? List<*>)?.mapNotNull { it as? String }.orEmpty()

    private fun text(v: Any?): String? = (v as? String)?.trim()?.takeIf { it.isNotEmpty() }

    private fun number(v: Any?): Int = when (v) {
        is Number -> v.toInt()
        is String -> v.trim().toIntOrNull() ?: 0
        else -> 0
    }

    private fun time(v: Any?): LocalDateTime? = text(v)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }

    private inline fun <reified T : Enum<T>> enumOf(v: Any?): T? {
        val name = text(v)?.uppercase()?.replace(' ', '_') ?: return null
        return enumValues<T>().firstOrNull { it.name == name }
    }
}
