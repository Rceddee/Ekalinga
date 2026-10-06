package com.capstone.ekalinga.ui.screens.appointments

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.capstone.ekalinga.ui.components.GradientButton
import com.capstone.ekalinga.ui.theme.LightPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAppointmentScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: AppointmentViewModel = hiltViewModel()
) {
    val doctorName by viewModel.doctorName.collectAsState()
    val specialization by viewModel.specialization.collectAsState()
    val clinicLocation by viewModel.clinicLocation.collectAsState()
    val notes by viewModel.notes.collectAsState()
    val dateInput by viewModel.dateInput.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

    LaunchedEffect(key1 = true) {
        viewModel.appointmentEvents.collect { event ->
            when (event) {
                is AppointmentEvent.AddedSuccess -> {
                    navController.popBackStack()
                }
            }
        }
    }

    // Pre-fill a default date format if empty
    LaunchedEffect(key1 = dateInput) {
        if (dateInput.isEmpty()) {
            val sdf = SimpleDateFormat("yyyy-MM-dd hh:mm a", Locale.getDefault())
            viewModel.onDateInputChanged(sdf.format(Date()))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Schedule Appointment", fontWeight = FontWeight.ExtraBold, color = Color(0xFF172722)) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color(0xFF172722))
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
            OutlinedTextField(
                value = doctorName,
                onValueChange = { viewModel.onDoctorNameChanged(it) },
                label = { Text("Doctor Name (e.g. Dr. Ramon Cruz)", color = Color(0xFF4E5D55)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFF172722),
                    unfocusedTextColor = Color(0xFF172722),
                    focusedBorderColor = LightPrimary,
                    unfocusedBorderColor = Color(0xFF94A3B8)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = specialization,
                onValueChange = { viewModel.onSpecializationChanged(it) },
                label = { Text("Specialization (e.g. Cardiologist)", color = Color(0xFF4E5D55)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFF172722),
                    unfocusedTextColor = Color(0xFF172722),
                    focusedBorderColor = LightPrimary,
                    unfocusedBorderColor = Color(0xFF94A3B8)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = dateInput,
                onValueChange = { viewModel.onDateInputChanged(it) },
                label = { Text("Date & Time (YYYY-MM-DD hh:mm AM/PM)", color = Color(0xFF4E5D55)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFF172722),
                    unfocusedTextColor = Color(0xFF172722),
                    focusedBorderColor = LightPrimary,
                    unfocusedBorderColor = Color(0xFF94A3B8)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = clinicLocation,
                onValueChange = { viewModel.onClinicLocationChanged(it) },
                label = { Text("Clinic Location (e.g. Karuhatan Health Center)", color = Color(0xFF4E5D55)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFF172722),
                    unfocusedTextColor = Color(0xFF172722),
                    focusedBorderColor = LightPrimary,
                    unfocusedBorderColor = Color(0xFF94A3B8)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = notes,
                onValueChange = { viewModel.onNotesChanged(it) },
                label = { Text("Notes / Preparation instructions", color = Color(0xFF4E5D55)) },
                minLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFF172722),
                    unfocusedTextColor = Color(0xFF172722),
                    focusedBorderColor = LightPrimary,
                    unfocusedBorderColor = Color(0xFF94A3B8)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(36.dp))

            if (isLoading) {
                CircularProgressIndicator(color = LightPrimary)
            } else {
                GradientButton(
                    text = "Confirm Appointment",
                    onClick = { viewModel.addAppointment() },
                    enabled = doctorName.isNotBlank() && dateInput.isNotBlank()
                )
            }
        }
    }
}
