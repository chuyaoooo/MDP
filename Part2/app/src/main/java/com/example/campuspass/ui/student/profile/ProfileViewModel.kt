package com.example.campuspass.ui.student.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.BookingStatus
import com.example.campuspass.data.model.PointsRules
import com.example.campuspass.data.repository.BookingRepository
import com.example.campuspass.data.repository.EventRepository
import com.example.campuspass.data.repository.StudentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDateTime

data class ProfileUiState(
    val isLoading: Boolean = true,
    val name: String = "",
    val studentIdLine: String = "",
    val email: String = "",
    val course: String = "",
    val yearLine: String = "",
    val academicYearLine: String = "",
    val pointsLine: String = "",
    val activityLine: String = "",
    val isHelpOpen: Boolean = false
)

/** Student profile with a summary of s-CPD progress. Figma frame "09 Profile". */
class ProfileViewModel(
    students: StudentRepository = AppContainer.studentRepository,
    events: EventRepository = AppContainer.eventRepository,
    bookings: BookingRepository = AppContainer.bookingRepository,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : ViewModel() {

    private val helpOpen = MutableStateFlow(false)

    val uiState: StateFlow<ProfileUiState> =
        combine(students.currentStudent(), events.approvedEvents(), bookings.bookings(), helpOpen) { student, allEvents, allBookings, help ->
            val upcoming = allBookings.count { b ->
                b.status == BookingStatus.BOOKED && allEvents.any { it.id == b.eventId && it.end.isAfter(now()) }
            }
            val attended = allBookings.count { it.status == BookingStatus.ATTENDED }
            ProfileUiState(
                isLoading = false,
                name = student.name,
                studentIdLine = "Student ID: ${student.studentId}",
                email = student.email,
                course = student.course,
                yearLine = "Year ${student.yearOfStudy} · ${student.school}",
                academicYearLine = "Academic year: ${student.academicYear}",
                pointsLine = "${PointsRules.earnedPoints(allBookings, allEvents)} / ${student.annualTarget} s-CPD points",
                activityLine = "${plural(upcoming, "upcoming booking")} · ${plural(attended, "attended event")}",
                isHelpOpen = help
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState())

    fun onOpenHelp() { helpOpen.value = true }

    fun onDismissHelp() { helpOpen.value = false }

    private fun plural(count: Int, noun: String) = "$count $noun${if (count == 1) "" else "s"}"
}
