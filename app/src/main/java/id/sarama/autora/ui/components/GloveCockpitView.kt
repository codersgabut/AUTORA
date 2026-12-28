package id.sarama.autora.ui.components

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.sarama.autora.R
import id.sarama.autora.data.MotorAction
import id.sarama.autora.ui.theme.StatusDanger
import id.sarama.autora.ui.theme.StatusDangerLight
import id.sarama.autora.ui.theme.StatusInfo
import id.sarama.autora.ui.theme.StatusInfoLight
import id.sarama.autora.ui.theme.StatusOnline
import id.sarama.autora.ui.theme.StatusOnlineLight
import id.sarama.autora.ui.theme.StatusWarning
import id.sarama.autora.ui.theme.StatusWarningLight
import id.sarama.autora.ui.theme.isCockpitDarkTheme
import id.sarama.autora.viewmodel.ConnectionBannerState
import id.sarama.autora.viewmodel.WifiMotorUiState
import kotlinx.coroutines.delay

@Composable
fun GloveCockpitView(
    uiState: WifiMotorUiState,
    onToggleIgnition: () -> Unit,
    onStarterPressDown: () -> Unit,
    onStarterRelease: () -> Unit,
    onExecuteAction: (MotorAction) -> Unit,
    onQuickReconnect: () -> Unit,
    onRefreshStatus: () -> Unit,
    onExitGloveMode: () -> Unit,
    onOpenGoogleMaps: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var highContrastSunMode by remember { mutableStateOf(false) }
    var isTouchLocked by remember { mutableStateOf(false) }

    BackHandler(enabled = true) {
        if (!isTouchLocked) {
            onExitGloveMode()
        }
    }

    val motorName = uiState.selectedMotor?.name ?: "Autora"
    val isDarkGlove = isCockpitDarkTheme()
    val onlineTint = if (isDarkGlove) StatusOnline else StatusOnlineLight
    val infoTint = if (isDarkGlove) StatusInfo else StatusInfoLight
    val warningTint = if (isDarkGlove) StatusWarning else StatusWarningLight
    val dangerTint = if (isDarkGlove) StatusDanger else StatusDangerLight
    val isScanningDevices = uiState.scanState.isScanning
    val isSending = uiState.connectionState is ConnectionBannerState.Sending ||
        uiState.isQuickReconnecting ||
        uiState.isAutoReconnecting ||
        isScanningDevices

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (highContrastSunMode) {
                    Modifier.background(if (isDarkGlove) Color(0xFF04070B) else Color(0xFFFFFFFF))
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        val isLandscape = maxWidth > maxHeight && maxWidth >= 560.dp
        val isCompactTiles = !isLandscape && maxHeight < 640.dp
        val needsVerticalScroll = !isLandscape && maxHeight < 500.dp
        val cardSpacing = if (isCompactTiles || isLandscape) 10.dp else 12.dp
        val tileInnerPadding = if (isCompactTiles || isLandscape) 10.dp else 14.dp
        val ignitionBadgeSize = if (isCompactTiles || isLandscape) 52.dp else 72.dp
        val ignitionIconSize = if (isCompactTiles || isLandscape) 30.dp else 42.dp
        val tileIconSize = if (isCompactTiles || isLandscape) 36.dp else 48.dp

        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1040.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.43f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GloveHeaderBar(
                            motorName = motorName,
                            uiState = uiState,
                            isScanningDevices = isScanningDevices,
                            isSending = isSending,
                            onlineTint = onlineTint,
                            infoTint = infoTint,
                            warningTint = warningTint,
                            dangerTint = dangerTint,
                            highContrastSunMode = highContrastSunMode,
                            isTouchLocked = isTouchLocked,
                            onToggleSunContrast = { highContrastSunMode = !highContrastSunMode },
                            onToggleTouchLock = { isTouchLocked = true },
                            onExitGloveMode = onExitGloveMode
                        )
                        SmartCockpitHudCard(
                            warmUpTimer = uiState.warmUpTimer,
                            batteryVolts = uiState.moduleBatteryVolts.takeIf { uiState.firmwareCapabilities.hasBatteryAdc }
                        )
                    }
                    GloveBottomUtilityRow(
                        uiState = uiState,
                        isTouchLocked = isTouchLocked,
                        onlineTint = onlineTint,
                        dangerTint = dangerTint,
                        onToggleModeAman = {
                            val action = if (uiState.isCarMode) {
                                if (uiState.lockModeAman) MotorAction.CAR_MODE_NORMAL else MotorAction.CAR_MODE_AMAN
                            } else {
                                if (uiState.lockModeAman) MotorAction.MODE_NORMAL else MotorAction.MODE_AMAN
                            }
                            onExecuteAction(action)
                        },
                        onQuickReconnect = onQuickReconnect,
                        onOpenGoogleMaps = onOpenGoogleMaps
                    )
                }

                GloveActionTilesSection(
                    uiState = uiState,
                    isDarkGlove = isDarkGlove,
                    highContrastSunMode = highContrastSunMode,
                    isTouchLocked = isTouchLocked,
                    isCompactTiles = true,
                    tileInnerPadding = tileInnerPadding,
                    ignitionBadgeSize = ignitionBadgeSize,
                    ignitionIconSize = ignitionIconSize,
                    tileIconSize = tileIconSize,
                    onlineTint = onlineTint,
                    onToggleIgnition = onToggleIgnition,
                    onStarterPressDown = onStarterPressDown,
                    onStarterRelease = onStarterRelease,
                    onExecuteAction = onExecuteAction,
                    onUnlockTouch = { isTouchLocked = false },
                    modifier = Modifier
                        .weight(0.57f)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .then(if (needsVerticalScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = 16.dp, vertical = if (isCompactTiles) 10.dp else 14.dp),
                verticalArrangement = Arrangement.spacedBy(cardSpacing)
            ) {
                GloveHeaderBar(
                    motorName = motorName,
                    uiState = uiState,
                    isScanningDevices = isScanningDevices,
                    isSending = isSending,
                    onlineTint = onlineTint,
                    infoTint = infoTint,
                    warningTint = warningTint,
                    dangerTint = dangerTint,
                    highContrastSunMode = highContrastSunMode,
                    isTouchLocked = isTouchLocked,
                    onToggleSunContrast = { highContrastSunMode = !highContrastSunMode },
                    onToggleTouchLock = { isTouchLocked = true },
                    onExitGloveMode = onExitGloveMode
                )

                SmartCockpitHudCard(
                    warmUpTimer = uiState.warmUpTimer,
                    batteryVolts = uiState.moduleBatteryVolts.takeIf { uiState.firmwareCapabilities.hasBatteryAdc }
                )

                GloveActionTilesSection(
                    uiState = uiState,
                    isDarkGlove = isDarkGlove,
                    highContrastSunMode = highContrastSunMode,
                    isTouchLocked = isTouchLocked,
                    isCompactTiles = isCompactTiles,
                    tileInnerPadding = tileInnerPadding,
                    ignitionBadgeSize = ignitionBadgeSize,
                    ignitionIconSize = ignitionIconSize,
                    tileIconSize = tileIconSize,
                    onlineTint = onlineTint,
                    onToggleIgnition = onToggleIgnition,
                    onStarterPressDown = onStarterPressDown,
                    onStarterRelease = onStarterRelease,
                    onExecuteAction = onExecuteAction,
                    onUnlockTouch = { isTouchLocked = false },
                    modifier = if (needsVerticalScroll) {
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 310.dp)
                            .height(338.dp)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    }
                )

                GloveBottomUtilityRow(
                    uiState = uiState,
                    isTouchLocked = isTouchLocked,
                    onlineTint = onlineTint,
                    dangerTint = dangerTint,
                    onToggleModeAman = {
                        val action = if (uiState.isCarMode) {
                            if (uiState.lockModeAman) MotorAction.CAR_MODE_NORMAL else MotorAction.CAR_MODE_AMAN
                        } else {
                            if (uiState.lockModeAman) MotorAction.MODE_NORMAL else MotorAction.MODE_AMAN
                        }
                        onExecuteAction(action)
                    },
                    onQuickReconnect = onQuickReconnect,
                    onOpenGoogleMaps = onOpenGoogleMaps
                )
            }
        }
    }
}

@Composable
private fun GloveHeaderBar(
    motorName: String,
    uiState: WifiMotorUiState,
    isScanningDevices: Boolean,
    isSending: Boolean,
    onlineTint: Color,
    infoTint: Color,
    warningTint: Color,
    dangerTint: Color,
    highContrastSunMode: Boolean,
    isTouchLocked: Boolean,
    onToggleSunContrast: () -> Unit,
    onToggleTouchLock: () -> Unit,
    onExitGloveMode: () -> Unit
) {
    val hudScanColor = rememberWifiScanAccentColor(
        isScanning = isScanningDevices,
        primaryColor = infoTint,
        secondaryColor = warningTint
    )
    val isConnectingOrScanning = isScanningDevices || uiState.isAutoReconnecting
    val headerBorderColor by animateColorAsState(
        targetValue = when {
            isScanningDevices -> hudScanColor
            uiState.isAutoReconnecting -> warningTint
            highContrastSunMode -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        label = "glove_header_border"
    )
    val headerBgColor by animateColorAsState(
        targetValue = if (isConnectingOrScanning) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.90f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        label = "glove_header_bg"
    )
    Surface(
        color = headerBgColor,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(
            width = if (highContrastSunMode) 1.25.dp else 1.dp,
            color = if (highContrastSunMode) {
                headerBorderColor.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalIconButton(
                    onClick = onToggleSunContrast,
                    enabled = !isTouchLocked,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (highContrastSunMode) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (highContrastSunMode) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    ),
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("btn_hud_sun_contrast")
                ) {
                    Icon(
                        imageVector = Icons.Filled.WbSunny,
                        contentDescription = if (highContrastSunMode) "Nonaktifkan Mode Anti-Silau Siang" else "Aktifkan Mode Anti-Silau Siang",
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (!isTouchLocked) {
                    FilledTonalIconButton(
                        onClick = onToggleTouchLock,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier
                            .size(40.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("btn_hud_touch_lock")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TouchApp,
                            contentDescription = "Kunci sentuhan layar saat hujan",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        when {
                            isScanningDevices -> {
                                PulsingWifiSignalIcon(
                                    isScanning = true,
                                    primaryColor = infoTint,
                                    secondaryColor = warningTint,
                                    iconSize = 18.dp,
                                    modifier = Modifier.testTag("glove_wifi_scanning_icon")
                                )
                            }
                            uiState.isAutoReconnecting -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = warningTint
                                )
                            }
                            else -> {
                                val dotColor = when {
                                    isSending -> warningTint
                                    uiState.isModuleConnected -> onlineTint
                                    else -> dangerTint
                                }
                                GloveRadarDot(
                                    dotColor = dotColor,
                                    shouldPulse = uiState.isModuleConnected || isSending
                                )
                            }
                        }
                        Text(
                            text = motorName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isConnectingOrScanning) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val vehicleLower = if (uiState.isCarMode) "mobil" else "motor"
                    Text(
                        text = when {
                            isTouchLocked -> "Layar Terkunci"
                            isScanningDevices -> "Mencari $vehicleLower..."
                            uiState.isModuleConnected -> "Terhubung • Aktif"
                            uiState.isAutoReconnecting && uiState.autoReconnectAttempt > 0 ->
                                "Menyambung (#${uiState.autoReconnectAttempt})..."
                            uiState.isAutoReconnecting -> "Menyambung ulang..."
                            else -> "Menunggu Perangkat"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            isTouchLocked -> warningTint
                            isScanningDevices -> hudScanColor
                            uiState.isAutoReconnecting -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FilledTonalButton(
                    onClick = onExitGloveMode,
                    enabled = !isTouchLocked,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_exit_glove_mode")
                ) {
                    Icon(
                        imageVector = Icons.Filled.FullscreenExit,
                        contentDescription = "Keluar Mode Stang",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Keluar", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                }
            }
            if (isConnectingOrScanning) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = if (isScanningDevices) hudScanColor else warningTint,
                    trackColor = if (isScanningDevices) hudScanColor.copy(alpha = 0.22f) else warningTint.copy(alpha = 0.22f)
                )
            }
        }
    }
}

@Composable
private fun GloveActionTilesSection(
    uiState: WifiMotorUiState,
    isDarkGlove: Boolean,
    highContrastSunMode: Boolean,
    isTouchLocked: Boolean,
    isCompactTiles: Boolean,
    tileInnerPadding: Dp,
    ignitionBadgeSize: Dp,
    ignitionIconSize: Dp,
    tileIconSize: Dp,
    onlineTint: Color,
    onToggleIgnition: () -> Unit,
    onStarterPressDown: () -> Unit,
    onStarterRelease: () -> Unit,
    onExecuteAction: (MotorAction) -> Unit,
    onUnlockTouch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ignitionOn = uiState.ignitionOn
    val isModuleConnected = uiState.isModuleConnected
    val safeHold = uiState.settings.safeHoldButtonsEnabled
    val isSmartActive = uiState.smartClickCount > 0 || uiState.isSmartProcessing
    val smartAccentColor = if (!ignitionOn) {
        if (isDarkGlove) Color(0xFF00E5FF) else StatusInfoLight
    } else {
        if (isDarkGlove) Color(0xFFFF9100) else StatusWarningLight
    }
    val isStarterLocked = !isModuleConnected || (uiState.lockModeAman && !uiState.isStarterPressed && !isSmartActive)
    val starterAccent by animateColorAsState(
        targetValue = when {
            !isModuleConnected -> MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
            isSmartActive -> smartAccentColor
            isStarterLocked -> MaterialTheme.colorScheme.error.copy(alpha = 0.72f)
            uiState.isStarterPressed -> MaterialTheme.colorScheme.secondary
            ignitionOn -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outline
        },
        label = "glove_starter_color"
    )
    val starterScale by animateFloatAsState(
        targetValue = if (isModuleConnected && uiState.isStarterPressed) 0.95f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "glove_starter_scale"
    )
    val sunStrokeBoost = if (highContrastSunMode) 1.0.dp else 0.dp

    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (isModuleConnected) 1f else 0.48f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Row: KONTAK + STARTER (saat mode Sidik Jari aktif & mesin mati, sembunyikan; muncul otomatis saat kontak ON untuk matikan darurat)
            if (!uiState.settings.fingerprintMotorControlEnabled || ignitionOn) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val requireHoldToKill = isModuleConnected && ignitionOn && safeHold
                var showGloveHoldTip by remember { mutableStateOf(false) }
                LaunchedEffect(showGloveHoldTip) {
                    if (showGloveHoldTip) {
                        delay(1600L)
                        showGloveHoldTip = false
                    }
                }
                val ignitionFill = onlineTint
                val ignitionOnInk = if (ignitionFill.luminance() > 0.44f) Color(0xFF061B0E) else Color.White
                val errorFillInk = if (MaterialTheme.colorScheme.error.luminance() > 0.44f) Color(0xFF1A0608) else Color.White
                val gloveIgnitionBg by animateColorAsState(
                    targetValue = when {
                        !isModuleConnected -> MaterialTheme.colorScheme.surfaceContainerLow
                        showGloveHoldTip -> MaterialTheme.colorScheme.error
                        ignitionOn -> ignitionFill
                        uiState.lockModeAman -> MaterialTheme.colorScheme.error.copy(alpha = if (isDarkGlove) 0.16f else 0.11f)
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    animationSpec = tween(240),
                    label = "glove_ignition_bg"
                )
                val gloveIgnitionBorder by animateColorAsState(
                    targetValue = when {
                        !isModuleConnected -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        showGloveHoldTip -> Color.White.copy(alpha = 0.75f)
                        ignitionOn -> Color.White.copy(alpha = 0.55f)
                        uiState.lockModeAman -> MaterialTheme.colorScheme.error.copy(alpha = 0.75f)
                        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrastSunMode) 0.92f else 0.48f)
                    },
                    animationSpec = tween(260),
                    label = "glove_ignition_border"
                )
                HoldToConfirmCard(
                    requireHold = requireHoldToKill,
                    onConfirm = onToggleIgnition,
                    isHardwareReady = isModuleConnected,
                    onShortTapHint = { showGloveHoldTip = true },
                    containerColor = gloveIgnitionBg,
                    borderColor = gloveIgnitionBorder,
                    borderWidth = (if (isModuleConnected && (ignitionOn || uiState.lockModeAman || showGloveHoldTip)) 2.2.dp else 1.4.dp) + sunStrokeBoost,
                    shadowElevation = if (isModuleConnected && ignitionOn) 6.dp else 0.dp,
                    progressColor = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .testTag("glove_btn_ignition")
                ) { isHolding, _ ->
                    val fgColor = when {
                        !isModuleConnected -> MaterialTheme.colorScheme.onSurface
                        showGloveHoldTip -> errorFillInk
                        isHolding -> if (MaterialTheme.colorScheme.error.luminance() > 0.44f) Color(0xFF1A0608) else Color.White
                        ignitionOn -> ignitionOnInk
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(tileInnerPadding),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val ignitionChipBg = when {
                            !isModuleConnected -> MaterialTheme.colorScheme.surfaceContainerHighest
                            isHolding || showGloveHoldTip -> Color.Black.copy(alpha = 0.25f)
                            uiState.lockModeAman -> MaterialTheme.colorScheme.error
                            ignitionOn -> Color.Black.copy(alpha = 0.22f)
                            else -> onlineTint.copy(alpha = 0.20f)
                        }
                        val ignitionChipFg = when {
                            !isModuleConnected -> MaterialTheme.colorScheme.onSurfaceVariant
                            isHolding || showGloveHoldTip -> fgColor
                            uiState.lockModeAman -> null
                            ignitionOn -> fgColor
                            else -> onlineTint
                        }
                        GloveStateChip(
                            label = when {
                                !isModuleConnected -> "TERPUTUS"
                                isHolding || showGloveHoldTip -> "TAHAN 1 DTK"
                                uiState.lockModeAman -> "TERKUNCI"
                                ignitionOn -> "NYALA"
                                else -> "MATI"
                            },
                            containerColor = ignitionChipBg,
                            contentColor = ignitionChipFg
                        )
                        Spacer(modifier = Modifier.height(if (isCompactTiles) 4.dp else 8.dp))
                        AnimatedIgnitionIconBadge(
                            ignitionOn = isModuleConnected && ignitionOn,
                            lockModeAman = isModuleConnected && uiState.lockModeAman,
                            isHoldingOrTip = isHolding || showGloveHoldTip,
                            activeContentColor = fgColor,
                            isDark = isDarkGlove,
                            badgeSize = ignitionBadgeSize,
                            iconSize = ignitionIconSize,
                            cornerRadius = if (isCompactTiles) 16.dp else 22.dp
                        )
                        Spacer(modifier = Modifier.height(if (isCompactTiles) 4.dp else 8.dp))
                        Text(
                            text = when {
                                isHolding -> "MATIKAN..."
                                showGloveHoldTip -> "TAHAN 1 DTK!"
                                else -> "KONTAK"
                            },
                            style = if (isCompactTiles) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = fgColor,
                            textAlign = TextAlign.Center
                        )
                        if (!isCompactTiles) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = when {
                                    !isModuleConnected -> "Menunggu perangkat"
                                    requireHoldToKill -> "Tahan 1 dtk untuk matikan"
                                    uiState.lockModeAman -> "Mode Aman aktif"
                                    ignitionOn -> "Sentuh untuk matikan"
                                    else -> "Sentuh untuk nyalakan"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ignitionOn || isHolding || showGloveHoldTip) {
                                    fgColor.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 2. STARTER (Press & Hold) - disembunyikan jika kontrol via Sidik Jari aktif
                if (!uiState.settings.fingerprintMotorControlEnabled) {
                    val latestStarterLocked by rememberUpdatedState(isStarterLocked)
                    val latestStarterPressDown by rememberUpdatedState(onStarterPressDown)
                    val latestStarterRelease by rememberUpdatedState(onStarterRelease)
                    val starterSurfaceBg by animateColorAsState(
                        targetValue = when {
                            isStarterLocked -> MaterialTheme.colorScheme.surfaceContainerLow
                            uiState.isStarterPressed -> MaterialTheme.colorScheme.secondaryContainer
                            ignitionOn -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        animationSpec = tween(220),
                        label = "glove_starter_surface_bg"
                    )
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = starterSurfaceBg,
                        shadowElevation = when {
                            uiState.isStarterPressed -> 8.dp
                            ignitionOn && !isStarterLocked -> 4.dp
                            else -> 0.dp
                        },
                        border = BorderStroke(
                            if (highContrastSunMode) 1.5.dp else 1.dp,
                            if (highContrastSunMode) starterAccent.copy(alpha = 0.72f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.48f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .alpha(if (isStarterLocked) 0.56f else 1f)
                            .scale(starterScale)
                            .clip(MaterialTheme.shapes.extraLarge)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        if (latestStarterLocked) {
                                            latestStarterPressDown()
                                            return@detectTapGestures
                                        }
                                        latestStarterPressDown()
                                        try {
                                            tryAwaitRelease()
                                        } finally {
                                            latestStarterRelease()
                                        }
                                    }
                                )
                            }
                            .testTag("glove_btn_starter")
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            GloveStarterOrbCanvas(
                                isStarterLocked = isStarterLocked,
                                isStarterPressed = uiState.isStarterPressed,
                                ignitionOn = ignitionOn,
                                starterAccent = starterAccent,
                                smartClickCount = uiState.smartClickCount,
                                isSmartProcessing = uiState.isSmartProcessing
                            )

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(tileInnerPadding)
                            ) {
                                if (isSmartActive) {
                                    SmartKeyClickProgressIndicator(
                                        clickCount = uiState.smartClickCount,
                                        isProcessing = uiState.isSmartProcessing,
                                        accentColor = smartAccentColor
                                    )
                                } else {
                                    val starterChipBg = when {
                                        !isModuleConnected -> MaterialTheme.colorScheme.surfaceContainerHighest
                                        isStarterLocked -> MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                                        uiState.isStarterPressed -> MaterialTheme.colorScheme.secondary
                                        ignitionOn -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    }
                                    GloveStateChip(
                                        label = when {
                                            !isModuleConnected -> "TERPUTUS"
                                            isStarterLocked -> "TERKUNCI"
                                            uiState.isStarterPressed -> "AKTIF"
                                            ignitionOn -> "SIAP"
                                            else -> "KONTAK OFF"
                                        },
                                        containerColor = starterChipBg,
                                        contentColor = if (isModuleConnected && (isStarterLocked || uiState.isStarterPressed || ignitionOn)) {
                                            null
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                Spacer(modifier = Modifier.height(if (isCompactTiles) 4.dp else 8.dp))
                                Icon(
                                    imageVector = if (isStarterLocked) Icons.Filled.Lock else Icons.Filled.Bolt,
                                    contentDescription = when {
                                        !isModuleConnected -> "Perangkat terputus"
                                        uiState.isSmartProcessing -> "Pola 3x cepat sedang diproses"
                                        uiState.smartClickCount > 0 -> "Pola 3x cepat: Klik ${uiState.smartClickCount}/3"
                                        isStarterLocked -> "Starter terkunci Mode Aman"
                                        else -> "Starter Tekan dan Tahan"
                                    },
                                    tint = starterAccent,
                                    modifier = Modifier.size(tileIconSize)
                                )
                                Spacer(modifier = Modifier.height(if (isCompactTiles) 4.dp else 6.dp))
                                Text(
                                    text = when {
                                        !isModuleConnected -> "STARTER"
                                        uiState.isSmartProcessing -> "MEMPROSES..."
                                        uiState.smartClickCount > 0 -> "KLIK ${uiState.smartClickCount}/3"
                                        isStarterLocked -> "TERKUNCI"
                                        uiState.isStarterPressed -> "STARTER..."
                                        else -> "STARTER"
                                    },
                                    style = if (isCompactTiles) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isModuleConnected && isSmartActive) smartAccentColor else MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (!isCompactTiles && !isSmartActive && !isStarterLocked && !uiState.isStarterPressed) {
                                Text(
                                    text = "Tahan untuk putar",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(horizontal = 10.dp, vertical = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
            }

            // Bottom Row: LANGSUNG HIDUP (atau SIDIK JARI jika aktif) + BUKA JOK (or MODE AMAN/NORMAL)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!uiState.settings.fingerprintMotorControlEnabled) {
                    var directStartFlashing by remember { mutableStateOf(false) }
                    LaunchedEffect(uiState.lastTriggeredActionNonce) {
                        if (uiState.lastTriggeredActionId == "direct_start" && uiState.lastTriggeredActionNonce > 0L) {
                            directStartFlashing = true
                            delay(850L)
                            directStartFlashing = false
                        }
                    }
                    val directInteraction = remember { MutableInteractionSource() }
                    val directPressed by directInteraction.collectIsPressedAsState()
                    val directScale by animateFloatAsState(
                        targetValue = if (isModuleConnected && directPressed) 0.96f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessHigh
                        ),
                        label = "glove_direct_scale"
                    )
                    val directLocked = uiState.isModuleConnected && uiState.lockModeAman
                    val directAlreadyRunning = isModuleConnected && ignitionOn && uiState.engineStartedInCycle && !uiState.lockModeAman
                    val directActive = isModuleConnected && (directStartFlashing || ignitionOn)
                    val directBg by animateColorAsState(
                        targetValue = when {
                            !isModuleConnected -> MaterialTheme.colorScheme.surfaceContainerLow
                            directStartFlashing -> MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
                            directActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f)
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        animationSpec = tween(220),
                        label = "glove_direct_bg"
                    )
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = directBg,
                        shadowElevation = if (directActive) 5.dp else 0.dp,
                        border = BorderStroke(
                            if (highContrastSunMode) 1.5.dp else 1.dp,
                            if (highContrastSunMode) MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.48f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .alpha(if (directLocked && !directStartFlashing) 0.72f else 1f)
                            .scale(directScale)
                            .clip(MaterialTheme.shapes.extraLarge)
                            .clickable(
                                interactionSource = directInteraction,
                                indication = if (isModuleConnected) ripple() else null,
                                onClick = {
                                    onExecuteAction(
                                        if (uiState.isCarMode) MotorAction.CAR_ENGINE_START else MotorAction.DIRECT_START
                                    )
                                }
                            )
                            .testTag("glove_btn_direct_start")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(tileInnerPadding),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val directChipBg = when {
                                !isModuleConnected -> MaterialTheme.colorScheme.surfaceContainerHighest
                                directStartFlashing || ignitionOn -> MaterialTheme.colorScheme.primary
                                directLocked -> MaterialTheme.colorScheme.error.copy(alpha = 0.80f)
                                else -> MaterialTheme.colorScheme.surfaceContainerHighest
                            }
                            GloveStateChip(
                                label = when {
                                    !isModuleConnected -> "TERPUTUS"
                                    directStartFlashing -> "TERKIRIM"
                                    directLocked -> "TERKUNCI"
                                    directAlreadyRunning -> "HIDUP"
                                    ignitionOn -> "KONTAK ON"
                                    else -> "SIAP"
                                },
                                containerColor = directChipBg,
                                contentColor = if (isModuleConnected && (directStartFlashing || ignitionOn || directLocked)) {
                                    null
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Spacer(modifier = Modifier.height(if (isCompactTiles) 4.dp else 6.dp))
                            Icon(
                                imageVector = if (directAlreadyRunning) Icons.Filled.CheckCircle else Icons.Filled.PlayArrow,
                                contentDescription = if (directAlreadyRunning) "Mesin sudah hidup" else "Langsung Hidup",
                                tint = if (directActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(if (isCompactTiles) 36.dp else 50.dp)
                            )
                            Spacer(modifier = Modifier.height(if (isCompactTiles) 4.dp else 6.dp))
                            Text(
                                text = if (directAlreadyRunning) "MESIN\nHIDUP" else "LANGSUNG\nHIDUP",
                                style = if (isCompactTiles) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (directActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(if (isCompactTiles) 2.dp else 4.dp))
                            Text(
                                text = when {
                                    directStartFlashing -> "Perintah terkirim"
                                    directAlreadyRunning -> "Sudah menyala"
                                    else -> "Kontak + Starter"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (directActive) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    val gloveContext = LocalContext.current
                    val fpInteraction = remember { MutableInteractionSource() }
                    val fpPressed by fpInteraction.collectIsPressedAsState()
                    val fpScale by animateFloatAsState(
                        targetValue = if (isModuleConnected && fpPressed) 0.96f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessHigh
                        ),
                        label = "glove_fp_scale"
                    )
                    val fpActive = isModuleConnected && ignitionOn
                    val fpBg by animateColorAsState(
                        targetValue = when {
                            !isModuleConnected -> MaterialTheme.colorScheme.surfaceContainerLow
                            fpActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f)
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        animationSpec = tween(220),
                        label = "glove_fp_bg"
                    )
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = fpBg,
                        shadowElevation = if (fpActive) 5.dp else 0.dp,
                        border = if (highContrastSunMode) {
                            BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .scale(fpScale)
                            .clip(MaterialTheme.shapes.extraLarge)
                            .clickable(
                                interactionSource = fpInteraction,
                                indication = if (isModuleConnected) ripple() else null,
                                onClick = {
                                    if (!isModuleConnected) {
                                        Toast.makeText(
                                            gloveContext,
                                            "Perangkat belum terhubung — ketuk Sambung di bawah.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        return@clickable
                                    }
                                    val vehicleCurrentlyOn = ignitionOn
                                    if (!vehicleCurrentlyOn) {
                                        onExecuteAction(
                                            if (uiState.isCarMode) MotorAction.CAR_ENGINE_START else MotorAction.DIRECT_START
                                        )
                                        return@clickable
                                    }
                                    if (uiState.isVehicleModeHardwareMismatch) {
                                        onExecuteAction(
                                            if (uiState.isCarMode) MotorAction.CAR_ENGINE_STOP else MotorAction.IGNITION_OFF
                                        )
                                        return@clickable
                                    }
                                    val vehicleWordCap = if (uiState.isCarMode) "Mobil" else "Motor"
                                    id.sarama.autora.network.BiometricAuthHelper.authenticate(
                                        context = gloveContext,
                                        title = "Matikan $vehicleWordCap via Sidik Jari",
                                        subtitle = "Tempelkan sidik jari untuk mematikan kontak dan mesin",
                                        mode = id.sarama.autora.network.BiometricPromptMode.FINGERPRINT,
                                        negativeButtonText = "Batal",
                                        onNegativeButton = {},
                                        onSuccess = {
                                            onExecuteAction(
                                                if (uiState.isCarMode) MotorAction.CAR_ENGINE_STOP else MotorAction.IGNITION_OFF
                                            )
                                        },
                                        onError = { errMsg ->
                                            if (errMsg.isNotBlank()) {
                                                Toast.makeText(gloveContext, errMsg, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                }
                            )
                            .testTag("glove_btn_fingerprint_start")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(tileInnerPadding),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            GloveStateChip(
                                label = when {
                                    !isModuleConnected -> "TERPUTUS"
                                    ignitionOn -> "MATIKAN"
                                    else -> "SIAP"
                                },
                                containerColor = if (fpActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = if (fpActive) null else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(if (isCompactTiles) 4.dp else 6.dp))
                            val vehicleWordCap = if (uiState.isCarMode) "Mobil" else "Motor"
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = if (ignitionOn) "Matikan $vehicleWordCap via Sidik Jari" else "Hidupkan $vehicleWordCap via Sidik Jari",
                                tint = if (fpActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(if (isCompactTiles) 36.dp else 50.dp)
                            )
                            Spacer(modifier = Modifier.height(if (isCompactTiles) 4.dp else 6.dp))
                            Text(
                                text = "SIDIK\nJARI",
                                style = if (isCompactTiles) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (fpActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(if (isCompactTiles) 2.dp else 4.dp))
                            Text(
                                text = if (ignitionOn) "Sentuh untuk matikan" else "Sentuh untuk hidupkan",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (fpActive) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                val hasSeatActuator = uiState.effectiveHasSeatActuator
                if (uiState.isCarMode) {
                    var doorFlashing by remember { mutableStateOf(false) }
                    LaunchedEffect(uiState.lastTriggeredActionNonce) {
                        if ((uiState.lastTriggeredActionId == "car_lock" || uiState.lastTriggeredActionId == "car_unlock") &&
                            uiState.lastTriggeredActionNonce > 0L
                        ) {
                            doorFlashing = true
                            delay(850L)
                            doorFlashing = false
                        }
                    }
                    val doorsLocked = uiState.carDoorsLocked
                    val doorInteraction = remember { MutableInteractionSource() }
                    val doorPressed by doorInteraction.collectIsPressedAsState()
                    val doorScale by animateFloatAsState(
                        targetValue = if (isModuleConnected && doorPressed) 0.96f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessHigh
                        ),
                        label = "glove_car_door_scale"
                    )
                    val doorActive = isModuleConnected && (doorFlashing || doorsLocked)
                    val doorContainerColor by animateColorAsState(
                        targetValue = when {
                            doorFlashing -> MaterialTheme.colorScheme.secondaryContainer
                            isModuleConnected && doorsLocked -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.88f)
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        animationSpec = tween(220),
                        label = "glove_car_door_bg"
                    )
                    val doorBorderColor by animateColorAsState(
                        targetValue = when {
                            doorFlashing -> MaterialTheme.colorScheme.secondary
                            isModuleConnected && doorsLocked -> MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrastSunMode) 0.95f else 0.65f)
                        },
                        animationSpec = tween(220),
                        label = "glove_car_door_border"
                    )
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = doorContainerColor,
                        shadowElevation = if (doorActive) 5.dp else 0.dp,
                        border = BorderStroke(
                            width = (if (doorActive) 2.2.dp else 1.2.dp) + sunStrokeBoost,
                            color = doorBorderColor
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .scale(doorScale)
                            .clip(MaterialTheme.shapes.extraLarge)
                            .clickable(
                                interactionSource = doorInteraction,
                                indication = if (isModuleConnected) ripple() else null,
                                onClick = {
                                    onExecuteAction(
                                        if (doorsLocked) MotorAction.CAR_UNLOCK else MotorAction.CAR_LOCK
                                    )
                                }
                            )
                            .testTag("glove_btn_car_lock")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(tileInnerPadding),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            GloveStateChip(
                                label = when {
                                    !isModuleConnected -> "TERPUTUS"
                                    doorFlashing -> "TERKIRIM"
                                    doorsLocked -> "TERKUNCI"
                                    else -> "TERBUKA"
                                },
                                containerColor = when {
                                    doorFlashing -> MaterialTheme.colorScheme.secondary
                                    isModuleConnected && doorsLocked -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                contentColor = if (doorFlashing || (isModuleConnected && doorsLocked)) {
                                    null
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Spacer(modifier = Modifier.height(if (isCompactTiles) 4.dp else 8.dp))
                            Icon(
                                imageVector = if (doorsLocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                                contentDescription = if (doorsLocked) "Buka Pintu Mobil" else "Kunci Pintu Mobil",
                                tint = when {
                                    doorFlashing -> MaterialTheme.colorScheme.secondary
                                    isModuleConnected && doorsLocked -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(tileIconSize)
                            )
                            Spacer(modifier = Modifier.height(if (isCompactTiles) 4.dp else 8.dp))
                            Text(
                                text = if (doorsLocked) "BUKA\nPINTU" else "KUNCI\nPINTU",
                                style = if (isCompactTiles) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isModuleConnected && doorsLocked) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(if (isCompactTiles) 2.dp else 4.dp))
                            Text(
                                text = when {
                                    doorFlashing -> "Perintah terkirim"
                                    doorsLocked -> "Sentuh untuk buka"
                                    else -> "Sentuh untuk kunci"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isModuleConnected && doorsLocked) {
                                    MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else if (hasSeatActuator) {
                    var seatFlashing by remember { mutableStateOf(false) }
                    LaunchedEffect(uiState.lastTriggeredActionNonce) {
                        if (uiState.lastTriggeredActionId == "seat" && uiState.lastTriggeredActionNonce > 0L) {
                            seatFlashing = true
                            delay(850L)
                            seatFlashing = false
                        }
                    }
                    val seatContainerColor by animateColorAsState(
                        targetValue = when {
                            seatFlashing -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        animationSpec = tween(220),
                        label = "glove_seat_bg"
                    )
                    val seatBorderColor by animateColorAsState(
                        targetValue = when {
                            seatFlashing -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (highContrastSunMode) 0.92f else 0.48f)
                        },
                        animationSpec = tween(220),
                        label = "glove_seat_border"
                    )
                    HoldToConfirmCard(
                        requireHold = false,
                        onConfirm = { onExecuteAction(MotorAction.SEAT) },
                        containerColor = seatContainerColor,
                        borderColor = seatBorderColor,
                        borderWidth = (if (seatFlashing) 2.4.dp else 1.dp) + sunStrokeBoost,
                        shadowElevation = if (seatFlashing) 5.dp else 0.dp,
                        progressColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .testTag("glove_btn_seat")
                    ) { isHolding, _ ->
                        val seatHighlighted = isHolding || seatFlashing
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(tileInnerPadding),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val seatChipBg = when {
                                seatHighlighted -> MaterialTheme.colorScheme.secondary
                                else -> MaterialTheme.colorScheme.surfaceContainerHighest
                            }
                            GloveStateChip(
                                label = when {
                                    !isModuleConnected -> "TERPUTUS"
                                    isHolding -> "BUKA..."
                                    seatFlashing -> "TERKIRIM"
                                    else -> "SIAP"
                                },
                                containerColor = seatChipBg,
                                contentColor = if (seatHighlighted) null else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(if (isCompactTiles) 4.dp else 8.dp))
                            Icon(
                                painter = painterResource(id = id.sarama.autora.core.designsystem.R.drawable.ic_motor_seat),
                                contentDescription = "Buka Jok",
                                tint = if (seatHighlighted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(tileIconSize)
                            )
                            Spacer(modifier = Modifier.height(if (isCompactTiles) 4.dp else 8.dp))
                            Text(
                                text = when {
                                    isHolding -> "MEMBUKA..."
                                    seatFlashing -> "JOK DIBUKA"
                                    else -> "BUKA JOK"
                                },
                                style = if (isCompactTiles) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (seatFlashing) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(if (isCompactTiles) 2.dp else 4.dp))
                            Text(
                                text = when {
                                    seatFlashing -> "Perintah terkirim"
                                    else -> "Pembuka bagasi"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    val isLocked = uiState.lockModeAman
                    var showAmanHoldTip by remember { mutableStateOf(false) }
                    LaunchedEffect(showAmanHoldTip) {
                        if (showAmanHoldTip) {
                            kotlinx.coroutines.delay(2200L)
                            showAmanHoldTip = false
                        }
                    }
                    val requireHoldForAman = isModuleConnected && uiState.ignitionOn && !isLocked
                    val normalInteraction = remember { MutableInteractionSource() }
                    val normalPressed by normalInteraction.collectIsPressedAsState()
                    val normalScale by animateFloatAsState(
                        targetValue = if (isModuleConnected && normalPressed) 0.96f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessHigh
                        ),
                        label = "glove_normal_scale"
                    )
                    val lockFill = MaterialTheme.colorScheme.error
                    val lockInk = if (lockFill.luminance() > 0.44f) Color(0xFF1A0608) else Color.White
                    val gloveAmanBg by animateColorAsState(
                        targetValue = when {
                            showAmanHoldTip -> lockFill
                            isModuleConnected && isLocked -> lockFill
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        animationSpec = tween(110),
                        label = "glove_aman_bg"
                    )
                    val normalFill = onlineTint
                    val normalInk = if (normalFill.luminance() > 0.44f) Color(0xFF061B0E) else Color.White
                    val gloveNormalBg by animateColorAsState(
                        targetValue = if (isModuleConnected && !isLocked) normalFill else MaterialTheme.colorScheme.surfaceContainerLow,
                        animationSpec = tween(110),
                        label = "glove_normal_bg"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HoldToConfirmCard(
                            requireHold = requireHoldForAman,
                            onConfirm = { onExecuteAction(MotorAction.MODE_AMAN) },
                            isHardwareReady = isModuleConnected,
                            onShortTapHint = { showAmanHoldTip = true },
                            containerColor = gloveAmanBg,
                            borderColor = if (highContrastSunMode) {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            } else {
                                Color.Transparent
                            },
                            borderWidth = if (highContrastSunMode) 0.5.dp else 0.dp,
                            progressColor = lockFill,
                            shape = MaterialTheme.shapes.extraLarge,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("glove_btn_mode_aman_tile")
                        ) { isHolding, _ ->
                            val isActiveVisual = (isModuleConnected && isLocked) || showAmanHoldTip || isHolding
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Aktifkan Mode Aman",
                                    tint = if (isActiveVisual) lockInk else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(verticalArrangement = Arrangement.Center) {
                                    Text(
                                        text = when {
                                            isHolding -> "MENGUNCI..."
                                            showAmanHoldTip -> "TAHAN 1 DTK"
                                            else -> "MODE AMAN"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isActiveVisual) lockInk else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = when {
                                            !isModuleConnected -> "Perangkat terputus"
                                            isHolding -> "Tahan hingga penuh"
                                            showAmanHoldTip -> "Tahan 1 dtk saat kontak ON"
                                            isLocked -> "Aktif • Kunci fisik mati"
                                            requireHoldForAman -> "Tahan 1 dtk untuk kunci"
                                            else -> "Kunci fisik & motor"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isActiveVisual) lockInk.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = MaterialTheme.shapes.extraLarge,
                            color = gloveNormalBg,
                            shadowElevation = if (isModuleConnected && !isLocked) 6.dp else 0.dp,
                            border = if (highContrastSunMode) {
                                BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            } else null,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .scale(normalScale)
                                .clip(MaterialTheme.shapes.extraLarge)
                                .clickable(
                                    interactionSource = normalInteraction,
                                    indication = if (isModuleConnected) ripple() else null,
                                    onClick = { onExecuteAction(MotorAction.MODE_NORMAL) }
                                )
                                .testTag("glove_btn_mode_normal")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LockOpen,
                                    contentDescription = "Aktifkan Mode Normal",
                                    tint = if (isModuleConnected && !isLocked) normalInk else onlineTint,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(verticalArrangement = Arrangement.Center) {
                                    Text(
                                        text = "MODE NORMAL",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isModuleConnected && !isLocked) normalInk else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (!isModuleConnected) "Perangkat terputus" else if (!isLocked) "Aktif • Siap dinyalakan" else "Kembalikan ke normal",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isModuleConnected && !isLocked) normalInk.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isTouchLocked) {
            var showUnlockTip by remember { mutableStateOf(false) }
            LaunchedEffect(showUnlockTip) {
                if (showUnlockTip) {
                    delay(1400L)
                    showUnlockTip = false
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.68f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showUnlockTip = true }
                    )
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                HoldToConfirmCard(
                    requireHold = true,
                    holdDurationMs = 900,
                    onConfirm = onUnlockTouch,
                    onShortTapHint = { showUnlockTip = true },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    borderColor = MaterialTheme.colorScheme.primary,
                    borderWidth = 2.dp,
                    progressColor = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .fillMaxWidth()
                        .testTag("card_hud_touch_unlock")
                ) { isHolding, _ ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isHolding) Icons.Filled.LockOpen else Icons.Filled.Lock,
                            contentDescription = "Kunci Sentuhan Layar",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = when {
                                isHolding -> "MEMBUKA KUNCI..."
                                showUnlockTip -> "TAHAN 1 DETIK UNTUK BUKA!"
                                else -> "LAYAR TOMBOL TERKUNCI"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Melindungi tombol dari air hujan & sentuhan tak sengaja. Tahan kartu ini 1 detik untuk membuka.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GloveBottomUtilityRow(
    uiState: WifiMotorUiState,
    isTouchLocked: Boolean,
    onlineTint: Color,
    dangerTint: Color,
    onToggleModeAman: () -> Unit,
    onQuickReconnect: () -> Unit,
    onOpenGoogleMaps: () -> Unit
) {
    val isConnected = uiState.isModuleConnected
    val isLocked = uiState.lockModeAman
    val hasModeCardsAbove = !uiState.isCarMode && !uiState.effectiveHasSeatActuator
    val requireHoldForAman = isConnected && !isLocked && uiState.ignitionOn
    var showAmanHoldTip by remember { mutableStateOf(false) }
    LaunchedEffect(showAmanHoldTip) {
        if (showAmanHoldTip) {
            delay(1500L)
            showAmanHoldTip = false
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isTouchLocked) 0.42f else 1f),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. Kiri: Mode Aman / Mode Normal (hanya bila kartu besar tidak tampil di kuadran kanan-bawah) atau Sambung
        if (isConnected && !hasModeCardsAbove) {
            val amanBg = when {
                showAmanHoldTip -> dangerTint
                isLocked -> onlineTint.copy(alpha = 0.16f)
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            }
            val amanBorder = when {
                showAmanHoldTip -> Color.White.copy(alpha = 0.7f)
                isLocked -> onlineTint.copy(alpha = 0.55f)
                else -> dangerTint.copy(alpha = 0.45f)
            }
            val amanFg = when {
                showAmanHoldTip -> if (dangerTint.luminance() > 0.44f) Color(0xFF1A0608) else Color.White
                isLocked -> onlineTint
                else -> dangerTint
            }
            HoldToConfirmCard(
                requireHold = requireHoldForAman,
                onConfirm = { if (!isTouchLocked) onToggleModeAman() },
                isHardwareReady = !isTouchLocked,
                onShortTapHint = { if (!isTouchLocked) showAmanHoldTip = true },
                containerColor = amanBg,
                borderColor = amanBorder,
                borderWidth = 1.2.dp,
                progressColor = dangerTint,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .testTag("glove_btn_mode_aman")
            ) { isHolding, _ ->
                val ink = if (isHolding) {
                    if (dangerTint.luminance() > 0.44f) Color(0xFF1A0608) else Color.White
                } else {
                    amanFg
                }
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isLocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                        contentDescription = if (isLocked) "Buka Mode Aman" else "Aktifkan Mode Aman",
                        tint = ink,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            isHolding -> "Mengunci..."
                            showAmanHoldTip -> "Tahan 1 dtk"
                            isLocked -> "Mode Normal"
                            else -> "Mode Aman"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ink,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else if (!isConnected) {
            FilledTonalButton(
                onClick = onQuickReconnect,
                enabled = !isTouchLocked,
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .testTag("glove_btn_sync")
            ) {
                val isSyncing = uiState.isQuickReconnecting || uiState.isAutoReconnecting
                if (isSyncing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Sambung perangkat",
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Sambung",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 2. Kanan: Google Maps + Tombol Melayang Otomatis
        val mapsInk = if (onlineTint.luminance() > 0.44f) Color(0xFF061B0E) else Color.White
        FilledTonalButton(
            onClick = onOpenGoogleMaps,
            enabled = !isTouchLocked,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = onlineTint,
                contentColor = mapsInk
            ),
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier
                .weight(1f)
                .height(56.dp)
                .testTag("glove_btn_google_maps")
        ) {
            Icon(
                imageVector = Icons.Filled.LocationOn,
                contentDescription = "Buka Google Maps dengan Tombol Melayang",
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Google Maps",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
