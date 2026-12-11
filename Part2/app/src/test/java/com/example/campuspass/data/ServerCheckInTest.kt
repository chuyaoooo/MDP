package com.example.campuspass.data

import com.example.campuspass.data.model.AttendanceRules
import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.CheckInCodes
import com.example.campuspass.data.model.CheckInResult
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.model.PointsStatus
import com.example.campuspass.data.remote.BookingDocs
import com.example.campuspass.data.remote.EventKeys
import com.example.campuspass.ui.club.event.ClubEventViewModel
import com.example.campuspass.ui.student.checkin.CheckInViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

/**
 * The pieces of server-side check-in that can run without Firebase: the codes the club uploads,
 * the phone's own checks before sending, and how verified check-ins reach the club.
 */
class ServerCheckInTest {

    private val zone = ZoneOffset.UTC
    private val start = LocalDateTime.of(2026, 12, 11, 14, 0)
    private val now = start.plusMinutes(5)
    private val event = Event(
        id = "study-skills", title = "Study Skills Clinic", category = EventCategory.SKILLS,
        start = start, end = start.plusHours(2), cpdPoints = 5, capacity = 30, bookedCount = 1,
        location = "Library", organiser = "Academic Skills Club", description = "",
        checkInSecret = "secret-xyz", clubId = "skills", attendance = AttendanceState.OPEN
    )
    private val booked = Booking("SCPD-1004", "study-skills", start.minusDays(1), BookingStatus.BOOKED)

    @Test
    fun uploadedCodes_matchWhatTheClubScreenShows() {
        val slot = CheckInCodes.slotAt(now)
        val codes = EventKeys.codes(event.checkInSecret, event.id, slot - 1, slot + 5)
        assertEquals(7, codes.size)
        // The code on the club's live screen is exactly the one the server will compare with
        assertEquals(ClubEventViewModel.liveCode(event, now).code, codes[slot.toString()])
    }

    @Test
    fun closingAttendance_keepsOnlyCodesAlreadyShown() {
        val codes = EventKeys.codes("s", "e", 100, 110)
        val closed = EventKeys.afterClosing(codes, nowSlot = 104)
        assertEquals((100L..104L).map { it.toString() }.toSet(), closed.keys)
    }

    @Test
    fun phoneChecks_beforeSending() {
        val slot = CheckInCodes.slotAt(now, zone)
        assertNull(AttendanceRules.precheck(event, booked, slot, now, zone))
        assertNull(AttendanceRules.precheck(event, booked, null, now, zone))
        assertEquals(CheckInResult.Expired, AttendanceRules.precheck(event, booked, slot - 3, now, zone))
        assertEquals(CheckInResult.NotBooked, AttendanceRules.precheck(event, null, slot, now, zone))
        assertEquals(CheckInResult.AlreadyCheckedIn, AttendanceRules.precheck(event, booked.copy(status = BookingStatus.ATTENDED), slot, now, zone))
        assertEquals(CheckInResult.NotOpen, AttendanceRules.precheck(event.copy(attendance = AttendanceState.CLOSED), booked, slot, now, zone))
        assertEquals(CheckInResult.Ended, AttendanceRules.precheck(event, booked, null, event.end.plusMinutes(1), zone))
    }

    @Test
    fun checkInStillOnThePhone_hasPendingPoints() {
        val attended = booked.copy(status = BookingStatus.ATTENDED, attendedAt = now)
        val map = BookingDocs.toMap(attended, "alex")
        assertEquals(PointsStatus.PENDING, BookingDocs.fromMap(map, pending = true)!!.pointsStatus)
        assertEquals(PointsStatus.CREDITED, BookingDocs.fromMap(map, pending = false)!!.pointsStatus)
        assertTrue(CheckInViewModel.messageFor(CheckInResult.SavedOffline("Study Skills Clinic", 5)).body.contains("Pending"))
    }

    @Test
    fun clubSeesVerifiedCheckIns_withNameIdAndInvalidRecords() {
        val attended = booked.copy(status = BookingStatus.ATTENDED, attendedAt = now)
        val aisha = BookingDocs.attendee(BookingDocs.toMap(attended, "u1", "Aisha Rahman", "2401842"))!!
        assertEquals("Aisha Rahman", aisha.name)
        assertEquals("2401842", aisha.studentId)
        assertEquals(now, aisha.checkedInAt)
        assertNull(aisha.invalidReason)

        val removed = attended.copy(pointsStatus = PointsStatus.INVALIDATED, invalidReason = "Left after 10 minutes")
        assertEquals("Left after 10 minutes", BookingDocs.attendee(BookingDocs.toMap(removed, "u2", "Ben Lee"))!!.invalidReason)
        // Booked but not checked in: not on the attendance list
        assertNull(BookingDocs.attendee(BookingDocs.toMap(booked, "u3", "Chen Wong")))
        assertEquals("Alex Morgan", BookingDocs.nameFromEmail("alex.morgan@nottingham.edu.my"))
    }
}
