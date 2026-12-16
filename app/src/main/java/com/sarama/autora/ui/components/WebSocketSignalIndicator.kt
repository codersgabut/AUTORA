package com.sarama.autora.ui.components

import androidx.compose.animation.animateColor
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sarama.autora.ui.theme.StatusDangerLight
import com.sarama.autora.ui.theme.StatusDangerSoft
import com.sarama.autora.ui.theme.StatusInfo
import com.sarama.autora.ui.theme.StatusInfoLight
import com.sarama.autora.ui.theme.StatusOnlineBright
import com.sarama.autora.ui.theme.StatusOnlineLight
import com.sarama.autora.ui.theme.StatusWarningBright
import com.sarama.autora.ui.theme.StatusWarningLight
import com.sarama.autora.ui.theme.isCockpitDarkTheme
import kotlin.math.abs

enum class WsSignalTier(val label: String) {
    STRONG("Kuat"),
    WEAK("Lemah"),
    DISCONNECTED("Terputus")
}

@Immutable
data class WsSignalStatus(
    val tier: WsSignalTier,
    val bars: Int,
    val isWebSocketLive: Boolean,
    val isReconnecting: Boolean,
    val isScanning: Boolean = false,
    val rssiDbm: Int?,
    val latencyMs: Long?,
    val statusLabel: String,
    val detailLabel: String
)

fun resolveWsSignalStatus(
    isWebSocketConnected: Boolean,
    isModuleConnected: Boolean,
    isReconnecting: Boolean,
    moduleRssi: Int?,
    latencyMs: Long?,
    isScanning: Boolean = false
): WsSignalStatus {
    if (isScanning) {
        return WsSignalStatus(
            tier = WsSignalTier.DISCONNECTED,
            bars = 0,
            isWebSocketLive = false,
            isReconnecting = true,
            isScanning = true,
            rssiDbm = moduleRssi,
            latencyMs = latencyMs,
            statusLabel = "Mencari",
            detailLabel = "Mencari perangkat motor..."
        )
    }

    if (isWebSocketConnected) {
        if (moduleRssi != null) {
            return when {
                moduleRssi >= -63 -> WsSignalStatus(
                    tier = WsSignalTier.STRONG,
                    bars = 4,
                    isWebSocketLive = true,
                    isReconnecting = false,
                    rssiDbm = moduleRssi,
                    latencyMs = latencyMs,
                    statusLabel = WsSignalTier.STRONG.label,
                    detailLabel = "Sinyal Kuat"
                )
                moduleRssi >= -75 -> WsSignalStatus(
                    tier = WsSignalTier.STRONG,
                    bars = 3,
                    isWebSocketLive = true,
                    isReconnecting = false,
                    rssiDbm = moduleRssi,
                    latencyMs = latencyMs,
                    statusLabel = WsSignalTier.STRONG.label,
                    detailLabel = "Sinyal Kuat"
                )
                moduleRssi >= -84 -> WsSignalStatus(
                    tier = WsSignalTier.WEAK,
                    bars = 2,
                    isWebSocketLive = true,
                    isReconnecting = false,
                    rssiDbm = moduleRssi,
                    latencyMs = latencyMs,
                    statusLabel = WsSignalTier.WEAK.label,
                    detailLabel = "Sinyal Lemah • Jarak Sedang"
                )
                else -> WsSignalStatus(
                    tier = WsSignalTier.WEAK,
                    bars = 1,
                    isWebSocketLive = true,
                    isReconnecting = false,
                    rssiDbm = moduleRssi,
                    latencyMs = latencyMs,
                    statusLabel = WsSignalTier.WEAK.label,
                    detailLabel = "Sinyal Lemah • Jauh"
                )
            }
        }

        val highLatency = latencyMs != null && latencyMs >= 180L
        return if (highLatency) {
            WsSignalStatus(
                tier = WsSignalTier.WEAK,
                bars = 2,
                isWebSocketLive = true,
                isReconnecting = false,
                rssiDbm = null,
                latencyMs = latencyMs,
                statusLabel = WsSignalTier.WEAK.label,
                detailLabel = "Sinyal Lemah"
            )
        } else {
            WsSignalStatus(
                tier = WsSignalTier.STRONG,
                bars = 4,
                isWebSocketLive = true,
                isReconnecting = false,
                rssiDbm = null,
                latencyMs = latencyMs,
                statusLabel = WsSignalTier.STRONG.label,
                detailLabel = "Sinyal Kuat"
            )
        }
    }

    if (isModuleConnected) {
        return WsSignalStatus(
            tier = WsSignalTier.WEAK,
            bars = 1,
            isWebSocketLive = false,
            isReconnecting = isReconnecting,
            rssiDbm = moduleRssi,
            latencyMs = latencyMs,
            statusLabel = WsSignalTier.WEAK.label,
            detailLabel = "Mode Cadangan"
        )
    }

    return WsSignalStatus(
        tier = WsSignalTier.DISCONNECTED,
        bars = 0,
        isWebSocketLive = false,
        isReconnecting = isReconnecting,
        rssiDbm = null,
        latencyMs = null,
        statusLabel = WsSignalTier.DISCONNECTED.label,
        detailLabel = if (isReconnecting) "Menyambung..." else "Koneksi Terputus"
    )
}

@Composable
fun rememberWifiScanAccentColor(
    isScanning: Boolean,
    primaryColor: Color = StatusInfo,
    secondaryColor: Color = StatusWarningBright
): Color {
    if (!isScanning) return primaryColor
    val transition = rememberInfiniteTransition(label = "wifi_scan_accent_shift")
    val animatedColor by transition.animateColor(
        initialValue = primaryColor,
        targetValue = secondaryColor,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wifi_scan_color"
    )
    return animatedColor
}

private val WIFI_ARC_RADII = floatArrayOf(0.29f, 0.51f, 0.73f)
private val WIFI_ARC_PEAKS = floatArrayOf(0.30f, 0.56f, 0.82f)

@Composable
fun PulsingWifiSignalIcon(
    isScanning: Boolean,
    primaryColor: Color = StatusInfo,
    secondaryColor: Color = StatusWarningBright,
    idleColor: Color = primaryColor,
    iconSize: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    val scanStates = if (isScanning) {
        val transition = rememberInfiniteTransition(label = "wifi_scan_wave")
        val phase = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wifi_scan_wave_phase"
        )
        val shiftedColor = transition.animateColor(
            initialValue = primaryColor,
            targetValue = secondaryColor,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "wifi_scan_icon_color"
        )
        phase to shiftedColor
    } else {
        null
    }

    Canvas(
        modifier = modifier
            .size(iconSize)
            .semantics {
                contentDescription = if (isScanning) {
                    "Memindai sinyal WiFi perangkat"
                } else {
                    "Indikator sinyal WiFi"
                }
            }
    ) {
        val wavePhase = scanStates?.first?.value ?: 0f
        val activeColor = scanStates?.second?.value ?: idleColor
        val minDim = size.minDimension
        val cx = size.width * 0.5f
        val cy = size.height * 0.80f
        val baseStroke = (minDim * 0.115f).coerceAtLeast(1.6f)

        fun waveIntensity(targetPeak: Float): Float {
            if (!isScanning) return 1f
            val rawDist = abs(wavePhase - targetPeak)
            val wrappedDist = minOf(rawDist, 1f - rawDist)
            val normalized = (1f - (wrappedDist / 0.34f)).coerceIn(0f, 1f)
            return 0.24f + (0.76f * normalized)
        }

        if (isScanning) {
            val haloRadius = minDim * (0.20f + wavePhase * 0.44f)
            val haloAlpha = ((1f - wavePhase) * 0.34f).coerceIn(0f, 0.34f)
            drawCircle(
                color = activeColor.copy(alpha = haloAlpha),
                radius = haloRadius,
                center = Offset(cx, size.height * 0.54f),
                style = Stroke(width = (baseStroke * 0.72f).coerceAtLeast(1.1f))
            )
        }

        val dotAlpha = waveIntensity(0.08f)
        drawCircle(
            color = activeColor.copy(alpha = dotAlpha),
            radius = minDim * if (isScanning) (0.095f + 0.022f * dotAlpha) else 0.105f,
            center = Offset(cx, cy)
        )

        for (index in WIFI_ARC_RADII.indices) {
            val radius = minDim * WIFI_ARC_RADII[index]
            val intensity = waveIntensity(WIFI_ARC_PEAKS[index])
            val strokeW = if (isScanning) baseStroke * (0.90f + 0.22f * intensity) else baseStroke
            drawArc(
                color = activeColor.copy(alpha = intensity),
                startAngle = -135f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(cx - radius, cy - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
        }
    }
}

/**
 * Animates the "SARAMA SMARTKEY" brand title using the same traveling signal wave
 * and color-shifting pulse as the WiFi/WebSocket signal indicator.
 */
@Composable
fun AnimatedSaramaBrandTitle(
    text: String = "BIKORA SMARTKEY",
    style: TextStyle = MaterialTheme.typography.titleMedium,
    signalStatus: WsSignalStatus? = null,
    baseColor: Color = Color.White,
    textAlign: TextAlign? = null,
    modifier: Modifier = Modifier
) {
    val isDark = isCockpitDarkTheme()
    val infoAccent = if (isDark) StatusInfo else StatusInfoLight
    val warningAccent = if (isDark) StatusWarningBright else StatusWarningLight
    val onlineAccent = if (isDark) StatusOnlineBright else StatusOnlineLight

    val primarySignalColor = when {
        signalStatus?.isScanning == true -> infoAccent
        signalStatus?.isReconnecting == true -> warningAccent
        signalStatus?.tier == WsSignalTier.STRONG -> onlineAccent
        signalStatus?.tier == WsSignalTier.WEAK -> warningAccent
        signalStatus?.tier == WsSignalTier.DISCONNECTED -> infoAccent
        else -> infoAccent
    }
    val secondarySignalColor = when {
        signalStatus?.isScanning == true -> warningAccent
        signalStatus?.isReconnecting == true -> infoAccent
        signalStatus?.tier == WsSignalTier.STRONG -> infoAccent
        signalStatus?.tier == WsSignalTier.WEAK -> infoAccent
        else -> onlineAccent
    }

    val isUrgent = signalStatus?.isScanning == true || signalStatus?.isReconnecting == true
    val transition = rememberInfiniteTransition(label = "sarama_brand_signal_wave")
    val wavePhaseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isUrgent) 1150 else 1900,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "sarama_brand_wave_phase"
    )
    val crestMixState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sarama_brand_crest_mix"
    )

    val peakHighlightColor = if (isDark) Color.White else MaterialTheme.colorScheme.primary
    val edgeBaseColor = remember(baseColor, isDark) {
        baseColor.copy(alpha = if (isDark) 0.94f else 0.98f)
    }
    val resolvedStyle = remember(style, primarySignalColor, isDark) {
        if (isDark) {
            style.copy(
                shadow = Shadow(
                    color = primarySignalColor.copy(alpha = 0.36f),
                    offset = Offset(0f, 0f),
                    blurRadius = 8f
                )
            )
        } else {
            style.copy(shadow = null)
        }
    }

    Text(
        text = text,
        color = Color.White,
        style = resolvedStyle,
        fontWeight = FontWeight.ExtraBold,
        textAlign = textAlign,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val phase = wavePhaseState.value
                val crestColor = lerp(primarySignalColor, secondarySignalColor, crestMixState.value)
                val spanW = size.width.coerceAtLeast(180f)
                val centerX = -spanW * 0.28f + phase * (spanW * 1.56f)
                val waveBrush = Brush.linearGradient(
                    colors = listOf(
                        edgeBaseColor,
                        crestColor,
                        peakHighlightColor,
                        secondarySignalColor,
                        edgeBaseColor
                    ),
                    start = Offset(centerX - 140f, 0f),
                    end = Offset(centerX + 140f, size.height)
                )
                drawRect(brush = waveBrush, blendMode = BlendMode.SrcIn)
            }
    )
}

