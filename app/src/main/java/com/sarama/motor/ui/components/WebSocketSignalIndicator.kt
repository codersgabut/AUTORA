package com.sarama.motor.ui.components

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
import com.sarama.motor.ui.theme.StatusDangerLight
import com.sarama.motor.ui.theme.StatusDangerSoft
import com.sarama.motor.ui.theme.StatusInfo
import com.sarama.motor.ui.theme.StatusInfoLight
import com.sarama.motor.ui.theme.StatusOnlineBright
import com.sarama.motor.ui.theme.StatusOnlineLight
import com.sarama.motor.ui.theme.StatusWarningBright
import com.sarama.motor.ui.theme.StatusWarningLight
import com.sarama.motor.ui.theme.isCockpitDarkTheme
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

@Composable
fun WsSignalCompactBadge(
    signalStatus: WsSignalStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isCockpitDarkTheme()
    val infoAccent = if (isDark) StatusInfo else StatusInfoLight
    val warningAccent = if (isDark) StatusWarningBright else StatusWarningLight
    val onlineAccent = if (isDark) StatusOnlineBright else StatusOnlineLight
    val dangerAccent = if (isDark) StatusDangerSoft else StatusDangerLight

    val staticAccentColor by animateColorAsState(
        targetValue = when {
            signalStatus.isScanning -> infoAccent
            signalStatus.isReconnecting -> warningAccent
            signalStatus.tier == WsSignalTier.STRONG -> onlineAccent
            signalStatus.tier == WsSignalTier.WEAK -> warningAccent
            else -> dangerAccent
        },
        animationSpec = tween(250),
        label = "ws_signal_color"
    )

    val scanColorState: State<Color>?
    val pulseAlphaState: State<Float>?
    if (signalStatus.isScanning) {
        val transition = rememberInfiniteTransition(label = "ws_badge_pulse")
        scanColorState = transition.animateColor(
            initialValue = infoAccent,
            targetValue = warningAccent,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ws_badge_scan_color"
        )
        pulseAlphaState = transition.animateFloat(
            initialValue = 0.48f,
            targetValue = 0.98f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ws_badge_pulse_alpha"
        )
    } else {
        scanColorState = null
        pulseAlphaState = null
    }

    val displayText = when {
        signalStatus.isScanning -> "Mencari"
        signalStatus.isReconnecting && signalStatus.tier == WsSignalTier.DISCONNECTED -> "Sambung"
        else -> signalStatus.statusLabel
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
        shape = CircleShape,
        tonalElevation = 2.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .then(
                if (signalStatus.isScanning) {
                    Modifier.drawBehind {
                        val activeColor = scanColorState?.value ?: staticAccentColor
                        val activeAlpha = pulseAlphaState?.value ?: 0.62f
                        val strokePx = 1.4.dp.toPx()
                        val halfStroke = strokePx * 0.5f
                        drawRoundRect(
                            color = activeColor.copy(alpha = activeAlpha),
                            topLeft = Offset(halfStroke, halfStroke),
                            size = Size(size.width - strokePx, size.height - strokePx),
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                            style = Stroke(width = strokePx)
                        )
                    }
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = if (signalStatus.isScanning) {
                    "Sedang mencari perangkat kendaraan"
                } else {
                    "Status sinyal perangkat: ${signalStatus.detailLabel}"
                }
            }
            .testTag("badge_wifi_status")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("ws_signal_indicator")
        ) {
            if (signalStatus.isScanning) {
                PulsingWifiSignalIcon(
                    isScanning = true,
                    primaryColor = infoAccent,
                    secondaryColor = warningAccent,
                    iconSize = 16.dp,
                    modifier = Modifier.testTag("wifi_scanning_indicator")
                )
            } else {
                SignalBarsIcon(
                    activeBars = signalStatus.bars,
                    activeColor = staticAccentColor,
                    isDisconnected = signalStatus.tier == WsSignalTier.DISCONNECTED && !signalStatus.isReconnecting,
                    isPulsing = signalStatus.isReconnecting,
                    iconSize = 15.dp
                )
            }
            WsBadgeStatusLabel(
                displayText = displayText,
                scanColorState = scanColorState,
                fallbackColor = staticAccentColor
            )
            if (signalStatus.isWebSocketLive || signalStatus.isScanning) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .graphicsLayer {
                            alpha = if (signalStatus.isScanning) {
                                pulseAlphaState?.value ?: 1f
                            } else {
                                1f
                            }
                        }
                        .clip(CircleShape)
                        .drawBehind {
                            drawCircle(color = scanColorState?.value ?: staticAccentColor)
                        }
                )
            }
        }
    }
}

@Composable
private fun WsBadgeStatusLabel(
    displayText: String,
    scanColorState: State<Color>?,
    fallbackColor: Color
) {
    Text(
        text = displayText,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = scanColorState?.value ?: fallbackColor
    )
}

@Composable
fun SignalBarsIcon(
    activeBars: Int,
    activeColor: Color,
    isDisconnected: Boolean,
    isPulsing: Boolean,
    iconSize: Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    val wavePositionState = if (isPulsing) {
        val transition = rememberInfiniteTransition(label = "signal_bar_pulse")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 4f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "signal_bar_wave"
        )
    } else {
        null
    }

    val inactiveTrackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)

    Canvas(modifier = modifier.size(iconSize)) {
        val wavePosition = wavePositionState?.value ?: 0f
        val barCount = 4
        val gap = size.width * 0.10f
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val radius = CornerRadius(barWidth * 0.45f, barWidth * 0.45f)

        for (index in 0 until barCount) {
            val barLevel = index + 1
            val heightFraction = 0.30f + (index * 0.23f)
            val barHeight = size.height * heightFraction
            val left = index * (barWidth + gap)
            val top = size.height - barHeight

            val barColor = if (isPulsing) {
                val dist = abs(wavePosition - index.toFloat())
                val wrappedDist = minOf(dist, barCount.toFloat() - dist)
                val intensity = (1f - (wrappedDist / 1.45f)).coerceIn(0f, 1f)
                if (activeBars > 0 && barLevel <= activeBars) {
                    activeColor.copy(alpha = 0.45f + 0.55f * intensity)
                } else {
                    activeColor.copy(alpha = 0.18f + 0.82f * intensity)
                }
            } else if (barLevel <= activeBars) {
                activeColor
            } else {
                inactiveTrackColor
            }

            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = radius
            )
        }

        if (isDisconnected) {
            drawLine(
                color = activeColor,
                start = Offset(size.width * 0.08f, size.height * 0.14f),
                end = Offset(size.width * 0.92f, size.height * 0.88f),
                strokeWidth = (size.minDimension * 0.13f).coerceAtLeast(1.8f),
                cap = StrokeCap.Round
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

