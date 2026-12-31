package id.sarama.autora.network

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

    /**
     * Derives a 120-bit (30 uppercase hex chars) per-session command signing key.
     * Matches firmware `sessionDeriveKey()`.
     */
    fun deriveSessionKey(baseKey: String, nonce: String): String {
        val nonceLower = nonce.trim().lowercase(Locale.US)
        return computeHmacSha256HexUpperKey(baseKey, "sk:$nonceLower")
            .take(30)
            .uppercase(Locale.US)
    }

    /**
     * Wraps a WebSocket/BLE command with monotonic sequence and truncated HMAC-SHA256 tag.
     * Format: `sig:<seq>:<macHex32>:<payload>`, matching firmware `sessionVerifyAndUnwrapCmd()`.
     */
    fun signSessionCommand(sessionKey: String, seq: Long, payload: String): String {
        val mac32 = computeHmacSha256HexUpperKey(sessionKey, "cmd:$seq:$payload").take(32)
        return "sig:$seq:$mac32:$payload"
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
