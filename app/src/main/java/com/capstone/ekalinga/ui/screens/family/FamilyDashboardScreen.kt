package com.capstone.ekalinga.ui.screens.family

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bloodtype
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Bloodtype
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.capstone.ekalinga.ui.components.EkaligaHeader
import com.capstone.ekalinga.ui.navigation.Screen
import com.capstone.ekalinga.ui.theme.LightPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyDashboardScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: FamilyDashboardViewModel = hiltViewModel()
) {
    val seniorUser by viewModel.seniorUser.collectAsState()
    val records by viewModel.records.collectAsState()
    val medications by viewModel.medications.collectAsState()
    val appointments by viewModel.appointments.collectAsState()
    val canAccessPrescriptions by viewModel.canAccessPrescriptions.collectAsState()
    val canAccessHealthRecords by viewModel.canAccessHealthRecords.collectAsState()
    val linkInputId by viewModel.linkInputId.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val unreadCount by viewModel.unreadNotificationsCount.collectAsState()

    val currentUser by viewModel.currentUser.collectAsState()

    Scaffold(
        containerColor = Color(0xFFF5F7F4)
    ) { paddingValues ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Premium E-KALINGA Header
                EkaligaHeader(
                    title = "Family Support",
                    subtitle = "CAREGIVER PORTAL",
                    userInitials = currentUser?.getInitials() ?: "FM",
                    unreadNotifications = unreadCount,
                    onProfileClick = { navController.navigate(Screen.Profile.route) },
                    onNotificationClick = { navController.navigate(Screen.Notifications.route) },
                    actionButton = {
                        IconButton(
                            onClick = { viewModel.refreshData() },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .border(1.dp, Color(0xFFE1E7E2), CircleShape)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = LightPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                )

                if (isLoading) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = LightPrimary)
                    }
                } else if (seniorUser == null) {
                    // Link Senior Citizen View (Existing logic, improved styling)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(24.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = LightPrimary,
                            modifier = Modifier.size(72.dp)
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "Link Senior Citizen Profile",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Enter the User ID of the Senior Citizen you wish to support. This allows you to monitor their health records, medications, and appointments.",
                            fontSize = 14.sp,
                            color = Color.Gray,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        OutlinedTextField(
                            value = linkInputId,
                            onValueChange = { viewModel.onLinkInputChanged(it) },
                            label = { Text("Senior Citizen's ID") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = LightPrimary,
                                focusedLabelColor = LightPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        error?.let {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = it, color = Color.Red, fontSize = 13.sp)
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Button(
                            onClick = { viewModel.linkSenior() },
                            colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text("Link Profile", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                } else {
                    // Monitor Linked Senior Dashboard
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 20.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))

                        // Senior Profile Hero Card (Seamless with Senior Home Screen)
                        val seniorName = seniorUser?.name ?: "Senior Citizen"
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color.White,
                            shadowElevation = 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(Color(0xFF004D40), Color(0xFF00695C))
                                        )
                                    )
                                    .padding(20.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.2f))
                                            .border(1.5.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = seniorUser?.getInitials() ?: "SC",
                                            color = Color.White,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 18.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Column {
                                        Text(
                                            text = seniorName,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF2DD4BF)))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Monitoring Active • ${seniorUser?.bloodType?.ifEmpty { "No Blood Type" } ?: "No Blood Type"}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = Color.White.copy(alpha = 0.8f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        // Section 2: Active Medications
                        CaregiverListSection(
                            title = "Medication Adherence",
                            icon = Icons.Default.Medication,
                            iconBg = Color(0xFFE7F1EB),
                            iconTint = Color(0xFF176653)
                        ) {
                            if (!canAccessPrescriptions) {
                                Text(
                                    "Medication and prescription details are not shared with this caregiver.",
                                    color = Color.Gray,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else if (medications.isEmpty()) {
                                Text("No medications recorded.", color = Color.Gray, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                            } else {
                                medications.forEach { med ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(text = med.name, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = Color(0xFF1E293B))
                                            Text(text = med.frequency, color = Color.Gray, fontSize = 12.sp)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (med.isTakenToday) Color(0xFFDCFCE7) else Color(0xFFF1F5F9))
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = if (med.isTakenToday) "TAKEN" else "PENDING",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (med.isTakenToday) Color(0xFF166534) else Color(0xFF68766F)
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = Color(0xFFF1F5F9))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Section 3: Upcoming Consultations
                        CaregiverListSection(
                            title = "Medical Schedule",
                            icon = Icons.Default.CalendarMonth,
                            iconBg = Color(0xFFFFFBEB),
                            iconTint = Color(0xFFB45309)
                        ) {
                            if (appointments.isEmpty()) {
                                Text("No upcoming consultations.", color = Color.Gray, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                            } else {
                                appointments.filter { it.status == "UPCOMING" }.take(3).forEach { appt ->
                                    val dateStr = SimpleDateFormat("MMM d • h:mm a", Locale.getDefault()).format(Date(appt.dateTime))
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(text = appt.doctorName, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = Color(0xFF1E293B))
                                            Text(text = appt.specialization, color = Color.Gray, fontSize = 12.sp)
                                        }
                                        Text(text = dateStr, color = LightPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                    HorizontalDivider(color = Color(0xFFF1F5F9))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Section 4: Upload Documents for Senior
                        CaregiverListSection(
                            title = "Senior Digital Health Records",
                            icon = Icons.Default.Bloodtype,
                            iconBg = Color(0xFFDBEAFE),
                            iconTint = Color(0xFF1D4ED8)
                        ) {
                            if (!canAccessHealthRecords) {
                                Text(
                                    "Health records and notes are not shared with this caregiver.",
                                    color = Color.Gray,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                Card(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = null,
                                            tint = Color(0xFF2563EB),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "Family Caregiver Upload: Add lab results, PDF documents, and visit notes for your senior.",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFF1E40AF),
                                            lineHeight = 17.sp
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            navController.navigate("${Screen.AddRecord.route}?type=LAB_RESULTS&title=Lab Result&targetUserId=${seniorUser?.id}")
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).height(50.dp)
                                    ) {
                                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Upload Lab / PDF", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            navController.navigate("${Screen.AddRecord.route}?type=DOCTOR_VISIT&title=Prescription%20and%20Visit%20Note&targetUserId=${seniorUser?.id}")
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF1D4ED8)),
                                        border = BorderStroke(1.5.dp, Color(0xFF1D4ED8)),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).height(50.dp)
                                    ) {
                                        Icon(Icons.Default.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Upload Rx / Note", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))
                                if (records.isEmpty()) {
                                    Text("No health records logged yet.", color = Color(0xFF68766F), fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                                } else {
                                    records.take(5).forEach { record ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(text = record.title, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = Color(0xFF1E293B))
                                                val detail = buildString {
                                                    if (record.value.isNotBlank()) append("${record.value} ${record.unit}")
                                                    if (record.dateFormatted.isNotBlank()) {
                                                        if (isNotEmpty()) append(" • ")
                                                        append(record.dateFormatted)
                                                    }
                                                }
                                                if (detail.isNotBlank()) {
                                                    Text(text = detail, color = Color.Gray, fontSize = 12.sp)
                                                }
                                            }
                                            if (record.documentUri != null) {
                                                Icon(Icons.Default.Description, contentDescription = "Has Document", tint = Color(0xFF1D4ED8), modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        HorizontalDivider(color = Color(0xFFF1F5F9))
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(32.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun CaregiverListSection(
    title: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    actionButton: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFFF1F5F9), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(32.dp).clip(CircleShape).background(iconBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, null, tint = iconTint, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1E293B))
                }
                actionButton?.invoke()
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}
