package id.sarama.autora.feature.motor

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.core.designsystem.R
import id.sarama.autora.ui.theme.ChakraPetchFamily
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

// ============================================================================
// TEMA 5: TACTICAL CROWN (Ref: 1796769202075.jpg — Replaces Orbital Petal)
// 4-Button Starburst Crown (2 Rounded Top Wedges, 2 Pointed Electric-Blue &
// Cyan Shield-Wings) + Glowing Inner Neon Bracket Arcs + Dual-Ring Center Dial
// + Full-Width AUTO-START + Keamanan & Sistem Bar
// ============================================================================

private enum class CrownClusterButton { AMAN, NORMAL, FIND, WARMUP }

@Composable
internal fun TacticalCrownMotorCockpit(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette,
    onOpenSecuritySheet: () -> Unit = {}
) {
    val isDark = palette.isDark
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val autoStartEditable = !actions.engineStarted
    val autoStartLit = actions.keylessOn && autoStartEditable

    val cyan = if (isDark) Color(0xFF00E5FF) else Color(0xFF0284C7)
    val electricBlue = if (isDark) Color(0xFF2979FF) else Color(0xFF1D4ED8)
    val green = if (isDark) Color(0xFF10E88A) else Color(0xFF059669)
    val amber = if (isDark) Color(0xFFFF9800) else Color(0xFFD97706)

    var pressedButton by remember { mutableStateOf<CrownClusterButton?>(null) }
    val latestAman by rememberUpdatedState(actions.callbacks.onModeAman)
    val latestNormal by rememberUpdatedState(actions.callbacks.onModeNormal)
    val latestFind by rememberUpdatedState(actions.callbacks.onFindMotor)
    val latestWarmUp by rememberUpdatedState(actions.onOpenWarmUpSheet)
    val latestEngineStarted by rememberUpdatedState(actions.engineStarted)

    val amanActiveProgress by animateFloatAsState(
        targetValue = if (actions.lockAman) 1f else 0f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "crown_aman_active"
    )
    val normalActiveProgress by animateFloatAsState(
        targetValue = if (!actions.lockAman) 1f else 0f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "crown_normal_active"
    )
    val warmActiveProgress by animateFloatAsState(
        targetValue = if (actions.warmUpRunning) 1f else 0f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "crown_warm_active"
    )
    val amanPressBoost by animateFloatAsState(
        targetValue = if (pressedButton == CrownClusterButton.AMAN) 0.16f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "crown_aman_press"
    )
    val normalPressBoost by animateFloatAsState(
        targetValue = if (pressedButton == CrownClusterButton.NORMAL) 0.16f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "crown_normal_press"
    )
    val findPressBoost by animateFloatAsState(
        targetValue = if (pressedButton == CrownClusterButton.FIND) 0.16f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "crown_find_press"
    )
    val warmPressBoost by animateFloatAsState(
        targetValue = if (pressedButton == CrownClusterButton.WARMUP) 0.16f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "crown_warm_press"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // 1. 4-Button Starburst Crown + Glowing Inner Neon Bracket Arcs + Central Dual-Ring Dial
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(178.dp)
        ) {
            val w = with(density) { maxWidth.toPx() }
            val cx = w * 0.50f
            val cy = with(density) { 114.dp.toPx() }

            val dialSize = 90.dp
            val dialR = with(density) { (dialSize / 2f).toPx() }
            val bracketR = dialR + with(density) { 7.dp.toPx() }
            val cutR = dialR + with(density) { 13.dp.toPx() }
            val topInR = dialR + with(density) { 11.dp.toPx() }
            val topOutR = dialR + with(density) { 56.dp.toPx() }
            val topMidR = (topInR + topOutR) * 0.54f
            val topCornerR = with(density) { 10.dp.toPx() }

            val padX = with(density) { 10.dp.toPx() }
            val peakOffset = minOf(w * 0.305f, with(density) { 108.dp.toPx() })
            val peakY = cy - with(density) { 42.dp.toPx() }
            val wingBotY = cy + with(density) { 24.dp.toPx() }
            val shieldTipR = with(density) { 8.dp.toPx() }
            val shieldOuterR = with(density) { 11.dp.toPx() }
            val shieldPeakR = with(density) { 13.dp.toPx() }
            val shieldArcInsetX = with(density) { 4.dp.toPx() }
            val shieldArcOffsetY = with(density) { 20.dp.toPx() }

            val amanPath = remember(cx, cy, topInR, topOutR, topCornerR) {
                buildRoundedAnnularSectorPath(cx, cy, topInR, topOutR, 215f, 51f, topCornerR)
            }
            val normalPath = remember(cx, cy, topInR, topOutR, topCornerR) {
                buildRoundedAnnularSectorPath(cx, cy, topInR, topOutR, 274f, 51f, topCornerR)
            }
            val leftWingPath = remember(w, cx, cy, cutR, padX, peakOffset, peakY, shieldTipR, shieldOuterR, shieldPeakR) {
                buildCrownShieldWingPath(
                    cx = cx, cy = cy, cutR = cutR, outerX = padX,
                    peakOffset = peakOffset, peakY = peakY,
                    tipR = shieldTipR, oR = shieldOuterR, pR = shieldPeakR,
                    arcInsetX = shieldArcInsetX, arcOffsetY = shieldArcOffsetY,
                    isLeft = true
                )
            }
            val rightWingPath = remember(w, cx, cy, cutR, padX, peakOffset, peakY, shieldTipR, shieldOuterR, shieldPeakR) {
                buildCrownShieldWingPath(
                    cx = cx, cy = cy, cutR = cutR, outerX = w - padX,
                    peakOffset = peakOffset, peakY = peakY,
                    tipR = shieldTipR, oR = shieldOuterR, pR = shieldPeakR,
                    arcInsetX = shieldArcInsetX, arcOffsetY = shieldArcOffsetY,
                    isLeft = false
                )
            }

            fun hitTestCrown(offset: Offset): CrownClusterButton? {
                val dx = offset.x - cx
                val dy = offset.y - cy
                val dist = hypot(dx, dy)
                if (dist < cutR - 2f) return null
                val deg = normalizeAngle360(atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI)
                return when {
                    dist <= topOutR + 6f && deg in 215f..266f -> CrownClusterButton.AMAN
                    dist <= topOutR + 6f && deg in 274f..325f -> CrownClusterButton.NORMAL
                    offset.x < cx && offset.y in (peakY - 6f)..(wingBotY + 10f) && offset.x >= padX - 4f -> CrownClusterButton.FIND
                    offset.x > cx && offset.y in (peakY - 6f)..(wingBotY + 10f) && offset.x <= w - padX + 4f -> CrownClusterButton.WARMUP
                    else -> null
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(w, cx, cy, cutR) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val btn = hitTestCrown(down.position)
                            pressedButton = btn
                            try {
                                if (btn == CrownClusterButton.AMAN && latestEngineStarted) {
                                    val releasedEarly = withTimeoutOrNull(ENGINE_OFF_HOLD_MS) {
                                        waitForUpOrCancellation()
                                        true
                                    } != null
                                    if (!releasedEarly) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        latestAman()
                                        waitForUpOrCancellation()
                                    }
                                } else {
                                    val up = waitForUpOrCancellation()
                                    if (up != null) {
                                        when (btn) {
                                            CrownClusterButton.AMAN -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestAman() }
                                            CrownClusterButton.NORMAL -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestNormal() }
                                            CrownClusterButton.FIND -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestFind() }
                                            CrownClusterButton.WARMUP -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestWarmUp() }
                                            null -> Unit
                                        }
                                    }
                                }
                            } finally {
                                pressedButton = null
                            }
                        }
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
                    color = if (pressedButton == CrownClusterButton.FIND) Color(0xFF60A5FA) else electricBlue.copy(alpha = 0.85f),
                    startAngle = 160f,
                    sweepAngle = 44f,
                    useCenter = false,
                    topLeft = brTopLeft,
                    size = brRect,
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                )
                // Right vibrant cyan/amber glowing bracket arc (-24..20 deg)
                val rightBracketColor = if (actions.warmUpRunning) amber else cyan
                drawArc(
                    color = rightBracketColor.copy(alpha = if (isDark) 0.38f else 0.22f),
                    startAngle = -24f,
                    sweepAngle = 44f,
                    useCenter = false,
                    topLeft = brTopLeft,
                    size = brRect,
                    style = Stroke(width = 7.5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = rightBracketColor.copy(alpha = if (actions.warmUpRunning) 0.96f else 0.85f),
                    startAngle = -24f,
                    sweepAngle = 44f,
                    useCenter = false,
                    topLeft = brTopLeft,
                    size = brRect,
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                )

                // Top 2 rounded trapezoid wedges
                drawCrownShape(amanPath, cyan, amanActiveProgress, amanPressBoost, isDark, luminousAlways = false)
                drawCrownShape(normalPath, green, normalActiveProgress, normalPressBoost, isDark, luminousAlways = false)

                // Middle 2 density-independent curved shield-wings: CARI MOTOR & PANASKAN
                drawCrownShape(leftWingPath, electricBlue, 0f, findPressBoost, isDark, luminousAlways = true)
                drawCrownShape(rightWingPath, if (actions.warmUpRunning) amber else cyan, warmActiveProgress, warmPressBoost, isDark, luminousAlways = true)
            }

            // Labels & Icons inside all 4 buttons
            CrownClusterLabel(
                pos = polarPoint(cx, cy, topMidR, 240.5f),
                title = "MODE AMAN",
                iconRes = R.drawable.ic_motor_antitheft,
                tint = if (actions.lockAman) cyan else if (isDark) Color(0xFFB3C5D8) else Color(0xFF1E3A5F),
                isDark = isDark,
                widthDp = 74.dp
            )
            CrownClusterLabel(
                pos = polarPoint(cx, cy, topMidR, 299.5f),
                title = "MODE NORMAL",
                iconRes = R.drawable.ic_motor_ignition,
                tint = if (!actions.lockAman) green else if (isDark) Color(0xFFB3C5D8) else Color(0xFF1E3A5F),
                isDark = isDark,
                widthDp = 78.dp
            )
            val innerEdgeDist = cutR + with(density) { 4.dp.toPx() }
            val outerFullDist = (cx - padX).coerceAtLeast(peakOffset)
            val outerEdgeDist = outerFullDist + (peakOffset - outerFullDist) * 0.28f - with(density) { 4.dp.toPx() }
            val wingMidDist = (innerEdgeDist + outerEdgeDist) * 0.50f
            val wingSafeWidthDp = with(density) {
                ((outerEdgeDist - innerEdgeDist) - 6.dp.toPx()).toDp().coerceIn(52.dp, 84.dp)
            }
            val wingLabelY = cy - with(density) { 6.dp.toPx() }

            CrownClusterLabel(
                pos = Offset(cx - wingMidDist, wingLabelY),
                title = "CARI MOTOR",
                iconRes = R.drawable.ic_act_find_bike,
                tint = if (pressedButton == CrownClusterButton.FIND) Color(0xFF93C5FD) else if (isDark) Color(0xFF60A5FA) else electricBlue,
                isDark = isDark,
                widthDp = wingSafeWidthDp,
                maxLines = 2
            )
            CrownClusterLabel(
                pos = Offset(cx + wingMidDist, wingLabelY),
                title = if (actions.warmUpRunning) formatMotorWarmUpLabel(actions.warmUpRemainingSeconds) else "PANASKAN",
                iconRes = R.drawable.ic_quick_warmup,
                tint = if (actions.warmUpRunning) amber else cyan,
                isDark = isDark,
                widthDp = wingSafeWidthDp,
                maxLines = 1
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

        // 2. Full-width AUTO-START + Keamanan & Sistem bar
        val botShape = RoundedCornerShape(14.dp)
        val botBgAlpha = if (palette.isGlassMode) (if (isDark) 0.78f else 0.84f) else 1f
        val keylessInteraction = remember { MutableInteractionSource() }
        val keylessPressed by keylessInteraction.collectIsPressedAsState()
        val keylessPressScale by animateFloatAsState(
            targetValue = if (keylessPressed && autoStartEditable) 0.982f else 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
            label = "crown_keyless_press_scale"
        )
        val keylessBgColor by animateColorAsState(
            targetValue = if (autoStartLit && isDark) green.copy(alpha = 0.20f)
            else if (autoStartLit) green.copy(alpha = 0.14f)
            else if (isDark) Color(0xFF0E1D2E).copy(alpha = botBgAlpha)
            else Color(0xFFFFFFFF).copy(alpha = botBgAlpha),
            animationSpec = tween(220),
            label = "crown_keyless_bg"
        )
        val keylessBorderColor by animateColorAsState(
            targetValue = if (autoStartLit) green.copy(alpha = 0.90f)
            else if (isDark) Color(0xFF233952)
            else Color(0xFFCBD8E6),
            animationSpec = tween(220),
            label = "crown_keyless_border"
        )
        val keylessIconTint by animateColorAsState(
            targetValue = if (autoStartLit) green else if (isDark) Color(0xFFB5C7D8) else Color(0xFF334E68),
            animationSpec = tween(220),
            label = "crown_keyless_icon"
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .graphicsLayer {
                    scaleX = keylessPressScale
                    scaleY = keylessPressScale
                }
                .alpha(if (autoStartEditable) 1f else 0.45f)
                .clip(botShape)
                .background(keylessBgColor)
                .border(1.dp, keylessBorderColor, botShape)
                .clickable(
                    enabled = autoStartEditable,
                    interactionSource = keylessInteraction,
                    indication = androidx.compose.foundation.LocalIndication.current
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.onToggleAutoStart()
                }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_act_autostart),
                contentDescription = "Keyless",
                tint = keylessIconTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "KEYLESS",
                fontFamily = ChakraPetchFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                maxLines = 1
            )
        }

        MotorSecuritySystemBar(
            actions = actions,
            palette = palette,
            accent = cyan,
            onClick = onOpenSecuritySheet
        )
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
    val aTop = if (isLeft) 206.5f else -26.5f
    val aBot = if (isLeft) 157f else 23f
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
    activeProgress: Float,
    pressBoost: Float,
    isDark: Boolean,
    luminousAlways: Boolean
) {
    val p = activeProgress.coerceIn(0f, 1f)
    val inactiveFill = when {
        luminousAlways && isDark -> accent.copy(alpha = 0.16f + pressBoost)
        luminousAlways -> accent.copy(alpha = 0.10f + pressBoost)
        isDark -> Color(0xFF142436).copy(alpha = (0.92f + pressBoost).coerceAtMost(1f))
        else -> Color(0xFFFFFFFF)
    }
    val activeFill = when {
        luminousAlways && isDark -> accent.copy(alpha = 0.34f + pressBoost)
        isDark -> accent.copy(alpha = 0.24f + pressBoost)
        else -> accent.copy(alpha = 0.18f + pressBoost)
    }
    drawPath(path, color = lerp(inactiveFill, activeFill, p))

    val baseGlowAlpha = if (luminousAlways) (if (isDark) 0.28f else 0.14f) else 0f
    val activeGlowAlpha = if (isDark) 0.40f else 0.22f
    val glowAlpha = baseGlowAlpha + (activeGlowAlpha - baseGlowAlpha) * p
    if (glowAlpha > 0.005f) {
        drawPath(
            path,
            color = accent.copy(alpha = glowAlpha),
            style = Stroke(width = 6.dp.toPx(), join = StrokeJoin.Round)
        )
    }

    val inactiveStroke = when {
        luminousAlways -> accent.copy(alpha = if (isDark) 0.86f else 0.72f)
        isDark -> Color(0xFF334E6A)
        else -> Color(0xFFCBD8E6)
    }
    val inactiveWidth = if (luminousAlways) 1.6f else 1.15f
    val strokeWidth = (inactiveWidth + (1.6f - inactiveWidth) * p).dp.toPx()
    drawPath(
        path,
        color = lerp(inactiveStroke, accent, p),
        style = Stroke(width = strokeWidth, join = StrokeJoin.Round)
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
    val halfH = with(density) { 21.dp.toPx() }
    val animatedTint by animateColorAsState(
        targetValue = tint,
        animationSpec = tween(200),
        label = "crown_label_tint"
    )
    Column(
        modifier = Modifier
            .offset { IntOffset((pos.x - halfW).roundToInt(), (pos.y - halfH).roundToInt()) }
            .width(widthDp)
            .height(42.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            tint = animatedTint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = title,
            fontFamily = ChakraPetchFamily,
            fontSize = 8.sp,
            lineHeight = 9.sp,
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
            .motorDialSpringPress(actions.starterPressed)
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
            actions.centerSubLabel?.let { sub ->
                Text(
                    text = sub,
                    fontFamily = ChakraPetchFamily,
                    fontSize = 6.0.sp,
                    lineHeight = 6.8.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = innerColor.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

