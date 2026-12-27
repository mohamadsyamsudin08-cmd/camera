package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camera.CameraCapabilities
import com.example.data.local.DeviceIdentityManager
import com.example.data.model.AppNotification
import com.example.data.model.AudioQuality
import com.example.data.model.CameraHardwareInfo
import com.example.data.model.CameraLens
import com.example.data.model.DeviceRole
import com.example.data.model.HistoryLog
import com.example.data.model.LatencyMode
import com.example.data.model.LocalTelemetry
import com.example.data.model.ManagedDevice
import com.example.data.model.NotificationCategory
import com.example.data.model.OnlineStatus
import com.example.data.model.PairingCode
import com.example.data.model.PairingStatus
import com.example.data.model.SessionStatus
import com.example.data.model.Severity
import com.example.data.model.StreamSession
import com.example.data.model.TransportMode
import com.example.data.model.TrustedDevice
import com.example.data.model.TrustedStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.AdzkhaRepository
import com.example.data.security.SecurityUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ActiveQrState(
    val pairingDocId: String = "",
    val code: String = "",
    val tokenPlain: String = "",
    val qrPayload: String = "",
    val expiresAtEpochMs: Long = 0L
)

class AdzkhaViewModel(
    private val repository: AdzkhaRepository,
    private val identityManager: DeviceIdentityManager,
    val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String?,
    private val userPhotoUrl: String?,
    private val inspectHardware: () -> CameraHardwareInfo
) : ViewModel() {

    private fun <T> Flow<T>.asUiStateFlow(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Gagal memuat $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeProfile(currentUserId).asUiStateFlow("profil")

    val devicesState: StateFlow<UiState<List<ManagedDevice>>> =
        repository.observeDevices(currentUserId).asUiStateFlow("perangkat")

    val pairingCodesState: StateFlow<UiState<List<PairingCode>>> =
        repository.observePairingCodes(currentUserId).asUiStateFlow("kode pairing")

    val trustedDevicesState: StateFlow<UiState<List<TrustedDevice>>> =
        repository.observeTrustedDevices(currentUserId).asUiStateFlow("perangkat terpercaya")

    val sessionsState: StateFlow<UiState<List<StreamSession>>> =
        repository.observeStreamSessions(currentUserId).asUiStateFlow("sesi streaming")

    val historyState: StateFlow<UiState<List<HistoryLog>>> =
        repository.observeHistory(currentUserId).asUiStateFlow("riwayat")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId).asUiStateFlow("notifikasi")

    private val _localTelemetry = MutableStateFlow(LocalTelemetry())
    val localTelemetry: StateFlow<LocalTelemetry> = _localTelemetry.asStateFlow()

    private val _hardwareInfo = MutableStateFlow(
        CameraHardwareInfo(
            hasBackCamera = true,
            hasFrontCamera = true,
            supportedResolutions = listOf("360p", "480p", "720p"),
            maxSupportedResolution = "720p",
            sensorSummary = "Memindai sensor..."
        )
    )
    val hardwareInfo: StateFlow<CameraHardwareInfo> = _hardwareInfo.asStateFlow()

    private val _selectedLens = MutableStateFlow(CameraLens.BACK)
    val selectedLens: StateFlow<CameraLens> = _selectedLens.asStateFlow()

    private val _selectedResolution = MutableStateFlow("720p")
    val selectedResolution: StateFlow<String> = _selectedResolution.asStateFlow()

    private val _targetFps = MutableStateFlow(24L)
    val targetFps: StateFlow<Long> = _targetFps.asStateFlow()

    private val _micEnabled = MutableStateFlow(false)
    val micEnabled: StateFlow<Boolean> = _micEnabled.asStateFlow()

    private val _screenOffEnabled = MutableStateFlow(true)
    val screenOffEnabled: StateFlow<Boolean> = _screenOffEnabled.asStateFlow()

    private val _audioQuality = MutableStateFlow(AudioQuality.MEDIUM)
    val audioQuality: StateFlow<AudioQuality> = _audioQuality.asStateFlow()

    private val _latencyMode = MutableStateFlow(LatencyMode.LOW_LATENCY)
    val latencyMode: StateFlow<LatencyMode> = _latencyMode.asStateFlow()

    private val _adaptiveBitrate = MutableStateFlow(true)
    val adaptiveBitrate: StateFlow<Boolean> = _adaptiveBitrate.asStateFlow()

    private val _deviceRole = MutableStateFlow(DeviceRole.HYBRID)
    val deviceRole: StateFlow<DeviceRole> = _deviceRole.asStateFlow()

    private val _streamingActive = MutableStateFlow(false)
    val streamingActive: StateFlow<Boolean> = _streamingActive.asStateFlow()

    private val _activeCameraSessionId = MutableStateFlow<String?>(null)
    val activeCameraSessionId: StateFlow<String?> = _activeCameraSessionId.asStateFlow()

    private val _activeRemoteSessionId = MutableStateFlow<String?>(null)
    val activeRemoteSessionId: StateFlow<String?> = _activeRemoteSessionId.asStateFlow()

    private val _activeQr = MutableStateFlow<ActiveQrState?>(null)
    val activeQr: StateFlow<ActiveQrState?> = _activeQr.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _pinUnlocked = MutableStateFlow(true)
    val pinUnlocked: StateFlow<Boolean> = _pinUnlocked.asStateFlow()

    private var heartbeatJob: Job? = null
    private var frameSequence = 0L
    private var lastFrameUploadMs = 0L
    private var sessionStartMs = 0L

    init {
        initializeDeviceAndProfile()
        startHeartbeatLoop()
    }

    private fun initializeDeviceAndProfile() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val hw = try {
                inspectHardware()
            } catch (_: Exception) {
                _hardwareInfo.value
            }
            _hardwareInfo.value = hw
            _selectedLens.value = if (hw.hasBackCamera) CameraLens.BACK else CameraLens.FRONT
            _selectedResolution.value = if ("720p" in hw.supportedResolutions) "720p"
            else hw.supportedResolutions.lastOrNull() ?: "480p"

            _screenOffEnabled.value = identityManager.getScreenOffEnabled()
            val telemetry = identityManager.readTelemetry()
            _localTelemetry.value = telemetry

            repository.ensureUserProfile(userDisplayName, userEmail, userPhotoUrl)
            registerOrUpdateLocalDevice(telemetry, onlineStatus = OnlineStatus.ONLINE)
            repository.logHistory(
                eventType = "SIGN_IN",
                title = "Sesi perangkat aktif",
                detail = "${telemetry.deviceName} (${telemetry.model}) terhubung dengan Google Sign-In.",
                deviceId = telemetry.deviceId,
                deviceName = telemetry.deviceName,
                severity = Severity.INFO
            )
        }
    }

    private fun startHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = viewModelScope.launch {
            while (isActive) {
                delay(30_000L)
                val telemetry = identityManager.readTelemetry()
                val prevBattery = _localTelemetry.value.batteryPercent
                val prevNet = _localTelemetry.value.networkType
                _localTelemetry.value = telemetry

                val status = if (_streamingActive.value) OnlineStatus.STREAMING else OnlineStatus.ONLINE
                registerOrUpdateLocalDevice(telemetry, onlineStatus = status)

                if (prevNet != telemetry.networkType && prevNet != com.example.data.model.NetworkType.UNKNOWN) {
                    repository.addNotification(
                        NotificationCategory.NETWORK,
                        "Perubahan jaringan",
                        "${telemetry.deviceName}: beralih ke ${telemetry.networkType.label} (${telemetry.networkQuality.label})"
                    )
                }
                if (prevBattery > 15 && telemetry.batteryPercent in 1..15 && !telemetry.charging) {
                    repository.addNotification(
                        NotificationCategory.BATTERY,
                        "Baterai lemah (${telemetry.batteryPercent}%)",
                        "${telemetry.deviceName} membutuhkan pengisian daya."
                    )
                }
            }
        }
    }

    private suspend fun registerOrUpdateLocalDevice(
        telemetry: LocalTelemetry,
        onlineStatus: OnlineStatus
    ) {
        if (telemetry.deviceId.isBlank()) return
        val bitrate = CameraCapabilities.recommendedBitrateKbps(_selectedResolution.value, _targetFps.value)
        val device = ManagedDevice(
            id = telemetry.deviceId,
            userId = currentUserId,
            deviceName = telemetry.deviceName,
            manufacturer = telemetry.manufacturer,
            model = telemetry.model,
            androidVersion = telemetry.androidVersion,
            role = _deviceRole.value.name,
            onlineStatus = onlineStatus.name,
            batteryPercent = telemetry.batteryPercent.toLong(),
            charging = telemetry.charging,
            networkType = telemetry.networkType.name,
            networkQuality = telemetry.networkQuality.name,
            cameraActive = _streamingActive.value,
            activeLens = _selectedLens.value.name,
            micActive = _streamingActive.value && _micEnabled.value,
            micEnabled = _micEnabled.value,
            screenOffEnabled = _screenOffEnabled.value,
            resolution = _selectedResolution.value,
            targetFps = _targetFps.value,
            actualFps = if (_streamingActive.value) _targetFps.value.coerceAtMost(24L) else 0L,
            bitrateKbps = if (_streamingActive.value) bitrate else 0L,
            audioQuality = _audioQuality.value.name,
            latencyMode = _latencyMode.value.name,
            adaptiveBitrate = _adaptiveBitrate.value
        )
        repository.upsertDevice(device)
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    private fun showMessage(msg: String) {
        _feedbackMessage.value = msg
    }

    fun refreshTelemetry() {
        viewModelScope.launch {
            val t = identityManager.readTelemetry()
            _localTelemetry.value = t
            val status = if (_streamingActive.value) OnlineStatus.STREAMING else OnlineStatus.ONLINE
            registerOrUpdateLocalDevice(t, status)
            showMessage("Telemetri diperbarui")
        }
    }

    // --- Camera & Streaming Controls ---

    fun setCameraLens(lens: CameraLens) {
        val hw = _hardwareInfo.value
        if (lens == CameraLens.FRONT && !hw.hasFrontCamera) {
            showMessage("Perangkat ini tidak melaporkan kamera depan.")
            return
        }
        if (lens == CameraLens.BACK && !hw.hasBackCamera) {
            showMessage("Perangkat ini tidak melaporkan kamera belakang.")
            return
        }
        _selectedLens.value = lens
        viewModelScope.launch {
            val t = _localTelemetry.value
            if (t.deviceId.isNotBlank()) {
                repository.updateDeviceFields(t.deviceId, mapOf("activeLens" to lens.name))
            }
            _activeCameraSessionId.value?.let { sid ->
                repository.updateStreamSession(sid, mapOf("activeLens" to lens.name))
            }
            repository.logHistory(
                "LENS_SWITCHED",
                "Kamera diganti ke ${lens.label}",
                "Perangkat ${t.deviceName}",
                t.deviceId,
                t.deviceName
            )
        }
    }

    fun switchLens() {
        val next = if (_selectedLens.value == CameraLens.BACK) CameraLens.FRONT else CameraLens.BACK
        setCameraLens(next)
    }

    fun updateVideoSettings(
        resolution: String,
        fps: Long,
        latencyMode: LatencyMode,
        adaptiveBitrate: Boolean
    ) {
        val safeRes = if (resolution in _hardwareInfo.value.supportedResolutions) resolution
        else _hardwareInfo.value.supportedResolutions.lastOrNull() ?: "720p"
        val safeFps = if (fps in listOf(15L, 24L, 30L)) fps else 24L
        _selectedResolution.value = safeRes
        _targetFps.value = safeFps
        _latencyMode.value = latencyMode
        _adaptiveBitrate.value = adaptiveBitrate
        viewModelScope.launch {
            val t = identityManager.readTelemetry()
            _localTelemetry.value = t
            registerOrUpdateLocalDevice(
                t,
                if (_streamingActive.value) OnlineStatus.STREAMING else OnlineStatus.ONLINE
            )
            showMessage("Pengaturan video disimpan ($safeRes • ${safeFps} FPS)")
        }
    }

    fun updateAudioSettings(micEnabled: Boolean, quality: AudioQuality) {
        _micEnabled.value = micEnabled
        _audioQuality.value = quality
        viewModelScope.launch {
            val t = _localTelemetry.value
            if (t.deviceId.isNotBlank()) {
                repository.updateDeviceFields(
                    t.deviceId,
                    mapOf(
                        "micEnabled" to micEnabled,
                        "micActive" to (micEnabled && _streamingActive.value),
                        "audioQuality" to quality.name
                    )
                )
            }
            repository.addNotification(
                NotificationCategory.MICROPHONE,
                if (micEnabled) "Mikrofon diizinkan" else "Mikrofon dinonaktifkan",
                "Kualitas audio: ${quality.label} (${quality.bitrateLabel})"
            )
            showMessage("Pengaturan audio diperbarui")
        }
    }

    fun setScreenOffEnabled(enabled: Boolean) {
        _screenOffEnabled.value = enabled
        viewModelScope.launch {
            identityManager.setScreenOffEnabled(enabled)
            val t = _localTelemetry.value
            if (t.deviceId.isNotBlank()) {
                repository.updateDeviceFields(t.deviceId, mapOf("screenOffEnabled" to enabled))
            }
            showMessage(if (enabled) "Screen-Off Streaming diaktifkan" else "Screen-Off Streaming dimatikan")
        }
    }

    fun setDeviceRole(role: DeviceRole) {
        _deviceRole.value = role
        viewModelScope.launch {
            val t = _localTelemetry.value
            if (t.deviceId.isNotBlank()) {
                repository.updateDeviceFields(t.deviceId, mapOf("role" to role.name))
            }
            showMessage("Mode perangkat: ${role.label}")
        }
    }

    fun startCameraStreamingSession(micPermissionGranted: Boolean) {
        if (_streamingActive.value) return
        viewModelScope.launch {
            val t = identityManager.readTelemetry()
            _localTelemetry.value = t
            val profile = (profileState.value as? UiState.Success)?.data
            val transport = when {
                profile != null && profile.turnServerUrl.isNotBlank() -> TransportMode.WEBRTC_TURN
                profile != null && profile.signalingServerUrl.isNotBlank() -> TransportMode.WEBRTC_P2P
                else -> TransportMode.RELAY_SNAPSHOT
            }
            val allowMic = _micEnabled.value && micPermissionGranted
            val sessionRes = repository.createStreamSession(
                cameraDeviceId = t.deviceId,
                cameraDeviceName = t.deviceName,
                controllerDeviceId = t.deviceId,
                controllerDeviceName = "Siap Menerima Remote",
                status = SessionStatus.LIVE,
                transportMode = transport,
                lens = _selectedLens.value,
                quality = _selectedResolution.value,
                fps = _targetFps.value,
                micRequested = allowMic,
                micAllowed = allowMic,
                batteryPercent = t.batteryPercent.toLong(),
                networkQuality = t.networkQuality.name
            )
            sessionRes.onSuccess { sessionId ->
                _activeCameraSessionId.value = sessionId
                _streamingActive.value = true
                frameSequence = 0L
                sessionStartMs = System.currentTimeMillis()
                registerOrUpdateLocalDevice(t, OnlineStatus.STREAMING)
                repository.logHistory(
                    "SESSION_STARTED",
                    "Streaming kamera dimulai",
                    "${t.deviceName} • ${_selectedResolution.value} ${_targetFps.value}FPS • ${transport.label}",
                    t.deviceId,
                    t.deviceName
                )
                repository.addNotification(
                    NotificationCategory.STREAMING,
                    "Streaming dimulai",
                    "${t.deviceName} aktif menggunakan kamera ${_selectedLens.value.label}."
                )
                showMessage("Streaming aktif (${transport.label})")
            }.onFailure {
                showMessage("Gagal memulai sesi: ${it.localizedMessage ?: "error"}")
            }
        }
    }

    fun uploadLivePreviewFrame(base64: String, estimatedFps: Long) {
        val sid = _activeCameraSessionId.value ?: return
        if (!_streamingActive.value) return
        val now = System.currentTimeMillis()
        if (now - lastFrameUploadMs < 950L) return // Throttle safely under Firestore write limits
        lastFrameUploadMs = now
        frameSequence += 1L
        val durationSec = ((now - sessionStartMs) / 1000L).coerceAtLeast(0L)
        val t = _localTelemetry.value
        val bitrate = CameraCapabilities.recommendedBitrateKbps(_selectedResolution.value, _targetFps.value)

        viewModelScope.launch {
            repository.updateStreamSession(
                sid,
                mapOf(
                    "previewFrameBase64" to base64,
                    "previewFrameSeq" to frameSequence,
                    "actualFps" to estimatedFps.coerceIn(0L, 60L),
                    "bitrateKbps" to bitrate.coerceIn(0L, 20000L),
                    "cameraBattery" to t.batteryPercent.toLong().coerceIn(0L, 100L),
                    "networkQuality" to t.networkQuality.name,
                    "durationSeconds" to durationSec
                )
            )
        }
    }

    fun stopCameraStreaming(emergency: Boolean = false) {
        val sid = _activeCameraSessionId.value
        _streamingActive.value = false
        _activeCameraSessionId.value = null
        viewModelScope.launch {
            val t = identityManager.readTelemetry()
            _localTelemetry.value = t
            if (sid != null) {
                repository.updateStreamSession(
                    sid,
                    mapOf(
                        "status" to SessionStatus.ENDED.name,
                        "emergencyStop" to emergency,
                        "actualFps" to 0L,
                        "bitrateKbps" to 0L
                    )
                )
            }
            registerOrUpdateLocalDevice(t, OnlineStatus.ONLINE)
            repository.logHistory(
                eventType = if (emergency) "EMERGENCY_STOP" else "SESSION_ENDED",
                title = if (emergency) "STOP CAMERA darurat diaktifkan" else "Streaming kamera dihentikan",
                detail = "Perangkat ${t.deviceName} berhenti mengirim stream.",
                deviceId = t.deviceId,
                deviceName = t.deviceName,
                severity = if (emergency) Severity.CRITICAL else Severity.INFO
            )
            repository.addNotification(
                if (emergency) NotificationCategory.SECURITY else NotificationCategory.STREAMING,
                if (emergency) "STOP CAMERA Darurat" else "Streaming dihentikan",
                "${t.deviceName} tidak lagi menyiarkan kamera."
            )
            showMessage(if (emergency) "STOP CAMERA dijalankan" else "Streaming dihentikan")
        }
    }

    // --- Remote Controller Actions ---

    fun connectToRemoteCamera(device: ManagedDevice) {
        viewModelScope.launch {
            val t = _localTelemetry.value
            val trustedList = (trustedDevicesState.value as? UiState.Success)?.data.orEmpty()
            val trust = trustedList.firstOrNull {
                it.cameraDeviceId == device.id && it.effectiveActive()
            }
            if (trust != null && !SecurityUtils.isWithinSchedule(trust.accessScheduleStart, trust.accessScheduleEnd)) {
                showMessage("Di luar jadwal akses Trusted Device (${trust.accessScheduleStart}-${trust.accessScheduleEnd}).")
                return@launch
            }
            val existingSession = (sessionsState.value as? UiState.Success)?.data.orEmpty()
                .firstOrNull { it.cameraDeviceId == device.id && it.status == SessionStatus.LIVE.name }
            if (existingSession != null) {
                _activeRemoteSessionId.value = existingSession.id
                if (trust != null) {
                    repository.updateTrustedDevice(
                        trust.id,
                        mapOf(
                            "lastUsedAtEpochMs" to System.currentTimeMillis(),
                            "usageCount" to (trust.usageCount + 1L)
                        )
                    )
                }
                showMessage("Terhubung ke sesi aktif ${device.deviceName}")
                return@launch
            }

            if (device.effectiveOnlineStatus() == OnlineStatus.OFFLINE) {
                showMessage("${device.deviceName} sedang OFFLINE. Nyalakan Camera Device terlebih dahulu.")
                return@launch
            }

            val profile = (profileState.value as? UiState.Success)?.data
            val transport = when {
                profile != null && profile.turnServerUrl.isNotBlank() -> TransportMode.WEBRTC_TURN
                profile != null && profile.signalingServerUrl.isNotBlank() -> TransportMode.WEBRTC_P2P
                else -> TransportMode.RELAY_SNAPSHOT
            }
            val res = repository.createStreamSession(
                cameraDeviceId = device.id,
                cameraDeviceName = device.deviceName,
                controllerDeviceId = t.deviceId.ifBlank { "controller" },
                controllerDeviceName = t.deviceName.ifBlank { "Remote Controller" },
                status = SessionStatus.REQUESTING,
                transportMode = transport,
                lens = CameraLens.fromRaw(device.activeLens),
                quality = device.resolution,
                fps = device.targetFps,
                micRequested = false,
                micAllowed = trust?.allowMicrophone == true,
                batteryPercent = device.batteryPercent,
                networkQuality = device.networkQuality
            )
            res.onSuccess { sid ->
                _activeRemoteSessionId.value = sid
                repository.addNotification(
                    NotificationCategory.CONNECTION,
                    "Permintaan koneksi remote",
                    "${t.deviceName} meminta akses live ke ${device.deviceName}."
                )
                showMessage("Permintaan dikirim ke ${device.deviceName}")
            }.onFailure {
                showMessage("Gagal meminta koneksi: ${it.localizedMessage ?: "error"}")
            }
        }
    }

    fun selectRemoteSession(sessionId: String?) {
        _activeRemoteSessionId.value = sessionId
    }

    fun sendRemoteCommand(sessionId: String, updates: Map<String, Any>, label: String) {
        viewModelScope.launch {
            repository.updateStreamSession(sessionId, updates)
                .onSuccess { showMessage(label) }
                .onFailure { showMessage("Gagal mengirim perintah: ${it.localizedMessage ?: "error"}") }
        }
    }

    fun endRemoteSession(sessionId: String) {
        viewModelScope.launch {
            repository.updateStreamSession(
                sessionId,
                mapOf(
                    "status" to SessionStatus.ENDED.name,
                    "actualFps" to 0L,
                    "bitrateKbps" to 0L
                )
            )
            _activeRemoteSessionId.value = null
            showMessage("Sesi remote ditutup")
        }
    }

    // --- QR Pairing Workflow ---

    fun generatePairingCode(expiryMinutes: Int = 5) {
        viewModelScope.launch {
            val t = identityManager.readTelemetry()
            _localTelemetry.value = t
            val code = SecurityUtils.generatePairingCode(6)
            val token = SecurityUtils.generateOneTimeToken()
            val salt = SecurityUtils.generateSaltHex(8)
            val tokenHash = SecurityUtils.hashWithSalt(token, salt)
            val expiresAt = System.currentTimeMillis() + expiryMinutes * 60_000L

            repository.createPairingCode(
                cameraDeviceId = t.deviceId,
                cameraDeviceName = t.deviceName,
                code = code,
                tokenHash = tokenHash,
                expiresAtEpochMs = expiresAt
            ).onSuccess { docId ->
                val qrPayload = SecurityUtils.buildQrPayload(
                    userId = currentUserId,
                    cameraDeviceId = t.deviceId,
                    code = code,
                    token = token,
                    expiresAtEpochMs = expiresAt
                )
                _activeQr.value = ActiveQrState(
                    pairingDocId = docId,
                    code = code,
                    tokenPlain = token,
                    qrPayload = qrPayload,
                    expiresAtEpochMs = expiresAt
                )
                repository.logHistory(
                    "PAIRING_CREATED",
                    "Kode QR Pairing dibuat",
                    "Kode $code berlaku $expiryMinutes menit.",
                    t.deviceId,
                    t.deviceName
                )
                showMessage("QR Pairing baru dibuat: $code")
            }.onFailure {
                showMessage("Gagal membuat kode pairing: ${it.localizedMessage ?: "error"}")
            }
        }
    }

    fun requestPairingByCode(rawInput: String) {
        viewModelScope.launch {
            val parsed = SecurityUtils.parseQrPayload(rawInput)
            val targetCode = parsed?.code ?: rawInput.trim().uppercase()
            if (targetCode.length < 6) {
                showMessage("Kode pairing tidak valid (minimal 6 karakter).")
                return@launch
            }
            if (parsed != null && System.currentTimeMillis() > parsed.expiresAtEpochMs) {
                showMessage("QR Code sudah kedaluwarsa. Buat kode baru di HP Kamera.")
                return@launch
            }
            val list = (pairingCodesState.value as? UiState.Success)?.data.orEmpty()
            val match = list.firstOrNull {
                it.code.equals(targetCode, ignoreCase = true) && it.status == PairingStatus.ACTIVE.name
            }
            if (match == null) {
                showMessage("Kode $targetCode tidak ditemukan atau sudah dipakai.")
                return@launch
            }
            if (match.expiredNow()) {
                repository.updatePairingStatus(match.id, PairingStatus.EXPIRED)
                showMessage("Kode $targetCode sudah kedaluwarsa.")
                return@launch
            }
            val t = _localTelemetry.value
            repository.updatePairingStatus(
                codeId = match.id,
                status = PairingStatus.REQUESTED,
                requesterDeviceId = t.deviceId,
                requesterDeviceName = t.deviceName
            ).onSuccess {
                repository.addNotification(
                    NotificationCategory.PAIRING,
                    "Permintaan pairing masuk",
                    "${t.deviceName} meminta pairing ke ${match.cameraDeviceName} (${match.code})."
                )
                showMessage("Permintaan dikirim! Menunggu persetujuan pemilik HP kamera.")
            }
        }
    }

    fun approvePairingRequest(pairing: PairingCode, allowMic: Boolean = false) {
        viewModelScope.launch {
            repository.updatePairingStatus(pairing.id, PairingStatus.APPROVED)
                .onSuccess {
                    val controllerId = pairing.requesterDeviceId.ifBlank { "remote_${pairing.code}" }
                    val controllerName = pairing.requesterDeviceName.ifBlank { "Remote Controller" }
                    val expiresAt = System.currentTimeMillis() + 30L * 24L * 3600L * 1000L
                    repository.createTrustedDevice(
                        controllerDeviceId = controllerId,
                        controllerDeviceName = controllerName,
                        cameraDeviceId = pairing.cameraDeviceId,
                        cameraDeviceName = pairing.cameraDeviceName,
                        allowFront = true,
                        allowBack = true,
                        allowMic = allowMic,
                        scheduleStart = "00:00",
                        scheduleEnd = "23:59",
                        maxSessionMinutes = 60L,
                        expiresAtEpochMs = expiresAt
                    )
                    repository.logHistory(
                        "PAIRING_APPROVED",
                        "Pairing disetujui",
                        "$controllerName ditambahkan ke Trusted Device Mode.",
                        pairing.cameraDeviceId,
                        pairing.cameraDeviceName
                    )
                    repository.addNotification(
                        NotificationCategory.PAIRING,
                        "Perangkat terpercaya ditambahkan",
                        "$controllerName kini terdaftar di Trusted Device Mode."
                    )
                    showMessage("Pairing disetujui & masuk Trusted Device")
                }
        }
    }

    fun rejectPairingRequest(pairing: PairingCode) {
        viewModelScope.launch {
            repository.updatePairingStatus(pairing.id, PairingStatus.REJECTED)
                .onSuccess {
                    repository.logHistory(
                        "PAIRING_REJECTED",
                        "Pairing ditolak",
                        "Permintaan kode ${pairing.code} ditolak pemilik.",
                        pairing.cameraDeviceId,
                        pairing.cameraDeviceName,
                        Severity.WARNING
                    )
                    showMessage("Permintaan pairing ditolak")
                }
        }
    }

    // --- Trusted Device Mode ---

    fun updateTrustedPermissions(
        trust: TrustedDevice,
        allowFront: Boolean,
        allowBack: Boolean,
        allowMic: Boolean,
        scheduleStart: String,
        scheduleEnd: String,
        maxSessionMinutes: Long
    ) {
        viewModelScope.launch {
            repository.updateTrustedDevice(
                trust.id,
                mapOf(
                    "allowFrontCamera" to allowFront,
                    "allowBackCamera" to allowBack,
                    "allowMicrophone" to allowMic,
                    "accessScheduleStart" to scheduleStart.ifBlank { "00:00" }.take(5),
                    "accessScheduleEnd" to scheduleEnd.ifBlank { "23:59" }.take(5),
                    "maxSessionMinutes" to maxSessionMinutes.coerceIn(1L, 480L)
                )
            ).onSuccess {
                repository.logHistory(
                    "PERMISSION_CHANGED",
                    "Hak akses Trusted Device diubah",
                    "${trust.controllerDeviceName}: depan=$allowFront, belakang=$allowBack, mic=$allowMic",
                    trust.cameraDeviceId,
                    trust.cameraDeviceName
                )
                showMessage("Hak akses ${trust.controllerDeviceName} diperbarui")
            }
        }
    }

    fun revokeTrustedDevice(trust: TrustedDevice) {
        viewModelScope.launch {
            repository.revokeTrustedDevice(trust.id)
                .onSuccess {
                    repository.logHistory(
                        "TRUSTED_REVOKED",
                        "Akses Trusted Device dicabut",
                        "${trust.controllerDeviceName} tidak lagi dipercaya.",
                        trust.cameraDeviceId,
                        trust.cameraDeviceName,
                        Severity.WARNING
                    )
                    repository.addNotification(
                        NotificationCategory.SECURITY,
                        "Akses perangkat dicabut",
                        "${trust.controllerDeviceName} telah dicabut dari Trusted Device."
                    )
                    showMessage("Akses ${trust.controllerDeviceName} dicabut")
                }
        }
    }

    fun deleteTrustedDevice(trust: TrustedDevice) {
        viewModelScope.launch {
            repository.deleteTrustedDevice(trust.id)
                .onSuccess { showMessage("Entri perangkat dihapus") }
        }
    }

    // --- Profile, Device, Security & Notifications ---

    fun renameLocalDevice(newName: String) {
        val clean = newName.trim().take(80)
        if (clean.length < 2) {
            showMessage("Nama perangkat minimal 2 karakter.")
            return
        }
        viewModelScope.launch {
            identityManager.setDeviceName(clean)
            val t = identityManager.readTelemetry()
            _localTelemetry.value = t
            registerOrUpdateLocalDevice(
                t,
                if (_streamingActive.value) OnlineStatus.STREAMING else OnlineStatus.ONLINE
            )
            showMessage("Nama perangkat diubah menjadi $clean")
        }
    }

    fun deleteManagedDevice(device: ManagedDevice) {
        viewModelScope.launch {
            repository.deleteDevice(device.id)
                .onSuccess { showMessage("${device.deviceName} dihapus dari daftar") }
        }
    }

    fun updateProfileName(name: String) {
        val clean = name.trim().take(80)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.updateProfile(clean)
                .onSuccess { showMessage("Profil diperbarui") }
        }
    }

    fun saveSecurityPin(pin: String, enabled: Boolean, autoLockMinutes: Long) {
        if (enabled && (pin.length !in 4..8 || !pin.all { it.isDigit() })) {
            showMessage("PIN keamanan harus berupa 4–8 digit angka.")
            return
        }
        viewModelScope.launch {
            val salt = if (enabled) SecurityUtils.generateSaltHex(16) else ""
            val hash = if (enabled) SecurityUtils.hashWithSalt(pin, salt) else ""
            repository.updatePinConfig(enabled, hash, salt, autoLockMinutes)
                .onSuccess {
                    val t = _localTelemetry.value
                    repository.logHistory(
                        "PIN_UPDATED",
                        if (enabled) "PIN keamanan diaktifkan" else "PIN keamanan dinonaktifkan",
                        "Auto-lock: $autoLockMinutes menit",
                        t.deviceId,
                        t.deviceName
                    )
                    showMessage(if (enabled) "PIN keamanan tersimpan (SHA-256 salted)" else "PIN dinonaktifkan")
                }
        }
    }

    fun verifyPin(enteredPin: String, profile: UserProfile): Boolean {
        if (!profile.pinEnabled || profile.securityPinHash.isBlank()) {
            _pinUnlocked.value = true
            return true
        }
        val computed = SecurityUtils.hashWithSalt(enteredPin, profile.securityPinSalt)
        val ok = SecurityUtils.constantTimeEquals(computed, profile.securityPinHash)
        if (ok) _pinUnlocked.value = true
        return ok
    }

    fun lockWithPin() {
        _pinUnlocked.value = false
    }

    fun saveServerConfig(turnUrl: String, turnUsername: String, signalingUrl: String) {
        if (turnUrl.isNotBlank() && !turnUrl.startsWith("turn:") && !turnUrl.startsWith("turns:") && !turnUrl.startsWith("stun:")) {
            showMessage("URL STUN/TURN harus diawali stun:, turn:, atau turns:")
            return
        }
        if (signalingUrl.isNotBlank() && !signalingUrl.startsWith("wss://") && !signalingUrl.startsWith("https://")) {
            showMessage("URL Signaling wajib terenkripsi (wss:// atau https://)")
            return
        }
        viewModelScope.launch {
            repository.updateServerConfig(turnUrl, turnUsername, signalingUrl)
                .onSuccess { showMessage("Konfigurasi WebRTC/TURN disimpan") }
        }
    }

    fun markNotificationRead(item: AppNotification) {
        viewModelScope.launch {
            repository.markNotificationRead(item.id)
        }
    }

    fun deleteNotification(item: AppNotification) {
        viewModelScope.launch {
            repository.deleteNotification(item.id)
        }
    }

    suspend fun prepareSignOut() {
        val t = _localTelemetry.value
        if (t.deviceId.isNotBlank()) {
            repository.markDeviceOffline(t.deviceId)
            repository.logHistory(
                "SIGN_OUT",
                "Logout akun",
                "${t.deviceName} keluar dan ditandai OFFLINE.",
                t.deviceId,
                t.deviceName
            )
        }
        heartbeatJob?.cancel()
    }

    override fun onCleared() {
        heartbeatJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val TAG = "AdzkhaVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
