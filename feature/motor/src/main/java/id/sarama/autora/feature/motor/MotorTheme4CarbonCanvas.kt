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
import androidx.compose.foundation.shape.GenericShape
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
import kotlin.math.roundToInt

// ============================================================================
// TEMA 4: CARBON CONSOLE (Ref: 1796769575658.jpg)
// Trapezoidal Header Tab + Woven Carbon-Fiber Housing + Diagonal-Bevel Wings
// with Horizontal LED Bars + Raised Metallic Center Dial + 3-Button Bottom Row
// + Dual Lower Cards (Telemetri Modul & Mode Sistem)
// ============================================================================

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

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // 1. Trapezoidal Header Tab + Woven Carbon-Fiber Console Deck
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(258.dp)
        ) {
            val w = with(density) { maxWidth.toPx() }
            val h = with(density) { maxHeight.toPx() }
            val tabH = with(density) { 26.dp.toPx() }
            val dialSize = 104.dp
            val dialR = with(density) { (dialSize / 2f).toPx() }
            val cx = w * 0.50f
            val dialCy = with(density) { 112.dp.toPx() }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val frameColor = if (isDark) Color(0xFF475B6E) else Color(0xFF94A3B8)
                val deckPath = Path().apply {
                    val r = 16.dp.toPx()
                    val tabTopHalf = w * 0.25f
                    val tabBotHalf = w * 0.31f
                    moveTo(r, tabH)
                    lineTo(cx - tabBotHalf, tabH)
                    lineTo(cx - tabTopHalf, 0f)
                    lineTo(cx + tabTopHalf, 0f)
                    lineTo(cx + tabBotHalf, tabH)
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
                drawCarbonWeave(deckPath, isDark)
                drawPath(
                    deckPath,
                    brush = Brush.verticalGradient(
                        listOf(frameColor.copy(alpha = 0.85f), if (isDark) Color(0xFF233240) else Color(0xFFCBD5E1))
                    ),
                    style = Stroke(width = 1.5.dp.toPx(), join = StrokeJoin.Round)
                )

                // Subtle vertical center divider line at top of carbon deck
                drawLine(
                    color = Color.White.copy(alpha = if (isDark) 0.14f else 0.35f),
                    start = Offset(cx, tabH + 4.dp.toPx()),
                    end = Offset(cx, dialCy - dialR - 6.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Tab Title
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "AUTORA SMART KEY",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 10.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.9.sp,
                    color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
                )
                Text(
                    text = "(Kontrol Utama)",
                    fontSize = 7.sp,
                    lineHeight = 8.sp,
                    color = if (isDark) Color(0xFF8EA5BA) else Color(0xFF475569)
                )
            }

            // Top Left/Right Diagonal-Bevel Metallic Wings with Horizontal LED Bars
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 34.dp, start = 10.dp, end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CarbonLedWingButton(
                    title = "MODE AMAN",
                    subtitle = "Anti-Maling",
                    iconRes = R.drawable.ic_motor_antitheft,
                    accent = cyan,
                    isActive = actions.lockAman,
                    ledOnEnd = true,
                    isDark = isDark,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.callbacks.onModeAman()
                    },
                    modifier = Modifier.weight(1f)
                )
                CarbonLedWingButton(
                    title = "MODE NORMAL",
                    subtitle = "Siap Jalan",
                    iconRes = R.drawable.ic_motor_ignition,
                    accent = green,
                    isActive = !actions.lockAman,
                    ledOnEnd = false,
                    isDark = isDark,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.callbacks.onModeNormal()
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Mid Left & Right Beveled Buttons flanking Center Dial
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 116.dp, start = 10.dp, end = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CarbonBevelSideButton(
                    title = "CARI MOTOR",
                    subtitle = "Sinyal & Sein",
                    iconRes = R.drawable.ic_act_find_bike,
                    accent = cyan,
                    isActive = false,
                    isDark = isDark,
                    isLeft = true,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.callbacks.onFindMotor()
                    },
                    modifier = Modifier.width(102.dp)
                )
                CarbonBevelSideButton(
                    title = if (actions.warmUpRunning) "PANAS ${actions.warmUpRemainingSeconds}s" else "PANASKAN",
                    subtitle = "Pemanasan",
                    iconRes = R.drawable.ic_quick_warmup,
                    accent = amber,
                    isActive = actions.warmUpRunning,
                    isDark = isDark,
                    isLeft = false,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onOpenWarmUpSheet()
                    },
                    modifier = Modifier.width(102.dp)
                )
            }

            // Raised Brushed-Metallic Center Dial (1-Button Multi-Status)
            CarbonMetallicCenterDial(
                actions = actions,
                palette = palette,
                dialSize = dialSize,
                modifier = Modifier.offset {
                    IntOffset((cx - dialR).roundToInt(), (dialCy - dialR).roundToInt())
                }
            )

            // Bottom 3-Button Row inside Carbon Deck
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Left: AUTO-START with cyan switch
                val boxShape = RoundedCornerShape(12.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .alpha(if (autoStartEditable) 1f else 0.45f)
                        .clip(boxShape)
                        .background(
                            Brush.verticalGradient(
                                if (isDark) listOf(Color(0xFF1A2733), Color(0xFF0E161E))
                                else listOf(Color(0xFFFFFFFF), Color(0xFFE9EFF5))
                            )
                        )
                        .border(1.2.dp, if (autoStartLit) cyan.copy(alpha = 0.78f) else if (isDark) Color(0xFF425466) else Color(0xFF94A3B8), boxShape)
                        .clickable(enabled = autoStartEditable) { actions.onToggleAutoStart() }
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "AUTO-START",
                        fontFamily = ChakraPetchFamily,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                        maxLines = 1
                    )
                    MotorSleekToggleSwitch(
                        isActive = autoStartLit,
                        activeColor = cyan,
                        isDark = isDark,
                        width = 38.dp,
                        height = 17.dp
                    )
                    Text(
                        text = if (autoStartLit) "AKTIF / ON" else "NONAKTIF",
                        fontSize = 6.8.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (autoStartLit) cyan else Color(0xFF8CA0B4),
                        maxLines = 1
                    )
                }

                // Center: REMOTE FISIK
                CarbonBottomSquareButton(
                    title = "REMOTE FISIK",
                    iconRes = R.drawable.ic_util_rf,
                    accent = cyan,
                    isActive = actions.remoteRfOn,
                    isDark = isDark,
                    onClick = actions.onToggleRemoteRf,
                    modifier = Modifier.weight(1f)
                )

                // Right: SENSOR GETAR (glowing red siren button)
                CarbonBottomSquareButton(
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

        // 2. Dual Lower Cards (Telemetri Modul & Mode Sistem)
        val battText = actions.batteryVolts?.takeIf { it > 0f }?.let { String.format(Locale.US, "%.1fV", it) } ?: "--V"
        val tempText = actions.tempC?.let { String.format(Locale.US, "%.0f°C", it) } ?: "--°C"
        val connText = when {
            actions.isOnline && actions.isBleActive -> "WiFi & BT"
            actions.isOnline -> "WiFi"
            else -> "Terputus"
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val cardShape = RoundedCornerShape(14.dp)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(cardShape)
                    .background(if (isDark) Color(0xFF101922) else Color(0xFFFFFFFF))
                    .border(1.dp, if (isDark) Color(0xFF2B3D4E) else Color(0xFFCBD5E1), cardShape)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "TELEMETRI MODUL",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = cyan,
                    maxLines = 1
                )
                CarbonMiniRow("Tegangan Aki", battText, if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A), isDark)
                CarbonMiniRow("Suhu Modul", tempText, cyan, isDark)
                CarbonMiniRow("Koneksi", connText, if (actions.isOnline) green else red, isDark)
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(cardShape)
                    .background(if (isDark) Color(0xFF101922) else Color(0xFFFFFFFF))
                    .border(1.dp, if (isDark) Color(0xFF2B3D4E) else Color(0xFFCBD5E1), cardShape)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "MODE SISTEM",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                    maxLines = 1
                )
                CarbonInteractiveRow(
                    label = "Mode Senyap",
                    value = if (actions.silentOn) "Aktif" else "Nonaktif",
                    valueColor = if (actions.silentOn) cyan else Color(0xFF8EA2B5),
                    isDark = isDark,
                    onClick = actions.onToggleSilence
                )
                CarbonInteractiveRow(
                    label = "Hemat Daya",
                    value = if (powerSaveAllowed) "Siaga" else "Kunci",
                    valueColor = if (powerSaveAllowed) green else Color(0xFF8EA2B5),
                    isDark = isDark,
                    onClick = actions.onRequestPowerSave,
                    modifier = Modifier.alpha(if (powerSaveAllowed) 1f else 0.5f)
                )
                CarbonInteractiveRow(
                    label = "Mode Bengkel",
                    value = if (actions.valetOn) "Aktif" else "Nonaktif",
                    valueColor = if (actions.valetOn) palette.neonGold else Color(0xFF8EA2B5),
                    isDark = isDark,
                    onClick = actions.onToggleValetMode
                )
            }
        }
    }
}

@Composable
private fun CarbonLedWingButton(
    title: String,
    subtitle: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    ledOnEnd: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        val r = 14f * (h / 66f).coerceAtLeast(1f)
        val cutX = w * 0.24f
        val cutY = h * 0.42f
        if (ledOnEnd) {
            moveTo(r, 0f)
            lineTo(w - r, 0f)
            quadraticTo(w, 0f, w, r)
            lineTo(w, h - cutY)
            cubicTo(w, h - cutY * 0.35f, w - cutX * 0.35f, h, w - cutX, h)
            lineTo(r, h)
            quadraticTo(0f, h, 0f, h - r)
            lineTo(0f, r)
            quadraticTo(0f, 0f, r, 0f)
        } else {
            moveTo(r, 0f)
            lineTo(w - r, 0f)
            quadraticTo(w, 0f, w, r)
            lineTo(w, h - r)
            quadraticTo(w, h, w - r, h)
            lineTo(cutX, h)
            cubicTo(cutX * 0.35f, h, 0f, h - cutY * 0.35f, 0f, h - cutY)
            lineTo(0f, r)
            quadraticTo(0f, 0f, r, 0f)
        }
        close()
    }
    Box(
        modifier = modifier
            .height(66.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (isActive && isDark) listOf(accent.copy(alpha = 0.24f), Color(0xFF0D1720))
                    else if (isActive) listOf(accent.copy(alpha = 0.16f), Color(0xFFF8FAFC))
                    else if (isDark) listOf(Color(0xFF1C2936), Color(0xFF0F1821))
                    else listOf(Color(0xFFFFFFFF), Color(0xFFE7EEF4))
                )
            )
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) accent else if (isDark) Color(0xFF425466) else Color(0xFF94A3B8),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        // Horizontal LED bar on inner top edge
        Box(
            modifier = Modifier
                .align(if (ledOnEnd) Alignment.TopEnd else Alignment.TopStart)
                .size(width = 20.dp, height = 4.dp)
                .clip(CircleShape)
                .background(if (isActive) accent else accent.copy(alpha = 0.26f))
        )
        Column(
            modifier = Modifier
                .align(if (ledOnEnd) Alignment.BottomStart else Alignment.BottomEnd)
                .padding(top = 6.dp),
            horizontalAlignment = if (ledOnEnd) Alignment.Start else Alignment.End
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = title,
                tint = if (isActive) accent else if (isDark) Color(0xFFB5C7D8) else Color(0xFF334E68),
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
                maxLines = 1
            )
            Text(
                text = subtitle,
                fontSize = 7.sp,
                lineHeight = 8.sp,
                color = if (isActive) accent else if (isDark) Color(0xFF8DA2B5) else Color(0xFF64748B),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CarbonBevelSideButton(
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
        val r = minOf(w, h) * 0.20f
        val cutX = w * 0.20f
        val cutY = h * 0.36f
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
            .height(60.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (isActive && isDark) listOf(accent.copy(alpha = 0.24f), Color(0xFF0E1720))
                    else if (isDark) listOf(Color(0xFF1D2936), Color(0xFF101822))
                    else listOf(Color(0xFFFFFFFF), Color(0xFFE7EEF4))
                )
            )
            .border(1.2.dp, if (isActive) accent else if (isDark) Color(0xFF475B6E) else Color(0xFF94A3B8), shape)
            .clickable(onClick = onClick)
            .padding(
                start = if (isLeft) 6.dp else 12.dp,
                end = if (isLeft) 12.dp else 6.dp,
                top = 5.dp,
                bottom = 5.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            tint = if (isActive) accent else if (isDark) Color(0xFFE2ECF5) else Color(0xFF334E68),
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
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            fontSize = 7.sp,
            lineHeight = 8.sp,
            color = if (isActive) accent else if (isDark) Color(0xFF8CA0B4) else Color(0xFF64748B),
            maxLines = 1
        )
    }
}

@Composable
private fun CarbonBottomSquareButton(
    title: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    isDark: Boolean,
    isDangerStyle: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .height(56.dp)
            .then(
                if (isDangerStyle && isActive && isDark) {
                    Modifier.shadow(10.dp, shape, ambientColor = accent.copy(alpha = 0.55f), spotColor = accent.copy(alpha = 0.55f))
                } else Modifier
            )
            .clip(shape)
            .background(
                Brush.radialGradient(
                    if (isActive && isDark) listOf(accent.copy(alpha = 0.34f), Color(0xFF101822))
                    else if (isActive) listOf(accent.copy(alpha = 0.20f), Color(0xFFF8FAFC))
                    else if (isDark) listOf(Color(0xFF1B2733), Color(0xFF0F1720))
                    else listOf(Color(0xFFFFFFFF), Color(0xFFE7EEF4))
                )
            )
            .border(1.2.dp, if (isActive) accent.copy(alpha = 0.92f) else if (isDark) Color(0xFF425466) else Color(0xFF94A3B8), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            tint = if (isActive) accent else if (isDark) Color(0xFFD6E2ED) else Color(0xFF334E68),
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
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = actions.centerLabel,
                fontFamily = ChakraPetchFamily,
                fontSize = 9.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
                maxLines = 1
            )
            Text(
                text = actions.centerSubtitle,
                fontSize = 6.8.sp,
                lineHeight = 8.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isDark) Color(0xFFD6B588) else Color(0xFF475569),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CarbonMiniRow(label: String, value: String, valueColor: Color, isDark: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 8.sp, color = if (isDark) Color(0xFF94A8BA) else Color(0xFF64748B), maxLines = 1)
        Text(text = value, fontFamily = ChakraPetchFamily, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = valueColor, maxLines = 1)
    }
}

@Composable
private fun CarbonInteractiveRow(
    label: String,
    value: String,
    valueColor: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 1.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 8.sp, color = if (isDark) Color(0xFFB4C5D6) else Color(0xFF334155), maxLines = 1)
        Text(text = value, fontFamily = ChakraPetchFamily, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = valueColor, maxLines = 1)
    }
}
