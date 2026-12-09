package com.example.campuspass.ui.club.event

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.ui.components.CampusAppBar
import com.example.campuspass.ui.components.CampusDivider
import com.example.campuspass.ui.components.PrimaryButton
import com.example.campuspass.ui.components.SecondaryButton
import com.example.campuspass.ui.components.outlined
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.SystemGrey
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White

@Composable
fun ClubEventRoute(onBack: () -> Unit, viewModel: ClubEventViewModel = viewModel(factory = ClubEventViewModel.Factory)) {
    val state by viewModel.uiState.collectAsState()
    ClubEventScreen(state, onBack, viewModel::onStartAttendance, viewModel::onCloseAttendance)
}

/** Club view of one event, in the same style as the student Figma screens. */
@Composable
fun ClubEventScreen(
    state: ClubEventUiState,
    onBack: () -> Unit,
    onStartAttendance: () -> Unit,
    onCloseAttendance: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(White)) {
        CampusAppBar(title = "Event", onBack = onBack)
        if (state.isLoading) return@Column
        if (state.notFound) {
            Text("This event no longer exists.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.padding(20.dp))
            return@Column
        }

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(state.title, style = MaterialTheme.typography.titleMedium)
                Text(state.dateLine, style = MaterialTheme.typography.bodyMedium)
                Text(state.location, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Text("${state.pointsLine} · ${state.statusLabel}", style = MaterialTheme.typography.titleSmall)
                if (state.isApproved) {
                    // Story C-04: published details cannot change
                    Text(
                        "Details are locked because the event is approved. Contact the s-CPD office to change or cancel it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            CampusDivider()

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Sign-ups", style = MaterialTheme.typography.titleSmall)
                Text(state.signUpLine, style = MaterialTheme.typography.bodyMedium)
            }

            CampusDivider()

            Text("Attendance", style = MaterialTheme.typography.titleSmall)
            when (state.attendance) {
                AttendanceState.NOT_STARTED -> {
                    Text(state.startHint, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    PrimaryButton(text = "Start attendance", onClick = onStartAttendance, enabled = state.canStart)
                }
                AttendanceState.OPEN -> {
                    state.liveCode?.let { LiveCodePanel(it) }
                    SecondaryButton(text = "Close attendance", onClick = onCloseAttendance)
                }
                AttendanceState.CLOSED -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().background(SystemGrey).outlined().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Attendance closed", style = MaterialTheme.typography.titleSmall)
                        state.finalCounts?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        Text("Further check-ins are rejected.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Checked in · ${state.attendees.size}", style = MaterialTheme.typography.titleSmall)
                if (state.attendees.isEmpty()) {
                    Text("No check-ins yet. They appear here within seconds.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                state.attendees.forEach { line ->
                    Column {
                        Text(line, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 10.dp))
                        CampusDivider()
                    }
                }
            }
        }
    }
}

/** Big QR code with the 6-character fallback code and a countdown to the next change. */
@Composable
private fun LiveCodePanel(code: LiveCodeUi) {
    Column(
        modifier = Modifier.fillMaxWidth().outlined().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(240.dp)) {
            QrCodeImage(text = code.qrText, contentDescription = "Attendance QR code", modifier = Modifier.fillMaxSize())
        }
        Text(
            text = code.code,
            fontSize = 32.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 6.sp,
            textAlign = TextAlign.Center
        )
        Text(
            "Code changes in ${code.secondsLeft}s · Students without a camera can type it",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 900)
@Composable
private fun ClubEventPreview() {
    CampusPassTheme {
        ClubEventScreen(
            state = ClubEventUiState(
                isLoading = false,
                title = "Career Ready Workshop",
                dateLine = "Fri 11 Dec 2026 · 14:00–15:30",
                location = "Block F1 · Room F1A23",
                pointsLine = "10 s-CPD points",
                statusLabel = "Approved",
                isApproved = true,
                signUpLine = "28 / 40 booked · 70% full",
                startHint = "You can start attendance from 13:45 on 11 Dec."
            ),
            onBack = {}, onStartAttendance = {}, onCloseAttendance = {}
        )
    }
}
