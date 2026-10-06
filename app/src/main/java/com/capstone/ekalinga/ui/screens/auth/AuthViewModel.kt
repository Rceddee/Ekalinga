package com.capstone.ekalinga.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.capstone.ekalinga.controller.AuthController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authController: AuthController
) : ViewModel() {

    private val _email = MutableStateFlow("")
    val email: StateFlow<String> = _email.asStateFlow()

    private val _password = MutableStateFlow("")
    val password: StateFlow<String> = _password.asStateFlow()

    private val _name = MutableStateFlow("")
    val name: StateFlow<String> = _name.asStateFlow()

    private val _role = MutableStateFlow("SENIOR") // "SENIOR" or "FAMILY"
    val role: StateFlow<String> = _role.asStateFlow()

    private val _linkedSeniorId = MutableStateFlow("")
    val linkedSeniorId: StateFlow<String> = _linkedSeniorId.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _navigationEvents = Channel<AuthNavigationEvent>()
    val navigationEvents = _navigationEvents.receiveAsFlow()

    fun onEmailChanged(value: String) { _email.value = value }
    fun onPasswordChanged(value: String) { _password.value = value }
    fun onNameChanged(value: String) { _name.value = value }
    fun onRoleChanged(value: String) { _role.value = value }
    fun onLinkedSeniorIdChanged(value: String) { _linkedSeniorId.value = value }

    fun login() {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _errorMessage.value = null
                authController.login(_email.value, _password.value)
                    .onSuccess { user ->
                        if (user.role == "FAMILY") {
                            _navigationEvents.send(AuthNavigationEvent.NavigateToFamilyDashboard)
                        } else {
                            _navigationEvents.send(AuthNavigationEvent.NavigateToHome)
                        }
                    }
                    .onFailure {
                        _errorMessage.value = it.localizedMessage ?: "Login failed"
                    }
            } catch (e: Exception) {
                _errorMessage.value = e.localizedMessage ?: "An unexpected error occurred"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun signUp() {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _errorMessage.value = null
                authController.signUp(
                    email = _email.value,
                    password = _password.value,
                    name = _name.value,
                    role = _role.value,
                    linkedSeniorId = _linkedSeniorId.value
                )
                    .onSuccess { user ->
                        if (user.role == "FAMILY") {
                            _navigationEvents.send(AuthNavigationEvent.NavigateToFamilyDashboard)
                        } else {
                            _navigationEvents.send(AuthNavigationEvent.NavigateToHome)
                        }
                    }
                    .onFailure {
                        _errorMessage.value = it.localizedMessage ?: "Sign up failed"
                    }
            } catch (e: Exception) {
                _errorMessage.value = e.localizedMessage ?: "An unexpected error occurred"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }
}

sealed class AuthNavigationEvent {
    object NavigateToHome : AuthNavigationEvent()
    object NavigateToFamilyDashboard : AuthNavigationEvent()
}
