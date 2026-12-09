package com.example.campuspass.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.model.Role
import com.example.campuspass.data.repository.AuthRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Everything the login screen needs to draw itself. */
data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val errorMessage: String? = null,
    val isLoading: Boolean = false
)

/**
 * Holds the login form state and validation, so the screen itself only draws.
 * The real sign-in call (Firebase Auth) will be plugged into [onLoginClick] by the backend work.
 */
class LoginViewModel(
    private val auth: AuthRepository = AppContainer.authRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value.trim(), errorMessage = null) }

    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value, errorMessage = null) }

    /** Checks the form, signs in, and tells the screen which role signed in (student or club). */
    fun onLoginClick(onSuccess: (Role) -> Unit) {
        val state = _uiState.value
        val error = validate(state.email, state.password)
        if (error != null) {
            _uiState.update { it.copy(errorMessage = error) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            auth.signIn(state.email, state.password)
                .onSuccess { account ->
                    _uiState.update { it.copy(isLoading = false) }
                    onSuccess(account.role)
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Sign-in failed. Try again.") }
                }
        }
    }

    companion object {
        /** Returns an error message, or null when the details are acceptable. */
        fun validate(email: String, password: String): String? = when {
            email.isBlank() || password.isBlank() -> "Enter your email and password."
            !email.endsWith("@nottingham.edu.my", ignoreCase = true) -> "Use your university email (@nottingham.edu.my)."
            password.length < 6 -> "Password must be at least 6 characters."
            else -> null
        }
    }
}
