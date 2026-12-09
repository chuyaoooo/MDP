package com.example.campuspass.ui.club.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventStatus
import com.example.campuspass.data.repository.AuthRepository
import com.example.campuspass.data.repository.ClubRepository
import com.example.campuspass.data.repository.EventRepository
import com.example.campuspass.ui.common.EventFormat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One event card on the club dashboard (club Figma 02). */
data class ClubEventCardUi(
    val id: String,
    val title: String,
    /** "27 Oct · 14:00–15:30 · PH-027" */
    val dateLine: String,
    /** "Approved · Published · Locked" */
    val statusLine: String,
    /** Shown for rejected events, with a way to submit a new request (story C-03). */
    val rejectionReason: String?,
    /** Drafts open in the form so the club can finish them. */
    val isDraft: Boolean = false,
    /** Pending and rejected requests open "Submission details" (club Figma 04). */
    val isSubmission: Boolean = false
)

data class ClubDashboardUiState(
    val isLoading: Boolean = true,
    val clubName: String = "",
    val officerLine: String = "",
    val eventsHeading: String = "",
    val events: List<ClubEventCardUi> = emptyList()
)

/** A club's events and where each one is in the approval workflow (R1, stories C-01, C-03, C-04). */
@OptIn(ExperimentalCoroutinesApi::class)
class ClubDashboardViewModel(
    private val auth: AuthRepository = AppContainer.authRepository,
    clubs: ClubRepository = AppContainer.clubRepository,
    events: EventRepository = AppContainer.eventRepository,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : ViewModel() {

    val uiState: StateFlow<ClubDashboardUiState> =
        auth.currentAccount().flatMapLatest { account ->
            val clubId = account?.clubId ?: return@flatMapLatest flowOf(ClubDashboardUiState(isLoading = false))
            combine(clubs.club(clubId), events.clubEvents(clubId)) { club, clubEvents ->
                val clubName = club?.name ?: "Your club"
                ClubDashboardUiState(
                    isLoading = false,
                    clubName = clubName,
                    officerLine = "${club?.officerName?.ifBlank { null } ?: account.email} · Only your club's events are shown",
                    eventsHeading = "Your events · ${clubEvents.size} ${if (clubEvents.size == 1) "event" else "events"}",
                    events = clubEvents.map { toCard(it, clubName, now()) }
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ClubDashboardUiState())

    fun onLogout() = auth.signOut()

    companion object {
        private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

        /** Status as the club sees it. Approved events that have ended are "Completed". */
        fun displayStatus(event: Event, now: LocalDateTime): String =
            if (event.status == EventStatus.APPROVED && !event.end.isAfter(now)) "Completed" else event.status.label

        /** Second line of the card, worded like the Figma. */
        fun statusLine(event: Event, now: LocalDateTime): String = when (displayStatus(event, now)) {
            "Approved" -> "Approved · Published · Locked"
            "Completed" -> "Completed · ${event.bookedCount} booked"
            "Pending approval" -> "Pending approval · Not published"
            "Draft" -> "Draft · Not submitted"
            "Rejected" -> "Rejected · Not published"
            else -> "Cancelled · Not published"
        }

        /**
         * Short reference like "PH-027": the first two letters of the club's name, the last digit
         * of the month and the day, as in the Figma examples (Photography Club, 27 Oct → PH-027).
         */
        fun eventCode(event: Event, clubName: String): String = eventCode(event.start.toLocalDate(), clubName)

        fun eventCode(date: java.time.LocalDate, clubName: String): String {
            val initials = clubName.filter { it.isLetter() }.take(2).uppercase().ifEmpty { "EV" }
            return "$initials-${date.monthValue % 10}${"%02d".format(date.dayOfMonth)}"
        }

        fun toCard(event: Event, clubName: String, now: LocalDateTime) = ClubEventCardUi(
            id = event.id,
            title = event.title,
            dateLine = "${event.start.format(dayMonth)} · ${EventFormat.timeRange(event)} · ${eventCode(event, clubName)}",
            statusLine = statusLine(event, now),
            rejectionReason = if (event.status == EventStatus.REJECTED) event.rejectionReason ?: "No reason given" else null,
            isDraft = event.status == EventStatus.DRAFT,
            isSubmission = event.status == EventStatus.PENDING || event.status == EventStatus.REJECTED
        )
    }
}
