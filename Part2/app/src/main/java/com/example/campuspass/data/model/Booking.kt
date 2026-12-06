package com.example.campuspass.data.model

import java.time.LocalDateTime

enum class BookingStatus {
    /** Place reserved, event not attended yet. */
    BOOKED,
    /** Student checked in at the event and earned the points. */
    ATTENDED,
    /** Student cancelled; the place went back to the pool. */
    CANCELLED
}

/** What happened to the points of an attended event (stories S-09 and S-10). */
enum class PointsStatus {
    /** Checked in offline; waiting for the record to sync and be verified. */
    PENDING,
    /** Verified: the points count towards the student's total. */
    CREDITED,
    /** The s-CPD office found the record invalid and removed the points. */
    INVALIDATED
}

/** A student's place at an event. [reference] is the code shown to the student, e.g. SCPD-1027. */
data class Booking(
    val reference: String,
    val eventId: String,
    val bookedAt: LocalDateTime,
    val status: BookingStatus = BookingStatus.BOOKED,
    /** Only meaningful once [status] is ATTENDED. */
    val pointsStatus: PointsStatus = PointsStatus.CREDITED,
    /** Reason given by the s-CPD office when points are removed. */
    val invalidReason: String? = null
)
