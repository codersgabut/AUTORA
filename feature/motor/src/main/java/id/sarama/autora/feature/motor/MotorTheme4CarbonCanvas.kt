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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.core.designsystem.R
import id.sarama.autora.ui.theme.ChakraPetchFamily
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt

// ============================================================================
// TEMA 4: CARBON CONSOLE (Ref: 1796769575658.jpg)
// Smooth Metallic Trapezoid Tab + Woven Carbon-Fiber Deck + 4 TRUE Concave
// Double-Bezel Buttons Hugging Brushed-Metallic Dial + Glowing Horizontal LED
// Bars + 3 Double-Bezel Bottom Buttons + Slim 1-Line Telemetry & System Strip
// ============================================================================

private enum class CarbonDeckButton { AMAN, NORMAL, FIND, WARMUP }

@Composable
internal fun CarbonConsoleMotorCockpit(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette
) {
    val isDark = palette.isDark
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val autoStartEditable = !actions.engineStarted
    val autoStartLit = actions.keylessOn && autoStartEditable
    val powerSaveAllowed = !actions.ignitionOn && !actions.engineStarted

    val cyan = if (isDark) Color(0xFF00D8FF) else Color(0xFF0369A1)
    val green = if (isDark) Color(0xFF10E88A) else Color(0xFF059669)
    val amber = if (isDark) Color(0xFFFF9500) else Color(0xFFD97706)
    val red = if (isDark) Color(0xFFF43F5E) else Color(0xFFDC2626)

    var pressedButton by remember { mutableStateOf<CarbonDeckButton?>(null) }
    val latestAman by rememberUpdatedState(actions.callbacks.onModeAman)
    val latestNormal by rememberUpdatedState(actions.callbacks.onModeNormal)
    val latestFind by rememberUpdatedState(actions.callbacks.onFindMotor)
    val latestWarmUp by rememberUpdatedState(actions.onOpenWarmUpSheet)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // 1. Smooth Metallic Header Tab + Woven Carbon-Fiber Console Deck
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(266.dp)
        ) {
            val w = with(density) { maxWidth.toPx() }
            val h = with(density) { maxHeight.toPx() }
            val tabH = with(density) { 26.dp.toPx() }
            val cx = w * 0.50f
            val dialSize = 104.dp
            val dialR = with(density) { (dialSize / 2f).toPx() }
            val dialCy = with(density) { 120.dp.toPx() }
            val cutR = dialR + with(density) { 9.dp.toPx() }
            val padX = with(density) { 10.dp.toPx() }
            val outerR = with(density) { 12.dp.toPx() }
            val tipR = with(density) { 8.dp.toPx() }
            val midOuterR = with(density) { 11.dp.toPx() }
            val midTipR = with(density) { 7.dp.toPx() }

            val topBtnTop = with(density) { 34.dp.toPx() }
            val topBtnBot = with(density) { 115.dp.toPx() }
            val topLeftRight = cx - with(density) { 4.dp.toPx() }
            val topRightLeft = cx + with(density) { 4.dp.toPx() }

            val midBtnTop = with(density) { 126.dp.toPx() }
            val midBtnBot = with(density) { 190.dp.toPx() }
            val midLeftRight = cx - with(density) { 34.dp.toPx() }
            val midRightLeft = cx + with(density) { 34.dp.toPx() }

            val amanPath = remember(w, cx, dialCy, cutR) {
                buildRoundedConcaveRectPath(padX, topBtnTop, topLeftRight, topBtnBot, cx, dialCy, cutR, outerR, tipR, CutoutCorner.BOTTOM_END)
            }
            val normalPath = remember(w, cx, dialCy, cutR) {
                buildRoundedConcaveRectPath(topRightLeft, topBtnTop, w - padX, topBtnBot, cx, dialCy, cutR, outerR, tipR, CutoutCorner.BOTTOM_START)
            }
            val findPath = remember(w, cx, dialCy, cutR) {
                buildRoundedConcaveRectPath(padX, midBtnTop, midLeftRight, midBtnBot, cx, dialCy, cutR, midOuterR, midTipR, CutoutCorner.TOP_END)
            }
            val warmPath = remember(w, cx, dialCy, cutR) {
                buildRoundedConcaveRectPath(midRightLeft, midBtnTop, w - padX, midBtnBot, cx, dialCy, cutR, midOuterR, midTipR, CutoutCorner.TOP_START)
            }

            fun hitTestCarbonButton(offset: Offset): CarbonDeckButton? {
                val dist = hypot(offset.x - cx, offset.y - dialCy)
                if (dist < cutR - 2f) return null
                return when {
                    offset.x in padX..topLeftRight && offset.y in topBtnTop..topBtnBot -> CarbonDeckButton.AMAN
                    offset.x in topRightLeft..(w - padX) && offset.y in topBtnTop..topBtnBot -> CarbonDeckButton.NORMAL
                    offset.x in padX..midLeftRight && offset.y in midBtnTop..midBtnBot -> CarbonDeckButton.FIND
                    offset.x in midRightLeft..(w - padX) && offset.y in midBtnTop..midBtnBot -> CarbonDeckButton.WARMUP
                    else -> null
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(w, cx, dialCy, cutR) {
                        detectTapGestures(
                            onPress = { offset ->
                                pressedButton = hitTestCarbonButton(offset)
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    pressedButton = null
                                }
                            },
                            onTap = { offset ->
                                when (hitTestCarbonButton(offset)) {
                                    CarbonDeckButton.AMAN -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestAman() }
                                    CarbonDeckButton.NORMAL -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestNormal() }
                                    CarbonDeckButton.FIND -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestFind() }
                                    CarbonDeckButton.WARMUP -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestWarmUp() }
                                    null -> Unit
                                }
                            }
                        )
                    }
            ) {
                val frameColor = if (isDark) Color(0xFF53687D) else Color(0xFF94A3B8)
                val deckCorner = 16.dp.toPx()

                // 1. Carbon-weave body ONLY for y = tabH .. h
                val carbonBodyPath = Path().apply {
                    addRoundRect(RoundRect(0f, tabH, w, h, CornerRadius(deckCorner, deckCorner)))
                }
                drawCarbonWeave(carbonBodyPath, isDark)
                drawPath(
                    carbonBodyPath,
                    brush = Brush.verticalGradient(
                        listOf(frameColor.copy(alpha = 0.90f), if (isDark) Color(0xFF233240) else Color(0xFFCBD5E1))
                    ),
                    style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round)
                )

                // 2. Smooth metallic trapezoidal header tab (NOT carbon weave inside)
                val tabBotHalf = w * 0.34f
                val tabTopHalf = w * 0.27f
                val tabPath = buildRoundedPolygonPath(
                    points = listOf(
                        Offset(cx - tabBotHalf, tabH + 2.dp.toPx()),
                        Offset(cx - tabTopHalf, 0f),
                        Offset(cx + tabTopHalf, 0f),
                        Offset(cx + tabBotHalf, tabH + 2.dp.toPx())
                    ),
                    cornerR = 7.dp.toPx()
                )
                drawPath(
                    tabPath,
                    brush = Brush.verticalGradient(
                        if (isDark) listOf(Color(0xFF202D3A), Color(0xFF121B24))
                        else listOf(Color(0xFFF8FAFC), Color(0xFFCBD5E1))
                    )
                )
                drawPath(
                    tabPath,
                    color = frameColor.copy(alpha = 0.85f),
                    style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round)
                )

                // 3. Subtle horizontal recessed metallic groove at y = dialCy & vertical center seam above dial
                val seamColor = if (isDark) Color(0xFF475C70).copy(alpha = 0.45f) else Color(0xFF94A3B8).copy(alpha = 0.45f)
                drawLine(seamColor, Offset(padX, dialCy), Offset(cx - cutR - 2.dp.toPx(), dialCy), 1.4.dp.toPx())
                drawLine(seamColor, Offset(cx + cutR + 2.dp.toPx(), dialCy), Offset(w - padX, dialCy), 1.4.dp.toPx())
                drawLine(seamColor, Offset(cx, tabH + 6.dp.toPx()), Offset(cx, dialCy - cutR - 2.dp.toPx()), 1.2.dp.toPx())

                // 4. Four TRUE Concave Double-Bezel Buttons hugging the center dial
                drawDoubleBezelCarbonButton(amanPath, cyan, actions.lockAman, pressedButton == CarbonDeckButton.AMAN, isDark, Offset(cx - 80.dp.toPx(), topBtnTop + 30.dp.toPx()))
                drawDoubleBezelCarbonButton(normalPath, green, !actions.lockAman, pressedButton == CarbonDeckButton.NORMAL, isDark, Offset(cx + 80.dp.toPx(), topBtnTop + 30.dp.toPx()))
                drawDoubleBezelCarbonButton(findPath, cyan, false, pressedButton == CarbonDeckButton.FIND, isDark, Offset(cx - 90.dp.toPx(), midBtnTop + 28.dp.toPx()))
                drawDoubleBezelCarbonButton(warmPath, amber, actions.warmUpRunning, pressedButton == CarbonDeckButton.WARMUP, isDark, Offset(cx + 90.dp.toPx(), midBtnTop + 28.dp.toPx()))

                // 5. Horizontal Glowing LED Indicator Pills at upper-inner corners of AMAN (cyan) & NORMAL (green)
                val ledW = 22.dp.toPx()
                val ledH = 4.dp.toPx()
                val ledY = topBtnTop + 10.dp.toPx()
                val leftLedX = topLeftRight - ledW - 12.dp.toPx()
                val rightLedX = topRightLeft + 12.dp.toPx()
                if (actions.lockAman) {
                    drawRoundRect(cyan.copy(alpha = 0.42f), Offset(leftLedX - 2.dp.toPx(), ledY - 2.dp.toPx()), Size(ledW + 4.dp.toPx(), ledH + 4.dp.toPx()), CornerRadius(ledH, ledH))
                }
                drawRoundRect(if (actions.lockAman) cyan else cyan.copy(alpha = 0.25f), Offset(leftLedX, ledY), Size(ledW, ledH), CornerRadius(ledH / 2f, ledH / 2f))
                if (!actions.lockAman) {
                    drawRoundRect(green.copy(alpha = 0.42f), Offset(rightLedX - 2.dp.toPx(), ledY - 2.dp.toPx()), Size(ledW + 4.dp.toPx(), ledH + 4.dp.toPx()), CornerRadius(ledH, ledH))
                }
                drawRoundRect(if (!actions.lockAman) green else green.copy(alpha = 0.25f), Offset(rightLedX, ledY), Size(ledW, ledH), CornerRadius(ledH / 2f, ledH / 2f))
            }

            // Tab Header Title
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .height(26.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "AUTORA SMART KEY",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 10.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                    maxLines = 1
                )
            }

            // Safe-Centroid Labels (Icon on Top + Centered Title Below, away from concave arc)
            CarbonCanvasOverlayLabel(
                title = "MODE AMAN",
                iconRes = R.drawable.ic_motor_antitheft,
                tint = if (actions.lockAman) cyan else if (isDark) Color(0xFFB5C7D8) else Color(0xFF334E68),
                isDark = isDark,
                centerOffset = Offset(padX + (topLeftRight - padX) * 0.37f, topBtnTop + (topBtnBot - topBtnTop) * 0.56f)
            )
            CarbonCanvasOverlayLabel(
                title = "MODE NORMAL",
                iconRes = R.drawable.ic_motor_ignition,
                tint = if (!actions.lockAman) green else if (isDark) Color(0xFFB5C7D8) else Color(0xFF334E68),
                isDark = isDark,
                centerOffset = Offset(topRightLeft + (w - padX - topRightLeft) * 0.63f, topBtnTop + (topBtnBot - topBtnTop) * 0.56f)
            )
            CarbonCanvasOverlayLabel(
                title = "CARI MOTOR",
                iconRes = R.drawable.ic_act_find_bike,
                tint = if (pressedButton == CarbonDeckButton.FIND) cyan else if (isDark) Color(0xFFE2ECF5) else Color(0xFF334E68),
                isDark = isDark,
                centerOffset = Offset(padX + (midLeftRight - padX) * 0.39f, midBtnTop + (midBtnBot - midBtnTop) * 0.55f)
            )
            CarbonCanvasOverlayLabel(
                title = if (actions.warmUpRunning) "PANAS ${actions.warmUpRemainingSeconds}s" else "PANASKAN",
                iconRes = R.drawable.ic_quick_warmup,
                tint = if (actions.warmUpRunning) amber else if (isDark) Color(0xFFE2ECF5) else Color(0xFF334E68),
                isDark = isDark,
                centerOffset = Offset(midRightLeft + (w - padX - midRightLeft) * 0.61f, midBtnTop + (midBtnBot - midBtnTop) * 0.55f)
            )

            // Raised Brushed-Metallic Center Dial (1-Button Multi-Status)
            CarbonMetallicCenterDial(
                actions = actions,
                palette = palette,
                dialSize = dialSize,
                modifier = Modifier.offset {
                    IntOffset((cx - dialR).roundToInt(), (dialCy - dialR).roundToInt())
                }
            )

            // Bottom 3-Button Double-Bezel Row inside Carbon Deck (y = 203..257dp)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, bottom = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CarbonBottomDoubleBezelButton(
                    title = "AUTO-START",
                    iconRes = R.drawable.ic_act_autostart,
                    accent = cyan,
                    isActive = autoStartLit,
                    isDark = isDark,
                    enabled = autoStartEditable,
                    onClick = { if (autoStartEditable) actions.onToggleAutoStart() },
                    modifier = Modifier.weight(1f)
                )
                CarbonBottomDoubleBezelButton(
                    title = "REMOTE FISIK",
                    iconRes = R.drawable.ic_util_rf,
                    accent = cyan,
                    isActive = actions.remoteRfOn,
                    isDark = isDark,
                    onClick = actions.onToggleRemoteRf,
                    modifier = Modifier.weight(1f)
                )
                CarbonBottomDoubleBezelButton(
                    title = "SENSOR GETAR",
                    iconRes = R.drawable.ic_act_shock,
                    accent = red,
                    isActive = actions.vibOn,
                    isDark = isDark,
                    isDangerStyle = true,
                    onClick = actions.onToggleVibrationSensor,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 2. Slim 1-Line Real Telemetry Strip + 3 Uniform Centered System Buttons
        val battText = actions.batteryVolts?.takeIf { it > 0f }?.let { String.format(Locale.US, "%.1fV", it) } ?: "--V"
        val tempText = actions.tempC?.let { String.format(Locale.US, "%.0f°C", it) } ?: "--°C"
        val connText = when {
            actions.isOnline && actions.isBleActive -> "WiFi & BT"
            actions.isOnline -> "WiFi"
            else -> "Terputus"
        }
        val stripShape = RoundedCornerShape(10.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .clip(stripShape)
                .background(if (isDark) Color(0xFF101922) else Color(0xFFFFFFFF))
                .border(1.dp, if (isDark) Color(0xFF2B3D4E) else Color(0xFFCBD5E1), stripShape)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = "Aki: $battText", fontFamily = ChakraPetchFamily, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A), maxLines = 1)
            Text(text = "|", fontSize = 8.5.sp, color = if (isDark) Color(0xFF2B3D4E) else Color(0xFFCBD5E1))
            Text(text = "Suhu: $tempText", fontFamily = ChakraPetchFamily, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = cyan, maxLines = 1)
            Text(text = "|", fontSize = 8.5.sp, color = if (isDark) Color(0xFF2B3D4E) else Color(0xFFCBD5E1))
            Text(text = connText, fontFamily = ChakraPetchFamily, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = if (actions.isOnline) green else red, maxLines = 1)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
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

private fun DrawScope.drawDoubleBezelCarbonButton(
    path: Path,
    accent: Color,
    isActive: Boolean,
    isPressed: Boolean,
    isDark: Boolean,
    glowCenter: Offset
) {
    val boost = if (isPressed) 0.14f else 0f
    drawPath(
        path,
        brush = Brush.verticalGradient(
            if (isDark) listOf(Color(0xFF1D2B38), Color(0xFF0E1720))
            else listOf(Color(0xFFFFFFFF), Color(0xFFE7EEF4))
        )
    )
    if (isActive || isPressed) {
        drawPath(
            path,
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = (if (isDark) 0.34f else 0.18f) + boost), Color.Transparent),
                center = glowCenter,
                radius = 95.dp.toPx()
            )
        )
        drawPath(path, color = accent.copy(alpha = if (isDark) 0.32f else 0.18f), style = Stroke(5.dp.toPx(), join = StrokeJoin.Round))
    }
    // Thick outer gunmetal bezel
    drawPath(
        path,
        color = if (isDark) Color(0xFF3C4F62) else Color(0xFF94A3B8),
        style = Stroke(width = 3.6.dp.toPx(), join = StrokeJoin.Round)
    )
    // Inner dark recessed channel
    drawPath(
        path,
        color = if (isDark) Color(0xFF111B24) else Color(0xFFE2E8F0),
        style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round)
    )
    // Crisp inner neon / brushed-silver border
    drawPath(
        path,
        color = if (isActive) accent else if (isDark) Color(0xFF5D7388) else Color(0xFFCBD5E1),
        style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round)
    )
}

@Composable
private fun CarbonCanvasOverlayLabel(
    title: String,
    @DrawableRes iconRes: Int,
    tint: Color,
    isDark: Boolean,
    centerOffset: Offset
) {
    val density = LocalDensity.current
    val halfW = with(density) { 42.dp.toPx() }
    val halfH = with(density) { 20.dp.toPx() }
    Column(
        modifier = Modifier
            .offset { IntOffset((centerOffset.x - halfW).roundToInt(), (centerOffset.y - halfH).roundToInt()) }
            .width(84.dp)
            .height(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = title,
            fontFamily = ChakraPetchFamily,
            fontSize = 9.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CarbonBottomDoubleBezelButton(
    title: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    isDark: Boolean,
    isDangerStyle: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val outer = RoundedCornerShape(13.dp)
    val inner = RoundedCornerShape(10.dp)
    val crimsonLit = isDangerStyle && isActive
    Box(
        modifier = modifier
            .height(54.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .then(
                if (crimsonLit && isDark) {
                    Modifier.shadow(12.dp, outer, ambientColor = accent.copy(alpha = 0.60f), spotColor = accent.copy(alpha = 0.60f))
                } else Modifier
            )
            .clip(outer)
            .background(if (isDark) Color(0xFF1A2530) else Color(0xFFCBD5E1))
            .border(
                width = 1.4.dp,
                color = if (isActive) accent.copy(alpha = 0.92f) else if (isDark) Color(0xFF475C70) else Color(0xFF94A3B8),
                shape = outer
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(inner)
                .background(
                    Brush.radialGradient(
                        if (isActive && isDark) listOf(accent.copy(alpha = if (isDangerStyle) 0.40f else 0.28f), Color(0xFF0E1720))
                        else if (isActive) listOf(accent.copy(alpha = 0.20f), Color(0xFFF8FAFC))
                        else if (isDangerStyle && isDark) listOf(Color(0xFF33151B), Color(0xFF0F1720))
                        else if (isDark) listOf(Color(0xFF1D2B38), Color(0xFF0F1720))
                        else listOf(Color(0xFFFFFFFF), Color(0xFFE7EEF4))
                    )
                )
                .border(
                    width = 0.9.dp,
                    color = if (crimsonLit) Color(0xFFFF8A80).copy(alpha = 0.60f) else if (isActive) accent.copy(alpha = 0.45f) else if (isDark) Color(0xFF28394A) else Color(0xFFD5E1EC),
                    shape = inner
                )
                .padding(horizontal = 4.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = title,
                tint = if (isActive) accent else if (isDangerStyle && isDark) Color(0xFFFF8A80) else if (isDark) Color(0xFFD6E2ED) else Color(0xFF334E68),
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = title,
                fontFamily = ChakraPetchFamily,
                fontSize = 8.2.sp,
                lineHeight = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CarbonMetallicCenterDial(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette,
    dialSize: Dp,
    modifier: Modifier = Modifier
) {
    val isDark = palette.isDark
    val stage = actions.centerStage
    val amber = if (isDark) Color(0xFFFF9500) else Color(0xFFD97706)
    val red = if (isDark) Color(0xFFFF5252) else Color(0xFFDC2626)
    val ringColor by animateColorAsState(
        targetValue = when (stage) {
            CenterDialStage.CRANKING -> palette.neonGreen
            CenterDialStage.KONTAK_OFF -> red
            CenterDialStage.READY_STARTER -> Color(0xFFFFB020)
            CenterDialStage.KONTAK_ON -> amber
        },
        animationSpec = tween(160),
        label = "carbon_dial_ring"
    )
    val gesture = rememberOneButtonDialModifier(actions)

    Box(
        modifier = modifier
            .size(dialSize)
            .scale(if (actions.starterPressed) 0.94f else 1f)
            .shadow(if (isDark) 18.dp else 4.dp, CircleShape, ambientColor = ringColor.copy(alpha = 0.58f), spotColor = ringColor.copy(alpha = 0.58f))
            .clip(CircleShape)
            .then(gesture),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            // Raised brushed-metallic outer rim
            drawCircle(
                brush = Brush.sweepGradient(
                    if (isDark) listOf(Color(0xFF9FB0C2), Color(0xFF283542), Color(0xFFD5E0EB), Color(0xFF1F2B36), Color(0xFF9FB0C2))
                    else listOf(Color(0xFFFFFFFF), Color(0xFF94A3B8), Color(0xFFE2E8F0), Color(0xFF64748B), Color(0xFFFFFFFF))
                ),
                radius = r * 0.98f,
                center = c
            )
            // Inner recessed matte face
            drawCircle(
                brush = Brush.radialGradient(
                    if (isDark) listOf(Color(0xFF1E2B37), Color(0xFF0C141C))
                    else listOf(Color(0xFFFFFFFF), Color(0xFFE2E8F0)),
                    center = Offset(c.x, c.y - r * 0.2f),
                    radius = r
                ),
                radius = r * 0.86f,
                center = c
            )
            // Warm glowing amber halo ring
            drawCircle(ringColor.copy(alpha = if (isDark) 0.42f else 0.22f), radius = r * 0.82f, center = c, style = Stroke(6.5.dp.toPx()))
            drawCircle(ringColor, radius = r * 0.82f, center = c, style = Stroke(2.6.dp.toPx()))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(
                painter = painterResource(id = actions.centerIconRes),
                contentDescription = actions.centerLabel,
                tint = ringColor,
                modifier = Modifier.size(25.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = actions.centerLabel,
                fontFamily = ChakraPetchFamily,
                fontSize = 10.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}
