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

/** One event on the club dashboard. */
data class ClubEventCardUi(
    val id: String,
    val title: String,
    val dateLine: String,
    val statusLabel: String,
    val isApproved: Boolean,
    val detailLine: String,
    /** Shown for rejected events (story C-03). */
    val rejectionReason: String?
)

data class ClubDashboardUiState(
    val isLoading: Boolean = true,
    val clubName: String = "",
    val email: String = "",
    val summary: String = "",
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
                ClubDashboardUiState(
                    isLoading = false,
                    clubName = club?.name ?: "Your club",
                    email = account.email,
                    summary = summary(clubEvents, now()),
                    events = clubEvents.map { toCard(it, now()) }
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ClubDashboardUiState())

    fun onLogout() = auth.signOut()

    companion object {
        /** Status as the club sees it. Approved events that have ended are "Completed". */
        fun displayStatus(event: Event, now: LocalDateTime): String =
            if (event.status == EventStatus.APPROVED && !event.end.isAfter(now)) "Completed" else event.status.label

        fun summary(events: List<Event>, now: LocalDateTime): String {
            val counts = events.groupingBy { displayStatus(it, now) }.eachCount()
            return listOf("Approved", "Pending approval", "Rejected", "Completed")
                .mapNotNull { label -> counts[label]?.let { "$it ${label.lowercase()}" } }
                .joinToString(" · ")
                .ifEmpty { "No events yet" }
        }

        fun toCard(event: Event, now: LocalDateTime): ClubEventCardUi {
            val status = displayStatus(event, now)
            return ClubEventCardUi(
                id = event.id,
                title = event.title,
                dateLine = EventFormat.shortDateTime(event),
                statusLabel = status,
                isApproved = status == "Approved",
                detailLine = when (status) {
                    "Approved" -> "${event.bookedCount} / ${event.capacity} booked · Details locked"
                    "Completed" -> "${event.bookedCount} / ${event.capacity} booked · Finished"
                    "Pending approval" -> "${EventFormat.points(event.cpdPoints)} requested · Waiting for the s-CPD office"
                    else -> "${EventFormat.points(event.cpdPoints)} requested"
                },
                rejectionReason = if (event.status == EventStatus.REJECTED) event.rejectionReason ?: "No reason given" else null
            )
        }
    }
}
