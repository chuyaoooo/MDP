package com.example.campuspass.data

import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.CheckInResult
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.model.PointsRules
import com.example.campuspass.data.repository.InMemoryAttendanceRepository
import com.example.campuspass.data.repository.InMemoryBookingRepository
import com.example.campuspass.data.repository.InMemoryEventRepository
import com.example.campuspass.ui.club.event.ClubEventViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

/**
 * The full check-in path: the code shown on the club's screen is entered or scanned by a booked
 * student at the right time, and the student is marked as attended with the points credited.
 */
class CheckInEndToEndTest {

    private val start = LocalDateTime.of(2026, 12, 9, 14, 0)
    private val now = start.plusMinutes(5)
    private val event = Event(
        id = "study-skills", title = "Study Skills Clinic", category = EventCategory.SKILLS,
        start = start, end = start.plusHours(2), cpdPoints = 5, capacity = 30, bookedCount = 1,
        location = "Library", organiser = "Academic Skills Club", description = "",
        checkInSecret = "secret-xyz", clubId = "skills", attendance = AttendanceState.OPEN
    )

    private fun setUp(): Triple<InMemoryEventRepository, InMemoryBookingRepository, InMemoryAttendanceRepository> {
        val events = InMemoryEventRepository(listOf(event))
        val bookings = InMemoryBookingRepository(
            events,
            seed = listOf(Booking("SCPD-1004", "study-skills", start.minusDays(1), BookingStatus.BOOKED)),
            now = { now }
        )
        return Triple(events, bookings, InMemoryAttendanceRepository(events, bookings, others = emptyMap(), now = { now }))
    }

    @Test
    fun typingTheCodeFromTheClubScreen_checksIn_andCreditsPoints() = runBlocking {
        val (events, bookings, attendance) = setUp()
        val codeOnClubScreen = ClubEventViewModel.liveCode(event, now).code

        val result = attendance.checkInWithCode("study-skills", codeOnClubScreen)

        assertEquals(CheckInResult.Success("Study Skills Clinic", 5), result)
        val booking = bookings.bookings().first().single()
        assertEquals(BookingStatus.ATTENDED, booking.status)
        assertEquals(now, booking.attendedAt)
        assertEquals(5, PointsRules.earnedPoints(bookings.bookings().first(), events.snapshot()))
        // The club's live list now shows the student
        assertEquals(1, attendance.attendees("study-skills").first().size)
    }

    @Test
    fun scanningTheQrFromTheClubScreen_checksIn() = runBlocking {
        val (_, _, attendance) = setUp()
        val qrOnClubScreen = ClubEventViewModel.liveCode(event, now).qrText
        assertEquals(CheckInResult.Success("Study Skills Clinic", 5), attendance.checkInWithQr(qrOnClubScreen))
    }

    @Test
    fun sameCodeTwice_onlyCountsOnce() = runBlocking {
        val (_, _, attendance) = setUp()
        val code = ClubEventViewModel.liveCode(event, now).code
        attendance.checkInWithCode("study-skills", code)
        assertEquals(CheckInResult.AlreadyCheckedIn, attendance.checkInWithCode("study-skills", code))
    }
}
