package id.sarama.autora.data

import androidx.compose.runtime.Immutable
import java.util.concurrent.ConcurrentHashMap

/**
 * Canonical hardware target identity across the Sarama SmartKey ecosystem.
 * Strictly separates ESP8266 Motor, ESP32-C3 Motor, and ESP32-C3 Car.
 */
enum class HardwareTarget(
    val badgeLabel: String,
    val isCar: Boolean
) {
    ESP8266_MOTOR(
        badgeLabel = "Autora Motor",
        isCar = false
    ),
    ESP32C3_MOTOR(
        badgeLabel = "Autora Pro Motor",
        isCar = false
    ),
    ESP32C3_CAR(
        badgeLabel = "Autora Pro Mobil",
        isCar = true
    ),
    UNKNOWN(
        badgeLabel = "Belum Terdeteksi",
        isCar = false
    );

    companion object {
        fun fromWire(raw: String?): HardwareTarget? = when (raw?.trim()?.lowercase()) {
            "esp8266_motor", "esp8266" -> ESP8266_MOTOR
            "esp32c3_motor", "esp32-c3-motor", "motor_c3" -> ESP32C3_MOTOR
            "esp32c3_car", "esp32-c3-car", "car_c3" -> ESP32C3_CAR
            else -> null
        }
    }
}

@Immutable
data class DeviceCapabilities(
    val target: HardwareTarget,
    val firmwareVersion: String = "",
    val badgeLabel: String = target.badgeLabel,
    val hasBle: Boolean,
    val hasBatteryAdc: Boolean,
    val hasTempSensor: Boolean,
    val hasLastAlarmReason: Boolean,
    val hasRfNoPhone: Boolean,
    val hasSeatOpen: Boolean,
    val hasHandbrakeSensor: Boolean
) {
    companion object {
        fun forTarget(
            target: HardwareTarget,
            firmwareVersion: String = "",
            isCarModeFallback: Boolean = false
        ): DeviceCapabilities = when (target) {
            HardwareTarget.ESP8266_MOTOR -> DeviceCapabilities(
                target = HardwareTarget.ESP8266_MOTOR,
                firmwareVersion = firmwareVersion,
                badgeLabel = "Autora Motor",
                hasBle = false,
                hasBatteryAdc = false,
                hasTempSensor = false,
                hasLastAlarmReason = true,
                hasRfNoPhone = false,
                hasSeatOpen = true,
                hasHandbrakeSensor = false
            )
            HardwareTarget.ESP32C3_MOTOR -> DeviceCapabilities(
                target = HardwareTarget.ESP32C3_MOTOR,
                firmwareVersion = firmwareVersion,
                badgeLabel = "Autora Pro Motor",
                hasBle = true,
                hasBatteryAdc = true,
                hasTempSensor = true,
                hasLastAlarmReason = true,
                hasRfNoPhone = true,
                hasSeatOpen = false,
                hasHandbrakeSensor = false
            )
            HardwareTarget.ESP32C3_CAR -> DeviceCapabilities(
                target = HardwareTarget.ESP32C3_CAR,
                firmwareVersion = firmwareVersion,
                badgeLabel = "Autora Pro Mobil",
                hasBle = true,
                hasBatteryAdc = true,
                hasTempSensor = true,
                hasLastAlarmReason = true,
                hasRfNoPhone = true,
                hasSeatOpen = false,
                hasHandbrakeSensor = true
            )
            HardwareTarget.UNKNOWN -> DeviceCapabilities(
                target = HardwareTarget.UNKNOWN,
                firmwareVersion = firmwareVersion,
                badgeLabel = if (isCarModeFallback) "Mobil (Offline)" else "Motor (Offline)",
                hasBle = true,
                hasBatteryAdc = true,
                hasTempSensor = true,
                hasLastAlarmReason = true,
                hasRfNoPhone = true,
                hasSeatOpen = !isCarModeFallback,
                hasHandbrakeSensor = isCarModeFallback
            )
        }

        /**
         * Deterministic hardware resolver using explicit target first, then live board/vehicle/name cues,
         * and finally safe offline fallback.
         */
        fun resolve(
            explicitTarget: String? = null,
            board: String? = null,
            deviceNameOrSsid: String? = null,
            detectedVehicleType: String? = null,
            hasLiveBle: Boolean = false,
            hasBatteryTelemetry: Boolean = false,
            firmwareVersion: String = "",
            isCarModeFallback: Boolean = false
        ): DeviceCapabilities {
            HardwareTarget.fromWire(explicitTarget)?.let {
                return forTarget(it, firmwareVersion = firmwareVersion, isCarModeFallback = isCarModeFallback)
            }
            val b = board.orEmpty().trim()
            val n = deviceNameOrSsid.orEmpty().trim()
            val v = detectedVehicleType.orEmpty().trim()

            val target = when {
                v.equals("car", ignoreCase = true) ||
                    b.contains("car", ignoreCase = true) ||
                    n.contains("carsmartkey", ignoreCase = true) ||
                    n.contains("car_setup_", ignoreCase = true) ||
                    n.contains("saramacar", ignoreCase = true) -> HardwareTarget.ESP32C3_CAR

                b.contains("esp8266", ignoreCase = true) ||
                    b.contains("wemos", ignoreCase = true) ||
                    b.contains("d1 mini", ignoreCase = true) ||
                    n.contains("moto_setup_", ignoreCase = true) -> HardwareTarget.ESP8266_MOTOR

                hasLiveBle ||
                    hasBatteryTelemetry ||
                    b.contains("esp32", ignoreCase = true) ||
                    n.contains("bikora_", ignoreCase = true) ||
                    n.startsWith("autora_", ignoreCase = true) ||
                    n.contains("smartkey_c3", ignoreCase = true) -> {
                    if (isCarModeFallback && !v.equals("motor", ignoreCase = true)) {
                        HardwareTarget.ESP32C3_CAR
                    } else {
                        HardwareTarget.ESP32C3_MOTOR
                    }
                }

                else -> HardwareTarget.UNKNOWN
            }
            return forTarget(target, firmwareVersion = firmwareVersion, isCarModeFallback = isCarModeFallback)
        }
    }
}

/**
 * Process-local capability cache keyed by deviceId / serial / MAC so switching vehicles
 * does not flicker between ESP8266 and ESP32-C3 layouts.
 */
object DeviceCapabilityCache {
    private val cache = ConcurrentHashMap<String, DeviceCapabilities>()

    private fun normalizeKey(rawKey: String?): String =
        rawKey?.trim()?.uppercase().orEmpty()

    fun put(deviceKey: String?, capabilities: DeviceCapabilities) {
        val key = normalizeKey(deviceKey)
        if (key.isNotEmpty() && capabilities.target != HardwareTarget.UNKNOWN) {
            cache[key] = capabilities
        }
    }

    fun get(deviceKey: String?): DeviceCapabilities? {
        val key = normalizeKey(deviceKey)
        return if (key.isEmpty()) null else cache[key]
    }

    fun clear() {
        cache.clear()
    }
}
