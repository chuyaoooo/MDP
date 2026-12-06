package com.example.campuspass.ui.student.points

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.Booking
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.Event
import com.example.campuspass.data.model.PointsRules
import com.example.campuspass.data.model.PointsStatus
import com.example.campuspass.data.repository.BookingRepository
import com.example.campuspass.data.repository.EventRepository
import com.example.campuspass.data.repository.StudentRepository
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** One line of the points history. */
data class PointsEntryUi(
    val reference: String,
    val title: String,
    val subtitle: String,
    val pointsText: String,
    /** Credited points look bold and dark; pending and removed ones are greyed. */
    val counts: Boolean
)

data class PointsUiState(
    val isLoading: Boolean = true,
    val earned: Int = 0,
    val target: Int = 100,
    val pending: Int = 0,
    val academicYear: String = "",
    val history: List<PointsEntryUi> = emptyList()
) {
    val progress: Float get() = if (target == 0) 0f else (earned.toFloat() / target).coerceIn(0f, 1f)
    val summaryLine: String
        get() {
            val percent = (progress * 100).toInt()
            val left = (target - earned).coerceAtLeast(0)
            return if (left == 0) "$percent% complete · Target reached" else "$percent% complete · $left points to your target"
        }
}

/** Points total, progress to the annual target and history (R5, story S-09). Figma frame "13 Points". */
class PointsViewModel(
    students: StudentRepository = AppContainer.studentRepository,
    events: EventRepository = AppContainer.eventRepository,
    bookings: BookingRepository = AppContainer.bookingRepository
) : ViewModel() {

    val uiState: StateFlow<PointsUiState> =
        combine(students.currentStudent(), events.approvedEvents(), bookings.bookings()) { student, allEvents, allBookings ->
            PointsUiState(
                isLoading = false,
                earned = PointsRules.earnedPoints(allBookings, allEvents),
                target = student.annualTarget,
                pending = PointsRules.pendingPoints(allBookings, allEvents),
                academicYear = student.academicYear,
                history = history(allBookings, allEvents)
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PointsUiState())

    companion object {
        private val date = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

        /** Attended events, newest first, with how their points stand. */
        fun history(bookings: List<Booking>, events: List<Event>): List<PointsEntryUi> =
            bookings
                .filter { it.status == BookingStatus.ATTENDED }
                .mapNotNull { b -> events.firstOrNull { it.id == b.eventId }?.let { b to it } }
                .sortedByDescending { (_, e) -> e.start }
                .map { (b, e) ->
                    val day = e.start.format(date)
                    when (b.pointsStatus) {
                        PointsStatus.CREDITED -> PointsEntryUi(b.reference, e.title, "$day · Attended", "+${e.cpdPoints}", true)
                        PointsStatus.PENDING -> PointsEntryUi(b.reference, e.title, "$day · Pending verification", "+${e.cpdPoints}", false)
                        PointsStatus.INVALIDATED -> PointsEntryUi(
                            b.reference, e.title, "$day · Removed: ${b.invalidReason ?: "did not meet the criteria"}", "0", false
                        )
                    }
                }
    }
}
