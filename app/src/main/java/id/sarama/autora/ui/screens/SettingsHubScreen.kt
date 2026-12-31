package id.sarama.autora.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RestartAlt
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
    CONNECTION("Perangkat", SettingsIcons.deviceTab),
    SECURITY("Keamanan", SettingsIcons.securityTab),
    APPEARANCE("Tampilan", SettingsIcons.appearanceTab)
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
    CHANGE_VIB_SENSITIVITY(
        featureName = "Sensitivitas Sensor Getar",
        promptSubtitle = "Konfirmasi pemilik sebelum mengubah sensitivitas sensor getar",
        actionButtonLabel = "Verifikasi & Ubah"
    ),
    CHANGE_ANTI_BEGAL(
        featureName = "Setelan Anti-Begal",
        promptSubtitle = "Konfirmasi pemilik sebelum mengubah setelan Anti-Begal",
        actionButtonLabel = "Verifikasi & Ubah"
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
    CLEAR_SECURITY_LOG(
        featureName = "Bersihkan Riwayat Keamanan",
        promptSubtitle = "Konfirmasi pemilik sebelum menghapus seluruh riwayat keamanan",
        actionButtonLabel = "Verifikasi & Hapus"
    ),
    PHONE_REPLACE_PRIMARY(
        featureName = "Ganti Ponsel Utama",
        promptSubtitle = "Setelah ponsel baru terhubung dalam 60 detik, akses ponsel ini akan langsung dicabut",
        actionButtonLabel = "Verifikasi & Izinkan"
    ),
    PHONE_ADD_BACKUP(
        featureName = "Tambah Ponsel Cadangan",
        promptSubtitle = "Membuka jendela 60 detik untuk mendaftarkan Ponsel Cadangan (maksimal 2 ponsel)",
        actionButtonLabel = "Verifikasi & Izinkan"
    ),
    PHONE_REVOKE_BACKUP(
        featureName = "Cabut Ponsel Cadangan",
        promptSubtitle = "Akses Ponsel Cadangan akan langsung diputus permanen",
        actionButtonLabel = "Verifikasi & Cabut"
    ),
    PHONE_RELEASE_LOCK(
        featureName = "Lepas Kunci Ponsel",
        promptSubtitle = "Hanya untuk jual atau serah terima kendaraan. Kunci anti-kloning akan dinonaktifkan",
        actionButtonLabel = "Verifikasi & Lepas"
    )
}

internal val ANTI_BEGAL_OPTIONS = listOf(
    SettingsOption(0, "Nonaktif", "Motor tetap menyala walau sinyal ponsel putus.", "anti_begal_key_opt_0"),
    SettingsOption(10, "10 detik (Cepat)", "Sirene menyala setelah ponsel hilang 10 detik.", "anti_begal_key_opt_10"),
    SettingsOption(15, "15 detik (Disarankan)", "Lebih tahan terhadap sinyal yang putus sesaat.", "anti_begal_key_opt_15"),
    SettingsOption(20, "20 detik (Toleran)", "Untuk ponsel yang Bluetooth-nya sering putus.", "anti_begal_key_opt_20")
)

internal val VIB_LEVEL_OPTIONS = listOf(
    SettingsOption(1, "Rendah", "Untuk parkir ramai. Tahan getaran lalu lintas dan knalpot.", "vib_sensitivity_opt_1"),
    SettingsOption(2, "Normal", "Standar pabrik, seimbang untuk parkir harian.", "vib_sensitivity_opt_2"),
    SettingsOption(3, "Tinggi", "Untuk parkir sepi atau malam. Peka terhadap sentuhan halus.", "vib_sensitivity_opt_3")
)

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
    onToggleRemoteFisik: () -> Unit = {},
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
    onSelectMotorTheme: (id.sarama.autora.ui.theme.MotorCockpitTheme) -> Unit = {},
    onSelectCarTheme: (id.sarama.autora.ui.theme.CarCockpitTheme) -> Unit = {},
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
    var pendingVibLevel by remember { mutableStateOf(2) }
    var pendingAntiBegalSec by remember { mutableStateOf(15) }
    var openRemoteType by remember { mutableStateOf<RemoteType?>(null) }
    var batteryCalExpanded by remember { mutableStateOf(false) }
    var techOptionsExpanded by remember { mutableStateOf(false) }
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
                techOptionsExpanded = false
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
            ProtectedSettingsAction.CHANGE_VIB_SENSITIVITY -> {
                onSelectVibrationLevel(pendingVibLevel)
            }
            ProtectedSettingsAction.CHANGE_ANTI_BEGAL -> {
                onSelectAntiBegalKeySec(pendingAntiBegalSec)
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
            ProtectedSettingsAction.CLEAR_SECURITY_LOG -> {
                onClearSecurityEventLog()
                Toast.makeText(context, "Riwayat keamanan dibersihkan", Toast.LENGTH_SHORT).show()
            }
            ProtectedSettingsAction.PHONE_REPLACE_PRIMARY -> {
                onSendLendingCommand(
                    "hp/izinkan/ganti",
                    "Jendela ganti Ponsel Utama terbuka 60 detik. Hubungkan ponsel baru sekarang."
                )
            }
            ProtectedSettingsAction.PHONE_ADD_BACKUP -> {
                onSendLendingCommand(
                    "hp/izinkan/cadangan",
                    "Jendela tambah Ponsel Cadangan terbuka 60 detik. Hubungkan ponsel cadangan sekarang."
                )
            }
            ProtectedSettingsAction.PHONE_REVOKE_BACKUP -> {
                onSendLendingCommand(
                    "hp/hapus/2",
                    "Akses Ponsel Cadangan dicabut."
                )
            }
            ProtectedSettingsAction.PHONE_RELEASE_LOCK -> {
                onSendLendingCommand(
                    "hp/lepas",
                    "Kunci Ponsel dilepas. Perangkat siap dipasangkan ulang."
                )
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
            val isVehicleLive = uiState.isModuleConnected || uiState.isWebSocketConnected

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

            // Satu pemberitahuan di atas, supaya tiap baris tetap menjelaskan fungsinya
            if (!isVehicleLive && selectedCategory != SettingsCategory.APPEARANCE) {
                item(key = "settings_offline_notice") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = warningTint.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_offline_notice")
                    ) {
                        Text(
                            text = if (selectedCategory == SettingsCategory.SECURITY) {
                                "${if (isCar) "Mobil" else "Motor"} belum terhubung. Setelan kendaraan terkunci (abu-abu), sedangkan Setelan Ponsel tetap bisa diubah."
                            } else {
                                "${if (isCar) "Mobil" else "Motor"} belum terhubung. Setelan $vehicleLower baru bisa diubah setelah terhubung."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            when (selectedCategory) {
                SettingsCategory.CONNECTION -> {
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

                    // Semua urusan remote di satu tempat: daftar, hapus, dan boleh tidaknya tanpa HP untuk tiap jenis
                    item(key = "cat_connection_remote") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingsSectionHeader("REMOTE")
                            val lending = uiState.lending
                            val separateAccess = lending?.supportsTwoBasicRemotes == true
                            val basicAccess = basicRemoteAccess(uiState.rfAllowNoPhone, uiState.emergencyPinSet, lending)
                            val rollingAccess = remoteAccess(uiState.rfAllowNoPhone, uiState.emergencyPinSet, lending)
                            val rolling = lending?.takeIf { it.supportsPasses }
                                ?: if (!isVehicleLive) LendingStatus(supportsPasses = true) else null
                            fun toggle(type: RemoteType) {
                                openRemoteType = type.takeIf { it != openRemoteType }
                            }
                            GroupedSettingsPanel {
                                SettingsSwitchRow(
                                    title = "Remote Fisik",
                                    subtitle = if (!isVehicleLive) "Belum terhubung" else if (uiState.remoteFisikOn) "Diizinkan mengontrol $vehicleLower" else "Diblokir sementara",
                                    icon = SettingsIcons.remoteSwitch,
                                    iconTint = if (isVehicleLive && uiState.remoteFisikOn) securityTint else warningTint,
                                    checked = uiState.remoteFisikOn,
                                    hardwareLocked = !isVehicleLive,
                                    testTag = "switch_settings_remote_fisik",
                                    onCheckedChange = { onToggleRemoteFisik() }
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                RemoteTypeSection(
                                    title = "Remote Biasa",
                                    summary = remoteSummary(
                                        connected = isVehicleLive,
                                        main = lending?.basicMask?.let { basicButtonCount(it, REMOTE_MAIN) > 0 },
                                        spare = lending?.basicMask?.let { basicButtonCount(it, REMOTE_SPARE) > 0 } ?: false,
                                        access = basicAccess.takeIf { separateAccess }
                                    ),
                                    hint = "Tanpa kartu kunci, misalnya Sonoff. Sinyalnya bisa disalin orang lain.",
                                    warning = null,
                                    icon = SettingsIcons.basicRemote,
                                    iconTint = connectionTint,
                                    expanded = openRemoteType == RemoteType.BASIC,
                                    dimmed = !isVehicleLive,
                                    testTag = "remote_type_basic",
                                    onToggle = { toggle(RemoteType.BASIC) }
                                ) {
                                    BasicRemoteContent(
                                        isModuleConnected = isVehicleLive,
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
                                        isModuleConnected = isVehicleLive,
                                        access = rollingAccess,
                                        remainingMinutes = rolling?.rfNoPhoneMin ?: 0,
                                        canLimitTime = rolling != null,
                                        emergencyPinSet = uiState.emergencyPinSet,
                                        rollingOnly = separateAccess,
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
                                            connected = isVehicleLive,
                                            main = rolling.isRollingRegistered(REMOTE_MAIN),
                                            spare = rolling.isRollingRegistered(REMOTE_SPARE),
                                            access = rollingAccess.takeIf { separateAccess }
                                        ),
                                        hint = "Lebih aman: kodenya berubah setiap ditekan. Ada kartu berisi kunci 16 karakter.",
                                        warning = if (rolling.rollBattLow) "Baterai remote lemah. Segera ganti." else null,
                                        icon = SettingsIcons.encryptedRemote,
                                        iconTint = securityTint,
                                        expanded = openRemoteType == RemoteType.ROLLING,
                                        dimmed = !isVehicleLive,
                                        testTag = "remote_type_rolling",
                                        onToggle = { toggle(RemoteType.ROLLING) }
                                    ) {
                                        RollingRemoteContent(
                                            isModuleConnected = isVehicleLive,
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
                            onSaveBatteryOffsetMv = onSetBatteryOffsetMv,
                                onOpenStarterCalibration = {
                                    requestProtectedAccess(ProtectedSettingsAction.STARTER_CALIBRATION)
                                },
                                onExecuteCarAction = onExecuteCarAction
                        )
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
                            SettingsSectionHeader("KUNCI APLIKASI · SETELAN PONSEL")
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
                                    icon = SettingsIcons.appLock,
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
                                                icon = SettingsIcons.appPin,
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
                                            icon = SettingsIcons.phoneSecurity,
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
                                            SettingsOptionRow(
                                                title = "Jeda Kunci Otomatis",
                                                value = settings.autoLockDelay.label,
                                                icon = SettingsIcons.autoLockDelay,
                                                iconTint = securityTint,
                                                testTag = "auto_lock_row",
                                                options = AutoLockDelay.entries.map {
                                                    SettingsOption(it, it.label, it.description, "btn_auto_lock_${it.name.lowercase()}")
                                                },
                                                selected = settings.autoLockDelay,
                                                onSelect = { delayOption ->
                                                    // Memperpanjang jeda melemahkan kunci, jadi hanya itu yang perlu verifikasi
                                                    if (delayOption.delayMs > settings.autoLockDelay.delayMs && settings.requireAppPin) {
                                                        pendingAutoLockDelay = delayOption
                                                        requestProtectedAccess(ProtectedSettingsAction.CHANGE_AUTO_LOCK_DELAY)
                                                    } else {
                                                        onSelectAutoLockDelay(delayOption)
                                                    }
                                                }
                                            )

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

                                // Kontrol sidik jari lokal ponsel: tetap aktif saat offline
                                if (BiometricAuthHelper.hasFingerprintSensor(context) || settings.fingerprintMotorControlEnabled) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    val canUseFingerprintForMotor = BiometricAuthHelper.isStrongFingerprintAvailable(context)
                                    SettingsSwitchRow(
                                        title = if (isCar) "Hidupkan Mobil via Sidik Jari" else "Hidupkan Motor via Sidik Jari",
                                        subtitle = when {
                                            canUseFingerprintForMotor ->
                                                "Hidupkan & matikan ${if (isCar) "mobil" else "motor"} lewat sidik jari; tombol kontak & mesin disembunyikan saat mesin mati"
                                            settings.fingerprintMotorControlEnabled ->
                                                "Sensor sidik jari ponsel nonaktif — matikan sakelar ini atau daftarkan ulang sidik jari di Setelan ponsel"
                                            else ->
                                                "Sensor sidik jari belum aktif di setelan keamanan ponsel Anda"
                                        },
                                        icon = SettingsIcons.fingerprintStart,
                                        iconTint = if (settings.fingerprintMotorControlEnabled) securityTint else connectionTint,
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
                                }
                            }
                        }
                    }

                    item(key = "cat_security_vehicle") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingsSectionHeader("PERLINDUNGAN KENDARAAN")
                            GroupedSettingsPanel {
                                if (isCar) {
                                    SettingsSwitchRow(
                                        title = "Anti-Begal",
                                        subtitle = "Aktif bila pintu dibuka saat mesin hidup, lalu ponsel Anda hilang",
                                        icon = SettingsIcons.antiHijack,
                                        iconTint = if (isVehicleLive && uiState.carAntiBegalOn) securityTint else warningTint,
                                        checked = uiState.carAntiBegalOn,
                                        hardwareLocked = !isVehicleLive,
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
                                        CutoffSettingsRow(
                                            isCar = true,
                                            isModuleConnected = isVehicleLive,
                                            cutoffSec = cutoffSec,
                                            iconTint = if (cutoffSec > 0) securityTint else connectionTint,
                                            onSelect = { sec ->
                                                pendingCutoffSec = sec
                                                requestProtectedAccess(ProtectedSettingsAction.CHANGE_CUTOFF)
                                            }
                                        )
                                    }
                                } else {
                                    SettingsOptionRow(
                                        title = "Anti-Begal & Kunci Tertinggal",
                                        value = if (!isVehicleLive) "Belum terhubung" else (ANTI_BEGAL_OPTIONS.firstOrNull { it.value == uiState.antiBegalKeySec }?.title ?: "Nonaktif"),
                                        icon = SettingsIcons.antiHijack,
                                        iconTint = if (isVehicleLive && uiState.antiBegalKeySec > 0) securityTint else warningTint,
                                        testTag = "anti_begal_toggle",
                                        options = ANTI_BEGAL_OPTIONS,
                                        selected = uiState.antiBegalKeySec,
                                        description = "Bila ponsel Anda hilang saat motor dipakai: sirene menyala, starter ditolak, dan motor terkunci begitu kontak dimatikan. Motor yang ditinggal juga terkunci otomatis.",
                                        note = "Aktifkan Mode Bengkel saat motor diservis, atau Mode Peminjaman saat dibawa orang lain, agar sirene tidak berbunyi. Atur juga PIN Darurat untuk berjaga bila ponsel mati.",
                                        lockedNote = vehicleLockedNote(isCar = false, connected = isVehicleLive),
                                        onSelect = { sec ->
                                            pendingAntiBegalSec = sec
                                            requestProtectedAccess(ProtectedSettingsAction.CHANGE_ANTI_BEGAL)
                                        }
                                    )
                                    uiState.lending?.cutoffSec?.takeIf { uiState.antiBegalKeySec > 0 }?.let { cutoffSec ->
                                        CutoffSettingsRow(
                                            isCar = false,
                                            isModuleConnected = isVehicleLive,
                                            cutoffSec = cutoffSec,
                                            iconTint = if (cutoffSec > 0) securityTint else connectionTint,
                                            onSelect = { sec ->
                                                pendingCutoffSec = sec
                                                requestProtectedAccess(ProtectedSettingsAction.CHANGE_CUTOFF)
                                            }
                                        )
                                    }
                                }
                                EmergencyPinSettingsSection(
                                    isCar = isCar,
                                    isModuleConnected = isVehicleLive,
                                    emergencyPinSet = uiState.emergencyPinSet,
                                    iconTint = if (uiState.emergencyPinSet) securityTint else connectionTint,
                                    onConfigurePin = {
                                        requestProtectedAccess(ProtectedSettingsAction.EMERGENCY_PIN_CONFIG)
                                    },
                                    onDisablePin = {
                                        requestProtectedAccess(ProtectedSettingsAction.EMERGENCY_PIN_DISABLE)
                                    }
                                )
                                PhoneAccessSettingsSection(
                                    isCar = isCar,
                                    isModuleConnected = isVehicleLive,
                                    isModeAman = uiState.lockModeAman,
                                    isKontakOrEngineOn = uiState.ignitionOn || uiState.engineStartedInCycle || uiState.isStarterPressed,
                                    phoneAccess = uiState.phoneAccess,
                                    localPhoneSlot = uiState.localPhoneSlot,
                                    accentTint = securityTint,
                                    warningTint = warningTint,
                                    onReplacePrimary = {
                                        requestProtectedAccess(ProtectedSettingsAction.PHONE_REPLACE_PRIMARY)
                                    },
                                    onAddBackup = {
                                        requestProtectedAccess(ProtectedSettingsAction.PHONE_ADD_BACKUP)
                                    },
                                    onCancelWindow = {
                                        onSendLendingCommand("hp/batal", "Jendela ganti ponsel dibatalkan.")
                                    },
                                    onRevokeBackup = {
                                        requestProtectedAccess(ProtectedSettingsAction.PHONE_REVOKE_BACKUP)
                                    },
                                    onReleaseLock = {
                                        requestProtectedAccess(ProtectedSettingsAction.PHONE_RELEASE_LOCK)
                                    }
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                val vibLevelName = VIB_LEVEL_OPTIONS.firstOrNull { it.value == uiState.vibrationSensitivityLevel }?.title ?: "Normal"
                                SettingsOptionRow(
                                    title = "Sensitivitas Sensor Getar",
                                    value = if (!isVehicleLive) "Belum terhubung" else if (settings.vibrationSensorEnabled) vibLevelName else "$vibLevelName. Sensor Getar sedang nonaktif.",
                                    icon = SettingsIcons.vibrationLevel,
                                    iconTint = if (isVehicleLive && settings.vibrationSensorEnabled) securityTint else connectionTint,
                                    testTag = "vib_sensitivity_toggle",
                                    options = VIB_LEVEL_OPTIONS,
                                    selected = uiState.vibrationSensitivityLevel,
                                    note = if (settings.vibrationSensorEnabled) null else "Sensor Getar sedang nonaktif. Nyalakan di Kokpit → Keamanan & Sistem.",
                                    lockedNote = vehicleLockedNote(isCar, isVehicleLive),
                                    onSelect = { level ->
                                        pendingVibLevel = level
                                        requestProtectedAccess(ProtectedSettingsAction.CHANGE_VIB_SENSITIVITY)
                                    }
                                )
                                if (isCar) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    SettingsSwitchRow(
                                        title = "Start Jarak Jauh",
                                        subtitle = when {
                                            uiState.selectedMotor?.isManualTransmission == true ->
                                                "Mobil manual: matikan bila kabel HBK belum diseri dengan switch Netral. Mobil bisa melompat bila gigi masuk."
                                            else -> "Hidupkan mesin dari aplikasi atau remote. Rem tangan wajib aktif."
                                        },
                                        icon = SettingsIcons.remoteStart,
                                        iconTint = if (isVehicleLive && uiState.carRemoteStartAllowed) securityTint else warningTint,
                                        checked = uiState.carRemoteStartAllowed,
                                        hardwareLocked = !isVehicleLive,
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
                                        subtitle = "Berbunyi bila pedal rem diinjak saat mobil terkunci",
                                        icon = SettingsIcons.brakeAlarm,
                                        iconTint = if (isVehicleLive && uiState.carAlarmBrake) warningTint else MaterialTheme.colorScheme.onSurfaceVariant,
                                        checked = uiState.carAlarmBrake,
                                        hardwareLocked = !isVehicleLive,
                                        testTag = "switch_car_alarm_brake",
                                        onCheckedChange = { enabled ->
                                            onExecuteCarAction(
                                                if (enabled) id.sarama.autora.data.MotorAction.CAR_ALARM_REM_ON
                                                else id.sarama.autora.data.MotorAction.CAR_ALARM_REM_OFF
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Perangkat lunak lama tidak mendukung peminjaman; saat terputus tetap ditampilkan supaya mudah ditemukan
                    val lendingForDisplay = uiState.lending?.takeIf { it.supportsPasses }
                        ?: if (!isVehicleLive) LendingStatus(supportsPasses = true, loanMin = 0) else null
                    lendingForDisplay?.let { lending ->
                        item(key = "cat_security_lending") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SettingsSectionHeader("PINJAM KENDARAAN")
                                GroupedSettingsPanel {
                                    LendingSettingsSection(
                                        isCar = isCar,
                                        isModuleConnected = isVehicleLive,
                                        lending = lending,
                                        iconTint = if (isVehicleLive) securityTint else connectionTint,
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
                            SettingsSectionHeader("TEMA & LAYAR · SETELAN PONSEL")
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
                                            icon = SettingsIcons.wallpaper,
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
                                                    "Foto galeri ponsel"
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
                                            val bgBmp = customBgBitmap
                                            if (hasCustomBg && bgBmp != null) {
                                                Image(
                                                    bitmap = bgBmp,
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
                                    settings = settings,
                                    isDark = isDark,
                                    appearanceTint = appearanceTint,
                                    onSelectThemeMode = onSelectThemeMode
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                SettingsCockpitStyleRow(
                                    settings = settings,
                                    isCar = isCar,
                                    appearanceTint = appearanceTint,
                                    onSelectMotorTheme = onSelectMotorTheme,
                                    onSelectCarTheme = onSelectCarTheme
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
                            SettingsSectionHeader("INTERAKSI & PINTASAN · SETELAN PONSEL")
                            GroupedSettingsPanel {
                                SettingsInteractionControlsSection(
                                    settings = settings,
                                    isCar = isCar,
                                    appearanceTint = appearanceTint,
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
                                    icon = SettingsIcons.quickTile,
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


