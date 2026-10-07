package com.capstone.ekalinga.ui.screens.medication

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.capstone.ekalinga.data.model.Medication
import com.capstone.ekalinga.ui.components.BottomNavBar
import com.capstone.ekalinga.ui.components.navigateToTab
import com.capstone.ekalinga.ui.components.EkaligaHeader
import com.capstone.ekalinga.ui.navigation.Screen
import com.capstone.ekalinga.ui.theme.LightPrimary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults

@Composable
fun MedicationScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: MedicationViewModel = hiltViewModel()
) {
    val medications by viewModel.medications.collectAsState()
    val selectedTab by viewModel.selectedTabIndex.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val unreadCount by viewModel.unreadNotificationsCount.collectAsState()
    val takenDoseIds by viewModel.takenDoseIds.collectAsState()
    val doseError by viewModel.doseError.collectAsState()

    val doseKeys = medications.flatMap { medication ->
        medication.timesList.ifEmpty { listOf("08:00 AM") }.map { time ->
            com.capstone.ekalinga.data.repository.MedicationDoseRepository.doseDocumentId(
                medication.id,
                com.capstone.ekalinga.data.repository.MedicationDoseRepository.todayDoseDate(
                    timeZoneId = medication.timeZoneId
                ),
                time
            )
        }
    }
    val takenCount = doseKeys.count { it in takenDoseIds }
    val totalCount = doseKeys.size.coerceAtLeast(1)

    val todayMeds = medications.filter {
        com.capstone.ekalinga.data.repository.MedicationDoseRepository.isScheduledToday(
            it.frequency,
            timeZoneId = it.timeZoneId
        )
    }
    val morningMeds = todayMeds.filter { it.timePeriod.equals("Morning", ignoreCase = true) || it.timePeriod.isEmpty() }
    val eveningMeds = todayMeds.filter { it.timePeriod.equals("Evening", ignoreCase = true) || it.timePeriod.equals("Night", ignoreCase = true) }

    BackHandler {
        navController.navigateToTab(Screen.Home.route)
    }

    Scaffold(
        bottomBar = {
            BottomNavBar(
                navController = navController,
                currentRoute = Screen.Medication.route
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
                title = "Medications",
                subtitle = "MEDICATION REGIMEN",
                userInitials = currentUser?.getInitials() ?: "EK",
                unreadNotifications = unreadCount,
                onProfileClick = { navController.navigate(Screen.Profile.route) },
                onNotificationClick = { navController.navigate(Screen.Notifications.route) }
            )
            doseError?.let {
                Text(
                    text = it,
                    color = Color(0xFFB91C1C),
                    fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }

            // Segmented Dual Tab Switcher
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFE1E7E2))
                        .padding(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selectedTab == 0) Color.White else Color.Transparent)
                            .clickable { viewModel.setTabIndex(0) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Today's Schedule",
                            fontSize = 13.5.sp,
                            fontWeight = if (selectedTab == 0) FontWeight.ExtraBold else FontWeight.Bold,
                            color = if (selectedTab == 0) Color(0xFF176653) else Color(0xFF4E5D55)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selectedTab == 1) Color.White else Color.Transparent)
                            .clickable { viewModel.setTabIndex(1) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Medication Inventory",
                            fontSize = 13.5.sp,
                            fontWeight = if (selectedTab == 1) FontWeight.ExtraBold else FontWeight.Bold,
                            color = if (selectedTab == 1) Color(0xFF176653) else Color(0xFF4E5D55)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (selectedTab == 0) {
                // TAB 1: TODAY'S SCHEDULE
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                ) {
                    item {
                        // Section Header with progress pill
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE7F1EB)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Medication,
                                        contentDescription = null,
                                        tint = Color(0xFF176653),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Daily Intake Schedule",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF172722)
                                )
                            }

                            if (medications.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(Color(0xFFECFDF5))
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "$takenCount/${medications.size} taken",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF047857)
                                    )
                                }
                            }
                        }
                    }

                    if (medications.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFE7F1EB)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Medication,
                                            contentDescription = null,
                                            tint = Color(0xFF176653),
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = "No Prescribed Medications",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF172722)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Add your daily medications to track dosages and receive timely intake alerts.",
                                        fontSize = 13.5.sp,
                                        color = Color(0xFF68766F),
                                        fontWeight = FontWeight.Medium,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(20.dp))
                                    Button(
                                        onClick = { navController.navigate(Screen.AddMedication.route) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF176653)),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Add First Medication", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    } else {
                        // Morning Section
                        if (morningMeds.isNotEmpty()) {
                            item {
                                Text(
                                    text = "🌅 Morning Regimen",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF004D40),
                                    modifier = Modifier.padding(top = 10.dp, bottom = 8.dp)
                                )
                            }
                            items(morningMeds) { med ->
                                ScheduleMedItemCard(
                                    medication = med,
                                    isDoseTaken = viewModel::isDoseTaken,
                                    onToggle = { time -> viewModel.markDoseTaken(med, time) }
                                )
                            }
                        }

                        // Evening Section
                        if (eveningMeds.isNotEmpty()) {
                            item {
                                Text(
                                    text = "🌙 Evening Regimen",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF004D40),
                                    modifier = Modifier.padding(top = 14.dp, bottom = 8.dp)
                                )
                            }
                            items(eveningMeds) { med ->
                                ScheduleMedItemCard(
                                    medication = med,
                                    isDoseTaken = viewModel::isDoseTaken,
                                    onToggle = { time -> viewModel.markDoseTaken(med, time) }
                                )
                            }
                        }

                        // Other / Any Time Medications
                        val remainingMeds = todayMeds.filter { !morningMeds.contains(it) && !eveningMeds.contains(it) }
                        if (remainingMeds.isNotEmpty()) {
                            item {
                                Text(
                                    text = "🕒 Scheduled Medications",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF004D40),
                                    modifier = Modifier.padding(top = 14.dp, bottom = 8.dp)
                                )
                            }
                            items(remainingMeds) { med ->
                                ScheduleMedItemCard(
                                    medication = med,
                                    isDoseTaken = viewModel::isDoseTaken,
                                    onToggle = { time -> viewModel.markDoseTaken(med, time) }
                                )
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            } else {
                // TAB 2: MEDICATION INVENTORY
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Medication Stock",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF172722)
                            )

                            // + Add Button
                            Button(
                                onClick = { navController.navigate(Screen.AddMedication.route) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF176653)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (medications.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Medication,
                                        contentDescription = null,
                                        tint = Color(0xFF68766F),
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Inventory is Empty",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF172722)
                                    )
                                    Text(
                                        text = "Track pill counts and receive low-stock refill reminders.",
                                        fontSize = 13.sp,
                                        color = Color(0xFF68766F),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        items(medications) { med ->
                            var showDeleteConfirm by remember { mutableStateOf(false) }

                            InventoryMedItemCard(
                                medication = med,
                                onRefill = { amount -> viewModel.refillMedication(med, amount) },
                                onEdit = {
                                    navController.navigate(
                                        "${Screen.AddMedication.route}?medicationId=${android.net.Uri.encode(med.id)}"
                                    )
                                },
                                onDelete = { showDeleteConfirm = true }
                            )

                            if (showDeleteConfirm) {
                                AlertDialog(
                                    onDismissRequest = { showDeleteConfirm = false },
                                    title = { Text("Delete Medication", fontWeight = FontWeight.Bold) },
                                    text = { Text("Remove ${med.name} from your inventory? This cannot be undone.") },
                                    confirmButton = {
                                        Button(
                                            onClick = {
                                                viewModel.deleteMedication(med.id)
                                                showDeleteConfirm = false
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                                        ) {
                                            Text("Delete", fontWeight = FontWeight.Bold)
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showDeleteConfirm = false }) {
                                            Text("Cancel", color = Color(0xFF68766F))
                                        }
                                    },
                                    shape = RoundedCornerShape(20.dp),
                                    containerColor = Color.White
                                )
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@Composable
fun ScheduleMedItemCard(
    medication: Medication,
    isDoseTaken: (Medication, String) -> Boolean,
    onToggle: (String) -> Unit
) {
    val (badgeBg, badgeText) = when (medication.colorTag) {
        "Yellow" -> Pair(Color(0xFFFEF3C7), Color(0xFF92400E))
        "Purple" -> Pair(Color(0xFFEDE9FE), Color(0xFF5B21B6))
        "Blue" -> Pair(Color(0xFFDBEAFE), Color(0xFF1E40AF))
        "Red" -> Pair(Color(0xFFFEE2E2), Color(0xFF991B1B))
        else -> Pair(Color(0xFFCCFBF1), Color(0xFF0F766E))
    }

    val times = medication.timesList.ifEmpty { listOf("08:00 AM") }
    val allDosesTaken = times.all { isDoseTaken(medication, it) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (allDosesTaken) Color(0xFFF1F5F9) else Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (allDosesTaken) 0.dp else 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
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
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(badgeBg)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = medication.dosage,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = badgeText
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column {
                    Text(
                        text = medication.name,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (allDosesTaken) Color(0xFF4E5D55) else Color(0xFF172722)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = medication.frequency.ifBlank { "Daily" },
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF4E5D55)
                    )
                }
            }

            times.forEach { time ->
                val taken = isDoseTaken(medication, time)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = time,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (taken) Color(0xFF166534) else Color(0xFF176653)
                    )
                    Button(
                        onClick = { onToggle(time) },
                        enabled = !taken,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (taken) Color(0xFFDCFCE7) else Color(0xFF176653),
                            disabledContainerColor = Color(0xFFDCFCE7)
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = if (taken) "TAKEN" else "TAKE",
                            color = if (taken) Color(0xFF166534) else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InventoryMedItemCard(
    medication: Medication,
    onRefill: (Int) -> Unit,
    onEdit: () -> Unit = {},
    onDelete: () -> Unit = {}
) {
    var showRefillDialog by remember { mutableStateOf(false) }
    var refillAmount by remember { mutableStateOf("30") }

    val (badgeBg, badgeText) = when (medication.colorTag) {
        "Yellow" -> Pair(Color(0xFFFEF3C7), Color(0xFF92400E))
        "Purple" -> Pair(Color(0xFFEDE9FE), Color(0xFF5B21B6))
        "Blue" -> Pair(Color(0xFFDBEAFE), Color(0xFF1E40AF))
        "Red" -> Pair(Color(0xFFFEE2E2), Color(0xFF991B1B))
        else -> Pair(Color(0xFFCCFBF1), Color(0xFF0F766E))
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = medication.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF172722)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(badgeBg)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = medication.dosage,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = badgeText
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = medication.frequency,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF4E5D55)
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${medication.quantityRemaining}",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (medication.isLowStock) Color(0xFFDC2626) else Color(0xFF172722)
                )
                Text(
                    text = "pills left",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF68766F)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Refill Button
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFFF1F5F9))
                            .clickable { onEdit() }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit medication",
                            tint = Color(0xFF176653),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (medication.isLowStock) Color(0xFFFEE2E2) else Color(0xFFE7F1EB))
                            .clickable { showRefillDialog = true }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (medication.isLowStock) "⚠ Refill" else "+ Refill",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (medication.isLowStock) Color(0xFF991B1B) else Color(0xFF0F766E)
                        )
                    }
                    // Delete Button
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFFF1F5F9))
                            .clickable { onDelete() }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }

    // Refill Dialog
    if (showRefillDialog) {
        AlertDialog(
            onDismissRequest = { showRefillDialog = false },
            title = {
                Text("Refill ${medication.name}", fontWeight = FontWeight.ExtraBold, color = Color(0xFF172722))
            },
            text = {
                Column {
                    Text(
                        text = "Current stock: ${medication.quantityRemaining} pills",
                        fontSize = 13.sp,
                        color = Color(0xFF68766F)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "How many pills did you purchase?",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF35463F)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    androidx.compose.material3.OutlinedTextField(
                        value = refillAmount,
                        onValueChange = { str -> refillAmount = str.filter { it.isDigit() } },
                        label = { Text("Number of pills") },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF176653),
                            unfocusedBorderColor = Color(0xFFCBD5E1)
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(10, 14, 28, 30, 60, 90).forEach { qty ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (refillAmount == qty.toString()) Color(0xFF176653) else Color(0xFFF1F5F9))
                                    .clickable { refillAmount = qty.toString() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = qty.toString(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (refillAmount == qty.toString()) Color.White else Color(0xFF4E5D55)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amount = refillAmount.toIntOrNull() ?: 0
                        if (amount > 0) {
                            onRefill(amount)
                            showRefillDialog = false
                            refillAmount = "30"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF176653)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Add to Stock", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRefillDialog = false }) {
                    Text("Cancel", color = Color(0xFF68766F))
                }
            },
            shape = RoundedCornerShape(20.dp),
            containerColor = Color.White
        )
    }
}
