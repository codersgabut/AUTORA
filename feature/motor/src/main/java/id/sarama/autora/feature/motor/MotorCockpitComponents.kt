package id.sarama.autora.feature.motor

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin


internal data class MotorCockpitBindings(
    val state: MotorCockpitState,
    val callbacks: MotorCockpitCallbacks
) {
    val ignitionOn: Boolean get() = state.ignitionOn
    val engineStarted: Boolean get() = state.engineStartedInCycle
    val lockAman: Boolean get() = state.lockModeAman
    val keylessOn: Boolean get() = state.keylessAutoStartOn
    val vibOn: Boolean get() = state.vibrationSensorOn
    val silentOn: Boolean get() = state.silenceModeOn
    val warmUpRunning: Boolean get() = state.warmUpRunning
    val warmUpRemainingSeconds: Int get() = state.warmUpRemainingSeconds
    val valetOn: Boolean get() = state.valetModeOn
    val remoteRfOn: Boolean get() = state.remoteRfOn
    val starterPressed: Boolean get() = state.isStarterPressed
    val onToggleAutoStart: () -> Unit get() = callbacks.onToggleKeyless
    val onToggleSilence: () -> Unit get() = callbacks.onToggleSilence
    val onToggleVibrationSensor: () -> Unit get() = callbacks.onToggleVibration
    val onOpenWarmUpSheet: () -> Unit get() = callbacks.onOpenWarmUp
    val onRequestPowerSave: () -> Unit get() = callbacks.onRequestPowerSave
    val onToggleValetMode: () -> Unit get() = callbacks.onToggleValetMode
    val onToggleRemoteRf: () -> Unit get() = callbacks.onToggleRemoteRf

    val centerLabel: String
        get() = "STARTER"

    val centerSubtitle: String
        get() = when {
            starterPressed -> "Sedang Starter"
            ignitionOn -> "Tekan & Tahan"
            else -> "Kontak Mati"
        }

    @get:DrawableRes
    val centerIconRes: Int
        get() = R.drawable.ic_motor_start
}

// ============================================================================
// CUSTOM AUTOMOTIVE SHAPES (CONCAVE CUTOUTS, WINGS, CHAMFERED HEX, ARCS)
// ============================================================================

internal enum class CutoutCorner { BOTTOM_END, BOTTOM_START, TOP_END, TOP_START }

internal fun quadrantCutoutShape(corner: CutoutCorner, cutoutFraction: Float = 0.30f): Shape =
    GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        val r = minOf(w, h) * 0.20f
        val cutX = w * cutoutFraction.coerceAtMost(0.32f)
        val cutY = h * 0.42f
        when (corner) {
            CutoutCorner.BOTTOM_END -> {
                moveTo(r, 0f)
                lineTo(w - r, 0f)
                quadraticTo(w, 0f, w, r)
                lineTo(w, h - cutY)
                cubicTo(w, h - cutY * 0.35f, w - cutX * 0.35f, h, w - cutX, h)
                lineTo(r, h)
                quadraticTo(0f, h, 0f, h - r)
                lineTo(0f, r)
                quadraticTo(0f, 0f, r, 0f)
            }
            CutoutCorner.BOTTOM_START -> {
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
            CutoutCorner.TOP_END -> {
                moveTo(r, 0f)
                lineTo(w - cutX, 0f)
                cubicTo(w - cutX * 0.35f, 0f, w, cutY * 0.35f, w, cutY)
                lineTo(w, h - r)
                quadraticTo(w, h, w - r, h)
                lineTo(r, h)
                quadraticTo(0f, h, 0f, h - r)
                lineTo(0f, r)
                quadraticTo(0f, 0f, r, 0f)
            }
            CutoutCorner.TOP_START -> {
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
        }
        close()
    }

internal fun curvedWingShape(isLeft: Boolean): Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val r = minOf(w, h) * 0.18f
    if (isLeft) {
        moveTo(r, h * 0.04f)
        lineTo(w - r * 0.45f, h * 0.12f)
        quadraticTo(w, h * 0.14f, w - w * 0.04f, h * 0.24f)
        quadraticTo(w * 0.88f, h * 0.50f, w - w * 0.04f, h * 0.76f)
        quadraticTo(w, h * 0.86f, w - r * 0.45f, h * 0.88f)
        lineTo(r, h * 0.96f)
        quadraticTo(0f, h * 0.96f, 0f, h - r)
        lineTo(0f, r)
        quadraticTo(0f, h * 0.04f, r, h * 0.04f)
    } else {
        moveTo(r * 0.45f, h * 0.12f)
        lineTo(w - r, h * 0.04f)
        quadraticTo(w, h * 0.04f, w, r)
        lineTo(w, h - r)
        quadraticTo(w, h * 0.96f, w - r, h * 0.96f)
        lineTo(r * 0.45f, h * 0.88f)
        quadraticTo(0f, h * 0.86f, w * 0.04f, h * 0.76f)
        quadraticTo(w * 0.12f, h * 0.50f, w * 0.04f, h * 0.24f)
        quadraticTo(0f, h * 0.14f, r * 0.45f, h * 0.12f)
    }
    close()
}

internal fun chamferedHexShape(chamferFraction: Float = 0.12f): Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val c = minOf(w * chamferFraction, h * 0.24f)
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

internal fun topArcPetalShape(isLeft: Boolean): Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val r = minOf(w, h) * 0.22f
    if (isLeft) {
        moveTo(r * 1.15f, h * 0.16f)
        quadraticTo(w * 0.50f, 0f, w - r, 0f)
        quadraticTo(w, 0f, w, r)
        lineTo(w, h * 0.72f)
        cubicTo(w, h * 0.88f, w * 0.78f, h, w * 0.58f, h)
        lineTo(r, h)
        quadraticTo(0f, h, 0f, h - r)
        lineTo(0f, h * 0.34f)
        quadraticTo(0f, h * 0.20f, r * 1.15f, h * 0.16f)
    } else {
        moveTo(r, 0f)
        quadraticTo(w * 0.50f, 0f, w - r * 1.15f, h * 0.16f)
        quadraticTo(w, h * 0.20f, w, h * 0.34f)
        lineTo(w, h - r)
        quadraticTo(w, h, w - r, h)
        lineTo(w * 0.42f, h)
        cubicTo(w * 0.22f, h, 0f, h * 0.88f, 0f, h * 0.72f)
        lineTo(0f, r)
        quadraticTo(0f, 0f, r, 0f)
    }
    close()
}

// ============================================================================
// SHARED METALLIC CENTER START DIAL (1-BUTTON 3-STAGE MOTOR FLOW)
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MetallicCenterStartDial(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette,
    dialSize: Dp = 140.dp,
    showTicks: Boolean = true,
    darkCenterOnLightMode: Boolean = false,
    sleekRingStyle: Boolean = false,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isDark = palette.isDark
    val useDarkFace = isDark || darkCenterOnLightMode
    val amberGlow = if (useDarkFace) Color(0xFFE67E22) else palette.neonAmber
    val cyanGlow = if (useDarkFace) Color(0xFF00D2FF) else palette.neonCyan

    val ringPrimary by animateColorAsState(
        targetValue = when {
            actions.starterPressed -> palette.neonGreen
            actions.ignitionOn -> amberGlow
            else -> cyanGlow
        },
        animationSpec = tween(160),
        label = "dial_ring_primary"
    )
    val ringSecondary by animateColorAsState(
        targetValue = when {
            actions.starterPressed -> amberGlow
            actions.ignitionOn -> cyanGlow
            else -> amberGlow.copy(alpha = 0.85f)
        },
        animationSpec = tween(160),
        label = "dial_ring_secondary"
    )
    val latestPressDown by rememberUpdatedState(actions.callbacks.onStarterPressDown)
    val latestRelease by rememberUpdatedState(actions.callbacks.onStarterRelease)
    DisposableEffect(Unit) {
        onDispose { latestRelease() }
    }

    Box(
        modifier = modifier
            .size(dialSize)
            .scale(if (actions.starterPressed) 0.94f else 1f)
            .shadow(
                elevation = if (!isDark) 0.dp else if (actions.starterPressed) 22.dp else 18.dp,
                shape = CircleShape,
                ambientColor = ringPrimary.copy(alpha = if (actions.starterPressed) 0.80f else 0.58f),
                spotColor = ringSecondary.copy(alpha = if (actions.starterPressed) 0.80f else 0.55f)
            )
            .clip(CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    latestPressDown()
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        latestRelease()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // 1. Outer ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringPrimary.copy(alpha = if (isDark) 0.36f else 0.22f),
                        ringSecondary.copy(alpha = if (isDark) 0.14f else 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )

            val bezelOuter = radius * 0.96f
            val bezelStroke = if (sleekRingStyle) radius * 0.08f else radius * 0.13f

            // 2. Outer bezel (sleek dark slate ring for Autora Quadrant, brushed chrome for other themes)
            if (sleekRingStyle) {
                drawCircle(
                    color = if (useDarkFace) Color(0xFF0A1622) else Color(0xFFE2E8F0),
                    radius = bezelOuter,
                    center = center
                )
                drawCircle(
                    brush = Brush.verticalGradient(
                        colors = if (useDarkFace) {
                            listOf(ringPrimary.copy(alpha = 0.50f), Color(0xFF1A2D40), ringSecondary.copy(alpha = 0.45f))
                        } else {
                            listOf(ringPrimary.copy(alpha = 0.45f), Color(0xFFCBD5E1), ringSecondary.copy(alpha = 0.38f))
                        }
                    ),
                    radius = bezelOuter - 1.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.4.dp.toPx())
                )
            } else {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = if (isDark) {
                            listOf(
                                Color(0xFF94A3B8), Color(0xFF334155), Color(0xFFE2E8F0),
                                Color(0xFF475569), Color(0xFFCBD5E1), Color(0xFF1E293B), Color(0xFF94A3B8)
                            )
                        } else {
                            listOf(
                                Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFFFFFFFF),
                                Color(0xFFCBD5E1), Color(0xFF64748B), Color(0xFFF8FAFC), Color(0xFFE2E8F0)
                            )
                        },
                        center = center
                    ),
                    radius = bezelOuter - bezelStroke / 2f,
                    center = center,
                    style = Stroke(width = bezelStroke)
                )
            }

            // 3. Radial instrument tick marks (like Mockup #2 & #7)
            if (showTicks && !sleekRingStyle) {
                val tickOuter = bezelOuter - bezelStroke * 0.15f
                val tickInner = bezelOuter - bezelStroke * 0.85f
                val tickCount = 36
                for (i in 0 until tickCount) {
                    val angleRad = (i * (360.0 / tickCount) - 90.0) * PI / 180.0
                    val isMajor = i % 3 == 0
                    val startR = if (isMajor) tickInner else (tickInner + tickOuter) * 0.52f
                    val p1 = Offset(
                        center.x + (cos(angleRad) * startR).toFloat(),
                        center.y + (sin(angleRad) * startR).toFloat()
                    )
                    val p2 = Offset(
                        center.x + (cos(angleRad) * tickOuter).toFloat(),
                        center.y + (sin(angleRad) * tickOuter).toFloat()
                    )
                    val tickColor = when {
                        i % 9 == 0 -> ringSecondary.copy(alpha = 0.9f)
                        isMajor -> ringPrimary.copy(alpha = 0.72f)
                        else -> Color(0xFF94A3B8).copy(alpha = 0.35f)
                    }
                    drawLine(
                        color = tickColor,
                        start = p1,
                        end = p2,
                        strokeWidth = if (isMajor) 1.2.dp.toPx() else 0.7.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // 4. Recessed inner face
            val innerR = bezelOuter - bezelStroke
            drawCircle(
                brush = Brush.radialGradient(
                    colors = if (useDarkFace) {
                        listOf(Color(0xFF102030), Color(0xFF0A1420), Color(0xFF060D15))
                    } else {
                        listOf(Color(0xFFFFFFFF), Color(0xFFF1F5F9), Color(0xFFE2E8F0))
                    },
                    center = Offset(center.x, center.y - innerR * 0.25f),
                    radius = innerR * 1.25f
                ),
                radius = innerR,
                center = center
            )

            // 5. Dual neon glowing inner arc (cyan primary + warm amber bottom arc)
            val arcR = if (sleekRingStyle) innerR * 0.92f else innerR * 0.88f
            val arcRect = Rect(
                left = center.x - arcR,
                top = center.y - arcR,
                right = center.x + arcR,
                bottom = center.y + arcR
            )
            // Soft outer neon halo stroke
            drawArc(
                color = ringPrimary.copy(alpha = if (sleekRingStyle) 0.38f else 0.30f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = arcRect.topLeft,
                size = Size(arcRect.width, arcRect.height),
                style = Stroke(width = if (sleekRingStyle) 6.dp.toPx() else 4.5.dp.toPx(), cap = StrokeCap.Round)
            )
            // Primary cyan/amber arc
            drawArc(
                color = ringPrimary,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = arcRect.topLeft,
                size = Size(arcRect.width, arcRect.height),
                style = Stroke(width = if (sleekRingStyle) 2.6.dp.toPx() else 2.2.dp.toPx(), cap = StrokeCap.Round)
            )
            // Counter amber/cyan arc at bottom
            drawArc(
                color = ringSecondary,
                startAngle = 52f,
                sweepAngle = 76f,
                useCenter = false,
                topLeft = arcRect.topLeft,
                size = Size(arcRect.width, arcRect.height),
                style = Stroke(width = if (sleekRingStyle) 2.2.dp.toPx() else 1.8.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Icon(
                painter = painterResource(id = actions.centerIconRes),
                contentDescription = actions.centerLabel,
                tint = when {
                    actions.starterPressed -> palette.neonGreen
                    actions.ignitionOn -> amberGlow
                    else -> cyanGlow
                },
                modifier = Modifier.size(if (dialSize >= 136.dp) 30.dp else 26.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = actions.centerLabel,
                fontFamily = ChakraPetchFamily,
                fontSize = if (dialSize >= 136.dp) 12.sp else 10.5.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (useDarkFace) Color(0xFFF8FAFC) else Color(0xFF0F172A),
                letterSpacing = 0.4.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = actions.centerSubtitle,
                fontSize = 8.5.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    actions.starterPressed -> palette.neonGreen
                    actions.ignitionOn -> if (useDarkFace) Color(0xFFFDE68A) else Color(0xFFB45309)
                    else -> if (useDarkFace) Color(0xFF94A3B8) else Color(0xFF475569)
                },
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ============================================================================
// SHARED REFERENCE CARDS (KEYLESS SWITCH BAR + COMPACT ACTION TILES)
// ============================================================================

@Composable
internal fun ReferencePanelTile(
    title: String,
    subtitle: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    palette: MotorCockpitPalette,
    shape: Shape = RoundedCornerShape(16.dp),
    onClick: () -> Unit,
    contentAlignment: Alignment = Alignment.Center,
    @Suppress("UNUSED_PARAMETER") contentPadding: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    val isDark = palette.isDark
    val isGlass = palette.isGlassMode
    val targetBgTop = when {
        isActive && isDark -> accent.copy(alpha = if (isGlass) 0.30f else 0.25f)
        isActive && !isDark -> accent.copy(alpha = if (isGlass) 0.24f else 0.16f)
        isDark -> if (isGlass) Color(0x800B1623) else Color(0xFF0E1B28)
        else -> if (isGlass) Color(0xA6FFFFFF) else Color(0xFFFFFFFF)
    }
    val targetBgBottom = when {
        isActive && isDark -> accent.copy(alpha = if (isGlass) 0.15f else 0.13f)
        isActive && !isDark -> accent.copy(alpha = if (isGlass) 0.12f else 0.07f)
        isDark -> if (isGlass) Color(0x78070F19) else Color(0xFF09131D)
        else -> if (isGlass) Color(0x94F1F6FC) else Color(0xFFF5F8FC)
    }
    val targetBorderColor = if (isActive) {
        accent.copy(alpha = if (isDark) 0.92f else 0.80f)
    } else if (isDark) {
        if (isGlass) Color.White.copy(alpha = 0.20f) else Color(0xFF22364A)
    } else {
        if (isGlass) Color(0xFF1E3A5F).copy(alpha = 0.20f) else Color(0xFFD7E2EE)
    }
    val targetIconTint = if (isActive) accent else if (isDark) accent.copy(alpha = 0.88f) else Color(0xFF1E3A5F)

    val bgTop by androidx.compose.animation.animateColorAsState(
        targetValue = targetBgTop,
        animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "motor_tile_bg_top"
    )
    val bgBottom by androidx.compose.animation.animateColorAsState(
        targetValue = targetBgBottom,
        animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "motor_tile_bg_bottom"
    )
    val borderColor by androidx.compose.animation.animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "motor_tile_border"
    )
    val iconTint by androidx.compose.animation.animateColorAsState(
        targetValue = targetIconTint,
        animationSpec = androidx.compose.animation.core.tween(220),
        label = "motor_tile_icon"
    )
    val borderWidth by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (isActive) 1.35.dp else 1.dp,
        animationSpec = androidx.compose.animation.core.tween(220),
        label = "motor_tile_border_w"
    )

    val popScale = remember { androidx.compose.animation.core.Animatable(1f) }
    val sheenProgress = remember { androidx.compose.animation.core.Animatable(1f) }
    var prevActive by remember { mutableStateOf<Boolean?>(null) }
    androidx.compose.runtime.LaunchedEffect(isActive) {
        val prev = prevActive
        prevActive = isActive
        if (prev != null && prev != isActive) {
            popScale.snapTo(0.93f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.52f, stiffness = 520f)
            )
            if (isActive) {
                sheenProgress.snapTo(0f)
                sheenProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = androidx.compose.animation.core.tween(480, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                )
            }
        }
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = popScale.value
                scaleY = popScale.value
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .drawBehind {
                if (sheenProgress.value < 1f) {
                    val x = -size.width * 0.4f + sheenProgress.value * (size.width * 1.8f)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, accent.copy(alpha = 0.30f), Color.Transparent),
                            startX = x - size.width * 0.35f,
                            endX = x + size.width * 0.35f
                        )
                    )
                }
            }
            .border(
                width = borderWidth,
                color = borderColor,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 4.dp),
        contentAlignment = contentAlignment
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                fontFamily = ChakraPetchFamily,
                fontSize = 10.sp,
                lineHeight = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                maxLines = if (title.contains('\n')) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isActive) accent else if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
internal fun CockpitSectionHeader(
    title: String,
    palette: MotorCockpitPalette,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        fontFamily = ChakraPetchFamily,
        fontSize = 9.5.sp,
        lineHeight = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp,
        color = if (palette.isDark) Color(0xFF7D9BB3) else Color(0xFF64748B),
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 1.dp)
    )
}

@Composable
internal fun MotorIgnitionSwitchBar(
    ignitionOn: Boolean,
    palette: MotorCockpitPalette,
    shape: Shape,
    onClick: () -> Unit,
    centeredPill: Boolean = true
) {
    val isDark = palette.isDark
    val isGlass = palette.isGlassMode
    val accent = palette.neonAmber
    val pillShape = if (centeredPill) RoundedCornerShape(999.dp) else shape
    val targetBgTop = when {
        ignitionOn && isDark -> accent.copy(alpha = if (isGlass) 0.30f else 0.25f)
        ignitionOn && !isDark -> accent.copy(alpha = if (isGlass) 0.24f else 0.16f)
        isDark -> if (isGlass) Color(0x800B1623) else Color(0xFF0E1B28)
        else -> if (isGlass) Color(0xA6FFFFFF) else Color(0xFFFFFFFF)
    }
    val targetBgBottom = when {
        ignitionOn && isDark -> accent.copy(alpha = if (isGlass) 0.15f else 0.12f)
        ignitionOn && !isDark -> accent.copy(alpha = if (isGlass) 0.12f else 0.07f)
        isDark -> if (isGlass) Color(0x78070F19) else Color(0xFF09131D)
        else -> if (isGlass) Color(0x94F1F6FC) else Color(0xFFF5F8FC)
    }
    val targetBorderColor = if (ignitionOn) {
        accent.copy(alpha = if (isDark) 0.92f else 0.80f)
    } else if (isDark) {
        if (isGlass) Color.White.copy(alpha = 0.20f) else Color(0xFF22364A)
    } else {
        if (isGlass) Color(0xFF1E3A5F).copy(alpha = 0.20f) else Color(0xFFD7E2EE)
    }
    val targetIconTint = if (ignitionOn) accent else if (isDark) accent.copy(alpha = 0.90f) else Color(0xFF1E3A5F)

    val bgTop by androidx.compose.animation.animateColorAsState(
        targetValue = targetBgTop,
        animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "ign_bar_bg_top"
    )
    val bgBottom by androidx.compose.animation.animateColorAsState(
        targetValue = targetBgBottom,
        animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "ign_bar_bg_bottom"
    )
    val borderColor by androidx.compose.animation.animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "ign_bar_border"
    )
    val iconTint by androidx.compose.animation.animateColorAsState(
        targetValue = targetIconTint,
        animationSpec = androidx.compose.animation.core.tween(220),
        label = "ign_bar_icon"
    )
    val borderWidth by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (ignitionOn) 1.35.dp else 1.dp,
        animationSpec = androidx.compose.animation.core.tween(220),
        label = "ign_bar_border_w"
    )

    val popScale = remember { androidx.compose.animation.core.Animatable(1f) }
    val sheenProgress = remember { androidx.compose.animation.core.Animatable(1f) }
    var prevOn by remember { mutableStateOf<Boolean?>(null) }
    androidx.compose.runtime.LaunchedEffect(ignitionOn) {
        val prev = prevOn
        prevOn = ignitionOn
        if (prev != null && prev != ignitionOn) {
            popScale.snapTo(0.95f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 500f)
            )
            if (ignitionOn) {
                sheenProgress.snapTo(0f)
                sheenProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = androidx.compose.animation.core.tween(480, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                )
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .then(
                    if (centeredPill) {
                        Modifier.widthIn(min = 186.dp, max = 236.dp)
                    } else {
                        Modifier.fillMaxWidth()
                    }
                )
                .heightIn(min = 38.dp)
                .graphicsLayer {
                    scaleX = popScale.value
                    scaleY = popScale.value
                }
                .clip(pillShape)
                .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
                .drawBehind {
                    if (sheenProgress.value < 1f) {
                        val x = -size.width * 0.4f + sheenProgress.value * (size.width * 1.8f)
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, accent.copy(alpha = 0.30f), Color.Transparent),
                                startX = x - size.width * 0.35f,
                                endX = x + size.width * 0.35f
                            )
                        )
                    }
                }
                .border(
                    width = borderWidth,
                    color = borderColor,
                    shape = pillShape
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_dial_contact),
                contentDescription = "Kontak",
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (ignitionOn) "KONTAK ON" else "KONTAK OFF",
                fontFamily = ChakraPetchFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                letterSpacing = 0.8.sp
            )
        }
    }
}

/**
 * Grid Aksi Harian Motor terstruktur dalam 2 kelompok jelas (0 duplikat dengan Dial Starter Tengah):
 * Saklar Atas: KONTAK ON / OFF (pill terpusat)
 * AKSI CEPAT: CARI MOTOR | BUKA JOK (atau HAZARD) | PANASKAN
 * KEAMANAN & SISTEM:
 *   Baris 1: SENSOR GETAR | MODE SENYAP | HEMAT DAYA
 *   Baris 2: REMOTE FISIK | AUTO-START | MODE BENGKEL
 */
@Composable
internal fun MotorDailyActionGrid3x3(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette,
    tileShape: Shape = RoundedCornerShape(14.dp)
) {
    val autoStartEditable = !actions.engineStarted
    val autoStartLit = actions.keylessOn && autoStartEditable
    val powerSaveAllowed = !actions.ignitionOn && !actions.engineStarted

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // Saklar Kunci Motor Khusus: KONTAK ON / OFF (pill terpusat di bawah Starter)
        MotorIgnitionSwitchBar(
            ignitionOn = actions.ignitionOn,
            palette = palette,
            shape = tileShape,
            onClick = { actions.callbacks.onToggleIgnition() },
            centeredPill = true
        )

        // Seksi 1: AKSI CEPAT (CARI MOTOR | BUKA JOK | PANASKAN)
        CockpitSectionHeader(title = "AKSI CEPAT", palette = palette)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ReferencePanelTile(
                title = "CARI MOTOR",
                subtitle = "",
                iconRes = R.drawable.ic_act_find_bike,
                accent = palette.neonCyan,
                isActive = false,
                palette = palette,
                shape = tileShape,
                onClick = { actions.callbacks.onFindMotor() },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
            )
            if (actions.state.hasSeatActuator) {
                ReferencePanelTile(
                    title = "BUKA JOK",
                    subtitle = "",
                    iconRes = R.drawable.ic_act_seat,
                    accent = palette.neonCyan,
                    isActive = false,
                    palette = palette,
                    shape = tileShape,
                    onClick = { actions.callbacks.onOpenSeat() },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 38.dp)
                )
            } else {
                ReferencePanelTile(
                    title = "HAZARD",
                    subtitle = "",
                    iconRes = R.drawable.ic_car_hazard,
                    accent = palette.neonAmber,
                    isActive = actions.state.hazardOn,
                    palette = palette,
                    shape = tileShape,
                    onClick = { actions.callbacks.onToggleHazard() },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 38.dp)
                )
            }
            ReferencePanelTile(
                title = if (actions.warmUpRunning) "PANAS ${actions.warmUpRemainingSeconds} dtk" else "PANASKAN",
                subtitle = "",
                iconRes = R.drawable.ic_quick_warmup,
                accent = palette.neonAmber,
                isActive = actions.warmUpRunning,
                palette = palette,
                shape = tileShape,
                onClick = actions.onOpenWarmUpSheet,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
            )
        }

        // Seksi 2: KEAMANAN & SISTEM (3x2 grid)
        CockpitSectionHeader(title = "KEAMANAN & SISTEM", palette = palette)
        // Baris 1: SENSOR GETAR | MODE SENYAP | HEMAT DAYA
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ReferencePanelTile(
                title = "SENSOR GETAR",
                subtitle = "",
                iconRes = R.drawable.ic_act_shock,
                accent = palette.neonAmber,
                isActive = actions.vibOn,
                palette = palette,
                shape = tileShape,
                onClick = actions.onToggleVibrationSensor,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
            )
            ReferencePanelTile(
                title = "MODE SENYAP",
                subtitle = "",
                iconRes = R.drawable.ic_act_silent,
                accent = palette.neonRed,
                isActive = actions.silentOn,
                palette = palette,
                shape = tileShape,
                onClick = actions.onToggleSilence,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
            )
            ReferencePanelTile(
                title = "HEMAT DAYA",
                subtitle = "",
                iconRes = R.drawable.ic_act_batt_saver,
                accent = palette.neonRed,
                isActive = false,
                palette = palette,
                shape = tileShape,
                onClick = actions.onRequestPowerSave,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
                    .alpha(if (powerSaveAllowed) 1f else 0.45f)
            )
        }

        // Baris 2: REMOTE FISIK | AUTO-START | MODE BENGKEL
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ReferencePanelTile(
                title = "REMOTE FISIK",
                subtitle = "",
                iconRes = R.drawable.ic_util_rf,
                accent = palette.neonAmber,
                isActive = actions.remoteRfOn,
                palette = palette,
                shape = tileShape,
                onClick = actions.onToggleRemoteRf,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
            )
            ReferencePanelTile(
                title = "AUTO-START",
                subtitle = "",
                iconRes = R.drawable.ic_act_autostart,
                accent = palette.neonCyan,
                isActive = autoStartLit,
                palette = palette,
                shape = tileShape,
                onClick = { if (autoStartEditable) actions.onToggleAutoStart() },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
                    .alpha(if (autoStartEditable) 1f else 0.45f)
            )
            ReferencePanelTile(
                title = "MODE BENGKEL",
                subtitle = "",
                iconRes = R.drawable.ic_util_workshop,
                accent = palette.neonGold,
                isActive = actions.valetOn,
                palette = palette,
                shape = tileShape,
                onClick = actions.onToggleValetMode,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
            )
        }
    }
}

// ============================================================================
// CYBER HALO (TEMA 1) REUSABLE COMPONENTS (DARK + LIGHT + GLASS MODE)
// ============================================================================

@Composable
internal fun CyberHaloArcPetalTile(
    title: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    isLeft: Boolean,
    palette: MotorCockpitPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = palette.isDark
    val isGlass = palette.isGlassMode
    val shape = topArcPetalShape(isLeft = isLeft)
    val targetBgTop = when {
        isActive && isDark -> accent.copy(alpha = if (isGlass) 0.34f else 0.28f)
        isActive && !isDark -> accent.copy(alpha = if (isGlass) 0.26f else 0.18f)
        isDark -> if (isGlass) Color(0x800B1623) else Color(0xFF0E1B28)
        else -> if (isGlass) Color(0xA6FFFFFF) else Color(0xFFFFFFFF)
    }
    val targetBgBottom = when {
        isActive && isDark -> accent.copy(alpha = if (isGlass) 0.16f else 0.12f)
        isActive && !isDark -> accent.copy(alpha = if (isGlass) 0.12f else 0.08f)
        isDark -> if (isGlass) Color(0x78070F19) else Color(0xFF09131D)
        else -> if (isGlass) Color(0x94F1F6FC) else Color(0xFFF5F8FC)
    }
    val targetBorderColor = if (isActive) {
        accent.copy(alpha = if (isDark) 0.95f else 0.85f)
    } else if (isDark) {
        if (isGlass) Color.White.copy(alpha = 0.20f) else Color(0xFF22364A)
    } else {
        if (isGlass) Color(0xFF1E3A5F).copy(alpha = 0.20f) else Color(0xFFD7E2EE)
    }
    val targetIconTint = if (isActive) accent else if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)

    val bgTop by animateColorAsState(
        targetValue = targetBgTop,
        animationSpec = tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "cyber_arc_bg_top"
    )
    val bgBottom by animateColorAsState(
        targetValue = targetBgBottom,
        animationSpec = tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "cyber_arc_bg_bottom"
    )
    val borderColor by animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "cyber_arc_border"
    )
    val iconTint by animateColorAsState(
        targetValue = targetIconTint,
        animationSpec = tween(220),
        label = "cyber_arc_icon"
    )
    val borderWidth by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (isActive) 1.5.dp else 1.dp,
        animationSpec = tween(220),
        label = "cyber_arc_border_w"
    )

    val popScale = remember { androidx.compose.animation.core.Animatable(1f) }
    val sheenProgress = remember { androidx.compose.animation.core.Animatable(1f) }
    var prevActive by remember { mutableStateOf<Boolean?>(null) }
    androidx.compose.runtime.LaunchedEffect(isActive) {
        val prev = prevActive
        prevActive = isActive
        if (prev != null && prev != isActive) {
            popScale.snapTo(0.94f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.52f, stiffness = 520f)
            )
            if (isActive) {
                sheenProgress.snapTo(0f)
                sheenProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(480, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                )
            }
        }
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = popScale.value
                scaleY = popScale.value
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .drawBehind {
                if (sheenProgress.value < 1f) {
                    val x = -size.width * 0.4f + sheenProgress.value * (size.width * 1.8f)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, accent.copy(alpha = 0.30f), Color.Transparent),
                            startX = x - size.width * 0.35f,
                            endX = x + size.width * 0.35f
                        )
                    )
                }
            }
            .border(width = borderWidth, color = borderColor, shape = shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = title,
                fontFamily = ChakraPetchFamily,
                fontSize = 9.5.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isActive) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent.copy(alpha = 0.22f))
                        .border(0.8.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "AKTIF",
                        fontFamily = ChakraPetchFamily,
                        fontSize = 8.sp,
                        lineHeight = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun CyberHaloKeylessToggleCard(
    isActive: Boolean,
    enabled: Boolean,
    palette: MotorCockpitPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = palette.isDark
    val isGlass = palette.isGlassMode
    val accent = palette.neonCyan
    val cardShape = RoundedCornerShape(14.dp)

    val bgTop by animateColorAsState(
        targetValue = when {
            isActive && isDark -> accent.copy(alpha = if (isGlass) 0.24f else 0.16f)
            isActive && !isDark -> accent.copy(alpha = if (isGlass) 0.18f else 0.12f)
            isDark -> if (isGlass) Color(0x800B1623) else Color(0xFF0E1B28)
            else -> if (isGlass) Color(0xA6FFFFFF) else Color(0xFFFFFFFF)
        },
        animationSpec = tween(240),
        label = "keyless_bg_top"
    )
    val bgBottom by animateColorAsState(
        targetValue = when {
            isActive && isDark -> Color(0xFF0A1622).copy(alpha = if (isGlass) 0.82f else 0.96f)
            isActive && !isDark -> accent.copy(alpha = if (isGlass) 0.08f else 0.05f)
            isDark -> if (isGlass) Color(0x78070F19) else Color(0xFF09131D)
            else -> if (isGlass) Color(0x94F1F6FC) else Color(0xFFF5F8FC)
        },
        animationSpec = tween(240),
        label = "keyless_bg_bottom"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isActive -> accent.copy(alpha = if (isDark) 0.85f else 0.72f)
            isDark -> if (isGlass) Color.White.copy(alpha = 0.20f) else Color(0xFF22364A)
            else -> if (isGlass) Color(0xFF1E3A5F).copy(alpha = 0.20f) else Color(0xFFD7E2EE)
        },
        animationSpec = tween(240),
        label = "keyless_border"
    )
    val trackColor by animateColorAsState(
        targetValue = if (isActive) {
            accent.copy(alpha = if (isDark) 0.88f else 0.92f)
        } else if (isDark) {
            Color(0xFF24374B)
        } else {
            Color(0xFFCBD5E1)
        },
        animationSpec = tween(200),
        label = "keyless_switch_track"
    )
    val thumbProgress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 560f),
        label = "keyless_switch_thumb"
    )

    val subtitleText = when {
        !enabled -> "Terkunci saat mesin hidup"
        isActive -> "AKTIF • Keyless Otomatis"
        else -> "Nonaktif • Keyless Otomatis"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(cardShape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .border(width = if (isActive) 1.25.dp else 1.dp, color = borderColor, shape = cardShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (isActive) accent.copy(alpha = if (isDark) 0.22f else 0.16f)
                    else if (isDark) Color(0xFF162738) else Color(0xFFE8EFF6)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_act_autostart),
                contentDescription = "AUTO-START",
                tint = if (isActive) accent else if (isDark) accent.copy(alpha = 0.78f) else Color(0xFF334E68),
                modifier = Modifier.size(18.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "AUTO-START",
                fontFamily = ChakraPetchFamily,
                fontSize = 10.5.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitleText,
                fontSize = 8.5.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Medium,
                color = if (isActive && enabled) accent else if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Sleek pill toggle switch
        Box(
            modifier = Modifier
                .size(width = 38.dp, height = 20.dp)
                .clip(CircleShape)
                .background(trackColor)
                .border(
                    width = 0.8.dp,
                    color = if (isActive) accent.copy(alpha = 0.95f) else if (isDark) Color(0xFF3E5972) else Color(0xFF94A3B8),
                    shape = CircleShape
                )
                .padding(2.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = thumbProgress * 18.dp.toPx()
                    }
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}

@Composable
internal fun CyberHaloHorizontalStatusTile(
    title: String,
    statusText: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    palette: MotorCockpitPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = palette.isDark
    val isGlass = palette.isGlassMode
    val shape = RoundedCornerShape(12.dp)

    val bgTop by animateColorAsState(
        targetValue = when {
            isActive && isDark -> accent.copy(alpha = if (isGlass) 0.28f else 0.22f)
            isActive && !isDark -> accent.copy(alpha = if (isGlass) 0.22f else 0.14f)
            isDark -> if (isGlass) Color(0x800B1623) else Color(0xFF0E1B28)
            else -> if (isGlass) Color(0xA6FFFFFF) else Color(0xFFFFFFFF)
        },
        animationSpec = tween(240),
        label = "cyber_status_bg_top"
    )
    val bgBottom by animateColorAsState(
        targetValue = when {
            isActive && isDark -> accent.copy(alpha = if (isGlass) 0.14f else 0.10f)
            isActive && !isDark -> accent.copy(alpha = if (isGlass) 0.10f else 0.06f)
            isDark -> if (isGlass) Color(0x78070F19) else Color(0xFF09131D)
            else -> if (isGlass) Color(0x94F1F6FC) else Color(0xFFF5F8FC)
        },
        animationSpec = tween(240),
        label = "cyber_status_bg_bottom"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) {
            accent.copy(alpha = if (isDark) 0.90f else 0.78f)
        } else if (isDark) {
            if (isGlass) Color.White.copy(alpha = 0.20f) else Color(0xFF22364A)
        } else {
            if (isGlass) Color(0xFF1E3A5F).copy(alpha = 0.20f) else Color(0xFFD7E2EE)
        },
        animationSpec = tween(240),
        label = "cyber_status_border"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isActive) accent else if (isDark) accent.copy(alpha = 0.80f) else Color(0xFF334E68),
        animationSpec = tween(220),
        label = "cyber_status_icon"
    )

    Row(
        modifier = modifier
            .height(38.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .border(width = if (isActive) 1.25.dp else 1.dp, color = borderColor, shape = shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (isActive) accent.copy(alpha = if (isDark) 0.22f else 0.16f)
                    else if (isDark) Color(0xFF152536) else Color(0xFFE8EFF6)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                fontFamily = ChakraPetchFamily,
                fontSize = 9.5.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = statusText,
                fontSize = 8.5.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Medium,
                color = if (isActive) accent else if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}


