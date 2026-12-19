package com.sarama.autora.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarama.autora.data.MotorEntity
import com.sarama.autora.data.rememberMotorPhotoBitmap
import com.sarama.autora.network.NetworkValidator
import com.sarama.autora.ui.components.SaramaCarFilledIcon
import com.sarama.autora.ui.components.SaramaDesignTokens
import com.sarama.autora.ui.components.SaramaPageHeader
import com.sarama.autora.ui.components.SaramaSectionLabel
import com.sarama.autora.ui.components.SaramaSurfaceCard
import com.sarama.autora.ui.theme.JetBrainsMonoFamily
import com.sarama.autora.ui.theme.StatusOnline
import com.sarama.autora.ui.theme.StatusOnlineLight
import com.sarama.autora.ui.theme.StatusWarning
import com.sarama.autora.ui.theme.StatusWarningLight
import com.sarama.autora.ui.theme.isCockpitDarkTheme
import com.sarama.autora.viewmodel.WifiMotorUiState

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

    val listState = rememberLazyListState()
    val fabExpanded by remember {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 80 }
    }
    val placementSpring = remember {
        spring<IntOffset>(
            dampingRatio = 0.84f,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        contentPadding = 24.dp,
                        contentSpacing = 12.dp,
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = tween(260, easing = FastOutSlowInEasing),
                                placementSpec = placementSpring,
                                fadeOutSpec = tween(180)
                            )
                            .testTag("card_empty_garage")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                shape = CircleShape,
                                modifier = Modifier.size(62.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = SaramaDesignTokens.filledVehicleIcon(uiState.isCarMode),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(30.dp)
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
                                textAlign = TextAlign.Center
                            )
                            FilledTonalButton(
                                onClick = {
                                    editingMotor = null
                                    showEditorDialog = true
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_empty_add_motor")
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
                        isLiveConnected = motor.isSelected && uiState.isModuleConnected,
                        canDelete = true,
                        onSelect = { onSelectMotor(motor) },
                        onEdit = {
                            editingMotor = motor
                            showEditorDialog = true
                        },
                        onDelete = { motorPendingDelete = motor },
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(260, easing = FastOutSlowInEasing),
                            placementSpec = placementSpring,
                            fadeOutSpec = tween(180)
                        )
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                editingMotor = null
                showEditorDialog = true
            },
            expanded = fabExpanded && uiState.motors.isNotEmpty(),
            icon = {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Tambah profil kendaraan"
                )
            },
            text = {
                Text(
                    text = if (uiState.isCarMode) "Tambah Mobil" else "Tambah Motor",
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("fab_add_motor")
        )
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
                        com.sarama.autora.data.LocalPhotoHelper.deletePhotoFile(oldPhotoPath)
                    }
                    onSaveMotor(target, true)
                }
                val serialChanged = originalSerialForEdit.trim().length >= 6 &&
                    !motor.serialNumber.trim().equals(originalSerialForEdit.trim(), ignoreCase = true)
                val hasAppLock = uiState.settings.hasAnyAppLockCredential
                if (serialChanged && hasAppLock) {
                    motorPendingSerialAuth = motor
                    com.sarama.autora.network.BiometricAuthHelper.requestProtectedAccess(
                        context = context,
                        settings = uiState.settings,
                        title = "Verifikasi Ganti Kode Perangkat",
                        subtitle = "Konfirmasi sidik jari sebelum mengganti Kode Perangkat kendaraan.",
                        deviceCredentialSubtitle = "Konfirmasi kunci layar HP sebelum mengganti Kode Perangkat kendaraan.",
                        onAuthorized = {
                            val pending = motorPendingSerialAuth
                            motorPendingSerialAuth = null
                            if (pending != null) commitSave(pending)
                        },
                        onFallbackToAppLockDialog = { showSerialAuthGate = true },
                        onDeviceCredentialError = { msg ->
                            val cancelled = motorPendingSerialAuth
                            motorPendingSerialAuth = null
                            if (cancelled != null && cancelled.photoPath.isNotBlank() && cancelled.photoPath != oldPhotoPath) {
                                com.sarama.autora.data.LocalPhotoHelper.deletePhotoFile(cancelled.photoPath)
                            }
                            if (msg.isNotBlank()) {
                                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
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
                        com.sarama.autora.data.LocalPhotoHelper.deletePhotoFile(oldPhotoForPending)
                    }
                    onSaveMotor(pending, true)
                }
            },
            onOpenPinSettings = {
                val cancelled = motorPendingSerialAuth
                motorPendingSerialAuth = null
                showSerialAuthGate = false
                if (cancelled != null && cancelled.photoPath.isNotBlank() && cancelled.photoPath != oldPhotoForPending) {
                    com.sarama.autora.data.LocalPhotoHelper.deletePhotoFile(cancelled.photoPath)
                }
            },
            onDismiss = {
                val cancelled = motorPendingSerialAuth
                motorPendingSerialAuth = null
                showSerialAuthGate = false
                if (cancelled != null && cancelled.photoPath.isNotBlank() && cancelled.photoPath != oldPhotoForPending) {
                    com.sarama.autora.data.LocalPhotoHelper.deletePhotoFile(cancelled.photoPath)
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
    isLiveConnected: Boolean,
    canDelete: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val effectiveSerial = motor.serialNumber.ifBlank { fallbackGlobalSerial }
    val isDark = isCockpitDarkTheme()
    val hasCustomBg = com.sarama.autora.ui.components.LocalHasCustomBackground.current
    val isCarProfile = remember(motor.category, motor.serialNumber) {
        SaramaDesignTokens.isCarCategory(motor.category) ||
            com.sarama.autora.data.VehicleMode.isCarSerial(motor.serialNumber)
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val onlineTint = if (isDark) StatusOnline else StatusOnlineLight
    val warningTint = if (isDark) StatusWarning else StatusWarningLight

    val targetContainerColor = when {
        motor.isSelected && isDark -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (hasCustomBg) 0.44f else 0.40f)
        motor.isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (hasCustomBg) 0.34f else 0.24f)
        hasCustomBg && isDark -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.78f)
        hasCustomBg -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.86f)
        isDark -> MaterialTheme.colorScheme.surfaceContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val targetBorderColor = when {
        motor.isSelected -> primaryColor.copy(alpha = if (isDark) 0.62f else 0.72f)
        hasCustomBg && isDark -> Color.White.copy(alpha = 0.16f)
        hasCustomBg -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        isDark -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.52f)
    }

    val cardContainerColor by animateColorAsState(
        targetValue = targetContainerColor,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "card_container_color"
    )
    val cardBorderColor by animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "card_border_color"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (motor.isSelected) 1.5.dp else 1.dp,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "card_border_width"
    )
    val tonalElevation by animateDpAsState(
        targetValue = when {
            hasCustomBg -> 0.dp
            motor.isSelected && isDark -> 3.dp
            isDark -> 1.dp
            motor.isSelected -> 2.dp
            else -> 0.dp
        },
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "card_tonal_elevation"
    )
    val thumbBgColor by animateColorAsState(
        targetValue = if (motor.isSelected) primaryColor else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "thumb_bg_color"
    )
    val thumbIconTint by animateColorAsState(
        targetValue = if (motor.isSelected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "thumb_icon_tint"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "card_press_scale"
    )

    Surface(
        shape = MotorCardShape,
        color = cardContainerColor,
        tonalElevation = tonalElevation,
        shadowElevation = 0.dp,
        border = BorderStroke(borderWidth, cardBorderColor),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(MotorCardShape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onSelect
            )
            .testTag("motor_card_${motor.id}")
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isCompact = maxWidth < 330.dp
            val isWide = maxWidth >= 500.dp
            val cardPadding = if (isCompact) 13.dp else if (isWide) 18.dp else 16.dp
            val thumbSize = if (isCompact) 58.dp else if (isWide) 76.dp else 68.dp
            val headerSpacing = if (isCompact) 11.dp else 14.dp

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = 0.85f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                    .padding(cardPadding),
                verticalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 12.dp)
            ) {
                // Header identitas kendaraan responsif
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(headerSpacing)
                ) {
                    val cardPhoto by rememberMotorPhotoBitmap(
                        photoPath = motor.photoPath,
                        maxDimension = 320
                    )
                    Box(modifier = Modifier.size(thumbSize)) {
                        Surface(
                            shape = MotorThumbShape,
                            color = thumbBgColor,
                            modifier = Modifier.fillMaxSize()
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
                                        tint = thumbIconTint,
                                        modifier = Modifier.size(if (isCompact) 26.dp else 30.dp)
                                    )
                                }
                            }
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = motor.isSelected,
                            enter = scaleIn(
                                initialScale = 0.5f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                            ) + fadeIn(tween(180)),
                            exit = scaleOut(targetScale = 0.5f) + fadeOut(tween(120)),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(2.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isLiveConnected) onlineTint else primaryColor,
                                border = BorderStroke(1.5.dp, cardContainerColor),
                                modifier = Modifier.size(18.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = motor.name,
                                style = if (isWide) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            AnimatedVisibility(
                                visible = motor.isSelected,
                                enter = fadeIn(tween(180)) +
                                    scaleIn(initialScale = 0.8f, animationSpec = spring(dampingRatio = 0.72f)) +
                                    expandHorizontally(tween(200, easing = FastOutSlowInEasing)),
                                exit = fadeOut(tween(120)) +
                                    scaleOut(targetScale = 0.8f) +
                                    shrinkHorizontally(tween(160))
                            ) {
                                Surface(
                                    color = primaryColor,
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
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (motor.brandModel.isNotBlank()) {
                                Text(
                                    text = motor.brandModel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (motor.plateNumber.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(
                                        width = 0.8.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
                                    )
                                ) {
                                    Text(
                                        text = motor.plateNumber.uppercase(),
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            letterSpacing = 0.5.sp
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "${motor.category} • Koneksi Otomatis",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Status & informasi perangkat ringkas
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val snReady = effectiveSerial.length >= 6
                    val snContainer = when {
                        snReady -> MaterialTheme.colorScheme.tertiaryContainer
                        else -> warningTint.copy(alpha = if (isDark) 0.16f else 0.12f)
                    }
                    val snTint = when {
                        snReady -> MaterialTheme.colorScheme.onTertiaryContainer
                        else -> warningTint
                    }
                    Surface(
                        color = snContainer,
                        shape = CircleShape,
                        border = if (snReady) {
                            null
                        } else {
                            BorderStroke(0.8.dp, warningTint.copy(alpha = 0.35f))
                        }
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
                                color = snTint,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = isLiveConnected,
                        enter = fadeIn(tween(200)) + expandHorizontally(tween(220, easing = FastOutSlowInEasing)),
                        exit = fadeOut(tween(140)) + shrinkHorizontally(tween(180))
                    ) {
                        Surface(
                            color = onlineTint.copy(alpha = if (isDark) 0.18f else 0.12f),
                            shape = CircleShape,
                            border = BorderStroke(0.8.dp, onlineTint.copy(alpha = 0.38f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(onlineTint)
                                )
                                Text(
                                    text = "Terhubung",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = onlineTint,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    if (isCarProfile) {
                        ModuleCapabilityMiniBadge(
                            icon = SaramaCarFilledIcon,
                            label = "Autora - Mobil • Kunci Sentral"
                        )
                    } else if (motor.hasSeatActuator) {
                        ModuleCapabilityMiniBadge(
                            iconRes = com.sarama.autora.core.designsystem.R.drawable.ic_motor_seat,
                            label = "Buka Jok"
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

                // Baris aksi cepat dengan transisi mulus & target sentuh >= 48.dp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedContent(
                        targetState = motor.isSelected,
                        transitionSpec = {
                            (fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                                scaleIn(initialScale = 0.96f, animationSpec = tween(200, easing = FastOutSlowInEasing))) togetherWith
                                (fadeOut(tween(120)) + scaleOut(targetScale = 0.96f, animationSpec = tween(120)))
                        },
                        modifier = Modifier.weight(1f),
                        label = "select_motor_action_transition"
                    ) { selected ->
                        if (selected) {
                            FilledTonalButton(
                                onClick = onSelect,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Sedang Aktif",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Button(
                                onClick = onSelect,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (isCarProfile) SaramaCarFilledIcon else Icons.Filled.TwoWheeler,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isCarProfile) "Pakai Mobil" else "Pakai Motor",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onEdit,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(
                            horizontal = if (isCompact) 10.dp else 14.dp,
                            vertical = 10.dp
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_edit_motor_${motor.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Ubah profil ${motor.name}",
                            modifier = Modifier.size(15.dp)
                        )
                        if (!isCompact) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Ubah",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    if (canDelete) {
                        IconButton(
                            onClick = onDelete,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = if (isDark) 0.36f else 0.45f),
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_delete_motor_${motor.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Hapus profil ${motor.name}",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
