package com.sarama.motor.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.sarama.motor.ui.theme.StatusDanger
import com.sarama.motor.ui.theme.StatusDangerLight
import com.sarama.motor.ui.theme.StatusInfo
import com.sarama.motor.ui.theme.StatusInfoLight
import com.sarama.motor.ui.theme.StatusOnline
import com.sarama.motor.ui.theme.StatusOnlineLight
import com.sarama.motor.ui.theme.isCockpitDarkTheme
import com.sarama.motor.viewmodel.OtaUpdateUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun OtaFirmwareDialog(
    isModuleConnected: Boolean,
    ignitionOn: Boolean,
    lockModeAman: Boolean = false,
    activeIp: String,
    otaState: OtaUpdateUiState,
    connectedVariant: com.sarama.motor.network.FirmwareHardwareVariant? = null,
    currentFirmwareVersion: String? = null,
    onStartOtaUpdate: (ByteArray, String) -> Unit,
    onSuppressNextBackgroundLock: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = isCockpitDarkTheme()
    val onlineTint = if (isDark) StatusOnline else StatusOnlineLight
    val dangerTint = if (isDark) StatusDanger else StatusDangerLight
    val infoTint = if (isDark) StatusInfo else StatusInfoLight
    val scope = rememberCoroutineScope()
    var pickedFileName by remember { mutableStateOf<String?>(null) }
    var pickedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var validatedInfo by remember { mutableStateOf<com.sarama.motor.network.OtaFirmwareValidationResult.Valid?>(null) }
    var localReadError by remember { mutableStateOf<String?>(null) }

    val otaHistoryPrefs = remember(context) {
        context.getSharedPreferences("sarama_ota_history", android.content.Context.MODE_PRIVATE)
    }
    var lastKnownVariant by remember { mutableStateOf(connectedVariant) }
    LaunchedEffect(connectedVariant) {
        if (connectedVariant != null) {
            lastKnownVariant = connectedVariant
        }
    }
    val effectiveVariant = connectedVariant ?: lastKnownVariant ?: validatedInfo?.targetVariant
    val variantPrefKey = effectiveVariant?.let { "installed_release_tag_${it.name}" }
    var installedReleaseTag by remember(variantPrefKey) {
        mutableStateOf(
            if (variantPrefKey != null) otaHistoryPrefs.getString(variantPrefKey, null) else null
        )
    }

    // Safe Online Auto-Detect & Download state
    var isCheckingOnline by remember { mutableStateOf(false) }
    var isDownloadingOnline by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf(0f) }
    var onlineRelease by remember { mutableStateOf<com.sarama.motor.network.GitHubReleaseInfo?>(null) }
    var onlineStatusNote by remember { mutableStateOf<String?>(null) }
    var onlineStatusIsError by remember { mutableStateOf(false) }

    LaunchedEffect(otaState.succeeded) {
        if (otaState.succeeded && variantPrefKey != null) {
            val tagFromOnline = onlineRelease?.tagName
            val tagFromFile = pickedFileName?.let { name ->
                Regex("""v\d+\.\d+\.\d+""", RegexOption.IGNORE_CASE).find(name)?.value
            }
            val resolvedTag = tagFromOnline ?: tagFromFile
            if (!resolvedTag.isNullOrBlank()) {
                otaHistoryPrefs.edit().putString(variantPrefKey, resolvedTag).apply()
                installedReleaseTag = resolvedTag
                onlineRelease = null
                onlineStatusNote = "Perangkat sudah versi terbaru ($resolvedTag)."
                onlineStatusIsError = false
            }
        }
    }

    fun applyValidatedFirmware(fileName: String, bytes: ByteArray) {
        when (val check = com.sarama.motor.network.OtaFirmwareValidator.validate(bytes)) {
            is com.sarama.motor.network.OtaFirmwareValidationResult.Valid -> {
                if (connectedVariant != null && check.targetVariant != null && check.targetVariant != connectedVariant) {
                    pickedFileName = fileName
                    pickedBytes = null
                    validatedInfo = null
                    localReadError = "Ditolak demi keamanan: file ini untuk ${check.targetVariant.displayLabel}, sedangkan perangkat terhubung adalah ${connectedVariant.displayLabel}."
                } else {
                    pickedFileName = fileName
                    pickedBytes = bytes
                    validatedInfo = check
                    localReadError = null
                }
            }
            is com.sarama.motor.network.OtaFirmwareValidationResult.Invalid -> {
                pickedFileName = fileName
                pickedBytes = null
                validatedInfo = null
                localReadError = check.reason
            }
        }
    }

    val binPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        onlineRelease = null
        localReadError = null
        validatedInfo = null
        scope.launch {
            val maxAllowedBytes = com.sarama.motor.network.OtaFirmwareValidator.MAX_FIRMWARE_BYTES
            val loaded = withContext(Dispatchers.IO) {
                try {
                    var resolvedName = "firmware.bin"
                    var declaredSize = -1L
                    context.contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (nameIdx >= 0) {
                                resolvedName = cursor.getString(nameIdx) ?: resolvedName
                            }
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                                declaredSize = cursor.getLong(sizeIdx)
                            }
                        }
                    }
                    if (declaredSize > maxAllowedBytes) {
                        return@withContext Triple(resolvedName, null, true)
                    }
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var tooLarge = false
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            if (out.size() + read > maxAllowedBytes) {
                                tooLarge = true
                                break
                            }
                            out.write(buf, 0, read)
                        }
                    } ?: return@withContext null
                    Triple(resolvedName, if (tooLarge) null else out.toByteArray(), tooLarge)
                } catch (_: Exception) {
                    null
                }
            }
            if (loaded == null) {
                localReadError = "Gagal membuka file pembaruan dari penyimpanan HP."
            } else {
                val (name, bytes, tooLarge) = loaded
                when {
                    !name.endsWith(".bin", ignoreCase = true) -> {
                        val brandLabel = if (connectedVariant?.isCar == true) "AUTORA PRO" else "Bikora / AUTORA PRO"
                        localReadError = "Format berkas tidak sesuai. Gunakan berkas pembaruan resmi $brandLabel."
                        pickedFileName = name
                        pickedBytes = null
                    }
                    tooLarge || bytes == null -> {
                        localReadError = "Ukuran berkas terlalu besar (maksimal 2 MB)."
                        pickedFileName = name
                        pickedBytes = null
                    }
                    else -> applyValidatedFirmware(name, bytes)
                }
            }
        }
    }

    val isBusy = otaState.isUploading || isDownloadingOnline || isCheckingOnline
    val variantMatched = connectedVariant == null ||
        validatedInfo?.targetVariant == null ||
        validatedInfo?.targetVariant == connectedVariant
    val safeToUpload = isModuleConnected && !ignitionOn && !lockModeAman &&
        pickedBytes != null && validatedInfo != null && variantMatched && !isBusy
    val vehicleLabel = if (connectedVariant?.isCar == true) "Mobil" else "Motor"

    AlertDialog(
        onDismissRequest = {
            if (!isBusy) {
                onDismiss()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !isBusy,
            dismissOnClickOutside = !isBusy
        ),
        icon = {
            Icon(
                imageVector = Icons.Filled.SystemUpdate,
                contentDescription = "Pembaruan Perangkat",
                tint = if (otaState.succeeded) onlineTint else MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Pembaruan Perangkat") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Perbarui perangkat ${vehicleLabel.lowercase()} lewat Hotspot HP tanpa bongkar. Sistem otomatis mengenali tipe perangkat agar pembaruan selalu aman dan cocok.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isModuleConnected) "• Koneksi Perangkat: Terhubung" else "• Koneksi Perangkat: Terputus (sambungkan dulu)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isModuleConnected) onlineTint else dangerTint
                        )
                        if (connectedVariant != null) {
                            val displayFw = com.sarama.motor.network.GitHubReleaseChecker.formatFirmwareDisplayVersion(
                                moduleFirmwareVersion = currentFirmwareVersion,
                                installedReleaseTag = installedReleaseTag
                            )
                            Text(
                                text = "• Perangkat Terdeteksi: ${connectedVariant.displayLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = infoTint
                            )
                            if (!displayFw.isNullOrBlank()) {
                                Text(
                                    text = "• Versi Terpasang: $displayFw",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = infoTint
                                )
                            }
                        }
                        Text(
                            text = if (!lockModeAman) "• Mode Keamanan: Mode Normal (Siap)" else "• Mode Keamanan: Mode Aman (Buka kunci ke Mode Normal dulu)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (!lockModeAman) onlineTint else dangerTint
                        )
                        Text(
                            text = if (!ignitionOn) "• Kontak $vehicleLabel: Mati (Siap)" else "• Kontak $vehicleLabel: Menyala (Matikan kontak dulu)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (!ignitionOn) onlineTint else dangerTint
                        )
                    }
                }

                // Auto-Detect & Download Official Firmware per Hardware Variant
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = infoTint.copy(alpha = 0.09f),
                    border = BorderStroke(1.dp, infoTint.copy(alpha = 0.30f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Periksa & Unduh Pembaruan Resmi Otomatis",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (connectedVariant == null) {
                            Text(
                                text = "Sambungkan perangkat terlebih dahulu agar aplikasi dapat mengenali seri perangkat (Bikora SmartKey / Bikora Pro / AUTORA PRO) secara otomatis.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            OutlinedButton(
                                onClick = {
                                    isCheckingOnline = true
                                    onlineStatusNote = null
                                    onlineStatusIsError = false
                                    scope.launch {
                                        try {
                                            val effectiveVer = com.sarama.motor.network.GitHubReleaseChecker
                                                .resolveEffectiveFirmwareReleaseVersion(
                                                    moduleFirmwareVersion = currentFirmwareVersion,
                                                    installedReleaseTag = installedReleaseTag
                                                )
                                            val refTag = effectiveVer ?: "0.0.0"
                                            when (val res = com.sarama.motor.network.GitHubReleaseChecker.checkLatestRelease(refTag)) {
                                                is com.sarama.motor.network.ReleaseCheckResult.UpdateAvailable -> {
                                                    val asset = res.release.firmwareFor(connectedVariant)
                                                    if (asset != null) {
                                                        onlineRelease = res.release
                                                        onlineStatusNote = if (effectiveVer != null) {
                                                            "Pembaruan tersedia: v$effectiveVer → ${res.release.tagName} untuk ${connectedVariant.displayLabel}."
                                                        } else {
                                                            "Pembaruan tersedia: ${res.release.tagName} untuk ${connectedVariant.displayLabel}."
                                                        }
                                                        onlineStatusIsError = false
                                                    } else {
                                                        onlineRelease = null
                                                        onlineStatusNote = "Rilis ${res.release.tagName} belum menyertakan berkas pembaruan untuk ${connectedVariant.displayLabel}."
                                                        onlineStatusIsError = true
                                                    }
                                                }
                                                is com.sarama.motor.network.ReleaseCheckResult.UpToDate -> {
                                                    onlineRelease = null
                                                    onlineStatusNote = "Perangkat sudah menggunakan versi terbaru (${res.release.tagName}). Tidak perlu diunduh ulang."
                                                    onlineStatusIsError = false
                                                }
                                                is com.sarama.motor.network.ReleaseCheckResult.Error -> {
                                                    onlineRelease = null
                                                    onlineStatusNote = res.message
                                                    onlineStatusIsError = true
                                                }
                                            }
                                        } finally {
                                            isCheckingOnline = false
                                        }
                                    }
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_check_online_ota_bin")
                            ) {
                                Text(if (isCheckingOnline) "Memeriksa rilis resmi..." else "Periksa Pembaruan (${connectedVariant.productSeries})")
                            }

                            val matchedAsset = onlineRelease?.firmwareFor(connectedVariant)
                            if (matchedAsset != null) {
                                val (assetName, assetUrl) = matchedAsset
                                FilledTonalButton(
                                    onClick = {
                                        isDownloadingOnline = true
                                        downloadProgress = 0f
                                        localReadError = null
                                        validatedInfo = null
                                        scope.launch {
                                            try {
                                                val dl = com.sarama.motor.network.GitHubReleaseChecker.downloadFirmwareBinary(
                                                    downloadUrl = assetUrl,
                                                    onProgress = { pct -> downloadProgress = pct }
                                                )
                                                dl.onSuccess { bytes ->
                                                    applyValidatedFirmware(assetName, bytes)
                                                    if (localReadError == null) {
                                                        onlineStatusNote = "Unduhan selesai dan terverifikasi. Tekan Kirim Pembaruan untuk memulai pemasangan."
                                                        onlineStatusIsError = false
                                                    }
                                                }.onFailure { err ->
                                                    onlineStatusNote = err.message ?: "Gagal mengunduh berkas pembaruan."
                                                    onlineStatusIsError = true
                                                }
                                            } finally {
                                                isDownloadingOnline = false
                                            }
                                        }
                                    },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("btn_download_online_ota_bin")
                                ) {
                                    Text(
                                        text = if (isDownloadingOnline) {
                                            "Mengunduh (${(downloadProgress * 100).toInt()}%)..."
                                        } else {
                                            "Unduh Pembaruan ${onlineRelease?.tagName.orEmpty()}"
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (isDownloadingOnline) {
                                LinearProgressIndicator(
                                    progress = { downloadProgress.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            onlineStatusNote?.let { note ->
                                Text(
                                    text = note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (onlineStatusIsError) dangerTint else onlineTint
                                )
                            }
                        }
                    }
                }

                FilledTonalButton(
                    onClick = {
                        onSuppressNextBackgroundLock()
                        binPickerLauncher.launch(arrayOf("application/octet-stream", "*/*"))
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("btn_pick_ota_bin")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudUpload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = pickedFileName?.let {
                            val kb = (pickedBytes?.size ?: 0) / 1024
                            if (kb > 0) "$it ($kb KB)" else it
                        } ?: "Atau Pilih Berkas Pembaruan dari HP"
                    )
                }

                validatedInfo?.let { info ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = onlineTint.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, onlineTint.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_ota_verified_info")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = onlineTint,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Berkas Resmi Terverifikasi",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = onlineTint
                                )
                            }
                            info.targetVariant?.let { v ->
                                Text(
                                    text = "Target: ${v.displayLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (!info.detectedVersion.isNullOrBlank()) {
                                Text(
                                    text = "Versi: ${info.detectedVersion}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "Ukuran: ${info.sizeBytes / 1024} KB • Integritas berkas terverifikasi",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (otaState.isUploading) {
                    LinearProgressIndicator(
                        progress = { otaState.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                val feedbackMsg = localReadError ?: otaState.statusMessage
                if (!feedbackMsg.isNullOrBlank()) {
                    val isErr = localReadError != null || otaState.isError
                    Text(
                        text = feedbackMsg,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = when {
                            isErr -> dangerTint
                            otaState.succeeded -> onlineTint
                            else -> MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bytes = pickedBytes
                    val name = pickedFileName ?: "firmware.bin"
                    if (bytes != null) {
                        onStartOtaUpdate(bytes, name)
                    }
                },
                enabled = safeToUpload,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_upload_ota_bin")
            ) {
                Text(if (otaState.isUploading) "Mengirim..." else "Kirim Pembaruan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !otaState.isUploading && !isDownloadingOnline,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(if (otaState.succeeded) "Tutup" else "Batal")
            }
        }
    )
}

