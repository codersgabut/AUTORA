package com.sarama.autora.data

import androidx.compose.runtime.Immutable
import java.util.concurrent.ConcurrentHashMap

/**
 * Canonical hardware target identity across the Sarama SmartKey ecosystem.
 * Strictly separates ESP8266 Motor, ESP32-C3 Motor, and ESP32-C3 Car.
 */
enum class HardwareTarget(
    val wireId: String,
    val badgeLabel: String,
    val isCar: Boolean
) {
    ESP8266_MOTOR(
        wireId = "esp8266_motor",
        badgeLabel = "Autora Motor",
        isCar = false
    ),
    ESP32C3_MOTOR(
        wireId = "esp32c3_motor",
        badgeLabel = "Bikora Pro Motor",
        isCar = false
    ),
    ESP32C3_CAR(
        wireId = "esp32c3_car",
        badgeLabel = "Autora Pro Mobil",
        isCar = true
    ),
    UNKNOWN(
        wireId = "unknown",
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
data class PcbProfile(
    val code: String,
    val displayName: String,
    val mcu: String
) {
    companion object {
        val MOTOR_ESP8266_X1 = PcbProfile(
            code = "V3.1_X1",
            displayName = "WeMos D1 Mini",
            mcu = "ESP8266"
        )
        val MOTOR_ESP32C3_X1 = PcbProfile(
            code = "V4.0_X1",
            displayName = "Box X1 (Bikora Pro)",
            mcu = "ESP32-C3"
        )
        val CAR_ESP32C3_X3 = PcbProfile(
            code = "V4.3_X3",
            displayName = "Box X3 (Autora Pro)",
            mcu = "ESP32-C3"
        )
        val UNKNOWN = PcbProfile(
            code = "UNKNOWN",
            displayName = "Belum Terdeteksi",
            mcu = ""
        )
    }
}

@Immutable
data class DeviceCapabilities(
    val target: HardwareTarget,
    val pcb: PcbProfile,
    val firmwareVersion: String = "",
    val badgeLabel: String = target.badgeLabel,
    val hasBle: Boolean,
    val hasWifiOnDemandWindow: Boolean,
    val hasBatteryAdc: Boolean,
    val hasTempSensor: Boolean,
    val hasLastAlarmReason: Boolean,
    val hasRfNoPhone: Boolean,
    val hasVibrationSensitivity: Boolean,
    val hasSeatOpen: Boolean,
    val hasTrunkOpen: Boolean,
    val hasHandbrakeSensor: Boolean,
    val hasEmergencyPin: Boolean,
    val hasAntiHijack: Boolean,
    val maxOtaBytes: Int
) {
    companion object {
        const val ESP8266_MAX_OTA_BYTES = 1_048_576
        const val ESP32C3_MIN_SPIFFS_MAX_OTA_BYTES = 1_966_080

        fun forTarget(
            target: HardwareTarget,
            firmwareVersion: String = "",
            isCarModeFallback: Boolean = false
        ): DeviceCapabilities = when (target) {
            HardwareTarget.ESP8266_MOTOR -> DeviceCapabilities(
                target = HardwareTarget.ESP8266_MOTOR,
                pcb = PcbProfile.MOTOR_ESP8266_X1,
                firmwareVersion = firmwareVersion,
                badgeLabel = "Autora Motor",
                hasBle = false,
                hasWifiOnDemandWindow = false,
                hasBatteryAdc = false,
                hasTempSensor = false,
                hasLastAlarmReason = false,
                hasRfNoPhone = false,
                hasVibrationSensitivity = true,
                hasSeatOpen = true,
                hasTrunkOpen = false,
                hasHandbrakeSensor = false,
                hasEmergencyPin = true,
                hasAntiHijack = false,
                maxOtaBytes = ESP8266_MAX_OTA_BYTES
            )
            HardwareTarget.ESP32C3_MOTOR -> DeviceCapabilities(
                target = HardwareTarget.ESP32C3_MOTOR,
                pcb = PcbProfile.MOTOR_ESP32C3_X1,
                firmwareVersion = firmwareVersion,
                badgeLabel = "Bikora Pro Motor",
                hasBle = true,
                hasWifiOnDemandWindow = true,
                hasBatteryAdc = true,
                hasTempSensor = true,
                hasLastAlarmReason = true,
                hasRfNoPhone = true,
                hasVibrationSensitivity = true,
                hasSeatOpen = true,
                hasTrunkOpen = false,
                hasHandbrakeSensor = false,
                hasEmergencyPin = true,
                hasAntiHijack = false,
                maxOtaBytes = ESP32C3_MIN_SPIFFS_MAX_OTA_BYTES
            )
            HardwareTarget.ESP32C3_CAR -> DeviceCapabilities(
                target = HardwareTarget.ESP32C3_CAR,
                pcb = PcbProfile.CAR_ESP32C3_X3,
                firmwareVersion = firmwareVersion,
                badgeLabel = "Autora Pro Mobil",
                hasBle = true,
                hasWifiOnDemandWindow = false,
                hasBatteryAdc = true,
                hasTempSensor = true,
                hasLastAlarmReason = true,
                hasRfNoPhone = true,
                hasVibrationSensitivity = true,
                hasSeatOpen = false,
                hasTrunkOpen = true,
                hasHandbrakeSensor = true,
                hasEmergencyPin = true,
                hasAntiHijack = true,
                maxOtaBytes = ESP32C3_MIN_SPIFFS_MAX_OTA_BYTES
            )
            HardwareTarget.UNKNOWN -> DeviceCapabilities(
                target = HardwareTarget.UNKNOWN,
                pcb = PcbProfile.UNKNOWN,
                firmwareVersion = firmwareVersion,
                badgeLabel = if (isCarModeFallback) "Mobil (Offline)" else "Motor (Offline)",
                hasBle = true,
                hasWifiOnDemandWindow = false,
                hasBatteryAdc = true,
                hasTempSensor = true,
                hasLastAlarmReason = true,
                hasRfNoPhone = true,
                hasVibrationSensitivity = true,
                hasSeatOpen = !isCarModeFallback,
                hasTrunkOpen = isCarModeFallback,
                hasHandbrakeSensor = isCarModeFallback,
                hasEmergencyPin = true,
                hasAntiHijack = isCarModeFallback,
                maxOtaBytes = ESP32C3_MIN_SPIFFS_MAX_OTA_BYTES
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
                    n.contains("saramacar", ignoreCase = true) ||
                    n.startsWith("autora_", ignoreCase = true) -> HardwareTarget.ESP32C3_CAR

                b.contains("esp8266", ignoreCase = true) ||
                    b.contains("wemos", ignoreCase = true) ||
                    b.contains("d1 mini", ignoreCase = true) ||
                    n.contains("moto_setup_", ignoreCase = true) -> HardwareTarget.ESP8266_MOTOR

                hasLiveBle ||
                    hasBatteryTelemetry ||
                    b.contains("esp32", ignoreCase = true) ||
                    n.contains("bikora_", ignoreCase = true) ||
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
