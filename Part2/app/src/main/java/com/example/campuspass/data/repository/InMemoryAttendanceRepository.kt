package com.example.campuspass.data.repository

import com.example.campuspass.data.model.AttendanceRules
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.CheckInCodes
import com.example.campuspass.data.model.CheckInResult
import com.example.campuspass.data.model.PointsStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDateTime

/**
 * Check-in for the demo: validates the code and marks the booking as attended.
 * TODO: the Firebase version also saves the check-in for syncing when offline (R4).
 */
class InMemoryAttendanceRepository(
    private val events: InMemoryEventRepository,
    private val bookings: InMemoryBookingRepository,
    /** Check-ins by other students, so the club screens have a realistic roster in the demo. */
    private val others: Map<String, List<Attendee>> = SampleData.otherCheckIns,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : AttendanceRepository {

    override suspend fun checkInWithQr(qrText: String): CheckInResult {
        val scanned = CheckInCodes.parse(qrText) ?: return CheckInResult.NotACheckInCode
        val event = events.snapshot().firstOrNull { it.id == scanned.eventId } ?: return CheckInResult.InvalidCode
        val result = AttendanceRules.validate(event, bookings.activeOrAttended(event.id), scanned.slot, scanned.code, now())
        if (result is CheckInResult.Success) bookings.markAttended(event.id)
        return result
    }

    /** The demo student once they have checked in, plus the other students' check-ins. */
    override fun attendees(eventId: String): Flow<List<Attendee>> =
        bookings.bookings().map { list ->
            val demoStudent = list.filter { it.eventId == eventId && it.status == BookingStatus.ATTENDED }
                .map {
                    Attendee(
                        name = SampleData.student.name,
                        checkedInAt = it.attendedAt ?: it.bookedAt,
                        studentId = SampleData.student.studentId,
                        bookingReference = it.reference,
                        offlinePending = it.pointsStatus == PointsStatus.PENDING,
                        invalidReason = if (it.pointsStatus == PointsStatus.INVALIDATED) it.invalidReason ?: "Rejected by the server" else null
                    )
                }
            (others[eventId].orEmpty() + demoStudent).sortedBy { it.checkedInAt }
        }

    override suspend fun checkInWithCode(eventId: String, code: String): CheckInResult {
        val event = events.snapshot().firstOrNull { it.id == eventId } ?: return CheckInResult.InvalidCode
        val result = AttendanceRules.validateManualCode(event, bookings.activeOrAttended(eventId), code.trim(), now())
        if (result is CheckInResult.Success) bookings.markAttended(eventId)
        return result
    }
}

/** The student's booking for an event that is booked or attended (ignores cancelled ones). */
private fun InMemoryBookingRepository.activeOrAttended(eventId: String) =
    snapshot().lastOrNull { it.eventId == eventId && it.status != BookingStatus.CANCELLED }
