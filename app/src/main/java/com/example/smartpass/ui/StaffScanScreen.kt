package com.example.smartpass.ui

import android.Manifest
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.smartpass.BuildConfig
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

// ─────────────────────────────────────────────────────────────────────────────
// Result state
// ─────────────────────────────────────────────────────────────────────────────

private enum class ScanResult { IDLE, SUCCESS, ERROR }

// ─────────────────────────────────────────────────────────────────────────────
// Screen
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffScanScreen(
    accessToken: String?,
    onHomeClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onScanClick: () -> Unit = {},
    onTicketsClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { hasCameraPermission = it }

    var scanResult by remember { mutableStateOf(ScanResult.IDLE) }
    var resultMessage by remember { mutableStateOf("") }
    var isProcessing by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var lastScannedId by remember { mutableStateOf("") }
    val baseURL = BuildConfig.BASE_URL;

    // Reset result feedback after 3s
    LaunchedEffect(scanResult) {
        if (scanResult != ScanResult.IDLE) {
            delay(3000)
            scanResult = ScanResult.IDLE
            isProcessing = false
        }
    }

    // ── Validate ticket via API ───────────────────────────────────────────────
    fun validateTicket(id: String, method: String) {
        if (isProcessing || id == lastScannedId) return
        isProcessing = true
        lastScannedId = id
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val payload = JSONObject().apply {
                    put("id", id)
                    put("method", method)
                }
                val url = URL("${baseURL}/api/v1/ticket-validations")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Authorization", "Bearer $accessToken")
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true
                conn.connectTimeout = 10000
                conn.readTimeout = 10000
                conn.outputStream.write(payload.toString().toByteArray(Charsets.UTF_8))
                conn.outputStream.flush()
                val code = conn.responseCode
                withContext(Dispatchers.Main) {
                    if (code in 200..299) {
                        scanResult = ScanResult.SUCCESS
                        resultMessage = "✓ Ticket validado"
                    } else {
                        scanResult = ScanResult.ERROR
                        resultMessage = when (code) {
                            409 -> "Ticket ya fue validado"
                            404 -> "Ticket no encontrado"
                            else -> "Error $code"
                        }
                        lastScannedId = "" // allow retry on error
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    scanResult = ScanResult.ERROR
                    resultMessage = e.message ?: "Error de red"
                    lastScannedId = ""
                }
            }
        }
    }

    // ── Manual entry dialog ───────────────────────────────────────────────────
    if (showManualDialog) {
        var manualId by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            containerColor = SurfaceContainerLowest,
            title = {
                Text("Entrada manual", fontWeight = FontWeight.Bold, color = OnSurface)
            },
            text = {
                Column {
                    Text(
                        "Ingresa el ID del ticket",
                        fontSize = 13.sp,
                        color = OnSurface.copy(alpha = 0.6f),
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    TextField(
                        value = manualId,
                        onValueChange = { manualId = it },
                        placeholder = { Text("Ticket ID", color = OnSurface.copy(alpha = 0.4f)) },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = SurfaceContainerHighest,
                            unfocusedContainerColor = SurfaceContainerHighest,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showManualDialog = false
                        if (manualId.isNotBlank()) validateTicket(manualId.trim(), "MANUAL")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues(),
                    shape = RoundedCornerShape(32.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(Brush.linearGradient(listOf(Primary, Color(0xFF3D5AFE))))
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Validar", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) {
                    Text("Cancelar", color = Primary)
                }
            }
        )
    }

    // ── Result overlay color ──────────────────────────────────────────────────
    val overlayColor by animateColorAsState(
        targetValue = when (scanResult) {
            ScanResult.SUCCESS -> Color(0xFF00C9A7).copy(alpha = 0.25f)
            ScanResult.ERROR -> Color(0xFFE74C3C).copy(alpha = 0.25f)
            ScanResult.IDLE -> Color.Transparent
        },
        animationSpec = tween(300),
        label = "overlayColor"
    )

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {

        // ── Camera preview ────────────────────────────────────────────────────
        if (hasCameraPermission) {
            CameraPreview(
                modifier = Modifier.fillMaxSize(),
                onQrDetected = { rawValue ->
                    if (!isProcessing && rawValue.isNotBlank()) {
                        validateTicket(rawValue, "QR_SCAN")
                    }
                }
            )
        } else {
            // Permission prompt
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xFF0D0D1A)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Permiso de cámara requerido", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                        Text("Conceder permiso")
                    }
                }
            }
        }

        // Result color flash overlay
        Box(modifier = Modifier.fillMaxSize().background(overlayColor))

        // ── Top bar ───────────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("SMARTPASS", fontWeight = FontWeight.ExtraBold, color = Color.White, letterSpacing = 2.sp, fontSize = 16.sp)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.15f))
                    .clickable(onClick = onProfileClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Person, contentDescription = "Profile", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }

        // ── Event info card ───────────────────────────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 96.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black.copy(alpha = 0.5f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text("EVENTO ACTIVO", fontSize = 10.sp, color = Color.White.copy(alpha = 0.55f), letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Validación de Staff", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9999.dp))
                            .background(Primary)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text("EN VIVO", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                }
            }
        }

        // ── QR Frame ──────────────────────────────────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.72f)
                .align(Alignment.Center),
            contentAlignment = Alignment.Center
        ) {
            QrScannerFrame(
                color = when (scanResult) {
                    ScanResult.SUCCESS -> Color(0xFF00C9A7)
                    ScanResult.ERROR -> Color(0xFFE74C3C)
                    ScanResult.IDLE -> Color.White
                }
            )
        }

        // ── Hint text ─────────────────────────────────────────────────────────
        Text(
            text = when (scanResult) {
                ScanResult.SUCCESS -> resultMessage
                ScanResult.ERROR -> resultMessage
                ScanResult.IDLE -> "Alinea el código QR del asistente\ndentro del marco para validar"
            },
            color = when (scanResult) {
                ScanResult.SUCCESS -> Color(0xFF00C9A7)
                ScanResult.ERROR -> Color(0xFFE74C3C)
                ScanResult.IDLE -> Color.White.copy(alpha = 0.7f)
            },
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = 160.dp)
                .padding(horizontal = 32.dp)
        )

        // ── Bottom controls ───────────────────────────────────────────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 160.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Manual entry button
            Button(
                onClick = { showManualDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                contentPadding = PaddingValues(),
                shape = RoundedCornerShape(32.dp),
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(52.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(Primary, Color(0xFF3D5AFE)))),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Keyboard, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Manual Entry", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Loading indicator when processing
            if (isProcessing && scanResult == ScanResult.IDLE) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        }

        // ── Bottom nav ────────────────────────────────────────────────────────
        StaffBottomNavBar(
            activeTab = "SCAN",
            onTabSelected = { tab ->
                when (tab) {
                    "HOME" -> onHomeClick()
                    "PROFILE" -> onProfileClick()
                    "SCAN" -> onScanClick()
                    "TICKETS" -> onTicketsClick()
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Camera preview composable
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun CameraPreview(
    modifier: Modifier = Modifier,
    onQrDetected: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val barcodeScanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
        )
    }

    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val imageAnalyzer = ImageAnalysis.Builder()
                    .setTargetResolution(Size(1280, 720))
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { analysis ->
                        analysis.setAnalyzer(executor) { imageProxy ->
                            val mediaImage = imageProxy.image
                            if (mediaImage != null) {
                                val image = InputImage.fromMediaImage(
                                    mediaImage,
                                    imageProxy.imageInfo.rotationDegrees
                                )
                                barcodeScanner.process(image)
                                    .addOnSuccessListener { barcodes ->
                                        barcodes.firstOrNull()?.rawValue?.let { onQrDetected(it) }
                                    }
                                    .addOnCompleteListener { imageProxy.close() }
                            } else {
                                imageProxy.close()
                            }
                        }
                    }
                try {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageAnalyzer)
                } catch (_: Exception) {}
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
        modifier = modifier
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// QR frame corner decorations
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun QrScannerFrame(color: Color) {
    val cornerSize = 28.dp
    val strokeWidth = 3.dp
    Box(
        modifier = Modifier.size(220.dp),
        contentAlignment = Alignment.Center
    ) {
        // Scanning line animation
        val infiniteTransition = rememberInfiniteTransition(label = "scan")
        val scanOffset by infiniteTransition.animateFloat(
            initialValue = -110f,
            targetValue = 110f,
            animationSpec = infiniteRepeatable(
                animation = tween(2000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "scanLine"
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .offset(y = scanOffset.dp)
                .background(Primary.copy(alpha = 0.6f))
        )
        // Top-left corner
        Box(modifier = Modifier.fillMaxSize()) {
            // TL
            Box(modifier = Modifier.size(cornerSize).align(Alignment.TopStart)
                .border(width = strokeWidth, color = color, shape = RoundedCornerShape(topStart = 8.dp)))
            // TR
            Box(modifier = Modifier.size(cornerSize).align(Alignment.TopEnd)
                .border(width = strokeWidth, color = color, shape = RoundedCornerShape(topEnd = 8.dp)))
            // BL
            Box(modifier = Modifier.size(cornerSize).align(Alignment.BottomStart)
                .border(width = strokeWidth, color = color, shape = RoundedCornerShape(bottomStart = 8.dp)))
            // BR
            Box(modifier = Modifier.size(cornerSize).align(Alignment.BottomEnd)
                .border(width = strokeWidth, color = color, shape = RoundedCornerShape(bottomEnd = 8.dp)))
        }
    }
}
