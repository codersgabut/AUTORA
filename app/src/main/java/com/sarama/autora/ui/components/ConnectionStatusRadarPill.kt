package com.sarama.autora.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarama.autora.ui.theme.JetBrainsMonoFamily

enum class ConnectionVisualState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}

/**
 * Modern automotive connection status pill featuring:
 * - Animated radar ripple & sweep when connecting
 * - Calm breathing dot when disconnected (battery-friendly)
 * - Sonar heartbeat pulse + one-shot lock burst & haptic feedback on connect
 * - Morphing color, border, width, and text transition across states
 */
@Composable
fun ConnectionStatusRadarPill(
    state: ConnectionVisualState,
    label: String,
    connectedColor: Color,
    connectingColor: Color,
    disconnectedColor: Color,
    surfaceColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var previousState by remember { mutableStateOf<ConnectionVisualState?>(null) }
    val lockBurst = remember { Animatable(1f) }

    // One-shot burst glow + gentle haptic tick only when transitioning into CONNECTED
    LaunchedEffect(state) {
        val prev = previousState
        previousState = state
        if (prev != null && prev != ConnectionVisualState.CONNECTED && state == ConnectionVisualState.CONNECTED) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            lockBurst.snapTo(0f)
            lockBurst.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing)
            )
        }
    }

    val targetAccent = when (state) {
        ConnectionVisualState.CONNECTED -> connectedColor
        ConnectionVisualState.CONNECTING -> connectingColor
        ConnectionVisualState.DISCONNECTED -> disconnectedColor
    }
    val accent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "conn_pill_accent"
    )
    val borderAlpha = when (state) {
        ConnectionVisualState.CONNECTED -> 0.72f
        ConnectionVisualState.CONNECTING -> 0.80f
        ConnectionVisualState.DISCONNECTED -> 0.52f
    }
    val pillShape = RoundedCornerShape(999.dp)

    val infiniteTransition = rememberInfiniteTransition(label = "conn_radar_pill")
    val radarProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    ConnectionVisualState.CONNECTING -> 1100
                    ConnectionVisualState.CONNECTED -> 1900
                    ConnectionVisualState.DISCONNECTED -> 2600
                },
                easing = if (state == ConnectionVisualState.CONNECTING) LinearEasing else FastOutSlowInEasing
            ),
            repeatMode = if (state == ConnectionVisualState.DISCONNECTED) RepeatMode.Reverse else RepeatMode.Restart
        ),
        label = "conn_radar_progress"
    )
    val sweepAngleState = if (state == ConnectionVisualState.CONNECTING) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "conn_radar_sweep"
        )
    } else {
        null
    }
    val sweepAngle = sweepAngleState?.value ?: 0f

    val semanticText = when (state) {
        ConnectionVisualState.CONNECTED -> "Status koneksi: terhubung. Ketuk untuk menyegarkan."
        ConnectionVisualState.CONNECTING -> "Status koneksi: sedang menghubungkan. Ketuk untuk menyegarkan."
        ConnectionVisualState.DISCONNECTED -> "Status koneksi: terputus. Ketuk untuk menghubungkan ulang."
    }

    Box(
        modifier = modifier
            .clip(pillShape)
            .background(surfaceColor)
            .drawBehind {
                // Subtle scanning light sweep while connecting
                if (state == ConnectionVisualState.CONNECTING) {
                    val travelX = -size.width * 0.35f + radarProgress * (size.width * 1.7f)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                accent.copy(alpha = 0.22f),
                                Color.Transparent
                            ),
                            startX = travelX - size.width * 0.28f,
                            endX = travelX + size.width * 0.28f
                        )
                    )
                }
                // One-shot soft flash across pill right when connection locks in
                if (lockBurst.value < 1f) {
                    val flashAlpha = (1f - lockBurst.value) * 0.32f
                    drawRect(color = accent.copy(alpha = flashAlpha))
                }
            }
            .border(
                width = 1.dp,
                color = accent.copy(alpha = borderAlpha + ((1f - lockBurst.value) * 0.28f).coerceAtMost(0.28f)),
                shape = pillShape
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = semanticText }
            .animateContentSize(animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Radar core Canvas
            Canvas(modifier = Modifier.size(14.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension * 0.48f
                val strokeW = 1.3.dp.toPx()

                when (state) {
                    ConnectionVisualState.DISCONNECTED -> {
                        // Calm breathing core + subtle open arc indicating disconnected link
                        val coreAlpha = 0.45f + radarProgress * 0.45f
                        drawArc(
                            color = accent.copy(alpha = 0.32f),
                            startAngle = -55f,
                            sweepAngle = 110f,
                            useCenter = false,
                            topLeft = Offset(center.x - maxR, center.y - maxR),
                            size = Size(maxR * 2f, maxR * 2f),
                            style = Stroke(width = strokeW * 0.85f, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = accent.copy(alpha = 0.32f),
                            startAngle = 125f,
                            sweepAngle = 110f,
                            useCenter = false,
                            topLeft = Offset(center.x - maxR, center.y - maxR),
                            size = Size(maxR * 2f, maxR * 2f),
                            style = Stroke(width = strokeW * 0.85f, cap = StrokeCap.Round)
                        )
                        drawCircle(
                            color = accent.copy(alpha = coreAlpha),
                            radius = size.minDimension * 0.21f,
                            center = center
                        )
                    }

                    ConnectionVisualState.CONNECTING -> {
                        // Expanding radar ring + rotating sweep arc
                        val r1 = size.minDimension * (0.18f + radarProgress * 0.32f)
                        val a1 = ((1f - radarProgress) * 0.65f).coerceIn(0f, 0.65f)
                        drawCircle(
                            color = accent.copy(alpha = a1),
                            radius = r1,
                            center = center,
                            style = Stroke(width = strokeW)
                        )
                        drawArc(
                            color = accent.copy(alpha = 0.9f),
                            startAngle = sweepAngle,
                            sweepAngle = 115f,
                            useCenter = false,
                            topLeft = Offset(center.x - maxR, center.y - maxR),
                            size = Size(maxR * 2f, maxR * 2f),
                            style = Stroke(width = strokeW * 1.05f, cap = StrokeCap.Round)
                        )
                        drawCircle(
                            color = accent,
                            radius = size.minDimension * 0.17f,
                            center = center
                        )
                    }

                    ConnectionVisualState.CONNECTED -> {
                        // Smooth sonar heartbeat pulse
                        val sonarR = size.minDimension * (0.18f + radarProgress * 0.32f)
                        val sonarA = ((1f - radarProgress) * 0.52f).coerceIn(0f, 0.52f)
                        drawCircle(
                            color = accent.copy(alpha = sonarA),
                            radius = sonarR,
                            center = center,
                            style = Stroke(width = strokeW)
                        )
                        // One-shot lock burst ring
                        if (lockBurst.value < 1f) {
                            drawCircle(
                                color = accent.copy(alpha = (1f - lockBurst.value) * 0.85f),
                                radius = size.minDimension * (0.18f + lockBurst.value * 0.38f),
                                center = center,
                                style = Stroke(width = strokeW * 1.3f)
                            )
                        }
                        drawCircle(
                            color = accent,
                            radius = size.minDimension * 0.22f,
                            center = center
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = label,
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 3 })
                        .togetherWith(fadeOut(tween(160)) + slideOutVertically(tween(160)) { -it / 3 })
                },
                label = "conn_pill_label"
            ) { text ->
                Text(
                    text = text,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = null,
                tint = accent,
                modifier = Modifier
                    .size(11.dp)
                    .graphicsLayer {
                        rotationZ = if (state == ConnectionVisualState.CONNECTING) sweepAngle else 0f
                    }
            )
        }
    }
}

enum class HeroBadgeStyle {
    SECURITY_LOCKED,
    STANDBY,
    VALET_WARNING,
    ENGINE_RUNNING,
    ENGINE_OFF
}

/**
 * Animated automotive hero badge used for security mode and engine state.
 * - SECURITY_LOCKED: soft breathing shield dot + one-shot lock flash on engage
 * - STANDBY: calm minimal dot
 * - VALET_WARNING: gentle amber pulse reminder
 * - ENGINE_RUNNING: 3-bar rhythmic RPM/heartbeat waveform + one-shot start flash
 * - ENGINE_OFF: static calm line/dot (battery-friendly)
 */
@Composable
fun HeroStatusBadge(
    text: String,
    accent: Color,
    style: HeroBadgeStyle,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    var previousStyle by remember { mutableStateOf<HeroBadgeStyle?>(null) }
    val flashBurst = remember { Animatable(1f) }

    LaunchedEffect(style) {
        val prev = previousStyle
        previousStyle = style
        val becameLocked = prev != null && prev != HeroBadgeStyle.SECURITY_LOCKED && style == HeroBadgeStyle.SECURITY_LOCKED
        val becameRunning = prev != null && prev != HeroBadgeStyle.ENGINE_RUNNING && style == HeroBadgeStyle.ENGINE_RUNNING
        if (becameLocked || becameRunning) {
            flashBurst.snapTo(0f)
            flashBurst.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing)
            )
        }
    }

    val animatedAccent by animateColorAsState(
        targetValue = accent,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "hero_badge_accent"
    )
    val shouldAnimate = style != HeroBadgeStyle.ENGINE_OFF && style != HeroBadgeStyle.STANDBY
    val infiniteTransition = if (shouldAnimate) rememberInfiniteTransition(label = "hero_badge_loop") else null
    val wavePhase = if (infiniteTransition != null) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (style) {
                        HeroBadgeStyle.ENGINE_RUNNING -> 780
                        HeroBadgeStyle.VALET_WARNING -> 1250
                        else -> 2100
                    },
                    easing = if (style == HeroBadgeStyle.ENGINE_RUNNING) LinearEasing else FastOutSlowInEasing
                ),
                repeatMode = if (style == HeroBadgeStyle.ENGINE_RUNNING) RepeatMode.Restart else RepeatMode.Reverse
            ),
            label = "hero_badge_phase"
        )
    } else {
        null
    }

    val shape = RoundedCornerShape(999.dp)
    val surfaceColor = if (isDark) Color(0xCC09121B) else Color(0xE6FFFFFF)

    Box(
        modifier = modifier
            .clip(shape)
            .background(surfaceColor)
            .drawBehind {
                if (flashBurst.value < 1f) {
                    val alpha = (1f - flashBurst.value) * 0.30f
                    drawRect(color = animatedAccent.copy(alpha = alpha))
                }
            }
            .border(
                width = 1.dp,
                color = animatedAccent.copy(
                    alpha = (0.76f + (1f - flashBurst.value) * 0.24f).coerceAtMost(1f)
                ),
                shape = shape
            )
            .animateContentSize(animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Canvas(modifier = Modifier.size(width = 11.dp, height = 10.dp)) {
                val p = wavePhase?.value ?: 0f
                val cx = size.width / 2f
                val cy = size.height / 2f

                when (style) {
                    HeroBadgeStyle.ENGINE_RUNNING -> {
                        // 3-bar rhythmic RPM waveform
                        val barW = 2.dp.toPx()
                        val gap = 1.8.dp.toPx()
                        val totalW = barW * 3 + gap * 2
                        val startX = cx - totalW / 2f
                        val twoPi = (Math.PI * 2.0)
                        val heights = floatArrayOf(
                            0.38f + 0.56f * ((kotlin.math.sin(p * twoPi) + 1.0) / 2.0).toFloat(),
                            0.42f + 0.58f * ((kotlin.math.sin(p * twoPi + 2.1) + 1.0) / 2.0).toFloat(),
                            0.35f + 0.55f * ((kotlin.math.sin(p * twoPi + 4.2) + 1.0) / 2.0).toFloat()
                        )
                        for (i in 0..2) {
                            val h = size.height * heights[i]
                            val x = startX + i * (barW + gap)
                            drawRoundRect(
                                color = animatedAccent,
                                topLeft = Offset(x, cy - h / 2f),
                                size = Size(barW, h),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW / 2f, barW / 2f)
                            )
                        }
                    }

                    HeroBadgeStyle.ENGINE_OFF -> {
                        // Calm static flat line indicating engine off
                        val w = size.width * 0.78f
                        drawLine(
                            color = animatedAccent.copy(alpha = 0.85f),
                            start = Offset(cx - w / 2f, cy),
                            end = Offset(cx + w / 2f, cy),
                            strokeWidth = 1.8.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    HeroBadgeStyle.SECURITY_LOCKED -> {
                        // Soft breathing ring around solid shield core
                        val haloR = size.minDimension * (0.28f + p * 0.24f)
                        drawCircle(
                            color = animatedAccent.copy(alpha = (1f - p) * 0.45f),
                            radius = haloR,
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.1.dp.toPx())
                        )
                        drawCircle(
                            color = animatedAccent,
                            radius = size.minDimension * 0.24f,
                            center = Offset(cx, cy)
                        )
                    }

                    HeroBadgeStyle.VALET_WARNING -> {
                        // Noticeable amber pulsing dot reminder
                        val alpha = 0.40f + p * 0.60f
                        drawCircle(
                            color = animatedAccent.copy(alpha = alpha * 0.35f),
                            radius = size.minDimension * 0.46f,
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = animatedAccent.copy(alpha = alpha),
                            radius = size.minDimension * 0.25f,
                            center = Offset(cx, cy)
                        )
                    }

                    HeroBadgeStyle.STANDBY -> {
                        drawCircle(
                            color = animatedAccent.copy(alpha = 0.85f),
                            radius = size.minDimension * 0.22f,
                            center = Offset(cx, cy)
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = text,
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 3 })
                        .togetherWith(fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 3 })
                },
                label = "hero_badge_text"
            ) { label ->
                Text(
                    text = label,
                    fontFamily = com.sarama.autora.ui.theme.ChakraPetchFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = animatedAccent,
                    maxLines = 1
                )
            }
        }
    }
}
