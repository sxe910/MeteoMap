package com.example.meteomap.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.meteomap.data.auth.AuthSessionProvider
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AuthMode {
    LOGIN,
    REGISTER
}

data class AuthUiState(
    val mode: AuthMode = AuthMode.LOGIN,
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authSessionProvider: AuthSessionProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun onModeChange(mode: AuthMode) {
        _uiState.update { it.copy(mode = mode, errorMessage = null) }
    }

    fun onEmailChange(email: String) {
        _uiState.update { it.copy(email = email, errorMessage = null) }
    }

    fun onPasswordChange(password: String) {
        _uiState.update { it.copy(password = password, errorMessage = null) }
    }

    fun submit() {
        val state = _uiState.value
        if (state.isLoading) return
        val email = state.email.trim()
        val password = state.password

        val validationError = validateInput(email, password)
        if (validationError != null) {
            _uiState.update { it.copy(errorMessage = validationError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = when (state.mode) {
                AuthMode.LOGIN -> authSessionProvider.signIn(email, password)
                AuthMode.REGISTER -> authSessionProvider.register(email, password)
            }
            result.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = mapAuthError(throwable)
                    )
                }
            }.onSuccess {
                // This ViewModel is Activity-scoped and survives logout. Wipe the typed
                // credentials so the next person on this device doesn't find the previous
                // user's email and password pre-filled one tap away from re-login.
                _uiState.value = AuthUiState()
            }
        }
    }

    private fun validateInput(email: String, password: String): String? {
        if (email.isBlank() || !EMAIL_REGEX.matches(email)) {
            return "Please enter a valid email address."
        }
        if (password.length < 6) {
            return "Password must be at least 6 characters."
        }
        return null
    }

    private fun mapAuthError(throwable: Throwable): String {
        return when (throwable) {
            is FirebaseNetworkException -> "No internet connection. Unable to reach Firebase."
            is FirebaseAuthException -> when (throwable.errorCode) {
                "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" ->
                    "Invalid email or password."
                "ERROR_EMAIL_ALREADY_IN_USE" ->
                    "An account with this email already exists."
                "ERROR_WEAK_PASSWORD" ->
                    "Password is too weak. Use at least 6 characters."
                "ERROR_INVALID_EMAIL" ->
                    "Invalid email format."
                else -> throwable.localizedMessage ?: "Authentication failed."
            }
            else -> throwable.localizedMessage ?: "Authentication failed."
        }
    }

    private companion object {
        // Same pattern as android.util.Patterns.EMAIL_ADDRESS, kept in pure Kotlin so the
        // ViewModel can be unit-tested on the JVM without Robolectric.
        val EMAIL_REGEX = Regex(
            """[a-zA-Z0-9+._%\-]{1,256}@[a-zA-Z0-9][a-zA-Z0-9\-]{0,64}(\.[a-zA-Z0-9][a-zA-Z0-9\-]{0,25})+"""
        )
    }
}
