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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.core.designsystem.R
import id.sarama.autora.ui.theme.ChakraPetchFamily
import java.util.Locale

// ============================================================================
// TEMA 6: STEALTH HEX (Obsidian & Titanium Motorsport Cockpit)
// Top Chamfered Wing Headers + 3-Column Tactical Stage (Octagonal-Framed
// Gold/Cyan Reactor Dial) + Uniform 2x2 Chamfered Action Grid
// ============================================================================

@Composable
internal fun StealthHexMotorCockpit(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette
) {
    val isDark = palette.isDark
    val haptic = LocalHapticFeedback.current
    val autoStartEditable = !actions.engineStarted
    val autoStartLit = actions.keylessOn && autoStartEditable
    val powerSaveAllowed = !actions.ignitionOn && !actions.engineStarted

    val voltGold = if (isDark) Color(0xFFFACC15) else Color(0xFFCA8A04)
    val cyan = if (isDark) Color(0xFF00E5FF) else Color(0xFF0284C7)
    val emerald = if (isDark) Color(0xFF10E88A) else Color(0xFF059669)
    val amber = if (isDark) Color(0xFFFF9800) else Color(0xFFD97706)
    val red = if (isDark) Color(0xFFFF4D5A) else Color(0xFFDC2626)

    val battText = actions.batteryVolts?.takeIf { it > 0f }?.let { String.format(Locale.US, "%.1fV", it) } ?: "--V"
    val tempText = actions.tempC?.let { String.format(Locale.US, "%.0f°C", it) } ?: "--°C"
    val connText = when {
        actions.isOnline && actions.isBleActive -> "WiFi & BT"
        actions.isOnline -> "WiFi"
        else -> "Terputus"
    }

    val isGlass = palette.isGlassMode
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // 1. Slim Real Telemetry Header Strip
        val hexStripShape = rememberChamferedShape(cutDp = 8.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .clip(hexStripShape)
                .background(
                    when {
                        isGlass && isDark -> Color(0x880D131A)
                        isGlass -> Color(0xC8FFFFFF)
                        isDark -> Color(0xFF0D131A)
                        else -> Color(0xFFFFFFFF)
                    }
                )
                .border(1.dp, if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1), hexStripShape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = "Aki: $battText", fontFamily = ChakraPetchFamily, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = if (isDark) Color(0xFFE2E8F0) else Color(0xFF0F172A), maxLines = 1)
            Text(text = "◆", fontSize = 7.sp, color = voltGold.copy(alpha = 0.72f))
            Text(text = "Suhu: $tempText", fontFamily = ChakraPetchFamily, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = cyan, maxLines = 1)
            Text(text = "◆", fontSize = 7.sp, color = voltGold.copy(alpha = 0.72f))
            Text(text = connText, fontFamily = ChakraPetchFamily, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = if (actions.isOnline) emerald else red, maxLines = 1)
        }

        // 2. Top 2 Chamfered Wing Headers (MODE AMAN & MODE NORMAL) with corner LED ticks
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StealthHexHeaderButton(
                title = "MODE AMAN",
                iconRes = R.drawable.ic_motor_antitheft,
                accent = cyan,
                isActive = actions.lockAman,
                isDark = isDark,
                isGlass = isGlass,
                ledOnEnd = true,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.callbacks.onModeAman()
                },
                modifier = Modifier.weight(1f)
            )
            StealthHexHeaderButton(
                title = "MODE NORMAL",
                iconRes = R.drawable.ic_motor_ignition,
                accent = emerald,
                isActive = !actions.lockAman,
                isDark = isDark,
                isGlass = isGlass,
                ledOnEnd = false,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.callbacks.onModeNormal()
                },
                modifier = Modifier.weight(1f)
            )
        }

        // 3. Center 3-Column Tactical Stage (Left Stack | Octagonal Reactor Dial | Right Stack)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StealthHexActionTile(
                    title = "CARI MOTOR",
                    iconRes = R.drawable.ic_act_find_bike,
                    accent = cyan,
                    isActive = false,
                    isDark = isDark,
                    isGlass = isGlass,
                    height = 50.dp,
                    onClick = { actions.callbacks.onFindMotor() }
                )
                StealthHexActionTile(
                    title = "REMOTE FISIK",
                    iconRes = R.drawable.ic_util_rf,
                    accent = voltGold,
                    isActive = actions.remoteRfOn,
                    isDark = isDark,
                    isGlass = isGlass,
                    height = 50.dp,
                    onClick = actions.onToggleRemoteRf
                )
            }

            // Center Octagonal-Framed Reactor Dial (1-Button Multi-Status)
            StealthHexReactorDial(
                actions = actions,
                palette = palette,
                dialSize = 102.dp
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StealthHexActionTile(
                    title = if (actions.warmUpRunning) "PANAS ${actions.warmUpRemainingSeconds}s" else "PANASKAN",
                    iconRes = R.drawable.ic_quick_warmup,
                    accent = amber,
                    isActive = actions.warmUpRunning,
                    isDark = isDark,
                    isGlass = isGlass,
                    height = 50.dp,
                    onClick = actions.onOpenWarmUpSheet
                )
                StealthHexActionTile(
                    title = "MODE SENYAP",
                    iconRes = R.drawable.ic_act_silent,
                    accent = cyan,
                    isActive = actions.silentOn,
                    isDark = isDark,
                    isGlass = isGlass,
                    height = 50.dp,
                    onClick = actions.onToggleSilence
                )
            }
        }

        // 4. Bottom 2x2 Uniform Chamfered Action Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StealthHexActionTile(
                title = "AUTO-START",
                iconRes = R.drawable.ic_act_autostart,
                accent = cyan,
                isActive = autoStartLit,
                isDark = isDark,
                isGlass = isGlass,
                height = 44.dp,
                enabled = autoStartEditable,
                onClick = { if (autoStartEditable) actions.onToggleAutoStart() },
                modifier = Modifier.weight(1f)
            )
            StealthHexActionTile(
                title = "SENSOR GETAR",
                iconRes = R.drawable.ic_act_shock,
                accent = red,
                isActive = actions.vibOn,
                isDark = isDark,
                isGlass = isGlass,
                height = 44.dp,
                isCrimson = true,
                onClick = actions.onToggleVibrationSensor,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StealthHexActionTile(
                title = "HEMAT DAYA",
                iconRes = R.drawable.ic_act_batt_saver,
                accent = emerald,
                isActive = false,
                isDark = isDark,
                isGlass = isGlass,
                height = 42.dp,
                enabled = powerSaveAllowed,
                onClick = { if (powerSaveAllowed) actions.onRequestPowerSave() },
                modifier = Modifier.weight(1f)
            )
            StealthHexActionTile(
                title = "MODE BENGKEL",
                iconRes = R.drawable.ic_util_workshop,
                accent = voltGold,
                isActive = actions.valetOn,
                isDark = isDark,
                isGlass = isGlass,
                height = 42.dp,
                onClick = actions.onToggleValetMode,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun rememberChamferedShape(cutDp: Dp): GenericShape {
    val cutPx = with(androidx.compose.ui.platform.LocalDensity.current) { cutDp.toPx() }
    return androidx.compose.runtime.remember(cutPx) {
        GenericShape { size, _ ->
            val c = cutPx.coerceAtMost(minOf(size.width, size.height) * 0.32f)
            val w = size.width
            val h = size.height
            moveTo(c, 0f)
            lineTo(w - c, 0f)
            lineTo(w, c)
            lineTo(w, h - c)
            lineTo(w - c, h)
            lineTo(c, h)
            lineTo(0f, h - c)
            lineTo(0f, c)
            close()
        }
    }
}

@Composable
private fun StealthHexHeaderButton(
    title: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    isDark: Boolean,
    isGlass: Boolean = false,
    ledOnEnd: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = rememberChamferedShape(cutDp = 11.dp)
    val alphaBase = if (isGlass) (if (isDark) 0.78f else 0.84f) else 1f
    Box(
        modifier = modifier
            .height(48.dp)
            .then(
                if (isActive && isDark) {
                    Modifier.shadow(10.dp, shape, ambientColor = accent.copy(alpha = 0.40f), spotColor = accent.copy(alpha = 0.40f))
                } else Modifier
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (isActive && isDark) listOf(accent.copy(alpha = 0.24f), Color(0xFF0E151D).copy(alpha = alphaBase))
                    else if (isActive) listOf(accent.copy(alpha = 0.16f), Color(0xFFFFFFFF).copy(alpha = alphaBase))
                    else if (isDark) listOf(Color(0xFF1A222C).copy(alpha = alphaBase), Color(0xFF0D131A).copy(alpha = alphaBase))
                    else listOf(Color(0xFFFFFFFF).copy(alpha = alphaBase), Color(0xFFE7EEF4).copy(alpha = alphaBase))
                )
            )
            .border(
                width = if (isActive) 1.5.dp else 1.1.dp,
                color = if (isActive) accent else if (isDark) Color(0xFF3E4C5E) else Color(0xFF94A3B8),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        // Subtle corner LED tick indicator
        Box(
            modifier = Modifier
                .align(if (ledOnEnd) Alignment.TopEnd else Alignment.TopStart)
                .padding(top = 2.dp, start = if (ledOnEnd) 0.dp else 4.dp, end = if (ledOnEnd) 4.dp else 0.dp)
                .size(width = 16.dp, height = 3.dp)
                .clip(CircleShape)
                .background(if (isActive) accent else accent.copy(alpha = 0.25f))
        )
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = title,
                tint = if (isActive) accent else if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155),
                modifier = Modifier.size(18.dp)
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StealthHexActionTile(
    title: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    isDark: Boolean,
    isGlass: Boolean = false,
    height: Dp,
    isCrimson: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val shape = rememberChamferedShape(cutDp = 9.dp)
    val crimsonAura = isCrimson && isDark
    val alphaBase = if (isGlass) (if (isDark) 0.78f else 0.84f) else 1f
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .alpha(if (enabled) 1f else 0.45f)
            .then(
                if (isActive && isDark) {
                    Modifier.shadow(10.dp, shape, ambientColor = accent.copy(alpha = 0.48f), spotColor = accent.copy(alpha = 0.48f))
                } else Modifier
            )
            .clip(shape)
            .background(
                Brush.radialGradient(
                    when {
                        isActive && isDark -> listOf(accent.copy(alpha = if (isCrimson) 0.36f else 0.24f), Color(0xFF0D131A).copy(alpha = alphaBase))
                        isActive -> listOf(accent.copy(alpha = 0.16f), Color(0xFFFFFFFF).copy(alpha = alphaBase))
                        crimsonAura -> listOf(accent.copy(alpha = 0.20f), Color(0xFF14181F).copy(alpha = alphaBase), Color(0xFF0D131A).copy(alpha = alphaBase))
                        isDark -> listOf(Color(0xFF19222C).copy(alpha = alphaBase), Color(0xFF0D131A).copy(alpha = alphaBase))
                        else -> listOf(Color(0xFFFFFFFF).copy(alpha = alphaBase), Color(0xFFE7EEF4).copy(alpha = alphaBase))
                    }
                )
            )
            .border(
                width = if (isActive) 1.4.dp else 1.dp,
                color = if (isActive) accent else if (crimsonAura) accent.copy(alpha = 0.42f) else if (isDark) Color(0xFF384656) else Color(0xFFCBD5E1),
                shape = shape
            )
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            tint = if (isActive || isCrimson) accent else if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = title,
            fontFamily = ChakraPetchFamily,
            fontSize = 8.6.sp,
            lineHeight = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StealthHexReactorDial(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette,
    dialSize: Dp,
    modifier: Modifier = Modifier
) {
    val isDark = palette.isDark
    val stage = actions.centerStage
    val voltGold = if (isDark) Color(0xFFFACC15) else Color(0xFFCA8A04)
    val cyan = if (isDark) Color(0xFF00E5FF) else Color(0xFF0284C7)
    val red = if (isDark) Color(0xFFFF4D5A) else Color(0xFFDC2626)
    val ringColor by animateColorAsState(
        targetValue = when (stage) {
            CenterDialStage.CRANKING -> palette.neonGreen
            CenterDialStage.KONTAK_OFF -> red
            CenterDialStage.READY_STARTER -> Color(0xFFFFB020)
            CenterDialStage.KONTAK_ON -> voltGold
        },
        animationSpec = tween(160),
        label = "hex_reactor_ring"
    )
    val gesture = rememberOneButtonDialModifier(actions, ringInsetRatio = 0.17f)
    val octShape = rememberChamferedShape(cutDp = 24.dp)

    Box(
        modifier = modifier
            .size(dialSize)
            .scale(if (actions.starterPressed) 0.94f else 1f)
            .shadow(if (isDark) 18.dp else 4.dp, octShape, ambientColor = ringColor.copy(alpha = 0.55f), spotColor = cyan.copy(alpha = 0.42f))
            .clip(octShape)
            .then(gesture),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val c = Offset(w / 2f, h / 2f)
            val r = size.minDimension / 2f
            val cut = r * 0.44f

            // Outer chamfered titanium octagonal housing
            val octPath = buildRoundedPolygonPath(
                points = listOf(
                    Offset(cut, 2f),
                    Offset(w - cut, 2f),
                    Offset(w - 2f, cut),
                    Offset(w - 2f, h - cut),
                    Offset(w - cut, h - 2f),
                    Offset(cut, h - 2f),
                    Offset(2f, h - cut),
                    Offset(2f, cut)
                ),
                cornerR = 6.dp.toPx()
            )
            drawPath(
                octPath,
                brush = Brush.verticalGradient(
                    if (isDark) listOf(Color(0xFF28323F), Color(0xFF0E141C))
                    else listOf(Color(0xFFE2E8F0), Color(0xFFCBD5E1))
                )
            )
            drawPath(
                octPath,
                brush = Brush.linearGradient(listOf(cyan.copy(alpha = 0.72f), voltGold.copy(alpha = 0.72f))),
                style = Stroke(width = 1.8.dp.toPx(), join = StrokeJoin.Round)
            )

            // Recessed circular reactor face inside octagon
            drawCircle(
                brush = Brush.radialGradient(
                    if (isDark) listOf(Color(0xFF1A2430), Color(0xFF0A0F15))
                    else listOf(Color(0xFFFFFFFF), Color(0xFFE2E8F0)),
                    center = Offset(c.x, c.y - r * 0.16f),
                    radius = r
                ),
                radius = r * 0.80f,
                center = c
            )
            // Outer cyan technical ring
            drawCircle(cyan.copy(alpha = if (isDark) 0.34f else 0.22f), radius = r * 0.79f, center = c, style = Stroke(3.dp.toPx()))
            drawCircle(cyan.copy(alpha = 0.82f), radius = r * 0.79f, center = c, style = Stroke(1.2.dp.toPx()))
            // Inner gold/status neon ring
            drawCircle(ringColor.copy(alpha = if (isDark) 0.44f else 0.24f), radius = r * 0.69f, center = c, style = Stroke(5.5.dp.toPx()))
            drawCircle(ringColor, radius = r * 0.69f, center = c, style = Stroke(2.4.dp.toPx()))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(
                painter = painterResource(id = actions.centerIconRes),
                contentDescription = actions.centerLabel,
                tint = ringColor,
                modifier = Modifier.size(23.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = actions.centerLabel,
                fontFamily = ChakraPetchFamily,
                fontSize = 9.2.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}
