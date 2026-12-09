package com.example.campuspass.ui.club.event

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.AttendanceRules
import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.data.model.CheckInCodes
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventStatus
import com.example.campuspass.data.repository.AttendanceRepository
import com.example.campuspass.data.repository.Attendee
import com.example.campuspass.data.repository.EventRepository
import com.example.campuspass.ui.common.EventFormat
import com.example.campuspass.ui.club.dashboard.ClubDashboardViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/** The rotating code shown while attendance is open. */
data class LiveCodeUi(val qrText: String, val code: String, val secondsLeft: Long)

data class ClubEventUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val title: String = "",
    val dateLine: String = "",
    val location: String = "",
    val pointsLine: String = "",
    val statusLabel: String = "",
    val isApproved: Boolean = false,
    val signUpLine: String = "",
    val attendance: AttendanceState = AttendanceState.NOT_STARTED,
    val canStart: Boolean = false,
    val startHint: String = "",
    val liveCode: LiveCodeUi? = null,
    val attendees: List<String> = emptyList(),
    /** Shown after attendance is closed: attended and no-show counts (story C-06). */
    val finalCounts: String? = null
)

/**
 * A club's view of one event: locked details (C-04), sign-ups and live check-ins (C-06),
 * and opening/closing attendance with the rotating QR code (C-05).
 */
class ClubEventViewModel(
    savedStateHandle: SavedStateHandle,
    private val events: EventRepository = AppContainer.eventRepository,
    attendance: AttendanceRepository = AppContainer.attendanceRepository,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : ViewModel() {

    private val eventId: String = checkNotNull(savedStateHandle.get<String>(ARG_EVENT_ID))

    /** Ticks every second so the QR code and countdown stay current. */
    private val clock = flow {
        while (true) {
            emit(now())
            delay(1_000)
        }
    }

    val uiState: StateFlow<ClubEventUiState> =
        combine(events.event(eventId), attendance.attendees(eventId), clock) { event, attendees, time ->
            if (event == null) ClubEventUiState(isLoading = false, notFound = true) else toUi(event, attendees, time)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ClubEventUiState())

    fun onStartAttendance() {
        viewModelScope.launch { events.setAttendance(eventId, AttendanceState.OPEN) }
    }

    fun onCloseAttendance() {
        viewModelScope.launch { events.setAttendance(eventId, AttendanceState.CLOSED) }
    }

    companion object {
        const val ARG_EVENT_ID = "eventId"

        val Factory = viewModelFactory {
            initializer { ClubEventViewModel(createSavedStateHandle()) }
        }

        fun liveCode(event: Event, time: LocalDateTime): LiveCodeUi {
            val slot = CheckInCodes.slotAt(time)
            val secondsIntoSlot = time.atZone(java.time.ZoneId.systemDefault()).toEpochSecond() % CheckInCodes.SLOT_SECONDS
            return LiveCodeUi(
                qrText = CheckInCodes.qrPayload(event.checkInSecret, event.id, slot),
                code = CheckInCodes.code(event.checkInSecret, event.id, slot),
                secondsLeft = CheckInCodes.SLOT_SECONDS - secondsIntoSlot
            )
        }

        fun toUi(event: Event, attendees: List<Attendee>, time: LocalDateTime): ClubEventUiState {
            val status = ClubDashboardViewModel.displayStatus(event, time)
            val percent = if (event.capacity == 0) 0 else event.bookedCount * 100 / event.capacity
            val canStart = AttendanceRules.canStartAttendance(event, time)
            return ClubEventUiState(
                isLoading = false,
                title = event.title,
                dateLine = EventFormat.longDateTime(event),
                location = event.location,
                pointsLine = EventFormat.points(event.cpdPoints),
                statusLabel = status,
                isApproved = event.status == EventStatus.APPROVED,
                signUpLine = "${event.bookedCount} / ${event.capacity} booked · $percent% full" +
                    if (event.waitlistCount > 0) " · ${event.waitlistCount} waiting" else "",
                attendance = event.attendance,
                canStart = canStart,
                startHint = when {
                    event.status != EventStatus.APPROVED -> "Attendance is available once the s-CPD office approves the event."
                    time.isAfter(event.end) -> "This event has ended."
                    !canStart -> "You can start attendance from ${EventFormat.clock(AttendanceRules.opensAt(event))} on ${EventFormat.dayAndMonth(event)}."
                    else -> "Start attendance when students arrive. The QR code changes every 10 seconds."
                },
                liveCode = if (event.attendance == AttendanceState.OPEN) liveCode(event, time) else null,
                attendees = attendees.sortedBy { it.checkedInAt }.map { "${it.name} · ${EventFormat.clock(it.checkedInAt)}" },
                finalCounts = if (event.attendance == AttendanceState.CLOSED) {
                    val attended = attendees.size
                    "$attended attended · ${(event.bookedCount - attended).coerceAtLeast(0)} no-shows"
                } else null
            )
        }
    }
}
