package id.sarama.autora.feature.motor

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

internal const val ENGINE_OFF_HOLD_MS = 900L
internal const val STARTER_AUTO_HOLD_MS = 450L
internal const val PANIC_HOLD_MS = 2500L

/** Efek tekan pegas (spring bounce) berbasis GPU graphicsLayer untuk dial utama semua tema Motor. */
internal fun Modifier.motorDialSpringPress(pressed: Boolean): Modifier = composed {
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "motor_dial_spring_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Pengaman keselamatan: bila mesin sedang hidup ([requiresHold] = true), aksi wajib ditahan ±0,9 detik
 * agar sentuhan tak sengaja di layar HP tidak langsung mematikan mesin.
 */
internal fun Modifier.motorHoldWhenRunning(
    requiresHold: Boolean,
    onTrigger: () -> Unit,
    holdMs: Long = ENGINE_OFF_HOLD_MS
): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    val latestHold by rememberUpdatedState(requiresHold)
    val latestTrigger by rememberUpdatedState(onTrigger)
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
                    color = Color(0xFFFFB300).copy(alpha = 0.24f),
                    topLeft = Offset(0f, y),
                    size = Size(size.width, h)
                )
                drawRect(
                    color = Color(0xFFFFB300).copy(alpha = 0.96f),
                    topLeft = Offset(0f, y),
                    size = Size(size.width * progress.value.coerceIn(0f, 1f), h)
                )
            }
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                if (!latestHold) {
                    val up = waitForUpOrCancellation()
                    if (up != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestTrigger()
                    }
                } else {
                    isHolding = true
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val releasedEarly = try {
                        withTimeoutOrNull(holdMs) {
                            waitForUpOrCancellation()
                            true
                        } != null
                    } finally {
                        isHolding = false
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

/**
 * Sentuh singkat memanggil [onTap] (misalnya Cari Motor); tahan selama [holdMs] memanggil
 * [onLongHold] (misalnya Mode Panic 30 detik). Bar progres merah baru muncul setelah jeda
 * singkat agar ketukan biasa tetap bersih tanpa kedipan.
 */
internal fun Modifier.motorTapOrLongHold(
    onTap: () -> Unit,
    onLongHold: () -> Unit,
    holdMs: Long = PANIC_HOLD_MS
): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    val latestTap by rememberUpdatedState(onTap)
    val latestLongHold by rememberUpdatedState(onLongHold)
    val progress = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }

    LaunchedEffect(isHolding) {
        if (isHolding) {
            progress.snapTo(0f)
            val graceMs = 220L
            delay(graceMs)
            val remainingMs = (holdMs - graceMs).coerceAtLeast(100L)
            progress.animateTo(1f, tween(remainingMs.toInt(), easing = LinearEasing))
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
                    color = Color(0xFFFF5252).copy(alpha = 0.24f),
                    topLeft = Offset(0f, y),
                    size = Size(size.width, h)
                )
                drawRect(
                    color = Color(0xFFFF5252).copy(alpha = 0.96f),
                    topLeft = Offset(0f, y),
                    size = Size(size.width * progress.value.coerceIn(0f, 1f), h)
                )
            }
        }
        .pointerInput(holdMs) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                isHolding = true
                var up: PointerInputChange? = null
                val finishedEarly = try {
                    withTimeoutOrNull(holdMs) {
                        up = waitForUpOrCancellation()
                        true
                    } != null
                } finally {
                    isHolding = false
                }
                if (finishedEarly) {
                    if (up != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestTap()
                    }
                } else {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    latestLongHold()
                    waitForUpOrCancellation()
                }
            }
        }
}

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
    val rollingBatteryLow: Boolean get() = state.rollingBatteryLow
    val starterPressed: Boolean get() = state.isStarterPressed
    val batteryVolts: Float? get() = state.batteryVolts
    val tempC: Float? get() = state.tempC
    val isOnline: Boolean get() = state.isOnline
    val isBleActive: Boolean get() = state.isBleActive
    val supportsManualPowerSave: Boolean get() = state.supportsManualPowerSave
    val onToggleAutoStart: () -> Unit get() = callbacks.onToggleKeyless
    val onToggleSilence: () -> Unit get() = callbacks.onToggleSilence
    val onToggleVibrationSensor: () -> Unit get() = callbacks.onToggleVibration
    val onOpenWarmUpSheet: () -> Unit get() = callbacks.onOpenWarmUp
    val onRequestPowerSave: () -> Unit get() = callbacks.onRequestPowerSave
    val onToggleValetMode: () -> Unit get() = callbacks.onToggleValetMode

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

    val centerSubLabel: String?
        get() = when (centerStage) {
            CenterDialStage.READY_STARTER -> "TAHAN: START"
            CenterDialStage.KONTAK_OFF -> "TAHAN 1 DTK"
            else -> null
        }

    @get:DrawableRes
    val centerIconRes: Int
        get() = when (centerStage) {
            CenterDialStage.KONTAK_OFF -> R.drawable.ic_hud_power_off
            else -> R.drawable.ic_motor_start
        }
}

// ============================================================================
// SHARED SECTION HEADER & CORNER ENUM
// ============================================================================

internal fun formatMotorWarmUpLabel(remainingSeconds: Int): String {
    val safe = remainingSeconds.coerceAtLeast(0)
    return String.format(java.util.Locale.US, "AKTIF %d:%02d", safe / 60, safe % 60)
}

internal enum class CutoutCorner { BOTTOM_END, BOTTOM_START, TOP_END, TOP_START }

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

internal fun buildRoundedAnnularSectorPath(
    cx: Float,
    cy: Float,
    innerR: Float,
    outerR: Float,
    startAngleDeg: Float,
    sweepAngleDeg: Float,
    cornerR: Float
): Path = Path().apply {
    val safeOuter = outerR.coerceAtLeast(innerR + 2f)
    val safeInner = innerR.coerceAtLeast(1f)
    val r = cornerR.coerceIn(0f, (safeOuter - safeInner) * 0.42f)
    val endAngleDeg = startAngleDeg + sweepAngleDeg
    val dOutDeg = Math.toDegrees((r / safeOuter).toDouble()).toFloat().coerceAtMost(sweepAngleDeg * 0.35f)
    val dInDeg = Math.toDegrees((r / safeInner).toDouble()).toFloat().coerceAtMost(sweepAngleDeg * 0.35f)

    val outerRect = Rect(cx - safeOuter, cy - safeOuter, cx + safeOuter, cy + safeOuter)
    val innerRect = Rect(cx - safeInner, cy - safeInner, cx + safeInner, cy + safeInner)

    val startOuterIn = polarPoint(cx, cy, safeOuter - r, startAngleDeg)
    val startOuterCorner = polarPoint(cx, cy, safeOuter, startAngleDeg)
    val startOuterArc = polarPoint(cx, cy, safeOuter, startAngleDeg + dOutDeg)

    val endOuterCorner = polarPoint(cx, cy, safeOuter, endAngleDeg)
    val endOuterIn = polarPoint(cx, cy, safeOuter - r, endAngleDeg)

    val endInnerOut = polarPoint(cx, cy, safeInner + r, endAngleDeg)
    val endInnerCorner = polarPoint(cx, cy, safeInner, endAngleDeg)
    val endInnerArc = polarPoint(cx, cy, safeInner, endAngleDeg - dInDeg)

    val startInnerCorner = polarPoint(cx, cy, safeInner, startAngleDeg)
    val startInnerOut = polarPoint(cx, cy, safeInner + r, startAngleDeg)

    moveTo(startOuterArc.x, startOuterArc.y)
    arcTo(outerRect, startAngleDeg + dOutDeg, (sweepAngleDeg - 2f * dOutDeg).coerceAtLeast(0.5f), false)
    quadraticTo(endOuterCorner.x, endOuterCorner.y, endOuterIn.x, endOuterIn.y)
    lineTo(endInnerOut.x, endInnerOut.y)
    quadraticTo(endInnerCorner.x, endInnerCorner.y, endInnerArc.x, endInnerArc.y)
    arcTo(innerRect, endAngleDeg - dInDeg, -(sweepAngleDeg - 2f * dInDeg).coerceAtLeast(0.5f), false)
    quadraticTo(startInnerCorner.x, startInnerCorner.y, startInnerOut.x, startInnerOut.y)
    lineTo(startOuterIn.x, startOuterIn.y)
    quadraticTo(startOuterCorner.x, startOuterCorner.y, startOuterArc.x, startOuterArc.y)
    close()
}

internal fun buildRoundedConcaveRectPath(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    cx: Float,
    cy: Float,
    cutR: Float,
    outerR: Float,
    tipR: Float,
    corner: CutoutCorner
): Path = Path().apply {
    val w = (right - left).coerceAtLeast(4f)
    val h = (bottom - top).coerceAtLeast(4f)
    val r = outerR.coerceIn(0f, minOf(w, h) * 0.42f)
    val safeCutR = cutR.coerceAtLeast(2f)
    val cutRect = Rect(cx - safeCutR, cy - safeCutR, cx + safeCutR, cy + safeCutR)

    when (corner) {
        CutoutCorner.BOTTOM_END -> {
            val dx = (cx - right).coerceIn(0f, safeCutR - 1f)
            val dy = (cy - bottom).coerceIn(0f, safeCutR - 1f)
            val yRight = cy - kotlin.math.sqrt((safeCutR * safeCutR - dx * dx).coerceAtLeast(0f))
            val xBot = cx - kotlin.math.sqrt((safeCutR * safeCutR - dy * dy).coerceAtLeast(0f))
            val startAng = Math.toDegrees(kotlin.math.atan2((yRight - cy).toDouble(), (right - cx).toDouble())).toFloat()
            val endAng = Math.toDegrees(kotlin.math.atan2((bottom - cy).toDouble(), (xBot - cx).toDouble())).toFloat()
            val rawSweep = endAng - startAng // expected negative (e.g. -65 deg)
            val absSweep = kotlin.math.abs(rawSweep)
            val safeTip = tipR.coerceIn(0f, minOf(absSweep * 0.3f * (safeCutR * PI.toFloat() / 180f), (yRight - top - r).coerceAtLeast(0f), (xBot - left - r).coerceAtLeast(0f)))
            val dTip = Math.toDegrees((safeTip / safeCutR).toDouble()).toFloat().coerceAtMost((absSweep * 0.30f).coerceAtLeast(0f))
            val sweepStart = startAng - dTip
            val sweepEnd = endAng + dTip
            val arcStartPt = polarPoint(cx, cy, safeCutR, sweepStart)

            moveTo(left + r, top)
            lineTo(right - r, top)
            quadraticTo(right, top, right, top + r)
            lineTo(right, (yRight - safeTip).coerceAtLeast(top + r))
            quadraticTo(right, yRight, arcStartPt.x, arcStartPt.y)
            arcTo(cutRect, sweepStart, sweepEnd - sweepStart, false)
            quadraticTo(xBot, bottom, (xBot - safeTip).coerceAtLeast(left + r), bottom)
            lineTo(left + r, bottom)
            quadraticTo(left, bottom, left, bottom - r)
            lineTo(left, top + r)
            quadraticTo(left, top, left + r, top)
        }
        CutoutCorner.BOTTOM_START -> {
            val dx = (left - cx).coerceIn(0f, safeCutR - 1f)
            val dy = (cy - bottom).coerceIn(0f, safeCutR - 1f)
            val xBot = cx + kotlin.math.sqrt((safeCutR * safeCutR - dy * dy).coerceAtLeast(0f))
            val yLeft = cy - kotlin.math.sqrt((safeCutR * safeCutR - dx * dx).coerceAtLeast(0f))
            val startAng = Math.toDegrees(kotlin.math.atan2((bottom - cy).toDouble(), (xBot - cx).toDouble())).toFloat()
            val endAng = Math.toDegrees(kotlin.math.atan2((yLeft - cy).toDouble(), (left - cx).toDouble())).toFloat()
            val absSweep = kotlin.math.abs(endAng - startAng)
            val safeTip = tipR.coerceIn(0f, minOf(absSweep * 0.3f * (safeCutR * PI.toFloat() / 180f), (right - r - xBot).coerceAtLeast(0f), (yLeft - top - r).coerceAtLeast(0f)))
            val dTip = Math.toDegrees((safeTip / safeCutR).toDouble()).toFloat().coerceAtMost((absSweep * 0.30f).coerceAtLeast(0f))
            val sweepStart = startAng - dTip
            val sweepEnd = endAng + dTip
            val arcStartPt = polarPoint(cx, cy, safeCutR, sweepStart)

            moveTo(left + r, top)
            lineTo(right - r, top)
            quadraticTo(right, top, right, top + r)
            lineTo(right, bottom - r)
            quadraticTo(right, bottom, right - r, bottom)
            lineTo((xBot + safeTip).coerceAtMost(right - r), bottom)
            quadraticTo(xBot, bottom, arcStartPt.x, arcStartPt.y)
            arcTo(cutRect, sweepStart, sweepEnd - sweepStart, false)
            quadraticTo(left, yLeft, left, (yLeft - safeTip).coerceAtLeast(top + r))
            lineTo(left, top + r)
            quadraticTo(left, top, left + r, top)
        }
        CutoutCorner.TOP_END -> {
            val dx = (cx - right).coerceIn(0f, safeCutR - 1f)
            val dy = (top - cy).coerceIn(0f, safeCutR - 1f)
            val xTop = cx - kotlin.math.sqrt((safeCutR * safeCutR - dy * dy).coerceAtLeast(0f))
            val yRight = cy + kotlin.math.sqrt((safeCutR * safeCutR - dx * dx).coerceAtLeast(0f))
            val startAng = Math.toDegrees(kotlin.math.atan2((top - cy).toDouble(), (xTop - cx).toDouble())).toFloat()
            val endAng = Math.toDegrees(kotlin.math.atan2((yRight - cy).toDouble(), (right - cx).toDouble())).toFloat()
            val absSweep = kotlin.math.abs(endAng - startAng)
            val safeTip = tipR.coerceIn(0f, minOf(absSweep * 0.3f * (safeCutR * PI.toFloat() / 180f), (xTop - left - r).coerceAtLeast(0f), (bottom - r - yRight).coerceAtLeast(0f)))
            val dTip = Math.toDegrees((safeTip / safeCutR).toDouble()).toFloat().coerceAtMost((absSweep * 0.30f).coerceAtLeast(0f))
            val sweepStart = startAng - dTip
            val sweepEnd = endAng + dTip
            val arcStartPt = polarPoint(cx, cy, safeCutR, sweepStart)

            moveTo(left + r, top)
            lineTo((xTop - safeTip).coerceAtLeast(left + r), top)
            quadraticTo(xTop, top, arcStartPt.x, arcStartPt.y)
            arcTo(cutRect, sweepStart, sweepEnd - sweepStart, false)
            quadraticTo(right, yRight, right, (yRight + safeTip).coerceAtMost(bottom - r))
            lineTo(right, bottom - r)
            quadraticTo(right, bottom, right - r, bottom)
            lineTo(left + r, bottom)
            quadraticTo(left, bottom, left, bottom - r)
            lineTo(left, top + r)
            quadraticTo(left, top, left + r, top)
        }
        CutoutCorner.TOP_START -> {
            val dx = (left - cx).coerceIn(0f, safeCutR - 1f)
            val dy = (top - cy).coerceIn(0f, safeCutR - 1f)
            val yLeft = cy + kotlin.math.sqrt((safeCutR * safeCutR - dx * dx).coerceAtLeast(0f))
            val xTop = cx + kotlin.math.sqrt((safeCutR * safeCutR - dy * dy).coerceAtLeast(0f))
            val startAng = Math.toDegrees(kotlin.math.atan2((yLeft - cy).toDouble(), (left - cx).toDouble())).toFloat()
            val endAng = Math.toDegrees(kotlin.math.atan2((top - cy).toDouble(), (xTop - cx).toDouble())).toFloat()
            val absSweep = kotlin.math.abs(endAng - startAng)
            val safeTip = tipR.coerceIn(0f, minOf(absSweep * 0.3f * (safeCutR * PI.toFloat() / 180f), (bottom - r - yLeft).coerceAtLeast(0f), (right - r - xTop).coerceAtLeast(0f)))
            val dTip = Math.toDegrees((safeTip / safeCutR).toDouble()).toFloat().coerceAtMost((absSweep * 0.30f).coerceAtLeast(0f))
            val sweepStart = startAng - dTip
            val sweepEnd = endAng + dTip
            val arcStartPt = polarPoint(cx, cy, safeCutR, sweepStart)

            moveTo((xTop + safeTip).coerceAtMost(right - r), top)
            lineTo(right - r, top)
            quadraticTo(right, top, right, top + r)
            lineTo(right, bottom - r)
            quadraticTo(right, bottom, right - r, bottom)
            lineTo(left + r, bottom)
            quadraticTo(left, bottom, left, bottom - r)
            lineTo(left, (yLeft + safeTip).coerceAtMost(bottom - r))
            quadraticTo(left, yLeft, arcStartPt.x, arcStartPt.y)
            arcTo(cutRect, sweepStart, sweepEnd - sweepStart, false)
            quadraticTo(xTop, top, (xTop + safeTip).coerceAtMost(right - r), top)
        }
    }
    close()
}

internal fun normalizeAngle360(rawDeg: Double): Float {
    var a = rawDeg % 360.0
    if (a < 0.0) a += 360.0
    return a.toFloat()
}

private enum class StarterHoldPhase {
    IDLE,
    CHARGING,
    CRANKING
}

@Composable
internal fun rememberOneButtonDialModifier(
    actions: MotorCockpitBindings,
    ringInsetRatio: Float = 0.065f
): Modifier {
    val haptic = LocalHapticFeedback.current
    val latestIgnitionOn by rememberUpdatedState(actions.ignitionOn)
    val latestEngineStarted by rememberUpdatedState(actions.engineStarted)
    val latestOnline by rememberUpdatedState(actions.state.isOnline)
    val latestToggleIgnition by rememberUpdatedState(actions.callbacks.onToggleIgnition)
    val latestIgnitionOff by rememberUpdatedState(actions.callbacks.onIgnitionOff)
    val latestDirectStart by rememberUpdatedState(actions.callbacks.onDirectStart)

    var holdPhase by remember { mutableStateOf(StarterHoldPhase.IDLE) }
    val effectivePhase = when {
        actions.starterPressed -> StarterHoldPhase.CRANKING
        else -> holdPhase
    }
    val holdProgress = remember { Animatable(0f) }
    val shockwave = remember { Animatable(0f) }
    var shockwaveTrigger by remember { mutableStateOf(0) }
    val ringAlpha by animateFloatAsState(
        targetValue = if (effectivePhase == StarterHoldPhase.IDLE) 0f else 1f,
        animationSpec = tween(durationMillis = if (effectivePhase == StarterHoldPhase.IDLE) 180 else 90),
        label = "starter_hold_ring_alpha"
    )

    LaunchedEffect(shockwaveTrigger) {
        if (shockwaveTrigger > 0) {
            shockwave.snapTo(0.01f)
            shockwave.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 560, easing = androidx.compose.animation.core.FastOutSlowInEasing)
            )
            shockwave.snapTo(0f)
        }
    }

    LaunchedEffect(effectivePhase) {
        when (effectivePhase) {
            StarterHoldPhase.IDLE -> {
                holdProgress.snapTo(0f)
            }
            StarterHoldPhase.CHARGING -> {
                holdProgress.snapTo(0f)
                val chargeMs = if (actions.engineStarted) ENGINE_OFF_HOLD_MS.toInt() else STARTER_AUTO_HOLD_MS.toInt()
                holdProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = chargeMs, easing = LinearEasing)
                )
            }
            StarterHoldPhase.CRANKING -> {
                holdProgress.snapTo(0.08f)
                holdProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 2400, easing = LinearEasing)
                )
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            holdPhase = StarterHoldPhase.IDLE
        }
    }

    return Modifier
        .drawWithContent {
            drawContent()
            val sw = shockwave.value
            if (sw in 0.01f..0.99f) {
                val baseR = (size.minDimension / 2f) * (1f - ringInsetRatio).coerceIn(0.60f, 0.96f)
                val swR = baseR * (0.94f + sw * 0.42f)
                val swAlpha = (1f - sw) * 0.72f
                drawCircle(
                    color = Color(0xFF00E676).copy(alpha = swAlpha),
                    radius = swR,
                    center = Offset(size.width / 2f, size.height / 2f),
                    style = Stroke(width = (3.4.dp.toPx() * (1f - sw * 0.55f)).coerceAtLeast(1f))
                )
            }
            if (ringAlpha > 0.01f) {
                val radius = (size.minDimension / 2f) * (1f - ringInsetRatio).coerceIn(0.60f, 0.96f)
                val center = Offset(size.width / 2f, size.height / 2f)
                val topLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)
                val progress = holdProgress.value.coerceIn(0f, 1f)
                val sweep = (progress * 360f).coerceAtLeast(10f)
                val isCranking = effectivePhase == StarterHoldPhase.CRANKING
                val activeColor = if (isCranking) Color(0xFF00E676) else Color(0xFFFFB300)
                val trackStroke = 3.2.dp.toPx()

                // Subtle OEM track
                drawCircle(
                    color = activeColor.copy(alpha = 0.18f * ringAlpha),
                    radius = radius,
                    center = center,
                    style = Stroke(width = trackStroke)
                )
                // Soft luminous halo underlay
                drawArc(
                    color = activeColor.copy(alpha = 0.30f * ringAlpha),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = trackStroke * 2.1f, cap = StrokeCap.Round)
                )
                // Crisp OEM progress arc
                drawArc(
                    color = activeColor.copy(alpha = 0.96f * ringAlpha),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = trackStroke, cap = StrokeCap.Round)
                )
                // Metallic sweep shimmer sliding along active arc edge
                drawArc(
                    color = Color.White.copy(alpha = 0.52f * ringAlpha),
                    startAngle = (-90f + sweep - 48f),
                    sweepAngle = 48f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = trackStroke * 0.85f, cap = StrokeCap.Round)
                )
                // Bright tip dot on leading edge
                val endRad = (-90.0 + sweep) * PI / 180.0
                val tip = Offset(
                    x = center.x + (cos(endRad) * radius).toFloat(),
                    y = center.y + (sin(endRad) * radius).toFloat()
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.92f * ringAlpha),
                    radius = 2.6.dp.toPx(),
                    center = tip
                )
            }
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                val ignOn = latestIgnitionOn
                val engOn = latestEngineStarted
                val online = latestOnline
                when {
                    !ignOn -> {
                        val up = waitForUpOrCancellation()
                        if (up != null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            shockwaveTrigger++
                            latestToggleIgnition()
                        }
                    }
                    engOn -> {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (online) {
                            holdPhase = StarterHoldPhase.CHARGING
                        }
                        val releasedEarly = withTimeoutOrNull(ENGINE_OFF_HOLD_MS) {
                            waitForUpOrCancellation()
                            true
                        } != null
                        holdPhase = StarterHoldPhase.IDLE
                        if (!releasedEarly) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            shockwaveTrigger++
                            latestIgnitionOff()
                            waitForUpOrCancellation()
                        }
                    }
                    else -> {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (online) {
                            holdPhase = StarterHoldPhase.CHARGING
                        }
                        var upBeforeHold: PointerInputChange? = null
                        val endedEarly = withTimeoutOrNull(STARTER_AUTO_HOLD_MS) {
                            upBeforeHold = waitForUpOrCancellation()
                            true
                        } != null
                        holdPhase = StarterHoldPhase.IDLE
                        if (endedEarly) {
                            if (upBeforeHold != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                shockwaveTrigger++
                                latestIgnitionOff()
                            }
                        } else {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            shockwaveTrigger++
                            latestDirectStart()
                            waitForUpOrCancellation()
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
            .motorDialSpringPress(actions.starterPressed)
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
                modifier = Modifier.size(25.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = actions.centerLabel,
                fontFamily = ChakraPetchFamily,
                fontSize = 10.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
                letterSpacing = 0.3.sp,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            actions.centerSubLabel?.let { sub ->
                Text(
                    text = sub,
                    fontFamily = ChakraPetchFamily,
                    fontSize = 6.5.sp,
                    lineHeight = 7.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = dangerAccent.copy(alpha = 0.88f),
                    letterSpacing = 0.2.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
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
    val latestPanicAlarm by rememberUpdatedState(actions.callbacks.onPanicAlarm)
    val latestWarmUp by rememberUpdatedState(actions.onOpenWarmUpSheet)
    val latestEngineStarted by rememberUpdatedState(actions.engineStarted)

    val cyan = if (isDark) Color(0xFF00E5FF) else Color(0xFF0284C7)
    val green = palette.neonGreen
    val amber = if (isDark) Color(0xFFFF9800) else Color(0xFFD97706)
    val leftArcActive = actions.lockAman
    val rightArcActive = !actions.lockAman

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(178.dp)
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val cx = widthPx * 0.50f
        val cy = with(density) { 94.dp.toPx() }

        val dialDiameter = 100.dp
        val dialR = with(density) { (dialDiameter / 2f).toPx() }
        val arcInR = dialR + with(density) { 8.dp.toPx() }
        val arcOutR = dialR + with(density) { 34.dp.toPx() }
        val arcMidR = (arcInR + arcOutR) * 0.5f
        val arcCornerR = with(density) { 10.dp.toPx() }

        val wingInR = dialR + with(density) { 8.dp.toPx() }
        val wingOutR = minOf(widthPx * 0.49f, dialR + with(density) { 98.dp.toPx() })
        val wingContentR = dialR + with(density) { 45.dp.toPx() }
        val wingCornerR = with(density) { 12.dp.toPx() }

        val leftArcStart = 206f
        val arcSweep = 58f
        val rightArcStart = 276f
        val leftWingStart = 150f
        val wingSweep = 48f
        val rightWingStart = -18f // 342..390 (mod 360)

        val leftArcPath = remember(cx, cy, arcInR, arcOutR, arcCornerR) {
            buildRoundedAnnularSectorPath(cx, cy, arcInR, arcOutR, leftArcStart, arcSweep, arcCornerR)
        }
        val rightArcPath = remember(cx, cy, arcInR, arcOutR, arcCornerR) {
            buildRoundedAnnularSectorPath(cx, cy, arcInR, arcOutR, rightArcStart, arcSweep, arcCornerR)
        }
        val leftWingPath = remember(cx, cy, wingInR, wingOutR, wingCornerR) {
            buildRoundedAnnularSectorPath(cx, cy, wingInR, wingOutR, leftWingStart, wingSweep, wingCornerR)
        }
        val rightWingPath = remember(cx, cy, wingInR, wingOutR, wingCornerR) {
            buildRoundedAnnularSectorPath(cx, cy, wingInR, wingOutR, rightWingStart, wingSweep, wingCornerR)
        }

        // Canvas layer: concentric rounded arcs, concave radial fade wings & ambient glow
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(cx, cy, arcInR, arcOutR, wingInR, wingOutR) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val offset = down.position
                        val dx = offset.x - cx
                        val dy = offset.y - cy
                        val dist = hypot(dx, dy)
                        val deg = normalizeAngle360(atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI)
                        val sector = when {
                            dist in arcInR..arcOutR && deg in leftArcStart..(leftArcStart + arcSweep) -> CyberHaloSector.AMAN
                            dist in arcInR..arcOutR && deg in rightArcStart..(rightArcStart + arcSweep) -> CyberHaloSector.NORMAL
                            dist in wingInR..wingOutR && deg in leftWingStart..(leftWingStart + wingSweep) -> CyberHaloSector.FIND
                            dist in wingInR..wingOutR && (deg >= 342f || deg <= 30f) -> CyberHaloSector.WARMUP
                            else -> null
                        }
                        pressedSector = sector
                        try {
                            if (sector == CyberHaloSector.AMAN && latestEngineStarted) {
                                val releasedEarly = withTimeoutOrNull(ENGINE_OFF_HOLD_MS) {
                                    waitForUpOrCancellation()
                                    true
                                } != null
                                if (!releasedEarly) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    latestModeAman()
                                    waitForUpOrCancellation()
                                }
                            } else if (sector == CyberHaloSector.FIND) {
                                var up: PointerInputChange? = null
                                val finishedEarly = withTimeoutOrNull(PANIC_HOLD_MS) {
                                    up = waitForUpOrCancellation()
                                    true
                                } != null
                                if (finishedEarly) {
                                    if (up != null) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        latestFindMotor()
                                    }
                                } else {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    latestPanicAlarm()
                                    waitForUpOrCancellation()
                                }
                            } else {
                                val up = waitForUpOrCancellation()
                                if (up != null) {
                                    when (sector) {
                                        CyberHaloSector.AMAN -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestModeAman()
                                        }
                                        CyberHaloSector.NORMAL -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestModeNormal()
                                        }
                                        CyberHaloSector.FIND -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestFindMotor()
                                        }
                                        CyberHaloSector.WARMUP -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestWarmUp()
                                        }
                                        null -> Unit
                                    }
                                }
                            }
                        } finally {
                            pressedSector = null
                        }
                    }
                }
        ) {
            // Soft central ambient glow behind the radial cluster
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        cyan.copy(alpha = if (isDark) 0.16f else 0.09f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = dialR * 2.2f
                ),
                radius = dialR * 2.2f,
                center = Offset(cx, cy)
            )

            // 1. Left Top Arc (MODE AMAN)
            val leftArcPressBoost = if (pressedSector == CyberHaloSector.AMAN) 0.14f else 0f
            drawPath(
                path = leftArcPath,
                brush = Brush.radialGradient(
                    colors = when {
                        leftArcActive && isDark -> listOf(cyan.copy(alpha = 0.22f + leftArcPressBoost), cyan.copy(alpha = 0.44f + leftArcPressBoost))
                        leftArcActive && !isDark -> listOf(cyan.copy(alpha = 0.16f + leftArcPressBoost), cyan.copy(alpha = 0.28f + leftArcPressBoost))
                        isDark -> listOf(Color(0xFF0C1724), Color(0xFF152536))
                        else -> listOf(Color(0xFFEDF3F8), Color(0xFFFFFFFF))
                    },
                    center = Offset(cx, cy),
                    radius = arcOutR
                )
            )
            // Subtle top-edge specular sheen
            drawPath(
                path = leftArcPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = if (isDark) 0.16f else 0.45f), Color.Transparent),
                    startY = cy - arcOutR,
                    endY = cy - arcInR * 0.4f
                ),
                style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round)
            )
            if (leftArcActive) {
                drawPath(
                    path = leftArcPath,
                    color = cyan.copy(alpha = if (isDark) 0.30f else 0.16f),
                    style = Stroke(width = 5.5.dp.toPx(), join = StrokeJoin.Round)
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
                        rightArcActive && isDark -> listOf(green.copy(alpha = 0.22f + rightArcPressBoost), green.copy(alpha = 0.42f + rightArcPressBoost))
                        rightArcActive && !isDark -> listOf(green.copy(alpha = 0.15f + rightArcPressBoost), green.copy(alpha = 0.26f + rightArcPressBoost))
                        isDark -> listOf(Color(0xFF0C1724), Color(0xFF152536))
                        else -> listOf(Color(0xFFEDF3F8), Color(0xFFFFFFFF))
                    },
                    center = Offset(cx, cy),
                    radius = arcOutR
                )
            )
            drawPath(
                path = rightArcPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = if (isDark) 0.16f else 0.45f), Color.Transparent),
                    startY = cy - arcOutR,
                    endY = cy - arcInR * 0.4f
                ),
                style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round)
            )
            if (rightArcActive) {
                drawPath(
                    path = rightArcPath,
                    color = green.copy(alpha = if (isDark) 0.30f else 0.16f),
                    style = Stroke(width = 5.5.dp.toPx(), join = StrokeJoin.Round)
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

            // 3. Left Wing (CARI MOTOR — cool dark-slate/cyan glass radial fade)
            val findPressed = pressedSector == CyberHaloSector.FIND
            val leftWingOuterX = cx - wingOutR
            val leftWingInnerX = cx - wingInR
            drawPath(
                path = leftWingPath,
                brush = Brush.horizontalGradient(
                    colors = if (isDark) {
                        listOf(
                            Color.Transparent,
                            Color(0xFF12283C).copy(alpha = if (findPressed) 0.46f else 0.28f),
                            Color(0xFF173147).copy(alpha = if (findPressed) 0.92f else 0.80f)
                        )
                    } else {
                        listOf(
                            Color.Transparent,
                            cyan.copy(alpha = if (findPressed) 0.18f else 0.08f),
                            cyan.copy(alpha = if (findPressed) 0.28f else 0.16f)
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
                        Color(0xFF38BDF8).copy(alpha = if (findPressed) 0.78f else if (isDark) 0.36f else 0.42f),
                        Color(0xFF7DD3FC).copy(alpha = if (findPressed) 1f else if (isDark) 0.78f else 0.70f)
                    ),
                    startX = leftWingOuterX,
                    endX = leftWingInnerX
                ),
                style = Stroke(width = if (findPressed) 1.7.dp.toPx() else 1.3.dp.toPx(), join = StrokeJoin.Round)
            )

            // 4. Right Wing (PANASKAN — matches cool dark-slate/cyan standby in ref; amber ONLY when active/pressed)
            val warmLit = actions.warmUpRunning || pressedSector == CyberHaloSector.WARMUP
            val rightWingInnerX = cx + wingInR
            val rightWingOuterX = cx + wingOutR
            drawPath(
                path = rightWingPath,
                brush = Brush.horizontalGradient(
                    colors = when {
                        warmLit && isDark -> listOf(
                            amber.copy(alpha = 0.46f),
                            Color(0xFFB45309).copy(alpha = 0.24f),
                            Color.Transparent
                        )
                        warmLit -> listOf(
                            amber.copy(alpha = 0.28f),
                            amber.copy(alpha = 0.12f),
                            Color.Transparent
                        )
                        isDark -> listOf(
                            Color(0xFF173147).copy(alpha = 0.80f),
                            Color(0xFF12283C).copy(alpha = 0.28f),
                            Color.Transparent
                        )
                        else -> listOf(
                            cyan.copy(alpha = 0.16f),
                            cyan.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    },
                    startX = rightWingInnerX,
                    endX = rightWingOuterX
                )
            )
            if (warmLit) {
                drawPath(
                    path = rightWingPath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(amber.copy(alpha = 0.42f), amber.copy(alpha = 0.16f), Color.Transparent),
                        startX = rightWingInnerX,
                        endX = rightWingOuterX
                    ),
                    style = Stroke(width = 4.5.dp.toPx(), join = StrokeJoin.Round)
                )
            }
            drawPath(
                path = rightWingPath,
                brush = Brush.horizontalGradient(
                    colors = if (warmLit) {
                        listOf(amber, amber.copy(alpha = 0.72f), Color.Transparent)
                    } else {
                        listOf(
                            Color(0xFF7DD3FC).copy(alpha = if (isDark) 0.78f else 0.70f),
                            Color(0xFF38BDF8).copy(alpha = if (isDark) 0.36f else 0.42f),
                            Color.Transparent
                        )
                    },
                    startX = rightWingInnerX,
                    endX = rightWingOuterX
                ),
                style = Stroke(width = if (warmLit) 1.8.dp.toPx() else 1.3.dp.toPx(), join = StrokeJoin.Round)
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
                .padding(start = 4.dp, top = 8.dp)
                .clip(RoundedCornerShape(6.dp))
                .motorHoldWhenRunning(
                    requiresHold = actions.engineStarted,
                    onTrigger = latestModeAman
                )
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
                .padding(end = 4.dp, top = 8.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestModeNormal()
                }
                .padding(horizontal = 4.dp, vertical = 2.dp)
        )

        // Inside Left Arc: centered shield icon (no definition/AKTIF badge)
        val leftIconPos = polarPoint(cx, cy, arcMidR, 235.5f)
        val iconHalf = with(density) { 8.5.dp.toPx() }
        Icon(
            painter = painterResource(id = R.drawable.ic_motor_antitheft),
            contentDescription = "Mode Aman",
            tint = if (leftArcActive) cyan else if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
            modifier = Modifier
                .offset { IntOffset((leftIconPos.x - iconHalf).roundToInt(), (leftIconPos.y - iconHalf).roundToInt()) }
                .size(17.dp)
        )

        // Inside Right Arc: centered unlock icon (no definition/AKTIF badge)
        val rightIconPos = polarPoint(cx, cy, arcMidR, 304.5f)
        Icon(
            painter = painterResource(id = R.drawable.ic_motor_ignition),
            contentDescription = "Mode Normal",
            tint = if (rightArcActive) green else if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
            modifier = Modifier
                .offset { IntOffset((rightIconPos.x - iconHalf).roundToInt(), (rightIconPos.y - iconHalf).roundToInt()) }
                .size(17.dp)
        )

        // Inside Left Wing: CARI MOTOR
        val leftWingPos = polarPoint(cx, cy, wingContentR, 174f)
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
        val rightWingPos = polarPoint(cx, cy, wingContentR, 6f)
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
                tint = if (actions.warmUpRunning || pressedSector == CyberHaloSector.WARMUP) amber else cyan,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = if (actions.warmUpRunning) formatMotorWarmUpLabel(actions.warmUpRemainingSeconds) else "PANASKAN",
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
    val haptic = LocalHapticFeedback.current
    val accent = palette.neonCyan
    val cardShape = RoundedCornerShape(14.dp)

    val bgTop by animateColorAsState(
        targetValue = when {
            isActive && isDark -> accent.copy(alpha = if (isGlass) 0.28f else 0.20f)
            isActive && !isDark -> accent.copy(alpha = if (isGlass) 0.20f else 0.14f)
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
            isActive -> accent.copy(alpha = 0.90f)
            isDark -> if (isGlass) Color.White.copy(alpha = 0.20f) else Color(0xFF22364A)
            else -> if (isGlass) Color(0xFF1E3A5F).copy(alpha = 0.20f) else Color(0xFFD7E2EE)
        },
        animationSpec = tween(240),
        label = "keyless_border"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isActive) accent else if (isDark) Color(0xFF94A3B8) else Color(0xFF334E68),
        animationSpec = tween(220),
        label = "keyless_icon"
    )
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.982f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
        label = "keyless_press_scale"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .alpha(if (enabled) 1f else 0.45f)
            .then(
                if (isActive && isDark) {
                    Modifier.shadow(
                        elevation = 8.dp,
                        shape = cardShape,
                        ambientColor = accent.copy(alpha = 0.36f),
                        spotColor = accent.copy(alpha = 0.36f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(cardShape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .border(width = if (isActive) 1.4.dp else 1.dp, color = borderColor, shape = cardShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_act_autostart),
            contentDescription = "KEYLESS",
            tint = iconTint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "KEYLESS",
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

