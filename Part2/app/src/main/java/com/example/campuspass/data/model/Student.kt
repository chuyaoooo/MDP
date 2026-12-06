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

/** Points are only earned for events the student actually attended (R5). */
object PointsRules {
    fun earnedPoints(bookings: List<Booking>, events: List<Event>): Int =
        bookings
            .filter { it.status == BookingStatus.ATTENDED }
            .sumOf { b -> events.firstOrNull { it.id == b.eventId }?.cpdPoints ?: 0 }
}
