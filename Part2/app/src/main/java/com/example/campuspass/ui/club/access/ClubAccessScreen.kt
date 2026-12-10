package com.example.campuspass.ui.club.access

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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.ui.components.CampusAppBar
import com.example.campuspass.ui.components.PrimaryButton
import com.example.campuspass.ui.components.SecondaryButton
import com.example.campuspass.ui.components.outlined
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.SystemGrey
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White

@Composable
fun ClubAccessRoute(onLoggedOut: () -> Unit, viewModel: ClubAccessViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    ClubAccessScreen(
        state = state,
        onRequestReview = viewModel::onRequestReview,
        onDismissReview = viewModel::onDismissReview,
        onLogout = {
            viewModel.onLogout()
            onLoggedOut()
        }
    )
}

/** Club Figma frame "09 Club access & audit" (Access tab). */
@Composable
fun ClubAccessScreen(
    state: ClubAccessUiState,
    onRequestReview: () -> Unit = {},
    onDismissReview: () -> Unit = {},
    onLogout: () -> Unit = {}
) {
    if (state.isReviewRequested) ReviewRequestedDialog(state.accountEmail, onDismissReview)

    Column(Modifier.fillMaxSize().background(White)) {
        CampusAppBar(title = "Roles & audit")
        if (state.isLoading) return@Column

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Club officer · R6 · R2 · R5", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text(state.scopeLine, style = MaterialTheme.typography.titleMedium)

            InfoCard(White) {
                Text("Who can access what?", style = MaterialTheme.typography.titleSmall)
                Column {
                    Text("Student: own bookings, attendance and points", style = MaterialTheme.typography.bodySmall)
                    Text("Club: own events, roster and attendance status", style = MaterialTheme.typography.bodySmall)
                }
                Column {
                    Text("Approver: approves events only", style = MaterialTheme.typography.bodySmall)
                    Text("University admin: role assignments", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "Server-enforced permissions. Attendance and points are validated automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            InfoCard(SystemGrey) {
                Text("Not permitted for club officers", style = MaterialTheme.typography.titleSmall)
                Text(
                    "No attendance approval or overrides, event self-approval, manual points, post-approval edits or other clubs’ data.",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (state.auditTitle.isNotEmpty()) {
                Text(state.auditTitle, style = MaterialTheme.typography.titleMedium)
                InfoCard(White) {
                    state.auditEntries.forEach { entry ->
                        Column {
                            Text(entry.header, style = MaterialTheme.typography.bodySmall)
                            Text(entry.detail, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            } else {
                Text("Audit log", style = MaterialTheme.typography.titleMedium)
                Text("Nothing recorded yet. Submitted events appear here.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }

            SecondaryButton(text = "Request university access review", onClick = onRequestReview)
            // Not in the Figma frame, but officers need a way to sign out
            SecondaryButton(text = "Log out", onClick = onLogout)
        }
    }
}

@Composable
private fun InfoCard(background: Color, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().background(background).outlined().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

@Composable
private fun ReviewRequestedDialog(email: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().background(White).outlined().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Access review requested", style = MaterialTheme.typography.titleLarge)
            Text(
                "The s-CPD office will check your club's role assignments and reply to $email. Your access does not change until they do.",
                style = MaterialTheme.typography.bodyMedium
            )
            PrimaryButton(text = "OK", onClick = onDismiss)
        }
    }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 731)
@Composable
private fun ClubAccessPreview() {
    CampusPassTheme {
        ClubAccessScreen(
            ClubAccessUiState(
                isLoading = false,
                scopeLine = "Photography Club only",
                auditTitle = "Audit log · PH-027",
                auditEntries = listOf(
                    AuditEntryUi("24 Oct 09:40 · Maya Tan", "Event submitted · 10 points requested"),
                    AuditEntryUi("24 Oct 10:15 · Dr Lim", "Event approved · “Venue and capacity verified.”"),
                    AuditEntryUi("27 Oct 15:35 · Attendance service", "Aisha auto-validated · +10 points · N-030")
                )
            )
        )
    }
}
