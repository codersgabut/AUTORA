package id.sarama.autora.data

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

    /**
     * Extracts the last 4 alphanumeric characters from `/setup/info` (`serialHint` or `apSsid`).
     * Never returns a raw secret serial; used only for candidate lookup before authenticated verify.
     */
    fun extractHintSuffix4(serialHint: String?, apSsid: String?): String? {
        val cleanedHint = serialHint.orEmpty().filter { it.isLetterOrDigit() }
        if (cleanedHint.length >= 4) {
            return cleanedHint.takeLast(4).uppercase()
        }
        val ssid = apSsid.orEmpty().trim()
        val sep = ssid.lastIndexOf('_')
        if (sep >= 0 && sep + 1 < ssid.length) {
            val tail = ssid.substring(sep + 1)
            if (tail.length == 4 && tail.all { it.isLetterOrDigit() }) {
                return tail.uppercase()
            }
        }
        return null
    }

    /**
     * Returns the single non-active Garage profile whose saved serial ends with the same 4-char hint.
     * Returns null when 0 or multiple profiles match so the app never guesses the wrong vehicle.
     */
    fun findProfileMatchingModuleHint(
        motors: List<MotorEntity>,
        currentSelectedId: Long?,
        serialHint: String?,
        apSsid: String?
    ): MotorEntity? {
        val suffix = extractHintSuffix4(serialHint, apSsid) ?: return null
        val matches = motors.filter { motor ->
            motor.id != currentSelectedId &&
                motor.serialNumber.trim().length >= 6 &&
                motor.serialNumber.trim().takeLast(4).equals(suffix, ignoreCase = true)
        }
        return matches.singleOrNull()
    }
}
