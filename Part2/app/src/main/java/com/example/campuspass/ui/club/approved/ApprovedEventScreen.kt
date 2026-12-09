package com.example.campuspass.ui.club.approved

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.ui.components.CampusAppBar
import com.example.campuspass.ui.components.DisabledButton
import com.example.campuspass.ui.components.SecondaryButton
import com.example.campuspass.ui.components.outlined
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.PlaceholderGrey
import com.example.campuspass.ui.theme.SystemGrey
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White

@Composable
fun ApprovedEventRoute(
    onViewAttendance: () -> Unit,
    viewModel: ApprovedEventViewModel = viewModel(factory = ApprovedEventViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsState()
    ApprovedEventScreen(state, onViewAttendance)
}

/** Club Figma frame "05 Approved & locked". */
@Composable
fun ApprovedEventScreen(state: ApprovedEventUiState, onViewAttendance: () -> Unit) {
    Column(Modifier.fillMaxSize().background(White)) {
        CampusAppBar(title = "Approved event")
        if (state.isLoading) return@Column
        if (state.notFound) {
            Text("This event no longer exists.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.padding(20.dp))
            return@Column
        }

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Club officer · R2 · R6", style = MaterialTheme.typography.bodySmall, color = TextSecondary)

            Box(Modifier.fillMaxWidth().height(80.dp).background(PlaceholderGrey), contentAlignment = Alignment.Center) {
                Text("Event image", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(state.title, style = MaterialTheme.typography.titleMedium)
                Text(state.clubLine, style = MaterialTheme.typography.bodySmall)
                Text(state.dateLine, style = MaterialTheme.typography.bodyMedium)
                Text(state.location, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Text(state.detailsLine, style = MaterialTheme.typography.bodySmall)
            }

            // Story C-04: nothing can be edited once the s-CPD office approves the event
            Column(
                modifier = Modifier.fillMaxWidth().background(SystemGrey).outlined().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Approved · Published · All fields locked", style = MaterialTheme.typography.titleSmall)
                Text(
                    "No changes after approval: title, time, venue, capacity, category and points are read-only.",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Column {
                Text(state.approvedLine, style = MaterialTheme.typography.bodySmall)
                Text(state.authorisedLine, style = MaterialTheme.typography.bodySmall)
            }

            DisabledButton(text = "Edit unavailable · approved event is locked")
            SecondaryButton(text = "View roster & attendance", onClick = onViewAttendance)

            Text(
                "Lock enforced by the server for every role. No post-approval edits or points changes.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 659)
@Composable
private fun ApprovedEventPreview() {
    CampusPassTheme {
        ApprovedEventScreen(
            state = ApprovedEventUiState(
                isLoading = false,
                title = "Campus Photo Walk",
                clubLine = "Photography Club · PH-027",
                dateLine = "Tue 27 Oct 2026 · 14:00–15:30",
                location = "Student Hub · Room 2.14",
                detailsLine = "Capacity 30 · Creative arts · 10 s-CPD points",
                approvedLine = "Approved by Dr Lim · 24 Oct 2026, 10:15",
                authorisedLine = "10 points authorised · Visible to students"
            ),
            onViewAttendance = {}
        )
    }
}
