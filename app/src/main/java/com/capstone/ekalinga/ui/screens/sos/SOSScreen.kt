package com.capstone.ekalinga.ui.screens.sos

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.telephony.SmsManager
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.capstone.ekalinga.data.model.EmergencyContact
import com.capstone.ekalinga.notifications.SOSLocationService
import com.capstone.ekalinga.ui.components.BottomNavBar
import com.capstone.ekalinga.ui.components.navigateToTab
import com.capstone.ekalinga.ui.components.EkaligaHeader
import com.capstone.ekalinga.ui.navigation.Screen
import kotlinx.coroutines.launch

@Composable
fun SOSScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: SOSViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val contacts by viewModel.contacts.collectAsState()
    val isSendingSOS by viewModel.isSendingSOS.collectAsState()
    val sosStatus by viewModel.sosStatus.collectAsState()
    val currentAddress by viewModel.currentAddress.collectAsState()
    val activeIncident by viewModel.activeIncident.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val unreadCount by viewModel.unreadNotificationsCount.collectAsState()

    val contactName by viewModel.name.collectAsState()
    val contactPhone by viewModel.phoneNumber.collectAsState()
    val contactRelationship by viewModel.relationship.collectAsState()
    val isPrimaryContact by viewModel.isPrimary.collectAsState()

    var showAddContactDialog by remember { mutableStateOf(false) }
    var contactToDelete by remember { mutableStateOf<EmergencyContact?>(null) }
    var showPermissionDeniedDialog by remember { mutableStateOf(false) }

    LaunchedEffect(activeIncident?.id, currentUser?.id) {
        val incident = activeIncident
        if (incident == null) {
            SOSLocationService.stop(context)
        } else {
            val userId = currentUser?.id.orEmpty()
            if (userId.isNotBlank()) {
                try {
                    SOSLocationService.start(context, userId, incident.id)
                } catch (error: Exception) {
                    Log.e("SOSScreen", "Could not start active SOS location sharing", error)
                }
            }
        }
    }

    // Permission Launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineLocationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseLocationGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        
        val smsGranted = permissions[Manifest.permission.SEND_SMS] == true
        if (!fineLocationGranted && !coarseLocationGranted) {
            showPermissionDeniedDialog = true
        }
        if (!smsGranted) {
            Log.w("SOSScreen", "SMS permission was not granted; SOS will still alert linked family")
        }
        viewModel.triggerSOS()
    }

    // 3-second hold animation state
    val holdProgress = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Pulsing animation for ring
    val infiniteTransition = rememberInfiniteTransition(label = "SOSPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "PulseScale"
    )

    // Dispatch SMS directly from the senior's SIM; family push is sent by the trusted Worker.
    LaunchedEffect(Unit) {
        viewModel.sosEvents.collect { event ->
            when (event) {
                is SOSEvent.SendEmergencySms -> {
                    if (event.allPhones.isEmpty()) {
                        viewModel.onSmsDispatchCompleted(0, 0)
                        return@collect
                    }
                    val smsPermissionGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.SEND_SMS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!smsPermissionGranted) {
                        try {
                            val recipientString = event.allPhones.distinct().joinToString(",")
                            val smsIntent = Intent(
                                Intent.ACTION_SENDTO,
                                Uri.parse("smsto:$recipientString")
                            ).apply {
                                putExtra("sms_body", event.message)
                                putExtra(Intent.EXTRA_TEXT, event.message)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(smsIntent)
                            viewModel.onSmsDispatchCompleted(0, 0, usedFallbackApp = true)
                        } catch (error: Exception) {
                            Log.e("SOSScreen", "Could not open SMS app for SOS fallback", error)
                            viewModel.onSmsDispatchCompleted(0, event.allPhones.size, usedFallbackApp = false)
                        }
                        return@collect
                    }
                    try {
                        @Suppress("DEPRECATION")
                        val smsManager = SmsManager.getDefault()
                        var submitted = 0
                        var failed = 0
                        event.allPhones.distinct().forEach { phone ->
                            try {
                                smsManager.sendTextMessage(
                                    phone,
                                    null,
                                    event.message,
                                    null,
                                    null
                                )
                                submitted += 1
                            } catch (error: Exception) {
                                Log.e("SOSScreen", "Failed to submit SOS SMS to a saved contact", error)
                                failed += 1
                            }
                        }
                        viewModel.onSmsDispatchCompleted(submitted, failed)
                    } catch (error: SecurityException) {
                        Log.e("SOSScreen", "SMS permission is unavailable for SOS", error)
                        viewModel.onSmsDispatchCompleted(0, event.allPhones.size)
                    } catch (error: Exception) {
                        Log.e("SOSScreen", "Failed to submit SOS SMS", error)
                        viewModel.onSmsDispatchCompleted(0, event.allPhones.size)
                    }
                }
            }
        }
    }

    BackHandler {
        navController.navigateToTab(Screen.Home.route)
    }

    Scaffold(
        bottomBar = {
            BottomNavBar(
                navController = navController,
                currentRoute = Screen.SOS.route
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
                title = "Emergency SOS",
                subtitle = "EMERGENCY DISPATCH",
                userInitials = currentUser?.getInitials() ?: "EK",
                unreadNotifications = unreadCount,
                onProfileClick = { navController.navigate(Screen.Profile.route) },
                onNotificationClick = { navController.navigate(Screen.Notifications.route) }
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item {
                    Spacer(modifier = Modifier.height(10.dp))

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(240.dp)
                            .fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(230.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(Color(0xFFDC2626).copy(alpha = 0.15f))
                        )

                        Canvas(
                            modifier = Modifier.size(210.dp)
                        ) {
                            drawArc(
                                color = Color(0xFFDC2626).copy(alpha = 0.2f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round),
                                topLeft = Offset(6.dp.toPx(), 6.dp.toPx()),
                                size = Size(
                                    size.width - 12.dp.toPx(),
                                    size.height - 12.dp.toPx()
                                )
                            )
                            drawArc(
                                color = Color(0xFFB91C1C),
                                startAngle = -90f,
                                sweepAngle = holdProgress.value * 360f,
                                useCenter = false,
                                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round),
                                topLeft = Offset(6.dp.toPx(), 6.dp.toPx()),
                                size = Size(
                                    size.width - 12.dp.toPx(),
                                    size.height - 12.dp.toPx()
                                )
                            )
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(175.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(Color(0xFFFE5F55), Color(0xFFDC2626))
                                    )
                                )
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onPress = {
                                            isHolding = true
                                            val job = scope.launch {
                                                holdProgress.snapTo(0f)
                                                holdProgress.animateTo(
                                                    targetValue = 1f,
                                                    animationSpec = tween(3000, easing = LinearEasing)
                                                )
                                                
                                                // Check permissions before triggering SOS
                                                val fineLocation = ContextCompat.checkSelfPermission(
                                                    context, Manifest.permission.ACCESS_FINE_LOCATION
                                                ) == PackageManager.PERMISSION_GRANTED
                                                val coarseLocation = ContextCompat.checkSelfPermission(
                                                    context, Manifest.permission.ACCESS_COARSE_LOCATION
                                                ) == PackageManager.PERMISSION_GRANTED
                                                val hasLocation = fineLocation || coarseLocation

                                                if (hasLocation) {
                                                    viewModel.triggerSOS()
                                                } else {
                                                    val permissionsToRequest = buildList {
                                                        add(Manifest.permission.ACCESS_FINE_LOCATION)
                                                        add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                                        if (ContextCompat.checkSelfPermission(
                                                                context,
                                                                Manifest.permission.SEND_SMS
                                                            ) != PackageManager.PERMISSION_GRANTED
                                                        ) {
                                                            add(Manifest.permission.SEND_SMS)
                                                        }
                                                    }
                                                    permissionLauncher.launch(permissionsToRequest.toTypedArray())
                                                }
                                            }
                                            tryAwaitRelease()
                                            isHolding = false
                                            job.cancel()
                                            scope.launch {
                                                holdProgress.animateTo(0f, animationSpec = tween(300))
                                            }
                                        }
                                    )
                                }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "SOS",
                                    tint = Color.White,
                                    modifier = Modifier.size(46.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (isSendingSOS) "SENDING..." else "SOS",
                                    color = Color.White,
                                    fontSize = if (isSendingSOS) 24.sp else 48.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Hold for 3 seconds",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    sosStatus?.let { status ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFEE2E2)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = status,
                                color = Color(0xFF991B1B),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(14.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    activeIncident?.let { incident ->
                        Button(
                            onClick = { viewModel.cancelSOS() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF991B1B)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                        ) {
                            Text("Cancel SOS", fontWeight = FontWeight.Bold)
                        }
                    }

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFDBEAFE)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.LocationOn, null, tint = Color(0xFF1E40AF), modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Current Location", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF172722))
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF16A34A))
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("GPS Active", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF166534))
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = currentAddress,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1E293B),
                                lineHeight = 20.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFEE2E2)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Call, null, tint = Color(0xFFDC2626), modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Emergency Contacts", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF172722))
                        }

                        Button(
                            onClick = { showAddContactDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                if (contacts.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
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
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFEE2E2)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.PersonAdd, null, tint = Color(0xFFDC2626), modifier = Modifier.size(24.dp))
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "No Emergency Contacts",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = Color(0xFF172722)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Add family members or doctors who should receive your emergency alerts.",
                                    fontSize = 13.sp,
                                    color = Color(0xFF68766F),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = { showAddContactDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Emergency Contact", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    items(contacts) { contact ->
                        EmergencyContactCard(
                            contact = contact,
                            userName = userName,
                            currentAddress = currentAddress,
                            onDelete = { contactToDelete = contact }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }

        if (showPermissionDeniedDialog) {
            AlertDialog(
                onDismissRequest = { showPermissionDeniedDialog = false },
                title = { Text("Location Access Required", fontWeight = FontWeight.Bold) },
                text = { Text("E-KALINGA needs location access to send your exact coordinates during an SOS. Please enable it in Settings.") },
                confirmButton = {
                    TextButton(onClick = { showPermissionDeniedDialog = false }) {
                        Text("OK")
                    }
                }
            )
        }

        if (showAddContactDialog) {
            AlertDialog(
                onDismissRequest = { showAddContactDialog = false },
                title = {
                    Text("Add Emergency Contact", fontWeight = FontWeight.ExtraBold, color = Color(0xFF172722), fontSize = 18.sp)
                },
                text = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = contactName,
                            onValueChange = { viewModel.onNameChanged(it) },
                            label = { Text("Contact Name (e.g. Maria Cruz)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFFDC2626),
                                unfocusedBorderColor = Color(0xFFCBD5E1)
                            )
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = contactPhone,
                            onValueChange = { viewModel.onPhoneChanged(it) },
                            label = { Text("Phone Number (e.g. 09171234567)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFFDC2626),
                                unfocusedBorderColor = Color(0xFFCBD5E1)
                            )
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = contactRelationship,
                            onValueChange = { viewModel.onRelationshipChanged(it) },
                            label = { Text("Relationship (e.g. Daughter, Doctor)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFFDC2626),
                                unfocusedBorderColor = Color(0xFFCBD5E1)
                            )
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Set as Primary Contact", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF35463F))
                            Switch(
                                checked = isPrimaryContact,
                                onCheckedChange = { viewModel.onPrimaryChanged(it) },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF166534), checkedTrackColor = Color(0xFFDCFCE7))
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.addContact()
                            showAddContactDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Save Contact", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddContactDialog = false }) {
                        Text("Cancel", color = Color(0xFF68766F))
                    }
                },
                shape = RoundedCornerShape(20.dp),
                containerColor = Color.White
            )
        }

        contactToDelete?.let { contact ->
            AlertDialog(
                onDismissRequest = { contactToDelete = null },
                title = { Text("Remove Contact", fontWeight = FontWeight.Bold) },
                text = { Text("Are you sure you want to remove ${contact.name} from your emergency contacts?") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deleteContact(contact.id)
                            contactToDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                    ) {
                        Text("Remove")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { contactToDelete = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@Composable
fun EmergencyContactCard(
    contact: EmergencyContact,
    userName: String,
    currentAddress: String,
    onDelete: () -> Unit
) {
    val context = LocalContext.current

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
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(
                        if (contact.isPrimary) Color(0xFFDCFCE7) else Color(0xFFE1E7E2)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = contact.avatarInitials.ifEmpty {
                        contact.name.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar()?.toString() }.take(2).joinToString("")
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (contact.isPrimary) Color(0xFF166534) else Color(0xFF1E293B)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = contact.name,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF172722)
                    )
                    if (contact.isPrimary) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFDCFCE7))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("Primary", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF166534))
                        }
                    }
                }
                Text(
                    text = "${contact.relationship} • ${contact.phoneNumber}",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF4E5D55)
                )
            }

            IconButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phoneNumber}"))
                    try { context.startActivity(intent) } catch (_: Exception) {}
                },
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFDCFCE7))
            ) {
                Icon(Icons.Default.Call, null, tint = Color(0xFF166534), modifier = Modifier.size(18.dp))
            }

            Spacer(modifier = Modifier.width(6.dp))

            IconButton(
                onClick = {
                    val smsIntent = Intent(Intent.ACTION_VIEW, Uri.parse("sms:${contact.phoneNumber}")).apply {
                        putExtra("sms_body", "EMERGENCY: $userName needs help at $currentAddress")
                    }
                    try { context.startActivity(smsIntent) } catch (_: Exception) {}
                },
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFDBEAFE))
            ) {
                Icon(Icons.Default.Message, null, tint = Color(0xFF1E40AF), modifier = Modifier.size(18.dp))
            }

            Spacer(modifier = Modifier.width(6.dp))

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFEE2E2))
            ) {
                Icon(Icons.Default.DeleteOutline, null, tint = Color(0xFFDC2626), modifier = Modifier.size(18.dp))
            }
        }
    }
}
