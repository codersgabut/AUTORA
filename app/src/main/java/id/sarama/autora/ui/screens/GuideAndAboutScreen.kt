package id.sarama.autora.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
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
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.BuildConfig
import id.sarama.autora.R
import id.sarama.autora.data.rememberBundledDrawableBitmap
import id.sarama.autora.network.ApkUpdateInstaller
import id.sarama.autora.network.GitHubReleaseChecker
import id.sarama.autora.network.ReleaseCheckResult
import id.sarama.autora.ui.components.InAppUpdateSheet
import id.sarama.autora.ui.components.SaramaPageHeader
import id.sarama.autora.ui.theme.JetBrainsMonoFamily
import id.sarama.autora.ui.theme.StatusInfo
import id.sarama.autora.ui.theme.StatusInfoLight
import id.sarama.autora.ui.theme.StatusOnline
import id.sarama.autora.ui.theme.StatusOnlineLight
import id.sarama.autora.ui.theme.isCockpitDarkTheme
import id.sarama.autora.viewmodel.WifiMotorUiState
import kotlinx.coroutines.launch


private val GuideHeroShape = id.sarama.autora.ui.components.SaramaDesignTokens.CardShape

private data class ReleaseCheckDisplay(
    val boxBg: Color,
    val statusColor: Color,
    val statusTitle: String,
    val statusDetail: String
)


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideAndAboutScreen(
    modifier: Modifier = Modifier,
    uiState: WifiMotorUiState? = null,
    onOpenWifiProvisioning: (() -> Unit)? = null,
    onOpenFirmwareUpdate: () -> Unit = {},
    onSuppressNextBackgroundLock: () -> Unit = {}
) {
    val isCar = uiState?.isCarMode == true
    val activeGuideCategories = remember(isCar) { if (isCar) carGuideCategories else motorGuideCategories }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var expandedCategoryId by remember(isCar) { mutableStateOf<String?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var releaseCheckResult by remember(uiState?.availableAppUpdate) {
        mutableStateOf<ReleaseCheckResult?>(
            uiState?.availableAppUpdate?.let { ReleaseCheckResult.UpdateAvailable(it) }
        )
    }
    var showAppUpdateSheet by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    BackHandler(enabled = selectedTab != 0) {
        selectedTab = 0
    }

    val context = LocalContext.current
    val isDark = isCockpitDarkTheme()
    val otaHistoryPrefs = remember(context) {
        context.getSharedPreferences("sarama_ota_history", Context.MODE_PRIVATE)
    }
    val connectedVariant = uiState?.resolvedConnectedOtaVariant
    val installedFwReleaseTag = remember(connectedVariant, uiState?.otaState?.succeeded) {
        connectedVariant?.let { otaHistoryPrefs.getString("installed_release_tag_${it.name}", null) }
    }

    val hasCustomBg = id.sarama.autora.ui.components.LocalHasCustomBackground.current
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
    val creatorName = "SaramaByteCraft"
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
                        selectedTab == 1 && isCar -> "Informasi aplikasi Autora - Mobil, pembaruan & layanan resmi."
                        selectedTab == 1 -> "Informasi aplikasi Autora - Motor, pembaruan & layanan resmi."
                        isCar -> "Langkah cepat pemasangan Autora - Mobil & dukungan resmi."
                        else -> "Langkah cepat pemasangan Autora - Motor & dukungan resmi."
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (index == 0) Icons.AutoMirrored.Filled.MenuBook else Icons.Filled.Info,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(label, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
                                }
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
                                                text = "HOTSPOT PONSEL • BLUETOOTH",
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
                                        text = if (isCar) "Panduan Autora - Mobil" else "Panduan Autora - Motor",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Ketuk kategori di bawah untuk melihat panduan penggunaan.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        activeGuideCategories.forEach { category ->
                            item(key = "guide_category_${category.id}") {
                                val isExpanded = expandedCategoryId == category.id
                                GuideCategoryAccordionCard(
                                    category = category,
                                    isExpanded = isExpanded,
                                    onToggle = {
                                        expandedCategoryId = if (isExpanded) null else category.id
                                    },
                                    actionLabel = if (category.showWifiAction && onOpenWifiProvisioning != null) {
                                        "Pasangkan Perangkat"
                                    } else {
                                        null
                                    },
                                    onActionClick = if (category.showWifiAction) onOpenWifiProvisioning else null
                                )
                            }
                        }

                    }

                    1 -> {
                        item(key = "creator_hero_panel") {
                            val accent = MaterialTheme.colorScheme.primary
                            val heroBrush = remember(accent, isDark) {
                                Brush.verticalGradient(
                                    colors = listOf(
                                        accent.copy(alpha = if (isDark) 0.16f else 0.09f),
                                        Color.Transparent
                                    )
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(24.dp),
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
                                        .padding(horizontal = 20.dp, vertical = 22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val creatorIconBitmap by rememberBundledDrawableBitmap(
                                        resId = R.drawable.ic_autora_app_logo,
                                        maxDimension = 256
                                    )
                                    val iconBmp = creatorIconBitmap
                                    if (iconBmp != null) {
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = Color(0xFF09111C),
                                            border = androidx.compose.foundation.BorderStroke(
                                                width = 1.5.dp,
                                                color = accent.copy(alpha = if (isDark) 0.55f else 0.35f)
                                            ),
                                            modifier = Modifier.size(68.dp)
                                        ) {
                                            Image(
                                                bitmap = iconBmp,
                                                contentDescription = "Ikon Autora",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(68.dp)
                                                .clip(RoundedCornerShape(20.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = id.sarama.autora.ui.components.SaramaDesignTokens.filledVehicleIcon(isCar),
                                                contentDescription = "Ikon Autora",
                                                tint = accent,
                                                modifier = Modifier.size(34.dp)
                                            )
                                        }
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (isCar) "Autora - Mobil" else "Autora - Motor",
                                            style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 0.6.sp),
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = if (isCar) "Sistem Kendali Kunci Mobil Pintar" else "Sistem Kendali Kunci Motor Pintar",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (isDark) 0.65f else 0.85f)
                                        ) {
                                            Text(
                                                text = creatorName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "creator_info_panel") {
                            val onlineTint = if (isDark) StatusOnline else StatusOnlineLight
                            val isModuleConn = uiState?.isModuleConnected == true
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = cardBg,
                                tonalElevation = if (hasCustomBg) 0.dp else if (isDark) 1.dp else 0.dp,
                                shadowElevation = 0.dp,
                                border = cardBorder,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "VERSI & PEMBARUAN",
                                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val liveFwVer = uiState?.espHandshakeConfig?.firmwareVersion?.takeIf { it.isNotBlank() }
                                    val effectiveFwVer = GitHubReleaseChecker.resolveEffectiveFirmwareReleaseVersion(
                                        moduleFirmwareVersion = liveFwVer,
                                        installedReleaseTag = installedFwReleaseTag
                                    )
                                    val fwDisplayValue = GitHubReleaseChecker.formatFirmwareDisplayVersion(
                                        moduleFirmwareVersion = liveFwVer,
                                        installedReleaseTag = installedFwReleaseTag
                                    ) ?: if (isModuleConn) "Aktif" else "—"
                                    val fwSubLabel = when {
                                        connectedVariant != null -> connectedVariant.productSeries
                                        isModuleConn -> "Perangkat aktif"
                                        else -> "Belum terhubung"
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLowest,
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.30f else 0.22f)
                                            ),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary)
                                                    )
                                                    Text(
                                                        text = "Aplikasi",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text(
                                                    text = "v${BuildConfig.VERSION_NAME}",
                                                    fontFamily = JetBrainsMonoFamily,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "Android",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLowest,
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isModuleConn) {
                                                    onlineTint.copy(alpha = if (isDark) 0.42f else 0.36f)
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
                                                }
                                            ),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(if (isModuleConn) onlineTint else MaterialTheme.colorScheme.outline)
                                                    )
                                                    Text(
                                                        text = "Perangkat",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text(
                                                    text = fwDisplayValue,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    style = MaterialTheme.typography.titleMedium,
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
                                    val rawSerial = (uiState?.selectedMotor?.serialNumber?.takeIf { it.isNotBlank() }
                                        ?: uiState?.settings?.deviceSerial.orEmpty()).trim()
                                    val maskedId = if (rawSerial.length >= 4) {
                                        "••••${rawSerial.takeLast(4).uppercase()}"
                                    } else {
                                        "Belum terdaftar"
                                    }
                                    val supportSummary = "Autora ${if (isCar) "Mobil" else "Motor"} v${BuildConfig.VERSION_NAME} | Perangkat: $fwSubLabel ($fwDisplayValue) | ID: $maskedId"
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (isDark) 0.45f else 0.65f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                clipboard?.setPrimaryClip(ClipData.newPlainText("Info Sistem Autora", supportSummary))
                                                Toast.makeText(context, "Info sistem disalin untuk dukungan teknis", Toast.LENGTH_SHORT).show()
                                            }
                                            .testTag("btn_copy_system_info")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = SettingsIcons.deviceTab,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Info Perangkat",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "$fwSubLabel • ID $maskedId",
                                                    fontFamily = JetBrainsMonoFamily,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Filled.ContentCopy,
                                                contentDescription = "Salin info sistem",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            if (!isCheckingUpdate) {
                                                isCheckingUpdate = true
                                                releaseCheckResult = null
                                                coroutineScope.launch {
                                                    releaseCheckResult = GitHubReleaseChecker.checkLatestRelease(
                                                        BuildConfig.VERSION_NAME
                                                    )
                                                    isCheckingUpdate = false
                                                }
                                            }
                                        },
                                        enabled = !isCheckingUpdate,
                                        shape = RoundedCornerShape(14.dp),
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
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (isCheckingUpdate) "Memeriksa Pembaruan..." else "Periksa Pembaruan",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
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
                                                    statusTitle = "Tersedia Versi Baru v${result.release.normalizedVersion}",
                                                    statusDetail = "Siap diunduh dan dipasang (saat ini v${BuildConfig.VERSION_NAME})."
                                                )
                                            }
                                            is ReleaseCheckResult.UpToDate -> {
                                                ReleaseCheckDisplay(
                                                    boxBg = okAccent.copy(alpha = 0.12f),
                                                    statusColor = okAccent,
                                                    statusTitle = "Sudah Versi Terbaru",
                                                    statusDetail = "Autora v${BuildConfig.VERSION_NAME} adalah versi terkini."
                                                )
                                            }
                                            is ReleaseCheckResult.Error -> {
                                                ReleaseCheckDisplay(
                                                    boxBg = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                                    statusColor = MaterialTheme.colorScheme.error,
                                                    statusTitle = "Gagal Memeriksa",
                                                    statusDetail = result.message
                                                )
                                            }
                                        }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(display.boxBg)
                                                .padding(12.dp)
                                                .testTag("card_github_update_result"),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(display.statusColor)
                                                )
                                                Text(
                                                    text = display.statusTitle,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = display.statusColor
                                                )
                                            }
                                            Text(
                                                text = display.statusDetail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (updateApkUrl != null) {
                                                FilledTonalButton(
                                                    onClick = { showAppUpdateSheet = true },
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("btn_download_install_apk")
                                                ) {
                                                    Text(
                                                        text = "Perbarui Aplikasi",
                                                        style = MaterialTheme.typography.labelMedium
                                                    )
                                                }
                                            }
                                            if (latestRelease != null && connectedVariant != null) {
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                                val fwStatusTitle = when {
                                                    isFwUpToDate -> "Perangkat Lunak Terbaru ($targetFwLabel)"
                                                    fwAssetForConnected != null -> "Pembaruan Perangkat Lunak Tersedia ($targetFwLabel)"
                                                    else -> "Belum Tersedia untuk ${connectedVariant.productSeries}"
                                                }
                                                val fwStatusColor = when {
                                                    isFwUpToDate -> okAccent
                                                    fwAssetForConnected != null -> infoAccent
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(7.dp)
                                                            .clip(CircleShape)
                                                            .background(fwStatusColor)
                                                    )
                                                    Text(
                                                        text = fwStatusTitle,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = fwStatusColor
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    val canUpdateVehicleFw = uiState?.isModuleConnected == true
                                    OutlinedButton(
                                        onClick = onOpenFirmwareUpdate,
                                        enabled = canUpdateVehicleFw,
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .alpha(if (canUpdateVehicleFw) 1f else 0.56f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("btn_update_firmware_unified")
                                    ) {
                                        Text(
                                            text = "Perbarui Perangkat Lunak Kendaraan",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                    if (!canUpdateVehicleFw) {
                                        Text(
                                            text = "Hubungkan ${if (isCar) "mobil" else "motor"} terlebih dahulu untuk memperbarui perangkat lunak.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "creator_support_panel") {
                            val waAccent = if (isDark) StatusOnline else StatusOnlineLight
                            val tgAccent = if (isDark) StatusInfo else StatusInfoLight
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = cardBg,
                                tonalElevation = if (hasCustomBg) 0.dp else if (isDark) 1.dp else 0.dp,
                                shadowElevation = 0.dp,
                                border = cardBorder,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.SupportAgent,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "BANTUAN & KONTAK",
                                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = waAccent.copy(alpha = if (isDark) 0.14f else 0.09f),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                waAccent.copy(alpha = if (isDark) 0.40f else 0.32f)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(14.dp))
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
                                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(waAccent.copy(alpha = 0.18f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.Chat,
                                                        contentDescription = "WhatsApp",
                                                        tint = waAccent,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "WhatsApp",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1
                                                    )
                                                    Text(
                                                        text = "Respons cepat",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = waAccent,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = tgAccent.copy(alpha = if (isDark) 0.14f else 0.09f),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                tgAccent.copy(alpha = if (isDark) 0.40f else 0.32f)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(14.dp))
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
                                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(tgAccent.copy(alpha = 0.18f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                                        contentDescription = "Telegram",
                                                        tint = tgAccent,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Telegram",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1
                                                    )
                                                    Text(
                                                        text = "Kanal resmi",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = tgAccent,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                    CreatorDetailRow(
                                        icon = Icons.Filled.Email,
                                        label = "Email",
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

                        item(key = "creator_footer") {
                            Text(
                                text = "Autora SmartKey • © 2026–2027 SaramaByteCraft",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                            )
                        }
                    }
                }

                item(key = "guide_bottom_spacer") {
                    Spacer(modifier = Modifier.height(12.dp))
                }
        }
    }

    val appUpdateRelease = (releaseCheckResult as? ReleaseCheckResult.UpdateAvailable)?.release
    if (showAppUpdateSheet && appUpdateRelease != null) {
        InAppUpdateSheet(
            release = appUpdateRelease,
            onSuppressNextBackgroundLock = onSuppressNextBackgroundLock,
            onDismiss = { showAppUpdateSheet = false }
        )
    }
}

