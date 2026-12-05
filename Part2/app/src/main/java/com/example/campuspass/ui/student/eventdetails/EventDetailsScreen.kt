package com.example.campuspass.ui.student.eventdetails

import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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
        onCancelBooking = viewModel::onCancelBooking
    )
}

/** Figma frames "07 Event details" and "04 Course eligibility" (when the event is limited to some courses). */
@Composable
fun EventDetailsScreen(
    state: EventDetailsUiState,
    onBack: () -> Unit,
    onBookClick: () -> Unit,
    onCancelBooking: (String) -> Unit
) {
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
                    onCancelBooking = onCancelBooking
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
    onCancelBooking: (String) -> Unit
) {
    when (button) {
        BookingButtonState.Available -> PrimaryButton(text = "Book event", onClick = onBookClick)
        BookingButtonState.InProgress -> PrimaryButton(text = "Booking...", onClick = {}, enabled = false)
        is BookingButtonState.Booked -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "You're booked · ${button.reference}",
                style = MaterialTheme.typography.titleSmall
            )
            SecondaryButton(text = "Cancel booking", onClick = { onCancelBooking(button.reference) })
        }
        BookingButtonState.Full -> UnavailableButton("Booking unavailable: event full")
        BookingButtonState.Started -> UnavailableButton("Booking closed: event has started")
        is BookingButtonState.Clash -> UnavailableButton("Booking unavailable: time clash")
    }
}

/** Grey, inactive button used when booking is not possible (Figma 08 style). */
@Composable
private fun UnavailableButton(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(PlaceholderGrey)
            .outlined(),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
    }
}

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
