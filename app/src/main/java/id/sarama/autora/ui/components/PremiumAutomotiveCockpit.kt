package id.sarama.autora.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import id.sarama.autora.data.MotorAction
import id.sarama.autora.data.VehicleMode
import id.sarama.autora.ui.theme.LocalCockpitDesignTokens
import id.sarama.autora.viewmodel.WifiMotorUiState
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
    onOpenMotorsScreen: () -> Unit = {},
    viewportHeight: Dp = Dp.Unspecified,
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
    val heroStageHeight = if (!uiState.isCarMode) {
        if (viewportHeight.isSpecified) {
            when {
                viewportHeight < 560.dp -> 124.dp
                viewportHeight < 600.dp -> 138.dp
                viewportHeight < 650.dp -> 154.dp
                viewportHeight < 710.dp -> 172.dp
                viewportHeight < 770.dp -> 192.dp
                viewportHeight < 830.dp -> 208.dp
                else -> 222.dp
            }
        } else {
            196.dp
        }
    } else {
        if (viewportHeight.isSpecified) {
            when {
                viewportHeight < 560.dp -> 96.dp
                viewportHeight < 600.dp -> 108.dp
                viewportHeight < 650.dp -> 122.dp
                viewportHeight < 710.dp -> 138.dp
                viewportHeight < 770.dp -> 154.dp
                viewportHeight < 830.dp -> 168.dp
                else -> 182.dp
            }
        } else {
            154.dp
        }
    }
    val isCompactShell = viewportHeight.isSpecified && viewportHeight < 780.dp
    val shellVerticalPad = if (isCompactShell) 4.dp else 7.dp
    val shellGap = 3.dp

    val shellShape = RoundedCornerShape(24.dp)
    val hasCustomBg = uiState.settings.customBackgroundPath.isNotBlank()
    val activeMotorTheme = if (!uiState.isCarMode) tokens.motorTheme else null
    val useFramelessShell = true
    val fillAvailableHeight = viewportHeight.isSpecified && viewportHeight >= 500.dp
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (fillAvailableHeight) Modifier.fillMaxHeight() else Modifier)
            .then(
                if (useFramelessShell) {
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
        color = if (useFramelessShell) Color.Transparent else palette.shellBgTop,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fillAvailableHeight) Modifier.fillMaxHeight() else Modifier)
                .drawBehind {
                    if (uiState.isCarMode && !hasCustomBg && palette.isDark) {
                        when (tokens.carTheme) {
                            id.sarama.autora.ui.theme.CarCockpitTheme.GT_GRAND_TOURER,
                            id.sarama.autora.ui.theme.CarCockpitTheme.NORDIC_CABIN_MIST -> {
                                drawDiagonalCarbonWeave(isDark = true)
                            }
                            id.sarama.autora.ui.theme.CarCockpitTheme.DAYLIGHT_CRYSTAL -> {
                                drawTacticalEmeraldGrid(accent = palette.themeAccent, isDark = true)
                            }
                            else -> Unit
                        }
                    }
                }
                .then(
                    if (useFramelessShell) {
                        Modifier.padding(horizontal = 2.dp, vertical = if (isCompactShell) 2.dp else 4.dp)
                    } else {
                        Modifier
                            .background(Brush.verticalGradient(listOf(palette.shellBgTop, palette.shellBgBottom)))
                            .padding(horizontal = 9.dp, vertical = shellVerticalPad)
                    }
                ),
            verticalArrangement = Arrangement.spacedBy(shellGap)
        ) {
            CockpitHeroStageCard(
                uiState = uiState,
                palette = palette,
                showRadarRing = false,
                motorTheme = activeMotorTheme,
                onSelectVehicleMode = onSelectVehicleMode,
                onCycleThemeStyle = onCycleThemeStyle,
                onOpenVehiclePicker = onOpenVehiclePicker,
                onRefreshConnection = onRefreshConnection,
                onToggleGloveMode = onToggleGloveMode,
                onToggleFloating = onToggleFloating,
                heroHeight = heroStageHeight
            )

            // Banner Hardware Mismatch & Profil Garasi Kosong kini melayang di CockpitFloatingOverlayStack
            // agar tinggi header/hero atas & dock parkir bawah selalu tetap di semua tema.
            val isHardwareMismatch = uiState.isVehicleModeHardwareMismatch
            val isVehicleDisconnected = !(uiState.isModuleConnected || uiState.isWebSocketConnected)
            val cockpitAlpha by animateFloatAsState(
                targetValue = when {
                    isHardwareMismatch -> 0.42f
                    isVehicleDisconnected -> 0.72f
                    else -> 1f
                },
                animationSpec = tween(220),
                label = "cockpit_connection_alpha"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (fillAvailableHeight) Modifier.weight(1f) else Modifier)
            ) {
                ProportionalMiddleControlSlot(
                    fillAvailableHeight = fillAvailableHeight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier)
                ) {
                    AnimatedContent(
                        targetState = Triple(
                            if (uiState.isCarMode) tokens.carTheme else tokens.motorTheme,
                            uiState.isCarMode,
                            palette.isDark
                        ),
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                        modifier = Modifier.alpha(cockpitAlpha),
                        label = "glowing_cockpit_layout"
                    ) { (_, isCar, _) ->
                        val baseDensity = androidx.compose.ui.platform.LocalDensity.current
                        val cappedDensity = remember(baseDensity.density, baseDensity.fontScale) {
                            androidx.compose.ui.unit.Density(
                                density = baseDensity.density,
                                fontScale = baseDensity.fontScale.coerceAtMost(1.12f)
                            )
                        }
                        androidx.compose.runtime.CompositionLocalProvider(
                            androidx.compose.ui.platform.LocalDensity provides cappedDensity
                        ) {
                if (!isCar) {
                        id.sarama.autora.feature.motor.MotorReferenceCockpitSection(
                            motorTheme = tokens.motorTheme,
                            state = id.sarama.autora.feature.motor.MotorCockpitState(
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
                                isStarterPressed = uiState.isStarterPressed,
                                batteryVolts = uiState.moduleBatteryVolts,
                                tempC = uiState.moduleTempC,
                                isOnline = uiState.isModuleConnected || uiState.isWebSocketConnected,
                                isBleActive = uiState.isBleActive,
                                hasSeatActuator = uiState.effectiveHasSeatActuator
                            ),
                            palette = id.sarama.autora.feature.motor.MotorCockpitPalette(
                                isDark = palette.isDark,
                                neonCyan = palette.neonCyan,
                                neonAmber = palette.neonAmber,
                                neonGreen = palette.neonGreen,
                                neonRed = palette.neonRed,
                                neonGold = palette.neonGold,
                                isGlassMode = hasCustomBg
                            ),
                            callbacks = id.sarama.autora.feature.motor.MotorCockpitCallbacks(
                                onModeAman = { onExecuteAction(MotorAction.MODE_AMAN) },
                                onModeNormal = { onExecuteAction(MotorAction.MODE_NORMAL) },
                                onToggleIgnition = onToggleIgnition,
                                onIgnitionOff = { onExecuteAction(MotorAction.IGNITION_OFF) },
                                onFindMotor = { onExecuteAction(MotorAction.FIND_MOTOR) },
                                onOpenWarmUp = onOpenWarmUpSheet,
                                onToggleVibration = onToggleVibrationSensor,
                                onToggleSilence = onToggleSilence,
                                onToggleKeyless = onToggleAutoStart,
                                onRequestPowerSave = onRequestSleepMode,
                                onToggleValetMode = onToggleValetMode,
                                onToggleRemoteRf = onToggleRemoteFisik,
                                onStarterPressDown = onStarterPressDown,
                                onStarterRelease = onStarterRelease,
                                onOpenSeat = { onExecuteAction(MotorAction.SEAT) }
                            )
                        )
                } else {
                    id.sarama.autora.feature.car.CarReferenceCockpitSection(
                        carTheme = tokens.carTheme,
                        state = id.sarama.autora.feature.car.CarCockpitState(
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
                            antiBegalOn = uiState.carAntiBegalOn,
                            hijackStage = uiState.carHijackStage,
                            immoCutActive = uiState.carImmoCutActive,
                            ignTamperActive = uiState.carIgnTamperActive,
                            batteryVolts = uiState.moduleBatteryVolts,
                            crankMinVolts = uiState.moduleCrankMinVolts,
                            tempC = uiState.moduleTempC,
                            battLow = uiState.lowBatteryAlertMessage != null ||
                                (uiState.moduleBatteryVolts != null &&
                                    uiState.moduleBatteryVolts < id.sarama.autora.network.ModuleTelemetryParser.BATTERY_LOW_WARN_V),
                            battHigh = uiState.moduleBatteryVolts != null &&
                                uiState.moduleBatteryVolts >= id.sarama.autora.network.ModuleTelemetryParser.BATTERY_OVERCHARGE_WARN_V,
                            warmUpRunning = uiState.warmUpTimer.isRunning,
                            warmUpRemainingSeconds = uiState.warmUpTimer.remainingSeconds,
                            silenceModeOn = uiState.settings.silenceMode,
                            keylessAutoStartOn = uiState.settings.autoStartEnabled,
                            remoteRfOn = uiState.remoteFisikOn,
                            valetModeOn = uiState.settings.valetModeEnabled,
                            isStarterPressed = uiState.isStarterPressed
                        ),
                        palette = id.sarama.autora.feature.car.CarCockpitPalette(
                            isDark = palette.isDark,
                            neonCyan = palette.neonCyan,
                            neonAmber = palette.neonAmber,
                            neonGreen = palette.neonGreen,
                            neonRed = palette.neonRed,
                            neonGold = palette.neonGold,
                            isGlassMode = hasCustomBg
                        ),
                        callbacks = id.sarama.autora.feature.car.CarCockpitCallbacks(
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

                androidx.compose.animation.AnimatedVisibility(
                    visible = isVehicleDisconnected && !isHardwareMismatch && uiState.selectedMotor != null,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(140)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 2.dp)
                ) {
                    VehicleDisconnectedPill(
                        isCar = uiState.isCarMode,
                        isDark = palette.isDark,
                        accent = palette.neonAmber,
                        onReconnect = onRefreshConnection
                    )
                }
            }
        }
    }
}

@Composable
private fun VehicleDisconnectedPill(
    isCar: Boolean,
    isDark: Boolean,
    accent: Color,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val pulseTransition = rememberInfiniteTransition(label = "vehicle_offline_dot")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.42f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "vehicle_offline_dot_alpha"
    )
    val pillShape = RoundedCornerShape(999.dp)
    val bgColor = if (isDark) Color(0xE8101824) else Color(0xF0FFFFFF)
    val borderColor = accent.copy(alpha = if (isDark) 0.52f else 0.42f)
    val textColor = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val actionBg = accent.copy(alpha = if (isDark) 0.22f else 0.16f)
    val actionText = if (isDark) Color(0xFFFFD54F) else Color(0xFFB45309)

    Row(
        modifier = modifier
            .clip(pillShape)
            .background(bgColor)
            .border(1.dp, borderColor, pillShape)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onReconnect()
            }
            .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .alpha(dotAlpha)
                .clip(CircleShape)
                .background(accent)
        )
        Text(
            text = if (isCar) "Mobil belum terhubung" else "Motor belum terhubung",
            color = textColor,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Row(
            modifier = Modifier
                .clip(pillShape)
                .background(actionBg)
                .padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = actionText,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = "Hubungkan",
                color = actionText,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

/**
 * Mengisi sisa ruang vertikal di antara panggung Hero Motor (atas) dan dock Lokasi Parkir (bawah):
 * - Bila klaster tombol lebih tinggi dari sisa ruang, di-scale proporsional 1:1 (dial tetap bulat).
 * - Bila klaster tombol lebih pendek dari sisa ruang, diposisikan seimbang di tengah tanpa gepeng.
 */
@Composable
private fun ProportionalMiddleControlSlot(
    fillAvailableHeight: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        val maxW = constraints.maxWidth
        val placeable = measurables.firstOrNull()?.measure(
            constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        )
        if (placeable == null) {
            return@Layout layout(maxW, 0) {}
        }
        val availableH = if (fillAvailableHeight && constraints.hasBoundedHeight) {
            constraints.maxHeight
        } else {
            placeable.height
        }
        if (!fillAvailableHeight || !constraints.hasBoundedHeight || availableH <= 0) {
            return@Layout layout(maxW, placeable.height) {
                placeable.placeRelative(0, 0)
            }
        }
        val fitScale = if (placeable.height > availableH) {
            (availableH.toFloat() / placeable.height.toFloat()).coerceIn(0.64f, 1f)
        } else {
            1f
        }
        val effectiveH = (placeable.height * fitScale).roundToInt()
        val topOffset = ((availableH - effectiveH) / 2).coerceAtLeast(0)
        layout(maxW, availableH) {
            if (fitScale < 0.999f) {
                placeable.placeRelativeWithLayer(0, topOffset) {
                    scaleX = fitScale
                    scaleY = fitScale
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
            } else {
                placeable.placeRelative(0, topOffset)
            }
        }
    }
}
