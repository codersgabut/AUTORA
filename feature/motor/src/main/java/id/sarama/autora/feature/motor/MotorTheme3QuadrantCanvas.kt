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
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // 1. Slim 3-Column Dark-Glass Telemetry Bar with micro-icons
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
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TelemetryMiniCell(
                iconRes = R.drawable.ic_act_batt_saver,
                iconTint = if (isDark) Color(0xFF94AFC7) else Color(0xFF475569),
                label = "Aki",
                value = battText,
                valueColor = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                modifier = Modifier.weight(1f)
            )
            Box(modifier = Modifier.width(1.dp).height(18.dp).background(if (isDark) Color(0xFF203A52) else Color(0xFFD5E1EC)))
            TelemetryMiniCell(
                iconRes = R.drawable.ic_quick_warmup,
                iconTint = cyan,
                label = "Suhu",
                value = tempText,
                valueColor = cyan,
                modifier = Modifier.weight(1f)
            )
            Box(modifier = Modifier.width(1.dp).height(18.dp).background(if (isDark) Color(0xFF203A52) else Color(0xFFD5E1EC)))
            TelemetryMiniCell(
                iconRes = R.drawable.ic_motor_antitheft,
                iconTint = if (actions.lockAman || actions.ignitionOn) green else cyan,
                label = "Status",
                value = statusText,
                valueColor = if (actions.lockAman || actions.ignitionOn) green else cyan,
                modifier = Modifier.weight(1.1f)
            )
        }

        // 2. 4 Rounded Concave Corner Quadrants Hugging Wide 40-Tick Gauge Dial
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(184.dp)
        ) {
            val w = with(density) { maxWidth.toPx() }
            val h = with(density) { maxHeight.toPx() }
            val cx = w * 0.50f
            val cy = h * 0.50f
            val gap = with(density) { 6.dp.toPx() }
            val dialSize = 112.dp
            val dialR = with(density) { (dialSize / 2f).toPx() }
            val cutR = with(density) { 60.dp.toPx() }
            val outerR = with(density) { 13.dp.toPx() }
            val tipR = with(density) { 8.dp.toPx() }

            val midXLeft = cx - gap / 2f
            val midXRight = cx + gap / 2f
            val midYTop = cy - gap / 2f
            val midYBot = cy + gap / 2f

            val tlPath = buildRoundedConcaveRectPath(0f, 0f, midXLeft, midYTop, cx, cy, cutR, outerR, tipR, CutoutCorner.BOTTOM_END)
            val trPath = buildRoundedConcaveRectPath(midXRight, 0f, w, midYTop, cx, cy, cutR, outerR, tipR, CutoutCorner.BOTTOM_START)
            val blPath = buildRoundedConcaveRectPath(0f, midYBot, midXLeft, h, cx, cy, cutR, outerR, tipR, CutoutCorner.TOP_END)
            val brPath = buildRoundedConcaveRectPath(midXRight, midYBot, w, h, cx, cy, cutR, outerR, tipR, CutoutCorner.TOP_START)

            Canvas(modifier = Modifier.fillMaxSize()) {
                drawQuadrantStyle(tlPath, amber, actions.lockAman, isDark, palette.isGlassMode, Offset(0f, 0f), Offset(midXLeft, midYTop), w * 0.52f)
                drawQuadrantStyle(trPath, cyan, !actions.lockAman, isDark, palette.isGlassMode, Offset(w, 0f), Offset(midXRight, midYTop), w * 0.52f)
                drawQuadrantStyle(blPath, cyan, false, isDark, palette.isGlassMode, Offset(0f, h), Offset(midXLeft, midYBot), w * 0.52f)
                drawQuadrantStyle(brPath, cyan, actions.warmUpRunning, isDark, palette.isGlassMode, Offset(w, h), Offset(midXRight, midYBot), w * 0.52f)
            }

            // Tap targets + content for 4 quadrants
            val qW = with(density) { midXLeft.toDp() }
            val qH = with(density) { midYTop.toDp() }

            QuadrantContentOverlay(
                title = "MODE AMAN",
                iconRes = R.drawable.ic_motor_antitheft,
                accent = amber,
                isActive = actions.lockAman,
                isDark = isDark,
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
                iconRes = R.drawable.ic_motor_ignition,
                accent = cyan,
                isActive = !actions.lockAman,
                isDark = isDark,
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
                iconRes = R.drawable.ic_act_find_bike,
                accent = cyan,
                isActive = false,
                isDark = isDark,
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
                iconRes = R.drawable.ic_quick_warmup,
                accent = cyan,
                isActive = actions.warmUpRunning,
                isDark = isDark,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.onOpenWarmUpSheet()
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(qW, qH)
                    .padding(start = 26.dp, top = 14.dp)
            )

            // Center 40-Tick Tachometer Gauge Dial (1-Button Multi-Status)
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
            QuadrantUtilityCard(
                title = "AUTO-START",
                iconRes = R.drawable.ic_act_autostart,
                accent = cyan,
                isActive = autoStartLit,
                palette = palette,
                enabled = autoStartEditable,
                onClick = { if (autoStartEditable) actions.onToggleAutoStart() },
                modifier = Modifier.weight(1f)
            )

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

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawQuadrantStyle(
    path: Path,
    glow: Color,
    isActive: Boolean,
    isDark: Boolean,
    isGlass: Boolean,
    glowCenter: Offset,
    innerCenter: Offset,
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
                glow.copy(alpha = if (isActive) (if (isDark) 0.38f else 0.22f) else (if (isDark) 0.16f else 0.07f)),
                Color.Transparent
            ),
            center = glowCenter,
            radius = glowRadius
        )
    )
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            glow.copy(alpha = if (isActive) 0.96f else if (isDark) 0.62f else 0.45f),
            if (isDark) Color(0xFF28435B).copy(alpha = 0.72f) else Color(0xFFCBD8E6)
        ),
        start = glowCenter,
        end = innerCenter
    )
    if (isActive) {
        drawPath(path, color = glow.copy(alpha = 0.28f), style = Stroke(4.5.dp.toPx(), join = StrokeJoin.Round))
    }
    drawPath(
        path,
        brush = borderBrush,
        style = Stroke(width = if (isActive) 1.5.dp.toPx() else 1.2.dp.toPx(), join = StrokeJoin.Round)
    )
}

@Composable
private fun TelemetryMiniCell(
    @DrawableRes iconRes: Int,
    iconTint: Color,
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
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = label,
            tint = iconTint,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Column(verticalArrangement = Arrangement.Center) {
            Text(text = label, fontSize = 8.5.sp, lineHeight = 9.5.sp, color = Color(0xFF8CA6BD), maxLines = 1)
            Text(text = value, fontFamily = ChakraPetchFamily, fontSize = 9.5.sp, lineHeight = 10.5.sp, fontWeight = FontWeight.Bold, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun QuadrantContentOverlay(
    title: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            tint = if (isActive) accent else if (isDark) accent.copy(alpha = 0.85f) else Color(0xFF334E68),
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = title,
            fontFamily = ChakraPetchFamily,
            fontSize = 9.5.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
            textAlign = TextAlign.Center,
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
            .shadow(if (isDark) 20.dp else 4.dp, CircleShape, ambientColor = ringColor.copy(alpha = 0.55f), spotColor = cyan.copy(alpha = 0.45f))
            .clip(CircleShape)
            .then(gesture),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            // Outer dark circular trench housing
            drawCircle(if (isDark) Color(0xFF07121D) else Color(0xFFE2E8F0), radius = r * 0.99f, center = c)
            // Wide 40-tick tachometer ring (warm amber 125..285 deg, vivid cyan elsewhere)
            val count = 40
            for (i in 0 until count) {
                val deg = i * (360f / count)
                val rad = deg * PI / 180.0
                val isMajor = i % 5 == 0
                val rIn = r * (if (isMajor) 0.78f else 0.83f)
                val rOut = r * 0.94f
                val isAmberZone = deg in 125f..285f
                val baseColor = if (isAmberZone) amber else cyan
                drawLine(
                    color = baseColor.copy(alpha = if (isMajor) 1f else 0.50f),
                    start = Offset(c.x + (cos(rad) * rIn).toFloat(), c.y + (sin(rad) * rIn).toFloat()),
                    end = Offset(c.x + (cos(rad) * rOut).toFloat(), c.y + (sin(rad) * rOut).toFloat()),
                    strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            // Dark recessed center face
            drawCircle(
                brush = Brush.radialGradient(
                    if (isDark) listOf(Color(0xFF14283C), Color(0xFF081420))
                    else listOf(Color(0xFFFFFFFF), Color(0xFFE6EEF6)),
                    center = Offset(c.x, c.y - r * 0.18f),
                    radius = r
                ),
                radius = r * 0.69f,
                center = c
            )
            // Blazing dual-tone amber-to-cyan inner neon ring (solid green when cranking / red when KONTAK_OFF)
            val neonBrush = if (stage == CenterDialStage.CRANKING || stage == CenterDialStage.KONTAK_OFF) {
                Brush.sweepGradient(listOf(ringColor, ringColor), center = c)
            } else {
                Brush.sweepGradient(
                    colors = listOf(cyan, cyan, amber, amber, Color(0xFFFFB74D), amber, cyan),
                    center = c
                )
            }
            drawCircle(ringColor.copy(alpha = if (isDark) 0.40f else 0.22f), radius = r * 0.72f, center = c, style = Stroke(6.5.dp.toPx()))
            drawCircle(brush = neonBrush, radius = r * 0.72f, center = c, style = Stroke(2.6.dp.toPx()))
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

@Composable
private fun QuadrantUtilityCard(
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
    val isGlass = palette.isGlassMode
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(12.dp)
    val isRedActive = isActive && title == "SENSOR GETAR"
    val alphaBase = if (isGlass) (if (isDark) 0.78f else 0.84f) else 1f
    Column(
        modifier = modifier
            .height(42.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .then(
                if (isRedActive && isDark) {
                    Modifier.shadow(10.dp, shape, ambientColor = accent.copy(alpha = 0.48f), spotColor = accent.copy(alpha = 0.48f))
                } else Modifier
            )
            .clip(shape)
            .background(
                if (isRedActive && isDark) {
                    Brush.radialGradient(listOf(accent.copy(alpha = 0.34f), accent.copy(alpha = 0.14f), Color(0xFF081520).copy(alpha = alphaBase)))
                } else {
                    Brush.verticalGradient(
                        if (isActive && isDark) listOf(accent.copy(alpha = 0.24f), Color(0xFF0B1C2B).copy(alpha = alphaBase))
                        else if (isActive) listOf(accent.copy(alpha = 0.14f), Color(0xFFFFFFFF).copy(alpha = alphaBase))
                        else if (isDark) listOf(Color(0xFF0C1E2E).copy(alpha = alphaBase), Color(0xFF081520).copy(alpha = alphaBase))
                        else listOf(Color(0xFFFFFFFF).copy(alpha = alphaBase), Color(0xFFF4F8FC).copy(alpha = alphaBase))
                    )
                }
            )
            .border(1.dp, if (isActive) accent.copy(alpha = 0.88f) else if (isDark) Color(0xFF213C54) else Color(0xFFCBD8E6), shape)
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            tint = if (isActive) accent else if (isDark) Color(0xFF94A3B8) else Color(0xFF334E68),
            modifier = Modifier.size(17.dp)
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
