package id.sarama.autora.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.data.LocalPhotoHelper
import id.sarama.autora.data.MotorEntity
import id.sarama.autora.data.VehicleMode
import id.sarama.autora.data.rememberMotorPhotoBitmap
import id.sarama.autora.network.NetworkValidator
import id.sarama.autora.ui.components.LocalHasCustomBackground
import id.sarama.autora.ui.components.SaramaCarFilledIcon
import id.sarama.autora.ui.components.SaramaDesignTokens
import id.sarama.autora.ui.components.SaramaPageHeader
import id.sarama.autora.ui.components.SaramaSectionLabel
import id.sarama.autora.ui.theme.JetBrainsMonoFamily
import id.sarama.autora.ui.theme.StatusOnline
import id.sarama.autora.ui.theme.StatusOnlineLight
import id.sarama.autora.ui.theme.StatusWarning
import id.sarama.autora.ui.theme.StatusWarningLight
import id.sarama.autora.ui.theme.isCockpitDarkTheme
import id.sarama.autora.viewmodel.WifiMotorUiState
import java.util.Locale

private val PaddockTileShape = RoundedCornerShape(18.dp)
private val PaddockBarShape = RoundedCornerShape(20.dp)
private val PaddockPlateShape = RoundedCornerShape(6.dp)

private enum class FleetFilter(val label: String) {
    ALL("Semua"),
    MOTOR("Motor"),
    CAR("Mobil")
}

private sealed interface PaddockSlot {
    data class Vehicle(val motor: MotorEntity) : PaddockSlot
    data object AddSlot : PaddockSlot
}

private fun isCarProfile(motor: MotorEntity): Boolean {
    return SaramaDesignTokens.isCarCategory(motor.category) ||
        VehicleMode.isCarSerial(motor.serialNumber)
}

@Composable
fun PilihMotorScreen(
    uiState: WifiMotorUiState,
    onSelectMotor: (MotorEntity) -> Unit,
    onSaveMotor: (MotorEntity, Boolean) -> Unit,
    onDeleteMotor: (MotorEntity) -> Unit,
    onOpenCockpit: () -> Unit = {},
    onSuppressNextBackgroundLock: () -> Unit = {},
    onVerifyOwnerPin: ((String, (Boolean) -> Unit) -> Unit)? = null,
    onVerifyOwnerPattern: ((String, (Boolean) -> Unit) -> Unit)? = null,
    onOpenPasswordScreen: () -> Unit = {},
    openEditorForActive: Boolean = false,
    onEditorOpened: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var editingMotor by remember { mutableStateOf<MotorEntity?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var motorPendingDelete by remember { mutableStateOf<MotorEntity?>(null) }
    var selectedFilter by rememberSaveable { mutableStateOf(FleetFilter.ALL) }

    LaunchedEffect(openEditorForActive) {
        if (openEditorForActive) {
            editingMotor = uiState.matchingSelectedMotor
            showEditorDialog = true
            onEditorOpened()
        }
    }

    val requestOwnerVerification = rememberOwnerVerification(
        uiState = uiState,
        onVerifyPin = onVerifyOwnerPin,
        onVerifyPattern = onVerifyOwnerPattern,
        onOpenPinSettings = onOpenPasswordScreen
    )

    val motorCount = remember(uiState.motors) { uiState.motors.count { !isCarProfile(it) } }
    val carCount = remember(uiState.motors) { uiState.motors.count { isCarProfile(it) } }
    val hasMixedFleet = motorCount > 0 && carCount > 0

    LaunchedEffect(hasMixedFleet) {
        if (!hasMixedFleet && selectedFilter != FleetFilter.ALL) {
            selectedFilter = FleetFilter.ALL
        }
    }

    val filteredMotors = remember(uiState.motors, selectedFilter) {
        when (selectedFilter) {
            FleetFilter.ALL -> uiState.motors
            FleetFilter.MOTOR -> uiState.motors.filter { !isCarProfile(it) }
            FleetFilter.CAR -> uiState.motors.filter { isCarProfile(it) }
        }
    }

    val activeMotor = remember(uiState.motors) {
        uiState.motors.firstOrNull { it.isSelected } ?: uiState.motors.firstOrNull()
    }

    val paddockRows = remember(filteredMotors) {
        val slots = buildList<PaddockSlot> {
            filteredMotors.forEach { add(PaddockSlot.Vehicle(it)) }
            add(PaddockSlot.AddSlot)
        }
        slots.chunked(2)
    }

    val listState = rememberLazyListState()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header_motors") {
                val isCar = uiState.isCarMode
                val headerTitle = when {
                    hasMixedFleet -> "Garasi Kendaraan"
                    isCar -> "Garasi Mobil"
                    else -> "Garasi Motor"
                }
                val headerSubtitle = if (uiState.motors.isEmpty()) {
                    "Belum ada unit terdaftar di paddock."
                } else {
                    "Paddock armada · ${uiState.motors.size} unit terdaftar"
                }
                SaramaPageHeader(
                    title = headerTitle,
                    subtitle = headerSubtitle,
                    isCarMode = isCar,
                    isConnected = uiState.isModuleConnected
                )
            }

            if (uiState.motors.isNotEmpty() && activeMotor != null) {
                item(key = "active_command_bar") {
                    PaddockActiveCommandBar(
                        activeMotor = activeMotor,
                        uiState = uiState,
                        onOpenCockpit = onOpenCockpit
                    )
                }
            }

            if (hasMixedFleet) {
                item(key = "fleet_filter_row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaddockFilterPill(
                            label = "Semua (${uiState.motors.size})",
                            selected = selectedFilter == FleetFilter.ALL,
                            onClick = { selectedFilter = FleetFilter.ALL }
                        )
                        PaddockFilterPill(
                            label = "Motor ($motorCount)",
                            selected = selectedFilter == FleetFilter.MOTOR,
                            onClick = { selectedFilter = FleetFilter.MOTOR }
                        )
                        PaddockFilterPill(
                            label = "Mobil ($carCount)",
                            selected = selectedFilter == FleetFilter.CAR,
                            onClick = { selectedFilter = FleetFilter.CAR }
                        )
                    }
                }
            }

            item(key = "section_fleet_label") {
                SaramaSectionLabel(
                    text = "Slot Paddock Armada",
                    countBadge = "${filteredMotors.size} unit",
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            if (uiState.motors.isEmpty()) {
                item(key = "empty_fleet_card") {
                    PaddockEmptyBayCard(
                        isCarMode = uiState.isCarMode,
                        onAddClick = {
                            editingMotor = null
                            showEditorDialog = true
                        },
                        modifier = Modifier.testTag("card_empty_garage")
                    )
                }
            } else {
                itemsIndexed(
                    items = paddockRows,
                    key = { index, row ->
                        val firstId = (row.firstOrNull() as? PaddockSlot.Vehicle)?.motor?.id ?: "add"
                        "paddock_row_${index}_$firstId"
                    }
                ) { _, row ->
                    if (row.size == 1 && row.first() is PaddockSlot.AddSlot) {
                        PaddockAddSlotBanner(
                            nextSlotNumber = uiState.motors.size + 1,
                            onClick = {
                                editingMotor = null
                                showEditorDialog = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fab_add_motor")
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            row.forEach { slot ->
                                when (slot) {
                                    is PaddockSlot.Vehicle -> {
                                        val motor = slot.motor
                                        val effectiveSerial = motor.serialNumber.ifBlank {
                                            if (motor.isSelected) uiState.settings.deviceSerial else ""
                                        }
                                        val isPhoneBound = motor.isSelected &&
                                            uiState.localPhoneSlot > 0 &&
                                            effectiveSerial.length >= 6
                                        PaddockVehicleTile(
                                            motor = motor,
                                            effectiveSerial = effectiveSerial,
                                            isPhoneBound = isPhoneBound,
                                            onSelect = { onSelectMotor(motor) },
                                            onEdit = {
                                                editingMotor = motor
                                                showEditorDialog = true
                                            },
                                            onDelete = { motorPendingDelete = motor },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                        )
                                    }

                                    PaddockSlot.AddSlot -> {
                                        PaddockAddSlotTile(
                                            nextSlotNumber = uiState.motors.size + 1,
                                            onClick = {
                                                editingMotor = null
                                                showEditorDialog = true
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .testTag("fab_add_motor")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditorDialog) {
        val originalSerialForEdit = when {
            editingMotor?.isSelected == true ->
                editingMotor?.serialNumber?.ifBlank { uiState.settings.deviceSerial }.orEmpty()
            // Kendaraan pertama: pakai kode dari pengaturan awal atau pemasangan, jangan minta lagi
            editingMotor == null && uiState.motors.isEmpty() -> uiState.settings.deviceSerial
            else -> editingMotor?.serialNumber.orEmpty()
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
                        LocalPhotoHelper.deletePhotoFile(oldPhotoPath)
                    }
                    onSaveMotor(target, true)
                }
                val serialChanged = originalSerialForEdit.trim().length >= 6 &&
                    !motor.serialNumber.trim().equals(originalSerialForEdit.trim(), ignoreCase = true)
                if (serialChanged) {
                    requestOwnerVerification(
                        serialChangeVerification(
                            onDismiss = {
                                if (motor.photoPath.isNotBlank() && motor.photoPath != oldPhotoPath) {
                                    LocalPhotoHelper.deletePhotoFile(motor.photoPath)
                                }
                            },
                            onVerified = { commitSave(motor) }
                        )
                    )
                } else {
                    commitSave(motor)
                }
            },
            onSuppressNextBackgroundLock = onSuppressNextBackgroundLock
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

@Composable
private fun PaddockActiveCommandBar(
    activeMotor: MotorEntity,
    uiState: WifiMotorUiState,
    onOpenCockpit: () -> Unit
) {
    val isDark = isCockpitDarkTheme()
    val hasCustomBg = LocalHasCustomBackground.current
    val haptic = LocalHapticFeedback.current
    val onlineTint = if (isDark) StatusOnline else StatusOnlineLight
    val warningTint = if (isDark) StatusWarning else StatusWarningLight
    val primaryColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val isActiveCar = isCarProfile(activeMotor)

    val alarmActive = uiState.alarmVibrationAlert != null ||
        uiState.carAlarmDoor ||
        uiState.carAlarmBrakeRinging
    val lockedActive = (isActiveCar && uiState.carDoorsLocked) ||
        (!isActiveCar && uiState.lockModeAman)

    val statusLabel: String
    val statusColor: Color
    when {
        alarmActive -> {
            statusLabel = "ALARM"
            statusColor = errorColor
        }
        uiState.engineStartedInCycle -> {
            statusLabel = "MESIN HIDUP"
            statusColor = onlineTint
        }
        lockedActive -> {
            statusLabel = if (isActiveCar) "TERKUNCI" else "MODE AMAN"
            statusColor = warningTint
        }
        uiState.isModuleConnected -> {
            statusLabel = "SIAGA"
            statusColor = primaryColor
        }
        else -> {
            statusLabel = "OFFLINE"
            statusColor = MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

    val containerColor = when {
        hasCustomBg && isDark -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.80f)
        hasCustomBg -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.88f)
        isDark -> MaterialTheme.colorScheme.surfaceContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }

    Surface(
        shape = PaddockBarShape,
        color = containerColor,
        border = BorderStroke(1.3.dp, statusColor.copy(alpha = if (isDark) 0.72f else 0.62f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 0.6.sp
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = statusColor,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (uiState.isModuleConnected) {
                        val batteryVolts = uiState.moduleBatteryVolts
                        if (batteryVolts != null) {
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = String.format(Locale.US, "%.1fV", batteryVolts),
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Surface(
                            color = statusColor.copy(alpha = if (isDark) 0.18f else 0.12f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (uiState.isBleActive) "BLE" else "Wi-Fi",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Text(
                    text = activeMotor.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenCockpit()
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = "Kokpit →",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun PaddockFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val isDark = isCockpitDarkTheme()
    val hasCustomBg = LocalHasCustomBackground.current
    val haptic = LocalHapticFeedback.current
    val bgColor = when {
        selected -> MaterialTheme.colorScheme.primary
        hasCustomBg && isDark -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.78f)
        hasCustomBg -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.86f)
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.35f else 0.55f)
    }

    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .clip(CircleShape)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun PaddockVehicleTile(
    motor: MotorEntity,
    effectiveSerial: String,
    isPhoneBound: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isCockpitDarkTheme()
    val hasCustomBg = LocalHasCustomBackground.current
    val haptic = LocalHapticFeedback.current
    val isCar = remember(motor.category, motor.serialNumber) { isCarProfile(motor) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val onlineTint = if (isDark) StatusOnline else StatusOnlineLight
    val warningTint = if (isDark) StatusWarning else StatusWarningLight

    val targetContainerColor = when {
        hasCustomBg && isDark -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.80f)
        hasCustomBg -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.88f)
        isDark -> MaterialTheme.colorScheme.surfaceContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val targetBorderColor = when {
        motor.isSelected -> primaryColor.copy(alpha = if (isDark) 0.90f else 0.85f)
        hasCustomBg && isDark -> Color.White.copy(alpha = 0.16f)
        isDark -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.52f)
    }

    val containerColor by animateColorAsState(
        targetValue = targetContainerColor,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "paddock_tile_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "paddock_tile_border"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (motor.isSelected) 1.8.dp else 1.dp,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "paddock_tile_border_w"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.975f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "paddock_tile_press"
    )

    val photo by rememberMotorPhotoBitmap(
        photoPath = motor.photoPath,
        maxDimension = 320
    )
    val gridLineColor = if (isDark) {
        Color.White.copy(alpha = 0.06f)
    } else {
        Color(0xFF0F172A).copy(alpha = 0.07f)
    }
    val stageBg = if (isDark) Color(0xFF0B1322) else Color(0xFFE4EBF3)

    Surface(
        shape = PaddockTileShape,
        color = containerColor,
        border = BorderStroke(borderWidth, borderColor),
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(PaddockTileShape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect()
                }
            )
            .testTag("motor_card_${motor.id}")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Paddock Visual Stage (112.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .background(stageBg)
            ) {
                val activePhoto = photo
                if (activePhoto != null) {
                    Image(
                        bitmap = activePhoto,
                        contentDescription = "Foto ${motor.name}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.28f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.42f)
                                    )
                                )
                            )
                    )
                } else {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val step = 18.dp.toPx()
                        var x = step
                        while (x < size.width) {
                            drawLine(
                                color = gridLineColor,
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = 1f
                            )
                            x += step
                        }
                        var y = step
                        while (y < size.height) {
                            drawLine(
                                color = gridLineColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1f
                            )
                            y += step
                        }
                        if (motor.isSelected) {
                            val center = Offset(size.width / 2f, size.height * 0.72f)
                            drawOval(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        primaryColor.copy(alpha = if (isDark) 0.36f else 0.24f),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = size.width * 0.44f
                                )
                            )
                        }
                    }
                    Icon(
                        imageVector = if (isCar) SaramaCarFilledIcon else Icons.Filled.TwoWheeler,
                        contentDescription = motor.name,
                        tint = if (motor.isSelected) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(top = 14.dp)
                            .size(36.dp)
                    )
                }

                // Top-left badge: AKTIF or category
                Surface(
                    color = if (motor.isSelected) {
                        primaryColor
                    } else if (isDark) {
                        Color(0xFF020617).copy(alpha = 0.72f)
                    } else {
                        Color.White.copy(alpha = 0.88f)
                    },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = if (motor.isSelected) "AKTIF" else motor.category.uppercase(Locale.ROOT),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            letterSpacing = 0.5.sp
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = if (motor.isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }

                // Top-right badge: MANUAL
                if (motor.isManualTransmission) {
                    Surface(
                        color = warningTint.copy(alpha = if (isDark) 0.88f else 0.92f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "MANUAL",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                letterSpacing = 0.4.sp
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) Color(0xFF1F1300) else Color.White,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Tile Metadata & Actions
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = motor.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                OemLicensePlateBadge(plateNumber = motor.plateNumber)

                val snReady = effectiveSerial.length >= 6
                val statusColor = when {
                    isPhoneBound -> onlineTint
                    snReady -> onlineTint
                    else -> warningTint
                }
                val statusText = when {
                    isPhoneBound -> "Terikat Ponsel"
                    snReady -> "Kode ${NetworkValidator.maskSerialNumber(effectiveSerial)}"
                    else -> "Kode belum diatur"
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isPhoneBound) Icons.Filled.Shield else Icons.Filled.Key,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = statusText,
                        fontFamily = if (!isPhoneBound && snReady) JetBrainsMonoFamily else null,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.38f else 0.58f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onEdit()
                            }
                            .padding(horizontal = 8.dp)
                            .testTag("btn_edit_motor_${motor.id}"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Ubah profil ${motor.name}",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Ubah",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = if (isDark) 0.36f else 0.52f))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDelete()
                            }
                            .testTag("btn_delete_motor_${motor.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Hapus profil ${motor.name}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OemLicensePlateBadge(plateNumber: String) {
    val isDark = isCockpitDarkTheme()
    val trimmed = plateNumber.trim()
    if (trimmed.isEmpty()) {
        Text(
            text = "Tanpa pelat",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        return
    }
    val plateBg = if (isDark) Color(0xFF090D14) else Color.White
    val plateText = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val plateBorder = if (isDark) Color(0xFF475569) else Color(0xFF0F172A)

    Surface(
        shape = PaddockPlateShape,
        color = plateBg,
        border = BorderStroke(1.dp, plateBorder)
    ) {
        Text(
            text = trimmed.uppercase(Locale.ROOT),
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                letterSpacing = 0.7.sp
            ),
            fontWeight = FontWeight.ExtraBold,
            color = plateText,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun PaddockAddSlotTile(
    nextSlotNumber: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isCockpitDarkTheme()
    val hasCustomBg = LocalHasCustomBackground.current
    val haptic = LocalHapticFeedback.current
    val dashColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.58f else 0.78f)
    val bgColor = when {
        hasCustomBg && isDark -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.56f)
        hasCustomBg -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f)
        isDark -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }

    Box(
        modifier = modifier
            .clip(PaddockTileShape)
            .background(bgColor)
            .dashedRoundedBorder(color = dashColor, cornerRadius = 18.dp, strokeWidth = 1.4.dp)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.55f else 0.75f),
                shape = CircleShape,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Tambah unit kendaraan",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Text(
                text = "Tambah Unit",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Text(
                text = "Slot Paddock #$nextSlotNumber",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PaddockAddSlotBanner(
    nextSlotNumber: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isCockpitDarkTheme()
    val hasCustomBg = LocalHasCustomBackground.current
    val haptic = LocalHapticFeedback.current
    val dashColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.58f else 0.78f)
    val bgColor = when {
        hasCustomBg && isDark -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.56f)
        hasCustomBg -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f)
        isDark -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }

    Row(
        modifier = modifier
            .clip(PaddockTileShape)
            .background(bgColor)
            .dashedRoundedBorder(color = dashColor, cornerRadius = 18.dp, strokeWidth = 1.4.dp)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.55f else 0.75f),
            shape = CircleShape,
            modifier = Modifier.size(30.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Tambah unit kendaraan",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "Tambah Unit Kendaraan",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "· Slot #$nextSlotNumber",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PaddockEmptyBayCard(
    isCarMode: Boolean,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isCockpitDarkTheme()
    val hasCustomBg = LocalHasCustomBackground.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val dashColor = primaryColor.copy(alpha = if (isDark) 0.45f else 0.52f)
    val gridLineColor = if (isDark) {
        Color.White.copy(alpha = 0.05f)
    } else {
        Color(0xFF0F172A).copy(alpha = 0.06f)
    }
    val bgColor = when {
        hasCustomBg && isDark -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.76f)
        hasCustomBg -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.86f)
        isDark -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(PaddockBarShape)
            .background(bgColor)
            .dashedRoundedBorder(color = dashColor, cornerRadius = 20.dp, strokeWidth = 1.6.dp)
            .drawBehind {
                val step = 20.dp.toPx()
                var x = step
                while (x < size.width) {
                    drawLine(gridLineColor, Offset(x, 0f), Offset(x, size.height), 1f)
                    x += step
                }
                var y = step
                while (y < size.height) {
                    drawLine(gridLineColor, Offset(0f, y), Offset(size.width, y), 1f)
                    y += step
                }
            }
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = if (isDark) 0.28f else 0.18f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                    shape = CircleShape,
                    modifier = Modifier.size(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = SaramaDesignTokens.filledVehicleIcon(isCarMode),
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
            Text(
                text = "Slot Paddock Masih Kosong",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Garasi masih kosong (0 unit). Tambahkan profil ${SaramaDesignTokens.vehicleNounLower(isCarMode)} Anda untuk menyimpan pelat nomor, foto, dan Kode Perangkat yang terikat dengan Ponsel ini.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onAddClick,
                shape = RoundedCornerShape(14.dp),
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
                Text(
                    text = if (isCarMode) "Tambah Mobil" else "Tambah Motor",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun Modifier.dashedRoundedBorder(
    color: Color,
    cornerRadius: Dp,
    strokeWidth: Dp,
    dashLength: Dp = 7.dp,
    gapLength: Dp = 5.dp
): Modifier = drawBehind {
    val strokePx = strokeWidth.toPx()
    val radiusPx = cornerRadius.toPx()
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(radiusPx, radiusPx),
        style = Stroke(
            width = strokePx,
            pathEffect = PathEffect.dashPathEffect(
                floatArrayOf(dashLength.toPx(), gapLength.toPx()),
                0f
            )
        )
    )
}
