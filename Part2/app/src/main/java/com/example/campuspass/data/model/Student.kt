package com.example.campuspass.data.model

/** The signed-in student's profile. */
data class Student(
    val uid: String,
    val name: String,
    val studentId: String,
    val email: String,
    val course: String,
    val yearOfStudy: Int,
    val school: String,
    val academicYear: String,
    /** s-CPD points the student aims to earn this academic year. */
    val annualTarget: Int = 100
)

/**
 * Points are only earned for events the student attended (R5), and only count once
 * the attendance is verified (credited). Pending and invalidated records add nothing.
 */
object PointsRules {
    fun earnedPoints(bookings: List<Booking>, events: List<Event>): Int =
        pointsWith(PointsStatus.CREDITED, bookings, events)

    /** Points waiting for an offline check-in to sync and be verified. */
    fun pendingPoints(bookings: List<Booking>, events: List<Event>): Int =
        pointsWith(PointsStatus.PENDING, bookings, events)

    private fun pointsWith(status: PointsStatus, bookings: List<Booking>, events: List<Event>): Int =
        bookings
            .filter { it.status == BookingStatus.ATTENDED && it.pointsStatus == status }
            .sumOf { b -> events.firstOrNull { it.id == b.eventId }?.cpdPoints ?: 0 }
}
