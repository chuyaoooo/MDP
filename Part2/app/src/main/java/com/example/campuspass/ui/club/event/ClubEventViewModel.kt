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
import com.example.campuspass.data.model.Club
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.repository.AttendanceRepository
import com.example.campuspass.data.repository.Attendee
import com.example.campuspass.data.repository.ClubRepository
import com.example.campuspass.data.repository.EventRepository
import com.example.campuspass.ui.club.dashboard.ClubDashboardViewModel
import com.example.campuspass.ui.common.EventFormat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The rotating code shown while attendance is open. */
data class LiveCodeUi(val qrText: String, val code: String, val secondsLeft: Long, val expiresAt: String)

data class ClubEventUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val titleLine: String = "",
    val approvedLine: String = "",
    val timeVenueLine: String = "",
    val attendance: AttendanceState = AttendanceState.NOT_STARTED,
    val canStart: Boolean = false,
    val startHint: String = "",
    val liveCode: LiveCodeUi? = null,
    val rosterTitle: String = "",
    val rosterValidatedLine: String = "",
    val rosterMissingLine: String = "",
    /** Latest check-in, shown in the "Attendance status" card. */
    val latestAttendee: String? = null,
    val latestValidation: String? = null,
    val latestFooter: String? = null,
    val rosterLines: List<String> = emptyList(),
    val isRosterOpen: Boolean = false
)

/**
 * Live attendance console for one event: rotating venue QR (C-05), roster and live check-ins (C-06).
 * Club Figma "06 Live attendance".
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ClubEventViewModel(
    savedStateHandle: SavedStateHandle,
    private val events: EventRepository = AppContainer.eventRepository,
    attendance: AttendanceRepository = AppContainer.attendanceRepository,
    clubs: ClubRepository = AppContainer.clubRepository,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : ViewModel() {

    private val eventId: String = checkNotNull(savedStateHandle.get<String>(ARG_EVENT_ID))
    private val rosterOpen = MutableStateFlow(false)

    /** Ticks every second so the QR code and countdown stay current. */
    private val clock = flow {
        while (true) {
            emit(now())
            delay(1_000)
        }
    }

    val uiState: StateFlow<ClubEventUiState> =
        events.event(eventId).flatMapLatest { event ->
            if (event == null) flowOf(ClubEventUiState(isLoading = false, notFound = true))
            else combine(clubs.club(event.clubId), attendance.attendees(eventId), clock, rosterOpen) { club, attendees, time, roster ->
                toUi(event, club, attendees, time).copy(isRosterOpen = roster)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ClubEventUiState())

    fun onStartAttendance() {
        viewModelScope.launch { events.setAttendance(eventId, AttendanceState.OPEN) }
    }

    fun onCloseAttendance() {
        viewModelScope.launch { events.setAttendance(eventId, AttendanceState.CLOSED) }
    }

    fun onOpenRoster() { rosterOpen.value = true }
    fun onDismissRoster() { rosterOpen.value = false }

    companion object {
        const val ARG_EVENT_ID = "eventId"
        private val clockSeconds = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ENGLISH)
        private val shortDate = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

        val Factory = viewModelFactory {
            initializer { ClubEventViewModel(createSavedStateHandle()) }
        }

        private fun validationWord(a: Attendee): String = when {
            a.isSystemInvalid -> "system-invalid"
            a.offlinePending -> "offline pending"
            else -> "validated"
        }

        /** Countdown text for the rotating code, e.g. "00:08". */
        fun countdown(secondsLeft: Long): String = "00:%02d".format(secondsLeft)

        fun liveCode(event: Event, time: LocalDateTime): LiveCodeUi {
            val slot = CheckInCodes.slotAt(time)
            val secondsIntoSlot = time.atZone(ZoneId.systemDefault()).toEpochSecond() % CheckInCodes.SLOT_SECONDS
            val secondsLeft = CheckInCodes.SLOT_SECONDS - secondsIntoSlot
            return LiveCodeUi(
                qrText = CheckInCodes.qrPayload(event.checkInSecret, event.id, slot),
                code = CheckInCodes.code(event.checkInSecret, event.id, slot),
                secondsLeft = secondsLeft,
                expiresAt = time.withNano(0).plusSeconds(secondsLeft).format(clockSeconds)
            )
        }

        fun toUi(event: Event, club: Club?, attendees: List<Attendee>, time: LocalDateTime): ClubEventUiState {
            val clubName = club?.name ?: event.organiser
            val canStart = AttendanceRules.canStartAttendance(event, time)
            val validated = attendees.count { !it.offlinePending && !it.isSystemInvalid }
            val pending = attendees.count { it.offlinePending }
            val notCheckedIn = (event.bookedCount - attendees.size).coerceAtLeast(0)
            val latest = attendees.maxByOrNull { it.checkedInAt }
            val stateWord = when (event.attendance) {
                AttendanceState.OPEN -> "Live"
                AttendanceState.CLOSED -> "Closed"
                AttendanceState.NOT_STARTED -> "Not started"
            }
            return ClubEventUiState(
                isLoading = false,
                titleLine = "${event.title} · $stateWord",
                approvedLine = "University approved · ${ClubDashboardViewModel.eventCode(event, clubName)} · ${event.start.format(shortDate)}",
                timeVenueLine = "${EventFormat.timeRange(event)} · ${event.location.replace(" · ", ", ")}",
                attendance = event.attendance,
                canStart = canStart,
                startHint = when {
                    time.isAfter(event.end) -> "This event has ended."
                    !canStart -> "Attendance can start from ${EventFormat.clock(AttendanceRules.opensAt(event))} on ${EventFormat.dayAndMonth(event)}."
                    else -> "Start attendance when students arrive."
                },
                liveCode = if (event.attendance == AttendanceState.OPEN) liveCode(event, time) else null,
                rosterTitle = "Roster · ${event.bookedCount} booked / ${event.capacity} capacity",
                rosterValidatedLine = "$validated server-validated · $pending offline pending",
                rosterMissingLine = "$notCheckedIn not checked in · No manual points grant",
                latestAttendee = latest?.let { "${it.name} · ${it.studentId} · Booking ${it.bookingReference}" },
                latestValidation = latest?.let { "System validation: ${validationWord(it)}" },
                latestFooter = latest?.let {
                    "Checked in ${EventFormat.clock(it.checkedInAt)} · ${if (it.offlinePending) "Auto-sync pending" else "Synced"} · No club approval"
                },
                rosterLines = attendees.sortedBy { it.checkedInAt }.map {
                    "${it.name} · ${EventFormat.clock(it.checkedInAt)} · ${validationWord(it)}"
                }
            )
        }
    }
}
