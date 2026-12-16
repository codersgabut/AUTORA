package com.sarama.autora.data

/**
 * Pure domain helper for selecting the most appropriate saved Garage profile
 * whenever the user switches between Motor and Car cockpit modes.
 */
data class GarageSelectionResult(
    val matched: MotorEntity?,
    val missingTargetProfile: Boolean,
    val alreadyMatched: Boolean
)

data class VehicleModeSwitchOutcome(
    val switchedProfile: MotorEntity? = null,
    val missingTargetProfile: Boolean = false,
    val targetIsCar: Boolean = false
)

object GarageAutoSelector {
    fun isCarProfile(serial: String?, category: String?): Boolean =
        VehicleMode.isCarSerial(serial) || VehicleMode.isCarCategory(category)

    fun isCarProfile(motor: MotorEntity): Boolean =
        isCarProfile(motor.serialNumber, motor.category)

    fun selectTargetProfileForMode(
        targetMode: VehicleMode,
        motors: List<MotorEntity>,
        currentSelected: MotorEntity?,
        lastMotorProfileId: Long,
        lastCarProfileId: Long
    ): GarageSelectionResult {
        if (targetMode == VehicleMode.AUTO) {
            return GarageSelectionResult(
                matched = currentSelected,
                missingTargetProfile = false,
                alreadyMatched = true
            )
        }
        val wantCar = targetMode == VehicleMode.CAR
        if (currentSelected != null && isCarProfile(currentSelected) == wantCar) {
            return GarageSelectionResult(
                matched = currentSelected,
                missingTargetProfile = false,
                alreadyMatched = true
            )
        }
        val candidates = motors.filter { isCarProfile(it) == wantCar }
        if (candidates.isEmpty()) {
            return GarageSelectionResult(
                matched = null,
                missingTargetProfile = true,
                alreadyMatched = false
            )
        }
        val preferredId = if (wantCar) lastCarProfileId else lastMotorProfileId
        val target = candidates.firstOrNull { it.id == preferredId } ?: candidates.first()
        return GarageSelectionResult(
            matched = target,
            missingTargetProfile = false,
            alreadyMatched = false
        )
    }
}
