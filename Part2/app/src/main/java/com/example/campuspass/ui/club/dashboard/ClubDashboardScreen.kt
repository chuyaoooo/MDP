package com.example.campuspass.ui.club.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.ui.components.CampusAppBar
import com.example.campuspass.ui.components.PrimaryButton
import com.example.campuspass.ui.components.TextAction
import com.example.campuspass.ui.components.outlined
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.Navy
import com.example.campuspass.ui.theme.SystemGrey
import com.example.campuspass.ui.theme.TextPrimary
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White

@Composable
fun ClubDashboardRoute(
    onCreateEvent: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onResubmit: (String) -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: ClubDashboardViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    ClubDashboardScreen(
        state = state,
        onCreateEvent = onCreateEvent,
        onOpenEvent = onOpenEvent,
        onResubmit = onResubmit,
        onLogout = {
            viewModel.onLogout()
            onLoggedOut()
        }
    )
}

/** Club home screen, designed in the same style as the student Figma screens. */
@Composable
fun ClubDashboardScreen(
    state: ClubDashboardUiState,
    onCreateEvent: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onLogout: () -> Unit,
    onResubmit: (String) -> Unit = {}
) {
    Column(Modifier.fillMaxSize().background(White)) {
        CampusAppBar(title = "Club dashboard", actionLabel = "Log out", onAction = onLogout)
        if (state.isLoading) return@Column

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.padding(bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(state.clubName, style = MaterialTheme.typography.headlineSmall)
                        Text("Signed in as ${state.email}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    PrimaryButton(text = "Create event", onClick = onCreateEvent)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Your events", style = MaterialTheme.typography.titleSmall)
                        Text(state.summary, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }

            if (state.events.isEmpty()) {
                item {
                    Text(
                        "No events yet. Create one and request s-CPD points for it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            items(state.events, key = { it.id }) { event ->
                ClubEventCard(event, onOpen = { onOpenEvent(event.id) }, onResubmit = { onResubmit(event.id) })
            }
        }
    }
}

@Composable
private fun ClubEventCard(event: ClubEventCardUi, onOpen: () -> Unit, onResubmit: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().outlined().clickable(onClick = onOpen).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(event.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            StatusChip(event.statusLabel, highlighted = event.isApproved)
        }
        Text(event.dateLine, style = MaterialTheme.typography.bodySmall)
        Text(event.detailLine, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        event.rejectionReason?.let { reason ->
            Column(
                modifier = Modifier.fillMaxWidth().background(SystemGrey).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Reason: $reason", style = MaterialTheme.typography.bodySmall)
                TextAction(text = "Submit a new request", onClick = onResubmit)
            }
        }
    }
}

/** Small outlined label; navy for approved events. */
@Composable
private fun StatusChip(label: String, highlighted: Boolean) {
    Box(
        Modifier
            .background(if (highlighted) Navy else White)
            .outlined()
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (highlighted) White else TextPrimary
        )
    }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 731)
@Composable
private fun ClubDashboardPreview() {
    CampusPassTheme {
        ClubDashboardScreen(
            state = ClubDashboardUiState(
                isLoading = false,
                clubName = "Careers Service",
                email = "club.careers@nottingham.edu.my",
                summary = "1 approved · 1 pending approval · 1 rejected",
                events = listOf(
                    ClubEventCardUi("1", "Career Ready Workshop", "11 Dec 2026 · 14:00–15:30", "Approved", true, "28 / 40 booked · Details locked", null),
                    ClubEventCardUi("2", "LinkedIn Profile Clinic", "23 Dec 2026 · 13:00–14:00", "Pending approval", false, "5 s-CPD points requested · Waiting for the s-CPD office", null),
                    ClubEventCardUi("3", "Networking Night", "18 Dec 2026 · 18:00–18:30", "Rejected", false, "20 s-CPD points requested", "20 points is too high for a 30-minute session.")
                )
            ),
            onCreateEvent = {}, onOpenEvent = {}, onLogout = {}
        )
    }
}
