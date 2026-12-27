package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.AppNotification
import com.example.data.model.AudioQuality
import com.example.data.model.CameraHardwareInfo
import com.example.data.model.DeviceRole
import com.example.data.model.HistoryLog
import com.example.data.model.LatencyMode
import com.example.data.model.LocalTelemetry
import com.example.data.model.ManagedDevice
import com.example.data.model.Severity
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.AdzkhaApertureLogo
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.OnlineStatusBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.CyberPurple
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextWhite
import java.text.SimpleDateFormat
import java.util.Locale

enum class MenuDetailPage(val title: String) {
    CAMERA_SETTINGS("Camera Settings"),
    VIDEO_SETTINGS("Video Settings"),
    AUDIO_SETTINGS("Audio Settings"),
    DEVICE_MANAGEMENT("Device Management"),
    HISTORY("Connection History"),
    NOTIFICATIONS("Notifikasi"),
    PRIVACY_SECURITY("Privacy & Security"),
    PROFILE("Profil & Akun"),
    HELP_CENTER("Help Center"),
    ABOUT("About Application")
}

@Composable
fun MenuHubScreen(
    activePage: MenuDetailPage?,
    onSelectPage: (MenuDetailPage?) -> Unit,
    onJumpPairing: () -> Unit,
    telemetry: LocalTelemetry,
    hardwareInfo: CameraHardwareInfo,
    profileState: UiState<UserProfile?>,
    devicesState: UiState<List<ManagedDevice>>,
    historyState: UiState<List<HistoryLog>>,
    notificationsState: UiState<List<AppNotification>>,
    selectedResolution: String,
    targetFps: Long,
    latencyMode: LatencyMode,
    adaptiveBitrate: Boolean,
    micEnabled: Boolean,
    audioQuality: AudioQuality,
    screenOffEnabled: Boolean,
    deviceRole: DeviceRole,
    onUpdateVideoSettings: (String, Long, LatencyMode, Boolean) -> Unit,
    onUpdateAudioSettings: (Boolean, AudioQuality) -> Unit,
    onSetScreenOffEnabled: (Boolean) -> Unit,
    onSetDeviceRole: (DeviceRole) -> Unit,
    onRenameDevice: (String) -> Unit,
    onDeleteDevice: (ManagedDevice) -> Unit,
    onUpdateProfileName: (String) -> Unit,
    onSavePin: (String, Boolean, Long) -> Unit,
    onLockNow: () -> Unit,
    onSaveServerConfig: (String, String, String) -> Unit,
    onMarkNotificationRead: (AppNotification) -> Unit,
    onDeleteNotification: (AppNotification) -> Unit,
    onSignOut: () -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val unread = (notificationsState as? UiState.Success)?.data.orEmpty().count { !it.read }

    if (activePage != null) {
        BackHandler { onSelectPage(null) }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onSelectPage(null) },
                    modifier = Modifier.testTag("menu_detail_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TextWhite)
                }
                Text(activePage.title, style = MaterialTheme.typography.headlineSmall, color = TextWhite)
            }

            when (activePage) {
                MenuDetailPage.CAMERA_SETTINGS -> CameraSettingsDetail(
                    telemetry, hardwareInfo, deviceRole, screenOffEnabled,
                    onSetDeviceRole, onSetScreenOffEnabled, onRenameDevice
                )
                MenuDetailPage.VIDEO_SETTINGS -> VideoSettingsDetail(
                    hardwareInfo, selectedResolution, targetFps, latencyMode, adaptiveBitrate, onUpdateVideoSettings
                )
                MenuDetailPage.AUDIO_SETTINGS -> AudioSettingsDetail(
                    micEnabled, audioQuality, onUpdateAudioSettings
                )
                MenuDetailPage.DEVICE_MANAGEMENT -> DeviceManagementDetail(
                    telemetry.deviceId, devicesState, onDeleteDevice
                )
                MenuDetailPage.HISTORY -> HistoryDetail(historyState)
                MenuDetailPage.NOTIFICATIONS -> NotificationsDetail(
                    notificationsState, onMarkNotificationRead, onDeleteNotification
                )
                MenuDetailPage.PRIVACY_SECURITY -> PrivacySecurityDetail(
                    profile, onSavePin, onLockNow, onSaveServerConfig
                )
                MenuDetailPage.PROFILE -> ProfileDetail(profile, telemetry, onUpdateProfileName, onSignOut)
                MenuDetailPage.HELP_CENTER -> HelpCenterDetail()
                MenuDetailPage.ABOUT -> AboutDetail()
            }
        }
        return
    }

    val items = listOf(
        Triple(MenuDetailPage.CAMERA_SETTINGS, Icons.Filled.Videocam, "Peran perangkat, nama HP, & Screen-Off Streaming"),
        Triple(MenuDetailPage.VIDEO_SETTINGS, Icons.Filled.Tune, "Resolusi, FPS (15/24/30), latensi, adaptive bitrate"),
        Triple(MenuDetailPage.AUDIO_SETTINGS, Icons.Filled.Mic, "Izin mikrofon opsional & kualitas audio"),
        Triple(MenuDetailPage.DEVICE_MANAGEMENT, Icons.Filled.Devices, "Kelola semua HP kamera & remote di akun ini"),
        Triple(MenuDetailPage.HISTORY, Icons.Filled.History, "Audit log koneksi, pairing, dan keamanan"),
        Triple(MenuDetailPage.NOTIFICATIONS, Icons.Filled.Notifications, if (unread > 0) "$unread notifikasi belum dibaca" else "Pairing, jaringan, baterai, & keamanan"),
        Triple(MenuDetailPage.PRIVACY_SECURITY, Icons.Filled.Security, "PIN Keamanan SHA-256 & Server STUN/TURN WebRTC"),
        Triple(MenuDetailPage.PROFILE, Icons.Filled.Person, profile?.email?.ifBlank { profile.displayName } ?: "Akun Google & Logout"),
        Triple(MenuDetailPage.HELP_CENTER, Icons.AutoMirrored.Filled.Help, "Panduan instalasi, pairing 2 HP, & troubleshooting"),
        Triple(MenuDetailPage.ABOUT, Icons.Filled.Info, "ADZKHA PRO REMOTE CAMERA v1.0")
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Menu & Pengaturan", style = MaterialTheme.typography.headlineLarge, color = TextWhite)
            Spacer(Modifier.height(4.dp))
        }
        item {
            GlassCard(borderColor = CyanPulse.copy(alpha = 0.5f), onClick = onJumpPairing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.QrCode2, contentDescription = null, tint = CyanPulse, modifier = Modifier.size(26.dp))
                        Column {
                            Text("Pairing QR & Kode", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                            Text("Hubungkan HP Kamera & Remote Controller", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = TextSecondary)
                }
            }
        }
        items(items) { (page, icon, subtitle) ->
            GlassCard(
                onClick = { onSelectPage(page) },
                modifier = Modifier.testTag("menu_item_${page.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ElectricBlue.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = page.title, tint = ElectricBlue, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text(page.title, style = MaterialTheme.typography.titleSmall, color = TextWhite)
                            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun CameraSettingsDetail(
    telemetry: LocalTelemetry,
    hw: CameraHardwareInfo,
    role: DeviceRole,
    screenOff: Boolean,
    onSetRole: (DeviceRole) -> Unit,
    onSetScreenOff: (Boolean) -> Unit,
    onRename: (String) -> Unit
) {
    var nameInput by remember(telemetry.deviceName) { mutableStateOf(telemetry.deviceName) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Nama Perangkat", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it.take(80) },
                        label = { Text("Nama HP") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    GradientPrimaryButton(text = "Simpan Nama", onClick = { onRename(nameInput) }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Peran Default Perangkat", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DeviceRole.entries.forEach { r ->
                            FilterChip(selected = role == r, onClick = { onSetRole(r) }, label = { Text(r.label) })
                        }
                    }
                }
            }
        }
        item {
            GlassCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("Screen-Off Streaming", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                        Text("Pertahankan Foreground Service kamera saat layar dikunci.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Switch(checked = screenOff, onCheckedChange = onSetScreenOff)
                }
            }
        }
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Kemampuan Sensor Kamera", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                    Text(hw.sensorSummary, style = MaterialTheme.typography.bodySmall, color = CyanPulse)
                    Text("Merek: ${telemetry.manufacturer} • Model: ${telemetry.model} • Android ${telemetry.androidVersion}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun VideoSettingsDetail(
    hw: CameraHardwareInfo,
    res: String,
    fps: Long,
    latency: LatencyMode,
    adaptive: Boolean,
    onSave: (String, Long, LatencyMode, Boolean) -> Unit
) {
    var selRes by remember(res) { mutableStateOf(res) }
    var selFps by remember(fps) { mutableStateOf(fps) }
    var selLatency by remember(latency) { mutableStateOf(latency) }
    var selAdaptive by remember(adaptive) { mutableStateOf(adaptive) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Resolusi (Sesuai Hardware)", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        hw.supportedResolutions.forEach { r ->
                            FilterChip(selected = selRes == r, onClick = { selRes = r }, label = { Text(r) })
                        }
                    }
                    Text("Frame Rate (FPS)", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15L, 24L, 30L).forEach { f ->
                            FilterChip(selected = selFps == f, onClick = { selFps = f }, label = { Text("$f FPS") })
                        }
                    }
                    Text("Mode Latensi WebRTC", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LatencyMode.entries.forEach { m ->
                            FilterChip(selected = selLatency == m, onClick = { selLatency = m }, label = { Text(m.label) })
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Adaptive Bitrate", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                        Switch(checked = selAdaptive, onCheckedChange = { selAdaptive = it })
                    }
                    GradientPrimaryButton(
                        text = "Simpan Pengaturan Video",
                        onClick = { onSave(selRes, selFps, selLatency, selAdaptive) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioSettingsDetail(
    micEnabled: Boolean,
    audioQuality: AudioQuality,
    onSave: (Boolean, AudioQuality) -> Unit
) {
    var enabled by remember(micEnabled) { mutableStateOf(micEnabled) }
    var quality by remember(audioQuality) { mutableStateOf(audioQuality) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Aktifkan Streaming Mikrofon", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                            Text("Hanya aktif setelah izin mikrofon disetujui pemilik perangkat.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                    Text("Kualitas Audio", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                    AudioQuality.entries.forEach { q ->
                        FilterChip(
                            selected = quality == q,
                            onClick = { quality = q },
                            label = { Text("${q.label} (${q.bitrateLabel})") }
                        )
                    }
                    GradientPrimaryButton(
                        text = "Simpan Audio",
                        onClick = { onSave(enabled, quality) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceManagementDetail(
    localId: String,
    state: UiState<List<ManagedDevice>>,
    onDelete: (ManagedDevice) -> Unit
) {
    val list = (state as? UiState.Success)?.data.orEmpty()
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(list, key = { it.id }) { dev ->
            GlassCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(if (dev.id == localId) "${dev.deviceName} (HP Ini)" else dev.deviceName, style = MaterialTheme.typography.titleSmall, color = TextWhite)
                        Text("ID: ${dev.id}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text("${dev.manufacturer} ${dev.model} • Android ${dev.androidVersion} • ${dev.batteryPercent}%", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        OnlineStatusBadge(dev.effectiveOnlineStatus())
                        if (dev.id != localId) {
                            IconButton(onClick = { onDelete(dev) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Hapus perangkat", tint = StatusError)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryDetail(state: UiState<List<HistoryLog>>) {
    val list = (state as? UiState.Success)?.data.orEmpty()
    val sdf = remember { SimpleDateFormat("dd MMM HH:mm:ss", Locale.getDefault()) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (list.isEmpty()) {
            item { GlassCard { Text("Belum ada catatan audit log.", color = TextSecondary) } }
        } else {
            items(list, key = { it.id }) { item ->
                val color = when (Severity.fromRaw(item.severity)) {
                    Severity.CRITICAL -> StatusError
                    Severity.WARNING -> StatusWarning
                    Severity.INFO -> ElectricBlue
                }
                GlassCard(borderColor = color.copy(alpha = 0.45f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, color = TextWhite, modifier = Modifier.weight(1f))
                            Text(
                                item.createdAt?.toDate()?.let { sdf.format(it) } ?: "Baru saja",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Text(item.detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationsDetail(
    state: UiState<List<AppNotification>>,
    onMarkRead: (AppNotification) -> Unit,
    onDelete: (AppNotification) -> Unit
) {
    val list = (state as? UiState.Success)?.data.orEmpty()
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (list.isEmpty()) {
            item { GlassCard { Text("Belum ada notifikasi.", color = TextSecondary) } }
        } else {
            items(list, key = { it.id }) { n ->
                GlassCard(
                    borderColor = if (!n.read) ElectricBlue else Color(0xFF233256),
                    onClick = { if (!n.read) onMarkRead(n) }
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(n.title, style = MaterialTheme.typography.titleSmall, color = TextWhite)
                            Text(n.message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text(n.category, style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                        }
                        IconButton(onClick = { onDelete(n) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Hapus notifikasi", tint = StatusError)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacySecurityDetail(
    profile: UserProfile?,
    onSavePin: (String, Boolean, Long) -> Unit,
    onLockNow: () -> Unit,
    onSaveServerConfig: (String, String, String) -> Unit
) {
    var pinEnabled by remember(profile?.pinEnabled) { mutableStateOf(profile?.pinEnabled ?: false) }
    var newPin by remember { mutableStateOf("") }
    var turnUrl by remember(profile?.turnServerUrl) { mutableStateOf(profile?.turnServerUrl.orEmpty()) }
    var turnUser by remember(profile?.turnUsername) { mutableStateOf(profile?.turnUsername.orEmpty()) }
    var sigUrl by remember(profile?.signalingServerUrl) { mutableStateOf(profile?.signalingServerUrl.orEmpty()) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("PIN Keamanan (SHA-256 Salted)", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                            Text("Lindungi pengaturan & akses kamera dengan PIN 4–8 digit.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(checked = pinEnabled, onCheckedChange = { pinEnabled = it })
                    }
                    if (pinEnabled) {
                        OutlinedTextField(
                            value = newPin,
                            onValueChange = { newPin = it.filter(Char::isDigit).take(8) },
                            label = { Text("Masukkan PIN Baru (4-8 digit)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("security_pin_input")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        GradientPrimaryButton(
                            text = "Simpan PIN",
                            icon = Icons.Filled.Lock,
                            onClick = { onSavePin(newPin, pinEnabled, profile?.autoLockMinutes ?: 5L) },
                            modifier = Modifier.weight(1f)
                        )
                        if (profile?.pinEnabled == true) {
                            OutlinedButton(onClick = onLockNow, modifier = Modifier.height(52.dp)) {
                                Text("Kunci")
                            }
                        }
                    }
                }
            }
        }
        item {
            GlassCard(borderColor = if (turnUrl.isBlank()) StatusWarning else StatusOnline) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Konfigurasi WebRTC STUN/TURN & Signaling", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                    StatusPill(
                        label = if (turnUrl.isBlank()) "STATUS: NOT CONFIGURED" else "TERKONFIGURASI",
                        color = if (turnUrl.isBlank()) StatusWarning else StatusOnline,
                        backgroundColor = if (turnUrl.isBlank()) StatusWarningBg else Color(0xFF062C22)
                    )
                    OutlinedTextField(
                        value = turnUrl,
                        onValueChange = { turnUrl = it },
                        label = { Text("URL TURN/STUN (turns:turn.domain.com:5349)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = turnUser,
                        onValueChange = { turnUser = it },
                        label = { Text("Username TURN (opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = sigUrl,
                        onValueChange = { sigUrl = it },
                        label = { Text("URL Signaling WSS (wss://signal.domain.com)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    GradientPrimaryButton(
                        text = "Simpan Konfigurasi Server",
                        icon = Icons.Filled.Settings,
                        onClick = { onSaveServerConfig(turnUrl, turnUser, sigUrl) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "File server siap pakai tersedia di folder backend/ (signaling-server.js & coturn/turnserver.conf).",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileDetail(
    profile: UserProfile?,
    telemetry: LocalTelemetry,
    onUpdateName: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var name by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(profile?.email.orEmpty().ifBlank { "Akun Google Terautentikasi" }, style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                    Text("Device ID: ${telemetry.deviceId}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(80) },
                        label = { Text("Nama Profil") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    GradientPrimaryButton(text = "Perbarui Profil", onClick = { onUpdateName(name) }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        item {
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = StatusError, contentColor = TextWhite),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("logout_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Logout & Tandai Perangkat OFFLINE")
            }
        }
    }
}

@Composable
private fun HelpCenterDetail() {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Cara Pairing 2 HP", style = MaterialTheme.typography.titleSmall, color = ElectricBlue)
                    Text(
                        "1. Masuk dengan akun Google yang sama di HP A dan HP B.\n" +
                            "2. Di HP A, buka Pairing QR → Buat QR Pairing.\n" +
                            "3. Di HP B, buka tab Pindai QR lalu scan QR atau ketik kode 6 karakter.\n" +
                            "4. Di HP A, ketuk Setujui pada permintaan yang masuk.\n" +
                            "5. Perangkat otomatis masuk Trusted Device Mode.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Catatan Privasi & Kompatibilitas", style = MaterialTheme.typography.titleSmall, color = CyberPurple)
                    Text(
                        "Aplikasi mematuhi indikator privasi kamera & mikrofon bawaan Android. Pada HP dengan penghemat baterai agresif (Xiaomi/OPPO/Vivo/Infinix), izinkan aplikasi berjalan tanpa pembatasan baterai agar Screen-Off Streaming tidak dihentikan sistem.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutDetail() {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdzkhaApertureLogo(size = 80.dp, animate = true)
                    Text("ADZKHA PRO REMOTE CAMERA", style = MaterialTheme.typography.headlineSmall, color = TextWhite)
                    Text("CONTROL YOUR CAMERA, ANYWHERE.", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                    Text("Versi 1.0 • Build Android 10–Terbaru", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(
                        "Dibangun dengan Kotlin, Jetpack Compose, CameraX, Foreground Service (camera|microphone), Firebase Auth, Cloud Firestore, dan konfigurasi WebRTC STUN/TURN.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}
