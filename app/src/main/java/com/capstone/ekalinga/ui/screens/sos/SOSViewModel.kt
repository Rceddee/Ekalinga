package com.capstone.ekalinga.ui.screens.sos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.capstone.ekalinga.controller.NotificationController
import com.capstone.ekalinga.controller.SOSController
import com.capstone.ekalinga.data.model.EmergencyContact
import com.capstone.ekalinga.data.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SOSViewModel @Inject constructor(
    private val sosController: SOSController,
    private val notificationController: NotificationController
) : ViewModel() {

    val currentUser: StateFlow<User?> = sosController.currentUserProfile

    private val _contacts = MutableStateFlow<List<EmergencyContact>>(emptyList())
    val contacts: StateFlow<List<EmergencyContact>> = _contacts.asStateFlow()

    private val _name = MutableStateFlow("")
    val name: StateFlow<String> = _name.asStateFlow()

    private val _phoneNumber = MutableStateFlow("")
    val phoneNumber: StateFlow<String> = _phoneNumber.asStateFlow()

    private val _relationship = MutableStateFlow("")
    val relationship: StateFlow<String> = _relationship.asStateFlow()

    private val _isPrimary = MutableStateFlow(false)
    val isPrimary: StateFlow<Boolean> = _isPrimary.asStateFlow()

    private val _isSendingSOS = MutableStateFlow(false)
    val isSendingSOS: StateFlow<Boolean> = _isSendingSOS.asStateFlow()

    private val _sosStatus = MutableStateFlow<String?>(null)
    val sosStatus: StateFlow<String?> = _sosStatus.asStateFlow()

    private val _sosEvents = kotlinx.coroutines.flow.MutableSharedFlow<SOSEvent>()
    val sosEvents: kotlinx.coroutines.flow.SharedFlow<SOSEvent> = _sosEvents.asSharedFlow()

    private val _unreadNotificationsCount = MutableStateFlow(0)
    val unreadNotificationsCount: StateFlow<Int> = _unreadNotificationsCount.asStateFlow()

    /** Live GPS-based address shown in the UI location card */
    private val _currentAddress = MutableStateFlow("Fetching location...")
    val currentAddress: StateFlow<String> = _currentAddress.asStateFlow()

    /** Current user's display name for SOS messages */
    private val _userName = MutableStateFlow("User")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private var lastLat: Double? = null
    private var lastLng: Double? = null

    private var contactsJob: kotlinx.coroutines.Job? = null

    init {
        fetchCurrentLocation()
        observeCurrentUser()
    }

    private fun observeCurrentUser() {
        viewModelScope.launch {
            currentUser.collectLatest { user ->
                val name = user?.name?.takeIf { it.isNotBlank() }
                    ?: user?.email?.substringBefore("@")
                    ?: "Senior"
                _userName.value = name

                val uid = user?.id ?: sosController.currentUserId ?: return@collectLatest
                loadContactsFor(uid)
                
                // Observe unread notifications
                launch {
                    notificationController.getUnreadCount(uid).collectLatest { count ->
                        _unreadNotificationsCount.value = count
                    }
                }
            }
        }
    }

    private fun loadContactsFor(uid: String) {
        contactsJob?.cancel()
        contactsJob = viewModelScope.launch {
            sosController.getContacts(uid).collectLatest { list ->
                _contacts.value = list
            }
        }
    }

    private fun fetchCurrentLocation() {
        viewModelScope.launch {
            val location = sosController.getCurrentLocation()
            if (location != null) {
                lastLat = location.first
                lastLng = location.second
                val address = sosController.getAddressFromCoordinates(location.first, location.second)
                _currentAddress.value = address
            } else {
                _currentAddress.value = "Location unavailable"
            }
        }
    }

    /** Refresh location on demand (e.g., user taps location card) */
    fun refreshLocation() {
        _currentAddress.value = "Fetching location..."
        fetchCurrentLocation()
    }

    fun onNameChanged(value: String) { _name.value = value }
    fun onPhoneChanged(value: String) { _phoneNumber.value = value }
    fun onRelationshipChanged(value: String) { _relationship.value = value }
    fun onPrimaryChanged(value: Boolean) { _isPrimary.value = value }

    fun addContact() {
        val uid = sosController.currentUserId ?: currentUser.value?.id
        if (uid.isNullOrBlank()) {
            _sosStatus.value = "Sign in again before adding an emergency contact."
            return
        }
        val nameTrimmed = _name.value.trim()
        val phoneTrimmed = _phoneNumber.value.trim()
        if (nameTrimmed.isEmpty() || phoneTrimmed.isEmpty()) {
            _sosStatus.value = "Please enter contact name and phone number."
            return
        }

        viewModelScope.launch {
            sosController.addContact(
                userId = uid,
                name = nameTrimmed,
                phoneNumber = phoneTrimmed,
                relationship = _relationship.value.trim().ifBlank { "Emergency Contact" },
                isPrimary = _isPrimary.value
            ).onSuccess {
                _name.value = ""
                _phoneNumber.value = ""
                _relationship.value = ""
                _isPrimary.value = false
                _sosStatus.value = "Contact added successfully!"
                kotlinx.coroutines.delay(1500)
                if (_sosStatus.value == "Contact added successfully!") {
                    _sosStatus.value = null
                }
            }.onFailure { error ->
                _sosStatus.value = error.message ?: "Emergency contact could not be saved."
            }
        }
    }

    fun deleteContact(id: String) {
        val uid = sosController.currentUserId ?: currentUser.value?.id ?: return
        viewModelScope.launch {
            sosController.deleteContact(uid, id).onFailure { error ->
                _sosStatus.value = error.message ?: "Emergency contact could not be deleted."
            }
        }
    }

    fun triggerSOS() {
        val contactList = _contacts.value
        if (contactList.isEmpty()) {
            _sosStatus.value = "Please add at least one emergency contact first!"
            return
        }

        viewModelScope.launch {
            _isSendingSOS.value = true
            _sosStatus.value = "Fetching GPS coordinates..."

            // Try to get fresh location for the SOS
            val location = sosController.getCurrentLocation()
            val lat = location?.first ?: lastLat
            val lng = location?.second ?: lastLng

            val address = if (lat != null && lng != null) {
                lastLat = lat
                lastLng = lng
                sosController.getAddressFromCoordinates(lat, lng).also {
                    _currentAddress.value = it
                }
            } else {
                _currentAddress.value
            }

            val mapsLink = if (lat != null && lng != null) "https://maps.google.com/?q=$lat,$lng" else "Location GPS pending"
            val messageText = "EMERGENCY ALERT: ${_userName.value} needs urgent assistance at $address ($mapsLink)."

            _sosStatus.value = messageText

            val primaryContact = contactList.firstOrNull { it.isPrimary } ?: contactList.firstOrNull()
            val allPhones = contactList.map { it.phoneNumber }

            _sosEvents.emit(
                SOSEvent.LaunchEmergencyDispatch(
                    primaryPhone = primaryContact?.phoneNumber,
                    allPhones = allPhones,
                    message = messageText
                )
            )
        }
    }

    fun onSmsComposerOpened() {
        _isSendingSOS.value = false
        _sosStatus.value = "Emergency message ready in SMS. Review it and tap Send; delivery is not confirmed by the app."
    }

    fun onSmsComposerUnavailable() {
        _isSendingSOS.value = false
        _sosStatus.value = "Couldn't open an SMS app. Call local emergency services and contact your family directly."
    }
}

sealed class SOSEvent {
    data class LaunchEmergencyDispatch(
        val primaryPhone: String?,
        val allPhones: List<String>,
        val message: String
    ) : SOSEvent()
}
