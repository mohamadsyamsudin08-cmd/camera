package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class DeviceRole(val label: String) {
    CAMERA("Camera Device"),
    CONTROLLER("Remote Controller"),
    HYBRID("Camera & Remote");

    companion object {
        fun fromRaw(raw: String?): DeviceRole =
            entries.firstOrNull { it.name == raw } ?: HYBRID
    }
}

enum class OnlineStatus(val label: String) {
    ONLINE("ONLINE"),
    OFFLINE("OFFLINE"),
    STREAMING("STREAMING");

    companion object {
        fun fromRaw(raw: String?): OnlineStatus =
            entries.firstOrNull { it.name == raw } ?: OFFLINE
    }
}

enum class CameraLens(val label: String) {
    BACK("Belakang"),
    FRONT("Depan");

    companion object {
        fun fromRaw(raw: String?): CameraLens =
            entries.firstOrNull { it.name == raw } ?: BACK
    }
}

enum class NetworkType(val label: String) {
    WIFI("Wi-Fi"),
    CELLULAR("Seluler"),
    ETHERNET("Ethernet"),
    NONE("Tidak Ada"),
    UNKNOWN("Tidak Diketahui");

    companion object {
        fun fromRaw(raw: String?): NetworkType =
            entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

enum class NetworkQuality(val label: String) {
    EXCELLENT("Sangat Baik"),
    GOOD("Baik"),
    FAIR("Cukup"),
    POOR("Lemah"),
    OFFLINE("Offline");

    companion object {
        fun fromRaw(raw: String?): NetworkQuality =
            entries.firstOrNull { it.name == raw } ?: OFFLINE
    }
}

enum class PairingStatus(val label: String) {
    ACTIVE("Menunggu Scan"),
    REQUESTED("Menunggu Persetujuan"),
    APPROVED("Disetujui"),
    REJECTED("Ditolak"),
    EXPIRED("Kedaluwarsa"),
    USED("Digunakan");

    companion object {
        fun fromRaw(raw: String?): PairingStatus =
            entries.firstOrNull { it.name == raw } ?: EXPIRED
    }
}

enum class TrustedStatus(val label: String) {
    ACTIVE("Aktif"),
    REVOKED("Dicabut"),
    EXPIRED("Kedaluwarsa");

    companion object {
        fun fromRaw(raw: String?): TrustedStatus =
            entries.firstOrNull { it.name == raw } ?: REVOKED
    }
}

enum class SessionStatus(val label: String) {
    REQUESTING("Meminta Izin"),
    CONNECTING("Menghubungkan"),
    LIVE("LIVE"),
    ENDED("Berakhir"),
    REJECTED("Ditolak"),
    ERROR("Error");

    companion object {
        fun fromRaw(raw: String?): SessionStatus =
            entries.firstOrNull { it.name == raw } ?: ENDED
    }
}

enum class TransportMode(val label: String) {
    WEBRTC_P2P("WebRTC P2P"),
    WEBRTC_TURN("WebRTC TURN"),
    RELAY_SNAPSHOT("Relay Snapshot"),
    NOT_CONFIGURED("NOT CONFIGURED");

    companion object {
        fun fromRaw(raw: String?): TransportMode =
            entries.firstOrNull { it.name == raw } ?: NOT_CONFIGURED
    }
}

enum class AudioQuality(val label: String, val bitrateLabel: String) {
    LOW("Hemat Data", "24 kbps"),
    MEDIUM("Seimbang", "48 kbps"),
    HIGH("Jernih HD", "96 kbps");

    companion object {
        fun fromRaw(raw: String?): AudioQuality =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class LatencyMode(val label: String) {
    LOW_LATENCY("Latensi Rendah"),
    BALANCED("Seimbang"),
    HIGH_QUALITY("Kualitas Tinggi");

    companion object {
        fun fromRaw(raw: String?): LatencyMode =
            entries.firstOrNull { it.name == raw } ?: LOW_LATENCY
    }
}

enum class NotificationCategory(val label: String) {
    PAIRING("Pairing"),
    CONNECTION("Koneksi"),
    STREAMING("Streaming"),
    CAMERA("Kamera"),
    MICROPHONE("Mikrofon"),
    NETWORK("Jaringan"),
    BATTERY("Baterai"),
    SECURITY("Keamanan");

    companion object {
        fun fromRaw(raw: String?): NotificationCategory =
            entries.firstOrNull { it.name == raw } ?: CONNECTION
    }
}

enum class Severity {
    INFO, WARNING, CRITICAL;

    companion object {
        fun fromRaw(raw: String?): Severity =
            entries.firstOrNull { it.name == raw } ?: INFO
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Pengguna Adzkha",
    val email: String = "",
    val photoUrl: String = "",
    val securityPinHash: String = "",
    val securityPinSalt: String = "",
    val pinEnabled: Boolean = false,
    val autoLockMinutes: Long = 5L,
    val turnServerUrl: String = "",
    val turnUsername: String = "",
    val signalingServerUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ManagedDevice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceName: String = "",
    val manufacturer: String = "",
    val model: String = "",
    val androidVersion: String = "",
    val role: String = DeviceRole.HYBRID.name,
    val onlineStatus: String = OnlineStatus.OFFLINE.name,
    val batteryPercent: Long = 0L,
    val charging: Boolean = false,
    val networkType: String = NetworkType.UNKNOWN.name,
    val networkQuality: String = NetworkQuality.OFFLINE.name,
    val cameraActive: Boolean = false,
    val activeLens: String = CameraLens.BACK.name,
    val micActive: Boolean = false,
    val micEnabled: Boolean = false,
    val screenOffEnabled: Boolean = true,
    val resolution: String = "720p",
    val targetFps: Long = 24L,
    val actualFps: Long = 0L,
    val bitrateKbps: Long = 1200L,
    val audioQuality: String = AudioQuality.MEDIUM.name,
    val latencyMode: String = LatencyMode.LOW_LATENCY.name,
    val adaptiveBitrate: Boolean = true,
    @ServerTimestamp val lastHeartbeatAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    /**
     * Honest online check: a device is only considered online if its last heartbeat
     * is recent (within 90 seconds) and its stored status is not OFFLINE.
     */
    fun effectiveOnlineStatus(nowMs: Long = System.currentTimeMillis()): OnlineStatus {
        val rawStatus = OnlineStatus.fromRaw(onlineStatus)
        if (rawStatus == OnlineStatus.OFFLINE) return OnlineStatus.OFFLINE
        val hbMs = lastHeartbeatAt?.toDate()?.time ?: return OnlineStatus.OFFLINE
        return if (nowMs - hbMs <= 90_000L) rawStatus else OnlineStatus.OFFLINE
    }
}

@Keep
@IgnoreExtraProperties
data class PairingCode(
    @DocumentId val id: String = "",
    val userId: String = "",
    val cameraDeviceId: String = "",
    val cameraDeviceName: String = "",
    val code: String = "",
    val tokenHash: String = "",
    val status: String = PairingStatus.ACTIVE.name,
    val requesterDeviceId: String = "",
    val requesterDeviceName: String = "",
    val expiresAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun expiredNow(nowMs: Long = System.currentTimeMillis()): Boolean =
        expiresAtEpochMs > 0L && nowMs > expiresAtEpochMs
}

@Keep
@IgnoreExtraProperties
data class TrustedDevice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val controllerDeviceId: String = "",
    val controllerDeviceName: String = "",
    val cameraDeviceId: String = "",
    val cameraDeviceName: String = "",
    val status: String = TrustedStatus.ACTIVE.name,
    val allowFrontCamera: Boolean = true,
    val allowBackCamera: Boolean = true,
    val allowMicrophone: Boolean = false,
    val accessScheduleStart: String = "00:00",
    val accessScheduleEnd: String = "23:59",
    val maxSessionMinutes: Long = 60L,
    val expiresAtEpochMs: Long = 0L,
    val lastUsedAtEpochMs: Long = 0L,
    val usageCount: Long = 0L,
    @ServerTimestamp val approvedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveActive(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (status != TrustedStatus.ACTIVE.name) return false
        if (expiresAtEpochMs > 0L && nowMs > expiresAtEpochMs) return false
        return true
    }
}

@Keep
@IgnoreExtraProperties
data class StreamSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val cameraDeviceId: String = "",
    val cameraDeviceName: String = "",
    val controllerDeviceId: String = "",
    val controllerDeviceName: String = "",
    val status: String = SessionStatus.ENDED.name,
    val transportMode: String = TransportMode.NOT_CONFIGURED.name,
    val requestedLens: String = CameraLens.BACK.name,
    val activeLens: String = CameraLens.BACK.name,
    val requestedQuality: String = "720p",
    val requestedFps: Long = 24L,
    val actualFps: Long = 0L,
    val bitrateKbps: Long = 0L,
    val micRequested: Boolean = false,
    val micAllowed: Boolean = false,
    val micMuted: Boolean = true,
    val emergencyStop: Boolean = false,
    val cameraBattery: Long = 0L,
    val networkQuality: String = NetworkQuality.OFFLINE.name,
    val sdpOffer: String = "",
    val sdpAnswer: String = "",
    val previewFrameBase64: String = "",
    val previewFrameSeq: Long = 0L,
    val durationSeconds: Long = 0L,
    val errorMessage: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IceCandidateDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val senderRole: String = "CAMERA",
    val sdpMid: String = "",
    val sdpMLineIndex: Long = 0L,
    val candidate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HistoryLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = "",
    val title: String = "",
    val detail: String = "",
    val deviceId: String = "",
    val deviceName: String = "",
    val severity: String = Severity.INFO.name,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = NotificationCategory.CONNECTION.name,
    val title: String = "",
    val message: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class LocalTelemetry(
    val deviceId: String = "",
    val deviceName: String = "",
    val manufacturer: String = "",
    val model: String = "",
    val androidVersion: String = "",
    val batteryPercent: Int = 0,
    val charging: Boolean = false,
    val networkType: NetworkType = NetworkType.UNKNOWN,
    val networkQuality: NetworkQuality = NetworkQuality.OFFLINE,
    val downstreamKbps: Int = 0,
    val upstreamKbps: Int = 0
)

data class CameraHardwareInfo(
    val hasBackCamera: Boolean = false,
    val hasFrontCamera: Boolean = false,
    val supportedResolutions: List<String> = listOf("360p", "480p", "720p"),
    val maxSupportedResolution: String = "720p",
    val sensorSummary: String = "Belum dipindai"
)
