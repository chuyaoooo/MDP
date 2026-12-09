package com.example.campuspass.data.repository

import com.example.campuspass.data.model.CheckInResult
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime

/** A student who has checked in, as the club sees it. */
data class Attendee(val name: String, val checkedInAt: LocalDateTime)

/** Records that a student attended an event (R3). */
interface AttendanceRepository {
    /** Check in with a scanned QR code. */
    suspend fun checkInWithQr(qrText: String): CheckInResult

    /** Check in by typing the 6-character code shown under the club's QR code. */
    suspend fun checkInWithCode(eventId: String, code: String): CheckInResult

    /** Students checked in to an event, updated live for the club (story C-06). */
    fun attendees(eventId: String): Flow<List<Attendee>>
}
