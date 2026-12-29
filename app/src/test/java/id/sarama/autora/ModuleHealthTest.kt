package id.sarama.autora

import id.sarama.autora.data.ModuleHealth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleHealthTest {
    @Test
    fun `repeated crank reading is stored once and history is bounded`() {
        assertEquals(listOf(10.4f), ModuleHealth.addCrank(listOf(10.4f), 10.4f))
        val full = (1..20).fold(emptyList<Float>()) { h, i -> ModuleHealth.addCrank(h, i.toFloat()) }
        assertEquals(10, full.size)
        assertEquals(20f, full.last(), 0f)
    }

    @Test
    fun `battery is weak only after three low starts`() {
        assertFalse(ModuleHealth.isBatteryWeak(listOf(9.0f, 9.0f)))
        assertTrue(ModuleHealth.isBatteryWeak(listOf(10.5f, 9.4f, 9.3f, 9.2f)))
        assertFalse(ModuleHealth.isBatteryWeak(listOf(10.5f, 10.4f, 10.3f)))
    }

    @Test
    fun `power loss is reported only for a cold boot after a locked state`() {
        val locked = ModuleHealth.Seen(bootCount = 4, locked = true)
        assertTrue(ModuleHealth.powerLostWhileLocked(locked, 5, "power_on"))
        assertFalse(ModuleHealth.powerLostWhileLocked(locked, 4, "power_on"))
        assertFalse(ModuleHealth.powerLostWhileLocked(locked, 5, "sw"))
        assertFalse(ModuleHealth.powerLostWhileLocked(locked.copy(locked = false), 5, "power_on"))
        assertFalse(ModuleHealth.powerLostWhileLocked(null, 5, "power_on"))
    }
}
