package com.capstone.ekalinga.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.capstone.ekalinga.controller.ProfileController
import com.capstone.ekalinga.data.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val profileController: ProfileController
) : ViewModel() {

    val currentUser: StateFlow<User?> = profileController.currentUserProfile

    private val _isEditing = MutableStateFlow(false)
    val isEditing: StateFlow<Boolean> = _isEditing.asStateFlow()

    // Editable fields
    private val _editName = MutableStateFlow("")
    val editName: StateFlow<String> = _editName.asStateFlow()

    private val _editDob = MutableStateFlow("")
    val editDob: StateFlow<String> = _editDob.asStateFlow()

    private val _editBloodType = MutableStateFlow("")
    val editBloodType: StateFlow<String> = _editBloodType.asStateFlow()

    private val _editHeight = MutableStateFlow("")
    val editHeight: StateFlow<String> = _editHeight.asStateFlow()

    private val _editWeight = MutableStateFlow("")
    val editWeight: StateFlow<String> = _editWeight.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _events = MutableSharedFlow<ProfileEvent>()
    val events = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            currentUser.collectLatest { user ->
                if (user != null && !_isEditing.value) {
                    populateEditFields(user)
                }
            }
        }
    }

    private fun populateEditFields(user: User) {
        _editName.value = user.name
        _editDob.value = user.dob
        _editBloodType.value = user.bloodType
        _editHeight.value = if (user.height > 0) user.height.toString() else ""
        _editWeight.value = if (user.weight > 0) user.weight.toString() else ""
    }

    fun toggleEditing() {
        _isEditing.value = !_isEditing.value
        if (_isEditing.value) {
            currentUser.value?.let { populateEditFields(it) }
        }
    }

    fun onNameChanged(value: String) { _editName.value = value }
    fun onDobChanged(value: String) { _editDob.value = value }
    fun onBloodTypeChanged(value: String) { _editBloodType.value = value }
    fun onHeightChanged(value: String) { _editHeight.value = value }
    fun onWeightChanged(value: String) { _editWeight.value = value }

    fun saveProfile() {
        val current = currentUser.value ?: return

        viewModelScope.launch {
            _isSaving.value = true
            try {
                profileController.saveProfile(
                    currentUser = current,
                    name = _editName.value,
                    dob = _editDob.value,
                    bloodType = _editBloodType.value,
                    height = _editHeight.value,
                    weight = _editWeight.value
                ).onSuccess {
                    _isEditing.value = false
                    _events.emit(ProfileEvent.SaveSuccess)
                }.onFailure { error ->
                    _events.emit(
                        ProfileEvent.SaveFailure(error.message ?: "Profile could not be saved.")
                    )
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _events.emit(
                    ProfileEvent.SaveFailure(error.message ?: "Profile could not be saved.")
                )
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun signOut() {
        profileController.signOut()
    }
}

sealed class ProfileEvent {
    object SaveSuccess : ProfileEvent()
    data class SaveFailure(val message: String) : ProfileEvent()
}
