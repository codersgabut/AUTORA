package id.sarama.autora.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.network.RemoteAccess
import id.sarama.autora.network.remoteAccess
import id.sarama.autora.data.MotorAction
import id.sarama.autora.data.VehicleMode
import id.sarama.autora.ui.components.LowBatterySafeguardBanner
import id.sarama.autora.ui.components.WalkAwayAlertBanner
import id.sarama.autora.ui.theme.ChakraPetchFamily
import id.sarama.autora.ui.theme.isCockpitDarkTheme
import id.sarama.autora.viewmodel.WifiMotorUiState

private val OverlayBannerShape = RoundedCornerShape(20.dp)

private fun overlayEnterTransition() =
    slideInVertically(
        initialOffsetY = { -it / 2 },
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow
        )
    ) + scaleIn(
        initialScale = 0.94f,
        animationSpec = spring(
            dampingRatio = 0.80f,
            stiffness = Spring.StiffnessMedium
        )
    ) + fadeIn(animationSpec = tween(220)) + expandVertically(expandFrom = Alignment.Top)

private fun overlayExitTransition() =
    slideOutVertically(
        targetOffsetY = { -it / 2 },
        animationSpec = tween(180, easing = FastOutSlowInEasing)
    ) + scaleOut(
        targetScale = 0.95f,
        animationSpec = tween(180)
    ) + fadeOut(animationSpec = tween(160)) + shrinkVertically(shrinkTowards = Alignment.Top)

/**
 * Modular floating overlay stack positioned on top of the cockpit with spring entrance/exit
 * animations so alert, warm-up, update, and setup banners NEVER push cockpit buttons or bottom dock.
 */
@Composable
internal fun CockpitFloatingOverlayStack(
    uiState: WifiMotorUiState,
    warmUpPopupHidden: Boolean,
    onMinimizeWarmUp: () -> Unit,
    onExtendWarmUp: () -> Unit,
    onStopWarmUpAndKill: () -> Unit,
    onCancelWarmUpKeepRunning: () -> Unit,
    onSelectVehicleMode: (VehicleMode) -> Unit,
    onOpenVehicleEditor: () -> Unit,
    onOpenAppUpdateSheet: () -> Unit,
    onDismissAppUpdateBanner: () -> Unit,
    onOpenFirmwareUpdate: () -> Unit = {},
    onDismissFirmwareUpdateBanner: () -> Unit = {},
    onDismissLowBatteryAlert: () -> Unit,
    onDismissWalkAwayAlert: () -> Unit,
    onDismissAlarmAlert: () -> Unit,
    onExecuteAction: (MotorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeMotor = uiState.matchingSelectedMotor ?: uiState.selectedMotor
    val availableUpdate = uiState.availableAppUpdate
    val availableFirmware = uiState.availableFirmwareUpdate
    val showWarmUp = uiState.warmUpTimer.isRunning && !warmUpPopupHidden
    val showHardwareMismatch = uiState.isVehicleModeHardwareMismatch
    val showMissingProfile = !showHardwareMismatch && uiState.hasMissingProfileForActiveMode
    val showLowBattery = uiState.lowBatteryAlertMessage != null
    val showWalkAway = uiState.walkAwayAlertMessage != null
    val showAlarmVibration = uiState.alarmVibrationAlert != null
    val showPhysicalKeyLeftOn = !uiState.isCarMode && uiState.isModuleConnected && uiState.physicalKeyOn && !uiState.ignitionOn
    val showRfNoPhoneWarning = uiState.isModuleConnected &&
        uiState.firmwareCapabilities.hasRfNoPhone &&
        // Izin sementara saja; "Selalu" adalah pilihan tetap pemilik
        remoteAccess(uiState.rfAllowNoPhone, uiState.emergencyPinSet, uiState.lending) == RemoteAccess.TEMPORARY
    val showAppUpdate = availableUpdate != null && !uiState.isAppUpdateBannerDismissed
    val showFirmwareUpdate = !showAppUpdate && availableFirmware != null && !uiState.isFirmwareUpdateBannerDismissed
    val showMissingSerial = !showMissingProfile && !uiState.settings.isSerialConfigured // Belum ada profil: satu ajakan saja

    var lastAlarmAlert by remember { mutableStateOf("") }
    if (uiState.alarmVibrationAlert != null) lastAlarmAlert = uiState.alarmVibrationAlert
    var lastLowBatteryAlert by remember { mutableStateOf("") }
    if (uiState.lowBatteryAlertMessage != null) lastLowBatteryAlert = uiState.lowBatteryAlertMessage
    var lastWalkAwayAlert by remember { mutableStateOf("") }
    if (uiState.walkAwayAlertMessage != null) lastWalkAwayAlert = uiState.walkAwayAlertMessage
    var lastUpdateVersion by remember { mutableStateOf("") }
    if (availableUpdate != null) lastUpdateVersion = availableUpdate.normalizedVersion
    var lastFirmwareVersionLabel by remember { mutableStateOf("") }
    if (availableFirmware != null) {
        lastFirmwareVersionLabel = "v${availableFirmware.currentVersion} → v${availableFirmware.targetVersion}"
    }

    val hasAnyOverlayVisible = showAlarmVibration || showPhysicalKeyLeftOn || showRfNoPhoneWarning || showWarmUp || showHardwareMismatch ||
        showMissingProfile || showLowBattery || showWalkAway || showAppUpdate || showFirmwareUpdate || showMissingSerial

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState(), enabled = hasAnyOverlayVisible)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedVisibility(
            visible = showPhysicalKeyLeftOn,
            enter = overlayEnterTransition(),
            exit = overlayExitTransition(),
            label = "overlay_physical_key_left_on"
        ) {
            WalkAwayAlertBanner(
                title = "KUNCI KONTAK MASIH ON",
                message = if (uiState.lockModeAman) {
                    "Kunci kontak fisik masih di posisi ON saat Mode Aman. Putar ke OFF agar aman saat parkir."
                } else {
                    "Kunci kontak fisik masih di posisi ON (pengaman). Putar OFF dulu lalu ON kembali untuk menyalakan motor."
                },
                showDismissButton = false,
                onDismiss = {}
            )
        }
        AnimatedVisibility(
            visible = showRfNoPhoneWarning,
            enter = overlayEnterTransition(),
            exit = overlayExitTransition(),
            label = "overlay_rf_no_phone_warning"
        ) {
            RfNoPhoneActiveBanner(
                onRestoreRequirePhone = { onExecuteAction(MotorAction.RF_ALLOW_NO_PHONE_OFF) }
            )
        }
        AnimatedVisibility(
            visible = showAlarmVibration,
            enter = overlayEnterTransition(),
            exit = overlayExitTransition(),
            label = "overlay_alarm_vibration"
        ) {
            VibrationAlertBanner(
                message = lastAlarmAlert,
                onLockAman = {
                    onDismissAlarmAlert()
                    onExecuteAction(if (uiState.isCarMode) MotorAction.CAR_MODE_AMAN else MotorAction.MODE_AMAN)
                },
                onDismiss = onDismissAlarmAlert
            )
        }

        AnimatedVisibility(
            visible = showWarmUp,
            enter = overlayEnterTransition(),
            exit = overlayExitTransition(),
            label = "overlay_warmup_active"
        ) {
            ActiveWarmUpCard(
                warmUpState = uiState.warmUpTimer,
                onExtendWarmUp = onExtendWarmUp,
                onStopAndKill = onStopWarmUpAndKill,
                onCancelKeepRunning = onCancelWarmUpKeepRunning,
                onMinimize = onMinimizeWarmUp
            )
        }

        AnimatedVisibility(
            visible = showHardwareMismatch,
            enter = overlayEnterTransition(),
            exit = overlayExitTransition(),
            label = "overlay_hardware_mismatch"
        ) {
            HardwareMismatchOverlayBanner(
                hwIsCar = uiState.connectedHardwareIsCar == true,
                onSwitchMode = { targetMode -> onSelectVehicleMode(targetMode) }
            )
        }

        AnimatedVisibility(
            visible = showMissingProfile,
            enter = overlayEnterTransition(),
            exit = overlayExitTransition(),
            label = "overlay_missing_profile"
        ) {
            MissingGarageProfileOverlayBanner(
                isCarMode = uiState.isCarMode,
                onOpenVehicleEditor = onOpenVehicleEditor
            )
        }

        AnimatedVisibility(
            visible = showLowBattery,
            enter = overlayEnterTransition(),
            exit = overlayExitTransition(),
            label = "overlay_low_battery"
        ) {
            LowBatterySafeguardBanner(
                message = lastLowBatteryAlert,
                onDismiss = onDismissLowBatteryAlert
            )
        }

        AnimatedVisibility(
            visible = showWalkAway && !showPhysicalKeyLeftOn,
            enter = overlayEnterTransition(),
            exit = overlayExitTransition(),
            label = "overlay_walk_away"
        ) {
            WalkAwayAlertBanner(
                message = lastWalkAwayAlert,
                onDismiss = onDismissWalkAwayAlert
            )
        }

        AnimatedVisibility(
            visible = showAppUpdate,
            enter = overlayEnterTransition(),
            exit = overlayExitTransition(),
            label = "overlay_app_update"
        ) {
            AppUpdateOverlayBanner(
                normalizedVersion = lastUpdateVersion,
                onOpenSheet = onOpenAppUpdateSheet,
                onDismiss = onDismissAppUpdateBanner
            )
        }

        AnimatedVisibility(
            visible = showFirmwareUpdate,
            enter = overlayEnterTransition(),
            exit = overlayExitTransition(),
            label = "overlay_firmware_update"
        ) {
            FirmwareUpdateOverlayBanner(
                versionTransition = lastFirmwareVersionLabel,
                onOpenOta = onOpenFirmwareUpdate,
                onDismiss = onDismissFirmwareUpdateBanner
            )
        }

        AnimatedVisibility(
            visible = showMissingSerial,
            enter = overlayEnterTransition(),
            exit = overlayExitTransition(),
            label = "overlay_missing_serial"
        ) {
            MissingSerialOverlayBanner(
                isCarMode = uiState.isCarMode,
                onOpenVehicleEditor = onOpenVehicleEditor
            )
        }
    }
}

@Composable
internal fun HardwareMismatchOverlayBanner(
    hwIsCar: Boolean,
    onSwitchMode: (VehicleMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isCockpitDarkTheme()
    val targetMode = if (hwIsCar) VehicleMode.CAR else VehicleMode.MOTOR
    val alertAccent = MaterialTheme.colorScheme.error
    val infiniteTransition = rememberInfiniteTransition(label = "mismatch_pulse")
    val dotScale by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mismatch_dot_scale"
    )
    val bgBrush = if (isDark) {
        Brush.horizontalGradient(listOf(Color(0xF5220D14), Color(0xF5150A11)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFAFFF5F5), Color(0xFAFFEBEE)))
    }
    val textColor = if (isDark) Color(0xFFFFB4AB) else Color(0xFF93000A)

    Surface(
        shape = OverlayBannerShape,
        color = Color.Transparent,
        border = BorderStroke(1.2.dp, alertAccent.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onSwitchMode(targetMode) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgBrush)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .scale(dotScale)
                    .clip(CircleShape)
                    .background(alertAccent)
            )
            Text(
                text = if (hwIsCar) {
                    "Modul Mobil terhubung • Tombol Motor diblokir"
                } else {
                    "Modul Motor terhubung • Tombol Mobil diblokir"
                },
                fontFamily = ChakraPetchFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(alertAccent)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (hwIsCar) "KE MOBIL" else "KE MOTOR",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onError
                )
            }
        }
    }
}

@Composable
internal fun MissingGarageProfileOverlayBanner(
    isCarMode: Boolean,
    onOpenVehicleEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isCockpitDarkTheme()
    val accent = MaterialTheme.colorScheme.primary
    val targetLabel = if (isCarMode) "mobil" else "motor"
    val bgBrush = if (isDark) {
        Brush.horizontalGradient(listOf(Color(0xF50E1B2B), Color(0xF50A1422)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFAFFFFFF), Color(0xFAF0F6FD)))
    }
    val inkPrimary = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)

    Surface(
        shape = OverlayBannerShape,
        color = Color.Transparent,
        border = BorderStroke(1.1.dp, accent.copy(alpha = 0.48f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("banner_missing_garage_profile")
            .clickable(onClick = onOpenVehicleEditor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgBrush)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Belum ada profil $targetLabel di Garasi",
                fontFamily = ChakraPetchFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(accent)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "+ Tambah",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
internal fun FirmwareUpdateOverlayBanner(
    versionTransition: String,
    onOpenOta: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isCockpitDarkTheme()
    val accent = if (isDark) id.sarama.autora.ui.theme.StatusOnline else id.sarama.autora.ui.theme.StatusOnlineLight
    val bgBrush = if (isDark) {
        Brush.horizontalGradient(listOf(Color(0xF50B201A), Color(0xF5091814)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFAFFFFFF), Color(0xFAEBFBF4)))
    }
    val inkPrimary = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)

    Surface(
        shape = OverlayBannerShape,
        color = Color.Transparent,
        border = BorderStroke(1.1.dp, accent.copy(alpha = 0.52f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("banner_firmware_update")
            .clickable(onClick = onOpenOta)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgBrush)
                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pembaruan Perangkat Tersedia",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (versionTransition.isNotBlank()) {
                    Text(
                        text = versionTransition,
                        fontFamily = ChakraPetchFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(accent)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "Perbarui",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Tutup notifikasi pembaruan perangkat",
                    tint = inkPrimary.copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
internal fun AppUpdateOverlayBanner(
    normalizedVersion: String,
    onOpenSheet: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isCockpitDarkTheme()
    val accent = MaterialTheme.colorScheme.secondary
    val bgBrush = if (isDark) {
        Brush.horizontalGradient(listOf(Color(0xF5101D2D), Color(0xF50B1522)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFAFFFFFF), Color(0xFAF2F8FC)))
    }
    val inkPrimary = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val inkMuted = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)

    Surface(
        shape = OverlayBannerShape,
        color = Color.Transparent,
        border = BorderStroke(1.1.dp, accent.copy(alpha = 0.50f)),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onOpenSheet)
            .testTag("banner_in_app_update")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgBrush)
                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (isDark) 0.18f else 0.12f))
                    .border(1.dp, accent.copy(alpha = 0.42f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Pembaruan Aplikasi",
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pembaruan Aplikasi v$normalizedVersion",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = inkPrimary
                )
                Text(
                    text = "Ketuk untuk unduh & pasang langsung di aplikasi",
                    style = MaterialTheme.typography.labelSmall,
                    color = inkMuted
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(inkMuted.copy(alpha = if (isDark) 0.14f else 0.10f))
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Tutup info pembaruan",
                    tint = inkMuted,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
internal fun MissingSerialOverlayBanner(
    isCarMode: Boolean,
    onOpenVehicleEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isCockpitDarkTheme()
    val accent = MaterialTheme.colorScheme.primary
    val bgBrush = if (isDark) {
        Brush.horizontalGradient(listOf(Color(0xF50F1C2C), Color(0xF50A1420)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFAFFFFFF), Color(0xFAF0F6FD)))
    }
    val inkPrimary = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val inkMuted = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)

    Surface(
        shape = OverlayBannerShape,
        color = Color.Transparent,
        border = BorderStroke(1.1.dp, accent.copy(alpha = 0.50f)),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onOpenVehicleEditor)
            .testTag("banner_missing_serial")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgBrush)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (isDark) 0.18f else 0.12f))
                    .border(1.dp, accent.copy(alpha = 0.42f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Key,
                    contentDescription = "Atur Kode Perangkat",
                    tint = accent,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Kode Perangkat Belum Diatur",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = inkPrimary
                )
                Text(
                    text = if (isCarMode) {
                        "Ketuk untuk memasukkan Kode Perangkat mobil"
                    } else {
                        "Ketuk untuk memasukkan Kode Perangkat motor"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = inkMuted
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = accent
            )
        }
    }
}

@Composable
internal fun RfNoPhoneActiveBanner(
    onRestoreRequirePhone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = OverlayBannerShape,
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("banner_rf_no_phone_active")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = "Peringatan mode Remote Tanpa HP aktif",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Remote Tanpa HP Sementara",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = "Berakhir sendiri. Ketuk bila remote sudah kembali.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                )
            }
            FilledTonalButton(
                onClick = onRestoreRequirePhone,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("banner_rf_restore_phone_btn")
            ) {
                Text(
                    text = "Wajibkan HP",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
