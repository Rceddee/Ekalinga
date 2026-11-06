package com.capstone.ekalinga.ui.screens.appointments

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import android.widget.Toast
import com.capstone.ekalinga.ui.components.GradientButton
import com.capstone.ekalinga.ui.theme.LightPrimary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAppointmentScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: AppointmentViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val doctorName by viewModel.doctorName.collectAsState()
    val specialization by viewModel.specialization.collectAsState()
    val clinicLocation by viewModel.clinicLocation.collectAsState()
    val notes by viewModel.notes.collectAsState()
    val dateInput by viewModel.dateInput.collectAsState()
    val reminderMinutesBefore by viewModel.reminderMinutesBefore.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isSeniorTargeted = viewModel.isSeniorTargeted
    var reminderMenuExpanded by remember { mutableStateOf(false) }
    val reminderOptions = listOf(
        0 to "No reminder",
        15 to "15 minutes before",
        30 to "30 minutes before",
        60 to "1 hour before",
        1440 to "1 day before"
    )
    val parsedAppointmentDate = runCatching {
        SimpleDateFormat("yyyy-MM-dd hh:mm a", Locale.getDefault())
            .apply { isLenient = false }
            .parse(dateInput)
    }.getOrNull() ?: Date(System.currentTimeMillis() + 60 * 60 * 1000)
    val appointmentCalendar = Calendar.getInstance().apply {
        time = parsedAppointmentDate
    }
    val openAppointmentDatePicker = {
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                appointmentCalendar.set(year, month, dayOfMonth)
                viewModel.onDateInputChanged(
                    SimpleDateFormat("yyyy-MM-dd hh:mm a", Locale.getDefault())
                        .format(appointmentCalendar.time)
                )
            },
            appointmentCalendar.get(Calendar.YEAR),
            appointmentCalendar.get(Calendar.MONTH),
            appointmentCalendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }
    val openAppointmentTimePicker = {
        TimePickerDialog(
            context,
            { _, hour, minute ->
                appointmentCalendar.set(Calendar.HOUR_OF_DAY, hour)
                appointmentCalendar.set(Calendar.MINUTE, minute)
                viewModel.onDateInputChanged(
                    SimpleDateFormat("yyyy-MM-dd hh:mm a", Locale.getDefault())
                        .format(appointmentCalendar.time)
                )
            },
            appointmentCalendar.get(Calendar.HOUR_OF_DAY),
            appointmentCalendar.get(Calendar.MINUTE),
            false
        ).show()
    }

    LaunchedEffect(key1 = true) {
        viewModel.appointmentEvents.collect { event ->
            when (event) {
                is AppointmentEvent.AddedSuccess -> {
                    navController.popBackStack()
                }
                is AppointmentEvent.SaveFailure -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // Pre-fill a default date format if empty
    LaunchedEffect(key1 = dateInput) {
        if (dateInput.isEmpty()) {
            val sdf = SimpleDateFormat("yyyy-MM-dd hh:mm a", Locale.getDefault())
            viewModel.onDateInputChanged(
                sdf.format(Date(System.currentTimeMillis() + 60 * 60 * 1000))
            )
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
            if (isSeniorTargeted) {
                Text(
                    text = "This appointment will be saved to the linked senior's account.",
                    color = LightPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                )
            }

            Text(
                text = "Appointment details",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF172722),
                modifier = Modifier.align(Alignment.Start)
            )
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = doctorName,
                onValueChange = { viewModel.onDoctorNameChanged(it) },
                label = { Text("Doctor Name (e.g. Dr. Ramon Cruz)", color = Color(0xFF4E5D55), fontSize = 15.sp) },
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

            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = specialization,
                onValueChange = { viewModel.onSpecializationChanged(it) },
                label = { Text("Specialization (e.g. Cardiologist)", color = Color(0xFF4E5D55), fontSize = 15.sp) },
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

            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = dateInput,
                onValueChange = {},
                readOnly = true,
                label = { Text("Date & Time (YYYY-MM-DD hh:mm AM/PM)", color = Color(0xFF4E5D55), fontSize = 15.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFF172722),
                    unfocusedTextColor = Color(0xFF172722),
                    focusedBorderColor = LightPrimary,
                    unfocusedBorderColor = Color(0xFF94A3B8)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clickable(onClick = openAppointmentDatePicker)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = openAppointmentDatePicker,
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Choose date")
                }
                OutlinedButton(
                    onClick = openAppointmentTimePicker,
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Icon(Icons.Default.AccessTime, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Choose time")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Spacer(modifier = Modifier.height(16.dp))
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Remind me",
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF4E5D55),
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                androidx.compose.foundation.layout.Box {
                    OutlinedButton(
                        onClick = { reminderMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth().height(56.dp)
                    ) {
                        Text(reminderOptions.first { it.first == reminderMinutesBefore }.second, fontSize = 15.sp)
                    }
                    DropdownMenu(
                        expanded = reminderMenuExpanded,
                        onDismissRequest = { reminderMenuExpanded = false }
                    ) {
                        reminderOptions.forEach { (minutes, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    viewModel.onReminderMinutesBeforeChanged(minutes)
                                    reminderMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = clinicLocation,
                onValueChange = { viewModel.onClinicLocationChanged(it) },
                label = { Text("Clinic Location (e.g. Karuhatan Health Center)", color = Color(0xFF4E5D55), fontSize = 15.sp) },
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

            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { viewModel.onNotesChanged(it) },
                label = { Text("Notes / Preparation instructions", color = Color(0xFF4E5D55), fontSize = 15.sp) },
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
