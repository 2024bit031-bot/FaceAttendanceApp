package com.example.faceattendanceapp

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.speech.tts.TextToSpeech
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import kotlinx.coroutines.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

@Composable
fun RegisterScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var name by remember { mutableStateOf("") }
    var roll by remember { mutableStateOf("") }
    var rollError by remember { mutableStateOf<String?>(null) }
    
    var isRegistering by remember { mutableStateOf(false) }
    var capturedFile by remember { mutableStateOf<File?>(null) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted -> hasCameraPermission = isGranted }

    val imageCapture = remember { ImageCapture.Builder().build() }
    val previewView = remember { PreviewView(context) }

    val tts = remember {
        val ttsInstance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                // Initialize language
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
            try {
                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    try {
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_FRONT_CAMERA,
                            preview,
                            imageCapture
                        )
                    } catch (e: Exception) {
                        Log.e("RegisterScreen", "Binding failed", e)
                    }
                }, ContextCompat.getMainExecutor(context))
            } catch (e: Exception) {
                Log.e("RegisterScreen", "Camera Provider failed", e)
                Toast.makeText(context, "Camera Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        } else {
            permissionLauncher.launch(android.Manifest.permission.CAMERA)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF0D1B2A)).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Registration", color = Color.Cyan, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        
        Spacer(modifier = Modifier.height(15.dp))

        Box(modifier = Modifier.size(220.dp).clip(CircleShape).background(Color.DarkGray)) {
            if (capturedBitmap != null) {
                Image(
                    bitmap = capturedBitmap!!.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else if (hasCameraPermission) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
            }
        }

        Spacer(modifier = Modifier.height(15.dp))

        Button(
            onClick = {
                val file = File(context.cacheDir, "reg_${System.currentTimeMillis()}.jpg")
                val outputOptions = ImageCapture.OutputFileOptions.Builder(file).build()
                imageCapture.takePicture(outputOptions, ContextCompat.getMainExecutor(context), 
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                            capturedFile = file
                            capturedBitmap = BitmapFactory.decodeFile(file.absolutePath)
                            Toast.makeText(context, "Photo Captured!", Toast.LENGTH_SHORT).show()
                        }
                        override fun onError(exc: ImageCaptureException) {
                            Toast.makeText(context, "Camera Error: ${exc.message}", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            },
            modifier = Modifier.fillMaxWidth(0.6f),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White)
        ) {
            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.Black)
            Spacer(Modifier.width(8.dp))
            Text("CAPTURE", color = Color.Black)
        }

        Spacer(modifier = Modifier.height(20.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1B263B)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StyledField(name, { name = it }, "Student Name", Icons.Default.Person)
                StyledField(
                    value = roll,
                    onValueChange = { 
                        roll = it.uppercase()
                        rollError = if (it.isNotEmpty() && !it.matches(Regex("^202[0-9]BIT0[0-9]{2}$"))) {
                            "Format: 202XBIT0XX"
                        } else null
                    },
                    label = "Roll Number (202XBIT0XX)",
                    icon = Icons.Default.Badge
                )
                if (rollError != null) {
                    Text(rollError!!, color = Color.Red, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Button(
            enabled = !isRegistering && capturedFile != null && name.isNotBlank() && roll.isNotBlank(),
            onClick = {
                // Roll Number Format Validation: 202XBIT0XX
                val rollRegex = Regex("^202[0-9]BIT0[0-9]{2}$")
                if (!roll.uppercase().matches(rollRegex)) {
                    Toast.makeText(context, "Invalid Roll Format! Use: 202XBIT0XX", Toast.LENGTH_LONG).show()
                    return@Button
                }

                isRegistering = true
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val file = capturedFile!!
                        val imagePart = MultipartBody.Part.createFormData("image", file.name, file.asRequestBody("image/*".toMediaType()))
                        
                        Log.d("RegisterScreen", "Starting registration for $name ($roll)")
                        val response = RetrofitClient.api.registerUser(
                            imagePart, 
                            name, 
                            roll.uppercase() // Send in Uppercase
                        )
                        
                        withContext(Dispatchers.Main) {
                            isRegistering = false
                            Log.d("RegisterScreen", "Response received: ${response.code()}")
                            if (response.isSuccessful) {
                                val msg = "$name Registered Successfully!"
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                tts.speak(msg, TextToSpeech.QUEUE_FLUSH, null, null)
                                delay(1500)
                                navController.popBackStack()
                            } else {
                                val errBody = response.errorBody()?.string() ?: ""
                                Log.e("RegisterScreen", "Registration failed: $errBody")
                                
                                // Check if the error indicates "Already Registered"
                                val userFriendlyError = if (errBody.contains("already", ignoreCase = true) || response.code() == 400) {
                                    "Roll Number $roll is already registered!"
                                } else {
                                    "Registration Failed: Server Error"
                                }
                                
                                Toast.makeText(context, userFriendlyError, Toast.LENGTH_LONG).show()
                                tts.speak(userFriendlyError, TextToSpeech.QUEUE_FLUSH, null, null)
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("RegisterScreen", "Network error during registration", e)
                        withContext(Dispatchers.Main) {
                            isRegistering = false
                            Toast.makeText(context, "Network Error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.Cyan)
        ) {
            if (isRegistering) CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(24.dp))
            else Text("REGISTER NOW", color = Color.Black, fontWeight = FontWeight.Bold)
        }
        
        if (capturedBitmap != null) {
            TextButton(onClick = { capturedBitmap = null; capturedFile = null }) {
                Text("RETAKE PHOTO", color = Color.White)
            }
        }
    }
}

@Composable
fun StyledField(value: String, onValueChange: (String) -> Unit, label: String, icon: ImageVector) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = Color.Gray) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = Color.Cyan) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
            focusedBorderColor = Color.Cyan, unfocusedBorderColor = Color.Gray, cursorColor = Color.Cyan
        ),
        singleLine = true
    )
}
