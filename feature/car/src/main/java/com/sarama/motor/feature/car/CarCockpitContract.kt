package com.sarama.motor.feature.car

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.sarama.motor.data.AuxChannelConfig

/**
 * Decoupled immutable state contract for :feature:car cabin cockpit (PCB V4.3 X3).
 * Completely isolated from :app ViewModel and :feature:motor.
 */
@Immutable
data class CarCockpitState(
    val isConnected: Boolean = false,
    val isWebSocketConnected: Boolean = false,
    val isBleActive: Boolean = false,
    val staConnected: Boolean = false,
    val rssiDbm: Int? = null,
    val ignitionOn: Boolean = false,
    val engineStartedInCycle: Boolean = false,
    val acOn: Boolean = false,
    val doorsLocked: Boolean = true,
    val hazardOn: Boolean = false,
    val lockModeAman: Boolean = true,
    val handbrakeOn: Boolean = false,
    val autoLockRemOn: Boolean = false,
    val alarmBrakeOn: Boolean = false,
    val sirenActive: Boolean = false,
    val aux1On: Boolean = false,
    val aux2On: Boolean = false,
    val antiBegalOn: Boolean = true,
    val hijackStage: Int = 0,
    val immoCutActive: Boolean = false,
    val ignTamperActive: Boolean = false,
    val aux1Config: AuxChannelConfig = AuxChannelConfig.defaultAux1(),
    val aux2Config: AuxChannelConfig = AuxChannelConfig.defaultAux2(),
    val batteryVolts: Float? = null,
    val crankMinVolts: Float? = null,
    val tempC: Float? = null,
    val battLow: Boolean = false,
    val battHigh: Boolean = false,
    val warmUpRunning: Boolean = false,
    val warmUpRemainingSeconds: Int = 0,
    val silenceModeOn: Boolean = false,
    val keylessAutoStartOn: Boolean = false,
    val remoteRfOn: Boolean = true,
    val valetModeOn: Boolean = false,
    val isStarterPressed: Boolean = false
)

@Immutable
data class CarCockpitPalette(
    val isDark: Boolean,
    val neonCyan: Color,
    val neonAmber: Color,
    val neonGreen: Color,
    val neonRed: Color,
    val neonGold: Color,
    val isGlassMode: Boolean = false
)

data class CarCockpitCallbacks(
    val onLockDoors: () -> Unit,
    val onUnlockDoors: () -> Unit,
    val onOpenTrunk: () -> Unit = {},
    val onToggleAcc: () -> Unit,
    val onToggleKontakOn: () -> Unit,
    val onKontakOff: () -> Unit,
    val onStartEngine: () -> Unit,
    val onStopEngine: () -> Unit,
    val onToggleHazard: () -> Unit,
    val onSirenOn: () -> Unit,
    val onSirenOff: () -> Unit = {},
    val onToggleModeAman: () -> Unit,
    val onToggleAntiBegal: () -> Unit = {},
    val onTriggerAux1: () -> Unit = {},
    val onTriggerAux2: () -> Unit = {},
    val onOpenWarmUp: () -> Unit,
    val onToggleSilence: () -> Unit,
    val onToggleAlarmBrake: () -> Unit = {},
    val onToggleKeyless: () -> Unit,
    val onToggleRemoteRf: () -> Unit = {},
    val onToggleValetMode: () -> Unit = {},
    val onStarterPressDown: () -> Unit = {},
    val onStarterRelease: () -> Unit = {}
)
