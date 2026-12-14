package com.sarama.motor.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarama.motor.data.VehicleMode
import com.sarama.motor.data.rememberBundledDrawableBitmap
import com.sarama.motor.data.rememberMotorPhotoBitmap
import com.sarama.motor.ui.theme.ChakraPetchFamily
import com.sarama.motor.ui.theme.JetBrainsMonoFamily
import com.sarama.motor.ui.theme.LocalCockpitDesignTokens
import com.sarama.motor.viewmodel.WifiMotorUiState
import java.io.File
import java.util.Locale

@Immutable
internal data class GlowingCockpitPalette(
    val isDark: Boolean,
    val shellBgTop: Color,
    val shellBgBottom: Color,
    val cardBg: Color,
    val cardBorder: Color,
    val inkPrimary: Color,
    val inkMuted: Color,
    val themeAccent: Color,
    val neonGreen: Color,
    val neonCyan: Color,
    val neonRed: Color,
    val neonAmber: Color,
    val neonGold: Color
)

@Composable
internal fun rememberGlowingCockpitPalette(): GlowingCockpitPalette {
    val tokens = LocalCockpitDesignTokens.current
    val cs = MaterialTheme.colorScheme
    val isDark = tokens.isDark
    return remember(isDark, tokens.accentGlow, cs.surfaceContainer, cs.background) {
        if (isDark) {
            GlowingCockpitPalette(
                isDark = true,
                shellBgTop = Color(0xFF0A0F16),
                shellBgBottom = Color(0xFF0E1621),
                cardBg = Color(0xFF121C28),
                cardBorder = Color(0x2894A3B8),
                inkPrimary = Color(0xFFF1F5F9),
                inkMuted = Color(0xFF94A3B8),
                themeAccent = tokens.accentGlow,
                neonGreen = Color(0xFF10E88A),
                neonCyan = Color(0xFF00D8FF),
                neonRed = Color(0xFFFF3B5C),
                neonAmber = Color(0xFFFF9F1C),
                neonGold = Color(0xFFFACC15)
            )
        } else {
            GlowingCockpitPalette(
                isDark = false,
                shellBgTop = cs.surfaceContainerLow,
                shellBgBottom = cs.surfaceContainer,
                cardBg = Color(0xFFFFFFFF),
                cardBorder = cs.outlineVariant.copy(alpha = 0.85f),
                inkPrimary = Color(0xFF0B1320),
                inkMuted = Color(0xFF475569),
                themeAccent = tokens.accentGlow,
                neonGreen = Color(0xFF059669),
                neonCyan = Color(0xFF0284C7),
                neonRed = Color(0xFFDC2626),
                neonAmber = Color(0xFFD97706),
                neonGold = Color(0xFFCA8A04)
            )
        }
    }
}

/**
 * Multi-layered glowing circular automotive ring button (Emerald / Cyan / Crimson).
 * Faithful to the glowing semantic ring controls in all 8 Sarama cockpit references,
 * with crisp high-contrast Light Mode adaptation.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun GlowingRingControl(
    label: String,
    @DrawableRes iconRes: Int,
    glowColor: Color,
    isActive: Boolean,
    palette: GlowingCockpitPalette,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    subtitle: String? = null,
    ringSize: Dp = 92.dp,
    iconSize: Dp = 28.dp,
    modifier: Modifier = Modifier,
    testTagName: String? = null
) {
    val haptic = LocalHapticFeedback.current
    val pulse by animateFloatAsState(
        targetValue = if (isActive) 0.96f else 0.72f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "ring_pulse_alpha_$label"
    )

    val haloSize = ringSize + 14.dp
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "ring_press_scale"
    )
    Column(
        modifier = modifier
            .then(if (testTagName != null) Modifier.testTag(testTagName) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .size(haloSize)
                .clip(CircleShape)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    },
                    onLongClick = if (onLongClick != null) {
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongClick()
                        }
                    } else null
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f
                val innerR = maxR * 0.80f

                // Outer luminous halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glowColor.copy(alpha = (if (palette.isDark) 0.42f else 0.24f) * pulse),
                            glowColor.copy(alpha = (if (palette.isDark) 0.14f else 0.08f) * pulse),
                            Color.Transparent
                        ),
                        center = center,
                        radius = maxR
                    ),
                    radius = maxR,
                    center = center
                )

                // Dark carbon or crisp pearl inner core
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = if (palette.isDark) {
                            listOf(
                                if (isActive) glowColor.copy(alpha = 0.20f) else Color(0xFF152230),
                                Color(0xFF0A111A)
                            )
                        } else {
                            listOf(
                                if (isActive) glowColor.copy(alpha = 0.14f) else Color(0xFFFFFFFF),
                                Color(0xFFF1F5F9)
                            )
                        },
                        center = center,
                        radius = innerR
                    ),
                    radius = innerR,
                    center = center
                )

                // Bright neon outer stroke
                drawCircle(
                    color = glowColor.copy(alpha = if (isActive) 1f else if (palette.isDark) 0.82f else 0.75f),
                    radius = innerR,
                    center = center,
                    style = Stroke(width = if (isActive) 3.2.dp.toPx() else 2.2.dp.toPx())
                )

                // Subtle inner metallic rim
                drawCircle(
                    color = glowColor.copy(alpha = if (isActive) 0.40f else 0.20f),
                    radius = innerR - 4.5.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = label,
                    tint = if (palette.isDark) glowColor else glowColor,
                    modifier = Modifier.size(iconSize)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = label.uppercase(Locale.ROOT),
                    fontFamily = ChakraPetchFamily,
                    fontSize = if (ringSize >= 102.dp) 10.sp else 9.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (palette.isDark) Color.White else palette.inkPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = glowColor,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Glowing colored neon pill button (Orange Buka Jok / AC, Gold Cari Motor/Mobil, Red Sirine/Panik,
 * or full-width Kontak/Stater bar in Neon Pill Console).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun GlowingNeonPillButton(
    label: String,
    @DrawableRes iconRes: Int,
    glowColor: Color,
    palette: GlowingCockpitPalette,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    isActive: Boolean = false,
    subtitle: String? = null,
    height: Dp = 44.dp,
    modifier: Modifier = Modifier,
    testTagName: String? = null
) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(999.dp)
    val bgBrush = if (palette.isDark) {
        Brush.horizontalGradient(
            colors = listOf(
                glowColor.copy(alpha = if (isActive) 0.30f else 0.16f),
                Color(0xFF0E1722).copy(alpha = 0.92f),
                glowColor.copy(alpha = if (isActive) 0.24f else 0.12f)
            )
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(
                glowColor.copy(alpha = if (isActive) 0.20f else 0.10f),
                Color.White,
                glowColor.copy(alpha = if (isActive) 0.16f else 0.08f)
            )
        )
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "pill_press_scale"
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .height(height)
            .clip(shape)
            .background(bgBrush)
            .border(
                width = if (isActive) 1.8.dp else 1.25.dp,
                color = glowColor.copy(alpha = if (isActive) 0.95f else if (palette.isDark) 0.72f else 0.65f),
                shape = shape
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                onLongClick = if (onLongClick != null) {
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                } else null
            )
            .padding(horizontal = 10.dp)
            .then(if (testTagName != null) Modifier.testTag(testTagName) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = label,
                tint = glowColor,
                modifier = Modifier.size(if (height >= 50.dp) 22.dp else 17.dp)
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = label.uppercase(Locale.ROOT),
                    fontFamily = ChakraPetchFamily,
                    fontSize = if (height >= 50.dp) 12.sp else 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (palette.isDark) Color.White else palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                        color = glowColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Hero vehicle stage card with integrated top bar, 6-theme cycle chip, vehicle mode toggle,
 * telemetry badges (WIFI/BLE, AKI V), optional Radar HUD circular ring, and glowing status pills.
 */
@Composable
internal fun CockpitHeroStageCard(
    uiState: WifiMotorUiState,
    palette: GlowingCockpitPalette,
    showRadarRing: Boolean,
    onSelectVehicleMode: (VehicleMode) -> Unit,
    onCycleThemeStyle: () -> Unit,
    onOpenVehiclePicker: () -> Unit,
    onRefreshConnection: () -> Unit,
    onToggleGloveMode: () -> Unit = {},
    onToggleFloating: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = LocalCockpitDesignTokens.current
    val isCar = uiState.isCarMode
    val matchedMotor = uiState.matchingSelectedMotor
    val motorPhotoPath = matchedMotor?.photoPath.orEmpty()
    val customPhotoExists = remember(motorPhotoPath) {
        motorPhotoPath.isNotBlank() && File(motorPhotoPath).exists()
    }
    val customPhoto by rememberMotorPhotoBitmap(
        photoPath = motorPhotoPath,
        maxDimension = 960,
        enabled = customPhotoExists
    )
    val bundledHero by rememberBundledDrawableBitmap(
        resId = tokens.heroDrawableRes,
        maxDimension = 960,
        enabled = !customPhotoExists
    )
    val heroBitmap = customPhoto ?: bundledHero

    val isOnline = uiState.isModuleConnected || uiState.isWebSocketConnected
    val isEngineRunning = uiState.ignitionOn || uiState.engineStartedInCycle
    val vehicleTitle = matchedMotor?.name?.ifBlank {
        if (isCar) "AUTORA PRO" else "BIKORA SMARTKEY"
    } ?: if (isCar) "AUTORA PRO" else "BIKORA SMARTKEY"
    val battVolts = uiState.moduleBatteryVolts
    val floatingRunning = uiState.settings.floatingServiceRunning
    val heroSignalStatus = remember(
        uiState.isWebSocketConnected,
        uiState.isModuleConnected,
        uiState.isQuickReconnecting,
        uiState.isAutoReconnecting,
        uiState.isWebSocketReconnecting,
        uiState.moduleRssi,
        uiState.scanState.isScanning
    ) {
        resolveWsSignalStatus(
            isWebSocketConnected = uiState.isWebSocketConnected,
            isModuleConnected = uiState.isModuleConnected,
            isReconnecting = uiState.isQuickReconnecting || uiState.isAutoReconnecting || uiState.isWebSocketReconnecting,
            moduleRssi = uiState.moduleRssi,
            latencyMs = null,
            isScanning = uiState.scanState.isScanning
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Top Brand + Mode Stang + Tombol Melayang + Motor/Mobil + Theme Icon Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenVehiclePicker)
                    .padding(vertical = 2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AnimatedSaramaBrandTitle(
                        text = vehicleTitle.uppercase(Locale.ROOT),
                        style = TextStyle(
                            fontFamily = ChakraPetchFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        ),
                        signalStatus = heroSignalStatus,
                        baseColor = palette.inkPrimary,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Pilih kendaraan",
                        tint = palette.inkMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
                val subtitleLine = if (uiState.hasMissingProfileForActiveMode) {
                    "${tokens.activeThemeTitle} • Belum ada profil ${if (isCar) "mobil" else "motor"}"
                } else {
                    "${tokens.activeThemeTitle} • ${if (isCar) "Kabin Mobil" else "Kokpit Motor"}"
                }
                Text(
                    text = subtitleLine,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.themeAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Motor-only 1-tap Mode Stang (Glove Cockpit) icon button
                if (!isCar) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(palette.neonCyan.copy(alpha = if (palette.isDark) 0.14f else 0.10f))
                            .border(1.dp, palette.neonCyan.copy(alpha = 0.55f), CircleShape)
                            .clickable(onClick = onToggleGloveMode)
                            .testTag("btn_cockpit_glove_mode"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = com.sarama.motor.core.designsystem.R.drawable.ic_quick_handlebar),
                            contentDescription = "Mode Stang",
                            tint = palette.neonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Floating widget icon button (dekat Mode Stang di Motor, dekat ikon Mobil di Mobil)
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (floatingRunning) {
                                palette.neonGreen.copy(alpha = if (palette.isDark) 0.22f else 0.16f)
                            } else {
                                palette.cardBg
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = if (floatingRunning) {
                                palette.neonGreen.copy(alpha = 0.80f)
                            } else {
                                palette.themeAccent.copy(alpha = 0.50f)
                            },
                            shape = CircleShape
                        )
                        .clickable(onClick = onToggleFloating)
                        .testTag("btn_cockpit_floating_widget"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = com.sarama.motor.core.designsystem.R.drawable.ic_btn_floating_widget),
                        contentDescription = "Tombol Melayang",
                        tint = if (floatingRunning) palette.neonGreen else palette.inkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Quick Motor / Mobil switcher icon button
                val nextMode = if (isCar) VehicleMode.MOTOR else VehicleMode.CAR
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(palette.cardBg)
                        .border(1.dp, palette.themeAccent.copy(alpha = 0.55f), CircleShape)
                        .clickable { onSelectVehicleMode(nextMode) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(
                            id = if (isCar) {
                                com.sarama.motor.core.designsystem.R.drawable.ic_vehicle_car
                            } else {
                                com.sarama.motor.core.designsystem.R.drawable.ic_vehicle_motor
                            }
                        ),
                        contentDescription = if (isCar) "Mode Mobil" else "Mode Motor",
                        tint = palette.themeAccent,
                        modifier = Modifier.size(19.dp)
                    )
                }

                // 6-Theme quick cycle icon button
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(palette.themeAccent.copy(alpha = if (palette.isDark) 0.16f else 0.12f))
                        .border(1.dp, palette.themeAccent.copy(alpha = 0.65f), CircleShape)
                        .clickable(onClick = onCycleThemeStyle)
                        .testTag("btn_cycle_cockpit_theme"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = "Ganti Tema",
                        tint = palette.themeAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // 2. Vehicle Hero Stage Box (naik mengisi ruang bekas strip terhubung, dengan status koneksi & telemetri di dalam kartu)
        val heroShape = RoundedCornerShape(18.dp)
        val connColor = if (isOnline) palette.neonGreen else palette.neonRed
        val connLabel = when {
            isOnline && uiState.isBleActive -> "WIFI & BT"
            isOnline -> "TERHUBUNG"
            else -> "TERPUTUS • SAMBUNG"
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (showRadarRing) 156.dp else 146.dp)
                .clip(heroShape)
                .background(
                    Brush.verticalGradient(
                        colors = if (palette.isDark) {
                            listOf(Color(0xFF0A121C), Color(0xFF0F1B29))
                        } else {
                            listOf(Color(0xFFEAF2FA), Color(0xFFF8FBFF))
                        }
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (palette.isDark) 0.24f else 0.70f),
                            palette.themeAccent.copy(alpha = if (palette.isDark) 0.35f else 0.25f)
                        )
                    ),
                    shape = heroShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (heroBitmap != null) {
                Image(
                    bitmap = heroBitmap,
                    contentDescription = vehicleTitle,
                    contentScale = ContentScale.Crop,
                    alpha = if (palette.isDark) 0.92f else 0.88f,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Subtle dark vignette / light veil for crisp badge readability
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = if (palette.isDark) {
                                listOf(Color(0x70060B11), Color(0x14060B11), Color(0xB8060B11))
                            } else {
                                listOf(Color(0x60FFFFFF), Color(0x10FFFFFF), Color(0x98FFFFFF))
                            }
                        )
                    )
            )

            // Optional Radar HUD circular ring overlay (disabled by default for clean vehicle photos)
            if (showRadarRing) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = size.minDimension * 0.44f
                    drawCircle(
                        color = palette.neonCyan.copy(alpha = 0.45f),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                    drawArc(
                        color = palette.neonCyan,
                        startAngle = -140f,
                        sweepAngle = 80f,
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = palette.neonGreen,
                        startAngle = 40f,
                        sweepAngle = 70f,
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Top-left & Top-right glowing status pills
            val safeColor = when {
                uiState.settings.valetModeEnabled -> palette.neonAmber
                uiState.lockModeAman || (isCar && uiState.carDoorsLocked) -> palette.neonGreen
                else -> palette.neonCyan
            }
            val engineColor = if (isEngineRunning) palette.neonGreen else palette.neonRed
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val safeText = when {
                    uiState.settings.valetModeEnabled -> "MODE BENGKEL"
                    isCar && uiState.carDoorsLocked -> "PINTU TERKUNCI"
                    uiState.lockModeAman -> "MODE AMAN AKTIF"
                    else -> "SISTEM SIAGA"
                }
                HeroGlowingBadge(text = safeText, accent = safeColor, isDark = palette.isDark)

                val engineText = if (isEngineRunning) "MESIN HIDUP" else "MESIN MATI • AMAN"
                HeroGlowingBadge(text = engineText, accent = engineColor, isDark = palette.isDark)
            }

            // Bottom overlay: Connection status (clickable refresh) + live telemetry chips
            val pillSurface = if (palette.isDark) Color(0xBB08101A) else Color(0xDDF8FAFC)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(pillSurface)
                        .border(1.dp, connColor.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                        .clickable(onClick = onRefreshConnection)
                        .padding(horizontal = 8.dp, vertical = 3.5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(connColor)
                        )
                        Text(
                            text = connLabel,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = connColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh koneksi",
                            tint = connColor,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isCar && isOnline) {
                        val hbColor = if (uiState.carHandbrakeOn) palette.neonGreen else palette.neonAmber
                        val hbLabel = if (uiState.carHandbrakeOn) "REM TANGAN" else "REM LEPAS"
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(pillSurface)
                                .border(1.dp, hbColor.copy(alpha = 0.60f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 6.dp, vertical = 3.5.dp)
                        ) {
                            Text(
                                text = hbLabel,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = hbColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    val crankMin = uiState.moduleCrankMinVolts
                    if (crankMin != null && crankMin in 4.0f..10.19f) {
                        val crankColor = if (crankMin < 9.4f) palette.neonRed else palette.neonAmber
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(pillSurface)
                                .border(1.dp, crankColor.copy(alpha = 0.72f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 6.dp, vertical = 3.5.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "DROP %.1fV", crankMin),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = crankColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    val tempC = uiState.moduleTempC
                    if (isOnline && tempC != null) {
                        val tempColor = when {
                            tempC >= 75f -> palette.neonRed
                            tempC >= 60f -> palette.neonAmber
                            else -> palette.neonCyan
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(pillSurface)
                                .border(1.dp, tempColor.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 6.dp, vertical = 3.5.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.0f°C", tempC),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = tempColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    if (uiState.selectedMotor?.isManualTransmission == true) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(pillSurface)
                                .border(1.dp, palette.neonAmber.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 6.dp, vertical = 3.5.dp)
                        ) {
                            Text(
                                text = "MANUAL",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.neonAmber,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    if (battVolts != null && battVolts > 0f) {
                        val battColor = when {
                            battVolts >= 12.2f -> palette.neonGreen
                            battVolts >= 11.6f -> palette.neonAmber
                            else -> palette.neonRed
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(pillSurface)
                                .border(1.dp, battColor.copy(alpha = 0.60f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 7.dp, vertical = 3.5.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "AKI %.1fV", battVolts),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = battColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Flagship Ambient Floor Glow Line at bottom edge of hero frame
            val ambientFloorColor by animateColorAsState(
                targetValue = when {
                    uiState.alarmVibrationAlert != null || uiState.carAlarmDoor || uiState.carAlarmBrake -> palette.neonRed
                    isEngineRunning -> palette.neonGreen
                    uiState.lockModeAman || (isCar && uiState.carDoorsLocked) -> palette.neonGreen
                    else -> palette.neonCyan
                },
                animationSpec = tween(260),
                label = "hero_ambient_floor"
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                ambientFloorColor.copy(alpha = 0.85f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
    }
}

@Composable
private fun HeroGlowingBadge(
    text: String,
    accent: Color,
    isDark: Boolean
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (isDark) Color(0xCC09121B) else Color(0xE6FFFFFF)
            )
            .border(1.dp, accent.copy(alpha = 0.78f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            fontFamily = ChakraPetchFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1
        )
    }
}

/**
 * Flagship Automotive Hardware Utility Tile (NO Switch toggle — 100% full-width text legibility):
 * - INACTIVE: matte carbon / frosted pearl neutral surface, dimmed left rail, muted slate icon.
 * - ACTIVE: glowing 3dp left Ambient LED Bar, radial sheen, top-highlight gradient border,
 *   luminous icon badge, and 6dp LED status dot at top-right.
 */
@Composable
internal fun CockpitCompactUtilityCard(
    title: String,
    subtitle: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    palette: GlowingCockpitPalette,
    onClick: () -> Unit,
    isGlassMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "utility_card_press"
    )

    val cardBgColor by animateColorAsState(
        targetValue = when {
            isActive && palette.isDark -> accent.copy(alpha = if (isGlassMode) 0.28f else 0.18f)
            isActive -> accent.copy(alpha = if (isGlassMode) 0.22f else 0.12f)
            isGlassMode && palette.isDark -> Color(0x7A0B121C)
            isGlassMode -> Color(0x9EFFFFFF)
            palette.isDark -> Color(0xFF101822)
            else -> Color(0xFFF8FAFC)
        },
        animationSpec = tween(220),
        label = "utility_card_bg"
    )
    val railColor by animateColorAsState(
        targetValue = when {
            isActive -> accent
            palette.isDark -> Color(0xFF253244)
            else -> Color(0xFFCBD5E1)
        },
        animationSpec = tween(220),
        label = "utility_rail"
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            isActive -> accent
            palette.isDark -> Color(0xFF7B8FA6)
            else -> Color(0xFF64748B)
        },
        animationSpec = tween(220),
        label = "utility_icon_tint"
    )
    val iconBoxBg by animateColorAsState(
        targetValue = when {
            isActive && palette.isDark -> accent.copy(alpha = 0.22f)
            isActive -> accent.copy(alpha = 0.16f)
            palette.isDark -> Color(0xFF182433)
            else -> Color(0xFFE2E8F0)
        },
        animationSpec = tween(220),
        label = "utility_icon_bg"
    )

    val shape = RoundedCornerShape(14.dp)
    val borderBrush = if (isActive) {
        Brush.verticalGradient(
            colors = listOf(
                accent.copy(alpha = 0.92f),
                accent.copy(alpha = 0.42f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (palette.isDark) 0.14f else 0.70f),
                palette.cardBorder.copy(alpha = if (palette.isDark) 0.65f else 0.90f)
            )
        )
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .height(42.dp)
            .clip(shape)
            .then(
                if (isGlassMode) {
                    Modifier
                } else {
                    Modifier.background(if (palette.isDark) Color(0xFF0E151E) else Color.White)
                }
            )
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        cardBgColor,
                        if (isActive) cardBgColor.copy(alpha = if (isGlassMode) 0.55f else 0.45f) else cardBgColor
                    )
                )
            )
            .border(
                width = if (isActive) 1.4.dp else 0.9.dp,
                brush = borderBrush,
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
    ) {
        // 3dp Flagship Left Ambient LED Bar
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(vertical = 6.dp)
                .width(3.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                .background(railColor)
        )

        // Tiny 5dp glowing LED status dot at top-right when Active
        if (isActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 5.dp, end = 6.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 9.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(iconBoxBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(15.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) {
                        if (palette.isDark) Color.White else palette.inkPrimary
                    } else {
                        if (palette.isDark) Color(0xFFD1DCE8) else Color(0xFF334155)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 9.5.sp,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isActive) accent else palette.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Iconic Radial Orbital 6-Pod Cockpit (faithful to reference 1796691668457.jpg):
 * Large central multi-ring START / STOP dial flanked symmetrically by 6 glowing side pods.
 */
@Composable
internal fun RadialOrbitalSixPodCockpit(
    centerLabel: String,
    centerSubtitle: String,
    @DrawableRes centerIconRes: Int,
    centerActive: Boolean,
    topArcText: String,
    bottomArcText: String,
    onCenterClick: () -> Unit,
    onCenterLongClick: (() -> Unit)?,
    leftPods: List<OrbitalPodSpec>,
    rightPods: List<OrbitalPodSpec>,
    palette: GlowingCockpitPalette,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Top telemetry arc badge
        HeroGlowingBadge(text = topArcText, accent = palette.neonGreen, isDark = palette.isDark)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Left 3 sculpted pods
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                leftPods.forEach { pod ->
                    OrbitalSidePod(pod = pod, palette = palette, alignEnd = false)
                }
            }

            // Center large glowing START / STOP dial
            GlowingRingControl(
                label = centerLabel,
                subtitle = centerSubtitle,
                iconRes = centerIconRes,
                glowColor = if (centerActive) palette.neonGreen else palette.neonRed,
                isActive = centerActive,
                palette = palette,
                onClick = onCenterClick,
                onLongClick = onCenterLongClick,
                ringSize = 112.dp,
                iconSize = 32.dp
            )

            // Right 3 sculpted pods
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                rightPods.forEach { pod ->
                    OrbitalSidePod(pod = pod, palette = palette, alignEnd = true)
                }
            }
        }

        // Bottom security arc badge
        HeroGlowingBadge(text = bottomArcText, accent = palette.neonCyan, isDark = palette.isDark)
    }
}

@Immutable
internal data class OrbitalPodSpec(
    val label: String,
    @DrawableRes val iconRes: Int,
    val glowColor: Color,
    val isActive: Boolean,
    val onClick: () -> Unit
)

@Composable
private fun OrbitalSidePod(
    pod: OrbitalPodSpec,
    palette: GlowingCockpitPalette,
    alignEnd: Boolean
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "orbital_pod_press"
    )
    val podBg by animateColorAsState(
        targetValue = when {
            pod.isActive && palette.isDark -> pod.glowColor.copy(alpha = 0.24f)
            pod.isActive -> pod.glowColor.copy(alpha = 0.15f)
            palette.isDark -> Color(0xFF101822)
            else -> Color(0xFFF8FAFC)
        },
        animationSpec = tween(220),
        label = "orbital_pod_bg"
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            pod.isActive -> pod.glowColor
            palette.isDark -> pod.glowColor.copy(alpha = 0.78f)
            else -> pod.glowColor
        },
        animationSpec = tween(220),
        label = "orbital_pod_icon"
    )
    val shape = RoundedCornerShape(
        topStart = if (alignEnd) 18.dp else 12.dp,
        bottomStart = if (alignEnd) 18.dp else 12.dp,
        topEnd = if (alignEnd) 12.dp else 18.dp,
        bottomEnd = if (alignEnd) 12.dp else 18.dp
    )
    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .fillMaxWidth()
            .height(50.dp)
            .clip(shape)
            .background(podBg)
            .border(
                width = if (pod.isActive) 1.6.dp else 1.dp,
                brush = Brush.verticalGradient(
                    colors = if (pod.isActive) {
                        listOf(pod.glowColor, pod.glowColor.copy(alpha = 0.45f))
                    } else {
                        listOf(
                            Color.White.copy(alpha = if (palette.isDark) 0.16f else 0.70f),
                            pod.glowColor.copy(alpha = if (palette.isDark) 0.42f else 0.35f)
                        )
                    }
                ),
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    pod.onClick()
                }
            )
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(id = pod.iconRes),
                contentDescription = pod.label,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = pod.label.uppercase(Locale.ROOT),
                fontFamily = ChakraPetchFamily,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (palette.isDark) Color.White else palette.inkPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
