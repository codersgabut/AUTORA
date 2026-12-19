package com.sarama.autora.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Shield
import android.widget.Toast
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.sarama.autora.data.AccentTheme
import com.sarama.autora.data.AppLockMethod
import com.sarama.autora.data.AppThemeMode
import com.sarama.autora.data.AutoLockDelay
import com.sarama.autora.data.NavMenuPosition
import com.sarama.autora.data.rememberMotorPhotoBitmap
import com.sarama.autora.network.BiometricAuthHelper
import com.sarama.autora.network.BiometricAvailability
import com.sarama.autora.network.BiometricPromptMode
import com.sarama.autora.network.HapticHelper
import com.sarama.autora.network.NetworkValidator
import com.sarama.autora.ui.components.PatternGridIcon
import com.sarama.autora.ui.components.SaramaPageHeader
import com.sarama.autora.ui.theme.StatusInfo
import com.sarama.autora.ui.theme.StatusInfoLight
import com.sarama.autora.ui.theme.StatusOnline
import com.sarama.autora.ui.theme.StatusOnlineLight
import com.sarama.autora.ui.theme.StatusWarning
import com.sarama.autora.ui.theme.StatusWarningLight
import com.sarama.autora.ui.theme.isCockpitDarkTheme
import com.sarama.autora.viewmodel.WifiMotorUiState

private val SettingsBtnShape = RoundedCornerShape(14.dp)
private val SettingsPreviewBoxShape = RoundedCornerShape(12.dp)

private enum class SettingsCategory(val label: String) {
    CONNECTION("Perangkat"),
    SECURITY("Keamanan"),
    APPEARANCE("Tampilan")
}

private enum class ProtectedSettingsAction(
    val featureName: String,
    val promptSubtitle: String,
    val actionButtonLabel: String
) {
    RF_PAIRING(
        featureName = "Pendaftaran Remote Fisik",
        promptSubtitle = "Konfirmasi pemilik sebelum mengubah data remote fisik",
        actionButtonLabel = "Lanjutkan"
    ),
    STARTER_CALIBRATION(
        featureName = "Setelan Starter & Pompa",
        promptSubtitle = "Konfirmasi pemilik sebelum mengubah durasi starter & jeda pompa",
        actionButtonLabel = "Verifikasi & Buka"
    ),
    OTA_UPDATE(
        featureName = "Pembaruan Perangkat",
        promptSubtitle = "Konfirmasi pemilik sebelum memperbarui sistem perangkat kendaraan",
        actionButtonLabel = "Lanjutkan"
    ),
    DISABLE_APP_PIN_LOCK(
        featureName = "Kunci Aplikasi",
        promptSubtitle = "Konfirmasi pemilik sebelum menonaktifkan kunci saat aplikasi dibuka",
        actionButtonLabel = "Verifikasi & Nonaktifkan"
    ),
    DISABLE_DEVICE_AUTH(
        featureName = "Keamanan Bawaan HP",
        promptSubtitle = "Konfirmasi pemilik sebelum menonaktifkan buka kunci via keamanan HP",
        actionButtonLabel = "Verifikasi & Nonaktifkan"
    ),
    EMERGENCY_PIN_CONFIG(
        featureName = "PIN Darurat Starter",
        promptSubtitle = "Konfirmasi pemilik sebelum mengatur atau mengubah PIN darurat starter",
        actionButtonLabel = "Lanjutkan"
    ),
    EMERGENCY_PIN_DISABLE(
        featureName = "Nonaktifkan PIN Darurat",
        promptSubtitle = "Konfirmasi pemilik sebelum menonaktifkan PIN darurat starter",
        actionButtonLabel = "Verifikasi & Nonaktifkan"
    ),
    DISABLE_VIBRATION_SENSOR(
        featureName = "Nonaktifkan Sensor Getar",
        promptSubtitle = "Konfirmasi pemilik sebelum mematikan sensor getar mobil",
        actionButtonLabel = "Verifikasi & Matikan"
    ),
    CHANGE_AUTO_LOCK_DELAY(
        featureName = "Jeda Kunci Otomatis",
        promptSubtitle = "Konfirmasi pemilik sebelum memperpanjang jeda kunci otomatis aplikasi",
        actionButtonLabel = "Verifikasi & Ubah"
    ),
    OPEN_VIB_SENSITIVITY(
        featureName = "Sensitivitas Sensor Getar",
        promptSubtitle = "Konfirmasi pemilik sebelum membuka & mengubah sensitivitas sensor getar",
        actionButtonLabel = "Verifikasi & Buka"
    ),
    OPEN_ANTI_BEGAL(
        featureName = "Pengaturan Anti-Begal",
        promptSubtitle = "Konfirmasi pemilik sebelum membuka & mengubah pengaturan Anti-Begal",
        actionButtonLabel = "Verifikasi & Buka"
    ),
    ALLOW_RF_WITHOUT_PHONE(
        featureName = "Izinkan Remote Tanpa HP",
        promptSubtitle = "Konfirmasi pemilik sebelum mengizinkan remote fisik membuka & menyalakan kendaraan tanpa HP terhubung",
        actionButtonLabel = "Verifikasi & Izinkan"
    ),
    DISABLE_SAFE_HOLD(
        featureName = "Pengaman Tahan Tombol",
        promptSubtitle = "Konfirmasi pemilik sebelum mematikan pengaman tahan tombol",
        actionButtonLabel = "Verifikasi & Matikan"
    ),
    DISABLE_WALK_AWAY_ALERT(
        featureName = "Peringatan Anti-Lupa",
        promptSubtitle = "Konfirmasi pemilik sebelum mematikan peringatan anti-lupa",
        actionButtonLabel = "Verifikasi & Matikan"
    ),
    DISABLE_ALARM_NOTIFICATION(
        featureName = "Peringatan Mode Aman",
        promptSubtitle = "Konfirmasi pemilik sebelum mematikan peringatan Mode Aman",
        actionButtonLabel = "Verifikasi & Matikan"
    ),
    CLEAR_SECURITY_LOG(
        featureName = "Bersihkan Riwayat Keamanan",
        promptSubtitle = "Konfirmasi pemilik sebelum menghapus seluruh riwayat keamanan",
        actionButtonLabel = "Verifikasi & Hapus"
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHubScreen(
    uiState: WifiMotorUiState,
    onToggleAutoReconnect: (Boolean) -> Unit,
    onRequestAddQuickTile: () -> Unit,
    onToggleRequirePin: (Boolean) -> Unit,
    onToggleBiometricUnlock: (Boolean) -> Unit,
    onToggleFingerprintUnlock: (Boolean) -> Unit = {},
    onToggleFingerprintMotorControl: (Boolean) -> Unit = {},
    onSelectAutoLockDelay: (AutoLockDelay) -> Unit = {},
    onSelectPreferredLockMethod: (AppLockMethod) -> Unit = {},
    onLockAppNow: () -> Unit = {},
    onToggleSafeHoldButtons: (Boolean) -> Unit,
    onToggleAlarmNotification: (Boolean) -> Unit,
    onToggleWalkAwayAlert: (Boolean) -> Unit,
    onToggleVibrationSensor: (Boolean) -> Unit = {},
    onSelectVibrationLevel: (Int) -> Unit = {},
    onSelectAntiBegalKeySec: (Int) -> Unit = {},
    onSelectRfAllowNoPhone: (Boolean) -> Unit = {},
    onSetEmergencyPin: (String) -> Unit = {},
    onDisableEmergencyPin: () -> Unit = {},
    onClearSecurityEventLog: () -> Unit = {},
    onToggleHaptic: (Boolean) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit = {},
    onSelectThemeMode: (AppThemeMode) -> Unit = { mode -> onToggleDarkTheme(mode == AppThemeMode.DARK) },
    onSelectNavMenuPosition: (NavMenuPosition) -> Unit = {},
    onSelectMenuLayoutStyle: (com.sarama.autora.data.MenuLayoutStyle) -> Unit = {},
    onOpenGuideScreen: () -> Unit = {},
    onSelectAccentTheme: (AccentTheme) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onPickCustomBackground: () -> Unit = {},
    onResetCustomBackground: () -> Unit = {},
    onBackgroundDimChange: (Float) -> Unit = {},
    onOpenPasswordScreen: () -> Unit,
    onOpenPatternScreen: () -> Unit = onOpenPasswordScreen,
    onOpenSerialScreen: () -> Unit,
    onStartOtaUpdate: (ByteArray, String) -> Unit = { _, _ -> },
    onResetOtaState: () -> Unit = {},
    onRefreshRfPairingState: (Boolean) -> Unit = {},
    onStartRfLearnSlot: (Int) -> Unit = {},
    onCancelRfLearn: () -> Unit = {},
    onClearRfRemoteCodes: () -> Unit = {},
    onSaveStarterCalibration: (Int, Int) -> Unit = { _, _ -> },
    onClearStarterCalibrationStatus: () -> Unit = {},
    onToggleBackgroundDiscovery: (Boolean) -> Unit = {},
    onTriggerBackgroundScanNow: () -> Unit = {},
    onSuppressNextBackgroundLock: () -> Unit = {},
    onVerifyOwnerPin: ((String, (Boolean) -> Unit) -> Unit)? = null,
    onVerifyOwnerPattern: ((String, (Boolean) -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDark = isCockpitDarkTheme()
    val settings = uiState.settings
    var bioCaps by remember { mutableStateOf(BiometricAuthHelper.getCapabilities(context)) }
    val biometricAvailability = bioCaps.availability
    var showOtaDialog by remember { mutableStateOf(false) }
    var pendingAuthAction by remember { mutableStateOf<ProtectedSettingsAction?>(null) }
    var pendingAutoLockDelay by remember { mutableStateOf<AutoLockDelay?>(null) }
    var showRfPairingDialog by remember { mutableStateOf(false) }
    var showStarterCalDialog by remember { mutableStateOf(false) }
    var showEmergencyPinDialog by remember { mutableStateOf(false) }
    var vibSensitivityExpanded by remember { mutableStateOf(false) }
    var antiBegalExpanded by remember { mutableStateOf(false) }
    var rfAllowNoPhoneExpanded by remember { mutableStateOf(false) }
    var themeModeExpanded by remember { mutableStateOf(false) }
    var navMenuPositionExpanded by remember { mutableStateOf(false) }
    var categoryHistoryRaw by rememberSaveable { mutableStateOf(SettingsCategory.CONNECTION.name) }
    val categoryHistory = remember(categoryHistoryRaw) {
        categoryHistoryRaw.split(',')
            .mapNotNull { name -> SettingsCategory.entries.firstOrNull { it.name == name } }
            .ifEmpty { listOf(SettingsCategory.CONNECTION) }
    }
    val selectedCategory = categoryHistory.last()

    fun selectSettingsCategory(category: SettingsCategory) {
        if (category == selectedCategory) return
        val next = if (category == SettingsCategory.CONNECTION) {
            listOf(SettingsCategory.CONNECTION)
        } else {
            categoryHistory.filterNot { it == category } + category
        }
        categoryHistoryRaw = next.joinToString(",") { it.name }
    }

    BackHandler(enabled = categoryHistory.size > 1) {
        val popped = categoryHistory.dropLast(1).ifEmpty { listOf(SettingsCategory.CONNECTION) }
        categoryHistoryRaw = popped.joinToString(",") { it.name }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                bioCaps = BiometricAuthHelper.getCapabilities(context)
            } else if (event == Lifecycle.Event.ON_STOP) {
                vibSensitivityExpanded = false
                antiBegalExpanded = false
                rfAllowNoPhoneExpanded = false
                themeModeExpanded = false
                navMenuPositionExpanded = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun openProtectedAction(action: ProtectedSettingsAction) {
        when (action) {
            ProtectedSettingsAction.RF_PAIRING -> showRfPairingDialog = true
            ProtectedSettingsAction.STARTER_CALIBRATION -> {
                onClearStarterCalibrationStatus()
                showStarterCalDialog = true
            }
            ProtectedSettingsAction.OTA_UPDATE -> {
                onResetOtaState()
                showOtaDialog = true
            }
            ProtectedSettingsAction.DISABLE_APP_PIN_LOCK -> {
                onToggleRequirePin(false)
            }
            ProtectedSettingsAction.DISABLE_DEVICE_AUTH -> {
                onToggleFingerprintUnlock(false)
            }
            ProtectedSettingsAction.EMERGENCY_PIN_CONFIG -> {
                showEmergencyPinDialog = true
            }
            ProtectedSettingsAction.EMERGENCY_PIN_DISABLE -> {
                onDisableEmergencyPin()
            }
            ProtectedSettingsAction.DISABLE_VIBRATION_SENSOR -> {
                vibSensitivityExpanded = false
                onToggleVibrationSensor(false)
            }
            ProtectedSettingsAction.CHANGE_AUTO_LOCK_DELAY -> {
                pendingAutoLockDelay?.let { onSelectAutoLockDelay(it) }
                pendingAutoLockDelay = null
            }
            ProtectedSettingsAction.OPEN_VIB_SENSITIVITY -> {
                vibSensitivityExpanded = true
            }
            ProtectedSettingsAction.OPEN_ANTI_BEGAL -> {
                antiBegalExpanded = true
            }
            ProtectedSettingsAction.ALLOW_RF_WITHOUT_PHONE -> {
                onSelectRfAllowNoPhone(true)
            }
            ProtectedSettingsAction.DISABLE_SAFE_HOLD -> {
                onToggleSafeHoldButtons(false)
            }
            ProtectedSettingsAction.DISABLE_WALK_AWAY_ALERT -> {
                onToggleWalkAwayAlert(false)
            }
            ProtectedSettingsAction.DISABLE_ALARM_NOTIFICATION -> {
                onToggleAlarmNotification(false)
            }
            ProtectedSettingsAction.CLEAR_SECURITY_LOG -> {
                onClearSecurityEventLog()
                Toast.makeText(context, "Riwayat keamanan dibersihkan", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun requestProtectedAccess(action: ProtectedSettingsAction) {
        BiometricAuthHelper.requestProtectedAccess(
            context = context,
            settings = settings,
            title = "Verifikasi ${action.featureName}",
            subtitle = action.promptSubtitle,
            requireFallbackWhenNoCredential = true,
            onAuthorized = { openProtectedAction(action) },
            onFallbackToAppLockDialog = { pendingAuthAction = action },
            onDeviceCredentialError = { msg ->
                if (msg.isNotBlank()) {
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    val connectionTint = if (isDark) StatusInfo else StatusInfoLight
    val onlineTint = if (isDark) StatusOnline else StatusOnlineLight
    val warningTint = if (isDark) StatusWarning else StatusWarningLight
    val securityTint = onlineTint
    val appearanceTint = MaterialTheme.colorScheme.primary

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
            val vehicleLower = if (isCar) "mobil" else "motor"

            item(key = "settings_header") {
                SaramaPageHeader(
                    title = "Setelan",
                    subtitle = if (isCar) {
                        "Perangkat Autora - Mobil, keamanan kunci, dan tampilan kokpit."
                    } else {
                        "Perangkat Autora - Motor, keamanan kunci, dan tampilan kokpit."
                    },
                    isCarMode = isCar,
                    isConnected = uiState.isModuleConnected
                )
            }

            if (settings.menuLayoutStyle.usesCompactFourTabs) {
                item(key = "settings_quick_status_banner") {
                    com.sarama.autora.ui.components.SettingsQuickStatusBanner(
                        isModuleConnected = uiState.isModuleConnected,
                        isSerialConfigured = settings.isSerialConfigured,
                        hasSecurityLock = settings.hasAnyAppLockCredential || settings.anyBiometricEnabled,
                        menuLayoutStyle = settings.menuLayoutStyle,
                        onOpenGuide = onOpenGuideScreen
                    )
                }
            }

            // Segmented Category Tabs (consistent with Jaringan screen, zero ambiguity vs multi-select filter chips)
            item(key = "settings_filter_chips") {
                val categories = SettingsCategory.entries
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    categories.forEachIndexed { index, category ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = categories.size),
                            selected = selectedCategory == category,
                            onClick = {
                                HapticHelper.vibrateTick(context, strong = false)
                                selectSettingsCategory(category)
                            },
                            icon = {},
                            modifier = Modifier.testTag("chip_settings_cat_${category.name.lowercase()}")
                        ) {
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selectedCategory == category) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            when (selectedCategory) {
                SettingsCategory.CONNECTION -> {
                    item(key = "cat_connection") {
                        GroupedSettingsPanel {
                            SettingsNavRow(
                                title = "Kode Perangkat",
                                subtitle = if (settings.hasValidSerial) {
                                    "Kode aktif: ${NetworkValidator.maskSerialNumber(settings.deviceSerial)}"
                                } else {
                                    "Masukkan kode unik perangkat $vehicleLower"
                                },
                                icon = Icons.Filled.Key,
                                iconTint = if (settings.isSerialConfigured) connectionTint else warningTint,
                                badgeText = if (settings.isSerialConfigured) "Aktif" else "Belum",
                                badgeColor = if (settings.isSerialConfigured) onlineTint else warningTint,
                                testTag = "tile_serial_settings",
                                onClick = onOpenSerialScreen
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            SettingsNavRow(
                                title = "Tombol Pintas Panel Notifikasi",
                                subtitle = if (isCar) {
                                    "Tambahkan pintasan kontrol mobil di panel cepat HP"
                                } else {
                                    "Tambahkan pintasan kontrol motor di panel cepat HP"
                                },
                                icon = Icons.Filled.DashboardCustomize,
                                iconTint = connectionTint,
                                testTag = "tile_add_quick_settings",
                                onClick = onRequestAddQuickTile
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            val pumpSummary = if (settings.fuelPumpDelayMs == 0) {
                                if (isCar) "Starter Langsung" else "Karburator (Langsung)"
                            } else {
                                "Jeda Pompa ${formatSecondsShort(settings.fuelPumpDelayMs)}"
                            }
                            SettingsNavRow(
                                title = "Setelan Starter & Pompa",
                                subtitle = "Durasi Starter ${formatSecondsShort(settings.starterCrankMs)} • $pumpSummary",
                                icon = Icons.Filled.Tune,
                                iconTint = if (uiState.isModuleConnected) onlineTint else connectionTint,
                                badgeText = if (uiState.isModuleConnected) "Siap" else "Terputus",
                                badgeColor = if (uiState.isModuleConnected) onlineTint else MaterialTheme.colorScheme.onSurfaceVariant,
                                testTag = "tile_starter_calibration",
                                onClick = {
                                    requestProtectedAccess(ProtectedSettingsAction.STARTER_CALIBRATION)
                                }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            SettingsNavRow(
                                title = "Daftarkan 4 Tombol Remote",
                                subtitle = if (uiState.isModuleConnected) {
                                    "Dilindungi verifikasi pemilik • Pastikan Mode Normal & Kontak mati"
                                } else {
                                    "Hubungkan $vehicleLower dulu • Dilindungi verifikasi pemilik"
                                },
                                icon = Icons.Filled.SettingsRemote,
                                iconTint = if (uiState.isModuleConnected) onlineTint else connectionTint,
                                badgeText = if (uiState.isModuleConnected) "Siap" else "Terputus",
                                badgeColor = if (uiState.isModuleConnected) onlineTint else MaterialTheme.colorScheme.onSurfaceVariant,
                                testTag = "tile_rf_remote_pairing",
                                onClick = { requestProtectedAccess(ProtectedSettingsAction.RF_PAIRING) }
                            )
                        }
                    }
                }

                SettingsCategory.SECURITY -> {
                    item(key = "cat_security_app_lock") {
                        var appLockPanelExpanded by remember(settings.requireAppPin) {
                            mutableStateOf(settings.requireAppPin && settings.hasAnyAppLockCredential)
                        }
                        val lockSwitchChecked = appLockPanelExpanded || (settings.requireAppPin && settings.hasAnyAppLockCredential)
                        val activeMethodsSummary = buildList {
                            if (settings.hasAppPin) add("PIN")
                            if (settings.hasAppPattern) add("Pola")
                            if (settings.fingerprintUnlockEnabled) add("Keamanan HP")
                        }.joinToString(" • ")

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "KUNCI APLIKASI",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            GroupedSettingsPanel {
                                SettingsSwitchRow(
                                    title = "Kunci Aplikasi",
                                    subtitle = when {
                                        settings.requireAppPin && activeMethodsSummary.isNotBlank() ->
                                            "Aktif: $activeMethodsSummary"
                                        appLockPanelExpanded ->
                                            "Pilih metode kunci di bawah (PIN, Pola, Sidik Jari, Wajah)"
                                        settings.hasAnyAppLockCredential ->
                                            "Nonaktif • geser untuk mengaktifkan kunci"
                                        else ->
                                            "Nonaktif • geser untuk memilih PIN, Pola, Sidik Jari, atau Wajah"
                                    },
                                    icon = Icons.Filled.Lock,
                                    iconTint = if (lockSwitchChecked) securityTint else connectionTint,
                                    checked = lockSwitchChecked,
                                    testTag = "switch_require_pin",
                                    onCheckedChange = { enabled ->
                                        when {
                                            enabled && !settings.hasAnyAppLockCredential -> {
                                                appLockPanelExpanded = true
                                            }
                                            !enabled && settings.requireAppPin -> {
                                                requestProtectedAccess(ProtectedSettingsAction.DISABLE_APP_PIN_LOCK)
                                            }
                                            !enabled -> {
                                                appLockPanelExpanded = false
                                                onToggleRequirePin(false)
                                            }
                                            else -> {
                                                appLockPanelExpanded = true
                                                onToggleRequirePin(true)
                                            }
                                        }
                                    }
                                )

                                AnimatedVisibility(visible = lockSwitchChecked) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp, bottom = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                                        // 2x2 Grid Ringkas: PIN | POLA | SIDIK JARI | WAJAH
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CompactLockMethodTile(
                                                title = "PIN",
                                                status = if (settings.hasAppPin) "Aktif" else "Atur",
                                                icon = Icons.Filled.Password,
                                                active = settings.hasAppPin,
                                                accent = securityTint,
                                                activeTint = onlineTint,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("tile_password_settings"),
                                                onClick = onOpenPasswordScreen
                                            )
                                            CompactLockMethodTile(
                                                title = "POLA",
                                                status = if (settings.hasAppPattern) "Aktif" else "Atur",
                                                icon = PatternGridIcon,
                                                active = settings.hasAppPattern,
                                                accent = securityTint,
                                                activeTint = onlineTint,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("tile_pattern_settings"),
                                                onClick = onOpenPatternScreen
                                            )
                                        }

                                        val deviceAuthActive = settings.fingerprintUnlockEnabled
                                        CompactLockMethodTile(
                                            title = "KEAMANAN BAWAAN HP",
                                            status = when {
                                                deviceAuthActive -> "Aktif (Sidik Jari / Wajah / Kunci HP)"
                                                biometricAvailability == BiometricAvailability.NOT_ENROLLED -> "Atur di Pengaturan HP"
                                                biometricAvailability == BiometricAvailability.UNAVAILABLE -> "Tidak Tersedia"
                                                else -> "Nonaktif"
                                            },
                                            icon = Icons.Filled.Fingerprint,
                                            active = deviceAuthActive,
                                            accent = securityTint,
                                            activeTint = onlineTint,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("switch_fingerprint_unlock"),
                                            onClick = {
                                                bioCaps = BiometricAuthHelper.getCapabilities(context)
                                                val next = !deviceAuthActive
                                                if (next && !bioCaps.canUseAnyBiometric) {
                                                    BiometricAuthHelper.openBiometricEnrollSettings(context)
                                                    return@CompactLockMethodTile
                                                }
                                                if (!next && settings.requireAppPin) {
                                                    requestProtectedAccess(ProtectedSettingsAction.DISABLE_DEVICE_AUTH)
                                                } else {
                                                    onToggleFingerprintUnlock(next)
                                                }
                                            }
                                        )

                                        // Jeda Kunci Otomatis (hanya tampil saat kredensial aktif)
                                        if (settings.hasAnyAppLockCredential) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Jeda Kunci Otomatis",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = settings.autoLockDelay.shortLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = securityTint
                                                )
                                            }
                                            val delayOptions = AutoLockDelay.entries
                                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                                delayOptions.forEachIndexed { idx, delayOption ->
                                                    SegmentedButton(
                                                        selected = settings.autoLockDelay == delayOption,
                                                        onClick = {
                                                            HapticHelper.vibrateTick(context, strong = false)
                                                            if (delayOption.delayMs > settings.autoLockDelay.delayMs &&
                                                                settings.requireAppPin &&
                                                                settings.hasAnyAppLockCredential
                                                            ) {
                                                                pendingAutoLockDelay = delayOption
                                                                requestProtectedAccess(ProtectedSettingsAction.CHANGE_AUTO_LOCK_DELAY)
                                                            } else {
                                                                onSelectAutoLockDelay(delayOption)
                                                            }
                                                        },
                                                        shape = SegmentedButtonDefaults.itemShape(
                                                            index = idx,
                                                            count = delayOptions.size
                                                        ),
                                                        icon = {},
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .testTag("btn_auto_lock_${delayOption.name.lowercase()}")
                                                    ) {
                                                        Text(
                                                            text = delayOption.shortLabel,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }

                                            // Aksi singkat: Uji Kunci
                                            FilledTonalButton(
                                                onClick = { onLockAppNow() },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("btn_test_lock_screen")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Lock,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Uji Kunci", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "cat_security_motor") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (isCar) "KEAMANAN MOBIL" else "KEAMANAN MOTOR",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            GroupedSettingsPanel {
                                val canUseFingerprintForMotor = BiometricAuthHelper.isStrongFingerprintAvailable(context)
                                SettingsSwitchRow(
                                    title = if (isCar) "Nyalakan Mobil via Sidik Jari" else "Nyalakan Motor via Sidik Jari",
                                    subtitle = when {
                                        canUseFingerprintForMotor ->
                                            "Hidupkan & matikan ${if (isCar) "mobil" else "motor"} lewat sidik jari; tombol pengapian disembunyikan saat mesin mati"
                                        settings.fingerprintMotorControlEnabled ->
                                            "Sensor sidik jari HP nonaktif — matikan saklar ini atau daftarkan ulang sidik jari di Pengaturan HP"
                                        else ->
                                            "Sensor sidik jari belum aktif di pengaturan keamanan HP Anda"
                                    },
                                    icon = Icons.Filled.Fingerprint,
                                    iconTint = securityTint,
                                    checked = settings.fingerprintMotorControlEnabled,
                                    testTag = "switch_fingerprint_motor_control",
                                    onCheckedChange = { enable ->
                                        if (enable) {
                                            if (!canUseFingerprintForMotor) {
                                                Toast.makeText(
                                                    context,
                                                    "Aktifkan sidik jari terlebih dahulu di pengaturan keamanan HP Anda.",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            } else {
                                                onToggleFingerprintMotorControl(true)
                                            }
                                        } else if (canUseFingerprintForMotor) {
                                            BiometricAuthHelper.authenticate(
                                                context = context,
                                                title = "Nonaktifkan Kontrol Sidik Jari",
                                                subtitle = "Tempelkan sidik jari pemilik untuk menonaktifkan fitur ini",
                                                mode = BiometricPromptMode.FINGERPRINT,
                                                negativeButtonText = "Batal",
                                                onNegativeButton = {},
                                                onSuccess = {
                                                    onToggleFingerprintMotorControl(false)
                                                },
                                                onError = { errMsg ->
                                                    if (errMsg.isNotBlank()) {
                                                        Toast.makeText(context, errMsg, Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            )
                                        } else {
                                            onToggleFingerprintMotorControl(false)
                                        }
                                    }
                                )
                                if (!isCar) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    SettingsSwitchRow(
                                        title = "Pengaman Tahan Tombol",
                                        subtitle = "Berlaku di Mode Stang: tahan 1 detik untuk mematikan Kontak agar tidak tertekan tidak sengaja",
                                        icon = Icons.Filled.Shield,
                                        iconTint = securityTint,
                                        checked = settings.safeHoldButtonsEnabled,
                                        testTag = "switch_safe_hold",
                                        onCheckedChange = { enabled ->
                                            if (!enabled && settings.safeHoldButtonsEnabled) {
                                                requestProtectedAccess(ProtectedSettingsAction.DISABLE_SAFE_HOLD)
                                            } else {
                                                onToggleSafeHoldButtons(enabled)
                                            }
                                        }
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                SettingsSwitchRow(
                                    title = "Peringatan Anti-Lupa",
                                    subtitle = "Pengingat & getar saat koneksi putus dan Kontak masih ON",
                                    icon = Icons.Filled.WarningAmber,
                                    iconTint = warningTint,
                                    checked = settings.walkAwayAlertEnabled,
                                    testTag = "switch_walk_away_alert",
                                    onCheckedChange = { enabled ->
                                        if (!enabled && settings.walkAwayAlertEnabled) {
                                            requestProtectedAccess(ProtectedSettingsAction.DISABLE_WALK_AWAY_ALERT)
                                        } else {
                                            onToggleWalkAwayAlert(enabled)
                                        }
                                    }
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                SettingsSwitchRow(
                                    title = "Peringatan Mode Aman",
                                    subtitle = "Sirene bawaan saat kontak dipaksa ON di Mode Aman",
                                    icon = Icons.Filled.NotificationsActive,
                                    iconTint = warningTint,
                                    checked = settings.alarmNotificationEnabled,
                                    testTag = "switch_alarm_notification",
                                    onCheckedChange = { enabled ->
                                        if (!enabled && settings.alarmNotificationEnabled) {
                                            requestProtectedAccess(ProtectedSettingsAction.DISABLE_ALARM_NOTIFICATION)
                                        } else {
                                            onToggleAlarmNotification(enabled)
                                        }
                                    }
                                )
                                if (isCar) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    SettingsSwitchRow(
                                        title = "Sensor Getar Mobil",
                                        subtitle = when {
                                            !uiState.isModuleConnected ->
                                                "Sambungkan ke perangkat mobil untuk mengubah pengaturan ini."
                                            settings.vibrationSensorEnabled ->
                                                "Aktif di Mode Aman — matikan sementara saat parkir di tempat ramai"
                                            else ->
                                                "Sensor getar dimatikan — alarm Mode Aman hanya aktif jika kunci dipaksa ON"
                                        },
                                        icon = Icons.Filled.Vibration,
                                        iconTint = when {
                                            !uiState.isModuleConnected -> MaterialTheme.colorScheme.onSurfaceVariant
                                            settings.vibrationSensorEnabled -> securityTint
                                            else -> warningTint
                                        },
                                        checked = settings.vibrationSensorEnabled,
                                        hardwareLocked = !uiState.isModuleConnected,
                                        testTag = "switch_vibration_sensor",
                                        onCheckedChange = { enabled ->
                                            if (!enabled && settings.vibrationSensorEnabled) {
                                                requestProtectedAccess(ProtectedSettingsAction.DISABLE_VIBRATION_SENSOR)
                                            } else {
                                                onToggleVibrationSensor(enabled)
                                            }
                                        }
                                    )
                                }
                                if (settings.vibrationSensorEnabled) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    val vibLevelName = when (uiState.vibrationSensitivityLevel) {
                                        1 -> "Rendah"
                                        3 -> "Tinggi"
                                        else -> "Normal"
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    if (vibSensitivityExpanded) {
                                                        vibSensitivityExpanded = false
                                                    } else {
                                                        requestProtectedAccess(ProtectedSettingsAction.OPEN_VIB_SENSITIVITY)
                                                    }
                                                }
                                                .padding(vertical = 4.dp)
                                                .testTag("vib_sensitivity_toggle"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = "Sensitivitas Sensor Getar",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = when (uiState.vibrationSensitivityLevel) {
                                                        1 -> "Saat ini: Rendah • Dilindungi verifikasi"
                                                        3 -> "Saat ini: Tinggi • Dilindungi verifikasi"
                                                        else -> "Saat ini: Normal • Dilindungi verifikasi"
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Icon(
                                                imageVector = if (vibSensitivityExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                                contentDescription = if (vibSensitivityExpanded) "Tutup pilihan sensitivitas $vibLevelName" else "Buka pilihan sensitivitas $vibLevelName",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        AnimatedVisibility(visible = vibSensitivityExpanded) {
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    text = when (uiState.vibrationSensitivityLevel) {
                                                        1 -> "Rendah (Parkir Ramai) — tahan getaran lalu lintas & knalpot"
                                                        3 -> "Tinggi (Parkir Sepi/Malam) — sangat peka terhadap sentuhan halus"
                                                        else -> "Normal (Standar Pabrik) — seimbang untuk parkir harian"
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                val vibOptions = listOf(1 to "Rendah", 2 to "Normal", 3 to "Tinggi")
                                                SingleChoiceSegmentedButtonRow(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("vib_sensitivity_selector")
                                                ) {
                                                    vibOptions.forEachIndexed { idx, (lv, label) ->
                                                        SegmentedButton(
                                                            selected = uiState.vibrationSensitivityLevel == lv,
                                                            enabled = uiState.isModuleConnected,
                                                            onClick = { onSelectVibrationLevel(lv) },
                                                            modifier = Modifier.testTag("vib_sensitivity_opt_$lv"),
                                                            shape = SegmentedButtonDefaults.itemShape(
                                                                index = idx,
                                                                count = vibOptions.size
                                                            ),
                                                            label = {
                                                                Text(
                                                                    text = label,
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    maxLines = 1
                                                                )
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                if (!isCar) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    val antiBegalSummary = when (uiState.antiBegalKeySec) {
                                        10 -> "10 dtk (Cepat)"
                                        15 -> "15 dtk (Ideal)"
                                        20 -> "20 dtk (Toleran)"
                                        else -> "Mati"
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    if (antiBegalExpanded) {
                                                        antiBegalExpanded = false
                                                    } else {
                                                        requestProtectedAccess(ProtectedSettingsAction.OPEN_ANTI_BEGAL)
                                                    }
                                                }
                                                .padding(vertical = 4.dp)
                                                .testTag("anti_begal_toggle"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = "Anti-Begal Kunci Fisik & Kunci Tertinggal",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "Saat ini: $antiBegalSummary • Dilindungi verifikasi",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Icon(
                                                imageVector = if (antiBegalExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                                contentDescription = if (antiBegalExpanded) "Tutup pengaturan Anti-Begal $antiBegalSummary" else "Buka pengaturan Anti-Begal $antiBegalSummary",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        AnimatedVisibility(visible = antiBegalExpanded) {
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    text = when (uiState.antiBegalKeySec) {
                                                        10 -> "10 Detik (Cepat — Disarankan): mesin otomatis mati, terkunci & bunyi alarm sebelum begal jauh (±50–100m). Peringatan bunyi mulai detik ke-6. Kunci tertinggal juga terkunci otomatis."
                                                        15 -> "15 Detik (Ideal): seimbang antara cepat hentikan begal & toleransi kedip sinyal, peringatan mulai detik ke-10. Kunci tertinggal juga terkunci otomatis."
                                                        20 -> "20 Detik (Toleran): beri waktu lebih lega untuk menepi jika baterai HP habis tiba-tiba, peringatan mulai detik ke-15. Kunci tertinggal juga terkunci otomatis."
                                                        else -> "Nonaktif: kunci fisik tetap menyala walau sinyal HP putus (standar pabrik, cocok saat motor dipinjam keluarga)."
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                val antiBegalOptions = listOf(
                                                    0 to "Mati",
                                                    10 to "10 dtk",
                                                    15 to "15 dtk",
                                                    20 to "20 dtk"
                                                )
                                                SingleChoiceSegmentedButtonRow(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("anti_begal_key_selector")
                                                ) {
                                                    antiBegalOptions.forEachIndexed { idx, (sec, label) ->
                                                        SegmentedButton(
                                                            selected = uiState.antiBegalKeySec == sec,
                                                            enabled = uiState.isModuleConnected,
                                                            onClick = { onSelectAntiBegalKeySec(sec) },
                                                            modifier = Modifier.testTag("anti_begal_key_opt_$sec"),
                                                            shape = SegmentedButtonDefaults.itemShape(
                                                                index = idx,
                                                                count = antiBegalOptions.size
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
                                                if (uiState.antiBegalKeySec > 0) {
                                                    Text(
                                                        text = "Tips: aktifkan Mode Bengkel saat motor diservis atau dipinjam keluarga agar mesin tidak mati.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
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
                                            color = if (uiState.emergencyPinSet) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHighest
                                            }
                                        ) {
                                            Text(
                                                text = if (uiState.emergencyPinSet) "Aktif" else "Belum diatur",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (uiState.emergencyPinSet) {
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
                                            isCar && uiState.emergencyPinSet -> "PIN 4 digit tersimpan aman di modul. Jika HP habis baterai saat Mode Aman: injak rem + tahan Push Start 3 detik, lalu lepas rem & ketuk 4 digit PIN Anda."
                                            isCar -> "Belum aktif (aman bawaan pabrik). Atur PIN 4 digit (angka 1–5) agar tetap bisa membuka mobil secara darurat lewat Push Start jika HP mati."
                                            uiState.emergencyPinSet -> "PIN 4 digit tersimpan aman di modul. Jika HP habis baterai & remote tidak dibawa, tahan tombol starter 4 detik saat Mode Aman & kontak OFF lalu ketuk 4 digit PIN Anda."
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
                                            onClick = {
                                                requestProtectedAccess(ProtectedSettingsAction.EMERGENCY_PIN_CONFIG)
                                            },
                                            enabled = uiState.isModuleConnected,
                                            shape = SettingsBtnShape,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("emerg_pin_configure_button")
                                        ) {
                                            Text(
                                                text = if (uiState.emergencyPinSet) "Ubah PIN" else "Atur PIN",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (uiState.emergencyPinSet) {
                                            OutlinedButton(
                                                onClick = {
                                                    requestProtectedAccess(ProtectedSettingsAction.EMERGENCY_PIN_DISABLE)
                                                },
                                                enabled = uiState.isModuleConnected,
                                                shape = SettingsBtnShape,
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
                                val lastAlarmLabel = com.sarama.autora.network.ModuleTelemetryParser.formatLastAlarmReason(uiState.lastAlarmReason)
                                if (uiState.moduleTempHigh || lastAlarmLabel != null) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (uiState.moduleTempHigh) {
                                            val tempText = uiState.moduleTempC?.let {
                                                String.format(java.util.Locale.US, " (%.0f°C)", it)
                                            }.orEmpty()
                                            Text(
                                                text = "Peringatan Suhu Modul Tinggi$tempText — hanya peringatan, mesin & starter tetap normal.",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                        if (lastAlarmLabel != null) {
                                            Text(
                                                text = "Kejadian terakhir: $lastAlarmLabel",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                val showRfNoPhoneOption = isCar ||
                                    uiState.resolvedConnectedOtaVariant != com.sarama.autora.network.FirmwareHardwareVariant.ESP8266_MOTOR
                                if (showRfNoPhoneOption) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    val rfModeSummary = if (uiState.rfAllowNoPhone) {
                                        "Boleh Tanpa HP"
                                    } else {
                                        "Wajib HP (Paling Aman)"
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { rfAllowNoPhoneExpanded = !rfAllowNoPhoneExpanded }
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
                                                        color = if (uiState.rfAllowNoPhone) {
                                                            MaterialTheme.colorScheme.errorContainer
                                                        } else {
                                                            MaterialTheme.colorScheme.primaryContainer
                                                        }
                                                    ) {
                                                        Text(
                                                            text = if (uiState.rfAllowNoPhone) "Sementara" else "Paling Aman",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (uiState.rfAllowNoPhone) {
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
                                                imageVector = if (rfAllowNoPhoneExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                                contentDescription = if (rfAllowNoPhoneExpanded) "Tutup pengaturan Akses Remote Fisik $rfModeSummary" else "Buka pengaturan Akses Remote Fisik $rfModeSummary",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        AnimatedVisibility(visible = rfAllowNoPhoneExpanded) {
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    text = if (uiState.rfAllowNoPhone) {
                                                        "Remote fisik bisa membuka kunci & menyalakan kendaraan walau HP tidak dibawa atau baterai habis. Perhatian: sinyal remote biasa berisiko disalin orang lain — gunakan sementara lalu kembalikan ke Wajib HP."
                                                    } else {
                                                        "Paling aman (bawaan pabrik): tombol Buka Kunci & Start pada remote fisik hanya bekerja saat HP Anda dekat kendaraan dan Bluetooth (BLE) tersambung (WiFi saja tidak dihitung). Tombol Kunci tetap selalu aktif."
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (uiState.rfAllowNoPhone) {
                                                        MaterialTheme.colorScheme.error
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                                if (!isCar) {
                                                    Text(
                                                        text = "Catatan: PIN Darurat tombol starter tetap aktif terpisah sebagai cadangan terakhir.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                val rfModeOptions = listOf(
                                                    false to "Wajib HP",
                                                    true to "Boleh Tanpa HP"
                                                )
                                                SingleChoiceSegmentedButtonRow(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("rf_no_phone_selector")
                                                ) {
                                                    rfModeOptions.forEachIndexed { idx, (allowNoPhone, label) ->
                                                        SegmentedButton(
                                                            selected = uiState.rfAllowNoPhone == allowNoPhone,
                                                            enabled = uiState.isModuleConnected,
                                                            onClick = {
                                                                if (allowNoPhone && !uiState.rfAllowNoPhone) {
                                                                    requestProtectedAccess(ProtectedSettingsAction.ALLOW_RF_WITHOUT_PHONE)
                                                                } else if (!allowNoPhone && uiState.rfAllowNoPhone) {
                                                                    onSelectRfAllowNoPhone(false)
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
                                                if (!uiState.isModuleConnected) {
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
                            }
                        }

                        // Riwayat Keamanan (20 Kejadian Terakhir)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "RIWAYAT KEAMANAN",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        GroupedSettingsPanel {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val logs = settings.securityEventLog
                                if (logs.isEmpty()) {
                                    Text(
                                        text = "Belum ada catatan kejadian keamanan.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    val timeFmt = remember {
                                        java.text.SimpleDateFormat("dd MMM HH:mm", java.util.Locale.forLanguageTag("id-ID"))
                                    }
                                    logs.take(10).forEachIndexed { idx, entry ->
                                        val sevColor = when (entry.severity) {
                                            "ALERT" -> MaterialTheme.colorScheme.error
                                            "WARN" -> warningTint
                                            else -> securityTint
                                        }
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = entry.vehicleLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = sevColor
                                                )
                                                Text(
                                                    text = timeFmt.format(java.util.Date(entry.timestampMs)),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = entry.title,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        if (idx < logs.take(10).lastIndex) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            requestProtectedAccess(ProtectedSettingsAction.CLEAR_SECURITY_LOG)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("btn_clear_security_log")
                                    ) {
                                        Text(
                                            text = "Bersihkan Riwayat",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsCategory.APPEARANCE -> {
                    item(key = "cat_appearance") {
                        val customBgBitmap by rememberMotorPhotoBitmap(
                            photoPath = settings.customBackgroundPath,
                            maxDimension = 256
                        )
                        val hasCustomBg = settings.customBackgroundPath.isNotBlank() && customBgBitmap != null

                        GroupedSettingsPanel {
                            // Latar Belakang Aplikasi (Galeri + Default Lokal)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    SettingsIconBadge(
                                        icon = Icons.Filled.Wallpaper,
                                        contentDescription = "Latar Belakang Aplikasi",
                                        tint = appearanceTint
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Latar Belakang Aplikasi",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (hasCustomBg) {
                                                "Foto galeri perangkat"
                                            } else if (uiState.isCarMode) {
                                                "Bawaan Autora - Mobil"
                                            } else {
                                                "Bawaan Autora - Motor"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(SettingsPreviewBoxShape)
                                    ) {
                                        if (hasCustomBg && customBgBitmap != null) {
                                            Image(
                                                bitmap = customBgBitmap!!,
                                                contentDescription = "Pratinjau latar belakang galeri",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.linearGradient(
                                                            listOf(
                                                                MaterialTheme.colorScheme.primaryContainer,
                                                                MaterialTheme.colorScheme.tertiaryContainer,
                                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                                            )
                                                        )
                                                    )
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = onPickCustomBackground,
                                        shape = SettingsBtnShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("btn_pick_custom_bg")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PhotoLibrary,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Pilih dari Galeri",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (settings.customBackgroundPath.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = onResetCustomBackground,
                                            shape = SettingsBtnShape,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("btn_reset_custom_bg")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.RestartAlt,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Bawaan",
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                // Kontras / Peredupan Latar Belakang (hanya muncul saat memakai foto galeri)
                                AnimatedVisibility(visible = hasCustomBg) {
                                    var dimDraft by remember(settings.backgroundDimLevel) {
                                        mutableFloatStateOf(settings.backgroundDimLevel)
                                    }
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Kontras Peredupan Latar",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${(dimDraft * 100f).roundToInt()}%",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Slider(
                                            value = dimDraft,
                                            onValueChange = { dimDraft = it },
                                            onValueChangeFinished = { onBackgroundDimChange(dimDraft) },
                                            valueRange = 0.15f..0.85f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = MaterialTheme.colorScheme.primary,
                                                activeTrackColor = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("slider_background_dim")
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            themeModeExpanded = !themeModeExpanded
                                        }
                                        .padding(vertical = 4.dp)
                                        .testTag("theme_mode_toggle"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    SettingsIconBadge(
                                        icon = if (isDark) Icons.Filled.DarkMode else Icons.Filled.BrightnessHigh,
                                        contentDescription = "Tema Tampilan",
                                        tint = appearanceTint
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Tema Tampilan",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Saat ini: ${settings.themeMode.label}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = if (themeModeExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                        contentDescription = if (themeModeExpanded) "Tutup pilihan tema ${settings.themeMode.label}" else "Buka pilihan tema ${settings.themeMode.label}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                AnimatedVisibility(visible = themeModeExpanded) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = settings.themeMode.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        SingleChoiceSegmentedButtonRow(
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            AppThemeMode.entries.forEachIndexed { index, mode ->
                                                SegmentedButton(
                                                    shape = SegmentedButtonDefaults.itemShape(
                                                        index = index,
                                                        count = AppThemeMode.entries.size
                                                    ),
                                                    selected = settings.themeMode == mode,
                                                    onClick = {
                                                        HapticHelper.vibrateTick(context, strong = false)
                                                        onSelectThemeMode(mode)
                                                    },
                                                    icon = {},
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("theme_mode_${mode.name.lowercase()}"),
                                                    label = {
                                                        Text(
                                                            text = mode.label,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            navMenuPositionExpanded = !navMenuPositionExpanded
                                        }
                                        .padding(vertical = 4.dp)
                                        .testTag("nav_pos_toggle"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    SettingsIconBadge(
                                        icon = Icons.Filled.DashboardCustomize,
                                        contentDescription = "Posisi Menu",
                                        tint = appearanceTint
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Posisi Menu",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Saat ini: ${settings.navMenuPosition.label}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = if (navMenuPositionExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                        contentDescription = if (navMenuPositionExpanded) "Tutup pilihan posisi menu ${settings.navMenuPosition.label}" else "Buka pilihan posisi menu ${settings.navMenuPosition.label}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                AnimatedVisibility(visible = navMenuPositionExpanded) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = settings.navMenuPosition.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        SingleChoiceSegmentedButtonRow(
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            NavMenuPosition.entries.forEachIndexed { index, position ->
                                                SegmentedButton(
                                                    shape = SegmentedButtonDefaults.itemShape(
                                                        index = index,
                                                        count = NavMenuPosition.entries.size
                                                    ),
                                                    selected = settings.navMenuPosition == position,
                                                    onClick = {
                                                        HapticHelper.vibrateTick(context, strong = false)
                                                        onSelectNavMenuPosition(position)
                                                    },
                                                    icon = {},
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("nav_pos_${position.name.lowercase()}"),
                                                    label = {
                                                        Text(
                                                            text = position.label,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            SettingsSwitchRow(
                                title = "Layar Tetap Menyala",
                                subtitle = if (isCar) {
                                    "Layar tidak redup saat ponsel terpasang di dasbor mobil"
                                } else {
                                    "Layar tidak redup saat ponsel terpasang di stang motor"
                                },
                                icon = Icons.Filled.BrightnessHigh,
                                iconTint = appearanceTint,
                                checked = settings.keepScreenOn,
                                testTag = "switch_keep_screen_on",
                                onCheckedChange = onToggleKeepScreenOn
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            SettingsSwitchRow(
                                title = "Getaran Sentuhan",
                                subtitle = if (isCar) {
                                    "Getar ringan singkat saat tombol ditekan (bunyi penanda tetap dari mobil)"
                                } else {
                                    "Getar ringan singkat saat tombol ditekan (bunyi penanda tetap dari motor)"
                                },
                                icon = Icons.Filled.Vibration,
                                iconTint = appearanceTint,
                                checked = settings.hapticEnabled,
                                testTag = "switch_haptic",
                                onCheckedChange = onToggleHaptic
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showOtaDialog) {
        OtaFirmwareDialog(
            isModuleConnected = uiState.isModuleConnected,
            ignitionOn = uiState.ignitionOn,
            lockModeAman = uiState.lockModeAman,
            activeIp = uiState.selectedMotor?.ipAddress ?: settings.activeIp,
            otaState = uiState.otaState,
            connectedVariant = uiState.resolvedConnectedOtaVariant,
            currentFirmwareVersion = uiState.espHandshakeConfig?.firmwareVersion,
            onStartOtaUpdate = onStartOtaUpdate,
            onSuppressNextBackgroundLock = onSuppressNextBackgroundLock,
            onDismiss = {
                if (!uiState.otaState.isUploading) {
                    onResetOtaState()
                    showOtaDialog = false
                }
            }
        )
    }

    pendingAuthAction?.let { action ->
        OwnerSecurityAuthGateDialog(
            featureName = action.featureName,
            actionButtonLabel = action.actionButtonLabel,
            expectedPin = settings.appPin,
            expectedPattern = settings.appPattern,
            biometricLockEnabled = settings.fingerprintUnlockEnabled,
            preferredLockMethod = settings.effectivePrimaryLockMethod,
            failedAttempts = uiState.lockFailedAttempts,
            lockoutUntilElapsedMs = uiState.lockoutUntilElapsedMs,
            onVerifyPin = onVerifyOwnerPin,
            onVerifyPattern = onVerifyOwnerPattern,
            onVerified = {
                pendingAuthAction = null
                openProtectedAction(action)
            },
            onOpenPinSettings = onOpenPasswordScreen,
            onDismiss = {
                pendingAuthAction = null
                pendingAutoLockDelay = null
            }
        )
    }

    if (showRfPairingDialog) {
        RfRemotePairingDialog(
            isModuleConnected = uiState.isModuleConnected,
            lockModeAman = uiState.lockModeAman,
            ignitionOn = uiState.ignitionOn,
            isCarMode = uiState.isCarMode,
            activeIp = uiState.selectedMotor?.ipAddress ?: settings.activeIp,
            rfState = uiState.rfPairingState,
            onRefreshState = onRefreshRfPairingState,
            onStartLearnSlot = onStartRfLearnSlot,
            onCancelLearn = onCancelRfLearn,
            onClearAllCodes = onClearRfRemoteCodes,
            onDismiss = { showRfPairingDialog = false }
        )
    }

    if (showStarterCalDialog) {
        StarterCalibrationDialog(
            isModuleConnected = uiState.isModuleConnected,
            initialCrankMs = settings.starterCrankMs,
            initialPumpDelayMs = settings.fuelPumpDelayMs,
            calibrationState = uiState.starterCalibrationState,
            isCarMode = uiState.isCarMode,
            onSave = onSaveStarterCalibration,
            onDismiss = {
                if (!uiState.starterCalibrationState.isSaving) {
                    onClearStarterCalibrationStatus()
                    showStarterCalDialog = false
                }
            }
        )
    }

    if (showEmergencyPinDialog) {
        EmergencyPinDialog(
            isAlreadySet = uiState.emergencyPinSet,
            isModuleConnected = uiState.isModuleConnected,
            isCar = uiState.isCarMode,
            onConfirmPin = { pin4 ->
                showEmergencyPinDialog = false
                onSetEmergencyPin(pin4)
            },
            onDismiss = { showEmergencyPinDialog = false }
        )
    }
}

@Composable
private fun CompactLockMethodTile(
    title: String,
    status: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    accent: Color,
    activeTint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tileTint = if (active) activeTint else accent
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (active) activeTint.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .border(
                width = 1.dp,
                color = if (active) activeTint.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tileTint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = tileTint,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                color = if (active) activeTint else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}


