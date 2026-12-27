package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.camera.QrCodeUtils
import com.example.data.model.PairingCode
import com.example.data.model.PairingStatus
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusOnlineBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextWhite
import com.example.viewmodel.ActiveQrState
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

@Composable
fun PairingQrScreen(
    activeQr: ActiveQrState?,
    pairingState: UiState<List<PairingCode>>,
    onGenerateCode: (Int) -> Unit,
    onSubmitCode: (String) -> Unit,
    onApprovePairing: (PairingCode) -> Unit,
    onRejectPairing: (PairingCode) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var manualCode by remember { mutableStateOf("") }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var scannedOnce by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPerm = granted }

    LaunchedEffect(activeQr?.expiresAtEpochMs) {
        while (activeQr != null && System.currentTimeMillis() <= activeQr.expiresAtEpochMs) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val pendingList = (pairingState as? UiState.Success)?.data.orEmpty()
        .filter { it.status == PairingStatus.REQUESTED.name }
    val scanExecutor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) { onDispose { scanExecutor.shutdown() } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("Pairing QR & Kode", style = MaterialTheme.typography.headlineLarge, color = TextWhite)
                Text(
                    "Hubungkan HP Kamera & Remote Controller dengan kode sekali pakai dan persetujuan pemilik.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        item {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = DeepNavy,
                contentColor = ElectricBlue,
                modifier = Modifier.clip(RoundedCornerShape(14.dp))
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Tampilkan QR (HP A)") },
                    modifier = Modifier.testTag("tab_show_qr")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = {
                        selectedTab = 1
                        scannedOnce = false
                    },
                    text = { Text("Pindai QR (HP B)") },
                    modifier = Modifier.testTag("tab_scan_qr")
                )
            }
        }

        if (pendingList.isNotEmpty()) {
            items(pendingList, key = { it.id }) { req ->
                GlassCard(borderColor = StatusWarning) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill("PERMINTAAN MASUK", StatusWarning, StatusWarningBg, pulsing = true)
                        Text(
                            "${req.requesterDeviceName.ifBlank { "Remote Controller" }} ingin terhubung ke ${req.cameraDeviceName} (${req.code})",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextWhite
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onRejectPairing(req) },
                                border = BorderStroke(1.dp, StatusError),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Tolak", color = StatusError)
                            }
                            Button(
                                onClick = { onApprovePairing(req) },
                                colors = ButtonDefaults.buttonColors(containerColor = StatusOnline, contentColor = ObsidianBg),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Setujui", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (selectedTab == 0) {
            item {
                GlassCard(borderColor = ElectricBlue.copy(alpha = 0.6f)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (activeQr != null && nowMs < activeQr.expiresAtEpochMs) {
                            val remainSec = ((activeQr.expiresAtEpochMs - nowMs) / 1000L).coerceAtLeast(0L)
                            val mins = remainSec / 60
                            val secs = remainSec % 60
                            val qrBmp = remember(activeQr.qrPayload) {
                                QrCodeUtils.generateQrBitmap(activeQr.qrPayload, 512)
                            }
                            if (qrBmp != null) {
                                Box(
                                    modifier = Modifier
                                        .size(220.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White)
                                        .padding(10.dp)
                                ) {
                                    Image(
                                        bitmap = qrBmp.asImageBitmap(),
                                        contentDescription = "QR Code Pairing ${activeQr.code}",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Text(
                                text = activeQr.code,
                                style = MaterialTheme.typography.displaySmall,
                                color = CyanPulse
                            )
                            StatusPill(
                                label = "BERLAKU %02d:%02d".format(mins, secs),
                                color = StatusOnline,
                                backgroundColor = StatusOnlineBg,
                                pulsing = true
                            )
                            Text(
                                "Token sekali pakai dilindungi hash SHA-256. Pemilik HP kamera wajib menyetujui sebelum masuk Trusted Device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        } else {
                            Icon(Icons.Filled.QrCode2, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(64.dp))
                            Text(
                                "Belum ada QR Code aktif",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextWhite
                            )
                            Text(
                                "Buat kode pairing sekali pakai yang berlaku selama 5 menit.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }

                        GradientPrimaryButton(
                            text = if (activeQr != null) "Buat Ulang QR Code" else "Buat QR Pairing",
                            icon = Icons.Filled.Refresh,
                            onClick = { onGenerateCode(5) },
                            testTag = "generate_qr_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        } else {
            item {
                if (!hasCameraPerm) {
                    EmptyStatePanel(
                        icon = Icons.Filled.QrCodeScanner,
                        title = "Izin Kamera untuk Pindai QR",
                        subtitle = "Berikan izin kamera untuk memindai QR Code dari HP Kamera, atau masukkan kode 6 karakter secara manual di bawah.",
                        actionLabel = "Izinkan Kamera",
                        onAction = { permLauncher.launch(Manifest.permission.CAMERA) }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(DeepNavy)
                    ) {
                        val previewView = remember {
                            PreviewView(context).apply {
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            }
                        }
                        LaunchedEffect(hasCameraPerm, scannedOnce) {
                            if (scannedOnce) return@LaunchedEffect
                            val future = ProcessCameraProvider.getInstance(context)
                            future.addListener({
                                try {
                                    val provider = future.get()
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    val analyzer = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                    analyzer.setAnalyzer(scanExecutor) { image ->
                                        val decoded = QrCodeUtils.decodeQrFromImageProxy(image)
                                        if (decoded != null && !scannedOnce) {
                                            scannedOnce = true
                                            onSubmitCode(decoded)
                                        }
                                        image.close()
                                    }
                                    provider.unbindAll()
                                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analyzer)
                                } catch (_: Exception) {
                                }
                            }, ContextCompat.getMainExecutor(context))
                        }
                        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                        StatusPill(
                            label = if (scannedOnce) "QR TERDETEKSI" else "ARAHKAN KE QR HP A",
                            color = CyanPulse,
                            backgroundColor = ObsidianBg.copy(alpha = 0.85f),
                            pulsing = !scannedOnce,
                            modifier = Modifier.align(Alignment.TopCenter).padding(12.dp)
                        )
                    }
                }
            }

            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Input Kode Pairing Manual", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                        OutlinedTextField(
                            value = manualCode,
                            onValueChange = { manualCode = it.uppercase().take(12) },
                            label = { Text("Kode 6 karakter (mis. ADZ982)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("manual_pairing_code_input")
                        )
                        GradientPrimaryButton(
                            text = "Kirim Permintaan Pairing",
                            onClick = {
                                onSubmitCode(manualCode)
                                manualCode = ""
                            },
                            enabled = manualCode.length >= 6,
                            testTag = "submit_pairing_code_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
