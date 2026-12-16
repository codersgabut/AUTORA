package com.sarama.autora.network

object NetworkValidator {
    private val IPV4_REGEX = Regex(
        "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$"
    )

    fun isValidIpv4(ip: String): Boolean = IPV4_REGEX.matches(ip.trim())

    fun isPrivateLanIp(ip: String): Boolean {
        if (!isValidIpv4(ip)) return false
        val parts = ip.trim().split(".").mapNotNull { it.toIntOrNull() }
        if (parts.size != 4) return false
        return when {
            parts[0] == 10 -> true
            parts[0] == 192 && parts[1] == 168 -> true
            parts[0] == 172 && parts[1] in 16..31 -> true
            parts[0] == 127 -> true
            else -> false
        }
    }

    fun isValidPort(port: Int): Boolean = port in 1..65535

    fun maskSerialNumber(serial: String): String {
        val clean = serial.trim()
        if (clean.isEmpty()) return ""
        return when {
            clean.length <= 2 -> "***"
            clean.length <= 4 -> "${clean.take(1)}***"
            else -> "${clean.take(2)}***${clean.takeLast(1)}"
        }
    }
}
