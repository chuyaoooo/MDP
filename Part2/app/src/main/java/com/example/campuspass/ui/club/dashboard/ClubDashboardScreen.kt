package com.example.campuspass.ui.club.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.ui.components.CampusAppBar
import com.example.campuspass.ui.components.PrimaryButton
import com.example.campuspass.ui.components.TextAction
import com.example.campuspass.ui.components.outlined
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.SystemGrey
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White

@Composable
fun ClubDashboardRoute(
    onCreateEvent: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onResubmit: (String) -> Unit,
    onOpenSubmission: (String) -> Unit = {},
    viewModel: ClubDashboardViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    ClubDashboardScreen(state, onCreateEvent, onOpenEvent, onResubmit, onOpenSubmission)
}

/** Club Figma frame "02 Club dashboard". */
@Composable
fun ClubDashboardScreen(
    state: ClubDashboardUiState,
    onCreateEvent: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onResubmit: (String) -> Unit = {},
    onOpenSubmission: (String) -> Unit = {}
) {
    Column(Modifier.fillMaxSize().background(White)) {
        CampusAppBar(title = "Club events")
        if (state.isLoading) return@Column

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text("Club officer · R2 · R6", style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
            item { Text(state.clubName, style = MaterialTheme.typography.headlineSmall) }
            item { Text(state.officerLine, style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
            item { PrimaryButton(text = "Create event", onClick = onCreateEvent) }
            item { Text(state.eventsHeading, style = MaterialTheme.typography.titleSmall) }

            if (state.events.isEmpty()) {
                item {
                    Text("No events yet. Create one and request s-CPD points for it.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }

            items(state.events, key = { it.id }) { event ->
                // Drafts reopen in the form; other events open their details
                ClubEventCard(
                    event,
                    onOpen = {
                        when {
                            event.isDraft -> onResubmit(event.id)
                            event.isSubmission -> onOpenSubmission(event.id)
                            else -> onOpenEvent(event.id)
                        }
                    },
                    onResubmit = { onResubmit(event.id) }
                )
            }

            item {
                Text(
                    "Submit drafts for university review. Only approved events appear in the student marketplace.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

/** Outlined card: title, date · time · code, and the status line in grey. */
@Composable
private fun ClubEventCard(event: ClubEventCardUi, onOpen: () -> Unit, onResubmit: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().background(White).outlined().clickable(onClick = onOpen).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(event.title, style = MaterialTheme.typography.titleSmall)
        Text(event.dateLine, style = MaterialTheme.typography.bodySmall)
        Text(event.statusLine, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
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

@Preview(showBackground = true, widthDp = 411, heightDp = 659)
@Composable
private fun ClubDashboardPreview() {
    CampusPassTheme {
        ClubDashboardScreen(
            state = ClubDashboardUiState(
                isLoading = false,
                clubName = "Photography Club",
                officerLine = "Maya Tan · Only your club's events are shown",
                eventsHeading = "Your events · 3 events",
                events = listOf(
                    ClubEventCardUi("1", "Campus Photo Walk", "27 Oct · 14:00–15:30 · PH-027", "Approved · Published · Locked", null),
                    ClubEventCardUi("2", "Night Photography", "30 Oct · 18:00–19:30 · PH-030", "Pending approval · Not published", null),
                    ClubEventCardUi("3", "Editing Clinic", "3 Nov · 14:00–15:00 · PH-103", "Draft · Not submitted", null)
                )
            ),
            onCreateEvent = {}, onOpenEvent = {}
        )
    }
}
