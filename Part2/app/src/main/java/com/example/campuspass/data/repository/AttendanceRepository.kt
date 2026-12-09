package com.example.campuspass.data.repository

import com.example.campuspass.data.model.CheckInResult
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime

/** A student who has checked in, as the club sees it (club Figma 06). */
data class Attendee(
    val name: String,
    val checkedInAt: LocalDateTime,
    val studentId: String = "",
    val bookingReference: String = "",
    /** True while an offline check-in is waiting to sync and be validated by the server (R4). */
    val offlinePending: Boolean = false,
    /** Set when the server rejected the record (for example a bad venue signature). No points are earned. */
    val invalidReason: String? = null
) {
    val isSystemInvalid: Boolean get() = invalidReason != null
}

/** Records that a student attended an event (R3). */
interface AttendanceRepository {
    /** Check in with a scanned QR code. */
    suspend fun checkInWithQr(qrText: String): CheckInResult

    /** Check in by typing the 6-character code shown under the club's QR code. */
    suspend fun checkInWithCode(eventId: String, code: String): CheckInResult

    /** Students checked in to an event, updated live for the club (story C-06). */
    fun attendees(eventId: String): Flow<List<Attendee>>
}
