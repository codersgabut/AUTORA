package id.sarama.autora.feature.motor

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.core.designsystem.R
import id.sarama.autora.ui.theme.ChakraPetchFamily
import id.sarama.autora.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.cos
import kotlin.math.sin

// ============================================================================
// TEMA 7 (SIGNATURE): SUPERBIKE TFT (Tachometer Arc + Motorsport Wing Controls)
// ============================================================================
@Composable
internal fun SuperbikeTftMotorCockpit(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette,
    onOpenSecuritySheet: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    val isDark = palette.isDark
    val isGlass = palette.isGlassMode
    val glassAlpha = if (isGlass) (if (isDark) 0.78f else 0.84f) else 1f
    val crimson = if (isDark) Color(0xFFF43F5E) else Color(0xFFBE123C)
    val cyan = palette.neonCyan
    val emerald = palette.neonGreen
    val amber = palette.neonAmber

    val latestEngineStarted by rememberUpdatedState(actions.engineStarted)
    val latestAman by rememberUpdatedState(actions.callbacks.onModeAman)
    var amanHolding by remember { mutableStateOf(false) }

    val activeRpmAccent by animateColorAsState(
        targetValue = when {
            actions.starterPressed -> emerald
            actions.engineStarted -> emerald
            actions.ignitionOn -> cyan
            actions.lockAman -> amber
            else -> crimson
        },
        animationSpec = tween(240),
        label = "sb_rpm_accent"
    )

    // Hanya animasikan tachometer saat mesin hidup atau sedang starter (hemat baterai saat parkir)
    val rpmJitter = if (actions.state.isOnline && (actions.engineStarted || actions.starterPressed)) {
        val inf = rememberInfiniteTransition(label = "superbike_rpm")
        val v by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
            label = "rpm_wave"
        )
        v
    } else {
        0f
    }

    val targetSegments = when {
        actions.starterPressed -> 18
        actions.engineStarted -> 9 + (rpmJitter * 3f).toInt()
        actions.ignitionOn -> 5
        else -> 0
    }
    val rpmLabel = when {
        actions.starterPressed -> "STARTER"
        actions.engineStarted -> "HIDUP"
        actions.ignitionOn -> "KONTAK ON"
        actions.lockAman -> "AMAN"
        else -> "SIAP"
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // 1. Curved TFT Tachometer Strip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (isGlass) {
                        if (isDark) Color(0x88080D16) else Color(0xAAFFFFFF)
                    } else {
                        if (isDark) Color(0xFF0C121D) else Color(0xFFEAF0F6)
                    }
                )
                .border(
                    width = 1.dp,
                    color = activeRpmAccent.copy(alpha = if (isDark) 0.42f else 0.34f),
                    shape = RoundedCornerShape(12.dp)
                )
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val totalSegs = 22
                val startX = 6.dp.toPx()
                val endX = size.width - 6.dp.toPx()
                val span = (endX - startX).coerceAtLeast(1f)
                val segW = (span / totalSegs) * 0.68f
                val baseY = size.height * 0.78f
                val archH = size.height * 0.34f
                for (i in 0 until totalSegs) {
                    val t = i.toFloat() / (totalSegs - 1).coerceAtLeast(1)
                    val x = startX + t * span
                    val curveY = baseY - sin(t * Math.PI).toFloat() * archH
                    val segColor = when {
                        i >= 17 -> if (i < targetSegments) crimson else crimson.copy(alpha = 0.24f)
                        i < targetSegments -> activeRpmAccent
                        else -> if (isDark) Color.White.copy(alpha = 0.13f) else Color(0xFF64748B).copy(alpha = 0.24f)
                    }
                    drawLine(
                        color = segColor,
                        start = Offset(x, curveY),
                        end = Offset(x + segW, curveY - 1.dp.toPx()),
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "SUPERBIKE TFT",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
                Text(
                    text = rpmLabel,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = activeRpmAccent,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
        }

        // 2. Top Motorsport Wing Buttons (MODE AMAN protected with ENGINE_OFF_HOLD_MS)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val amanActive = actions.lockAman || amanHolding
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 8.dp, bottomEnd = 18.dp, bottomStart = 8.dp))
                    .background(
                        Brush.horizontalGradient(
                            if (amanActive) {
                                listOf(amber.copy(alpha = if (isDark) 0.30f else 0.22f), amber.copy(alpha = if (isDark) 0.14f else 0.10f))
                            } else {
                                if (isDark) listOf(Color(0xFF141C2B).copy(alpha = glassAlpha), Color(0xFF0E1420).copy(alpha = glassAlpha))
                                else listOf(Color(0xFFFFFFFF).copy(alpha = glassAlpha), Color(0xFFEEF2F7).copy(alpha = glassAlpha))
                            }
                        )
                    )
                    .border(
                        width = if (amanActive) 1.6.dp else 1.dp,
                        color = if (amanActive) amber else (if (isDark) Color.White.copy(alpha = 0.16f) else Color(0xFFCBD5E1)),
                        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 8.dp, bottomEnd = 18.dp, bottomStart = 8.dp)
                    )
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            if (latestEngineStarted) {
                                amanHolding = true
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val releasedEarly = withTimeoutOrNull(ENGINE_OFF_HOLD_MS) {
                                    waitForUpOrCancellation()
                                    true
                                } != null
                                amanHolding = false
                                if (!releasedEarly) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    latestAman()
                                    waitForUpOrCancellation()
                                }
                            } else {
                                val up = waitForUpOrCancellation()
                                if (up != null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestAman()
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_motor_antitheft),
                        contentDescription = null,
                        tint = if (amanActive) amber else (if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155)),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (amanHolding) "TAHAN…" else "MODE AMAN",
                        fontFamily = ChakraPetchFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic,
                        color = if (amanActive) (if (isDark) Color(0xFFFEF3C7) else Color(0xFF78350F)) else (if (isDark) Color.White else Color(0xFF0F172A)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val normalActive = !actions.lockAman
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 18.dp, bottomEnd = 8.dp, bottomStart = 18.dp))
                    .background(
                        Brush.horizontalGradient(
                            if (normalActive) {
                                listOf(cyan.copy(alpha = if (isDark) 0.14f else 0.10f), cyan.copy(alpha = if (isDark) 0.30f else 0.22f))
                            } else {
                                if (isDark) listOf(Color(0xFF141C2B).copy(alpha = glassAlpha), Color(0xFF0E1420).copy(alpha = glassAlpha))
                                else listOf(Color(0xFFFFFFFF).copy(alpha = glassAlpha), Color(0xFFEEF2F7).copy(alpha = glassAlpha))
                            }
                        )
                    )
                    .border(
                        width = if (normalActive) 1.6.dp else 1.dp,
                        color = if (normalActive) cyan else (if (isDark) Color.White.copy(alpha = 0.16f) else Color(0xFFCBD5E1)),
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 18.dp, bottomEnd = 8.dp, bottomStart = 18.dp)
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.callbacks.onModeNormal()
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_motor_ignition),
                        contentDescription = null,
                        tint = if (normalActive) cyan else (if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155)),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "MODE NORMAL",
                        fontFamily = ChakraPetchFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic,
                        color = if (normalActive) (if (isDark) Color(0xFFE0F2FE) else Color(0xFF0C4A6E)) else (if (isDark) Color.White else Color(0xFF0F172A)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 3. Center Row: CARI MOTOR | Reactor Push-Start Dial | PANASKAN
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SuperbikeSideButton(
                title = "CARI MOTOR",
                iconRes = R.drawable.ic_act_find_bike,
                accent = cyan,
                isActive = false,
                isDark = isDark,
                isGlass = isGlass,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.callbacks.onFindMotor()
                },
                modifier = Modifier.weight(1f)
            )

            // Central Mechanical Push-Start Dial (automatically gets shockwave + tiered haptic)
            val dialAccent = when {
                actions.starterPressed || actions.engineStarted -> emerald
                actions.ignitionOn -> cyan
                else -> crimson
            }
            val dialTitle = when {
                actions.starterPressed -> "STARTER"
                actions.engineStarted -> "MESIN ON"
                actions.ignitionOn -> "KONTAK ON"
                else -> "KONTAK"
            }
            val dialSub = when {
                actions.starterPressed -> "MEMUTAR…"
                actions.engineStarted -> "TAHAN: MATI"
                actions.ignitionOn -> "TAHAN: STARTER"
                else -> "KETUK: ON"
            }
            Box(
                modifier = Modifier
                    .size(102.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            if (isDark) listOf(Color(0xFF172235), Color(0xFF090D16))
                            else listOf(Color(0xFFFFFFFF), Color(0xFFE2E8F0))
                        )
                    )
                    .border(2.2.dp, dialAccent.copy(alpha = 0.88f), CircleShape)
                    .then(rememberOneButtonDialModifier(actions, ringInsetRatio = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    val c = Offset(size.width / 2f, size.height / 2f)
                    for (deg in 0 until 360 step 15) {
                        val rad = Math.toRadians(deg.toDouble())
                        val major = deg % 45 == 0
                        val rIn = r * (if (major) 0.78f else 0.83f)
                        val rOut = r * 0.90f
                        drawLine(
                            color = dialAccent.copy(alpha = if (major) 0.65f else 0.28f),
                            start = Offset(c.x + (cos(rad) * rIn).toFloat(), c.y + (sin(rad) * rIn).toFloat()),
                            end = Offset(c.x + (cos(rad) * rOut).toFloat(), c.y + (sin(rad) * rOut).toFloat()),
                            strokeWidth = if (major) 1.6.dp.toPx() else 1.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    drawCircle(
                        color = dialAccent.copy(alpha = 0.22f),
                        radius = r * 0.66f,
                        center = c,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = dialTitle,
                        fontFamily = ChakraPetchFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic,
                        color = if (isDark) Color.White else Color(0xFF0F172A),
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = dialSub,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = dialAccent,
                        maxLines = 1
                    )
                }
            }

            SuperbikeSideButton(
                title = if (actions.warmUpRunning) formatMotorWarmUpLabel(actions.warmUpRemainingSeconds) else "PANASKAN",
                iconRes = R.drawable.ic_quick_warmup,
                accent = if (actions.warmUpRunning) emerald else crimson,
                isActive = actions.warmUpRunning,
                isDark = isDark,
                isGlass = isGlass,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.callbacks.onOpenWarmUp()
                },
                modifier = Modifier.weight(1f)
            )
        }

        // 4. Bottom Row: KEYLESS + Keamanan & Sistem
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val keylessEnabled = !actions.engineStarted
            val keylessLit = actions.keylessOn && keylessEnabled
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (keylessLit) crimson.copy(alpha = if (isDark) 0.24f else 0.16f)
                        else (if (isDark) Color(0xFF101724).copy(alpha = glassAlpha) else Color(0xFFF1F5F9).copy(alpha = glassAlpha))
                    )
                    .border(
                        width = if (keylessLit) 1.4.dp else 1.dp,
                        color = if (keylessLit) crimson else (if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFFCBD5E1)),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable(enabled = keylessEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.callbacks.onToggleKeyless()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (actions.keylessOn) "KEYLESS: ON" else "KEYLESS: OFF",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (keylessLit) (if (isDark) Color(0xFFFFE4E6) else crimson) else (if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)),
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isDark) Color(0xFF101724).copy(alpha = glassAlpha)
                        else Color(0xFFF1F5F9).copy(alpha = glassAlpha)
                    )
                    .border(
                        width = 1.dp,
                        color = if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFFCBD5E1),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenSecuritySheet()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "KEAMANAN & SISTEM",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) Color(0xFFE2E8F0) else Color(0xFF1E293B),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SuperbikeSideButton(
    title: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    isDark: Boolean,
    isGlass: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(82.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                when {
                    isActive -> accent.copy(alpha = if (isDark) 0.24f else 0.16f)
                    isGlass -> if (isDark) Color(0x880B1220) else Color(0xAAFFFFFF)
                    isDark -> Color(0xFF101827)
                    else -> Color(0xFFFFFFFF)
                }
            )
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) accent else (if (isDark) Color.White.copy(alpha = 0.15f) else Color(0xFFCBD5E1)),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = if (isActive) accent else (if (isDark) Color(0xFFE2E8F0) else Color(0xFF334155)),
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = title,
                fontFamily = ChakraPetchFamily,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic,
                textAlign = TextAlign.Center,
                color = if (isActive) (if (isDark) Color.White else accent) else (if (isDark) Color(0xFFE2E8F0) else Color(0xFF0F172A)),
                maxLines = 2,
                lineHeight = 12.sp
            )
        }
    }
}
