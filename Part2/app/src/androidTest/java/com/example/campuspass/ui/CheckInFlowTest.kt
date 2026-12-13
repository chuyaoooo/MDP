package com.example.campuspass.ui

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.repository.InMemoryAttendanceRepository
import com.example.campuspass.data.repository.InMemoryBookingRepository
import com.example.campuspass.data.repository.InMemoryEventRepository
import com.example.campuspass.ui.club.event.ClubEventViewModel
import com.example.campuspass.ui.student.checkin.CheckInScreen
import com.example.campuspass.ui.student.checkin.CheckInViewModel
import com.example.campuspass.ui.theme.CampusPassTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/**
 * Integration UI test for check-in (stories S-05, S-06): a student types the code from the club's
 * screen into the check-in screen. Uses the real ViewModel and the in-memory check-in, which
 * verifies codes the same way the server does. The camera is not used.
 */
@RunWith(AndroidJUnit4::class)
class CheckInFlowTest {

    @get:Rule
    val rule = createComposeRule()

    private val start = LocalDateTime.now().minusMinutes(10)
    private val event = Event(
        id = "study-skills", title = "Study Skills Clinic", category = EventCategory.SKILLS,
        start = start, end = start.plusMinutes(90), cpdPoints = 5, capacity = 30, bookedCount = 1,
        location = "Library", organiser = "Academic Skills Club", description = "",
        checkInSecret = "ui-test-secret", clubId = "skills", attendance = AttendanceState.OPEN
    )

    private fun openCheckIn(): InMemoryBookingRepository {
        val events = InMemoryEventRepository(listOf(event))
        val bookings = InMemoryBookingRepository(events, seed = listOf(Booking("SCPD-1004", event.id, start.minusDays(1))))
        val vm = CheckInViewModel(events, bookings, InMemoryAttendanceRepository(events, bookings, others = emptyMap()))
        rule.setContent {
            val state by vm.uiState.collectAsState()
            CampusPassTheme {
                CheckInScreen(
                    state = state,
                    cameraAllowed = false,
                    onAllowCamera = {},
                    onQrScanned = vm::onQrScanned,
                    onOpenManualEntry = vm::onOpenManualEntry,
                    onDismissManualEntry = vm::onDismissManualEntry,
                    onManualCodeChange = vm::onManualCodeChange,
                    onSubmitManualCode = vm::onSubmitManualCode,
                    onDismissMessage = vm::onDismissMessage
                )
            }
        }
        return bookings
    }

    private fun typeCode(code: String) {
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Enter check-in code manually").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Enter check-in code manually").performScrollTo().performClick()
        rule.onNode(hasSetTextAction()).performTextInput(code)
        rule.onNode(hasSetTextAction()).performImeAction()
    }

    private fun waitForText(text: String) =
        rule.waitUntil(5_000) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun codeFromTheClubScreen_checksTheStudentIn() {
        val bookings = openCheckIn()
        // The same code the club's live attendance screen shows right now
        typeCode(ClubEventViewModel.liveCode(event, LocalDateTime.now()).code)
        waitForText("You're checked in")
        assertEquals(BookingStatus.ATTENDED, bookings.snapshot().single().status)
    }

    @Test
    fun madeUpCode_isRejectedAndNothingIsRecorded() {
        val bookings = openCheckIn()
        typeCode("ABCDEF")
        waitForText("Code not valid")
        assertEquals(BookingStatus.BOOKED, bookings.snapshot().single().status)
    }
}
