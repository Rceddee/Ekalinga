package com.capstone.ekalinga.ui.screens.profile

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bloodtype
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.capstone.ekalinga.ui.components.BottomNavBar
import com.capstone.ekalinga.ui.components.navigateToTab
import com.capstone.ekalinga.ui.navigation.Screen
import com.capstone.ekalinga.ui.theme.LightPrimary
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.automirrored.filled.ArrowBack

@Composable
fun ProfileScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val currentUser by viewModel.currentUser.collectAsState()
    val isEditing by viewModel.isEditing.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()

    val editName by viewModel.editName.collectAsState()
    val editDob by viewModel.editDob.collectAsState()
    val editBloodType by viewModel.editBloodType.collectAsState()
    val editHeight by viewModel.editHeight.collectAsState()
    val editWeight by viewModel.editWeight.collectAsState()

    val isSenior = currentUser?.role == "SENIOR"
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                ProfileEvent.SaveSuccess ->
                    Toast.makeText(context, "Profile saved.", Toast.LENGTH_SHORT).show()
                is ProfileEvent.SaveFailure ->
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    BackHandler {
        if (isSenior) {
            navController.navigateToTab(Screen.Home.route)
        } else {
            navController.navigate(Screen.FamilyDashboard.route) {
                popUpTo(Screen.FamilyDashboard.route) { inclusive = true }
            }
        }
    }

    Scaffold(
        bottomBar = {
            if (isSenior) {
                BottomNavBar(
                    navController = navController,
                    currentRoute = Screen.Profile.route
                )
            }
        },
        containerColor = Color(0xFFF5F7F4)
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isSenior) {
                    IconButton(
                        onClick = {
                            navController.navigate(Screen.FamilyDashboard.route) {
                                popUpTo(Screen.FamilyDashboard.route) { inclusive = true }
                            }
                        },
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color(0xFF172722))
                    }
                }
                
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isSenior) "Patient Medical Profile" else "My Profile",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF172722)
                    )
                    Text(
                        text = if (isSenior) "Confidential Clinical Records" else "Family Account",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF176653)
                    )
                }
                
                IconButton(onClick = {
                    if (isEditing) {
                        viewModel.saveProfile()
                    } else {
                        viewModel.toggleEditing()
                    }
                }) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF176653)
                        )
                    } else {
                        Icon(
                            imageVector = if (isEditing) Icons.Default.Save else Icons.Default.Edit,
                            contentDescription = if (isEditing) "Save" else "Edit",
                            tint = Color(0xFF176653)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Medical ID Patient Badge Card
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Avatar
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                        listOf(Color(0xFF004D40), Color(0xFF176653))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = currentUser?.getInitials() ?: "EK",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentUser?.name?.takeIf { it.isNotBlank() }
                                    ?: currentUser?.email?.substringBefore("@")
                                    ?: "Senior Patient",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF172722)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = currentUser?.email?.takeIf { it.isNotBlank() } ?: "Patient Account",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF68766F)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFFE7F1EB))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Role: ${currentUser?.role?.uppercase() ?: "SENIOR"}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF004D40)
                                    )
                                }
                                if ((currentUser?.bloodType ?: "").isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xFFFFF1F2))
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "Blood: ${currentUser?.bloodType}",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF991B1B)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Profile Details Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Clinical Information",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF172722)
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    if (isEditing) {
                        // Editable Fields
                        OutlinedTextField(
                            value = editName,
                            onValueChange = { viewModel.onNameChanged(it) },
                            label = { Text("Full Name", color = Color(0xFF4E5D55)) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color(0xFF172722),
                                unfocusedTextColor = Color(0xFF172722),
                                focusedBorderColor = Color(0xFF176653),
                                unfocusedBorderColor = Color(0xFFCBD5E1)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = editDob,
                            onValueChange = { viewModel.onDobChanged(it) },
                            label = { Text("Date of Birth (YYYY-MM-DD)", color = Color(0xFF4E5D55)) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color(0xFF172722),
                                unfocusedTextColor = Color(0xFF172722),
                                focusedBorderColor = Color(0xFF176653),
                                unfocusedBorderColor = Color(0xFFCBD5E1)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = editBloodType,
                            onValueChange = { viewModel.onBloodTypeChanged(it) },
                            label = { Text("Blood Type", color = Color(0xFF4E5D55)) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color(0xFF172722),
                                unfocusedTextColor = Color(0xFF172722),
                                focusedBorderColor = Color(0xFF176653),
                                unfocusedBorderColor = Color(0xFFCBD5E1)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = editHeight,
                                onValueChange = { viewModel.onHeightChanged(it) },
                                label = { Text("Height (cm)", color = Color(0xFF4E5D55)) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color(0xFF172722),
                                    unfocusedTextColor = Color(0xFF172722),
                                    focusedBorderColor = Color(0xFF176653),
                                    unfocusedBorderColor = Color(0xFFCBD5E1)
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = editWeight,
                                onValueChange = { viewModel.onWeightChanged(it) },
                                label = { Text("Weight (kg)", color = Color(0xFF4E5D55)) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color(0xFF172722),
                                    unfocusedTextColor = Color(0xFF172722),
                                    focusedBorderColor = Color(0xFF176653),
                                    unfocusedBorderColor = Color(0xFFCBD5E1)
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        // Read-only Profile Rows
                        ProfileInfoRow(
                            icon = Icons.Default.Person,
                            label = "Name",
                            value = currentUser?.name?.ifEmpty { "Not specified" } ?: "Not specified"
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))
                        ProfileInfoRow(
                            icon = Icons.Default.Cake,
                            label = "Date of Birth",
                            value = currentUser?.dob?.ifEmpty { "Not specified" } ?: "Not specified"
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))
                        ProfileInfoRow(
                            icon = Icons.Default.Bloodtype,
                            label = "Blood Type",
                            value = currentUser?.bloodType?.ifEmpty { "Not recorded" } ?: "Not recorded"
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))
                        ProfileInfoRow(
                            icon = Icons.Default.Height,
                            label = "Height",
                            value = if ((currentUser?.height ?: 0.0) > 0) "${currentUser?.height} cm" else "Not recorded"
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))
                        ProfileInfoRow(
                            icon = Icons.Default.MonitorWeight,
                            label = "Weight",
                            value = if ((currentUser?.weight ?: 0.0) > 0) "${currentUser?.weight} kg" else "Not recorded"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Sign Out Button
            Button(
                onClick = {
                    viewModel.signOut()
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFEE2E2),
                    contentColor = Color(0xFFDC2626)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Sign Out",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp
                )
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun ProfileInfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(Color(0xFFCCFBF1), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFF0F766E),
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF4E5D55)
            )
            Text(
                text = value,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF172722)
            )
        }
    }
}
