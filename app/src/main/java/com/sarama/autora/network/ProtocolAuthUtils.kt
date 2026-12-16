package com.sarama.autora.network

import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Shared protocol security & path sanitization utilities used consistently across
 * HTTP HMAC, WebSocket HMAC, and BLE 5.0 GATT HMAC transports.
 */
internal object ProtocolAuthUtils {

    private const val HEX_CHARS = "0123456789abcdef"
    private val MULTI_SLASH_REGEX = Regex("/+")

    /**
     * Computes RFC 2104 HMAC-SHA256 lowercase hex digest using the trimmed,
     * Locale.US-uppercased key, matching firmware `computeHmacSha256HexUpperKey()`.
     */
    fun computeHmacSha256HexUpperKey(rawKey: String, message: String): String {
        val upperKeyBytes = rawKey.trim().uppercase(Locale.US).toByteArray(Charsets.UTF_8)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(upperKeyBytes, "HmacSHA256"))
        val digest = mac.doFinal(message.toByteArray(Charsets.UTF_8))
        val hex = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xFF
            hex.append(HEX_CHARS[v ushr 4])
            hex.append(HEX_CHARS[v and 0x0F])
        }
        return hex.toString()
    }

    fun sanitizePathToken(raw: String): String {
        return raw.trim()
            .replace("\r", "")
            .replace("\n", "")
            .replace("\\", "")
            .replace("/", "")
    }

    fun sanitizeCommandPath(raw: String): String {
        return raw.trim()
            .replace("\r", "")
            .replace("\n", "")
            .replace("\\", "")
            .trim('/')
            .replace(MULTI_SLASH_REGEX, "/")
    }
}
