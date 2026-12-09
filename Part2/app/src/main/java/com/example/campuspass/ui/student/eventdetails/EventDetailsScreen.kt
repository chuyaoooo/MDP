package com.example.campuspass.ui.student.eventdetails

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.data.repository.SampleData
import com.example.campuspass.ui.components.CampusAppBar
import com.example.campuspass.ui.components.CampusDivider
import com.example.campuspass.ui.components.PrimaryButton
import com.example.campuspass.ui.components.SecondaryButton
import com.example.campuspass.ui.components.outlined
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.PlaceholderGrey
import com.example.campuspass.ui.theme.SystemGrey
import com.example.campuspass.ui.theme.TextPrimary
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White

/** Connects Event details to its ViewModel. */
@Composable
fun EventDetailsRoute(
    onBack: () -> Unit,
    onBooked: (reference: String) -> Unit,
    onViewEvent: (eventId: String) -> Unit,
    viewModel: EventDetailsViewModel = viewModel(factory = EventDetailsViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsState()
    val confirmedReference by viewModel.confirmedReference.collectAsState()

    // Open "Booking confirmed" once, straight after a successful booking
    LaunchedEffect(confirmedReference) {
        confirmedReference?.let {
            onBooked(it)
            viewModel.onConfirmationShown()
        }
    }

    EventDetailsScreen(
        state = state,
        onBack = onBack,
        onBookClick = viewModel::onBookClick,
        onCancelBooking = viewModel::onCancelBooking,
        waitlistActions = WaitlistActions(
            onJoin = viewModel::onJoinWaitlist,
            onLeave = viewModel::onLeaveWaitlist,
            onAccept = viewModel::onAcceptOffer
        ),
        onClashButtonClick = viewModel::onClashButtonClick,
        onDismissClash = viewModel::onDismissClash,
        onViewExistingBooking = { eventId ->
            viewModel.onDismissClash()
            onViewEvent(eventId)
        }
    )
}

/** Figma frames "07 Event details" and "04 Course eligibility" (when the event is limited to some courses). */
@Composable
fun EventDetailsScreen(
    state: EventDetailsUiState,
    onBack: () -> Unit,
    onBookClick: () -> Unit,
    onCancelBooking: (String) -> Unit,
    waitlistActions: WaitlistActions = WaitlistActions(),
    onClashButtonClick: () -> Unit = {},
    onDismissClash: () -> Unit = {},
    onViewExistingBooking: (String) -> Unit = {}
) {
    state.clashDialog?.let { dialog ->
        ClashDialog(dialog = dialog, onViewExisting = { onViewExistingBooking(dialog.existingEventId) }, onDismiss = onDismissClash)
    }

    Column(Modifier.fillMaxSize().background(White)) {
        CampusAppBar(title = "Event details", onBack = onBack)

        val event = state.event
        when {
            state.isLoading -> Unit
            state.notFound || event == null -> Text(
                text = "This event is no longer available.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.padding(20.dp)
            )
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Event image placeholder
                Box(
                    modifier = Modifier.fillMaxWidth().height(116.dp).background(PlaceholderGrey),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Event image", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }

                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(event.title, style = MaterialTheme.typography.titleMedium)
                    Text(event.dateLine, style = MaterialTheme.typography.bodyMedium)
                    Text(event.location, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Text(event.pointsLine, style = MaterialTheme.typography.titleSmall)
                }

                CampusDivider()

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("About this event", style = MaterialTheme.typography.titleSmall)
                    Text(event.description, style = MaterialTheme.typography.bodyMedium)
                    Text(event.organiserLine, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }

                if (event.qualifyingCourses.isNotEmpty()) {
                    QualifyingCourses(
                        courses = event.qualifyingCourses,
                        selectedCourse = state.selectedCourse,
                        pointsLine = event.pointsLine.substringBefore(" ·")
                    )
                }

                Text(event.attendanceNote, style = MaterialTheme.typography.bodySmall)

                BookingAction(
                    button = state.button,
                    onBookClick = onBookClick,
                    onCancelBooking = onCancelBooking,
                    onClashButtonClick = onClashButtonClick,
                    waitlist = waitlistActions
                )
            }
        }
    }
}

/** Course eligibility section from Figma 04: grey line on top, list of courses, selected one highlighted. */
@Composable
private fun QualifyingCourses(courses: List<String>, selectedCourse: String?, pointsLine: String) {
    Column {
        CampusDivider()
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("All qualifying courses · ${courses.size}", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "Only students on the courses below can earn the $pointsLine for this event.",
                style = MaterialTheme.typography.bodySmall
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                courses.forEach { course ->
                    val selected = course == selectedCourse
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (selected) SystemGrey else White),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = course,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) {
                            Text("Selected course", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

/** The main button changes with the booking state. */
@Composable
private fun BookingAction(
    button: BookingButtonState,
    onBookClick: () -> Unit,
    onCancelBooking: (String) -> Unit,
    onClashButtonClick: () -> Unit,
    waitlist: WaitlistActions
) {
    when (button) {
        BookingButtonState.Available -> PrimaryButton(text = "Book event", onClick = onBookClick)
        BookingButtonState.InProgress -> PrimaryButton(text = "Booking...", onClick = {}, enabled = false)
        is BookingButtonState.Booked -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "You're booked · ${button.reference}",
                style = MaterialTheme.typography.titleSmall
            )
            if (button.canCancel) {
                SecondaryButton(text = "Cancel booking", onClick = { onCancelBooking(button.reference) })
            } else {
                Text(
                    text = "Cancellation is closed. Bookings can only be cancelled at least 2 days before the event.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
        BookingButtonState.Full -> UnavailableButton("Booking unavailable: event full")
        BookingButtonState.JoinWaitlist -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "This event is full. Join the waitlist and you'll be offered a place if one opens.",
                style = MaterialTheme.typography.bodySmall
            )
            PrimaryButton(text = "Join waitlist", onClick = waitlist.onJoin)
        }
        is BookingButtonState.Waitlisted -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "You're on the waitlist" + (button.position?.let { " · position $it" } ?: ""),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                "We'll notify you if a place opens. ${button.reference}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            SecondaryButton(text = "Leave waitlist", onClick = { waitlist.onLeave(button.reference) })
        }
        is BookingButtonState.Offered -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("A place is free for you", style = MaterialTheme.typography.titleSmall)
            Text(
                "Someone cancelled and the place is held for you. Accept it to confirm your booking.",
                style = MaterialTheme.typography.bodySmall
            )
            PrimaryButton(text = "Accept place", onClick = { waitlist.onAccept(button.reference) })
            SecondaryButton(text = "Decline", onClick = { waitlist.onLeave(button.reference) })
        }
        BookingButtonState.Started -> UnavailableButton("Booking closed: event has started")
        is BookingButtonState.Clash -> UnavailableButton("Booking unavailable: time clash", onClick = onClashButtonClick)
    }
}

/** Waitlist buttons, grouped to keep the parameter lists short. */
data class WaitlistActions(
    val onJoin: () -> Unit = {},
    val onLeave: (String) -> Unit = {},
    val onAccept: (String) -> Unit = {}
)

/** Grey, inactive button used when booking is not possible (Figma 08 style). */
@Composable
private fun UnavailableButton(text: String, onClick: (() -> Unit)? = null) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(PlaceholderGrey)
            .outlined()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
    }
}

/** "Booking blocked" dialog from Figma 08. */
@Composable
private fun ClashDialog(dialog: ClashDialogUi, onViewExisting: () -> Unit, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .background(White)
                .border(1.dp, DialogBorder)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Booking blocked", style = MaterialTheme.typography.headlineSmall)
            Text(dialog.message, style = MaterialTheme.typography.bodyMedium)
            Column(
                modifier = Modifier.fillMaxWidth().background(SystemGrey).outlined().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("ALREADY BOOKED", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                Text(dialog.existingTitle, style = MaterialTheme.typography.titleSmall)
                Text(dialog.existingDateLine, style = MaterialTheme.typography.bodyMedium)
                Text(dialog.existingDetails, style = MaterialTheme.typography.bodySmall)
            }
            Text(dialog.overlapLine, style = MaterialTheme.typography.titleSmall)
            PrimaryButton(text = "View existing booking", onClick = onViewExisting)
            SecondaryButton(text = "Dismiss", onClick = onDismiss)
        }
    }
}

/** Darker outline Figma uses for dialogs. */
private val DialogBorder = Color(0xFF444444)

@Preview(showBackground = true, widthDp = 411, heightDp = 900)
@Composable
private fun EventDetailsPreview() {
    CampusPassTheme {
        EventDetailsScreen(
            state = EventDetailsUiState(
                isLoading = false,
                event = EventDetailsViewModel.toUi(SampleData.events.first()),
                selectedCourse = "BA Business Management"
            ),
            onBack = {}, onBookClick = {}, onCancelBooking = {}
        )
    }
}
