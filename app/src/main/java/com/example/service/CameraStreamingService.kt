package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class StreamingServiceState(
    val active: Boolean = false,
    val micActive: Boolean = false,
    val lensLabel: String = "Belakang",
    val resolution: String = "720p",
    val batteryPercent: Int = 0,
    val networkAvailable: Boolean = true,
    val startedAtMs: Long = 0L,
    val statusMessage: String = "Tidak aktif"
)

class CameraStreamingService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallbackRegistered = false
    private var batteryReceiverRegistered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _serviceState.value = _serviceState.value.copy(
                networkAvailable = true,
                statusMessage = "Streaming aktif • Jaringan terhubung"
            )
            updateNotification()
        }

        override fun onLost(network: Network) {
            _serviceState.value = _serviceState.value.copy(
                networkAvailable = false,
                statusMessage = "Jaringan terputus • Menunggu koneksi ulang"
            )
            updateNotification()
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0
            _serviceState.value = _serviceState.value.copy(batteryPercent = pct)
            if (pct in 1..15) {
                updateNotification("Baterai rendah ($pct%) • Streaming masih aktif")
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannels(this)
        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopStreamingInternal()
            return START_NOT_STICKY
        }

        val lensLabel = intent?.getStringExtra(EXTRA_LENS) ?: "Belakang"
        val resolution = intent?.getStringExtra(EXTRA_RESOLUTION) ?: "720p"
        val useMic = intent?.getBooleanExtra(EXTRA_USE_MIC, false) == true &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val hasCamera = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

        if (!hasCamera) {
            _serviceState.value = StreamingServiceState(
                active = false,
                statusMessage = "Izin kamera tidak diberikan"
            )
            stopSelf()
            return START_NOT_STICKY
        }

        _serviceState.value = StreamingServiceState(
            active = true,
            micActive = useMic,
            lensLabel = lensLabel,
            resolution = resolution,
            batteryPercent = _serviceState.value.batteryPercent,
            networkAvailable = true,
            startedAtMs = System.currentTimeMillis(),
            statusMessage = "Streaming aktif • Screen-Off siap"
        )

        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val type = if (useMic) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
                }
                startForeground(NOTIFICATION_ID, notification, type)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val type = if (useMic) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
                }
                startForeground(NOTIFICATION_ID, notification, type)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            _serviceState.value = StreamingServiceState(
                active = false,
                statusMessage = "Gagal memulai layanan: ${e.localizedMessage ?: "pembatasan sistem"}"
            )
            stopSelf()
            return START_NOT_STICKY
        }

        acquireWakeLock()
        registerMonitors()
        return START_NOT_STICKY
    }

    private fun acquireWakeLock() {
        try {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
                wakeLock = pm?.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "AdzkhaPro:CameraStreamingWakeLock"
                )
            }
            if (wakeLock?.isHeld != true) {
                wakeLock?.acquire(4 * 60 * 60 * 1000L) // Safety timeout 4 hours
            }
        } catch (_: Exception) {
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {
        }
    }

    private fun registerMonitors() {
        try {
            if (!networkCallbackRegistered) {
                connectivityManager?.registerDefaultNetworkCallback(networkCallback)
                networkCallbackRegistered = true
            }
        } catch (_: Exception) {
        }
        try {
            if (!batteryReceiverRegistered) {
                registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                batteryReceiverRegistered = true
            }
        } catch (_: Exception) {
        }
    }

    private fun unregisterMonitors() {
        if (networkCallbackRegistered) {
            try {
                connectivityManager?.unregisterNetworkCallback(networkCallback)
            } catch (_: Exception) {
            }
            networkCallbackRegistered = false
        }
        if (batteryReceiverRegistered) {
            try {
                unregisterReceiver(batteryReceiver)
            } catch (_: Exception) {
            }
            batteryReceiverRegistered = false
        }
    }

    private fun stopStreamingInternal() {
        unregisterMonitors()
        releaseWakeLock()
        _serviceState.value = StreamingServiceState(
            active = false,
            statusMessage = "Streaming dihentikan"
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        unregisterMonitors()
        releaseWakeLock()
        _serviceState.value = _serviceState.value.copy(
            active = false,
            statusMessage = "Layanan berhenti (OFFLINE)"
        )
        super.onDestroy()
    }

    private fun buildNotification(overrideBody: String? = null): Notification {
        val state = _serviceState.value
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, CameraStreamingService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val micText = if (state.micActive) " • Mikrofon Aktif" else ""
        val body = overrideBody
            ?: "Kamera ${state.lensLabel} (${state.resolution})$micText — ${state.statusMessage}"

        return NotificationCompat.Builder(this, CHANNEL_STREAMING)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.notif_streaming_title))
            .setContentText(body)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(0, getString(R.string.emergency_stop_camera), stopPending)
            .build()
    }

    private fun updateNotification(overrideBody: String? = null) {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.notify(NOTIFICATION_ID, buildNotification(overrideBody))
        } catch (_: Exception) {
        }
    }

    companion object {
        const val CHANNEL_STREAMING = "adzkha_streaming_channel"
        const val CHANNEL_ALERTS = "adzkha_alerts_channel"
        const val NOTIFICATION_ID = 4102
        const val ACTION_START = "com.example.action.START_CAMERA_STREAM"
        const val ACTION_STOP = "com.example.action.STOP_CAMERA_STREAM"
        const val EXTRA_LENS = "extra_lens"
        const val EXTRA_RESOLUTION = "extra_resolution"
        const val EXTRA_USE_MIC = "extra_use_mic"

        private val _serviceState = MutableStateFlow(StreamingServiceState())
        val serviceState: StateFlow<StreamingServiceState> = _serviceState.asStateFlow()

        fun ensureNotificationChannels(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                val streamingChannel = NotificationChannel(
                    CHANNEL_STREAMING,
                    context.getString(R.string.notif_channel_streaming),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Indikator permanen saat kamera jarak jauh sedang streaming."
                }
                val alertsChannel = NotificationChannel(
                    CHANNEL_ALERTS,
                    context.getString(R.string.notif_channel_alerts),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifikasi pairing, baterai lemah, jaringan, dan keamanan."
                }
                nm.createNotificationChannel(streamingChannel)
                nm.createNotificationChannel(alertsChannel)
            }
        }

        fun start(context: Context, lensLabel: String, resolution: String, useMic: Boolean) {
            val intent = Intent(context, CameraStreamingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_LENS, lensLabel)
                putExtra(EXTRA_RESOLUTION, resolution)
                putExtra(EXTRA_USE_MIC, useMic)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, CameraStreamingService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
                context.stopService(Intent(context, CameraStreamingService::class.java))
            }
        }
    }
}
