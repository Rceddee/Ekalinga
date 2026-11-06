package com.capstone.ekalinga.ui.screens.medication

import android.app.TimePickerDialog
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.capstone.ekalinga.ui.components.GradientButton
import com.capstone.ekalinga.ui.navigation.Screen
import com.capstone.ekalinga.ui.theme.LightPrimary
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddMedicationScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: MedicationViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val name by viewModel.name.collectAsState()
    val dosage by viewModel.dosage.collectAsState()
    val frequency by viewModel.frequency.collectAsState()
    val selectedDays by viewModel.selectedDays.collectAsState()
    val timeInput by viewModel.timeInput.collectAsState()
    val addedTimes by viewModel.addedTimes.collectAsState()
    val initialStock by viewModel.initialStock.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val rxCui by viewModel.rxCui.collectAsState()
    val rxNormCandidates by viewModel.rxNormCandidates.collectAsState()
    val rxNormError by viewModel.rxNormError.collectAsState()
    val editingMedication by viewModel.editingMedication.collectAsState()
    val medicationId = navController.currentBackStackEntry?.arguments?.getString("medicationId")
    val prescriptionSetupIndex =
        navController.currentBackStackEntry?.arguments?.getInt("prescriptionSetupIndex", -1) ?: -1
    val timePeriod by viewModel.timePeriod.collectAsState()
    val openMedicationTimePicker = {
        val parsedTime = listOf("h:mm a", "hh:mm a", "H:mm", "HH:mm")
            .firstNotNullOfOrNull { pattern ->
                runCatching {
                    SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(timeInput)
                }.getOrNull()
            }
        val calendar = Calendar.getInstance().apply {
            if (parsedTime != null) {
                time = parsedTime
            } else {
                set(Calendar.HOUR_OF_DAY, 8)
                set(Calendar.MINUTE, 0)
            }
        }
        TimePickerDialog(
            context,
            { _, hour, minute ->
                calendar.set(Calendar.HOUR_OF_DAY, hour)
                calendar.set(Calendar.MINUTE, minute)
                viewModel.onTimeInputChanged(
                    SimpleDateFormat("hh:mm a", Locale.US).format(calendar.time)
                )
            },
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE),
            false
        ).show()
    }

    fun returnFromPrescriptionSetup(saved: Boolean) {
        if (prescriptionSetupIndex >= 0) {
            navController.previousBackStackEntry?.savedStateHandle?.set(
                "prescription_setup_result",
                "$prescriptionSetupIndex:$saved"
            )
        }
        navController.popBackStack()
    }

    BackHandler(enabled = prescriptionSetupIndex >= 0) {
        returnFromPrescriptionSetup(saved = false)
    }

    LaunchedEffect(medicationId) {
        if (medicationId != null) {
            viewModel.loadMedicationForEdit(medicationId)
        }
    }

    val prefill = navController.currentBackStackEntry?.arguments?.getString("prefill")
    LaunchedEffect(prefill, medicationId) {
        if (medicationId != null) return@LaunchedEffect
        val prefillData = prefill?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return@LaunchedEffect
        viewModel.onNameChanged(prefillData.optString("name"))
        viewModel.onDosageChanged(prefillData.optString("dosage"))

        val frequency = prefillData.optString("frequency").lowercase()
        val selectedFrequency = when {
            frequency.isBlank() -> ""
            frequency.contains("weekday") || frequency.contains("mon-fri") -> "Mon-Fri"
            frequency.contains("weekend") || frequency.contains("sat-sun") -> "Sat-Sun"
            frequency.contains("needed") || frequency.contains("prn") -> "As Needed"
            frequency.contains("daily") || frequency.contains("everyday") ||
                frequency.contains("mon-sun") || frequency.contains("nightly") ||
                frequency.contains("twice") || frequency.contains("times daily") -> "Mon-Sun"
            else -> ""
        }
        viewModel.onFrequencyChanged(selectedFrequency)

        viewModel.clearTimes()
        val scannedTimes = prefillData.optJSONArray("times")?.let { array ->
            buildList {
                for (index in 0 until array.length()) {
                    array.optString(index).trim().takeIf(String::isNotBlank)?.let(::add)
                }
            }
        }.orEmpty()
        if (scannedTimes.isNotEmpty()) {
            scannedTimes.forEach { time ->
                viewModel.onTimeInputChanged(time)
                viewModel.addTime()
            }
            viewModel.onTimePeriodChanged(
                if (scannedTimes.first().contains("PM", ignoreCase = true)) "Evening" else "Morning"
            )
        }

        prefillData.optString("quantity")
            .toIntOrNull()
            ?.coerceAtLeast(0)
            ?.let(viewModel::onInitialStockChanged)
    }

    // Observe OCR text from CameraScreen if opened from AddMedication
    val ocrTextState = navController.currentBackStackEntry?.savedStateHandle?.getStateFlow<String?>("ocr_text", null)?.collectAsState()
    val ocrImageUriState = navController.currentBackStackEntry?.savedStateHandle?.getStateFlow<String?>("ocr_image_uri", null)?.collectAsState()
    LaunchedEffect(ocrTextState?.value, ocrImageUriState?.value) {
        val ocr = ocrTextState?.value
        if (ocr != null) {
            if (ocr.startsWith("ERROR:")) {
                Toast.makeText(context, ocr.removePrefix("ERROR: "), Toast.LENGTH_LONG).show()
            } else {
                val imageUri = ocrImageUriState?.value?.let(Uri::parse)
                val result = viewModel.analyzePrescription(ocr, imageUri)
                Toast.makeText(context, result.aiDecodedNotice, Toast.LENGTH_LONG).show()
                val firstMed = result.medications.firstOrNull()
                if (firstMed != null) {
                    viewModel.onNameChanged(firstMed.name)
                    viewModel.onDosageChanged(firstMed.dosage)
                    // Map frequency to Mon-Sun or supported option
                    val freq = firstMed.frequency.lowercase()
                    val mappedFreq = when {
                        freq.contains("weekday") || freq.contains("mon-fri") -> "Mon-Fri"
                        freq.contains("weekend") || freq.contains("sat-sun") -> "Sat-Sun"
                        freq.contains("needed") || freq.contains("prn") -> "As Needed"
                        freq.contains("daily") || freq.contains("everyday") ||
                            freq.contains("mon-sun") || freq.contains("nightly") ||
                            freq.contains("twice") || freq.contains("times daily") -> "Mon-Sun"
                        else -> ""
                    }
                    viewModel.onFrequencyChanged(mappedFreq)
                    viewModel.clearTimes()
                    if (firstMed.recommendedTimes.isNotEmpty()) {
                        firstMed.recommendedTimes.forEach { t ->
                            viewModel.onTimeInputChanged(t)
                            viewModel.addTime()
                        }
                        // Auto-detect time period from the first scheduled time
                        val firstTime = firstMed.recommendedTimes.first().lowercase()
                        val period = when {
                            firstTime.contains("pm") -> {
                                val hourStr = firstTime.replace(Regex("[^0-9:]"), "").split(":").firstOrNull() ?: "12"
                                val hour = hourStr.toIntOrNull() ?: 12
                                if (hour >= 6 || hour == 12) "Evening" else "Afternoon"
                            }
                            else -> "Morning"
                        }
                        viewModel.onTimePeriodChanged(period)
                    } else {
                        viewModel.clearTimes()
                    }
                    // Auto-fill initial stock from OCR quantity
                    firstMed.quantity.toIntOrNull()
                        ?.coerceAtLeast(0)
                        ?.let(viewModel::onInitialStockChanged)
                }
            }
            navController.currentBackStackEntry?.savedStateHandle?.remove<String>("ocr_text")
            navController.currentBackStackEntry?.savedStateHandle?.remove<String>("ocr_image_uri")
        }
    }

    LaunchedEffect(key1 = true) {
        viewModel.medicationEvents.collect { event ->
            when (event) {
                is MedicationEvent.MedicationAddedSuccess -> {
                    returnFromPrescriptionSetup(saved = true)
                }
                is MedicationEvent.MedicationUpdatedSuccess -> {
                    navController.popBackStack()
                }
                is MedicationEvent.MedicationSaveFailure -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (medicationId != null) "Edit Medication" else "Add Medication", fontWeight = FontWeight.ExtraBold, color = Color(0xFF172722)) },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (prescriptionSetupIndex >= 0) {
                                returnFromPrescriptionSetup(saved = false)
                            } else {
                                navController.popBackStack()
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color(0xFF172722))
                    }
                },
                actions = {
                    IconButton(onClick = { navController.navigate(Screen.Camera.route) }) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Scan Prescription",
                            tint = Color(0xFF176653)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        containerColor = Color(0xFFF5F7F4)
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Medication details",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF172722),
                modifier = Modifier.align(Alignment.Start)
            )
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { viewModel.onNameChanged(it) },
                label = { Text("Medication Name", color = Color(0xFF4E5D55), fontSize = 15.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFF172722),
                    unfocusedTextColor = Color(0xFF172722),
                    focusedBorderColor = LightPrimary,
                    unfocusedBorderColor = Color(0xFF94A3B8)
                ),
                modifier = Modifier.fillMaxWidth().height(64.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { viewModel.searchRxNorm() },
                enabled = name.isNotBlank() && !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (rxCui.isBlank()) "Find RxNorm match" else "RxNorm ID: $rxCui")
            }
            rxNormError?.let { message ->
                Text(
                    text = message,
                    color = Color(0xFF8A4B08),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            rxNormCandidates.forEach { candidate ->
                TextButton(
                    onClick = { viewModel.selectRxNormCandidate(candidate) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("${candidate.name}  •  RxCUI ${candidate.rxcui}")
                }
            }
            if (rxCui.isNotBlank()) {
                Text(
                    text = "RxNorm match confirmed. Dose and schedule remain as entered.",
                    color = Color(0xFF176653),
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Dose and schedule",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF172722),
                modifier = Modifier.align(Alignment.Start)
            )

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = dosage,
                onValueChange = { viewModel.onDosageChanged(it) },
                label = { Text("Dosage (e.g. 500mg)", color = Color(0xFF4E5D55), fontSize = 15.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFF172722),
                    unfocusedTextColor = Color(0xFF172722),
                    focusedBorderColor = LightPrimary,
                    unfocusedBorderColor = Color(0xFF94A3B8)
                ),
                modifier = Modifier.fillMaxWidth().height(64.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Medication Frequency (Mon - Sun)",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF172722)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFE7F1EB))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = frequency.ifBlank { "Select schedule" },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF176653)
                    )
                }
            }
            Text(
                text = "Choose the day pattern that matches the medication plan.",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF68766F),
                modifier = Modifier.align(Alignment.Start).padding(top = 4.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Presets Row
            val presets = listOf(
                Pair("Mon-Sun", "Mon-Sun (All Week)"),
                Pair("Mon-Fri", "Mon-Fri (Weekdays)"),
                Pair("Sat-Sun", "Sat-Sun (Weekends)")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { (key, label) ->
                    val selected = frequency == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) Color(0xFF176653) else Color(0xFFE1E7E2))
                            .clickable { viewModel.selectPresetFrequency(key) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color.White else Color(0xFF1E293B),
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Select Specific Days:",
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF4E5D55),
                modifier = Modifier.align(Alignment.Start)
            )
            Spacer(modifier = Modifier.height(8.dp))

            val daysList = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                daysList.forEach { day ->
                    val isDayActive = selectedDays.contains(day)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isDayActive) Color(0xFF176653) else Color(0xFFE1E7E2))
                            .clickable { viewModel.toggleDay(day) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = day,
                            color = if (isDayActive) Color.White else Color(0xFF35463F),
                            fontSize = 13.sp,
                            fontWeight = if (isDayActive) FontWeight.Black else FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Time of Day (Schedule Group) Chips
            Text(
                text = "Time of Day (Schedule Section)",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF35463F),
                modifier = Modifier.align(Alignment.Start)
            )
            Text(
                text = "Pick the time group that matches the medication reminder.",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF68766F),
                modifier = Modifier.align(Alignment.Start).padding(top = 4.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))

            val periods = listOf("Morning", "Afternoon", "Evening", "Night")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                periods.forEach { p ->
                    val selected = timePeriod.equals(p, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (selected) Color(0xFF176653) else Color(0xFFE1E7E2))
                            .clickable { viewModel.onTimePeriodChanged(p) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = p,
                            color = if (selected) Color.White else Color(0xFF1E293B),
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Schedule Times
            Text(
                text = "Schedule Times",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF35463F),
                modifier = Modifier.align(Alignment.Start)
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = timeInput,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("e.g. 08:00 AM", color = Color(0xFF4E5D55), fontSize = 15.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFF172722),
                        unfocusedTextColor = Color(0xFF172722),
                        focusedBorderColor = LightPrimary,
                        unfocusedBorderColor = Color(0xFF94A3B8)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                        .clickable(onClick = openMedicationTimePicker)
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = openMedicationTimePicker,
                    modifier = Modifier
                        .size(52.dp)
                        .background(Color(0xFFE7F1EB), RoundedCornerShape(12.dp))
                ) {
                    Icon(
                        imageVector = Icons.Default.AccessTime,
                        contentDescription = "Choose medication time",
                        tint = Color(0xFF176653)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = { viewModel.addTime() },
                    modifier = Modifier
                        .size(52.dp)
                        .background(Color(0xFF176653), RoundedCornerShape(12.dp))
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Time",
                        tint = Color.White
                    )
                }
            }

            if (addedTimes.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    addedTimes.forEach { time ->
                        InputChip(
                            selected = false,
                            onClick = { viewModel.removeTime(time) },
                            label = { Text(time, fontWeight = FontWeight.Bold, color = Color(0xFF172722)) },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove",
                                    tint = Color(0xFF172722),
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = InputChipDefaults.inputChipColors(
                                containerColor = Color(0xFFCCFBF1)
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Initial Pill Count",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF35463F),
                modifier = Modifier.align(Alignment.Start)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Enter the number of pills/tablets you currently have.",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF68766F),
                modifier = Modifier.align(Alignment.Start)
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Minus button
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFE1E7E2))
                        .clickable {
                            if (initialStock > 1) viewModel.onInitialStockChanged(initialStock - 1)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("−", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF172722))
                }

                OutlinedTextField(
                    value = if (initialStock == 0) "" else initialStock.toString(),
                    onValueChange = { str ->
                        val parsed = str.filter { it.isDigit() }.toIntOrNull() ?: 0
                        viewModel.onInitialStockChanged(parsed.coerceIn(0, 9999))
                    },
                    label = { Text("Qty", color = Color(0xFF4E5D55), fontSize = 15.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFF172722),
                        unfocusedTextColor = Color(0xFF172722),
                        focusedBorderColor = LightPrimary,
                        unfocusedBorderColor = Color(0xFF94A3B8)
                    ),
                    modifier = Modifier.weight(1f).height(64.dp)
                )

                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF176653))
                        .clickable { viewModel.onInitialStockChanged(initialStock + 1) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                }
            }

            // Quick-set pill count buttons
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(7, 14, 28, 30, 60, 90).forEach { qty ->
                    val selected = initialStock == qty
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) Color(0xFF176653) else Color(0xFFF1F5F9))
                            .clickable { viewModel.onInitialStockChanged(qty) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = qty.toString(),
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
                            color = if (selected) Color.White else Color(0xFF4E5D55)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(36.dp))

            if (isLoading) {
                CircularProgressIndicator(color = LightPrimary)
            } else {
                GradientButton(
                    text = if (editingMedication != null) "Update Medication" else "Save Medication",
                    onClick = { viewModel.saveMedication() },
                    enabled = name.isNotBlank() && dosage.isNotBlank() && frequency.isNotBlank()
                )
            }
        }
    }
}
