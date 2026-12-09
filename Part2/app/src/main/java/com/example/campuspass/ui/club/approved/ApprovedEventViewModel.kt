package com.example.campuspass.ui.club.approved

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.Club
import com.example.campuspass.data.model.Event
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
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ApprovedEventUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val title: String = "",
    val clubLine: String = "",
    val dateLine: String = "",
    val location: String = "",
    val detailsLine: String = "",
    val approvedLine: String = "",
    val authorisedLine: String = ""
)

/** A published event, shown read-only to its club (R1, story C-04). Club Figma "05 Approved & locked". */
@OptIn(ExperimentalCoroutinesApi::class)
class ApprovedEventViewModel(
    savedStateHandle: SavedStateHandle,
    events: EventRepository = AppContainer.eventRepository,
    private val clubs: ClubRepository = AppContainer.clubRepository,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : ViewModel() {

    private val eventId: String = checkNotNull(savedStateHandle.get<String>(ARG_EVENT_ID))

    val uiState: StateFlow<ApprovedEventUiState> =
        events.event(eventId).flatMapLatest { event ->
            if (event == null) flowOf(ApprovedEventUiState(isLoading = false, notFound = true))
            else clubs.club(event.clubId).map { club -> toUi(event, club, now()) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ApprovedEventUiState())

    companion object {
        const val ARG_EVENT_ID = "eventId"
        private val approvedFormat = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH)

        val Factory = viewModelFactory {
            initializer { ApprovedEventViewModel(createSavedStateHandle()) }
        }

        fun toUi(event: Event, club: Club?, now: LocalDateTime): ApprovedEventUiState {
            val clubName = club?.name ?: event.organiser
            val approvedBy = listOfNotNull(
                event.approverName?.let { "Approved by $it" } ?: "Approved",
                event.approvedAt?.format(approvedFormat)
            ).joinToString(" · ")
            val visibility = if (event.end.isAfter(now)) "Visible to students" else "Event finished"
            return ApprovedEventUiState(
                isLoading = false,
                title = event.title,
                clubLine = "$clubName · ${ClubDashboardViewModel.eventCode(event, clubName)}",
                dateLine = EventFormat.longDateTime(event),
                location = event.location,
                detailsLine = "Capacity ${event.capacity} · ${event.category.label} · ${EventFormat.points(event.cpdPoints)}",
                approvedLine = approvedBy,
                authorisedLine = "${event.cpdPoints} points authorised · $visibility"
            )
        }
    }
}
