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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsIconBadge(
                icon = Icons.Filled.Password,
                contentDescription = if (isCar) "PIN Darurat Tombol Start" else "PIN Darurat Tombol Starter",
                tint = iconTint
            )
            Text(
                text = if (isCar) "PIN Darurat Tombol Start" else "PIN Darurat Tombol Starter",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (emergencyPinSet) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                }
            ) {
                Text(
                    text = if (emergencyPinSet) "Aktif" else "Belum diatur",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (emergencyPinSet) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Text(
            text = when {
                isCar && emergencyPinSet -> "PIN 4 digit tersimpan aman di perangkat. Jika ponsel habis baterai saat Mode Aman: injak rem + tahan Tombol Start 3 detik, lalu lepas rem & ketuk 4 digit PIN Anda."
                isCar -> "Belum aktif (aman bawaan pabrik). Atur PIN 4 digit (angka 1–5) agar tetap bisa membuka mobil secara darurat lewat Tombol Start jika ponsel mati."
                emergencyPinSet -> "PIN 4 digit tersimpan aman di perangkat. Jika ponsel mati, tahan tombol starter 4 detik saat Mode Aman & kontak OFF lalu ketuk 4 digit PIN Anda."
                else -> "Belum aktif (aman bawaan pabrik). Atur PIN 4 digit (angka 1–5) agar tetap bisa membuka motor secara darurat lewat tombol starter jika ponsel mati & remote tertinggal."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onConfigurePin,
                enabled = isModuleConnected,
                shape = SecuritySectionBtnShape,
                modifier = Modifier
                    .weight(1f)
                    .testTag("emerg_pin_configure_button")
            ) {
                Text(
                    text = if (emergencyPinSet) "Ubah PIN" else "Atur PIN",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (emergencyPinSet) {
                OutlinedButton(
                    onClick = onDisablePin,
                    enabled = isModuleConnected,
                    shape = SecuritySectionBtnShape,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("emerg_pin_disable_button")
                ) {
                    Text(
                        text = "Nonaktifkan",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}


/** Durasi izin tanpa HP: 0 = selalu, sampai pemilik memilih Wajib dengan HP. */
internal const val RF_ALWAYS_HOURS = 0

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
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onAllowWithoutPhone: (hours: Int) -> Unit,
    onRequirePhone: () -> Unit
) {
    var pickTemporary by remember(access) { mutableStateOf(access == RemoteAccess.TEMPORARY) }
    val title = if (rollingOnly) "Boleh tanpa ponsel" else "Akses Remote"
    val summary = when (access) {
        RemoteAccess.ALWAYS -> "Tanpa ponsel, selalu"
        RemoteAccess.TEMPORARY -> "Tanpa ponsel, sisa ${formatRemainingMinutes(remainingMinutes)}"
        RemoteAccess.PHONE_REQUIRED -> "Wajib dengan ponsel"
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggleExpanded)
                .padding(vertical = 4.dp)
                .testTag("rf_no_phone_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Saat ini: $summary",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = if (expanded) "Tutup $title, $summary" else "Buka $title, $summary",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RemoteAccessOption(
                    title = "Tanpa ponsel, selalu",
                    description = "Remote menggantikan ponsel: membuka, menghidupkan, dan dibawa jalan. Siapa pun yang memegang remote bisa membawa ${if (isCar) "mobil" else "motor"}.",
                    selected = access == RemoteAccess.ALWAYS && !pickTemporary,
                    enabled = isModuleConnected,
                    testTag = "rf_no_phone_opt_always",
                    onClick = { if (access != RemoteAccess.ALWAYS) onAllowWithoutPhone(RF_ALWAYS_HOURS) else pickTemporary = false }
                )
                if (canLimitTime) {
                    RemoteAccessOption(
                        title = "Tanpa ponsel, sementara",
                        description = "Berakhir sendiri, lalu kembali ke Wajib dengan ponsel.",
                        selected = pickTemporary,
                        enabled = isModuleConnected && emergencyPinSet,
                        testTag = "rf_no_phone_opt_temporary",
                        onClick = { pickTemporary = true }
                    )
                    if (pickTemporary && emergencyPinSet) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LENDING_HOUR_OPTIONS.forEach { (hours, label) ->
                                AssistChip(
                                    onClick = { onAllowWithoutPhone(hours) },
                                    enabled = isModuleConnected,
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("rf_no_phone_hours_$hours")
                                )
                            }
                        }
                    }
                }
                RemoteAccessOption(
                    title = "Wajib dengan ponsel",
                    description = "Paling aman. Tombol Buka dan Mesin hanya bekerja saat ponsel Anda dekat; Kunci dan Cari selalu bekerja. Bila ponsel mati, masukkan PIN Darurat.",
                    selected = access == RemoteAccess.PHONE_REQUIRED && !pickTemporary,
                    enabled = isModuleConnected,
                    testTag = "rf_no_phone_opt_off",
                    onClick = { if (access != RemoteAccess.PHONE_REQUIRED) onRequirePhone() else pickTemporary = false }
                )
                Text(
                    text = when {
                        !isModuleConnected -> "Hubungkan kendaraan untuk mengubah pilihan ini."
                        !emergencyPinSet -> "Selain \"selalu\" butuh PIN Darurat, supaya Anda tidak terkunci di luar saat ponsel mati."
                        rollingOnly -> "Wajib dengan ponsel berlaku juga untuk remote biasa."
                        else -> "Sinyal remote biasa bisa disalin orang lain. Remote terenkripsi tidak."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RemoteAccessOption(
    title: String,
    description: String,
    selected: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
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
    moduleBootCount: Int? = null
) {
    val showTempWarning = capabilities.hasTempSensor && moduleTempHigh
    val lastAlarmLabel = if (capabilities.hasLastAlarmReason) {
        ModuleTelemetryParser.formatLastAlarmReason(lastAlarmReason)
    } else {
        null
    }
    val resetLabel = ModuleTelemetryParser.formatResetReason(moduleResetReason)
    val isWarningReset = ModuleTelemetryParser.isWarningResetReason(moduleResetReason)
    if (!showTempWarning && lastAlarmLabel == null && resetLabel == null) return

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showTempWarning) {
            val tempText = moduleTempC?.let {
                String.format(Locale.US, " (%.0f°C)", it)
            }.orEmpty()
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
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
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Peringatan Suhu Perangkat Tinggi$tempText — hanya peringatan, mesin & starter tetap normal.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        if (lastAlarmLabel != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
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
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Kejadian terakhir: $lastAlarmLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (resetLabel != null) {
            val bootSuffix = if (moduleBootCount != null && moduleBootCount > 0) " (Boot #$moduleBootCount)" else ""
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isWarningReset) {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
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
                        tint = if (isWarningReset) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Reset terakhir: $resetLabel$bootSuffix",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isWarningReset) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isWarningReset) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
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
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Terbaca $liveVoltLabel • Offset $offsetSummary",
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
                    color = MaterialTheme.colorScheme.primary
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

