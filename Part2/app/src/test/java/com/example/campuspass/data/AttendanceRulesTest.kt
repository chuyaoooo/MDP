package com.example.campuspass.data

import com.example.campuspass.data.model.AttendanceRules
import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.CheckInCodes
import com.example.campuspass.data.model.CheckInResult
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Covers the cheating cases from the Part 1 attendance security analysis. */
class AttendanceRulesTest {

    private val zone = ZoneOffset.UTC
    private val start = LocalDateTime.of(2026, 12, 10, 14, 0)
    private val event = Event(
        id = "workshop", title = "Career Ready Workshop", category = EventCategory.CAREERS,
        start = start, end = start.plusMinutes(90), cpdPoints = 10, capacity = 30, bookedCount = 1,
        location = "Room", organiser = "Club", description = "", checkInSecret = "secret-1",
        attendance = AttendanceState.OPEN
    )
    private val booked = Booking("SCPD-1027", "workshop", start.minusDays(2), BookingStatus.BOOKED)
    private val during = start.plusMinutes(10)

    private fun codeAt(time: LocalDateTime, secret: String = "secret-1", eventId: String = "workshop"): Pair<Long, String> {
        val slot = CheckInCodes.slotAt(time, zone)
        return slot to CheckInCodes.code(secret, eventId, slot)
    }

    private fun check(slot: Long, code: String, booking: Booking? = booked, now: LocalDateTime = during) =
        AttendanceRules.validate(event, booking, slot, code, now, zone)

    @Test
    fun liveCode_duringEvent_checksIn() {
        val (slot, code) = codeAt(during)
        assertEquals(CheckInResult.Success("Career Ready Workshop", 10), check(slot, code))
    }

    @Test
    fun codeThatJustChanged_isAcceptedForTwoSeconds() {
        // "during" is exactly at the start of a 10-second slot, so the previous code is still fine
        val (slot, code) = codeAt(during.minusSeconds(10))
        assertTrue(check(slot, code) is CheckInResult.Success)
    }

    @Test
    fun codeOlderThan10Seconds_isExpired() {
        // Scanned 5 seconds into a new slot with the previous slot's code: older than 10 seconds
        val now = during.plusSeconds(5)
        val (slot, code) = codeAt(during.minusSeconds(10))
        assertEquals(CheckInResult.Expired, check(slot, code, now = now))
    }

    @Test
    fun codesRotateEvery10Seconds() {
        assertEquals(10L, CheckInCodes.SLOT_SECONDS)
        assertNotEquals(codeAt(during).second, codeAt(during.plusSeconds(10)).second)
    }

    @Test
    fun screenshotFromTwoMinutesAgo_isExpired() {
        val (slot, code) = codeAt(during.minusMinutes(2))
        assertEquals(CheckInResult.Expired, check(slot, code))
    }

    @Test
    fun codeFromTheFuture_isRejected() {
        val (slot, code) = codeAt(during.plusMinutes(5))
        assertEquals(CheckInResult.Expired, check(slot, code))
    }

    @Test
    fun madeUpCode_isInvalid() {
        val (slot, _) = codeAt(during)
        assertEquals(CheckInResult.InvalidCode, check(slot, "ABC123"))
    }

    @Test
    fun codeForAnotherEvent_isInvalid() {
        val (slot, code) = codeAt(during, eventId = "other-event")
        assertEquals(CheckInResult.InvalidCode, check(slot, code))
    }

    @Test
    fun studentWithoutBooking_cannotCheckIn() {
        val (slot, code) = codeAt(during)
        assertEquals(CheckInResult.NotBooked, check(slot, code, booking = null))
    }

    @Test
    fun checkingInTwice_isRejected() {
        val (slot, code) = codeAt(during)
        assertEquals(CheckInResult.AlreadyCheckedIn, check(slot, code, booking = booked.copy(status = BookingStatus.ATTENDED)))
    }

    @Test
    fun beforeCheckInOpens_isTooEarly() {
        val early = start.minusMinutes(30)
        val (slot, code) = codeAt(early)
        assertEquals(CheckInResult.TooEarly(start.minusMinutes(15)), check(slot, code, now = early))
    }

    @Test
    fun afterTheEvent_isClosed() {
        val late = start.plusHours(3)
        val (slot, code) = codeAt(late)
        assertEquals(CheckInResult.Ended, check(slot, code, now = late))
    }

    @Test
    fun beforeClubStartsAttendance_isNotOpen() {
        val (slot, code) = codeAt(during)
        assertEquals(CheckInResult.NotOpen, AttendanceRules.validate(event.copy(attendance = AttendanceState.NOT_STARTED), booked, slot, code, during, zone))
    }

    @Test
    fun afterClubClosesAttendance_checkInIsRejected() {
        val (slot, code) = codeAt(during)
        assertEquals(CheckInResult.NotOpen, AttendanceRules.validate(event.copy(attendance = AttendanceState.CLOSED), booked, slot, code, during, zone))
    }

    @Test
    fun clubCanStartAttendance_only15MinutesBeforeUntilTheEnd() {
        assertEquals(false, AttendanceRules.canStartAttendance(event, start.minusMinutes(30)))
        assertEquals(true, AttendanceRules.canStartAttendance(event, start.minusMinutes(15)))
        assertEquals(false, AttendanceRules.canStartAttendance(event, start.plusHours(2)))
    }

    @Test
    fun manualCode_matchesCurrentSlot() {
        val (_, code) = codeAt(during)
        assertTrue(AttendanceRules.validateManualCode(event, booked, code.lowercase(), during, zone) is CheckInResult.Success)
    }

    @Test
    fun qrPayload_roundTrips() {
        val slot = CheckInCodes.slotAt(during, zone)
        val parsed = CheckInCodes.parse(CheckInCodes.qrPayload("secret-1", "workshop", slot))!!
        assertEquals("workshop", parsed.eventId)
        assertEquals(slot, parsed.slot)
        assertEquals(6, parsed.code.length)
    }

    @Test
    fun randomQr_isNotACheckInCode() {
        assertNull(CheckInCodes.parse("https://example.com"))
    }

    @Test
    fun codesChangeEverySlot() {
        assertNotEquals(CheckInCodes.code("secret-1", "workshop", 100), CheckInCodes.code("secret-1", "workshop", 101))
    }
}
