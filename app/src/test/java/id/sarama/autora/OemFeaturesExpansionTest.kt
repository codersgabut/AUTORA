package id.sarama.autora

import id.sarama.autora.data.DiagnosticAction
import id.sarama.autora.data.DiagnosticInput
import id.sarama.autora.data.DiagnosticSeverity
import id.sarama.autora.data.GarageBackupCodec
import id.sarama.autora.data.GarageBackupDecodeResult
import id.sarama.autora.data.GarageBackupPayload
import id.sarama.autora.data.GarageBackupPreferences
import id.sarama.autora.data.GarageBackupVehicle
import id.sarama.autora.data.MotorAction
import id.sarama.autora.data.MotorEntity
import id.sarama.autora.data.ParkingSpot
import id.sarama.autora.data.SmartDiagnosticEngine
import id.sarama.autora.data.VehicleMaintenancePolicy
import id.sarama.autora.network.ModuleTelemetryParser
import id.sarama.autora.network.ParkingLocationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OemFeaturesExpansionTest {

    // -------------------------------------------------------------------------
    // Feature 1: Catatan & Foto Area Parkir
    // -------------------------------------------------------------------------

    @Test
    fun parkingPhoto_keptWithinSameSpotAndMarkedForDeletionWhenMovedFar() {
        val existing = ParkingSpot(
            latitude = -6.200000,
            longitude = 106.816666,
            accuracyMeters = 4f,
            savedAtMs = 1_700_000_000_000L,
            motorName = "NMAX",
            note = "Basement B1",
            photoPath = "/data/user/0/id.sarama.autora/files/parking/motor.jpg"
        )

        // ~11 meter drift -> keep photo, do not delete
        val (keptPath, deletedSame) = ParkingLocationHelper.resolveParkingPhotoForNewFix(
            existingSpot = existing,
            newLat = -6.200100,
            newLng = 106.816666
        )
        assertEquals(existing.photoPath, keptPath)
        assertNull(deletedSame)

        // ~111 meter move -> clear photo and return stale path to delete
        val (clearedPath, deletedFar) = ParkingLocationHelper.resolveParkingPhotoForNewFix(
            existingSpot = existing,
            newLat = -6.201000,
            newLng = 106.816666
        )
        assertEquals("", clearedPath)
        assertEquals(existing.photoPath, deletedFar)

        // No existing spot -> empty & null
        val (emptyPath, deletedNone) = ParkingLocationHelper.resolveParkingPhotoForNewFix(
            existingSpot = null,
            newLat = -6.200000,
            newLng = 106.816666
        )
        assertEquals("", emptyPath)
        assertNull(deletedNone)
    }

    // -------------------------------------------------------------------------
    // Feature 2: Pengingat Servis, Ganti Oli & Pajak STNK + SmartDiagnosticEngine
    // -------------------------------------------------------------------------

    @Test
    fun maintenancePolicy_addMonthsClampsMonthEndAndLeapYear() {
        assertEquals("2026-02-28", VehicleMaintenancePolicy.addMonthsIso("2026-01-31", 1))
        assertEquals("2024-02-29", VehicleMaintenancePolicy.addMonthsIso("2024-01-31", 1))
        assertEquals("2027-02-28", VehicleMaintenancePolicy.addYearsIso("2024-02-29", 3))
        assertEquals("2027-03-15", VehicleMaintenancePolicy.addMonthsIso("2026-12-15", 3))
        assertNull(VehicleMaintenancePolicy.addMonthsIso("2026-02-30", 1))
    }

    @Test
    fun maintenancePolicy_evaluateBadgesAndActions() {
        val today = "2026-06-10"

        val overdueOil = MotorEntity(
            name = "NMAX",
            brandModel = "Yamaha",
            plateNumber = "B 1234 AA",
            category = "Matic",
            lastOilChangeDate = "2026-04-01",
            oilIntervalMonths = 2, // due 2026-06-01 -> -9 days
            stnkDueDate = "2026-06-20" // +10 days
        )
        val statusOverdue = VehicleMaintenancePolicy.evaluate(overdueOil, todayIso = today)
        assertEquals("2026-06-01", statusOverdue.oilNextDueIso)
        assertEquals(-9, statusOverdue.oilDaysRemaining)
        assertTrue(statusOverdue.isOilDueSoon)
        assertEquals(10, statusOverdue.stnkDaysRemaining)
        assertTrue(statusOverdue.isStnkDueSoon)
        assertEquals("Oli Lewat", statusOverdue.compactBadgeLabel)

        val soonStnk = MotorEntity(
            name = "Brio",
            brandModel = "Honda",
            plateNumber = "B 5678 BB",
            category = "Mobil",
            lastOilChangeDate = "2026-05-01",
            oilIntervalMonths = 6, // due 2026-11-01
            stnkDueDate = "2026-06-15" // +5 days
        )
        val statusStnk = VehicleMaintenancePolicy.evaluate(soonStnk, todayIso = today)
        assertFalse(statusStnk.isOilDueSoon)
        assertTrue(statusStnk.isStnkDueSoon)
        assertEquals("STNK H-5", statusStnk.compactBadgeLabel)

        val overdueStnk = soonStnk.copy(stnkDueDate = "2024-06-01")
        assertEquals("STNK Lewat", VehicleMaintenancePolicy.evaluate(overdueStnk, todayIso = today).compactBadgeLabel)
        val paid = VehicleMaintenancePolicy.markStnkPaidNextYear(overdueStnk, todayIso = today)
        assertEquals("2027-06-01", paid.stnkDueDate)

        val changed = VehicleMaintenancePolicy.markOilChangedToday(overdueOil, todayIso = today)
        assertEquals(today, changed.lastOilChangeDate)
        assertNull(VehicleMaintenancePolicy.evaluate(changed.copy(stnkDueDate = "2027-01-01"), todayIso = today).compactBadgeLabel)
    }

    @Test
    fun smartDiagnosticEngine_emitsAndOmitsOilAndStnkWarnings() {
        val base = DiagnosticInput(
            isCar = false,
            isLive = true,
            hasBatteryAdc = true,
            batteryVolts = 12.6f,
            crankHistory = emptyList(),
            chargingWeak = false,
            overcharge = false,
            parasiticDrainVolts = null,
            starterCooldownSeconds = 0,
            carHandbrakeOn = false,
            carRemoteStartAllowed = false,
            autoStartEnabled = false,
            isBatteryExempt = true,
            moduleTempHigh = false,
            moduleResetReason = null
        )

        val clean = SmartDiagnosticEngine.diagnose(base)
        assertEquals(1, clean.size)
        assertEquals(DiagnosticSeverity.OK, clean.first().severity)

        val due = SmartDiagnosticEngine.diagnose(
            base.copy(
                oilDaysRemaining = 3,
                oilNextDueLabel = "13 Jun 2026",
                stnkDaysRemaining = -2,
                stnkDueLabel = "8 Jun 2026"
            )
        )
        val oilItem = due.firstOrNull { it.action == DiagnosticAction.MARK_OIL_CHANGED }
        val stnkItem = due.firstOrNull { it.action == DiagnosticAction.MARK_STNK_PAID }
        assertTrue(oilItem != null && oilItem.severity == DiagnosticSeverity.WARNING)
        assertTrue(oilItem!!.title.contains("H-3"))
        assertTrue(stnkItem != null && stnkItem.severity == DiagnosticSeverity.WARNING)
        assertTrue(stnkItem!!.title.contains("Lewat 2 Hari"))
    }

    // -------------------------------------------------------------------------
    // Feature 3: Cadangkan & Pulihkan Garasi Terenkripsi (.autora)
    // -------------------------------------------------------------------------

    @Test
    fun garageBackupCodec_roundtripAndSecurityRejections() {
        val payload = GarageBackupPayload(
            exportedAtMs = 1_767_300_000_000L,
            vehicles = listOf(
                GarageBackupVehicle(
                    name = "NMAX \"Turbo\"",
                    brandModel = "Yamaha NMAX",
                    plateNumber = "B 1234 XYZ",
                    category = "Matic",
                    ipAddress = "192.168.43.10",
                    port = 80,
                    serialNumber = "AUTORA123456",
                    isManualTransmission = false,
                    lastOilChangeDate = "2026-11-15",
                    lastOilChangeKm = 12000,
                    oilIntervalKm = 2500,
                    oilIntervalMonths = 2,
                    stnkDueDate = "2027-08-20",
                    serviceNotes = "Ganti oli\nCek CVT",
                    isSelected = true
                )
            ),
            preferences = GarageBackupPreferences(
                vehicleMode = "AUTO",
                themeMode = "DARK",
                motorTheme = "CYBER_HALO",
                carTheme = "EXECUTIVE_CHAMPAGNE",
                hapticEnabled = true,
                autoNightSilenceEnabled = true
            )
        )

        // Ensure sensitive fields are strictly excluded from serialized JSON
        val json = GarageBackupCodec.serializeJson(payload)
        assertFalse(json.contains("phoneKey", ignoreCase = true))
        assertFalse(json.contains("appPin", ignoreCase = true))
        assertFalse(json.contains("photoPath", ignoreCase = true))
        assertFalse(json.contains("lastHandshakeJson", ignoreCase = true))

        val encoded = GarageBackupCodec.encode(payload, "SandiKuat#99")
        assertTrue(GarageBackupCodec.hasValidMagicHeader(encoded))

        val decoded = GarageBackupCodec.decode(encoded, "SandiKuat#99")
        assertTrue(decoded is GarageBackupDecodeResult.Success)
        val restored = (decoded as GarageBackupDecodeResult.Success).payload
        assertEquals(payload, restored)

        // Wrong password rejected
        assertEquals(
            GarageBackupDecodeResult.WrongPasswordOrCorrupted,
            GarageBackupCodec.decode(encoded, "SandiSalah#00")
        )

        // Tampered ciphertext rejected
        val tampered = encoded.copyOf()
        tampered[tampered.lastIndex] = (tampered[tampered.lastIndex].toInt() xor 0xFF).toByte()
        assertEquals(
            GarageBackupDecodeResult.WrongPasswordOrCorrupted,
            GarageBackupCodec.decode(tampered, "SandiKuat#99")
        )

        // Bad magic header rejected
        val badMagic = encoded.copyOf()
        badMagic[0] = 'X'.code.toByte()
        assertEquals(
            GarageBackupDecodeResult.InvalidFormat,
            GarageBackupCodec.decode(badMagic, "SandiKuat#99")
        )

        // Short password rejected on encode
        var threw = false
        try {
            GarageBackupCodec.encode(payload, "12345")
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue("Expected short password to throw IllegalArgumentException", threw)
    }

    // -------------------------------------------------------------------------
    // Features 5 & 6: Panic Alarm & Hazard Otomatis Pintu (Wire & Telemetry)
    // -------------------------------------------------------------------------

    @Test
    fun motorAction_wireCommandsMatchFirmware() {
        assertEquals("keamanan/panic", MotorAction.PANIC_ALARM.encodedCommand)
        assertEquals("fitur/hazard_pintu/on", MotorAction.CAR_DOOR_HAZARD_ON.encodedCommand)
        assertEquals("fitur/hazard_pintu/off", MotorAction.CAR_DOOR_HAZARD_OFF.encodedCommand)
    }

    @Test
    fun telemetryParser_parsesCarDoorOpenHazardFlagAndLegacyNull() {
        val withTrue = ModuleTelemetryParser.parseStatusPush(
            jsonObj = mapOf(
                "code" to "000000",
                "buka_rem_tangan" to false,
                "acc_tahan" to true,
                "isi_lemah" to false,
                "batOffsetMv" to 0,
                "hazard_pintu" to true
            ),
            rawPayload = "{}",
            ip = "192.168.43.1",
            wsPort = 81
        )
        assertEquals(true, withTrue.statusPush.carExtras?.doorOpenHazard)

        val withFalse = ModuleTelemetryParser.parseStatusPush(
            jsonObj = mapOf(
                "code" to "000000",
                "buka_rem_tangan" to false,
                "hazard_pintu" to false
            ),
            rawPayload = "{}",
            ip = "192.168.43.1",
            wsPort = 81
        )
        assertEquals(false, withFalse.statusPush.carExtras?.doorOpenHazard)

        val legacyFirmware = ModuleTelemetryParser.parseStatusPush(
            jsonObj = mapOf(
                "code" to "000000",
                "buka_rem_tangan" to false
            ),
            rawPayload = "{}",
            ip = "192.168.43.1",
            wsPort = 81
        )
        assertNull(legacyFirmware.statusPush.carExtras?.doorOpenHazard)
    }
}
