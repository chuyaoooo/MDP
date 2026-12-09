package com.example.campuspass.ui.club.signin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.data.model.Club
import com.example.campuspass.ui.components.CampusAppBar
import com.example.campuspass.ui.components.CampusDivider
import com.example.campuspass.ui.components.CampusTextField
import com.example.campuspass.ui.components.PrimaryButton
import com.example.campuspass.ui.components.outlined
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.Navy
import com.example.campuspass.ui.theme.SystemGrey
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White

@Composable
fun ClubSignInRoute(
    onSignedIn: () -> Unit,
    onStudentSignIn: () -> Unit,
    viewModel: ClubSignInViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    ClubSignInScreen(
        state = state,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onContinue = { viewModel.onContinue(onSignedIn) },
        onStudentSignIn = onStudentSignIn
    )
}

/** Club Figma frame "01 Club sign-in". */
@Composable
fun ClubSignInScreen(
    state: ClubSignInUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onContinue: () -> Unit,
    onStudentSignIn: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(White).statusBarsPadding()) {
        CampusAppBar(title = "CampusPass")

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("University account · R6", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text("University sign-in", style = MaterialTheme.typography.headlineSmall)

            SmallField("University email") {
                CampusTextField(
                    value = state.email, onValueChange = onEmailChange, placeholder = "maya@nottingham.edu.my", height = 40.dp,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
                )
            }
            SmallField("Password") {
                CampusTextField(
                    value = state.password, onValueChange = onPasswordChange, placeholder = "••••••••••••", height = 40.dp,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done)
                )
            }

            RoleCard(club = state.club, lookedUp = state.lookedUp)

            state.errorMessage?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            PrimaryButton(text = "Continue as club officer", onClick = onContinue, enabled = state.canContinue)

            Text(
                "Roles are assigned by the university, not by you. Contact admin to request an access review.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Text(
                "Forgot password?",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Single-item bottom bar from Figma; tapping it returns to the student sign-in
        Column(Modifier.background(White)) {
            CampusDivider()
            Box(
                modifier = Modifier.fillMaxWidth().height(56.dp).clickable(onClick = onStudentSignIn),
                contentAlignment = Alignment.Center
            ) {
                Text("University sign-in", style = MaterialTheme.typography.bodySmall)
            }
            Box(Modifier.fillMaxWidth().background(SystemGrey).navigationBarsPadding())
        }
    }
}

/** Label 12sp above a 40dp input, 5dp apart (club Figma form fields). */
@Composable
private fun SmallField(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        content()
    }
}

/** "Club access · university directory" card showing the role the directory gives this email. */
@Composable
private fun RoleCard(club: Club?, lookedUp: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth().background(White).outlined().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Club access · university directory", style = MaterialTheme.typography.titleSmall)
        when {
            club != null -> {
                Text(
                    text = "● Club officer · ${club.name}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = White,
                    modifier = Modifier.fillMaxWidth().background(Navy).padding(8.dp)
                )
                Text("Access limited to ${club.name}", style = MaterialTheme.typography.bodyMedium)
                Text("Club officer permissions only", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            lookedUp -> Text(
                "No club role found for this email. Students sign in on the student screen.",
                style = MaterialTheme.typography.bodyMedium
            )
            else -> Text(
                "Enter your university email to see your club role.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 731)
@Composable
private fun ClubSignInPreview() {
    CampusPassTheme {
        ClubSignInScreen(
            state = ClubSignInUiState(
                email = "club.careers@nottingham.edu.my",
                club = Club("careers", "Careers Service", "club.careers@nottingham.edu.my"),
                lookedUp = true
            ),
            onEmailChange = {}, onPasswordChange = {}, onContinue = {}, onStudentSignIn = {}
        )
    }
}
