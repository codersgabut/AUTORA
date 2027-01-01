package id.sarama.autora.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import id.sarama.autora.data.ModuleHealth
import id.sarama.autora.data.MotorAction
import id.sarama.autora.data.VehicleMode
import id.sarama.autora.ui.theme.LocalCockpitDesignTokens
import id.sarama.autora.viewmodel.WifiMotorUiState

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
    parkingDock: @Composable () -> Unit = {},
    viewportHeight: Dp = Dp.Unspecified,
    modifier: Modifier = Modifier
) {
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
                viewportHeight < 560.dp -> 118.dp
                viewportHeight < 600.dp -> 132.dp
                viewportHeight < 650.dp -> 148.dp
                viewportHeight < 710.dp -> 166.dp
                viewportHeight < 770.dp -> 184.dp
                viewportHeight < 830.dp -> 200.dp
                else -> 216.dp
            }
        } else {
            186.dp
        }
    }
    val hasCustomBg = false
    val activeMotorTheme = if (!uiState.isCarMode) tokens.motorTheme else null
    val fillAvailableHeight = viewportHeight.isSpecified && viewportHeight >= COCKPIT_THREE_ZONE_PIN_MIN_HEIGHT
    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                if (uiState.isCarMode && !hasCustomBg && palette.isDark) {
                    when (tokens.carTheme) {
                        id.sarama.autora.ui.theme.CarCockpitTheme.GT_GRAND_TOURER -> {
                            drawTopographicContours(accent = palette.themeAccent, isDark = true)
                        }
                        else -> Unit
                    }
                }
            }
            .padding(start = 2.dp, end = 2.dp)
    ) {
        // Banner Hardware Mismatch & Profil Garasi Kosong kini melayang di CockpitFloatingOverlayStack
        // agar tinggi header/hero atas & posisi tombol bawah selalu tetap di semua tema.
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

        // Stabilkan callback agar update telemetri cepat (aki, RSSI, detik timer) tidak merekomposisi seluruh tombol.
        val latestOnExecuteAction by rememberUpdatedState(onExecuteAction)
        val latestOnToggleIgnition by rememberUpdatedState(onToggleIgnition)
        val latestOnOpenWarmUpSheet by rememberUpdatedState(onOpenWarmUpSheet)
        val latestOnToggleVibrationSensor by rememberUpdatedState(onToggleVibrationSensor)
        val latestOnToggleSilence by rememberUpdatedState(onToggleSilence)
        val latestOnToggleAutoStart by rememberUpdatedState(onToggleAutoStart)
        val latestOnRequestSleepMode by rememberUpdatedState(onRequestSleepMode)
        val latestOnToggleValetMode by rememberUpdatedState(onToggleValetMode)
        val latestOnStarterPressDown by rememberUpdatedState(onStarterPressDown)
        val latestOnStarterRelease by rememberUpdatedState(onStarterRelease)
        val latestCarAcOn by rememberUpdatedState(uiState.carAcOn)
        val latestIgnitionOn by rememberUpdatedState(uiState.ignitionOn)

        val motorCallbacks = remember {
            id.sarama.autora.feature.motor.MotorCockpitCallbacks(
                onModeAman = { latestOnExecuteAction(MotorAction.MODE_AMAN) },
                onModeNormal = { latestOnExecuteAction(MotorAction.MODE_NORMAL) },
                onToggleIgnition = { latestOnToggleIgnition() },
                onIgnitionOff = { latestOnExecuteAction(MotorAction.IGNITION_OFF) },
                onFindMotor = { latestOnExecuteAction(MotorAction.FIND_VEHICLE) },
                onOpenWarmUp = { latestOnOpenWarmUpSheet() },
                onToggleVibration = { latestOnToggleVibrationSensor() },
                onToggleSilence = { latestOnToggleSilence() },
                onToggleKeyless = { latestOnToggleAutoStart() },
                onRequestPowerSave = { latestOnRequestSleepMode() },
                onToggleValetMode = { latestOnToggleValetMode() },
                onStarterPressDown = { latestOnStarterPressDown() },
                onStarterRelease = { latestOnStarterRelease() },
                onDirectStart = { latestOnExecuteAction(MotorAction.DIRECT_START) }
            )
        }
        val carCallbacks = remember {
            id.sarama.autora.feature.car.CarCockpitCallbacks(
                onLockDoors = { latestOnExecuteAction(MotorAction.CAR_LOCK) },
                onUnlockDoors = { latestOnExecuteAction(MotorAction.CAR_UNLOCK) },
                onToggleAcc = {
                    latestOnExecuteAction(if (latestCarAcOn) MotorAction.CAR_AC_OFF else MotorAction.CAR_AC_ON)
                },
                onToggleKontakOn = {
                    latestOnExecuteAction(if (latestIgnitionOn) MotorAction.CAR_KONTAK_OFF else MotorAction.CAR_KONTAK_ON)
                },
                onStartEngine = { latestOnExecuteAction(MotorAction.CAR_ENGINE_START) },
                onStopEngine = { latestOnExecuteAction(MotorAction.CAR_ENGINE_STOP) },
                onFindCar = { latestOnExecuteAction(MotorAction.FIND_VEHICLE) },
                onStopAlarm = { latestOnExecuteAction(MotorAction.CAR_ALARM_STOP) },
                onOpenWarmUp = { latestOnOpenWarmUpSheet() },
                onToggleSilence = { latestOnToggleSilence() },
                onToggleVibration = { latestOnToggleVibrationSensor() },
                onToggleValetMode = { latestOnToggleValetMode() },
                onStarterPressDown = { latestOnStarterPressDown() },
                onStarterRelease = { latestOnStarterRelease() }
            )
        }
        val emphasizedDecel = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

        CockpitThreeZoneLayout(
            viewportHeight = viewportHeight,
            modifier = Modifier.fillMaxWidth(),
            hero = {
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
            },
            middleDock = {
                parkingDock()
            },
            bottomControls = {
                Box(modifier = Modifier.fillMaxWidth()) {
                    ProportionalBottomControlSlot(
                        fillAvailableHeight = fillAvailableHeight,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AnimatedContent(
                            targetState = Triple(
                                if (uiState.isCarMode) tokens.carTheme else tokens.motorTheme,
                                uiState.isCarMode,
                                palette.isDark
                            ),
                            transitionSpec = {
                                (fadeIn(tween(240, easing = emphasizedDecel)) +
                                    scaleIn(initialScale = 0.975f, animationSpec = tween(240, easing = emphasizedDecel))) togetherWith
                                    (fadeOut(tween(140, easing = FastOutLinearInEasing)) +
                                        scaleOut(targetScale = 0.988f, animationSpec = tween(140, easing = FastOutLinearInEasing)))
                            },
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
                                            rollingBatteryLow = uiState.lending?.rollBattLow == true,
                                            isStarterPressed = uiState.isStarterPressed,
                                            batteryVolts = uiState.moduleBatteryVolts,
                                            tempC = uiState.moduleTempC,
                                            isOnline = uiState.isModuleConnected || uiState.isWebSocketConnected,
                                            isBleActive = uiState.isBleActive,
                                            supportsManualPowerSave = !uiState.firmwareCapabilities.hasBle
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
                                        callbacks = motorCallbacks
                                    )
                                } else {
                                    id.sarama.autora.feature.car.CarReferenceCockpitSection(
                                        carTheme = tokens.carTheme,
                                        state = id.sarama.autora.feature.car.CarCockpitState(
                                            isConnected = uiState.isModuleConnected,
                                            isWebSocketConnected = uiState.isWebSocketConnected,
                                            isBleActive = uiState.isBleActive,
                                            ignitionOn = uiState.ignitionOn,
                                            engineStartedInCycle = uiState.engineStartedInCycle,
                                            acOn = uiState.carAcOn,
                                            doorsLocked = uiState.carDoorsLocked,
                                            lockModeAman = uiState.lockModeAman,
                                            handbrakeOn = uiState.carHandbrakeOn,
                                            autoLockRemOn = uiState.carAutoLockRemOn,
                                            sirenActive = uiState.carAlarmDoor || uiState.carAlarmBrakeRinging,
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
                                            vibrationSensorOn = uiState.settings.vibrationSensorEnabled,
                                            rollingBatteryLow = uiState.lending?.rollBattLow == true,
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
                                        callbacks = carCallbacks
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
                            lastVehicleSnapshot = uiState.lastVehicleSnapshot,
                            onReconnect = onRefreshConnection
                        )
                    }
                }
            }
        )
    }
}

@Composable
private fun VehicleDisconnectedPill(
    isCar: Boolean,
    isDark: Boolean,
    accent: Color,
    lastVehicleSnapshot: ModuleHealth.LastVehicleSnapshot?,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val pillShape = RoundedCornerShape(999.dp)
    val bgColor = if (isDark) Color(0xE8101824) else Color(0xF0FFFFFF)
    val borderColor = accent.copy(alpha = if (isDark) 0.52f else 0.42f)
    val textColor = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val actionBg = accent.copy(alpha = if (isDark) 0.22f else 0.16f)
    val actionText = if (isDark) Color(0xFFFFD54F) else Color(0xFFB45309)
    val lifecycleOwner = LocalLifecycleOwner.current
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                nowMs = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(lastVehicleSnapshot) {
        if (lastVehicleSnapshot == null) return@LaunchedEffect
        nowMs = System.currentTimeMillis()
        while (true) {
            delay(60_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val offlineSummary = remember(lastVehicleSnapshot, nowMs) {
        ModuleHealth.formatOfflineSnapshot(lastVehicleSnapshot, nowMs)
    }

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
                .alpha(0.92f)
                .clip(CircleShape)
                .background(accent)
        )
        Column(modifier = Modifier.weight(1f, fill = false)) {
            Text(
                text = if (isCar) "Mobil belum terhubung" else "Motor belum terhubung",
                color = textColor,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            if (offlineSummary != null) {
                Text(
                    text = offlineSummary,
                    color = textColor.copy(alpha = 0.72f),
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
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

private val COCKPIT_THREE_ZONE_PIN_MIN_HEIGHT = 500.dp

/**
 * Tata letak OEM satu tangan (3-zona tetap):
 * 1. Atas: Header + Hero kendaraan menempel di puncak.
 * 2. Tengah: Kartu Lokasi Parkir fleksibel mengisi seluruh celah yang tersisa.
 * 3. Bawah: Seluruh tombol kokpit terkunci di zona jempol dengan bantalan aman di atas bar navigasi.
 */
@Composable
private fun CockpitThreeZoneLayout(
    viewportHeight: Dp,
    modifier: Modifier = Modifier,
    hero: @Composable () -> Unit,
    middleDock: @Composable () -> Unit,
    bottomControls: @Composable () -> Unit
) {
    Layout(
        content = {
            hero()
            middleDock()
            bottomControls()
        },
        modifier = modifier
    ) { measurables, constraints ->
        val maxW = constraints.maxWidth
        val viewportPx = if (viewportHeight.isSpecified) viewportHeight.roundToPx().coerceAtLeast(0) else 0
        val topPadPx = 2.dp.roundToPx()
        val heroToDockGapPx = 6.dp.roundToPx()
        val dockToControlsGapPx = 8.dp.roundToPx()
        val bottomSafePadPx = 10.dp.roundToPx()
        val minDockPx = (when {
            viewportHeight.isSpecified && viewportHeight < 560.dp -> 92.dp
            viewportHeight.isSpecified && viewportHeight < 620.dp -> 100.dp
            else -> 112.dp
        }).roundToPx()
        val pinToViewport = viewportHeight.isSpecified &&
            viewportHeight >= COCKPIT_THREE_ZONE_PIN_MIN_HEIGHT &&
            viewportPx > minDockPx

        if (pinToViewport) {
            val heroPlaceable = measurables[0].measure(
                constraints.copy(minHeight = 0, maxHeight = viewportPx)
            )
            val reservedWithoutControls =
                topPadPx + heroPlaceable.height + heroToDockGapPx + minDockPx + dockToControlsGapPx + bottomSafePadPx
            val maxControlsPx = (viewportPx - reservedWithoutControls).coerceAtLeast(1)
            val controlsPlaceable = measurables[2].measure(
                constraints.copy(minHeight = 0, maxHeight = maxControlsPx)
            )
            val dockPx = (
                viewportPx - topPadPx - heroPlaceable.height - heroToDockGapPx -
                    dockToControlsGapPx - controlsPlaceable.height - bottomSafePadPx
                ).coerceAtLeast(minDockPx)
            val dockPlaceable = measurables[1].measure(
                constraints.copy(minHeight = dockPx, maxHeight = dockPx)
            )
            val heroY = topPadPx
            val dockY = heroY + heroPlaceable.height + heroToDockGapPx
            val controlsY = dockY + dockPlaceable.height + dockToControlsGapPx
            val totalH = controlsY + controlsPlaceable.height + bottomSafePadPx
            layout(maxW, maxOf(viewportPx, totalH)) {
                heroPlaceable.placeRelative(0, heroY)
                dockPlaceable.placeRelative(0, dockY)
                controlsPlaceable.placeRelative(0, controlsY)
            }
        } else {
            val heroPlaceable = measurables[0].measure(
                constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
            )
            val dockPlaceable = measurables[1].measure(
                constraints.copy(minHeight = minDockPx, maxHeight = minDockPx)
            )
            val controlsPlaceable = measurables[2].measure(
                constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
            )
            val heroY = topPadPx
            val dockY = heroY + heroPlaceable.height + heroToDockGapPx
            val controlsY = dockY + dockPlaceable.height + dockToControlsGapPx
            val totalH = controlsY + controlsPlaceable.height + bottomSafePadPx
            layout(maxW, maxOf(viewportPx, totalH)) {
                heroPlaceable.placeRelative(0, heroY)
                dockPlaceable.placeRelative(0, dockY)
                controlsPlaceable.placeRelative(0, controlsY)
            }
        }
    }
}

/**
 * Mengukur klaster tombol kokpit di zona jempol bawah:
 * - Bila klaster tombol lebih tinggi dari batas layar pendek, di-scale proporsional 1:1 (dial tetap bulat).
 * - Bila muat penuh, ditampilkan 1:1 tanpa distorsi dan terkunci stabil di bagian bawah.
 */
@Composable
private fun ProportionalBottomControlSlot(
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
        if (!fillAvailableHeight || !constraints.hasBoundedHeight || constraints.maxHeight <= 0) {
            return@Layout layout(maxW, placeable.height) {
                placeable.placeRelative(0, 0)
            }
        }
        val maxH = constraints.maxHeight
        val fitScale = if (placeable.height > maxH) {
            (maxH.toFloat() / placeable.height.toFloat()).coerceIn(0.64f, 1f)
        } else {
            1f
        }
        val effectiveH = (placeable.height * fitScale).roundToInt()
        layout(maxW, effectiveH) {
            if (fitScale < 0.999f) {
                placeable.placeRelativeWithLayer(0, 0) {
                    scaleX = fitScale
                    scaleY = fitScale
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
            } else {
                placeable.placeRelative(0, 0)
            }
        }
    }
}
