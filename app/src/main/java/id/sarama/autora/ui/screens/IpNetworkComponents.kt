package id.sarama.autora.ui.screens

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import id.sarama.autora.network.DiscoveredHost
import id.sarama.autora.ui.components.LocalHasCustomBackground
import id.sarama.autora.ui.theme.StatusDanger
import id.sarama.autora.ui.theme.StatusDangerLight
import id.sarama.autora.ui.theme.StatusInfo
import id.sarama.autora.ui.theme.StatusInfoLight
import id.sarama.autora.ui.theme.StatusOnline
import id.sarama.autora.ui.theme.StatusOnlineLight
import id.sarama.autora.ui.theme.isCockpitDarkTheme
import id.sarama.autora.viewmodel.HotspotProvisionUiState

@Composable
internal fun DiscoveredHostRow(
    host: DiscoveredHost,
    isSelected: Boolean,
    isCarMode: Boolean = false,
    onCopyIp: () -> Unit,
    onUseHost: () -> Unit
) {
    val isDark = isCockpitDarkTheme()
    val hasCustomBg = LocalHasCustomBackground.current
    val vehicleLabel = if (isCarMode) "Perangkat Mobil" else "Perangkat Motor"
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = when {
            isSelected -> MaterialTheme.colorScheme.primaryContainer
            hasCustomBg && isDark -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.54f)
            hasCustomBg -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.68f)
            isDark -> MaterialTheme.colorScheme.surfaceContainer
            else -> MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = when {
                isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                hasCustomBg && isDark -> Color.White.copy(alpha = 0.22f)
                hasCustomBg -> Color.White.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.34f else 0.52f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = vehicleLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (host.isLastConnected) "Terakhir terhubung • Siap digunakan" else "Siap digunakan",
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        host.isLastConnected -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            IconButton(
                onClick = onCopyIp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_copy_host_${host.ip}")
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Salin alamat perangkat",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            FilledTonalButton(
                onClick = onUseHost,
                modifier = Modifier.testTag("btn_use_host_${host.ip}")
            ) {
                if (isSelected) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Aktif", maxLines = 1, softWrap = false)
                } else {
                    Text("Pakai", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
internal fun RadarPulseBadge(
    isScanning: Boolean,
    accent: Color
) {
    val isDark = isCockpitDarkTheme()
    val radarSecondary = if (isDark) StatusInfo else StatusInfoLight
    val sweepState: State<Float>?
    val pulseState: State<Float>?
    val colorState: State<Color>?
    if (isScanning) {
        val transition = rememberInfiniteTransition(label = "radar_scan")
        sweepState = transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "radar_sweep"
        )
        pulseState = transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "radar_pulse"
        )
        colorState = transition.animateColor(
            initialValue = accent,
            targetValue = radarSecondary,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "radar_color_shift"
        )
    } else {
        sweepState = null
        pulseState = null
        colorState = null
    }

    Box(
        modifier = Modifier
            .size(44.dp)
            .drawBehind {
                val activeColor = colorState?.value ?: accent
                drawRoundRect(
                    color = activeColor.copy(alpha = if (isScanning) 0.20f else 0.14f),
                    cornerRadius = CornerRadius(14.dp.toPx())
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(36.dp)) {
            val activeColor = colorState?.value ?: accent
            val radius = size.minDimension / 2f
            drawCircle(
                color = activeColor.copy(alpha = 0.24f),
                radius = radius * 0.92f,
                style = Stroke(width = 1.2.dp.toPx())
            )
            if (isScanning) {
                val pulseFraction = pulseState?.value ?: 0.35f
                val sweepAngle = sweepState?.value ?: 0f
                drawCircle(
                    color = activeColor.copy(alpha = (1f - pulseFraction) * 0.70f),
                    radius = radius * pulseFraction,
                    style = Stroke(width = 1.8.dp.toPx())
                )
                drawArc(
                    color = activeColor,
                    startAngle = sweepAngle,
                    sweepAngle = 95f,
                    useCenter = false,
                    topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                    size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
        RadarCenterIcon(
            colorState = colorState,
            fallbackColor = accent
        )
    }
}

@Composable
private fun RadarCenterIcon(
    colorState: State<Color>?,
    fallbackColor: Color
) {
    Icon(
        imageVector = Icons.Filled.Radar,
        contentDescription = "Pemindai jaringan otomatis",
        tint = colorState?.value ?: fallbackColor,
        modifier = Modifier.size(20.dp)
    )
}

@Composable
internal fun WifiProvisioningEntryCard(
    isModuleConnected: Boolean,
    isCarMode: Boolean = false,
    onOpenProvisionDialog: () -> Unit
) {
    val isDark = isCockpitDarkTheme()
    val hasCustomBg = LocalHasCustomBackground.current
    val vehicleLower = if (isCarMode) "mobil" else "motor"
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = when {
            hasCustomBg && isDark -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.54f)
            hasCustomBg -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.68f)
            isDark -> MaterialTheme.colorScheme.surfaceContainer
            else -> MaterialTheme.colorScheme.surfaceContainerLowest
        },
        tonalElevation = if (isDark && !hasCustomBg) 1.dp else 0.dp,
        shadowElevation = 0.dp,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = when {
                hasCustomBg && isDark -> Color.White.copy(alpha = 0.22f)
                hasCustomBg -> Color.White.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.34f else 0.52f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_wifi_provisioning_entry")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Router,
                        contentDescription = "Pasangkan Perangkat Baru",
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pasangkan Perangkat Baru / Ganti Ponsel",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isModuleConnected) {
                            "Perangkat sudah terhubung. Untuk ganti ponsel atau Hotspot, izinkan ponsel baru lewat Setelan → Keamanan → Kunci Ponsel (atau gunakan Atur Ulang Koneksi di bawah)."
                        } else {
                            "Untuk perangkat baru atau ganti ponsel: hubungkan perangkat $vehicleLower ke nama dan sandi Hotspot ponsel Anda. Bila Kunci Ponsel aktif, izinkan ponsel baru dari Ponsel Utama atau buka pakai PIN Darurat."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            FilledTonalButton(
                onClick = onOpenProvisionDialog,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_open_wifi_provisioning")
            ) {
                Icon(Icons.Filled.WifiTethering, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Pasangkan Perangkat / Ganti Ponsel")
            }
        }
    }
}

@Composable
internal fun WifiProvisioningDialog(
    initialSerial: String,
    provisionState: HotspotProvisionUiState,
    isCarMode: Boolean = false,
    isModuleConnected: Boolean = false,
    canResetWifiFromApp: Boolean = false,
    isModeAman: Boolean = false,
    isKontakOrEngineOn: Boolean = false,
    isBleOnly: Boolean = false,
    onDismiss: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onOpenHotspotSettings: () -> Unit,
    onDetectSetupAp: () -> Unit,
    onSubmitProvision: (serial: String, ssid: String, password: String) -> Unit,
    onResetWifiToSetupAp: () -> Unit = {}
) {
    val isDark = isCockpitDarkTheme()
    val vehicleLabel = if (isCarMode) "Mobil" else "Motor"
    val vehicleLower = if (isCarMode) "mobil" else "motor"
    val setupSsidLabel = if (isCarMode) "Car_Setup_XXXX" else "Autora_Setup_XXXX / Bikora_Setup_XXXX"
    val okTint = if (isDark) StatusOnline else StatusOnlineLight
    val errTint = if (isDark) StatusDanger else StatusDangerLight

    var serialInput by remember(initialSerial) { mutableStateOf(initialSerial) }
    var ssidInput by remember { mutableStateOf("") }
    var passInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val detectedFullSerial = provisionState.detectedApInfo?.deviceSerial.orEmpty().trim()
    LaunchedEffect(detectedFullSerial) {
        if (detectedFullSerial.length >= 6) {
            serialInput = detectedFullSerial
        }
    }

    val busy = provisionState.isCheckingSetupAp || provisionState.isSubmitting || provisionState.isResettingWifi

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Text(
                text = "Pasangkan Perangkat $vehicleLabel",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (provisionState.completedProvision) {
                    Surface(
                        color = okTint.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = okTint, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Hotspot Berhasil Disimpan!",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = okTint
                                )
                            }
                            Text(
                                text = provisionState.statusMessage
                                    ?: "Nyalakan Hotspot ponsel Anda sekarang, lalu ketuk Cari & Hubungkan $vehicleLabel untuk mulai mengendalikan $vehicleLower.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FilledTonalButton(
                                onClick = onOpenHotspotSettings,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_provision_open_hotspot")
                            ) {
                                Text("Nyalakan Hotspot Ponsel")
                            }
                        }
                    }
                } else {
                    Text(
                        text = "1. Hubungkan Wi-Fi ponsel ke \"$setupSsidLabel\" (sandi pada stiker perangkat), lalu ketuk Cek Perangkat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenWifiSettings,
                            enabled = !busy,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_provision_open_wifi")
                        ) {
                            Text("Buka Wi-Fi Ponsel", style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalButton(
                            onClick = onDetectSetupAp,
                            enabled = !busy,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1.1f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_detect_setup_ap")
                        ) {
                            if (provisionState.isCheckingSetupAp) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text("Cek Perangkat", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    provisionState.statusMessage?.let { msg ->
                        val tint = if (provisionState.isError) errTint else okTint
                        Surface(
                            color = tint.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("text_provision_status")
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelMedium,
                                color = tint,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Text(
                        text = "2. Periksa Kode Perangkat, lalu isi Hotspot ponsel (2,4 GHz • WPA2):",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = serialInput,
                        onValueChange = { raw ->
                            serialInput = raw.filter { it.isLetterOrDigit() }.uppercase().take(20)
                        },
                        label = { Text("Kode Perangkat (Serial)") },
                        placeholder = {
                            val hint = provisionState.detectedApInfo?.serialHint.orEmpty()
                            Text(if (hint.isNotBlank()) "Petunjuk: $hint" else "Ketuk Cek Perangkat atau isi 6-20 karakter")
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_provision_serial")
                    )

                    OutlinedTextField(
                        value = ssidInput,
                        onValueChange = { ssidInput = it.take(32) },
                        label = { Text("Nama Hotspot Ponsel") },
                        placeholder = { Text("Contoh: Hotspot_Saya") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_provision_ssid")
                    )

                    OutlinedTextField(
                        value = passInput,
                        onValueChange = { passInput = it.take(63) },
                        label = { Text("Sandi Hotspot Ponsel") },
                        placeholder = { Text("Min. 8 karakter (kosongkan jika tanpa sandi)") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { showPassword = !showPassword },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showPassword) "Sembunyikan sandi" else "Lihat sandi"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_provision_pass")
                    )

                    Button(
                        onClick = { onSubmitProvision(serialInput, ssidInput, passInput) },
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("btn_submit_wifi_provision")
                    ) {
                        if (provisionState.isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Menyimpan ke Perangkat...")
                        } else {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Simpan ke Perangkat $vehicleLabel")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    Text(
                        text = "Ganti Ponsel / Hotspot",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedButton(
                        onClick = {
                            if (isBleOnly) onResetWifiToSetupAp() else showResetConfirm = true
                        },
                        enabled = canResetWifiFromApp && !busy,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (canResetWifiFromApp && !busy) errTint.copy(alpha = 0.65f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        ),
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            contentColor = errTint,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (canResetWifiFromApp && !busy) 1f else 0.56f)
                            .minimumInteractiveComponentSize()
                            .testTag("btn_reset_wifi_to_setup_ap")
                    ) {
                        if (provisionState.isResettingWifi) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = errTint)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Mengatur Ulang...", maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (isBleOnly) "Bangunkan Wi-Fi Perangkat" else "Atur Ulang Koneksi",
                                maxLines = 1,
                                softWrap = false,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }
                    val resetRequirementHint = when {
                        !isModuleConnected -> "Untuk mengatur ulang langsung dari aplikasi, hubungkan $vehicleLower lewat Hotspot ponsel terlebih dahulu."
                        isBleOnly -> "Perangkat tersambung lewat Bluetooth. Ketuk tombol di atas untuk membangunkan Wi-Fi perangkat (aktifkan Hotspot ponsel terlebih dahulu)."
                        isModeAman -> "Buka Mode Normal terlebih dahulu agar tombol Atur Ulang aktif."
                        isKontakOrEngineOn -> "Matikan kontak dan mesin $vehicleLower terlebih dahulu agar tombol Atur Ulang aktif."
                        else -> "Menghapus Hotspot lama agar perangkat kembali memancarkan \"$setupSsidLabel\" (otomatis tutup 10 menit)."
                    }
                    Text(
                        text = resetRequirementHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (isCarMode) {
                            "Jika ponsel lama tidak tersedia, atur ulang lewat perangkat mobil saat Mode Normal & kontak mati."
                        } else {
                            "Tanpa ponsel lama: pastikan Mode Normal & kontak mati, tekan Tombol 4 Remote 3× cepat + tahan tombol ke-4 (±2,5 detik) hingga 4× bunyi pendek."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !busy,
                modifier = Modifier.testTag("btn_close_wifi_provision_dialog")
            ) {
                Text(if (provisionState.completedProvision) "Selesai" else "Tutup")
            }
        }
    )

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Atur Ulang Koneksi $vehicleLabel?") },
            text = {
                Text(
                    "Setelan Hotspot ponsel pada perangkat $vehicleLower akan dihapus dan perangkat akan masuk ke Mode Setelan Awal ($setupSsidLabel). Kode Perangkat dan Remote Fisik tetap tersimpan aman."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetWifiToSetupAp()
                    },
                    modifier = Modifier.testTag("btn_confirm_reset_wifi")
                ) {
                    Text("Ya, Atur Ulang")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Batal")
                }
            }
        )
    }
}
