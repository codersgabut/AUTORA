package com.sarama.motor.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarama.motor.R
import com.sarama.motor.data.MotorEntity
import com.sarama.motor.data.rememberMotorPhotoBitmap
import com.sarama.motor.network.NetworkValidator
import com.sarama.motor.ui.components.SaramaCarFilledIcon
import com.sarama.motor.ui.components.SaramaDesignTokens
import com.sarama.motor.ui.components.SaramaPageHeader
import com.sarama.motor.ui.components.SaramaSectionLabel
import com.sarama.motor.ui.components.SaramaSurfaceCard
import com.sarama.motor.ui.theme.JetBrainsMonoFamily
import com.sarama.motor.ui.theme.StatusOnline
import com.sarama.motor.ui.theme.StatusOnlineLight
import com.sarama.motor.ui.theme.isCockpitDarkTheme
import com.sarama.motor.viewmodel.WifiMotorUiState

private val MotorCardShape = RoundedCornerShape(24.dp)
private val MotorThumbShape = RoundedCornerShape(18.dp)

@Composable
fun PilihMotorScreen(
    uiState: WifiMotorUiState,
    onSelectMotor: (MotorEntity) -> Unit,
    onSaveMotor: (MotorEntity, Boolean) -> Unit,
    onDeleteMotor: (MotorEntity) -> Unit,
    onSuppressNextBackgroundLock: () -> Unit = {},
    onVerifyOwnerPin: ((String, (Boolean) -> Unit) -> Unit)? = null,
    onVerifyOwnerPattern: ((String, (Boolean) -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var editingMotor by remember { mutableStateOf<MotorEntity?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var motorPendingDelete by remember { mutableStateOf<MotorEntity?>(null) }
    var motorPendingSerialAuth by remember { mutableStateOf<MotorEntity?>(null) }
    var showSerialAuthGate by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "header_motors") {
                val isCar = uiState.isCarMode
                SaramaPageHeader(
                    title = if (isCar) "Garasi Mobil" else "Garasi Motor",
                    subtitle = if (isCar) {
                        "Kelola profil dan perangkat unit mobil."
                    } else {
                        "Kelola profil dan perangkat unit motor."
                    },
                    isCarMode = isCar,
                    isConnected = uiState.isModuleConnected
                )
            }

            item(key = "section_fleet_label") {
                SaramaSectionLabel(
                    text = "Unit Kendaraan Terdaftar",
                    countBadge = "${uiState.motors.size} unit",
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (uiState.motors.isEmpty()) {
                item(key = "empty_fleet_card") {
                    SaramaSurfaceCard(
                        contentPadding = 22.dp,
                        contentSpacing = 10.dp,
                        modifier = Modifier.testTag("card_empty_garage")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                shape = CircleShape,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = SaramaDesignTokens.filledVehicleIcon(uiState.isCarMode),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Belum Ada Profil Kendaraan",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Garasi masih kosong (0 kendaraan). Tambahkan profil ${SaramaDesignTokens.vehicleNounLower(uiState.isCarMode)} Anda untuk menyimpan nama, nomor plat, dan kode perangkat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            FilledTonalButton(
                                onClick = {
                                    editingMotor = null
                                    showEditorDialog = true
                                },
                                modifier = Modifier.testTag("btn_empty_add_motor")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tambah Profil Kendaraan")
                            }
                        }
                    }
                }
            } else {
                items(uiState.motors, key = { it.id }) { motor ->
                    MotorProfileCard(
                        motor = motor,
                        fallbackGlobalSerial = if (motor.isSelected) uiState.settings.deviceSerial else "",
                        canDelete = true,
                        onSelect = { onSelectMotor(motor) },
                        onEdit = {
                            editingMotor = motor
                            showEditorDialog = true
                        },
                        onDelete = { motorPendingDelete = motor }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingMotor = null
                showEditorDialog = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("fab_add_motor")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "Tambah profil kendaraan"
            )
        }
    }

    if (showEditorDialog) {
        val originalSerialForEdit = if (editingMotor?.isSelected == true) {
            editingMotor?.serialNumber?.ifBlank { uiState.settings.deviceSerial }.orEmpty()
        } else {
            editingMotor?.serialNumber.orEmpty()
        }
        MotorEditorDialog(
            initialMotor = editingMotor,
            defaultSerial = originalSerialForEdit,
            onDismiss = { showEditorDialog = false },
            onSave = { motor ->
                showEditorDialog = false
                val oldPhotoPath = editingMotor?.photoPath.orEmpty()
                val commitSave: (MotorEntity) -> Unit = { target ->
                    if (oldPhotoPath.isNotBlank() && oldPhotoPath != target.photoPath) {
                        com.sarama.motor.data.LocalPhotoHelper.deletePhotoFile(oldPhotoPath)
                    }
                    onSaveMotor(target, true)
                }
                val serialChanged = originalSerialForEdit.trim().length >= 6 &&
                    !motor.serialNumber.trim().equals(originalSerialForEdit.trim(), ignoreCase = true)
                val hasPinOrPattern = uiState.settings.hasAppPin || uiState.settings.hasAppPattern
                val hasAppLock = uiState.settings.hasAnyAppLockCredential
                if (serialChanged && hasAppLock) {
                    motorPendingSerialAuth = motor
                    val canUseDeviceBiometric = com.sarama.motor.network.BiometricAuthHelper.isBiometricOrDeviceCredentialAvailable(context)
                    val allowFingerprint = uiState.settings.fingerprintUnlockEnabled && canUseDeviceBiometric
                    when {
                        hasPinOrPattern && allowFingerprint -> {
                            com.sarama.motor.network.BiometricAuthHelper.authenticate(
                                context = context,
                                title = "Verifikasi Ganti Kode Perangkat",
                                subtitle = "Konfirmasi sidik jari sebelum mengganti Kode Perangkat kendaraan.",
                                negativeButtonText = "Pakai Kunci Aplikasi",
                                onNegativeButton = { showSerialAuthGate = true },
                                onSuccess = {
                                    val pending = motorPendingSerialAuth
                                    motorPendingSerialAuth = null
                                    if (pending != null) commitSave(pending)
                                },
                                onError = { showSerialAuthGate = true }
                            )
                        }
                        hasPinOrPattern -> {
                            showSerialAuthGate = true
                        }
                        canUseDeviceBiometric -> {
                            com.sarama.motor.network.BiometricAuthHelper.authenticateWithDeviceCredential(
                                context = context,
                                title = "Verifikasi Ganti Kode Perangkat",
                                subtitle = "Konfirmasi kunci layar HP sebelum mengganti Kode Perangkat kendaraan.",
                                onSuccess = {
                                    val pending = motorPendingSerialAuth
                                    motorPendingSerialAuth = null
                                    if (pending != null) commitSave(pending)
                                },
                                onError = { msg ->
                                    val cancelled = motorPendingSerialAuth
                                    motorPendingSerialAuth = null
                                    if (cancelled != null && cancelled.photoPath.isNotBlank() && cancelled.photoPath != oldPhotoPath) {
                                        com.sarama.motor.data.LocalPhotoHelper.deletePhotoFile(cancelled.photoPath)
                                    }
                                    if (msg.isNotBlank()) {
                                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                        else -> {
                            showSerialAuthGate = true
                        }
                    }
                } else {
                    commitSave(motor)
                }
            },
            onSuppressNextBackgroundLock = onSuppressNextBackgroundLock
        )
    }

    if (showSerialAuthGate && motorPendingSerialAuth != null) {
        val oldPhotoForPending = editingMotor?.photoPath.orEmpty()
        OwnerSecurityAuthGateDialog(
            featureName = "Penggantian Kode Perangkat",
            actionButtonLabel = "Verifikasi & Simpan",
            expectedPin = uiState.settings.appPin,
            expectedPattern = uiState.settings.appPattern,
            biometricLockEnabled = uiState.settings.fingerprintUnlockEnabled,
            preferredLockMethod = uiState.settings.effectivePrimaryLockMethod,
            failedAttempts = uiState.lockFailedAttempts,
            lockoutUntilElapsedMs = uiState.lockoutUntilElapsedMs,
            onVerifyPin = onVerifyOwnerPin,
            onVerifyPattern = onVerifyOwnerPattern,
            onVerified = {
                val pending = motorPendingSerialAuth
                motorPendingSerialAuth = null
                showSerialAuthGate = false
                if (pending != null) {
                    if (oldPhotoForPending.isNotBlank() && oldPhotoForPending != pending.photoPath) {
                        com.sarama.motor.data.LocalPhotoHelper.deletePhotoFile(oldPhotoForPending)
                    }
                    onSaveMotor(pending, true)
                }
            },
            onOpenPinSettings = {
                val cancelled = motorPendingSerialAuth
                motorPendingSerialAuth = null
                showSerialAuthGate = false
                if (cancelled != null && cancelled.photoPath.isNotBlank() && cancelled.photoPath != oldPhotoForPending) {
                    com.sarama.motor.data.LocalPhotoHelper.deletePhotoFile(cancelled.photoPath)
                }
            },
            onDismiss = {
                val cancelled = motorPendingSerialAuth
                motorPendingSerialAuth = null
                showSerialAuthGate = false
                if (cancelled != null && cancelled.photoPath.isNotBlank() && cancelled.photoPath != oldPhotoForPending) {
                    com.sarama.motor.data.LocalPhotoHelper.deletePhotoFile(cancelled.photoPath)
                }
            }
        )
    }

    motorPendingDelete?.let { targetMotor ->
        AlertDialog(
            onDismissRequest = { motorPendingDelete = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = "Hapus Profil Kendaraan?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Profil \"${targetMotor.name}\" akan dihapus permanen."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMotor(targetMotor)
                        motorPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("btn_confirm_delete_motor")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { motorPendingDelete = null },
                    modifier = Modifier.testTag("btn_cancel_delete_motor")
                ) {
                    Text("Batal")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MotorProfileCard(
    motor: MotorEntity,
    fallbackGlobalSerial: String,
    canDelete: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val effectiveSerial = motor.serialNumber.ifBlank { fallbackGlobalSerial }
    val isDark = isCockpitDarkTheme()
    val hasCustomBg = com.sarama.motor.ui.components.LocalHasCustomBackground.current
    val isCarProfile = remember(motor.category) { SaramaDesignTokens.isCarCategory(motor.category) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val cardContainerColor = when {
        motor.isSelected && isDark -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (hasCustomBg) 0.42f else 0.38f)
        hasCustomBg && isDark -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.76f)
        hasCustomBg -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.84f)
        isDark -> MaterialTheme.colorScheme.surfaceContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val cardBorderColor = when {
        motor.isSelected -> primaryColor.copy(alpha = if (isDark) 0.55f else 0.65f)
        hasCustomBg && isDark -> androidx.compose.ui.graphics.Color.White.copy(alpha = 0.16f)
        hasCustomBg -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        isDark -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.52f)
    }

    Surface(
        shape = MotorCardShape,
        color = cardContainerColor,
        tonalElevation = if (hasCustomBg) 0.dp else if (isDark) (if (motor.isSelected) 2.dp else 1.dp) else 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(if (motor.isSelected && !isDark) 1.5.dp else 1.dp, cardBorderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MotorCardShape)
            .clickable(onClick = onSelect)
            .testTag("motor_card_${motor.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Horizontal Editorial Showroom Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val cardPhoto by rememberMotorPhotoBitmap(
                    photoPath = motor.photoPath,
                    maxDimension = 320
                )
                Surface(
                    shape = MotorThumbShape,
                    color = if (motor.isSelected) primaryColor else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (cardPhoto != null) {
                            Image(
                                bitmap = cardPhoto!!,
                                contentDescription = "Foto ${motor.name}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = if (isCarProfile) SaramaCarFilledIcon else Icons.Filled.TwoWheeler,
                                contentDescription = motor.name,
                                tint = if (motor.isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = motor.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (motor.isSelected) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "AKTIF",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        letterSpacing = 0.6.sp
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (motor.brandModel.isNotBlank()) {
                            Text(
                                text = motor.brandModel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        if (motor.plateNumber.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = motor.plateNumber.uppercase(),
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = "${motor.category} • Koneksi Otomatis",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Telemetry & Installed Hardware Tags
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val snReady = effectiveSerial.length >= 6
                val snContainer = if (snReady) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
                val snTint = if (snReady) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    color = snContainer,
                    shape = CircleShape
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Key,
                            contentDescription = null,
                            tint = snTint,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (effectiveSerial.isNotBlank()) {
                                "Kode ${NetworkValidator.maskSerialNumber(effectiveSerial)}"
                            } else {
                                "Kode belum diatur"
                            },
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = snTint
                        )
                    }
                }
                if (isCarProfile) {
                    ModuleCapabilityMiniBadge(
                        icon = SaramaCarFilledIcon,
                        label = "AUTORA PRO • Kunci Sentral"
                    )
                } else if (motor.hasSeatActuator) {
                    ModuleCapabilityMiniBadge(iconRes = com.sarama.motor.core.designsystem.R.drawable.ic_motor_seat, label = "Buka Jok")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))

            // Explicit Quick Action Bar (Pakai / Aktif, Ubah, Hapus)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (motor.isSelected) {
                    FilledTonalButton(
                        onClick = onSelect,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sedang Aktif", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    val isCarItem = motor.category.equals("Mobil", ignoreCase = true) ||
                        com.sarama.motor.data.VehicleMode.isCarSerial(motor.serialNumber)
                    Button(
                        onClick = onSelect,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (isCarItem) SaramaCarFilledIcon else Icons.Filled.TwoWheeler,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (isCarItem) "Pakai Mobil" else "Pakai Motor",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_edit_motor_${motor.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Ubah profil ${motor.name}",
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Ubah", style = MaterialTheme.typography.labelMedium)
                }

                if (canDelete) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_delete_motor_${motor.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Hapus profil ${motor.name}",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
