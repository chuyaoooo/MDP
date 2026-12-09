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
import com.example.campuspass.data.model.EventStatus
import com.example.campuspass.data.repository.AuthRepository
import com.example.campuspass.data.repository.ClubRepository
import com.example.campuspass.data.repository.EventRepository
import com.example.campuspass.ui.club.dashboard.ClubDashboardViewModel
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
    val clubName: String = "",
    val error: String? = null,
    val isSaving: Boolean = false,
    /** True once the event was saved or submitted, so the screen can go back to the dashboard. */
    val done: Boolean = false,
    /** Id of the draft being edited, if the club opened an existing draft. */
    val draftId: String? = null,
    /** Set when the form was filled from a rejected request (story C-03). */
    val resubmittingTitle: String? = null,
    val showMoreDetails: Boolean = false,
    val isCategoryPickerOpen: Boolean = false
) {
    /** "Photography Club · PH-027 · Draft" (club Figma 03) */
    val headerLine: String
        get() {
            val code = draft.date?.let { ClubDashboardViewModel.eventCode(it, clubName) } ?: "New event"
            return "$clubName · $code · Draft"
        }
}

/** Form for creating an event and requesting s-CPD points (story C-02). Club Figma "03 Create event". */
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
        viewModelScope.launch {
            val clubId = auth.currentAccount().first()?.clubId
            val name = clubId?.let { clubs.club(it).first()?.name } ?: "Your club"
            _uiState.update { it.copy(clubName = name) }
        }
        // Opened from a draft (continue editing) or a rejected request (start a new one from it)
        savedStateHandle.get<String>(ARG_FROM)?.let { fromId ->
            viewModelScope.launch {
                val old = events.event(fromId).first() ?: return@launch
                val isDraft = old.status == EventStatus.DRAFT
                _uiState.update {
                    it.copy(
                        draftId = if (isDraft) old.id else null,
                        resubmittingTitle = if (isDraft) null else old.title,
                        showMoreDetails = old.description.isNotBlank() || old.eligibleCourses.isNotEmpty(),
                        draft = EventDraft(
                            title = old.title,
                            description = old.description,
                            category = old.category,
                            date = if (isDraft) old.start.toLocalDate() else null,
                            startTime = if (isDraft) old.start.toLocalTime() else null,
                            endTime = if (isDraft) old.end.toLocalTime() else null,
                            location = old.location,
                            capacity = old.capacity.takeIf { c -> c > 0 }?.toString() ?: "",
                            points = old.cpdPoints.takeIf { p -> p > 0 }?.toString() ?: "",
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
    fun onDateTimeChange(date: LocalDate, start: LocalTime, end: LocalTime) = change { it.copy(date = date, startTime = start, endTime = end) }
    fun onLocationChange(v: String) = change { it.copy(location = v) }
    fun onCapacityChange(v: String) = change { it.copy(capacity = v.filter(Char::isDigit).take(4)) }
    fun onPointsChange(v: String) = change { it.copy(points = v.filter(Char::isDigit).take(2)) }
    fun onCourseToggle(course: String) = change {
        it.copy(eligibleCourses = if (course in it.eligibleCourses) it.eligibleCourses - course else it.eligibleCourses + course)
    }

    fun onOpenCategoryPicker() = _uiState.update { it.copy(isCategoryPickerOpen = true) }
    fun onDismissCategoryPicker() = _uiState.update { it.copy(isCategoryPickerOpen = false) }
    fun onCategoryChange(v: EventCategory) {
        change { it.copy(category = v) }
        _uiState.update { it.copy(isCategoryPickerOpen = false) }
    }

    fun onToggleMoreDetails() = _uiState.update { it.copy(showMoreDetails = !it.showMoreDetails) }

    fun onSubmit() = save(submit = true)

    fun onSaveDraft() = save(submit = false)

    private fun save(submit: Boolean) {
        val state = _uiState.value
        val problem = if (submit) EventDraftRules.validate(state.draft, now()) else EventDraftRules.validateForSave(state.draft)
        if (problem != null) {
            _uiState.update { it.copy(error = problem) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val clubId = auth.currentAccount().first()?.clubId
            if (clubId == null) {
                _uiState.update { it.copy(isSaving = false, error = "Only club accounts can create events.") }
                return@launch
            }
            val officer = clubs.club(clubId).first()?.officerName.orEmpty()
            events.saveRequest(state.draft, clubId, state.clubName, submit = submit, draftId = state.draftId, submittedBy = officer)
            _uiState.update { it.copy(isSaving = false, done = true) }
        }
    }

    companion object {
        const val ARG_FROM = "from"

        val Factory = viewModelFactory {
            initializer { CreateEventViewModel(createSavedStateHandle()) }
        }
    }
}
