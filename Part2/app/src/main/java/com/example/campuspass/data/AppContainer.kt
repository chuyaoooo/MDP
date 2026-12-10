package com.example.campuspass.data

import android.content.Context

import com.example.campuspass.data.repository.AttendanceRepository
import com.example.campuspass.data.repository.AuthRepository
import com.example.campuspass.data.repository.ClubRepository
import com.example.campuspass.data.repository.FirebaseAuthRepository
import com.example.campuspass.data.repository.InMemoryClubRepository
import com.example.campuspass.data.repository.BookingRepository
import com.example.campuspass.data.repository.InMemoryAttendanceRepository
import com.example.campuspass.data.repository.EventRepository
import com.example.campuspass.data.repository.InMemoryBookingRepository
import com.example.campuspass.data.repository.FirestoreEventRepository
import com.example.campuspass.data.repository.SampleData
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

    /** Events are shared through Firestore. Bookings and check-ins still live on the phone for now. */
    private val firestoreEvents by lazy { FirestoreEventRepository() }

    private val inMemoryBookings by lazy { InMemoryBookingRepository(firestoreEvents) }

    /** Firebase Auth, with the role read from the users collection (InMemoryAuthRepository is kept for tests). */
    val authRepository: AuthRepository by lazy {
        FirebaseAuthRepository(onAdminSignIn = { firestoreEvents.loadDemoData(SampleData.allEvents) })
    }
    val clubRepository: ClubRepository by lazy { InMemoryClubRepository() }
    val eventRepository: EventRepository get() = firestoreEvents
    val bookingRepository: BookingRepository get() = inMemoryBookings
    val reminderSettingsRepository: ReminderSettingsRepository by lazy { SharedPrefsReminderSettingsRepository(appContext) }
    val leaderboardRepository: LeaderboardRepository by lazy { SampleLeaderboardRepository(appContext) }
    val studentRepository: StudentRepository by lazy { InMemoryStudentRepository() }
    val attendanceRepository: AttendanceRepository by lazy { InMemoryAttendanceRepository(firestoreEvents, inMemoryBookings) }
}
