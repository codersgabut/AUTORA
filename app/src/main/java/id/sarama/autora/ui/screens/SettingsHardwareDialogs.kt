package id.sarama.autora.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import id.sarama.autora.network.HapticHelper
import id.sarama.autora.ui.theme.StatusDanger
import id.sarama.autora.ui.theme.StatusDangerLight
import id.sarama.autora.ui.theme.StatusOnline
import id.sarama.autora.ui.theme.StatusOnlineLight
import id.sarama.autora.ui.theme.isCockpitDarkTheme
import androidx.compose.runtime.mutableIntStateOf
import id.sarama.autora.data.AppSettings
import id.sarama.autora.viewmodel.StarterCalibrationUiState
import kotlin.math.roundToInt

private data class StarterBrandPreset(
    val id: String,
    val label: String,
    val caption: String,
    val crankMs: Int,
    val pumpDelayMs: Int
)

private val StarterBrandPresets = listOf(
    StarterBrandPreset(
        id = "yamaha_smg",
        label = "Yamaha SMG",
        caption = "0,5 detik • Pompa 3,5 detik",
        crankMs = 500,
        pumpDelayMs = 3500
    ),
    StarterBrandPreset(
        id = "honda_acg",
        label = "Honda ACG",
        caption = "0,7 detik • Pompa 2,5 detik",
        crankMs = 700,
        pumpDelayMs = 2500
    ),
    StarterBrandPreset(
        id = "yamaha",
        label = "Injeksi Umum",
        caption = "1,0 detik • Pompa 2,5 detik",
        crankMs = 1000,
        pumpDelayMs = 2500
    ),
    StarterBrandPreset(
        id = "karbu",
        label = "Karburator",
        caption = "1,3 detik • Tanpa Jeda",
        crankMs = 1300,
        pumpDelayMs = 0
    )
)

private val CarStarterPresets = listOf(
    StarterBrandPreset(
        id = "car_efi_fast",
        label = "Mobil Injeksi",
        caption = "1,0 detik • Pompa 2,5 detik",
        crankMs = 1000,
        pumpDelayMs = 2500
    ),
    StarterBrandPreset(
        id = "car_mpv_suv",
        label = "MPV / SUV",
        caption = "1,2 detik • Pompa 3,0 detik",
        crankMs = 1200,
        pumpDelayMs = 3000
    ),
    StarterBrandPreset(
        id = "car_diesel",
        label = "Diesel / Glow",
        caption = "1,5 detik • Pompa 4,0 detik",
        crankMs = 1500,
        pumpDelayMs = 4000
    ),
    StarterBrandPreset(
        id = "car_direct",
        label = "Starter Langsung",
        caption = "1,2 detik • Tanpa Jeda",
        crankMs = 1200,
        pumpDelayMs = 0
    )
)

internal fun formatSecondsShort(ms: Int): String {
    val tenths = (ms / 100f).roundToInt()
    return "${tenths / 10},${tenths % 10} detik"
}

@Composable
internal fun StarterCalibrationDialog(
    isModuleConnected: Boolean,
    initialCrankMs: Int,
    initialPumpDelayMs: Int,
    calibrationState: StarterCalibrationUiState,
    isCarMode: Boolean = false,
    onSave: (crankMs: Int, pumpDelayMs: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = isCockpitDarkTheme()
    val onlineTint = if (isDark) StatusOnline else StatusOnlineLight
    val dangerTint = if (isDark) StatusDanger else StatusDangerLight
    val vehicleLabel = if (isCarMode) "Mobil" else "Motor"
    val activePresets = if (isCarMode) CarStarterPresets else StarterBrandPresets

    var crankMs by remember(initialCrankMs) {
        mutableIntStateOf(
            ((initialCrankMs.coerceIn(AppSettings.MIN_STARTER_CRANK_MS, AppSettings.MAX_STARTER_CRANK_MS) + 50) / 100) * 100
        )
    }
    var pumpDelayMs by remember(initialPumpDelayMs) {
        mutableIntStateOf(
            ((initialPumpDelayMs.coerceIn(AppSettings.MIN_FUEL_PUMP_DELAY_MS, AppSettings.MAX_FUEL_PUMP_DELAY_MS) + 250) / 500) * 500
        )
    }

    AlertDialog(
        onDismissRequest = {
            if (!calibrationState.isSaving) onDismiss()
        },
        properties = DialogProperties(
            dismissOnBackPress = !calibrationState.isSaving,
            dismissOnClickOutside = !calibrationState.isSaving
        ),
        icon = {
            Icon(
                imageVector = Icons.Filled.Tune,
                contentDescription = "Setelan Starter & Pompa Bensin",
                tint = if (calibrationState.savedSuccess) onlineTint else MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Setelan Starter & Pompa") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        width = 1.dp,
                        color = (if (isModuleConnected) onlineTint else dangerTint).copy(alpha = 0.30f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isModuleConnected) {
                            "• $vehicleLabel Terhubung — siap menyimpan setelan ke perangkat"
                        } else {
                            "• Belum Terhubung — hubungkan Bluetooth atau Hotspot ponsel terlebih dahulu"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isModuleConnected) onlineTint else dangerTint,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }

                // Quick vehicle presets (modern 2x2 card grid)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Pilih Cepat Sesuai Jenis $vehicleLabel",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    activePresets.chunked(2).forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowPresets.forEach { preset ->
                                val isSelected = crankMs == preset.crankMs && pumpDelayMs == preset.pumpDelayMs
                                val cardShape = RoundedCornerShape(14.dp)
                                Surface(
                                    shape = cardShape,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.35f else 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(cardShape)
                                        .clickable(enabled = !calibrationState.isSaving) {
                                            HapticHelper.vibrateTick(context, strong = false)
                                            crankMs = preset.crankMs
                                            pumpDelayMs = preset.pumpDelayMs
                                        }
                                        .testTag("btn_preset_${preset.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = preset.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Filled.CheckCircle,
                                                    contentDescription = "Terpilih",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = preset.caption,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.90f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Slider 1: Durasi Starter (0.4 - 2.5 dtk, step 0.1 dtk)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Lama Tekan Starter",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = formatSecondsShort(crankMs),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = { crankMs = (crankMs - 100).coerceAtLeast(AppSettings.MIN_STARTER_CRANK_MS) },
                            enabled = !calibrationState.isSaving && crankMs > AppSettings.MIN_STARTER_CRANK_MS,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("btn_starter_crank_minus")
                        ) {
                            Text("−", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = crankMs.toFloat(),
                            onValueChange = { raw ->
                                val snapped = ((raw / 100f).roundToInt() * 100)
                                    .coerceIn(AppSettings.MIN_STARTER_CRANK_MS, AppSettings.MAX_STARTER_CRANK_MS)
                                if (snapped != crankMs) {
                                    crankMs = snapped
                                }
                            },
                            valueRange = AppSettings.MIN_STARTER_CRANK_MS.toFloat()..AppSettings.MAX_STARTER_CRANK_MS.toFloat(),
                            steps = 20,
                            enabled = !calibrationState.isSaving,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("slider_starter_crank_ms")
                        )
                        FilledTonalIconButton(
                            onClick = { crankMs = (crankMs + 100).coerceAtMost(AppSettings.MAX_STARTER_CRANK_MS) },
                            enabled = !calibrationState.isSaving && crankMs < AppSettings.MAX_STARTER_CRANK_MS,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("btn_starter_crank_plus")
                        ) {
                            Text("+", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        text = "Atur lama starter otomatis saat menghidupkan mesin lewat Aplikasi, Widget, atau Remote Fisik.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Slider 2: Jeda Pompa Bensin (0.0 - 4.0 dtk, step 0.5 dtk)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Jeda Pompa Bensin",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (pumpDelayMs == 0) {
                                    if (isCarMode) "Tanpa Jeda (Langsung)" else "Langsung (Karburator)"
                                } else {
                                    formatSecondsShort(pumpDelayMs)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = { pumpDelayMs = (pumpDelayMs - 500).coerceAtLeast(AppSettings.MIN_FUEL_PUMP_DELAY_MS) },
                            enabled = !calibrationState.isSaving && pumpDelayMs > AppSettings.MIN_FUEL_PUMP_DELAY_MS,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("btn_fuel_pump_minus")
                        ) {
                            Text("−", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = pumpDelayMs.toFloat(),
                            onValueChange = { raw ->
                                val snapped = ((raw / 500f).roundToInt() * 500)
                                    .coerceIn(AppSettings.MIN_FUEL_PUMP_DELAY_MS, AppSettings.MAX_FUEL_PUMP_DELAY_MS)
                                if (snapped != pumpDelayMs) {
                                    pumpDelayMs = snapped
                                }
                            },
                            valueRange = AppSettings.MIN_FUEL_PUMP_DELAY_MS.toFloat()..AppSettings.MAX_FUEL_PUMP_DELAY_MS.toFloat(),
                            steps = 7,
                            enabled = !calibrationState.isSaving,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("slider_fuel_pump_delay_ms")
                        )
                        FilledTonalIconButton(
                            onClick = { pumpDelayMs = (pumpDelayMs + 500).coerceAtMost(AppSettings.MAX_FUEL_PUMP_DELAY_MS) },
                            enabled = !calibrationState.isSaving && pumpDelayMs < AppSettings.MAX_FUEL_PUMP_DELAY_MS,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("btn_fuel_pump_plus")
                        ) {
                            Text("+", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        text = if (isCarMode) {
                            "Geser ke 0 detik agar mobil langsung starter tanpa jeda pompa bahan bakar."
                        } else {
                            "Geser ke 0 detik untuk motor karburator agar langsung starter tanpa jeda."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (calibrationState.isSaving) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                if (!calibrationState.statusMessage.isNullOrBlank()) {
                    Text(
                        text = calibrationState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = when {
                            calibrationState.isError -> dangerTint
                            calibrationState.savedSuccess -> onlineTint
                            else -> MaterialTheme.colorScheme.primary
                        }
                    )
                }

                Text(
                    text = if (isCarMode) {
                        "Setelan ini berlaku sama untuk Aplikasi, Widget, dan Remote Fisik mobil Anda."
                    } else {
                        "Tombol starter di stang menyesuaikan otomatis dengan motor Anda. Setelan ini berlaku sama untuk Aplikasi, Widget, dan Remote Fisik."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    HapticHelper.vibrateTick(context, strong = true)
                    onSave(crankMs, pumpDelayMs)
                },
                enabled = isModuleConnected && !calibrationState.isSaving,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_save_starter_calibration")
            ) {
                Text(if (calibrationState.isSaving) "Menyimpan..." else "Simpan Setelan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !calibrationState.isSaving,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_close_starter_calibration")
            ) {
                Text("Tutup")
            }
        }
    )
}
