package com.capstone.ekalinga.ui.screens.family

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Bloodtype
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.capstone.ekalinga.ui.components.EkaligaHeader
import com.capstone.ekalinga.data.repository.MedicationDoseRepository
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
    val takenDoseIds by viewModel.takenDoseIds.collectAsState()
    val appointments by viewModel.appointments.collectAsState()
    val canAccessPrescriptions by viewModel.canAccessPrescriptions.collectAsState()
    val canAccessHealthRecords by viewModel.canAccessHealthRecords.collectAsState()
    val canAccessAppointments by viewModel.canAccessAppointments.collectAsState()
    val canAccessSOS by viewModel.canAccessSOS.collectAsState()
    val activeSOS by viewModel.activeSOS.collectAsState()
    val linkInputId by viewModel.linkInputId.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val unreadCount by viewModel.unreadNotificationsCount.collectAsState()

    val currentUser by viewModel.currentUser.collectAsState()
    val context = LocalContext.current
    var selectedRecordCategory by rememberSaveable(seniorUser?.id) { mutableStateOf("All") }
    val recordCategories = listOf("All", "Lab Results", "Vitals", "Doctor Visit", "Procedure")
    val filteredHealthRecords = if (selectedRecordCategory == "All") {
        records
    } else {
        records.filter { it.categoryTag.equals(selectedRecordCategory, ignoreCase = true) }
    }
    val now = System.currentTimeMillis()
    val todayMedications = medications.filter {
        MedicationDoseRepository.isScheduledToday(it.frequency, now, it.timeZoneId) &&
            now in it.startDate..it.endDate
    }
    val totalDosesToday = todayMedications.sumOf { it.timesList.size }
    val takenDosesToday = todayMedications.sumOf { viewModel.takenDoseCount(it, takenDoseIds) }
    val upcomingAppointments = appointments.filter {
        it.status == "UPCOMING" && it.dateTime >= now
    }
    val upcomingAppointmentCount = upcomingAppointments.size

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Premium E-KALINGA Header
                EkaligaHeader(
                    title = "Family Health",
                    subtitle = "FAMILY CONNECTIONS",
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

                if (isLoading && seniorUser == null) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = LightPrimary)
                    }
                } else if (seniorUser == null) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 24.dp, vertical = 20.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Card(
                            shape = RoundedCornerShape(28.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier.size(64.dp).clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(18.dp))
                                Text(
                                    text = "Stay connected with family",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Enter the one-time invite code shared with you to securely view the health details your family member has chosen to share.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(22.dp))
                                OutlinedTextField(
                                    value = linkInputId,
                                    onValueChange = { viewModel.onLinkInputChanged(it) },
                                    label = { Text("Invite code") },
                                    placeholder = { Text("Enter your 10-character code") },
                                    supportingText = { Text("Invite codes expire after 2 minutes and can be used once.") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = LightPrimary,
                                        focusedLabelColor = LightPrimary
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                error?.let {
                                    Text(
                                        text = it,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(18.dp))
                                Button(
                                    onClick = { viewModel.linkSenior() },
                                    enabled = linkInputId.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth().height(54.dp)
                                ) {
                                    Text("Connect to family", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 18.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Spacer(modifier = Modifier.height(18.dp))
                        if (isLoading) {
                            androidx.compose.material3.LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        }
                        error?.let {
                            FamilyMessageCard(
                                message = it,
                                icon = Icons.Default.Info,
                                accent = MaterialTheme.colorScheme.error,
                                background = MaterialTheme.colorScheme.errorContainer
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        val seniorName = seniorUser?.name?.ifBlank { "Family member" } ?: "Family member"
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = Color.Transparent,
                            shadowElevation = 5.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(Color(0xFF104D40), Color(0xFF147560))
                                        )
                                    )
                                    .padding(horizontal = 20.dp, vertical = 22.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(60.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.16f))
                                            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = seniorUser?.getInitials() ?: "SC",
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 19.sp
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "SHARED WITH YOU",
                                            fontSize = 10.sp,
                                            letterSpacing = 1.1.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White.copy(alpha = 0.76f)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = seniorName,
                                            fontSize = 21.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "Health profile",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color.White.copy(alpha = 0.82f)
                                        )
                                    }
                                }
                            }
                        }

                        if (canAccessSOS && activeSOS != null) {
                            val incident = activeSOS!!
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                        Text(
                                            text = "ACTIVE SOS",
                                            color = MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 15.sp
                                        )
                                    }
                                    Text(
                                        text = "${incident.seniorName.ifBlank { seniorName }} needs help.",
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (incident.locationLabel.isNotBlank()) {
                                        Text(
                                            text = incident.locationLabel,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    if (incident.latitude != null && incident.longitude != null) {
                                        Text(
                                            text = "Live location",
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            fontWeight = FontWeight.Bold
                                        )
                                        SOSLocationMap(
                                            latitude = incident.latitude,
                                            longitude = incident.longitude,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(220.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                        )
                                        Text(
                                            text = "Map data © OpenStreetMap contributors",
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    if (incident.acknowledgedByUid.isBlank()) {
                                        Button(
                                            onClick = { viewModel.acknowledgeActiveSOS() },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.error
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("I'm responding", fontWeight = FontWeight.Bold)
                                        }
                                    } else {
                                        Text(
                                            text = "Acknowledged by ${incident.acknowledgedByName.ifBlank { "a family member" }}",
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        val accessSummaryText = when {
                            !canAccessPrescriptions && !canAccessHealthRecords && !canAccessAppointments && !canAccessSOS -> "Limited view"
                            canAccessPrescriptions && canAccessHealthRecords && canAccessAppointments -> "Full access"
                            else -> "Shared access"
                        }

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFEEF7F5)),
                            border = BorderStroke(1.dp, Color(0xFFBFE2DD)),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Shared health access",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF176653),
                                        letterSpacing = 0.8.sp
                                    )
                                    Text(
                                        text = accessSummaryText,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1B2D2A)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFFDBF5ED),
                                    modifier = Modifier.padding(start = 8.dp)
                                ) {
                                    Text(
                                        text = if (canAccessSOS) "SOS enabled" else "Monitoring only",
                                        color = Color(0xFF0F7A66),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "TODAY AT A GLANCE",
                            fontSize = 11.sp,
                            letterSpacing = 1.1.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FamilySummaryCard(
                                modifier = Modifier.weight(1f),
                                value = if (canAccessPrescriptions) "$takenDosesToday/$totalDosesToday" else "—",
                                label = "Doses taken",
                                icon = Icons.Default.Medication,
                                accent = Color(0xFF176653),
                                tint = Color(0xFFE7F1EB)
                            )
                            FamilySummaryCard(
                                modifier = Modifier.weight(1f),
                                value = if (canAccessAppointments) upcomingAppointmentCount.toString() else "—",
                                label = "Upcoming visits",
                                icon = Icons.Default.CalendarMonth,
                                accent = Color(0xFF9A641C),
                                tint = Color(0xFFFAF0E7)
                            )
                            FamilySummaryCard(
                                modifier = Modifier.weight(1f),
                                value = if (canAccessHealthRecords) records.size.toString() else "—",
                                label = "Health records",
                                icon = Icons.Default.Description,
                                accent = Color(0xFF397995),
                                tint = Color(0xFFEAF2F5)
                            )
                        }
                        Spacer(modifier = Modifier.height(20.dp))

                        // Section 2: Active Medications
                        FamilyListSection(
                            title = "Medications",
                            icon = Icons.Default.Medication,
                            iconBg = Color(0xFFE7F1EB),
                            iconTint = Color(0xFF176653)
                        ) {
                            if (!canAccessPrescriptions) {
                                Text(
                                    "Medication and prescription details are not shared with this family member.",
                                    color = Color.Gray,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else if (medications.isEmpty()) {
                                Text("No medications recorded.", color = Color.Gray, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                            } else {
                                medications.forEach { med ->
                                    val scheduledToday = MedicationDoseRepository.isScheduledToday(
                                        med.frequency,
                                        timeZoneId = med.timeZoneId
                                    )
                                    val scheduledDoseCount = med.timesList.size
                                    val takenDoseCount = viewModel.takenDoseCount(med, takenDoseIds)
                                    val allDosesTaken = scheduledDoseCount > 0 &&
                                        takenDoseCount == scheduledDoseCount
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                            Text(
                                                text = med.name,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = med.frequency,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 12.sp
                                            )
                                            if (med.timesList.isNotEmpty()) {
                                                Text(
                                                    text = med.timesList.joinToString(" · "),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontSize = 12.sp,
                                                    modifier = Modifier.padding(top = 3.dp)
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    if (allDosesTaken) Color(0xFFE8F3EC)
                                                    else MaterialTheme.colorScheme.surfaceVariant
                                                )
                                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = when {
                                                    !scheduledToday -> "NOT TODAY"
                                                    scheduledDoseCount == 0 -> "NO TIMES"
                                                    else -> "$takenDoseCount/$scheduledDoseCount TAKEN"
                                                },
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (allDosesTaken) Color(0xFF285C43)
                                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                }
                            }
                            if (canAccessPrescriptions) {
                                OutlinedButton(
                                    onClick = {
                                        navController.navigate(
                                            "${Screen.AddMedication.route}?targetUserId=${seniorUser?.id.orEmpty()}"
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(54.dp)
                                ) {
                                    Text("Add medication", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Section 3: Upcoming Consultations
                        if (canAccessAppointments) FamilyListSection(
                            title = "Medical Schedule",
                            icon = Icons.Default.CalendarMonth,
                            iconBg = Color(0xFFFFFBEB),
                            iconTint = Color(0xFFB45309)
                        ) {
                            Button(
                                onClick = {
                                    navController.navigate(
                                        "${Screen.AddAppointment.route}?targetUserId=${seniorUser?.id.orEmpty()}"
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(54.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Add appointment", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            if (upcomingAppointments.isEmpty()) {
                                Text("No upcoming consultations.", color = Color.Gray, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                            } else {
                                upcomingAppointments
                                    .sortedBy { it.dateTime }
                                    .take(3)
                                    .forEach { appt ->
                                    val dateStr = SimpleDateFormat("MMM d • h:mm a", Locale.getDefault()).format(Date(appt.dateTime))
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                text = appt.doctorName,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = appt.specialization.ifBlank { "Appointment" },
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 12.sp
                                            )
                                        }
                                        Text(
                                            text = dateStr,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.End
                                        )
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Section 4: Upload Documents for Senior
                        FamilyListSection(
                            title = "Health records",
                            icon = Icons.Default.Bloodtype,
                            iconBg = Color(0xFFDBEAFE),
                            iconTint = Color(0xFF1D4ED8)
                        ) {
                            if (!canAccessHealthRecords) {
                                Text(
                                    "Health records and notes are not shared with this family member.",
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
                                            text = "Add lab results, PDF documents, and visit notes to your family member's records.",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFF1E40AF),
                                            lineHeight = 17.sp
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        navController.navigate(
                                            "${Screen.AddRecord.route}?targetUserId=${seniorUser?.id.orEmpty()}"
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F7778)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(50.dp)
                                ) {
                                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add / Upload Health Record", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    recordCategories.forEach { category ->
                                        val selected = selectedRecordCategory == category
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(20.dp))
                                                .background(
                                                    if (selected) Color(0xFF0F7778) else Color(0xFFE8EEEE)
                                                )
                                                .clickable { selectedRecordCategory = category }
                                                .padding(horizontal = 14.dp, vertical = 16.dp)
                                        ) {
                                            Text(
                                                text = category,
                                                color = if (selected) Color.White else Color(0xFF35463F),
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 13.sp
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))
                                if (records.isEmpty()) {
                                    Text("No health records logged yet.", color = Color(0xFF68766F), fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                                } else if (filteredHealthRecords.isEmpty()) {
                                    Text(
                                        "No $selectedRecordCategory records.",
                                        color = Color(0xFF68766F),
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                } else {
                                    filteredHealthRecords.forEach { record ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    navController.navigate(
                                                        "${Screen.RecordDetails.route}?recordId=${record.id}&targetUserId=${seniorUser?.id.orEmpty()}"
                                                    )
                                                }
                                                .padding(vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = record.title,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.5.sp,
                                                    color = Color(0xFF1E293B),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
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
                                                Text(
                                                    text = record.uploadedBy?.takeIf(String::isNotBlank)?.let { uploaderId ->
                                                        if (currentUser?.id == uploaderId) {
                                                            "Uploaded by ${currentUser?.name?.ifBlank { uploaderId } ?: uploaderId}"
                                                        } else {
                                                            "Uploaded by account $uploaderId"
                                                        }
                                                    } ?: record.categoryTag,
                                                    color = Color(0xFF68766F),
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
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
private fun FamilySummaryCard(
    modifier: Modifier = Modifier,
    value: String,
    label: String,
    icon: ImageVector,
    accent: Color,
    tint: Color
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(tint),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Text(
                text = value,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = label,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                minLines = 2
            )
        }
    }
}

@Composable
private fun FamilyMessageCard(
    message: String,
    icon: ImageVector,
    accent: Color,
    background: Color
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = background),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = accent,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun FamilyListSection(
    title: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    actionButton: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by rememberSaveable(title, "initially-expanded") { mutableStateOf(true) }
    val shape = RoundedCornerShape(22.dp)

    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth().animateContentSize()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(iconBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, null, tint = iconTint, modifier = Modifier.size(19.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                actionButton?.invoke()
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(14.dp))
                    content()
                }
            }
        }
    }
}
