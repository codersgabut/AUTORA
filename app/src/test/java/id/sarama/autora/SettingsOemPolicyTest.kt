package id.sarama.autora

import id.sarama.autora.ui.screens.shouldShowTechnicianSection
import id.sarama.autora.viewmodel.FirmwareCapabilities
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsOemPolicyTest {

    private fun testCapabilities(
        hasBatteryAdc: Boolean = true,
        hasTempSensor: Boolean,
        hasLastAlarmReason: Boolean
    ) = FirmwareCapabilities(
        variant = null,
        badgeLabel = "TEST",
        hasBatteryAdc = hasBatteryAdc,
        hasTempSensor = hasTempSensor,
        hasLastAlarmReason = hasLastAlarmReason,
        hasRfNoPhone = false,
        hasBle = false,
        hasHandbrakeSensor = false
    )

    @Test
    fun technicianSection_visibleForMotorWithBatteryAdc() {
        val noDiagCaps = testCapabilities(
            hasBatteryAdc = true,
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
    fun technicianSection_hiddenForMotorEsp8266WithoutAdcOrDiagnostics() {
        val esp8266Caps = testCapabilities(
            hasBatteryAdc = false,
            hasTempSensor = false,
            hasLastAlarmReason = false
        )
        assertFalse(
            shouldShowTechnicianSection(
                isCar = false,
                capabilities = esp8266Caps,
                moduleTempHigh = false,
                lastAlarmReason = null,
                moduleResetReason = null
            )
        )
    }

    @Test
    fun technicianSection_visibleWhenCrankHistoryExists() {
        val noDiagCaps = testCapabilities(
            hasBatteryAdc = false,
            hasTempSensor = false,
            hasLastAlarmReason = false
        )
        assertTrue(
            shouldShowTechnicianSection(
                isCar = true,
                capabilities = noDiagCaps,
                moduleTempHigh = false,
                lastAlarmReason = null,
                moduleResetReason = null,
                hasCrankHistory = true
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
