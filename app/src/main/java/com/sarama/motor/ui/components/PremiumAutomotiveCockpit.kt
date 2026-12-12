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
import androidx.compose.material.icons.filled.Mic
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
        shadowElevation = if (hasCustomBg) 0.dp else if (palette.isDark) 10.dp else 4.dp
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

            val isHardwareMismatch = uiState.isVehicleModeHardwareMismatch
            if (isHardwareMismatch) {
                val hwIsCar = uiState.connectedHardwareIsCar == true
                val targetMode = if (hwIsCar) VehicleMode.CAR else VehicleMode.MOTOR
                val bannerShape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(bannerShape)
                        .background(palette.neonRed.copy(alpha = if (palette.isDark) 0.16f else 0.10f))
                        .border(1.dp, palette.neonRed.copy(alpha = 0.65f), bannerShape)
                        .clickable { onSelectVehicleMode(targetMode) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (hwIsCar) {
                            "Modul Mobil terhubung • Tombol Motor diblokir"
                        } else {
                            "Modul Motor terhubung • Tombol Mobil diblokir"
                        },
                        fontFamily = ChakraPetchFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.neonRed,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.neonRed.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (hwIsCar) "KE MOBIL" else "KE MOTOR",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.neonRed
                        )
                    }
                }
            } else if (uiState.hasMissingProfileForActiveMode) {
                val bannerShape = RoundedCornerShape(12.dp)
                val targetLabel = if (uiState.isCarMode) "mobil" else "motor"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("banner_missing_garage_profile")
                        .clip(bannerShape)
                        .background(palette.themeAccent.copy(alpha = if (palette.isDark) 0.14f else 0.09f))
                        .border(1.dp, palette.themeAccent.copy(alpha = 0.55f), bannerShape)
                        .clickable { onOpenMotorsScreen() }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Belum ada profil $targetLabel di Garasi",
                        fontFamily = ChakraPetchFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.themeAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.themeAccent.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "+ Tambah",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.themeAccent
                        )
                    }
                }
            }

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
                            sirenActive = uiState.carAlarmDoor || uiState.carAlarmBrake || manualSirenActive,
                            aux1On = uiState.carAux1On,
                            aux2On = uiState.carAux2On,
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
                            onOpenTrunk = { onExecuteAction(MotorAction.CAR_TRUNK_OPEN) },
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
                            onTriggerAux1 = { onExecuteAction(MotorAction.CAR_AUX1_TRIGGER) },
                            onTriggerAux2 = { onExecuteAction(MotorAction.CAR_AUX2_TRIGGER) },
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
