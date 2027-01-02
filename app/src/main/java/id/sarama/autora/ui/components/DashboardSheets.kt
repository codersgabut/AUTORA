package id.sarama.autora.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import id.sarama.autora.BuildConfig
import id.sarama.autora.data.MotorEntity
import id.sarama.autora.data.ParkingSpot
import id.sarama.autora.network.ApkInstallLaunchResult
import id.sarama.autora.network.ApkUpdateInstaller
import id.sarama.autora.network.GitHubReleaseInfo
import id.sarama.autora.network.NetworkValidator
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickMotorPickerSheet(
    motors: List<MotorEntity>,
    isCarMode: Boolean = false,
    globalSerialFallback: String,
    onSelectMotor: (MotorEntity) -> Unit,
    onManageMotors: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedIsCar = motors.firstOrNull { it.isSelected }?.let {
        id.sarama.autora.data.GarageAutoSelector.isCarProfile(it)
    } ?: isCarMode
    val hasModeProfile = motors.any {
        id.sarama.autora.data.GarageAutoSelector.isCarProfile(it) == isCarMode
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                shape = CircleShape,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (selectedIsCar) SaramaCarFilledIcon else Icons.Filled.TwoWheeler,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Pilih Kendaraan",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Pilih unit Motor atau Mobil untuk beralih kendaraan dengan cepat",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            if (!hasModeProfile && motors.isNotEmpty()) {
                val nounLower = if (isCarMode) "mobil" else "motor"
                FilledTonalButton(
                    onClick = {
                        onDismiss()
                        onManageMotors()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Belum ada profil $nounLower • Tambah di Garasi")
                }
            }

            if (motors.isEmpty()) {
                Text(
                    text = "Belum ada kendaraan tersimpan di Garasi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(motors, key = { it.id }) { motor ->
                    val sn = motor.serialNumber.ifBlank { if (motor.isSelected) globalSerialFallback else "" }
                    val isCarItem = SaramaDesignTokens.isCarCategory(motor.category)
                    Surface(
                        color = if (motor.isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable {
                                onSelectMotor(motor)
                                onDismiss()
                            }
                            .testTag("sheet_motor_item_${motor.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        motor.isSelected -> Icons.Filled.CheckCircle
                                        isCarItem -> SaramaCarFilledIcon
                                        else -> Icons.Filled.TwoWheeler
                                    },
                                    contentDescription = if (motor.isSelected) "Aktif" else motor.name,
                                    tint = if (motor.isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = motor.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (motor.isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = buildString {
                                    append(motor.brandModel.ifBlank { motor.category })
                                    if (sn.isNotBlank()) append(" • Kode ${NetworkValidator.maskSerialNumber(sn)}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                textAlign = TextAlign.Center
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (motor.isSelected) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "Aktif",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (isCarItem) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "Autora - Mobil",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onManageMotors()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_sheet_manage_motors")
            ) {
                Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Kelola / Tambah Profil Kendaraan", textAlign = TextAlign.Center)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WarmUpDurationSheet(
    motorName: String,
    endHint: String,
    onStartWarmUp: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val presets = listOf(1, 2, 3, 5)
    var selectedMinutes by remember { mutableStateOf(3) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                shape = CircleShape,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Pemanasan Mesin Otomatis",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Hidupkan $motorName. $endHint",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { mins ->
                    FilterChip(
                        selected = selectedMinutes == mins,
                        onClick = { selectedMinutes = mins },
                        label = {
                            Text(
                                text = "$mins Menit",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("chip_warmup_${mins}m")
                    )
                }
            }

            Button(
                onClick = {
                    onDismiss()
                    onStartWarmUp(selectedMinutes)
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_start_warmup")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Mulai Panaskan $selectedMinutes Menit",
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickParkingSheet(
    parkingSpot: ParkingSpot?,
    hasLocationPermission: Boolean,
    isCapturingParking: Boolean,
    parkingCaptureStatus: String?,
    onCaptureParkingSpot: () -> Unit,
    onUpdateParkingNote: (String) -> Unit,
    onUpdateParkingPhoto: (String) -> Unit = {},
    onClearParkingSpot: () -> Unit,
    onSuppressNextBackgroundLock: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                shape = CircleShape,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Lokasi Parkir",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Tersimpan otomatis saat kendaraan dikunci, atau simpan & buka navigasi jalan kaki.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            if (parkingSpot != null) {
                ParkingInteractiveMapView(
                    latitude = parkingSpot.latitude,
                    longitude = parkingSpot.longitude,
                    accuracyMeters = parkingSpot.accuracyMeters,
                    label = parkingSpot.motorName,
                    showFooterOverlay = false
                )
            }

            SmartParkingCard(
                parkingSpot = parkingSpot,
                hasLocationPermission = hasLocationPermission,
                isCapturingParking = isCapturingParking,
                parkingCaptureStatus = parkingCaptureStatus,
                onCaptureParkingSpot = onCaptureParkingSpot,
                onUpdateParkingNote = onUpdateParkingNote,
                onUpdateParkingPhoto = onUpdateParkingPhoto,
                onClearParkingSpot = onClearParkingSpot,
                onSuppressNextBackgroundLock = onSuppressNextBackgroundLock
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InAppUpdateSheet(
    release: GitHubReleaseInfo,
    onSuppressNextBackgroundLock: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableIntStateOf(0) }
    var downloadedFile by remember(release.apkAssetName) {
        mutableStateOf<File?>(ApkUpdateInstaller.findValidCachedApk(context, release.apkAssetName))
    }
    var needsPermission by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner, needsPermission, downloadedFile, release.apkAssetName) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && needsPermission) {
                val readyApk = downloadedFile?.takeIf { ApkUpdateInstaller.isValidCachedApkFile(it) }
                    ?: ApkUpdateInstaller.findValidCachedApk(context, release.apkAssetName)
                if (readyApk != null && context.packageManager.canRequestPackageInstalls()) {
                    downloadedFile = readyApk
                    needsPermission = false
                    errorMessage = null
                    onSuppressNextBackgroundLock()
                    when (val launch = ApkUpdateInstaller.launchApkInstaller(context, readyApk)) {
                        is ApkInstallLaunchResult.Launched -> Unit
                        is ApkInstallLaunchResult.NeedsInstallPermission -> needsPermission = true
                        is ApkInstallLaunchResult.Error -> errorMessage = launch.message
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                shape = CircleShape,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Text(
                text = "Pembaruan Autora v${release.normalizedVersion}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Versi baru siap diunduh dan dipasang langsung (terpasang saat ini v${BuildConfig.VERSION_NAME}).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (isDownloading) {
                LinearProgressIndicator(
                    progress = { (downloadProgress / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Text(
                    text = "Mengunduh pembaruan... $downloadProgress%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }

            if (needsPermission) {
                Text(
                    text = "Aktifkan \"Izinkan dari sumber ini\" di Setelan, lalu kembali ke aplikasi — pemasangan otomatis dilanjutkan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                OutlinedButton(
                    onClick = {
                        onSuppressNextBackgroundLock()
                        if (!ApkUpdateInstaller.openUnknownSourcesSettings(context)) {
                            Toast.makeText(
                                context,
                                "Buka Setelan ponsel → Aplikasi → Autora → Pasang aplikasi tidak dikenal.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                ) {
                    Text("Buka Izin Pemasangan")
                }
            }

            val apkUrl = release.apkDownloadUrl?.takeIf { ApkUpdateInstaller.isTrustedApkDownloadUrl(it) }
            val readyCached = downloadedFile?.takeIf { ApkUpdateInstaller.isValidCachedApkFile(it) }
                ?: ApkUpdateInstaller.findValidCachedApk(context, release.apkAssetName)
            if (apkUrl != null) {
                Button(
                    onClick = {
                        if (readyCached != null) {
                            downloadedFile = readyCached
                            onSuppressNextBackgroundLock()
                            when (val launch = ApkUpdateInstaller.launchApkInstaller(context, readyCached)) {
                                is ApkInstallLaunchResult.Launched -> {
                                    needsPermission = false
                                    errorMessage = null
                                }
                                is ApkInstallLaunchResult.NeedsInstallPermission -> {
                                    needsPermission = true
                                    errorMessage = null
                                }
                                is ApkInstallLaunchResult.Error -> errorMessage = launch.message
                            }
                        } else if (!isDownloading) {
                            isDownloading = true
                            downloadProgress = 0
                            errorMessage = null
                            needsPermission = false
                            coroutineScope.launch {
                                val res = ApkUpdateInstaller.downloadApk(
                                    context = context,
                                    downloadUrl = apkUrl,
                                    fileName = release.apkAssetName,
                                    userAgentVersion = BuildConfig.VERSION_NAME,
                                    onProgress = { pct -> downloadProgress = pct }
                                )
                                isDownloading = false
                                res.onSuccess { file ->
                                    downloadedFile = file
                                    onSuppressNextBackgroundLock()
                                    when (val launch = ApkUpdateInstaller.launchApkInstaller(context, file)) {
                                        is ApkInstallLaunchResult.Launched -> needsPermission = false
                                        is ApkInstallLaunchResult.NeedsInstallPermission -> needsPermission = true
                                        is ApkInstallLaunchResult.Error -> errorMessage = launch.message
                                    }
                                }.onFailure { err ->
                                    errorMessage = err.message ?: "Gagal mengunduh pembaruan. Pastikan internet aktif."
                                }
                            }
                        }
                    },
                    enabled = !isDownloading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("btn_sheet_download_install_apk")
                ) {
                    Text(
                        when {
                            isDownloading -> "Mengunduh... $downloadProgress%"
                            readyCached != null -> "Pasang Sekarang"
                            else -> "Unduh & Pasang Aplikasi"
                        }
                    )
                }
            }

            TextButton(
                onClick = onDismiss,
                enabled = !isDownloading
            ) {
                Text("Nanti")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartHealthSummarySheet(
    alerts: List<id.sarama.autora.data.DiagnosticItem>,
    onOpenBatteryExemption: () -> Unit,
    onOpenNetwork: () -> Unit,
    onMarkOilChanged: () -> Unit = {},
    onMarkStnkPaid: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Perhatian Kendaraan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${alerts.size} hal perlu diperhatikan berdasarkan pantauan otomatis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            alerts.forEach { item ->
                val isCritical = item.severity == id.sarama.autora.data.DiagnosticSeverity.CRITICAL
                val badgeBg = if (isCritical) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer
                }
                val badgeInk = if (isCritical) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onTertiaryContainer
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(color = badgeBg, shape = CircleShape) {
                                Text(
                                    text = if (isCritical) "PENTING" else "SARAN",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeInk,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            text = item.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val action = item.action
                        val label = item.actionLabel
                        if (action != null && !label.isNullOrBlank()) {
                            FilledTonalButton(
                                onClick = {
                                    onDismiss()
                                    when (action) {
                                        id.sarama.autora.data.DiagnosticAction.OPEN_BATTERY_EXEMPTION ->
                                            onOpenBatteryExemption()
                                        id.sarama.autora.data.DiagnosticAction.OPEN_SCAN_NETWORK ->
                                            onOpenNetwork()
                                        id.sarama.autora.data.DiagnosticAction.MARK_OIL_CHANGED ->
                                            onMarkOilChanged()
                                        id.sarama.autora.data.DiagnosticAction.MARK_STNK_PAID ->
                                            onMarkStnkPaid()
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(label)
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
            ) {
                Text("Tutup")
            }
        }
    }
}
