package com.capstone.ekalinga.ui.screens.records

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.capstone.ekalinga.data.model.HealthRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val RecordTeal = Color(0xFF0F7778)
private val RecordTypeOptions = listOf(
    "VITALS" to "Vitals",
    "LAB_RESULTS" to "Lab Results",
    "DOCTOR_VISIT" to "Doctor Visit",
    "OTHER" to "Other"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordDetailsScreen(
    navController: NavController,
    recordId: String,
    targetUserId: String?,
    modifier: Modifier = Modifier,
    viewModel: RecordsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val records by viewModel.records.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val accessAllowed by viewModel.recordAccessAllowed.collectAsState()
    val record = records.firstOrNull {
        it.id == recordId && (targetUserId == null || it.userId == targetUserId)
    }

    var editing by remember { mutableStateOf(false) }
    var title by remember(record?.id, record?.title) { mutableStateOf(record?.title.orEmpty()) }
    var type by remember(record?.id, record?.type) { mutableStateOf(record?.type.orEmpty()) }
    val typeOptions = remember(record?.type, record?.categoryTag) {
        if (record != null && RecordTypeOptions.none { it.first == record.type }) {
            RecordTypeOptions + (record.type to record.categoryTag)
        } else {
            RecordTypeOptions
        }
    }
    val isImageDocument = record?.let {
        val extension = it.fileType?.substringAfterLast('.', "")
            ?.takeIf(String::isNotBlank)
            ?: it.documentUri?.let { documentUri ->
                Uri.parse(documentUri).lastPathSegment?.substringAfterLast('.', "")
            }
        val normalizedExtension = extension?.lowercase(Locale.ROOT)
        normalizedExtension in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")
    } == true
    val openDocument: () -> Unit = {
        val documentUrl = record?.documentUri
        if (!documentUrl.isNullOrBlank()) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(documentUrl)))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(
                    context,
                    "No app is available to open this document.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
    var date by remember(record?.id, record?.dateFormatted, record?.date) {
        mutableStateOf(
            record?.dateFormatted?.takeIf(String::isNotBlank)
                ?: record?.let {
                    SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(it.date))
                }.orEmpty()
        )
    }
    var notes by remember(record?.id, record?.notes) { mutableStateOf(record?.notes.orEmpty()) }

    LaunchedEffect(viewModel) {
        viewModel.recordEvents.collect { event ->
            when (event) {
                RecordEvent.MetadataUpdatedSuccess -> {
                    editing = false
                    Toast.makeText(context, "Record details saved.", Toast.LENGTH_SHORT).show()
                }
                is RecordEvent.SaveFailure ->
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                RecordEvent.RecordAddedSuccess -> Unit
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("View Record", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        containerColor = Color.White
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!accessAllowed) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text(
                        text = "Health-record access could not be verified. Return to the records list and try again.",
                        color = Color(0xFF35463F),
                        fontSize = 15.sp,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else if (record == null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text(
                        text = "This health record is not available on this device.",
                        color = Color(0xFF35463F),
                        fontSize = 15.sp,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                if (record.documentUri != null) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isImageDocument) Color(0xFFE9ECEF) else Color.White
                        )
                    ) {
                        if (isImageDocument) {
                            AsyncImage(
                                model = record.documentUri,
                                contentDescription = "${record.title} document preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(390.dp)
                                    .padding(12.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = RecordTeal,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFFE0F2EF))
                                        .padding(12.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Attached file", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = record.fileType?.takeIf(String::isNotBlank)?.uppercase()
                                            ?: "Document",
                                        color = Color(0xFF68766F),
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!editing) {
                            Text(
                                text = record.title,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF172722)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = record.dateFormatted.ifBlank {
                                        SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
                                            .format(Date(record.date))
                                    },
                                    color = Color(0xFF68766F),
                                    fontSize = 15.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFFE0F2EF))
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = record.categoryTag,
                                        color = RecordTeal,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                            if (record.notes.isNotBlank()) {
                                Text("Notes", fontWeight = FontWeight.Bold, color = Color(0xFF35463F))
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F3F4))
                                ) {
                                    Text(
                                        text = record.notes,
                                        color = Color(0xFF4E5D55),
                                        fontSize = 15.sp,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                            val uploaderName = record.uploadedBy
                                ?.takeIf { it == currentUser?.id }
                                ?.let { currentUser?.name?.takeIf(String::isNotBlank) }
                            uploaderName?.let { name ->
                                RecordDetailLine("Uploaded by", name)
                            }
                        } else {
                            Text("Edit record details", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            val textFieldColors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = RecordTeal,
                                cursorColor = RecordTeal
                            )
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("Record Title") },
                                singleLine = true,
                                colors = textFieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            var typeMenuExpanded by remember { mutableStateOf(false) }
                            Box {
                                OutlinedTextField(
                                    value = RecordTypeOptions.firstOrNull { it.first == type }?.second
                                        ?: type,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Record Type") },
                                    trailingIcon = {
                                        IconButton(onClick = { typeMenuExpanded = true }) {
                                            Icon(Icons.Default.ExpandMore, contentDescription = "Choose record type")
                                        }
                                    },
                                    colors = textFieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                DropdownMenu(
                                    expanded = typeMenuExpanded,
                                    onDismissRequest = { typeMenuExpanded = false }
                                ) {
                                    typeOptions.forEach { (value, label) ->
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            onClick = {
                                                type = value
                                                typeMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = date,
                                onValueChange = { date = it },
                                label = { Text("Date (MMM dd, yyyy)") },
                                singleLine = true,
                                colors = textFieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = { Text("Notes (Optional)") },
                                minLines = 3,
                                colors = textFieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                "Editing details will not replace or change the uploaded file.",
                                color = Color(0xFF68766F),
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                if (editing) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = { editing = false },
                            modifier = Modifier.weight(1f).height(52.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                viewModel.updateRecordMetadata(record, title, type, date, notes)
                            },
                            enabled = !isLoading,
                            colors = ButtonDefaults.buttonColors(containerColor = RecordTeal),
                            modifier = Modifier.weight(1f).height(52.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(color = Color.White)
                            } else {
                                Text("Save Changes", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    val canEdit = viewModel.canEditRecord(record)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (canEdit) {
                            OutlinedButton(
                                onClick = { editing = true },
                                modifier = (if (record.documentUri == null) {
                                    Modifier.fillMaxWidth()
                                } else {
                                    Modifier.weight(1f)
                                }).height(52.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, tint = RecordTeal)
                                Text(
                                    "Edit",
                                    modifier = Modifier.padding(start = 6.dp),
                                    fontWeight = FontWeight.Bold,
                                    color = RecordTeal
                                )
                            }
                        }
                        if (record.documentUri != null) {
                            Button(
                                onClick = openDocument,
                                colors = ButtonDefaults.buttonColors(containerColor = RecordTeal),
                                modifier = Modifier.weight(1f).height(52.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Description, contentDescription = null)
                                Text("Open document", modifier = Modifier.padding(start = 6.dp), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (targetUserId != null) {
                    TextButton(onClick = { navController.popBackStack() }) {
                        Text("Back to family dashboard", color = RecordTeal)
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordDetailLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = Color(0xFF68766F), fontSize = 13.sp)
        Text(value, color = Color(0xFF172722), fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}
