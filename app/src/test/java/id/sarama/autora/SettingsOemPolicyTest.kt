package id.sarama.autora

import id.sarama.autora.ui.screens.shouldShowTechnicianSection
import id.sarama.autora.viewmodel.FirmwareCapabilities
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsOemPolicyTest {

    private fun testCapabilities(
        hasTempSensor: Boolean,
        hasLastAlarmReason: Boolean
    ) = FirmwareCapabilities(
        variant = null,
        badgeLabel = "TEST",
        hasBatteryAdc = true,
        hasTempSensor = hasTempSensor,
        hasLastAlarmReason = hasLastAlarmReason,
        hasRfNoPhone = false,
        hasBle = false,
        hasHandbrakeSensor = false
    )

    @Test
    fun technicianSection_alwaysVisibleForMotor() {
        val noDiagCaps = testCapabilities(
            hasTempSensor = false,
            hasLastAlarmReason = false
        )
        assertTrue(
            shouldShowTechnicianSection(
                isCar = false,
                capabilities = noDiagCaps,
                moduleTempHigh = false,
                lastAlarmReason = null,
                moduleResetReason = null
            )
        )
    }

    @Test
    fun technicianSection_hiddenForCarWhenNoDiagnosticsPresent() {
        val caps = testCapabilities(
            hasTempSensor = true,
            hasLastAlarmReason = true
        )
        assertFalse(
            shouldShowTechnicianSection(
                isCar = true,
                capabilities = caps,
                moduleTempHigh = false,
                lastAlarmReason = null,
                moduleResetReason = null
            )
        )
    }

    @Test
    fun technicianSection_visibleForCarWhenTempAlarmOrResetExists() {
        val caps = testCapabilities(
            hasTempSensor = true,
            hasLastAlarmReason = true
        )
        assertTrue(
            shouldShowTechnicianSection(
                isCar = true,
                capabilities = caps,
                moduleTempHigh = true,
                lastAlarmReason = null,
                moduleResetReason = null
            )
        )
        assertTrue(
            shouldShowTechnicianSection(
                isCar = true,
                capabilities = caps,
                moduleTempHigh = false,
                lastAlarmReason = "door",
                moduleResetReason = null
            )
        )
        assertTrue(
            shouldShowTechnicianSection(
                isCar = true,
                capabilities = caps,
                moduleTempHigh = false,
                lastAlarmReason = null,
                moduleResetReason = "BROWNOUT"
            )
        )
    }
}
