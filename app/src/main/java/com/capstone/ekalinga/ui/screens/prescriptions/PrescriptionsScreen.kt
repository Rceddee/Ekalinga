package com.capstone.ekalinga.ui.screens.prescriptions

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.capstone.ekalinga.data.model.Prescription
import com.capstone.ekalinga.ui.components.BottomNavBar
import com.capstone.ekalinga.ui.components.navigateToTab
import com.capstone.ekalinga.ui.components.EkaligaHeader
import com.capstone.ekalinga.ui.navigation.Screen
import com.capstone.ekalinga.ui.screens.ocr.MedicationOcrResult
import com.capstone.ekalinga.ui.screens.ocr.OcrParser
import com.capstone.ekalinga.ui.screens.ocr.processImageUri
import com.capstone.ekalinga.ui.theme.LightPrimary
import org.json.JSONArray
import org.json.JSONObject
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrescriptionsScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: PrescriptionsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val prescriptions by viewModel.prescriptions.collectAsState()
    val selectedPrescription by viewModel.selectedPrescription.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val unreadCount by viewModel.unreadNotificationsCount.collectAsState()

    var showAddPrescriptionDialog by rememberSaveable { mutableStateOf(false) }
    var inputDoctorName by rememberSaveable { mutableStateOf("") }
    var inputSpecialty by rememberSaveable { mutableStateOf("General Practitioner") }
    var inputClinic by rememberSaveable { mutableStateOf("City Medical Center") }
    var inputMedications by rememberSaveable { mutableStateOf("") }
    var inputInstructions by rememberSaveable { mutableStateOf("") }
    val scannedMedicationsSaver = Saver<List<MedicationOcrResult>, String>(
        save = { medications ->
            JSONArray().apply {
                medications.forEach { medication ->
                    put(
                        JSONObject()
                            .put("name", medication.name)
                            .put("dosage", medication.dosage)
                            .put("frequency", medication.frequency)
                            .put("times", JSONArray(medication.recommendedTimes))
                            .put("quantity", medication.quantity)
                            .put("date", medication.date)
                            .put("doctor", medication.doctor)
                            .put("instructions", medication.instructions)
                    )
                }
            }.toString()
        },
        restore = { encoded ->
            val array = JSONArray(encoded)
            buildList {
                for (index in 0 until array.length()) {
                    val medication = array.optJSONObject(index) ?: continue
                    val times = medication.optJSONArray("times")
                    add(
                        MedicationOcrResult(
                            name = medication.optString("name"),
                            dosage = medication.optString("dosage"),
                            frequency = medication.optString("frequency"),
                            recommendedTimes = buildList {
                                if (times != null) {
                                    for (timeIndex in 0 until times.length()) {
                                        times.optString(timeIndex)
                                            .takeIf(String::isNotBlank)?.let(::add)
                                    }
                                }
                            },
                            quantity = medication.optString("quantity"),
                            date = medication.optString("date"),
                            doctor = medication.optString("doctor"),
                            instructions = medication.optString("instructions")
                        )
                    )
                }
            }
        }
    )
    var scannedMedications by rememberSaveable(stateSaver = scannedMedicationsSaver) {
        mutableStateOf<List<MedicationOcrResult>>(emptyList())
    }
    var configuredMedicationIndices by rememberSaveable(
        stateSaver = listSaver<Set<Int>, Int>(
            save = { indices -> indices.toList() },
            restore = { indices -> indices.toSet() }
        )
    ) {
        mutableStateOf<Set<Int>>(emptySet())
    }
    var rawOcrText by rememberSaveable { mutableStateOf("") }
    var isAnalyzingPrescription by rememberSaveable { mutableStateOf(false) }
    var isProcessingPrescriptionImage by rememberSaveable { mutableStateOf(false) }
    var isSavingPrescription by rememberSaveable { mutableStateOf(false) }
    val hasMedicationToSave = if (scannedMedications.isEmpty()) {
        inputMedications.isNotBlank()
    } else {
        scannedMedications.any { it.name.isNotBlank() }
    }
    val coroutineScope = rememberCoroutineScope()

    var prescriptionToDelete by remember { mutableStateOf<Prescription?>(null) }

    fun resetPrescriptionDraft() {
        inputDoctorName = ""
        inputSpecialty = "General Practitioner"
        inputClinic = "City Medical Center"
        inputMedications = ""
        inputInstructions = ""
        scannedMedications = emptyList()
        configuredMedicationIndices = emptySet()
        rawOcrText = ""
        isAnalyzingPrescription = false
    }

    fun handleOcrText(text: String, imageUri: Uri? = null) {
        if (text.startsWith("ERROR:")) {
            Toast.makeText(context, text.removePrefix("ERROR: "), Toast.LENGTH_LONG).show()
            return
        }
        coroutineScope.launch {
            isAnalyzingPrescription = true
            try {
                val result = viewModel.analyzePrescription(text, imageUri)
                scannedMedications = result.medications
                configuredMedicationIndices = emptySet()
                rawOcrText = result.rawText
                inputMedications = if (result.medications.isNotEmpty()) {
                    result.medications.joinToString(", ") { "${it.name} ${it.dosage}".trim() }
                } else {
                    text.lines()
                        .map { it.trim() }
                        .filter { it.length > 3 && !it.startsWith("Dr.", true) && !it.contains("clinic", true) && !it.contains("hospital", true) && !it.startsWith("Date", true) && !it.startsWith("Patient", true) && !it.startsWith("License", true) }
                        .take(3)
                        .joinToString(", ")
                }
                inputInstructions = result.medications.map { "${it.name}: ${it.frequency}" }
                    .distinct()
                    .joinToString("\n")
                inputDoctorName = result.doctor.ifBlank { inputDoctorName }
                inputClinic = result.clinic.ifBlank { inputClinic }
                inputSpecialty = result.specialty.ifBlank { inputSpecialty }
                if (result.aiDecodedNotice.isNotBlank()) {
                    inputInstructions = listOf(inputInstructions, result.aiDecodedNotice)
                        .filter(String::isNotBlank)
                        .joinToString("\n")
                }
                showAddPrescriptionDialog = true
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Toast.makeText(
                    context,
                    error.message ?: "Prescription analysis failed. Please try again.",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                isAnalyzingPrescription = false
            }
        }
    }

    // Pick prescription image from gallery and run OCR
    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            processImageUri(
                context = context,
                uri = uri,
                onProcessing = { isProcessingPrescriptionImage = it },
                onTextExtracted = { text ->
                    handleOcrText(text, uri)
                },
                onImageReady = {}
            )
        }
    }

    // Check for OCR result passed back from CameraScreen
    val ocrTextState = navController.currentBackStackEntry?.savedStateHandle?.getStateFlow<String?>("ocr_text", null)?.collectAsState()
    val ocrImageUriState = navController.currentBackStackEntry?.savedStateHandle?.getStateFlow<String?>("ocr_image_uri", null)?.collectAsState()
    LaunchedEffect(ocrTextState?.value, ocrImageUriState?.value) {
        val ocr = ocrTextState?.value
        if (ocr != null) {
            handleOcrText(ocr, ocrImageUriState?.value?.let(Uri::parse))
            navController.currentBackStackEntry?.savedStateHandle?.remove<String>("ocr_text")
            navController.currentBackStackEntry?.savedStateHandle?.remove<String>("ocr_image_uri")
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.deleteErrors.collect { message ->
            Toast.makeText(context, "Prescription could not be deleted: $message", Toast.LENGTH_LONG).show()
        }
    }

    val setupResultState = navController.currentBackStackEntry
        ?.savedStateHandle
        ?.getStateFlow<String?>("prescription_setup_result", null)
        ?.collectAsState()
    LaunchedEffect(setupResultState?.value) {
        val result = setupResultState?.value ?: return@LaunchedEffect
        val parts = result.split(':', limit = 2)
        val index = parts.getOrNull(0)?.toIntOrNull()
        val wasSaved = parts.getOrNull(1)?.toBooleanStrictOrNull() ?: false
        if (index != null) {
            if (wasSaved) {
                configuredMedicationIndices = configuredMedicationIndices + index
            }
            showAddPrescriptionDialog = true
        }
        navController.currentBackStackEntry?.savedStateHandle
            ?.remove<String>("prescription_setup_result")
    }

    BackHandler {
        navController.navigateToTab(Screen.Home.route)
    }

    Scaffold(
        bottomBar = {
            BottomNavBar(
                navController = navController,
                currentRoute = Screen.Prescriptions.route
            )
        },
        containerColor = Color(0xFFF5F7F4)
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // E-KALINGA Header
            EkaligaHeader(
                title = "Prescriptions",
                subtitle = "DIGITAL RX PORTAL",
                userInitials = currentUser?.getInitials() ?: "EK",
                unreadNotifications = unreadCount,
                onProfileClick = { navController.navigate(Screen.Profile.route) },
                onNotificationClick = { navController.navigate(Screen.Notifications.route) },
                actionButton = {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF176653))
                            .clickable(
                                enabled = !isSavingPrescription &&
                                    !isAnalyzingPrescription &&
                                    !isProcessingPrescriptionImage
                            ) {
                                resetPrescriptionDraft()
                                showAddPrescriptionDialog = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
            ) {
                item {
                    // Prescription Scanner Card (Figure 3.8 Left)
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE7F1EB)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DocumentScanner,
                                        contentDescription = null,
                                        tint = Color(0xFF176653),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Prescription OCR Scanner",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF172722)
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "AI-assisted transcription can help with difficult handwriting. Check every medicine and instruction against the original before saving.",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF4E5D55),
                                modifier = Modifier.fillMaxWidth(),
                                lineHeight = 18.sp
                            )

                            if (isProcessingPrescriptionImage || isAnalyzingPrescription) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    androidx.compose.material3.CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = Color(0xFF176653),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isProcessingPrescriptionImage) {
                                            "Reading prescription image..."
                                        } else {
                                            "AI is reviewing the recognized text..."
                                        },
                                        fontSize = 13.sp,
                                        color = Color(0xFF35463F)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Scanner Box Outline
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.5.dp, Color(0xFF176653).copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                                    .background(Color(0xFFF5F7F4))
                                    .clickable(enabled = !isProcessingPrescriptionImage && !isAnalyzingPrescription) {
                                        navController.navigate(Screen.Camera.route)
                                    }
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFE1E7E2)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CameraAlt,
                                            contentDescription = null,
                                            tint = Color(0xFF1E293B),
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Tap to scan prescription",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF172722)
                                    )
                                    Text(
                                        text = "Supports JPG and PNG images",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF4E5D55)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Action Buttons: Camera & Upload
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = { navController.navigate(Screen.Camera.route) },
                                    enabled = !isProcessingPrescriptionImage && !isAnalyzingPrescription,
                                    colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Camera", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                                }

                                OutlinedButton(
                                    onClick = { galleryPicker.launch("image/*") },
                                    enabled = !isProcessingPrescriptionImage && !isAnalyzingPrescription,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                ) {
                                    Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color(0xFF176653))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Upload", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF176653))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Past Prescriptions Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFCCFBF1)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = Color(0xFF0F766E),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Prescriptions List",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF172722)
                            )
                        }

                        Button(
                            onClick = {
                                resetPrescriptionDraft()
                                showAddPrescriptionDialog = true
                            },
                            enabled = !isProcessingPrescriptionImage &&
                                !isAnalyzingPrescription &&
                                !isSavingPrescription,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF176653)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Record Rx", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }

                if (prescriptions.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "No Prescriptions Added",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = Color(0xFF172722)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Use the scanner above or tap 'Record Rx' to log your doctor's prescriptions.",
                                    fontSize = 13.sp,
                                    color = Color(0xFF68766F),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                }

                items(prescriptions) { rx ->
                    PastPrescriptionCard(
                        prescription = rx,
                        onViewDetails = { viewModel.selectPrescription(rx) },
                        onDelete = { prescriptionToDelete = rx }
                    )
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }

        // Prescription Details Modal Dialog
        selectedPrescription?.let { rx ->
            Dialog(onDismissRequest = { viewModel.selectPrescription(null) }) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Prescription Details",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF172722)
                            )
                            IconButton(onClick = { viewModel.selectPrescription(null) }) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF172722))
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(text = rx.doctorName, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF172722))
                        Text(text = "${rx.doctorSpecialty} • ${rx.clinicName}", fontSize = 13.5.sp, color = Color(0xFF4E5D55), fontWeight = FontWeight.Medium)
                        Text(text = "Date: ${rx.dateFormatted}", fontSize = 12.5.sp, color = Color(0xFF68766F), fontWeight = FontWeight.Medium)

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Prescribed Medications (${rx.medicationList.size}):",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF172722)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(vertical = 6.dp)
                        ) {
                            rx.medicationList.forEach { med ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFFE1E7E2))
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(text = med, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF172722))
                                    }
                            }
                        }

                        if (rx.instructions.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(text = "Instructions:", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF172722))
                            Text(text = rx.instructions, fontSize = 13.sp, color = Color(0xFF35463F))
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Button(
                            onClick = { viewModel.selectPrescription(null) },
                            colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Text("Done", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        }
                    }
                }
            }
        }

        // Add / Review Prescription Dialog
        if (showAddPrescriptionDialog) {
            AlertDialog(
                onDismissRequest = {
                    if (!isSavingPrescription) {
                        showAddPrescriptionDialog = false
                        resetPrescriptionDraft()
                    }
                },
                title = {
                    Text("Record Prescription", fontWeight = FontWeight.ExtraBold, color = Color(0xFF172722), fontSize = 18.sp)
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 520.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        OutlinedTextField(
                            value = inputDoctorName,
                            onValueChange = { inputDoctorName = it },
                            label = { Text("Physician Name (e.g. Dr. Ramon Cruz)", color = Color(0xFF4E5D55)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color(0xFF172722),
                                unfocusedTextColor = Color(0xFF172722),
                                focusedBorderColor = Color(0xFF176653),
                                unfocusedBorderColor = Color(0xFFCBD5E1),
                                focusedLabelColor = Color(0xFF176653),
                                unfocusedLabelColor = Color(0xFF4E5D55)
                            )
                        )
                        if (scannedMedications.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Review each detected medication",
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF172722)
                            )
                            Text(
                                text = "Check the transcription against the prescription. Unclear details can be corrected in the schedule form before saving.",
                                fontSize = 12.sp,
                                color = Color(0xFF68766F)
                            )
                            Text(
                                text = "${configuredMedicationIndices.size} of ${scannedMedications.size} medication schedules saved",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF176653)
                            )
                            scannedMedications.forEachIndexed { index, medication ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F7F4))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text("Medicine ${index + 1}", fontWeight = FontWeight.Bold)
                                        OutlinedTextField(
                                            value = medication.name,
                                            onValueChange = { value ->
                                                scannedMedications = scannedMedications.toMutableList().also {
                                                    it[index] = medication.copy(name = value)
                                                }
                                            },
                                            label = { Text("Medication name") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = medication.dosage,
                                            onValueChange = { value ->
                                                scannedMedications = scannedMedications.toMutableList().also {
                                                    it[index] = medication.copy(dosage = value)
                                                }
                                            },
                                            label = { Text("Strength / dosage") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = medication.frequency,
                                            onValueChange = { value ->
                                                scannedMedications = scannedMedications.toMutableList().also {
                                                    it[index] = medication.copy(frequency = value)
                                                }
                                            },
                                            label = { Text("Frequency") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = medication.quantity,
                                            onValueChange = { value ->
                                                scannedMedications = scannedMedications.toMutableList().also {
                                                    it[index] = medication.copy(quantity = value.filter(Char::isDigit))
                                                }
                                            },
                                            label = { Text("Quantity") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = medication.recommendedTimes.joinToString(", "),
                                            onValueChange = { value ->
                                                scannedMedications = scannedMedications.toMutableList().also {
                                                    it[index] = medication.copy(
                                                        recommendedTimes = value.split(",")
                                                            .map(String::trim)
                                                            .filter(String::isNotBlank)
                                                    )
                                                }
                                            },
                                            label = { Text("Suggested times (comma separated)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                val times = JSONArray().apply {
                                                    medication.recommendedTimes.forEach(::put)
                                                }
                                                val prefill = JSONObject()
                                                    .put("name", medication.name)
                                                    .put("dosage", medication.dosage)
                                                    .put("frequency", medication.frequency)
                                                    .put("times", times)
                                                    .put("quantity", medication.quantity)
                                                    .toString()
                                                showAddPrescriptionDialog = false
                                                navController.navigate(
                                                    "${Screen.AddMedication.route}?prefill=${Uri.encode(prefill)}&prescriptionSetupIndex=$index"
                                                )
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(10.dp),
                                            enabled = medication.name.isNotBlank() &&
                                                index !in configuredMedicationIndices
                                        ) {
                                            Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                if (index in configuredMedicationIndices) {
                                                    "Schedule saved"
                                                } else {
                                                    "Review & set up this medication"
                                                },
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = inputClinic,
                            onValueChange = { inputClinic = it },
                            label = { Text("Clinic / Hospital (e.g. Medical Center)", color = Color(0xFF4E5D55)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color(0xFF172722),
                                unfocusedTextColor = Color(0xFF172722),
                                focusedBorderColor = Color(0xFF176653),
                                unfocusedBorderColor = Color(0xFFCBD5E1),
                                focusedLabelColor = Color(0xFF176653),
                                unfocusedLabelColor = Color(0xFF4E5D55)
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (scannedMedications.isEmpty()) {
                            OutlinedTextField(
                                value = inputMedications,
                                onValueChange = { inputMedications = it },
                                label = { Text("Medications (e.g. Losartan 50mg, Metformin 500mg)", color = Color(0xFF4E5D55)) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color(0xFF172722),
                                    unfocusedTextColor = Color(0xFF172722),
                                    focusedBorderColor = Color(0xFF176653),
                                    unfocusedBorderColor = Color(0xFFCBD5E1),
                                    focusedLabelColor = Color(0xFF176653),
                                    unfocusedLabelColor = Color(0xFF4E5D55)
                                )
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = inputInstructions,
                            onValueChange = { inputInstructions = it },
                            label = { Text("Dosage / Instructions (optional)", color = Color(0xFF4E5D55)) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color(0xFF172722),
                                unfocusedTextColor = Color(0xFF172722),
                                focusedBorderColor = Color(0xFF176653),
                                unfocusedBorderColor = Color(0xFFCBD5E1),
                                focusedLabelColor = Color(0xFF176653),
                                unfocusedLabelColor = Color(0xFF4E5D55)
                            )
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (hasMedicationToSave) {
                                val reviewedMedications = scannedMedications
                                    .filter { it.name.isNotBlank() }
                                val reviewedMedicationNames = reviewedMedications
                                    .map { "${it.name} ${it.dosage}".trim() }
                                    .filter(String::isNotBlank)
                                val reviewedMedicationDetails = reviewedMedications.joinToString("\n") { medication ->
                                    listOf(
                                        "Medication: ${medication.name}",
                                        "Strength: ${medication.dosage.ifBlank { "Not specified" }}",
                                        "Frequency: ${medication.frequency.ifBlank { "Not specified" }}",
                                        "Quantity: ${medication.quantity.ifBlank { "Not specified" }}",
                                        "Times: ${medication.recommendedTimes
                                            .takeIf(List<String>::isNotEmpty)
                                            ?.joinToString(", ")
                                            ?: "Not specified"}"
                                    ).joinToString(" | ")
                                }
                                val savedInstructions = listOfNotNull(
                                    inputInstructions.takeIf(String::isNotBlank),
                                    reviewedMedicationDetails.takeIf(String::isNotBlank)
                                        ?.let { "Reviewed medication details:\n$it" }
                                ).joinToString("\n\n")
                                coroutineScope.launch {
                                    isSavingPrescription = true
                                    try {
                                        viewModel.addPrescription(
                                            doctorName = inputDoctorName.ifBlank { "Attending Physician" },
                                            clinicName = inputClinic.ifBlank { "Medical Facility" },
                                            doctorSpecialty = inputSpecialty,
                                            medicationsCsv = reviewedMedicationNames
                                                .takeIf { it.isNotEmpty() }
                                                ?.joinToString(", ")
                                                ?: inputMedications,
                                            instructions = savedInstructions,
                                            rawOcrText = rawOcrText
                                        ).onSuccess { prescription ->
                                            showAddPrescriptionDialog = false
                                            resetPrescriptionDraft()
                                            val message = if (prescription.isSynced) {
                                                "Prescription saved. Medication schedules are added separately after review."
                                            } else {
                                                "Prescription saved on this device. Cloud sync is pending and will retry when you reopen prescriptions."
                                            }
                                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                        }.onFailure { error ->
                                            Toast.makeText(context, error.message ?: "Prescription could not be saved.", Toast.LENGTH_LONG).show()
                                        }
                                    } catch (error: CancellationException) {
                                        throw error
                                    } catch (error: Exception) {
                                        Toast.makeText(
                                            context,
                                            error.message ?: "Prescription could not be saved. Please try again.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    } finally {
                                        isSavingPrescription = false
                                    }
                                }
                            }
                        },
                        enabled = !isSavingPrescription &&
                            hasMedicationToSave,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF176653)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isSavingPrescription) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                androidx.compose.material3.CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Saving...", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Text("Save Prescription", fontWeight = FontWeight.Bold)
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                enabled = !isSavingPrescription,
                onClick = {
                    showAddPrescriptionDialog = false
                    resetPrescriptionDraft()
                }
                    ) {
                Text("Cancel", color = Color(0xFF68766F))
                    }
                },
                shape = RoundedCornerShape(20.dp),
                containerColor = Color.White
            )
        }

        // Delete Confirmation Dialog
        prescriptionToDelete?.let { rx ->
            AlertDialog(
                onDismissRequest = { prescriptionToDelete = null },
                title = { Text("Delete Prescription", fontWeight = FontWeight.Bold) },
                text = { Text("Are you sure you want to delete this prescription from ${rx.doctorName}?") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deletePrescription(rx.id)
                            prescriptionToDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { prescriptionToDelete = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PastPrescriptionCard(
    prescription: Prescription,
    onViewDetails: () -> Unit,
    onDelete: () -> Unit
) {
    val isActive = prescription.status.equals("Active", ignoreCase = true)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Doctor name & Active / Expired status badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = prescription.doctorName,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF172722)
                    )
                    Text(
                        text = "${prescription.clinicName} • ${prescription.dateFormatted}",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF4E5D55)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isActive) Color(0xFFDCFCE7) else Color(0xFFE1E7E2))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = prescription.status,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isActive) Color(0xFF166534) else Color(0xFF35463F)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Medications (${prescription.medicationList.size})",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF172722)
            )

            Spacer(modifier = Modifier.height(6.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                prescription.medicationList.forEach { med ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFF1F5F9))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = med,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E293B)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Bottom row: View Details & Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.clickable { onViewDetails() },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "View Details",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF176653)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = Color(0xFF176653),
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete Prescription",
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
