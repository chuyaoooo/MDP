package com.example.campuspass.ui.club.sync

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.ui.components.CampusAppBar
import com.example.campuspass.ui.components.outlined
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.SystemGrey
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White

@Composable
fun SyncStatusRoute(viewModel: SyncStatusViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    SyncStatusScreen(state)
}

/** Club Figma frame "08 Read-only sync status" (Attendance tab). */
@Composable
fun SyncStatusScreen(state: SyncStatusUiState) {
    Column(Modifier.fillMaxSize().background(White)) {
        CampusAppBar(title = "Attendance sync status")
        if (state.isLoading) return@Column

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Club officer · R3 · R4 · R5 · Read-only", style = MaterialTheme.typography.bodySmall, color = TextSecondary)

            if (!state.hasEvent) {
                Text(
                    "No event has reached check-in yet. Check-ins appear here once attendance starts.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                return@Column
            }

            Text(state.titleLine, style = MaterialTheme.typography.titleSmall)
            Column {
                Text(state.summaryLine, style = MaterialTheme.typography.bodySmall)
                Text(state.countsLine, style = MaterialTheme.typography.bodySmall)
            }

            if (state.records.isEmpty()) {
                Text("No check-ins yet.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            state.records.forEach { record ->
                InfoCard(background = White) {
                    Text(record.title, style = MaterialTheme.typography.titleSmall)
                    Text(record.detail, style = MaterialTheme.typography.bodySmall)
                }
            }

            InfoCard(background = SystemGrey, gap = 4.dp) {
                Text("Sync status", style = MaterialTheme.typography.titleSmall)
                Column {
                    Text("Student devices auto-sync when online.", style = MaterialTheme.typography.bodySmall)
                    Text("Club view only; no approval or retry needed.", style = MaterialTheme.typography.bodySmall)
                }
            }
            InfoCard(background = SystemGrey) {
                Text("Automated fraud checks", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Signed, encrypted records. Server checks event, time, device, credential and nonce; blocks replays. Invalid records earn no points.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text("Pending stays on-device; synced = server receipt.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

/** Outlined card with 12dp padding, as used for each record and note in the Figma. */
@Composable
private fun InfoCard(background: Color, gap: Dp = 8.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().background(background).outlined().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(gap),
        content = content
    )
}

@Preview(showBackground = true, widthDp = 411, heightDp = 731)
@Composable
private fun SyncStatusPreview() {
    CampusPassTheme {
        SyncStatusScreen(
            SyncStatusUiState(
                isLoading = false,
                hasEvent = true,
                titleLine = "Campus Photo Walk · PH-027",
                summaryLine = "27 Oct · 15:35 · 30 booked",
                countsLine = "25 synced · 2 pending · 1 system-invalid · 2 absent",
                records = listOf(
                    SyncRecordUi("Aisha Rahman · S1042 · Synced", "D-42 · 14:06 · Validated · +10 points"),
                    SyncRecordUi("Ben Lee · S1043 · Pending", "D-43 · 14:07 · Upload interrupted · Auto-retry"),
                    SyncRecordUi("Chen Wong · S1044 · System-invalid", "D-44 · 14:08 · Invalid venue signature · 0 points")
                )
            )
        )
    }
}
