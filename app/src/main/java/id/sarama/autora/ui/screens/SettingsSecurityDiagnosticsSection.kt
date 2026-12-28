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
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.network.ModuleTelemetryParser
import id.sarama.autora.viewmodel.FirmwareCapabilities
import java.util.Locale

private val SecuritySectionBtnShape = RoundedCornerShape(10.dp)

@Composable
internal fun EmergencyPinSettingsSection(
    isCar: Boolean,
    isModuleConnected: Boolean,
    emergencyPinSet: Boolean,
    onConfigurePin: () -> Unit,
    onDisablePin: () -> Unit
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isCar) "PIN Darurat Push Start" else "PIN Darurat Tombol Starter",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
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
                isCar && emergencyPinSet -> "PIN 4 digit tersimpan aman di modul. Jika HP habis baterai saat Mode Aman: injak rem + tahan Push Start 3 detik, lalu lepas rem & ketuk 4 digit PIN Anda."
                isCar -> "Belum aktif (aman bawaan pabrik). Atur PIN 4 digit (angka 1–5) agar tetap bisa membuka mobil secara darurat lewat Push Start jika HP mati."
                emergencyPinSet -> "PIN 4 digit tersimpan aman di modul. Jika HP mati, tahan tombol starter 4 detik saat Mode Aman & kontak OFF lalu ketuk 4 digit PIN Anda."
                else -> "Belum aktif (aman bawaan pabrik). Atur PIN 4 digit (angka 1–5) agar tetap bisa membuka motor secara darurat lewat tombol starter jika HP mati & remote tertinggal."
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

@Composable
internal fun RfNoPhoneSettingsSection(
    isCar: Boolean,
    isModuleConnected: Boolean,
    rfAllowNoPhone: Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    remainingMinutes: Int? = null,
    selectedHours: Int = 24,
    onSelectHours: (Int) -> Unit = {},
    onRequestAllowNoPhone: () -> Unit,
    onDisallowNoPhone: () -> Unit,
    emergencyPinSet: Boolean = true,
    onCreatePin: () -> Unit = {},
    basicRemoteEqual: Boolean = false
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    val rfModeSummary = if (rfAllowNoPhone) {
        if (remainingMinutes != null && remainingMinutes > 0) {
            "Tanpa HP, sisa ${formatRemainingMinutes(remainingMinutes)}"
        } else {
            "Tanpa HP"
        }
    } else {
        if (emergencyPinSet) "Wajib dengan HP" else "Wajib dengan HP, PIN Darurat belum dibuat"
    }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Akses Remote Fisik",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (rfAllowNoPhone) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ) {
                        Text(
                            text = if (rfAllowNoPhone) "Sementara" else "Paling Aman",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (rfAllowNoPhone) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "Saat ini: $rfModeSummary",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = if (expanded) "Tutup pengaturan Akses Remote Fisik $rfModeSummary" else "Buka pengaturan Akses Remote Fisik $rfModeSummary",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (rfAllowNoPhone) {
                        "Remote bisa membuka dan menyalakan kendaraan tanpa HP. Siapa pun yang memegang remote bisa membawanya. Sinyal remote biasa juga bisa disalin orang lain. Pilihan ini berakhir sendiri."
                    } else {
                        "Tombol Buka dan Start hanya bekerja saat HP Anda tersambung dan dekat kendaraan. Tombol Kunci dan Cari selalu bekerja. Bila HP mati, masukkan PIN Darurat; setelah itu remote bisa dipakai sampai kendaraan terkunci lagi."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (rfAllowNoPhone) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                if (!emergencyPinSet) {
                    Text(
                        text = if (basicRemoteEqual) {
                            "Buat PIN Darurat dulu. Tanpa PIN, semua remote bisa membuka dan menyalakan motor tanpa HP supaya Anda tidak terkunci di luar."
                        } else {
                            "Buat PIN Darurat dulu. Tanpa PIN, remote biasa tidak bisa membuka kendaraan saat HP mati, dan remote rolling code belum dibatasi supaya Anda tidak terkunci di luar."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    TextButton(
                        onClick = onCreatePin,
                        enabled = isModuleConnected,
                        modifier = Modifier.testTag("rf_no_phone_create_pin")
                    ) { Text("Buat PIN Darurat") }
                }
                if (remainingMinutes != null && !rfAllowNoPhone) {
                    LendingHoursRow(selectedHours = selectedHours, onSelect = onSelectHours)
                }
                val rfModeOptions = listOf(
                    false to "Wajib dengan HP",
                    true to "Tanpa HP"
                )
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rf_no_phone_selector")
                ) {
                    rfModeOptions.forEachIndexed { idx, (allowNoPhone, label) ->
                        SegmentedButton(
                            selected = rfAllowNoPhone == allowNoPhone,
                            enabled = isModuleConnected,
                            onClick = {
                                if (allowNoPhone && !rfAllowNoPhone) {
                                    onRequestAllowNoPhone()
                                } else if (!allowNoPhone && rfAllowNoPhone) {
                                    onDisallowNoPhone()
                                }
                            },
                            modifier = Modifier.testTag(
                                if (allowNoPhone) "rf_no_phone_opt_on" else "rf_no_phone_opt_off"
                            ),
                            shape = SegmentedButtonDefaults.itemShape(
                                index = idx,
                                count = rfModeOptions.size
                            ),
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
                if (!isModuleConnected) {
                    Text(
                        text = "Hubungkan kendaraan untuk mengubah pilihan ini.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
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
                        text = "Peringatan Suhu Modul Tinggi$tempText — hanya peringatan, mesin & starter tetap normal.",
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
                    text = "Sesuaikan offset jika pembacaan tegangan aki berbeda tipis dari avometer (-0.50 V s/d +0.50 V). Disimpan permanen di EEPROM modul ESP32-C3.",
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
                        text = "Hubungkan motor untuk menyimpan kalibrasi aki ke modul.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

