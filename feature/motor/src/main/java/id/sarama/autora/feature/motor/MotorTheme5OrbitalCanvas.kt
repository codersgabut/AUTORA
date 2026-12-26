package id.sarama.autora.feature.motor

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.core.designsystem.R
import id.sarama.autora.ui.theme.ChakraPetchFamily
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

// ============================================================================
// TEMA 5: ORBITAL PETAL (Ref: 1796769456757.jpg)
// Slim 3-Part Telemetry Strip + Trapezoidal Header Deck + 6 Curved Outer Petals
// Around Brushed-Chrome Cyan-Ringed Power Dial (Caption Below Dial) +
// Keyless Toggle Card + Slim 3-Pill System Row
// ============================================================================

private enum class OrbitalPetalSector { AMAN, NORMAL, FIND, WARMUP, REMOTE, VIB }

@Composable
internal fun OrbitalPetalMotorCockpit(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette
) {
    val isDark = palette.isDark
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val autoStartEditable = !actions.engineStarted
    val autoStartLit = actions.keylessOn && autoStartEditable
    val powerSaveAllowed = !actions.ignitionOn && !actions.engineStarted

    val cyan = if (isDark) Color(0xFF00E5FF) else Color(0xFF0284C7)
    val green = if (isDark) Color(0xFF10E88A) else Color(0xFF059669)
    val orange = if (isDark) Color(0xFFFF7043) else Color(0xFFEA580C)
    val red = if (isDark) Color(0xFFFF4D5A) else Color(0xFFDC2626)

    val tempText = actions.tempC?.let { String.format(Locale.US, "%.0f°C", it) } ?: "--°C"
    val battText = actions.batteryVolts?.takeIf { it > 0f }?.let { String.format(Locale.US, "%.1fV", it) } ?: "--V"

    var pressedSector by remember { mutableStateOf<OrbitalPetalSector?>(null) }
    val latestAman by rememberUpdatedState(actions.callbacks.onModeAman)
    val latestNormal by rememberUpdatedState(actions.callbacks.onModeNormal)
    val latestFind by rememberUpdatedState(actions.callbacks.onFindMotor)
    val latestWarmUp by rememberUpdatedState(actions.onOpenWarmUpSheet)
    val latestRemote by rememberUpdatedState(actions.onToggleRemoteRf)
    val latestVib by rememberUpdatedState(actions.onToggleVibrationSensor)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // 1. Slim 3-Part Telemetry Pill Bar
        val pillShape = RoundedCornerShape(999.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .clip(pillShape)
                .background(if (isDark) Color(0xFF0D1D2C) else Color(0xFFFFFFFF))
                .border(1.dp, if (isDark) Color(0xFF213A52) else Color(0xFFCBD8E6), pillShape)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = "Suhu: $tempText", fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, color = if (isDark) Color(0xFFB5CCE0) else Color(0xFF334155))
            Text(text = "|", fontSize = 9.sp, color = if (isDark) Color(0xFF28435C) else Color(0xFFCBD5E1))
            Text(text = "Aki: $battText", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A))
            Text(text = "|", fontSize = 9.sp, color = if (isDark) Color(0xFF28435C) else Color(0xFFCBD5E1))
            Text(text = "Modul: ESP32-C3", fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, color = cyan)
        }

        // 2. Sculpted Recessed Deck with 6 Curved Orbital Petals + Center Dial
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(232.dp)
        ) {
            val w = with(density) { maxWidth.toPx() }
            val h = with(density) { maxHeight.toPx() }
            val tabH = with(density) { 24.dp.toPx() }
            val cx = w * 0.50f
            val cy = tabH + (h - tabH) * 0.44f

            val dialSize = 90.dp
            val dialR = with(density) { (dialSize / 2f).toPx() }
            val inR = dialR + with(density) { 8.dp.toPx() }
            val outR = minOf(w * 0.46f, (h - tabH) * 0.44f)
            val midR = (inR + outR) * 0.53f

            // 6 Orbital Petals arranged around the center dial (wide 28° bottom throat for caption)
            val amanPath = remember(cx, cy, inR, outR) { buildAnnularSectorPath(cx, cy, inR, outR, 214f, 52f) }
            val normalPath = remember(cx, cy, inR, outR) { buildAnnularSectorPath(cx, cy, inR, outR, 274f, 52f) }
            val warmPath = remember(cx, cy, inR, outR) { buildAnnularSectorPath(cx, cy, inR, outR, -28f, 54f) }
            val vibPath = remember(cx, cy, inR, outR) { buildAnnularSectorPath(cx, cy, inR, outR, 34f, 42f) }
            val remotePath = remember(cx, cy, inR, outR) { buildAnnularSectorPath(cx, cy, inR, outR, 104f, 42f) }
            val findPath = remember(cx, cy, inR, outR) { buildAnnularSectorPath(cx, cy, inR, outR, 154f, 54f) }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(cx, cy, inR, outR) {
                        detectTapGestures(
                            onPress = { offset ->
                                val sector = hitTestOrbitalPetal(offset, cx, cy, inR, outR)
                                pressedSector = sector
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    pressedSector = null
                                }
                            },
                            onTap = { offset ->
                                when (hitTestOrbitalPetal(offset, cx, cy, inR, outR)) {
                                    OrbitalPetalSector.AMAN -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestAman() }
                                    OrbitalPetalSector.NORMAL -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestNormal() }
                                    OrbitalPetalSector.FIND -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestFind() }
                                    OrbitalPetalSector.WARMUP -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestWarmUp() }
                                    OrbitalPetalSector.REMOTE -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestRemote() }
                                    OrbitalPetalSector.VIB -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestVib() }
                                    null -> Unit
                                }
                            }
                        )
                    }
            ) {
                // Recessed deck housing with trapezoidal header tab
                val deckPath = Path().apply {
                    val r = 18.dp.toPx()
                    val tTop = w * 0.22f
                    val tBot = w * 0.29f
                    moveTo(r, tabH)
                    lineTo(cx - tBot, tabH)
                    lineTo(cx - tTop, 0f)
                    lineTo(cx + tTop, 0f)
                    lineTo(cx + tBot, tabH)
                    lineTo(w - r, tabH)
                    quadraticTo(w, tabH, w, tabH + r)
                    lineTo(w, h - r)
                    quadraticTo(w, h, w - r, h)
                    lineTo(r, h)
                    quadraticTo(0f, h, 0f, h - r)
                    lineTo(0f, tabH + r)
                    quadraticTo(0f, tabH, r, tabH)
                    close()
                }
                drawPath(
                    deckPath,
                    brush = Brush.verticalGradient(
                        if (palette.isGlassMode && isDark) listOf(Color(0x9912202E), Color(0xBB09121B))
                        else if (isDark) listOf(Color(0xFF142230), Color(0xFF0A141E))
                        else listOf(Color(0xFFF8FAFC), Color(0xFFE7EFF7))
                    )
                )
                drawPath(deckPath, color = if (isDark) Color(0xFF2B4258) else Color(0xFFCBD8E6), style = Stroke(1.3.dp.toPx(), join = StrokeJoin.Round))

                // Draw 6 curved petals
                drawOrbitalPetal(amanPath, cyan, actions.lockAman, pressedSector == OrbitalPetalSector.AMAN, isDark)
                drawOrbitalPetal(normalPath, green, !actions.lockAman, pressedSector == OrbitalPetalSector.NORMAL, isDark)
                drawOrbitalPetal(findPath, cyan, false, pressedSector == OrbitalPetalSector.FIND, isDark)
                drawOrbitalPetal(warmPath, orange, actions.warmUpRunning, pressedSector == OrbitalPetalSector.WARMUP, isDark)
                drawOrbitalPetal(remotePath, cyan, actions.remoteRfOn, pressedSector == OrbitalPetalSector.REMOTE, isDark)
                drawOrbitalPetal(vibPath, red, actions.vibOn, pressedSector == OrbitalPetalSector.VIB, isDark)
            }

            // Tab Header Label
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "REMOTE UTAMA",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 9.5.sp,
                    lineHeight = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
                )
                Text(
                    text = "(Orbital ESP32-C3)",
                    fontSize = 6.5.sp,
                    lineHeight = 7.5.sp,
                    color = if (isDark) Color(0xFF8EA5BA) else Color(0xFF64748B)
                )
            }

            // Labels & Icons inside the 6 petals
            OrbitalPetalLabel(cx, cy, midR, 240f, "MODE AMAN", R.drawable.ic_motor_antitheft, if (actions.lockAman) cyan else Color(0xFF9FB4C7), actions.lockAman, isDark)
            OrbitalPetalLabel(cx, cy, midR, 300f, "MODE NORMAL", R.drawable.ic_motor_ignition, if (!actions.lockAman) green else Color(0xFF9FB4C7), !actions.lockAman, isDark)
            OrbitalPetalLabel(cx, cy, midR, 181f, "CARI MOTOR", R.drawable.ic_act_find_bike, cyan, false, isDark)
            OrbitalPetalLabel(cx, cy, midR, -1f, if (actions.warmUpRunning) "PANAS ${actions.warmUpRemainingSeconds}s" else "PANASKAN", R.drawable.ic_quick_warmup, orange, actions.warmUpRunning, isDark)
            OrbitalPetalLabel(cx, cy, midR, 125f, "REMOTE FISIK", R.drawable.ic_util_rf, if (actions.remoteRfOn) cyan else Color(0xFF9FB4C7), actions.remoteRfOn, isDark)
            OrbitalPetalLabel(cx, cy, midR, 55f, "SENSOR GETAR", R.drawable.ic_act_shock, red, actions.vibOn, isDark)

            // Center Brushed-Chrome + Bright Cyan-Neon Ring Power Dial
            OrbitalChromePowerDial(
                actions = actions,
                palette = palette,
                dialSize = dialSize,
                modifier = Modifier.offset {
                    IntOffset((cx - dialR).roundToInt(), (cy - dialR).roundToInt())
                }
            )

            // Caption cleanly positioned right below center dial inside the open 28° bottom throat
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset {
                        IntOffset(0, (cy + dialR + with(density) { 4.dp.toPx() }).roundToInt())
                    }
                    .background(if (isDark) Color(0xD90A141E) else Color(0xE6EFF4F9), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = actions.centerLabel,
                    fontFamily = ChakraPetchFamily,
                    fontSize = 9.5.sp,
                    lineHeight = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
                    maxLines = 1
                )
                Text(
                    text = actions.centerSubtitle,
                    fontSize = 7.sp,
                    lineHeight = 8.sp,
                    color = when (actions.centerStage) {
                        CenterDialStage.CRANKING -> green
                        CenterDialStage.KONTAK_OFF -> red
                        CenterDialStage.READY_STARTER -> orange
                        CenterDialStage.KONTAK_ON -> if (isDark) Color(0xFF9FB4C7) else Color(0xFF475569)
                    },
                    maxLines = 1
                )
            }
        }

        // 3. Full-Width AUTO-START Toggle Card
        CyberHaloKeylessToggleCard(
            isActive = autoStartLit,
            enabled = autoStartEditable,
            palette = palette,
            onClick = { if (autoStartEditable) actions.onToggleAutoStart() }
        )

        // 4. Slim 3-Pill System Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CyberHaloCompactHorizontalTile(
                title = "MODE SENYAP",
                iconRes = R.drawable.ic_act_silent,
                accent = cyan,
                isActive = actions.silentOn,
                palette = palette,
                onClick = actions.onToggleSilence,
                modifier = Modifier.weight(1f)
            )
            CyberHaloCompactHorizontalTile(
                title = "HEMAT DAYA",
                iconRes = R.drawable.ic_act_batt_saver,
                accent = green,
                isActive = false,
                palette = palette,
                onClick = actions.onRequestPowerSave,
                modifier = Modifier
                    .weight(1f)
                    .alpha(if (powerSaveAllowed) 1f else 0.45f)
            )
            CyberHaloCompactHorizontalTile(
                title = "MODE BENGKEL",
                iconRes = R.drawable.ic_util_workshop,
                accent = palette.neonGold,
                isActive = actions.valetOn,
                palette = palette,
                onClick = actions.onToggleValetMode,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun hitTestOrbitalPetal(offset: Offset, cx: Float, cy: Float, inR: Float, outR: Float): OrbitalPetalSector? {
    val dx = offset.x - cx
    val dy = offset.y - cy
    val dist = hypot(dx, dy)
    if (dist !in inR..outR) return null
    val deg = normalizeAngle360(atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI)
    return when {
        deg in 214f..266f -> OrbitalPetalSector.AMAN
        deg in 274f..326f -> OrbitalPetalSector.NORMAL
        deg >= 332f || deg <= 26f -> OrbitalPetalSector.WARMUP
        deg in 34f..76f -> OrbitalPetalSector.VIB
        deg in 104f..146f -> OrbitalPetalSector.REMOTE
        deg in 154f..208f -> OrbitalPetalSector.FIND
        else -> null
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawOrbitalPetal(
    path: Path,
    accent: Color,
    isActive: Boolean,
    isPressed: Boolean,
    isDark: Boolean
) {
    val boost = if (isPressed) 0.14f else 0f
    drawPath(
        path,
        color = when {
            isActive && isDark -> accent.copy(alpha = 0.22f + boost)
            isActive -> accent.copy(alpha = 0.15f + boost)
            isDark -> Color(0xFF1A2A3A).copy(alpha = 0.85f + boost)
            else -> Color(0xFFFFFFFF)
        }
    )
    if (isActive) {
        drawPath(path, color = accent.copy(alpha = if (isDark) 0.30f else 0.18f), style = Stroke(4.5.dp.toPx(), join = StrokeJoin.Round))
    }
    drawPath(
        path,
        color = if (isActive) accent else if (isDark) Color(0xFF395066) else Color(0xFFCBD8E6),
        style = Stroke(width = if (isActive) 1.5.dp.toPx() else 1.dp.toPx(), join = StrokeJoin.Round)
    )
}

@Composable
private fun OrbitalPetalLabel(
    cx: Float,
    cy: Float,
    radius: Float,
    angleDeg: Float,
    label: String,
    iconRes: Int,
    tint: Color,
    isActive: Boolean,
    isDark: Boolean
) {
    val density = LocalDensity.current
    val pos = polarPoint(cx, cy, radius, angleDeg)
    val halfW = with(density) { 34.dp.toPx() }
    val halfH = with(density) { 17.dp.toPx() }
    Column(
        modifier = Modifier
            .offset { IntOffset((pos.x - halfW).roundToInt(), (pos.y - halfH).roundToInt()) }
            .width(68.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = label,
            tint = if (isActive || isDark) tint else Color(0xFF334E68),
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            fontFamily = ChakraPetchFamily,
            fontSize = 7.4.sp,
            lineHeight = 8.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun OrbitalChromePowerDial(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette,
    dialSize: Dp,
    modifier: Modifier = Modifier
) {
    val isDark = palette.isDark
    val stage = actions.centerStage
    val cyan = if (isDark) Color(0xFF00E5FF) else Color(0xFF0284C7)
    val orange = if (isDark) Color(0xFFFF7043) else Color(0xFFEA580C)
    val red = if (isDark) Color(0xFFFF4D5A) else Color(0xFFDC2626)
    val iconColor by animateColorAsState(
        targetValue = when (stage) {
            CenterDialStage.CRANKING -> palette.neonGreen
            CenterDialStage.KONTAK_OFF -> red
            CenterDialStage.READY_STARTER -> Color(0xFFFFB020)
            CenterDialStage.KONTAK_ON -> orange
        },
        animationSpec = tween(160),
        label = "orbital_icon"
    )
    val gesture = rememberOneButtonDialModifier(actions)

    Box(
        modifier = modifier
            .size(dialSize)
            .scale(if (actions.starterPressed) 0.94f else 1f)
            .shadow(if (isDark) 18.dp else 4.dp, CircleShape, ambientColor = cyan.copy(alpha = 0.65f), spotColor = cyan.copy(alpha = 0.65f))
            .clip(CircleShape)
            .then(gesture),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                brush = Brush.sweepGradient(
                    if (isDark) listOf(Color(0xFF94A3B8), Color(0xFF1E293B), Color(0xFFE2E8F0), Color(0xFF334155), Color(0xFF94A3B8))
                    else listOf(Color(0xFFFFFFFF), Color(0xFF94A3B8), Color(0xFFE2E8F0), Color(0xFF64748B), Color(0xFFFFFFFF))
                ),
                radius = r * 0.98f,
                center = c
            )
            drawCircle(
                brush = Brush.radialGradient(
                    if (isDark) listOf(Color(0xFF1A2C3E), Color(0xFF0A141E))
                    else listOf(Color(0xFFFFFFFF), Color(0xFFE2E8F0)),
                    center = Offset(c.x, c.y - r * 0.16f),
                    radius = r
                ),
                radius = r * 0.85f,
                center = c
            )
            // Bright cyan neon ring
            drawCircle(cyan.copy(alpha = if (isDark) 0.42f else 0.25f), radius = r * 0.80f, center = c, style = Stroke(6.dp.toPx()))
            drawCircle(cyan, radius = r * 0.80f, center = c, style = Stroke(2.6.dp.toPx()))
        }
        Icon(
            painter = painterResource(id = actions.centerIconRes),
            contentDescription = actions.centerLabel,
            tint = iconColor,
            modifier = Modifier.size(34.dp)
        )
    }
}
