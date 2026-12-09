package com.example.campuspass.data.repository

import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.BookingResult
import com.example.campuspass.data.model.CancelResult
import kotlinx.coroutines.flow.Flow

/** The signed-in student's bookings. */
interface BookingRepository {
    /** Every booking the student has made, including attended and cancelled ones. */
    fun bookings(): Flow<List<Booking>>

    /** Tries to book [eventId], applying the capacity and clash rules. */
    suspend fun book(eventId: String): BookingResult

    /** Joins the waitlist of a full event (story S-04). */
    suspend fun joinWaitlist(eventId: String): BookingResult

    /** Leaves the waitlist, or declines an offered place. */
    suspend fun leaveWaitlist(reference: String)

    /** Takes an offered place, if it is still free and does not clash. */
    suspend fun acceptOffer(reference: String): BookingResult

    /** Cancels an active booking and frees the place, if the event is at least 2 days away. */
    suspend fun cancel(reference: String): CancelResult
}
