package com.example.campuspass.ui.club.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.Club
import com.example.campuspass.data.model.Role
import com.example.campuspass.data.repository.AuthRepository
import com.example.campuspass.data.repository.ClubRepository
import com.example.campuspass.ui.login.LoginViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ClubSignInUiState(
    val email: String = "",
    val password: String = "",
    /** The club found in the university directory for this email, if any. */
    val club: Club? = null,
    val lookedUp: Boolean = false,
    val errorMessage: String? = null,
    val isLoading: Boolean = false
) {
    val canContinue: Boolean get() = club != null && password.isNotBlank() && !isLoading
}

/**
 * Club officer sign-in (R6, stories C-01 and A-03). The role comes from the university's
 * directory: the officer cannot pick it, the app only shows what the directory says.
 */
class ClubSignInViewModel(
    private val auth: AuthRepository = AppContainer.authRepository,
    private val clubs: ClubRepository = AppContainer.clubRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ClubSignInUiState())
    val uiState: StateFlow<ClubSignInUiState> = _uiState.asStateFlow()
    private var lookup: Job? = null

    fun onEmailChange(value: String) {
        val email = value.trim()
        _uiState.update { it.copy(email = email, club = null, lookedUp = false, errorMessage = null) }
        lookup?.cancel()
        if (!email.endsWith("@nottingham.edu.my", ignoreCase = true)) return
        lookup = viewModelScope.launch {
            val club = clubs.clubForEmail(email)
            _uiState.update { if (it.email == email) it.copy(club = club, lookedUp = true) else it }
        }
    }

    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value, errorMessage = null) }

    fun onContinue(onSuccess: () -> Unit) {
        val state = _uiState.value
        LoginViewModel.validate(state.email, state.password)?.let { error ->
            _uiState.update { it.copy(errorMessage = error) }
            return
        }
        if (state.club == null) {
            _uiState.update { it.copy(errorMessage = "This account has no club role. Use the student sign-in instead.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            auth.signIn(state.email, state.password)
                .onSuccess { account ->
                    _uiState.update { it.copy(isLoading = false) }
                    if (account.role == Role.CLUB) onSuccess()
                    else {
                        // Signed in, but the university record says student: do not let them in here (C-01)
                        auth.signOut()
                        _uiState.update { it.copy(errorMessage = "This account has no club role.") }
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Sign-in failed.") } }
        }
    }
}
