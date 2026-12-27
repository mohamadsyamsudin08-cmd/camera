package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.CameraLens
import com.example.data.model.HistoryLog
import com.example.data.model.IceCandidateDoc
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
import com.example.data.model.UserProfile
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.security.SecurityUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AdzkhaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.logAndRethrow(uid: String, operation: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val ex = firestoreError ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(ex, operation, path)
            }
            throw error
        }

    // --- Real-time Streams ---

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(uid, OperationType.GET, path)
        )
    }

    fun observeDevices(uid: String): Flow<List<ManagedDevice>> = flow {
        val path = "users/$uid/devices"
        emitAll(
            userDoc(uid).collection("devices")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ManagedDevice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastHeartbeatAt?.seconds ?: 0L }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observePairingCodes(uid: String): Flow<List<PairingCode>> = flow {
        val path = "users/$uid/pairingCodes"
        emitAll(
            userDoc(uid).collection("pairingCodes")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PairingCode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeTrustedDevices(uid: String): Flow<List<TrustedDevice>> = flow {
        val path = "users/$uid/trustedDevices"
        emitAll(
            userDoc(uid).collection("trustedDevices")
                .snapshots()
                .map { snap ->
                    snap.toObjects(TrustedDevice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.approvedAt?.seconds ?: 0L }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeStreamSessions(uid: String): Flow<List<StreamSession>> = flow {
        val path = "users/$uid/streamSessions"
        emitAll(
            userDoc(uid).collection("streamSessions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(StreamSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                        .take(30)
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeHistory(uid: String): Flow<List<HistoryLog>> = flow {
        val path = "users/$uid/history"
        emitAll(
            userDoc(uid).collection("history")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(HistoryLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeNotifications(uid: String): Flow<List<AppNotification>> = flow {
        val path = "users/$uid/notifications"
        emitAll(
            userDoc(uid).collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(80)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeIceCandidates(uid: String, sessionId: String): Flow<List<IceCandidateDoc>> = flow {
        val path = "users/$uid/streamSessions/$sessionId/candidates"
        emitAll(
            userDoc(uid).collection("streamSessions").document(sessionId)
                .collection("candidates")
                .snapshots()
                .map { snap ->
                    snap.toObjects(IceCandidateDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    // --- Profile & Security Config ---

    suspend fun ensureUserProfile(displayName: String, email: String?, photoUrl: String?): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.trim().ifBlank { "Pengguna Adzkha" }.take(80),
                    "email" to (email?.take(120) ?: ""),
                    "photoUrl" to (photoUrl?.take(500) ?: ""),
                    "pinEnabled" to false,
                    "autoLockMinutes" to 5L,
                    "turnServerUrl" to "",
                    "turnUsername" to "",
                    "signalingServerUrl" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(displayName: String): Result<Unit> =
        safeUpdate(
            "users/${auth.currentUser?.uid ?: "unauth"}",
            { uid -> userDoc(uid) },
            mapOf(
                "displayName" to displayName.trim().ifBlank { "Pengguna Adzkha" }.take(80),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

    suspend fun updatePinConfig(enabled: Boolean, pinHash: String, pinSalt: String, autoLockMinutes: Long): Result<Unit> =
        safeUpdate(
            "users/${auth.currentUser?.uid ?: "unauth"}",
            { uid -> userDoc(uid) },
            mapOf(
                "pinEnabled" to enabled,
                "securityPinHash" to pinHash.take(128),
                "securityPinSalt" to pinSalt.take(64),
                "autoLockMinutes" to autoLockMinutes.coerceIn(0L, 1440L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

    suspend fun updateServerConfig(turnUrl: String, turnUsername: String, signalingUrl: String): Result<Unit> =
        safeUpdate(
            "users/${auth.currentUser?.uid ?: "unauth"}",
            { uid -> userDoc(uid) },
            mapOf(
                "turnServerUrl" to turnUrl.trim().take(256),
                "turnUsername" to turnUsername.trim().take(128),
                "signalingServerUrl" to signalingUrl.trim().take(256),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

    // --- Managed Device Registry & Heartbeat ---

    suspend fun upsertDevice(device: ManagedDevice): Result<Unit> {
        var path = "users/unknown/devices"
        return try {
            val uid = requireUserId()
            val cleanId = SecurityUtils.sanitizeFirestoreId(device.id)
            val ref = userDoc(uid).collection("devices").document(cleanId)
            path = ref.path
            val existing = ref.get().await()
            val safeTargetFps = if (device.targetFps in listOf(15L, 24L, 30L)) device.targetFps else 24L
            val safeResolution = if (device.resolution in listOf("360p", "480p", "720p", "1080p")) device.resolution else "720p"
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "deviceName" to device.deviceName.trim().ifBlank { "Android Device" }.take(80),
                    "manufacturer" to device.manufacturer.trim().ifBlank { "Android" }.take(60),
                    "model" to device.model.trim().ifBlank { "Device" }.take(80),
                    "androidVersion" to device.androidVersion.trim().ifBlank { "Unknown" }.take(30),
                    "role" to device.role,
                    "onlineStatus" to device.onlineStatus,
                    "batteryPercent" to device.batteryPercent.coerceIn(0L, 100L),
                    "charging" to device.charging,
                    "networkType" to device.networkType,
                    "networkQuality" to device.networkQuality,
                    "cameraActive" to device.cameraActive,
                    "activeLens" to device.activeLens,
                    "micActive" to device.micActive,
                    "micEnabled" to device.micEnabled,
                    "screenOffEnabled" to device.screenOffEnabled,
                    "resolution" to safeResolution,
                    "targetFps" to safeTargetFps,
                    "actualFps" to device.actualFps.coerceIn(0L, 60L),
                    "bitrateKbps" to device.bitrateKbps.coerceIn(0L, 20000L),
                    "audioQuality" to device.audioQuality,
                    "latencyMode" to device.latencyMode,
                    "adaptiveBitrate" to device.adaptiveBitrate,
                    "lastHeartbeatAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else {
                val updates = mapOf(
                    "deviceName" to device.deviceName.trim().ifBlank { "Android Device" }.take(80),
                    "manufacturer" to device.manufacturer.trim().ifBlank { "Android" }.take(60),
                    "model" to device.model.trim().ifBlank { "Device" }.take(80),
                    "androidVersion" to device.androidVersion.trim().ifBlank { "Unknown" }.take(30),
                    "role" to device.role,
                    "onlineStatus" to device.onlineStatus,
                    "batteryPercent" to device.batteryPercent.coerceIn(0L, 100L),
                    "charging" to device.charging,
                    "networkType" to device.networkType,
                    "networkQuality" to device.networkQuality,
                    "cameraActive" to device.cameraActive,
                    "activeLens" to device.activeLens,
                    "micActive" to device.micActive,
                    "micEnabled" to device.micEnabled,
                    "screenOffEnabled" to device.screenOffEnabled,
                    "resolution" to safeResolution,
                    "targetFps" to safeTargetFps,
                    "actualFps" to device.actualFps.coerceIn(0L, 60L),
                    "bitrateKbps" to device.bitrateKbps.coerceIn(0L, 20000L),
                    "audioQuality" to device.audioQuality,
                    "latencyMode" to device.latencyMode,
                    "adaptiveBitrate" to device.adaptiveBitrate,
                    "lastHeartbeatAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markDeviceOffline(deviceId: String): Result<Unit> =
        safeUpdate(
            "users/${auth.currentUser?.uid ?: "unauth"}/devices/$deviceId",
            { uid -> userDoc(uid).collection("devices").document(SecurityUtils.sanitizeFirestoreId(deviceId)) },
            mapOf(
                "onlineStatus" to OnlineStatus.OFFLINE.name,
                "cameraActive" to false,
                "micActive" to false,
                "actualFps" to 0L,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

    suspend fun updateDeviceFields(deviceId: String, updates: Map<String, Any>): Result<Unit> {
        val merged = updates.toMutableMap()
        merged["updatedAt"] = FieldValue.serverTimestamp()
        return safeUpdate(
            "users/${auth.currentUser?.uid ?: "unauth"}/devices/$deviceId",
            { uid -> userDoc(uid).collection("devices").document(SecurityUtils.sanitizeFirestoreId(deviceId)) },
            merged
        )
    }

    suspend fun deleteDevice(deviceId: String): Result<Unit> =
        safeDelete("devices", deviceId)

    // --- QR Pairing Codes ---

    suspend fun createPairingCode(
        cameraDeviceId: String,
        cameraDeviceName: String,
        code: String,
        tokenHash: String,
        expiresAtEpochMs: Long
    ): Result<String> {
        var path = "users/unknown/pairingCodes"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("pairingCodes").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "cameraDeviceId" to SecurityUtils.sanitizeFirestoreId(cameraDeviceId),
                "cameraDeviceName" to cameraDeviceName.trim().ifBlank { "Camera" }.take(80),
                "code" to code.trim().uppercase().take(12),
                "tokenHash" to tokenHash.take(128),
                "status" to PairingStatus.ACTIVE.name,
                "expiresAtEpochMs" to expiresAtEpochMs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePairingStatus(
        codeId: String,
        status: PairingStatus,
        requesterDeviceId: String? = null,
        requesterDeviceName: String? = null
    ): Result<Unit> {
        val map = mutableMapOf<String, Any>(
            "status" to status.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!requesterDeviceId.isNullOrBlank()) {
            map["requesterDeviceId"] = SecurityUtils.sanitizeFirestoreId(requesterDeviceId)
        }
        if (!requesterDeviceName.isNullOrBlank()) {
            map["requesterDeviceName"] = requesterDeviceName.trim().take(80)
        }
        return safeUpdate(
            "users/${auth.currentUser?.uid ?: "unauth"}/pairingCodes/$codeId",
            { uid -> userDoc(uid).collection("pairingCodes").document(codeId) },
            map
        )
    }

    // --- Trusted Devices ---

    suspend fun createTrustedDevice(
        controllerDeviceId: String,
        controllerDeviceName: String,
        cameraDeviceId: String,
        cameraDeviceName: String,
        allowFront: Boolean,
        allowBack: Boolean,
        allowMic: Boolean,
        scheduleStart: String,
        scheduleEnd: String,
        maxSessionMinutes: Long,
        expiresAtEpochMs: Long
    ): Result<String> {
        var path = "users/unknown/trustedDevices"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("trustedDevices").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "controllerDeviceId" to SecurityUtils.sanitizeFirestoreId(controllerDeviceId),
                "controllerDeviceName" to controllerDeviceName.trim().ifBlank { "Controller" }.take(80),
                "cameraDeviceId" to SecurityUtils.sanitizeFirestoreId(cameraDeviceId),
                "cameraDeviceName" to cameraDeviceName.trim().ifBlank { "Camera" }.take(80),
                "status" to TrustedStatus.ACTIVE.name,
                "allowFrontCamera" to allowFront,
                "allowBackCamera" to allowBack,
                "allowMicrophone" to allowMic,
                "accessScheduleStart" to scheduleStart.take(10),
                "accessScheduleEnd" to scheduleEnd.take(10),
                "maxSessionMinutes" to maxSessionMinutes.coerceIn(1L, 480L),
                "expiresAtEpochMs" to expiresAtEpochMs,
                "lastUsedAtEpochMs" to System.currentTimeMillis(),
                "usageCount" to 1L,
                "approvedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTrustedDevice(trustId: String, updates: Map<String, Any>): Result<Unit> {
        val merged = updates.toMutableMap()
        merged["updatedAt"] = FieldValue.serverTimestamp()
        return safeUpdate(
            "users/${auth.currentUser?.uid ?: "unauth"}/trustedDevices/$trustId",
            { uid -> userDoc(uid).collection("trustedDevices").document(trustId) },
            merged
        )
    }

    suspend fun revokeTrustedDevice(trustId: String): Result<Unit> =
        updateTrustedDevice(trustId, mapOf("status" to TrustedStatus.REVOKED.name))

    suspend fun deleteTrustedDevice(trustId: String): Result<Unit> =
        safeDelete("trustedDevices", trustId)

    // --- Stream Sessions & WebRTC Signaling ---

    suspend fun createStreamSession(
        cameraDeviceId: String,
        cameraDeviceName: String,
        controllerDeviceId: String,
        controllerDeviceName: String,
        status: SessionStatus,
        transportMode: TransportMode,
        lens: CameraLens,
        quality: String,
        fps: Long,
        micRequested: Boolean,
        micAllowed: Boolean,
        batteryPercent: Long,
        networkQuality: String
    ): Result<String> {
        var path = "users/unknown/streamSessions"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("streamSessions").document()
            path = ref.path
            val safeFps = if (fps in listOf(15L, 24L, 30L)) fps else 24L
            val safeQuality = if (quality in listOf("360p", "480p", "720p", "1080p")) quality else "720p"
            val payload = mapOf(
                "userId" to uid,
                "cameraDeviceId" to SecurityUtils.sanitizeFirestoreId(cameraDeviceId),
                "cameraDeviceName" to cameraDeviceName.trim().ifBlank { "Camera" }.take(80),
                "controllerDeviceId" to SecurityUtils.sanitizeFirestoreId(controllerDeviceId),
                "controllerDeviceName" to controllerDeviceName.trim().ifBlank { "Controller" }.take(80),
                "status" to status.name,
                "transportMode" to transportMode.name,
                "requestedLens" to lens.name,
                "activeLens" to lens.name,
                "requestedQuality" to safeQuality,
                "requestedFps" to safeFps,
                "actualFps" to 0L,
                "bitrateKbps" to 0L,
                "micRequested" to micRequested,
                "micAllowed" to micAllowed,
                "micMuted" to !micAllowed,
                "emergencyStop" to false,
                "cameraBattery" to batteryPercent.coerceIn(0L, 100L),
                "networkQuality" to networkQuality,
                "previewFrameSeq" to 0L,
                "durationSeconds" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStreamSession(sessionId: String, updates: Map<String, Any>): Result<Unit> {
        val merged = updates.toMutableMap()
        merged["updatedAt"] = FieldValue.serverTimestamp()
        return safeUpdate(
            "users/${auth.currentUser?.uid ?: "unauth"}/streamSessions/$sessionId",
            { uid -> userDoc(uid).collection("streamSessions").document(sessionId) },
            merged
        )
    }

    suspend fun addIceCandidate(
        sessionId: String,
        senderRole: String,
        sdpMid: String,
        sdpMLineIndex: Long,
        candidate: String
    ): Result<Unit> {
        var path = "users/unknown/streamSessions/$sessionId/candidates"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("streamSessions").document(sessionId)
                .collection("candidates").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "senderRole" to if (senderRole == "CAMERA") "CAMERA" else "CONTROLLER",
                "sdpMid" to sdpMid.take(64),
                "sdpMLineIndex" to sdpMLineIndex.coerceIn(0L, 20L),
                "candidate" to candidate.take(2048),
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- History & Notifications ---

    suspend fun logHistory(
        eventType: String,
        title: String,
        detail: String,
        deviceId: String,
        deviceName: String,
        severity: Severity = Severity.INFO
    ): Result<Unit> {
        var path = "users/unknown/history"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("history").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "eventType" to eventType.take(40),
                "title" to title.take(120),
                "detail" to detail.take(500),
                "deviceId" to deviceId.take(128),
                "deviceName" to deviceName.take(80),
                "severity" to severity.name,
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addNotification(
        category: NotificationCategory,
        title: String,
        message: String
    ): Result<Unit> {
        var path = "users/unknown/notifications"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("notifications").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "category" to category.name,
                "title" to title.take(120),
                "message" to message.take(500),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> =
        safeUpdate(
            "users/${auth.currentUser?.uid ?: "unauth"}/notifications/$notificationId",
            { uid -> userDoc(uid).collection("notifications").document(notificationId) },
            mapOf(
                "read" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

    suspend fun deleteNotification(notificationId: String): Result<Unit> =
        safeDelete("notifications", notificationId)

    // --- Helpers ---

    private suspend fun safeUpdate(
        fallbackPath: String,
        refBuilder: (String) -> com.google.firebase.firestore.DocumentReference,
        updates: Map<String, Any>
    ): Result<Unit> {
        var path = fallbackPath
        return try {
            val uid = requireUserId()
            val ref = refBuilder(uid)
            path = ref.path
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun safeDelete(collection: String, docId: String): Result<Unit> {
        var path = "users/unknown/$collection/$docId"
        return try {
            val uid = requireUserId()
            val cleanId = SecurityUtils.sanitizeFirestoreId(docId)
            val ref = userDoc(uid).collection(collection).document(cleanId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
