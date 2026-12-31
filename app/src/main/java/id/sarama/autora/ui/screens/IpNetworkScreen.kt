package id.sarama.autora.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.sarama.autora.service.DiscoveryPhase
import id.sarama.autora.ui.components.SaramaDesignTokens
import id.sarama.autora.ui.components.SaramaPageHeader
import id.sarama.autora.ui.components.SaramaSectionLabel
import id.sarama.autora.ui.components.SaramaSurfaceCard
import id.sarama.autora.ui.components.openAndroidHotspotSettings
import id.sarama.autora.ui.components.openAndroidWifiSettings
import androidx.compose.ui.text.style.TextOverflow
import id.sarama.autora.ui.theme.JetBrainsMonoFamily
import id.sarama.autora.ui.theme.StatusDanger
import id.sarama.autora.ui.theme.StatusDangerLight
import id.sarama.autora.ui.theme.StatusInfo
import id.sarama.autora.ui.theme.StatusInfoLight
import id.sarama.autora.ui.theme.StatusOnline
import id.sarama.autora.ui.theme.StatusOnlineLight
import id.sarama.autora.ui.theme.isCockpitDarkTheme
import id.sarama.autora.viewmodel.WifiMotorUiState
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IpNetworkScreen(
    uiState: WifiMotorUiState,
    onSaveIpConfig: (String, String) -> Unit,
    onRefreshNetwork: () -> Unit,
    onQuickReconnect: () -> Unit,
    onStopScan: () -> Unit,
    onDetectSetupApModule: () -> Unit = {},
    onProvisionModuleHotspot: (serial: String, ssid: String, password: String) -> Unit = { _, _, _ -> },
    onResetModuleWifiToSetupAp: () -> Unit = {},
    onClearHotspotProvisionMessage: () -> Unit = {},
    onConsumeOpenWifiProvisioning: () -> Unit = {},
    onExecuteAction: (id.sarama.autora.data.MotorAction) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = isCockpitDarkTheme()
    val onlineTint = if (isDark) StatusOnline else StatusOnlineLight
    val dangerTint = if (isDark) StatusDanger else StatusDangerLight
    val currentIp = uiState.selectedMotor?.ipAddress ?: uiState.settings.activeIp
    var showProvisionDialog by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshNetwork()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        delay(140L)
        onRefreshNetwork()
    }

    LaunchedEffect(uiState.openWifiProvisioningPrompt) {
        if (uiState.openWifiProvisioningPrompt) {
            onConsumeOpenWifiProvisioning()
            onClearHotspotProvisionMessage()
            showProvisionDialog = true
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val isCar = uiState.isCarMode
            val vehicleLabel = SaramaDesignTokens.vehicleNoun(isCar)
            val vehicleLower = SaramaDesignTokens.vehicleNounLower(isCar)
            val infoTint = if (isDark) StatusInfo else StatusInfoLight
            val isSearching = uiState.scanState.isScanning || uiState.isQuickReconnecting

            item(key = "network_page_header") {
                SaramaPageHeader(
                    title = "Jaringan",
                    subtitle = if (isCar) {
                        "Hotspot ponsel, Bluetooth dekat, dan pemasangan perangkat Autora - Mobil."
                    } else {
                        "Hotspot ponsel, Bluetooth dekat, dan pemasangan perangkat Autora - Motor."
                    },
                    isCarMode = isCar,
                    isConnected = uiState.isModuleConnected
                )
            }

            val offlineMessage = (uiState.connectionState as? id.sarama.autora.viewmodel.ConnectionBannerState.Offline)
                ?.message
                .orEmpty()
            val isPhoneLockedBanner = !uiState.isModuleConnected && (
                offlineMessage.contains("Kunci Ponsel", ignoreCase = true) ||
                    offlineMessage.contains("ponsel terdaftar", ignoreCase = true)
                )
            if (isPhoneLockedBanner) {
                item(key = "phone_locked_help_card") {
                    SaramaSurfaceCard(
                        highlighted = true,
                        highlightAccent = dangerTint,
                        contentPadding = 14.dp,
                        contentSpacing = 8.dp
                    ) {
                        Text(
                            text = "Perangkat Terkunci ke Ponsel Terdaftar",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = dangerTint
                        )
                        Text(
                            text = "1. Ponsel Utama masih ada: buka Setelan → Keamanan → Kunci Ponsel di Ponsel Utama, pilih Ganti Ponsel Utama atau Tambah Ponsel Cadangan (60 detik), lalu ketuk Hubungkan Ulang di bawah.\n" +
                                "2. Ponsel Utama hilang: masukkan PIN Darurat di $vehicleLower untuk membuka jendela ganti ponsel 3 menit, lalu ketuk Hubungkan Ulang.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onQuickReconnect,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_phone_locked_reconnect")
                        ) {
                            Text("Hubungkan Ulang")
                        }
                    }
                }
            }

            // Kontrol WiFi On-Demand khusus profil Bikora Pro (Bluetooth harian + Hotspot HP saat butuh pembaruan)
            val isBikoraProDetected = !isCar && (
                uiState.isBleActive ||
                    uiState.resolvedConnectedOtaVariant == id.sarama.autora.network.FirmwareHardwareVariant.ESP32C3_MOTOR ||
                    uiState.moduleBatteryVolts != null
                )
            if (isBikoraProDetected) {
                item(key = "bikora_pro_wifi_on_demand") {
                    SaramaSurfaceCard(
                        highlighted = uiState.isBleActive && !uiState.isWebSocketConnected,
                        contentPadding = 14.dp,
                        contentSpacing = 10.dp
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Wi-Fi Autora (Hemat Daya)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Bluetooth aktif untuk pemakaian harian. Bangunkan Wi-Fi selama 3 menit saat menyambung Hotspot ponsel atau memperbarui perangkat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val wifiControlAvailable = uiState.isModuleConnected || uiState.isBleActive
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onExecuteAction(id.sarama.autora.data.MotorAction.WIFI_ON) },
                                enabled = wifiControlAvailable,
                                shape = id.sarama.autora.ui.components.SaramaDesignTokens.ControlShape,
                                modifier = Modifier
                                    .weight(1.25f)
                                    .then(if (wifiControlAvailable) Modifier else Modifier.alpha(0.56f))
                                    .testTag("btn_bikora_pro_wifi_on")
                            ) {
                                Icon(
                                    painter = androidx.compose.ui.res.painterResource(
                                        id = id.sarama.autora.ui.icons.AutoraUtilityIcons.WifiOta
                                    ),
                                    contentDescription = "Bangunkan Wi-Fi",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Bangunkan Wi-Fi", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { onExecuteAction(id.sarama.autora.data.MotorAction.WIFI_OFF) },
                                enabled = wifiControlAvailable,
                                shape = id.sarama.autora.ui.components.SaramaDesignTokens.ControlShape,
                                modifier = Modifier
                                    .weight(0.75f)
                                    .then(if (wifiControlAvailable) Modifier else Modifier.alpha(0.56f))
                                    .testTag("btn_bikora_pro_wifi_off")
                            ) {
                                Text("Matikan Wi-Fi", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Unified Telemetry Connection Card
            item(key = "network_header") {
                SaramaSurfaceCard(
                    highlighted = uiState.isModuleConnected,
                    highlightAccent = if (uiState.isModuleConnected) onlineTint else null,
                    contentPadding = 14.dp,
                    contentSpacing = 10.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val statusTint = if (uiState.isModuleConnected) onlineTint else dangerTint
                        Surface(
                            color = statusTint.copy(alpha = 0.16f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = if (uiState.isModuleConnected) "TERHUBUNG" else "TERPUTUS",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = statusTint,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Koneksi $vehicleLabel",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val connectionHint = when {
                                uiState.isModuleConnected && uiState.isBleActive -> "Bluetooth dekat aktif • $vehicleLabel siap dikendalikan"
                                uiState.isModuleConnected && uiState.isWebSocketConnected -> "Koneksi langsung aktif • Siap dikendalikan"
                                uiState.isModuleConnected -> "$vehicleLabel siap dikendalikan"
                                uiState.localNetwork.isHotspotActive -> "Hotspot ponsel aktif • Siap mencari"
                                uiState.localNetwork.isSetupApConnected -> "Mode Setelan Awal aktif • Siap memasangkan"
                                else -> "Nyalakan Hotspot ponsel atau Bluetooth untuk menyambungkan"
                            }
                            Text(
                                text = connectionHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Status Jalur Koneksi & Kekuatan Sinyal
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val transportLabel = when {
                            uiState.isBleActive -> "Bluetooth Dekat"
                            uiState.isWebSocketConnected -> "Koneksi Langsung"
                            uiState.isModuleConnected -> "Hotspot Ponsel"
                            else -> "Siaga"
                        }
                        Surface(
                            color = infoTint.copy(alpha = 0.14f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = transportLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = infoTint,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                        val liveRssi = uiState.moduleRssi
                        if (liveRssi != null && uiState.isModuleConnected) {
                            val signalQualityLabel = when {
                                liveRssi >= -55 -> "Sinyal Sangat Kuat"
                                liveRssi >= -70 -> "Sinyal Baik"
                                liveRssi >= -82 -> "Sinyal Cukup"
                                else -> "Sinyal Lemah"
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = signalQualityLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { openAndroidHotspotSettings(context) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("btn_open_hotspot_settings")
                    ) {
                        Icon(Icons.Filled.WifiTethering, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Buka Setelan Hotspot Ponsel",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Satu tombol untuk semua jalur: alamat terakhir, Hotspot HP, lalu Bluetooth
            item(key = "auto_mode_panel") {
                SaramaSurfaceCard(
                    contentPadding = 16.dp,
                    contentSpacing = 12.dp,
                    modifier = Modifier.testTag("card_auto_detect_ip")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RadarPulseBadge(
                            isScanning = isSearching,
                            accent = if (uiState.isModuleConnected && !uiState.scanState.isScanning) {
                                onlineTint
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hubungkan $vehicleLabel",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (uiState.isModuleConnected && !uiState.scanState.isScanning) {
                                    "$vehicleLabel sudah terhubung. Hubungkan ulang bila mengganti Hotspot ponsel atau perangkat."
                                } else {
                                    "Mencari $vehicleLower lewat Hotspot ponsel dan Bluetooth, lalu langsung menyambungkannya."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (uiState.isModuleConnected && !uiState.scanState.isScanning) {
                                    onlineTint
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    if (uiState.scanState.isScanning) {
                        val progress = uiState.scanState.scannedCount.toFloat() /
                            uiState.scanState.totalCount.coerceAtLeast(1)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    val scanNote = uiState.scanState.statusNote
                    val showScanNote = scanNote != null &&
                        (!uiState.isModuleConnected || uiState.scanState.isScanning || uiState.scanState.autoSavedIp != null)
                    if (showScanNote) {
                        Text(
                            text = scanNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (uiState.scanState.autoSavedIp != null) {
                                onlineTint
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = if (uiState.scanState.autoSavedIp != null) FontWeight.SemiBold else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (uiState.scanState.isScanning) {
                        Button(
                            onClick = onStopScan,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_stop_scan")
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Hentikan Pencarian")
                        }
                    } else {
                        Button(
                            onClick = onQuickReconnect,
                            enabled = !uiState.isQuickReconnecting,
                            colors = if (uiState.isModuleConnected) {
                                ButtonDefaults.filledTonalButtonColors()
                            } else {
                                ButtonDefaults.buttonColors()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_quick_reconnect")
                        ) {
                            if (uiState.isQuickReconnecting) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                when {
                                    uiState.isQuickReconnecting -> "Menyambungkan..."
                                    uiState.isModuleConnected -> "Hubungkan Ulang"
                                    else -> "Cari & Hubungkan"
                                }
                            )
                        }
                    }
                }
            }

            if (uiState.scanState.discoveredHosts.isNotEmpty()) {
                item(key = "discovered_hosts_header") {
                    SaramaSectionLabel(
                        text = "Perangkat Ditemukan",
                        countBadge = "${uiState.scanState.discoveredHosts.size} unit"
                    )
                }
                items(uiState.scanState.discoveredHosts, key = { it.ip }) { host ->
                    DiscoveredHostRow(
                        host = host,
                        isSelected = host.ip == currentIp,
                        isCarMode = isCar,
                        onCopyIp = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Alamat Perangkat", host.ip))
                            Toast.makeText(context, "Alamat perangkat disalin", Toast.LENGTH_SHORT).show()
                        },
                        onUseHost = {
                            onSaveIpConfig(host.ip, host.port.toString())
                        }
                    )
                }
            }

            item(key = "network_auto_connect_card") {
                val bgState = uiState.backgroundDiscoveryState
                val bgStatusColor = when {
                    bgState.phase == DiscoveryPhase.CONNECTED -> onlineTint
                    bgState.isRunning -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                SaramaSurfaceCard(
                    contentPadding = 14.dp,
                    contentSpacing = 8.dp
                ) {
                    Text(
                        text = "SAMBUNGAN OTOMATIS",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().testTag("row_auto_connect"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SettingsIconBadge(
                            icon = SettingsIcons.autoConnect,
                            contentDescription = "Sambungan otomatis",
                            tint = bgStatusColor
                        )
                        Text(
                            text = "Selalu aktif. Autora menjaga sambungan ke $vehicleLower lewat Bluetooth atau Hotspot ponsel, juga saat aplikasi ditutup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    var batteryExempt by remember { mutableStateOf(BatteryExemption.isExempt(context)) }
                    LifecycleResumeEffect(context) {
                        batteryExempt = BatteryExemption.isExempt(context)
                        onPauseOrDispose { }
                    }
                    if (!batteryExempt) {
                        Text(
                            text = "Penghemat baterai ponsel masih bisa menutup Autora dan memutus sambungan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        TextButton(
                            onClick = { BatteryExemption.request(context) },
                            modifier = Modifier.testTag("btn_battery_exemption")
                        ) { Text("Izinkan tetap berjalan") }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("card_bg_discovery_status"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(bgStatusColor)
                        )
                        Text(
                            text = if (bgState.isRunning) bgState.statusText else "Menunggu kendaraan ditambahkan",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = bgStatusColor,
                            maxLines = 2
                        )
                    }
                }
            }

            item(key = "wifi_provisioning_entry") {
                WifiProvisioningEntryCard(
                    isModuleConnected = uiState.isModuleConnected,
                    isCarMode = isCar,
                    onOpenProvisionDialog = {
                        onClearHotspotProvisionMessage()
                        showProvisionDialog = true
                    }
                )
            }

            item(key = "network_bottom_spacer") { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showProvisionDialog) {
        val currentSerial = uiState.selectedMotor?.serialNumber?.takeIf { it.isNotBlank() }
            ?: uiState.settings.deviceSerial
        val isCarDialog = uiState.isCarMode
        val isModeAmanDialog = uiState.lockModeAman
        val isKontakOrEngineDialog = uiState.ignitionOn ||
            uiState.engineStartedInCycle ||
            uiState.isStarterPressed ||
            (isCarDialog && uiState.carAcOn)
        val canResetWifiFromApp = uiState.isModuleConnected &&
            (!uiState.isBleActive || uiState.isWebSocketConnected) &&
            !isModeAmanDialog &&
            !isKontakOrEngineDialog
        WifiProvisioningDialog(
            initialSerial = currentSerial,
            provisionState = uiState.hotspotProvisionState,
            isCarMode = isCarDialog,
            isModuleConnected = uiState.isModuleConnected,
            canResetWifiFromApp = canResetWifiFromApp,
            isModeAman = isModeAmanDialog,
            isKontakOrEngineOn = isKontakOrEngineDialog,
            isBleOnly = uiState.isBleActive && !uiState.isWebSocketConnected,
            onDismiss = {
                showProvisionDialog = false
                onClearHotspotProvisionMessage()
            },
            onOpenWifiSettings = { openAndroidWifiSettings(context) },
            onOpenHotspotSettings = { openAndroidHotspotSettings(context) },
            onDetectSetupAp = onDetectSetupApModule,
            onSubmitProvision = onProvisionModuleHotspot,
            onResetWifiToSetupAp = onResetModuleWifiToSetupAp
        )
    }
}

