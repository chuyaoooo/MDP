package com.example.campuspass.ui.student.leaderboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.PointsRules
import com.example.campuspass.data.repository.BookingRepository
import com.example.campuspass.data.repository.Classmate
import com.example.campuspass.data.repository.EventRepository
import com.example.campuspass.data.repository.LeaderboardRepository
import com.example.campuspass.data.repository.StudentRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

/** One row of the ranking table. */
data class RankRow(val rank: Int, val name: String, val points: Int, val isYou: Boolean)

data class LeaderboardUiState(
    val isLoading: Boolean = true,
    val courseLine: String = "",
    val batchLine: String = "",
    val yourName: String = "",
    val yourRank: Int = 0,
    val totalStudents: Int = 0,
    val yourPoints: Int = 0,
    val targetLine: String = "",
    val rows: List<RankRow> = emptyList(),
    val isVisible: Boolean = true
)

/** Ranking within the student's course and batch (feature F-03, story S-14). Figma frame "14 Leaderboard". */
@OptIn(ExperimentalCoroutinesApi::class)
class LeaderboardViewModel(
    private val leaderboard: LeaderboardRepository = AppContainer.leaderboardRepository,
    students: StudentRepository = AppContainer.studentRepository,
    events: EventRepository = AppContainer.eventRepository,
    bookings: BookingRepository = AppContainer.bookingRepository
) : ViewModel() {

    val uiState: StateFlow<LeaderboardUiState> =
        students.currentStudent().flatMapLatest { student ->
            combine(
                leaderboard.classmates(student.course, student.yearOfStudy),
                leaderboard.isVisible(),
                events.approvedEvents(),
                bookings.bookings()
            ) { classmates, visible, allEvents, allBookings ->
                val myPoints = PointsRules.earnedPoints(allBookings, allEvents)
                val ranked = rank(classmates, Classmate(student.uid, student.name, myPoints), student.uid)
                val me = ranked.first { it.isYou }
                LeaderboardUiState(
                    isLoading = false,
                    courseLine = "Course: ${student.course}",
                    batchLine = "Batch: Year ${student.yearOfStudy} · ${student.academicYear}",
                    yourName = student.name,
                    yourRank = me.rank,
                    totalStudents = ranked.size,
                    yourPoints = myPoints,
                    targetLine = "$myPoints / ${student.annualTarget} annual s-CPD target · ${student.academicYear}",
                    rows = topRows(ranked),
                    isVisible = visible
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LeaderboardUiState())

    fun onVisibilityChange(visible: Boolean) = leaderboard.setVisible(visible)

    companion object {
        const val TOP = 10

        /**
         * Sorts by credited points, highest first. Students with the same points share a rank
         * (e.g. 1, 2, 2, 4). The signed-in student is ranked too, so they always see their own position.
         */
        fun rank(classmates: List<Classmate>, me: Classmate, myUid: String): List<RankRow> {
            val sorted = (classmates.filter { it.uid != myUid } + me)
                .sortedWith(compareByDescending<Classmate> { it.creditedPoints }.thenBy { it.uid != myUid }.thenBy { it.name })
            return sorted.map { c ->
                // Rank = position of the first student with the same points, so ties share a rank
                val rank = sorted.indexOfFirst { it.creditedPoints == c.creditedPoints } + 1
                RankRow(rank = rank, name = c.name, points = c.creditedPoints, isYou = c.uid == myUid)
            }
        }

        /** Top 10, plus the student's own row underneath if they are outside it. */
        fun topRows(ranked: List<RankRow>): List<RankRow> {
            val top = ranked.take(TOP)
            val me = ranked.firstOrNull { it.isYou }
            return if (me != null && me !in top) top + me else top
        }
    }
}
