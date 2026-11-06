package com.capstone.ekalinga.ui.screens.medication

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.capstone.ekalinga.controller.MedicationController
import com.capstone.ekalinga.controller.FamilyController
import com.capstone.ekalinga.controller.NotificationController
import com.capstone.ekalinga.data.model.Medication
import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.data.remote.RxNormCandidate
import com.capstone.ekalinga.data.remote.RxNormClient
import com.capstone.ekalinga.data.repository.MedicationDoseRepository
import com.capstone.ekalinga.ui.screens.ocr.PrescriptionAnalyzer
import com.capstone.ekalinga.ui.screens.ocr.PrescriptionOcrResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MedicationViewModel @Inject constructor(
    private val medicationController: MedicationController,
    private val notificationController: NotificationController,
    private val familyController: FamilyController,
    private val reminderScheduler: com.capstone.ekalinga.notifications.ReminderScheduler,
    private val prescriptionAnalyzer: PrescriptionAnalyzer,
    private val rxNormClient: RxNormClient,
    private val savedStateHandle: SavedStateHandle,
    private val medicationDoseRepository: MedicationDoseRepository
) : ViewModel() {

    val currentUser: StateFlow<User?> = medicationController.currentUserProfile

    private val _medications = MutableStateFlow<List<Medication>>(emptyList())
    val medications: StateFlow<List<Medication>> = _medications.asStateFlow()
    private val _takenDoseIds = MutableStateFlow<Set<String>>(emptySet())
    val takenDoseIds: StateFlow<Set<String>> = _takenDoseIds.asStateFlow()
    private val _doseError = MutableStateFlow<String?>(null)
    val doseError: StateFlow<String?> = _doseError.asStateFlow()

    private val _selectedTabIndex = MutableStateFlow(0) // 0: Today's Schedule, 1: Medication Inventory
    val selectedTabIndex: StateFlow<Int> = _selectedTabIndex.asStateFlow()

    // Add Medication Form State
    private val _name = MutableStateFlow("")
    val name: StateFlow<String> = _name.asStateFlow()

    private val _dosage = MutableStateFlow("")
    val dosage: StateFlow<String> = _dosage.asStateFlow()

    private val _rxCui = MutableStateFlow("")
    val rxCui: StateFlow<String> = _rxCui.asStateFlow()

    private val _rxNormCandidates = MutableStateFlow<List<RxNormCandidate>>(emptyList())
    val rxNormCandidates: StateFlow<List<RxNormCandidate>> = _rxNormCandidates.asStateFlow()

    private val _rxNormError = MutableStateFlow<String?>(null)
    val rxNormError: StateFlow<String?> = _rxNormError.asStateFlow()

    private val _editingMedication = MutableStateFlow<Medication?>(null)
    val editingMedication: StateFlow<Medication?> = _editingMedication.asStateFlow()

    private val _frequency = MutableStateFlow("Mon-Sun")
    val frequency: StateFlow<String> = _frequency.asStateFlow()

    private val _selectedDays = MutableStateFlow<Set<String>>(setOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"))
    val selectedDays: StateFlow<Set<String>> = _selectedDays.asStateFlow()

    private val _timePeriod = MutableStateFlow("Morning")
    val timePeriod: StateFlow<String> = _timePeriod.asStateFlow()

    private val _timeInput = MutableStateFlow("08:00 AM")
    val timeInput: StateFlow<String> = _timeInput.asStateFlow()

    private val _addedTimes = MutableStateFlow<List<String>>(listOf("08:00 AM"))
    val addedTimes: StateFlow<List<String>> = _addedTimes.asStateFlow()

    private val _initialStock = MutableStateFlow(30)
    val initialStock: StateFlow<Int> = _initialStock.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _unreadNotificationsCount = MutableStateFlow(0)
    val unreadNotificationsCount: StateFlow<Int> = _unreadNotificationsCount.asStateFlow()

    private val _medicationEvents = MutableSharedFlow<MedicationEvent>()
    val medicationEvents: SharedFlow<MedicationEvent> = _medicationEvents.asSharedFlow()

    private var medicationJob: kotlinx.coroutines.Job? = null

    init {
        observeUserAndLoadMedications()
    }

    private fun observeUserAndLoadMedications() {
        viewModelScope.launch {
            medicationController.currentUserProfile.collectLatest { user ->
                val uid = user?.id ?: medicationController.currentUserId
                if (uid != null) {
                    loadMedicationsFor(uid)
                    // Observe unread notifications
                    launch {
                        notificationController.getUnreadCount(uid).collectLatest { count ->
                            _unreadNotificationsCount.value = count
                        }
                    }
                } else {
                    medicationJob?.cancel()
                    _medications.value = emptyList()
                    _takenDoseIds.value = emptySet()
                }
            }
        }
    }

    private fun loadMedicationsFor(uid: String) {
        medicationJob?.cancel()
        medicationJob = viewModelScope.launch {
            // Background sync
            launch {
                try {
                    Log.d("MedicationVM", "Starting background sync for $uid")
                    medicationController.syncMedications(uid)
                } catch (e: Exception) {
                    Log.e("MedicationVM", "Sync failed: ${e.message}")
                }
            }

            // Local observation
            medicationController.getMedications(uid).collectLatest {
                Log.d("MedicationVM", "Loaded ${it.size} medications from Room")
                _medications.value = it
                reminderScheduler.scheduleAllMedications(it)
                medicationDoseRepository.observeTakenDoseIds(
                    uid,
                    MedicationDoseRepository.todayDoseDate(
                        timeZoneId = it.firstOrNull()?.timeZoneId
                            ?: java.util.TimeZone.getDefault().id
                    )
                )
                    .catch { error ->
                        if (error is CancellationException) throw error
                        Log.e("MedicationVM", "Live dose sync stopped for $uid", error)
                        _doseError.value =
                            "Dose status could not be refreshed. Check your connection and permissions."
                    }
                    .collectLatest { takenIds ->
                        _takenDoseIds.value = takenIds
                    }
            }
        }
    }

    fun setTabIndex(index: Int) {
        _selectedTabIndex.value = index
    }

    suspend fun analyzePrescription(text: String, imageUri: Uri? = null): PrescriptionOcrResult =
        prescriptionAnalyzer.analyze(text, imageUri)

    fun toggleMedication(medication: Medication) {
        medication.timesList.firstOrNull()?.let { markDoseTaken(medication, it) }
    }

    fun isDoseTaken(medication: Medication, scheduledTime: String): Boolean =
        MedicationDoseRepository.doseDocumentId(
            medication.id,
            MedicationDoseRepository.todayDoseDate(timeZoneId = medication.timeZoneId),
            scheduledTime
        ) in _takenDoseIds.value

    fun markDoseTaken(medication: Medication, scheduledTime: String) {
        val uid = medicationController.currentUserId ?: currentUser.value?.id
        if (uid.isNullOrBlank()) {
            _doseError.value = "Sign in again before recording a dose."
            return
        }
        if (isDoseTaken(medication, scheduledTime)) return
        viewModelScope.launch {
            medicationDoseRepository.markDoseTaken(
                uid,
                medication,
                scheduledTime,
                MedicationDoseRepository.todayDoseDate(timeZoneId = medication.timeZoneId)
            ).onFailure { error ->
                Log.e("MedicationVM", "Failed to record dose for ${medication.name}", error)
                _doseError.value = error.message ?: "Could not record this dose. Check your connection and retry."
            }.onSuccess {
                _doseError.value = null
            }
        }
    }

    fun refillMedication(medication: Medication, addPills: Int = 30) {
        viewModelScope.launch {
            val updated = medication.copy(quantityRemaining = medication.quantityRemaining + addPills)
            medicationController.updateMedication(updated)
        }
    }

    fun onNameChanged(value: String) {
        _name.value = value
        _rxCui.value = ""
        _rxNormCandidates.value = emptyList()
    }
    fun onDosageChanged(value: String) { _dosage.value = value }
    fun searchRxNorm() {
        viewModelScope.launch {
            _rxNormError.value = null
            _rxNormCandidates.value = emptyList()
            rxNormClient.search(_name.value).onSuccess { candidates ->
                _rxNormCandidates.value = candidates
                if (candidates.isEmpty()) _rxNormError.value = "No RxNorm matches found. You can still save the medication name."
            }.onFailure { error ->
                Log.e("MedicationVM", "RxNorm lookup failed", error)
                _rxNormError.value = "RxNorm lookup failed. Check your connection and try again."
            }
        }
    }

    fun selectRxNormCandidate(candidate: RxNormCandidate) {
        _name.value = candidate.name
        _rxCui.value = candidate.rxcui
        _rxNormCandidates.value = emptyList()
        _rxNormError.value = null
    }

    fun loadMedicationForEdit(medicationId: String) {
        if (_editingMedication.value?.id == medicationId) return
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val medication = medicationController.getMedicationById(medicationId)
                if (medication == null) {
                    _medicationEvents.emit(MedicationEvent.MedicationSaveFailure("Medication could not be found."))
                } else {
                    _editingMedication.value = medication
                    _name.value = medication.name
                    _dosage.value = medication.dosage
                    _rxCui.value = medication.rxCui
                    _frequency.value = medication.frequency
                    _selectedDays.value = when (medication.frequency) {
                        "Mon-Sun", "Daily", "Twice Daily", "Everyday" ->
                            setOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                        "Mon-Fri", "Weekdays" -> setOf("Mon", "Tue", "Wed", "Thu", "Fri")
                        "Sat-Sun", "Weekends" -> setOf("Sat", "Sun")
                        "As Needed" -> emptySet()
                        else -> medication.frequency
                            .split(",")
                            .map(String::trim)
                            .filter(String::isNotBlank)
                            .toSet()
                            .ifEmpty { setOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun") }
                    }
                    _timePeriod.value = medication.timePeriod
                    _addedTimes.value = medication.timesList
                    _timeInput.value = ""
                    _initialStock.value = medication.quantityRemaining
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("MedicationVM", "Failed to load medication $medicationId for editing", error)
                _medicationEvents.emit(MedicationEvent.MedicationSaveFailure("Medication details could not be loaded."))
            } finally {
                _isLoading.value = false
            }
        }
    }
    fun onFrequencyChanged(value: String) { 
        _frequency.value = value 
        when (value) {
            "Mon-Sun", "Daily", "Twice Daily", "Everyday" -> {
                _selectedDays.value = setOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            }
            "Mon-Fri", "Weekdays" -> {
                _selectedDays.value = setOf("Mon", "Tue", "Wed", "Thu", "Fri")
            }
            "Sat-Sun", "Weekends" -> {
                _selectedDays.value = setOf("Sat", "Sun")
            }
            "As Needed" -> {
                _selectedDays.value = emptySet()
            }
            "" -> {
                _selectedDays.value = emptySet()
            }
        }
    }

    fun toggleDay(day: String) {
        val current = _selectedDays.value.toMutableSet()
        if (current.contains(day)) {
            if (current.size > 1) {
                current.remove(day)
            }
        } else {
            current.add(day)
        }
        _selectedDays.value = current
        updateFrequencyFromDays(current)
    }

    fun selectPresetFrequency(preset: String) {
        when (preset) {
            "Mon-Sun" -> {
                _selectedDays.value = setOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                _frequency.value = "Mon-Sun"
            }
            "Mon-Fri" -> {
                _selectedDays.value = setOf("Mon", "Tue", "Wed", "Thu", "Fri")
                _frequency.value = "Mon-Fri"
            }
            "Sat-Sun" -> {
                _selectedDays.value = setOf("Sat", "Sun")
                _frequency.value = "Sat-Sun"
            }
            else -> {
                _frequency.value = preset
                if (preset == "As Needed") _selectedDays.value = emptySet()
            }
        }
    }

    private fun updateFrequencyFromDays(days: Set<String>) {
        val allDays = setOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val weekdays = setOf("Mon", "Tue", "Wed", "Thu", "Fri")
        val weekends = setOf("Sat", "Sun")

        _frequency.value = when {
            days.size == 7 -> "Mon-Sun"
            days == weekdays -> "Mon-Fri"
            days == weekends -> "Sat-Sun"
            else -> {
                val ordered = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                ordered.filter { days.contains(it) }.joinToString(", ")
            }
        }
    }

    fun onTimePeriodChanged(value: String) { _timePeriod.value = value }
    fun onTimeInputChanged(value: String) { _timeInput.value = value }
    fun onInitialStockChanged(value: Int) { _initialStock.value = value }

    fun addTime() {
        val time = _timeInput.value.trim()
        if (time.isNotEmpty() && !_addedTimes.value.contains(time)) {
            _addedTimes.value = _addedTimes.value + time
            _timeInput.value = ""
        }
    }

    fun removeTime(time: String) {
        _addedTimes.value = _addedTimes.value - time
    }

    fun clearTimes() {
        _addedTimes.value = emptyList()
        _timeInput.value = ""
    }

    fun saveMedication() {
        viewModelScope.launch {
            val existing = _editingMedication.value
            val targetUserId = savedStateHandle.get<String>("targetUserId")?.takeIf(String::isNotBlank)
            val uid = targetUserId ?: medicationController.currentUserId
                ?: currentUser.value?.id?.takeIf { it.isNotBlank() }
            if (existing == null && uid == null) {
                _medicationEvents.emit(
                    MedicationEvent.MedicationSaveFailure("Sign in again before saving a medication.")
                )
                return@launch
            }

            _isLoading.value = true
            try {
                val colorTag = when {
                    _dosage.value.contains("500") -> "Teal"
                    _dosage.value.contains("5") -> "Yellow"
                    _dosage.value.contains("10") -> "Purple"
                    _dosage.value.contains("81") -> "Blue"
                    else -> "Teal"
                }
                if (existing == null) {
                    medicationController.addMedication(
                        userId = requireNotNull(uid),
                        name = _name.value,
                        rxCui = _rxCui.value,
                        dosage = _dosage.value,
                        frequency = _frequency.value,
                        timesList = _addedTimes.value,
                        timePeriod = _timePeriod.value,
                        quantityRemaining = _initialStock.value,
                        lowStockThreshold = 10,
                        refillByDate = "Refill in 30 days",
                        colorTag = colorTag
                    ).onSuccess {
                        if (targetUserId != null) {
                            familyController.logFamilyActivity(
                                seniorId = targetUserId,
                                activityType = "MEDICATION_ADDED",
                                itemName = _name.value.trim()
                            ).onFailure {
                                Log.e("MedicationVM", "Medication saved, but Family activity could not be logged", it)
                            }
                        }
                        _medicationEvents.emit(MedicationEvent.MedicationAddedSuccess)
                    }.onFailure { error ->
                        Log.e("MedicationVM", "Medication save failed", error)
                        _medicationEvents.emit(MedicationEvent.MedicationSaveFailure("Medication could not be saved. Please try again."))
                    }
                } else {
                    val updated = existing.copy(
                        name = _name.value.trim(),
                        rxCui = _rxCui.value,
                        dosage = _dosage.value.trim(),
                        frequency = _frequency.value,
                        timesCsv = _addedTimes.value.joinToString(","),
                        timePeriod = _timePeriod.value,
                        quantityRemaining = _initialStock.value,
                        colorTag = colorTag,
                        isSynced = false
                    )
                    medicationController.updateMedication(updated).onSuccess {
                        if (targetUserId != null) {
                            familyController.logFamilyActivity(
                                seniorId = targetUserId,
                                activityType = "MEDICATION_UPDATED",
                                itemName = _name.value.trim()
                            ).onFailure {
                                Log.e("MedicationVM", "Medication updated, but Family activity could not be logged", it)
                            }
                        }
                        _editingMedication.value = updated
                        _medicationEvents.emit(MedicationEvent.MedicationUpdatedSuccess)
                    }.onFailure { error ->
                        Log.e("MedicationVM", "Medication update partially failed", error)
                        _medicationEvents.emit(MedicationEvent.MedicationSaveFailure("Saved on this device, but could not sync the update to your account. Check your connection and retry."))
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("MedicationVM", "Unexpected medication save failure", error)
                _medicationEvents.emit(
                    MedicationEvent.MedicationSaveFailure("Medication could not be saved. Please try again.")
                )
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun deleteMedication(medicationId: String) {
        val uid = medicationController.currentUserId
            ?: currentUser.value?.id?.takeIf { it.isNotBlank() }
        if (uid == null) {
            Log.e("MedicationVM", "Cannot delete medication without an authenticated user")
            return
        }
        viewModelScope.launch {
            medicationController.deleteMedication(uid, medicationId)
        }
    }
}

sealed class MedicationEvent {
    object MedicationAddedSuccess : MedicationEvent()
    object MedicationUpdatedSuccess : MedicationEvent()
    data class MedicationSaveFailure(val message: String) : MedicationEvent()
}
