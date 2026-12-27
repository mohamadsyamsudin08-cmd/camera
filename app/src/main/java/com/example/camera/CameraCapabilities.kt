package com.example.camera

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.util.Size
import com.example.data.model.CameraHardwareInfo

object CameraCapabilities {
    fun inspect(context: Context): CameraHardwareInfo {
        return try {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                ?: return CameraHardwareInfo(sensorSummary = "CameraManager tidak tersedia")
            var hasBack = false
            var hasFront = false
            var maxWidth = 0
            var maxHeight = 0

            for (cameraId in manager.cameraIdList) {
                val chars = manager.getCameraCharacteristics(cameraId)
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                if (facing == CameraCharacteristics.LENS_FACING_BACK) hasBack = true
                if (facing == CameraCharacteristics.LENS_FACING_FRONT) hasFront = true

                val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                val sizes: Array<Size> = map?.getOutputSizes(ImageFormat.YUV_420_888) ?: emptyArray()
                for (s in sizes) {
                    if (s.width * s.height > maxWidth * maxHeight) {
                        maxWidth = s.width
                        maxHeight = s.height
                    }
                }
            }

            val supported = buildList {
                add("360p")
                if (maxHeight >= 480 || maxHeight == 0) add("480p")
                if (maxHeight >= 720 || maxHeight == 0) add("720p")
                if (maxHeight >= 1080) add("1080p")
            }
            val maxLabel = supported.lastOrNull() ?: "720p"
            val summary = buildString {
                if (hasBack) append("Belakang")
                if (hasBack && hasFront) append(" & ")
                if (hasFront) append("Depan")
                if (!hasBack && !hasFront) append("Tidak terdeteksi")
                if (maxWidth > 0 && maxHeight > 0) {
                    append(" • Maks ${maxWidth}x${maxHeight}")
                }
            }

            CameraHardwareInfo(
                hasBackCamera = hasBack,
                hasFrontCamera = hasFront,
                supportedResolutions = supported,
                maxSupportedResolution = maxLabel,
                sensorSummary = summary
            )
        } catch (e: Exception) {
            CameraHardwareInfo(
                hasBackCamera = false,
                hasFrontCamera = false,
                supportedResolutions = listOf("360p", "480p", "720p"),
                maxSupportedResolution = "720p",
                sensorSummary = "Tidak dapat membaca sensor: ${e.localizedMessage ?: "error"}"
            )
        }
    }

    fun targetSizeForQuality(quality: String): Size = when (quality) {
        "360p" -> Size(640, 360)
        "480p" -> Size(854, 480)
        "1080p" -> Size(1920, 1080)
        else -> Size(1280, 720)
    }

    fun recommendedBitrateKbps(quality: String, fps: Long): Long {
        val base = when (quality) {
            "360p" -> 450L
            "480p" -> 750L
            "1080p" -> 2800L
            else -> 1300L
        }
        val fpsScale = when (fps) {
            15L -> 0.75
            30L -> 1.25
            else -> 1.0
        }
        return (base * fpsScale).toLong()
    }
}
