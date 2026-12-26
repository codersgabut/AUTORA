package id.sarama.autora.feature.motor

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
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
// TEMA 5: TACTICAL CROWN (Ref: 1796769202075.jpg — Replaces Orbital Petal)
// Centered Bold Status Header + 6-Button Starburst Crown (2 Rounded Top Wedges,
// 2 Pointed Electric-Blue & Cyan Shield-Wings, 2 TRUE Concave Lower Blocks) +
// Glowing Inner Neon Bracket Arcs + Dual-Ring Center Dial + 2 Large Cards
// (glowing red shield siren) + 2 Slim Uniform Bottom Buttons
// ============================================================================

private enum class CrownClusterButton { AMAN, NORMAL, REMOTE, SILENT, FIND, WARMUP }

@Composable
internal fun TacticalCrownMotorCockpit(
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
    val electricBlue = if (isDark) Color(0xFF2979FF) else Color(0xFF1D4ED8)
    val green = if (isDark) Color(0xFF10E88A) else Color(0xFF059669)
    val amber = if (isDark) Color(0xFFFF9800) else Color(0xFFD97706)
    val red = if (isDark) Color(0xFFFF4D5A) else Color(0xFFDC2626)

    val tempText = actions.tempC?.let { String.format(Locale.US, "%.0f°C", it) } ?: "--°C"
    val battText = actions.batteryVolts?.takeIf { it > 0f }?.let { String.format(Locale.US, "%.1fV", it) } ?: "--V"

    var pressedButton by remember { mutableStateOf<CrownClusterButton?>(null) }
    val latestAman by rememberUpdatedState(actions.callbacks.onModeAman)
    val latestNormal by rememberUpdatedState(actions.callbacks.onModeNormal)
    val latestRemote by rememberUpdatedState(actions.onToggleRemoteRf)
    val latestSilent by rememberUpdatedState(actions.onToggleSilence)
    val latestFind by rememberUpdatedState(actions.callbacks.onFindMotor)
    val latestWarmUp by rememberUpdatedState(actions.onOpenWarmUpSheet)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // 1. Centered Bold Status & Real Telemetry Line
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val statusLabel = when {
                actions.ignitionOn -> "MESIN HIDUP"
                actions.lockAman -> "TERKUNCI & AMAN"
                else -> "SISTEM SIAGA"
            }
            val statusColor = when {
                actions.ignitionOn -> green
                actions.lockAman -> cyan
                else -> amber
            }
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A), fontWeight = FontWeight.ExtraBold)) {
                        append("STATUS: ")
                    }
                    withStyle(SpanStyle(color = statusColor, fontWeight = FontWeight.ExtraBold)) {
                        append(statusLabel)
                    }
                },
                fontFamily = ChakraPetchFamily,
                fontSize = 11.5.sp,
                lineHeight = 13.sp,
                maxLines = 1
            )
            Text(
                text = "Suhu: $tempText  •  Aki: $battText",
                fontSize = 8.5.sp,
                lineHeight = 10.sp,
                color = if (isDark) Color(0xFF94A8BD) else Color(0xFF475569),
                maxLines = 1
            )
        }

        // 2. 6-Button Starburst Crown + Glowing Inner Neon Bracket Arcs + Central Dual-Ring Dial
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(206.dp)
        ) {
            val w = with(density) { maxWidth.toPx() }
            val h = with(density) { maxHeight.toPx() }
            val cx = w * 0.50f
            val cy = with(density) { 114.dp.toPx() }

            val dialSize = 90.dp
            val dialR = with(density) { (dialSize / 2f).toPx() }
            val bracketR = dialR + with(density) { 7.dp.toPx() }
            val cutR = dialR + with(density) { 13.dp.toPx() }
            val topInR = dialR + with(density) { 12.dp.toPx() }
            val topOutR = dialR + with(density) { 54.dp.toPx() }
            val topMidR = (topInR + topOutR) * 0.52f
            val topCornerR = with(density) { 10.dp.toPx() }

            val padX = with(density) { 16.dp.toPx() }
            val lowTop = cy + with(density) { 23.dp.toPx() }
            val lowBot = h - with(density) { 4.dp.toPx() }
            val lowLeftRight = cx - with(density) { 38.dp.toPx() }
            val lowRightLeft = cx + with(density) { 38.dp.toPx() }
            val lowOuterR = with(density) { 12.dp.toPx() }
            val lowTipR = with(density) { 8.dp.toPx() }

            val peakOffset = minOf(w * 0.29f, with(density) { 100.dp.toPx() })
            val peakY = cy - with(density) { 44.dp.toPx() }
            val wingBotY = cy + with(density) { 18.dp.toPx() }
            val shieldTipR = with(density) { 8.dp.toPx() }
            val shieldOuterR = with(density) { 11.dp.toPx() }
            val shieldPeakR = with(density) { 13.dp.toPx() }
            val shieldArcInsetX = with(density) { 4.dp.toPx() }
            val shieldArcOffsetY = with(density) { 22.dp.toPx() }

            val amanPath = remember(cx, cy, topInR, topOutR, topCornerR) {
                buildRoundedAnnularSectorPath(cx, cy, topInR, topOutR, 218f, 48f, topCornerR)
            }
            val normalPath = remember(cx, cy, topInR, topOutR, topCornerR) {
                buildRoundedAnnularSectorPath(cx, cy, topInR, topOutR, 274f, 48f, topCornerR)
            }
            val remoteWingPath = remember(w, cx, cy, cutR, padX, peakOffset, peakY, shieldTipR, shieldOuterR, shieldPeakR) {
                buildCrownShieldWingPath(
                    cx = cx, cy = cy, cutR = cutR, outerX = padX,
                    peakOffset = peakOffset, peakY = peakY,
                    tipR = shieldTipR, oR = shieldOuterR, pR = shieldPeakR,
                    arcInsetX = shieldArcInsetX, arcOffsetY = shieldArcOffsetY,
                    isLeft = true
                )
            }
            val silentWingPath = remember(w, cx, cy, cutR, padX, peakOffset, peakY, shieldTipR, shieldOuterR, shieldPeakR) {
                buildCrownShieldWingPath(
                    cx = cx, cy = cy, cutR = cutR, outerX = w - padX,
                    peakOffset = peakOffset, peakY = peakY,
                    tipR = shieldTipR, oR = shieldOuterR, pR = shieldPeakR,
                    arcInsetX = shieldArcInsetX, arcOffsetY = shieldArcOffsetY,
                    isLeft = false
                )
            }
            val findBlockPath = remember(w, h, cx, cy, cutR, padX, lowTop, lowBot, lowLeftRight) {
                buildRoundedConcaveRectPath(padX, lowTop, lowLeftRight, lowBot, cx, cy, cutR, lowOuterR, lowTipR, CutoutCorner.TOP_END)
            }
            val warmBlockPath = remember(w, h, cx, cy, cutR, padX, lowTop, lowBot, lowRightLeft) {
                buildRoundedConcaveRectPath(lowRightLeft, lowTop, w - padX, lowBot, cx, cy, cutR, lowOuterR, lowTipR, CutoutCorner.TOP_START)
            }

            fun hitTestCrown(offset: Offset): CrownClusterButton? {
                val dx = offset.x - cx
                val dy = offset.y - cy
                val dist = hypot(dx, dy)
                if (dist < cutR - 2f) return null
                // Lower 2 concave blocks checked first in their vertical range
                if (offset.y in lowTop..lowBot) {
                    if (offset.x in padX..lowLeftRight) return CrownClusterButton.FIND
                    if (offset.x in lowRightLeft..(w - padX)) return CrownClusterButton.WARMUP
                }
                val deg = normalizeAngle360(atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI)
                return when {
                    dist <= topOutR + 6f && deg in 218f..266f -> CrownClusterButton.AMAN
                    dist <= topOutR + 6f && deg in 274f..322f -> CrownClusterButton.NORMAL
                    offset.x < cx && offset.y in (peakY - 6f)..(wingBotY + 4f) && offset.x >= padX - 4f -> CrownClusterButton.REMOTE
                    offset.x > cx && offset.y in (peakY - 6f)..(wingBotY + 4f) && offset.x <= w - padX + 4f -> CrownClusterButton.SILENT
                    else -> null
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(w, h, cx, cy, cutR) {
                        detectTapGestures(
                            onPress = { offset ->
                                pressedButton = hitTestCrown(offset)
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    pressedButton = null
                                }
                            },
                            onTap = { offset ->
                                when (hitTestCrown(offset)) {
                                    CrownClusterButton.AMAN -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestAman() }
                                    CrownClusterButton.NORMAL -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestNormal() }
                                    CrownClusterButton.REMOTE -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestRemote() }
                                    CrownClusterButton.SILENT -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestSilent() }
                                    CrownClusterButton.FIND -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestFind() }
                                    CrownClusterButton.WARMUP -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestWarmUp() }
                                    null -> Unit
                                }
                            }
                        )
                    }
            ) {
                // Soft ambient center glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(cyan.copy(alpha = if (isDark) 0.14f else 0.08f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = dialR * 2.1f
                    ),
                    radius = dialR * 2.1f,
                    center = Offset(cx, cy)
                )

                // Signature curved inner neon bracket arcs flanking the center dial
                val brRect = Size(bracketR * 2f, bracketR * 2f)
                val brTopLeft = Offset(cx - bracketR, cy - bracketR)
                // Left electric-blue glowing bracket arc (160..204 deg)
                drawArc(
                    color = electricBlue.copy(alpha = if (isDark) 0.38f else 0.22f),
                    startAngle = 160f,
                    sweepAngle = 44f,
                    useCenter = false,
                    topLeft = brTopLeft,
                    size = brRect,
                    style = Stroke(width = 7.5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = if (actions.remoteRfOn) Color(0xFF60A5FA) else electricBlue.copy(alpha = 0.85f),
                    startAngle = 160f,
                    sweepAngle = 44f,
                    useCenter = false,
                    topLeft = brTopLeft,
                    size = brRect,
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                )
                // Right vibrant cyan glowing bracket arc (-24..20 deg)
                drawArc(
                    color = cyan.copy(alpha = if (isDark) 0.38f else 0.22f),
                    startAngle = -24f,
                    sweepAngle = 44f,
                    useCenter = false,
                    topLeft = brTopLeft,
                    size = brRect,
                    style = Stroke(width = 7.5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = if (actions.silentOn) Color(0xFF67E8F9) else cyan.copy(alpha = 0.85f),
                    startAngle = -24f,
                    sweepAngle = 44f,
                    useCenter = false,
                    topLeft = brTopLeft,
                    size = brRect,
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                )
                // Subtle lower-left & lower-right slate-blue curved bracket arcs
                val lowBracketColor = if (isDark) Color(0xFF456684) else Color(0xFF94A3B8)
                drawArc(
                    color = lowBracketColor,
                    startAngle = 122f,
                    sweepAngle = 26f,
                    useCenter = false,
                    topLeft = brTopLeft,
                    size = brRect,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = lowBracketColor,
                    startAngle = 32f,
                    sweepAngle = 26f,
                    useCenter = false,
                    topLeft = brTopLeft,
                    size = brRect,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )

                // Top 2 rounded trapezoid wedges
                drawCrownShape(amanPath, cyan, actions.lockAman, pressedButton == CrownClusterButton.AMAN, isDark, luminousAlways = false)
                drawCrownShape(normalPath, green, !actions.lockAman, pressedButton == CrownClusterButton.NORMAL, isDark, luminousAlways = false)

                // Middle 2 density-independent curved shield-wings (signature electric-blue left & cyan-teal right glow)
                drawCrownShape(remoteWingPath, electricBlue, actions.remoteRfOn, pressedButton == CrownClusterButton.REMOTE, isDark, luminousAlways = true)
                drawCrownShape(silentWingPath, cyan, actions.silentOn, pressedButton == CrownClusterButton.SILENT, isDark, luminousAlways = true)

                // Lower 2 TRUE concave blocks
                drawCrownShape(findBlockPath, cyan, false, pressedButton == CrownClusterButton.FIND, isDark, luminousAlways = false)
                drawCrownShape(warmBlockPath, amber, actions.warmUpRunning, pressedButton == CrownClusterButton.WARMUP, isDark, luminousAlways = false)
            }

            // Labels & Icons inside all 6 buttons (centered, icon on top, zero definitions)
            CrownClusterLabel(
                pos = polarPoint(cx, cy, topMidR, 242f),
                title = "MODE AMAN",
                iconRes = R.drawable.ic_motor_antitheft,
                tint = if (actions.lockAman) cyan else if (isDark) Color(0xFFB3C5D8) else Color(0xFF1E3A5F),
                isDark = isDark,
                widthDp = 64.dp
            )
            CrownClusterLabel(
                pos = polarPoint(cx, cy, topMidR, 298f),
                title = "MODE NORMAL",
                iconRes = R.drawable.ic_motor_ignition,
                tint = if (!actions.lockAman) green else if (isDark) Color(0xFFB3C5D8) else Color(0xFF1E3A5F),
                isDark = isDark,
                widthDp = 68.dp
            )
            CrownClusterLabel(
                pos = Offset(cx - peakOffset * 0.80f, cy - with(density) { 4.dp.toPx() }),
                title = "REMOTE\nFISIK",
                iconRes = R.drawable.ic_util_rf,
                tint = if (actions.remoteRfOn) Color(0xFF93C5FD) else if (isDark) Color(0xFF60A5FA) else electricBlue,
                isDark = isDark,
                widthDp = 62.dp,
                maxLines = 2
            )
            CrownClusterLabel(
                pos = Offset(cx + peakOffset * 0.80f, cy - with(density) { 4.dp.toPx() }),
                title = "MODE\nSENYAP",
                iconRes = R.drawable.ic_act_silent,
                tint = if (actions.silentOn) Color(0xFF67E8F9) else cyan,
                isDark = isDark,
                widthDp = 62.dp,
                maxLines = 2
            )
            CrownClusterLabel(
                pos = Offset(padX + (lowLeftRight - padX) * 0.44f, lowTop + (lowBot - lowTop) * 0.56f),
                title = "CARI MOTOR",
                iconRes = R.drawable.ic_act_find_bike,
                tint = if (pressedButton == CrownClusterButton.FIND) cyan else if (isDark) Color(0xFFD5E3F0) else Color(0xFF334E68),
                isDark = isDark,
                widthDp = 76.dp
            )
            CrownClusterLabel(
                pos = Offset(lowRightLeft + (w - padX - lowRightLeft) * 0.56f, lowTop + (lowBot - lowTop) * 0.56f),
                title = if (actions.warmUpRunning) "PANAS ${actions.warmUpRemainingSeconds}s" else "PANASKAN",
                iconRes = R.drawable.ic_quick_warmup,
                tint = if (actions.warmUpRunning) amber else if (isDark) Color(0xFFD5E3F0) else Color(0xFF334E68),
                isDark = isDark,
                widthDp = 76.dp
            )

            // Center Dual-Ring Circular Dial (1-Button Multi-Status)
            TacticalCrownCenterDial(
                actions = actions,
                palette = palette,
                dialSize = dialSize,
                modifier = Modifier.offset {
                    IntOffset((cx - dialR).roundToInt(), (cy - dialR).roundToInt())
                }
            )
        }

        // 3. Two Large Lower Rounded-Rect Cards (HEMAT DAYA & SENSOR GETAR with glowing red shield aura)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CrownLargeRectCard(
                title = "HEMAT DAYA",
                iconRes = R.drawable.ic_act_batt_saver,
                accent = cyan,
                isActive = false,
                isDark = isDark,
                isGlass = palette.isGlassMode,
                onClick = actions.onRequestPowerSave,
                modifier = Modifier
                    .weight(1f)
                    .alpha(if (powerSaveAllowed) 1f else 0.45f)
            )
            CrownLargeRectCard(
                title = "SENSOR GETAR",
                iconRes = R.drawable.ic_act_shock,
                accent = red,
                isActive = actions.vibOn,
                isDark = isDark,
                isGlass = palette.isGlassMode,
                isRedShield = true,
                onClick = actions.onToggleVibrationSensor,
                modifier = Modifier.weight(1f)
            )
        }

        // 4. Two Uniform Centered Bottom Buttons (AUTO-START without switch & MODE BENGKEL)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val shape = RoundedCornerShape(12.dp)
            val botBgAlpha = if (palette.isGlassMode) (if (isDark) 0.78f else 0.84f) else 1f
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .alpha(if (autoStartEditable) 1f else 0.45f)
                    .clip(shape)
                    .background(
                        if (autoStartLit && isDark) green.copy(alpha = 0.20f)
                        else if (autoStartLit) green.copy(alpha = 0.14f)
                        else if (isDark) Color(0xFF0E1D2E).copy(alpha = botBgAlpha)
                        else Color(0xFFFFFFFF).copy(alpha = botBgAlpha)
                    )
                    .border(1.dp, if (autoStartLit) green.copy(alpha = 0.90f) else if (isDark) Color(0xFF233952) else Color(0xFFCBD8E6), shape)
                    .clickable(enabled = autoStartEditable) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onToggleAutoStart()
                    }
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_act_autostart),
                    contentDescription = "Auto-Start",
                    tint = if (autoStartLit) green else if (isDark) Color(0xFFB5C7D8) else Color(0xFF334E68),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "AUTO-START",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 9.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(shape)
                    .background(
                        if (actions.valetOn && isDark) palette.neonGold.copy(alpha = 0.20f)
                        else if (actions.valetOn) palette.neonGold.copy(alpha = 0.14f)
                        else if (isDark) Color(0xFF0E1D2E).copy(alpha = botBgAlpha)
                        else Color(0xFFFFFFFF).copy(alpha = botBgAlpha)
                    )
                    .border(1.dp, if (actions.valetOn) palette.neonGold else if (isDark) Color(0xFF233952) else Color(0xFFCBD8E6), shape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onToggleValetMode()
                    }
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_util_workshop),
                    contentDescription = "Mode Bengkel",
                    tint = if (actions.valetOn) palette.neonGold else if (isDark) Color(0xFFB5C7D8) else Color(0xFF334E68),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "MODE BENGKEL",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 9.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

private fun towardOffset(a: Offset, b: Offset, dist: Float): Offset {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val len = hypot(dx, dy).coerceAtLeast(1e-3f)
    return Offset(a.x + dx / len * dist, a.y + dy / len * dist)
}

private fun buildCrownShieldWingPath(
    cx: Float,
    cy: Float,
    cutR: Float,
    outerX: Float,
    peakOffset: Float,
    peakY: Float,
    tipR: Float,
    oR: Float,
    pR: Float,
    arcInsetX: Float,
    arcOffsetY: Float,
    isLeft: Boolean
): Path = Path().apply {
    val cutRect = Rect(cx - cutR, cy - cutR, cx + cutR, cy + cutR)
    val dTip = Math.toDegrees((tipR / cutR).toDouble()).toFloat()
    val aTop = if (isLeft) 208f else -28f
    val aBot = if (isLeft) 163.5f else 16.5f
    val iT = polarPoint(cx, cy, cutR, aTop)
    val iB = polarPoint(cx, cy, cutR, aBot)
    val startArcDeg = if (isLeft) aTop - dTip else aTop + dTip
    val endArcDeg = if (isLeft) aBot + dTip else aBot - dTip
    val iTArc = polarPoint(cx, cy, cutR, startArcDeg)
    val botOuter = Offset(outerX, iB.y)
    val peak = Offset(if (isLeft) cx - peakOffset else cx + peakOffset, peakY)
    val arcCtrl = Offset(if (isLeft) outerX + arcInsetX else outerX - arcInsetX, cy - arcOffsetY)

    val bIn = towardOffset(iB, botOuter, tipR)
    val bOut = towardOffset(botOuter, iB, oR)
    val oUp = towardOffset(botOuter, arcCtrl, oR)
    val pFromOuter = towardOffset(peak, arcCtrl, pR)
    val pToInner = towardOffset(peak, iT, pR)
    val tIn = towardOffset(iT, peak, tipR)

    moveTo(iTArc.x, iTArc.y)
    arcTo(cutRect, startArcDeg, endArcDeg - startArcDeg, false)
    quadraticTo(iB.x, iB.y, bIn.x, bIn.y)
    lineTo(bOut.x, bOut.y)
    quadraticTo(botOuter.x, botOuter.y, oUp.x, oUp.y)
    quadraticTo(arcCtrl.x, arcCtrl.y, pFromOuter.x, pFromOuter.y)
    quadraticTo(peak.x, peak.y, pToInner.x, pToInner.y)
    lineTo(tIn.x, tIn.y)
    quadraticTo(iT.x, iT.y, iTArc.x, iTArc.y)
    close()
}

private fun DrawScope.drawCrownShape(
    path: Path,
    accent: Color,
    isActive: Boolean,
    isPressed: Boolean,
    isDark: Boolean,
    luminousAlways: Boolean
) {
    val boost = if (isPressed) 0.14f else 0f
    drawPath(
        path,
        color = when {
            isActive && luminousAlways && isDark -> accent.copy(alpha = 0.34f + boost)
            isActive && isDark -> accent.copy(alpha = 0.24f + boost)
            isActive -> accent.copy(alpha = 0.18f + boost)
            luminousAlways && isDark -> accent.copy(alpha = 0.16f + boost)
            luminousAlways -> accent.copy(alpha = 0.10f + boost)
            isDark -> Color(0xFF142436).copy(alpha = 0.92f + boost)
            else -> Color(0xFFFFFFFF)
        }
    )
    if (isActive || luminousAlways) {
        drawPath(
            path,
            color = accent.copy(alpha = if (isActive) (if (isDark) 0.40f else 0.22f) else (if (isDark) 0.28f else 0.14f)),
            style = Stroke(width = 6.dp.toPx(), join = StrokeJoin.Round)
        )
    }
    drawPath(
        path,
        color = when {
            isActive -> accent
            luminousAlways -> accent.copy(alpha = if (isDark) 0.86f else 0.72f)
            isDark -> Color(0xFF334E6A)
            else -> Color(0xFFCBD8E6)
        },
        style = Stroke(width = if (isActive || luminousAlways) 1.6.dp.toPx() else 1.15.dp.toPx(), join = StrokeJoin.Round)
    )
}

@Composable
private fun CrownClusterLabel(
    pos: Offset,
    title: String,
    @DrawableRes iconRes: Int,
    tint: Color,
    isDark: Boolean,
    widthDp: Dp,
    maxLines: Int = 1
) {
    val density = LocalDensity.current
    val halfW = with(density) { (widthDp / 2f).toPx() }
    val halfH = with(density) { 20.dp.toPx() }
    Column(
        modifier = Modifier
            .offset { IntOffset((pos.x - halfW).roundToInt(), (pos.y - halfH).roundToInt()) }
            .width(widthDp)
            .height(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = title,
            fontFamily = ChakraPetchFamily,
            fontSize = 8.5.sp,
            lineHeight = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TacticalCrownCenterDial(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette,
    dialSize: Dp,
    modifier: Modifier = Modifier
) {
    val isDark = palette.isDark
    val stage = actions.centerStage
    val amber = if (isDark) Color(0xFFFF9800) else Color(0xFFD97706)
    val cyan = if (isDark) Color(0xFF00E5FF) else Color(0xFF0284C7)
    val red = if (isDark) Color(0xFFFF4D5A) else Color(0xFFDC2626)
    val innerColor by animateColorAsState(
        targetValue = when (stage) {
            CenterDialStage.CRANKING -> palette.neonGreen
            CenterDialStage.KONTAK_OFF -> red
            CenterDialStage.READY_STARTER -> Color(0xFFFFB020)
            CenterDialStage.KONTAK_ON -> amber
        },
        animationSpec = tween(160),
        label = "crown_inner_ring"
    )
    val gesture = rememberOneButtonDialModifier(actions)

    Box(
        modifier = modifier
            .size(dialSize)
            .scale(if (actions.starterPressed) 0.94f else 1f)
            .shadow(if (isDark) 18.dp else 4.dp, CircleShape, ambientColor = innerColor.copy(alpha = 0.62f), spotColor = cyan.copy(alpha = 0.50f))
            .clip(CircleShape)
            .then(gesture),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            // Glossy metallic dark housing
            drawCircle(if (isDark) Color(0xFF0C1A28) else Color(0xFFE2E8F0), radius = r * 0.98f, center = c)
            // Outer cyan metallic highlight rim
            drawCircle(cyan.copy(alpha = if (isDark) 0.36f else 0.22f), radius = r * 0.92f, center = c, style = Stroke(3.8.dp.toPx()))
            drawCircle(cyan.copy(alpha = 0.92f), radius = r * 0.92f, center = c, style = Stroke(1.4.dp.toPx()))
            // Dark recessed center
            drawCircle(
                brush = Brush.radialGradient(
                    if (isDark) listOf(Color(0xFF172A3D), Color(0xFF07111C))
                    else listOf(Color(0xFFFFFFFF), Color(0xFFE2E8F0)),
                    center = Offset(c.x, c.y - r * 0.2f),
                    radius = r
                ),
                radius = r * 0.84f,
                center = c
            )
            // Thick blazing amber-orange inner neon ring
            drawCircle(innerColor.copy(alpha = if (isDark) 0.46f else 0.24f), radius = r * 0.76f, center = c, style = Stroke(6.dp.toPx()))
            drawCircle(innerColor, radius = r * 0.76f, center = c, style = Stroke(2.6.dp.toPx()))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(
                painter = painterResource(id = actions.centerIconRes),
                contentDescription = actions.centerLabel,
                tint = innerColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = actions.centerLabel,
                fontFamily = ChakraPetchFamily,
                fontSize = 8.8.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CrownLargeRectCard(
    title: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    isDark: Boolean,
    isGlass: Boolean = false,
    isRedShield: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(14.dp)
    val redAura = isRedShield && isDark
    val alphaBase = if (isGlass) (if (isDark) 0.78f else 0.84f) else 1f
    Column(
        modifier = modifier
            .height(48.dp)
            .then(
                if (isRedShield && isActive && isDark) {
                    Modifier.shadow(12.dp, shape, ambientColor = accent.copy(alpha = 0.55f), spotColor = accent.copy(alpha = 0.55f))
                } else Modifier
            )
            .clip(shape)
            .background(
                Brush.radialGradient(
                    when {
                        isActive && isDark -> listOf(accent.copy(alpha = if (isRedShield) 0.40f else 0.28f), Color(0xFF0B1826).copy(alpha = alphaBase))
                        isActive -> listOf(accent.copy(alpha = 0.16f), Color(0xFFFFFFFF).copy(alpha = alphaBase))
                        redAura -> listOf(accent.copy(alpha = 0.22f), Color(0xFF131D2B).copy(alpha = alphaBase), Color(0xFF0B1826).copy(alpha = alphaBase))
                        isDark -> listOf(Color(0xFF142638).copy(alpha = alphaBase), Color(0xFF0B1826).copy(alpha = alphaBase))
                        else -> listOf(Color(0xFFFFFFFF).copy(alpha = alphaBase), Color(0xFFF1F5F9).copy(alpha = alphaBase))
                    }
                )
            )
            .border(
                width = if (isActive) 1.4.dp else 1.1.dp,
                color = if (isActive) accent.copy(alpha = 0.92f) else if (redAura) accent.copy(alpha = 0.45f) else if (isDark) Color(0xFF28425E) else Color(0xFFCBD8E6),
                shape = shape
            )
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            tint = if (isActive || isRedShield) accent else if (isDark) Color(0xFFD5E3F0) else Color(0xFF334E68),
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = title,
            fontFamily = ChakraPetchFamily,
            fontSize = 9.5.sp,
            lineHeight = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}
