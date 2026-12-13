package com.example.campuspass.ui

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.campuspass.data.model.Role
import com.example.campuspass.data.repository.InMemoryAuthRepository
import com.example.campuspass.ui.login.LoginRoute
import com.example.campuspass.ui.login.LoginViewModel
import com.example.campuspass.ui.theme.CampusPassTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * UI tests for the login screen, driven like a user would: typing into the fields and tapping
 * the button. Uses the real ViewModel with the in-memory sign-in, so no network is needed.
 */
@RunWith(AndroidJUnit4::class)
class LoginFlowTest {

    @get:Rule
    val rule = createComposeRule()

    private var signedInAs: Role? = null

    private fun showLogin() {
        rule.setContent {
            CampusPassTheme {
                LoginRoute(onLoginSuccess = { signedInAs = it }, viewModel = LoginViewModel(InMemoryAuthRepository()))
            }
        }
    }

    private fun typeAndSubmit(email: String, password: String) {
        val fields = rule.onAllNodes(hasSetTextAction())
        fields[0].performTextInput(email)
        fields[1].performTextInput(password)
        rule.onNodeWithText("Log in").performClick()
    }

    @Test
    fun nonUniversityEmail_showsAnErrorAndDoesNotSignIn() {
        showLogin()
        typeAndSubmit("alex@gmail.com", "campus123")
        rule.onNodeWithText("Use your university email", substring = true).assertExists()
        assertEquals(null, signedInAs)
    }

    @Test
    fun emptyForm_asksForEmailAndPassword() {
        showLogin()
        rule.onNodeWithText("Log in").performClick()
        rule.onNodeWithText("Enter your email and password.").assertExists()
    }

    @Test
    fun universityStudentAccount_signsIntoTheStudentApp() {
        showLogin()
        typeAndSubmit("alex.morgan@nottingham.edu.my", "campus123")
        rule.waitUntil(5_000) { signedInAs != null }
        assertEquals(Role.STUDENT, signedInAs)
        assertEquals(0, rule.onAllNodesWithText("Use your university email", substring = true).fetchSemanticsNodes().size)
    }
}
