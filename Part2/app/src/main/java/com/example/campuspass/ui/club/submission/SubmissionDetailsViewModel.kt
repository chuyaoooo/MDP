package com.example.campuspass.ui.club.submission

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.Club
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.EventStatus
import com.example.campuspass.data.repository.ClubRepository
import com.example.campuspass.data.repository.EventRepository
import com.example.campuspass.ui.club.dashboard.ClubDashboardViewModel
import com.example.campuspass.ui.common.EventFormat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.format.DateTimeFormatter
import java.util.Locale

data class SubmissionDetailsUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val isRejected: Boolean = false,
    val statusTitle: String = "",
    val statusBody: String = "",
    val title: String = "",
    val clubLine: String = "",
    val dateLine: String = "",
    val location: String = "",
    val capacityLine: String = "",
    val submittedLine: String = "",
    val requestedLine: String = "",
    val approverLine: String = "",
    val explanation: String = ""
)

/** A club's pending or rejected request (R1, stories C-03 and A-01). Club Figma "04 Await university decision". */
@OptIn(ExperimentalCoroutinesApi::class)
class SubmissionDetailsViewModel(
    savedStateHandle: SavedStateHandle,
    events: EventRepository = AppContainer.eventRepository,
    private val clubs: ClubRepository = AppContainer.clubRepository
) : ViewModel() {

    private val eventId: String = checkNotNull(savedStateHandle.get<String>(ARG_EVENT_ID))

    val uiState: StateFlow<SubmissionDetailsUiState> =
        events.event(eventId).flatMapLatest { event ->
            if (event == null) flowOf(SubmissionDetailsUiState(isLoading = false, notFound = true))
            else clubs.club(event.clubId).map { club -> toUi(event, club) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SubmissionDetailsUiState())

    companion object {
        const val ARG_EVENT_ID = "eventId"
        private val submittedFormat = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH)

        val Factory = viewModelFactory {
            initializer { SubmissionDetailsViewModel(createSavedStateHandle()) }
        }

        fun toUi(event: Event, club: Club?): SubmissionDetailsUiState {
            val clubName = club?.name ?: event.organiser
            val rejected = event.status == EventStatus.REJECTED
            return SubmissionDetailsUiState(
                isLoading = false,
                isRejected = rejected,
                statusTitle = if (rejected) "Rejected · Not published" else "Pending approval · Not published yet",
                statusBody = if (rejected) "Reason: ${event.rejectionReason ?: "No reason given"}"
                else "Students cannot discover or book this event.",
                title = event.title,
                clubLine = "$clubName · ${ClubDashboardViewModel.eventCode(event, clubName)}",
                dateLine = EventFormat.longDateTime(event),
                location = event.location,
                capacityLine = "Capacity ${event.capacity} · ${event.category.label}",
                submittedLine = listOfNotNull(event.submittedBy, event.submittedAt?.format(submittedFormat))
                    .joinToString(" · ").ifEmpty { "Submitted" },
                requestedLine = "Requested: ${EventFormat.points(event.cpdPoints)}",
                approverLine = "Assigned approver: ${event.approverName ?: "Not assigned yet"}",
                explanation = if (rejected) "The s-CPD office rejected this request. Submit a new request with the changes they asked for."
                else "Awaiting university review. Your club cannot approve its own event or publish it directly."
            )
        }
    }
}
