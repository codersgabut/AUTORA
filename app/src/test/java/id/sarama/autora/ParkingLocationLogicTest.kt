package id.sarama.autora

import id.sarama.autora.data.AppSettings
import id.sarama.autora.data.ParkingSpot
import id.sarama.autora.data.VehicleMode
import id.sarama.autora.network.ParkingLocationHelper
import id.sarama.autora.viewmodel.WifiMotorUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParkingLocationLogicTest {

    @Test
    fun distanceMetersComputesZeroForSamePointAndExpectedLatitudeDelta() {
        assertEquals(
            0f,
            ParkingLocationHelper.distanceMeters(-6.2000, 106.8166, -6.2000, 106.8166),
            0.01f
        )
        val delta = ParkingLocationHelper.distanceMeters(-6.2000, 106.8166, -6.2010, 106.8166)
        assertTrue("Expected ~111m for 0.001° lat, got $delta", delta in 105f..118f)
    }

    @Test
    fun resolveParkingNoteKeepsNoteWithinRadiusAndClearsWhenMovedFar() {
        val existing = ParkingSpot(
            latitude = -6.20000,
            longitude = 106.81660,
            accuracyMeters = 5f,
            savedAtMs = 1_000L,
            motorName = "Avanza",
            note = "Basement B2 dekat lift"
        )

        // ~11m away -> keep note
        val kept = ParkingLocationHelper.resolveParkingNoteForNewFix(
            explicitNote = "",
            existingSpot = existing,
            newLat = -6.20010,
            newLng = 106.81660
        )
        assertEquals("Basement B2 dekat lift", kept)

        // ~111m away -> clear old note
        val cleared = ParkingLocationHelper.resolveParkingNoteForNewFix(
            explicitNote = "",
            existingSpot = existing,
            newLat = -6.20100,
            newLng = 106.81660
        )
        assertEquals("", cleared)

        // Explicit new note always wins even when far
        val replaced = ParkingLocationHelper.resolveParkingNoteForNewFix(
            explicitNote = "  Lantai P3 Blok C  ",
            existingSpot = existing,
            newLat = -6.20500,
            newLng = 106.82000
        )
        assertEquals("Lantai P3 Blok C", replaced)
    }

    @Test
    fun activeParkingSpotUsesCarSpotInAutoModeWhenCarDetected() {
        val motorSpot = ParkingSpot(-6.20, 106.81, 4f, 1_000L, "Vario", "Depan toko")
        val carSpot = ParkingSpot(-6.21, 106.82, 6f, 2_000L, "Avanza", "Basement B1")

        val autoCarState = WifiMotorUiState(
            settings = AppSettings(
                vehicleMode = VehicleMode.AUTO,
                motorParkingSpot = motorSpot,
                carParkingSpot = carSpot,
                lastParkingSpot = motorSpot
            ),
            detectedVehicleType = "car"
        )
        assertEquals(carSpot, autoCarState.activeParkingSpot)

        val autoMotorState = WifiMotorUiState(
            settings = AppSettings(
                vehicleMode = VehicleMode.AUTO,
                motorParkingSpot = motorSpot,
                carParkingSpot = carSpot,
                lastParkingSpot = motorSpot
            ),
            detectedVehicleType = "motor"
        )
        assertEquals(motorSpot, autoMotorState.activeParkingSpot)

        val legacyFixtureState = WifiMotorUiState(
            settings = AppSettings(
                vehicleMode = VehicleMode.MOTOR,
                lastParkingSpot = motorSpot
            )
        )
        assertEquals(motorSpot, legacyFixtureState.activeParkingSpot)
    }

    @Test
    fun activeParkingSpotDoesNotLeakCarSpotIntoMotorMode() {
        val carSpot = ParkingSpot(-6.21, 106.82, 6f, 2_000L, "Avanza", "Basement B1")

        val detectedMotorState = WifiMotorUiState(
            settings = AppSettings(
                vehicleMode = VehicleMode.AUTO,
                motorParkingSpot = null,
                carParkingSpot = carSpot,
                lastParkingSpot = carSpot
            ),
            detectedVehicleType = "motor"
        )
        assertNull(detectedMotorState.activeParkingSpot)

        val explicitMotorState = WifiMotorUiState(
            settings = AppSettings(
                vehicleMode = VehicleMode.MOTOR,
                motorParkingSpot = null,
                carParkingSpot = carSpot,
                lastParkingSpot = carSpot
            )
        )
        assertNull(explicitMotorState.activeParkingSpot)
    }
}
