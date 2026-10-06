package com.capstone.ekalinga.ui.screens.prescriptions

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.capstone.ekalinga.controller.PrescriptionController
import com.capstone.ekalinga.controller.NotificationController
import com.capstone.ekalinga.data.model.Prescription
import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.ui.screens.ocr.PrescriptionAnalyzer
import com.capstone.ekalinga.ui.screens.ocr.PrescriptionOcrResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PrescriptionsViewModel @Inject constructor(
    private val prescriptionController: PrescriptionController,
    private val notificationController: NotificationController,
    private val prescriptionAnalyzer: PrescriptionAnalyzer
) : ViewModel() {

    private val _deleteErrors = MutableSharedFlow<String>()
    val deleteErrors: SharedFlow<String> = _deleteErrors.asSharedFlow()

    val currentUser: StateFlow<User?> = prescriptionController.currentUserProfile

    private val _prescriptions = MutableStateFlow<List<Prescription>>(emptyList())
    val prescriptions: StateFlow<List<Prescription>> = _prescriptions.asStateFlow()

    private val _selectedPrescription = MutableStateFlow<Prescription?>(null)
    val selectedPrescription: StateFlow<Prescription?> = _selectedPrescription.asStateFlow()

    private val _unreadNotificationsCount = MutableStateFlow(0)
    val unreadNotificationsCount: StateFlow<Int> = _unreadNotificationsCount.asStateFlow()

    private var prescriptionJob: kotlinx.coroutines.Job? = null

    init {
        observeUserAndLoadPrescriptions()
    }

    private fun observeUserAndLoadPrescriptions() {
        viewModelScope.launch {
            prescriptionController.currentUserProfile.collectLatest { user ->
                val uid = user?.id ?: prescriptionController.currentUserId
                if (uid != null) {
                    loadPrescriptionsFor(uid)
                    
                    // Observe unread notifications
                    launch {
                        notificationController.getUnreadCount(uid).collectLatest { count ->
                            _unreadNotificationsCount.value = count
                        }
                    }
                }
            }
        }
    }

    private fun loadPrescriptionsFor(uid: String) {
        prescriptionJob?.cancel()
        prescriptionJob = viewModelScope.launch {
            launch {
                prescriptionController.syncPrescriptions(uid)
            }
            prescriptionController.getPrescriptions(uid).collectLatest {
                _prescriptions.value = it
            }
        }
    }

    fun selectPrescription(prescription: Prescription?) {
        _selectedPrescription.value = prescription
    }

    suspend fun analyzePrescription(text: String, imageUri: Uri? = null): PrescriptionOcrResult =
        prescriptionAnalyzer.analyze(text, imageUri)

    suspend fun addPrescription(
        doctorName: String,
        doctorSpecialty: String = "General Practitioner",
        clinicName: String = "Medical Clinic",
        medicationsCsv: String,
        instructions: String = "",
        rawOcrText: String = ""
    ): Result<Prescription> {
        val uid = prescriptionController.currentUserId ?: currentUser.value?.id
            ?: return Result.failure(IllegalStateException("Sign in again before saving a prescription."))
        val sdf = java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault())
        val dateFormatted = sdf.format(java.util.Date())

        return prescriptionController.addPrescription(
            userId = uid,
            doctorName = doctorName.trim().ifBlank { "Attending Physician" },
            doctorSpecialty = doctorSpecialty.trim().ifBlank { "General Practitioner" },
            clinicName = clinicName.trim().ifBlank { "Medical Clinic" },
            dateFormatted = dateFormatted,
            medicationsCsv = medicationsCsv.trim(),
            instructions = instructions.trim(),
            rawOcrText = rawOcrText
        )
    }

    fun deletePrescription(id: String) {
        val uid = prescriptionController.currentUserId ?: currentUser.value?.id
        viewModelScope.launch {
            if (uid.isNullOrBlank()) {
                _deleteErrors.emit("Sign in again before deleting a prescription.")
                return@launch
            }
            prescriptionController.deletePrescription(uid, id).onFailure { error ->
                Log.e("PrescriptionsVM", "Failed to delete prescription $id", error)
                _deleteErrors.emit(
                    error.message ?: "Prescription could not be deleted. Check your connection and try again."
                )
            }
        }
    }
}
