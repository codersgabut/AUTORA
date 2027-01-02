package id.sarama.autora

import id.sarama.autora.data.MotorAction
import id.sarama.autora.voice.AutoraVoiceCommandEngine
import id.sarama.autora.voice.VoiceCommandOutcome
import id.sarama.autora.voice.VoiceOutcomeCategory
import id.sarama.autora.voice.VoiceVehicleContext
import id.sarama.autora.voice.VoiceVehicleProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoraVoiceCommandEngineTest {

    private fun motorCtx(
        isConnected: Boolean = true,
        isHardwareMismatch: Boolean = false,
        isEngineRunning: Boolean = false,
        ignitionOn: Boolean = false,
        lockModeAman: Boolean = true,
        hasBatteryAdc: Boolean = true,
        hasBle: Boolean = true,
        batteryVolts: Float? = 12.7f,
        moduleTempC: Float? = 35.2f,
        warmUpRunning: Boolean = false,
        hasParkingSpot: Boolean = true,
        parkingNote: String = "Basemen B2 dekat lift",
        parkingAgeMinutes: Long? = 45L,
        oilDaysRemaining: Long? = 12L,
        stnkDaysRemaining: Long? = 40L
    ) = VoiceVehicleContext(
        isCarMode = false,
        vehicleName = "NMAX",
        isConnected = isConnected,
        isHardwareMismatch = isHardwareMismatch,
        isEngineRunning = isEngineRunning,
        ignitionOn = ignitionOn,
        lockModeAman = lockModeAman,
        hasBatteryAdc = hasBatteryAdc,
        hasBle = hasBle,
        batteryVolts = batteryVolts,
        moduleTempC = moduleTempC,
        warmUpRunning = warmUpRunning,
        warmUpRemainingSeconds = if (warmUpRunning) 120 else 0,
        hasParkingSpot = hasParkingSpot,
        parkingNote = parkingNote,
        parkingAgeMinutes = parkingAgeMinutes,
        oilDaysRemaining = oilDaysRemaining,
        oilDueLabel = "14 Jan 2027",
        stnkDaysRemaining = stnkDaysRemaining,
        stnkDueLabel = "11 Feb 2027",
        availableVehicles = listOf(
            VoiceVehicleProfile(1L, "NMAX", isCar = false),
            VoiceVehicleProfile(2L, "Honda Brio", isCar = true)
        )
    )

    private fun carCtx(
        isConnected: Boolean = true,
        isHardwareMismatch: Boolean = false,
        isEngineRunning: Boolean = false,
        ignitionOn: Boolean = false,
        carDoorsLocked: Boolean = true,
        carAcOn: Boolean = false,
        carHandbrakeOn: Boolean = true,
        carRemoteStartAllowed: Boolean = true,
        carAntiBegalOn: Boolean = true,
        batteryVolts: Float? = 12.6f,
        moduleTempC: Float? = 37.0f
    ) = VoiceVehicleContext(
        isCarMode = true,
        vehicleName = "Honda Brio",
        isConnected = isConnected,
        isHardwareMismatch = isHardwareMismatch,
        isEngineRunning = isEngineRunning,
        ignitionOn = ignitionOn,
        carDoorsLocked = carDoorsLocked,
        carAcOn = carAcOn,
        carHandbrakeOn = carHandbrakeOn,
        carRemoteStartAllowed = carRemoteStartAllowed,
        carAntiBegalOn = carAntiBegalOn,
        batteryVolts = batteryVolts,
        moduleTempC = moduleTempC,
        availableVehicles = listOf(
            VoiceVehicleProfile(1L, "NMAX", isCar = false),
            VoiceVehicleProfile(2L, "Honda Brio", isCar = true)
        )
    )

    @Test
    fun motorBasicCommands_executeDirectlyWithoutConfirmation() {
        val ctx = motorCtx()

        val lock = AutoraVoiceCommandEngine.interpret("kunci motor", ctx)
        assertTrue(lock is VoiceCommandOutcome.ExecuteMotorAction)
        assertEquals(MotorAction.MODE_AMAN, (lock as VoiceCommandOutcome.ExecuteMotorAction).action)
        assertTrue(lock.spokenReply.contains("NMAX"))

        val unlock = AutoraVoiceCommandEngine.interpret("buka kunci dong", ctx)
        assertEquals(MotorAction.MODE_NORMAL, (unlock as VoiceCommandOutcome.ExecuteMotorAction).action)

        val start = AutoraVoiceCommandEngine.interpret("tolong nyalain mesin sekarang", ctx)
        assertEquals(MotorAction.DIRECT_START, (start as VoiceCommandOutcome.ExecuteMotorAction).action)

        val ign = AutoraVoiceCommandEngine.interpret("nyalakan kontak", ctx)
        assertEquals(MotorAction.IGNITION_ON, (ign as VoiceCommandOutcome.ExecuteMotorAction).action)

        val find = AutoraVoiceCommandEngine.interpret("cari motor", ctx)
        assertEquals(MotorAction.FIND_VEHICLE, (find as VoiceCommandOutcome.ExecuteMotorAction).action)

        val panic = AutoraVoiceCommandEngine.interpret("mode panik darurat", ctx)
        assertEquals(MotorAction.PANIC_ALARM, (panic as VoiceCommandOutcome.ExecuteMotorAction).action)

        val silent = AutoraVoiceCommandEngine.interpret("mode senyap", ctx)
        assertTrue((silent as VoiceCommandOutcome.ToggleSilenceMode).targetEnable)

        val loud = AutoraVoiceCommandEngine.interpret("matikan mode senyap", ctx)
        assertFalse((loud as VoiceCommandOutcome.ToggleSilenceMode).targetEnable)

        val keylessOn = AutoraVoiceCommandEngine.interpret("aktifkan keyless", ctx)
        assertTrue((keylessOn as VoiceCommandOutcome.ToggleKeyless).targetEnable)

        val valetOn = AutoraVoiceCommandEngine.interpret("mode bengkel aktif", ctx)
        assertTrue((valetOn as VoiceCommandOutcome.ToggleValetMode).targetEnable)

        val sleepEsp8266 = AutoraVoiceCommandEngine.interpret("hemat daya", motorCtx(hasBle = false))
        assertEquals(MotorAction.SLEEP, (sleepEsp8266 as VoiceCommandOutcome.ExecuteMotorAction).action)
    }

    @Test
    fun carBasicCommands_executeDirectlyWithoutConfirmation() {
        val ctx = carCtx()

        assertEquals(MotorAction.CAR_LOCK, (AutoraVoiceCommandEngine.interpret("kunci pintu", ctx) as VoiceCommandOutcome.ExecuteMotorAction).action)
        assertEquals(MotorAction.CAR_UNLOCK, (AutoraVoiceCommandEngine.interpret("buka pintu", ctx) as VoiceCommandOutcome.ExecuteMotorAction).action)
        assertEquals(MotorAction.CAR_ENGINE_START, (AutoraVoiceCommandEngine.interpret("hidupin mobil", ctx) as VoiceCommandOutcome.ExecuteMotorAction).action)
        assertEquals(MotorAction.CAR_AC_ON, (AutoraVoiceCommandEngine.interpret("nyalakan ACC", ctx) as VoiceCommandOutcome.ExecuteMotorAction).action)
        assertEquals(MotorAction.CAR_AC_OFF, (AutoraVoiceCommandEngine.interpret("matikan audio", ctx) as VoiceCommandOutcome.ExecuteMotorAction).action)
        assertEquals(MotorAction.CAR_DOOR_HAZARD_ON, (AutoraVoiceCommandEngine.interpret("hazard pintu aktif", ctx) as VoiceCommandOutcome.ExecuteMotorAction).action)
        assertEquals(MotorAction.CAR_DOOR_HAZARD_OFF, (AutoraVoiceCommandEngine.interpret("matikan hazard pintu", ctx) as VoiceCommandOutcome.ExecuteMotorAction).action)
        assertEquals(MotorAction.CAR_AUTOLOCK_ON, (AutoraVoiceCommandEngine.interpret("aktifkan kunci otomatis", ctx) as VoiceCommandOutcome.ExecuteMotorAction).action)
        assertEquals(MotorAction.CAR_RETAINED_ACC_ON, (AutoraVoiceCommandEngine.interpret("acc tetap hidup on", ctx) as VoiceCommandOutcome.ExecuteMotorAction).action)
        assertEquals(MotorAction.CAR_HANDBRAKE_UNLOCK_ON, (AutoraVoiceCommandEngine.interpret("buka rem tangan on", ctx) as VoiceCommandOutcome.ExecuteMotorAction).action)
        assertEquals(MotorAction.CAR_ALARM_STOP, (AutoraVoiceCommandEngine.interpret("hentikan alarm", ctx) as VoiceCommandOutcome.ExecuteMotorAction).action)
    }

    @Test
    fun warmUpParsing_supportsDefaultsDigitsWordsAndClamping() {
        val motorDefault = AutoraVoiceCommandEngine.interpret("panaskan mesin", motorCtx())
        assertEquals(3, (motorDefault as VoiceCommandOutcome.StartWarmUp).minutes)

        val carDefault = AutoraVoiceCommandEngine.interpret("panasin mobil", carCtx())
        assertEquals(5, (carDefault as VoiceCommandOutcome.StartWarmUp).minutes)

        val digits = AutoraVoiceCommandEngine.interpret("panasin mobil 7 menit", carCtx())
        assertEquals(7, (digits as VoiceCommandOutcome.StartWarmUp).minutes)

        val words = AutoraVoiceCommandEngine.interpret("panaskan motor sepuluh menit", motorCtx())
        assertEquals(10, (words as VoiceCommandOutcome.StartWarmUp).minutes)

        val clamped = AutoraVoiceCommandEngine.interpret("panaskan 30 menit", carCtx())
        assertEquals(15, (clamped as VoiceCommandOutcome.StartWarmUp).minutes)

        val extend = AutoraVoiceCommandEngine.interpret("perpanjang pemanasan", motorCtx(warmUpRunning = true))
        assertTrue(extend is VoiceCommandOutcome.ExtendWarmUp)

        val cancel = AutoraVoiceCommandEngine.interpret("batalkan pemanasan", motorCtx(warmUpRunning = true))
        assertTrue(cancel is VoiceCommandOutcome.CancelWarmUpKeepRunning)
    }

    @Test
    fun motorAndCarFeatures_areStrictlyIsolatedWithFriendlyReplies() {
        val accOnMotor = AutoraVoiceCommandEngine.interpret("nyalakan ACC", motorCtx())
        assertTrue(accOnMotor is VoiceCommandOutcome.SpeakOnly)
        assertEquals(VoiceOutcomeCategory.UNAVAILABLE, accOnMotor.category)
        assertTrue(accOnMotor.spokenReply.contains("mobil", ignoreCase = true))

        val hazardOnMotor = AutoraVoiceCommandEngine.interpret("aktifkan hazard pintu", motorCtx())
        assertTrue(hazardOnMotor is VoiceCommandOutcome.SpeakOnly)
        assertEquals(VoiceOutcomeCategory.UNAVAILABLE, hazardOnMotor.category)

        val sleepOnCar = AutoraVoiceCommandEngine.interpret("hemat daya", carCtx())
        assertTrue(sleepOnCar is VoiceCommandOutcome.SpeakOnly)
        assertEquals(VoiceOutcomeCategory.INFO, sleepOnCar.category)

        val doorUnlockOnMotor = AutoraVoiceCommandEngine.interpret("buka pintu", motorCtx())
        assertEquals(MotorAction.MODE_NORMAL, (doorUnlockOnMotor as VoiceCommandOutcome.ExecuteMotorAction).action)
        assertTrue(doorUnlockOnMotor.spokenReply.contains("tidak memiliki pintu", ignoreCase = true))
    }

    @Test
    fun privacyAndSecurityActions_requireVerificationOrAreBlocked() {
        val vibOff = AutoraVoiceCommandEngine.interpret("matikan sensor getar", motorCtx())
        assertTrue(vibOff is VoiceCommandOutcome.RequiresOwnerVerification)
        assertEquals(MotorAction.VIBRATION_SENSOR_OFF, (vibOff as VoiceCommandOutcome.RequiresOwnerVerification).action)

        val antiBegalOffCar = AutoraVoiceCommandEngine.interpret("matikan anti begal", carCtx())
        assertTrue(antiBegalOffCar is VoiceCommandOutcome.RequiresOwnerVerification)
        assertEquals(MotorAction.CAR_ANTI_BEGAL_OFF, (antiBegalOffCar as VoiceCommandOutcome.RequiresOwnerVerification).action)

        val vibOn = AutoraVoiceCommandEngine.interpret("aktifkan sensor getar", motorCtx())
        assertEquals(MotorAction.VIBRATION_SENSOR_ON, (vibOn as VoiceCommandOutcome.ExecuteMotorAction).action)

        listOf(
            "ubah pin darurat",
            "hapus remote",
            "cadangkan garasi",
            "reset perangkat",
            "kunci ponsel",
            "tampilkan nomor seri",
            "ganti pola aplikasi"
        ).forEach { phrase ->
            val result = AutoraVoiceCommandEngine.interpret(phrase, motorCtx())
            assertTrue("Expected SpeakOnly for '$phrase'", result is VoiceCommandOutcome.SpeakOnly)
            assertEquals("Expected PRIVACY_BLOCKED for '$phrase'", VoiceOutcomeCategory.PRIVACY_BLOCKED, result.category)
        }
    }

    @Test
    fun runningEngineShutdown_isBlockedForRoadSafety() {
        listOf("matikan mesin", "matikan motor", "kontak off").forEach { phrase ->
            val result = AutoraVoiceCommandEngine.interpret(phrase, motorCtx(isEngineRunning = true, ignitionOn = true))
            assertTrue(result is VoiceCommandOutcome.SpeakOnly)
            assertEquals(VoiceOutcomeCategory.SAFETY_BLOCKED, result.category)
            assertTrue(result.spokenReply.contains("keselamatan", ignoreCase = true))
        }

        val kontakOffWhenStopped = AutoraVoiceCommandEngine.interpret("kontak off", motorCtx(isEngineRunning = false, ignitionOn = true))
        assertEquals(MotorAction.IGNITION_OFF, (kontakOffWhenStopped as VoiceCommandOutcome.ExecuteMotorAction).action)

        val lockWhileMotorRunning = AutoraVoiceCommandEngine.interpret("mode aman", motorCtx(isEngineRunning = true, ignitionOn = true))
        assertEquals(VoiceOutcomeCategory.SAFETY_BLOCKED, lockWhileMotorRunning.category)
    }

    @Test
    fun offlineQueriesAndGarageSwitching_workWhenDisconnected() {
        val offline = motorCtx(isConnected = false)

        val park = AutoraVoiceCommandEngine.interpret("dimana parkir", offline)
        assertTrue(park is VoiceCommandOutcome.OpenParkingSheet)
        assertTrue(park.spokenReply.contains("Basemen B2", ignoreCase = true))

        val maintenance = AutoraVoiceCommandEngine.interpret("kapan ganti oli", offline)
        assertEquals(VoiceOutcomeCategory.INFO, maintenance.category)
        assertTrue(maintenance.spokenReply.contains("12 hari"))

        val help = AutoraVoiceCommandEngine.interpret("bisa apa saja", offline)
        assertEquals(VoiceOutcomeCategory.INFO, help.category)
        assertTrue(help.spokenReply.contains("NMAX"))

        val switchCar = AutoraVoiceCommandEngine.interpret("pindah ke Brio", offline)
        assertTrue(switchCar is VoiceCommandOutcome.SelectVehicle)
        assertEquals(2L, (switchCar as VoiceCommandOutcome.SelectVehicle).motorId)

        val switchMode = AutoraVoiceCommandEngine.interpret("ganti ke mode mobil", offline)
        assertTrue((switchMode as VoiceCommandOutcome.SwitchVehicleMode).targetIsCar)

        val lockedWhenOffline = AutoraVoiceCommandEngine.interpret("kunci motor", offline)
        assertEquals(VoiceOutcomeCategory.UNAVAILABLE, lockedWhenOffline.category)

        val mismatch = AutoraVoiceCommandEngine.interpret("kunci motor", motorCtx(isHardwareMismatch = true))
        assertEquals(VoiceOutcomeCategory.UNAVAILABLE, mismatch.category)
    }

    @Test
    fun telemetryReplies_formatIndonesianUnitsAndHandleMissingAdc() {
        val batt = AutoraVoiceCommandEngine.interpret("cek aki", motorCtx(batteryVolts = 12.7f))
        assertEquals(VoiceOutcomeCategory.INFO, batt.category)
        assertTrue(batt.spokenReply.contains("12,7 volt"))
        assertTrue(batt.spokenReply.contains("sehat", ignoreCase = true))

        val noAdc = AutoraVoiceCommandEngine.interpret("cek aki", motorCtx(hasBatteryAdc = false, batteryVolts = null))
        assertEquals(VoiceOutcomeCategory.INFO, noAdc.category)
        assertTrue(noAdc.spokenReply.contains("belum mendukung", ignoreCase = true))

        val temp = AutoraVoiceCommandEngine.interpret("suhu berapa", carCtx(moduleTempC = 36.6f))
        assertEquals(VoiceOutcomeCategory.INFO, temp.category)
        assertTrue(temp.spokenReply.contains("37 derajat Celsius"))
    }

    @Test
    fun auditRegressions_preventCollisionsAndHandleOfflineAndWarmUp() {
        val maintenanceWithCarName = AutoraVoiceCommandEngine.interpret("kapan ganti oli Brio", motorCtx())
        assertTrue(maintenanceWithCarName is VoiceCommandOutcome.SpeakOnly)
        assertEquals(VoiceOutcomeCategory.INFO, maintenanceWithCarName.category)
        assertTrue(maintenanceWithCarName.spokenReply.contains("12 hari"))

        val modeServis = AutoraVoiceCommandEngine.interpret("aktifkan mode servis", motorCtx())
        assertTrue(modeServis is VoiceCommandOutcome.ToggleValetMode)
        assertTrue((modeServis as VoiceCommandOutcome.ToggleValetMode).targetEnable)

        val whereOffline = AutoraVoiceCommandEngine.interpret("dimana motor saya", motorCtx(isConnected = false))
        assertTrue(whereOffline is VoiceCommandOutcome.OpenParkingSheet)
        assertTrue(whereOffline.spokenReply.contains("Basemen B2", ignoreCase = true))

        val whereOnline = AutoraVoiceCommandEngine.interpret("dimana motor saya", motorCtx(isConnected = true))
        assertTrue(whereOnline is VoiceCommandOutcome.ExecuteMotorAction)
        assertEquals(MotorAction.FIND_VEHICLE, (whereOnline as VoiceCommandOutcome.ExecuteMotorAction).action)

        val warmUpRepeat = AutoraVoiceCommandEngine.interpret("panaskan mesin", motorCtx(warmUpRunning = true))
        assertTrue(warmUpRepeat is VoiceCommandOutcome.SpeakOnly)
        assertEquals(VoiceOutcomeCategory.INFO, warmUpRepeat.category)
        assertTrue(warmUpRepeat.spokenReply.contains("2 menit"))
    }
}
