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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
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
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ============================================================================
// TEMA 3: QUADRANT GAUGE (Ref: 1796769655989.jpg)
// 3-Col Telemetry Strip + 4 Concave Corner Quadrants Hugging 36-Tick Gauge Dial +
// 2x2 Utility Cards + Slim 2-Pill System Strip
// ============================================================================

@Composable
internal fun QuadrantGaugeMotorCockpit(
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
    val amber = if (isDark) Color(0xFFFF9800) else Color(0xFFD97706)
    val green = if (isDark) Color(0xFF10E88A) else Color(0xFF059669)
    val red = if (isDark) Color(0xFFF43F5E) else Color(0xFFDC2626)

    val battText = actions.batteryVolts?.takeIf { it > 0f }?.let { String.format(Locale.US, "%.1fV", it) } ?: "--V"
    val tempText = actions.tempC?.let { String.format(Locale.US, "%.0f°C", it) } ?: "--°C"
    val statusText = when {
        actions.ignitionOn -> "Mesin Aktif"
        actions.lockAman -> "Aman"
        else -> "Siaga"
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // 1. Slim 3-Column Dark-Glass Telemetry Bar
        val barShape = RoundedCornerShape(12.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(barShape)
                .background(
                    if (palette.isGlassMode && isDark) Color(0x7A0C1E2E)
                    else if (isDark) Color(0xFF0B1C2B)
                    else Color(0xFFFFFFFF)
                )
                .border(1.dp, if (isDark) Color(0xFF213C54) else Color(0xFFCBD8E6), barShape)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TelemetryMiniCell(label = "Aki", value = battText, valueColor = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A), modifier = Modifier.weight(1f))
            Box(modifier = Modifier.width(1.dp).height(18.dp).background(if (isDark) Color(0xFF203A52) else Color(0xFFD5E1EC)))
            TelemetryMiniCell(label = "Suhu", value = tempText, valueColor = cyan, modifier = Modifier.weight(1f))
            Box(modifier = Modifier.width(1.dp).height(18.dp).background(if (isDark) Color(0xFF203A52) else Color(0xFFD5E1EC)))
            TelemetryMiniCell(
                label = "Status",
                value = statusText,
                valueColor = if (actions.lockAman || actions.ignitionOn) green else cyan,
                modifier = Modifier.weight(1.1f)
            )
        }

        // 2. 4 Concave Corner Quadrants Hugging Central 36-Tick Gauge Dial
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(194.dp)
        ) {
            val w = with(density) { maxWidth.toPx() }
            val h = with(density) { maxHeight.toPx() }
            val cx = w * 0.50f
            val cy = h * 0.50f
            val gap = with(density) { 6.dp.toPx() }
            val dialSize = 114.dp
            val dialR = with(density) { (dialSize / 2f).toPx() }
            val cutR = dialR + with(density) { 10.dp.toPx() }
            val outerR = with(density) { 14.dp.toPx() }

            val midXLeft = cx - gap / 2f
            val midXRight = cx + gap / 2f
            val midYTop = cy - gap / 2f
            val midYBot = cy + gap / 2f

            // Helper to draw quadrant shape with concave circular cutout facing center dial
            val tlPath = buildQuadrantArcPath(0f, 0f, midXLeft, midYTop, cx, cy, cutR, outerR, CutoutCorner.BOTTOM_END)
            val trPath = buildQuadrantArcPath(midXRight, 0f, w, midYTop, cx, cy, cutR, outerR, CutoutCorner.BOTTOM_START)
            val blPath = buildQuadrantArcPath(0f, midYBot, midXLeft, h, cx, cy, cutR, outerR, CutoutCorner.TOP_END)
            val brPath = buildQuadrantArcPath(midXRight, midYBot, w, h, cx, cy, cutR, outerR, CutoutCorner.TOP_START)

            Canvas(modifier = Modifier.fillMaxSize()) {
                drawQuadrantStyle(tlPath, amber, actions.lockAman, isDark, palette.isGlassMode, Offset(0f, 0f), w * 0.5f)
                drawQuadrantStyle(trPath, cyan, !actions.lockAman, isDark, palette.isGlassMode, Offset(w, 0f), w * 0.5f)
                drawQuadrantStyle(blPath, cyan, false, isDark, palette.isGlassMode, Offset(0f, h), w * 0.5f)
                drawQuadrantStyle(brPath, cyan, actions.warmUpRunning, isDark, palette.isGlassMode, Offset(w, h), w * 0.5f)
            }

            // Tap targets + content for 4 quadrants
            val qW = with(density) { (midXLeft).toDp() }
            val qH = with(density) { (midYTop).toDp() }

            QuadrantContentOverlay(
                title = "MODE AMAN",
                subtitle = "Anti-Maling",
                iconRes = R.drawable.ic_motor_antitheft,
                accent = amber,
                isActive = actions.lockAman,
                isDark = isDark,
                alignStart = true,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.callbacks.onModeAman()
                },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(qW, qH)
                    .padding(end = 26.dp, bottom = 14.dp)
            )
            QuadrantContentOverlay(
                title = "MODE NORMAL",
                subtitle = "Siap Jalan",
                iconRes = R.drawable.ic_motor_ignition,
                accent = cyan,
                isActive = !actions.lockAman,
                isDark = isDark,
                alignStart = false,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.callbacks.onModeNormal()
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(qW, qH)
                    .padding(start = 26.dp, bottom = 14.dp)
            )
            QuadrantContentOverlay(
                title = "CARI MOTOR",
                subtitle = "Sinyal & Sein",
                iconRes = R.drawable.ic_act_find_bike,
                accent = cyan,
                isActive = false,
                isDark = isDark,
                alignStart = true,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.callbacks.onFindMotor()
                },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .size(qW, qH)
                    .padding(end = 26.dp, top = 14.dp)
            )
            QuadrantContentOverlay(
                title = if (actions.warmUpRunning) "PANAS ${actions.warmUpRemainingSeconds}s" else "PANASKAN",
                subtitle = "Pemanasan",
                iconRes = R.drawable.ic_quick_warmup,
                accent = cyan,
                isActive = actions.warmUpRunning,
                isDark = isDark,
                alignStart = false,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.onOpenWarmUpSheet()
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(qW, qH)
                    .padding(start = 26.dp, top = 14.dp)
            )

            // Center 36-Tick Tachometer Gauge Dial (1-Button Multi-Status)
            QuadrantGaugeCenterDial(
                actions = actions,
                palette = palette,
                dialSize = dialSize,
                modifier = Modifier.offset {
                    IntOffset((cx - dialR).roundToInt(), (cy - dialR).roundToInt())
                }
            )
        }

        // 3. 2x2 Utility Cards below quadrants
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            QuadrantUtilityCard(
                title = "REMOTE FISIK",
                iconRes = R.drawable.ic_util_rf,
                accent = cyan,
                isActive = actions.remoteRfOn,
                palette = palette,
                onClick = actions.onToggleRemoteRf,
                modifier = Modifier.weight(1f)
            )
            QuadrantUtilityCard(
                title = "SENSOR GETAR",
                iconRes = R.drawable.ic_act_shock,
                accent = red,
                isActive = actions.vibOn,
                palette = palette,
                onClick = actions.onToggleVibrationSensor,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // AUTO-START card with cyan AKTIF pill switch
            val cardShape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .alpha(if (autoStartEditable) 1f else 0.45f)
                    .clip(cardShape)
                    .background(if (isDark) Color(0xFF0C1E2E) else Color(0xFFFFFFFF))
                    .border(1.dp, if (autoStartLit) cyan.copy(alpha = 0.72f) else if (isDark) Color(0xFF213C54) else Color(0xFFCBD8E6), cardShape)
                    .clickable(enabled = autoStartEditable) { actions.onToggleAutoStart() }
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "AUTO-START",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                    maxLines = 1
                )
                MotorSleekToggleSwitch(
                    isActive = autoStartLit,
                    activeColor = cyan,
                    isDark = isDark,
                    width = 40.dp,
                    height = 18.dp
                )
            }

            QuadrantUtilityCard(
                title = "MODE SENYAP",
                iconRes = R.drawable.ic_act_silent,
                accent = cyan,
                isActive = actions.silentOn,
                palette = palette,
                onClick = actions.onToggleSilence,
                modifier = Modifier.weight(1f)
            )
        }

        // 4. Slim 2-Pill Bottom System Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            CyberHaloCompactHorizontalTile(
                title = "HEMAT DAYA",
                iconRes = R.drawable.ic_act_batt_saver,
                accent = palette.neonGreen,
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

private fun buildQuadrantArcPath(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    cx: Float,
    cy: Float,
    cutR: Float,
    r: Float,
    corner: CutoutCorner
): Path = Path().apply {
    val cutRect = Rect(cx - cutR, cy - cutR, cx + cutR, cy + cutR)
    when (corner) {
        CutoutCorner.BOTTOM_END -> {
            moveTo(left + r, top)
            lineTo(right - r, top)
            quadraticTo(right, top, right, top + r)
            val dy = (cy - bottom).coerceAtMost(cutR)
            val dx = (cx - right).coerceAtMost(cutR)
            lineTo(right, cy - kotlin.math.sqrt((cutR * cutR - dx * dx).coerceAtLeast(0f)))
            val startAng = Math.toDegrees(kotlin.math.atan2(-kotlin.math.sqrt((cutR * cutR - dx * dx).coerceAtLeast(0f)).toDouble(), (-dx).toDouble())).toFloat()
            val endAng = Math.toDegrees(kotlin.math.atan2((-dy).toDouble(), -kotlin.math.sqrt((cutR * cutR - dy * dy).coerceAtLeast(0f)).toDouble())).toFloat()
            arcTo(cutRect, startAng, endAng - startAng, false)
            lineTo(left + r, bottom)
            quadraticTo(left, bottom, left, bottom - r)
            lineTo(left, top + r)
            quadraticTo(left, top, left + r, top)
        }
        CutoutCorner.BOTTOM_START -> {
            moveTo(left + r, top)
            lineTo(right - r, top)
            quadraticTo(right, top, right, top + r)
            lineTo(right, bottom - r)
            quadraticTo(right, bottom, right - r, bottom)
            val dy = (cy - bottom).coerceAtMost(cutR)
            val dx = (left - cx).coerceAtMost(cutR)
            val xHit = cx + kotlin.math.sqrt((cutR * cutR - dy * dy).coerceAtLeast(0f))
            lineTo(xHit, bottom)
            val startAng = Math.toDegrees(kotlin.math.atan2((-dy).toDouble(), (xHit - cx).toDouble())).toFloat()
            val yHit = cy - kotlin.math.sqrt((cutR * cutR - dx * dx).coerceAtLeast(0f))
            val endAng = Math.toDegrees(kotlin.math.atan2((yHit - cy).toDouble(), dx.toDouble())).toFloat()
            arcTo(cutRect, startAng, endAng - startAng, false)
            lineTo(left, top + r)
            quadraticTo(left, top, left + r, top)
        }
        CutoutCorner.TOP_END -> {
            moveTo(left + r, top)
            val dy = (top - cy).coerceAtMost(cutR)
            val dx = (cx - right).coerceAtMost(cutR)
            val xHit = cx - kotlin.math.sqrt((cutR * cutR - dy * dy).coerceAtLeast(0f))
            lineTo(xHit, top)
            val startAng = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), (xHit - cx).toDouble())).toFloat()
            val yHit = cy + kotlin.math.sqrt((cutR * cutR - dx * dx).coerceAtLeast(0f))
            val endAng = Math.toDegrees(kotlin.math.atan2((yHit - cy).toDouble(), (-dx).toDouble())).toFloat()
            arcTo(cutRect, startAng, endAng - startAng, false)
            lineTo(right, bottom - r)
            quadraticTo(right, bottom, right - r, bottom)
            lineTo(left + r, bottom)
            quadraticTo(left, bottom, left, bottom - r)
            lineTo(left, top + r)
            quadraticTo(left, top, left + r, top)
        }
        CutoutCorner.TOP_START -> {
            val dy = (top - cy).coerceAtMost(cutR)
            val dx = (left - cx).coerceAtMost(cutR)
            val yHit = cy + kotlin.math.sqrt((cutR * cutR - dx * dx).coerceAtLeast(0f))
            val xHit = cx + kotlin.math.sqrt((cutR * cutR - dy * dy).coerceAtLeast(0f))
            moveTo(xHit, top)
            lineTo(right - r, top)
            quadraticTo(right, top, right, top + r)
            lineTo(right, bottom - r)
            quadraticTo(right, bottom, right - r, bottom)
            lineTo(left + r, bottom)
            quadraticTo(left, bottom, left, bottom - r)
            lineTo(left, yHit)
            val startAng = Math.toDegrees(kotlin.math.atan2((yHit - cy).toDouble(), dx.toDouble())).toFloat()
            val endAng = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), (xHit - cx).toDouble())).toFloat()
            arcTo(cutRect, startAng, endAng - startAng, false)
        }
    }
    close()
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawQuadrantStyle(
    path: Path,
    glow: Color,
    isActive: Boolean,
    isDark: Boolean,
    isGlass: Boolean,
    glowCenter: Offset,
    glowRadius: Float
) {
    val baseFill = when {
        isGlass && isDark -> Color(0x880B1C2B)
        isDark -> Color(0xFF0C1E2E)
        else -> Color(0xFFFFFFFF)
    }
    drawPath(path, color = baseFill)
    drawPath(
        path,
        brush = Brush.radialGradient(
            colors = listOf(
                glow.copy(alpha = if (isActive) (if (isDark) 0.36f else 0.20f) else (if (isDark) 0.14f else 0.06f)),
                Color.Transparent
            ),
            center = glowCenter,
            radius = glowRadius
        )
    )
    if (isActive) {
        drawPath(path, color = glow.copy(alpha = 0.28f), style = Stroke(4.dp.toPx(), join = StrokeJoin.Round))
    }
    drawPath(
        path,
        color = if (isActive) glow.copy(alpha = 0.92f) else glow.copy(alpha = if (isDark) 0.38f else 0.34f),
        style = Stroke(width = if (isActive) 1.5.dp.toPx() else 1.1.dp.toPx(), join = StrokeJoin.Round)
    )
}

@Composable
private fun TelemetryMiniCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = "$label: ", fontSize = 8.5.sp, color = Color(0xFF8CA6BD), maxLines = 1)
        Text(text = value, fontFamily = ChakraPetchFamily, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun QuadrantContentOverlay(
    title: String,
    subtitle: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    isDark: Boolean,
    alignStart: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = if (alignStart) Alignment.Start else Alignment.End,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            tint = if (isActive) accent else if (isDark) accent.copy(alpha = 0.85f) else Color(0xFF334E68),
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = title,
            fontFamily = ChakraPetchFamily,
            fontSize = 9.5.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
            textAlign = if (alignStart) TextAlign.Start else TextAlign.End,
            maxLines = 1
        )
        Text(
            text = subtitle,
            fontSize = 7.5.sp,
            lineHeight = 9.sp,
            color = if (isActive) accent else if (isDark) Color(0xFF94A8BA) else Color(0xFF64748B),
            textAlign = if (alignStart) TextAlign.Start else TextAlign.End,
            maxLines = 1
        )
    }
}

@Composable
private fun QuadrantGaugeCenterDial(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette,
    dialSize: Dp,
    modifier: Modifier = Modifier
) {
    val isDark = palette.isDark
    val stage = actions.centerStage
    val amber = if (isDark) Color(0xFFFF9800) else Color(0xFFD97706)
    val cyan = if (isDark) Color(0xFF00E5FF) else Color(0xFF0284C7)
    val red = if (isDark) Color(0xFFFF5252) else Color(0xFFDC2626)
    val ringColor by animateColorAsState(
        targetValue = when (stage) {
            CenterDialStage.CRANKING -> palette.neonGreen
            CenterDialStage.KONTAK_OFF -> red
            CenterDialStage.READY_STARTER -> Color(0xFFFFB020)
            CenterDialStage.KONTAK_ON -> amber
        },
        animationSpec = tween(160),
        label = "quadrant_dial_ring"
    )
    val gesture = rememberOneButtonDialModifier(actions)

    Box(
        modifier = modifier
            .size(dialSize)
            .scale(if (actions.starterPressed) 0.94f else 1f)
            .shadow(if (isDark) 18.dp else 4.dp, CircleShape, ambientColor = ringColor.copy(alpha = 0.55f), spotColor = cyan.copy(alpha = 0.45f))
            .clip(CircleShape)
            .then(gesture),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            // Outer dark dial housing
            drawCircle(if (isDark) Color(0xFF081420) else Color(0xFFE2E8F0), radius = r * 0.98f, center = c)
            // 36 segmented amber & cyan tachometer tick marks
            val count = 36
            for (i in 0 until count) {
                val deg = i * (360f / count)
                val rad = deg * PI / 180.0
                val isMajor = i % 9 == 0
                val isMid = i % 3 == 0
                val rIn = r * (if (isMajor) 0.80f else 0.85f)
                val rOut = r * 0.95f
                val color = when {
                    deg in 120f..280f -> amber.copy(alpha = if (isMajor) 1f else if (isMid) 0.8f else 0.35f)
                    else -> cyan.copy(alpha = if (isMajor) 1f else if (isMid) 0.8f else 0.35f)
                }
                drawLine(
                    color = color,
                    start = Offset(c.x + (cos(rad) * rIn).toFloat(), c.y + (sin(rad) * rIn).toFloat()),
                    end = Offset(c.x + (cos(rad) * rOut).toFloat(), c.y + (sin(rad) * rOut).toFloat()),
                    strokeWidth = if (isMajor) 2.2.dp.toPx() else if (isMid) 1.4.dp.toPx() else 0.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            // Inner recessed dark face
            drawCircle(
                brush = Brush.radialGradient(
                    if (isDark) listOf(Color(0xFF132638), Color(0xFF081420))
                    else listOf(Color(0xFFFFFFFF), Color(0xFFE6EEF6)),
                    center = Offset(c.x, c.y - r * 0.18f),
                    radius = r
                ),
                radius = r * 0.77f,
                center = c
            )
            // Glowing ring
            drawCircle(ringColor.copy(alpha = if (isDark) 0.38f else 0.2f), radius = r * 0.75f, center = c, style = Stroke(5.5.dp.toPx()))
            drawCircle(ringColor, radius = r * 0.75f, center = c, style = Stroke(2.4.dp.toPx()))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(
                painter = painterResource(id = actions.centerIconRes),
                contentDescription = actions.centerLabel,
                tint = when (stage) {
                    CenterDialStage.CRANKING -> palette.neonGreen
                    CenterDialStage.KONTAK_OFF -> red
                    CenterDialStage.READY_STARTER -> Color(0xFFFFB020)
                    CenterDialStage.KONTAK_ON -> cyan
                },
                modifier = Modifier.size(23.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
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
                fontWeight = FontWeight.SemiBold,
                color = when (stage) {
                    CenterDialStage.CRANKING -> palette.neonGreen
                    CenterDialStage.KONTAK_OFF -> if (isDark) Color(0xFFFF9E9E) else Color(0xFFB91C1C)
                    CenterDialStage.READY_STARTER -> if (isDark) Color(0xFFFDE68A) else Color(0xFFB45309)
                    CenterDialStage.KONTAK_ON -> if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
                },
                maxLines = 1
            )
        }
    }
}

@Composable
private fun QuadrantUtilityCard(
    title: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    palette: MotorCockpitPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = palette.isDark
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    if (isActive && isDark) listOf(accent.copy(alpha = 0.24f), Color(0xFF0B1C2B))
                    else if (isActive) listOf(accent.copy(alpha = 0.14f), Color(0xFFFFFFFF))
                    else if (isDark) listOf(Color(0xFF0C1E2E), Color(0xFF081520))
                    else listOf(Color(0xFFFFFFFF), Color(0xFFF4F8FC))
                )
            )
            .border(1.dp, if (isActive) accent.copy(alpha = 0.85f) else if (isDark) Color(0xFF213C54) else Color(0xFFCBD8E6), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            tint = if (isActive) accent else if (isDark) accent.copy(alpha = 0.80f) else Color(0xFF334E68),
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            fontFamily = ChakraPetchFamily,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
