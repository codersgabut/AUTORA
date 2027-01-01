package id.sarama.autora

import id.sarama.autora.ui.screens.ANTI_BEGAL_OPTIONS
import id.sarama.autora.ui.screens.RF_ALWAYS_HOURS
import id.sarama.autora.ui.screens.RF_PHONE_REQUIRED
import id.sarama.autora.ui.screens.VIB_LEVEL_OPTIONS
import id.sarama.autora.ui.screens.remoteAccessOptions
import id.sarama.autora.ui.screens.vehicleLockedNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsOptionsTest {

    private fun accessValues(canLimitTime: Boolean, pinSet: Boolean) =
        remoteAccessOptions(isCar = false, canLimitTime = canLimitTime, emergencyPinSet = pinSet).map { it.value }

    @Test
    fun remoteAccess_offersTemporaryOnlyWithEmergencyPinAndSupport() {
        assertEquals(listOf(RF_ALWAYS_HOURS, 6, 24, 72, RF_PHONE_REQUIRED), accessValues(canLimitTime = true, pinSet = true))
        assertEquals(listOf(RF_ALWAYS_HOURS, RF_PHONE_REQUIRED), accessValues(canLimitTime = true, pinSet = false))
        assertEquals(listOf(RF_ALWAYS_HOURS, RF_PHONE_REQUIRED), accessValues(canLimitTime = false, pinSet = true))
    }

    @Test
    fun optionValues_matchWhatTheVehicleAccepts() {
        assertEquals(listOf(0, 10, 15, 20), ANTI_BEGAL_OPTIONS.map { it.value })
        assertEquals(listOf(1, 2, 3), VIB_LEVEL_OPTIONS.map { it.value })
        listOf(ANTI_BEGAL_OPTIONS, VIB_LEVEL_OPTIONS, remoteAccessOptions(true, true, true)).forEach { options ->
            assertEquals(options.size, options.map { it.testTag }.toSet().size)
            assertTrue(options.all { it.title.isNotBlank() })
        }
    }

    @Test
    fun lockedNote_onlyWhenDisconnected() {
        assertNull(vehicleLockedNote(isCar = true, connected = true))
        assertTrue(vehicleLockedNote(isCar = true, connected = false)!!.contains("mobil"))
        assertTrue(vehicleLockedNote(isCar = false, connected = false)!!.contains("motor"))
    }
}
