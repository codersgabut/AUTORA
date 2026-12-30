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
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
 * animations so alert, warm-up, and setup banners NEVER push cockpit buttons or bottom dock.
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
    onDismissLowBatteryAlert: () -> Unit,
    onDismissWalkAwayAlert: () -> Unit,
    onDismissAlarmAlert: () -> Unit,
    onExecuteAction: (MotorAction) -> Unit,
    modifier: Modifier = Modifier
) {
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
    val showMissingSerial = !showMissingProfile && !uiState.settings.isSerialConfigured // Belum ada profil: satu ajakan saja

    var lastAlarmAlert by remember { mutableStateOf("") }
    if (uiState.alarmVibrationAlert != null) lastAlarmAlert = uiState.alarmVibrationAlert
    var lastLowBatteryAlert by remember { mutableStateOf("") }
    if (uiState.lowBatteryAlertMessage != null) lastLowBatteryAlert = uiState.lowBatteryAlertMessage
    var lastWalkAwayAlert by remember { mutableStateOf("") }
    if (uiState.walkAwayAlertMessage != null) lastWalkAwayAlert = uiState.walkAwayAlertMessage

    val hasAnyOverlayVisible = showAlarmVibration || showPhysicalKeyLeftOn || showRfNoPhoneWarning || showWarmUp || showHardwareMismatch ||
        showMissingProfile || showLowBattery || showWalkAway || showMissingSerial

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
                    "Kunci kontak fisik masih di posisi ON (pengaman). Putar OFF dulu lalu ON kembali untuk menghidupkan motor."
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
                endHint = warmUpCardHint(uiState.isCarMode, uiState.motorStandTest),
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
                    "Terhubung ke mobil. Beralih ke Mode Mobil."
                } else {
                    "Terhubung ke motor. Beralih ke Mode Motor."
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
                    contentDescription = "Peringatan: Remote Tanpa Ponsel aktif",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Remote Tanpa Ponsel Sementara",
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
                    text = "Wajibkan Ponsel",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
