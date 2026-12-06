package com.example.campuspass.ui.student.profile

import androidx.compose.foundation.background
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.ui.components.CampusAppBar
import com.example.campuspass.ui.components.CampusDivider
import com.example.campuspass.ui.components.SecondaryButton
import com.example.campuspass.ui.components.outlined
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.PlaceholderGrey
import com.example.campuspass.ui.theme.SystemGrey
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White

@Composable
fun ProfileRoute(
    onReminderSettings: () -> Unit,
    onLogout: () -> Unit,
    viewModel: ProfileViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    ProfileScreen(
        state = state,
        onReminderSettings = onReminderSettings,
        onHelp = viewModel::onOpenHelp,
        onDismissHelp = viewModel::onDismissHelp,
        onLogout = onLogout
    )
}

/** Figma frame "09 Profile". */
@Composable
fun ProfileScreen(
    state: ProfileUiState,
    onReminderSettings: () -> Unit,
    onHelp: () -> Unit,
    onDismissHelp: () -> Unit,
    onLogout: () -> Unit
) {
    if (state.isHelpOpen) HelpDialog(onDismissHelp)

    Column(Modifier.fillMaxSize().background(White)) {
        CampusAppBar(title = "Profile")
        if (state.isLoading) return@Column

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(72.dp).background(PlaceholderGrey))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(state.name, style = MaterialTheme.typography.titleLarge)
                    Text(state.studentIdLine, style = MaterialTheme.typography.bodySmall)
                    Text(state.email, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }

            CampusDivider()

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(state.course, style = MaterialTheme.typography.titleSmall)
                Text(state.yearLine, style = MaterialTheme.typography.bodyMedium)
                Text(state.academicYearLine, style = MaterialTheme.typography.bodyMedium)
            }

            Column(
                modifier = Modifier.fillMaxWidth().background(SystemGrey).outlined().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(state.pointsLine, style = MaterialTheme.typography.titleSmall)
                Text(state.activityLine, style = MaterialTheme.typography.bodySmall)
            }

            SecondaryButton(text = "Reminder settings", onClick = onReminderSettings)
            SecondaryButton(text = "Help & support", onClick = onHelp)
            SecondaryButton(text = "Log out", onClick = onLogout)
        }
    }
}

/** Simple help panel: who to contact about s-CPD points. */
@Composable
private fun HelpDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().background(White).outlined().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Help & support", style = MaterialTheme.typography.titleLarge)
            Text(
                "Missing points or a check-in problem? Contact the s-CPD office with your booking reference.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text("s-CPD office · Student Services Centre", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            SecondaryButton(text = "Close", onClick = onDismiss)
        }
    }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 659)
@Composable
private fun ProfilePreview() {
    CampusPassTheme {
        ProfileScreen(
            state = ProfileUiState(
                isLoading = false,
                name = "Alex Morgan",
                studentIdLine = "Student ID: 2401836",
                email = "alex.morgan@nottingham.edu.my",
                course = "BA Business Management",
                yearLine = "Year 2 · School of Business",
                academicYearLine = "Academic year: 2026–27",
                pointsLine = "35 / 100 s-CPD points",
                activityLine = "2 upcoming bookings · 3 attended events"
            ),
            onReminderSettings = {}, onHelp = {}, onDismissHelp = {}, onLogout = {}
        )
    }
}
