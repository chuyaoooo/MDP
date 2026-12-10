package com.example.campuspass.data.repository

import com.example.campuspass.data.model.Booking

/** The parts of the booking store the check-in code needs. */
interface BookingStore : BookingRepository {
    /** The student's bookings loaded so far. */
    fun snapshot(): List<Booking>

    /** Marks the student's active booking for [eventId] as attended after a valid check-in. */
    fun markAttended(eventId: String)
}
