package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.system.DocumentManager
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusNoticeBanner
import com.example.ui.theme.HoloCyan
import com.example.ui.viewmodel.AiStreamState
import com.example.ui.viewmodel.SkAiViewModel
import java.util.concurrent.Executors

@Composable
fun VisionScreen(
    viewModel: SkAiViewModel
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val visionState by viewModel.visionStreamState.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var visionPrompt by remember { mutableStateOf("Describe what you see and extract any visible text clearly.") }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose { cameraExecutor.shutdown() }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) cameraError = "Camera permission denied. You can still pick photos via Photo Picker."
    }

    // Play-compliant zero-permission Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedBitmap = DocumentManager.loadBitmapUnderLimit(context, uri)
            cameraError = null
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Camera & AI Vision", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Live CameraX capture, zero-permission Photo Picker, OCR extraction, and document analysis",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        // CameraX Preview or Permission Prompt
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                if (selectedBitmap != null) {
                    Image(
                        bitmap = selectedBitmap!!.asImageBitmap(),
                        contentDescription = "Selected image for AI Vision",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { selectedBitmap = null },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Back to Live Camera") }
                } else if (hasCameraPermission) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    runCatching {
                                        val provider = cameraProviderFuture.get()
                                        val preview = Preview.Builder().build().also {
                                            it.surfaceProvider = previewView.surfaceProvider
                                        }
                                        val capture = ImageCapture.Builder().build()
                                        imageCapture = capture
                                        provider.unbindAll()
                                        provider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            capture
                                        )
                                    }.onFailure { err ->
                                        cameraError = "Camera preview unavailable on this device: ${err.localizedMessage}"
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    Text(
                        text = "Grant Camera permission for live visual capture, or pick any image privately without storage permissions.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.fillMaxWidth().testTag("request_camera_button")
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text("Enable Live Camera")
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (hasCameraPermission && selectedBitmap == null) {
                        Button(
                            onClick = {
                                val cap = imageCapture ?: return@Button
                                cap.takePicture(
                                    cameraExecutor,
                                    object : ImageCapture.OnImageCapturedCallback() {
                                        override fun onCaptureSuccess(image: ImageProxy) {
                                            val bmp = imageProxyToBitmap(image)
                                            image.close()
                                            selectedBitmap = bmp
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            cameraError = exception.localizedMessage
                                        }
                                    }
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("capture_camera_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text("Capture")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("pick_photo_button")
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text("Photo Picker")
                    }
                }
            }
        }

        if (cameraError != null) {
            item { StatusNoticeBanner(message = cameraError!!, isError = true) }
        }

        // Quick OCR / Vision Mode Chips
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = false,
                    onClick = { visionPrompt = "Extract all readable text (OCR) accurately." },
                    label = { Text("OCR Text") }
                )
                FilterChip(
                    selected = false,
                    onClick = { visionPrompt = "Solve and explain the question or math shown in this image step by step." },
                    label = { Text("Solve Problem") }
                )
                FilterChip(
                    selected = false,
                    onClick = { visionPrompt = "Summarize this document or screen clearly." },
                    label = { Text("Summarize Doc") }
                )
            }
        }

        item {
            OutlinedTextField(
                value = visionPrompt,
                onValueChange = { visionPrompt = it },
                label = { Text("Vision Question / Instruction") },
                modifier = Modifier.fillMaxWidth().testTag("vision_prompt_input")
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val bmp = selectedBitmap
                    if (bmp == null) {
                        cameraError = "Capture a photo or choose one with Photo Picker first."
                    } else {
                        cameraError = null
                        viewModel.analyzeBitmap(bmp, visionPrompt)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("analyze_vision_button")
            ) {
                Text("Analyze with SK AI Vision")
            }
        }

        item {
            when (val s = visionState) {
                is AiStreamState.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Analyzing image…", color = HoloCyan)
                    }
                }
                is AiStreamState.Streaming -> {
                    GlassCard { Text(s.text, style = MaterialTheme.typography.bodyMedium) }
                }
                is AiStreamState.Success -> {
                    GlassCard(borderColor = HoloCyan) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Vision Result", style = MaterialTheme.typography.titleMedium, color = HoloCyan)
                            IconButton(onClick = { viewModel.voiceController.speak(s.text, viewModel.currentLanguage()) }) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak result")
                            }
                        }
                        Text(s.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                is AiStreamState.Error -> StatusNoticeBanner(message = s.message, isError = true)
                AiStreamState.Idle -> {}
            }
        }
    }
}

private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
    val buffer = image.planes[0].buffer
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    val matrix = Matrix().apply { postRotate(image.imageInfo.rotationDegrees.toFloat()) }
    return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
}
