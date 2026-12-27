package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.LocalTelemetry
import com.example.data.model.ManagedDevice
import com.example.data.model.PairingCode
import com.example.data.model.PairingStatus
import com.example.data.model.SessionStatus
import com.example.data.model.StreamSession
import com.example.data.model.TrustedDevice
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.AdzkhaApertureLogo
import com.example.ui.components.BatteryIconFor
import com.example.ui.components.EmergencyStopButton
import com.example.ui.components.GlassCard
import com.example.ui.components.NetworkIconFor
import com.example.ui.components.OnlineStatusBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryChip
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.CyberPurple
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

@Composable
fun DashboardScreen(
    telemetry: LocalTelemetry,
    profileState: UiState<UserProfile?>,
    devicesState: UiState<List<ManagedDevice>>,
    pairingState: UiState<List<PairingCode>>,
    trustedState: UiState<List<TrustedDevice>>,
    sessionsState: UiState<List<StreamSession>>,
    notificationsState: UiState<List<AppNotification>>,
    streamingActive: Boolean,
    onOpenCameraDevice: () -> Unit,
    onOpenRemoteController: () -> Unit,
    onOpenPairingQr: () -> Unit,
    onOpenTrusted: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenTurnConfig: () -> Unit,
    onRefreshTelemetry: () -> Unit,
    onApprovePairing: (PairingCode) -> Unit,
    onRejectPairing: (PairingCode) -> Unit,
    onEmergencyStop: () -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val devices = (devicesState as? UiState.Success)?.data.orEmpty()
    val pendingPairings = (pairingState as? UiState.Success)?.data.orEmpty()
        .filter { it.status == PairingStatus.REQUESTED.name }
    val trustedActiveCount = (trustedState as? UiState.Success)?.data.orEmpty()
        .count { it.effectiveActive() }
    val liveSessions = (sessionsState as? UiState.Success)?.data.orEmpty()
        .filter { it.status == SessionStatus.LIVE.name }
    val unreadCount = (notificationsState as? UiState.Success)?.data.orEmpty().count { !it.read }
    val onlineCount = devices.count { it.effectiveOnlineStatus() != com.example.data.model.OnlineStatus.OFFLINE }
    val turnConfigured = profile != null && profile.turnServerUrl.isNotBlank()

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_dashboard)
    } else null

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    AdzkhaApertureLogo(size = 40.dp, animate = streamingActive)
                    Column {
                        Text(
                            text = "ADZKHA PRO",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextWhite
                        )
                        Text(
                            text = profile?.displayName ?: "Remote Camera Command",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRefreshTelemetry,
                        modifier = Modifier.testTag("dashboard_refresh_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Perbarui telemetri", tint = ElectricBlue)
                    }
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("dashboard_notifications_button")
                    ) {
                        Box {
                            Icon(Icons.Filled.Notifications, contentDescription = "Notifikasi", tint = TextWhite)
                            if (unreadCount > 0) {
                                Surface(
                                    color = StatusError,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Text(
                                        text = if (unreadCount > 9) "9+" else unreadCount.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextWhite,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                AsyncImage(
                    model = R.drawable.img_hero_dashboard,
                    contentDescription = "Command center kamera jarak jauh",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(ObsidianBg.copy(alpha = 0.92f), ObsidianBg.copy(alpha = 0.35f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        label = if (streamingActive) "STREAMING LIVE" else if (turnConfigured) "TURN SIAP" else "TURN: NOT CONFIGURED",
                        color = if (streamingActive) CyanPulse else if (turnConfigured) StatusOnline else StatusWarning,
                        backgroundColor = if (streamingActive) Color(0xFF062538) else if (turnConfigured) StatusOnlineBg else StatusWarningBg,
                        pulsing = streamingActive
                    )
                    Text(
                        text = "CONTROL YOUR\nCAMERA, ANYWHERE.",
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextWhite
                    )
                    Text(
                        text = "${onlineCount}/${devices.size} perangkat aktif • ${trustedActiveCount} Trusted",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Emergency Stop Banner if Camera is Streaming
        if (streamingActive) {
            item {
                GlassCard(borderColor = StatusError) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Kamera Sedang Aktif", style = MaterialTheme.typography.titleSmall, color = StatusError)
                            Text("Notifikasi privasi & indikator Android menyala.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Spacer(Modifier.width(8.dp))
                        EmergencyStopButton(onClick = onEmergencyStop, text = "STOP")
                    }
                }
            }
        }

        // Pending Pairing Approval Requests
        if (pendingPairings.isNotEmpty()) {
            items(pendingPairings, key = { it.id }) { req ->
                GlassCard(borderColor = StatusWarning) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            StatusPill("PERSETUJUAN PAIRING", StatusWarning, StatusWarningBg, pulsing = true)
                            Text(req.code, style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                        }
                        Text(
                            text = "${req.requesterDeviceName.ifBlank { "Perangkat Remote" }} meminta akses ke ${req.cameraDeviceName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextWhite
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onRejectPairing(req) },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("reject_pairing_${req.code}"),
                                border = BorderStroke(1.dp, StatusError),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Tolak", color = StatusError)
                            }
                            Button(
                                onClick = { onApprovePairing(req) },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("approve_pairing_${req.code}"),
                                colors = ButtonDefaults.buttonColors(containerColor = StatusOnline, contentColor = ObsidianBg),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Setujui", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Live Local Device Telemetry Strip
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Perangkat Ini", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                            Text(
                                telemetry.deviceName.ifBlank { "Memuat perangkat..." },
                                style = MaterialTheme.typography.titleMedium,
                                color = TextWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "ID: ${telemetry.deviceId.ifBlank { "-" }} • Android ${telemetry.androidVersion}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1
                            )
                        }
                        OnlineStatusBadge(
                            if (streamingActive) com.example.data.model.OnlineStatus.STREAMING
                            else com.example.data.model.OnlineStatus.ONLINE
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryChip(
                            icon = BatteryIconFor(telemetry.charging),
                            label = if (telemetry.charging) "Mengisi" else "Baterai",
                            value = "${telemetry.batteryPercent}%",
                            accent = if (telemetry.batteryPercent <= 15) StatusError else StatusOnline,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryChip(
                            icon = NetworkIconFor(telemetry.networkType),
                            label = telemetry.networkType.label,
                            value = telemetry.networkQuality.label,
                            accent = ElectricBlue,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Two Primary Modes
        item {
            Text("Mode Utama", style = MaterialTheme.typography.titleMedium, color = TextWhite)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ModeActionCard(
                    title = "Camera Device",
                    subtitle = "Jadikan HP ini kamera sumber live",
                    icon = Icons.Filled.Videocam,
                    accent = ElectricBlue,
                    testTag = "card_camera_device",
                    onClick = onOpenCameraDevice,
                    modifier = Modifier.weight(1f)
                )
                ModeActionCard(
                    title = "Remote Controller",
                    subtitle = "Pantau & kendalikan kamera jarak jauh",
                    icon = Icons.Filled.CastConnected,
                    accent = CyberPurple,
                    testTag = "card_remote_controller",
                    onClick = onOpenRemoteController,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Quick Actions
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ModeActionCard(
                    title = "Pairing QR",
                    subtitle = "Hubungkan 2 HP via QR / kode",
                    icon = Icons.Filled.QrCode2,
                    accent = CyanPulse,
                    testTag = "card_pairing_qr",
                    onClick = onOpenPairingQr,
                    modifier = Modifier.weight(1f)
                )
                ModeActionCard(
                    title = "Trusted Mode",
                    subtitle = "$trustedActiveCount perangkat dipercaya",
                    icon = Icons.Filled.Shield,
                    accent = StatusOnline,
                    testTag = "card_trusted_mode",
                    onClick = onOpenTrusted,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Transport Status Honesty Card
        item {
            GlassCard(
                borderColor = if (turnConfigured) StatusOnline else StatusWarning,
                onClick = onOpenTurnConfig
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Filled.Security,
                        contentDescription = "Status Server WebRTC",
                        tint = if (turnConfigured) StatusOnline else StatusWarning,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (turnConfigured) "Server STUN/TURN Terkonfigurasi" else "Backend WebRTC TURN: NOT CONFIGURED",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextWhite
                        )
                        Text(
                            text = if (turnConfigured) {
                                profile?.turnServerUrl.orEmpty()
                            } else {
                                "Ketuk untuk mengatur Coturn TURN & WSS Signaling. Mode Relay Snapshot tersedia untuk uji coba."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Active Remote Sessions Summary
        if (liveSessions.isNotEmpty()) {
            item {
                Text("Sesi Live Aktif (${liveSessions.size})", style = MaterialTheme.typography.titleMedium, color = TextWhite)
            }
            items(liveSessions.take(3), key = { it.id }) { session ->
                GlassCard(borderColor = CyanPulse, onClick = onOpenRemoteController) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(session.cameraDeviceName, style = MaterialTheme.typography.titleSmall, color = TextWhite)
                            Text(
                                "${session.requestedQuality} • ${session.actualFps} FPS • ${session.transportMode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        StatusPill("LIVE", CyanPulse, Color(0xFF062538), pulsing = true)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun ModeActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.testTag(testTag),
        borderColor = accent.copy(alpha = 0.55f),
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = TextWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
