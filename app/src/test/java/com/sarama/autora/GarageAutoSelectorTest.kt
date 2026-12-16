package com.sarama.autora

import com.sarama.autora.data.GarageAutoSelector
import com.sarama.autora.data.MotorEntity
import com.sarama.autora.data.VehicleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GarageAutoSelectorTest {

    private val motorNmax = MotorEntity(
        id = 1L,
        name = "NMAX Turbo",
        brandModel = "Yamaha NMAX 155",
        plateNumber = "B 1001 BKR",
        category = "Motor / Skutik",
        serialNumber = "BIKORA-M01"
    )
    private val motorAerox = MotorEntity(
        id = 2L,
        name = "Aerox Alpha",
        brandModel = "Yamaha Aerox 155",
        plateNumber = "B 1002 BKR",
        category = "Sport",
        serialNumber = "BIKORA-M02"
    )
    private val carFortuner = MotorEntity(
        id = 3L,
        name = "Fortuner GR",
        brandModel = "Toyota Fortuner",
        plateNumber = "B 2001 ATR",
        category = "SUV",
        serialNumber = "BIKORA-M03"
    )
    private val carSedan = MotorEntity(
        id = 4L,
        name = "BMW 520i",
        brandModel = "BMW G60 520i",
        plateNumber = "B 2002 ATR",
        category = "Sedan",
        serialNumber = "CAR-G60"
    )

    @Test
    fun switchingFromMotorToCarSelectsRememberedCarProfileFirst() {
        val result = GarageAutoSelector.selectTargetProfileForMode(
            targetMode = VehicleMode.CAR,
            motors = listOf(motorNmax, motorAerox, carFortuner, carSedan),
            currentSelected = motorNmax,
            lastMotorProfileId = motorNmax.id,
            lastCarProfileId = carSedan.id
        )

        assertFalse(result.alreadyMatched)
        assertFalse(result.missingTargetProfile)
        assertEquals(carSedan, result.matched)
    }

    @Test
    fun switchingFromMotorToCarFallsBackToFirstCarWhenNoHistory() {
        val result = GarageAutoSelector.selectTargetProfileForMode(
            targetMode = VehicleMode.CAR,
            motors = listOf(motorNmax, carFortuner, carSedan),
            currentSelected = motorNmax,
            lastMotorProfileId = motorNmax.id,
            lastCarProfileId = 999L
        )

        assertFalse(result.alreadyMatched)
        assertFalse(result.missingTargetProfile)
        assertEquals(carFortuner, result.matched)
    }

    @Test
    fun switchingFromCarToMotorRestoresLastMotorProfile() {
        val result = GarageAutoSelector.selectTargetProfileForMode(
            targetMode = VehicleMode.MOTOR,
            motors = listOf(motorNmax, motorAerox, carSedan),
            currentSelected = carSedan,
            lastMotorProfileId = motorAerox.id,
            lastCarProfileId = carSedan.id
        )

        assertFalse(result.alreadyMatched)
        assertFalse(result.missingTargetProfile)
        assertEquals(motorAerox, result.matched)
    }

    @Test
    fun switchingToCarWithZeroCarProfilesSignalsMissingTargetProfile() {
        val result = GarageAutoSelector.selectTargetProfileForMode(
            targetMode = VehicleMode.CAR,
            motors = listOf(motorNmax, motorAerox),
            currentSelected = motorNmax,
            lastMotorProfileId = motorNmax.id,
            lastCarProfileId = 0L
        )

        assertFalse(result.alreadyMatched)
        assertTrue(result.missingTargetProfile)
        assertNull(result.matched)
    }

    @Test
    fun alreadyMatchedVehicleReturnsWithoutRewritingSelection() {
        val result = GarageAutoSelector.selectTargetProfileForMode(
            targetMode = VehicleMode.CAR,
            motors = listOf(motorNmax, carFortuner, carSedan),
            currentSelected = carFortuner,
            lastMotorProfileId = motorNmax.id,
            lastCarProfileId = carSedan.id
        )

        assertTrue(result.alreadyMatched)
        assertFalse(result.missingTargetProfile)
        assertEquals(carFortuner, result.matched)
    }
}
