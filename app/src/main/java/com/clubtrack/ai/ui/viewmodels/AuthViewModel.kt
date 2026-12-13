package com.clubtrack.ai.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.clubtrack.ai.data.auth.AuthManager
import com.clubtrack.ai.data.models.User
import com.clubtrack.ai.data.repository.ClubRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val fullName: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val currentUser: User? = null
)

class AuthViewModel(
    private val authManager: AuthManager,
    private val repository: ClubRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AuthUiState(currentUser = authManager.getCurrentUserSnapshot())
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.loggedInUser.collect { user ->
                _uiState.value = _uiState.value.copy(currentUser = user)
            }
        }
    }

    fun onEmailChange(email: String) {
        _uiState.value = _uiState.value.copy(email = email, errorMessage = null)
    }

    fun onPasswordChange(password: String) {
        _uiState.value = _uiState.value.copy(password = password, errorMessage = null)
    }

    fun onConfirmPasswordChange(confirmPass: String) {
        _uiState.value = _uiState.value.copy(confirmPassword = confirmPass, errorMessage = null)
    }

    fun onFullNameChange(fullName: String) {
        _uiState.value = _uiState.value.copy(fullName = fullName, errorMessage = null)
    }

    fun login(onSuccess: () -> Unit) {
        val currentState = _uiState.value
        _uiState.value = currentState.copy(isLoading = true, errorMessage = null)

        viewModelScope.launch {
            val result = authManager.login(currentState.email, currentState.password)
            result.onSuccess { user ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    currentUser = user,
                    password = "",
                    confirmPassword = "",
                    errorMessage = null
                )
                onSuccess()
            }.onFailure { exception ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = exception.message ?: "Login failed."
                )
            }
        }
    }

    fun register(onSuccess: () -> Unit) {
        val currentState = _uiState.value
        _uiState.value = currentState.copy(isLoading = true, errorMessage = null)

        viewModelScope.launch {
            val result = authManager.register(
                currentState.fullName,
                currentState.email,
                currentState.password,
                currentState.confirmPassword
            )
            result.onSuccess { user ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    currentUser = user,
                    password = "",
                    confirmPassword = "",
                    errorMessage = null
                )
                onSuccess()
            }.onFailure { exception ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = exception.message ?: "Registration failed."
                )
            }
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        authManager.logout()
        _uiState.value = AuthUiState()
        onLoggedOut()
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }
}

class AuthViewModelFactory(
    private val authManager: AuthManager,
    private val repository: ClubRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return AuthViewModel(authManager, repository) as T
    }
}
