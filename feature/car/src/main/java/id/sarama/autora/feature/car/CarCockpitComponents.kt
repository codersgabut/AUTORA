package id.sarama.autora.feature.car

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ============================================================================
// SHARED REFERENCE SHAPES (FAITHFUL TO ALL 6 USER CAR COCKPIT DESIGNS)
// ============================================================================

internal enum class CarDialStyle {
    LUXURY_CHRONO_GOLD,   // Tema 1: Brushed champagne gold double-bezel watch dial
    RADIAL_SPLIT_TICKS,   // Tema 3: Cyan left + Amber right multi-tick radial dial
    CARBON_TACH_CRIMSON,  // Legacy unused / retained for compatibility
    CHROME_ICE_RING,      // Tema 4: Brushed chrome bezel + ice-blue ticks & arcs
    CYAN_QUAD_GLOW,       // Tema 5: Luminous cyan ticks + dual bottom crescent glow
    ARMOR_GEAR_RING       // Tema 2 & 6: Heavy notched metallic gear bezel + glowing halo ring
}

internal enum class CarQuadCorner { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

/** Tema 1 & 4: Rectangular card with smooth concave arc facing the central dial. */
internal fun carConcaveSideShape(isLeft: Boolean, notchFraction: Float = 0.22f): Shape =
    GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        val r = minOf(w, h) * 0.20f
        val notch = w * notchFraction.coerceIn(0.08f, 0.30f)
        if (isLeft) {
            moveTo(r, 0f)
            lineTo(w - r * 0.3f, 0f)
            quadraticTo(w, 0f, w - notch * 0.25f, h * 0.14f)
            quadraticTo(w - notch, h * 0.50f, w - notch * 0.25f, h * 0.86f)
            quadraticTo(w, h, w - r * 0.3f, h)
            lineTo(r, h)
            quadraticTo(0f, h, 0f, h - r)
            lineTo(0f, r)
            quadraticTo(0f, 0f, r, 0f)
        } else {
            moveTo(r * 0.3f, 0f)
            lineTo(w - r, 0f)
            quadraticTo(w, 0f, w, r)
            lineTo(w, h - r)
            quadraticTo(w, h, w - r, h)
            lineTo(r * 0.3f, h)
            quadraticTo(0f, h, notch * 0.25f, h * 0.86f)
            quadraticTo(notch, h * 0.50f, notch * 0.25f, h * 0.14f)
            quadraticTo(0f, 0f, r * 0.3f, 0f)
        }
        close()
    }

/** Tema 4: Inner-curved split pill bar wrapping beneath the central dial. */
internal fun carSplitCurvedBarShape(isLeft: Boolean): Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val r = h * 0.34f
    if (isLeft) {
        moveTo(r, 0f)
        lineTo(w - h * 0.95f, 0f)
        quadraticTo(w - h * 0.18f, 0f, w, h * 0.56f)
        quadraticTo(w, h, w - r * 0.5f, h)
        lineTo(r, h)
        quadraticTo(0f, h, 0f, h - r)
        lineTo(0f, r)
        quadraticTo(0f, 0f, r, 0f)
    } else {
        moveTo(h * 0.95f, 0f)
        lineTo(w - r, 0f)
        quadraticTo(w, 0f, w, r)
        lineTo(w, h - r)
        quadraticTo(w, h, w - r, h)
        lineTo(r * 0.5f, h)
        quadraticTo(0f, h, 0f, h * 0.56f)
        quadraticTo(h * 0.18f, 0f, h * 0.95f, 0f)
    }
    close()
}

/** Tema 5: Rounded quadrant hugging a circular dial at one inner corner. */
internal fun carQuadrantHugShape(corner: CarQuadCorner): Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val r = minOf(w, h) * 0.24f
    val cutX = w * 0.24f
    val cutY = h * 0.44f
    when (corner) {
        CarQuadCorner.TOP_LEFT -> {
            moveTo(r, 0f)
            lineTo(w - r * 0.6f, 0f)
            quadraticTo(w, 0f, w, r * 0.6f)
            quadraticTo(w - cutX * 0.12f, h - cutY * 0.55f, w - cutX, h)
            lineTo(r, h)
            quadraticTo(0f, h, 0f, h - r)
            lineTo(0f, r)
            quadraticTo(0f, 0f, r, 0f)
        }
        CarQuadCorner.TOP_RIGHT -> {
            moveTo(r * 0.6f, 0f)
            lineTo(w - r, 0f)
            quadraticTo(w, 0f, w, r)
            lineTo(w, h - r)
            quadraticTo(w, h, w - r, h)
            lineTo(cutX, h)
            quadraticTo(cutX * 0.12f, h - cutY * 0.55f, 0f, r * 0.6f)
            quadraticTo(0f, 0f, r * 0.6f, 0f)
        }
        CarQuadCorner.BOTTOM_LEFT -> {
            moveTo(r, 0f)
            lineTo(w - cutX, 0f)
            quadraticTo(w - cutX * 0.12f, cutY * 0.55f, w, h - r * 0.6f)
            quadraticTo(w, h, w - r * 0.6f, h)
            lineTo(r, h)
            quadraticTo(0f, h, 0f, h - r)
            lineTo(0f, r)
            quadraticTo(0f, 0f, r, 0f)
        }
        CarQuadCorner.BOTTOM_RIGHT -> {
            moveTo(cutX, 0f)
            lineTo(w - r, 0f)
            quadraticTo(w, 0f, w, r)
            lineTo(w, h - r)
            quadraticTo(w, h, w - r, h)
            lineTo(r * 0.6f, h)
            quadraticTo(0f, h, 0f, h - r * 0.6f)
            quadraticTo(cutX * 0.12f, cutY * 0.55f, cutX, 0f)
        }
    }
    close()
}

/** Tema 5: Crisp octagonal chamfered EV button shape. */
internal fun carOctagonShape(chamferDp: Float = 0.16f): Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val c = minOf(w * chamferDp, h * 0.28f)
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

internal fun DrawScope.drawCarCarbonWeave(path: Path, isDark: Boolean, tint: Color = Color(0xFF1A1E24)) {
    clipPath(path) {
        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                colors = if (isDark) {
                    listOf(lerp(tint, Color.White, 0.06f), lerp(tint, Color.Black, 0.35f))
                } else {
                    listOf(Color(0xFFE0E5EC), Color(0xFFCFD7E2))
                }
            )
        )
        val step = 6.dp.toPx()
        val stripe = if (isDark) Color.White.copy(alpha = 0.065f) else Color.White.copy(alpha = 0.45f)
        var x = -size.height
        while (x < size.width + size.height) {
            drawLine(
                color = stripe,
                start = Offset(x, 0f),
                end = Offset(x + size.height * 0.62f, size.height),
                strokeWidth = 2.dp.toPx()
            )
            x += step
        }
    }
}

/** Tema 2 & 6: 4 corner phillips rivet dots for rugged riveted armor plates. */
internal fun DrawScope.drawCornerRivets(
    isDark: Boolean,
    insetDp: Float = 5.5f,
    rivetTint: Color? = null
) {
    val inset = insetDp.dp.toPx()
    val r = 2.05.dp.toPx()
    val baseFill = if (isDark) Color(0xFF4C5552) else Color(0xFF94A39D)
    val rivetFill = if (rivetTint != null) lerp(baseFill, rivetTint, if (isDark) 0.55f else 0.42f) else baseFill
    val rivetSlot = if (isDark) Color(0xFF151716) else Color(0xFF4A4E4C)
    val rivetHighlight = if (isDark) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.72f)
    val pts = listOf(
        Offset(inset, inset),
        Offset(size.width - inset, inset),
        Offset(inset, size.height - inset),
        Offset(size.width - inset, size.height - inset)
    )
    pts.forEach { p ->
        drawCircle(color = rivetSlot.copy(alpha = 0.65f), radius = r + 0.6.dp.toPx(), center = Offset(p.x, p.y + 0.5.dp.toPx()))
        drawCircle(color = rivetFill, radius = r, center = p)
        drawCircle(color = rivetHighlight, radius = r, center = p, style = Stroke(width = 0.55.dp.toPx()))
        drawLine(
            color = rivetSlot,
            start = Offset(p.x - r * 0.62f, p.y - r * 0.62f),
            end = Offset(p.x + r * 0.62f, p.y + r * 0.62f),
            strokeWidth = 0.75.dp.toPx()
        )
    }
}

internal fun formatCarWarmUpLabel(remainingSeconds: Int): String {
    val safe = remainingSeconds.coerceAtLeast(0)
    return String.format(Locale.US, "AKTIF %d:%02d", safe / 60, safe % 60)
}

// ============================================================================
// COMPACT LIVE TELEMETRY STRIP (ALERT-FIRST SO IT STAYS CLEAN & 1-SCREEN)
// ============================================================================

private data class CarStatusBadge(
    val label: String,
    val color: Color,
    val alert: Boolean = false
)

@Composable
internal fun CarTelemetryStatusStrip(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    modifier: Modifier = Modifier
) {
    val alerts = buildList {
        if (state.ignTamperActive) add(CarStatusBadge("KONTAK PAKSA!", palette.neonRed, alert = true))
        if (state.hijackStage > 0) add(CarStatusBadge("BEGAL T${state.hijackStage}", palette.neonRed, alert = true))
        if (state.immoCutActive) add(CarStatusBadge("IMMO AKTIF", palette.neonAmber, alert = true))
        if (state.rollingBatteryLow) add(CarStatusBadge("BATERAI REMOTE", palette.neonAmber, alert = true))
        if (state.battLow) add(CarStatusBadge("AKI LEMAH", palette.neonRed, alert = true))
        else if (state.battHigh) add(CarStatusBadge("OVERCHARGE", palette.neonAmber, alert = true))
        if (state.handbrakeOn) add(CarStatusBadge("REM TANGAN", palette.neonGreen))
        state.crankMinVolts?.takeIf { it > 0f && it < 10.5f }?.let { minV ->
            add(CarStatusBadge(String.format(Locale.US, "DROP %.1fV", minV), palette.neonAmber))
        }
    }.take(3)

    if (alerts.isEmpty()) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(20.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        alerts.forEach { badge ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(badge.color.copy(alpha = if (palette.isDark) 0.22f else 0.16f))
                    .border(
                        width = 0.8.dp,
                        color = badge.color.copy(alpha = if (badge.alert) 0.78f else 0.42f),
                        shape = RoundedCornerShape(99.dp)
                    )
                    .padding(horizontal = 7.dp, vertical = 1.5.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(badge.color)
                    )
                    Text(
                        text = badge.label,
                        fontFamily = ChakraPetchFamily,
                        fontSize = 8.sp,
                        lineHeight = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (palette.isDark) lerp(badge.color, Color.White, 0.35f) else lerp(badge.color, Color(0xFF0F172A), 0.30f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// ============================================================================
// SHARED MULTI-STYLE STARTER DIAL WITH OEM HOLD RING
// ============================================================================

private const val CAR_ENGINE_HOLD_MS = 1000L

@Composable
internal fun CarReferenceStarterDial(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks,
    dialStyle: CarDialStyle,
    primaryAccent: Color,
    secondaryAccent: Color,
    dialSize: Dp = 122.dp,
    bezelTint: Color? = null,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isDark = palette.isDark

    // Sama seperti Tombol 4 remote: tahan untuk menghidupkan dari kontak mati, tahan lagi untuk mematikan.
    // Kontak sudah ON tetapi mesin mati: tekan & tahan memutar dinamo selama ditahan.
    val engineOn = state.ignitionOn && state.engineStartedInCycle
    var isPointerDown by remember { mutableStateOf(false) }
    var isHoldingEngine by remember { mutableStateOf(false) }
    val isCranking = state.isStarterPressed || isPointerDown
    val isRingActive = isCranking || isHoldingEngine

    val dialScale by animateFloatAsState(
        targetValue = if (isRingActive) 0.935f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "car_dial_scale"
    )
    val holdProgress = remember { Animatable(0f) }
    val shockwave = remember { Animatable(0f) }
    var shockwaveTrigger by remember { mutableStateOf(0) }
    val holdRingAlpha by animateFloatAsState(
        targetValue = if (isRingActive) 1f else 0f,
        animationSpec = tween(durationMillis = if (isRingActive) 90 else 180),
        label = "car_hold_ring_alpha"
    )
    LaunchedEffect(shockwaveTrigger) {
        if (shockwaveTrigger > 0) {
            shockwave.snapTo(0.01f)
            shockwave.animateTo(1f, tween(durationMillis = 560, easing = FastOutSlowInEasing))
            shockwave.snapTo(0f)
        }
    }
    LaunchedEffect(isRingActive, isHoldingEngine) {
        if (isRingActive) {
            holdProgress.snapTo(0.06f)
            holdProgress.animateTo(
                1f,
                tween(durationMillis = if (isHoldingEngine) CAR_ENGINE_HOLD_MS.toInt() else 2400, easing = LinearEasing)
            )
        } else {
            holdProgress.snapTo(0f)
        }
    }

    val activeColor by animateColorAsState(
        targetValue = when {
            isRingActive -> palette.neonGreen
            state.ignitionOn -> secondaryAccent
            else -> primaryAccent
        },
        animationSpec = tween(160),
        label = "car_dial_active"
    )

    val latestPressDown by rememberUpdatedState(callbacks.onStarterPressDown)
    val latestRelease by rememberUpdatedState(callbacks.onStarterRelease)
    val latestHoldAction by rememberUpdatedState(
        when {
            engineOn -> callbacks.onStopEngine
            !state.ignitionOn -> callbacks.onStartEngine
            else -> null
        }
    )
    DisposableEffect(Unit) {
        onDispose {
            isPointerDown = false
            isHoldingEngine = false
            latestRelease()
        }
    }

    val title = if (state.ignitionOn && !engineOn) "STARTER" else "MESIN"
    val subtitle = when {
        isCranking -> "MEMUTAR..."
        engineOn -> "TAHAN: MATI"
        state.ignitionOn -> "TEKAN & TAHAN"
        else -> "TAHAN: NYALA"
    }

    Box(
        modifier = modifier
            .size(dialSize)
            .graphicsLayer {
                scaleX = dialScale
                scaleY = dialScale
            }
            .shadow(
                elevation = if (!isDark) 0.dp else if (isCranking) 22.dp else 16.dp,
                shape = CircleShape,
                ambientColor = activeColor.copy(alpha = if (isCranking) 0.85f else 0.55f),
                spotColor = secondaryAccent.copy(alpha = if (isCranking) 0.80f else 0.45f)
            )
            .clip(CircleShape)
            .drawWithContent {
                drawContent()
                val sw = shockwave.value
                if (sw in 0.01f..0.99f) {
                    val baseR = (size.minDimension / 2f) * 0.94f
                    val swR = baseR * (0.94f + sw * 0.42f)
                    drawCircle(
                        color = activeColor.copy(alpha = (1f - sw) * 0.72f),
                        radius = swR,
                        center = Offset(size.width / 2f, size.height / 2f),
                        style = Stroke(width = (3.4.dp.toPx() * (1f - sw * 0.55f)).coerceAtLeast(1f))
                    )
                }
                if (holdRingAlpha > 0.01f) {
                    val radius = (size.minDimension / 2f) * 0.94f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val topLeft = Offset(center.x - radius, center.y - radius)
                    val arcSize = Size(radius * 2f, radius * 2f)
                    val sweep = (holdProgress.value.coerceIn(0f, 1f) * 360f).coerceAtLeast(12f)
                    val strokeW = 3.2.dp.toPx()
                    drawCircle(
                        color = palette.neonGreen.copy(alpha = 0.18f * holdRingAlpha),
                        radius = radius,
                        center = center,
                        style = Stroke(width = strokeW)
                    )
                    drawArc(
                        color = palette.neonGreen.copy(alpha = 0.30f * holdRingAlpha),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW * 2f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = palette.neonGreen.copy(alpha = 0.96f * holdRingAlpha),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    // Metallic sweep shimmer sliding along active arc edge
                    drawArc(
                        color = Color.White.copy(alpha = 0.52f * holdRingAlpha),
                        startAngle = (-90f + sweep - 48f),
                        sweepAngle = 48f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW * 0.85f, cap = StrokeCap.Round)
                    )
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val holdAction = latestHoldAction
                    if (holdAction == null) {
                        isPointerDown = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        shockwaveTrigger++
                        latestPressDown()
                        try {
                            waitForUpOrCancellation()
                        } finally {
                            isPointerDown = false
                            latestRelease()
                        }
                    } else {
                        isHoldingEngine = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        try {
                            val releasedEarly = withTimeoutOrNull(CAR_ENGINE_HOLD_MS) {
                                waitForUpOrCancellation()
                                true
                            } != null
                            isHoldingEngine = false
                            if (!releasedEarly) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                shockwaveTrigger++
                                holdAction()
                                waitForUpOrCancellation()
                            }
                        } finally {
                            isHoldingEngine = false
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeColor.copy(alpha = if (isDark) 0.34f else 0.22f),
                        secondaryAccent.copy(alpha = if (isDark) 0.10f else 0.06f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )

            val outerR = radius * 0.94f
            when (dialStyle) {
                CarDialStyle.LUXURY_CHRONO_GOLD -> {
                    // Tema 1: Brushed champagne gold double-bezel watch dial + fine cardinal batons
                    val goldBright = if (isDark) Color(0xFFF6E2B3) else Color(0xFFB38234)
                    val goldMid = primaryAccent
                    val goldDeep = if (isDark) Color(0xFF8C6931) else Color(0xFF6B4716)
                    val dialFaceR = radius * 0.80f

                    // Outer razor-thin champagne gold bezel ring
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(goldBright, goldDeep, goldMid, goldDeep, goldBright),
                            center = center
                        ),
                        radius = radius * 0.96f,
                        center = center,
                        style = Stroke(width = 2.6.dp.toPx())
                    )
                    // Subtle inner hairline gap + recessed dark ring
                    drawCircle(
                        color = goldMid.copy(alpha = if (isDark) 0.28f else 0.34f),
                        radius = radius * 0.885f,
                        center = center,
                        style = Stroke(width = 0.8.dp.toPx())
                    )
                    // Fine 60-minute luxury watch indices with longer cardinal batons
                    val tickOuter = radius * 0.875f
                    for (i in 0 until 60) {
                        val deg = i * 6.0 - 90.0
                        val rad = deg * PI / 180.0
                        val isCardinal = i % 15 == 0
                        val isHour = i % 5 == 0
                        val len = when {
                            isCardinal -> 5.8.dp.toPx()
                            isHour -> 3.8.dp.toPx()
                            else -> 2.0.dp.toPx()
                        }
                        val col = when {
                            isCranking -> palette.neonGreen
                            isCardinal -> goldBright
                            isHour -> goldMid
                            else -> goldMid.copy(alpha = 0.42f)
                        }
                        drawLine(
                            color = col,
                            start = Offset(
                                center.x + (cos(rad) * (tickOuter - len)).toFloat(),
                                center.y + (sin(rad) * (tickOuter - len)).toFloat()
                            ),
                            end = Offset(
                                center.x + (cos(rad) * tickOuter).toFloat(),
                                center.y + (sin(rad) * tickOuter).toFloat()
                            ),
                            strokeWidth = if (isCardinal) 1.8.dp.toPx() else if (isHour) 1.2.dp.toPx() else 0.7.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    // Obsidian sunburst disc (dark) / pearl-alabaster dial (light)
                    drawCircle(
                        brush = Brush.radialGradient(
                            if (isDark) listOf(Color(0xFF231F19), Color(0xFF100F0E), Color(0xFF09090B))
                            else listOf(Color(0xFFFFFDF9), Color(0xFFF3ECE0)),
                            center = Offset(center.x, center.y - dialFaceR * 0.25f),
                            radius = dialFaceR * 1.28f
                        ),
                        radius = dialFaceR * 0.90f,
                        center = center
                    )
                    // Fine engraved inner ring
                    drawCircle(
                        color = activeColor.copy(alpha = if (isDark) 0.56f else 0.48f),
                        radius = dialFaceR * 0.89f,
                        center = center,
                        style = Stroke(width = 1.1.dp.toPx())
                    )
                    // Dual subtle brushed champagne arcs highlighting 10-2 & 4-8 o'clock
                    val arcR = radius * 0.925f
                    val arcRect = Rect(center.x - arcR, center.y - arcR, center.x + arcR, center.y + arcR)
                    drawArc(
                        color = activeColor.copy(alpha = if (isDark) 0.88f else 0.78f),
                        startAngle = -140f,
                        sweepAngle = 100f,
                        useCenter = false,
                        topLeft = arcRect.topLeft,
                        size = Size(arcRect.width, arcRect.height),
                        style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = secondaryAccent.copy(alpha = if (isDark) 0.65f else 0.58f),
                        startAngle = 40f,
                        sweepAngle = 100f,
                        useCenter = false,
                        topLeft = arcRect.topLeft,
                        size = Size(arcRect.width, arcRect.height),
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                CarDialStyle.RADIAL_SPLIT_TICKS -> {
                    // Tema 1: Split Cyan (left) + Amber (right) multi-tick radial ring
                    val tickOuter = radius * 0.99f
                    val tickInner = radius * 0.89f
                    for (i in 0 until 60) {
                        val deg = i * 6.0 - 90.0
                        val rad = deg * PI / 180.0
                        val isMajor = i % 5 == 0
                        val isRight = deg in -75.0..105.0
                        val col = if (isRight) secondaryAccent else primaryAccent
                        val rIn = if (isMajor) tickInner - 2.dp.toPx() else tickInner
                        drawLine(
                            color = col.copy(alpha = if (isMajor) 0.92f else 0.45f),
                            start = Offset(center.x + (cos(rad) * rIn).toFloat(), center.y + (sin(rad) * rIn).toFloat()),
                            end = Offset(center.x + (cos(rad) * tickOuter).toFloat(), center.y + (sin(rad) * tickOuter).toFloat()),
                            strokeWidth = if (isMajor) 1.5.dp.toPx() else 0.85.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    val faceR = radius * 0.78f
                    drawCircle(
                        brush = Brush.radialGradient(
                            if (isDark) listOf(Color(0xFF10303F), Color(0xFF071620)) else listOf(Color(0xFFFFFFFF), Color(0xFFE6F3F8)),
                            center = Offset(center.x, center.y - faceR * 0.2f),
                            radius = faceR * 1.2f
                        ),
                        radius = faceR,
                        center = center
                    )
                    val arcR = faceR * 1.04f
                    val arcRect = Rect(center.x - arcR, center.y - arcR, center.x + arcR, center.y + arcR)
                    drawArc(primaryAccent, 105f, 165f, false, arcRect.topLeft, Size(arcRect.width, arcRect.height), style = Stroke(3.2.dp.toPx(), cap = StrokeCap.Round))
                    drawArc(secondaryAccent, -75f, 165f, false, arcRect.topLeft, Size(arcRect.width, arcRect.height), style = Stroke(3.2.dp.toPx(), cap = StrokeCap.Round))
                }

                CarDialStyle.CARBON_TACH_CRIMSON -> {
                    // Tema 2 & 3: Metallic bezel + carbon face + red tach ticks
                    val bezelW = radius * 0.11f
                    drawCircle(
                        brush = Brush.sweepGradient(
                            if (isDark) listOf(Color(0xFF6B7280), Color(0xFF1F2937), Color(0xFF9CA3AF), Color(0xFF111827), Color(0xFF6B7280))
                            else listOf(Color(0xFFE5E7EB), Color(0xFF9CA3AF), Color(0xFFFFFFFF), Color(0xFF9CA3AF), Color(0xFFE5E7EB)),
                            center = center
                        ),
                        radius = outerR - bezelW / 2f,
                        center = center,
                        style = Stroke(width = bezelW)
                    )
                    val faceR = outerR - bezelW
                    val facePath = Path().apply { addOval(Rect(center.x - faceR, center.y - faceR, center.x + faceR, center.y + faceR)) }
                    drawCarCarbonWeave(facePath, isDark, Color(0xFF171316))
                    drawCircle(
                        color = primaryAccent.copy(alpha = 0.28f),
                        radius = faceR,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )
                    val tickOuter = faceR * 0.94f
                    val tickInner = faceR * 0.80f
                    for (i in 0 until 40) {
                        val deg = 135.0 + i * (270.0 / 39.0)
                        val rad = deg * PI / 180.0
                        val isMajor = i % 4 == 0
                        val isRed = i >= 24
                        val col = if (isRed) primaryAccent else if (isDark) Color(0xFFD1D5DB) else Color(0xFF475569)
                        drawLine(
                            color = col.copy(alpha = if (isRed || isMajor) 0.95f else 0.50f),
                            start = Offset(center.x + (cos(rad) * (if (isMajor) tickInner else tickInner + 3.dp.toPx())).toFloat(), center.y + (sin(rad) * (if (isMajor) tickInner else tickInner + 3.dp.toPx())).toFloat()),
                            end = Offset(center.x + (cos(rad) * tickOuter).toFloat(), center.y + (sin(rad) * tickOuter).toFloat()),
                            strokeWidth = if (isMajor) 1.5.dp.toPx() else 0.9.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    val arcR = faceR * 0.96f
                    drawArc(
                        primaryAccent, -55f, 110f, false,
                        Offset(center.x - arcR, center.y - arcR), Size(arcR * 2f, arcR * 2f),
                        style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                CarDialStyle.CHROME_ICE_RING -> {
                    // Tema 4: Brushed chrome bezel + ice-blue glowing inner ticks
                    val bezelW = radius * 0.13f
                    drawCircle(
                        brush = Brush.sweepGradient(
                            if (isDark) listOf(Color(0xFFCBD5E1), Color(0xFF334155), Color(0xFFF1F5F9), Color(0xFF1E293B), Color(0xFFCBD5E1))
                            else listOf(Color(0xFFFFFFFF), Color(0xFF94A3B8), Color(0xFFF8FAFC), Color(0xFF64748B), Color(0xFFFFFFFF)),
                            center = center
                        ),
                        radius = outerR - bezelW / 2f,
                        center = center,
                        style = Stroke(width = bezelW)
                    )
                    val faceR = outerR - bezelW
                    drawCircle(
                        brush = Brush.radialGradient(
                            if (isDark) listOf(Color(0xFF172736), Color(0xFF0A141E)) else listOf(Color(0xFFFFFFFF), Color(0xFFE6EEF6)),
                            center = Offset(center.x, center.y - faceR * 0.25f),
                            radius = faceR * 1.25f
                        ),
                        radius = faceR,
                        center = center
                    )
                    val ringR = faceR * 0.91f
                    drawCircle(
                        color = primaryAccent.copy(alpha = 0.85f),
                        radius = ringR,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    for (i in 0 until 48) {
                        val rad = (i * 7.5 - 90.0) * PI / 180.0
                        val major = i % 4 == 0
                        val rOut = ringR - 2.dp.toPx()
                        val rIn = if (major) rOut - 6.dp.toPx() else rOut - 3.5.dp.toPx()
                        drawLine(
                            color = primaryAccent.copy(alpha = if (major) 0.92f else 0.42f),
                            start = Offset(center.x + (cos(rad) * rIn).toFloat(), center.y + (sin(rad) * rIn).toFloat()),
                            end = Offset(center.x + (cos(rad) * rOut).toFloat(), center.y + (sin(rad) * rOut).toFloat()),
                            strokeWidth = if (major) 1.3.dp.toPx() else 0.8.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                CarDialStyle.CYAN_QUAD_GLOW -> {
                    // Tema 5: Soft obsidian rim + glowing cyan ticks + lower crescent arcs
                    val faceR = outerR * 0.95f
                    drawCircle(
                        color = if (isDark) Color(0xFF08141D) else Color(0xFFE5F0F5),
                        radius = outerR,
                        center = center
                    )
                    drawCircle(
                        color = primaryAccent.copy(alpha = if (isDark) 0.34f else 0.38f),
                        radius = outerR - 1.dp.toPx(),
                        center = center,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            if (isDark) listOf(Color(0xFF0E2633), Color(0xFF07131C)) else listOf(Color(0xFFFFFFFF), Color(0xFFE8F5F8)),
                            center = center,
                            radius = faceR
                        ),
                        radius = faceR,
                        center = center
                    )
                    val arcR = faceR * 0.90f
                    drawArc(
                        primaryAccent, -50f, 280f, false,
                        Offset(center.x - arcR, center.y - arcR), Size(arcR * 2f, arcR * 2f),
                        style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                    val tickOut = arcR - 4.dp.toPx()
                    val tickIn = tickOut - 5.5.dp.toPx()
                    for (i in 0 until 36) {
                        val deg = 135.0 + i * (270.0 / 35.0)
                        val rad = deg * PI / 180.0
                        val major = i % 3 == 0
                        drawLine(
                            color = primaryAccent.copy(alpha = if (major) 0.90f else 0.44f),
                            start = Offset(center.x + (cos(rad) * (if (major) tickIn else tickIn + 2.dp.toPx())).toFloat(), center.y + (sin(rad) * (if (major) tickIn else tickIn + 2.dp.toPx())).toFloat()),
                            end = Offset(center.x + (cos(rad) * tickOut).toFloat(), center.y + (sin(rad) * tickOut).toFloat()),
                            strokeWidth = if (major) 1.4.dp.toPx() else 0.9.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    // Dual bright bottom cyan crescents
                    val crR = outerR * 0.96f
                    drawArc(
                        primaryAccent, 18f, 46f, false,
                        Offset(center.x - crR, center.y - crR), Size(crR * 2f, crR * 2f),
                        style = Stroke(3.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        primaryAccent, 116f, 46f, false,
                        Offset(center.x - crR, center.y - crR), Size(crR * 2f, crR * 2f),
                        style = Stroke(3.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                CarDialStyle.ARMOR_GEAR_RING -> {
                    // Tema 2 (Copper Armor) & Tema 6 (Emerald Armor): Heavy 12-tooth notched metallic gear bezel
                    val gearOuter = radius * 0.985f
                    val gearValley = radius * 0.91f
                    val baseBezel = bezelTint ?: if (isDark) Color(0xFF47534E) else Color(0xFF9EA9A4)
                    val gearHi = if (isDark) lerp(baseBezel, Color.White, 0.24f) else lerp(baseBezel, Color.White, 0.50f)
                    val gearMid = baseBezel
                    val gearLo = if (isDark) lerp(baseBezel, Color.Black, 0.42f) else lerp(baseBezel, Color.Black, 0.22f)
                    val teeth = 12
                    val gearPath = Path().apply {
                        val step = 360.0 / teeth
                        for (i in 0 until teeth) {
                            val a0 = (i * step - 90.0) * PI / 180.0
                            val a1 = (i * step + step * 0.14 - 90.0) * PI / 180.0
                            val a2 = (i * step + step * 0.54 - 90.0) * PI / 180.0
                            val a3 = (i * step + step * 0.68 - 90.0) * PI / 180.0
                            val p0 = Offset(center.x + (cos(a0) * gearValley).toFloat(), center.y + (sin(a0) * gearValley).toFloat())
                            val p1 = Offset(center.x + (cos(a1) * gearOuter).toFloat(), center.y + (sin(a1) * gearOuter).toFloat())
                            val p2 = Offset(center.x + (cos(a2) * gearOuter).toFloat(), center.y + (sin(a2) * gearOuter).toFloat())
                            val p3 = Offset(center.x + (cos(a3) * gearValley).toFloat(), center.y + (sin(a3) * gearValley).toFloat())
                            if (i == 0) moveTo(p0.x, p0.y) else lineTo(p0.x, p0.y)
                            lineTo(p1.x, p1.y)
                            lineTo(p2.x, p2.y)
                            lineTo(p3.x, p3.y)
                        }
                        close()
                    }
                    // Dark valley backing under the teeth
                    drawCircle(
                        color = if (isDark) Color(0xFF0A0B0B) else Color(0xFFCBD2CE),
                        radius = gearValley + 1.dp.toPx(),
                        center = center
                    )
                    // Machined gear bezel fill + bevel stroke
                    drawPath(
                        path = gearPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(gearHi, gearMid, gearLo),
                            startY = center.y - gearOuter,
                            endY = center.y + gearOuter
                        )
                    )
                    drawPath(
                        path = gearPath,
                        color = if (isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.65f),
                        style = Stroke(width = 0.9.dp.toPx())
                    )
                    // Inner recessed channel holding the bright neon ring
                    val channelR = radius * 0.79f
                    drawCircle(
                        color = if (isDark) Color(0xFF101313) else Color(0xFFDFE5E2),
                        radius = channelR + 4.dp.toPx(),
                        center = center
                    )
                    val faceR = radius * 0.715f
                    drawCircle(
                        brush = Brush.radialGradient(
                            if (isDark) listOf(Color(0xFF282B2A), Color(0xFF121414))
                            else listOf(Color(0xFFFDFEFE), Color(0xFFDDE3E0)),
                            center = Offset(center.x, center.y - faceR * 0.28f),
                            radius = faceR * 1.35f
                        ),
                        radius = faceR,
                        center = center
                    )
                    // Multi-layer glowing halo ring (exact look of Copper & Emerald Armor refs)
                    val ringR = radius * 0.765f
                    val ringColor = if (isCranking) palette.neonGreen else if (state.ignitionOn) secondaryAccent else primaryAccent
                    drawCircle(
                        color = ringColor.copy(alpha = if (isDark) 0.28f else 0.22f),
                        radius = ringR,
                        center = center,
                        style = Stroke(width = 7.5.dp.toPx())
                    )
                    drawCircle(
                        color = ringColor.copy(alpha = if (isDark) 0.62f else 0.48f),
                        radius = ringR,
                        center = center,
                        style = Stroke(width = 3.8.dp.toPx())
                    )
                    drawCircle(
                        color = lerp(ringColor, Color.White, if (isDark) 0.38f else 0.10f),
                        radius = ringR,
                        center = center,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                    // Crisp inner steel rim around dial disc
                    drawCircle(
                        color = if (isDark) Color(0xFF3E4241) else Color(0xFF9AA49F),
                        radius = faceR - 1.dp.toPx(),
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_car_start),
                contentDescription = title,
                tint = activeColor,
                modifier = Modifier.size(if (dialSize >= 116.dp) 28.dp else 23.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                fontFamily = ChakraPetchFamily,
                fontSize = if (dialSize >= 116.dp) 11.5.sp else 10.sp,
                lineHeight = 12.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
                letterSpacing = 0.6.sp,
                maxLines = 1
            )
            Text(
                text = subtitle,
                fontSize = if (dialSize >= 116.dp) 8.2.sp else 7.5.sp,
                lineHeight = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    isCranking -> palette.neonGreen
                    state.ignitionOn -> if (isDark) lerp(secondaryAccent, Color.White, 0.3f) else lerp(secondaryAccent, Color(0xFF0F172A), 0.25f)
                    else -> if (isDark) Color(0xFFA0B0BE) else Color(0xFF475569)
                },
                maxLines = 1
            )
        }
    }
}

internal const val CAR_KONTAK_OFF_HOLD_MS = 900L

/**
 * Pengaman keselamatan: saat mesin mobil hidup ([requiresHold] = true), tombol KONTAK
 * wajib ditahan ±0,9 detik (dengan indikator progres) agar sentuhan tak sengaja tidak mematikan mesin.
 */
internal fun Modifier.carHoldWhenRunning(
    requiresHold: Boolean,
    accent: Color,
    onTrigger: () -> Unit,
    onHoldingChanged: (Boolean) -> Unit = {},
    holdMs: Long = CAR_KONTAK_OFF_HOLD_MS
): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    val latestHold by rememberUpdatedState(requiresHold)
    val latestTrigger by rememberUpdatedState(onTrigger)
    val latestHoldingChanged by rememberUpdatedState(onHoldingChanged)
    val progress = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }

    LaunchedEffect(isHolding) {
        if (isHolding) {
            progress.snapTo(0.05f)
            progress.animateTo(1f, tween(holdMs.toInt(), easing = LinearEasing))
        } else {
            progress.snapTo(0f)
        }
    }

    this
        .drawWithContent {
            drawContent()
            if (isHolding && progress.value > 0.01f) {
                val h = 3.dp.toPx()
                val y = size.height - h
                drawRect(
                    color = accent.copy(alpha = 0.22f),
                    topLeft = Offset(0f, y),
                    size = Size(size.width, h)
                )
                drawRect(
                    color = accent.copy(alpha = 0.96f),
                    topLeft = Offset(0f, y),
                    size = Size(size.width * progress.value.coerceIn(0f, 1f), h)
                )
            }
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                if (!latestHold) {
                    latestHoldingChanged(true)
                    val up = try {
                        waitForUpOrCancellation()
                    } finally {
                        latestHoldingChanged(false)
                    }
                    if (up != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestTrigger()
                    }
                } else {
                    isHolding = true
                    latestHoldingChanged(true)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val releasedEarly = try {
                        withTimeoutOrNull(holdMs) {
                            waitForUpOrCancellation()
                            true
                        } != null
                    } finally {
                        isHolding = false
                        latestHoldingChanged(false)
                    }
                    if (!releasedEarly) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestTrigger()
                        waitForUpOrCancellation()
                    }
                }
            }
        }
}

// ============================================================================
// RIPPLE-FREE REFERENCE ACTION TILE (SUPPORTS HORIZONTAL, VERTICAL, CARBON,
// SIDE-PIN ACCENTS, RIVETS, AND TACTILE ROCKER SWITCHES)
// ============================================================================

@Composable
internal fun CarRefTile(
    title: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    isDark: Boolean,
    surfaceTop: Color,
    surfaceBottom: Color,
    borderIdle: Color,
    shape: Shape = RoundedCornerShape(12.dp),
    horizontal: Boolean = false,
    carbonWeave: Boolean = false,
    sideAccentEdge: Color? = null,
    skewedEdge: Boolean = false,
    riveted: Boolean = false,
    activeFillAlpha: Float = 0.28f,
    isGlassMode: Boolean = false,
    iconSize: Dp = 16.dp,
    fontSize: Float = 9.5f,
    requiresHold: Boolean = false,
    subTitle: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val clickPressed by interactionSource.collectIsPressedAsState()
    var holdPressed by remember { mutableStateOf(false) }
    val isPressed = clickPressed || holdPressed

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.955f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "car_ref_tile_press"
    )
    val bgTop by animateColorAsState(
        targetValue = when {
            isActive && isDark -> lerp(surfaceTop, accent, activeFillAlpha)
            isActive && !isDark -> lerp(surfaceTop, accent, activeFillAlpha * 0.72f)
            isPressed && isDark -> lerp(surfaceTop, accent, 0.16f)
            isPressed && !isDark -> lerp(surfaceTop, accent, 0.10f)
            isGlassMode -> surfaceTop.copy(alpha = if (isDark) 0.68f else 0.78f)
            else -> surfaceTop
        },
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "car_ref_bg_top"
    )
    val bgBot by animateColorAsState(
        targetValue = when {
            isActive && isDark -> lerp(surfaceBottom, accent, activeFillAlpha * 0.58f)
            isActive && !isDark -> lerp(surfaceBottom, accent, activeFillAlpha * 0.44f)
            isGlassMode -> surfaceBottom.copy(alpha = if (isDark) 0.58f else 0.72f)
            else -> surfaceBottom
        },
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "car_ref_bg_bot"
    )
    val borderCol by animateColorAsState(
        targetValue = when {
            isPressed -> accent.copy(alpha = 0.96f)
            isActive -> accent.copy(alpha = if (isDark) 0.90f else 0.80f)
            else -> borderIdle
        },
        animationSpec = tween(180),
        label = "car_ref_border"
    )
    val borderW by animateDpAsState(
        targetValue = if (isActive || isPressed) 1.4.dp else 1.dp,
        animationSpec = tween(180),
        label = "car_ref_border_w"
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            isActive || isPressed -> if (isDark) lerp(accent, Color.White, 0.18f) else accent
            isDark -> lerp(accent, Color(0xFFD5E1EB), 0.25f)
            else -> lerp(Color(0xFF1E293B), accent, 0.45f)
        },
        animationSpec = tween(160),
        label = "car_ref_icon"
    )

    val popScale = remember { Animatable(1f) }
    val sheen = remember { Animatable(1f) }
    var prev by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(isActive) {
        val old = prev
        prev = isActive
        if (old != null && old != isActive) {
            popScale.snapTo(0.93f)
            popScale.animateTo(1f, spring(dampingRatio = 0.54f, stiffness = 520f))
            if (isActive) {
                sheen.snapTo(0f)
                sheen.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
            }
        }
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = popScale.value * pressScale
                scaleY = popScale.value * pressScale
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
            .drawBehind {
                if (carbonWeave) {
                    val p = Path().apply { addRect(Rect(0f, 0f, size.width, size.height)) }
                    drawCarCarbonWeave(p, isDark, surfaceTop)
                    if (isActive || isPressed) {
                        val glazeTop = accent.copy(alpha = if (isActive) (if (isDark) activeFillAlpha * 0.92f else activeFillAlpha * 0.55f) else 0.16f)
                        val glazeBot = accent.copy(alpha = if (isActive) (if (isDark) activeFillAlpha * 0.42f else activeFillAlpha * 0.24f) else 0.08f)
                        drawRect(brush = Brush.verticalGradient(listOf(glazeTop, glazeBot)))
                    }
                }
                if (sideAccentEdge != null) {
                    val barW = 2.6.dp.toPx()
                    val edgeColor = sideAccentEdge.copy(alpha = if (isActive) 0.96f else 0.72f)
                    if (skewedEdge) {
                        val sk = (size.height * 0.34f).coerceAtMost(size.width * 0.08f)
                        drawLine(
                            color = edgeColor,
                            start = Offset(sk + 2.2.dp.toPx(), size.height * 0.18f),
                            end = Offset(2.8.dp.toPx(), size.height * 0.82f),
                            strokeWidth = barW,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = edgeColor,
                            start = Offset(size.width - 2.8.dp.toPx(), size.height * 0.18f),
                            end = Offset(size.width - sk - 2.2.dp.toPx(), size.height * 0.82f),
                            strokeWidth = barW,
                            cap = StrokeCap.Round
                        )
                    } else {
                        drawLine(
                            color = edgeColor,
                            start = Offset(barW * 1.1f, size.height * 0.22f),
                            end = Offset(barW * 1.1f, size.height * 0.78f),
                            strokeWidth = barW,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = edgeColor,
                            start = Offset(size.width - barW * 1.1f, size.height * 0.22f),
                            end = Offset(size.width - barW * 1.1f, size.height * 0.78f),
                            strokeWidth = barW,
                            cap = StrokeCap.Round
                        )
                    }
                }
                if (riveted) {
                    drawCornerRivets(isDark)
                }
                if (sheen.value < 1f) {
                    val x = -size.width * 0.4f + sheen.value * (size.width * 1.8f)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, accent.copy(alpha = 0.28f), Color.Transparent),
                            startX = x - size.width * 0.35f,
                            endX = x + size.width * 0.35f
                        )
                    )
                }
            }
            .border(borderW, borderCol, shape)
            .then(
                if (requiresHold) {
                    Modifier.carHoldWhenRunning(
                        requiresHold = true,
                        accent = accent,
                        onTrigger = onClick,
                        onHoldingChanged = { holdPressed = it }
                    )
                } else {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                }
            )
            .padding(horizontal = if (riveted) 7.5.dp else 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        val textColor = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
        if (horizontal) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
            ) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(iconSize)
                )
                Text(
                    text = title,
                    fontFamily = ChakraPetchFamily,
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize + 1.5f).sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(iconSize)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = title,
                    fontFamily = ChakraPetchFamily,
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize + 1.5f).sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = if (title.contains('\n')) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                if (subTitle != null) {
                    Text(
                        text = subTitle,
                        fontFamily = ChakraPetchFamily,
                        fontSize = 6.2.sp,
                        lineHeight = 7.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent.copy(alpha = 0.90f),
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
