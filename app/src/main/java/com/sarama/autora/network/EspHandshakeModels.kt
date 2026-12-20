package com.sarama.autora.network

import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt

enum class DynamicControlType {
    SWITCH,
    SLIDER,
    GAUGE;

    companion object {
        fun fromWire(raw: String?): DynamicControlType? {
            return when (raw?.trim()?.lowercase()) {
                "switch", "toggle", "bool", "boolean", "relay", "button" -> SWITCH
                "slider", "range", "pwm", "dimmer", "seekbar", "number" -> SLIDER
                "gauge", "meter", "sensor", "telemetry", "dial", "progress" -> GAUGE
                else -> null
            }
        }
    }
}

@Immutable
data class DynamicFeatureItem(
    val id: String,
    val label: String,
    val type: DynamicControlType,
    val commandPath: String = "",
    val offCommandPath: String = "",
    val valueParam: String = "value",
    val minValue: Float = 0f,
    val maxValue: Float = 100f,
    val step: Float = 1f,
    val unit: String = "",
    val currentValue: Float = 0f,
    val boolState: Boolean = false,
    val iconKey: String = "",
    val warnThreshold: Float? = null
) {
    fun resolveCommand(targetState: Boolean): String {
        val base = commandPath.trim().removePrefix("/")
        val offBase = offCommandPath.trim().removePrefix("/")
        return if (targetState) {
            base.ifEmpty { "${id}_on" }
        } else {
            when {
                offBase.isNotEmpty() -> offBase
                base.endsWith("_on") -> base.removeSuffix("_on") + "_off"
                base.endsWith("on", ignoreCase = true) && base.length > 2 ->
                    base.dropLast(2) + "off"
                base.endsWith("On") -> base.dropLast(2) + "Off"
                else -> base.ifEmpty { "${id}_off" }
            }
        }
    }

    fun formatValueDisplay(): String {
        val formattedNum = if (step >= 1f && currentValue == currentValue.roundToInt().toFloat()) {
            currentValue.roundToInt().toString()
        } else {
            val rounded = (currentValue * 10f).roundToInt() / 10f
            if (rounded == rounded.toInt().toFloat()) rounded.toInt().toString() else rounded.toString()
        }
        return if (unit.isNotBlank()) "$formattedNum $unit" else formattedNum
    }

    val normalizedFraction: Float
        get() {
            val span = (maxValue - minValue).takeIf { it > 0.0001f } ?: return 0f
            return ((currentValue - minValue) / span).coerceIn(0f, 1f)
        }

    val isWarningActive: Boolean
        get() {
            val warn = warnThreshold ?: return false
            // If warning threshold sits in the lower half (e.g. battery < 11.5V), warn below; otherwise warn above.
            val midpoint = minValue + (maxValue - minValue) * 0.5f
            return if (warn <= midpoint) currentValue <= warn else currentValue >= warn
        }

    /**
     * Returns true if this switch/action maps to a standard motor control that already has a
     * dedicated primary button or compact icon in the Dashboard, preventing duplicate controls.
     */
    fun isBuiltInMotorControl(): Boolean {
        if (type != DynamicControlType.SWITCH) return false
        val tokens = listOf(id, commandPath, offCommandPath)
            .map { normalizeControlToken(it) }
            .filter { it.isNotEmpty() }
        return tokens.any { token ->
            token in BUILT_IN_MOTOR_CONTROL_TOKENS
        }
    }

    companion object {
        internal fun normalizeControlToken(raw: String): String {
            return raw.trim()
                .removePrefix("/")
                .lowercase()
                .replace("%20", "")
                .replace(" ", "")
                .replace("_", "")
                .replace("-", "")
        }

        private val BUILT_IN_MOTOR_CONTROL_TOKENS = setOf(
            "s1", "s1on", "s1off", "kontak", "kontakhidup", "kontakmati", "motormati", "ignition",
            "s2", "s2on", "s2off", "alarm", "alarmhidup", "alarmmati",
            "s3", "s3on", "s3off", "starter",
            "langsung", "langsunghidup", "mesinhidup", "directstart", "enginestart",
            "modeaman", "modenormal", "aman", "normal", "lock", "unlock",
            "jok", "bukajok", "seat", "bagasi",
            "auto", "autoon", "autooff", "autostart",
            "remot", "remoton", "remotoff", "remote", "remotefisik", "physicalremote",
            "bunyi", "senyap", "sound", "soundoff", "silence", "modesuara", "modesenyap",
            "jarakplus", "jarakmin",
            "sleep", "modesleep", "hematdaya",
            "status", "statusmodul", "cekstatus"
        )
    }
}

@Immutable
data class EspModuleCapabilities(
    val ignition: Boolean = true,
    val starter: Boolean = true,
    val seat: Boolean = true,
    val autoStart: Boolean = true,
    val sleep: Boolean = true,
    val silence: Boolean = true,
    val physicalRemote: Boolean = true,
    val ble: Boolean = false,
    val batteryAdc: Boolean = false,
    val hazard: Boolean = false
)

@Immutable
data class EspHandshakeConfig(
    val deviceName: String = "Autora",
    val board: String = "Autora",
    val target: String = "",
    val pcb: String = "",
    val firmwareVersion: String = "1.0",
    val handshakeDetected: Boolean = true,
    val wsPort: Int = 81,
    val capabilities: EspModuleCapabilities = EspModuleCapabilities(),
    val features: List<DynamicFeatureItem> = emptyList(),
    val rawJson: String = "",
    val syncedAtMs: Long = System.currentTimeMillis()
) {
    val switches: List<DynamicFeatureItem>
        get() = features.filter { it.type == DynamicControlType.SWITCH }

    /** Only custom extra switches (e.g. Lampu LED, Hazard, Klakson) that do NOT duplicate built-in motor buttons. */
    val extraCustomSwitches: List<DynamicFeatureItem>
        get() = switches.filterNot { it.isBuiltInMotorControl() }

    val sliders: List<DynamicFeatureItem>
        get() = features.filter { it.type == DynamicControlType.SLIDER }

    val gauges: List<DynamicFeatureItem>
        get() = features.filter { it.type == DynamicControlType.GAUGE }

    fun hasCommandToken(vararg normalizedTokens: String): Boolean {
        val target = normalizedTokens.toSet()
        return features.any { item ->
            listOf(item.id, item.commandPath, item.offCommandPath)
                .map { DynamicFeatureItem.normalizeControlToken(it) }
                .any { it in target }
        }
    }

    val supportsIgnition: Boolean
        get() = capabilities.ignition || hasCommandToken("s1", "s1on", "s1off", "kontak", "kontakhidup", "kontakmati", "ignition")

    val supportsStarter: Boolean
        get() = capabilities.starter || hasCommandToken("s3", "s3on", "s3off", "starter")

    val supportsDirectStart: Boolean
        get() = hasCommandToken("langsunghidup", "mesinhidup", "directstart", "enginestart") ||
            (firmwareVersion != "Sketch Code" && capabilities.ignition && capabilities.starter)

    val supportsSeat: Boolean
        get() = capabilities.seat || hasCommandToken("jok", "bukajok", "seat", "bagasi")

    val supportsBle: Boolean
        get() = capabilities.ble

    val supportsBatteryAdc: Boolean
        get() = capabilities.batteryAdc

    val supportsHazard: Boolean
        get() = capabilities.hazard || hasCommandToken("hazard", "sein")
}

/**
 * Lightweight zero-dependency recursive-descent JSON parser so ESP handshake config
 * parsing works identically on Android ART and pure JVM unit tests without org.json stubs.
 */
internal object SimpleJsonParser {
    fun parse(input: String): Any? {
        val state = ParserState(input)
        val value = state.readValue()
        state.skipWhitespace()
        require(state.pos == state.src.length) { "Trailing JSON characters at ${state.pos}" }
        return value
    }

    private class ParserState(val src: String) {
        var pos: Int = 0

        fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) {
                pos++
            }
        }

        fun readValue(): Any? {
            skipWhitespace()
            require(pos < src.length) { "Unexpected end of JSON" }
            return when (val ch = src[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't', 'f' -> readBoolean()
                'n' -> readNull()
                '-', in '0'..'9' -> readNumber()
                else -> error("Unexpected JSON char '$ch' at $pos")
            }
        }

        private fun readObject(): Map<String, Any?> {
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                require(pos < src.length && src[pos] == '"') { "Expected string key at $pos" }
                val key = readString()
                skipWhitespace()
                require(pos < src.length && src[pos] == ':') { "Expected ':' at $pos" }
                pos++
                val value = readValue()
                map[key] = value
                skipWhitespace()
                require(pos < src.length) { "Unterminated JSON object" }
                when (src[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> error("Expected ',' or '}' at $pos")
                }
            }
        }

        private fun readArray(): List<Any?> {
            pos++ // '['
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(readValue())
                skipWhitespace()
                require(pos < src.length) { "Unterminated JSON array" }
                when (src[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> error("Expected ',' or ']' at $pos")
                }
            }
        }

        private fun readString(): String {
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        require(pos < src.length) { "Unterminated escape" }
                        when (val esc = src[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                require(pos + 4 <= src.length) { "Invalid unicode escape" }
                                val hex = src.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> error("Invalid escape '\\$esc'")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            error("Unterminated JSON string")
        }

        private fun readBoolean(): Boolean {
            return if (src.startsWith("true", pos)) {
                pos += 4
                true
            } else if (src.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                error("Invalid boolean at $pos")
            }
        }

        private fun readNull(): Any? {
            require(src.startsWith("null", pos)) { "Invalid null at $pos" }
            pos += 4
            return null
        }

        private fun readNumber(): Number {
            val start = pos
            if (src[pos] == '-') pos++
            while (pos < src.length && src[pos].isDigit()) pos++
            var isFloat = false
            if (pos < src.length && src[pos] == '.') {
                isFloat = true
                pos++
                require(pos < src.length && src[pos].isDigit()) { "Invalid fraction at $pos" }
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                require(pos < src.length && src[pos].isDigit()) { "Invalid exponent at $pos" }
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            val token = src.substring(start, pos)
            return if (isFloat) token.toDouble() else token.toLongOrNull() ?: token.toDouble()
        }
    }
}
