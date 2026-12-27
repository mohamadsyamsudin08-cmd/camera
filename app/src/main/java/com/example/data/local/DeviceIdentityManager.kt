package com.example.data.local

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.LocalTelemetry
import com.example.data.model.NetworkQuality
import com.example.data.model.NetworkType
import com.example.data.security.SecurityUtils
import kotlinx.coroutines.flow.first
import java.util.Locale
import java.util.UUID

private val Context.adzkhaDataStore: DataStore<Preferences> by preferencesDataStore(name = "adzkha_device_prefs")

class DeviceIdentityManager(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val DEVICE_ID = stringPreferencesKey("device_id")
        val DEVICE_NAME = stringPreferencesKey("device_name")
        val SCREEN_OFF_ENABLED = booleanPreferencesKey("screen_off_enabled")
    }

    suspend fun getOrCreateDeviceId(): String {
        val prefs = appContext.adzkhaDataStore.data.first()
        val existing = prefs[Keys.DEVICE_ID]
        if (!existing.isNullOrBlank()) return existing
        val generated = SecurityUtils.sanitizeFirestoreId(
            "adz-${UUID.randomUUID().toString().replace("-", "").take(12).uppercase(Locale.US)}"
        )
        appContext.adzkhaDataStore.edit { it[Keys.DEVICE_ID] = generated }
        return generated
    }

    suspend fun getDeviceName(): String {
        val prefs = appContext.adzkhaDataStore.data.first()
        val saved = prefs[Keys.DEVICE_NAME]
        if (!saved.isNullOrBlank()) return saved
        val defaultName = buildDefaultDeviceName()
        appContext.adzkhaDataStore.edit { it[Keys.DEVICE_NAME] = defaultName }
        return defaultName
    }

    suspend fun setDeviceName(name: String) {
        val clean = name.trim().take(80)
        if (clean.isNotEmpty()) {
            appContext.adzkhaDataStore.edit { it[Keys.DEVICE_NAME] = clean }
        }
    }

    suspend fun getScreenOffEnabled(): Boolean {
        val prefs = appContext.adzkhaDataStore.data.first()
        return prefs[Keys.SCREEN_OFF_ENABLED] ?: true
    }

    suspend fun setScreenOffEnabled(enabled: Boolean) {
        appContext.adzkhaDataStore.edit { it[Keys.SCREEN_OFF_ENABLED] = enabled }
    }

    suspend fun readTelemetry(): LocalTelemetry {
        val deviceId = getOrCreateDeviceId()
        val deviceName = getDeviceName()
        val (batteryPct, charging) = readBatteryStatus(appContext)
        val (netType, netQuality, downKbps, upKbps) = readNetworkStatus(appContext)
        val manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
        }.ifBlank { "Android" }.take(60)
        val model = Build.MODEL.orEmpty().ifBlank { "Device" }.take(80)
        val androidVersion = (Build.VERSION.RELEASE ?: "Unknown").take(30)

        return LocalTelemetry(
            deviceId = deviceId,
            deviceName = deviceName,
            manufacturer = manufacturer,
            model = model,
            androidVersion = androidVersion,
            batteryPercent = batteryPct,
            charging = charging,
            networkType = netType,
            networkQuality = netQuality,
            downstreamKbps = downKbps,
            upstreamKbps = upKbps
        )
    }

    private fun buildDefaultDeviceName(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
        }
        val model = Build.MODEL.orEmpty()
        val combined = if (model.startsWith(manufacturer, ignoreCase = true)) {
            model
        } else {
            "$manufacturer $model"
        }.trim()
        return combined.ifBlank { "Android Camera" }.take(80)
    }

    companion object {
        fun readBatteryStatus(context: Context): Pair<Int, Boolean> {
            return try {
                val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
                val statusIntent = context.registerReceiver(null, filter)
                val level = statusIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = statusIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
                val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0
                val status = statusIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
                pct to charging
            } catch (_: Exception) {
                0 to false
            }
        }

        data class NetworkSnapshot(
            val type: NetworkType,
            val quality: NetworkQuality,
            val downKbps: Int,
            val upKbps: Int
        )

        fun readNetworkStatus(context: Context): NetworkSnapshot {
            return try {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                    ?: return NetworkSnapshot(NetworkType.UNKNOWN, NetworkQuality.OFFLINE, 0, 0)
                val activeNetwork = cm.activeNetwork
                    ?: return NetworkSnapshot(NetworkType.NONE, NetworkQuality.OFFLINE, 0, 0)
                val caps = cm.getNetworkCapabilities(activeNetwork)
                    ?: return NetworkSnapshot(NetworkType.NONE, NetworkQuality.OFFLINE, 0, 0)

                val type = when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkType.WIFI
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkType.CELLULAR
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkType.ETHERNET
                    else -> NetworkType.UNKNOWN
                }
                val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                val down = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0)
                val up = caps.linkUpstreamBandwidthKbps.coerceAtLeast(0)
                val quality = when {
                    !hasInternet -> NetworkQuality.OFFLINE
                    down >= 15_000 -> NetworkQuality.EXCELLENT
                    down >= 5_000 -> NetworkQuality.GOOD
                    down >= 1_000 -> NetworkQuality.FAIR
                    else -> NetworkQuality.POOR
                }
                NetworkSnapshot(type, quality, down, up)
            } catch (_: Exception) {
                NetworkSnapshot(NetworkType.UNKNOWN, NetworkQuality.OFFLINE, 0, 0)
            }
        }
    }
}
