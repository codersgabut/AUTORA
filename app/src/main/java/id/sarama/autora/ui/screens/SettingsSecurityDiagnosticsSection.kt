package id.sarama.autora.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.data.DiagnosticAction
import id.sarama.autora.data.DiagnosticItem
import id.sarama.autora.data.DiagnosticSeverity
import id.sarama.autora.network.ModuleTelemetryParser
import id.sarama.autora.network.RemoteAccess
import id.sarama.autora.viewmodel.FirmwareCapabilities
import java.util.Locale

private val SecuritySectionBtnShape = RoundedCornerShape(10.dp)

@Composable
internal fun EmergencyPinSettingsSection(
    isCar: Boolean,
    isModuleConnected: Boolean,
    emergencyPinSet: Boolean,
    iconTint: Color,
    onConfigurePin: () -> Unit,
    onDisablePin: () -> Unit
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    SettingsSheetRow(
        title = if (isCar) "PIN Darurat Tombol Start" else "PIN Darurat Tombol Starter",
        value = if (!isModuleConnected) "Belum terhubung" else if (emergencyPinSet) "Aktif" else "Belum diatur",
        icon = SettingsIcons.emergencyPin,
        iconTint = iconTint,
        testTag = "emerg_pin_row",
        description = when {
            isCar && emergencyPinSet -> "PIN 4 digit tersimpan aman di perangkat. Jika ponsel habis baterai saat Mode Aman: injak rem + tahan Tombol Start 3 detik, lalu lepas rem & ketuk 4 digit PIN Anda."
            isCar -> "Belum aktif (aman bawaan pabrik). Atur PIN 4 digit (angka 1–5) agar tetap bisa membuka mobil secara darurat lewat Tombol Start jika ponsel mati."
            emergencyPinSet -> "PIN 4 digit tersimpan aman di perangkat. Jika ponsel mati, tahan tombol starter 4 detik saat Mode Aman & kontak OFF lalu ketuk 4 digit PIN Anda."
            else -> "Belum aktif (aman bawaan pabrik). Atur PIN 4 digit (angka 1–5) agar tetap bisa membuka motor secara darurat lewat tombol starter jika ponsel mati & remote tertinggal."
        },
        lockedNote = vehicleLockedNote(isCar, isModuleConnected)
    ) { close ->
        FilledTonalButton(
            onClick = { close(onConfigurePin) },
            enabled = isModuleConnected,
            modifier = Modifier.fillMaxWidth().testTag("emerg_pin_configure_button")
        ) { Text(if (emergencyPinSet) "Ubah PIN" else "Atur PIN") }
        if (emergencyPinSet) {
            OutlinedButton(
                onClick = { close(onDisablePin) },
                enabled = isModuleConnected,
                modifier = Modifier.fillMaxWidth().testTag("emerg_pin_disable_button")
            ) { Text("Nonaktifkan") }
        }
    }
}

/** Durasi izin tanpa HP: 0 = selalu, sampai pemilik memilih Wajib dengan HP. */
internal const val RF_ALWAYS_HOURS = 0
internal const val RF_PHONE_REQUIRED = -1

/**
 * Pilihan izin remote dari yang paling longgar. Pilihan sementara butuh PIN Darurat, karena setelah waktunya habis
 * remote kembali wajib dengan ponsel dan pemilik bisa terkunci di luar.
 */
internal fun remoteAccessOptions(isCar: Boolean, canLimitTime: Boolean, emergencyPinSet: Boolean): List<SettingsOption<Int>> = buildList {
    add(
        SettingsOption(
            RF_ALWAYS_HOURS,
            "Tanpa ponsel, selalu",
            "Remote menggantikan ponsel: membuka, menghidupkan, dan dibawa jalan. Siapa pun yang memegang remote bisa membawa ${if (isCar) "mobil" else "motor"}.",
            "rf_no_phone_opt_always"
        )
    )
    if (canLimitTime && emergencyPinSet) {
        LENDING_HOUR_OPTIONS.forEach { (hours, label) ->
            add(SettingsOption(hours, "Tanpa ponsel, $label", "Sesudah itu kembali ke Wajib dengan ponsel.", "rf_no_phone_hours_$hours"))
        }
    }
    add(
        SettingsOption(
            RF_PHONE_REQUIRED,
            "Wajib dengan ponsel",
            "Paling aman. Tombol Buka dan Mesin hanya bekerja saat ponsel Anda dekat; Kunci dan Cari selalu bekerja. Bila ponsel mati, masukkan PIN Darurat.",
            "rf_no_phone_opt_off"
        )
    )
}

/**
 * Akses remote: menggantikan HP sepenuhnya, sementara, atau wajib dengan HP.
 * [canLimitTime] false pada firmware lama yang hanya mengenal boleh/tidak.
 * [rollingOnly] true = remote biasa punya izinnya sendiri. "Wajib dengan HP" tetap berlaku untuk keduanya.
 */
@Composable
internal fun RemoteAccessSettingsSection(
    isCar: Boolean,
    isModuleConnected: Boolean,
    access: RemoteAccess,
    remainingMinutes: Int,
    canLimitTime: Boolean,
    emergencyPinSet: Boolean,
    rollingOnly: Boolean,
    onAllowWithoutPhone: (hours: Int) -> Unit,
    onRequirePhone: () -> Unit
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    SettingsOptionRow(
        title = if (rollingOnly) "Boleh tanpa ponsel" else "Akses Remote",
        value = if (!isModuleConnected) "Belum terhubung" else when (access) {
            RemoteAccess.ALWAYS -> "Tanpa ponsel, selalu"
            RemoteAccess.TEMPORARY -> "Tanpa ponsel, sisa ${formatRemainingMinutes(remainingMinutes)}"
            RemoteAccess.PHONE_REQUIRED -> "Wajib dengan ponsel"
        },
        icon = null,
        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
        testTag = "rf_no_phone_toggle",
        options = remoteAccessOptions(isCar, canLimitTime, emergencyPinSet),
        selected = when (access) {
            RemoteAccess.ALWAYS -> RF_ALWAYS_HOURS
            RemoteAccess.TEMPORARY -> null // modul hanya mengirim sisa waktunya
            RemoteAccess.PHONE_REQUIRED -> RF_PHONE_REQUIRED
        },
        note = when {
            !emergencyPinSet && canLimitTime -> "Pilihan lain butuh PIN Darurat, supaya Anda tidak terkunci di luar saat ponsel mati. Pilihan sementara tampil setelah PIN dibuat."
            !emergencyPinSet -> "Wajib dengan ponsel butuh PIN Darurat, supaya Anda tidak terkunci di luar saat ponsel mati."
            rollingOnly -> "Wajib dengan ponsel berlaku juga untuk remote biasa."
            else -> "Sinyal remote biasa bisa disalin orang lain. Remote terenkripsi tidak."
        },
        lockedNote = vehicleLockedNote(isCar, isModuleConnected),
        onSelect = { hours -> if (hours == RF_PHONE_REQUIRED) onRequirePhone() else onAllowWithoutPhone(hours) }
    )
}

/**
 * Isolated diagnostics card section shown strictly for ESP32-C3 Motor & Car variants
 * (never shown for ESP8266 Motor).
 */
@Composable
internal fun SettingsSecurityDiagnosticsSection(
    capabilities: FirmwareCapabilities,
    moduleTempHigh: Boolean,
    moduleTempC: Float?,
    lastAlarmReason: String?,
    moduleResetReason: String? = null,
    moduleBootCount: Int? = null,
    isLive: Boolean = true,
    diagnosticItems: List<DiagnosticItem> = emptyList(),
    onOpenScanNetwork: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val showTempWarning = capabilities.hasTempSensor && moduleTempHigh
    val lastAlarmLabel = if (capabilities.hasLastAlarmReason) {
        ModuleTelemetryParser.formatLastAlarmReason(lastAlarmReason)
    } else {
        null
    }
    val resetLabel = ModuleTelemetryParser.formatResetReason(moduleResetReason)
    val isWarningReset = ModuleTelemetryParser.isWarningResetReason(moduleResetReason)
    if (!showTempWarning && lastAlarmLabel == null && resetLabel == null && diagnosticItems.isEmpty()) return

    val neutralCardBg = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
    val mutedFg = MaterialTheme.colorScheme.onSurfaceVariant

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    Column(
        modifier = Modifier.alpha(if (isLive || diagnosticItems.isNotEmpty()) 1f else 0.56f),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (diagnosticItems.isNotEmpty()) {
            Text(
                text = "Diagnosis Pintar",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 2.dp)
            )
            diagnosticItems.forEach { item ->
                val bgColor = when (item.severity) {
                    DiagnosticSeverity.CRITICAL -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.42f)
                    DiagnosticSeverity.WARNING -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.42f)
                    DiagnosticSeverity.INFO -> neutralCardBg
                    DiagnosticSeverity.OK -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                }
                val fgColor = when (item.severity) {
                    DiagnosticSeverity.CRITICAL -> MaterialTheme.colorScheme.error
                    DiagnosticSeverity.WARNING -> MaterialTheme.colorScheme.tertiary
                    DiagnosticSeverity.INFO -> mutedFg
                    DiagnosticSeverity.OK -> MaterialTheme.colorScheme.primary
                }
                val icon = when (item.severity) {
                    DiagnosticSeverity.CRITICAL, DiagnosticSeverity.WARNING -> Icons.Filled.WarningAmber
                    DiagnosticSeverity.INFO -> Icons.Filled.Info
                    DiagnosticSeverity.OK -> Icons.Filled.CheckCircle
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = bgColor,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = fgColor,
                                modifier = Modifier
                                    .padding(top = 1.dp)
                                    .size(16.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (item.severity == DiagnosticSeverity.INFO) MaterialTheme.colorScheme.onSurface else fgColor
                                )
                                Text(
                                    text = item.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = mutedFg
                                )
                            }
                        }
                        val canRunAction = when (item.action) {
                            DiagnosticAction.OPEN_BATTERY_EXEMPTION -> true
                            DiagnosticAction.OPEN_SCAN_NETWORK -> onOpenScanNetwork != null
                            null -> false
                        }
                        if (canRunAction && !item.actionLabel.isNullOrBlank()) {
                            TextButton(
                                onClick = {
                                    when (item.action) {
                                        DiagnosticAction.OPEN_BATTERY_EXEMPTION -> BatteryExemption.request(context)
                                        DiagnosticAction.OPEN_SCAN_NETWORK -> onOpenScanNetwork?.invoke()
                                        null -> Unit
                                    }
                                },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text(item.actionLabel)
                            }
                        }
                    }
                }
            }
        }
        if (showTempWarning) {
            val tempText = moduleTempC?.let {
                String.format(Locale.US, " (%.0f°C)", it)
            }.orEmpty()
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isLive) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f) else neutralCardBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = if (isLive) MaterialTheme.colorScheme.error else mutedFg,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Peringatan Suhu Perangkat Tinggi$tempText — hanya peringatan, mesin & starter tetap normal.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isLive) MaterialTheme.colorScheme.error else mutedFg
                    )
                }
            }
        }
        if (lastAlarmLabel != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = neutralCardBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = mutedFg,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Kejadian terakhir: $lastAlarmLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedFg
                    )
                }
            }
        }
        if (resetLabel != null) {
            val bootSuffix = if (moduleBootCount != null && moduleBootCount > 0) " (Boot #$moduleBootCount)" else ""
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isLive && isWarningReset) {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                } else {
                    neutralCardBg
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isWarningReset) Icons.Filled.WarningAmber else Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = if (isLive && isWarningReset) MaterialTheme.colorScheme.error else mutedFg,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Reset terakhir: $resetLabel$bootSuffix",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isWarningReset) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isLive && isWarningReset) MaterialTheme.colorScheme.error else mutedFg
                    )
                }
            }
        }
    }
}

@Composable
internal fun BatteryCalibrationSettingsSection(
    isModuleConnected: Boolean,
    batteryVolts: Float?,
    batOffsetMv: Int,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onSaveOffsetMv: (Int) -> Unit
) {
    val draftMvState = androidx.compose.runtime.remember(batOffsetMv) {
        androidx.compose.runtime.mutableIntStateOf(batOffsetMv.coerceIn(-500, 500))
    }
    val draftMv = draftMvState.intValue
    val offsetSign = if (batOffsetMv > 0) "+" else ""
    val offsetSummary = String.format(Locale.US, "%s%.2f V", offsetSign, batOffsetMv / 1000f)
    val draftSign = if (draftMv > 0) "+" else ""
    val draftLabel = String.format(Locale.US, "%s%.2f V (%d mV)", draftSign, draftMv / 1000f, draftMv)
    val liveVoltLabel = batteryVolts?.takeIf { it > 0.1f }?.let {
        String.format(Locale.US, "%.2f V", it)
    } ?: "-- V"

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (isModuleConnected) 1f else 0.56f)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onToggleExpanded)
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Kalibrasi Tegangan Aki (Teknisi)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isModuleConnected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (!isModuleConnected) "Belum terhubung" else "Terbaca $liveVoltLabel • Offset $offsetSummary",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = if (expanded) "Tutup kalibrasi aki" else "Buka kalibrasi aki",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Sesuaikan offset jika pembacaan tegangan aki berbeda tipis dari avometer (−0,50 V s.d. +0,50 V). Disimpan permanen di memori perangkat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Target Offset: $draftLabel",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isModuleConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = { draftMvState.intValue = (draftMv - 10).coerceAtLeast(-500) },
                        enabled = isModuleConnected && draftMv > -500,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("btn_bat_offset_minus")
                    ) {
                        Text("−", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    androidx.compose.material3.Slider(
                        value = draftMv.toFloat(),
                        onValueChange = { raw ->
                            val snapped = (kotlin.math.round(raw / 10f) * 10f).toInt().coerceIn(-500, 500)
                            draftMvState.intValue = snapped
                        },
                        valueRange = -500f..500f,
                        enabled = isModuleConnected,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalIconButton(
                        onClick = { draftMvState.intValue = (draftMv + 10).coerceAtMost(500) },
                        enabled = isModuleConnected && draftMv < 500,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("btn_bat_offset_plus")
                    ) {
                        Text("+", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            draftMvState.intValue = 0
                            onSaveOffsetMv(0)
                        },
                        enabled = isModuleConnected && (batOffsetMv != 0 || draftMv != 0),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Reset 0.00 V", maxLines = 1)
                    }
                    androidx.compose.material3.Button(
                        onClick = { onSaveOffsetMv(draftMv) },
                        enabled = isModuleConnected && draftMv != batOffsetMv,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Simpan", maxLines = 1)
                    }
                }
                if (!isModuleConnected) {
                    Text(
                        text = "Hubungkan kendaraan untuk menyimpan kalibrasi aki ke perangkat.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

