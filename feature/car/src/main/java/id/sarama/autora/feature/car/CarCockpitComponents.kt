package id.sarama.autora.feature.car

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import id.sarama.autora.core.designsystem.R
import id.sarama.autora.ui.theme.ChakraPetchFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin


internal enum class CarCutoutCorner { BOTTOM_END, BOTTOM_START, TOP_END, TOP_START }

internal fun carQuadrantShape(corner: CarCutoutCorner, cutoutFraction: Float = 0.30f): Shape =
    GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        val r = minOf(w, h) * 0.20f
        val cutX = w * cutoutFraction.coerceAtMost(0.32f)
        val cutY = h * 0.42f
        when (corner) {
            CarCutoutCorner.BOTTOM_END -> {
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
            CarCutoutCorner.BOTTOM_START -> {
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
            CarCutoutCorner.TOP_END -> {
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
            CarCutoutCorner.TOP_START -> {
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

internal fun carWingShape(isLeft: Boolean): Shape = GenericShape { size, _ ->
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

internal fun carHexShape(chamferFraction: Float = 0.12f): Shape = GenericShape { size, _ ->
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

internal fun carTopArcShape(isLeft: Boolean): Shape = GenericShape { size, _ ->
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
// SHARED METALLIC CAR STARTER DIAL (STARTER / MATIKAN + LONG PRESS KONTAK OFF)
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CarMetallicStarterDial(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks,
    dialSize: Dp = 140.dp,
    showTicks: Boolean = true,
    darkCenterOnLightMode: Boolean = false,
    sleekRingStyle: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    val isDark = palette.isDark
    val useDarkFace = isDark || darkCenterOnLightMode
    val goldAmber = if (useDarkFace) Color(0xFFE67E22) else palette.neonAmber
    val cyanGlow = if (useDarkFace) Color(0xFF00D2FF) else palette.neonCyan

    val ringPrimary by animateColorAsState(
        targetValue = when {
            state.isStarterPressed -> palette.neonGreen
            state.ignitionOn -> goldAmber
            else -> cyanGlow
        },
        animationSpec = tween(160),
        label = "car_dial_primary"
    )
    val ringSecondary by animateColorAsState(
        targetValue = when {
            state.isStarterPressed -> goldAmber
            state.ignitionOn -> cyanGlow
            else -> goldAmber.copy(alpha = 0.85f)
        },
        animationSpec = tween(160),
        label = "car_dial_secondary"
    )
    val latestPressDown by rememberUpdatedState(callbacks.onStarterPressDown)
    val latestRelease by rememberUpdatedState(callbacks.onStarterRelease)
    DisposableEffect(Unit) {
        onDispose { latestRelease() }
    }

    val label = "STARTER"
    val subtitle = when {
        state.isStarterPressed -> "Sedang Starter"
        state.ignitionOn -> "Tekan & Tahan"
        else -> "Kontak Mati"
    }
    val iconRes = R.drawable.ic_car_start

    Box(
        modifier = Modifier
            .size(dialSize)
            .scale(if (state.isStarterPressed) 0.94f else 1f)
            .shadow(
                elevation = if (!isDark) 0.dp else if (state.isStarterPressed) 22.dp else 18.dp,
                shape = CircleShape,
                ambientColor = ringPrimary.copy(alpha = if (state.isStarterPressed) 0.80f else 0.58f),
                spotColor = ringSecondary.copy(alpha = if (state.isStarterPressed) 0.80f else 0.55f)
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

            val arcR = if (sleekRingStyle) innerR * 0.92f else innerR * 0.88f
            val arcRect = Rect(
                left = center.x - arcR,
                top = center.y - arcR,
                right = center.x + arcR,
                bottom = center.y + arcR
            )
            drawArc(
                color = ringPrimary.copy(alpha = if (sleekRingStyle) 0.38f else 0.30f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = arcRect.topLeft,
                size = Size(arcRect.width, arcRect.height),
                style = Stroke(width = if (sleekRingStyle) 6.dp.toPx() else 4.5.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = ringPrimary,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = arcRect.topLeft,
                size = Size(arcRect.width, arcRect.height),
                style = Stroke(width = if (sleekRingStyle) 2.6.dp.toPx() else 2.2.dp.toPx(), cap = StrokeCap.Round)
            )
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
                painter = painterResource(id = iconRes),
                contentDescription = label,
                tint = when {
                    state.isStarterPressed -> palette.neonGreen
                    state.ignitionOn -> goldAmber
                    else -> cyanGlow
                },
                modifier = Modifier.size(if (dialSize >= 136.dp) 30.dp else 26.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label,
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
                text = subtitle,
                fontSize = 8.5.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    state.isStarterPressed -> palette.neonGreen
                    state.ignitionOn -> if (useDarkFace) Color(0xFFFDE68A) else Color(0xFFB45309)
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
// SHARED CAR PRO CARDS (HAZARD, SIRINE, IMMO, SENSOR DEKAT)
// ============================================================================

@Composable
internal fun CarPanelTile(
    title: String,
    subtitle: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    palette: CarCockpitPalette,
    shape: Shape = RoundedCornerShape(16.dp),
    onClick: () -> Unit,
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
        label = "car_tile_bg_top"
    )
    val bgBottom by androidx.compose.animation.animateColorAsState(
        targetValue = targetBgBottom,
        animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "car_tile_bg_bottom"
    )
    val borderColor by androidx.compose.animation.animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "car_tile_border"
    )
    val iconTint by androidx.compose.animation.animateColorAsState(
        targetValue = targetIconTint,
        animationSpec = androidx.compose.animation.core.tween(220),
        label = "car_tile_icon"
    )
    val borderWidth by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (isActive) 1.35.dp else 1.dp,
        animationSpec = androidx.compose.animation.core.tween(220),
        label = "car_tile_border_w"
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
        contentAlignment = Alignment.Center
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
internal fun CarCockpitSectionHeader(
    title: String,
    palette: CarCockpitPalette,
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

/**
 * Grid Aksi Harian Lengkap Khusus Mobil (10 tombol unik, 0 duplikasi, 0 menu tersembunyi):
 * Kontrol Utama (baris 2): ACC | KONTAK ON/OFF
 * AKSI CEPAT: PANASKAN | CARI MOBIL | MODE SENYAP
 * KEAMANAN & SISTEM:
 *   Baris 1: ANTI-BEGAL | MODE NORMAL/AMAN (menampilkan JUMPER! saat ada tamper)
 *   Baris 2: ALARM REM | REMOTE FISIK | MODE BENGKEL
 */
@Composable
internal fun CarDailyActionGrid(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks,
    tileShape: Shape = RoundedCornerShape(14.dp)
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // Baris 2 Kontrol Utama: ACC | KONTAK ON/OFF
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CarPanelTile(
                title = if (state.acOn) "ACC ON" else "ACC OFF",
                subtitle = "",
                iconRes = R.drawable.ic_car_climate,
                accent = palette.neonCyan,
                isActive = state.acOn,
                palette = palette,
                shape = tileShape,
                onClick = callbacks.onToggleAcc,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
            )
            CarPanelTile(
                title = if (state.ignitionOn) "KONTAK ON" else "KONTAK OFF",
                subtitle = "",
                iconRes = R.drawable.ic_dial_contact,
                accent = palette.neonAmber,
                isActive = state.ignitionOn,
                palette = palette,
                shape = tileShape,
                onClick = callbacks.onToggleKontakOn,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
            )
        }

        // Seksi 1: AKSI CEPAT (PANASKAN | CARI MOBIL | MODE SENYAP)
        CarCockpitSectionHeader(title = "AKSI CEPAT", palette = palette)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CarPanelTile(
                title = if (state.warmUpRunning) "PANAS ${state.warmUpRemainingSeconds} dtk" else "PANASKAN",
                subtitle = "",
                iconRes = R.drawable.ic_quick_warmup,
                accent = palette.neonAmber,
                isActive = state.warmUpRunning,
                palette = palette,
                shape = tileShape,
                onClick = callbacks.onOpenWarmUp,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
            )
            CarPanelTile(
                title = if (state.sirenActive) "STOP CARI" else "CARI MOBIL",
                subtitle = "",
                iconRes = R.drawable.ic_car_siren,
                accent = palette.neonRed,
                isActive = state.sirenActive,
                palette = palette,
                shape = tileShape,
                onClick = { if (state.sirenActive) callbacks.onSirenOff() else callbacks.onSirenOn() },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
            )
            CarPanelTile(
                title = "MODE SENYAP",
                subtitle = "",
                iconRes = R.drawable.ic_car_silent,
                accent = palette.neonRed,
                isActive = state.silenceModeOn,
                palette = palette,
                shape = tileShape,
                onClick = callbacks.onToggleSilence,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
            )
        }

        // Seksi 2: KEAMANAN & SISTEM
        CarCockpitSectionHeader(title = "KEAMANAN & SISTEM", palette = palette)
        // Baris 1: ANTI-BEGAL | MODE NORMAL / MODE AMAN (termasuk peringatan tamper JUMPER!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val hijackActive = state.hijackStage > 0
            CarPanelTile(
                title = when {
                    hijackActive -> "BEGAL T${state.hijackStage}!"
                    state.antiBegalOn -> "ANTI-BEGAL"
                    else -> "BEGAL OFF"
                },
                subtitle = "",
                iconRes = R.drawable.ic_car_shield,
                accent = if (hijackActive) palette.neonRed else palette.neonCyan,
                isActive = state.antiBegalOn || hijackActive,
                palette = palette,
                shape = tileShape,
                onClick = callbacks.onToggleAntiBegal,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
            )
            CarPanelTile(
                title = when {
                    state.ignTamperActive -> "JUMPER!"
                    state.lockModeAman -> "MODE AMAN"
                    else -> "MODE NORMAL"
                },
                subtitle = "",
                iconRes = if (state.ignTamperActive) R.drawable.ic_car_lock else R.drawable.ic_car_shield,
                accent = if (state.ignTamperActive) palette.neonRed else palette.neonGreen,
                isActive = state.ignTamperActive || state.lockModeAman,
                palette = palette,
                shape = tileShape,
                onClick = callbacks.onToggleModeAman,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
            )
        }

        // Baris 2: ALARM REM | REMOTE FISIK | MODE BENGKEL
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CarPanelTile(
                title = "ALARM REM",
                subtitle = "",
                iconRes = R.drawable.ic_car_brake_alarm,
                accent = palette.neonAmber,
                isActive = state.alarmBrakeOn,
                palette = palette,
                shape = tileShape,
                onClick = callbacks.onToggleAlarmBrake,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
            )
            CarPanelTile(
                title = "REMOTE FISIK",
                subtitle = "",
                iconRes = R.drawable.ic_util_rf,
                accent = palette.neonAmber,
                isActive = state.remoteRfOn,
                palette = palette,
                shape = tileShape,
                onClick = callbacks.onToggleRemoteRf,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
            )
            CarPanelTile(
                title = "MODE BENGKEL",
                subtitle = "",
                iconRes = R.drawable.ic_util_workshop,
                accent = palette.neonGold,
                isActive = state.valetModeOn,
                palette = palette,
                shape = tileShape,
                onClick = callbacks.onToggleValetMode,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
            )
        }
    }
}

