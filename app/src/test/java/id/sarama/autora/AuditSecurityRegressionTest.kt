package id.sarama.autora

import id.sarama.autora.data.DeviceCapabilities
import id.sarama.autora.data.HardwareTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression tests added from the comprehensive read-only security & architecture audit.
 */
class AuditSecurityRegressionTest {

    @Test
    fun `autora BLE prefix alone does not misclassify ESP32-C3 Motor as Car`() {
        val caps = DeviceCapabilities.resolve(
            explicitTarget = null,
            board = "ESP32-C3",
            detectedVehicleType = null,
            deviceNameOrSsid = "Autora_A1B2",
            hasLiveBle = true
        )
        assertEquals(HardwareTarget.ESP32C3_MOTOR, caps.target)
        assertFalse(caps.hasTrunkOpen)
        assertFalse(caps.hasHandbrakeSensor)
    }

    @Test
    fun `car vehicle type or board still resolves to ESP32C3_CAR`() {
        val byType = DeviceCapabilities.resolve(
            explicitTarget = null,
            board = "ESP32-C3",
            detectedVehicleType = "car",
            deviceNameOrSsid = "Autora_C9D0",
            hasLiveBle = true
        )
        assertEquals(HardwareTarget.ESP32C3_CAR, byType.target)
        assertTrue(byType.hasHandbrakeSensor)
        assertTrue(byType.hasAntiHijack)
    }
}
