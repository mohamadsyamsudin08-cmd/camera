package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.camera.CameraCapabilities
import com.example.camera.QrCodeUtils
import com.example.data.model.AudioQuality
import com.example.data.model.CameraHardwareInfo
import com.example.data.model.CameraLens
import com.example.data.model.LatencyMode
import com.example.data.model.LocalTelemetry
import com.example.data.model.OnlineStatus
import com.example.service.CameraStreamingService
import com.example.ui.components.BatteryIconFor
import com.example.ui.components.EmergencyStopButton
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.NetworkIconFor
import com.example.ui.components.OnlineStatusBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryChip
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusOnlineBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextWhite
import java.util.concurrent.Executors

@Composable
fun CameraDeviceScreen(
    telemetry: LocalTelemetry,
    hardwareInfo: CameraHardwareInfo,
    selectedLens: CameraLens,
    selectedResolution: String,
    targetFps: Long,
    micEnabled: Boolean,
    screenOffEnabled: Boolean,
    audioQuality: AudioQuality,
    latencyMode: LatencyMode,
    adaptiveBitrate: Boolean,
    streamingActive: Boolean,
    onSelectLens: (CameraLens) -> Unit,
    onSwitchLens: () -> Unit,
    onUpdateVideoSettings: (String, Long, LatencyMode, Boolean) -> Unit,
    onUpdateAudioSettings: (Boolean, AudioQuality) -> Unit,
    onSetScreenOffEnabled: (Boolean) -> Unit,
    onStartStreaming: (Boolean) -> Unit,
    onStopStreaming: (Boolean) -> Unit,
    onUploadFrame: (String, Long) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val serviceState by CameraStreamingService.serviceState.collectAsStateWithLifecycle()

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasMicPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var lastFrameAnalyzeMs by remember { mutableLongStateOf(0L) }
    var estimatedFps by remember { mutableLongStateOf(0L) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCameraPerm = result[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        hasMicPerm = result[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPerm = granted
        onUpdateAudioSettings(granted, audioQuality)
    }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) {
        onDispose { analysisExecutor.shutdown() }
    }

    // Re-sync if service was stopped from notification bar
    LaunchedEffect(serviceState.active) {
        if (!serviceState.active && streamingActive && screenOffEnabled && serviceState.statusMessage == "Streaming dihentikan") {
            onStopStreaming(false)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Camera Device", style = MaterialTheme.typography.headlineLarge, color = TextWhite)
                    Text(
                        "${telemetry.manufacturer} ${telemetry.model} • ${hardwareInfo.sensorSummary}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                OnlineStatusBadge(if (streamingActive) OnlineStatus.STREAMING else OnlineStatus.ONLINE)
            }
        }

        // CameraX Preview Box
        item {
            if (!hasCameraPerm) {
                EmptyStatePanel(
                    icon = Icons.Filled.Videocam,
                    title = "Izin Kamera Diperlukan",
                    subtitle = "Berikan izin kamera untuk menampilkan preview CameraX nyata dan memulai streaming jarak jauh.",
                    actionLabel = "Berikan Izin Kamera",
                    onAction = {
                        val perms = buildList {
                            add(Manifest.permission.CAMERA)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                        permissionLauncher.launch(perms.toTypedArray())
                    }
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(DeepNavy)
                ) {
                    val previewView = remember {
                        PreviewView(context).apply {
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        }
                    }

                    LaunchedEffect(selectedLens, streamingActive, selectedResolution) {
                        val providerFuture = ProcessCameraProvider.getInstance(context)
                        providerFuture.addListener({
                            try {
                                val provider = providerFuture.get()
                                val selector = if (selectedLens == CameraLens.FRONT && hardwareInfo.hasFrontCamera) {
                                    CameraSelector.DEFAULT_FRONT_CAMERA
                                } else {
                                    CameraSelector.DEFAULT_BACK_CAMERA
                                }
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                                val analyzer = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                analyzer.setAnalyzer(analysisExecutor) { image ->
                                    val now = System.currentTimeMillis()
                                    if (lastFrameAnalyzeMs > 0L) {
                                        val delta = (now - lastFrameAnalyzeMs).coerceAtLeast(1L)
                                        estimatedFps = (1000L / delta).coerceIn(1L, 60L)
                                    }
                                    lastFrameAnalyzeMs = now
                                    if (streamingActive) {
                                        val b64 = QrCodeUtils.encodeImageProxyToRelayBase64(image)
                                        if (b64 != null) {
                                            onUploadFrame(b64, estimatedFps)
                                        }
                                    }
                                    image.close()
                                }
                                provider.unbindAll()
                                provider.bindToLifecycle(lifecycleOwner, selector, preview, analyzer)
                                cameraError = null
                            } catch (e: Exception) {
                                cameraError = "Kamera sedang digunakan aplikasi lain atau gagal dibuka: ${e.localizedMessage ?: "error"}"
                            }
                        }, ContextCompat.getMainExecutor(context))
                    }

                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (cameraError != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ObsidianBg.copy(alpha = 0.85f))
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(cameraError.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = StatusError)
                        }
                    }

                    StatusPill(
                        label = if (streamingActive) "LIVE • ${selectedLens.label.uppercase()} • $selectedResolution" else "PREVIEW • ${selectedLens.label.uppercase()}",
                        color = if (streamingActive) CyanPulse else StatusOnline,
                        backgroundColor = ObsidianBg.copy(alpha = 0.85f),
                        pulsing = streamingActive,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    )

                    if (micEnabled && hasMicPerm && streamingActive) {
                        StatusPill(
                            label = "MIC AKTIF",
                            color = StatusWarning,
                            backgroundColor = StatusWarningBg.copy(alpha = 0.9f),
                            pulsing = true,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                        )
                    }
                }
            }
        }

        // Start / Stop & Emergency STOP CAMERA
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!streamingActive) {
                    GradientPrimaryButton(
                        text = "Mulai Streaming",
                        icon = Icons.Filled.PlayArrow,
                        enabled = hasCameraPerm,
                        testTag = "start_streaming_button",
                        onClick = {
                            if (screenOffEnabled) {
                                CameraStreamingService.start(
                                    context = context,
                                    lensLabel = selectedLens.label,
                                    resolution = selectedResolution,
                                    useMic = micEnabled && hasMicPerm
                                )
                            }
                            onStartStreaming(hasMicPerm)
                        },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    EmergencyStopButton(
                        text = "STOP CAMERA",
                        onClick = {
                            CameraStreamingService.stop(context)
                            onStopStreaming(true)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedButton(
                    onClick = onSwitchLens,
                    enabled = hardwareInfo.hasFrontCamera && hardwareInfo.hasBackCamera,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ElectricBlue),
                    modifier = Modifier.height(52.dp).testTag("switch_camera_lens_button")
                ) {
                    Icon(Icons.Filled.Cameraswitch, contentDescription = "Ganti Kamera", tint = ElectricBlue)
                }
            }
        }

        // Quick Lens Selector
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedLens == CameraLens.BACK,
                    onClick = { onSelectLens(CameraLens.BACK) },
                    enabled = hardwareInfo.hasBackCamera,
                    label = { Text("Kamera Belakang") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ElectricBlue.copy(alpha = 0.2f), selectedLabelColor = ElectricBlue),
                    modifier = Modifier.testTag("chip_back_camera")
                )
                FilterChip(
                    selected = selectedLens == CameraLens.FRONT,
                    onClick = { onSelectLens(CameraLens.FRONT) },
                    enabled = hardwareInfo.hasFrontCamera,
                    label = { Text("Kamera Depan") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ElectricBlue.copy(alpha = 0.2f), selectedLabelColor = ElectricBlue),
                    modifier = Modifier.testTag("chip_front_camera")
                )
            }
        }

        // Telemetry Status Grid
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Informasi & Telemetri", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        TelemetryChip(
                            BatteryIconFor(telemetry.charging),
                            "Baterai",
                            "${telemetry.batteryPercent}%",
                            if (telemetry.batteryPercent <= 15) StatusError else StatusOnline,
                            Modifier.weight(1f)
                        )
                        TelemetryChip(
                            NetworkIconFor(telemetry.networkType),
                            telemetry.networkType.label,
                            telemetry.networkQuality.label,
                            ElectricBlue,
                            Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        TelemetryChip(
                            Icons.Filled.Videocam,
                            "Resolusi / FPS",
                            "$selectedResolution • ${if (streamingActive) estimatedFps else targetFps}fps",
                            CyanPulse,
                            Modifier.weight(1f)
                        )
                        TelemetryChip(
                            if (micEnabled && hasMicPerm) Icons.Filled.Mic else Icons.Filled.MicOff,
                            "Mikrofon",
                            if (micEnabled && hasMicPerm) "Aktif" else "Mati",
                            if (micEnabled && hasMicPerm) StatusWarning else TextSecondary,
                            Modifier.weight(1f)
                        )
                    }
                    Text(
                        "ID: ${telemetry.deviceId} • Bitrate target: ${CameraCapabilities.recommendedBitrateKbps(selectedResolution, targetFps)} kbps",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Resolution & FPS
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Kualitas Video (Sesuai Kemampuan HP)", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        hardwareInfo.supportedResolutions.forEach { res ->
                            FilterChip(
                                selected = selectedResolution == res,
                                onClick = { onUpdateVideoSettings(res, targetFps, latencyMode, adaptiveBitrate) },
                                label = { Text(res) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15L, 24L, 30L).forEach { fps ->
                            FilterChip(
                                selected = targetFps == fps,
                                onClick = { onUpdateVideoSettings(selectedResolution, fps, latencyMode, adaptiveBitrate) },
                                label = { Text("$fps FPS") }
                            )
                        }
                    }
                }
            }
        }

        // Screen-Off Streaming & Microphone Switches
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.ScreenLockPortrait, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                                Text("Screen-Off Streaming", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                            }
                            Text(
                                "Foreground Service (camera) dengan notifikasi permanen saat layar terkunci. Indikator privasi Android tetap tampil.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = screenOffEnabled,
                            onCheckedChange = onSetScreenOffEnabled,
                            modifier = Modifier.testTag("switch_screen_off")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Streaming Audio (Opsional)", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                            Text(
                                if (hasMicPerm) "Izin mikrofon aktif (${audioQuality.label})" else "Memerlukan izin mikrofon terpisah dari pemilik HP.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = micEnabled && hasMicPerm,
                            onCheckedChange = { enable ->
                                if (enable && !hasMicPerm) {
                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    onUpdateAudioSettings(enable, audioQuality)
                                }
                            },
                            modifier = Modifier.testTag("switch_microphone")
                        )
                    }
                    if (serviceState.active) {
                        StatusPill("FOREGROUND SERVICE AKTIF", StatusOnline, StatusOnlineBg, pulsing = true)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}
