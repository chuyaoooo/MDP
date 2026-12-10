package com.example.campuspass.ui.club.access

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventStatus
import com.example.campuspass.data.repository.AttendanceRepository
import com.example.campuspass.data.repository.Attendee
import com.example.campuspass.data.repository.AuthRepository
import com.example.campuspass.data.repository.ClubRepository
import com.example.campuspass.data.repository.EventRepository
import com.example.campuspass.ui.club.dashboard.ClubDashboardViewModel
import com.example.campuspass.ui.club.sync.SyncStatusViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One line pair in the audit log: "24 Oct 09:40 · Maya Tan" then "Event submitted · 10 points requested". */
data class AuditEntryUi(val header: String, val detail: String)

data class ClubAccessUiState(
    val isLoading: Boolean = true,
    /** "Photography Club only" */
    val scopeLine: String = "",
    /** "Audit log · PH-027", empty when the club has no submitted events. */
    val auditTitle: String = "",
    val auditEntries: List<AuditEntryUi> = emptyList(),
    val accountEmail: String = "",
    val isReviewRequested: Boolean = false
)

/**
 * What a club officer may and may not do, and who changed the club's latest event (R2, R5, R6).
 * Club Figma "09 Club access & audit".
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ClubAccessViewModel(
    private val auth: AuthRepository = AppContainer.authRepository,
    clubs: ClubRepository = AppContainer.clubRepository,
    events: EventRepository = AppContainer.eventRepository,
    attendance: AttendanceRepository = AppContainer.attendanceRepository,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : ViewModel() {

    private val reviewRequested = MutableStateFlow(false)

    val uiState: StateFlow<ClubAccessUiState> =
        auth.currentAccount().flatMapLatest { account ->
            val clubId = account?.clubId ?: return@flatMapLatest flowOf(ClubAccessUiState(isLoading = false))
            combine(clubs.club(clubId), events.clubEvents(clubId)) { club, list -> club to list }
                .flatMapLatest { (club, list) ->
                    val clubName = club?.name ?: "Your club"
                    val event = auditedEvent(list, now())
                    val attendees = if (event != null) attendance.attendees(event.id) else flowOf(emptyList())
                    combine(attendees, reviewRequested) { people, requested ->
                        ClubAccessUiState(
                            isLoading = false,
                            scopeLine = "$clubName only",
                            auditTitle = event?.let { "Audit log · ${ClubDashboardViewModel.eventCode(it, clubName)}" }.orEmpty(),
                            auditEntries = event?.let { auditLog(it, clubName, people) }.orEmpty(),
                            accountEmail = account.email,
                            isReviewRequested = requested
                        )
                    }
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ClubAccessUiState())

    /** The office reviews role assignments (story A-03); clubs can only ask for a review. */
    fun onRequestReview() { reviewRequested.value = true }
    fun onDismissReview() { reviewRequested.value = false }

    fun onLogout() = auth.signOut()

    companion object {
        private val stamp = DateTimeFormatter.ofPattern("d MMM HH:mm", Locale.ENGLISH)

        /** The same event as the Attendance tab, otherwise the most recently submitted request. */
        fun auditedEvent(events: List<Event>, time: LocalDateTime): Event? =
            SyncStatusViewModel.currentEvent(events, time)
                ?: events.filter { it.status != EventStatus.DRAFT }.maxByOrNull { it.submittedAt ?: it.start }

        /** Every recorded change to the event, oldest first. Offline check-ins appear once the server has them. */
        fun auditLog(event: Event, clubName: String, attendees: List<Attendee>): List<AuditEntryUi> {
            val entries = mutableListOf<Pair<LocalDateTime?, AuditEntryUi>>()

            event.submittedAt?.let { at ->
                entries += at to AuditEntryUi(
                    "${at.format(stamp)} · ${event.submittedBy ?: clubName}",
                    "Event submitted · ${event.cpdPoints} points requested"
                )
            }
            when (event.status) {
                EventStatus.APPROVED -> event.approvedAt?.let { at ->
                    entries += at to AuditEntryUi(
                        "${at.format(stamp)} · ${event.approverName ?: "s-CPD office"}",
                        "Event approved" + (event.approvalNote?.let { " · “$it”" } ?: "")
                    )
                }
                EventStatus.REJECTED -> entries += null to AuditEntryUi(
                    event.approverName ?: "s-CPD office",
                    "Event rejected · “${event.rejectionReason ?: "No reason given"}”"
                )
                else -> Unit
            }
            attendees.filter { !it.offlinePending }.forEach { a ->
                val firstName = a.name.substringBefore(' ')
                val detail = if (a.isSystemInvalid) "$firstName rejected · ${a.invalidReason} · 0 points · ${a.bookingReference}"
                else "$firstName auto-validated · +${event.cpdPoints} points · ${a.bookingReference}"
                entries += a.checkedInAt to AuditEntryUi("${a.checkedInAt.format(stamp)} · Attendance service", detail)
            }
            return entries.sortedWith(compareBy(nullsLast()) { it.first }).map { it.second }
        }
    }
}
