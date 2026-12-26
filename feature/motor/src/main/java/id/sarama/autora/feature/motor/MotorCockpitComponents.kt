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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

internal enum class CenterDialStage {
    KONTAK_ON,
    READY_STARTER,
    CRANKING,
    KONTAK_OFF
}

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
    val batteryVolts: Float? get() = state.batteryVolts
    val tempC: Float? get() = state.tempC
    val isOnline: Boolean get() = state.isOnline
    val isBleActive: Boolean get() = state.isBleActive
    val onToggleAutoStart: () -> Unit get() = callbacks.onToggleKeyless
    val onToggleSilence: () -> Unit get() = callbacks.onToggleSilence
    val onToggleVibrationSensor: () -> Unit get() = callbacks.onToggleVibration
    val onOpenWarmUpSheet: () -> Unit get() = callbacks.onOpenWarmUp
    val onRequestPowerSave: () -> Unit get() = callbacks.onRequestPowerSave
    val onToggleValetMode: () -> Unit get() = callbacks.onToggleValetMode
    val onToggleRemoteRf: () -> Unit get() = callbacks.onToggleRemoteRf

    val centerStage: CenterDialStage
        get() = when {
            !ignitionOn -> CenterDialStage.KONTAK_ON
            starterPressed -> CenterDialStage.CRANKING
            engineStarted -> CenterDialStage.KONTAK_OFF
            else -> CenterDialStage.READY_STARTER
        }

    val centerLabel: String
        get() = when (centerStage) {
            CenterDialStage.KONTAK_ON -> "KONTAK ON"
            CenterDialStage.READY_STARTER -> "STARTER"
            CenterDialStage.CRANKING -> "STARTER..."
            CenterDialStage.KONTAK_OFF -> "KONTAK OFF"
        }

    val centerSubtitle: String
        get() = when (centerStage) {
            CenterDialStage.KONTAK_ON -> "1× Klik"
            CenterDialStage.READY_STARTER -> "Tahan • Klik OFF"
            CenterDialStage.CRANKING -> "Lepas Jika Hidup"
            CenterDialStage.KONTAK_OFF -> "1× Klik Matikan"
        }

    @get:DrawableRes
    val centerIconRes: Int
        get() = when (centerStage) {
            CenterDialStage.KONTAK_OFF -> R.drawable.ic_hud_power_off
            else -> R.drawable.ic_motor_start
        }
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
    val isDark = palette.isDark
    val useDarkFace = isDark || darkCenterOnLightMode
    val stage = actions.centerStage
    val amberGlow = if (useDarkFace) Color(0xFFE67E22) else palette.neonAmber
    val cyanGlow = if (useDarkFace) Color(0xFF00D2FF) else palette.neonCyan
    val dangerGlow = if (useDarkFace) Color(0xFFFF5252) else palette.neonRed

    val ringPrimary by animateColorAsState(
        targetValue = when (stage) {
            CenterDialStage.CRANKING -> palette.neonGreen
            CenterDialStage.KONTAK_OFF -> dangerGlow
            CenterDialStage.READY_STARTER -> amberGlow
            CenterDialStage.KONTAK_ON -> cyanGlow
        },
        animationSpec = tween(160),
        label = "dial_ring_primary"
    )
    val ringSecondary by animateColorAsState(
        targetValue = when (stage) {
            CenterDialStage.CRANKING -> amberGlow
            CenterDialStage.KONTAK_OFF -> amberGlow
            CenterDialStage.READY_STARTER -> cyanGlow
            CenterDialStage.KONTAK_ON -> amberGlow.copy(alpha = 0.85f)
        },
        animationSpec = tween(160),
        label = "dial_ring_secondary"
    )
    val dialGesture = rememberOneButtonDialModifier(actions)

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
            .then(dialGesture),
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
// CYBER HALO (TEMA 1) PIXEL-FAITHFUL RADIAL COMPONENTS (DARK + LIGHT + GLASS)
// ============================================================================

private enum class CyberHaloSector { AMAN, NORMAL, FIND, WARMUP }

internal fun polarPoint(cx: Float, cy: Float, radius: Float, angleDeg: Float): Offset {
    val rad = angleDeg * (PI / 180.0)
    return Offset(
        x = cx + (radius * cos(rad)).toFloat(),
        y = cy + (radius * sin(rad)).toFloat()
    )
}

internal fun buildAnnularSectorPath(
    cx: Float,
    cy: Float,
    innerR: Float,
    outerR: Float,
    startAngleDeg: Float,
    sweepAngleDeg: Float
): Path = Path().apply {
    val outerRect = Rect(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
    val innerRect = Rect(cx - innerR, cy - innerR, cx + innerR, cy + innerR)
    val startOuter = polarPoint(cx, cy, outerR, startAngleDeg)
    val endInner = polarPoint(cx, cy, innerR, startAngleDeg + sweepAngleDeg)
    moveTo(startOuter.x, startOuter.y)
    arcTo(outerRect, startAngleDeg, sweepAngleDeg, false)
    lineTo(endInner.x, endInner.y)
    arcTo(innerRect, startAngleDeg + sweepAngleDeg, -sweepAngleDeg, false)
    close()
}

internal fun normalizeAngle360(rawDeg: Double): Float {
    var a = rawDeg % 360.0
    if (a < 0.0) a += 360.0
    return a.toFloat()
}

@Composable
internal fun rememberOneButtonDialModifier(
    actions: MotorCockpitBindings
): Modifier {
    val haptic = LocalHapticFeedback.current
    val latestIgnitionOn by rememberUpdatedState(actions.ignitionOn)
    val latestEngineStarted by rememberUpdatedState(actions.engineStarted)
    val latestToggleIgnition by rememberUpdatedState(actions.callbacks.onToggleIgnition)
    val latestIgnitionOff by rememberUpdatedState(actions.callbacks.onIgnitionOff)
    val latestStarterPressDown by rememberUpdatedState(actions.callbacks.onStarterPressDown)
    val latestStarterRelease by rememberUpdatedState(actions.callbacks.onStarterRelease)

    DisposableEffect(Unit) {
        onDispose { latestStarterRelease() }
    }

    return Modifier.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            val ignOn = latestIgnitionOn
            val engOn = latestEngineStarted
            when {
                !ignOn -> {
                    val up = waitForUpOrCancellation()
                    if (up != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestToggleIgnition()
                    }
                }
                engOn -> {
                    val up = waitForUpOrCancellation()
                    if (up != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestIgnitionOff()
                    }
                }
                else -> {
                    var upBeforeHold: PointerInputChange? = null
                    val endedEarly = withTimeoutOrNull(260L) {
                        upBeforeHold = waitForUpOrCancellation()
                        true
                    } != null
                    if (endedEarly) {
                        if (upBeforeHold != null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestIgnitionOff()
                        }
                    } else {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestStarterPressDown()
                        try {
                            waitForUpOrCancellation()
                        } finally {
                            latestStarterRelease()
                        }
                    }
                }
            }
        }
    }
}

internal fun DrawScope.drawCarbonWeave(
    clipShapePath: Path,
    isDark: Boolean
) {
    clipPath(clipShapePath) {
        val baseTop = if (isDark) Color(0xFF141C24) else Color(0xFFDFE6EE)
        val baseBottom = if (isDark) Color(0xFF0A1016) else Color(0xFFCBD5E1)
        drawRect(Brush.verticalGradient(listOf(baseTop, baseBottom)))

        val stripeStep = 7.dp.toPx()
        val stripeStroke = 2.6.dp.toPx()
        val sheenColor = if (isDark) Color(0x28FFFFFF) else Color(0x240F172A)
        val darkColor = if (isDark) Color(0x36000000) else Color(0x16FFFFFF)
        val maxSpan = size.width + size.height
        var offset = -size.height
        var toggle = false
        while (offset < maxSpan) {
            drawLine(
                color = if (toggle) sheenColor else darkColor,
                start = Offset(offset, 0f),
                end = Offset(offset + size.height, size.height),
                strokeWidth = stripeStroke
            )
            offset += stripeStep
            toggle = !toggle
        }
        var cross = 0f
        toggle = false
        val crossStep = 14.dp.toPx()
        while (cross < maxSpan) {
            drawLine(
                color = if (toggle) Color(0x14FFFFFF) else Color(0x18000000),
                start = Offset(cross, size.height),
                end = Offset(cross + size.height, 0f),
                strokeWidth = 1.4.dp.toPx()
            )
            cross += crossStep
            toggle = !toggle
        }
    }
}

@Composable
internal fun MotorSleekToggleSwitch(
    isActive: Boolean,
    activeColor: Color,
    isDark: Boolean,
    width: Dp = 36.dp,
    height: Dp = 19.dp,
    labelInside: String? = null,
    modifier: Modifier = Modifier
) {
    val trackColor by animateColorAsState(
        targetValue = if (isActive) {
            activeColor.copy(alpha = if (isDark) 0.88f else 0.90f)
        } else if (isDark) {
            Color(0xFF223446)
        } else {
            Color(0xFFCBD5E1)
        },
        animationSpec = tween(200),
        label = "sleek_sw_track"
    )
    val thumbProgress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 560f),
        label = "sleek_sw_thumb"
    )
    val thumbSize = height - 4.dp
    val travelDp = (width - height).coerceAtLeast(0.dp)
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(CircleShape)
            .background(trackColor)
            .border(
                width = 0.8.dp,
                color = if (isActive) activeColor.copy(alpha = 0.96f) else if (isDark) Color(0xFF3E5972) else Color(0xFF94A3B8),
                shape = CircleShape
            )
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (!labelInside.isNullOrBlank()) {
            Text(
                text = labelInside,
                fontFamily = ChakraPetchFamily,
                fontSize = 6.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isActive) Color(0xFF04131E) else if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
                maxLines = 1,
                modifier = Modifier
                    .align(if (isActive) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 4.dp)
            )
        }
        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationX = thumbProgress * travelDp.toPx()
                }
                .size(thumbSize)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
internal fun CyberHaloCenterStarterDial(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette,
    dialSize: Dp = 110.dp,
    modifier: Modifier = Modifier
) {
    val isDark = palette.isDark
    val stage = actions.centerStage
    val amberCore = if (isDark) Color(0xFFFF8A2B) else Color(0xFFEA580C)
    val amberDeep = if (isDark) Color(0xFFF97316) else Color(0xFFC2410C)
    val cyanAccent = if (isDark) Color(0xFF00E5FF) else Color(0xFF0284C7)
    val dangerAccent = if (isDark) Color(0xFFFF5252) else Color(0xFFDC2626)

    val ringPrimary by animateColorAsState(
        targetValue = when (stage) {
            CenterDialStage.CRANKING -> palette.neonGreen
            CenterDialStage.KONTAK_OFF -> dangerAccent
            CenterDialStage.READY_STARTER -> Color(0xFFFFB020)
            CenterDialStage.KONTAK_ON -> amberCore
        },
        animationSpec = tween(160),
        label = "cyber_dial_primary"
    )
    val ringGlowAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = when (stage) {
            CenterDialStage.CRANKING -> 0.58f
            CenterDialStage.KONTAK_OFF -> 0.56f
            CenterDialStage.READY_STARTER -> 0.52f
            CenterDialStage.KONTAK_ON -> 0.36f
        },
        animationSpec = tween(180),
        label = "cyber_dial_glow_alpha"
    )
    val dialGesture = rememberOneButtonDialModifier(actions)

    Box(
        modifier = modifier
            .size(dialSize)
            .scale(if (actions.starterPressed) 0.94f else 1f)
            .shadow(
                elevation = if (isDark) 20.dp else 0.dp,
                shape = CircleShape,
                ambientColor = ringPrimary.copy(alpha = ringGlowAlpha),
                spotColor = ringPrimary.copy(alpha = ringGlowAlpha)
            )
            .clip(CircleShape)
            .then(dialGesture),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Outer ambient warm orange bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringPrimary.copy(alpha = if (isDark) ringGlowAlpha else ringGlowAlpha * 0.45f),
                        amberDeep.copy(alpha = if (isDark) ringGlowAlpha * 0.32f else 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )

            // Outer dark metallic bezel
            val bezelR = radius * 0.94f
            drawCircle(
                color = if (isDark) Color(0xFF0A1420) else Color(0xFFE2E8F0),
                radius = bezelR,
                center = center
            )
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = if (isDark) {
                        listOf(Color(0xFF475569), Color(0xFF0E1B29), Color(0xFF334155))
                    } else {
                        listOf(Color(0xFFCBD5E1), Color(0xFF94A3B8), Color(0xFFCBD5E1))
                    }
                ),
                radius = bezelR - 0.8.dp.toPx(),
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )

            // Recessed dark inner face
            val innerR = radius * 0.84f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = if (isDark) {
                        listOf(Color(0xFF132638), Color(0xFF0B1826), Color(0xFF050B12))
                    } else {
                        listOf(Color(0xFFFFFFFF), Color(0xFFF1F5F9), Color(0xFFE2E8F0))
                    },
                    center = Offset(center.x, center.y - innerR * 0.25f),
                    radius = innerR * 1.25f
                ),
                radius = innerR,
                center = center
            )

            // Thick glowing 360-degree amber-orange neon ring
            val neonR = radius * 0.80f
            drawCircle(
                color = ringPrimary.copy(alpha = if (isDark) 0.42f else 0.22f),
                radius = neonR,
                center = center,
                style = Stroke(width = 7.dp.toPx())
            )
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        ringPrimary,
                        Color(0xFFFFB74D),
                        amberDeep,
                        ringPrimary,
                        Color(0xFFFFB74D),
                        ringPrimary
                    ),
                    center = center
                ),
                radius = neonR,
                center = center,
                style = Stroke(width = 3.dp.toPx())
            )

            // Subtle bottom cyan accent highlight arc
            val arcR = bezelR - 1.dp.toPx()
            drawArc(
                color = cyanAccent.copy(alpha = if (isDark) 0.82f else 0.65f),
                startAngle = 55f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(center.x - arcR, center.y - arcR),
                size = Size(arcR * 2f, arcR * 2f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                painter = painterResource(id = actions.centerIconRes),
                contentDescription = actions.centerLabel,
                tint = when (stage) {
                    CenterDialStage.CRANKING -> palette.neonGreen
                    CenterDialStage.KONTAK_OFF -> dangerAccent
                    CenterDialStage.READY_STARTER -> Color(0xFFFFB020)
                    CenterDialStage.KONTAK_ON -> cyanAccent
                },
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = actions.centerLabel,
                fontFamily = ChakraPetchFamily,
                fontSize = 10.5.sp,
                lineHeight = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
                letterSpacing = 0.4.sp,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Text(
                text = actions.centerSubtitle,
                fontSize = 7.5.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = when (stage) {
                    CenterDialStage.CRANKING -> palette.neonGreen
                    CenterDialStage.KONTAK_OFF -> if (isDark) Color(0xFFFF9A9A) else Color(0xFFB91C1C)
                    CenterDialStage.READY_STARTER -> if (isDark) Color(0xFFFDE68A) else Color(0xFFB45309)
                    CenterDialStage.KONTAK_ON -> if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
                },
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun CyberHaloRadialControlCluster(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette,
    modifier: Modifier = Modifier
) {
    val isDark = palette.isDark
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    var pressedSector by remember { mutableStateOf<CyberHaloSector?>(null) }

    val latestModeAman by rememberUpdatedState(actions.callbacks.onModeAman)
    val latestModeNormal by rememberUpdatedState(actions.callbacks.onModeNormal)
    val latestFindMotor by rememberUpdatedState(actions.callbacks.onFindMotor)
    val latestWarmUp by rememberUpdatedState(actions.onOpenWarmUpSheet)

    val cyan = if (isDark) Color(0xFF00E5FF) else Color(0xFF0284C7)
    val green = palette.neonGreen
    val amber = if (isDark) Color(0xFFFF9800) else Color(0xFFD97706)
    val leftArcActive = actions.lockAman
    val rightArcActive = !actions.lockAman

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(184.dp)
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val cx = widthPx * 0.50f
        val cy = heightPx * 0.57f

        val dialDiameter = 110.dp
        val dialR = with(density) { (dialDiameter / 2f).toPx() }
        val arcInR = dialR + with(density) { 8.dp.toPx() }
        val arcOutR = dialR + with(density) { 36.dp.toPx() }
        val arcMidR = (arcInR + arcOutR) * 0.5f

        val wingInR = dialR + with(density) { 8.dp.toPx() }
        val wingOutR = minOf(widthPx * 0.485f, dialR + with(density) { 104.dp.toPx() })
        val wingContentR = dialR + with(density) { 48.dp.toPx() }

        val leftArcStart = 206f
        val arcSweep = 59f
        val rightArcStart = 275f
        val leftWingStart = 142f
        val wingSweep = 57f
        val rightWingStart = -19f // 341..398 (mod 360)

        val leftArcPath = remember(cx, cy, arcInR, arcOutR) {
            buildAnnularSectorPath(cx, cy, arcInR, arcOutR, leftArcStart, arcSweep)
        }
        val rightArcPath = remember(cx, cy, arcInR, arcOutR) {
            buildAnnularSectorPath(cx, cy, arcInR, arcOutR, rightArcStart, arcSweep)
        }
        val leftWingPath = remember(cx, cy, wingInR, wingOutR) {
            buildAnnularSectorPath(cx, cy, wingInR, wingOutR, leftWingStart, wingSweep)
        }
        val rightWingPath = remember(cx, cy, wingInR, wingOutR) {
            buildAnnularSectorPath(cx, cy, wingInR, wingOutR, rightWingStart, wingSweep)
        }

        // Canvas layer: concentric arcs, concave radial fade wings & ambient glow
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(cx, cy, arcInR, arcOutR, wingInR, wingOutR) {
                    detectTapGestures(
                        onPress = { offset ->
                            val dx = offset.x - cx
                            val dy = offset.y - cy
                            val dist = hypot(dx, dy)
                            val deg = normalizeAngle360(atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI)
                            val sector = when {
                                dist in arcInR..arcOutR && deg in leftArcStart..(leftArcStart + arcSweep) -> CyberHaloSector.AMAN
                                dist in arcInR..arcOutR && deg in rightArcStart..(rightArcStart + arcSweep) -> CyberHaloSector.NORMAL
                                dist in wingInR..wingOutR && deg in leftWingStart..(leftWingStart + wingSweep) -> CyberHaloSector.FIND
                                dist in wingInR..wingOutR && (deg >= 341f || deg <= 38f) -> CyberHaloSector.WARMUP
                                else -> null
                            }
                            pressedSector = sector
                            try {
                                tryAwaitRelease()
                            } finally {
                                pressedSector = null
                            }
                        },
                        onTap = { offset ->
                            val dx = offset.x - cx
                            val dy = offset.y - cy
                            val dist = hypot(dx, dy)
                            val deg = normalizeAngle360(atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI)
                            when {
                                dist in arcInR..arcOutR && deg in leftArcStart..(leftArcStart + arcSweep) -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestModeAman()
                                }
                                dist in arcInR..arcOutR && deg in rightArcStart..(rightArcStart + arcSweep) -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestModeNormal()
                                }
                                dist in wingInR..wingOutR && deg in leftWingStart..(leftWingStart + wingSweep) -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestFindMotor()
                                }
                                dist in wingInR..wingOutR && (deg >= 341f || deg <= 38f) -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestWarmUp()
                                }
                            }
                        }
                    )
                }
        ) {
            // Soft central ambient glow behind the radial cluster
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        cyan.copy(alpha = if (isDark) 0.14f else 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = dialR * 2.15f
                ),
                radius = dialR * 2.15f,
                center = Offset(cx, cy)
            )

            // 1. Left Top Arc (MODE AMAN)
            val leftArcPressBoost = if (pressedSector == CyberHaloSector.AMAN) 0.14f else 0f
            drawPath(
                path = leftArcPath,
                brush = Brush.radialGradient(
                    colors = when {
                        leftArcActive && isDark -> listOf(cyan.copy(alpha = 0.24f + leftArcPressBoost), cyan.copy(alpha = 0.42f + leftArcPressBoost))
                        leftArcActive && !isDark -> listOf(cyan.copy(alpha = 0.16f + leftArcPressBoost), cyan.copy(alpha = 0.28f + leftArcPressBoost))
                        isDark -> listOf(Color(0xFF0C1724), Color(0xFF132232))
                        else -> listOf(Color(0xFFEDF3F8), Color(0xFFFFFFFF))
                    },
                    center = Offset(cx, cy),
                    radius = arcOutR
                )
            )
            if (leftArcActive) {
                drawPath(
                    path = leftArcPath,
                    color = cyan.copy(alpha = if (isDark) 0.28f else 0.16f),
                    style = Stroke(width = 5.dp.toPx(), join = StrokeJoin.Round)
                )
                drawPath(
                    path = leftArcPath,
                    color = cyan,
                    style = Stroke(width = 1.8.dp.toPx(), join = StrokeJoin.Round)
                )
            } else {
                drawPath(
                    path = leftArcPath,
                    color = if (isDark) Color(0xFF334E68) else Color(0xFFB8CADB),
                    style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round)
                )
            }

            // 2. Right Top Arc (MODE NORMAL)
            val rightArcPressBoost = if (pressedSector == CyberHaloSector.NORMAL) 0.14f else 0f
            drawPath(
                path = rightArcPath,
                brush = Brush.radialGradient(
                    colors = when {
                        rightArcActive && isDark -> listOf(green.copy(alpha = 0.22f + rightArcPressBoost), green.copy(alpha = 0.40f + rightArcPressBoost))
                        rightArcActive && !isDark -> listOf(green.copy(alpha = 0.15f + rightArcPressBoost), green.copy(alpha = 0.26f + rightArcPressBoost))
                        isDark -> listOf(Color(0xFF0C1724), Color(0xFF132232))
                        else -> listOf(Color(0xFFEDF3F8), Color(0xFFFFFFFF))
                    },
                    center = Offset(cx, cy),
                    radius = arcOutR
                )
            )
            if (rightArcActive) {
                drawPath(
                    path = rightArcPath,
                    color = green.copy(alpha = if (isDark) 0.28f else 0.16f),
                    style = Stroke(width = 5.dp.toPx(), join = StrokeJoin.Round)
                )
                drawPath(
                    path = rightArcPath,
                    color = green,
                    style = Stroke(width = 1.8.dp.toPx(), join = StrokeJoin.Round)
                )
            } else {
                drawPath(
                    path = rightArcPath,
                    color = if (isDark) Color(0xFF334E68) else Color(0xFFB8CADB),
                    style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round)
                )
            }

            // 3. Left Wing (CARI MOTOR — concave radial fade with cyan glow)
            val findPressed = pressedSector == CyberHaloSector.FIND
            val leftWingOuterX = cx - wingOutR
            val leftWingInnerX = cx - wingInR
            drawPath(
                path = leftWingPath,
                brush = Brush.horizontalGradient(
                    colors = if (isDark) {
                        listOf(
                            Color.Transparent,
                            Color(0x30122A3F).copy(alpha = if (findPressed) 0.42f else 0.24f),
                            Color(0xCC132638).copy(alpha = if (findPressed) 0.90f else 0.78f)
                        )
                    } else {
                        listOf(
                            Color.Transparent,
                            cyan.copy(alpha = if (findPressed) 0.18f else 0.08f),
                            cyan.copy(alpha = if (findPressed) 0.26f else 0.16f)
                        )
                    },
                    startX = leftWingOuterX,
                    endX = leftWingInnerX
                )
            )
            drawPath(
                path = leftWingPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFF38BDF8).copy(alpha = if (findPressed) 0.75f else if (isDark) 0.36f else 0.42f),
                        Color(0xFF38BDF8).copy(alpha = if (findPressed) 1f else if (isDark) 0.72f else 0.68f)
                    ),
                    startX = leftWingOuterX,
                    endX = leftWingInnerX
                ),
                style = Stroke(width = if (findPressed) 1.7.dp.toPx() else 1.25.dp.toPx(), join = StrokeJoin.Round)
            )

            // 4. Right Wing (PANASKAN — concave radial fade with warm amber-orange glow)
            val warmActive = actions.warmUpRunning || pressedSector == CyberHaloSector.WARMUP
            val rightWingInnerX = cx + wingInR
            val rightWingOuterX = cx + wingOutR
            drawPath(
                path = rightWingPath,
                brush = Brush.horizontalGradient(
                    colors = if (isDark) {
                        listOf(
                            Color(0xFFE67E22).copy(alpha = if (warmActive) 0.46f else 0.32f),
                            Color(0xFFB45309).copy(alpha = if (warmActive) 0.26f else 0.16f),
                            Color.Transparent
                        )
                    } else {
                        listOf(
                            amber.copy(alpha = if (warmActive) 0.28f else 0.18f),
                            amber.copy(alpha = if (warmActive) 0.12f else 0.08f),
                            Color.Transparent
                        )
                    },
                    startX = rightWingInnerX,
                    endX = rightWingOuterX
                )
            )
            drawPath(
                path = rightWingPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        amber.copy(alpha = if (warmActive) 1f else if (isDark) 0.92f else 0.80f),
                        amber.copy(alpha = if (warmActive) 0.78f else if (isDark) 0.56f else 0.48f),
                        Color.Transparent
                    ),
                    startX = rightWingInnerX,
                    endX = rightWingOuterX
                ),
                style = Stroke(width = if (warmActive) 1.8.dp.toPx() else 1.4.dp.toPx(), join = StrokeJoin.Round)
            )
        }

        // Outside labels for MODE AMAN & MODE NORMAL
        Text(
            text = "MODE AMAN",
            fontFamily = ChakraPetchFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (leftArcActive) cyan else if (isDark) Color(0xFFB8CADB) else Color(0xFF475569),
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 6.dp, top = 14.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestModeAman()
                }
                .padding(horizontal = 4.dp, vertical = 2.dp)
        )
        Text(
            text = "MODE NORMAL",
            fontFamily = ChakraPetchFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (rightArcActive) green else if (isDark) Color(0xFFB8CADB) else Color(0xFF475569),
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 6.dp, top = 14.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestModeNormal()
                }
                .padding(horizontal = 4.dp, vertical = 2.dp)
        )

        // Inside Left Arc: shield icon + AKTIF badge
        val leftIconPos = polarPoint(cx, cy, arcMidR, 224f)
        val iconHalf = with(density) { 8.dp.toPx() }
        Icon(
            painter = painterResource(id = R.drawable.ic_motor_antitheft),
            contentDescription = "Mode Aman",
            tint = if (leftArcActive) cyan else if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
            modifier = Modifier
                .offset { IntOffset((leftIconPos.x - iconHalf).roundToInt(), (leftIconPos.y - iconHalf).roundToInt()) }
                .size(16.dp)
        )
        if (leftArcActive) {
            val leftTextPos = polarPoint(cx, cy, arcMidR, 251f)
            val txtW = with(density) { 15.dp.toPx() }
            val txtH = with(density) { 5.dp.toPx() }
            Text(
                text = "AKTIF",
                fontFamily = ChakraPetchFamily,
                fontSize = 7.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = cyan,
                maxLines = 1,
                modifier = Modifier.offset {
                    IntOffset((leftTextPos.x - txtW).roundToInt(), (leftTextPos.y - txtH).roundToInt())
                }
            )
        }

        // Inside Right Arc: unlock icon + AKTIF badge
        val rightIconPos = polarPoint(cx, cy, arcMidR, 316f)
        Icon(
            painter = painterResource(id = R.drawable.ic_motor_ignition),
            contentDescription = "Mode Normal",
            tint = if (rightArcActive) green else if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
            modifier = Modifier
                .offset { IntOffset((rightIconPos.x - iconHalf).roundToInt(), (rightIconPos.y - iconHalf).roundToInt()) }
                .size(16.dp)
        )
        if (rightArcActive) {
            val rightTextPos = polarPoint(cx, cy, arcMidR, 289f)
            val txtW = with(density) { 15.dp.toPx() }
            val txtH = with(density) { 5.dp.toPx() }
            Text(
                text = "AKTIF",
                fontFamily = ChakraPetchFamily,
                fontSize = 7.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = green,
                maxLines = 1,
                modifier = Modifier.offset {
                    IntOffset((rightTextPos.x - txtW).roundToInt(), (rightTextPos.y - txtH).roundToInt())
                }
            )
        }

        // Inside Left Wing: CARI MOTOR
        val leftWingPos = polarPoint(cx, cy, wingContentR, 172f)
        val wingBoxW = with(density) { 38.dp.toPx() }
        val wingBoxH = with(density) { 20.dp.toPx() }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .width(76.dp)
                .offset { IntOffset((leftWingPos.x - wingBoxW).roundToInt(), (leftWingPos.y - wingBoxH).roundToInt()) }
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_act_find_bike),
                contentDescription = "Cari Motor",
                tint = cyan,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "CARI MOTOR",
                fontFamily = ChakraPetchFamily,
                fontSize = 9.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }

        // Inside Right Wing: PANASKAN
        val rightWingPos = polarPoint(cx, cy, wingContentR, 8f)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .width(76.dp)
                .offset { IntOffset((rightWingPos.x - wingBoxW).roundToInt(), (rightWingPos.y - wingBoxH).roundToInt()) }
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_quick_warmup),
                contentDescription = "Panaskan",
                tint = amber,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = if (actions.warmUpRunning) "PANAS ${actions.warmUpRemainingSeconds}s" else "PANASKAN",
                fontFamily = ChakraPetchFamily,
                fontSize = 9.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }

        // Center Starter Dial (glowing amber-orange neon ring + cyan power icon)
        CyberHaloCenterStarterDial(
            actions = actions,
            palette = palette,
            dialSize = dialDiameter,
            modifier = Modifier.offset {
                IntOffset((cx - dialR).roundToInt(), (cy - dialR).roundToInt())
            }
        )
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
            isActive && isDark -> Color(0xFF0D1B2A)
            isActive && !isDark -> accent.copy(alpha = if (isGlass) 0.18f else 0.12f)
            isDark -> if (isGlass) Color(0x800B1623) else Color(0xFF0C1826)
            else -> if (isGlass) Color(0xA6FFFFFF) else Color(0xFFFFFFFF)
        },
        animationSpec = tween(240),
        label = "keyless_bg_top"
    )
    val bgBottom by animateColorAsState(
        targetValue = when {
            isActive && isDark -> Color(0xFF091420)
            isActive && !isDark -> accent.copy(alpha = if (isGlass) 0.08f else 0.05f)
            isDark -> if (isGlass) Color(0x78070F19) else Color(0xFF08121D)
            else -> if (isGlass) Color(0x94F1F6FC) else Color(0xFFF5F8FC)
        },
        animationSpec = tween(240),
        label = "keyless_bg_bottom"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isActive -> accent.copy(alpha = if (isDark) 0.72f else 0.72f)
            isDark -> if (isGlass) Color.White.copy(alpha = 0.20f) else Color(0xFF22364A)
            else -> if (isGlass) Color(0xFF1E3A5F).copy(alpha = 0.20f) else Color(0xFFD7E2EE)
        },
        animationSpec = tween(240),
        label = "keyless_border"
    )
    val trackColor by animateColorAsState(
        targetValue = if (isActive) {
            accent.copy(alpha = if (isDark) 0.90f else 0.92f)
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
                    if (isActive) accent.copy(alpha = if (isDark) 0.24f else 0.16f)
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
            isActive && isDark -> accent.copy(alpha = if (isGlass) 0.24f else 0.16f)
            isActive && !isDark -> accent.copy(alpha = if (isGlass) 0.20f else 0.12f)
            isDark -> if (isGlass) Color(0x800B1623) else Color(0xFF0E1B28)
            else -> if (isGlass) Color(0xA6FFFFFF) else Color(0xFFFFFFFF)
        },
        animationSpec = tween(240),
        label = "cyber_status_bg_top"
    )
    val bgBottom by animateColorAsState(
        targetValue = when {
            isActive && isDark -> Color(0xFF0A1420)
            isActive && !isDark -> accent.copy(alpha = if (isGlass) 0.08f else 0.05f)
            isDark -> if (isGlass) Color(0x78070F19) else Color(0xFF09131D)
            else -> if (isGlass) Color(0x94F1F6FC) else Color(0xFFF5F8FC)
        },
        animationSpec = tween(240),
        label = "cyber_status_bg_bottom"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) {
            accent.copy(alpha = if (isDark) 0.85f else 0.78f)
        } else if (isDark) {
            if (isGlass) Color.White.copy(alpha = 0.20f) else Color(0xFF22364A)
        } else {
            if (isGlass) Color(0xFF1E3A5F).copy(alpha = 0.20f) else Color(0xFFD7E2EE)
        },
        animationSpec = tween(240),
        label = "cyber_status_border"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isActive) accent else if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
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
                .size(28.dp)
                .clip(CircleShape)
                .background(
                    if (isActive) {
                        Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = if (isDark) 0.40f else 0.24f),
                                accent.copy(alpha = if (isDark) 0.12f else 0.06f),
                                Color.Transparent
                            )
                        )
                    } else {
                        Brush.radialGradient(
                            colors = listOf(
                                if (isDark) Color(0xFF152536) else Color(0xFFE8EFF6),
                                if (isDark) Color(0xFF152536) else Color(0xFFE8EFF6)
                            )
                        )
                    }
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

@Composable
internal fun CyberHaloCompactHorizontalTile(
    title: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    isActive: Boolean,
    palette: MotorCockpitPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = palette.isDark
    val isGlass = palette.isGlassMode
    val shape = RoundedCornerShape(10.dp)

    val bgTop by animateColorAsState(
        targetValue = when {
            isActive && isDark -> accent.copy(alpha = 0.30f)
            isActive && !isDark -> accent.copy(alpha = 0.20f)
            isDark -> if (isGlass) Color(0x800B1623) else Color(0xFF0E1B28)
            else -> if (isGlass) Color(0xA6FFFFFF) else Color(0xFFFFFFFF)
        },
        animationSpec = tween(220),
        label = "cyber_compact_bg_top"
    )
    val bgBottom by animateColorAsState(
        targetValue = when {
            isActive && isDark -> accent.copy(alpha = 0.16f)
            isActive && !isDark -> accent.copy(alpha = 0.10f)
            isDark -> if (isGlass) Color(0x78070F19) else Color(0xFF09131D)
            else -> if (isGlass) Color(0x94F1F6FC) else Color(0xFFF5F8FC)
        },
        animationSpec = tween(220),
        label = "cyber_compact_bg_bottom"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isActive -> accent
            isDark -> if (isGlass) Color.White.copy(alpha = 0.20f) else Color(0xFF22364A)
            else -> if (isGlass) Color(0xFF1E3A5F).copy(alpha = 0.20f) else Color(0xFFD7E2EE)
        },
        animationSpec = tween(220),
        label = "cyber_compact_border"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isActive) accent else if (isDark) Color(0xFF94A3B8) else Color(0xFF334E68),
        animationSpec = tween(200),
        label = "cyber_compact_icon"
    )

    Row(
        modifier = modifier
            .height(36.dp)
            .then(
                if (isActive && isDark) {
                    Modifier.shadow(
                        elevation = 8.dp,
                        shape = shape,
                        ambientColor = accent.copy(alpha = 0.45f),
                        spotColor = accent.copy(alpha = 0.45f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .border(width = if (isActive) 1.4.dp else 1.dp, color = borderColor, shape = shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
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
            fontSize = 9.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}



