package com.sarama.motor.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.sarama.motor.ui.theme.StatusDanger
import com.sarama.motor.ui.theme.StatusDangerLight
import com.sarama.motor.ui.theme.StatusInfo
import com.sarama.motor.ui.theme.StatusInfoLight
import com.sarama.motor.ui.theme.StatusOnline
import com.sarama.motor.ui.theme.StatusOnlineLight
import com.sarama.motor.ui.theme.StatusWarning
import com.sarama.motor.ui.theme.StatusWarningLight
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
    val warningTint = if (isDark) StatusWarning else StatusWarningLight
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
    val displayFw = com.sarama.motor.network.GitHubReleaseChecker.formatFirmwareDisplayVersion(
        moduleFirmwareVersion = currentFirmwareVersion,
        installedReleaseTag = installedReleaseTag
    )
    val targetVersionLabel = validatedInfo?.detectedVersion?.let {
        if (it.startsWith("v", ignoreCase = true)) it else "v$it"
    } ?: onlineRelease?.let { rel ->
        connectedVariant?.let { "v${rel.firmwareVersionFor(it)}" } ?: rel.tagName
    }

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
        shape = RoundedCornerShape(26.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            otaState.succeeded -> onlineTint.copy(alpha = 0.16f)
                            otaState.isUploading -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            else -> infoTint.copy(alpha = 0.14f)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (otaState.succeeded) Icons.Filled.CheckCircle else Icons.Filled.SystemUpdate,
                    contentDescription = "Pembaruan Perangkat",
                    tint = when {
                        otaState.succeeded -> onlineTint
                        otaState.isUploading -> MaterialTheme.colorScheme.primary
                        else -> infoTint
                    },
                    modifier = Modifier.size(24.dp)
                )
            }
        },
        title = {
            Text(
                text = when {
                    otaState.succeeded -> "Pembaruan Selesai"
                    otaState.isUploading -> "Memperbarui Perangkat"
                    else -> "Pembaruan Perangkat"
                },
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Compact Device & Readiness Summary Card (always concise, 2 rows max)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = connectedVariant?.displayLabel ?: "Perangkat $vehicleLabel",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            val verBadge = when {
                                !displayFw.isNullOrBlank() && !targetVersionLabel.isNullOrBlank() && displayFw != targetVersionLabel ->
                                    "$displayFw → $targetVersionLabel"
                                !displayFw.isNullOrBlank() -> displayFw
                                else -> null
                            }
                            if (verBadge != null) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = infoTint.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = verBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = infoTint,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        // 3 compact readiness pills in 1 row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OtaReadinessChip(
                                label = if (isModuleConnected) "Terhubung" else "Terputus",
                                ready = isModuleConnected,
                                readyTint = onlineTint,
                                failTint = dangerTint,
                                modifier = Modifier.weight(1f)
                            )
                            OtaReadinessChip(
                                label = if (!lockModeAman) "Normal" else "Terkunci",
                                ready = !lockModeAman,
                                readyTint = onlineTint,
                                failTint = dangerTint,
                                modifier = Modifier.weight(1f)
                            )
                            OtaReadinessChip(
                                label = if (!ignitionOn) "Kontak OFF" else "Kontak ON",
                                ready = !ignitionOn,
                                readyTint = onlineTint,
                                failTint = dangerTint,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Stage-focused main content:
                // 1) Uploading -> Prominent progress card (always visible without scrolling!)
                // 2) Succeeded -> Clean completion card
                // 3) Setup / Verified -> Auto-update or Verified ready card
                when {
                    otaState.isUploading -> {
                        val pct = (otaState.progress.coerceIn(0f, 1f) * 100f).toInt()
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.09f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                LinearProgressIndicator(
                                    progress = { otaState.progress.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                                Text(
                                    text = otaState.statusMessage ?: "Mengirim pembaruan ke perangkat...",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                validatedInfo?.let { info ->
                                    Text(
                                        text = "${targetVersionLabel ?: pickedFileName.orEmpty()} • ${info.sizeBytes / 1024} KB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = warningTint.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, warningTint.copy(alpha = 0.32f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = warningTint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Jangan matikan kontak, Hotspot HP, atau menutup aplikasi hingga selesai.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = warningTint
                                )
                            }
                        }
                    }

                    otaState.succeeded -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = onlineTint.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, onlineTint.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = otaState.statusMessage ?: "Perangkat berhasil diperbarui dan sedang memulai ulang.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = onlineTint,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Aplikasi akan tersambung kembali secara otomatis dalam beberapa detik.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    else -> {
                        // Verified Firmware Ready Card (replaces redundant download controls once ready)
                        val info = validatedInfo
                        if (info != null) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = onlineTint.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, onlineTint.copy(alpha = 0.38f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("card_ota_verified_info")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = onlineTint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Siap Dipasang • Berkas Terverifikasi",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = onlineTint,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = pickedFileName ?: "firmware.bin",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val metaParts = buildList {
                                        info.targetVariant?.let { add(it.displayLabel) }
                                        if (!info.detectedVersion.isNullOrBlank()) add("v${info.detectedVersion.removePrefix("v")}")
                                        add("${info.sizeBytes / 1024} KB")
                                    }
                                    Text(
                                        text = metaParts.joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            TextButton(
                                onClick = {
                                    onSuppressNextBackgroundLock()
                                    binPickerLauncher.launch(arrayOf("application/octet-stream", "*/*"))
                                },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_pick_ota_bin")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudUpload,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Pilih Berkas .bin Lain dari HP",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            // Auto-Detect & Download Official Firmware per Hardware Variant
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = infoTint.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, infoTint.copy(alpha = 0.28f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Pembaruan Resmi Otomatis",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (connectedVariant == null) {
                                        Text(
                                            text = "Sambungkan perangkat lewat Hotspot HP agar seri perangkat dikenali otomatis.",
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
                                                        val res = com.sarama.motor.network.GitHubReleaseChecker.checkLatestRelease(refTag)
                                                        val release = when (res) {
                                                            is com.sarama.motor.network.ReleaseCheckResult.UpdateAvailable -> res.release
                                                            is com.sarama.motor.network.ReleaseCheckResult.UpToDate -> res.release
                                                            is com.sarama.motor.network.ReleaseCheckResult.Error -> null
                                                        }
                                                        if (res is com.sarama.motor.network.ReleaseCheckResult.Error || release == null) {
                                                            onlineRelease = null
                                                            onlineStatusNote = (res as? com.sarama.motor.network.ReleaseCheckResult.Error)?.message
                                                                ?: "Gagal memeriksa pembaruan."
                                                            onlineStatusIsError = true
                                                        } else {
                                                            val targetFwVer = release.firmwareVersionFor(connectedVariant)
                                                            val targetFwTag = "v$targetFwVer"
                                                            val hasNewerFw = effectiveVer.isNullOrBlank() ||
                                                                com.sarama.motor.network.GitHubReleaseChecker.isNewerVersion(targetFwVer, effectiveVer)
                                                            if (hasNewerFw) {
                                                                val asset = release.firmwareFor(connectedVariant)
                                                                if (asset != null) {
                                                                    onlineRelease = release
                                                                    onlineStatusNote = if (effectiveVer != null) {
                                                                        "Tersedia pembaruan v$effectiveVer → $targetFwTag."
                                                                    } else {
                                                                        "Tersedia pembaruan $targetFwTag."
                                                                    }
                                                                    onlineStatusIsError = false
                                                                } else {
                                                                    onlineRelease = null
                                                                    onlineStatusNote = "Rilis ${release.tagName} belum menyertakan berkas untuk ${connectedVariant.displayLabel}."
                                                                    onlineStatusIsError = true
                                                                }
                                                            } else {
                                                                onlineRelease = null
                                                                onlineStatusNote = "Sudah menggunakan versi terbaru ($targetFwTag)."
                                                                onlineStatusIsError = false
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
                                            Text(
                                                text = if (isCheckingOnline) "Memeriksa rilis..." else "Periksa Pembaruan",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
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
                                                                    onlineStatusNote = "Unduhan selesai dan terverifikasi."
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
                                                        "Mengunduh ${(downloadProgress * 100).toInt()}%..."
                                                    } else {
                                                        "Unduh ${onlineRelease?.tagName.orEmpty()}"
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        if (isDownloadingOnline) {
                                            LinearProgressIndicator(
                                                progress = { downloadProgress.coerceIn(0f, 1f) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(999.dp))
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
                                    text = "Pilih Berkas .bin dari HP",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        val feedbackMsg = localReadError ?: otaState.statusMessage
                        if (!feedbackMsg.isNullOrBlank()) {
                            val isErr = localReadError != null || otaState.isError
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = (if (isErr) dangerTint else MaterialTheme.colorScheme.primary).copy(alpha = 0.10f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = feedbackMsg,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isErr) dangerTint else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (otaState.succeeded) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Tutup")
                }
            } else {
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
                    Text(
                        text = if (otaState.isUploading) {
                            "Mengirim ${(otaState.progress.coerceIn(0f, 1f) * 100f).toInt()}%"
                        } else {
                            "Kirim Pembaruan"
                        },
                        maxLines = 1
                    )
                }
            }
        },
        dismissButton = {
            if (!otaState.succeeded) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !otaState.isUploading && !isDownloadingOnline,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Batal")
                }
            }
        }
    )
}

@Composable
private fun OtaReadinessChip(
    label: String,
    ready: Boolean,
    readyTint: Color,
    failTint: Color,
    modifier: Modifier = Modifier
) {
    val tint = if (ready) readyTint else failTint
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = tint.copy(alpha = 0.13f),
        border = BorderStroke(0.8.dp, tint.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}


