package id.sarama.autora

import id.sarama.autora.ui.screens.MOTOR_ANTI_BEGAL_OEM_SEC
import id.sarama.autora.ui.screens.VIB_LEVEL_OPTIONS
import id.sarama.autora.ui.screens.motorKeylessOptions
import id.sarama.autora.ui.screens.remoteAccessOptions
import id.sarama.autora.ui.screens.vehicleLockedNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsOptionsTest {

    @Test
    fun remoteAccess_offersOnlyPhoneRequiredAndWithoutPhone() {
        for (isCar in listOf(false, true)) {
            val options = remoteAccessOptions(isCar = isCar)
            assertEquals(listOf(false, true), options.map { it.value })
            assertEquals(listOf("Wajib ponsel", "Tanpa ponsel"), options.map { it.title })
            assertEquals(options.size, options.map { it.testTag }.toSet().size)
            assertTrue(options.all { it.description.isNotBlank() })
        }
    }

    @Test
    fun motorKeylessOptions_matchThreeClearModes() {
        val full = motorKeylessOptions(supportsOpenOnly = true)
        assertEquals(listOf("Mati", "Buka Mode Aman", "Buka dan Nyalakan"), full.map { it.title })
        assertEquals(full.size, full.map { it.testTag }.toSet().size)
        assertTrue(full.all { it.description.isNotBlank() })

        val legacy = motorKeylessOptions(supportsOpenOnly = false)
        assertEquals(listOf("Mati", "Buka dan Nyalakan"), legacy.map { it.title })
    }

    @Test
    fun optionValues_matchWhatTheVehicleAccepts() {
        assertEquals(15, MOTOR_ANTI_BEGAL_OEM_SEC)
        assertEquals(listOf(1, 2, 3), VIB_LEVEL_OPTIONS.map { it.value })
        assertEquals(VIB_LEVEL_OPTIONS.size, VIB_LEVEL_OPTIONS.map { it.testTag }.toSet().size)
        assertTrue(VIB_LEVEL_OPTIONS.all { it.title.isNotBlank() })
    }

    @Test
    fun lockedNote_onlyWhenDisconnected() {
        assertNull(vehicleLockedNote(isCar = true, connected = true))
        assertTrue(vehicleLockedNote(isCar = true, connected = false)!!.contains("mobil"))
        assertTrue(vehicleLockedNote(isCar = false, connected = false)!!.contains("motor"))
    }
}
