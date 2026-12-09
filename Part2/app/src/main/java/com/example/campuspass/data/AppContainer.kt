package com.example.campuspass.data

import android.content.Context

import com.example.campuspass.data.repository.AttendanceRepository
import com.example.campuspass.data.repository.BookingRepository
import com.example.campuspass.data.repository.InMemoryAttendanceRepository
import com.example.campuspass.data.repository.EventRepository
import com.example.campuspass.data.repository.InMemoryBookingRepository
import com.example.campuspass.data.repository.InMemoryEventRepository
import com.example.campuspass.data.repository.InMemoryStudentRepository
import com.example.campuspass.data.repository.LeaderboardRepository
import com.example.campuspass.data.repository.SampleLeaderboardRepository
import com.example.campuspass.data.repository.ReminderSettingsRepository
import com.example.campuspass.data.repository.SharedPrefsReminderSettingsRepository
import com.example.campuspass.data.repository.StudentRepository

/**
 * One place that creates the app's repositories (simple manual dependency injection).
 * ViewModels take repositories as constructor parameters and default to these,
 * so tests can pass fakes and the backend can be swapped here in one line.
 */
object AppContainer {
    private lateinit var appContext: Context

    /** Called once from CampusPassApplication. */
    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private val inMemoryEvents by lazy { InMemoryEventRepository() }

    private val inMemoryBookings by lazy { InMemoryBookingRepository(inMemoryEvents) }

    val eventRepository: EventRepository get() = inMemoryEvents
    val bookingRepository: BookingRepository get() = inMemoryBookings
    val reminderSettingsRepository: ReminderSettingsRepository by lazy { SharedPrefsReminderSettingsRepository(appContext) }
    val leaderboardRepository: LeaderboardRepository by lazy { SampleLeaderboardRepository(appContext) }
    val studentRepository: StudentRepository by lazy { InMemoryStudentRepository() }
    val attendanceRepository: AttendanceRepository by lazy { InMemoryAttendanceRepository(inMemoryEvents, inMemoryBookings) }
}
