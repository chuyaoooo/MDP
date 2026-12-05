package com.example.campuspass.ui.student.bookings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.ui.components.CampusAppBar
import com.example.campuspass.ui.components.SecondaryButton
import com.example.campuspass.ui.components.outlined
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.Navy
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White

@Composable
fun MyBookingsRoute(
    onViewBooking: (eventId: String) -> Unit,
    onReminderSettings: () -> Unit,
    viewModel: MyBookingsViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    MyBookingsScreen(state, viewModel::onTabSelected, onViewBooking, onReminderSettings)
}

/** Figma frame "06 My Bookings". */
@Composable
fun MyBookingsScreen(
    state: MyBookingsUiState,
    onTabSelected: (BookingsTab) -> Unit,
    onViewBooking: (String) -> Unit,
    onReminderSettings: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(White)) {
        CampusAppBar(title = "My Bookings")

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth().height(44.dp)) {
                    BookingTab("Upcoming (${state.upcoming.size})", state.selectedTab == BookingsTab.UPCOMING, Modifier.weight(1f)) {
                        onTabSelected(BookingsTab.UPCOMING)
                    }
                    BookingTab("Past (${state.past.size})", state.selectedTab == BookingsTab.PAST, Modifier.weight(1f)) {
                        onTabSelected(BookingsTab.PAST)
                    }
                }
            }
            item {
                Text(
                    text = if (state.selectedTab == BookingsTab.UPCOMING) "Your upcoming events, in date order"
                    else "Your past events, most recent first",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            if (!state.isLoading && state.visible.isEmpty()) {
                item {
                    Text(
                        text = if (state.selectedTab == BookingsTab.UPCOMING) "No upcoming bookings yet. Find an event on the Home tab."
                        else "No past events yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            items(state.visible, key = { it.reference }) { booking ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BookingCard(booking)
                    SecondaryButton(text = "View booking", onClick = { onViewBooking(booking.eventId) })
                }
            }

            item { SecondaryButton(text = "Reminder settings", onClick = onReminderSettings) }
        }
    }
}

/** Upcoming / Past switch: the selected half is navy. */
@Composable
private fun BookingTab(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .background(if (selected) Navy else White)
            .outlined()
            .clickable(role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) White else Color.Black
        )
    }
}

@Composable
private fun BookingCard(booking: BookingCardUi) {
    Column(
        modifier = Modifier.fillMaxWidth().outlined().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(booking.title, style = MaterialTheme.typography.titleSmall)
        Text(booking.dateLine, style = MaterialTheme.typography.bodySmall)
        Text(booking.detailsLine, style = MaterialTheme.typography.bodySmall)
        Text(booking.statusLine, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 659)
@Composable
private fun MyBookingsPreview() {
    CampusPassTheme {
        MyBookingsScreen(
            state = MyBookingsUiState(
                isLoading = false,
                upcoming = listOf(
                    BookingCardUi("SCPD-1027", "career-ready", "Career Ready Workshop", "27 Oct 2026 · 14:00–15:30",
                        "10 s-CPD points · Block F1 · Room F1A23", "Booked · SCPD-1027")
                )
            ),
            onTabSelected = {}, onViewBooking = {}, onReminderSettings = {}
        )
    }
}
