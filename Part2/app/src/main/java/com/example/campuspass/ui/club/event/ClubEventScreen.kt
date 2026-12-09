package com.example.campuspass.ui.club.event

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.ui.components.CampusAppBar
import com.example.campuspass.ui.components.CampusDivider
import com.example.campuspass.ui.components.PrimaryButton
import com.example.campuspass.ui.components.SecondaryButton
import com.example.campuspass.ui.components.outlined
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.PlaceholderGrey
import com.example.campuspass.ui.theme.SystemGrey
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White

/** Dark outline Figma uses around the QR. */
private val QrBorder = Color(0xFF444444)

@Composable
fun ClubEventRoute(
    onExpandQr: () -> Unit = {},
    viewModel: ClubEventViewModel = viewModel(factory = ClubEventViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsState()
    ClubEventScreen(
        state = state,
        onStartAttendance = viewModel::onStartAttendance,
        onCloseAttendance = viewModel::onCloseAttendance,
        onExpandQr = onExpandQr,
        onOpenRoster = viewModel::onOpenRoster,
        onDismissRoster = viewModel::onDismissRoster
    )
}

/** Club Figma frame "06 Live attendance". */
@Composable
fun ClubEventScreen(
    state: ClubEventUiState,
    onStartAttendance: () -> Unit,
    onCloseAttendance: () -> Unit,
    onExpandQr: () -> Unit = {},
    onOpenRoster: () -> Unit = {},
    onDismissRoster: () -> Unit = {}
) {
    if (state.isRosterOpen) RosterDialog(state, onDismissRoster)

    Column(Modifier.fillMaxSize().background(White)) {
        CampusAppBar(title = "Live attendance")
        if (state.isLoading) return@Column
        if (state.notFound) {
            Text("This event no longer exists.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.padding(20.dp))
            return@Column
        }

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Club officer · R3 · R6", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text(state.titleLine, style = MaterialTheme.typography.titleMedium)
            Column {
                Text(state.approvedLine, style = MaterialTheme.typography.bodySmall)
                Text(state.timeVenueLine, style = MaterialTheme.typography.bodySmall)
            }

            VenueCodeCard(state, onExpandQr)

            // Story C-05: the club opens and closes check-in
            when (state.attendance) {
                AttendanceState.NOT_STARTED -> {
                    Text(state.startHint, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    PrimaryButton(text = "Start attendance", onClick = onStartAttendance, enabled = state.canStart)
                }
                AttendanceState.OPEN -> SecondaryButton(text = "Close attendance", onClick = onCloseAttendance)
                AttendanceState.CLOSED -> Text(
                    "Attendance closed. Further check-ins are rejected.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth().background(SystemGrey).outlined().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(state.rosterTitle, style = MaterialTheme.typography.titleSmall)
                Column {
                    Text(state.rosterValidatedLine, style = MaterialTheme.typography.bodySmall)
                    Text(state.rosterMissingLine, style = MaterialTheme.typography.bodySmall)
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().background(White).outlined().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Attendance status", style = MaterialTheme.typography.titleSmall)
                if (state.latestAttendee == null) {
                    Text("No check-ins yet. They appear here within seconds.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                } else {
                    Column {
                        Text(state.latestAttendee, style = MaterialTheme.typography.bodySmall)
                        state.latestValidation?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                    state.latestFooter?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
                }
            }

            SecondaryButton(text = "View booked roster", onClick = onOpenRoster)
        }
    }
}

/** Grey card with the QR on the left and its rotation status on the right. Tap the QR to enlarge it (Figma 07). */
@Composable
private fun VenueCodeCard(state: ClubEventUiState, onExpandQr: () -> Unit) {
    val live = state.liveCode
    Row(
        modifier = Modifier.fillMaxWidth().background(PlaceholderGrey).outlined().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(100.dp)
                .background(White)
                .border(2.dp, QrBorder)
                .then(if (live != null) Modifier.clickable(onClick = onExpandQr) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            if (live != null) {
                QrCodeImage(text = live.qrText, contentDescription = "Venue QR code, tap to enlarge", modifier = Modifier.fillMaxSize().padding(4.dp))
            } else {
                Text("[ QR ]", fontSize = 22.sp, color = QrBorder)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (live != null) {
                Text("Venue QR · ${ClubEventViewModel.countdown(live.secondsLeft)}", style = MaterialTheme.typography.titleSmall)
                Column {
                    Text("Rotates every 10 seconds.", style = MaterialTheme.typography.bodySmall)
                    Text("Expires at ${live.expiresAt}.", style = MaterialTheme.typography.bodySmall)
                    Text("Display only at venue.", style = MaterialTheme.typography.bodySmall)
                }
                // Typed fallback for phones that cannot scan
                Text("Code ${live.code}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
            } else {
                Text(
                    if (state.attendance == AttendanceState.CLOSED) "Venue QR · Closed" else "Venue QR · Off",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    if (state.attendance == AttendanceState.CLOSED) "Attendance has been closed." else "Start attendance to show the code.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

/** List of checked-in students for "View booked roster". */
@Composable
private fun RosterDialog(state: ClubEventUiState, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().background(White).outlined().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Booked roster", style = MaterialTheme.typography.titleLarge)
            Text(state.rosterTitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            if (state.rosterLines.isEmpty()) {
                Text("Nobody has checked in yet.", style = MaterialTheme.typography.bodyMedium)
            }
            state.rosterLines.forEach { line ->
                Column {
                    Text(line, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp))
                    CampusDivider()
                }
            }
            Text(state.rosterMissingLine, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            SecondaryButton(text = "Close", onClick = onDismiss)
        }
    }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 731)
@Composable
private fun ClubEventPreview() {
    CampusPassTheme {
        ClubEventScreen(
            state = ClubEventUiState(
                isLoading = false,
                titleLine = "Campus Photo Walk · Live",
                approvedLine = "University approved · PH-027 · 27 Oct 2026",
                timeVenueLine = "14:00–15:30 · Student Hub, Room 2.14",
                attendance = AttendanceState.OPEN,
                liveCode = LiveCodeUi("SCPD|walk|1|3FA91C", "3FA91C", 8, "14:06:30"),
                rosterTitle = "Roster · 30 booked / 30 capacity",
                rosterValidatedLine = "24 server-validated · 4 offline pending",
                rosterMissingLine = "2 not checked in · No manual points grant",
                latestAttendee = "Aisha Rahman · S1042 · Booking B-030",
                latestValidation = "System validation: offline pending",
                latestFooter = "Checked in 14:05 · Auto-sync pending · No club approval"
            ),
            onStartAttendance = {}, onCloseAttendance = {}
        )
    }
}
