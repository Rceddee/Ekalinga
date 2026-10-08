package com.capstone.ekalinga.ui.screens.ocr

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.capstone.ekalinga.ui.theme.LightPrimary
import java.io.File
import java.util.UUID
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraScreen(
    navController: NavController,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasCameraPermission = granted
        }
    )

    LaunchedEffect(key1 = true) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var isProcessing by remember { mutableStateOf(false) }

    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
    val imageCapture = remember { ImageCapture.Builder().build() }
    val previewView = remember { PreviewView(context) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            processImageUri(
                context = context,
                uri = uri,
                onProcessing = { isProcessing = it },
                onTextExtracted = { text ->
                    navController.previousBackStackEntry?.savedStateHandle?.set("ocr_text", text)
                    navController.popBackStack()
                },
                onImageReady = { imageUri ->
                    navController.previousBackStackEntry?.savedStateHandle?.set("ocr_image_uri", imageUri.toString())
                }
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Scan Prescription", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { galleryLauncher.launch("image/*") }) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = "Upload from Gallery",
                            tint = Color(0xFF176653)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        containerColor = Color.Black
    ) { paddingValues ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (hasCameraPermission) {
                // Viewfinder
                AndroidView(
                    factory = { _ ->
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }

                        val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                        try {
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                cameraSelector,
                                preview,
                                imageCapture
                            )
                        } catch (e: Exception) {
                            Log.e("CameraScreen", "Use case binding failed", e)
                        }
                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Capture overlay button
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(color = LightPrimary)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Analyzing prescription text...", color = Color.White, fontWeight = FontWeight.Bold)
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(24.dp)
                        ) {
                            // Gallery upload shortcut
                            IconButton(
                                onClick = { galleryLauncher.launch("image/*") },
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.25f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoLibrary,
                                    contentDescription = "Gallery",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            // Capture Shutter
                            Button(
                                onClick = {
                                    captureAndRecognize(
                                        context = context,
                                        imageCapture = imageCapture,
                                        onProcessing = { isProcessing = it },
                                        onTextExtracted = { text ->
                                            navController.previousBackStackEntry?.savedStateHandle?.set("ocr_text", text)
                                            navController.popBackStack()
                                        },
                                        onImageReady = { imageUri ->
                                            navController.previousBackStackEntry?.savedStateHandle?.set("ocr_image_uri", imageUri.toString())
                                        }
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = LightPrimary),
                                shape = CircleShape,
                                modifier = Modifier.size(74.dp)
                            ) {
                                // Inner shutter circle
                            }

                            Spacer(modifier = Modifier.width(52.dp))
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Tap to capture or upload from gallery", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Camera permission is required to scan prescriptions.",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { galleryLauncher.launch("image/*") },
                        colors = ButtonDefaults.buttonColors(containerColor = LightPrimary)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Upload Image from Gallery Instead")
                    }
                }
            }
        }
    }
}

internal fun captureAndRecognize(
    context: Context,
    imageCapture: ImageCapture,
    onProcessing: (Boolean) -> Unit,
    onTextExtracted: (String) -> Unit,
    onImageReady: (Uri) -> Unit
) {
    onProcessing(true)
    val executor = ContextCompat.getMainExecutor(context)
    val photoFile = File(context.cacheDir, "prescription-${UUID.randomUUID()}.jpg")
    imageCapture.takePicture(
        ImageCapture.OutputFileOptions.Builder(photoFile).build(),
        executor,
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                val imageUri = Uri.fromFile(photoFile)
                onImageReady(imageUri)
                processImageUri(context, imageUri, onProcessing, onTextExtracted)
            }

            override fun onError(exception: androidx.camera.core.ImageCaptureException) {
                onProcessing(false)
                photoFile.delete()
                Log.e("CameraScreen", "ImageCaptureException: ${exception.message}", exception)
                onTextExtracted("ERROR: Camera error: ${exception.localizedMessage}")
            }
        }
    )
}

internal fun processImageUri(
    context: Context,
    uri: Uri,
    onProcessing: (Boolean) -> Unit,
    onTextExtracted: (String) -> Unit,
    onImageReady: (Uri) -> Unit = {}
) {
    onProcessing(true)
    try {
        val image = InputImage.fromFilePath(context, uri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                onProcessing(false)
                onImageReady(uri)
                Log.d("CameraScreen", "processImageUri: text extracted (${visionText.text.length} chars):\n${visionText.text}")
                onTextExtracted(visionText.text)
            }
            .addOnFailureListener { e ->
                onProcessing(false)
                Log.e("CameraScreen", "processImageUri failed: ${e.message}", e)
                onTextExtracted("ERROR: OCR processing failed. ${e.localizedMessage}")
            }
            .addOnCompleteListener {
                recognizer.close()
            }
    } catch (e: Exception) {
        onProcessing(false)
        Log.e("CameraScreen", "Failed to load image from URI: ${e.message}", e)
        onTextExtracted("ERROR: Failed to load image. ${e.localizedMessage}")
    }
}
