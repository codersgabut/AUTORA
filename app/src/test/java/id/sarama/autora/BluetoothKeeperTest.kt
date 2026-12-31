package id.sarama.autora

import id.sarama.autora.network.LendingStatus
import id.sarama.autora.network.ModuleSafety
import id.sarama.autora.network.RF_NO_PHONE_ALWAYS_MIN
import id.sarama.autora.network.RemoteAccess
import id.sarama.autora.network.basicRemoteAccess
import id.sarama.autora.network.remoteAccess
import id.sarama.autora.network.ModuleTelemetryParser
import id.sarama.autora.network.MotorBleClient
import id.sarama.autora.network.SimpleJsonParser
import id.sarama.autora.service.MotorDiscoveryService
import id.sarama.autora.ui.screens.remoteSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BluetoothKeeperTest {

    @Test
    fun `scan limiter never starts a fifth scan inside thirty seconds`() {
        assertEquals(0L, MotorBleClient.scanWaitMs(emptyList(), 100_000L))
        assertEquals(0L, MotorBleClient.scanWaitMs(listOf(80_000L, 85_000L, 90_000L), 100_000L))
        assertEquals(10_000L, MotorBleClient.scanWaitMs(listOf(80_000L, 85_000L, 90_000L, 95_000L), 100_000L))
        assertEquals(0L, MotorBleClient.scanWaitMs(listOf(60_000L, 85_000L, 90_000L, 95_000L), 100_000L))
    }

    @Test
    fun `reconnect is tight while engine may be running and relaxed when parked`() {
        assertEquals(1_500L, MotorDiscoveryService.computeBleRetryDelayMs(40, urgent = true))
        assertEquals(5_000L, MotorDiscoveryService.computeBleRetryDelayMs(1, urgent = false))
        assertEquals(60_000L, MotorDiscoveryService.computeBleRetryDelayMs(40, urgent = false))
        assertEquals(2_000L, MotorDiscoveryService.computeBleRetryDelayMs(1, urgent = false, keylessActive = true))
        assertEquals(2_000L, MotorDiscoveryService.computeBleRetryDelayMs(20, urgent = false, keylessActive = true))
        assertEquals(2_000L, MotorDiscoveryService.computeBleRetryDelayMs(80, urgent = false, keylessActive = true))
    }

    @Test
    fun `passive ble reconnect activates only for known keyless module when not urgent`() {
        assertFalse(MotorDiscoveryService.shouldUsePassiveBleReconnect(0, urgent = false, keylessActive = true, hasKnownAddress = true))
        assertFalse(MotorDiscoveryService.shouldUsePassiveBleReconnect(1, urgent = false, keylessActive = true, hasKnownAddress = true))
        assertTrue(MotorDiscoveryService.shouldUsePassiveBleReconnect(2, urgent = false, keylessActive = true, hasKnownAddress = true))
        assertTrue(MotorDiscoveryService.shouldUsePassiveBleReconnect(10, urgent = false, keylessActive = true, hasKnownAddress = true))
        assertFalse(MotorDiscoveryService.shouldUsePassiveBleReconnect(5, urgent = true, keylessActive = true, hasKnownAddress = true))
        assertFalse(MotorDiscoveryService.shouldUsePassiveBleReconnect(5, urgent = false, keylessActive = false, hasKnownAddress = true))
        assertFalse(MotorDiscoveryService.shouldUsePassiveBleReconnect(5, urgent = false, keylessActive = true, hasKnownAddress = false))
        assertFalse(MotorDiscoveryService.shouldUsePassiveBleReconnect(5, urgent = false, keylessActive = true, hasKnownAddress = true, multiVehicle = true))
    }

    @Test
    fun `vehicle auto switch only runs when disconnected parked not urgent with multiple ble vehicles`() {
        assertTrue(MotorDiscoveryService.shouldAllowVehicleAutoSwitch(linked = false, ignitionOn = false, urgent = false, bleVehicleCount = 2))
        assertTrue(MotorDiscoveryService.shouldAllowVehicleAutoSwitch(linked = false, ignitionOn = false, urgent = false, bleVehicleCount = 3))
        assertFalse(MotorDiscoveryService.shouldAllowVehicleAutoSwitch(linked = false, ignitionOn = false, urgent = false, bleVehicleCount = 1))
        assertFalse(MotorDiscoveryService.shouldAllowVehicleAutoSwitch(linked = true, ignitionOn = false, urgent = false, bleVehicleCount = 2))
        assertFalse(MotorDiscoveryService.shouldAllowVehicleAutoSwitch(linked = false, ignitionOn = true, urgent = false, bleVehicleCount = 2))
        assertFalse(MotorDiscoveryService.shouldAllowVehicleAutoSwitch(linked = false, ignitionOn = false, urgent = true, bleVehicleCount = 2))
    }

    private fun push(raw: String) = ModuleTelemetryParser.parseStatusPush(
        jsonObj = SimpleJsonParser.parse(raw) as Map<*, *>, rawPayload = raw, ip = "BLE", wsPort = 0
    ).statusPush

    private fun motor(cut: Int, loan: Int, anti: Int = 15) =
        """{"type":"status","vehicleType":"motor","code":"ON","kontak":true,"engineOn":true,"modeAman":false,"antiBegalKeySec":$anti,"cutSec":$cut,"loanMin":$loan,"rollCount":1}"""

    @Test
    fun `lost link warning says when the engine will stop`() {
        val armed = ModuleSafety.from(push(motor(cut = 60, loan = 0)))
        assertTrue(armed.willCutEngine)
        assertTrue(armed.connectionLostReason("Vario", ignitionOn = true).contains("70 detik"))
    }

    @Test
    fun `no engine stop warning when lent out disabled or anti begal off`() {
        assertFalse(ModuleSafety.from(push(motor(cut = 60, loan = 300))).willCutEngine)
        assertFalse(ModuleSafety.from(push(motor(cut = 0, loan = 0))).willCutEngine)
        assertFalse(ModuleSafety.from(push(motor(cut = 60, loan = 0, anti = 0))).willCutEngine)
    }

    @Test
    fun `loan status is unknown on older firmware`() {
        val old = push("""{"type":"status","vehicleType":"motor","code":"ON","kontak":true,"cutSec":60}""")
        assertNull(old.lending?.loanMin)
        assertEquals(300, push(motor(cut = 60, loan = 300)).lending?.loanMin)
    }

    private fun rf(pin: Boolean, allow: Boolean, car: Boolean = false) = ModuleSafety.from(
        push("""{"type":"status","vehicleType":"${if (car) "car" else "motor"}","code":"OFF","kontak":false,"emergPinSet":$pin,"rfAllowNoPhone":$allow}""")
    ).lowBatteryAdvice(10, ignitionOn = false)

    @Test
    fun `low phone battery explains how to open without phone`() {
        assertTrue(rf(pin = true, allow = false).contains("tahan tombol starter 4 detik"))
        assertTrue(rf(pin = true, allow = false, car = true).contains("injak rem"))
        assertTrue(rf(pin = false, allow = false).contains("belum dibuat"))
        assertTrue(rf(pin = true, allow = true).contains("tanpa ponsel"))
        assertFalse(rf(pin = true, allow = false).contains("Remote"))
        assertFalse(ModuleSafety().lowBatteryAdvice(10, ignitionOn = false).contains("belum dibuat"))
    }

    @Test
    fun `owner with only a restricted basic remote is told to use the PIN`() {
        fun advice(rollMask: Int, basicAllowed: Boolean) = ModuleSafety.from(
            push(
                """{"type":"status","vehicleType":"motor","code":"OFF","kontak":false,"emergPinSet":true,"rfAllowNoPhone":true,""" +
                    """"rfNoPhoneMin":65535,"guestPinMin":0,"rollCount":$rollMask,"rfSetara":true,"rfBiasaBebas":$basicAllowed,"rfMask":15,"rollMask":$rollMask}"""
            )
        ).lowBatteryAdvice(10, ignitionOn = false)
        assertTrue(advice(rollMask = 0, basicAllowed = false).contains("tahan tombol starter 4 detik"))
        assertTrue(advice(rollMask = 0, basicAllowed = true).contains("tanpa ponsel"))
        assertTrue(advice(rollMask = 1, basicAllowed = false).contains("tanpa ponsel"))
    }

    @Test
    fun `remote access shown in the app follows the module rule`() {
        val module = LendingStatus(basicRemoteEqual = true)
        val always = module.copy(rfNoPhoneMin = RF_NO_PHONE_ALWAYS_MIN)
        val sixHours = module.copy(rfNoPhoneMin = 360)
        // Tanpa PIN Darurat, modul tidak membatasi remote supaya pemilik tidak terkunci di luar
        assertEquals(RemoteAccess.ALWAYS, remoteAccess(rfAllowNoPhone = false, emergencyPinSet = false, lending = module))
        assertEquals(RemoteAccess.PHONE_REQUIRED, remoteAccess(rfAllowNoPhone = false, emergencyPinSet = true, lending = module))
        assertEquals(RemoteAccess.ALWAYS, remoteAccess(rfAllowNoPhone = true, emergencyPinSet = true, lending = always))
        assertEquals(RemoteAccess.TEMPORARY, remoteAccess(rfAllowNoPhone = true, emergencyPinSet = true, lending = sixHours))
        // Firmware lama: remote biasa tetap butuh HP, dan izin tanpa ponsel tidak punya batas waktu
        assertEquals(RemoteAccess.PHONE_REQUIRED, remoteAccess(rfAllowNoPhone = false, emergencyPinSet = false, lending = null))
        assertEquals(RemoteAccess.ALWAYS, remoteAccess(rfAllowNoPhone = true, emergencyPinSet = false, lending = null))
    }

    @Test
    fun `basic remote has its own permission`() {
        val limited = LendingStatus(basicRemoteEqual = true, basicWithoutPhone = false, rfNoPhoneMin = RF_NO_PHONE_ALWAYS_MIN)
        val open = limited.copy(basicWithoutPhone = true)
        fun access(allow: Boolean, pin: Boolean, lending: LendingStatus?) = basicRemoteAccess(allow, pin, lending)
        assertEquals(RemoteAccess.PHONE_REQUIRED, access(allow = true, pin = true, lending = limited))
        assertEquals(RemoteAccess.ALWAYS, access(allow = true, pin = true, lending = open))
        assertEquals(RemoteAccess.PHONE_REQUIRED, access(allow = false, pin = true, lending = open))
        // Tanpa PIN Darurat modul tidak membatasi remote apa pun
        assertEquals(RemoteAccess.ALWAYS, access(allow = false, pin = false, lending = limited))
        // Firmware lama: mengikuti pilihan yang berlaku untuk semua remote
        assertEquals(RemoteAccess.ALWAYS, access(allow = true, pin = true, lending = open.copy(basicWithoutPhone = null)))
        assertFalse(open.copy(basicWithoutPhone = null).supportsTwoBasicRemotes)
    }

    @Test
    fun `closed remote menu still tells what is registered`() {
        assertEquals("Utama + Cadangan · wajib dengan ponsel", remoteSummary(true, main = true, spare = true, access = RemoteAccess.PHONE_REQUIRED))
        assertEquals("Cadangan terdaftar · boleh tanpa ponsel", remoteSummary(true, main = false, spare = true, access = RemoteAccess.ALWAYS))
        assertEquals("Belum ada. Ketuk untuk menambah", remoteSummary(true, main = false, spare = false, access = RemoteAccess.ALWAYS))
        assertEquals("Ketuk untuk melihat", remoteSummary(true, main = null, spare = false, access = null))
        assertEquals("Hubungkan kendaraan dulu", remoteSummary(false, main = true, spare = true, access = RemoteAccess.ALWAYS))
    }

    @Test
    fun `registered rolling remotes are known one by one`() {
        val onlySpare = LendingStatus(rollCount = 1, rollMask = 2)
        assertFalse(onlySpare.isRollingRegistered(1))
        assertTrue(onlySpare.isRollingRegistered(2))
        val old = LendingStatus(rollCount = 1)
        assertTrue(old.isRollingRegistered(1))
        assertFalse(old.isRollingRegistered(2))
    }
}
