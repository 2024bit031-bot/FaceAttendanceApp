package com.example.faceattendanceapp

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import android.widget.Toast
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Face
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.util.Locale

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect

@Composable
fun CameraScreen() {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    var showDialog by remember { mutableStateOf(false) }
    var successName by remember { mutableStateOf("") }
    var isProcessing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted -> hasCameraPermission = isGranted }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(android.Manifest.permission.CAMERA)
        }
    }

    val imageCapture = remember { ImageCapture.Builder().build() }
    val previewView = remember { PreviewView(context) }

    // Existing TTS code...
    val tts = remember {
        var ttsInstance: TextToSpeech? = null
        ttsInstance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsInstance?.language = Locale.US
            }
        }
        ttsInstance
    }

    DisposableEffect(Unit) {
        onDispose {
            tts?.stop()
            tts?.shutdown()
        }
    }

    LaunchedEffect(hasCameraPermission) {
        if (hasCameraPermission) {
            val cameraProvider = ProcessCameraProvider.getInstance(context).get()
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }
            cameraProvider.unbindAll()
            try {
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_FRONT_CAMERA,
                    preview,
                    imageCapture
                )
            } catch (e: Exception) {
                Log.e("CameraScreen", "Use case binding failed", e)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D1B2A))
    ) {
        if (hasCameraPermission) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text("Camera permission required", color = Color.White, modifier = Modifier.align(Alignment.Center))
        }

        // Overlay...
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height
            val frameSize = width * 0.7f
            val left = (width - frameSize) / 2
            val top = (height - frameSize) / 2.5f

            drawRoundRect(
                color = Color.Cyan,
                topLeft = androidx.compose.ui.geometry.Offset(left, top),
                size = androidx.compose.ui.geometry.Size(frameSize, frameSize),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(20.dp.toPx()),
                style = Stroke(width = 4.dp.toPx())
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            
            if (isProcessing) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(color = Color.Cyan, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Verifying Identity...", color = Color.White)
                    }
                }
            }

            errorMessage?.let {
                Text(it, color = Color.Red, modifier = Modifier.padding(bottom = 8.dp))
            }

            Button(
                enabled = !isProcessing && hasCameraPermission,
                onClick = {
                    isProcessing = true
                    errorMessage = null
                    takePhoto(context, imageCapture) { result ->
                        isProcessing = false
                        when (result) {
                            "Unknown" -> {
                                Toast.makeText(context, "Face Not Recognized!", Toast.LENGTH_LONG).show()
                                tts?.speak("Face Not Recognized", TextToSpeech.QUEUE_FLUSH, null, null)
                            }
                            "Error", "Failed" -> {
                                errorMessage = "Network Error! Check Server."
                            }
                            else -> {
                                if (result.startsWith("Error:")) {
                                    errorMessage = result
                                } else {
                                    successName = result
                                    showDialog = true
                                    tts?.speak("Student $result is present", TextToSpeech.QUEUE_FLUSH, null, null)
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Cyan, contentColor = Color.Black)
            ) {
                Icon(Icons.Default.Face, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isProcessing) "PROCESSING..." else "MARK ATTENDANCE")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = { TextButton(onClick = { showDialog = false }) { Text("DONE", color = Color(0xFF4CAF50)) } },
            title = { Text("Attendance Confirmed", color = Color.White) },
            text = { Text("$successName is PRESENT ✅", color = Color.Cyan) },
            containerColor = Color(0xFF1B263B)
        )
    }
}

fun takePhoto(context: Context, imageCapture: ImageCapture, onResult: (String) -> Unit) {
    val file = File(context.cacheDir, "photo.jpg")
    val outputOptions = ImageCapture.OutputFileOptions.Builder(file).build()

    imageCapture.takePicture(
        outputOptions,
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                uploadImage(file, onResult)
            }
            override fun onError(exception: ImageCaptureException) {
                onResult("Error: Camera Capture Failed")
            }
        }
    )
}

fun uploadImage(file: File, onResult: (String) -> Unit) {
    CoroutineScope(Dispatchers.IO).launch {
        try {
            val body = MultipartBody.Part.createFormData("image", file.name, file.asRequestBody("image/*".toMediaType()))
            val response = RetrofitClient.api.uploadImage(body)
            withContext(Dispatchers.Main) {
                if (response.isSuccessful) {
                    val responseStr = response.body()?.string() ?: "{}"
                    Log.d("CameraScreen", "Server Response: $responseStr")
                    val json = JSONObject(responseStr)
                    
                    val name = json.optString("name", "Unknown")
                    if (name.equals("Unknown", ignoreCase = true) || name.isEmpty()) {
                        onResult("Unknown")
                    } else {
                        onResult(name)
                    }
                } else {
                    Log.e("CameraScreen", "Server Error: ${response.code()}")
                    onResult("Error: Server Returned ${response.code()}")
                }
            }
        } catch (e: Exception) {
            Log.e("CameraScreen", "Upload failed", e)
            withContext(Dispatchers.Main) { 
                onResult("Error: ${e.localizedMessage ?: "Connection Failed"}") 
            }
        }
    }
}

