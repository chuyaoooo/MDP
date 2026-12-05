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

/** A student's place at an event. [reference] is the code shown to the student, e.g. SCPD-1027. */
data class Booking(
    val reference: String,
    val eventId: String,
    val bookedAt: LocalDateTime,
    val status: BookingStatus = BookingStatus.BOOKED
)
