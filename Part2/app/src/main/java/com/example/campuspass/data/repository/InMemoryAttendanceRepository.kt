package com.example.campuspass.data.repository

import com.example.campuspass.data.model.AttendanceRules
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.CheckInCodes
import com.example.campuspass.data.model.CheckInResult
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
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : AttendanceRepository {

    override suspend fun checkInWithQr(qrText: String): CheckInResult {
        val scanned = CheckInCodes.parse(qrText) ?: return CheckInResult.NotACheckInCode
        val event = events.snapshot().firstOrNull { it.id == scanned.eventId } ?: return CheckInResult.InvalidCode
        val result = AttendanceRules.validate(event, bookings.activeOrAttended(event.id), scanned.slot, scanned.code, now())
        if (result is CheckInResult.Success) bookings.markAttended(event.id)
        return result
    }

    /** With one demo student, the list is that student once they have checked in. */
    override fun attendees(eventId: String): Flow<List<Attendee>> =
        bookings.bookings().map { list ->
            list.filter { it.eventId == eventId && it.status == BookingStatus.ATTENDED }
                .map {
                    Attendee(
                        name = SampleData.student.name,
                        checkedInAt = it.attendedAt ?: it.bookedAt,
                        studentId = SampleData.student.studentId,
                        bookingReference = it.reference,
                        offlinePending = it.pointsStatus == com.example.campuspass.data.model.PointsStatus.PENDING
                    )
                }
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
