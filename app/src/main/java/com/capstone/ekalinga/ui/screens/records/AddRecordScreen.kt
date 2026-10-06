package com.capstone.ekalinga.ui.screens.records

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.capstone.ekalinga.ui.components.GradientButton
import com.capstone.ekalinga.ui.theme.LightPrimary
import android.widget.Toast

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddRecordScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: RecordsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val type by viewModel.type.collectAsState()
    val title by viewModel.title.collectAsState()
    val value by viewModel.value.collectAsState()
    val unit by viewModel.unit.collectAsState()
    val notes by viewModel.notes.collectAsState()
    val statusBadge by viewModel.statusBadge.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

    LaunchedEffect(key1 = true) {
        viewModel.recordEvents.collect { event ->
            when (event) {
                is RecordEvent.RecordAddedSuccess -> {
                    navController.popBackStack()
                }
                is RecordEvent.SaveFailure -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add Health Record", fontWeight = FontWeight.ExtraBold, color = Color(0xFF172722)) },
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
            if (viewModel.isFamilyUpload) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = null,
                            tint = Color(0xFF2563EB),
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Family Upload Mode",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.5.sp,
                                color = Color(0xFF1E40AF)
                            )
                            Text(
                                text = "Saving directly to linked Senior Citizen's digital records.",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF2563EB)
                            )
                        }
                    }
                }
            }

            // Segmented/Chip Selector for Record Type
            Text(
                text = "Select Record Type",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF35463F),
                modifier = Modifier.align(Alignment.Start)
            )
            Spacer(modifier = Modifier.height(10.dp))
            
            val typesList = listOf(
                Pair("VITALS", "Vitals"),
                Pair("LAB_RESULTS", "Lab"),
                Pair("DOCTOR_VISIT", "Visit"),
                Pair("OTHER", "Other")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                typesList.forEach { (typeId, name) ->
                    val selected = type == typeId
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(if (selected) Color(0xFF176653) else Color(0xFFE1E7E2))
                            .clickable { viewModel.onTypeChanged(typeId) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = name,
                            color = if (selected) Color.White else Color(0xFF1E293B),
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Form inputs
            OutlinedTextField(
                value = title,
                onValueChange = { viewModel.onTitleChanged(it) },
                label = { Text("Record Title (e.g. Blood Pressure)", color = Color(0xFF4E5D55)) },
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedTextField(
                    value = value,
                    onValueChange = { viewModel.onValueChanged(it) },
                    label = { Text("Value (e.g. 120)", color = Color(0xFF4E5D55)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFF172722),
                        unfocusedTextColor = Color(0xFF172722),
                        focusedBorderColor = LightPrimary,
                        unfocusedBorderColor = Color(0xFF94A3B8)
                    ),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { viewModel.onUnitChanged(it) },
                    label = { Text("Unit (e.g. mmHg)", color = Color(0xFF4E5D55)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFF172722),
                        unfocusedTextColor = Color(0xFF172722),
                        focusedBorderColor = LightPrimary,
                        unfocusedBorderColor = Color(0xFF94A3B8)
                    ),
                    modifier = Modifier.weight(0.8f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Digital Document Upload (New Feature)
            Text(
                text = "Attach Medical Document",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF35463F),
                modifier = Modifier.align(Alignment.Start)
            )
            Spacer(modifier = Modifier.height(10.dp))

            val context = LocalContext.current
            val filePicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetContent()
            ) { uri: Uri? ->
                if (uri != null) {
                    val cursor = context.contentResolver.query(uri, null, null, null, null)
                    cursor?.use {
                        if (it.moveToFirst()) {
                            val nameIdx = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (nameIdx != -1) {
                                val name = it.getString(nameIdx)
                                viewModel.onFileSelected(uri, name)
                            }
                        }
                    }
                }
            }

            val selectedFileName by viewModel.selectedFileName.collectAsState()

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.5.dp, Color(0xFF176653).copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                    .background(Color(0xFFF5F7F4))
                    .clickable { filePicker.launch("*/*") }
                    .padding(vertical = 16.dp, horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (selectedFileName != null) Icons.Default.CheckCircle else Icons.Default.UploadFile,
                        contentDescription = null,
                        tint = if (selectedFileName != null) Color(0xFF16A34A) else Color(0xFF68766F),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = selectedFileName ?: "Select Laboratory Result / PDF / Image",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selectedFileName != null) Color(0xFF1E293B) else Color(0xFF68766F)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Condition Status Selector
            Text(
                text = "Clinical Status",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF35463F),
                modifier = Modifier.align(Alignment.Start)
            )
            Spacer(modifier = Modifier.height(10.dp))

            val statusList = listOf("Normal", "Elevated", "High", "Critical")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                statusList.forEach { status ->
                    val selected = statusBadge == status
                    val color = when(status) {
                        "Normal" -> Color(0xFF16A34A)
                        "Elevated" -> Color(0xFFD97706)
                        "High" -> Color(0xFFEA580C)
                        "Critical" -> Color(0xFFDC2626)
                        else -> Color(0xFF176653)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) color else Color(0xFFF1F5F9))
                            .border(1.dp, if (selected) color else Color(0xFFE1E7E2), RoundedCornerShape(12.dp))
                            .clickable { viewModel.onStatusChanged(status) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = status,
                            color = if (selected) Color.White else Color(0xFF4E5D55),
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = notes,
                onValueChange = { viewModel.onNotesChanged(it) },
                label = { Text("Notes & Details (Optional)", color = Color(0xFF4E5D55)) },
                minLines = 3,
                maxLines = 5,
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
                    text = "Save Record",
                    onClick = { viewModel.addRecord() },
                    enabled = title.isNotBlank() && (value.isNotBlank() || selectedFileName != null || notes.isNotBlank())
                )
            }
        }
    }
}
