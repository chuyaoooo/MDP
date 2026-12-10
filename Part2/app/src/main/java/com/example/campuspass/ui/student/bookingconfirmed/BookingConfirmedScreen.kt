package com.example.campuspass.ui.student.bookingconfirmed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.ui.components.CampusAppBar
import com.example.campuspass.ui.components.CampusDivider
import com.example.campuspass.ui.components.PrimaryButton
import com.example.campuspass.ui.components.SecondaryButton
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.SystemGrey
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White

@Composable
fun BookingConfirmedRoute(
    onViewBookings: () -> Unit,
    onReminderSettings: () -> Unit,
    onBrowseEvents: () -> Unit,
    viewModel: BookingConfirmedViewModel = viewModel(factory = BookingConfirmedViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsState()
    BookingConfirmedScreen(state, onViewBookings, onReminderSettings, onBrowseEvents)
}

/** Figma frame "05 Booking confirmed". */
@Composable
fun BookingConfirmedScreen(
    state: BookingConfirmedUiState,
    onViewBookings: () -> Unit,
    onReminderSettings: () -> Unit,
    onBrowseEvents: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(White)) {
        CampusAppBar(title = "Booking confirmed")

        if (state.isLoading) return@Column
        if (state.notFound) {
            Text(
                text = "We couldn't find booking ${state.reference}.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.padding(20.dp)
            )
            return@Column
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().background(SystemGrey).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Your place is booked", style = MaterialTheme.typography.headlineSmall)
                Text("You can find this event in My Bookings.", style = MaterialTheme.typography.bodyMedium)
                if (state.isPending) {
                    // Story S-12: booked offline, confirmed by the server once the phone reconnects
                    Text(
                        "Saved on this phone. It will be confirmed when you are back online.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(state.title, style = MaterialTheme.typography.titleMedium)
                Text(state.dateLine, style = MaterialTheme.typography.bodyMedium)
                Text(state.location, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Text(state.pointsLine, style = MaterialTheme.typography.titleSmall)
            }

            Text(
                text = "Booking reference: ${state.reference}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            CampusDivider()

            Text(
                text = "Scan the QR code at the event to check in and earn ${state.pointsLine}.",
                style = MaterialTheme.typography.bodyMedium
            )

            PrimaryButton(text = "View My Bookings", onClick = onViewBookings)
            SecondaryButton(text = "Reminder settings", onClick = onReminderSettings)
            SecondaryButton(text = "Browse more events", onClick = onBrowseEvents)
        }
    }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 659)
@Composable
private fun BookingConfirmedPreview() {
    CampusPassTheme {
        BookingConfirmedScreen(
            state = BookingConfirmedUiState(
                isLoading = false,
                reference = "SCPD-1027",
                title = "Career Ready Workshop",
                dateLine = "Tue 27 Oct 2026 · 14:00–15:30",
                location = "Block F1 · Room F1A23",
                pointsLine = "10 s-CPD points"
            ),
            onViewBookings = {}, onReminderSettings = {}, onBrowseEvents = {}
        )
    }
}
