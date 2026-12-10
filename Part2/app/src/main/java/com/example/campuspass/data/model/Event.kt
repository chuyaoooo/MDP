package com.example.campuspass.data.model

import java.time.LocalDateTime

/** Type of activity, used by the marketplace filter chips. */
enum class EventCategory(val label: String) {
    CAREERS("Careers"),
    SKILLS("Skills"),
    COMMUNITY("Community"),
    CREATIVE("Creative arts")
}

/** Where an event is in the approval workflow (R1, stories C-03 and A-01). */
enum class EventStatus(val label: String) {
    /** Saved by the club but not sent to the s-CPD office yet. */
    DRAFT("Draft"),
    PENDING("Pending approval"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    CANCELLED("Cancelled")
}

/** Whether the club is currently accepting check-ins (story C-05). */
enum class AttendanceState { NOT_STARTED, OPEN, CLOSED }

/** An s-CPD event created by a club. Students only see APPROVED ones. */
data class Event(
    val id: String,
    val title: String,
    val category: EventCategory,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val cpdPoints: Int,
    val capacity: Int,
    val bookedCount: Int,
    val location: String,
    val organiser: String,
    val description: String,
    /** Courses whose students earn s-CPD points here. Empty means every course qualifies. */
    val eligibleCourses: List<String> = emptyList(),
    /** Secret shared by the club's QR screen and the check-in check. Never shown to students. */
    val checkInSecret: String = "",
    /** How many students are queued for a place when the event is full. */
    val waitlistCount: Int = 0,
    /** The club that runs the event. */
    val clubId: String = "",
    val status: EventStatus = EventStatus.APPROVED,
    /** Set by the s-CPD office when a request is rejected. */
    val rejectionReason: String? = null,
    /** Students can only check in while the club has attendance open. */
    val attendance: AttendanceState = AttendanceState.NOT_STARTED,
    /** When and by whom the request was sent to the s-CPD office (club Figma 04). */
    val submittedAt: java.time.LocalDateTime? = null,
    val submittedBy: String? = null,
    /** s-CPD office member reviewing the request. */
    val approverName: String? = null,
    /** When the office approved it (club Figma 05). */
    val approvedAt: java.time.LocalDateTime? = null,
    /** Comment the office left when approving, shown in the club's audit log (club Figma 09). */
    val approvalNote: String? = null,
    /** Students queued for a place, first in line first (story S-04). Stored as user ids. */
    val waitlist: List<String> = emptyList(),
    /** Students who have been offered a freed place and not answered yet. Their places are held. */
    val offers: List<String> = emptyList()
) {
    val placesLeft: Int get() = (capacity - bookedCount).coerceAtLeast(0)
    val isFull: Boolean get() = placesLeft == 0
    val isOpenToAllCourses: Boolean get() = eligibleCourses.isEmpty()

    /** True if a student on [course] can earn points at this event. */
    fun qualifiesFor(course: String): Boolean = isOpenToAllCourses || course in eligibleCourses
}
