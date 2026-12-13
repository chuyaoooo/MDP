package com.example.campuspass.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.repository.InMemoryBookingRepository
import com.example.campuspass.data.repository.InMemoryEventRepository
import com.example.campuspass.ui.student.eventdetails.EventDetailsRoute
import com.example.campuspass.ui.student.eventdetails.EventDetailsViewModel
import com.example.campuspass.ui.theme.CampusPassTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/**
 * Integration UI tests for booking (stories S-03 and S-04): the event details screen with its real
 * ViewModel and the in-memory booking store, which applies the same rules as the server.
 */
@RunWith(AndroidJUnit4::class)
class BookingFlowTest {

    @get:Rule
    val rule = createComposeRule()

    private val start = LocalDateTime.now().plusDays(5).withHour(14).withMinute(0).withSecond(0).withNano(0)

    private fun event(id: String, title: String, startAt: LocalDateTime = start, capacity: Int = 30, booked: Int = 0) = Event(
        id = id, title = title, category = EventCategory.SKILLS,
        start = startAt, end = startAt.plusMinutes(90), cpdPoints = 10, capacity = capacity, bookedCount = booked,
        location = "Library · Room 3", organiser = "Academic Skills Club", description = "A test event.", clubId = "skills"
    )

    private fun open(eventId: String, events: List<Event>, seed: List<Booking> = emptyList(), onBooked: (String) -> Unit = {}): InMemoryBookingRepository {
        val eventRepo = InMemoryEventRepository(events)
        val bookings = InMemoryBookingRepository(eventRepo, seed = seed)
        val vm = EventDetailsViewModel(SavedStateHandle(mapOf(EventDetailsViewModel.ARG_EVENT_ID to eventId)), eventRepo, bookings)
        rule.setContent {
            CampusPassTheme { EventDetailsRoute(onBack = {}, onBooked = onBooked, onViewEvent = {}, viewModel = vm) }
        }
        return bookings
    }

    private fun waitForText(text: String) =
        rule.waitUntil(5_000) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun bookingAFreePlace_opensTheConfirmation() {
        var confirmed: String? = null
        val bookings = open("free", listOf(event("free", "Study Skills Clinic")), onBooked = { confirmed = it })
        waitForText("Book event")
        rule.onNodeWithText("Book event").performScrollTo().performClick()
        rule.waitUntil(5_000) { confirmed != null }
        assertEquals(confirmed, bookings.snapshot().single().reference)
    }

    @Test
    fun clashingEvent_isBlockedAndTheClashIsNamed() {
        val held = event("held", "Career Ready Workshop")
        val clashing = event("clash", "Leadership Lab", startAt = start.plusMinutes(30))
        open("clash", listOf(held, clashing), seed = listOf(Booking("SCPD-1100", "held", LocalDateTime.now())))
        waitForText("time clash")
        rule.onNodeWithText("Booking unavailable: time clash").performScrollTo().performClick()
        rule.onNodeWithText("Booking blocked").assertExists()
        rule.onNodeWithText("Career Ready Workshop").assertExists()
    }

    @Test
    fun fullEvent_offersTheWaitlistAndShowsThePosition() {
        val bookings = open("full", listOf(event("full", "Data Visualisation Bootcamp", capacity = 25, booked = 25)))
        waitForText("Join waitlist")
        rule.onNodeWithText("Join waitlist").performScrollTo().performClick()
        waitForText("You're on the waitlist")
        rule.onNodeWithText("You're on the waitlist · position 1").assertExists()
        assertTrue(bookings.snapshot().single().waitlistPosition == 1)
    }
}
