package com.ashis1952.supplyscan.ui.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ashis1952.supplyscan.core.locale.LanguageManager
import com.ashis1952.supplyscan.data.model.ScanResultOutcome
import com.ashis1952.supplyscan.data.model.UserProfile
import com.ashis1952.supplyscan.data.model.UserRole
import com.ashis1952.supplyscan.data.repository.SupplyChainRepository
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrScannerScreen(
    user: UserProfile,
    repository: SupplyChainRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val isBn = LanguageManager.getCurrentLanguage() == "bn"

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var torchEnabled by remember { mutableStateOf(false) }
    var cameraControl by remember { mutableStateOf<CameraControl?>(null) }
    var isProcessing by remember { mutableStateOf(false) }
    var lastScannedCode by remember { mutableStateOf("") }
    var scanOutcome by remember { mutableStateOf<ScanResultOutcome?>(null) }
    var manualCode by remember { mutableStateOf("") }

    // ডিপো / ওয়্যারহাউস স্টাফদের জন্য In / Out মোড
    var depotMode by remember { mutableStateOf("DEPOT_IN") }
    var targetTerritory by remember { mutableStateOf("") }

    fun handleQrDetected(code: String) {
        if (isProcessing || code.isBlank() || code == lastScannedCode) return
        lastScannedCode = code
        isProcessing = true
        scope.launch {
            val outcome = repository.processQrScan(
                rawQrText = code,
                user = user,
                depotActionMode = depotMode,
                targetTerritory = targetTerritory
            )
            scanOutcome = outcome
            isProcessing = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isBn) "স্মার্ট QR স্ক্যানার" else "Smart QR Scanner") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        torchEnabled = !torchEnabled
                        cameraControl?.enableTorch(torchEnabled)
                    }) {
                        Icon(
                            if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = "Flash"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (user.getUserRole() == UserRole.DEPOT_WAREHOUSE) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (isBn) "ডিপো অপারেশন মোড নির্বাচন করুন:" else "Select Depot Operation Mode:",
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = depotMode == "DEPOT_IN",
                                onClick = { depotMode = "DEPOT_IN"; lastScannedCode = "" },
                                label = { Text(if (isBn) "স্টক ইন (কারখানা থেকে)" else "Stock In (From Factory)") }
                            )
                            FilterChip(
                                selected = depotMode == "DEPOT_OUT",
                                onClick = { depotMode = "DEPOT_OUT"; lastScannedCode = "" },
                                label = { Text(if (isBn) "ডিসপ্যাচ আউট (এরিয়ায়)" else "Dispatch Out (To Area)") }
                            )
                        }
                        if (depotMode == "DEPOT_OUT") {
                            OutlinedTextField(
                                value = targetTerritory,
                                onValueChange = { targetTerritory = it },
                                label = { Text(if (isBn) "টার্গেট এরিয়া / টেরিটরি (যেমন: Manikganj)" else "Target Sales Territory (e.g. Manikganj)") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        }
                    }
                }
            }

            if (hasCameraPermission) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val previewView = PreviewView(ctx)
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                            val executor = Executors.newSingleThreadExecutor()

                            cameraProviderFuture.addListener({
                                val cameraProvider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }

                                val options = BarcodeScannerOptions.Builder()
                                    .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                                    .build()
                                val scanner = BarcodeScanning.getClient(options)

                                val analysis = ImageAnalysis.Builder()
                                    .setTargetResolution(Size(1280, 720))
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()

                                analysis.setAnalyzer(executor) { imageProxy ->
                                    processImageProxy(scanner, imageProxy) { rawValue ->
                                        handleQrDetected(rawValue)
                                    }
                                }

                                try {
                                    cameraProvider.unbindAll()
                                    val camera = cameraProvider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        analysis
                                    )
                                    cameraControl = camera.cameraControl
                                } catch (_: Exception) {
                                }
                            }, ContextCompat.getMainExecutor(ctx))

                            previewView
                        }
                    )
                }
            } else {
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                    Text(if (isBn) "ক্যামেরা পারমিশন দিন" else "Grant Camera Permission")
                }
            }

            if (isProcessing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            scanOutcome?.let { result ->
                val containerColor = when {
                    result.isWarning -> MaterialTheme.colorScheme.errorContainer
                    result.success -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = containerColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(result.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(result.message, style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = {
                            lastScannedCode = ""
                            scanOutcome = null
                        }) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBn) "পরবর্তী QR স্ক্যান করুন" else "Scan Next QR")
                        }
                    }
                }
            }

            // ম্যানুয়াল QR কোড এন্ট্রি (স্টিকার স্ক্র্যাচ বা টেস্টের জন্য)
            OutlinedTextField(
                value = manualCode,
                onValueChange = { manualCode = it },
                label = { Text(if (isBn) "অথবা QR কোড আইডি লিখুন (SS-...)" else "Or Type QR Code ID (SS-...)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedButton(
                onClick = {
                    lastScannedCode = ""
                    handleQrDetected(manualCode)
                },
                enabled = manualCode.isNotBlank() && !isProcessing,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isBn) "কোড সাবমিট করুন" else "Submit QR Code")
            }
        }
    }
}

@OptIn(ExperimentalGetImage::class)
private fun processImageProxy(
    scanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    imageProxy: ImageProxy,
    onQrFound: (String) -> Unit
) {
    val mediaImage = imageProxy.image
    if (mediaImage != null) {
        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        scanner.process(image)
            .addOnSuccessListener { barcodes ->
                val raw = barcodes.firstOrNull()?.rawValue
                if (!raw.isNullOrBlank()) {
                    onQrFound(raw)
                }
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    } else {
        imageProxy.close()
    }
}
