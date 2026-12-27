package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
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
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.auth.findActivity
import com.example.camera.QrCodeUtils
import com.example.data.model.CameraLens
import com.example.data.model.ManagedDevice
import com.example.data.model.OnlineStatus
import com.example.data.model.SessionStatus
import com.example.data.model.StreamSession
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GlassCard
import com.example.ui.components.OnlineStatusBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryChip
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextWhite

@Composable
fun RemoteControllerScreen(
    localDeviceId: String,
    devicesState: UiState<List<ManagedDevice>>,
    sessionsState: UiState<List<StreamSession>>,
    activeSessionId: String?,
    onConnectDevice: (ManagedDevice) -> Unit,
    onSelectSession: (String?) -> Unit,
    onSendCommand: (String, Map<String, Any>, String) -> Unit,
    onEndSession: (String) -> Unit
) {
    val context = LocalContext.current
    var fullscreen by remember { mutableStateOf(false) }

    val devices = (devicesState as? UiState.Success)?.data.orEmpty()
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val activeSession = sessions.firstOrNull { it.id == activeSessionId }
        ?: sessions.firstOrNull { it.status == SessionStatus.LIVE.name }

    DisposableEffect(fullscreen) {
        val activity: Activity? = context.findActivity()
        if (fullscreen) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    if (fullscreen && activeSession != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            RemoteFrameViewport(
                session = activeSession,
                modifier = Modifier.fillMaxSize()
            )
            StatusPill(
                label = "${activeSession.cameraDeviceName} • ${activeSession.actualFps} FPS • ${activeSession.cameraBattery}%",
                color = CyanPulse,
                backgroundColor = ObsidianBg.copy(alpha = 0.8f),
                pulsing = activeSession.status == SessionStatus.LIVE.name,
                modifier = Modifier.align(Alignment.TopStart).padding(16.dp)
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        val nextLens = if (activeSession.activeLens == CameraLens.BACK.name) CameraLens.FRONT else CameraLens.BACK
                        onSendCommand(activeSession.id, mapOf("requestedLens" to nextLens.name), "Meminta kamera ${nextLens.label}")
                    },
                    modifier = Modifier.testTag("fullscreen_switch_lens")
                ) {
                    Icon(Icons.Filled.Cameraswitch, contentDescription = "Ganti Kamera", tint = TextWhite)
                }
                IconButton(
                    onClick = { fullscreen = false },
                    modifier = Modifier.testTag("exit_fullscreen_button")
                ) {
                    Icon(Icons.Filled.FullscreenExit, contentDescription = "Keluar Fullscreen", tint = TextWhite)
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("Remote Controller", style = MaterialTheme.typography.headlineLarge, color = TextWhite)
                Text("Pantau & kendalikan perangkat kamera terdaftar secara real-time.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }

        // Large Video Preview Area
        item {
            if (activeSession != null) {
                GlassCard(borderColor = if (activeSession.status == SessionStatus.LIVE.name) CyanPulse else StatusWarning) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(activeSession.cameraDeviceName, style = MaterialTheme.typography.titleMedium, color = TextWhite)
                                Text(
                                    "Mode: ${activeSession.transportMode} • ${activeSession.requestedQuality} • ${activeSession.durationSeconds}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            StatusPill(
                                label = activeSession.status,
                                color = if (activeSession.status == SessionStatus.LIVE.name) CyanPulse else StatusWarning,
                                backgroundColor = ObsidianBg,
                                pulsing = activeSession.status == SessionStatus.LIVE.name
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black)
                        ) {
                            RemoteFrameViewport(activeSession, Modifier.fillMaxSize())
                            IconButton(
                                onClick = { fullscreen = true },
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .testTag("enter_fullscreen_button")
                            ) {
                                Icon(Icons.Filled.Fullscreen, contentDescription = "Mode Fullscreen Landscape", tint = TextWhite)
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TelemetryChip(
                                Icons.Filled.BatteryStd,
                                "Baterai",
                                "${activeSession.cameraBattery}%",
                                if (activeSession.cameraBattery <= 15) StatusError else StatusOnline,
                                Modifier.weight(1f)
                            )
                            TelemetryChip(
                                Icons.Filled.SignalCellularAlt,
                                "Jaringan",
                                activeSession.networkQuality,
                                ElectricBlue,
                                Modifier.weight(1f)
                            )
                        }

                        // Remote Controls
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val next = if (activeSession.activeLens == CameraLens.BACK.name) CameraLens.FRONT else CameraLens.BACK
                                    onSendCommand(activeSession.id, mapOf("requestedLens" to next.name), "Meminta kamera ${next.label}")
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("remote_switch_lens_button"),
                                border = BorderStroke(1.dp, ElectricBlue),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.Cameraswitch, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(4.dp))
                                Text(if (activeSession.activeLens == CameraLens.BACK.name) "Ke Depan" else "Ke Belakang", color = ElectricBlue)
                            }

                            OutlinedButton(
                                onClick = {
                                    val nextMuted = !activeSession.micMuted
                                    onSendCommand(activeSession.id, mapOf("micMuted" to nextMuted), if (nextMuted) "Audio dibisukan" else "Audio diaktifkan")
                                },
                                enabled = activeSession.micAllowed,
                                modifier = Modifier.height(48.dp).testTag("remote_mute_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    if (activeSession.micMuted || !activeSession.micAllowed) Icons.Filled.MicOff else Icons.Filled.Mic,
                                    contentDescription = "Toggle Audio",
                                    tint = if (activeSession.micAllowed && !activeSession.micMuted) StatusWarning else TextSecondary
                                )
                            }

                            Button(
                                onClick = { onEndSession(activeSession.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = StatusError, contentColor = TextWhite),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp).testTag("remote_end_session_button")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Hentikan Sesi")
                            }
                        }

                        // Quality selector chips
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("360p", "480p", "720p", "1080p").forEach { q ->
                                FilterChip(
                                    selected = activeSession.requestedQuality == q,
                                    onClick = { onSendCommand(activeSession.id, mapOf("requestedQuality" to q), "Meminta kualitas $q") },
                                    label = { Text(q) }
                                )
                            }
                        }
                    }
                }
            } else {
                EmptyStatePanel(
                    icon = Icons.Filled.CastConnected,
                    title = "Belum Ada Sesi Live",
                    subtitle = "Pilih perangkat kamera ONLINE atau STREAMING di bawah ini. Tidak ada video palsu yang ditampilkan sebelum kamera nyata mengirim stream."
                )
            }
        }

        // Real Registered Camera Devices
        item {
            Text("Daftar HP Kamera (${devices.size})", style = MaterialTheme.typography.titleMedium, color = TextWhite)
        }

        if (devices.isEmpty()) {
            item {
                GlassCard {
                    Text(
                        "Belum ada perangkat lain terdaftar pada akun ini. Masuk dengan akun Google yang sama pada HP Kamera lalu lakukan Pairing QR.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(devices, key = { it.id }) { dev ->
                val effective = dev.effectiveOnlineStatus()
                val isSelf = dev.id == localDeviceId
                GlassCard(
                    borderColor = when (effective) {
                        OnlineStatus.STREAMING -> CyanPulse
                        OnlineStatus.ONLINE -> StatusOnline.copy(alpha = 0.5f)
                        OnlineStatus.OFFLINE -> Color(0xFF233256)
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isSelf) "${dev.deviceName} (HP Ini)" else dev.deviceName,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextWhite
                            )
                            Text(
                                "${dev.manufacturer} ${dev.model} • Android ${dev.androidVersion}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Text(
                                "Baterai ${dev.batteryPercent}% • ${dev.networkType} • ${dev.resolution}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OnlineStatusBadge(effective)
                            Button(
                                onClick = { onConnectDevice(dev) },
                                enabled = effective != OnlineStatus.OFFLINE,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricBlue,
                                    contentColor = ObsidianBg
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(48.dp).testTag("connect_device_${dev.id}")
                            ) {
                                Text(if (effective == OnlineStatus.STREAMING) "Tonton" else "Hubungkan", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun RemoteFrameViewport(session: StreamSession, modifier: Modifier = Modifier) {
    val bmp = remember(session.previewFrameBase64, session.previewFrameSeq) {
        if (session.previewFrameBase64.isNotBlank()) {
            QrCodeUtils.decodeBase64Bitmap(session.previewFrameBase64)
        } else null
    }
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "Live feed dari ${session.cameraDeviceName}",
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(DeepNavy),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Icon(Icons.Filled.VideocamOff, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(36.dp))
                StatusPill(
                    label = if (session.status == SessionStatus.LIVE.name) "MENUNGGU FRAME KAMERA" else session.status,
                    color = StatusWarning,
                    backgroundColor = StatusWarningBg
                )
                Text(
                    "Frame live dikirim otomatis saat HP Kamera menjalankan Camera Device mode.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}
