package com.sarama.motor.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarama.motor.data.MotorAction
import com.sarama.motor.data.VehicleMode
import com.sarama.motor.ui.components.LowBatterySafeguardBanner
import com.sarama.motor.ui.components.WalkAwayAlertBanner
import com.sarama.motor.ui.theme.ChakraPetchFamily
import com.sarama.motor.viewmodel.WifiMotorUiState

private val OverlayBannerShape = RoundedCornerShape(18.dp)

/**
 * Modular floating overlay stack positioned on top of the cockpit so alert, warm-up,
 * update, and setup banners NEVER push cockpit buttons or the bottom utility dock.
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
    onOpenMotorsScreen: () -> Unit,
    onOpenSerialScreen: () -> Unit,
    onOpenAppUpdateSheet: () -> Unit,
    onDismissAppUpdateBanner: () -> Unit,
    onDismissLowBatteryAlert: () -> Unit,
    onDismissWalkAwayAlert: () -> Unit,
    onDismissAlarmAlert: () -> Unit,
    onExecuteAction: (MotorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeMotor = uiState.matchingSelectedMotor ?: uiState.selectedMotor
    val availableUpdate = uiState.availableAppUpdate
    val showWarmUp = uiState.warmUpTimer.isRunning && !warmUpPopupHidden
    val showHardwareMismatch = uiState.isVehicleModeHardwareMismatch
    val showMissingProfile = !showHardwareMismatch && uiState.hasMissingProfileForActiveMode
    val showLowBattery = uiState.lowBatteryAlertMessage != null
    val showWalkAway = uiState.walkAwayAlertMessage != null
    val showAlarmVibration = uiState.alarmVibrationAlert != null
    val showAppUpdate = availableUpdate != null && !uiState.appUpdateBannerDismissed
    val showMissingSerial = !uiState.settings.isSerialConfigured

    val hasAnyOverlay = showWarmUp ||
        showHardwareMismatch ||
        showMissingProfile ||
        showLowBattery ||
        showWalkAway ||
        showAlarmVibration ||
        showAppUpdate ||
        showMissingSerial

    if (!hasAnyOverlay) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showAlarmVibration) {
            VibrationAlertBanner(
                message = uiState.alarmVibrationAlert.orEmpty(),
                onLockAman = {
                    onDismissAlarmAlert()
                    onExecuteAction(if (uiState.isCarMode) MotorAction.CAR_MODE_AMAN else MotorAction.MODE_AMAN)
                },
                onDismiss = onDismissAlarmAlert
            )
        }

        if (showWarmUp) {
            ActiveWarmUpCard(
                warmUpState = uiState.warmUpTimer,
                onExtendWarmUp = onExtendWarmUp,
                onStopAndKill = onStopWarmUpAndKill,
                onCancelKeepRunning = onCancelWarmUpKeepRunning,
                onMinimize = onMinimizeWarmUp
            )
        }

        if (showHardwareMismatch) {
            HardwareMismatchOverlayBanner(
                hwIsCar = uiState.connectedHardwareIsCar == true,
                onSwitchMode = { targetMode -> onSelectVehicleMode(targetMode) }
            )
        } else if (showMissingProfile) {
            MissingGarageProfileOverlayBanner(
                isCarMode = uiState.isCarMode,
                onOpenMotorsScreen = onOpenMotorsScreen
            )
        }

        if (showLowBattery) {
            LowBatterySafeguardBanner(
                message = uiState.lowBatteryAlertMessage.orEmpty(),
                onOpenSeat = { onExecuteAction(MotorAction.SEAT) },
                onDismiss = onDismissLowBatteryAlert,
                hasSeat = !uiState.isCarMode && (activeMotor?.hasSeatActuator ?: false)
            )
        }

        if (showWalkAway) {
            WalkAwayAlertBanner(
                message = uiState.walkAwayAlertMessage.orEmpty(),
                onDismiss = onDismissWalkAwayAlert
            )
        }

        if (showAppUpdate && availableUpdate != null) {
            AppUpdateOverlayBanner(
                normalizedVersion = availableUpdate.normalizedVersion,
                onOpenSheet = onOpenAppUpdateSheet,
                onDismiss = onDismissAppUpdateBanner
            )
        }

        if (showMissingSerial) {
            MissingSerialOverlayBanner(
                isCarMode = uiState.isCarMode,
                onOpenSerialScreen = onOpenSerialScreen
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
    val targetMode = if (hwIsCar) VehicleMode.CAR else VehicleMode.MOTOR
    Surface(
        shape = OverlayBannerShape,
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onSwitchMode(targetMode) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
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
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.error)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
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
    onOpenMotorsScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val targetLabel = if (isCarMode) "mobil" else "motor"
    Surface(
        shape = OverlayBannerShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("banner_missing_garage_profile")
            .clickable(onClick = onOpenMotorsScreen)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Belum ada profil $targetLabel di Garasi",
                fontFamily = ChakraPetchFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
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
internal fun AppUpdateOverlayBanner(
    normalizedVersion: String,
    onOpenSheet: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = OverlayBannerShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onOpenSheet)
            .testTag("banner_in_app_update")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = "Pembaruan Aplikasi",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pembaruan Aplikasi v$normalizedVersion",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = "Ketuk untuk unduh & pasang langsung di aplikasi",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Tutup info pembaruan",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
internal fun MissingSerialOverlayBanner(
    isCarMode: Boolean,
    onOpenSerialScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = OverlayBannerShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onOpenSerialScreen)
            .testTag("banner_missing_serial")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Key,
                contentDescription = "Atur Kode Perangkat",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Kode Perangkat Belum Diatur",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = if (isCarMode) {
                        "Ketuk untuk memasukkan Kode Perangkat mobil"
                    } else {
                        "Ketuk untuk memasukkan Kode Perangkat motor"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}
