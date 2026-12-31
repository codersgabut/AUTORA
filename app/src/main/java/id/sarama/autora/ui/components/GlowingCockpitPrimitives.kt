package id.sarama.autora.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.data.VehicleMode
import id.sarama.autora.data.rememberBundledDrawableBitmap
import id.sarama.autora.data.rememberMotorPhotoBitmap
import id.sarama.autora.ui.theme.ChakraPetchFamily
import id.sarama.autora.ui.theme.JetBrainsMonoFamily
import id.sarama.autora.ui.theme.LocalCockpitDesignTokens
import id.sarama.autora.ui.theme.MotorCockpitTheme
import id.sarama.autora.viewmodel.WifiMotorUiState
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
    return remember(isDark, tokens.accentGlow, cs.background, cs.surfaceContainerLow, cs.surfaceContainer) {
        if (isDark) {
            GlowingCockpitPalette(
                isDark = true,
                shellBgTop = cs.background,
                shellBgBottom = cs.surfaceContainerLow,
                cardBg = cs.surfaceContainer,
                cardBorder = Color(0x2E7FA6C7),
                inkPrimary = Color(0xFFF1F5F9),
                inkMuted = Color(0xFF8EA8BD),
                themeAccent = tokens.accentGlow,
                neonGreen = Color(0xFF10E88A),
                neonCyan = Color(0xFF00D2FF),
                neonRed = Color(0xFFE74C3C),
                neonAmber = Color(0xFFE67E22),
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

internal fun DrawScope.drawTacticalEmeraldGrid(accent: Color, isDark: Boolean) {
    val step = 22.dp.toPx()
    val grid = accent.copy(alpha = if (isDark) 0.05f else 0.07f)
    var gx = 0f
    while (gx <= size.width) {
        drawLine(grid, Offset(gx, 0f), Offset(gx, size.height), 0.7.dp.toPx())
        gx += step
    }
    var gy = 0f
    while (gy <= size.height) {
        drawLine(grid, Offset(0f, gy), Offset(size.width, gy), 0.7.dp.toPx())
        gy += step
    }
}

internal fun DrawScope.drawTopographicContours(accent: Color, isDark: Boolean) {
    val strokeW = 0.85.dp.toPx()
    val lineColor = accent.copy(alpha = if (isDark) 0.14f else 0.16f)
    val centers = listOf(
        Offset(size.width * 0.22f, size.height * 0.42f) to listOf(0.18f, 0.30f, 0.44f, 0.58f),
        Offset(size.width * 0.84f, size.height * 0.64f) to listOf(0.16f, 0.28f, 0.42f)
    )
    centers.forEach { (center, radii) ->
        radii.forEachIndexed { idx, frac ->
            val rx = size.width * frac * (1f + (idx % 2) * 0.08f)
            val ry = size.height * frac * 0.82f
            val path = Path().apply {
                val steps = 32
                for (i in 0..steps) {
                    val ang = (i.toDouble() / steps) * 2.0 * PI
                    val wobble = 1.0 + 0.09 * sin(ang * 3.0 + idx) + 0.05 * cos(ang * 2.0 - idx)
                    val px = center.x + (cos(ang) * rx * wobble).toFloat()
                    val py = center.y + (sin(ang) * ry * wobble).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(path = path, color = lineColor, style = Stroke(width = strokeW))
        }
    }
}

/** Rolling glowing topographic mountain contour lines across the lower half of armored hero frames. */
internal fun DrawScope.drawHeroMountainContours(accent: Color, isDark: Boolean) {
    val layers = 8
    val strokeW = 0.85.dp.toPx()
    val peakLeftX = size.width * 0.21f
    val peakRightX = size.width * 0.81f
    val steps = 40
    for (layer in 0 until layers) {
        val t = layer.toFloat() / (layers - 1).coerceAtLeast(1)
        val baseY = size.height * (0.58f + t * 0.34f)
        val ampLeft = size.height * (0.24f - t * 0.14f)
        val ampRight = size.height * (0.21f - t * 0.12f)
        val sigma = size.width * (0.14f + t * 0.08f)
        val path = Path().apply {
            for (i in 0..steps) {
                val x = (i.toFloat() / steps) * size.width
                val dl = (x - peakLeftX) / sigma
                val dr = (x - peakRightX) / sigma
                val ridge = ampLeft * kotlin.math.exp(-dl * dl) + ampRight * kotlin.math.exp(-dr * dr)
                val ripple = sin(i * 0.65 + layer * 0.8) * size.height * 0.014f
                val y = baseY - ridge + ripple.toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        val alpha = if (isDark) (0.24f - t * 0.09f) else (0.22f - t * 0.08f)
        drawPath(path = path, color = accent.copy(alpha = alpha.coerceAtLeast(0.08f)), style = Stroke(width = strokeW))
    }
}

internal fun DrawScope.drawArmorCornerRivets(
    isDark: Boolean,
    insetDp: Float = 5.5f,
    radiusDp: Float = 2.0f,
    accent: Color? = null
) {
    val inset = insetDp.dp.toPx()
    val r = radiusDp.dp.toPx()
    val rivetFill = if (isDark) Color(0xFF47534E) else Color(0xFF8B9C95)
    val rivetRing = accent?.copy(alpha = 0.36f)
        ?: if (isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.65f)
    val rivetSlot = if (isDark) Color(0xFF181D1B) else Color(0xFF4A5651)
    listOf(
        Offset(inset, inset),
        Offset(size.width - inset, inset),
        Offset(inset, size.height - inset),
        Offset(size.width - inset, size.height - inset)
    ).forEach { p ->
        drawCircle(color = rivetFill, radius = r, center = p)
        drawCircle(color = rivetRing, radius = r, center = p, style = Stroke(width = 0.5.dp.toPx()))
        if (r >= 1.5.dp.toPx()) {
            drawLine(
                color = rivetSlot,
                start = Offset(p.x - r * 0.6f, p.y - r * 0.6f),
                end = Offset(p.x + r * 0.6f, p.y + r * 0.6f),
                strokeWidth = 0.6.dp.toPx()
            )
        }
    }
}

internal fun resolveLiveCockpitAuraColor(
    uiState: WifiMotorUiState,
    palette: GlowingCockpitPalette
): Color = when {
    uiState.alarmVibrationAlert != null ||
        uiState.carAlarmDoor ||
        uiState.carAlarmBrakeRinging ||
        uiState.carHijackStage > 0 -> palette.neonRed
    uiState.engineStartedInCycle || uiState.warmUpTimer.isRunning -> palette.neonGreen
    uiState.ignitionOn -> palette.neonCyan
    uiState.lockModeAman || (uiState.isCarMode && uiState.carDoorsLocked) -> palette.neonAmber
    else -> palette.themeAccent
}

/**
 * Hero vehicle stage card with integrated top bar, 7-theme cycle chip, vehicle mode toggle,
 * Live Ambient Aura, Welcome Puddle Light, and Instrument Telemetry Bar.
 */
@Composable
internal fun CockpitHeroStageCard(
    uiState: WifiMotorUiState,
    palette: GlowingCockpitPalette,
    showRadarRing: Boolean,
    motorTheme: MotorCockpitTheme? = null,
    onSelectVehicleMode: (VehicleMode) -> Unit,
    onCycleThemeStyle: () -> Unit,
    onOpenVehiclePicker: () -> Unit,
    onRefreshConnection: () -> Unit,
    onToggleGloveMode: () -> Unit = {},
    onToggleFloating: () -> Unit = {},
    heroHeight: androidx.compose.ui.unit.Dp = if (showRadarRing) 156.dp else 146.dp,
    modifier: Modifier = Modifier
) {
    val isMotorCanvasStyle = motorTheme != null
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
        enabled = !customPhotoExists,
        preserveAlpha = true
    )
    val heroBitmap = customPhoto ?: bundledHero

    val isOnline = uiState.isModuleConnected || uiState.isWebSocketConnected
    val isEngineRunning = uiState.ignitionOn || uiState.engineStartedInCycle
    val vehicleTitle = matchedMotor?.name?.ifBlank {
        if (isCar) "Autora - Mobil" else "Autora - Motor"
    } ?: if (isCar) "Autora - Mobil" else "Autora - Motor"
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
            isScanning = uiState.scanState.isScanning
        )
    }

    val actionBtnSize = if (isMotorCanvasStyle) 35.dp else 38.dp
    val actionIconSize = if (isMotorCanvasStyle) 17.dp else 18.dp
    val useBundledMotorHero = !customPhotoExists

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (isMotorCanvasStyle) 2.dp else 5.dp)
    ) {
        // 1. Top Brand + Mode Stang + Tombol Melayang + Motor/Mobil + Theme Icon Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isMotorCanvasStyle) {
                        Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    } else {
                        Modifier
                    }
                ),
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
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        ),
                        signalStatus = heroSignalStatus,
                        baseColor = if (palette.isDark) {
                            if (isCar) palette.themeAccent else Color(0xFFB3F3FF)
                        } else {
                            palette.inkPrimary
                        },
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Pilih kendaraan",
                        tint = if (palette.isDark) {
                            (if (isCar) palette.themeAccent else Color(0xFFB3F3FF)).copy(alpha = 0.85f)
                        } else {
                            palette.inkMuted
                        },
                        modifier = Modifier.size(17.dp)
                    )
                }
                val subtitleLine = when {
                    uiState.hasMissingProfileForActiveMode ->
                        "${tokens.activeThemeTitle} • Belum ada profil ${if (isCar) "mobil" else "motor"}"
                    isMotorCanvasStyle ->
                        "${tokens.activeThemeTitle} • Kokpit Motor"
                    else ->
                        "${tokens.activeThemeTitle} • ${if (isCar) "Kokpit Mobil" else "Kokpit Motor"}"
                }
                Text(
                    text = subtitleLine,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.themeAccent.copy(alpha = if (palette.isDark) 0.88f else 1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val isCarArmorHeader = isCar && (
                tokens.carTheme == id.sarama.autora.ui.theme.CarCockpitTheme.GT_GRAND_TOURER ||
                    tokens.carTheme == id.sarama.autora.ui.theme.CarCockpitTheme.DAYLIGHT_CRYSTAL
                )
            val carHeaderBtnShape = CircleShape
            val headerRivetModifier = if (isCarArmorHeader) {
                val outerRim = if (tokens.carTheme == id.sarama.autora.ui.theme.CarCockpitTheme.GT_GRAND_TOURER) {
                    if (palette.isDark) Color(0xFF7D5A40) else Color(0xFFB58967)
                } else {
                    if (palette.isDark) Color(0xFF4D5E57) else Color(0xFF8CA097)
                }
                Modifier.border(width = 2.dp, color = outerRim.copy(alpha = 0.72f), shape = CircleShape)
            } else {
                Modifier
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isMotorCanvasStyle) 5.dp else 6.dp)
            ) {
                // Motor-only 1-tap Mode Stang (Glove Cockpit) icon button
                if (!isCar) {
                    Box(
                        modifier = Modifier
                            .size(actionBtnSize)
                            .clip(CircleShape)
                            .background(palette.neonCyan.copy(alpha = if (palette.isDark) 0.14f else 0.10f))
                            .border(1.dp, palette.neonCyan.copy(alpha = 0.55f), CircleShape)
                            .clickable(onClick = onToggleGloveMode)
                            .testTag("btn_cockpit_glove_mode"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = id.sarama.autora.core.designsystem.R.drawable.ic_quick_handlebar),
                            contentDescription = "Mode Stang",
                            tint = palette.neonCyan,
                            modifier = Modifier.size(actionIconSize)
                        )
                    }
                }

                // Floating widget icon button (dekat Mode Stang di Motor, dekat ikon Mobil di Mobil)
                Box(
                    modifier = Modifier
                        .size(actionBtnSize)
                        .clip(carHeaderBtnShape)
                        .background(
                            if (floatingRunning) {
                                palette.neonGreen.copy(alpha = if (palette.isDark) 0.22f else 0.16f)
                            } else {
                                palette.cardBg
                            }
                        )
                        .then(headerRivetModifier)
                        .border(
                            width = 1.dp,
                            color = if (floatingRunning) {
                                palette.neonGreen.copy(alpha = 0.80f)
                            } else {
                                palette.themeAccent.copy(alpha = 0.50f)
                            },
                            shape = carHeaderBtnShape
                        )
                        .clickable(onClick = onToggleFloating)
                        .testTag("btn_cockpit_floating_widget"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = id.sarama.autora.core.designsystem.R.drawable.ic_btn_floating_widget),
                        contentDescription = "Tombol Melayang",
                        tint = if (floatingRunning) palette.neonGreen else palette.inkPrimary,
                        modifier = Modifier.size(actionIconSize)
                    )
                }

                // Quick Motor / Mobil switcher icon button
                val nextMode = if (isCar) VehicleMode.MOTOR else VehicleMode.CAR
                Box(
                    modifier = Modifier
                        .size(actionBtnSize)
                        .clip(carHeaderBtnShape)
                        .background(palette.cardBg)
                        .then(headerRivetModifier)
                        .border(1.dp, palette.themeAccent.copy(alpha = 0.55f), carHeaderBtnShape)
                        .clickable { onSelectVehicleMode(nextMode) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(
                            id = if (isCar) {
                                id.sarama.autora.core.designsystem.R.drawable.ic_vehicle_car
                            } else {
                                id.sarama.autora.core.designsystem.R.drawable.ic_vehicle_motor
                            }
                        ),
                        contentDescription = if (isCar) "Mode Mobil" else "Mode Motor",
                        tint = palette.themeAccent,
                        modifier = Modifier.size(if (isMotorCanvasStyle) 18.dp else 19.dp)
                    )
                }

                // 6-Theme quick cycle icon button
                Box(
                    modifier = Modifier
                        .size(actionBtnSize)
                        .clip(carHeaderBtnShape)
                        .background(palette.themeAccent.copy(alpha = if (palette.isDark) 0.16f else 0.12f))
                        .then(headerRivetModifier)
                        .border(1.dp, palette.themeAccent.copy(alpha = 0.65f), carHeaderBtnShape)
                        .clickable(onClick = onCycleThemeStyle)
                        .testTag("btn_cycle_cockpit_theme"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = "Ganti Tema",
                        tint = palette.themeAccent,
                        modifier = Modifier.size(actionIconSize)
                    )
                }
            }
        }

        // 2. Vehicle Hero Stage Box (naik mengisi ruang bekas strip terhubung, dengan status koneksi & telemetri di dalam kartu)
        val heroShape = RoundedCornerShape(if (isMotorCanvasStyle) 16.dp else 18.dp)
        val isConnecting = !isOnline && (uiState.isQuickReconnecting || uiState.isAutoReconnecting || uiState.isWebSocketReconnecting)
        val connVisualState = when {
            isOnline -> ConnectionVisualState.CONNECTED
            isConnecting -> ConnectionVisualState.CONNECTING
            else -> ConnectionVisualState.DISCONNECTED
        }
        val connLabel = when {
            isOnline && uiState.firmwareCapabilities.hasBle && uiState.isBleActive -> "WI-FI & BT"
            isOnline -> "TERHUBUNG"
            isConnecting -> "MENGHUBUNGKAN…"
            else -> "TERPUTUS • SAMBUNG"
        }
        val liveAuraColor by animateColorAsState(
            targetValue = resolveLiveCockpitAuraColor(uiState, palette),
            animationSpec = tween(320),
            label = "hero_live_ambient_aura"
        )
        val hasAlarmAlert = uiState.alarmVibrationAlert != null ||
            uiState.carAlarmDoor ||
            uiState.carAlarmBrakeRinging ||
            uiState.carHijackStage > 0
        val shouldPulseAura = isOnline && (isEngineRunning || hasAlarmAlert)
        val shouldScanSecurity = isOnline && uiState.lockModeAman && !isEngineRunning && !hasAlarmAlert

        val auraPulse = if (shouldPulseAura) {
            val inf = rememberInfiniteTransition(label = "hero_aura_pulse")
            val v by inf.animateFloat(
                initialValue = 0.55f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = if (hasAlarmAlert) 520 else 1700, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "aura_pulse_alpha"
            )
            v
        } else {
            0.78f
        }

        val scanProgress = if (shouldScanSecurity) {
            val inf = rememberInfiniteTransition(label = "hero_security_scan")
            val v by inf.animateFloat(
                initialValue = -0.35f,
                targetValue = 1.35f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 2500, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "scan_progress"
            )
            v
        } else {
            -1f
        }

        // #2 Welcome Puddle Light: trigger saat Mode Aman -> Mode Normal atau baru terhubung di Mode Normal
        val welcomeAnim = remember { Animatable(0f) }
        var prevLockModeAman by remember { mutableStateOf(uiState.lockModeAman) }
        var prevOnline by remember { mutableStateOf(isOnline) }
        var welcomeTrigger by remember { mutableStateOf(0) }
        LaunchedEffect(uiState.lockModeAman, isOnline) {
            val unlockedJustNow = isOnline && prevLockModeAman && !uiState.lockModeAman
            val connectedUnlocked = !prevOnline && isOnline && !uiState.lockModeAman
            if (unlockedJustNow || connectedUnlocked) {
                welcomeTrigger++
            }
            prevLockModeAman = uiState.lockModeAman
            prevOnline = isOnline
        }
        LaunchedEffect(welcomeTrigger) {
            if (welcomeTrigger > 0) {
                welcomeAnim.snapTo(0.01f)
                welcomeAnim.animateTo(1f, tween(durationMillis = 1900, easing = FastOutSlowInEasing))
                welcomeAnim.snapTo(0f)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heroHeight)
                .then(
                    if (useBundledMotorHero) {
                        Modifier
                    } else {
                        Modifier
                            .clip(heroShape)
                            .background(
                                Brush.verticalGradient(
                                    colors = if (palette.isDark) {
                                        listOf(MaterialTheme.colorScheme.background, palette.shellBgBottom)
                                    } else {
                                        listOf(Color(0xFFEAF2FA), Color(0xFFF5F8FC))
                                    }
                                )
                            )
                            .border(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    colors = if (isMotorCanvasStyle) {
                                        if (palette.isDark) {
                                            listOf(palette.themeAccent.copy(alpha = 0.42f), Color(0x3800E5FF))
                                        } else {
                                            listOf(palette.themeAccent.copy(alpha = 0.55f), Color(0x5500A3C4))
                                        }
                                    } else {
                                        listOf(
                                            Color.White.copy(alpha = if (palette.isDark) 0.24f else 0.70f),
                                            palette.themeAccent.copy(alpha = if (palette.isDark) 0.35f else 0.25f)
                                        )
                                    }
                                ),
                                shape = heroShape
                            )
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            val isCarArmorHero = isCar && (
                tokens.carTheme == id.sarama.autora.ui.theme.CarCockpitTheme.GT_GRAND_TOURER ||
                    tokens.carTheme == id.sarama.autora.ui.theme.CarCockpitTheme.DAYLIGHT_CRYSTAL
                )
            if (isCarArmorHero) {
                val frameColor = palette.themeAccent
                val bgTop = if (palette.isDark) {
                    if (tokens.carTheme == id.sarama.autora.ui.theme.CarCockpitTheme.GT_GRAND_TOURER) Color(0xFF1A1614) else Color(0xFF131B19)
                } else {
                    if (tokens.carTheme == id.sarama.autora.ui.theme.CarCockpitTheme.GT_GRAND_TOURER) Color(0xFFF1EAE3) else Color(0xFFE7F0EC)
                }
                val bgBot = if (palette.isDark) {
                    if (tokens.carTheme == id.sarama.autora.ui.theme.CarCockpitTheme.GT_GRAND_TOURER) Color(0xFF0E0C0B) else Color(0xFF0C1210)
                } else {
                    if (tokens.carTheme == id.sarama.autora.ui.theme.CarCockpitTheme.GT_GRAND_TOURER) Color(0xFFE6DCD2) else Color(0xFFD8E5DF)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
                        .drawBehind {
                            drawTacticalEmeraldGrid(accent = frameColor, isDark = palette.isDark)
                            drawHeroMountainContours(accent = frameColor, isDark = palette.isDark)
                        }
                )
            }

            if (heroBitmap != null) {
                Image(
                    bitmap = heroBitmap,
                    contentDescription = vehicleTitle,
                    contentScale = if (useBundledMotorHero) ContentScale.Fit else ContentScale.Crop,
                    alpha = if (useBundledMotorHero) 1f else if (palette.isDark) 0.92f else 0.88f,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Subtle dark vignette / light veil only when NOT using feathered bundled Motor hero
            if (!useBundledMotorHero) {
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
            }

            // Theme-matched Hero Stage frame for Car Pro modes (matching all 6 reference screenshots)
            if (isCar) {
                val activeCarTheme = tokens.carTheme
                val frameColor = palette.themeAccent
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val pad = 1.dp.toPx()
                    when (activeCarTheme) {
                        id.sarama.autora.ui.theme.CarCockpitTheme.EXECUTIVE_CHAMPAGNE -> {
                            // Tema 1 (Executive Champagne): Double hairline champagne-gold luxury frame
                            val outerGold = if (palette.isDark) Color(0xFFE5C07B) else Color(0xFF9A6B26)
                            val innerGold = if (palette.isDark) Color(0xFFC59B5F) else Color(0xFFB38A4C)
                            drawRoundRect(
                                color = outerGold.copy(alpha = if (palette.isDark) 0.52f else 0.42f),
                                topLeft = Offset(pad, pad),
                                size = Size(size.width - pad * 2f, size.height - pad * 2f),
                                cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                            drawRoundRect(
                                color = innerGold.copy(alpha = if (palette.isDark) 0.22f else 0.20f),
                                topLeft = Offset(pad + 3.dp.toPx(), pad + 3.dp.toPx()),
                                size = Size(size.width - (pad + 3.dp.toPx()) * 2f, size.height - (pad + 3.dp.toPx()) * 2f),
                                cornerRadius = CornerRadius(13.dp.toPx(), 13.dp.toPx()),
                                style = Stroke(width = 0.7.dp.toPx())
                            )
                        }
                        id.sarama.autora.ui.theme.CarCockpitTheme.GT_GRAND_TOURER -> {
                            // Tema 2 (Copper Armor): Sleek rounded brushed copper-steel frame (no rivets)
                            val rimColor = if (palette.isDark) Color(0xFF7D5C43) else Color(0xFFB38968)
                            drawRoundRect(
                                color = rimColor,
                                topLeft = Offset(pad, pad),
                                size = Size(size.width - pad * 2f, size.height - pad * 2f),
                                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                                style = Stroke(width = 1.6.dp.toPx())
                            )
                            drawRoundRect(
                                color = frameColor.copy(alpha = if (palette.isDark) 0.28f else 0.22f),
                                topLeft = Offset(pad + 1.4.dp.toPx(), pad + 1.4.dp.toPx()),
                                size = Size(size.width - (pad + 1.4.dp.toPx()) * 2f, size.height - (pad + 1.4.dp.toPx()) * 2f),
                                cornerRadius = CornerRadius(12.6.dp.toPx(), 12.6.dp.toPx()),
                                style = Stroke(width = 0.8.dp.toPx())
                            )
                        }
                        id.sarama.autora.ui.theme.CarCockpitTheme.DAYLIGHT_CRYSTAL -> {
                            // Tema 6 (Emerald Armor): Sleek rounded gunmetal steel frame (no rivets)
                            val rimColor = if (palette.isDark) Color(0xFF4B5B55) else Color(0xFF8CA097)
                            drawRoundRect(
                                color = rimColor,
                                topLeft = Offset(pad, pad),
                                size = Size(size.width - pad * 2f, size.height - pad * 2f),
                                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                                style = Stroke(width = 1.6.dp.toPx())
                            )
                            drawRoundRect(
                                color = frameColor.copy(alpha = if (palette.isDark) 0.28f else 0.22f),
                                topLeft = Offset(pad + 1.4.dp.toPx(), pad + 1.4.dp.toPx()),
                                size = Size(size.width - (pad + 1.4.dp.toPx()) * 2f, size.height - (pad + 1.4.dp.toPx()) * 2f),
                                cornerRadius = CornerRadius(12.6.dp.toPx(), 12.6.dp.toPx()),
                                style = Stroke(width = 0.8.dp.toPx())
                            )
                        }
                        id.sarama.autora.ui.theme.CarCockpitTheme.AVIATION_HUD -> {
                            // Tema 7 (Aviation HUD): corner reticle brackets + subtle horizon lines
                            val rimColor = if (palette.isDark) Color(0xFF4B5563) else Color(0xFF94A3B8)
                            drawRoundRect(
                                color = rimColor.copy(alpha = 0.55f),
                                topLeft = Offset(pad, pad),
                                size = Size(size.width - pad * 2f, size.height - pad * 2f),
                                cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                                style = Stroke(width = 1.dp.toPx())
                            )
                            val bLen = 14.dp.toPx()
                            val bStroke = 2.dp.toPx()
                            val bCol = liveAuraColor.copy(alpha = if (palette.isDark) 0.90f else 0.78f)
                            drawLine(bCol, Offset(pad, pad), Offset(pad + bLen, pad), bStroke)
                            drawLine(bCol, Offset(pad, pad), Offset(pad, pad + bLen), bStroke)
                            drawLine(bCol, Offset(size.width - pad, pad), Offset(size.width - pad - bLen, pad), bStroke)
                            drawLine(bCol, Offset(size.width - pad, pad), Offset(size.width - pad, pad + bLen), bStroke)
                            drawLine(bCol, Offset(pad, size.height - pad), Offset(pad + bLen, size.height - pad), bStroke)
                            drawLine(bCol, Offset(pad, size.height - pad), Offset(pad, size.height - pad - bLen), bStroke)
                            drawLine(bCol, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - bLen, size.height - pad), bStroke)
                            drawLine(bCol, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - bLen), bStroke)
                        }
                        else -> {
                            // Tema 1, 4, 5: Sleek thin glowing theme border
                            drawRoundRect(
                                color = frameColor.copy(alpha = if (palette.isDark) 0.38f else 0.34f),
                                topLeft = Offset(pad, pad),
                                size = Size(size.width - pad * 2f, size.height - pad * 2f),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                                style = Stroke(width = 1.1.dp.toPx())
                            )
                        }
                    }
                }
            }

            // Vector Hero Pedestal overlay ONLY when user uploaded a custom gallery photo
            // (bundled Motor hero renders already have the exact 3D glowing studio pedestal baked in!)
            if (motorTheme != null && customPhotoExists) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.50f
                    val cy = size.height * 0.86f
                    val radarColor = if (palette.isDark) Color(0xFF00E5FF) else Color(0xFF0284C7)
                    val amberColor = if (palette.isDark) Color(0xFFFF9800) else Color(0xFFD97706)
                    val goldColor = if (palette.isDark) Color(0xFFFACC15) else Color(0xFFCA8A04)
                    val rxOuter = size.width * 0.35f
                    val ryOuter = size.height * 0.095f
                    val rxMid = size.width * 0.25f
                    val ryMid = size.height * 0.065f
                    val rxInner = size.width * 0.16f
                    val ryInner = size.height * 0.04f

                    when (motorTheme) {
                        MotorCockpitTheme.MOTOSPORT_CYAN -> {
                            drawOval(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        radarColor.copy(alpha = if (palette.isDark) 0.18f else 0.10f),
                                        radarColor.copy(alpha = if (palette.isDark) 0.06f else 0.03f),
                                        Color.Transparent
                                    ),
                                    center = Offset(cx, cy),
                                    radius = rxOuter * 1.1f
                                ),
                                topLeft = Offset(cx - rxOuter * 1.1f, cy - ryOuter * 1.3f),
                                size = Size(rxOuter * 2.2f, ryOuter * 2.6f)
                            )
                            drawOval(radarColor.copy(alpha = 0.24f), Offset(cx - rxOuter, cy - ryOuter), Size(rxOuter * 2f, ryOuter * 2f), style = Stroke(1.dp.toPx()))
                            drawOval(radarColor.copy(alpha = 0.36f), Offset(cx - rxMid, cy - ryMid), Size(rxMid * 2f, ryMid * 2f), style = Stroke(1.1.dp.toPx()))
                            drawOval(radarColor.copy(alpha = 0.46f), Offset(cx - rxInner, cy - ryInner), Size(rxInner * 2f, ryInner * 2f), style = Stroke(1.2.dp.toPx()))
                            val tickH = rxOuter * 0.10f
                            val tickColor = radarColor.copy(alpha = 0.38f)
                            val tickW = 1.dp.toPx()
                            drawLine(tickColor, Offset(cx - rxOuter - tickH, cy), Offset(cx - rxOuter * 0.90f, cy), tickW, StrokeCap.Round)
                            drawLine(tickColor, Offset(cx + rxOuter * 0.90f, cy), Offset(cx + rxOuter + tickH, cy), tickW, StrokeCap.Round)
                        }

                        MotorCockpitTheme.BIKORA_RACING_AMBER -> {
                            // Low-profile radar floor arcs + amber/cyan ticks beneath tires
                            drawOval(
                                brush = Brush.radialGradient(
                                    colors = listOf(radarColor.copy(alpha = if (palette.isDark) 0.15f else 0.09f), Color.Transparent),
                                    center = Offset(cx, cy),
                                    radius = rxOuter * 1.1f
                                ),
                                topLeft = Offset(cx - rxOuter * 1.1f, cy - ryOuter * 1.2f),
                                size = Size(rxOuter * 2.2f, ryOuter * 2.4f)
                            )
                            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            drawArc(
                                color = radarColor.copy(alpha = if (palette.isDark) 0.36f else 0.26f),
                                startAngle = 150f,
                                sweepAngle = 60f,
                                useCenter = false,
                                topLeft = Offset(cx - rxOuter, cy - ryOuter),
                                size = Size(rxOuter * 2f, ryOuter * 2f),
                                style = Stroke(width = 1.4.dp.toPx(), pathEffect = dash)
                            )
                            drawArc(
                                color = amberColor.copy(alpha = if (palette.isDark) 0.38f else 0.28f),
                                startAngle = -30f,
                                sweepAngle = 60f,
                                useCenter = false,
                                topLeft = Offset(cx - rxOuter, cy - ryOuter),
                                size = Size(rxOuter * 2f, ryOuter * 2f),
                                style = Stroke(width = 1.4.dp.toPx(), pathEffect = dash)
                            )
                            drawOval(radarColor.copy(alpha = 0.28f), Offset(cx - rxMid, cy - ryMid), Size(rxMid * 2f, ryMid * 2f), style = Stroke(1.dp.toPx()))
                        }

                        MotorCockpitTheme.NMAX_TOURING_SLATE -> {
                            // Flat concentric glowing cyan perspective oval rings
                            drawOval(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        radarColor.copy(alpha = if (palette.isDark) 0.20f else 0.12f),
                                        Color.Transparent
                                    ),
                                    center = Offset(cx, cy),
                                    radius = rxOuter * 1.15f
                                ),
                                topLeft = Offset(cx - rxOuter * 1.15f, cy - ryOuter * 1.3f),
                                size = Size(rxOuter * 2.3f, ryOuter * 2.6f)
                            )
                            drawOval(radarColor.copy(alpha = 0.22f), Offset(cx - rxOuter * 1.04f, cy - ryOuter * 1.04f), Size(rxOuter * 2.08f, ryOuter * 2.08f), style = Stroke(1.dp.toPx()))
                            drawOval(radarColor.copy(alpha = 0.36f), Offset(cx - rxMid * 1.02f, cy - ryMid * 1.02f), Size(rxMid * 2.04f, ryMid * 2.04f), style = Stroke(1.2.dp.toPx()))
                            drawOval(radarColor.copy(alpha = 0.46f), Offset(cx - rxInner * 1.04f, cy - ryInner * 1.04f), Size(rxInner * 2.08f, ryInner * 2.08f), style = Stroke(1.2.dp.toPx()))
                        }

                        MotorCockpitTheme.STEALTH_NIGHT_OPS -> {
                            // Flat 3D dark gunmetal turntable platform beneath tires
                            val platW = size.width * 0.68f
                            val platH = size.height * 0.15f
                            val platTop = cy - platH * 0.50f
                            val platLeft = cx - platW * 0.5f
                            val depth = 4.dp.toPx()
                            val sidePath = Path().apply {
                                addRoundRect(RoundRect(platLeft, platTop + depth, platLeft + platW, platTop + platH + depth, CornerRadius(18f, 18f)))
                            }
                            drawPath(sidePath, color = if (palette.isDark) Color(0x880A141E) else Color(0x4494A3B8))
                            drawPath(sidePath, color = radarColor.copy(alpha = 0.22f), style = Stroke(0.9.dp.toPx()))
                            val topPath = Path().apply {
                                addRoundRect(RoundRect(platLeft, platTop, platLeft + platW, platTop + platH, CornerRadius(18f, 18f)))
                            }
                            drawPath(
                                topPath,
                                brush = Brush.verticalGradient(
                                    if (palette.isDark) listOf(Color(0x55152330), Color(0x990D1822))
                                    else listOf(Color(0x55CBD5E1), Color(0x88E2E8F0))
                                )
                            )
                            drawPath(topPath, color = radarColor.copy(alpha = if (palette.isDark) 0.42f else 0.34f), style = Stroke(1.1.dp.toPx()))
                            drawOval(radarColor.copy(alpha = 0.30f), Offset(cx - rxMid * 0.90f, cy - ryMid * 0.90f), Size(rxMid * 1.80f, ryMid * 1.80f), style = Stroke(1.dp.toPx()))
                        }

                        MotorCockpitTheme.GLOVE_TACTILE_HIGH_VIS -> {
                            // Tactical Crown: concentric cyan disc beneath tires + soft floating cyan sparkles
                            drawOval(
                                brush = Brush.radialGradient(
                                    colors = listOf(radarColor.copy(alpha = if (palette.isDark) 0.20f else 0.12f), Color.Transparent),
                                    center = Offset(cx, cy),
                                    radius = rxOuter * 1.12f
                                ),
                                topLeft = Offset(cx - rxOuter * 1.12f, cy - ryOuter * 1.3f),
                                size = Size(rxOuter * 2.24f, ryOuter * 2.6f)
                            )
                            drawOval(radarColor.copy(alpha = 0.24f), Offset(cx - rxOuter, cy - ryOuter), Size(rxOuter * 2f, ryOuter * 2f), style = Stroke(1.dp.toPx()))
                            drawOval(radarColor.copy(alpha = 0.38f), Offset(cx - rxMid, cy - ryMid), Size(rxMid * 2f, ryMid * 2f), style = Stroke(1.2.dp.toPx()))
                            drawOval(radarColor.copy(alpha = 0.46f), Offset(cx - rxInner, cy - ryInner), Size(rxInner * 2f, ryInner * 2f), style = Stroke(1.2.dp.toPx()))
                            val sparkles = listOf(
                                Offset(cx - rxOuter * 0.80f, cy - ryOuter * 2.4f),
                                Offset(cx + rxOuter * 0.84f, cy - ryOuter * 2.0f),
                                Offset(cx - rxOuter * 0.56f, cy - ryOuter * 3.2f),
                                Offset(cx + rxOuter * 0.62f, cy - ryOuter * 2.9f)
                            )
                            sparkles.forEachIndexed { idx, pt ->
                                drawCircle(
                                    color = radarColor.copy(alpha = if (idx % 2 == 0) 0.42f else 0.28f),
                                    radius = if (idx % 2 == 0) 1.8.dp.toPx() else 1.2.dp.toPx(),
                                    center = pt
                                )
                            }
                        }

                        MotorCockpitTheme.RETRO_STREET_VOLT -> {
                            // Stealth Hex: subtle low-profile perspective hexagonal floor frame
                            val hexOuter = Path().apply {
                                val hw = size.width * 0.36f
                                val hh = size.height * 0.095f
                                moveTo(cx - hw * 0.62f, cy - hh)
                                lineTo(cx + hw * 0.62f, cy - hh)
                                lineTo(cx + hw, cy)
                                lineTo(cx + hw * 0.62f, cy + hh)
                                lineTo(cx - hw * 0.62f, cy + hh)
                                lineTo(cx - hw, cy)
                                close()
                            }
                            val hexInner = Path().apply {
                                val hw = size.width * 0.23f
                                val hh = size.height * 0.06f
                                moveTo(cx - hw * 0.62f, cy - hh)
                                lineTo(cx + hw * 0.62f, cy - hh)
                                lineTo(cx + hw, cy)
                                lineTo(cx + hw * 0.62f, cy + hh)
                                lineTo(cx - hw * 0.62f, cy + hh)
                                lineTo(cx - hw, cy)
                                close()
                            }
                            drawPath(hexOuter, color = goldColor.copy(alpha = if (palette.isDark) 0.08f else 0.05f))
                            drawPath(hexOuter, color = goldColor.copy(alpha = if (palette.isDark) 0.34f else 0.26f), style = Stroke(1.1.dp.toPx()))
                            drawPath(hexInner, color = radarColor.copy(alpha = if (palette.isDark) 0.28f else 0.22f), style = Stroke(0.9.dp.toPx()))
                            drawLine(radarColor.copy(alpha = 0.22f), Offset(cx - size.width * 0.36f, cy), Offset(cx + size.width * 0.36f, cy), 0.8.dp.toPx())
                        }

                        MotorCockpitTheme.SUPERBIKE_TFT -> {
                            val crimson = if (palette.isDark) Color(0xFFF43F5E) else Color(0xFFBE123C)
                            drawOval(
                                brush = Brush.radialGradient(
                                    colors = listOf(crimson.copy(alpha = if (palette.isDark) 0.20f else 0.12f), Color.Transparent),
                                    center = Offset(cx, cy),
                                    radius = rxOuter * 1.15f
                                ),
                                topLeft = Offset(cx - rxOuter * 1.15f, cy - ryOuter * 1.3f),
                                size = Size(rxOuter * 2.3f, ryOuter * 2.6f)
                            )
                            drawArc(crimson.copy(alpha = 0.52f), 140f, 100f, false, Offset(cx - rxOuter, cy - ryOuter), Size(rxOuter * 2f, ryOuter * 2f), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
                            drawArc(radarColor.copy(alpha = 0.48f), -40f, 100f, false, Offset(cx - rxOuter, cy - ryOuter), Size(rxOuter * 2f, ryOuter * 2f), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
                            drawOval(radarColor.copy(alpha = 0.30f), Offset(cx - rxInner, cy - ryInner), Size(rxInner * 2f, ryInner * 2f), style = Stroke(1.dp.toPx()))
                        }
                    }
                }
            }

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
            val heroPillHorizPad = if (isCar) 9.dp else if (useBundledMotorHero) 4.dp else 9.dp
            val heroPillVertPad = if (isCar) 7.dp else if (useBundledMotorHero) 2.dp else 7.dp
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = heroPillHorizPad, vertical = heroPillVertPad),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val safeText = when {
                    uiState.settings.valetModeEnabled -> "MODE BENGKEL"
                    isCar && uiState.carDoorsLocked -> "PINTU TERKUNCI"
                    uiState.lockModeAman -> if (isCar) "MODE AMAN AKTIF" else "MODE AMAN"
                    else -> if (isCar) "SISTEM SIAGA" else "MODE NORMAL"
                }
                val safeStyle = when {
                    uiState.settings.valetModeEnabled -> HeroBadgeStyle.VALET_WARNING
                    uiState.lockModeAman || (isCar && uiState.carDoorsLocked) -> HeroBadgeStyle.SECURITY_LOCKED
                    else -> HeroBadgeStyle.STANDBY
                }
                HeroStatusBadge(
                    text = safeText,
                    accent = safeColor,
                    style = safeStyle,
                    isDark = palette.isDark
                )

                val engineText = when {
                    isEngineRunning -> "MESIN HIDUP"
                    isCar -> "MESIN MATI • AMAN"
                    else -> "MESIN MATI"
                }
                val engineStyle = if (isEngineRunning) HeroBadgeStyle.ENGINE_RUNNING else HeroBadgeStyle.ENGINE_OFF
                HeroStatusBadge(
                    text = engineText,
                    accent = engineColor,
                    style = engineStyle,
                    isDark = palette.isDark
                )
            }

            // Bottom overlay: optional module temperature warning stacked ABOVE connection status + live telemetry chips
            val pillSurface = if (palette.isDark) Color(0xBB08101A) else Color(0xDDF8FAFC)
            var tempBannerDismissed by remember { mutableStateOf(false) }
            LaunchedEffect(uiState.moduleTempHigh) {
                if (!uiState.moduleTempHigh) tempBannerDismissed = false
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        start = heroPillHorizPad,
                        end = heroPillHorizPad,
                        bottom = heroPillVertPad
                    ),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (uiState.firmwareCapabilities.hasTempSensor && isOnline && uiState.moduleTempHigh && !tempBannerDismissed) {
                    val tempLabel = uiState.moduleTempC?.let {
                        String.format(Locale.US, " %.0f°C", it)
                    }.orEmpty()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.neonRed.copy(alpha = if (palette.isDark) 0.24f else 0.16f))
                            .border(1.dp, palette.neonRed.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = palette.neonRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Suhu perangkat tinggi$tempLabel — cek ventilasi (mesin tetap normal)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (palette.isDark) Color.White else palette.neonRed,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Tutup peringatan suhu",
                            tint = if (palette.isDark) Color.White.copy(alpha = 0.85f) else palette.neonRed,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { tempBannerDismissed = true }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ConnectionStatusRadarPill(
                        state = connVisualState,
                        label = connLabel,
                        connectedColor = palette.neonGreen,
                        connectingColor = palette.neonCyan,
                        disconnectedColor = palette.neonRed,
                        surfaceColor = pillSurface,
                        onClick = onRefreshConnection,
                        modifier = Modifier.padding(end = 6.dp)
                    )

                    FitSingleRowChips(
                        spacing = 4.dp,
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        val caps = uiState.firmwareCapabilities
                        // 1. Peringatan drop tegangan crank (prioritas tertinggi)
                        val crankMin = uiState.moduleCrankMinVolts
                        if (caps.hasBatteryAdc && crankMin != null && crankMin in 4.0f..10.19f) {
                            val crankColor = if (crankMin < 9.4f) palette.neonRed else palette.neonAmber
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(pillSurface)
                                    .border(1.dp, crankColor.copy(alpha = 0.72f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 7.dp, vertical = 3.5.dp)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "TURUN %.1fV", crankMin),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = crankColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        // 2. Tegangan aki utama + 4 segmen bar aki mini (#3 Instrument Telemetry Bar)
                        if (caps.hasBatteryAdc && battVolts != null && battVolts > 0f) {
                            val battColor = when {
                                battVolts >= 12.2f -> palette.neonGreen
                                battVolts >= id.sarama.autora.network.ModuleTelemetryParser.BATTERY_LOW_WARN_V -> palette.neonAmber
                                else -> palette.neonRed
                            }
                            val battSegments = when {
                                battVolts >= 13.3f -> 4
                                battVolts >= 12.5f -> 3
                                battVolts >= 11.8f -> 2
                                else -> 1
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(pillSurface)
                                    .border(1.dp, battColor.copy(alpha = 0.60f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 7.dp, vertical = 3.5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(1.5.dp)) {
                                    for (s in 1..4) {
                                        Box(
                                            modifier = Modifier
                                                .width(2.5.dp)
                                                .height(7.5.dp)
                                                .clip(RoundedCornerShape(1.dp))
                                                .background(
                                                    if (s <= battSegments) battColor
                                                    else battColor.copy(alpha = 0.20f)
                                                )
                                        )
                                    }
                                }
                                Text(
                                    text = String.format(Locale.US, "%.1fV", battVolts),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = battColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        // 2b. 5-bar indikator kedekatan sinyal Keyless (#3 Instrument Telemetry Bar)
                        val rssiNow = uiState.moduleRssi
                        if (isOnline && rssiNow != null && rssiNow in -110..-1) {
                            val proxBars = when {
                                rssiNow >= -58 -> 5
                                rssiNow >= -67 -> 4
                                rssiNow >= -76 -> 3
                                rssiNow >= -85 -> 2
                                else -> 1
                            }
                            val proxColor = if (proxBars >= 3) palette.neonGreen else palette.neonAmber
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(pillSurface)
                                    .border(1.dp, proxColor.copy(alpha = 0.48f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 6.dp, vertical = 3.5.dp),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                            ) {
                                for (b in 1..5) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.dp)
                                            .height((3 + b * 1.4f).dp)
                                            .clip(RoundedCornerShape(1.dp))
                                            .background(
                                                if (b <= proxBars) proxColor
                                                else proxColor.copy(alpha = 0.22f)
                                            )
                                    )
                                }
                            }
                        }

                        // 2c. Lencana konteks aktif (hanya muncul saat aktif)
                        val activeModeChip = when {
                            uiState.warmUpTimer.isRunning -> "PANAS" to palette.neonGreen
                            uiState.settings.silenceMode -> "SENYAP" to palette.neonAmber
                            else -> null
                        }
                        if (activeModeChip != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(pillSurface)
                                    .border(1.dp, activeModeChip.second.copy(alpha = 0.58f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 6.dp, vertical = 3.5.dp)
                            ) {
                                Text(
                                    text = activeModeChip.first,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = activeModeChip.second,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        // 3. Suhu modul
                        val tempC = uiState.moduleTempC
                        if (caps.hasTempSensor && isOnline && tempC != null) {
                            val tempColor = when {
                                uiState.moduleTempHigh || tempC >= 80f -> palette.neonRed
                                tempC >= 60f -> palette.neonAmber
                                else -> palette.neonCyan
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(pillSurface)
                                    .border(1.dp, tempColor.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 7.dp, vertical = 3.5.dp)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%.0f°C", tempC),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = tempColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        // 4. Status rem tangan (mobil)
                        if (caps.hasHandbrakeSensor && isOnline) {
                            val hbColor = if (uiState.carHandbrakeOn) palette.neonGreen else palette.neonAmber
                            val hbLabel = if (uiState.carHandbrakeOn) "REM TANGAN" else "REM LEPAS"
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(pillSurface)
                                    .border(1.dp, hbColor.copy(alpha = 0.60f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 7.dp, vertical = 3.5.dp)
                            ) {
                                Text(
                                    text = hbLabel,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = hbColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        // 5. Badge statis transmisi manual
                        if (uiState.selectedMotor?.isManualTransmission == true) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(pillSurface)
                                    .border(1.dp, palette.neonAmber.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 7.dp, vertical = 3.5.dp)
                            ) {
                                Text(
                                    text = "MANUAL",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.neonAmber,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // #1 Live Ambient Aura underbody glow & security scan sweep (lightweight, battery-friendly)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val underCenter = Offset(size.width * 0.5f, size.height * 0.78f)
                val underRadius = size.width * 0.38f
                val glowAlpha = if (palette.isDark) 0.22f * auraPulse else 0.12f * auraPulse
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(liveAuraColor.copy(alpha = glowAlpha), Color.Transparent),
                        center = underCenter,
                        radius = underRadius
                    ),
                    topLeft = Offset(underCenter.x - underRadius, underCenter.y - size.height * 0.18f),
                    size = Size(underRadius * 2f, size.height * 0.36f)
                )

                // Security scan sweep saat Mode Aman & online
                if (shouldScanSecurity && scanProgress >= -0.35f) {
                    val beamW = size.width * 0.34f
                    val bx = scanProgress * size.width - beamW * 0.5f
                    val by = size.height - 3.dp.toPx()
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, liveAuraColor.copy(alpha = 0.85f), Color.Transparent),
                            startX = bx,
                            endX = bx + beamW
                        ),
                        topLeft = Offset(bx, by),
                        size = Size(beamW, 2.5.dp.toPx())
                    )
                }
            }

            // #2 Welcome Puddle Light Projection saat buka kunci (Mode Aman -> Mode Normal)
            val wp = welcomeAnim.value
            if (wp in 0.01f..0.99f) {
                val wpAlpha = when {
                    wp < 0.24f -> (wp / 0.24f)
                    wp < 0.72f -> 1f
                    else -> ((1f - wp) / 0.28f)
                }.coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 34.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (palette.isDark) palette.neonCyan.copy(alpha = 0.20f * wpAlpha)
                            else Color(0xFF0F172A).copy(alpha = 0.78f * wpAlpha)
                        )
                        .border(
                            1.dp,
                            if (palette.isDark) Color.White.copy(alpha = 0.55f * wpAlpha)
                            else palette.neonCyan.copy(alpha = 0.85f * wpAlpha),
                            RoundedCornerShape(999.dp)
                        )
                        .padding(horizontal = 16.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = vehicleTitle.uppercase(Locale.ROOT),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White.copy(alpha = 0.96f * wpAlpha),
                        letterSpacing = 2.sp,
                        maxLines = 1
                    )
                }
            }

            // Flagship Ambient Floor Glow Line at bottom edge of framed hero (skip for frameless bundled Motor hero)
            if (!useBundledMotorHero) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    liveAuraColor.copy(alpha = 0.85f * auraPulse),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun FitSingleRowChips(
    spacing: Dp = 4.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        val spacingPx = spacing.roundToPx()
        val maxW = constraints.maxWidth
        val childConstraints = constraints.copy(
            minWidth = 0,
            maxWidth = if (constraints.hasBoundedWidth) maxW.coerceAtLeast(0) else Constraints.Infinity,
            minHeight = 0
        )
        val kept = ArrayList<androidx.compose.ui.layout.Placeable>(measurables.size)
        var usedWidth = 0
        var maxHeight = 0
        for (measurable in measurables) {
            val placeable = measurable.measure(childConstraints)
            val neededWidth = if (kept.isEmpty()) placeable.width else usedWidth + spacingPx + placeable.width
            if (constraints.hasBoundedWidth && neededWidth > maxW) {
                break
            }
            kept.add(placeable)
            usedWidth = neededWidth
            if (placeable.height > maxHeight) {
                maxHeight = placeable.height
            }
        }
        val layoutW = if (constraints.hasBoundedWidth) {
            usedWidth.coerceIn(constraints.minWidth, maxW)
        } else {
            usedWidth.coerceAtLeast(constraints.minWidth)
        }
        val layoutH = maxHeight.coerceAtLeast(constraints.minHeight)
        layout(layoutW, layoutH) {
            var x = 0
            for (placeable in kept) {
                val y = (layoutH - placeable.height) / 2
                placeable.placeRelative(x, y)
                x += placeable.width + spacingPx
            }
        }
    }
}
