package id.sarama.autora.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.sarama.autora.network.HapticHelper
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
    onStartScan: (String, Int) -> Unit,
    onStopScan: () -> Unit,
    onAutoScanAndSave: (String, Int) -> Unit,
    onDetectSetupApModule: () -> Unit = {},
    onProvisionModuleHotspot: (serial: String, ssid: String, password: String) -> Unit = { _, _, _ -> },
    onResetModuleWifiToSetupAp: () -> Unit = {},
    onClearHotspotProvisionMessage: () -> Unit = {},
    onConsumeOpenWifiProvisioning: () -> Unit = {},
    onToggleAutoReconnect: (Boolean) -> Unit = {},
    onToggleBackgroundDiscovery: (Boolean) -> Unit = {},
    onTriggerBackgroundScanNow: () -> Unit = {},
    onExecuteAction: (id.sarama.autora.data.MotorAction) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = isCockpitDarkTheme()
    val onlineTint = if (isDark) StatusOnline else StatusOnlineLight
    val dangerTint = if (isDark) StatusDanger else StatusDangerLight
    val currentIp = uiState.selectedMotor?.ipAddress ?: uiState.settings.activeIp
    val currentPort = uiState.selectedMotor?.port ?: uiState.settings.activePort

    var ipInput by remember(currentIp) { mutableStateOf(currentIp) }
    var portInput by remember(currentPort) { mutableStateOf(currentPort.toString()) }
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

    LaunchedEffect(uiState.scanState.autoSavedIp) {
        uiState.scanState.autoSavedIp?.let { saved ->
            ipInput = saved
        }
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

            item(key = "network_page_header") {
                SaramaPageHeader(
                    title = "Jaringan & Koneksi",
                    subtitle = if (isCar) {
                        "Hotspot HP, Bluetooth dekat, dan pemasangan perangkat Autora - Mobil."
                    } else {
                        "Hotspot HP, Bluetooth dekat, dan pemasangan perangkat Autora - Motor."
                    },
                    isCarMode = isCar,
                    isConnected = uiState.isModuleConnected
                )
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
                                text = "WiFi Autora (Hemat Daya)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Bluetooth aktif untuk pemakaian harian. Bangunkan WiFi selama 3 menit saat menyambung Hotspot HP atau memperbarui perangkat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onExecuteAction(id.sarama.autora.data.MotorAction.WIFI_ON) },
                                modifier = Modifier
                                    .weight(1.25f)
                                    .testTag("btn_bikora_pro_wifi_on")
                            ) {
                                Icon(
                                    painter = androidx.compose.ui.res.painterResource(
                                        id = id.sarama.autora.ui.icons.AutoraUtilityIcons.WifiOta
                                    ),
                                    contentDescription = "Bangunkan WiFi",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Bangunkan WiFi", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { onExecuteAction(id.sarama.autora.data.MotorAction.WIFI_OFF) },
                                modifier = Modifier
                                    .weight(0.75f)
                                    .testTag("btn_bikora_pro_wifi_off")
                            ) {
                                Text("Matikan WiFi", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                uiState.localNetwork.isHotspotActive -> "Hotspot HP aktif • Siap mencari"
                                uiState.localNetwork.isSetupApConnected -> "Mode Pengaturan Awal aktif • Siap memasangkan"
                                else -> "Nyalakan Hotspot HP atau Bluetooth untuk menyambungkan"
                            }
                            Text(
                                text = connectionHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                            shape = CircleShape
                        ) {
                            IconButton(
                                onClick = onRefreshNetwork,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_refresh_wifi_info")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Segarkan",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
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
                            uiState.isModuleConnected -> "Hotspot HP"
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

                    // Compact Action Bar (Hotspot & Quick Connect)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { openAndroidHotspotSettings(context) },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_open_hotspot_settings")
                        ) {
                            Icon(Icons.Filled.WifiTethering, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Buka Hotspot",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = onQuickReconnect,
                            enabled = !uiState.isQuickReconnecting,
                            colors = if (uiState.isModuleConnected) {
                                ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            } else {
                                ButtonDefaults.filledTonalButtonColors()
                            },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1.1f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_quick_reconnect")
                        ) {
                            if (uiState.isQuickReconnecting) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (uiState.isModuleConnected) "Sambung Ulang" else "Sambung Cepat",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item(key = "section_auto_scan_label") {
                SaramaSectionLabel(text = "Pencarian Perangkat Otomatis")
            }

            // MODE OTOMATIS (AUTO SCAN)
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
                            isScanning = uiState.scanState.isScanning,
                            accent = if (uiState.isModuleConnected && !uiState.scanState.isScanning) {
                                onlineTint
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Cari Perangkat di Hotspot HP",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (uiState.isModuleConnected && !uiState.scanState.isScanning) {
                                    "Perangkat $vehicleLower sudah terhubung dan aktif."
                                } else {
                                    "Otomatis menemukan perangkat $vehicleLower di Hotspot HP Anda dan langsung menyimpannya."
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
                    } else if (uiState.isModuleConnected) {
                        OutlinedButton(
                            onClick = {
                                val port = portInput.toIntOrNull()?.coerceIn(1, 65535) ?: 80
                                onAutoScanAndSave("", port)
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp)
                                .testTag("btn_auto_scan_and_save")
                        ) {
                            Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Pindai Ulang $vehicleLabel")
                        }
                    } else {
                        Button(
                            onClick = {
                                val port = portInput.toIntOrNull()?.coerceIn(1, 65535) ?: 80
                                onAutoScanAndSave("", port)
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_auto_scan_and_save")
                        ) {
                            Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Cari & Sambungkan $vehicleLabel")
                        }
                    }
                    if (!uiState.isModuleConnected && !uiState.scanState.isScanning) {
                        val hotspotReady = uiState.localNetwork.isHotspotActive || uiState.localNetwork.isWifiConnected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("card_network_setup_checklist"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SetupStepChip(
                                stepLabel = "1. Hotspot HP",
                                done = hotspotReady,
                                doneTint = onlineTint,
                                onClick = { openAndroidHotspotSettings(context) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chip_checklist_hotspot")
                            )
                            SetupStepChip(
                                stepLabel = "2. Modul Siap",
                                done = false,
                                doneTint = onlineTint,
                                modifier = Modifier.weight(1f)
                            )
                            SetupStepChip(
                                stepLabel = "3. Cari $vehicleLabel",
                                done = false,
                                doneTint = onlineTint,
                                onClick = {
                                    val port = portInput.toIntOrNull()?.coerceIn(1, 65535) ?: 80
                                    onAutoScanAndSave("", port)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chip_checklist_autoscan")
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
                            ipInput = host.ip
                            portInput = host.port.toString()
                            onSaveIpConfig(host.ip, host.port.toString())
                        }
                    )
                }
            }

            item(key = "network_auto_connect_card") {
                val settings = uiState.settings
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
                        text = "KONEKSI OTOMATIS",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    SettingsSwitchRow(
                        title = "Sambung Otomatis",
                        subtitle = "Menyambungkan $vehicleLower lewat Bluetooth atau Hotspot HP",
                        icon = Icons.Filled.Sync,
                        iconTint = infoTint,
                        checked = settings.autoReconnectEnabled,
                        testTag = "switch_auto_reconnect",
                        onCheckedChange = onToggleAutoReconnect
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingsSwitchRow(
                        title = "Tetap Tersambung di Latar Belakang",
                        subtitle = if (settings.backgroundDiscoveryEnabled && bgState.isRunning) {
                            bgState.statusText
                        } else {
                            "Menjaga sambungan ke $vehicleLower walau aplikasi ditutup"
                        },
                        icon = Icons.Filled.Radar,
                        iconTint = if (settings.backgroundDiscoveryEnabled) bgStatusColor else infoTint,
                        checked = settings.backgroundDiscoveryEnabled,
                        testTag = "switch_background_discovery",
                        onCheckedChange = onToggleBackgroundDiscovery
                    )
                    var batteryExempt by remember { mutableStateOf(BatteryExemption.isExempt(context)) }
                    LifecycleResumeEffect(context) {
                        batteryExempt = BatteryExemption.isExempt(context)
                        onPauseOrDispose { }
                    }
                    if (settings.backgroundDiscoveryEnabled && !batteryExempt) {
                        Text(
                            text = "Penghemat baterai HP masih bisa menutup Autora dan memutus sambungan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        TextButton(
                            onClick = { BatteryExemption.request(context) },
                            modifier = Modifier.testTag("btn_battery_exemption")
                        ) { Text("Izinkan tetap berjalan") }
                    }
                    AnimatedVisibility(visible = settings.backgroundDiscoveryEnabled) {
                        val endpointLabel = if (bgState.lastDiscoveredIp != null) {
                            "Perangkat Terdeteksi"
                        } else if (bgState.isRunning) {
                            "Pencarian Aktif"
                        } else {
                            "Menunggu koneksi..."
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("card_bg_discovery_status"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(bgStatusColor)
                                )
                                Text(
                                    text = endpointLabel,
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = bgStatusColor,
                                    maxLines = 2
                                )
                            }
                            TextButton(
                                onClick = {
                                    HapticHelper.vibrateTick(context, strong = false)
                                    onTriggerBackgroundScanNow()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_bg_discovery_scan_now")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Cari ulang perangkat sekarang",
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Cari",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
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

@Composable
private fun SetupStepChip(
    stepLabel: String,
    done: Boolean,
    doneTint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (onClick != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (done) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (done) doneTint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = stepLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (done) FontWeight.Bold else if (onClick != null) FontWeight.SemiBold else FontWeight.Medium,
            color = when {
                done -> doneTint
                onClick != null -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1
        )
    }
}
