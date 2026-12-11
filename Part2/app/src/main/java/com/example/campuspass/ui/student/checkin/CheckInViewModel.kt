package com.example.campuspass.ui.student.checkin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.AttendanceRules
import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.CheckInResult
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.repository.AttendanceRepository
import com.example.campuspass.data.repository.BookingRepository
import com.example.campuspass.data.repository.EventRepository
import com.example.campuspass.ui.common.EventFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/** The booked event the student is most likely checking in to. */
data class ExpectedEventUi(
    val eventId: String,
    val title: String,
    val detailsLine: String,
    val note: String,
    val isOpen: Boolean
)

/** Message shown after a check-in attempt. */
data class CheckInMessage(val title: String, val body: String, val isSuccess: Boolean)

data class CheckInUiState(
    val isLoading: Boolean = true,
    val expected: ExpectedEventUi? = null,
    val message: CheckInMessage? = null,
    val isChecking: Boolean = false,
    val isManualEntryOpen: Boolean = false,
    val manualCode: String = ""
)

private data class CheckInInputs(
    val message: CheckInMessage? = null,
    val isChecking: Boolean = false,
    val isManualEntryOpen: Boolean = false,
    val manualCode: String = ""
)

/** QR check-in (R3). Figma frame "12 QR check-in". */
class CheckInViewModel(
    events: EventRepository = AppContainer.eventRepository,
    bookings: BookingRepository = AppContainer.bookingRepository,
    private val attendance: AttendanceRepository = AppContainer.attendanceRepository,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : ViewModel() {

    private val inputs = MutableStateFlow(CheckInInputs())

    val uiState: StateFlow<CheckInUiState> =
        combine(events.approvedEvents(), bookings.bookings(), inputs) { allEvents, allBookings, input ->
            val bookedIds = allBookings.filter { it.status == BookingStatus.BOOKED }.map { it.eventId }
            val expected = expectedEvent(allEvents.filter { it.id in bookedIds }, now())
            CheckInUiState(
                isLoading = false,
                expected = expected?.let { toUi(it, now()) },
                message = input.message,
                isChecking = input.isChecking,
                isManualEntryOpen = input.isManualEntryOpen,
                manualCode = input.manualCode
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CheckInUiState())

    /** Called by the camera when it reads a QR code. Ignored while a check is running or a result is showing. */
    fun onQrScanned(text: String) {
        val current = inputs.value
        if (current.isChecking || current.message?.isSuccess == true) return
        attempt { attendance.checkInWithQr(text) }
    }

    fun onOpenManualEntry() { inputs.value = inputs.value.copy(isManualEntryOpen = true, manualCode = "") }

    fun onDismissManualEntry() { inputs.value = inputs.value.copy(isManualEntryOpen = false) }

    fun onManualCodeChange(value: String) {
        // Codes are 6 letters/numbers; keep input tidy
        inputs.value = inputs.value.copy(manualCode = value.filter { it.isLetterOrDigit() }.take(6).uppercase())
    }

    fun onSubmitManualCode() {
        val eventId = uiState.value.expected?.eventId ?: return
        val code = inputs.value.manualCode
        inputs.value = inputs.value.copy(isManualEntryOpen = false)
        attempt { attendance.checkInWithCode(eventId, code) }
    }

    fun onDismissMessage() { inputs.value = inputs.value.copy(message = null) }

    private fun attempt(block: suspend () -> CheckInResult) {
        viewModelScope.launch {
            inputs.value = inputs.value.copy(isChecking = true)
            val result = block()
            inputs.value = inputs.value.copy(isChecking = false, message = messageFor(result))
        }
    }

    companion object {
        /** An event open for check-in right now, otherwise the next booked event. */
        fun expectedEvent(bookedEvents: List<Event>, now: LocalDateTime): Event? {
            val upcoming = bookedEvents.filter { it.end.isAfter(now) }.sortedBy { it.start }
            return upcoming.firstOrNull { !now.isBefore(AttendanceRules.opensAt(it)) } ?: upcoming.firstOrNull()
        }

        fun toUi(event: Event, now: LocalDateTime): ExpectedEventUi {
            val timeOpen = !now.isBefore(AttendanceRules.opensAt(event))
            val clubOpened = event.attendance == AttendanceState.OPEN
            return ExpectedEventUi(
                eventId = event.id,
                title = event.title,
                detailsLine = "${EventFormat.shortDateTime(event)} · ${EventFormat.points(event.cpdPoints)}",
                note = when {
                    !timeOpen -> "Check-in opens at ${EventFormat.clock(AttendanceRules.opensAt(event))} on ${EventFormat.dayAndMonth(event)}."
                    !clubOpened -> "Waiting for the organiser to open check-in."
                    else -> "Points awarded after successful check-in."
                },
                isOpen = timeOpen && clubOpened
            )
        }

        fun messageFor(result: CheckInResult): CheckInMessage = when (result) {
            is CheckInResult.Success -> CheckInMessage(
                "You're checked in", "${result.eventTitle} · +${EventFormat.points(result.points)}", true
            )
            is CheckInResult.SavedOffline -> CheckInMessage(
                "Saved offline",
                "${result.eventTitle}: no connection, so your check-in is saved on this phone. " +
                    "Your ${EventFormat.points(result.points)} show as Pending until it syncs and is verified.",
                true
            )
            CheckInResult.NotBooked -> CheckInMessage("Not booked", "Book this event first to earn s-CPD points.", false)
            CheckInResult.AlreadyCheckedIn -> CheckInMessage("Already checked in", "Your attendance for this event is already recorded.", false)
            is CheckInResult.TooEarly -> CheckInMessage(
                "Too early", "Check-in opens at ${EventFormat.clock(result.opensAt)}, 15 minutes before the start.", false
            )
            CheckInResult.Ended -> CheckInMessage("Check-in closed", "This event has ended.", false)
            CheckInResult.NotOpen -> CheckInMessage(
                "Check-in not open", "The organiser hasn't opened attendance, or has already closed it.", false
            )
            CheckInResult.Expired -> CheckInMessage("Code expired", "This code is too old. Scan the code on the event screen again.", false)
            CheckInResult.InvalidCode -> CheckInMessage("Code not valid", "That code doesn't match this event. Check it and try again.", false)
            CheckInResult.NotACheckInCode -> CheckInMessage("Not a CampusPass code", "Scan the QR code shown by the event organiser.", false)
        }
    }
}
