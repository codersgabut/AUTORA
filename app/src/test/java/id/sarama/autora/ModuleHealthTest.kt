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

    @Test
    fun `parasitic drain requires at least two hours parked and significant drop`() {
        val t0 = 1_000_000L
        val parked = ModuleHealth.ParkedVoltage(volts = 12.6f, timestampMs = t0)
        val oneHour = t0 + 60 * 60 * 1000L
        val threeHours = t0 + 3 * 60 * 60 * 1000L

        assertEquals(null, ModuleHealth.detectParasiticDrain(null, 11.9f, threeHours))
        assertEquals(null, ModuleHealth.detectParasiticDrain(parked, 11.9f, oneHour))
        assertEquals(null, ModuleHealth.detectParasiticDrain(parked, 12.4f, threeHours))
        val drop = ModuleHealth.detectParasiticDrain(parked, 12.1f, threeHours)
        assertTrue(drop != null && drop >= 0.49f)
        assertEquals(null, ModuleHealth.detectParasiticDrain(parked.copy(volts = 10.0f), 9.0f, threeHours))
    }

    @Test
    fun `evaluateBatteryHealth maps conditions to healthy weakening or check now`() {
        val healthy = ModuleHealth.evaluateBatteryHealth(
            currentVolts = 12.6f,
            crankHistory = listOf(10.8f, 10.7f, 10.6f),
            chargingWeak = false,
            overcharge = false,
            parasiticDrainVolts = null,
            isCar = false
        )
        assertEquals(ModuleHealth.BatteryHealthLevel.HEALTHY, healthy.level)

        val weakening = ModuleHealth.evaluateBatteryHealth(
            currentVolts = 12.5f,
            crankHistory = listOf(10.1f, 10.0f, 10.0f),
            chargingWeak = false,
            overcharge = false,
            parasiticDrainVolts = null,
            isCar = false
        )
        assertEquals(ModuleHealth.BatteryHealthLevel.WEAKENING, weakening.level)

        val drainWarn = ModuleHealth.evaluateBatteryHealth(
            currentVolts = 12.2f,
            crankHistory = listOf(10.8f, 10.7f, 10.6f),
            chargingWeak = false,
            overcharge = false,
            parasiticDrainVolts = 0.35f,
            isCar = true
        )
        assertEquals(ModuleHealth.BatteryHealthLevel.WEAKENING, drainWarn.level)

        val checkOvercharge = ModuleHealth.evaluateBatteryHealth(
            currentVolts = 15.1f,
            crankHistory = emptyList(),
            chargingWeak = false,
            overcharge = true,
            parasiticDrainVolts = null,
            isCar = false
        )
        assertEquals(ModuleHealth.BatteryHealthLevel.CHECK_NOW, checkOvercharge.level)
        assertTrue(checkOvercharge.detail.contains("kiprok"))

        val checkWeakCharge = ModuleHealth.evaluateBatteryHealth(
            currentVolts = 12.2f,
            crankHistory = emptyList(),
            chargingWeak = true,
            overcharge = false,
            parasiticDrainVolts = null,
            isCar = true
        )
        assertEquals(ModuleHealth.BatteryHealthLevel.CHECK_NOW, checkWeakCharge.level)
        assertTrue(checkWeakCharge.detail.contains("alternator"))

        val checkDrain = ModuleHealth.evaluateBatteryHealth(
            currentVolts = 12.0f,
            crankHistory = emptyList(),
            chargingWeak = false,
            overcharge = false,
            parasiticDrainVolts = 0.50f,
            isCar = false
        )
        assertEquals(ModuleHealth.BatteryHealthLevel.CHECK_NOW, checkDrain.level)
    }

    @Test
    fun `formatOfflineSnapshot formats age lock state and optional battery voltage`() {
        val now = 1_700_000_000_000L
        assertEquals(null, ModuleHealth.formatOfflineSnapshot(null, now))
        assertEquals(null, ModuleHealth.formatOfflineSnapshot(ModuleHealth.LastVehicleSnapshot(true, 12.6f, 0L), now))

        val justNow = ModuleHealth.LastVehicleSnapshot(locked = true, batteryVolts = 12.6f, timestampMs = now - 30_000L)
        assertEquals("Terakhir baru saja • Terkunci • 12.6 V", ModuleHealth.formatOfflineSnapshot(justNow, now))

        val minsAgo = ModuleHealth.LastVehicleSnapshot(locked = false, batteryVolts = 12.4f, timestampMs = now - 15 * 60_000L)
        assertEquals("Terakhir 15 mnt lalu • Terbuka • 12.4 V", ModuleHealth.formatOfflineSnapshot(minsAgo, now))

        val hoursNoVolt = ModuleHealth.LastVehicleSnapshot(locked = true, batteryVolts = null, timestampMs = now - 3 * 3_600_000L)
        assertEquals("Terakhir 3 jam lalu • Terkunci", ModuleHealth.formatOfflineSnapshot(hoursNoVolt, now))

        val daysLowVolt = ModuleHealth.LastVehicleSnapshot(locked = true, batteryVolts = 0.0f, timestampMs = now - 2 * 86_400_000L)
        assertEquals("Terakhir 2 hari lalu • Terkunci", ModuleHealth.formatOfflineSnapshot(daysLowVolt, now))
    }

    @Test
    fun `shouldPersistSnapshot throttles unchanged readings and saves meaningful changes`() {
        val t0 = 10_000_000L
        val base = ModuleHealth.LastVehicleSnapshot(locked = true, batteryVolts = 12.6f, timestampMs = t0)

        assertTrue(ModuleHealth.shouldPersistSnapshot("", null, "veh1", base))
        assertTrue(ModuleHealth.shouldPersistSnapshot("veh1", base, "veh2", base))
        assertTrue(ModuleHealth.shouldPersistSnapshot("veh1", base, "veh1", base.copy(locked = false)))
        assertFalse(
            ModuleHealth.shouldPersistSnapshot(
                "veh1",
                base,
                "veh1",
                base.copy(batteryVolts = 12.5f, timestampMs = t0 + 10_000L)
            )
        )
        assertTrue(
            ModuleHealth.shouldPersistSnapshot(
                "veh1",
                base,
                "veh1",
                base.copy(batteryVolts = 12.3f, timestampMs = t0 + 10_000L)
            )
        )
        assertTrue(
            ModuleHealth.shouldPersistSnapshot(
                "veh1",
                base,
                "veh1",
                base.copy(batteryVolts = 12.6f, timestampMs = t0 + 60_000L)
            )
        )
        assertTrue(
            ModuleHealth.shouldPersistSnapshot(
                "veh1",
                base,
                "veh1",
                base.copy(batteryVolts = null, timestampMs = t0 + 10_000L)
            )
        )
    }
}
