package id.sarama.autora.ui.components

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import id.sarama.autora.data.LocalPhotoHelper
import id.sarama.autora.data.ParkingSpot
import id.sarama.autora.data.rememberMotorPhotoBitmap
import id.sarama.autora.network.ParkingLocationHelper
import id.sarama.autora.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.launch
import id.sarama.autora.ui.theme.StatusInfo
import id.sarama.autora.ui.theme.StatusInfoLight
import id.sarama.autora.ui.theme.StatusOnline
import id.sarama.autora.ui.theme.StatusOnlineLight
import id.sarama.autora.ui.theme.StatusWarning
import id.sarama.autora.ui.theme.StatusWarningBright
import id.sarama.autora.ui.theme.StatusWarningContainerDark
import id.sarama.autora.ui.theme.StatusWarningLight
import id.sarama.autora.ui.theme.isCockpitDarkTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun sanitizeLegacyVehicleName(raw: String): String {
    val trimmed = raw.trim()
    return when {
        trimmed.equals("Bikora SmartKey", ignoreCase = true) -> "Autora"
        trimmed.startsWith("Bikora ", ignoreCase = true) -> "Autora " + trimmed.substring(7)
        trimmed.equals("Bikora", ignoreCase = true) -> "Autora"
        else -> trimmed
    }
}

@Composable
fun WalkAwayAlertBanner(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "PERINGATAN ANTI-LUPA",
    showDismissButton: Boolean = true
) {
    val isDark = isCockpitDarkTheme()
    val warningAccent = if (isDark) StatusWarning else StatusWarningLight
    val bannerContainer = if (isDark) StatusWarningContainerDark else MaterialTheme.colorScheme.surface
    val titleColor = if (isDark) StatusWarningBright else StatusWarningLight
    val bodyColor = if (isDark) StatusWarningBright.copy(alpha = 0.92f) else MaterialTheme.colorScheme.onSurface
    val buttonContentColor = if (isDark) Color(0xFF1F1200) else Color.White

    Surface(
        color = bannerContainer,
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("banner_walkaway_alert")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isDark) Color.Transparent else warningAccent.copy(alpha = 0.12f))
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = title,
                    tint = warningAccent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = bodyColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            if (showDismissButton) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = warningAccent,
                        contentColor = buttonContentColor
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_dismiss_walkaway")
                ) {
                    Text(
                        text = "Mengerti",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun LowBatterySafeguardBanner(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isCockpitDarkTheme()
    val warningAccent = if (isDark) StatusWarning else StatusWarningLight
    val bannerContainer = if (isDark) StatusWarningContainerDark else MaterialTheme.colorScheme.surface
    val titleColor = if (isDark) StatusWarningBright else StatusWarningLight
    val bodyColor = if (isDark) StatusWarningBright.copy(alpha = 0.92f) else MaterialTheme.colorScheme.onSurface
    val buttonContentColor = if (isDark) androidx.compose.ui.graphics.Color(0xFF1F1200) else androidx.compose.ui.graphics.Color.White

    Surface(
        color = bannerContainer,
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("banner_low_battery_safeguard")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isDark) androidx.compose.ui.graphics.Color.Transparent else warningAccent.copy(alpha = 0.12f))
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Key,
                    contentDescription = "Penyelamat Baterai Kritis",
                    tint = warningAccent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "BATERAI PONSEL KRITIS: SIAPKAN KUNCI / REMOTE",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = bodyColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = warningAccent,
                        contentColor = buttonContentColor
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_dismiss_low_battery")
                ) {
                    Text(
                        text = "Saya Siap",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}




/**
 * Commercial Smart GPS Parking Card (<10m accuracy lock).
 * Editorial icon-badge header, precision telemetry chip, and balanced action bar.
 */
private val ParkingCameraIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "ParkingCameraIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = addPathNodes(
                "M9 2 7.17 4H4c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2h-3.17L15 2H9zm3 15c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5zm0-8c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3z"
            ),
            fill = SolidColor(Color.Black)
        )
    }.build()
}

private val PARKING_NOTE_PRESETS = listOf("Basement B1", "Basement B2", "Lantai 2", "Dekat Lift")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartParkingCard(
    parkingSpot: ParkingSpot?,
    hasLocationPermission: Boolean,
    isCapturingParking: Boolean,
    parkingCaptureStatus: String?,
    onCaptureParkingSpot: () -> Unit,
    onUpdateParkingNote: (String) -> Unit,
    onUpdateParkingPhoto: (String) -> Unit = {},
    onClearParkingSpot: () -> Unit,
    onSuppressNextBackgroundLock: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDetailDialog by remember { mutableStateOf(false) }
    var showPhotoPreviewDialog by remember { mutableStateOf(false) }
    var isSavingPhoto by remember { mutableStateOf(false) }
    var pendingCaptureFile by remember { mutableStateOf<java.io.File?>(null) }
    val parkingPhotoBitmap by rememberMotorPhotoBitmap(
        photoPath = parkingSpot?.photoPath.orEmpty(),
        maxDimension = 960
    )
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val tempFile = pendingCaptureFile
        pendingCaptureFile = null
        if (success && tempFile != null && tempFile.exists()) {
            isSavingPhoto = true
            scope.launch {
                val uri = android.net.Uri.fromFile(tempFile)
                val savedPath = LocalPhotoHelper.saveParkingPhotoToInternal(
                    context = context,
                    uri = uri,
                    previousPath = parkingSpot?.photoPath.orEmpty()
                )
                runCatching { tempFile.delete() }
                if (!savedPath.isNullOrBlank()) {
                    onUpdateParkingPhoto(savedPath)
                } else {
                    android.widget.Toast.makeText(context, "Gagal menyimpan foto parkir.", android.widget.Toast.LENGTH_SHORT).show()
                }
                isSavingPhoto = false
            }
        } else {
            runCatching { tempFile?.delete() }
        }
    }
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isSavingPhoto = true
            scope.launch {
                val savedPath = LocalPhotoHelper.saveParkingPhotoToInternal(
                    context = context,
                    uri = uri,
                    previousPath = parkingSpot?.photoPath.orEmpty()
                )
                if (!savedPath.isNullOrBlank()) {
                    onUpdateParkingPhoto(savedPath)
                } else {
                    android.widget.Toast.makeText(context, "Gagal memuat foto parkir.", android.widget.Toast.LENGTH_SHORT).show()
                }
                isSavingPhoto = false
            }
        }
    }
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.forLanguageTag("id-ID")) }
    val dateTimeFormatter = remember { SimpleDateFormat("dd MMM HH:mm", Locale.forLanguageTag("id-ID")) }
    val savedTimeLabel = remember(parkingSpot?.savedAtMs) {
        parkingSpot?.savedAtMs?.let { formatParkingTime(it, timeFormatter, dateTimeFormatter) } ?: ""
    }
    var nowTickMs by remember(parkingSpot?.savedAtMs) {
        androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis())
    }
    androidx.compose.runtime.LaunchedEffect(parkingSpot?.savedAtMs) {
        if (parkingSpot == null) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            nowTickMs = System.currentTimeMillis()
        }
    }
    val durationLabel = remember(parkingSpot?.savedAtMs, nowTickMs) {
        parkingSpot?.savedAtMs?.let { ParkingLocationHelper.formatParkingDuration(it, nowTickMs) }.orEmpty()
    }

    val isDark = isCockpitDarkTheme()
    val warningTint = if (isDark) StatusWarning else StatusWarningLight
    val infoTint = if (isDark) StatusInfo else StatusInfoLight
    val onlineTint = if (isDark) StatusOnline else StatusOnlineLight

    val isWarningStatus = !isCapturingParking && !parkingCaptureStatus.isNullOrBlank()
    val badgeAccent = when {
        isCapturingParking || isWarningStatus -> warningTint
        parkingSpot != null -> infoTint
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = if (isDark) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(24.dp),
        tonalElevation = if (isDark) 1.dp else 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.34f else 0.52f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .testTag("card_parking_location")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                // Editorial Header Row: Icon Badge + Title/Subtitle + Precision Pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = parkingSpot != null) { showDetailDialog = true },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(badgeAccent.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCapturingParking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = warningTint
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = "Lokasi parkir GPS",
                                tint = badgeAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isCapturingParking -> "Mencari Lokasi GPS"
                                parkingSpot != null && durationLabel.isNotBlank() -> "Parkir $durationLabel • $savedTimeLabel"
                                parkingSpot != null -> "Parkir • $savedTimeLabel"
                                else -> "Lokasi Parkir"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val cleanMotorName = remember(parkingSpot?.motorName) {
                            sanitizeLegacyVehicleName(parkingSpot?.motorName.orEmpty())
                        }
                        Text(
                            text = when {
                                !parkingCaptureStatus.isNullOrBlank() -> parkingCaptureStatus
                                parkingSpot != null && parkingSpot.note.isNotBlank() ->
                                    "$cleanMotorName • ${parkingSpot.note}"
                                parkingSpot != null ->
                                    "$cleanMotorName • Ketuk Detail untuk patokan"
                                hasLocationPermission ->
                                    "Ketuk tombol di bawah untuk menyimpan titik parkir"
                                else ->
                                    "Aktifkan izin GPS untuk menyimpan lokasi parkir kendaraan"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isWarningStatus || isCapturingParking) {
                                warningTint
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (isCapturingParking || parkingSpot != null) {
                        val precisionTint = if (isCapturingParking) warningTint else onlineTint
                        Surface(
                            color = precisionTint.copy(alpha = 0.15f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = if (isCapturingParking) {
                                    "GPS"
                                } else {
                                    "±${parkingSpot!!.accuracyMeters.toInt().coerceAtLeast(1)}m"
                                },
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = precisionTint,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                if (parkingSpot != null && parkingPhotoBitmap != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(136.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showPhotoPreviewDialog = true }
                            .testTag("img_parking_photo_thumb")
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Image(
                                bitmap = parkingPhotoBitmap!!,
                                contentDescription = "Foto area parkir",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.58f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = "Ketuk untuk perbesar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                // Balanced Action Bar
                if (parkingSpot != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                ParkingLocationHelper.openWalkingNavigation(
                                    context = context,
                                    latitude = parkingSpot.latitude,
                                    longitude = parkingSpot.longitude,
                                    label = sanitizeLegacyVehicleName(parkingSpot.motorName)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1.18f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_find_parked_motor")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Navigation,
                                contentDescription = "Arahkan ke lokasi parkir",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Navigasi",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = onCaptureParkingSpot,
                            enabled = !isCapturingParking,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_capture_parking")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MyLocation,
                                contentDescription = "Perbarui GPS",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Perbarui",
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { showDetailDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(0.92f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_edit_parking_note")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EditNote,
                                contentDescription = "Catatan parkir",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Detail",
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    FilledTonalButton(
                        onClick = onCaptureParkingSpot,
                        enabled = !isCapturingParking,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("btn_capture_parking")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = "Simpan titik parkir GPS",
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = when {
                                isCapturingParking -> "Mencari Lokasi GPS..."
                                hasLocationPermission -> "Simpan Lokasi Parkir"
                                else -> "Aktifkan GPS Lokasi Parkir"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            if (isCapturingParking) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = warningTint,
                    trackColor = warningTint.copy(alpha = 0.2f)
                )
            }
        }
    }

    if (showDetailDialog && parkingSpot != null) {
        var noteDraft by remember(parkingSpot.note) { mutableStateOf(parkingSpot.note) }
        AlertDialog(
            onDismissRequest = { showDetailDialog = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = infoTint
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val vehicleLabel = if (id.sarama.autora.ui.theme.LocalCockpitDesignTokens.current.isCarMode) "Mobil" else "Motor"
                    Text("Detail Parkir $vehicleLabel", textAlign = TextAlign.Center)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "${sanitizeLegacyVehicleName(parkingSpot.motorName)} • $savedTimeLabel" +
                            if (durationLabel.isNotBlank()) " ($durationLabel)" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.6f, %.6f • Akurasi ±%dm",
                            parkingSpot.latitude,
                            parkingSpot.longitude,
                            parkingSpot.accuracyMeters.toInt().coerceAtLeast(1)
                        ),
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = infoTint,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it.take(80) },
                        label = { Text("Catatan (Lantai / Blok / Patokan)") },
                        placeholder = { Text("Contoh: Basement B2 — Tiang C4") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_parking_note")
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        PARKING_NOTE_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = noteDraft.trim().equals(preset, ignoreCase = true),
                                onClick = {
                                    noteDraft = if (noteDraft.isBlank() || PARKING_NOTE_PRESETS.any { it.equals(noteDraft.trim(), ignoreCase = true) }) {
                                        preset
                                    } else {
                                        "$preset — ${noteDraft.trim()}".take(80)
                                    }
                                },
                                label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Text(
                        text = "Foto Area Parkir (Opsional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (parkingPhotoBitmap != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showPhotoPreviewDialog = true }
                        ) {
                            Image(
                                bitmap = parkingPhotoBitmap!!,
                                contentDescription = "Pratinjau foto area parkir",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                onSuppressNextBackgroundLock()
                                val tempFile = LocalPhotoHelper.createParkingCaptureTempFile(context)
                                val uri = runCatching {
                                    FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        tempFile
                                    )
                                }.getOrNull()
                                if (uri != null) {
                                    pendingCaptureFile = tempFile
                                    runCatching { cameraLauncher.launch(uri) }.onFailure {
                                        pendingCaptureFile = null
                                        runCatching { tempFile.delete() }
                                        android.widget.Toast.makeText(
                                            context,
                                            "Aplikasi kamera tidak tersedia.",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            enabled = !isSavingPhoto,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_parking_photo_camera")
                        ) {
                            Icon(
                                imageVector = ParkingCameraIcon,
                                contentDescription = "Ambil foto parkir",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kamera", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                onSuppressNextBackgroundLock()
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isSavingPhoto,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_parking_photo_gallery")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhotoLibrary,
                                contentDescription = "Pilih foto parkir dari galeri",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Galeri", maxLines = 1)
                        }
                    }
                    if (isSavingPhoto) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (parkingSpot.photoPath.isNotBlank()) {
                        TextButton(
                            onClick = { onUpdateParkingPhoto("") },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_delete_parking_photo")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Hapus foto parkir",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Hapus Foto")
                        }
                    }
                    FilledTonalButton(
                        onClick = {
                            onSuppressNextBackgroundLock()
                            ParkingLocationHelper.shareParkingLocation(
                                context = context,
                                latitude = parkingSpot.latitude,
                                longitude = parkingSpot.longitude,
                                label = sanitizeLegacyVehicleName(parkingSpot.motorName),
                                note = noteDraft,
                                durationLabel = durationLabel
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("btn_share_parking")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Bagikan lokasi parkir",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bagikan Lokasi")
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    TextButton(
                        onClick = {
                            showDetailDialog = false
                            onClearParkingSpot()
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_clear_parking")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Hapus lokasi parkir",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Hapus Titik Parkir", textAlign = TextAlign.Center)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateParkingNote(noteDraft)
                        showDetailDialog = false
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_save_parking_note")
                ) {
                    Text("Simpan Catatan")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDetailDialog = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Tutup")
                }
            }
        )
    }

    if (showPhotoPreviewDialog && parkingPhotoBitmap != null) {
        AlertDialog(
            onDismissRequest = { showPhotoPreviewDialog = false },
            title = { Text("Foto Area Parkir") },
            text = {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                ) {
                    Image(
                        bitmap = parkingPhotoBitmap!!,
                        contentDescription = "Foto area parkir ukuran besar",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPhotoPreviewDialog = false }) {
                    Text("Tutup")
                }
            }
        )
    }
}

private fun formatParkingTime(
    savedAtMs: Long,
    timeFormatter: SimpleDateFormat,
    dateTimeFormatter: SimpleDateFormat
): String {
    val diffMs = (System.currentTimeMillis() - savedAtMs).coerceAtLeast(0L)
    val diffMinutes = diffMs / 60_000L
    return when {
        diffMinutes < 1L -> "Baru saja"
        diffMinutes < 60L -> "$diffMinutes menit lalu"
        diffMinutes < 24 * 60L -> "Hari ini ${timeFormatter.format(Date(savedAtMs))}"
        else -> dateTimeFormatter.format(Date(savedAtMs))
    }
}

@Composable
fun SaramaPageHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    isCarMode: Boolean? = null,
    isConnected: Boolean? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val brandText = when (isCarMode) {
        true -> SaramaDesignTokens.brandTitle(true)
        false -> SaramaDesignTokens.brandTitle(false)
        null -> "Autora"
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            AnimatedSaramaBrandTitle(
                text = brandText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    letterSpacing = 1.5.sp
                ),
                baseColor = MaterialTheme.colorScheme.primary
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        } else if (isCarMode != null) {
            Spacer(modifier = Modifier.width(8.dp))
            SaramaVehicleContextBadge(
                isCarMode = isCarMode,
                isConnected = isConnected
            )
        }
    }
}

@Composable
fun InfoKeyValueRow(
    label: String,
    value: String,
    showDivider: Boolean = true,
    valueColor: Color = MaterialTheme.colorScheme.secondary
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.labelMedium,
                color = valueColor
            )
        }
        if (showDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        }
    }
}

fun openAndroidHotspotSettings(context: Context) {
    val tetherIntent = Intent(Intent.ACTION_MAIN).apply {
        component = ComponentName("com.android.settings", "com.android.settings.TetherSettings")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(tetherIntent)
    } catch (_: Exception) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }
}

fun openAndroidWifiSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
