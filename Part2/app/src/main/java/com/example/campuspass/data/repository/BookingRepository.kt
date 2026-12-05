package com.example.campuspass.data.repository

import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.BookingResult
import kotlinx.coroutines.flow.Flow

/** The signed-in student's bookings. */
interface BookingRepository {
    /** Every booking the student has made, including attended and cancelled ones. */
    fun bookings(): Flow<List<Booking>>

    /** Tries to book [eventId], applying the capacity and clash rules. */
    suspend fun book(eventId: String): BookingResult

    /** Cancels an active booking and frees the place. */
    suspend fun cancel(reference: String)
}
