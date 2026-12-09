package com.example.campuspass.ui.student.leaderboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.ui.components.CampusAppBar
import com.example.campuspass.ui.components.CampusDivider
import com.example.campuspass.ui.components.CampusToggle
import com.example.campuspass.ui.components.outlined
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.SystemGrey
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White

/** Highlight for the signed-in student's row, from Figma. */
private val YouRowGrey = Color(0xFFE5E5E5)

@Composable
fun LeaderboardRoute(viewModel: LeaderboardViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    LeaderboardScreen(state, viewModel::onVisibilityChange)
}

/** Figma frame "14 Leaderboard". */
@Composable
fun LeaderboardScreen(state: LeaderboardUiState, onVisibilityChange: (Boolean) -> Unit) {
    Column(Modifier.fillMaxSize().background(White)) {
        CampusAppBar(title = "Leaderboard")
        if (state.isLoading) return@Column

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(state.courseLine, style = MaterialTheme.typography.titleSmall)
                Text(state.batchLine, style = MaterialTheme.typography.bodyMedium)
            }

            Column(
                modifier = Modifier.fillMaxWidth().background(SystemGrey).outlined().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Your position · ${state.yourName}", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${state.yourRank} of ${state.totalStudents}", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                    Text("${state.yourPoints} points", style = MaterialTheme.typography.headlineMedium)
                }
                Text(state.targetLine, style = MaterialTheme.typography.bodySmall)
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("s-CPD points ranking", style = MaterialTheme.typography.titleMedium)
                Column {
                    TableRow("Rank", "Student", "Points", header = true)
                    state.rows.forEach { row ->
                        TableRow(
                            rank = row.rank.toString(),
                            name = if (row.isYou) "${row.name} (you)" else row.name,
                            points = row.points.toString(),
                            isYou = row.isYou
                        )
                    }
                }
            }

            Text(
                "Top ${LeaderboardViewModel.TOP} · Same course and batch · Credited points only",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            // Opt-out from story S-14 / feature F-03
            CampusDivider()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Show me on the leaderboard", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (state.isVisible) "Classmates can see your name and points."
                        else "You are hidden from classmates. Only you can see your position.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                CampusToggle(checked = state.isVisible, onCheckedChange = onVisibilityChange)
            }
        }
    }
}

/** One table row: 28dp header in grey text, or a 42dp student row (yours highlighted and bold). */
@Composable
private fun TableRow(rank: String, name: String, points: String, header: Boolean = false, isYou: Boolean = false) {
    val style = if (header) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium
    val color = if (header) TextSecondary else MaterialTheme.typography.bodyMedium.color
    val weight = if (isYou) FontWeight.Bold else FontWeight.Normal
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (header) 28.dp else 42.dp)
                .background(if (isYou) YouRowGrey else White)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(rank, style = style, color = color, fontWeight = weight, modifier = Modifier.width(32.dp))
            Text(name, style = style, color = color, fontWeight = weight, modifier = Modifier.weight(1f))
            Text(points, style = style, color = color, fontWeight = weight, textAlign = TextAlign.End, modifier = Modifier.width(50.dp))
        }
        CampusDivider()
    }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 900)
@Composable
private fun LeaderboardPreview() {
    CampusPassTheme {
        LeaderboardScreen(
            LeaderboardUiState(
                isLoading = false,
                courseLine = "Course: BA Business Management",
                batchLine = "Batch: Year 2 · 2026–27",
                yourName = "Alex Morgan", yourRank = 4, totalStudents = 6, yourPoints = 35,
                targetLine = "35 / 100 annual s-CPD target · 2026–27",
                rows = listOf(
                    RankRow(1, "Priya Shah", 65, false), RankRow(2, "Daniel Lee", 50, false),
                    RankRow(3, "Sofia Tan", 40, false), RankRow(4, "Alex Morgan", 35, true),
                    RankRow(5, "Jamie Wong", 30, false), RankRow(6, "Sam Taylor", 20, false)
                )
            ),
            onVisibilityChange = {}
        )
    }
}
