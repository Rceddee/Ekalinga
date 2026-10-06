package com.capstone.ekalinga.ui.screens.family

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.capstone.ekalinga.data.model.FamilyMember
import com.capstone.ekalinga.data.model.FamilyNotification
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.text.font.FontFamily
import com.capstone.ekalinga.ui.components.BottomNavBar
import com.capstone.ekalinga.ui.components.navigateToTab
import com.capstone.ekalinga.ui.components.EkaligaHeader
import com.capstone.ekalinga.ui.navigation.Screen
import com.capstone.ekalinga.ui.theme.LightPrimary

@Composable
fun FamilyAccessScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: FamilyAccessViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val familyMembers by viewModel.familyMembers.collectAsState()
    val activityLogs by viewModel.activityLogs.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val unreadCount by viewModel.unreadNotificationsCount.collectAsState()

    val sosPermission by viewModel.sosAlertsPermission.collectAsState()
    val rxPermission by viewModel.prescriptionUpdatesPermission.collectAsState()
    val notesPermission by viewModel.personalNotesPermission.collectAsState()

    var showInviteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                is FamilyAccessEvent.Success -> event.message
                is FamilyAccessEvent.Error -> event.message
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    BackHandler {
        navController.navigateToTab(Screen.Home.route)
    }

    Scaffold(
        bottomBar = {
            BottomNavBar(
                navController = navController,
                currentRoute = Screen.FamilyAccess.route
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
                title = "Family Access",
                subtitle = "CAREGIVER PORTAL",
                userInitials = currentUser?.getInitials() ?: "EK",
                unreadNotifications = unreadCount,
                onProfileClick = { navController.navigate(Screen.Profile.route) },
                onNotificationClick = { navController.navigate(Screen.Notifications.route) },
                actionButton = {
                    IconButton(
                        onClick = { 
                            val uid = currentUser?.id ?: return@IconButton
                            viewModel.refreshData() 
                        },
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

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
            ) {
                // Info Subtitle Banner
                item {
                    Text(
                        text = "Authorized family caregivers can view your vital statistics, medication intake, and receive SOS alerts.",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF35463F),
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }

                // Senior Caregiver Link ID Card
                item {
                    val clipboardManager = LocalClipboardManager.current
                    val seniorId = currentUser?.id ?: ""
                    val seniorName = currentUser?.name?.ifBlank { "Senior Patient" } ?: "Senior Patient"

                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        border = BorderStroke(1.dp, Color(0xFFE1E7E2)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 20.dp)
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
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFFE7F1EB)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, tint = Color(0xFF176653), modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Caregiver Link ID",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF172722)
                                        )
                                        Text(
                                            text = seniorName,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFF68766F)
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (seniorId.isNotEmpty()) {
                                            clipboardManager.setText(AnnotatedString(seniorId))
                                            Toast.makeText(context, "Link ID copied!", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF176653)),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Copy", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFF5F7F4))
                                    .border(1.dp, Color(0xFFE1E7E2), RoundedCornerShape(12.dp))
                                    .padding(14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (seniorId.isNotEmpty()) seniorId else "Loading ID...",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFF172722),
                                    letterSpacing = 1.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Share this secure code with your primary family caregiver. They must enter this ID in their app to begin monitoring your health status.",
                                fontSize = 12.5.sp,
                                color = Color(0xFF68766F),
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Section 1: Linked Family Members (Figure 3.13)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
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
                                Icon(Icons.Default.People, null, tint = Color(0xFF176653), modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Linked Caregivers",
                                fontSize = 17.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF172722)
                            )
                        }

                        Button(
                            onClick = { showInviteDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF176653)),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Invite", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }

                if (familyMembers.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE7F1EB)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.People, null, tint = Color(0xFF176653), modifier = Modifier.size(24.dp))
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "No Caregivers Linked Yet",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF172722)
                                )
                                Text(
                                    text = "Tap '+ Invite' or share your Caregiver Link ID above with your family.",
                                    fontSize = 12.5.sp,
                                    color = Color(0xFF68766F),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                } else {
                    items(familyMembers) { member ->
                        LinkedFamilyMemberCard(
                            member = member,
                            onDelete = { viewModel.removeFamilyMember(member.id) }
                        )
                    }
                }

                // Section 2: Sharing Permissions (Figure 3.13)
                item {
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFCCFBF1)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Lock, null, tint = Color(0xFF0F766E), modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sharing Permissions",
                            fontSize = 17.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF172722)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            // Permission 1: Emergency SOS Alerts
                            PermissionSwitchRow(
                                title = "Emergency SOS Alerts",
                                subtitle = "Instant notifications when SOS is triggered",
                                checked = sosPermission,
                                onCheckedChange = { viewModel.toggleSosAlerts(it) }
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            // Permission 2: Prescription & Med Updates
                            PermissionSwitchRow(
                                title = "Prescription & Med Updates",
                                subtitle = "Alerts when prescriptions are updated or meds missed",
                                checked = rxPermission,
                                onCheckedChange = { viewModel.togglePrescriptionUpdates(it) }
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            // Permission 3: Personal Health Notes
                            PermissionSwitchRow(
                                title = "Personal Health Notes",
                                subtitle = "Allow family to view doctor notes and personal logs",
                                checked = notesPermission,
                                onCheckedChange = { viewModel.togglePersonalNotes(it) }
                            )
                        }
                    }
                }

                // Section 3: Family Activity Log (Figure 3.13)
                item {
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFCCFBF1)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.History, null, tint = Color(0xFF0F766E), modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Family Activity Log",
                            fontSize = 17.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF172722)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                items(activityLogs) { log ->
                    FamilyActivityLogItem(log = log)
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }

        // Invite Family Member Dialog
        if (showInviteDialog) {
            InviteFamilyMemberDialog(
                onDismiss = { showInviteDialog = false },
                onInvite = { name, rel, phone, access ->
                    viewModel.inviteMember(name, rel, phone, access)
                    showInviteDialog = false
                }
            )
        }
    }
}

@Composable
fun LinkedFamilyMemberCard(
    member: FamilyMember,
    onDelete: () -> Unit = {}
) {
    var showDeleteDialog by remember { mutableStateOf(false) }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Revoke Caregiver Access", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to remove ${member.name} from your linked family caregivers?") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    onDelete()
                }) {
                    Text("Remove", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val isFullAccess = member.accessLevel.equals("Full Access", ignoreCase = true)

    val (avatarBg, avatarText) = when {
        member.avatarInitials == "MS" -> Pair(Color(0xFFCCFBF1), Color(0xFF0F766E))
        member.avatarInitials == "JS" -> Pair(Color(0xFFDBEAFE), Color(0xFF1E40AF))
        else -> Pair(Color(0xFFEDE9FE), Color(0xFF6D28D9))
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                // Avatar Initials Circle
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(avatarBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = member.avatarInitials.ifEmpty { "FM" },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = avatarText
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = "${member.name} (${member.relationship})",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF172722)
                    )
                    Text(
                        text = member.lastActive,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF4E5D55)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                // Access Level Badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isFullAccess) Color(0xFFDCFCE7) else Color(0xFFE1E7E2))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = member.accessLevel,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isFullAccess) Color(0xFF166534) else Color(0xFF35463F)
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove Member", tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun PermissionSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF172722)
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF4E5D55),
                lineHeight = 16.sp
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF176653),
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFF94A3B8)
            )
        )
    }
}

@Composable
fun FamilyActivityLogItem(log: FamilyNotification) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF176653))
            )

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = log.message,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF172722)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = log.timeAgo,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF4E5D55)
            )
        }
    }
}

@Composable
fun InviteFamilyMemberDialog(
    onDismiss: () -> Unit,
    onInvite: (String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var relationship by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var accessLevel by remember { mutableStateOf("View Only") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Invite Family Member", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF172722))
                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name (e.g. Maria Santos)", color = Color(0xFF4E5D55)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFF172722),
                        unfocusedTextColor = Color(0xFF172722),
                        focusedBorderColor = LightPrimary,
                        unfocusedBorderColor = Color(0xFF94A3B8)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = relationship,
                    onValueChange = { relationship = it },
                    label = { Text("Relationship (e.g. Daughter)", color = Color(0xFF4E5D55)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFF172722),
                        unfocusedTextColor = Color(0xFF172722),
                        focusedBorderColor = LightPrimary,
                        unfocusedBorderColor = Color(0xFF94A3B8)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number", color = Color(0xFF4E5D55)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFF172722),
                        unfocusedTextColor = Color(0xFF172722),
                        focusedBorderColor = LightPrimary,
                        unfocusedBorderColor = Color(0xFF94A3B8)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (accessLevel == "Full Access") Color(0xFF176653) else Color(0xFFE1E7E2))
                            .clickable { accessLevel = "Full Access" }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Full Access",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            color = if (accessLevel == "Full Access") Color.White else Color(0xFF1E293B)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (accessLevel == "View Only") Color(0xFF176653) else Color(0xFFE1E7E2))
                            .clickable { accessLevel = "View Only" }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "View Only",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            color = if (accessLevel == "View Only") Color.White else Color(0xFF1E293B)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color(0xFF4E5D55))
                    ) {
                        Text("Cancel", fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                onInvite(name, relationship, phone, accessLevel)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Send Invite", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}
