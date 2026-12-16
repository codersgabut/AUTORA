package com.sarama.motor.ui.screens

import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarama.motor.BuildConfig
import com.sarama.motor.R
import com.sarama.motor.data.rememberBundledDrawableBitmap
import com.sarama.motor.network.ApkInstallLaunchResult
import com.sarama.motor.network.ApkUpdateInstaller
import com.sarama.motor.network.GitHubReleaseChecker
import com.sarama.motor.network.ReleaseCheckResult
import com.sarama.motor.ui.components.SaramaPageHeader
import com.sarama.motor.ui.theme.JetBrainsMonoFamily
import com.sarama.motor.ui.theme.StatusInfo
import com.sarama.motor.ui.theme.StatusInfoLight
import com.sarama.motor.ui.theme.StatusOnline
import com.sarama.motor.ui.theme.StatusOnlineLight
import com.sarama.motor.ui.theme.isCockpitDarkTheme
import com.sarama.motor.viewmodel.WifiMotorUiState
import kotlinx.coroutines.launch
import java.io.File


private val GuideHeroShape = RoundedCornerShape(24.dp)

private data class ReleaseCheckDisplay(
    val boxBg: Color,
    val statusColor: Color,
    val statusTitle: String,
    val statusDetail: String,
    val openUrl: String?
)


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideAndAboutScreen(
    modifier: Modifier = Modifier,
    uiState: WifiMotorUiState? = null,
    onOpenWifiProvisioning: (() -> Unit)? = null,
    onStartOtaUpdate: (ByteArray, String) -> Unit = { _, _ -> },
    onResetOtaState: () -> Unit = {},
    onSuppressNextBackgroundLock: () -> Unit = {},
    onVerifyOwnerPin: ((String, (Boolean) -> Unit) -> Unit)? = null,
    onVerifyOwnerPattern: ((String, (Boolean) -> Unit) -> Unit)? = null,
    onOpenPinSettings: () -> Unit = {}
) {
    val isCar = uiState?.isCarMode == true
    val activeGuideSteps = remember(isCar) { if (isCar) carUsageGuideSteps else usageGuideSteps }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var expandedStepId by remember { mutableStateOf("hotspot") }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var releaseCheckResult by remember(uiState?.availableAppUpdate) {
        mutableStateOf<ReleaseCheckResult?>(
            uiState?.availableAppUpdate?.let { ReleaseCheckResult.UpdateAvailable(it) }
        )
    }
    var isDownloadingApk by remember { mutableStateOf(false) }
    var apkDownloadProgress by remember { mutableIntStateOf(0) }
    var downloadedApkFile by remember { mutableStateOf<File?>(null) }
    var needsInstallPermission by remember { mutableStateOf(false) }
    var apkDownloadError by remember { mutableStateOf<String?>(null) }
    var showOtaDialog by remember { mutableStateOf(false) }
    var showOtaAuthGate by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    BackHandler(enabled = selectedTab != 0) {
        selectedTab = 0
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDark = isCockpitDarkTheme()
    val otaHistoryPrefs = remember(context) {
        context.getSharedPreferences("sarama_ota_history", Context.MODE_PRIVATE)
    }
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, needsInstallPermission, downloadedApkFile, releaseCheckResult) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && needsInstallPermission) {
                val releaseApkName = (releaseCheckResult as? ReleaseCheckResult.UpdateAvailable)
                    ?.release?.apkAssetName
                val readyApk = downloadedApkFile?.takeIf { ApkUpdateInstaller.isValidCachedApkFile(it) }
                    ?: ApkUpdateInstaller.findValidCachedApk(context, releaseApkName)
                if (readyApk != null && context.packageManager.canRequestPackageInstalls()) {
                    downloadedApkFile = readyApk
                    needsInstallPermission = false
                    apkDownloadError = null
                    onSuppressNextBackgroundLock()
                    when (val launch = ApkUpdateInstaller.launchApkInstaller(context, readyApk)) {
                        is ApkInstallLaunchResult.Launched -> Unit
                        is ApkInstallLaunchResult.NeedsInstallPermission -> needsInstallPermission = true
                        is ApkInstallLaunchResult.Error -> apkDownloadError = launch.message
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val connectedVariant = uiState?.resolvedConnectedOtaVariant
    val installedFwReleaseTag = remember(connectedVariant, uiState?.otaState?.succeeded, showOtaDialog) {
        connectedVariant?.let { otaHistoryPrefs.getString("installed_release_tag_${it.name}", null) }
    }

    fun requestOpenOtaDialog() {
        val settings = uiState?.settings
        val hasAppLock = settings?.hasAnyAppLockCredential == true
        val hasPinOrPattern = settings != null && (
            com.sarama.motor.data.LocalCryptoHelper.isValidStoredPin(settings.appPin) ||
                com.sarama.motor.data.LocalCryptoHelper.isValidStoredPattern(settings.appPattern)
            )
        val canUseBiometric = com.sarama.motor.network.BiometricAuthHelper.isBiometricOrDeviceCredentialAvailable(context)
        val allowFingerprint = settings?.fingerprintUnlockEnabled == true && canUseBiometric
        when {
            hasPinOrPattern && allowFingerprint -> {
                com.sarama.motor.network.BiometricAuthHelper.authenticate(
                    context = context,
                    title = "Verifikasi Pembaruan Perangkat",
                    subtitle = "Konfirmasi pemilik sebelum memperbarui firmware perangkat",
                    mode = com.sarama.motor.network.BiometricPromptMode.FINGERPRINT,
                    negativeButtonText = "Pakai Kunci Aplikasi",
                    onNegativeButton = { showOtaAuthGate = true },
                    onSuccess = {
                        onResetOtaState()
                        showOtaDialog = true
                    },
                    onError = { showOtaAuthGate = true }
                )
            }
            hasPinOrPattern -> showOtaAuthGate = true
            hasAppLock && allowFingerprint -> {
                com.sarama.motor.network.BiometricAuthHelper.authenticateWithDeviceCredential(
                    context = context,
                    title = "Verifikasi Pembaruan Perangkat",
                    subtitle = "Konfirmasi pemilik sebelum memperbarui firmware perangkat",
                    onSuccess = {
                        onResetOtaState()
                        showOtaDialog = true
                    },
                    onError = { showOtaAuthGate = true }
                )
            }
            hasAppLock -> showOtaAuthGate = true
            else -> {
                onResetOtaState()
                showOtaDialog = true
            }
        }
    }

    val hasCustomBg = com.sarama.motor.ui.components.LocalHasCustomBackground.current
    val cardBg = when {
        hasCustomBg && isDark -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.76f)
        hasCustomBg -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.84f)
        isDark -> MaterialTheme.colorScheme.surfaceContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val cardBorder = androidx.compose.foundation.BorderStroke(
        width = 1.dp,
        color = when {
            hasCustomBg && isDark -> Color.White.copy(alpha = 0.16f)
            hasCustomBg -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            isDark -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.52f)
        }
    )
    val creatorName = "Ahmad Nurdin (SaramaByteCraft)"
    val creatorEmail = "codersgabut@gmail.com"
    val whatsappUrl = "https://wa.me/62811361414"
    val telegramUrl = "https://t.me/SaramaByteCraft"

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
            item(key = "guide_header") {
                SaramaPageHeader(
                    title = if (selectedTab == 1) "Tentang" else "Panduan",
                    subtitle = when {
                        selectedTab == 1 && isCar -> "Informasi aplikasi AUTORA PRO, pembaruan & layanan resmi."
                        selectedTab == 1 -> "Informasi aplikasi Bikora SmartKey, pembaruan & layanan resmi."
                        isCar -> "Langkah cepat pemasangan AUTORA PRO mobil & dukungan resmi."
                        else -> "Langkah cepat pemasangan SmartKey motor & dukungan resmi."
                    },
                    isCarMode = isCar,
                    isConnected = uiState?.isModuleConnected
                )
            }

            item(key = "guide_tabs") {
                    val tabs = listOf("Panduan", "Tentang")
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("segmented_guide_about_tabs")
                    ) {
                        tabs.forEachIndexed { index, label ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                icon = {},
                                modifier = Modifier.testTag("tab_guide_about_$index")
                            ) {
                                Text(label, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }

                when (selectedTab) {
                    0 -> {
                        item(key = "guide_hero_header") {
                            val heroTint = MaterialTheme.colorScheme.primaryContainer
                            val heroBrush = remember(heroTint) {
                                Brush.horizontalGradient(
                                    listOf(
                                        heroTint.copy(alpha = 0.65f),
                                        Color.Transparent
                                    )
                                )
                            }
                            Surface(
                                shape = GuideHeroShape,
                                color = cardBg,
                                tonalElevation = if (hasCustomBg) 0.dp else if (isDark) 1.dp else 0.dp,
                                shadowElevation = 0.dp,
                                border = cardBorder,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(heroBrush)
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                                    androidx.compose.foundation.layout.FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = CircleShape
                                        ) {
                                            Text(
                                                text = if (isCar) "PANDUAN MOBIL" else "PANDUAN MOTOR",
                                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                            )
                                        }
                                        val hotspotBadgeTint = if (isDark) StatusOnline else StatusOnlineLight
                                        Surface(
                                            color = hotspotBadgeTint.copy(alpha = 0.16f),
                                            shape = CircleShape
                                        ) {
                                            Text(
                                                text = if (isCar) "WIFI & BLUETOOTH" else "HOTSPOT HP • BLUETOOTH",
                                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.7.sp),
                                                fontWeight = FontWeight.Bold,
                                                color = hotspotBadgeTint,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (isCar) "Mulai Cepat AUTORA PRO" else "Mulai Cepat Bikora SmartKey",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isCar) {
                                            "5 langkah ringkas dari pemasangan awal perangkat AUTORA PRO hingga kendali Kunci Sentral, Kelistrikan Kabin, dan Hidup/Mati Mesin harian."
                                        } else {
                                            "5 langkah ringkas dari pemasangan awal perangkat baru hingga kendali harian, Remote Fisik, dan penghematan aki."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        activeGuideSteps.forEach { step ->
                            item(key = "guide_step_${step.id}") {
                                val isExpanded = expandedStepId == step.id
                                PremiumGuideStepCard(
                                    step = step,
                                    isExpanded = isExpanded,
                                    onToggle = {
                                        expandedStepId = if (isExpanded) "" else step.id
                                    },
                                    actionLabel = if (step.id == "hotspot" && onOpenWifiProvisioning != null) {
                                        "Buka Pengaturan WiFi"
                                    } else {
                                        null
                                    },
                                    onActionClick = if (step.id == "hotspot") onOpenWifiProvisioning else null
                                )
                            }
                        }

                    }

                    1 -> {
                        item(key = "creator_hero_panel") {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = cardBg,
                                tonalElevation = if (isDark) 1.dp else 0.dp,
                                shadowElevation = 0.dp,
                                border = cardBorder,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    val creatorIconBitmap by rememberBundledDrawableBitmap(
                                        resId = R.drawable.img_bikora_icon_1795961064828,
                                        maxDimension = 256
                                    )
                                    if (creatorIconBitmap != null) {
                                        Image(
                                            bitmap = creatorIconBitmap!!,
                                            contentDescription = "Ikon Bikora SmartKey",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = com.sarama.motor.ui.components.SaramaDesignTokens.filledVehicleIcon(isCar),
                                                contentDescription = "Ikon Bikora SmartKey",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        com.sarama.motor.ui.components.AnimatedSaramaBrandTitle(
                                            text = if (isCar) "AUTORA PRO" else "BIKORA SMARTKEY",
                                            style = MaterialTheme.typography.titleMedium,
                                            baseColor = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Start
                                        )
                                        Text(
                                            text = if (isCar) {
                                                "Kendali Kunci Mobil Pintar • v${BuildConfig.VERSION_NAME}"
                                            } else {
                                                "Kendali Kunci Motor Pintar • v${BuildConfig.VERSION_NAME}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = creatorName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "creator_info_panel") {
                            val onlineTint = if (isDark) StatusOnline else StatusOnlineLight
                            val isModuleConn = uiState?.isModuleConnected == true
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = cardBg,
                                tonalElevation = if (isDark) 1.dp else 0.dp,
                                shadowElevation = 0.dp,
                                border = cardBorder,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "VERSI & PEMBARUAN",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    val liveFwVer = uiState?.espHandshakeConfig?.firmwareVersion?.takeIf { it.isNotBlank() }
                                    val effectiveFwVer = GitHubReleaseChecker.resolveEffectiveFirmwareReleaseVersion(
                                        moduleFirmwareVersion = liveFwVer,
                                        installedReleaseTag = installedFwReleaseTag
                                    )
                                    val fwDisplayValue = GitHubReleaseChecker.formatFirmwareDisplayVersion(
                                        moduleFirmwareVersion = liveFwVer,
                                        installedReleaseTag = installedFwReleaseTag
                                    ) ?: if (isModuleConn) "Terhubung" else "—"
                                    val fwSubLabel = when {
                                        connectedVariant != null -> connectedVariant.productSeries
                                        isModuleConn -> "Perangkat aktif"
                                        else -> "Belum terhubung"
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLowest,
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.35f else 0.28f)
                                            ),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary)
                                                    )
                                                    Text(
                                                        text = "Versi Aplikasi",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text(
                                                    text = "v${BuildConfig.VERSION_NAME}",
                                                    fontFamily = JetBrainsMonoFamily,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "Aplikasi Android",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLowest,
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isModuleConn) {
                                                    onlineTint.copy(alpha = if (isDark) 0.45f else 0.40f)
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                                }
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { requestOpenOtaDialog() }
                                                .testTag("tile_ota_firmware_update")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(if (isModuleConn) onlineTint else MaterialTheme.colorScheme.outline)
                                                    )
                                                    Text(
                                                        text = "Versi Perangkat",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text(
                                                    text = fwDisplayValue,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isModuleConn) {
                                                        MaterialTheme.colorScheme.onSurface
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = fwSubLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isModuleConn) onlineTint else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            if (!isCheckingUpdate && !isDownloadingApk) {
                                                isCheckingUpdate = true
                                                releaseCheckResult = null
                                                downloadedApkFile = null
                                                needsInstallPermission = false
                                                apkDownloadError = null
                                                apkDownloadProgress = 0
                                                coroutineScope.launch {
                                                    releaseCheckResult = GitHubReleaseChecker.checkLatestRelease(
                                                        BuildConfig.VERSION_NAME
                                                    )
                                                    isCheckingUpdate = false
                                                }
                                            }
                                        },
                                        enabled = !isCheckingUpdate && !isDownloadingApk,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("btn_check_github_update")
                                    ) {
                                        if (isCheckingUpdate) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.Refresh,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isCheckingUpdate) "Memeriksa Pembaruan..." else "Periksa Pembaruan",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                    releaseCheckResult?.let { result ->
                                        val okAccent = if (isDark) StatusOnline else StatusOnlineLight
                                        val infoAccent = if (isDark) StatusInfo else StatusInfoLight
                                        val latestRelease = when (result) {
                                            is ReleaseCheckResult.UpdateAvailable -> result.release
                                            is ReleaseCheckResult.UpToDate -> result.release
                                            is ReleaseCheckResult.Error -> null
                                        }
                                        val updateApkUrl = (result as? ReleaseCheckResult.UpdateAvailable)
                                            ?.release?.apkDownloadUrl
                                            ?.takeIf { ApkUpdateInstaller.isTrustedApkDownloadUrl(it) }
                                        val updateApkName = (result as? ReleaseCheckResult.UpdateAvailable)
                                            ?.release?.apkAssetName
                                        val fwAssetForConnected = if (latestRelease != null && connectedVariant != null) {
                                            latestRelease.firmwareFor(connectedVariant)
                                        } else {
                                            null
                                        }
                                        val targetFwVer = if (latestRelease != null && connectedVariant != null) {
                                            latestRelease.firmwareVersionFor(connectedVariant)
                                        } else {
                                            latestRelease?.normalizedVersion
                                        }
                                        val targetFwLabel = targetFwVer?.let { "v$it" } ?: latestRelease?.tagName.orEmpty()
                                        val isFwUpToDate = targetFwVer != null &&
                                            !effectiveFwVer.isNullOrBlank() &&
                                            !GitHubReleaseChecker.isNewerVersion(targetFwVer, effectiveFwVer)
                                        val display = when (result) {
                                            is ReleaseCheckResult.UpdateAvailable -> {
                                                ReleaseCheckDisplay(
                                                    boxBg = infoAccent.copy(alpha = 0.12f),
                                                    statusColor = infoAccent,
                                                    statusTitle = "Pembaruan Aplikasi Tersedia (v${result.release.normalizedVersion})",
                                                    statusDetail = "Versi baru v${result.release.normalizedVersion} siap diunduh (saat ini v${BuildConfig.VERSION_NAME}).",
                                                    openUrl = result.release.releaseUrl
                                                )
                                            }
                                            is ReleaseCheckResult.UpToDate -> {
                                                ReleaseCheckDisplay(
                                                    boxBg = okAccent.copy(alpha = 0.12f),
                                                    statusColor = okAccent,
                                                    statusTitle = "Aplikasi Sudah Versi Terbaru",
                                                    statusDetail = "Aplikasi sudah menggunakan versi terbaru (v${BuildConfig.VERSION_NAME}).",
                                                    openUrl = result.release.releaseUrl
                                                )
                                            }
                                            is ReleaseCheckResult.Error -> {
                                                ReleaseCheckDisplay(
                                                    boxBg = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                                    statusColor = MaterialTheme.colorScheme.error,
                                                    statusTitle = "Gagal Memeriksa Pembaruan",
                                                    statusDetail = result.message,
                                                    openUrl = null
                                                )
                                            }
                                        }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(display.boxBg)
                                                .padding(12.dp)
                                                .testTag("card_github_update_result"),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = display.statusTitle,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = display.statusColor
                                            )
                                            Text(
                                                text = display.statusDetail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (isDownloadingApk) {
                                                LinearProgressIndicator(
                                                    progress = { (apkDownloadProgress / 100f).coerceIn(0f, 1f) },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(6.dp)
                                                        .clip(RoundedCornerShape(4.dp))
                                                )
                                                Text(
                                                    text = "Mengunduh pembaruan... $apkDownloadProgress%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            apkDownloadError?.let { errMsg ->
                                                Text(
                                                    text = errMsg,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            }
                                            if (needsInstallPermission) {
                                                Text(
                                                    text = "Aktifkan izin \"Izinkan dari sumber ini\" untuk Bikora, lalu kembali dan ketuk Pasang Sekarang.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                OutlinedButton(
                                                    onClick = {
                                                        onSuppressNextBackgroundLock()
                                                        if (!ApkUpdateInstaller.openUnknownSourcesSettings(context)) {
                                                            Toast.makeText(
                                                                context,
                                                                "Buka Setelan HP → Aplikasi → Bikora → Pasang aplikasi tidak dikenal.",
                                                                Toast.LENGTH_LONG
                                                            ).show()
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("btn_open_install_permission")
                                                ) {
                                                    Text("Buka Izin Pemasangan", style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                            if (updateApkUrl != null) {
                                                val cachedReady = downloadedApkFile?.takeIf { ApkUpdateInstaller.isValidCachedApkFile(it) }
                                                    ?: ApkUpdateInstaller.findValidCachedApk(context, updateApkName)
                                                FilledTonalButton(
                                                    onClick = {
                                                        if (cachedReady != null) {
                                                            downloadedApkFile = cachedReady
                                                            onSuppressNextBackgroundLock()
                                                            when (val launch = ApkUpdateInstaller.launchApkInstaller(context, cachedReady)) {
                                                                is ApkInstallLaunchResult.Launched -> {
                                                                    needsInstallPermission = false
                                                                    apkDownloadError = null
                                                                }
                                                                is ApkInstallLaunchResult.NeedsInstallPermission -> {
                                                                    needsInstallPermission = true
                                                                    apkDownloadError = null
                                                                }
                                                                is ApkInstallLaunchResult.Error -> {
                                                                    apkDownloadError = launch.message
                                                                }
                                                            }
                                                        } else if (!isDownloadingApk) {
                                                            isDownloadingApk = true
                                                            apkDownloadProgress = 0
                                                            apkDownloadError = null
                                                            needsInstallPermission = false
                                                            coroutineScope.launch {
                                                                val dlResult = ApkUpdateInstaller.downloadApk(
                                                                    context = context,
                                                                    downloadUrl = updateApkUrl,
                                                                    fileName = updateApkName,
                                                                    userAgentVersion = BuildConfig.VERSION_NAME,
                                                                    onProgress = { pct -> apkDownloadProgress = pct }
                                                                )
                                                                isDownloadingApk = false
                                                                dlResult.onSuccess { file ->
                                                                    downloadedApkFile = file
                                                                    onSuppressNextBackgroundLock()
                                                                    when (val launch = ApkUpdateInstaller.launchApkInstaller(context, file)) {
                                                                        is ApkInstallLaunchResult.Launched -> {
                                                                            needsInstallPermission = false
                                                                        }
                                                                        is ApkInstallLaunchResult.NeedsInstallPermission -> {
                                                                            needsInstallPermission = true
                                                                        }
                                                                        is ApkInstallLaunchResult.Error -> {
                                                                            apkDownloadError = launch.message
                                                                        }
                                                                    }
                                                                }.onFailure { err ->
                                                                    apkDownloadError = err.message
                                                                        ?: "Gagal mengunduh pembaruan. Pastikan koneksi internet aktif."
                                                                }
                                                            }
                                                        }
                                                    },
                                                    enabled = !isDownloadingApk,
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("btn_download_install_apk")
                                                ) {
                                                    Text(
                                                        text = when {
                                                            isDownloadingApk -> "Mengunduh... $apkDownloadProgress%"
                                                            cachedReady != null -> "Pasang Sekarang"
                                                            else -> "Unduh & Pasang Aplikasi"
                                                        },
                                                        style = MaterialTheme.typography.labelMedium
                                                    )
                                                }
                                            }
                                            if (latestRelease != null) {
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                                val fwStatusTitle = when {
                                                    connectedVariant == null -> "Perangkat Kendaraan (Belum Terhubung)"
                                                    isFwUpToDate -> "Perangkat Sudah Versi Terbaru ($targetFwLabel)"
                                                    fwAssetForConnected != null -> "Pembaruan Perangkat Tersedia ($targetFwLabel)"
                                                    else -> "Pembaruan Belum Tersedia untuk ${connectedVariant.productSeries}"
                                                }
                                                val fwStatusColor = when {
                                                    connectedVariant == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                                    isFwUpToDate -> okAccent
                                                    fwAssetForConnected != null -> infoAccent
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                                Text(
                                                    text = fwStatusTitle,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = fwStatusColor
                                                )
                                                Text(
                                                    text = when {
                                                        connectedVariant == null -> "Hubungkan perangkat agar aplikasi mencocokkan pembaruan khusus seri perangkat Anda secara otomatis."
                                                        isFwUpToDate -> "Perangkat ${connectedVariant.displayLabel} sudah menggunakan versi terbaru ($targetFwLabel)."
                                                        fwAssetForConnected != null -> "Siap diperbarui untuk ${connectedVariant.displayLabel}."
                                                        else -> "Rilis ${latestRelease.tagName} belum menyertakan pembaruan untuk seri perangkat ini."
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                if (connectedVariant != null && fwAssetForConnected != null && !isFwUpToDate) {
                                                    FilledTonalButton(
                                                        onClick = { requestOpenOtaDialog() },
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .minimumInteractiveComponentSize()
                                                            .testTag("btn_update_firmware_unified")
                                                    ) {
                                                        Text(
                                                            text = "Perbarui Perangkat ($targetFwLabel)",
                                                            style = MaterialTheme.typography.labelMedium
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "creator_support_panel") {
                            val waAccent = if (isDark) StatusOnline else StatusOnlineLight
                            val tgAccent = if (isDark) StatusInfo else StatusInfoLight
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = cardBg,
                                tonalElevation = if (isDark) 1.dp else 0.dp,
                                shadowElevation = 0.dp,
                                border = cardBorder,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.SupportAgent,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "LAYANAN & KONTAK RESMI",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = waAccent.copy(alpha = if (isDark) 0.14f else 0.10f),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                waAccent.copy(alpha = if (isDark) 0.42f else 0.35f)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    openExternalSupportUrl(
                                                        context = context,
                                                        url = whatsappUrl,
                                                        channelName = "WhatsApp"
                                                    )
                                                }
                                                .minimumInteractiveComponentSize()
                                                .testTag("btn_creator_whatsapp")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Chat,
                                                    contentDescription = "WhatsApp",
                                                    tint = waAccent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "WhatsApp",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1
                                                    )
                                                    Text(
                                                        text = "Bantuan cepat",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = waAccent,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = tgAccent.copy(alpha = if (isDark) 0.14f else 0.10f),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                tgAccent.copy(alpha = if (isDark) 0.42f else 0.35f)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    openExternalSupportUrl(
                                                        context = context,
                                                        url = telegramUrl,
                                                        channelName = "Telegram"
                                                    )
                                                }
                                                .minimumInteractiveComponentSize()
                                                .testTag("btn_creator_telegram")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                                    contentDescription = "Telegram",
                                                    tint = tgAccent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Telegram",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1
                                                    )
                                                    Text(
                                                        text = "Dukungan resmi",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = tgAccent,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                    CreatorDetailRow(
                                        icon = Icons.Filled.Email,
                                        label = "Surel Kontak",
                                        value = creatorEmail,
                                        monospace = true,
                                        testTagName = "btn_creator_email",
                                        onClick = {
                                            openEmailClient(
                                                context = context,
                                                email = creatorEmail
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "guide_bottom_spacer") {
                    Spacer(modifier = Modifier.height(12.dp))
                }
        }
    }

    if (showOtaDialog && uiState != null) {
        OtaFirmwareDialog(
            isModuleConnected = uiState.isModuleConnected,
            ignitionOn = uiState.ignitionOn,
            lockModeAman = uiState.lockModeAman,
            activeIp = uiState.selectedMotor?.ipAddress ?: uiState.settings.activeIp,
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

    if (showOtaAuthGate && uiState != null) {
        OwnerSecurityAuthGateDialog(
            featureName = "Pembaruan Perangkat",
            actionButtonLabel = "Lanjutkan",
            expectedPin = uiState.settings.appPin,
            expectedPattern = uiState.settings.appPattern,
            biometricLockEnabled = uiState.settings.fingerprintUnlockEnabled,
            preferredLockMethod = uiState.settings.effectivePrimaryLockMethod,
            failedAttempts = uiState.lockFailedAttempts,
            lockoutUntilElapsedMs = uiState.lockoutUntilElapsedMs,
            onVerifyPin = onVerifyOwnerPin,
            onVerifyPattern = onVerifyOwnerPattern,
            onVerified = {
                showOtaAuthGate = false
                onResetOtaState()
                showOtaDialog = true
            },
            onOpenPinSettings = {
                showOtaAuthGate = false
                onOpenPinSettings()
            },
            onDismiss = { showOtaAuthGate = false }
        )
    }
}

