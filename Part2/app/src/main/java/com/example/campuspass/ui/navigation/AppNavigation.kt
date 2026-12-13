package com.example.campuspass.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.Role
import com.example.campuspass.ui.club.approved.ApprovedEventRoute
import com.example.campuspass.ui.club.approved.ApprovedEventViewModel
import com.example.campuspass.ui.club.create.CreateEventRoute
import com.example.campuspass.ui.club.create.CreateEventViewModel
import com.example.campuspass.ui.club.dashboard.ClubDashboardRoute
import com.example.campuspass.ui.club.event.ClubEventRoute
import com.example.campuspass.ui.club.event.ClubEventViewModel
import com.example.campuspass.ui.club.event.ExpandedQrRoute
import com.example.campuspass.ui.club.sync.SyncStatusRoute
import com.example.campuspass.ui.club.access.ClubAccessRoute
import com.example.campuspass.ui.club.signin.ClubSignInRoute
import com.example.campuspass.ui.club.submission.SubmissionDetailsRoute
import com.example.campuspass.ui.club.submission.SubmissionDetailsViewModel
import com.example.campuspass.ui.components.BottomBarItem
import com.example.campuspass.ui.components.CampusBottomBar
import com.example.campuspass.ui.login.LoginRoute
import com.example.campuspass.ui.student.bookingconfirmed.BookingConfirmedRoute
import com.example.campuspass.ui.student.bookingconfirmed.BookingConfirmedViewModel
import com.example.campuspass.ui.student.bookings.MyBookingsRoute
import com.example.campuspass.ui.student.checkin.CheckInRoute
import com.example.campuspass.ui.student.leaderboard.LeaderboardRoute
import com.example.campuspass.ui.student.points.PointsRoute
import com.example.campuspass.ui.student.profile.ProfileRoute
import com.example.campuspass.ui.student.reminders.ReminderSettingsRoute
import com.example.campuspass.ui.student.eventdetails.EventDetailsRoute
import com.example.campuspass.ui.student.eventdetails.EventDetailsViewModel
import com.example.campuspass.ui.student.marketplace.MarketplaceRoute

/** Route names for every destination in the app. */
object Routes {
    const val LOGIN = "login"
    const val STUDENT = "student"
    const val CLUB = "club"
    const val CLUB_LOGIN = "club_login"

    // Club screens
    const val CLUB_HOME = "club/home"
    const val CLUB_ATTENDANCE = "club/attendance"
    const val CLUB_ACCESS = "club/access"

    /** Which club tab looks selected for a given screen. */
    fun clubTabFor(route: String?): String? = when {
        route == null -> null
        route.startsWith("club/event") || route.startsWith("club/create") || route.startsWith("club/submission") -> CLUB_HOME
        route.startsWith("club/live") -> CLUB_ATTENDANCE
        else -> route
    }
    const val CLUB_CREATE = "club/create?${CreateEventViewModel.ARG_FROM}={${CreateEventViewModel.ARG_FROM}}"

    const val CLUB_EVENT = "club/event/{${ApprovedEventViewModel.ARG_EVENT_ID}}"
    /** Roster and attendance console for one event (club Figma 06). */
    const val CLUB_LIVE = "club/live/{${ClubEventViewModel.ARG_EVENT_ID}}"
    fun clubLive(eventId: String): String = "club/live/$eventId"
    /** Full-screen venue QR (club Figma 07). */
    const val CLUB_LIVE_QR = "club/live/{${ClubEventViewModel.ARG_EVENT_ID}}/qr"
    fun clubLiveQr(eventId: String): String = "club/live/$eventId/qr"
    const val CLUB_SUBMISSION = "club/submission/{${SubmissionDetailsViewModel.ARG_EVENT_ID}}"
    fun clubSubmission(eventId: String): String = "club/submission/$eventId"
    fun clubEvent(eventId: String): String = "club/event/$eventId"

    /** Create a new event, optionally pre-filled from a rejected one. */
    fun clubCreate(fromEventId: String? = null): String =
        "club/create" + (fromEventId?.let { "?${CreateEventViewModel.ARG_FROM}=$it" } ?: "")

    // Student bottom bar tabs
    const val HOME = "home"
    const val BOOKINGS = "bookings"
    const val SCAN = "scan"
    const val POINTS = "points"
    const val LEADERBOARD = "leaderboard"
    const val PROFILE = "profile"

    // Student screens opened from a tab
    const val EVENT_DETAILS =
        "event/{${EventDetailsViewModel.ARG_EVENT_ID}}?${EventDetailsViewModel.ARG_COURSE}={${EventDetailsViewModel.ARG_COURSE}}"

    const val BOOKING_CONFIRMED = "booking/{${BookingConfirmedViewModel.ARG_REFERENCE}}"
    const val REMINDER_SETTINGS = "reminders"

    fun bookingConfirmed(reference: String): String = "booking/$reference"

    fun eventDetails(eventId: String, course: String? = null): String =
        "event/$eventId" + (course?.let { "?${EventDetailsViewModel.ARG_COURSE}=${Uri.encode(it)}" } ?: "")

    /** Which bottom bar tab should look selected for a given screen. */
    fun tabFor(route: String?): String? = when {
        route == null -> null
        route.startsWith("event/") -> HOME
        route.startsWith("booking/") -> BOOKINGS
        else -> route
    }
}

/** The six student tabs, in the order shown in Figma. */
val studentTabs = listOf(
    BottomBarItem(Routes.HOME, "Home"),
    BottomBarItem(Routes.BOOKINGS, "Bookings"),
    BottomBarItem(Routes.SCAN, "Scan"),
    BottomBarItem(Routes.POINTS, "Points"),
    BottomBarItem(Routes.LEADERBOARD, "Leaderboard"),
    BottomBarItem(Routes.PROFILE, "Profile")
)

/** Top level: Login first, then the student area. Club screens will be added here later. */
@Composable
fun CampusPassApp(openEventId: String? = null) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.LOGIN) {
        composable(Routes.LOGIN) {
            LoginRoute(
                onLoginSuccess = { role ->
                    // Each role gets its own area, so a club cannot open student screens and vice versa (R6)
                    navController.navigate(if (role == Role.CLUB) Routes.CLUB else Routes.STUDENT) {
                        // Pressing back after logging in should not return to the login form
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                },
                onClubSignIn = { navController.navigate(Routes.CLUB_LOGIN) }
            )
        }
        composable(Routes.CLUB_LOGIN) {
            ClubSignInRoute(
                onSignedIn = {
                    navController.navigate(Routes.CLUB) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                },
                onStudentSignIn = { navController.popBackStack() }
            )
        }
        composable(Routes.CLUB) {
            ClubShell(onLoggedOut = {
                navController.navigate(Routes.LOGIN) {
                    popUpTo(Routes.CLUB) { inclusive = true }
                }
            })
        }
        composable(Routes.STUDENT) {
            StudentShell(openEventId = openEventId, onLogout = {
                AppContainer.authRepository.signOut()
                navController.navigate(Routes.LOGIN) {
                    // Clear the student screens so Back cannot return to them after logging out
                    popUpTo(Routes.STUDENT) { inclusive = true }
                }
            })
        }
    }
}

/** The three club tabs, in the order shown in the club Figma. */
val clubTabs = listOf(
    BottomBarItem(Routes.CLUB_HOME, "Events"),
    BottomBarItem(Routes.CLUB_ATTENDANCE, "Attendance"),
    BottomBarItem(Routes.CLUB_ACCESS, "Access")
)

/** Club area: Events, Attendance and Access tabs (club Figma 02 onwards). */
@Composable
fun ClubShell(onLoggedOut: () -> Unit) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            // The expanded QR fills the whole screen, as in club Figma 07
            if (currentRoute != Routes.CLUB_LIVE_QR) {
                CampusBottomBar(
                    items = clubTabs,
                    selectedRoute = Routes.clubTabFor(currentRoute),
                    onSelect = { tab -> navController.openTab(tab.route, Routes.clubTabFor(currentRoute)) },
                    labelSize = 12.sp
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.CLUB_HOME,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.CLUB_HOME) {
                ClubDashboardRoute(
                    onCreateEvent = { navController.navigate(Routes.clubCreate()) },
                    onOpenEvent = { eventId -> navController.navigate(Routes.clubEvent(eventId)) },
                    onResubmit = { eventId -> navController.navigate(Routes.clubCreate(eventId)) },
                    onOpenSubmission = { eventId -> navController.navigate(Routes.clubSubmission(eventId)) }
                )
            }
            composable(
                route = Routes.CLUB_SUBMISSION,
                arguments = listOf(navArgument(SubmissionDetailsViewModel.ARG_EVENT_ID) { type = NavType.StringType })
            ) { entry ->
                val eventId = entry.arguments?.getString(SubmissionDetailsViewModel.ARG_EVENT_ID).orEmpty()
                SubmissionDetailsRoute(
                    onBackToEvents = { navController.popBackStack() },
                    onResubmit = { navController.navigate(Routes.clubCreate(eventId)) }
                )
            }
            composable(
                route = Routes.CLUB_EVENT,
                arguments = listOf(navArgument(ApprovedEventViewModel.ARG_EVENT_ID) { type = NavType.StringType })
            ) { entry ->
                val eventId = entry.arguments?.getString(ApprovedEventViewModel.ARG_EVENT_ID).orEmpty()
                ApprovedEventRoute(onViewAttendance = { navController.navigate(Routes.clubLive(eventId)) })
            }
            composable(
                route = Routes.CLUB_LIVE,
                arguments = listOf(navArgument(ClubEventViewModel.ARG_EVENT_ID) { type = NavType.StringType })
            ) { entry ->
                val eventId = entry.arguments?.getString(ClubEventViewModel.ARG_EVENT_ID).orEmpty()
                ClubEventRoute(onExpandQr = { navController.navigate(Routes.clubLiveQr(eventId)) })
            }
            composable(
                route = Routes.CLUB_LIVE_QR,
                arguments = listOf(navArgument(ClubEventViewModel.ARG_EVENT_ID) { type = NavType.StringType })
            ) {
                ExpandedQrRoute(onClose = { navController.popBackStack() })
            }
            composable(
                route = Routes.CLUB_CREATE,
                arguments = listOf(navArgument(CreateEventViewModel.ARG_FROM) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                })
            ) {
                // Back to the dashboard, where the event shows as "Pending approval" or "Draft"
                CreateEventRoute(onDone = { navController.popBackStack(Routes.CLUB_HOME, inclusive = false) })
            }
            composable(Routes.CLUB_ATTENDANCE) { SyncStatusRoute() }
            composable(Routes.CLUB_ACCESS) { ClubAccessRoute(onLoggedOut = onLoggedOut) }
        }
    }
}

/**
 * Switches to a bottom bar tab, keeping one copy of each tab and remembering its scroll position.
 *
 * Two exceptions, so the user can never get stuck on a screen opened from a tab:
 *  - The first tab (Home for students, Events for clubs) always shows its main list. Screens opened
 *    from it, such as Live attendance (which highlights the Attendance tab, as in the Figma), sit in
 *    its history, so restoring that history would reopen them instead of the list.
 *  - Tapping the tab that is already selected goes back to that tab's main screen.
 */
private fun NavHostController.openTab(route: String, currentTab: String? = null) {
    val start = graph.findStartDestination()
    when {
        route == start.route -> popBackStack(start.id, inclusive = false)
        route == currentTab && popBackStack(route, inclusive = false) -> Unit
        else -> navigate(route) {
            popUpTo(start.id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
}

/** Student area: the bottom bar plus whichever screen is open. */
@Composable
fun StudentShell(onLogout: () -> Unit, openEventId: String? = null) {
    val navController = rememberNavController()

    // Opened from a reminder notification: go straight to that event, once (not again after rotation)
    var openedFromNotification by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(openEventId) {
        if (openEventId != null && !openedFromNotification) {
            openedFromNotification = true
            navController.navigate(Routes.eventDetails(openEventId))
        }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            CampusBottomBar(
                items = studentTabs,
                selectedRoute = Routes.tabFor(currentRoute),
                onSelect = { tab -> navController.openTab(tab.route, Routes.tabFor(currentRoute)) }
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.HOME) {
                MarketplaceRoute(onEventClick = { id, course -> navController.navigate(Routes.eventDetails(id, course)) })
            }
            composable(
                route = Routes.EVENT_DETAILS,
                arguments = listOf(
                    navArgument(EventDetailsViewModel.ARG_EVENT_ID) { type = NavType.StringType },
                    navArgument(EventDetailsViewModel.ARG_COURSE) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) {
                EventDetailsRoute(
                    onBack = { navController.popBackStack() },
                    onBooked = { reference -> navController.navigate(Routes.bookingConfirmed(reference)) },
                    onViewEvent = { eventId -> navController.navigate(Routes.eventDetails(eventId)) }
                )
            }
            composable(
                route = Routes.BOOKING_CONFIRMED,
                arguments = listOf(navArgument(BookingConfirmedViewModel.ARG_REFERENCE) { type = NavType.StringType })
            ) {
                BookingConfirmedRoute(
                    onViewBookings = { navController.openTab(Routes.BOOKINGS) },
                    onReminderSettings = { navController.navigate(Routes.REMINDER_SETTINGS) },
                    onBrowseEvents = { navController.openTab(Routes.HOME) }
                )
            }
            composable(Routes.REMINDER_SETTINGS) { ReminderSettingsRoute(onBack = { navController.popBackStack() }) }
            composable(Routes.BOOKINGS) {
                MyBookingsRoute(
                    onViewBooking = { eventId -> navController.navigate(Routes.eventDetails(eventId)) },
                    onReminderSettings = { navController.navigate(Routes.REMINDER_SETTINGS) }
                )
            }
            composable(Routes.SCAN) { CheckInRoute() }
            composable(Routes.POINTS) { PointsRoute() }
            composable(Routes.LEADERBOARD) { LeaderboardRoute() }
            composable(Routes.PROFILE) {
                ProfileRoute(
                    onReminderSettings = { navController.navigate(Routes.REMINDER_SETTINGS) },
                    onLogout = onLogout
                )
            }
        }
    }
}
