package com.example.campuspass.ui.club

import com.example.campuspass.data.model.CheckInCodes
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.ui.club.event.ClubEventViewModel
import com.example.campuspass.ui.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ExpandedQrTest {

    private val start = LocalDateTime.of(2026, 10, 27, 14, 0)
    private val event = Event(
        id = "walk", title = "Campus Photo Walk", category = EventCategory.CREATIVE,
        start = start, end = start.plusMinutes(90), cpdPoints = 10, capacity = 30, bookedCount = 30,
        location = "Student Hub · Room 2.14", organiser = "Photography Club", description = "", checkInSecret = "s", clubId = "photo"
    )

    @Test
    fun countdown_isFormattedLikeFigma() {
        assertEquals("00:08", ClubEventViewModel.countdown(8))
        assertEquals("00:10", ClubEventViewModel.countdown(10))
    }

    @Test
    fun expandedQr_staysInsideOneSlotAndIsScannable() {
        for (second in 0L until 30L) {
            val live = ClubEventViewModel.liveCode(event, start.plusSeconds(second))
            assertTrue(live.secondsLeft in 1..CheckInCodes.SLOT_SECONDS)
            val scanned = CheckInCodes.parse(live.qrText)
            assertNotNull(scanned)
            assertEquals("walk", scanned!!.eventId)
            assertEquals(live.code, scanned.code)
        }
    }

    @Test
    fun expandedQr_keepsTheAttendanceTabSelected() {
        assertEquals("club/live/walk/qr", Routes.clubLiveQr("walk"))
        assertEquals(Routes.CLUB_ATTENDANCE, Routes.clubTabFor(Routes.CLUB_LIVE_QR))
    }
}
