package com.capstone.ekalinga.ui.screens.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.capstone.ekalinga.data.repository.MedicationDoseRepository
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.capstone.ekalinga.ui.components.BottomNavBar
import com.capstone.ekalinga.ui.components.navigateToTab
import com.capstone.ekalinga.ui.components.EkaligaHeader
import com.capstone.ekalinga.ui.navigation.Screen
import com.capstone.ekalinga.ui.theme.SeniorStatusColors
import com.capstone.ekalinga.ui.theme.TealHeroGradient

@Composable
fun HomeScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val currentUser by viewModel.currentUser.collectAsState()
    val dateFormatted by viewModel.currentDateFormatted.collectAsState()
    val medications by viewModel.medications.collectAsState()
    val appointments by viewModel.appointments.collectAsState()
    val doseError by viewModel.doseError.collectAsState()

    val bloodPressure by viewModel.bloodPressure.collectAsState()
    val bpStatus by viewModel.bpStatus.collectAsState()

    val heartRate by viewModel.heartRate.collectAsState()
    val hrStatus by viewModel.hrStatus.collectAsState()

    val bloodSugar by viewModel.bloodSugar.collectAsState()
    val sugarStatus by viewModel.sugarStatus.collectAsState()

    val temperature by viewModel.temperature.collectAsState()
    val tempStatus by viewModel.tempStatus.collectAsState()

    val medsTaken by viewModel.medsTakenCount.collectAsState()
    val totalMeds by viewModel.totalMedsToday.collectAsState()
    val upcomingAppts by viewModel.upcomingApptsCount.collectAsState()
    val unreadCount by viewModel.unreadNotificationsCount.collectAsState()

    Scaffold(
        bottomBar = {
            BottomNavBar(
                navController = navController,
                currentRoute = Screen.Home.route
            )
        },
        containerColor = Color(0xFFF5F7F4)
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            val userInitials = currentUser?.getInitials() ?: "EK"

            // Standardized E-KALINGA Header with live beacon
            EkaligaHeader(
                title = "My Health Dashboard",
                subtitle = "E-KALINGA",
                userInitials = userInitials,
                unreadNotifications = unreadCount,
                onProfileClick = { navController.navigate(Screen.Profile.route) },
                onNotificationClick = { navController.navigate(Screen.Notifications.route) }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(modifier = Modifier.height(10.dp))

                // Top Greeting Hero Card (Figure 3.6 Compliant)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFFE1E7E2), RoundedCornerShape(20.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(colors = TealHeroGradient))
                            .padding(22.dp)
                    ) {
                        Column {
                            // Date Pill with Calendar Icon
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.White.copy(alpha = 0.16f))
                                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = dateFormatted.ifEmpty { "Today" },
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Greeting with Heart Beacon Icon
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val greetingName = currentUser?.name?.takeIf { it.isNotBlank() } ?: "Senior"
                                Column {
                                    Text(
                                        text = "Welcome back,",
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                    Text(
                                        text = "$greetingName!",
                                        fontSize = 26.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        lineHeight = 30.sp
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.20f))
                                        .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FavoriteBorder,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Daily Medication Schedule Banner with Progress Bar
                            val dueToday = (totalMeds - medsTaken).coerceAtLeast(0)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.Black.copy(alpha = 0.15f))
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (totalMeds > 0) "Medications: $dueToday remaining today" else "All medications up to date",
                                        fontSize = 13.5.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "$medsTaken/$totalMeds",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                val medProgress = if (totalMeds > 0) (medsTaken.toFloat() / totalMeds.toFloat()) else 1f
                                LinearProgressIndicator(
                                    progress = { medProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = Color(0xFF2DD4BF),
                                    trackColor = Color.White.copy(alpha = 0.25f)
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // 3 Frosted Stat Badges
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatPillBadge(
                                    text = "$medsTaken/$totalMeds",
                                    label = "Meds Taken",
                                    icon = Icons.Default.LocalPharmacy,
                                    modifier = Modifier.weight(1f)
                                )
                                StatPillBadge(
                                    text = "$upcomingAppts",
                                    label = "Appointments",
                                    icon = Icons.Default.CalendarMonth,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Senior Quick Care Actions Row
                Text(
                    text = "Quick Actions",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF172722)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionCard(
                            title = "E-KALINGA Chatbot",
                            icon = Icons.Default.AutoAwesome,
                            iconTint = Color(0xFF0284C7),
                            iconBg = Color(0xFFE0F2FE),
                            borderColor = Color(0xFFBAE6FD),
                            onClick = { navController.navigate(Screen.Assistant.route) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionCard(
                            title = "Scan Prescription",
                            icon = Icons.Default.DocumentScanner,
                            iconTint = Color(0xFF7E22CE),
                            iconBg = Color(0xFFF3E8FF),
                            borderColor = Color(0xFFE9D5FF),
                            onClick = { navController.navigate(Screen.Prescriptions.route) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionCard(
                            title = "Digital Records",
                            icon = Icons.Default.Description,
                            iconTint = Color(0xFF047857),
                            iconBg = Color(0xFFECFDF5),
                            borderColor = Color(0xFFA7F3D0),
                            onClick = { navController.navigate(Screen.Records.route) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionCard(
                            title = "Book Appointment",
                            icon = Icons.Default.CalendarMonth,
                            iconTint = Color(0xFFB45309),
                            iconBg = Color(0xFFFFFBEB),
                            borderColor = Color(0xFFFDE68A),
                            onClick = { navController.navigate(Screen.AddAppointment.route) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Senior-Focused Daily Intake Schedule
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Today's Medication Schedule",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF172722)
                    )
                    Text(
                        text = "Manage All",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF176653),
                        modifier = Modifier.clickable { navController.navigate(Screen.Medication.route) }
                    )
                }
                doseError?.let { error ->
                    Text(
                        text = error,
                        color = Color(0xFFB91C1C),
                        fontSize = 13.sp,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (medications.isEmpty()) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { navController.navigate(Screen.AddMedication.route) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE7F1EB)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = Color(0xFF176653),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "No medications scheduled yet",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF172722)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Tap to add your daily medications or scan a prescription",
                                    fontSize = 12.5.sp,
                                    color = Color(0xFF4E5D55)
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        medications
                            .filter {
                                MedicationDoseRepository.isScheduledToday(
                                    it.frequency,
                                    timeZoneId = it.timeZoneId
                                )
                            }
                            .take(4)
                            .forEach { med ->
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        val allTaken = med.timesList.isNotEmpty() &&
                                            med.timesList.all { viewModel.isDoseTaken(med, it) }
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (allTaken) Color(0xFFDCFCE7) else Color(0xFFE7F1EB)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (allTaken) Icons.Default.CheckCircle else Icons.Default.LocalPharmacy,
                                                contentDescription = null,
                                                tint = if (allTaken) Color(0xFF16A34A) else Color(0xFF176653),
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = med.name,
                                                fontSize = 15.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (allTaken) Color(0xFF4E5D55) else Color(0xFF172722)
                                            )
                                            Text(
                                                text = "${med.dosage} • ${med.frequency.ifBlank { "Daily" }}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (allTaken) Color(0xFF68766F) else Color(0xFF35463F)
                                            )
                                        }
                                    }

                                    med.timesList.ifEmpty { listOf("08:00 AM") }.forEach { time ->
                                        val taken = viewModel.isDoseTaken(med, time)
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(time, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Button(
                                                onClick = { viewModel.markDoseTaken(med, time) },
                                                enabled = !taken,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (taken) Color(0xFFDCFCE7) else Color(0xFF176653),
                                                    disabledContainerColor = Color(0xFFDCFCE7)
                                                ),
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                                modifier = Modifier.height(34.dp)
                                            ) {
                                                Text(
                                                    text = if (taken) "TAKEN" else "TAKE",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = if (taken) Color(0xFF166534) else Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Emergency SOS Quick Banner
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFFFFF1F2),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, Color(0xFFFECDD3), RoundedCornerShape(20.dp))
                        .clickable { navController.navigate(Screen.SOS.route) }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFDC2626))
                                .border(3.dp, Color(0xFFFEE2E2), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Emergency Assistance (SOS)",
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF991B1B)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Hold button 3s to alert your emergency contacts",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF991B1B)
                            )
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Go to SOS",
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(26.dp))
            }
        }
    }
}

@Composable
fun QuickActionCard(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .border(1.dp, borderColor.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, radius = 32.dp),
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1E293B),
                maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
fun StatPillBadge(
    text: String,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.18f))
            .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(16.dp))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = text,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
fun MetricVitalsCard(
    title: String,
    value: String,
    unit: String,
    benchmark: String = "",
    status: String,
    statusBgColor: Color,
    statusTextColor: Color,
    statusBorderColor: Color = Color.Transparent,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.5.dp),
        modifier = modifier
            .border(1.dp, Color(0xFFE1E7E2), RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, radius = 50.dp),
                onClick = onClick
            )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(statusBgColor)
                        .border(1.dp, statusBorderColor, RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = status,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = statusTextColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF4E5D55)
            )

            Spacer(modifier = Modifier.height(2.dp))

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF172722)
                )
                if (unit.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = unit,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF68766F),
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }

            if (benchmark.isNotEmpty()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = benchmark,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF94A3B8)
                )
            }
        }
    }
}

@Composable
fun HeartRateTodayCard(
    heartRateValue: String,
    onClick: () -> Unit = {}
) {
    val hrIsRecorded = heartRateValue != "--" && heartRateValue.isNotBlank()
    val hrInt = heartRateValue.toIntOrNull()
    val statusText = if (!hrIsRecorded) "Not Recorded" else if (hrInt != null && hrInt in 60..100) "Normal" else if (hrInt != null && hrInt > 100) "Elevated" else "Recorded"
    val statusColor = if (!hrIsRecorded) Color(0xFF68766F) else if (statusText == "Elevated") Color(0xFFDC2626) else Color(0xFF166534)
    val statusBg = if (!hrIsRecorded) Color(0xFFF1F5F9) else if (statusText == "Elevated") Color(0xFFFEE2E2) else Color(0xFFDCFCE7)
    val statusBorder = if (!hrIsRecorded) Color(0xFFE1E7E2) else if (statusText == "Elevated") Color(0xFFFECDD3) else Color(0xFFA7F3D0)

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFFE1E7E2), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFCCFBF1)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.AutoMirrored.Filled.ShowChart,
                            contentDescription = null,
                            tint = Color(0xFF0F766E),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Heart Rate Telemetry",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF172722)
                        )
                        Text(
                            text = if (hrIsRecorded) "Resting: $heartRateValue bpm" else "No reading recorded today",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF4E5D55)
                        )
                    }
                }

                Text(
                    text = statusText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = statusColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(statusBg)
                        .border(1.dp, statusBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Telemetry Benchmarks Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryChip(label = "Normal Min", value = "60 bpm", color = Color(0xFF0284C7))
                TelemetryChip(label = "Latest", value = if (hrIsRecorded) "$heartRateValue bpm" else "--", color = Color(0xFF0F766E))
                TelemetryChip(label = "Normal Max", value = "100 bpm", color = Color(0xFFDC2626))
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Smooth Canvas Heart Rate Line Graph with ECG Reference Dashes
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
            ) {
                val width = size.width
                val height = size.height

                // ECG Dashed Grid Lines (Resting, Avg, Peak)
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                val gridColor = Color(0xFFE1E7E2)

                drawLine(
                    color = gridColor,
                    start = Offset(0f, height * 0.25f),
                    end = Offset(width, height * 0.25f),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )
                drawLine(
                    color = gridColor,
                    start = Offset(0f, height * 0.50f),
                    end = Offset(width, height * 0.50f),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )
                drawLine(
                    color = gridColor,
                    start = Offset(0f, height * 0.75f),
                    end = Offset(width, height * 0.75f),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )

                val points = listOf(
                    Offset(0f, height * 0.65f),
                    Offset(width * 0.18f, height * 0.45f),
                    Offset(width * 0.36f, height * 0.72f),
                    Offset(width * 0.54f, height * 0.28f),
                    Offset(width * 0.72f, height * 0.50f),
                    Offset(width * 0.90f, height * 0.38f),
                    Offset(width, height * 0.48f)
                )

                val path = Path().apply {
                    moveTo(points[0].x, points[0].y)
                    for (i in 0 until points.size - 1) {
                        val p0 = points[i]
                        val p1 = points[i + 1]
                        val cx = (p0.x + p1.x) / 2
                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                }

                // Fill Path with Clinical Gradient
                val fillPath = Path().apply {
                    addPath(path)
                    lineTo(width, height)
                    lineTo(0f, height)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0x3D00897B),
                            Color(0x0F0D9488),
                            Color.Transparent
                        )
                    )
                )

                // Draw Stroke
                drawPath(
                    path = path,
                    color = Color(0xFF176653),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                )

                // Draw pulse dots with halo
                points.forEach { pt ->
                    drawCircle(
                        color = Color.White,
                        radius = 5.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = Color(0xFF176653),
                        radius = 3.dp.toPx(),
                        center = pt
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Time Axis
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("6 AM", "9 AM", "12 PM", "3 PM", "6 PM", "9 PM").forEach { time ->
                    Text(
                        text = time,
                        fontSize = 11.sp,
                        color = Color(0xFF68766F),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun TelemetryChip(label: String, value: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.08f))
            .border(1.dp, color.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = "$label: ",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF68766F)
        )
        Text(
            text = value,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = color
        )
    }
}
