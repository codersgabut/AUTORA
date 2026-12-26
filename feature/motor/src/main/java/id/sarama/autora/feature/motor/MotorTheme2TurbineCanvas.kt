package id.sarama.autora.feature.motor

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import kotlin.math.roundToInt

// ============================================================================
// TEMA 2: TURBINE WING (Ref: 1796769791384.jpg)
// Sculpted 3-Pod Gunmetal Wing Console + Diagonal Carbon-Fiber Bridge +
// Lower Shield Panel (2x2 Inset Double-Bevel Cards + Red Center-Bottom Button)
// ============================================================================

@Composable
internal fun TurbineWingMotorCockpit(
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
    val amber = if (isDark) Color(0xFFFF9800) else Color(0xFFD97706)
    val red = if (isDark) Color(0xFFE74C3C) else Color(0xFFDC2626)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Unified 3-Pod Wing Console + Carbon Bridge + Lower Shield Panel
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(318.dp)
        ) {
            val w = with(density) { maxWidth.toPx() }
            val cx = w * 0.50f
            val dialSize = 112.dp
            val dialR = with(density) { (dialSize / 2f).toPx() }
            val dialCy = with(density) { 66.dp.toPx() }
            val shieldTop = with(density) { 128.dp.toPx() }
            val shieldBot = with(density) { 282.dp.toPx() }

            // Background Sculpted Metallic Canvas: 4 layered metallic structures
            Canvas(modifier = Modifier.fillMaxSize()) {
                val frameTop = if (isDark) Color(0xFF344658) else Color(0xFFD5E0EC)
                val frameMid = if (isDark) Color(0xFF1A2633) else Color(0xFFE6EDF5)
                val frameBot = if (isDark) Color(0xFF0D1620) else Color(0xFFCBD5E1)
                val bezelStroke = if (isDark) Color(0xFF5D748B) else Color(0xFF94A3B8)

                // LAYER 1: Diagonal Carbon-Fiber Connecting Bridge underneath the wing console
                val bridgeTop = dialCy + 34.dp.toPx()
                val bridgeBot = shieldTop + 14.dp.toPx()
                val bridgePath = Path().apply {
                    moveTo(w * 0.14f, bridgeTop)
                    lineTo(w * 0.86f, bridgeTop)
                    lineTo(w * 0.89f, bridgeBot)
                    lineTo(w * 0.11f, bridgeBot)
                    close()
                }
                drawCarbonWeave(bridgePath, isDark)
                drawPath(
                    path = bridgePath,
                    color = bezelStroke.copy(alpha = if (isDark) 0.50f else 0.65f),
                    style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round)
                )

                // LAYER 2: Unified Sculpted 3D Gunmetal 3-Pod Outer Chassis
                val bossR = dialR + 12.dp.toPx()
                val shoulderTop = 26.dp.toPx()
                val shoulderBot = 104.dp.toPx()
                val outerR = 16.dp.toPx()
                val chassisPath = Path().apply {
                    moveTo(outerR, shoulderTop)
                    cubicTo(w * 0.24f, shoulderTop - 4.dp.toPx(), cx - bossR * 1.05f, shoulderTop - 5.dp.toPx(), cx - bossR * 0.72f, dialCy - bossR * 0.78f)
                    cubicTo(cx - bossR * 0.36f, dialCy - bossR * 1.08f, cx + bossR * 0.36f, dialCy - bossR * 1.08f, cx + bossR * 0.72f, dialCy - bossR * 0.78f)
                    cubicTo(cx + bossR * 1.05f, shoulderTop - 5.dp.toPx(), w * 0.76f, shoulderTop - 4.dp.toPx(), w - outerR, shoulderTop)
                    quadraticTo(w, shoulderTop, w, shoulderTop + outerR)
                    lineTo(w, shoulderBot - outerR)
                    quadraticTo(w, shoulderBot, w - outerR, shoulderBot)
                    cubicTo(w * 0.76f, shoulderBot + 4.dp.toPx(), cx + bossR * 1.05f, shoulderBot + 5.dp.toPx(), cx + bossR * 0.72f, dialCy + bossR * 0.78f)
                    cubicTo(cx + bossR * 0.36f, dialCy + bossR * 1.08f, cx - bossR * 0.36f, dialCy + bossR * 1.08f, cx - bossR * 0.72f, dialCy + bossR * 0.78f)
                    cubicTo(cx - bossR * 1.05f, shoulderBot + 5.dp.toPx(), w * 0.24f, shoulderBot + 4.dp.toPx(), outerR, shoulderBot)
                    quadraticTo(0f, shoulderBot, 0f, shoulderBot - outerR)
                    lineTo(0f, shoulderTop + outerR)
                    quadraticTo(0f, shoulderTop, outerR, shoulderTop)
                    close()
                }
                drawPath(
                    chassisPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(frameTop, frameMid, frameBot),
                        startY = dialCy - bossR,
                        endY = dialCy + bossR
                    )
                )
                // Recessed inner shadow rim & outer specular metallic highlight
                drawPath(
                    chassisPath,
                    color = Color.Black.copy(alpha = if (isDark) 0.45f else 0.10f),
                    style = Stroke(width = 4.dp.toPx(), join = StrokeJoin.Round)
                )
                drawPath(
                    chassisPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(bezelStroke, bezelStroke.copy(alpha = 0.42f), if (isDark) Color(0xFF1F2D3C) else Color(0xFF94A3B8))
                    ),
                    style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round)
                )

                // LAYER 3: Recessed Tapered Trapezoidal Wing Buttons INSIDE the Chassis
                val insetX = 7.dp.toPx()
                val wingHoleR = dialR + 9.dp.toPx()
                val innerRect = Rect(cx - wingHoleR, dialCy - wingHoleR, cx + wingHoleR, dialCy + wingHoleR)
                val outTop = 33.dp.toPx()
                val outBot = 97.dp.toPx()
                val inTop = 24.dp.toPx()
                val inBot = 106.dp.toPx()

                val dyTop = (dialCy - inTop).coerceIn(0f, wingHoleR - 1f)
                val dyBot = (inBot - dialCy).coerceIn(0f, wingHoleR - 1f)
                val dxTop = kotlin.math.sqrt((wingHoleR * wingHoleR - dyTop * dyTop).coerceAtLeast(0f))
                val dxBot = kotlin.math.sqrt((wingHoleR * wingHoleR - dyBot * dyBot).coerceAtLeast(0f))
                val halfAngTop = Math.toDegrees(kotlin.math.asin((dyTop / wingHoleR).coerceIn(0f, 1f).toDouble())).toFloat()
                val halfAngBot = Math.toDegrees(kotlin.math.asin((dyBot / wingHoleR).coerceIn(0f, 1f).toDouble())).toFloat()
                val wr = 10.dp.toPx()
                val tipR = 7.dp.toPx()
                val dTip = Math.toDegrees((tipR / wingHoleR).toDouble()).toFloat()

                val leftWingPath = Path().apply {
                    val ltSpan = (cx - dxTop - insetX - wr).coerceAtLeast(1f)
                    val lbSpan = (cx - dxBot - insetX - wr).coerceAtLeast(1f)
                    val ltBeforeX = cx - dxTop - tipR
                    val ltBeforeY = inTop + tipR * (outTop - inTop) / ltSpan
                    val ltArc = polarPoint(cx, dialCy, wingHoleR, 180f + halfAngTop - dTip)
                    val lbAfterX = cx - dxBot - tipR
                    val lbAfterY = inBot + tipR * (outBot - inBot) / lbSpan
                    moveTo(insetX + wr, outTop)
                    lineTo(ltBeforeX, ltBeforeY)
                    quadraticTo(cx - dxTop, inTop, ltArc.x, ltArc.y)
                    arcTo(innerRect, 180f + halfAngTop - dTip, -(halfAngTop + halfAngBot - 2f * dTip), false)
                    quadraticTo(cx - dxBot, inBot, lbAfterX, lbAfterY)
                    lineTo(insetX + wr, outBot)
                    quadraticTo(insetX, outBot, insetX, outBot - wr)
                    lineTo(insetX, outTop + wr)
                    quadraticTo(insetX, outTop, insetX + wr, outTop)
                    close()
                }
                val rightWingPath = Path().apply {
                    val rtSpan = ((w - insetX - wr) - (cx + dxTop)).coerceAtLeast(1f)
                    val rbSpan = ((w - insetX - wr) - (cx + dxBot)).coerceAtLeast(1f)
                    val rtBeforeX = cx + dxTop + tipR
                    val rtBeforeY = inTop + tipR * (outTop - inTop) / rtSpan
                    val rtArc = polarPoint(cx, dialCy, wingHoleR, -halfAngTop + dTip)
                    val rbAfterX = cx + dxBot + tipR
                    val rbAfterY = inBot + tipR * (outBot - inBot) / rbSpan
                    moveTo(w - insetX - wr, outTop)
                    lineTo(rtBeforeX, rtBeforeY)
                    quadraticTo(cx + dxTop, inTop, rtArc.x, rtArc.y)
                    arcTo(innerRect, -halfAngTop + dTip, halfAngTop + halfAngBot - 2f * dTip, false)
                    quadraticTo(cx + dxBot, inBot, rbAfterX, rbAfterY)
                    lineTo(w - insetX - wr, outBot)
                    quadraticTo(w - insetX, outBot, w - insetX, outBot - wr)
                    lineTo(w - insetX, outTop + wr)
                    quadraticTo(w - insetX, outTop, w - insetX - wr, outTop)
                    close()
                }

                val leftActive = actions.lockAman
                val rightActive = !actions.lockAman

                // Left Wing dark glass + radial cyan glow
                drawPath(
                    leftWingPath,
                    brush = Brush.verticalGradient(
                        if (isDark) listOf(Color(0xFF10202F), Color(0xFF07111A))
                        else listOf(Color(0xFFFFFFFF), Color(0xFFE7EFF7))
                    )
                )
                if (leftActive) {
                    drawPath(
                        leftWingPath,
                        brush = Brush.radialGradient(
                            colors = listOf(cyan.copy(alpha = if (isDark) 0.34f else 0.18f), Color.Transparent),
                            center = Offset(cx - wingHoleR - 30.dp.toPx(), dialCy),
                            radius = 90.dp.toPx()
                        )
                    )
                    drawPath(leftWingPath, color = cyan.copy(alpha = 0.30f), style = Stroke(4.5.dp.toPx(), join = StrokeJoin.Round))
                }
                drawPath(
                    leftWingPath,
                    color = if (leftActive) cyan else bezelStroke.copy(alpha = 0.55f),
                    style = Stroke(width = if (leftActive) 1.8.dp.toPx() else 1.2.dp.toPx(), join = StrokeJoin.Round)
                )

                // Right Wing dark glass + radial emerald glow
                drawPath(
                    rightWingPath,
                    brush = Brush.verticalGradient(
                        if (isDark) listOf(Color(0xFF0E2320), Color(0xFF07111A))
                        else listOf(Color(0xFFFFFFFF), Color(0xFFE7EFF7))
                    )
                )
                if (rightActive) {
                    drawPath(
                        rightWingPath,
                        brush = Brush.radialGradient(
                            colors = listOf(green.copy(alpha = if (isDark) 0.34f else 0.18f), Color.Transparent),
                            center = Offset(cx + wingHoleR + 30.dp.toPx(), dialCy),
                            radius = 90.dp.toPx()
                        )
                    )
                    drawPath(rightWingPath, color = green.copy(alpha = 0.30f), style = Stroke(4.5.dp.toPx(), join = StrokeJoin.Round))
                }
                drawPath(
                    rightWingPath,
                    color = if (rightActive) green else bezelStroke.copy(alpha = 0.55f),
                    style = Stroke(width = if (rightActive) 1.8.dp.toPx() else 1.2.dp.toPx(), join = StrokeJoin.Round)
                )

                // Glowing Horizontal LED Pills with outer halo near upper-inner corners
                val ledW = 20.dp.toPx()
                val ledH = 4.dp.toPx()
                val leftLedX = cx - dxBot - ledW + 2.dp.toPx()
                val rightLedX = cx + dxBot - 2.dp.toPx()
                val ledY = inTop + 9.dp.toPx()
                if (leftActive) {
                    drawRoundRect(
                        color = cyan.copy(alpha = 0.42f),
                        topLeft = Offset(leftLedX - 2.dp.toPx(), ledY - 2.dp.toPx()),
                        size = Size(ledW + 4.dp.toPx(), ledH + 4.dp.toPx()),
                        cornerRadius = CornerRadius(ledH, ledH)
                    )
                }
                drawRoundRect(
                    color = if (leftActive) cyan else cyan.copy(alpha = 0.25f),
                    topLeft = Offset(leftLedX, ledY),
                    size = Size(ledW, ledH),
                    cornerRadius = CornerRadius(ledH / 2f, ledH / 2f)
                )
                if (rightActive) {
                    drawRoundRect(
                        color = green.copy(alpha = 0.42f),
                        topLeft = Offset(rightLedX - 2.dp.toPx(), ledY - 2.dp.toPx()),
                        size = Size(ledW + 4.dp.toPx(), ledH + 4.dp.toPx()),
                        cornerRadius = CornerRadius(ledH, ledH)
                    )
                }
                drawRoundRect(
                    color = if (rightActive) green else green.copy(alpha = 0.25f),
                    topLeft = Offset(rightLedX, ledY),
                    size = Size(ledW, ledH),
                    cornerRadius = CornerRadius(ledH / 2f, ledH / 2f)
                )

                // LAYER 4: Sculpted Lower Gunmetal Shield Panel with wide center-bottom cradle notch
                val sr = 20.dp.toPx()
                val notchHalfW = 88.dp.toPx()
                val notchDrop = 16.dp.toPx()
                val shieldPath = Path().apply {
                    moveTo(sr, shieldTop)
                    lineTo(w - sr, shieldTop)
                    quadraticTo(w, shieldTop, w, shieldTop + sr)
                    lineTo(w, shieldBot - sr)
                    quadraticTo(w, shieldBot, w - sr, shieldBot)
                    lineTo(cx + notchHalfW, shieldBot)
                    quadraticTo(cx + notchHalfW - 8.dp.toPx(), shieldBot, cx + notchHalfW - 14.dp.toPx(), shieldBot + notchDrop * 0.65f)
                    quadraticTo(cx + notchHalfW - 22.dp.toPx(), shieldBot + notchDrop, cx + notchHalfW - 34.dp.toPx(), shieldBot + notchDrop)
                    lineTo(cx - notchHalfW + 34.dp.toPx(), shieldBot + notchDrop)
                    quadraticTo(cx - notchHalfW + 22.dp.toPx(), shieldBot + notchDrop, cx - notchHalfW + 14.dp.toPx(), shieldBot + notchDrop * 0.65f)
                    quadraticTo(cx - notchHalfW + 8.dp.toPx(), shieldBot, cx - notchHalfW, shieldBot)
                    lineTo(sr, shieldBot)
                    quadraticTo(0f, shieldBot, 0f, shieldBot - sr)
                    lineTo(0f, shieldTop + sr)
                    quadraticTo(0f, shieldTop, sr, shieldTop)
                    close()
                }
                drawPath(
                    shieldPath,
                    brush = Brush.verticalGradient(
                        if (palette.isGlassMode && isDark) listOf(Color(0xA614202E), Color(0xCC0A131C))
                        else if (isDark) listOf(Color(0xFF152230), Color(0xFF0C151F), Color(0xFF080F17))
                        else listOf(Color(0xFFF8FAFC), Color(0xFFE8EEF4), Color(0xFFDCE4ED))
                    )
                )
                // Double-bezel outer gunmetal rim
                drawPath(
                    shieldPath,
                    color = if (isDark) Color(0xFF121C26) else Color(0xFFCBD5E1),
                    style = Stroke(width = 4.dp.toPx(), join = StrokeJoin.Round)
                )
                drawPath(
                    shieldPath,
                    brush = Brush.verticalGradient(
                        listOf(
                            if (isDark) Color(0xFF5D748B) else Color(0xFF94A3B8),
                            if (isDark) Color(0xFF233446) else Color(0xFFCBD5E1)
                        )
                    ),
                    style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round)
                )
                // Top specular gradient trim line
                drawLine(
                    brush = Brush.horizontalGradient(listOf(Color.Transparent, cyan.copy(alpha = 0.55f), amber.copy(alpha = 0.55f), Color.Transparent)),
                    start = Offset(w * 0.14f, shieldTop + 1.5.dp.toPx()),
                    end = Offset(w * 0.86f, shieldTop + 1.5.dp.toPx()),
                    strokeWidth = 1.6.dp.toPx()
                )
            }

            // Left Wing Tap Area: MODE AMAN
            Column(
                modifier = Modifier
                    .offset { IntOffset(with(density) { 8.dp.toPx() }.roundToInt(), with(density) { 33.dp.toPx() }.roundToInt()) }
                    .width(with(density) { (cx - dialR - 18.dp.toPx()).coerceAtLeast(48f).toDp() })
                    .height(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.callbacks.onModeAman()
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_motor_antitheft),
                    contentDescription = "Mode Aman",
                    tint = if (actions.lockAman) cyan else if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "MODE AMAN",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }

            // Right Wing Tap Area: MODE NORMAL
            Column(
                modifier = Modifier
                    .offset { IntOffset((cx + dialR + with(density) { 10.dp.toPx() }).roundToInt(), with(density) { 33.dp.toPx() }.roundToInt()) }
                    .width(with(density) { (cx - dialR - 18.dp.toPx()).coerceAtLeast(48f).toDp() })
                    .height(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.callbacks.onModeNormal()
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_motor_ignition),
                    contentDescription = "Mode Normal",
                    tint = if (!actions.lockAman) green else if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "MODE NORMAL",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }

            // Center Circular Chrome-Slate Bezel Dial (1-Button Multi-Status)
            TurbineCenterDial(
                actions = actions,
                palette = palette,
                dialSize = dialSize,
                modifier = Modifier.offset {
                    IntOffset((cx - dialR).roundToInt(), (dialCy - dialR).roundToInt())
                }
            )

            // 2x2 Inset Double-Bordered Cards inside Lower Shield Panel
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 142.dp, start = 14.dp, end = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Top-Left: AUTO-START (uniform button, no toggle switch)
                    TurbineInsetCard(
                        title = "AUTO-START",
                        iconRes = R.drawable.ic_act_autostart,
                        accent = cyan,
                        isActive = autoStartLit,
                        enabled = autoStartEditable,
                        palette = palette,
                        onClick = { if (autoStartEditable) actions.onToggleAutoStart() },
                        modifier = Modifier.weight(1f)
                    )
                    // Top-Right: CARI MOTOR
                    TurbineInsetCard(
                        title = "CARI MOTOR",
                        iconRes = R.drawable.ic_act_find_bike,
                        accent = cyan,
                        isActive = false,
                        palette = palette,
                        onClick = { actions.callbacks.onFindMotor() },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Bottom-Left: PANASKAN
                    TurbineInsetCard(
                        title = if (actions.warmUpRunning) "PANAS ${actions.warmUpRemainingSeconds}s" else "PANASKAN",
                        iconRes = R.drawable.ic_quick_warmup,
                        accent = amber,
                        isActive = actions.warmUpRunning,
                        palette = palette,
                        onClick = actions.onOpenWarmUpSheet,
                        modifier = Modifier.weight(1f)
                    )
                    // Bottom-Right (User Decision #2): REMOTE FISIK
                    TurbineInsetCard(
                        title = "REMOTE FISIK",
                        iconRes = R.drawable.ic_util_rf,
                        accent = amber,
                        isActive = actions.remoteRfOn,
                        palette = palette,
                        onClick = actions.onToggleRemoteRf,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Wide Protruding Luminous Crimson-Red Center-Bottom Button: SENSOR GETAR
            val vibActive = actions.vibOn
            val vibOuter = RoundedCornerShape(16.dp)
            val vibInner = RoundedCornerShape(13.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp)
                    .width(164.dp)
                    .height(46.dp)
                    .then(
                        if (isDark) {
                            Modifier.shadow(
                                elevation = if (vibActive) 16.dp else 8.dp,
                                shape = vibOuter,
                                ambientColor = red.copy(alpha = if (vibActive) 0.78f else 0.42f),
                                spotColor = red.copy(alpha = if (vibActive) 0.78f else 0.42f)
                            )
                        } else Modifier
                    )
                    .clip(vibOuter)
                    .background(if (isDark) Color(0xFF1F090C) else Color(0xFFFCA5A5))
                    .border(
                        width = if (vibActive) 1.6.dp else 1.2.dp,
                        color = if (vibActive) Color(0xFFFF8A80) else red.copy(alpha = 0.72f),
                        shape = vibOuter
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onToggleVibrationSensor()
                    }
                    .padding(2.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(vibInner)
                        .background(
                            Brush.verticalGradient(
                                if (vibActive) {
                                    listOf(Color(0xFFE74C3C), Color(0xFFB91C1C), Color(0xFF991B1B))
                                } else if (isDark) {
                                    listOf(Color(0xFF4E121A), Color(0xFF2A0A0F))
                                } else {
                                    listOf(Color(0xFFFEE2E2), Color(0xFFFECACA))
                                }
                            )
                        )
                        .border(
                            width = 0.9.dp,
                            color = if (vibActive) Color(0xFFFFB4AB).copy(alpha = 0.55f) else red.copy(alpha = 0.38f),
                            shape = vibInner
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_act_shock),
                            contentDescription = "Sensor Getar",
                            tint = if (vibActive) Color.White else if (isDark) Color(0xFFFF8A80) else red,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "SENSOR GETAR",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 9.5.sp,
                            lineHeight = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (vibActive) Color.White else if (isDark) Color(0xFFFEE2E2) else Color(0xFF7F1D1D),
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Compact 3-Capsule Metallic System Strip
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
                accent = red,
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

@Composable
private fun TurbineCenterDial(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette,
    dialSize: Dp,
    modifier: Modifier = Modifier
) {
    val isDark = palette.isDark
    val stage = actions.centerStage
    val cyan = if (isDark) Color(0xFF00E5FF) else Color(0xFF0284C7)
    val amber = if (isDark) Color(0xFFFF9800) else Color(0xFFD97706)
    val red = if (isDark) Color(0xFFFF5252) else Color(0xFFDC2626)
    val innerRing by animateColorAsState(
        targetValue = when (stage) {
            CenterDialStage.CRANKING -> palette.neonGreen
            CenterDialStage.KONTAK_OFF -> red
            CenterDialStage.READY_STARTER -> Color(0xFFFFB020)
            CenterDialStage.KONTAK_ON -> amber
        },
        animationSpec = tween(160),
        label = "turbine_inner_ring"
    )
    val gesture = rememberOneButtonDialModifier(actions)

    Box(
        modifier = modifier
            .size(dialSize)
            .scale(if (actions.starterPressed) 0.94f else 1f)
            .shadow(
                elevation = if (isDark) 18.dp else 4.dp,
                shape = CircleShape,
                ambientColor = innerRing.copy(alpha = 0.55f),
                spotColor = cyan.copy(alpha = 0.45f)
            )
            .clip(CircleShape)
            .then(gesture),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            // Chrome-slate outer bezel
            drawCircle(
                brush = Brush.sweepGradient(
                    if (isDark) listOf(Color(0xFF6B8196), Color(0xFF1F2D3B), Color(0xFF94A8BA), Color(0xFF1B2734), Color(0xFF6B8196))
                    else listOf(Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFFFFFFFF), Color(0xFFCBD5E1), Color(0xFFE2E8F0))
                ),
                radius = r * 0.97f,
                center = c
            )
            // Dark recessed center
            drawCircle(
                brush = Brush.radialGradient(
                    if (isDark) listOf(Color(0xFF152536), Color(0xFF0A141E), Color(0xFF050A10))
                    else listOf(Color(0xFFFFFFFF), Color(0xFFF1F5F9), Color(0xFFDCE4EC)),
                    center = Offset(c.x, c.y - r * 0.2f),
                    radius = r * 1.1f
                ),
                radius = r * 0.87f,
                center = c
            )
            // Outer glowing cyan ring
            drawCircle(cyan.copy(alpha = if (isDark) 0.34f else 0.22f), radius = r * 0.86f, center = c, style = Stroke(3.6.dp.toPx()))
            drawCircle(cyan.copy(alpha = 0.90f), radius = r * 0.86f, center = c, style = Stroke(1.3.dp.toPx()))
            // Thick glowing amber-orange inner ring
            drawCircle(innerRing.copy(alpha = if (isDark) 0.42f else 0.22f), radius = r * 0.74f, center = c, style = Stroke(6.dp.toPx()))
            drawCircle(innerRing, radius = r * 0.74f, center = c, style = Stroke(2.8.dp.toPx()))
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(
                painter = painterResource(id = actions.centerIconRes),
                contentDescription = actions.centerLabel,
                tint = when (stage) {
                    CenterDialStage.CRANKING -> palette.neonGreen
                    CenterDialStage.KONTAK_OFF -> red
                    CenterDialStage.READY_STARTER -> Color(0xFFFFB020)
                    CenterDialStage.KONTAK_ON -> cyan
                },
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = actions.centerLabel,
                fontFamily = ChakraPetchFamily,
                fontSize = 10.5.sp,
                lineHeight = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TurbineInsetCard(
    title: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    palette: MotorCockpitPalette,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val isDark = palette.isDark
    val outer = RoundedCornerShape(14.dp)
    val inner = RoundedCornerShape(11.dp)
    Box(
        modifier = modifier
            .height(56.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(outer)
            .background(if (isDark) Color(0xFF080F17) else Color(0xFFD5DFE9))
            .border(1.dp, if (isActive) accent.copy(alpha = 0.85f) else if (isDark) Color(0xFF283A4E) else Color(0xFF94A3B8), outer)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(2.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(inner)
                .background(
                    Brush.verticalGradient(
                        if (isActive && isDark) listOf(accent.copy(alpha = 0.24f), Color(0xFF0B1622))
                        else if (isActive) listOf(accent.copy(alpha = 0.16f), Color(0xFFF8FAFC))
                        else if (isDark) listOf(Color(0xFF132230), Color(0xFF0A141E))
                        else listOf(Color(0xFFFFFFFF), Color(0xFFF1F5F9))
                    )
                )
                .border(0.8.dp, if (isActive) accent.copy(alpha = 0.45f) else if (isDark) Color(0xFF1E3245) else Color(0xFFCBD5E1), inner)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = title,
                tint = if (isActive) accent else if (isDark) Color(0xFF94A3B8) else Color(0xFF334E68),
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                fontFamily = ChakraPetchFamily,
                fontSize = 9.5.sp,
                lineHeight = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
