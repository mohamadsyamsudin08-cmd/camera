package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.TrustedDevice
import com.example.data.model.TrustedStatus
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusOnlineBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TrustedDevicesScreen(
    trustedState: UiState<List<TrustedDevice>>,
    onOpenPairing: () -> Unit,
    onUpdatePermissions: (TrustedDevice, Boolean, Boolean, Boolean, String, String, Long) -> Unit,
    onRevoke: (TrustedDevice) -> Unit,
    onDelete: (TrustedDevice) -> Unit
) {
    val list = (trustedState as? UiState.Success)?.data.orEmpty()
    var editingTrust by remember { mutableStateOf<TrustedDevice?>(null) }
    val sdf = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Trusted Device Mode", style = MaterialTheme.typography.headlineLarge, color = TextWhite)
                Text(
                    "Menyederhanakan koneksi ulang perangkat yang sudah disetujui tanpa menghapus izin, jadwal, atau indikator privasi Android.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        if (list.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Shield,
                    title = "Belum Ada Perangkat Terpercaya",
                    subtitle = "Lakukan Pairing QR dan setujui permintaan dari pemilik HP kamera agar perangkat masuk daftar ini.",
                    actionLabel = "Buka Pairing QR",
                    onAction = onOpenPairing
                )
            }
        } else {
            items(list, key = { it.id }) { trust ->
                val isActive = trust.effectiveActive()
                GlassCard(
                    borderColor = if (isActive) StatusOnline.copy(alpha = 0.6f) else StatusError.copy(alpha = 0.4f)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(trust.controllerDeviceName, style = MaterialTheme.typography.titleMedium, color = TextWhite)
                                Text(
                                    "Akses ke: ${trust.cameraDeviceName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElectricBlue
                                )
                            }
                            StatusPill(
                                label = when {
                                    trust.status == TrustedStatus.REVOKED.name -> "DICABUT"
                                    isActive -> "AKTIF"
                                    else -> "KEDALUWARSA"
                                },
                                color = if (isActive) StatusOnline else StatusError,
                                backgroundColor = if (isActive) StatusOnlineBg else StatusErrorBg
                            )
                        }

                        Text(
                            "Device ID: ${trust.controllerDeviceId}\n" +
                                "Izin: Depan=${if (trust.allowFrontCamera) "Ya" else "Tidak"} • Belakang=${if (trust.allowBackCamera) "Ya" else "Tidak"} • Mic=${if (trust.allowMicrophone) "Ya" else "Tidak"}\n" +
                                "Jadwal: ${trust.accessScheduleStart}–${trust.accessScheduleEnd} • Maks ${trust.maxSessionMinutes} mnt/sesi • Digunakan ${trust.usageCount}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        if (trust.expiresAtEpochMs > 0L) {
                            Text(
                                "Berlaku hingga: ${sdf.format(Date(trust.expiresAtEpochMs))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusWarning
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (isActive) {
                                OutlinedButton(
                                    onClick = { editingTrust = trust },
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("edit_trust_${trust.id}"),
                                    border = BorderStroke(1.dp, ElectricBlue),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Atur Izin", color = ElectricBlue)
                                }
                                Button(
                                    onClick = { onRevoke(trust) },
                                    colors = ButtonDefaults.buttonColors(containerColor = StatusError, contentColor = TextWhite),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("revoke_trust_${trust.id}"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Cabut Izin")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onDelete(trust) },
                                    border = BorderStroke(1.dp, StatusError),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("Hapus Riwayat", color = StatusError)
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }

    editingTrust?.let { trust ->
        var allowFront by remember { mutableStateOf(trust.allowFrontCamera) }
        var allowBack by remember { mutableStateOf(trust.allowBackCamera) }
        var allowMic by remember { mutableStateOf(trust.allowMicrophone) }
        var start by remember { mutableStateOf(trust.accessScheduleStart) }
        var end by remember { mutableStateOf(trust.accessScheduleEnd) }
        var maxMin by remember { mutableStateOf(trust.maxSessionMinutes.toString()) }

        AlertDialog(
            onDismissRequest = { editingTrust = null },
            title = { Text("Hak Akses: ${trust.controllerDeviceName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Kamera Depan")
                        Switch(checked = allowFront, onCheckedChange = { allowFront = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Kamera Belakang")
                        Switch(checked = allowBack, onCheckedChange = { allowBack = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Mikrofon (Opsional)")
                        Switch(checked = allowMic, onCheckedChange = { allowMic = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = start,
                            onValueChange = { start = it.take(5) },
                            label = { Text("Mulai (HH:mm)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = end,
                            onValueChange = { end = it.take(5) },
                            label = { Text("Selesai (HH:mm)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = maxMin,
                        onValueChange = { maxMin = it.filter(Char::isDigit).take(3) },
                        label = { Text("Maks durasi sesi (menit)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val mins = (maxMin.toLongOrNull() ?: 60L).coerceIn(1L, 480L)
                    onUpdatePermissions(trust, allowFront, allowBack, allowMic, start, end, mins)
                    editingTrust = null
                }) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTrust = null }) { Text("Batal") }
            }
        )
    }
}
