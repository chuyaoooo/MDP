package com.example.campuspass.ui.club.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.AttendanceRules
import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventStatus
import com.example.campuspass.data.repository.AttendanceRepository
import com.example.campuspass.data.repository.Attendee
import com.example.campuspass.data.repository.AuthRepository
import com.example.campuspass.data.repository.ClubRepository
import com.example.campuspass.data.repository.EventRepository
import com.example.campuspass.ui.club.dashboard.ClubDashboardViewModel
import com.example.campuspass.ui.common.EventFormat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDateTime

/** One student's check-in record. */
data class SyncRecordUi(
    /** "Aisha Rahman · 2401842 · Synced" */
    val title: String,
    /** "SCPD-2042 · 14:06 · Validated · +10 points" */
    val detail: String
)

data class SyncStatusUiState(
    val isLoading: Boolean = true,
    /** False when the club has no event with attendance yet. */
    val hasEvent: Boolean = false,
    val titleLine: String = "",
    val summaryLine: String = "",
    val countsLine: String = "",
    val records: List<SyncRecordUi> = emptyList()
)

/**
 * Read-only view of how each check-in is syncing for the club's current or latest event
 * (R3, R4, R5, story C-06). Clubs cannot approve, retry or grant points here.
 * Club Figma "08 Read-only sync status".
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SyncStatusViewModel(
    auth: AuthRepository = AppContainer.authRepository,
    clubs: ClubRepository = AppContainer.clubRepository,
    events: EventRepository = AppContainer.eventRepository,
    attendance: AttendanceRepository = AppContainer.attendanceRepository,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : ViewModel() {

    /** Ticks so the time in the summary line stays current. */
    private val clock = flow {
        while (true) {
            emit(now())
            delay(15_000)
        }
    }

    val uiState: StateFlow<SyncStatusUiState> =
        auth.currentAccount().flatMapLatest { account ->
            val clubId = account?.clubId ?: return@flatMapLatest flowOf(SyncStatusUiState(isLoading = false))
            combine(events.clubEvents(clubId), clubs.club(clubId)) { list, club -> list to club }
                .flatMapLatest { (list, club) ->
                    val event = currentEvent(list, now())
                        ?: return@flatMapLatest flowOf(SyncStatusUiState(isLoading = false))
                    combine(attendance.attendees(event.id), clock) { attendees, time ->
                        toUi(event, club?.name ?: event.organiser, attendees, time)
                    }
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncStatusUiState())

    companion object {
        /**
         * The event to show: the approved event whose check-in is open now, otherwise the one that
         * started most recently. Events that have not reached their check-in window are skipped.
         */
        fun currentEvent(events: List<Event>, time: LocalDateTime): Event? {
            val approved = events.filter { it.status == EventStatus.APPROVED }
            return approved.firstOrNull { it.attendance == AttendanceState.OPEN }
                ?: approved.filter { !AttendanceRules.opensAt(it).isAfter(time) }.maxByOrNull { it.start }
        }

        fun toUi(event: Event, clubName: String, attendees: List<Attendee>, time: LocalDateTime): SyncStatusUiState {
            val synced = attendees.count { !it.offlinePending && !it.isSystemInvalid }
            val pending = attendees.count { it.offlinePending && !it.isSystemInvalid }
            val invalid = attendees.count { it.isSystemInvalid }
            val missing = (event.bookedCount - attendees.size).coerceAtLeast(0)
            // Students are only "absent" once the event is over
            val missingWord = if (time.isAfter(event.end)) "absent" else "not checked in"
            return SyncStatusUiState(
                isLoading = false,
                hasEvent = true,
                titleLine = "${event.title} · ${ClubDashboardViewModel.eventCode(event, clubName)}",
                summaryLine = "${EventFormat.dayAndMonth(event)} · ${EventFormat.clock(time)} · ${event.bookedCount} booked",
                countsLine = "$synced synced · $pending pending · $invalid system-invalid · $missing $missingWord",
                records = attendees.sortedBy { it.checkedInAt }.map { record(it, event) }
            )
        }

        fun record(a: Attendee, event: Event): SyncRecordUi {
            val status = when {
                a.isSystemInvalid -> "System-invalid"
                a.offlinePending -> "Pending"
                else -> "Synced"
            }
            val outcome = when {
                a.isSystemInvalid -> "${a.invalidReason} · 0 points"
                a.offlinePending -> "Upload interrupted · Auto-retry"
                else -> "Validated · +${event.cpdPoints} points"
            }
            return SyncRecordUi(
                title = "${a.name} · ${a.studentId} · $status",
                detail = "${a.bookingReference} · ${EventFormat.clock(a.checkedInAt)} · $outcome"
            )
        }
    }
}
