package id.sarama.autora.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WifiTethering
import android.widget.Toast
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import id.sarama.autora.data.AppThemeMode
import id.sarama.autora.data.AutoLockDelay
import id.sarama.autora.data.NavMenuPosition
import id.sarama.autora.data.rememberMotorPhotoBitmap
import id.sarama.autora.network.BiometricAuthHelper
import id.sarama.autora.network.LendingStatus
import id.sarama.autora.network.RemoteAccess
import id.sarama.autora.network.basicRemoteAccess
import id.sarama.autora.network.remoteAccess
import id.sarama.autora.network.BiometricAvailability
import id.sarama.autora.network.BiometricPromptMode
import id.sarama.autora.network.HapticHelper
import id.sarama.autora.ui.components.PatternGridIcon
import id.sarama.autora.ui.components.SaramaPageHeader
import id.sarama.autora.ui.theme.StatusInfo
import id.sarama.autora.ui.theme.StatusInfoLight
import id.sarama.autora.ui.theme.StatusOnline
import id.sarama.autora.ui.theme.StatusOnlineLight
import id.sarama.autora.ui.theme.StatusWarning
import id.sarama.autora.ui.theme.StatusWarningLight
import id.sarama.autora.ui.theme.isCockpitDarkTheme
import id.sarama.autora.viewmodel.WifiMotorUiState

private const val BASIC_PHONE_REQUIRED_COMMAND = "fitur/rf_biasa_tanpa_hp/off"
private const val BASIC_PHONE_REQUIRED_MESSAGE = "Remote biasa sekarang wajib dengan ponsel."

private val SettingsBtnShape = RoundedCornerShape(14.dp)
private val SettingsPreviewBoxShape = RoundedCornerShape(12.dp)

private enum class SettingsCategory(val label: String, val icon: ImageVector) {
    CONNECTION("Perangkat", Icons.Filled.Tune),
    SECURITY("Keamanan", Icons.Filled.Shield),
    APPEARANCE("Tampilan", Icons.Filled.Palette)
}

private enum class ProtectedSettingsAction(
    val featureName: String,
    val promptSubtitle: String,
    val actionButtonLabel: String
) {
    RF_PAIRING(
        featureName = "Remote Biasa",
        promptSubtitle = "Konfirmasi pemilik sebelum mengubah remote",
        actionButtonLabel = "Lanjutkan"
    ),
    STARTER_CALIBRATION(
        featureName = "Setelan Starter & Pompa",
        promptSubtitle = "Konfirmasi pemilik sebelum mengubah durasi starter & jeda pompa",
        actionButtonLabel = "Verifikasi & Buka"
    ),
    DISABLE_APP_PIN_LOCK(
        featureName = "Kunci Aplikasi",
        promptSubtitle = "Konfirmasi pemilik sebelum menonaktifkan kunci saat aplikasi dibuka",
        actionButtonLabel = "Verifikasi & Nonaktifkan"
    ),
    DISABLE_DEVICE_AUTH(
        featureName = "Keamanan Bawaan Ponsel",
        promptSubtitle = "Konfirmasi pemilik sebelum menonaktifkan buka kunci via keamanan ponsel",
        actionButtonLabel = "Verifikasi & Nonaktifkan"
    ),
    EMERGENCY_PIN_CONFIG(
        featureName = "PIN Darurat",
        promptSubtitle = "Konfirmasi pemilik sebelum mengatur atau mengubah PIN darurat",
        actionButtonLabel = "Lanjutkan"
    ),
    EMERGENCY_PIN_DISABLE(
        featureName = "Nonaktifkan PIN Darurat",
        promptSubtitle = "Konfirmasi pemilik sebelum menonaktifkan PIN darurat",
        actionButtonLabel = "Verifikasi & Nonaktifkan"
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
        featureName = "Setelan Anti-Begal",
        promptSubtitle = "Konfirmasi pemilik sebelum membuka & mengubah setelan Anti-Begal",
        actionButtonLabel = "Verifikasi & Buka"
    ),
    DISABLE_VIBRATION_SENSOR(
        featureName = "Nonaktifkan Sensor Getar",
        promptSubtitle = "Konfirmasi pemilik sebelum mematikan sensor getar kendaraan",
        actionButtonLabel = "Verifikasi & Matikan"
    ),
    DISABLE_CAR_ANTI_BEGAL(
        featureName = "Nonaktifkan Anti-Begal",
        promptSubtitle = "Konfirmasi pemilik sebelum mematikan perlindungan Anti-Begal mobil",
        actionButtonLabel = "Verifikasi & Matikan"
    ),
    CHANGE_CUTOFF(
        featureName = "Matikan Mesin Saat Dirampas",
        promptSubtitle = "Konfirmasi pemilik sebelum mengubah pemutusan mesin otomatis",
        actionButtonLabel = "Verifikasi & Ubah"
    ),
    ENABLE_CAR_REMOTE_START(
        featureName = "Izinkan Start Jarak Jauh",
        promptSubtitle = "Pastikan mobil matic, atau mobil manual dengan switch Netral terpasang pada kabel HBK",
        actionButtonLabel = "Verifikasi & Izinkan"
    ),
    START_LOAN(
        featureName = "Mode Peminjaman",
        promptSubtitle = "Konfirmasi pemilik sebelum menonaktifkan anti-begal untuk peminjam",
        actionButtonLabel = "Verifikasi & Pinjamkan"
    ),
    GUEST_PIN_CONFIG(
        featureName = "PIN Tamu",
        promptSubtitle = "Konfirmasi pemilik sebelum membuat PIN untuk peminjam",
        actionButtonLabel = "Verifikasi & Buat"
    ),
    ROLLING_REGISTER(
        featureName = "Remote Terenkripsi",
        promptSubtitle = "Konfirmasi pemilik sebelum mengubah remote",
        actionButtonLabel = "Lanjutkan"
    ),
    ALLOW_BASIC_WITHOUT_PHONE(
        featureName = "Remote Biasa Tanpa Ponsel",
        promptSubtitle = "Sinyal remote biasa bisa disalin. Orang yang menyalinnya bisa membawa kendaraan tanpa ponsel Anda",
        actionButtonLabel = "Verifikasi & Izinkan"
    ),
    ALLOW_RF_WITHOUT_PHONE(
        featureName = "Remote Tanpa Ponsel",
        promptSubtitle = "Konfirmasi pemilik sebelum mengizinkan remote membuka & menghidupkan kendaraan tanpa ponsel",
        actionButtonLabel = "Verifikasi & Izinkan"
    ),
    DISABLE_WALK_AWAY_ALERT(
        featureName = "Pengingat Kendaraan",
        promptSubtitle = "Konfirmasi pemilik sebelum mematikan pengingat kendaraan",
        actionButtonLabel = "Verifikasi & Matikan"
    ),
    CLEAR_SECURITY_LOG(
        featureName = "Bersihkan Riwayat Keamanan",
        promptSubtitle = "Konfirmasi pemilik sebelum menghapus seluruh riwayat keamanan",
        actionButtonLabel = "Verifikasi & Hapus"
    )
}

/** Yang dikerjakan otomatis setelah PIN Darurat berhasil dibuat. */
private enum class AfterPin { REQUIRE_PHONE, REQUIRE_PHONE_FOR_BASIC, REGISTER_BASIC }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHubScreen(
    uiState: WifiMotorUiState,
    onRequestAddQuickTile: () -> Unit,
    onToggleRequirePin: (Boolean) -> Unit,
    onToggleFingerprintUnlock: (Boolean) -> Unit = {},
    onToggleFingerprintMotorControl: (Boolean) -> Unit = {},
    onSelectAutoLockDelay: (AutoLockDelay) -> Unit = {},
    onLockAppNow: () -> Unit = {},
    onToggleSafeHoldButtons: (Boolean) -> Unit = {},
    onToggleAlarmNotification: (Boolean) -> Unit = {},
    onToggleWalkAwayAlert: (Boolean) -> Unit,
    onToggleRemoteFisik: () -> Unit = {},
    onToggleVibrationSensor: () -> Unit = {},
    onSelectVibrationLevel: (Int) -> Unit = {},
    onSelectAntiBegalKeySec: (Int) -> Unit = {},
    onSelectRfAllowNoPhone: (Boolean) -> Unit = {},
    onSendLendingCommand: (String, String) -> Unit = { _, _ -> },
    onSetBatteryOffsetMv: (Int) -> Unit = {},
    onSetEmergencyPin: (String) -> Unit = {},
    onDisableEmergencyPin: () -> Unit = {},
    onClearSecurityEventLog: () -> Unit = {},
    onToggleHaptic: (Boolean) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit = {},
    onSelectNavMenuPosition: (NavMenuPosition) -> Unit = {},
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onPickCustomBackground: () -> Unit = {},
    onResetCustomBackground: () -> Unit = {},
    onBackgroundDimChange: (Float) -> Unit = {},
    onOpenPasswordScreen: () -> Unit,
    onOpenPatternScreen: () -> Unit = onOpenPasswordScreen,
    onRefreshRfPairingState: (Boolean) -> Unit = {},
    onStartRfLearnSlot: (Int) -> Unit = {},
    onCancelRfLearn: () -> Unit = {},
    onClearRfRemoteCodes: (Int?) -> Unit = {},
    onSaveStarterCalibration: (Int, Int) -> Unit = { _, _ -> },
    onClearStarterCalibrationStatus: () -> Unit = {},
    onVerifyOwnerPin: ((String, (Boolean) -> Unit) -> Unit)? = null,
    onVerifyOwnerPattern: ((String, (Boolean) -> Unit) -> Unit)? = null,
    onExecuteCarAction: (id.sarama.autora.data.MotorAction) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDark = isCockpitDarkTheme()
    val settings = uiState.settings
    var bioCaps by remember { mutableStateOf(BiometricAuthHelper.getCapabilities(context)) }
    val biometricAvailability = bioCaps.availability
    var pendingAutoLockDelay by remember { mutableStateOf<AutoLockDelay?>(null) }
    var basicRemoteDialog by remember { mutableStateOf<Int?>(null) }
    var basicPinOffer by remember { mutableStateOf(false) }
    var selectedRemote by remember { mutableStateOf(REMOTE_MAIN) }
    var showStarterCalDialog by remember { mutableStateOf(false) }
    var showEmergencyPinDialog by remember { mutableStateOf(false) }
    var showGuestPinDialog by remember { mutableStateOf(false) }
    var rollingRemoteDialog by remember { mutableStateOf<Int?>(null) }
    var pendingRfHours by remember { mutableStateOf(RF_ALWAYS_HOURS) }
    var pendingCutoffSec by remember { mutableStateOf(60) }
    var afterPin by remember { mutableStateOf<AfterPin?>(null) }
    var pendingLoanHours by remember { mutableStateOf(6) }
    var vibSensitivityExpanded by remember { mutableStateOf(false) }
    var antiBegalExpanded by remember { mutableStateOf(false) }
    var remoteAccessExpanded by remember { mutableStateOf(false) }
    var openRemoteType by remember { mutableStateOf<RemoteType?>(null) }
    var batteryCalExpanded by remember { mutableStateOf(false) }
    var techOptionsExpanded by remember { mutableStateOf(false) }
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
                remoteAccessExpanded = false
                techOptionsExpanded = false
                themeModeExpanded = false
                navMenuPositionExpanded = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(uiState.emergencyPinSet) {
        if (uiState.emergencyPinSet) {
            when (afterPin) {
                AfterPin.REQUIRE_PHONE -> onSelectRfAllowNoPhone(false)
                AfterPin.REQUIRE_PHONE_FOR_BASIC -> onSendLendingCommand(BASIC_PHONE_REQUIRED_COMMAND, BASIC_PHONE_REQUIRED_MESSAGE)
                AfterPin.REGISTER_BASIC -> basicRemoteDialog = selectedRemote
                null -> Unit
            }
            afterPin = null
        }
    }

    fun openProtectedAction(action: ProtectedSettingsAction) {
        when (action) {
            ProtectedSettingsAction.RF_PAIRING -> {
                val registered = (uiState.lending?.basicMask ?: 0) != 0
                if (!registered && !uiState.emergencyPinSet && uiState.lending?.basicWithoutPhone == false) {
                    basicPinOffer = true
                } else {
                    basicRemoteDialog = selectedRemote
                }
            }
            ProtectedSettingsAction.ALLOW_BASIC_WITHOUT_PHONE -> onSendLendingCommand(
                "fitur/rf_biasa_tanpa_hp/on",
                "Remote biasa boleh dipakai tanpa ponsel."
            )
            ProtectedSettingsAction.DISABLE_VIBRATION_SENSOR -> onToggleVibrationSensor()
            ProtectedSettingsAction.STARTER_CALIBRATION -> {
                onClearStarterCalibrationStatus()
                showStarterCalDialog = true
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
            ProtectedSettingsAction.DISABLE_CAR_ANTI_BEGAL -> {
                onExecuteCarAction(id.sarama.autora.data.MotorAction.CAR_ANTI_BEGAL_OFF)
            }
            ProtectedSettingsAction.CHANGE_CUTOFF -> {
                onSendLendingCommand(
                    "fitur/cutoff_begal/$pendingCutoffSec",
                    if (pendingCutoffSec == 0) "Matikan mesin otomatis: Nonaktif."
                    else "Mesin mati otomatis ${formatCutoffDuration(pendingCutoffSec)} setelah sirene anti-begal."
                )
            }
            ProtectedSettingsAction.ENABLE_CAR_REMOTE_START -> {
                onExecuteCarAction(id.sarama.autora.data.MotorAction.CAR_REMOTE_START_ON)
            }
            ProtectedSettingsAction.START_LOAN -> {
                onSendLendingCommand(
                    "fitur/pinjam/$pendingLoanHours",
                    "Dipinjamkan selama ${LENDING_HOUR_OPTIONS.first { it.first == pendingLoanHours }.second}. Anti-begal berhenti sementara."
                )
            }
            ProtectedSettingsAction.GUEST_PIN_CONFIG -> {
                showGuestPinDialog = true
            }
            ProtectedSettingsAction.ROLLING_REGISTER -> {
                rollingRemoteDialog = selectedRemote
            }
            ProtectedSettingsAction.ALLOW_RF_WITHOUT_PHONE -> {
                when {
                    uiState.lending?.supportsPasses != true -> onSelectRfAllowNoPhone(true)
                    pendingRfHours == RF_ALWAYS_HOURS -> onSendLendingCommand(
                        "fitur/rf_tanpa_hp/selalu",
                        "Remote bisa menggantikan ponsel sampai Anda memilih Wajib dengan ponsel."
                    )
                    else -> onSendLendingCommand(
                        "fitur/rf_tanpa_hp/on/$pendingRfHours",
                        "Remote bisa dipakai tanpa ponsel selama ${LENDING_HOUR_OPTIONS.first { it.first == pendingRfHours }.second}, lalu kembali ke Wajib dengan ponsel."
                    )
                }
            }
            ProtectedSettingsAction.DISABLE_WALK_AWAY_ALERT -> {
                onToggleWalkAwayAlert(false)
            }
            ProtectedSettingsAction.CLEAR_SECURITY_LOG -> {
                onClearSecurityEventLog()
                Toast.makeText(context, "Riwayat keamanan dibersihkan", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val requestOwnerVerification = rememberOwnerVerification(
        uiState = uiState,
        onVerifyPin = onVerifyOwnerPin,
        onVerifyPattern = onVerifyOwnerPattern,
        onOpenPinSettings = onOpenPasswordScreen
    )

    fun requestProtectedAccess(action: ProtectedSettingsAction) {
        requestOwnerVerification(
            OwnerVerificationRequest(
                featureName = if (action == ProtectedSettingsAction.EMERGENCY_PIN_CONFIG) {
                    if (uiState.isCarMode) "PIN Darurat Tombol Start" else "PIN Darurat Tombol Starter"
                } else {
                    action.featureName
                },
                subtitle = action.promptSubtitle,
                actionButtonLabel = action.actionButtonLabel,
                onDismiss = {
                    pendingAutoLockDelay = null
                    afterPin = null
                },
                onVerified = { openProtectedAction(action) }
            )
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
            val capabilities = uiState.firmwareCapabilities
            val vehicleLower = if (isCar) "mobil" else "motor"

            item(key = "settings_header") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (uiState.isModuleConnected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                        },
                        modifier = Modifier.testTag("settings_module_variant_chip")
                    ) {
                        Text(
                            text = "Perangkat: ${capabilities.badgeLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (uiState.isModuleConnected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = category.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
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
            }

            when (selectedCategory) {
                SettingsCategory.CONNECTION -> {
                    item(key = "cat_connection") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingsSectionHeader("MESIN & STARTER")
                            GroupedSettingsPanel {
                                val pumpSummary = if (settings.fuelPumpDelayMs == 0) {
                                    if (isCar) "Starter Langsung" else "Karburator (Langsung)"
                                } else {
                                    "Jeda Pompa ${formatSecondsShort(settings.fuelPumpDelayMs)}"
                                }
                                SettingsNavRow(
                                    title = "Setelan Starter & Pompa",
                                    subtitle = "Durasi Starter ${formatSecondsShort(settings.starterCrankMs)} • $pumpSummary",
                                    icon = Icons.Filled.Bolt,
                                    iconTint = if (uiState.isModuleConnected) onlineTint else connectionTint,
                                    badgeText = if (uiState.isModuleConnected) "Siap" else "Terputus",
                                    badgeColor = if (uiState.isModuleConnected) onlineTint else MaterialTheme.colorScheme.onSurfaceVariant,
                                    testTag = "tile_starter_calibration",
                                    onClick = {
                                        requestProtectedAccess(ProtectedSettingsAction.STARTER_CALIBRATION)
                                    }
                                )
                            }
                        }
                    }

                    // Semua urusan remote di satu tempat: daftar, hapus, dan boleh tidaknya tanpa HP untuk tiap jenis
                    item(key = "cat_connection_remote") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingsSectionHeader("REMOTE")
                            val lending = uiState.lending
                            val separateAccess = lending?.supportsTwoBasicRemotes == true
                            val basicAccess = basicRemoteAccess(uiState.rfAllowNoPhone, uiState.emergencyPinSet, lending)
                            val rollingAccess = remoteAccess(uiState.rfAllowNoPhone, uiState.emergencyPinSet, lending)
                            val rolling = lending?.takeIf { it.supportsPasses }
                                ?: if (!uiState.isModuleConnected) LendingStatus(supportsPasses = true) else null
                            fun toggle(type: RemoteType) {
                                openRemoteType = type.takeIf { it != openRemoteType }
                                remoteAccessExpanded = false
                            }
                            GroupedSettingsPanel {
                                SettingsSwitchRow(
                                    title = "Remote Fisik",
                                    subtitle = if (uiState.isModuleConnected) {
                                        if (uiState.remoteFisikOn) "Diizinkan mengontrol $vehicleLower" else "Diblokir sementara"
                                    } else {
                                        "Hubungkan $vehicleLower untuk mengaktifkan atau memblokir remote fisik"
                                    },
                                    icon = Icons.Filled.WifiTethering,
                                    iconTint = if (uiState.isModuleConnected && uiState.remoteFisikOn) securityTint else warningTint,
                                    checked = uiState.remoteFisikOn,
                                    hardwareLocked = !uiState.isModuleConnected,
                                    testTag = "switch_settings_remote_fisik",
                                    onCheckedChange = { onToggleRemoteFisik() }
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                RemoteTypeSection(
                                    title = "Remote Biasa",
                                    summary = remoteSummary(
                                        connected = uiState.isModuleConnected,
                                        main = lending?.basicMask?.let { basicButtonCount(it, REMOTE_MAIN) > 0 },
                                        spare = lending?.basicMask?.let { basicButtonCount(it, REMOTE_SPARE) > 0 } ?: false,
                                        access = basicAccess.takeIf { separateAccess }
                                    ),
                                    hint = "Tanpa kartu kunci, misalnya Sonoff. Sinyalnya bisa disalin orang lain.",
                                    warning = null,
                                    icon = Icons.Filled.SettingsRemote,
                                    iconTint = connectionTint,
                                    expanded = openRemoteType == RemoteType.BASIC,
                                    testTag = "remote_type_basic",
                                    onToggle = { toggle(RemoteType.BASIC) }
                                ) {
                                    BasicRemoteContent(
                                        isModuleConnected = uiState.isModuleConnected,
                                        emergencyPinSet = uiState.emergencyPinSet,
                                        lending = lending,
                                        access = basicAccess,
                                        rollingNeedsPhone = rollingAccess == RemoteAccess.PHONE_REQUIRED,
                                        onOpenRemote = { remote ->
                                            selectedRemote = remote
                                            requestProtectedAccess(ProtectedSettingsAction.RF_PAIRING)
                                        },
                                        onAllowWithoutPhone = {
                                            requestProtectedAccess(ProtectedSettingsAction.ALLOW_BASIC_WITHOUT_PHONE)
                                        },
                                        onRequirePhone = {
                                            if (uiState.emergencyPinSet) {
                                                onSendLendingCommand(BASIC_PHONE_REQUIRED_COMMAND, BASIC_PHONE_REQUIRED_MESSAGE)
                                            } else {
                                                // Tanpa PIN, pemilik terkunci di luar saat HP mati: buat PIN dulu, lalu pindah sendiri
                                                afterPin = AfterPin.REQUIRE_PHONE_FOR_BASIC
                                                requestProtectedAccess(ProtectedSettingsAction.EMERGENCY_PIN_CONFIG)
                                            }
                                        }
                                    )
                                }
                                val accessSection: @Composable () -> Unit = {
                                    RemoteAccessSettingsSection(
                                        isCar = isCar,
                                        isModuleConnected = uiState.isModuleConnected,
                                        access = rollingAccess,
                                        remainingMinutes = rolling?.rfNoPhoneMin ?: 0,
                                        canLimitTime = rolling != null,
                                        emergencyPinSet = uiState.emergencyPinSet,
                                        rollingOnly = separateAccess,
                                        expanded = remoteAccessExpanded,
                                        onToggleExpanded = { remoteAccessExpanded = !remoteAccessExpanded },
                                        onAllowWithoutPhone = { hours ->
                                            pendingRfHours = hours
                                            requestProtectedAccess(ProtectedSettingsAction.ALLOW_RF_WITHOUT_PHONE)
                                        },
                                        onRequirePhone = {
                                            if (uiState.emergencyPinSet) {
                                                onSelectRfAllowNoPhone(false)
                                            } else {
                                                afterPin = AfterPin.REQUIRE_PHONE
                                                requestProtectedAccess(ProtectedSettingsAction.EMERGENCY_PIN_CONFIG)
                                            }
                                        }
                                    )
                                }
                                if (rolling != null) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    RemoteTypeSection(
                                        title = "Remote Terenkripsi",
                                        summary = remoteSummary(
                                            connected = uiState.isModuleConnected,
                                            main = rolling.isRollingRegistered(REMOTE_MAIN),
                                            spare = rolling.isRollingRegistered(REMOTE_SPARE),
                                            access = rollingAccess.takeIf { separateAccess }
                                        ),
                                        hint = "Lebih aman: kodenya berubah setiap ditekan. Ada kartu berisi kunci 16 karakter.",
                                        warning = if (rolling.rollBattLow) "Baterai remote lemah. Segera ganti." else null,
                                        icon = Icons.Filled.Key,
                                        iconTint = securityTint,
                                        expanded = openRemoteType == RemoteType.ROLLING,
                                        testTag = "remote_type_rolling",
                                        onToggle = { toggle(RemoteType.ROLLING) }
                                    ) {
                                        RollingRemoteContent(
                                            isModuleConnected = uiState.isModuleConnected,
                                            lending = rolling,
                                            onOpenRemote = { remote ->
                                                selectedRemote = remote
                                                requestProtectedAccess(ProtectedSettingsAction.ROLLING_REGISTER)
                                            },
                                            onEraseAll = {
                                                onSendLendingCommand("rolling/hapus", "Semua remote terenkripsi dihapus.")
                                            }
                                        )
                                        if (capabilities.hasRfNoPhone && separateAccess) accessSection()
                                    }
                                }
                                // Firmware lama: satu izin untuk semua remote, jadi tidak ditaruh di dalam salah satu jenis
                                if (capabilities.hasRfNoPhone && !separateAccess) accessSection()
                            }
                        }
                    }

                    if (!isCar) {
                        item(key = "cat_connection_motor_keyless") {
                            MotorKeylessSettingsCard(
                                uiState = uiState,
                                accentTint = connectionTint,
                                onExecuteAction = onExecuteCarAction
                            )
                        }
                    }

                    if (isCar) {
                        item(key = "cat_connection_car_features") {
                            CarVehicleFeaturesSettingsCard(
                                uiState = uiState,
                                securityTint = securityTint,
                                warningTint = warningTint,
                                onExecuteCarAction = onExecuteCarAction
                            )
                        }
                    }

                    if (
                        shouldShowTechnicianSection(
                            isCar = isCar,
                            capabilities = capabilities,
                            moduleTempHigh = uiState.moduleTempHigh,
                            lastAlarmReason = uiState.lastAlarmReason,
                            moduleResetReason = uiState.moduleResetReason,
                            hasCrankHistory = capabilities.hasBatteryAdc && uiState.moduleCrankHistory.isNotEmpty()
                        )
                    ) {
                        item(key = "cat_connection_technician") {
                            TechnicianDiagnosticsSettingsCard(
                                isCar = isCar,
                                uiState = uiState,
                                capabilities = capabilities,
                                connectionTint = connectionTint,
                                warningTint = warningTint,
                                expanded = techOptionsExpanded,
                                onToggleExpanded = { techOptionsExpanded = !techOptionsExpanded },
                                batteryCalExpanded = batteryCalExpanded,
                                onToggleBatteryCalExpanded = { batteryCalExpanded = !batteryCalExpanded },
                                onSaveBatteryOffsetMv = onSetBatteryOffsetMv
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
                            if (settings.fingerprintUnlockEnabled) add("Keamanan Ponsel")
                        }.joinToString(" • ")

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingsSectionHeader("KUNCI APLIKASI")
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
                                            title = "KEAMANAN BAWAAN PONSEL",
                                            status = when {
                                                deviceAuthActive -> "Aktif (Sidik Jari / Wajah / Kunci Ponsel)"
                                                biometricAvailability == BiometricAvailability.NOT_ENROLLED -> "Atur di Setelan Ponsel"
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

                    item(key = "cat_security_phone_alerts") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingsSectionHeader("PROTEKSI & PERINGATAN PONSEL")
                            GroupedSettingsPanel {
                                val canUseFingerprintForMotor = BiometricAuthHelper.isStrongFingerprintAvailable(context)
                                SettingsSwitchRow(
                                    title = if (isCar) "Nyalakan Mobil via Sidik Jari" else "Nyalakan Motor via Sidik Jari",
                                    subtitle = when {
                                        canUseFingerprintForMotor ->
                                            "Hidupkan & matikan ${if (isCar) "mobil" else "motor"} lewat sidik jari; tombol kontak & mesin disembunyikan saat mesin mati"
                                        settings.fingerprintMotorControlEnabled ->
                                            "Sensor sidik jari ponsel nonaktif — matikan sakelar ini atau daftarkan ulang sidik jari di Setelan ponsel"
                                        else ->
                                            "Sensor sidik jari belum aktif di setelan keamanan ponsel Anda"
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
                                                    "Aktifkan sidik jari terlebih dahulu di setelan keamanan ponsel Anda.",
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
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                SettingsSwitchRow(
                                    title = "Pengingat Kendaraan",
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
                            }
                        }
                    }

                    item(key = "cat_security_motor") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingsSectionHeader(if (isCar) "KEAMANAN PERANGKAT MOBIL" else "KEAMANAN PERANGKAT MOTOR")
                            GroupedSettingsPanel {
                                SettingsSwitchRow(
                                    title = "Sensor Getar",
                                    subtitle = if (uiState.isModuleConnected) {
                                        if (settings.vibrationSensorEnabled) "Aktif memantau guncangan saat Mode Aman" else "Nonaktif sementara"
                                    } else {
                                        "Hubungkan $vehicleLower untuk mengaktifkan atau mematikan sensor getar"
                                    },
                                    icon = Icons.Filled.Vibration,
                                    iconTint = if (uiState.isModuleConnected && settings.vibrationSensorEnabled) securityTint else warningTint,
                                    checked = settings.vibrationSensorEnabled,
                                    hardwareLocked = !uiState.isModuleConnected,
                                    testTag = "switch_settings_vibration_sensor",
                                    onCheckedChange = { turnOn ->
                                        if (turnOn) {
                                            onToggleVibrationSensor()
                                        } else {
                                            requestProtectedAccess(ProtectedSettingsAction.DISABLE_VIBRATION_SENSOR)
                                        }
                                    }
                                )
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
                                                } else if (!uiState.isModuleConnected) {
                                                    Toast.makeText(
                                                        context,
                                                        "Hubungkan $vehicleLower untuk mengubah sensitivitas sensor getar.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                } else {
                                                    requestProtectedAccess(ProtectedSettingsAction.OPEN_VIB_SENSITIVITY)
                                                }
                                            }
                                            .padding(vertical = 4.dp)
                                            .testTag("vib_sensitivity_toggle"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        SettingsIconBadge(
                                            icon = Icons.Filled.Tune,
                                            contentDescription = "Sensitivitas Sensor Getar",
                                            tint = if (uiState.isModuleConnected && settings.vibrationSensorEnabled) securityTint else connectionTint
                                        )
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
                                                text = if (uiState.isModuleConnected) {
                                                    "Saat ini: $vibLevelName"
                                                } else {
                                                    "Hubungkan $vehicleLower untuk mengubah sensitivitas sensor getar"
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
                                if (!isCar) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    val antiBegalSummary = when (uiState.antiBegalKeySec) {
                                        10 -> "10 detik (Cepat)"
                                        15 -> "15 detik (Disarankan)"
                                        20 -> "20 detik (Toleran)"
                                        else -> "Nonaktif"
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
                                                    } else if (!uiState.isModuleConnected) {
                                                        Toast.makeText(
                                                            context,
                                                            "Hubungkan motor untuk mengubah setelan Anti-Begal.",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    } else {
                                                        requestProtectedAccess(ProtectedSettingsAction.OPEN_ANTI_BEGAL)
                                                    }
                                                }
                                                .padding(vertical = 4.dp)
                                                .testTag("anti_begal_toggle"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            SettingsIconBadge(
                                                icon = Icons.Filled.Security,
                                                contentDescription = "Anti-Begal & Kunci Tertinggal",
                                                tint = if (uiState.isModuleConnected && uiState.antiBegalKeySec > 0) securityTint else warningTint
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = "Anti-Begal & Kunci Tertinggal",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = if (uiState.isModuleConnected) {
                                                        "Saat ini: $antiBegalSummary • Dilindungi verifikasi"
                                                    } else {
                                                        "Hubungkan motor untuk mengubah setelan Anti-Begal"
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Icon(
                                                imageVector = if (antiBegalExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                                contentDescription = if (antiBegalExpanded) "Tutup setelan Anti-Begal $antiBegalSummary" else "Buka setelan Anti-Begal $antiBegalSummary",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        AnimatedVisibility(visible = antiBegalExpanded) {
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    text = when (uiState.antiBegalKeySec) {
                                                        10 -> "10 Detik (Cepat): sirene menyala bila ponsel Anda hilang 10 detik. Begitu kontak dimatikan, motor terkunci dan starter ditolak. Motor yang ditinggal juga terkunci otomatis."
                                                        15 -> "15 Detik (Disarankan): lebih tahan sinyal putus sesaat. Sirene menyala, starter ditolak, dan motor terkunci begitu kontak dimatikan. Motor yang ditinggal juga terkunci otomatis."
                                                        20 -> "20 Detik (Toleran): untuk ponsel yang Bluetooth-nya sering putus. Sirene menyala, starter ditolak, dan motor terkunci begitu kontak dimatikan."
                                                        else -> "Nonaktif: kontak dari kunci fisik tetap menyala walau sinyal ponsel putus (standar pabrik, cocok saat motor dipinjam keluarga)."
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                val antiBegalOptions = listOf(
                                                    0 to "Nonaktif",
                                                    10 to "10 detik",
                                                    15 to "15 detik",
                                                    20 to "20 detik"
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
                                                            icon = {},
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
                                                uiState.lending?.cutoffSec?.takeIf { uiState.antiBegalKeySec > 0 }?.let { cutoffSec ->
                                                    CutoffSettingsSection(
                                                        isCar = false,
                                                        isModuleConnected = uiState.isModuleConnected,
                                                        cutoffSec = cutoffSec,
                                                        onSelect = { sec ->
                                                            pendingCutoffSec = sec
                                                            requestProtectedAccess(ProtectedSettingsAction.CHANGE_CUTOFF)
                                                        }
                                                    )
                                                }
                                                if (uiState.antiBegalKeySec > 0) {
                                                    Text(
                                                        text = "Tips: aktifkan Mode Bengkel saat motor diservis, atau Mode Peminjaman saat dibawa orang lain, agar sirene tidak berbunyi. Atur juga PIN Darurat untuk berjaga bila ponsel mati.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                EmergencyPinSettingsSection(
                                    isCar = isCar,
                                    isModuleConnected = uiState.isModuleConnected,
                                    emergencyPinSet = uiState.emergencyPinSet,
                                    iconTint = if (uiState.emergencyPinSet) securityTint else connectionTint,
                                    onConfigurePin = {
                                        requestProtectedAccess(ProtectedSettingsAction.EMERGENCY_PIN_CONFIG)
                                    },
                                    onDisablePin = {
                                        requestProtectedAccess(ProtectedSettingsAction.EMERGENCY_PIN_DISABLE)
                                    }
                                )
                                if (isCar) {
                                    val isCarLive = uiState.isModuleConnected || uiState.isWebSocketConnected
                                    val offlineHint = "Hubungkan ke perangkat mobil untuk mengubah setelan ini."
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    SettingsSwitchRow(
                                        title = "Anti-Begal",
                                        subtitle = if (isCarLive) {
                                            "Aktif bila pintu dibuka saat mesin hidup, lalu ponsel Anda hilang"
                                        } else offlineHint,
                                        icon = Icons.Filled.Security,
                                        iconTint = if (isCarLive && uiState.carAntiBegalOn) securityTint else warningTint,
                                        checked = uiState.carAntiBegalOn,
                                        hardwareLocked = !isCarLive,
                                        testTag = "switch_car_anti_begal",
                                        onCheckedChange = { enabled ->
                                            if (!enabled && uiState.carAntiBegalOn) {
                                                requestProtectedAccess(ProtectedSettingsAction.DISABLE_CAR_ANTI_BEGAL)
                                            } else {
                                                onExecuteCarAction(id.sarama.autora.data.MotorAction.CAR_ANTI_BEGAL_ON)
                                            }
                                        }
                                    )
                                    uiState.lending?.cutoffSec?.takeIf { uiState.carAntiBegalOn }?.let { cutoffSec ->
                                        CutoffSettingsSection(
                                            isCar = true,
                                            isModuleConnected = isCarLive,
                                            cutoffSec = cutoffSec,
                                            onSelect = { sec ->
                                                pendingCutoffSec = sec
                                                requestProtectedAccess(ProtectedSettingsAction.CHANGE_CUTOFF)
                                            }
                                        )
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    SettingsSwitchRow(
                                        title = "Start Jarak Jauh",
                                        subtitle = when {
                                            !isCarLive -> offlineHint
                                            uiState.selectedMotor?.isManualTransmission == true ->
                                                "Mobil manual: matikan bila kabel HBK belum diseri dengan switch Netral. Mobil bisa melompat bila gigi masuk."
                                            else -> "Nyalakan mesin dari aplikasi atau remote. Rem tangan wajib aktif."
                                        },
                                        icon = Icons.Filled.PowerSettingsNew,
                                        iconTint = if (isCarLive && uiState.carRemoteStartAllowed) securityTint else warningTint,
                                        checked = uiState.carRemoteStartAllowed,
                                        hardwareLocked = !isCarLive,
                                        testTag = "switch_car_remote_start",
                                        onCheckedChange = { enabled ->
                                            if (enabled) {
                                                requestProtectedAccess(ProtectedSettingsAction.ENABLE_CAR_REMOTE_START)
                                            } else {
                                                onExecuteCarAction(id.sarama.autora.data.MotorAction.CAR_REMOTE_START_OFF)
                                            }
                                        }
                                    )
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    SettingsSwitchRow(
                                        title = "Alarm Rem Parkir",
                                        subtitle = if (isCarLive) {
                                            "Berbunyi bila pedal rem diinjak saat mobil terkunci"
                                        } else offlineHint,
                                        icon = Icons.Filled.Warning,
                                        iconTint = if (isCarLive && uiState.carAlarmBrake) warningTint else MaterialTheme.colorScheme.onSurfaceVariant,
                                        checked = uiState.carAlarmBrake,
                                        hardwareLocked = !isCarLive,
                                        testTag = "switch_car_alarm_brake",
                                        onCheckedChange = { enabled ->
                                            onExecuteCarAction(
                                                if (enabled) id.sarama.autora.data.MotorAction.CAR_ALARM_REM_ON
                                                else id.sarama.autora.data.MotorAction.CAR_ALARM_REM_OFF
                                            )
                                        }
                                    )
                                }
                                val lendingForDisplay = uiState.lending?.takeIf { it.supportsPasses }
                                    ?: if (!uiState.isModuleConnected) LendingStatus(supportsPasses = true, loanMin = 0) else null
                                lendingForDisplay?.let { lending ->
                                    LendingSettingsSection(
                                        isCar = isCar,
                                        isModuleConnected = uiState.isModuleConnected,
                                        lending = lending,
                                        iconTint = if (uiState.isModuleConnected) securityTint else connectionTint,
                                        onStartLoan = { hours ->
                                            pendingLoanHours = hours
                                            requestProtectedAccess(ProtectedSettingsAction.START_LOAN)
                                        },
                                        onEndLoan = {
                                            onSendLendingCommand("fitur/pinjam/0", "Peminjaman selesai. Anti-begal aktif lagi.")
                                        },
                                        onConfigureGuestPin = {
                                            requestProtectedAccess(ProtectedSettingsAction.GUEST_PIN_CONFIG)
                                        },
                                        onRevokeGuestPin = {
                                            onSendLendingCommand("fitur/pin_tamu/off", "PIN Tamu dicabut.")
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Riwayat Keamanan (20 Kejadian Terakhir)
                    item(key = "cat_security_log") {
                        SecurityEventLogSection(
                            logs = settings.securityEventLog,
                            warningTint = warningTint,
                            securityTint = securityTint,
                            onRequestClearLog = {
                                requestProtectedAccess(ProtectedSettingsAction.CLEAR_SECURITY_LOG)
                            }
                        )
                    }
                }

                SettingsCategory.APPEARANCE -> {
                    item(key = "cat_appearance_theme") {
                        val customBgBitmap by rememberMotorPhotoBitmap(
                            photoPath = settings.customBackgroundPath,
                            maxDimension = 256
                        )
                        val hasCustomBg = settings.customBackgroundPath.isNotBlank() && customBgBitmap != null

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingsSectionHeader("TEMA & LAYAR")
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
                                SettingsThemeModeRow(
                                    context = context,
                                    settings = settings,
                                    isDark = isDark,
                                    appearanceTint = appearanceTint,
                                    themeModeExpanded = themeModeExpanded,
                                    onToggleThemeModeExpanded = { themeModeExpanded = !themeModeExpanded },
                                    onSelectThemeMode = onSelectThemeMode
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                SettingsKeepScreenOnRow(
                                    settings = settings,
                                    isCar = isCar,
                                    appearanceTint = appearanceTint,
                                    onToggleKeepScreenOn = onToggleKeepScreenOn
                                )
                            }
                        }
                    }

                    item(key = "cat_appearance_interaction") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingsSectionHeader("INTERAKSI & PINTASAN")
                            GroupedSettingsPanel {
                                SettingsInteractionControlsSection(
                                    context = context,
                                    settings = settings,
                                    isCar = isCar,
                                    appearanceTint = appearanceTint,
                                    navMenuPositionExpanded = navMenuPositionExpanded,
                                    onToggleNavMenuPositionExpanded = { navMenuPositionExpanded = !navMenuPositionExpanded },
                                    onSelectNavMenuPosition = onSelectNavMenuPosition,
                                    onToggleHaptic = onToggleHaptic
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                SettingsNavRow(
                                    title = "Tombol Pintas Panel Notifikasi",
                                    subtitle = if (isCar) {
                                        "Tambahkan pintasan kontrol mobil di panel cepat ponsel"
                                    } else {
                                        "Tambahkan pintasan kontrol motor di panel cepat ponsel"
                                    },
                                    icon = Icons.Filled.DashboardCustomize,
                                    iconTint = appearanceTint,
                                    testTag = "tile_add_quick_settings",
                                    onClick = onRequestAddQuickTile
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (basicPinOffer) {
        BasicRemotePinDialog(
            isCar = uiState.isCarMode,
            onCreatePin = {
                basicPinOffer = false
                afterPin = AfterPin.REGISTER_BASIC
                showEmergencyPinDialog = true
            },
            onLater = {
                basicPinOffer = false
                basicRemoteDialog = selectedRemote
            },
            onDismiss = { basicPinOffer = false }
        )
    }

    basicRemoteDialog?.let { remote ->
        val twoRemotes = uiState.lending?.supportsTwoBasicRemotes == true
        BasicRemoteDialog(
            remote = remote,
            isCar = uiState.isCarMode,
            isModuleConnected = uiState.isModuleConnected,
            locked = uiState.lockModeAman,
            ignitionOn = uiState.ignitionOn,
            supportsTwoRemotes = twoRemotes,
            openToAnyone = twoRemotes && !uiState.emergencyPinSet,
            rfState = uiState.rfPairingState,
            onRefreshState = onRefreshRfPairingState,
            onStartLearnSlot = onStartRfLearnSlot,
            onCancelLearn = onCancelRfLearn,
            onDelete = { onClearRfRemoteCodes(if (twoRemotes) remote else null) },
            onDismiss = { basicRemoteDialog = null }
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

    if (showGuestPinDialog) {
        GuestPinDialog(
            isModuleConnected = uiState.isModuleConnected,
            onConfirm = { pin, hours ->
                showGuestPinDialog = false
                onSendLendingCommand("fitur/pin_tamu/set/$pin/$hours", "PIN Tamu aktif dan akan hangus sendiri.")
            },
            onDismiss = { showGuestPinDialog = false }
        )
    }

    rollingRemoteDialog?.let { remote ->
        uiState.lending?.let { lending ->
            RollingRemoteDialog(
                remote = remote,
                isCar = uiState.isCarMode,
                isModuleConnected = uiState.isModuleConnected,
                locked = uiState.lockModeAman,
                ignitionOn = uiState.ignitionOn,
                remoteOn = uiState.remoteFisikOn,
                lending = lending,
                onStart = { key ->
                    onSendLendingCommand("rolling/daftar/$key", "Tekan tombol di remote sesuai petunjuk di layar.")
                },
                onCancel = { onSendLendingCommand("rolling/batal", "Pendaftaran remote dibatalkan.") },
                onDelete = {
                    onSendLendingCommand("rolling/hapus/$remote", "Remote terenkripsi ${remoteName(remote)} dihapus.")
                },
                onDismiss = { rollingRemoteDialog = null }
            )
        }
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
            onDismiss = {
                showEmergencyPinDialog = false
                afterPin = null
            }
        )
    }
}


