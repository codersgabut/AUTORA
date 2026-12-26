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
import androidx.compose.foundation.shape.GenericShape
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
// TEMA 6: TACTICAL CROWN (Ref: 1796769202075.jpg)
// Centered Bold Status Header + 6-Button Radial Starburst Crown (Electric-Blue
// Left Wing & Cyan-Teal Right Wing) + Dual-Ring Center Dial + 2 Large Cards +
// 2 Slim Bottom Cards (Auto-Start emerald switch & Mode Bengkel)
// ============================================================================

private enum class TacticalCrownSector { AMAN, NORMAL, REMOTE, SILENT }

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

    var pressedSector by remember { mutableStateOf<TacticalCrownSector?>(null) }
    val latestAman by rememberUpdatedState(actions.callbacks.onModeAman)
    val latestNormal by rememberUpdatedState(actions.callbacks.onModeNormal)
    val latestRemote by rememberUpdatedState(actions.onToggleRemoteRf)
    val latestSilent by rememberUpdatedState(actions.onToggleSilence)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // 1. Centered Bold Status & Telemetry Line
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
                fontSize = 8.sp,
                lineHeight = 10.sp,
                color = if (isDark) Color(0xFF94A8BD) else Color(0xFF475569),
                maxLines = 1
            )
        }

        // 2. 6-Button Radial Starburst Crown + Central Dual-Ring Dial
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(198.dp)
        ) {
            val w = with(density) { maxWidth.toPx() }
            val h = with(density) { maxHeight.toPx() }
            val cx = w * 0.50f
            val cy = h * 0.57f

            val dialSize = 98.dp
            val dialR = with(density) { (dialSize / 2f).toPx() }
            val crownInR = dialR + with(density) { 8.dp.toPx() }
            val crownOutR = with(density) { 104.dp.toPx() }
            val wingOutR = minOf(w * 0.485f, dialR + with(density) { 106.dp.toPx() })
            val topMidR = (crownInR + crownOutR) * 0.50f
            val wingMidR = (crownInR + wingOutR) * 0.51f

            val amanPath = remember(cx, cy, crownInR, crownOutR) { buildAnnularSectorPath(cx, cy, crownInR, crownOutR, 218f, 48f) }
            val normalPath = remember(cx, cy, crownInR, crownOutR) { buildAnnularSectorPath(cx, cy, crownInR, crownOutR, 274f, 48f) }
            val remoteWingPath = remember(cx, cy, crownInR, wingOutR) { buildAnnularSectorPath(cx, cy, crownInR, wingOutR, 155f, 55f) }
            val silentWingPath = remember(cx, cy, crownInR, wingOutR) { buildAnnularSectorPath(cx, cy, crownInR, wingOutR, -30f, 55f) }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(cx, cy, crownInR, crownOutR, wingOutR) {
                        detectTapGestures(
                            onPress = { offset ->
                                pressedSector = hitTestCrownSector(offset, cx, cy, crownInR, crownOutR, wingOutR)
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    pressedSector = null
                                }
                            },
                            onTap = { offset ->
                                when (hitTestCrownSector(offset, cx, cy, crownInR, crownOutR, wingOutR)) {
                                    TacticalCrownSector.AMAN -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestAman() }
                                    TacticalCrownSector.NORMAL -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestNormal() }
                                    TacticalCrownSector.REMOTE -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestRemote() }
                                    TacticalCrownSector.SILENT -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); latestSilent() }
                                    null -> Unit
                                }
                            }
                        )
                    }
            ) {
                // Top-left & Top-right curved wedges
                drawCrownPetal(amanPath, cyan, actions.lockAman, pressedSector == TacticalCrownSector.AMAN, isDark, strongWing = false)
                drawCrownPetal(normalPath, green, !actions.lockAman, pressedSector == TacticalCrownSector.NORMAL, isDark, strongWing = false)
                // Electric-blue left wing (REMOTE FISIK)
                drawCrownPetal(remoteWingPath, electricBlue, actions.remoteRfOn, pressedSector == TacticalCrownSector.REMOTE, isDark, strongWing = true)
                // Cyan-teal right wing (MODE SENYAP)
                drawCrownPetal(silentWingPath, cyan, actions.silentOn, pressedSector == TacticalCrownSector.SILENT, isDark, strongWing = true)
            }

            // Crown labels
            CrownSectorLabel(cx, cy, topMidR, 242f, "MODE AMAN", R.drawable.ic_motor_antitheft, if (actions.lockAman) cyan else Color(0xFFB3C5D8), isDark)
            CrownSectorLabel(cx, cy, topMidR, 298f, "MODE NORMAL", R.drawable.ic_motor_ignition, if (!actions.lockAman) green else Color(0xFFB3C5D8), isDark)
            CrownSectorLabel(cx, cy, wingMidR, 183f, "REMOTE\nFISIK", R.drawable.ic_util_rf, if (actions.remoteRfOn) Color(0xFF60A5FA) else Color(0xFFB3C5D8), isDark)
            CrownSectorLabel(cx, cy, wingMidR, -3f, "MODE\nSENYAP", R.drawable.ic_act_silent, if (actions.silentOn) cyan else Color(0xFFB3C5D8), isDark)

            // Center Dual-Ring Circular Dial
            TacticalCrownCenterDial(
                actions = actions,
                palette = palette,
                dialSize = dialSize,
                modifier = Modifier.offset {
                    IntOffset((cx - dialR).roundToInt(), (cy - dialR).roundToInt())
                }
            )

            // Lower-Left & Lower-Right flanking blocks + centered helper text below dial
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CrownLowerBlock(
                    title = "CARI MOTOR",
                    subtitle = "Sinyal & Sein",
                    iconRes = R.drawable.ic_act_find_bike,
                    accent = cyan,
                    isActive = false,
                    isDark = isDark,
                    isLeft = true,
                    onClick = { actions.callbacks.onFindMotor() },
                    modifier = Modifier.width(102.dp)
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).padding(horizontal = 2.dp)
                ) {
                    Text(
                        text = actions.centerSubtitle,
                        fontSize = 7.5.sp,
                        lineHeight = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = when (actions.centerStage) {
                            CenterDialStage.CRANKING -> green
                            CenterDialStage.KONTAK_OFF -> red
                            CenterDialStage.READY_STARTER -> amber
                            CenterDialStage.KONTAK_ON -> if (isDark) Color(0xFF9EB4C8) else Color(0xFF475569)
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                }
                CrownLowerBlock(
                    title = if (actions.warmUpRunning) "PANAS ${actions.warmUpRemainingSeconds}s" else "PANASKAN",
                    subtitle = "Pemanasan",
                    iconRes = R.drawable.ic_quick_warmup,
                    accent = amber,
                    isActive = actions.warmUpRunning,
                    isDark = isDark,
                    isLeft = false,
                    onClick = actions.onOpenWarmUpSheet,
                    modifier = Modifier.width(102.dp)
                )
            }
        }

        // 3. Two Large Lower Rounded-Rect Cards (HEMAT DAYA & SENSOR GETAR)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CrownLargeRectCard(
                title = "HEMAT DAYA",
                subtitle = "Mode Hemat Aki",
                iconRes = R.drawable.ic_act_batt_saver,
                accent = cyan,
                isActive = false,
                isDark = isDark,
                onClick = actions.onRequestPowerSave,
                modifier = Modifier
                    .weight(1f)
                    .alpha(if (powerSaveAllowed) 1f else 0.45f)
            )
            CrownLargeRectCard(
                title = "SENSOR GETAR",
                subtitle = if (actions.vibOn) "Alarm Aktif" else "Alarm Nonaktif",
                iconRes = R.drawable.ic_act_shock,
                accent = red,
                isActive = actions.vibOn,
                isDark = isDark,
                isRedShield = true,
                onClick = actions.onToggleVibrationSensor,
                modifier = Modifier.weight(1f)
            )
        }

        // 4. Two Slim Bottom Cards Side-by-Side (AUTO-START emerald switch & MODE BENGKEL)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val shape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .alpha(if (autoStartEditable) 1f else 0.45f)
                    .clip(shape)
                    .background(if (isDark) Color(0xFF0E1D2E) else Color(0xFFFFFFFF))
                    .border(1.dp, if (autoStartLit) green.copy(alpha = 0.72f) else if (isDark) Color(0xFF233952) else Color(0xFFCBD8E6), shape)
                    .clickable(enabled = autoStartEditable) { actions.onToggleAutoStart() }
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AUTO-START",
                        fontFamily = ChakraPetchFamily,
                        fontSize = 8.8.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                        maxLines = 1
                    )
                    Text(
                        text = if (autoStartLit) "Otomatis Aktif" else "Nonaktif",
                        fontSize = 6.8.sp,
                        lineHeight = 8.sp,
                        color = if (autoStartLit) green else Color(0xFF8CA0B4),
                        maxLines = 1
                    )
                }
                MotorSleekToggleSwitch(
                    isActive = autoStartLit,
                    activeColor = green,
                    isDark = isDark,
                    width = 36.dp,
                    height = 18.dp
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(shape)
                    .background(
                        if (actions.valetOn && isDark) palette.neonGold.copy(alpha = 0.18f)
                        else if (isDark) Color(0xFF0E1D2E)
                        else Color(0xFFFFFFFF)
                    )
                    .border(1.dp, if (actions.valetOn) palette.neonGold else if (isDark) Color(0xFF233952) else Color(0xFFCBD8E6), shape)
                    .clickable(onClick = actions.onToggleValetMode)
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_util_workshop),
                    contentDescription = "Mode Bengkel",
                    tint = if (actions.valetOn) palette.neonGold else if (isDark) Color(0xFFB5C7D8) else Color(0xFF334E68),
                    modifier = Modifier.size(16.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MODE BENGKEL",
                        fontFamily = ChakraPetchFamily,
                        fontSize = 8.8.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                        maxLines = 1
                    )
                    Text(
                        text = if (actions.valetOn) "Aktif • Servis" else "Normal",
                        fontSize = 6.8.sp,
                        lineHeight = 8.sp,
                        color = if (actions.valetOn) palette.neonGold else Color(0xFF8CA0B4),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun hitTestCrownSector(
    offset: Offset,
    cx: Float,
    cy: Float,
    inR: Float,
    topOutR: Float,
    wingOutR: Float
): TacticalCrownSector? {
    val dx = offset.x - cx
    val dy = offset.y - cy
    val dist = hypot(dx, dy)
    if (dist < inR) return null
    val deg = normalizeAngle360(atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI)
    return when {
        dist <= topOutR && deg in 218f..266f -> TacticalCrownSector.AMAN
        dist <= topOutR && deg in 274f..322f -> TacticalCrownSector.NORMAL
        dist <= wingOutR && deg in 155f..210f -> TacticalCrownSector.REMOTE
        dist <= wingOutR && (deg >= 330f || deg <= 25f) -> TacticalCrownSector.SILENT
        else -> null
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCrownPetal(
    path: Path,
    accent: Color,
    isActive: Boolean,
    isPressed: Boolean,
    isDark: Boolean,
    strongWing: Boolean
) {
    val boost = if (isPressed) 0.14f else 0f
    drawPath(
        path,
        color = when {
            isActive && strongWing && isDark -> accent.copy(alpha = 0.30f + boost)
            isActive && isDark -> accent.copy(alpha = 0.22f + boost)
            isActive -> accent.copy(alpha = 0.18f + boost)
            strongWing && isDark -> accent.copy(alpha = 0.12f + boost)
            isDark -> Color(0xFF142436).copy(alpha = 0.90f + boost)
            else -> Color(0xFFFFFFFF)
        }
    )
    if (isActive || strongWing) {
        drawPath(
            path,
            color = accent.copy(alpha = if (isActive) (if (isDark) 0.34f else 0.18f) else 0.16f),
            style = Stroke(width = 4.5.dp.toPx(), join = StrokeJoin.Round)
        )
    }
    drawPath(
        path,
        color = if (isActive) accent else if (strongWing) accent.copy(alpha = 0.56f) else if (isDark) Color(0xFF334E6A) else Color(0xFFCBD8E6),
        style = Stroke(width = if (isActive) 1.6.dp.toPx() else 1.1.dp.toPx(), join = StrokeJoin.Round)
    )
}

@Composable
private fun CrownSectorLabel(
    cx: Float,
    cy: Float,
    radius: Float,
    angleDeg: Float,
    label: String,
    @DrawableRes iconRes: Int,
    tint: Color,
    isDark: Boolean
) {
    val density = LocalDensity.current
    val pos = polarPoint(cx, cy, radius, angleDeg)
    val halfW = with(density) { 28.dp.toPx() }
    val halfH = with(density) { 18.dp.toPx() }
    Column(
        modifier = Modifier
            .offset { IntOffset((pos.x - halfW).roundToInt(), (pos.y - halfH).roundToInt()) }
            .width(56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = label,
            tint = if (isDark) tint else Color(0xFF1E3A5F),
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            fontFamily = ChakraPetchFamily,
            fontSize = 6.9.sp,
            lineHeight = 8.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
            textAlign = TextAlign.Center,
            maxLines = 2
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
            drawCircle(if (isDark) Color(0xFF0D1B2A) else Color(0xFFE2E8F0), radius = r * 0.98f, center = c)
            // Outer cyan metallic highlight rim
            drawCircle(cyan.copy(alpha = if (isDark) 0.36f else 0.22f), radius = r * 0.92f, center = c, style = Stroke(3.5.dp.toPx()))
            drawCircle(cyan.copy(alpha = 0.90f), radius = r * 0.92f, center = c, style = Stroke(1.3.dp.toPx()))
            // Dark recessed center
            drawCircle(
                brush = Brush.radialGradient(
                    if (isDark) listOf(Color(0xFF17283A), Color(0xFF07111C))
                    else listOf(Color(0xFFFFFFFF), Color(0xFFE2E8F0)),
                    center = Offset(c.x, c.y - r * 0.2f),
                    radius = r
                ),
                radius = r * 0.84f,
                center = c
            )
            // Warm glowing amber-orange inner ring
            drawCircle(innerColor.copy(alpha = if (isDark) 0.45f else 0.24f), radius = r * 0.76f, center = c, style = Stroke(5.5.dp.toPx()))
            drawCircle(innerColor, radius = r * 0.76f, center = c, style = Stroke(2.5.dp.toPx()))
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
private fun CrownLowerBlock(
    title: String,
    subtitle: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    isDark: Boolean,
    isLeft: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        val r = minOf(w, h) * 0.22f
        val cutX = w * 0.24f
        val cutY = h * 0.42f
        if (isLeft) {
            moveTo(r, 0f)
            lineTo(w - cutX, 0f)
            cubicTo(w - cutX * 0.35f, 0f, w, cutY * 0.35f, w, cutY)
            lineTo(w, h - r)
            quadraticTo(w, h, w - r, h)
            lineTo(r, h)
            quadraticTo(0f, h, 0f, h - r)
            lineTo(0f, r)
            quadraticTo(0f, 0f, r, 0f)
        } else {
            moveTo(cutX, 0f)
            lineTo(w - r, 0f)
            quadraticTo(w, 0f, w, r)
            lineTo(w, h - r)
            quadraticTo(w, h, w - r, h)
            lineTo(r, h)
            quadraticTo(0f, h, 0f, h - r)
            lineTo(0f, cutY)
            cubicTo(0f, cutY * 0.35f, cutX * 0.35f, 0f, cutX, 0f)
        }
        close()
    }
    Column(
        modifier = modifier
            .height(54.dp)
            .clip(shape)
            .background(
                if (isActive && isDark) accent.copy(alpha = 0.22f)
                else if (isDark) Color(0xFF102032)
                else Color(0xFFFFFFFF)
            )
            .border(1.dp, if (isActive) accent else if (isDark) Color(0xFF28425E) else Color(0xFFCBD8E6), shape)
            .clickable(onClick = onClick)
            .padding(
                start = if (isLeft) 6.dp else 12.dp,
                end = if (isLeft) 12.dp else 6.dp,
                top = 5.dp,
                bottom = 4.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            tint = if (isActive) accent else if (isDark) Color(0xFFD5E3F0) else Color(0xFF334E68),
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = title,
            fontFamily = ChakraPetchFamily,
            fontSize = 8.5.sp,
            lineHeight = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            fontSize = 6.8.sp,
            lineHeight = 8.sp,
            color = if (isActive) accent else Color(0xFF8CA0B4),
            maxLines = 1
        )
    }
}

@Composable
private fun CrownLargeRectCard(
    title: String,
    subtitle: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    isDark: Boolean,
    isRedShield: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .height(54.dp)
            .then(
                if (isRedShield && isActive && isDark) {
                    Modifier.shadow(10.dp, shape, ambientColor = accent.copy(alpha = 0.45f), spotColor = accent.copy(alpha = 0.45f))
                } else Modifier
            )
            .clip(shape)
            .background(
                Brush.radialGradient(
                    if (isActive && isDark) listOf(accent.copy(alpha = 0.26f), Color(0xFF0D1B2A))
                    else if (isActive) listOf(accent.copy(alpha = 0.16f), Color(0xFFFFFFFF))
                    else if (isDark) listOf(Color(0xFF142638), Color(0xFF0B1826))
                    else listOf(Color(0xFFFFFFFF), Color(0xFFF1F5F9))
                )
            )
            .border(1.1.dp, if (isActive) accent.copy(alpha = 0.85f) else if (isDark) Color(0xFF28425E) else Color(0xFFCBD8E6), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            tint = if (isActive || isRedShield) accent else if (isDark) Color(0xFFD5E3F0) else Color(0xFF334E68),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = title,
            fontFamily = ChakraPetchFamily,
            fontSize = 9.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
            maxLines = 1
        )
        Text(
            text = subtitle,
            fontSize = 6.8.sp,
            lineHeight = 8.sp,
            color = if (isActive) accent else Color(0xFF8CA0B4),
            maxLines = 1
        )
    }
}
