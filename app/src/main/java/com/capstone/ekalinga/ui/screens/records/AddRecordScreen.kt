package com.capstone.ekalinga.ui.screens.records

import android.net.Uri
import android.provider.OpenableColumns
import android.app.DatePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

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
    val notes by viewModel.notes.collectAsState()
    val recordDate by viewModel.recordDate.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val selectedFileName by viewModel.selectedFileName.collectAsState()
    var typeMenuExpanded by remember { mutableStateOf(false) }

    val recordTypes = listOf(
        "VITALS" to "Vitals",
        "LAB_RESULTS" to "Lab Results",
        "DOCTOR_VISIT" to "Doctor Visit",
        "PROCEDURE" to "Procedure",
        "OTHER" to "Other"
    )

    LaunchedEffect(key1 = true) {
        viewModel.recordEvents.collect { event ->
            when (event) {
                is RecordEvent.RecordAddedSuccess -> {
                    navController.popBackStack()
                }
                is RecordEvent.SaveFailure -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
                is RecordEvent.MetadataUpdatedSuccess -> Unit
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Upload Health Record", fontWeight = FontWeight.Bold, color = Color(0xFF172722)) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color(0xFF172722))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        containerColor = Color(0xFFF7FAFA)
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
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE7F4F4)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = null,
                            tint = Color(0xFF0F7778),
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Family Upload Mode",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.5.sp,
                                color = Color(0xFF0F5556)
                            )
                            Text(
                                text = "Saving directly to linked Senior Citizen's digital records.",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF356668)
                            )
                        }
                    }
                }
            }

            FileUploadArea(
                selectedFileName = selectedFileName,
                onFileSelected = viewModel::onFileSelected
            )
            Spacer(modifier = Modifier.height(18.dp))

            RecordFormFieldLabel("Record Title")
            OutlinedTextField(
                value = title,
                onValueChange = viewModel::onTitleChanged,
                placeholder = { Text("e.g. Doctor's Prescription", color = Color(0xFF9AA6B2)) },
                singleLine = true,
                colors = recordTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(14.dp))

            RecordFormFieldLabel("Record Type")
            Box {
                OutlinedTextField(
                    value = recordTypes.firstOrNull { it.first == type }?.second ?: type,
                    onValueChange = {},
                    readOnly = true,
                    leadingIcon = {
                        Icon(Icons.Default.Description, contentDescription = null, tint = Color(0xFF0F7778))
                    },
                    trailingIcon = {
                        IconButton(onClick = { typeMenuExpanded = true }) {
                            Icon(Icons.Default.ExpandMore, contentDescription = "Choose record type")
                        }
                    },
                    colors = recordTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                DropdownMenu(
                    expanded = typeMenuExpanded,
                    onDismissRequest = { typeMenuExpanded = false }
                ) {
                    recordTypes.forEach { (typeId, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                viewModel.onTypeChanged(typeId)
                                typeMenuExpanded = false
                            }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))

            RecordFormFieldLabel("Date")
            val dateLabel = remember(recordDate) {
                SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(recordDate))
            }
            val openDatePicker = {
                val calendar = Calendar.getInstance().apply { timeInMillis = recordDate }
                DatePickerDialog(
                    context,
                    { _, year, month, dayOfMonth ->
                        calendar.set(year, month, dayOfMonth)
                        viewModel.onRecordDateChanged(calendar.timeInMillis)
                    },
                    calendar.get(Calendar.YEAR),
                    calendar.get(Calendar.MONTH),
                    calendar.get(Calendar.DAY_OF_MONTH)
                ).show()
            }
            OutlinedTextField(
                value = dateLabel,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                placeholder = { Text("Record date") },
                trailingIcon = {
                    IconButton(onClick = openDatePicker) {
                        Icon(Icons.Default.CalendarToday, contentDescription = "Choose record date")
                    }
                },
                colors = recordTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(14.dp))
            RecordFormFieldLabel("Notes (Optional)")

            OutlinedTextField(
                value = notes,
                onValueChange = { viewModel.onNotesChanged(it) },
                placeholder = { Text("Add additional notes...", color = Color(0xFF9AA6B2)) },
                minLines = 3,
                maxLines = 5,
                colors = recordTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (isLoading) {
                CircularProgressIndicator(color = Color(0xFF0F7778))
            } else {
                Button(
                    onClick = { viewModel.addRecord() },
                    enabled = title.isNotBlank() && (selectedFileName != null || notes.isNotBlank()),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F7778)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Upload", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun FileUploadArea(
    selectedFileName: String?,
    onFileSelected: (Uri?, String?) -> Unit
) {
    val context = LocalContext.current
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val name = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (column >= 0) cursor.getString(column) else null
                } else {
                    null
                }
            } ?: run {
                val extension = context.contentResolver.getType(uri)
                    ?.substringAfter('/', "")
                    ?.takeIf(String::isNotBlank)
                if (extension == null) "health-record" else "health-record.$extension"
            }
            onFileSelected(uri, name)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(218.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .drawBehind {
                drawRoundRect(
                    color = Color(0xFF0F7778),
                    cornerRadius = CornerRadius(16.dp.toPx()),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(10.dp.toPx(), 7.dp.toPx())
                        )
                    )
                )
            }
            .clickable { filePicker.launch("*/*") }
            .padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.UploadFile,
            contentDescription = null,
            tint = Color(0xFF0F7778),
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = selectedFileName ?: "Tap to upload a file",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF172722),
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "You can upload a photo or PDF of your prescription or health record.",
            fontSize = 13.sp,
            color = Color(0xFF68766F),
            lineHeight = 18.sp
        )
        Text(
            text = "Other formats depend on your upload service.",
            fontSize = 12.sp,
            color = Color(0xFF68766F)
        )
    }
}

@Composable
private fun RecordFormFieldLabel(label: String) {
    Text(
        text = label,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        color = Color(0xFF172722),
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
    )
}

@Composable
private fun recordTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color(0xFF172722),
    unfocusedTextColor = Color(0xFF172722),
    focusedBorderColor = Color(0xFF0F7778),
    unfocusedBorderColor = Color(0xFFD8E0E2)
)
