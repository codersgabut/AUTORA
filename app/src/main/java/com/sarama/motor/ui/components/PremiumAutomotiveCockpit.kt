package com.sarama.motor.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarama.motor.data.MotorAction
import com.sarama.motor.data.VehicleMode
import com.sarama.motor.ui.theme.ChakraPetchFamily
import com.sarama.motor.ui.theme.LocalCockpitDesignTokens
import com.sarama.motor.viewmodel.WifiMotorUiState
import kotlinx.coroutines.delay

/**
 * Multi-Vehicle 6-Theme Glowing Automotive Cockpit:
 * - 6 distinct Motor cockpit layouts & palettes (Motor lexicon)
 * - 6 distinct Car cabin layouts & palettes (Car lexicon)
 * - Auto Light / Dark Mode synced to Android system + manual Settings override
 */
@Composable
fun PremiumAutomotiveCockpit(
    uiState: WifiMotorUiState,
    onSelectVehicleMode: (VehicleMode) -> Unit,
    onCycleThemeStyle: () -> Unit,
    onExecuteAction: (MotorAction) -> Unit,
    onToggleIgnition: () -> Unit,
    onStarterPressDown: () -> Unit = {},
    onStarterRelease: () -> Unit = {},
    onToggleAutoStart: () -> Unit,
    onToggleSilence: () -> Unit,
    onToggleVibrationSensor: () -> Unit,
    onOpenWarmUpSheet: () -> Unit,
    onOpenVehiclePicker: () -> Unit,
    onRefreshConnection: () -> Unit,
    onToggleGloveMode: () -> Unit = {},
    onToggleFloating: () -> Unit = {},
    onRequestSleepMode: () -> Unit = {},
    onToggleValetMode: () -> Unit = {},
    onToggleRemoteFisik: () -> Unit = {},
    onSaveCarAuxConfig: (com.sarama.motor.data.AuxChannelConfig, com.sarama.motor.data.AuxChannelConfig) -> Unit = { _, _ -> },
    onOpenMotorsScreen: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var manualSirenActive by remember { mutableStateOf(false) }
    LaunchedEffect(manualSirenActive, uiState.isModuleConnected, uiState.isCarMode) {
        if (!uiState.isModuleConnected || !uiState.isCarMode) {
            manualSirenActive = false
        } else if (manualSirenActive) {
            delay(20_000L) // Sinkron dengan SIRINE_MANUAL_MAX_MS = 20000UL di firmware Mobil
            manualSirenActive = false
        }
    }
    val tokens = LocalCockpitDesignTokens.current
    val palette = rememberGlowingCockpitPalette()

    val shellShape = RoundedCornerShape(24.dp)
    val hasCustomBg = uiState.settings.customBackgroundPath.isNotBlank()
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (hasCustomBg) {
                    Modifier
                } else {
                    Modifier.border(
                        width = 1.dp,
                        color = palette.themeAccent.copy(alpha = if (palette.isDark) 0.28f else 0.22f),
                        shape = shellShape
                    )
                }
            ),
        shape = shellShape,
        color = if (hasCustomBg) Color.Transparent else palette.shellBgTop,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (hasCustomBg) {
                        Modifier.padding(horizontal = 2.dp, vertical = 4.dp)
                    } else {
                        Modifier
                            .background(Brush.verticalGradient(listOf(palette.shellBgTop, palette.shellBgBottom)))
                            .padding(horizontal = 9.dp, vertical = 8.dp)
                    }
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CockpitHeroStageCard(
                uiState = uiState,
                palette = palette,
                showRadarRing = false,
                onSelectVehicleMode = onSelectVehicleMode,
                onCycleThemeStyle = onCycleThemeStyle,
                onOpenVehiclePicker = onOpenVehiclePicker,
                onRefreshConnection = onRefreshConnection,
                onToggleGloveMode = onToggleGloveMode,
                onToggleFloating = onToggleFloating
            )

            // Banner Hardware Mismatch & Profil Garasi Kosong kini melayang di CockpitFloatingOverlayStack
            // agar tinggi kartu kokpit & dock bawah selalu statis.
            val isHardwareMismatch = uiState.isVehicleModeHardwareMismatch

            AnimatedContent(
                targetState = Triple(
                    if (uiState.isCarMode) tokens.carTheme else tokens.motorTheme,
                    uiState.isCarMode,
                    palette.isDark
                ),
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                modifier = Modifier.alpha(if (isHardwareMismatch) 0.42f else 1f),
                label = "glowing_cockpit_layout"
            ) { (_, isCar, _) ->
                if (!isCar) {
                    com.sarama.motor.feature.motor.MotorReferenceCockpitSection(
                        motorTheme = tokens.motorTheme,
                        state = com.sarama.motor.feature.motor.MotorCockpitState(
                            hasSeatActuator = uiState.selectedMotor?.hasSeatActuator ?: false,
                            ignitionOn = uiState.ignitionOn,
                            engineStartedInCycle = uiState.engineStartedInCycle,
                            lockModeAman = uiState.lockModeAman,
                            keylessAutoStartOn = uiState.settings.autoStartEnabled,
                            vibrationSensorOn = uiState.settings.vibrationSensorEnabled,
                            silenceModeOn = uiState.settings.silenceMode,
                            warmUpRunning = uiState.warmUpTimer.isRunning,
                            warmUpRemainingSeconds = uiState.warmUpTimer.remainingSeconds,
                            valetModeOn = uiState.settings.valetModeEnabled,
                            remoteRfOn = uiState.remoteFisikOn,
                            isStarterPressed = uiState.isStarterPressed
                        ),
                        palette = com.sarama.motor.feature.motor.MotorCockpitPalette(
                            isDark = palette.isDark,
                            neonCyan = palette.neonCyan,
                            neonAmber = palette.neonAmber,
                            neonGreen = palette.neonGreen,
                            neonRed = palette.neonRed,
                            neonGold = palette.neonGold,
                            isGlassMode = hasCustomBg
                        ),
                        callbacks = com.sarama.motor.feature.motor.MotorCockpitCallbacks(
                            onModeAman = { onExecuteAction(MotorAction.MODE_AMAN) },
                            onModeNormal = { onExecuteAction(MotorAction.MODE_NORMAL) },
                            onToggleIgnition = onToggleIgnition,
                            onDirectStart = { onExecuteAction(MotorAction.DIRECT_START) },
                            onIgnitionOff = { onExecuteAction(MotorAction.IGNITION_OFF) },
                            onFindMotor = { onExecuteAction(MotorAction.FIND_MOTOR) },
                            onOpenSeat = { onExecuteAction(MotorAction.SEAT) },
                            onToggleGloveMode = onToggleGloveMode,
                            onOpenWarmUp = onOpenWarmUpSheet,
                            onToggleVibration = onToggleVibrationSensor,
                            onToggleSilence = onToggleSilence,
                            onToggleKeyless = onToggleAutoStart,
                            onRequestPowerSave = onRequestSleepMode,
                            onToggleValetMode = onToggleValetMode,
                            onToggleRemoteRf = onToggleRemoteFisik,
                            onStarterPressDown = onStarterPressDown,
                            onStarterRelease = onStarterRelease
                        )
                    )
                } else {
                    com.sarama.motor.feature.car.CarReferenceCockpitSection(
                        carTheme = tokens.carTheme,
                        state = com.sarama.motor.feature.car.CarCockpitState(
                            isConnected = uiState.isModuleConnected,
                            isWebSocketConnected = uiState.isWebSocketConnected,
                            isBleActive = uiState.isBleActive,
                            staConnected = uiState.isWebSocketConnected,
                            ignitionOn = uiState.ignitionOn,
                            engineStartedInCycle = uiState.engineStartedInCycle,
                            acOn = uiState.carAcOn,
                            doorsLocked = uiState.carDoorsLocked,
                            hazardOn = uiState.carHazardOn,
                            lockModeAman = uiState.lockModeAman,
                            handbrakeOn = uiState.carHandbrakeOn,
                            autoLockRemOn = uiState.carAutoLockRemOn,
                            alarmBrakeOn = uiState.carAlarmBrake,
                            sirenActive = uiState.carAlarmDoor || uiState.carAlarmBrake || uiState.carIgnTamperActive || uiState.carHijackStage >= 2 || manualSirenActive,
                            aux1On = uiState.carAux1On,
                            aux2On = uiState.carAux2On,
                            antiBegalOn = uiState.carAntiBegalOn,
                            hijackStage = uiState.carHijackStage,
                            immoCutActive = uiState.carImmoCutActive,
                            ignTamperActive = uiState.carIgnTamperActive,
                            aux1Config = uiState.settings.aux1Config,
                            aux2Config = uiState.settings.aux2Config,
                            batteryVolts = uiState.moduleBatteryVolts,
                            crankMinVolts = uiState.moduleCrankMinVolts,
                            tempC = uiState.moduleTempC,
                            battLow = uiState.lowBatteryAlertMessage != null ||
                                (uiState.moduleBatteryVolts != null && uiState.moduleBatteryVolts < 11.8f),
                            battHigh = uiState.moduleBatteryVolts != null && uiState.moduleBatteryVolts >= 15.2f,
                            warmUpRunning = uiState.warmUpTimer.isRunning,
                            warmUpRemainingSeconds = uiState.warmUpTimer.remainingSeconds,
                            silenceModeOn = uiState.settings.silenceMode,
                            keylessAutoStartOn = uiState.settings.autoStartEnabled,
                            remoteRfOn = uiState.remoteFisikOn,
                            valetModeOn = uiState.settings.valetModeEnabled,
                            isStarterPressed = uiState.isStarterPressed
                        ),
                        palette = com.sarama.motor.feature.car.CarCockpitPalette(
                            isDark = palette.isDark,
                            neonCyan = palette.neonCyan,
                            neonAmber = palette.neonAmber,
                            neonGreen = palette.neonGreen,
                            neonRed = palette.neonRed,
                            neonGold = palette.neonGold,
                            isGlassMode = hasCustomBg
                        ),
                        callbacks = com.sarama.motor.feature.car.CarCockpitCallbacks(
                            onLockDoors = { onExecuteAction(MotorAction.CAR_LOCK) },
                            onUnlockDoors = { onExecuteAction(MotorAction.CAR_UNLOCK) },
                            onToggleAcc = {
                                onExecuteAction(if (uiState.carAcOn) MotorAction.CAR_AC_OFF else MotorAction.CAR_AC_ON)
                            },
                            onToggleKontakOn = {
                                onExecuteAction(if (uiState.ignitionOn) MotorAction.CAR_KONTAK_OFF else MotorAction.CAR_KONTAK_ON)
                            },
                            onKontakOff = { onExecuteAction(MotorAction.CAR_KONTAK_OFF) },
                            onStartEngine = { onExecuteAction(MotorAction.CAR_ENGINE_START) },
                            onStopEngine = { onExecuteAction(MotorAction.CAR_ENGINE_STOP) },
                            onToggleHazard = { onExecuteAction(MotorAction.CAR_HAZARD_TOGGLE) },
                            onSirenOn = {
                                if (!uiState.isVehicleModeHardwareMismatch && (uiState.isModuleConnected || uiState.isWebSocketConnected)) {
                                    manualSirenActive = true
                                }
                                onExecuteAction(MotorAction.CAR_SIRINE_ON)
                            },
                            onSirenOff = {
                                manualSirenActive = false
                                onExecuteAction(MotorAction.CAR_SIRINE_OFF)
                            },
                            onToggleModeAman = {
                                onExecuteAction(if (uiState.lockModeAman) MotorAction.CAR_MODE_NORMAL else MotorAction.CAR_MODE_AMAN)
                            },
                            onToggleAntiBegal = {
                                onExecuteAction(if (uiState.carAntiBegalOn) MotorAction.CAR_ANTI_BEGAL_OFF else MotorAction.CAR_ANTI_BEGAL_ON)
                            },
                            onOpenWarmUp = onOpenWarmUpSheet,
                            onToggleSilence = onToggleSilence,
                            onToggleAlarmBrake = {
                                onExecuteAction(if (uiState.carAlarmBrake) MotorAction.CAR_ALARM_REM_OFF else MotorAction.CAR_ALARM_REM_ON)
                            },
                            onToggleKeyless = onToggleAutoStart,
                            onToggleRemoteRf = onToggleRemoteFisik,
                            onToggleValetMode = onToggleValetMode,
                            onStarterPressDown = onStarterPressDown,
                            onStarterRelease = onStarterRelease
                        )
                    )
                }
            }
        }
    }
}
