package id.sarama.autora.feature.motor

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Decoupled immutable state contract for :feature:motor cockpit screens.
 * Completely isolated from :app ViewModel and :feature:car.
 */
@Immutable
data class MotorCockpitState(
    val hasSeatActuator: Boolean = false,
    val ignitionOn: Boolean = false,
    val engineStartedInCycle: Boolean = false,
    val lockModeAman: Boolean = true,
    val keylessAutoStartOn: Boolean = false,
    val vibrationSensorOn: Boolean = true,
    val silenceModeOn: Boolean = false,
    val warmUpRunning: Boolean = false,
    val warmUpRemainingSeconds: Int = 0,
    val valetModeOn: Boolean = false,
    val remoteRfOn: Boolean = true,
    val isStarterPressed: Boolean = false,
    val hazardOn: Boolean = false,
    val batteryVolts: Float? = null,
    val tempC: Float? = null,
    val isOnline: Boolean = false,
    val isBleActive: Boolean = false
)

@Immutable
data class MotorCockpitPalette(
    val isDark: Boolean,
    val neonCyan: Color,
    val neonAmber: Color,
    val neonGreen: Color,
    val neonRed: Color,
    val neonGold: Color,
    val isGlassMode: Boolean = false
)

data class MotorCockpitCallbacks(
    val onModeAman: () -> Unit,
    val onModeNormal: () -> Unit,
    val onToggleIgnition: () -> Unit,
    val onDirectStart: () -> Unit,
    val onIgnitionOff: () -> Unit,
    val onFindMotor: () -> Unit,
    val onOpenSeat: () -> Unit,
    val onToggleGloveMode: () -> Unit,
    val onOpenWarmUp: () -> Unit,
    val onToggleVibration: () -> Unit,
    val onToggleSilence: () -> Unit,
    val onToggleKeyless: () -> Unit,
    val onRequestPowerSave: () -> Unit = {},
    val onToggleValetMode: () -> Unit = {},
    val onToggleRemoteRf: () -> Unit = {},
    val onStarterPressDown: () -> Unit = {},
    val onStarterRelease: () -> Unit = {},
    val onToggleHazard: () -> Unit = {}
)
