package id.sarama.autora

import id.sarama.autora.data.DiagnosticInput
import id.sarama.autora.data.DiagnosticSeverity
import id.sarama.autora.data.GarageAutoSelector
import id.sarama.autora.data.MotorEntity
import id.sarama.autora.data.QuietHoursPolicy
import id.sarama.autora.data.SmartDiagnosticEngine
import id.sarama.autora.network.ParkingLocationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartOemFeaturesTest {

    // -------------------------------------------------------------------------
    // Feature 1: Smart Multi-Vehicle Garage Auto-Switch hint matching
    // -------------------------------------------------------------------------
    @Test
    fun garageAutoSwitch_matchesUniqueSerialHintOrApSsid() {
        val motor = MotorEntity(
            id = 1L, name = "NMAX", brandModel = "Yamaha NMAX", plateNumber = "B 1234 AA",
            category = "Motor", serialNumber = "SRM1234AB", isSelected = true
        )
        val car = MotorEntity(
            id = 2L, name = "HR-V", brandModel = "Honda HR-V", plateNumber = "B 9988 BB",
            category = "Mobil", serialNumber = "CAR9988XY"
        )

        // Matches via serialHint
        val hitHint = GarageAutoSelector.findProfileMatchingModuleHint(
            motors = listOf(motor, car),
            currentSelectedId = 1L,
            serialHint = "••••88xy",
            apSsid = null
        )
        assertEquals(2L, hitHint?.id)

        // Matches via apSsid fallback
        val hitSsid = GarageAutoSelector.findProfileMatchingModuleHint(
            motors = listOf(motor, car),
            currentSelectedId = 1L,
            serialHint = "",
            apSsid = "Autora_88XY"
        )
        assertEquals(2L, hitSsid?.id)

        // Skips currently selected profile
        val skipped = GarageAutoSelector.findProfileMatchingModuleHint(
            motors = listOf(motor, car),
            currentSelectedId = 1L,
            serialHint = "34AB",
            apSsid = "Autora_34AB"
        )
        assertNull(skipped)
    }

    @Test
    fun garageAutoSwitch_rejectsAmbiguousOrInvalidHints() {
        val m1 = MotorEntity(
            id = 1L, name = "Motor A", brandModel = "Honda Beat", plateNumber = "B 1111 AA",
            category = "Motor", serialNumber = "SRM1111ABCD", isSelected = true
        )
        val m2 = MotorEntity(
            id = 2L, name = "Motor B", brandModel = "Yamaha Aerox", plateNumber = "B 2222 BB",
            category = "Motor", serialNumber = "SRM2222WXYZ"
        )
        val m3 = MotorEntity(
            id = 3L, name = "Motor C", brandModel = "Toyota Innova", plateNumber = "B 3333 CC",
            category = "Mobil", serialNumber = "CAR3333WXYZ"
        )

        val ambiguous = GarageAutoSelector.findProfileMatchingModuleHint(
            motors = listOf(m1, m2, m3),
            currentSelectedId = 1L,
            serialHint = "WXYZ",
            apSsid = null
        )
        assertNull(ambiguous)

        assertNull(GarageAutoSelector.extractHintSuffix4("12", "Autora_"))
        assertNull(GarageAutoSelector.extractHintSuffix4("", "HomeWiFi"))
    }

    // -------------------------------------------------------------------------
    // Feature 2: Proactive Cockpit Health Alerts
    // -------------------------------------------------------------------------
    @Test
    fun proactiveHealthAlerts_includesRollingBatteryAndFiltersInfo() {
        val items = SmartDiagnosticEngine.diagnose(
            DiagnosticInput(
                isCar = false,
                isLive = true,
                hasBatteryAdc = true,
                batteryVolts = 12.6f,
                crankHistory = listOf(10.8f, 10.7f, 10.9f),
                chargingWeak = false,
                overcharge = false,
                parasiticDrainVolts = null,
                starterCooldownSeconds = 10, // INFO only — should NOT trigger cockpit pill
                carHandbrakeOn = false,
                carRemoteStartAllowed = false,
                autoStartEnabled = true,
                isBatteryExempt = true,
                moduleTempHigh = false,
                moduleResetReason = null,
                rollingRemoteBatteryLow = true
            )
        )
        val proactive = SmartDiagnosticEngine.proactiveCockpitAlerts(items)
        assertEquals(1, proactive.size)
        assertEquals(DiagnosticSeverity.WARNING, proactive.first().severity)
        assertTrue(proactive.first().title.contains("Remote", ignoreCase = true))
    }

    // -------------------------------------------------------------------------
    // Feature 3: Live Parking Duration & Share Text
    // -------------------------------------------------------------------------
    @Test
    fun parkingDuration_formatsIndonesianElapsedTimes() {
        val base = 1_000_000_000L
        assertEquals("Baru saja", ParkingLocationHelper.formatParkingDuration(base, base + 20_000L))
        assertEquals("14 mnt", ParkingLocationHelper.formatParkingDuration(base, base + 14 * 60_000L))
        assertEquals("1 jam", ParkingLocationHelper.formatParkingDuration(base, base + 60 * 60_000L))
        assertEquals("2 jam 35 mnt", ParkingLocationHelper.formatParkingDuration(base, base + (2 * 60 + 35) * 60_000L))
        assertEquals("3 hari 4 jam", ParkingLocationHelper.formatParkingDuration(base, base + (3 * 24 + 4) * 60 * 60_000L))
    }

    @Test
    fun parkingShareText_includesLabelNoteDurationAndMapsUrl() {
        val text = ParkingLocationHelper.buildParkingShareText(
            label = "NMAX",
            latitude = -6.200001,
            longitude = 106.816666,
            note = "Basement B2",
            durationLabel = "1 jam 10 mnt"
        )
        assertTrue(text.contains("NMAX"))
        assertTrue(text.contains("1 jam 10 mnt"))
        assertTrue(text.contains("Basement B2"))
        assertTrue(text.contains("https://maps.google.com/?q=-6.200001,106.816666"))
    }

    // -------------------------------------------------------------------------
    // Feature 5: Quiet Hours Policy (Night Silence 22:00–06:00)
    // -------------------------------------------------------------------------
    @Test
    fun quietHours_wrapsMidnightIntoSameNightWindow() {
        val late = QuietHoursPolicy.windowKey(year = 2027, dayOfYear = 10, hourOfDay = 23)
        val early = QuietHoursPolicy.windowKey(year = 2027, dayOfYear = 11, hourOfDay = 1)
        val day = QuietHoursPolicy.windowKey(year = 2027, dayOfYear = 11, hourOfDay = 7)

        assertEquals(late, early)
        assertTrue(late.startsWith("NIGHT:"))
        assertTrue(day.startsWith("DAY:"))
    }

    @Test
    fun quietHours_respectsManualOverrideAndRestoresOnlyAutoSilencedState() {
        val nightKey = QuietHoursPolicy.windowKey(2027, 10, 23)
        val dayKey = QuietHoursPolicy.windowKey(2027, 11, 7)

        // Enables at night when connected & not muted
        assertEquals(
            QuietHoursPolicy.QuietHoursAction.ENABLE_SILENCE,
            QuietHoursPolicy.evaluate(
                enabled = true,
                isConnected = true,
                isHardwareMismatch = false,
                isValetMode = false,
                currentSilenceOn = false,
                hourOfDay = 23,
                currentWindowKey = nightKey,
                manualOverrideWindowKey = null,
                autoActivatedNightWindowKey = null
            )
        )

        // Respects manual override in the same night window (including after midnight)
        assertEquals(
            QuietHoursPolicy.QuietHoursAction.NONE,
            QuietHoursPolicy.evaluate(
                enabled = true,
                isConnected = true,
                isHardwareMismatch = false,
                isValetMode = false,
                currentSilenceOn = false,
                hourOfDay = 1,
                currentWindowKey = nightKey,
                manualOverrideWindowKey = nightKey,
                autoActivatedNightWindowKey = null
            )
        )

        // Restores sound in morning ONLY if auto-activated at night
        assertEquals(
            QuietHoursPolicy.QuietHoursAction.DISABLE_SILENCE,
            QuietHoursPolicy.evaluate(
                enabled = true,
                isConnected = true,
                isHardwareMismatch = false,
                isValetMode = false,
                currentSilenceOn = true,
                hourOfDay = 7,
                currentWindowKey = dayKey,
                manualOverrideWindowKey = null,
                autoActivatedNightWindowKey = nightKey
            )
        )

        // Preserves manual daytime silence (autoActivatedNightWindowKey == null)
        assertEquals(
            QuietHoursPolicy.QuietHoursAction.NONE,
            QuietHoursPolicy.evaluate(
                enabled = true,
                isConnected = true,
                isHardwareMismatch = false,
                isValetMode = false,
                currentSilenceOn = true,
                hourOfDay = 7,
                currentWindowKey = dayKey,
                manualOverrideWindowKey = null,
                autoActivatedNightWindowKey = null
            )
        )

        // Never fires during valet mode or hardware mismatch
        assertEquals(
            QuietHoursPolicy.QuietHoursAction.NONE,
            QuietHoursPolicy.evaluate(
                enabled = true,
                isConnected = true,
                isHardwareMismatch = false,
                isValetMode = true,
                currentSilenceOn = false,
                hourOfDay = 23,
                currentWindowKey = nightKey,
                manualOverrideWindowKey = null,
                autoActivatedNightWindowKey = null
            )
        )
        assertNotNull(QuietHoursPolicy.currentWindowKey())
    }
}
