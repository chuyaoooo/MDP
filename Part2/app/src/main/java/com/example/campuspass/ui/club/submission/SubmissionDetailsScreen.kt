package com.example.campuspass.ui.club.submission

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
import com.example.campuspass.ui.components.DisabledButton
import com.example.campuspass.ui.components.PrimaryButton
import com.example.campuspass.ui.components.SecondaryButton
import com.example.campuspass.ui.components.outlined
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.SystemGrey
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White

@Composable
fun SubmissionDetailsRoute(
    onBackToEvents: () -> Unit,
    onResubmit: () -> Unit,
    viewModel: SubmissionDetailsViewModel = viewModel(factory = SubmissionDetailsViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsState()
    SubmissionDetailsScreen(state, onBackToEvents, onResubmit)
}

/** Club Figma frame "04 Await university decision" (also used for rejected requests). */
@Composable
fun SubmissionDetailsScreen(state: SubmissionDetailsUiState, onBackToEvents: () -> Unit, onResubmit: () -> Unit) {
    Column(Modifier.fillMaxSize().background(White)) {
        CampusAppBar(title = "Submission details")
        if (state.isLoading) return@Column
        if (state.notFound) {
            Text("This request no longer exists.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.padding(20.dp))
            return@Column
        }

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Club officer · R2", style = MaterialTheme.typography.bodySmall, color = TextSecondary)

            Column(
                modifier = Modifier.fillMaxWidth().background(SystemGrey).outlined().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(state.statusTitle, style = MaterialTheme.typography.titleSmall)
                Text(state.statusBody, style = MaterialTheme.typography.bodySmall)
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(state.title, style = MaterialTheme.typography.titleMedium)
                Text(state.clubLine, style = MaterialTheme.typography.bodySmall)
                Text(state.dateLine, style = MaterialTheme.typography.bodyMedium)
                Text(state.location, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Text(state.capacityLine, style = MaterialTheme.typography.bodySmall)
            }

            Column(
                modifier = Modifier.fillMaxWidth().background(White).outlined().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Submission received", style = MaterialTheme.typography.titleSmall)
                Column {
                    Text(state.submittedLine, style = MaterialTheme.typography.bodySmall)
                    Text(state.requestedLine, style = MaterialTheme.typography.bodySmall)
                }
                Text(state.approverLine, style = MaterialTheme.typography.bodySmall)
            }

            Text(state.explanation, style = MaterialTheme.typography.bodyMedium)

            if (state.isRejected) {
                PrimaryButton(text = "Submit a new request", onClick = onResubmit)
            } else {
                DisabledButton(text = "Awaiting decision")
            }
            SecondaryButton(text = "Back to club events", onClick = onBackToEvents)
        }
    }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 659)
@Composable
private fun SubmissionDetailsPreview() {
    CampusPassTheme {
        SubmissionDetailsScreen(
            state = SubmissionDetailsUiState(
                isLoading = false,
                statusTitle = "Pending approval · Not published yet",
                statusBody = "Students cannot discover or book this event.",
                title = "Campus Photo Walk",
                clubLine = "Photography Club · PH-027",
                dateLine = "Tue 27 Oct 2026 · 14:00–15:30",
                location = "Student Hub · Room 2.14",
                capacityLine = "Capacity 30 · Creative arts",
                submittedLine = "Maya Tan · 24 Oct 2026, 09:40",
                requestedLine = "Requested: 10 s-CPD points",
                approverLine = "Assigned approver: Dr Lim",
                explanation = "Awaiting university review. Your club cannot approve its own event or publish it directly."
            ),
            onBackToEvents = {}, onResubmit = {}
        )
    }
}
