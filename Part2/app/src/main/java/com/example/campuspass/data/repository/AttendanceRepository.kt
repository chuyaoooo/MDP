package com.example.campuspass.data.repository

import com.example.campuspass.data.model.CheckInResult

/** Records that a student attended an event (R3). */
interface AttendanceRepository {
    /** Check in with a scanned QR code. */
    suspend fun checkInWithQr(qrText: String): CheckInResult

    /** Check in by typing the 6-character code shown under the club's QR code. */
    suspend fun checkInWithCode(eventId: String, code: String): CheckInResult
}
