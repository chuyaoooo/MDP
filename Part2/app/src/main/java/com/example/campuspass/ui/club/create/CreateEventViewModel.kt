package com.example.campuspass.ui.club.create

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.model.EventDraft
import com.example.campuspass.data.model.EventDraftRules
import com.example.campuspass.data.repository.AuthRepository
import com.example.campuspass.data.repository.ClubRepository
import com.example.campuspass.data.repository.EventRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class CreateEventUiState(
    val draft: EventDraft = EventDraft(),
    val error: String? = null,
    val isSubmitting: Boolean = false,
    /** True once the request was sent, so the screen can go back to the dashboard. */
    val submitted: Boolean = false,
    /** Set when the form was filled from a rejected request (story C-03). */
    val resubmittingTitle: String? = null
)

/** Form for requesting s-CPD points for a new event (story C-02). */
class CreateEventViewModel(
    savedStateHandle: SavedStateHandle,
    private val events: EventRepository = AppContainer.eventRepository,
    private val auth: AuthRepository = AppContainer.authRepository,
    private val clubs: ClubRepository = AppContainer.clubRepository,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreateEventUiState())
    val uiState: StateFlow<CreateEventUiState> = _uiState.asStateFlow()

    init {
        // "Submit a new request" on a rejected event opens this form already filled in
        savedStateHandle.get<String>(ARG_FROM)?.let { fromId ->
            viewModelScope.launch {
                val old = events.event(fromId).first() ?: return@launch
                _uiState.update {
                    it.copy(
                        resubmittingTitle = old.title,
                        draft = EventDraft(
                            title = old.title,
                            description = old.description,
                            category = old.category,
                            location = old.location,
                            capacity = old.capacity.toString(),
                            points = old.cpdPoints.toString(),
                            eligibleCourses = old.eligibleCourses.toSet()
                        )
                    )
                }
            }
        }
    }

    private fun change(block: (EventDraft) -> EventDraft) = _uiState.update { it.copy(draft = block(it.draft), error = null) }

    fun onTitleChange(v: String) = change { it.copy(title = v) }
    fun onDescriptionChange(v: String) = change { it.copy(description = v) }
    fun onCategoryChange(v: EventCategory) = change { it.copy(category = v) }
    fun onDateChange(v: LocalDate) = change { it.copy(date = v) }
    fun onStartTimeChange(v: LocalTime) = change { it.copy(startTime = v) }
    fun onEndTimeChange(v: LocalTime) = change { it.copy(endTime = v) }
    fun onLocationChange(v: String) = change { it.copy(location = v) }
    fun onCapacityChange(v: String) = change { it.copy(capacity = v.filter(Char::isDigit).take(4)) }
    fun onPointsChange(v: String) = change { it.copy(points = v.filter(Char::isDigit).take(2)) }
    fun onCourseToggle(course: String) = change {
        it.copy(eligibleCourses = if (course in it.eligibleCourses) it.eligibleCourses - course else it.eligibleCourses + course)
    }

    fun onSubmit() {
        val draft = _uiState.value.draft
        EventDraftRules.validate(draft, now())?.let { problem ->
            _uiState.update { it.copy(error = problem) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val account = auth.currentAccount().first()
            val clubId = account?.clubId
            if (clubId == null) {
                _uiState.update { it.copy(isSubmitting = false, error = "Only club accounts can create events.") }
                return@launch
            }
            val clubName = clubs.club(clubId).first()?.name ?: "Club"
            events.submitRequest(draft, clubId, clubName)
            _uiState.update { it.copy(isSubmitting = false, submitted = true) }
        }
    }

    companion object {
        const val ARG_FROM = "from"

        val Factory = viewModelFactory {
            initializer { CreateEventViewModel(createSavedStateHandle()) }
        }
    }
}
