package id.sarama.autora.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import id.sarama.autora.ui.theme.StatusDanger
import id.sarama.autora.ui.theme.StatusDangerLight
import id.sarama.autora.ui.theme.StatusInfo
import id.sarama.autora.ui.theme.StatusInfoLight
import id.sarama.autora.ui.theme.StatusOnline
import id.sarama.autora.ui.theme.StatusOnlineLight
import id.sarama.autora.ui.theme.StatusWarning
import id.sarama.autora.ui.theme.StatusWarningLight
import id.sarama.autora.ui.theme.isCockpitDarkTheme
import id.sarama.autora.viewmodel.OtaUpdateUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun OtaFirmwareDialog(
    isModuleConnected: Boolean,
    ignitionOn: Boolean,
    lockModeAman: Boolean = false,
    otaState: OtaUpdateUiState,
    connectedVariant: id.sarama.autora.network.FirmwareHardwareVariant? = null,
    currentFirmwareVersion: String? = null,
    batteryVolts: Float? = null,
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
    var validatedInfo by remember { mutableStateOf<id.sarama.autora.network.OtaFirmwareValidationResult.Valid?>(null) }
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
    var onlineRelease by remember { mutableStateOf<id.sarama.autora.network.GitHubReleaseInfo?>(null) }
    var onlineStatusNote by remember { mutableStateOf<String?>(null) }
    var onlineStatusIsError by remember { mutableStateOf(false) }

    LaunchedEffect(otaState.succeeded) {
        if (otaState.succeeded && variantPrefKey != null) {
            val fwFromValidated = validatedInfo?.detectedVersion?.trim()?.takeIf { it.isNotBlank() }
                ?.let { if (it.startsWith("v", ignoreCase = true)) it else "v$it" }
            val fwFromOnline = onlineRelease?.let { rel ->
                "v${rel.firmwareVersionFor(effectiveVariant)}"
            }
            val tagFromFile = pickedFileName?.let { name ->
                Regex("""v\d+\.\d+\.\d+""", RegexOption.IGNORE_CASE).find(name)?.value
            }
            val resolvedTag = fwFromValidated ?: fwFromOnline ?: tagFromFile
            if (!resolvedTag.isNullOrBlank()) {
                otaHistoryPrefs.edit().putString(variantPrefKey, resolvedTag).apply()
                installedReleaseTag = resolvedTag
                onlineStatusNote = "Perangkat sudah versi terbaru ($resolvedTag)."
                onlineStatusIsError = false
            }
        }
    }

    fun applyValidatedFirmware(fileName: String, bytes: ByteArray) {
        when (val check = id.sarama.autora.network.OtaFirmwareValidator.validate(bytes)) {
            is id.sarama.autora.network.OtaFirmwareValidationResult.Valid -> {
                if (connectedVariant != null && check.targetVariant != null && check.targetVariant != connectedVariant) {
                    pickedFileName = fileName
                    pickedBytes = null
                    validatedInfo = null
                    localReadError = "Ditolak demi keamanan: berkas ini untuk ${check.targetVariant.displayLabel}, sedangkan perangkat terhubung adalah ${connectedVariant.displayLabel}."
                } else {
                    pickedFileName = fileName
                    pickedBytes = bytes
                    validatedInfo = check
                    localReadError = null
                }
            }
            is id.sarama.autora.network.OtaFirmwareValidationResult.Invalid -> {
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
            val maxAllowedBytes = id.sarama.autora.network.OtaFirmwareValidator.MAX_FIRMWARE_BYTES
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
                localReadError = "Gagal membuka berkas pembaruan dari penyimpanan ponsel."
            } else {
                val (name, bytes, tooLarge) = loaded
                when {
                    !name.endsWith(".bin", ignoreCase = true) -> {
                        val brandLabel = if (connectedVariant?.isCar == true) "Autora - Mobil" else "Autora - Motor"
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
    val isBatteryTooLow = batteryVolts != null &&
        batteryVolts > 5.0f &&
        batteryVolts < id.sarama.autora.network.ModuleTelemetryParser.BATTERY_LOW_WARN_V
    val safeToUpload = isModuleConnected && !ignitionOn && !lockModeAman && !isBatteryTooLow &&
        pickedBytes != null && validatedInfo != null && variantMatched && !isBusy
    val vehicleLabel = if (connectedVariant?.isCar == true) "Mobil" else "Motor"
    val displayFw = id.sarama.autora.network.GitHubReleaseChecker.formatFirmwareDisplayVersion(
        moduleFirmwareVersion = currentFirmwareVersion,
        installedReleaseTag = installedReleaseTag
    )
    val targetVersionLabel = validatedInfo?.detectedVersion?.let {
        if (it.startsWith("v", ignoreCase = true)) it else "v$it"
    } ?: onlineRelease?.let { rel ->
        effectiveVariant?.let { "v${rel.firmwareVersionFor(it)}" } ?: rel.tagName
    }

    val isInstallingPhase = otaState.isUploading && otaState.progress >= 0.94f
    val latestOnDismiss by androidx.compose.runtime.rememberUpdatedState(onDismiss)
    val autoCloseFraction = remember { Animatable(1f) }
    LaunchedEffect(otaState.succeeded) {
        if (otaState.succeeded) {
            autoCloseFraction.snapTo(1f)
            autoCloseFraction.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 2600, easing = LinearEasing)
            )
            latestOnDismiss()
        } else {
            autoCloseFraction.snapTo(1f)
        }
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
            OtaAnimatedHeaderIcon(
                isUploading = otaState.isUploading,
                succeeded = otaState.succeeded,
                isError = otaState.isError && !otaState.isUploading,
                primaryTint = MaterialTheme.colorScheme.primary,
                onlineTint = onlineTint,
                dangerTint = dangerTint,
                infoTint = infoTint
            )
        },
        title = {
            Text(
                text = when {
                    otaState.succeeded -> "Pembaruan Berhasil!"
                    isInstallingPhase -> "Memasang Pembaruan"
                    otaState.isUploading -> "Memperbarui Perangkat"
                    otaState.isError -> "Pembaruan Gagal"
                    else -> "Pembaruan Perangkat"
                },
                fontWeight = FontWeight.Bold,
                color = when {
                    otaState.succeeded -> onlineTint
                    otaState.isError && !otaState.isUploading -> dangerTint
                    else -> MaterialTheme.colorScheme.onSurface
                },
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
                // Compact Device & Readiness Summary Card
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
                                text = effectiveVariant?.displayLabel ?: "Perangkat $vehicleLabel",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            val verBadge = when {
                                otaState.succeeded && !targetVersionLabel.isNullOrBlank() -> targetVersionLabel
                                !displayFw.isNullOrBlank() && !targetVersionLabel.isNullOrBlank() && displayFw != targetVersionLabel ->
                                    "$displayFw → $targetVersionLabel"
                                !displayFw.isNullOrBlank() -> displayFw
                                else -> null
                            }
                            if (verBadge != null) {
                                Spacer(modifier = Modifier.width(6.dp))
                                val badgeTint = if (otaState.succeeded) onlineTint else infoTint
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = badgeTint.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = verBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeTint,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        // Hide pre-flight readiness pills during active upload or after success
                        // (ESP reboots on success so showing red "Terputus" would be misleading)
                        if (!otaState.isUploading && !otaState.succeeded) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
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
                                    modifier = Modifier.weight(0.85f)
                                )
                                OtaReadinessChip(
                                    label = if (!ignitionOn) "Kontak OFF" else "Kontak ON",
                                    ready = !ignitionOn,
                                    readyTint = onlineTint,
                                    failTint = dangerTint,
                                    modifier = Modifier.weight(1.05f)
                                )
                            }
                            if (isBatteryTooLow) {
                                val vText = String.format(java.util.Locale.US, "%.1fV", batteryVolts)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = dangerTint.copy(alpha = 0.14f),
                                    border = BorderStroke(0.8.dp, dangerTint.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Tegangan aki $vText terlalu rendah (< 11,6 V). Isi aki dulu sebelum memperbarui.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = dangerTint,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Stage-focused main content:
                // 1) Uploading -> Modern animated circular ring + 3-step live stepper
                // 2) Succeeded -> Spring checkmark celebration + auto-close countdown
                // 3) Setup / Verified / Error -> Auto-update, Verified ready, or Error recovery
                when {
                    otaState.isUploading -> {
                        OtaModernProgressCard(
                            progress = otaState.progress.coerceIn(0f, 1f),
                            isInstallingPhase = isInstallingPhase,
                            statusMessage = otaState.statusMessage ?: "Mengirim pembaruan ke perangkat...",
                            metaText = validatedInfo?.let { info ->
                                "${targetVersionLabel ?: pickedFileName.orEmpty()} • ${info.sizeBytes / 1024} KB"
                            },
                            primaryTint = MaterialTheme.colorScheme.primary,
                            infoTint = infoTint,
                            onlineTint = onlineTint
                        )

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
                                    text = "Pastikan Kontak tetap OFF, Hotspot ponsel tetap aktif, dan jangan tutup aplikasi hingga selesai.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = warningTint
                                )
                            }
                        }
                    }

                    otaState.succeeded -> {
                        val remainingSec = ((autoCloseFraction.value * 2.6f) + 0.4f).toInt().coerceIn(1, 3)
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = onlineTint.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, onlineTint.copy(alpha = 0.38f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OtaStageStepper(
                                    currentStep = 3,
                                    primaryTint = MaterialTheme.colorScheme.primary,
                                    onlineTint = onlineTint
                                )
                                Text(
                                    text = otaState.statusMessage
                                        ?: "Perangkat berhasil diperbarui & sedang memulai ulang otomatis.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = onlineTint,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Perangkat berbunyi 3× bip lalu terhubung kembali secara otomatis.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    LinearProgressIndicator(
                                        progress = { autoCloseFraction.value.coerceIn(0f, 1f) },
                                        color = onlineTint,
                                        trackColor = onlineTint.copy(alpha = 0.18f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                    )
                                    Text(
                                        text = "Menutup otomatis dalam $remainingSec detik...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        // Verified Firmware Ready Card (replaces redundant download controls once ready)
                        val info = validatedInfo
                        if (info != null) {
                            val cardTint = if (variantMatched) onlineTint else dangerTint
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = cardTint.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, cardTint.copy(alpha = 0.38f)),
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
                                            imageVector = if (variantMatched) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                            contentDescription = null,
                                            tint = cardTint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (variantMatched) {
                                                "Siap Dipasang • Berkas Terverifikasi"
                                            } else {
                                                "Varian Tidak Cocok • Ditolak Demi Keamanan"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = cardTint,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (!variantMatched) {
                                        val expectedLabel = connectedVariant.displayLabel
                                        val fileLabel = info.targetVariant?.displayLabel ?: "varian lain"
                                        Text(
                                            text = "Berkas ini untuk $fileLabel, sedangkan perangkat terhubung adalah $expectedLabel. Pilih berkas yang sesuai.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = dangerTint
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
                                    text = "Pilih Berkas .bin Lain dari Ponsel",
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
                                        text = "Pembaruan Perangkat Lunak Resmi",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (connectedVariant == null) {
                                        Text(
                                            text = "Hubungkan perangkat lewat Hotspot ponsel agar seri perangkat dikenali otomatis.",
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
                                                        val effectiveVer = id.sarama.autora.network.GitHubReleaseChecker
                                                            .resolveEffectiveFirmwareReleaseVersion(
                                                                moduleFirmwareVersion = currentFirmwareVersion,
                                                                installedReleaseTag = installedReleaseTag
                                                            )
                                                        val refTag = effectiveVer ?: "0.0.0"
                                                        val res = id.sarama.autora.network.GitHubReleaseChecker.checkLatestRelease(refTag)
                                                        val release = when (res) {
                                                            is id.sarama.autora.network.ReleaseCheckResult.UpdateAvailable -> res.release
                                                            is id.sarama.autora.network.ReleaseCheckResult.UpToDate -> res.release
                                                            is id.sarama.autora.network.ReleaseCheckResult.Error -> null
                                                        }
                                                        if (res is id.sarama.autora.network.ReleaseCheckResult.Error || release == null) {
                                                            onlineRelease = null
                                                            onlineStatusNote = (res as? id.sarama.autora.network.ReleaseCheckResult.Error)?.message
                                                                ?: "Gagal memeriksa pembaruan perangkat lunak."
                                                            onlineStatusIsError = true
                                                        } else {
                                                            val targetFwVer = release.firmwareVersionFor(connectedVariant)
                                                            val targetFwTag = "v$targetFwVer"
                                                            val hasNewerFw = effectiveVer.isNullOrBlank() ||
                                                                id.sarama.autora.network.GitHubReleaseChecker.isNewerVersion(targetFwVer, effectiveVer)
                                                            if (hasNewerFw) {
                                                                val asset = release.firmwareFor(connectedVariant)
                                                                if (asset != null) {
                                                                    onlineRelease = release
                                                                    onlineStatusNote = if (effectiveVer != null) {
                                                                        "Tersedia perangkat lunak baru v$effectiveVer → $targetFwTag."
                                                                    } else {
                                                                        "Tersedia perangkat lunak baru $targetFwTag."
                                                                    }
                                                                    onlineStatusIsError = false
                                                                } else {
                                                                    onlineRelease = null
                                                                    onlineStatusNote = "Rilis ${release.tagName} belum menyertakan berkas perangkat lunak untuk ${connectedVariant.displayLabel}."
                                                                    onlineStatusIsError = true
                                                                }
                                                            } else {
                                                                onlineRelease = null
                                                                onlineStatusNote = "Perangkat lunak kendaraan sudah versi terbaru ($targetFwTag)."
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
                                                text = if (isCheckingOnline) "Memeriksa perangkat lunak..." else "Periksa Pembaruan Perangkat Lunak",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        val matchedAsset = onlineRelease?.firmwareFor(connectedVariant)
                                        if (matchedAsset != null) {
                                            val (assetName, assetUrl) = matchedAsset
                                            val targetFwLabel = onlineRelease?.firmwareVersionFor(connectedVariant)
                                                ?.let { "v$it" }
                                                ?: onlineRelease?.tagName.orEmpty()
                                            FilledTonalButton(
                                                onClick = {
                                                    isDownloadingOnline = true
                                                    downloadProgress = 0f
                                                    localReadError = null
                                                    validatedInfo = null
                                                    scope.launch {
                                                        try {
                                                            val dl = id.sarama.autora.network.GitHubReleaseChecker.downloadFirmwareBinary(
                                                                downloadUrl = assetUrl,
                                                                onProgress = { pct -> downloadProgress = pct }
                                                            )
                                                            dl.onSuccess { bytes ->
                                                                val expectedIntegrity = onlineRelease?.firmwareIntegrity?.get(connectedVariant)
                                                                val expectedSize = expectedIntegrity?.sizeBytes
                                                                val expectedSha = expectedIntegrity?.sha256
                                                                val actualSha = if (!expectedSha.isNullOrBlank()) {
                                                                    id.sarama.autora.network.OtaFirmwareValidator.computeSha256Hex(bytes)
                                                                } else {
                                                                    null
                                                                }
                                                                when {
                                                                    expectedSize == null || expectedSha.isNullOrBlank() -> {
                                                                        localReadError = "Ditolak demi keamanan: informasi resmi tidak menyertakan ukuran/checksum SHA-256 untuk varian ini. Gunakan berkas pembaruan lokal yang terverifikasi."
                                                                        onlineStatusNote = null
                                                                        onlineStatusIsError = false
                                                                    }
                                                                    bytes.size != expectedSize -> {
                                                                        localReadError = "Ditolak demi keamanan: ukuran berkas perangkat lunak (${bytes.size} B) tidak sesuai informasi resmi ($expectedSize B)."
                                                                        onlineStatusNote = null
                                                                        onlineStatusIsError = false
                                                                    }
                                                                    actualSha == null || !actualSha.equals(expectedSha, ignoreCase = true) -> {
                                                                        localReadError = "Ditolak demi keamanan: checksum SHA-256 tidak cocok dengan informasi resmi. Coba unduh ulang."
                                                                        onlineStatusNote = null
                                                                        onlineStatusIsError = false
                                                                    }
                                                                    else -> {
                                                                        applyValidatedFirmware(assetName, bytes)
                                                                        if (localReadError == null) {
                                                                            onlineStatusNote = "Perangkat lunak $targetFwLabel selesai diunduh dan terverifikasi (SHA-256 cocok)."
                                                                            onlineStatusIsError = false
                                                                        }
                                                                    }
                                                                }
                                                            }.onFailure { err ->
                                                                onlineStatusNote = err.message ?: "Gagal mengunduh berkas perangkat lunak."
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
                                                        "Mengunduh Perangkat Lunak $targetFwLabel (${(downloadProgress * 100).toInt()}%)..."
                                                    } else {
                                                        "Unduh Perangkat Lunak $targetFwLabel"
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
                                    text = "Pilih Berkas .bin dari Ponsel",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        val feedbackMsg = localReadError ?: otaState.statusMessage
                        if (!feedbackMsg.isNullOrBlank()) {
                            val isErr = localReadError != null || otaState.isError
                            val tint = if (isErr) dangerTint else MaterialTheme.colorScheme.primary
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = tint.copy(alpha = 0.11f),
                                border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (isErr) {
                                        Icon(
                                            imageVector = Icons.Filled.Warning,
                                            contentDescription = null,
                                            tint = tint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = feedbackMsg,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = tint
                                        )
                                        if (isErr && otaState.isError) {
                                            Text(
                                                text = "Perangkat tetap aman di versi sebelumnya. Pastikan Hotspot ponsel aktif lalu coba lagi.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            when {
                otaState.succeeded -> {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Tutup Sekarang")
                    }
                }
                otaState.isUploading -> {
                    // Hide redundant action buttons during active upload so focus stays on progress ring
                }
                else -> {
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
                            text = if (otaState.isError && pickedBytes != null) {
                                "Coba Lagi"
                            } else {
                                "Kirim Pembaruan"
                            },
                            maxLines = 1
                        )
                    }
                }
            }
        },
        dismissButton = {
            if (!otaState.succeeded && !otaState.isUploading) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isBusy,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Batal")
                }
            }
        }
    )
}

@Composable
private fun OtaAnimatedHeaderIcon(
    isUploading: Boolean,
    succeeded: Boolean,
    isError: Boolean,
    primaryTint: Color,
    onlineTint: Color,
    dangerTint: Color,
    infoTint: Color
) {
    val activeTint = when {
        succeeded -> onlineTint
        isError -> dangerTint
        isUploading -> primaryTint
        else -> infoTint
    }
    val iconScale by animateFloatAsState(
        targetValue = if (succeeded) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "success_icon_scale"
    )

    Box(
        modifier = Modifier.size(60.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isUploading) {
            val infiniteTransition = rememberInfiniteTransition(label = "ota_header_pulse")
            val pulseScale by infiniteTransition.animateFloat(
                initialValue = 1.0f,
                targetValue = 1.48f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "pulse_scale"
            )
            val pulseAlpha by infiniteTransition.animateFloat(
                initialValue = 0.42f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "pulse_alpha"
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(primaryTint.copy(alpha = pulseAlpha))
            )
        } else if (succeeded) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(onlineTint.copy(alpha = 0.14f))
            )
        }
        Box(
            modifier = Modifier
                .size(46.dp)
                .scale(iconScale)
                .clip(CircleShape)
                .background(activeTint.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = when {
                    succeeded -> "done"
                    isError -> "err"
                    else -> "update"
                },
                transitionSpec = {
                    (fadeIn(tween(220)) + scaleIn(initialScale = 0.72f)) togetherWith fadeOut(tween(150))
                },
                label = "ota_icon_switch"
            ) { state ->
                Icon(
                    imageVector = when (state) {
                        "done" -> Icons.Filled.CheckCircle
                        "err" -> Icons.Filled.Warning
                        else -> Icons.Filled.SystemUpdate
                    },
                    contentDescription = "Pembaruan Perangkat",
                    tint = activeTint,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun OtaModernProgressCard(
    progress: Float,
    isInstallingPhase: Boolean,
    statusMessage: String,
    metaText: String?,
    primaryTint: Color,
    infoTint: Color,
    onlineTint: Color
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "ota_ring_progress"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "ota_ring_orbit")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ota_orbit_angle"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.16f,
        targetValue = 0.34f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ota_glow_alpha"
    )
    val pct = (animatedProgress * 100f).toInt().coerceIn(0, 100)
    val ringTint = if (isInstallingPhase) infoTint else primaryTint

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ringTint.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, ringTint.copy(alpha = 0.32f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(132.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(132.dp)) {
                    val strokePx = 10.dp.toPx()
                    val inset = strokePx / 2f + 4.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)

                    // Subtle track ring
                    drawArc(
                        color = ringTint.copy(alpha = 0.16f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    // Outer soft breathing glow ring
                    drawArc(
                        color = ringTint.copy(alpha = glowAlpha * 0.45f),
                        startAngle = -90f,
                        sweepAngle = (animatedProgress * 360f).coerceAtLeast(6f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx + 6.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Main smooth progress arc
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                ringTint.copy(alpha = 0.72f),
                                ringTint,
                                onlineTint.copy(alpha = if (isInstallingPhase) 0.95f else 0.78f),
                                ringTint
                            )
                        ),
                        startAngle = -90f,
                        sweepAngle = (animatedProgress * 360f).coerceAtLeast(6f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    // Orbiting highlight arc so user always sees active motion (especially during 95% flash verify)
                    drawArc(
                        color = Color.White.copy(alpha = if (isInstallingPhase) 0.78f else 0.45f),
                        startAngle = orbitAngle,
                        sweepAngle = if (isInstallingPhase) 54f else 28f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx * 0.42f, cap = StrokeCap.Round)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = ringTint
                    )
                    Text(
                        text = if (isInstallingPhase) "MEMASANG" else "MENGIRIM",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                        color = ringTint.copy(alpha = 0.85f)
                    )
                }
            }

            OtaStageStepper(
                currentStep = if (isInstallingPhase) 2 else 1,
                primaryTint = ringTint,
                onlineTint = onlineTint
            )

            Text(
                text = statusMessage,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            if (!metaText.isNullOrBlank()) {
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun OtaStageStepper(
    currentStep: Int,
    primaryTint: Color,
    onlineTint: Color
) {
    val steps = listOf(1 to "Kirim", 2 to "Pasang", 3 to "Selesai")
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        steps.forEachIndexed { idx, (stepNum, label) ->
            val completed = currentStep > stepNum || (currentStep == 3 && stepNum == 3)
            val active = currentStep == stepNum && !completed
            val dotColor = when {
                completed -> onlineTint
                active -> primaryTint
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(
                            if (completed || active) dotColor else dotColor.copy(alpha = 0.25f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (completed) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    } else {
                        Text(
                            text = stepNum.toString(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.sp,
                    fontWeight = if (active || completed) FontWeight.Bold else FontWeight.Medium,
                    color = when {
                        completed -> onlineTint
                        active -> primaryTint
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1
                )
            }
            if (idx < steps.lastIndex) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .width(18.dp)
                        .height(2.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (currentStep > stepNum) onlineTint else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )
                )
            }
        }
    }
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
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}



