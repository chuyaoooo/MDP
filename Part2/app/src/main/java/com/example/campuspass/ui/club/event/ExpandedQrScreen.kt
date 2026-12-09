package com.example.campuspass.ui.club.event

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.data.model.AttendanceState
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.TextPrimary
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White

/** Full-screen venue QR, opened by tapping the QR on the live attendance screen. */
@Composable
fun ExpandedQrRoute(
    onClose: () -> Unit,
    viewModel: ClubEventViewModel = viewModel(factory = ClubEventViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsState()
    BackHandler(onBack = onClose)

    // Keep the screen awake while the code is on display at the venue
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    ExpandedQrScreen(state = state, onClose = onClose)
}

/** Club Figma frame "07 Expanded QR & timer": 315dp QR with the countdown 24dp below it. */
@Composable
fun ExpandedQrScreen(state: ClubEventUiState, onClose: () -> Unit = {}) {
    val live = state.liveCode
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(White)
            // Tap anywhere to go back to the live attendance screen
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (live != null) {
            Box(Modifier.size(315.dp)) {
                QrCodeImage(text = live.qrText, contentDescription = "Venue QR code", modifier = Modifier.fillMaxSize())
            }
            Text(
                text = ClubEventViewModel.countdown(live.secondsLeft),
                fontSize = 32.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
        } else if (!state.isLoading) {
            Text(
                text = if (state.attendance == AttendanceState.CLOSED) "Attendance has been closed." else "Attendance is not open.",
                style = MaterialTheme.typography.titleMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(20.dp)
            )
            Text("Tap to go back", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 731)
@Composable
private fun ExpandedQrPreview() {
    CampusPassTheme {
        ExpandedQrScreen(
            state = ClubEventUiState(
                isLoading = false,
                attendance = AttendanceState.OPEN,
                liveCode = LiveCodeUi("SCPD|walk|1|3FA91C", "3FA91C", 8, "14:06:30")
            )
        )
    }
}
