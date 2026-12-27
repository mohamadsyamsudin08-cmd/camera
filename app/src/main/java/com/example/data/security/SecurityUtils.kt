package com.example.data.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Calendar
import java.util.Locale

object SecurityUtils {
    private val secureRandom = SecureRandom()
    private const val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun generateSaltHex(bytes: Int = 16): String {
        val data = ByteArray(bytes)
        secureRandom.nextBytes(data)
        return data.joinToString("") { "%02x".format(it) }
    }

    fun hashWithSalt(value: String, saltHex: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$saltHex:$value".toByteArray(Charsets.UTF_8)
        return digest.digest(input).joinToString("") { "%02x".format(it) }
    }

    fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length || a.isEmpty()) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }

    fun generatePairingCode(length: Int = 6): String {
        val sb = StringBuilder(length)
        repeat(length) {
            sb.append(CODE_CHARS[secureRandom.nextInt(CODE_CHARS.length)])
        }
        return sb.toString()
    }

    fun generateOneTimeToken(): String = generateSaltHex(16)

    fun buildQrPayload(
        userId: String,
        cameraDeviceId: String,
        code: String,
        token: String,
        expiresAtEpochMs: Long
    ): String = "ADZKHA_PAIR|$userId|$cameraDeviceId|$code|$token|$expiresAtEpochMs"

    data class ParsedQrPayload(
        val userId: String,
        val cameraDeviceId: String,
        val code: String,
        val token: String,
        val expiresAtEpochMs: Long
    )

    fun parseQrPayload(raw: String): ParsedQrPayload? {
        val trimmed = raw.trim()
        val parts = trimmed.split("|")
        if (parts.size != 6 || parts[0] != "ADZKHA_PAIR") return null
        val expires = parts[5].toLongOrNull() ?: return null
        val code = parts[3].uppercase(Locale.US)
        if (parts[1].isBlank() || parts[2].isBlank() || code.length !in 6..12 || parts[4].length < 16) {
            return null
        }
        return ParsedQrPayload(
            userId = parts[1],
            cameraDeviceId = parts[2],
            code = code,
            token = parts[4],
            expiresAtEpochMs = expires
        )
    }

    fun sanitizeFirestoreId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return if (cleaned.isEmpty()) "device_${System.currentTimeMillis()}" else cleaned.take(120)
    }

    fun isWithinSchedule(startHHmm: String, endHHmm: String): Boolean {
        val start = parseMinutes(startHHmm) ?: return true
        val end = parseMinutes(endHHmm) ?: return true
        val cal = Calendar.getInstance()
        val now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return if (start <= end) {
            now in start..end
        } else {
            now >= start || now <= end
        }
    }

    private fun parseMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }
}
