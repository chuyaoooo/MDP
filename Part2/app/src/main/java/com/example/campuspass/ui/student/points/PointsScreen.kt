package com.example.campuspass.ui.student.points

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.ui.components.CampusAppBar
import com.example.campuspass.ui.components.CampusDivider
import com.example.campuspass.ui.components.outlined
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.Navy
import com.example.campuspass.ui.theme.PlaceholderGrey
import com.example.campuspass.ui.theme.SystemGrey
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White

@Composable
fun PointsRoute(viewModel: PointsViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    PointsScreen(state)
}

/** Figma frame "13 Points". */
@Composable
fun PointsScreen(state: PointsUiState) {
    Column(Modifier.fillMaxSize().background(White)) {
        CampusAppBar(title = "My s-CPD points")
        if (state.isLoading) return@Column

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().background(SystemGrey).outlined().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("${state.earned} / ${state.target} points", style = MaterialTheme.typography.headlineMedium)
                    Text("Annual s-CPD target · ${state.academicYear}", style = MaterialTheme.typography.bodyMedium)
                    ProgressBar(state.progress)
                    Text(state.summaryLine, style = MaterialTheme.typography.bodySmall)
                    if (state.pending > 0) {
                        Text(
                            "+${state.pending} points pending verification",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            item {
                Text(
                    "Points history",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }

            if (state.history.isEmpty()) {
                item {
                    Text(
                        "No points yet. Attend a booked event and check in to earn points.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            }

            items(state.history, key = { it.reference }) { entry -> PointsEntry(entry) }

            item {
                Text(
                    "Booked events appear here once attendance has been confirmed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }
        }
    }
}

/** Grey bar with the earned part in navy. */
@Composable
private fun ProgressBar(progress: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(14.dp)
            .background(PlaceholderGrey)
            .semantics { contentDescription = "${(progress * 100).toInt()} percent of target" }
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(Navy))
    }
}

@Composable
private fun PointsEntry(entry: PointsEntryUi) {
    Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(entry.title, style = MaterialTheme.typography.titleSmall)
                Text(entry.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Text(
                text = entry.pointsText,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (entry.counts) Color.Black else TextSecondary
            )
        }
        CampusDivider()
    }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 659)
@Composable
private fun PointsPreview() {
    CampusPassTheme {
        PointsScreen(
            PointsUiState(
                isLoading = false, earned = 35, target = 100, academicYear = "2026–27",
                history = listOf(
                    PointsEntryUi("1", "CV Essentials", "20 Oct 2026 · Attended", "+10", true),
                    PointsEntryUi("2", "Interview Practice", "15 Oct 2026 · Attended", "+15", true),
                    PointsEntryUi("3", "Teamwork Workshop", "8 Oct 2026 · Pending verification", "+10", false)
                )
            )
        )
    }
}
