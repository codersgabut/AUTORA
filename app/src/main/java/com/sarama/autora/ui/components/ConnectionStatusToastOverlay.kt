package com.sarama.autora.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sarama.autora.R
import com.sarama.autora.ui.theme.CrimsonContainer
import com.sarama.autora.ui.theme.EmeraldContainer
import com.sarama.autora.ui.theme.StatusDanger
import com.sarama.autora.ui.theme.StatusDangerLight
import com.sarama.autora.ui.theme.StatusOnline
import com.sarama.autora.ui.theme.StatusOnlineLight
import com.sarama.autora.ui.theme.isCockpitDarkTheme
import com.sarama.autora.viewmodel.ConnectionStatusToast
import kotlinx.coroutines.launch

private const val CONNECTED_TOAST_DURATION_MS = 3200
private const val DISCONNECTED_TOAST_DURATION_MS = 4600
private val ConnectionToastShape = RoundedCornerShape(24.dp)

@Composable
internal fun ConnectionStatusToastOverlay(
    toast: ConnectionStatusToast?,
    onDismiss: () -> Unit,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = remember(toast?.nonce) { Animatable(1f) }
    val dragOffsetY = remember(toast?.nonce) { Animatable(0f) }
    var isDragging by remember(toast?.nonce) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 44.dp.toPx() }
    val maxUpDragPx = with(density) { 120.dp.toPx() }
    val maxDownDragPx = with(density) { 18.dp.toPx() }
    val alphaFadeRangePx = with(density) { 140.dp.toPx() }

    LaunchedEffect(toast?.nonce, isDragging) {
        if (toast != null && !isDragging) {
            val durationMs = if (toast.isConnected) {
                CONNECTED_TOAST_DURATION_MS
            } else {
                DISCONNECTED_TOAST_DURATION_MS
            }
            val remainingMs = (durationMs * progress.value).toInt().coerceAtLeast(1)
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing)
            )
            if (progress.value <= 0f) {
                onDismiss()
            }
        }
    }

    AnimatedVisibility(
        visible = toast != null,
        enter = slideInVertically(
            initialOffsetY = { fullHeight -> -(fullHeight + 48) },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        ) + fadeIn(tween(180)) + scaleIn(
            initialScale = 0.94f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        ),
        exit = slideOutVertically(
            targetOffsetY = { fullHeight -> -(fullHeight + 48) },
            animationSpec = tween(220, easing = FastOutSlowInEasing)
        ) + fadeOut(tween(180)) + scaleOut(
            targetScale = 0.95f,
            animationSpec = tween(180)
        ),
        modifier = modifier
    ) {
        val current = toast ?: return@AnimatedVisibility
        val isDark = isCockpitDarkTheme()
        val accent = if (current.isConnected) {
            if (isDark) StatusOnline else StatusOnlineLight
        } else {
            if (isDark) StatusDanger else StatusDangerLight
        }
        val surfaceTint = if (current.isConnected) {
            if (isDark) EmeraldContainer.copy(alpha = 0.96f) else MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            if (isDark) CrimsonContainer.copy(alpha = 0.96f) else MaterialTheme.colorScheme.surfaceContainerHigh
        }
        val gradientOverlay = remember(accent, surfaceTint, isDark) {
            Brush.horizontalGradient(
                colors = listOf(
                    accent.copy(alpha = if (isDark) 0.16f else 0.10f),
                    surfaceTint,
                    surfaceTint
                )
            )
        }

        val title = if (current.isConnected) {
            stringResource(R.string.toast_wifi_connected_title)
        } else {
            stringResource(R.string.toast_wifi_disconnected_title)
        }
        val cleanName = current.motorName.trim()
        val subtitle = buildConnectionToastSubtitle(
            isConnected = current.isConnected,
            motorName = current.motorName,
            ipAddress = current.ipAddress,
            connectedWithMotor = if (cleanName.isNotEmpty()) {
                stringResource(R.string.toast_wifi_connected_motor_subtitle, cleanName)
            } else {
                ""
            },
            connectedWithDevice = stringResource(R.string.toast_wifi_connected_device_subtitle),
            connectedFallback = stringResource(R.string.toast_wifi_connected_fallback_subtitle),
            disconnectedWithMotor = if (cleanName.isNotEmpty()) {
                stringResource(R.string.toast_wifi_disconnected_motor_subtitle, cleanName)
            } else {
                ""
            },
            disconnectedWithDevice = stringResource(R.string.toast_wifi_disconnected_device_subtitle),
            disconnectedFallback = stringResource(R.string.toast_wifi_disconnected_fallback_subtitle)
        )

        Surface(
            shape = ConnectionToastShape,
            color = surfaceTint,
            shadowElevation = 10.dp,
            tonalElevation = 8.dp,
            border = androidx.compose.foundation.BorderStroke(
                width = 1.dp,
                color = accent.copy(alpha = if (isDark) 0.50f else 0.35f)
            ),
            modifier = Modifier
                .widthIn(min = 220.dp, max = 380.dp)
                .semantics {
                    liveRegion = if (current.isConnected) {
                        LiveRegionMode.Polite
                    } else {
                        LiveRegionMode.Assertive
                    }
                }
                .graphicsLayer {
                    val currentOffset = dragOffsetY.value
                    translationY = currentOffset.coerceAtMost(maxDownDragPx)
                    alpha = (1f + (currentOffset / alphaFadeRangePx)).coerceIn(0.45f, 1f)
                }
                .clip(ConnectionToastShape)
                .pointerInput(current.nonce) {
                    detectVerticalDragGestures(
                        onDragStart = { isDragging = true },
                        onDragEnd = {
                            isDragging = false
                            if (dragOffsetY.value < -dismissThresholdPx) {
                                onDismiss()
                            } else {
                                scope.launch {
                                    dragOffsetY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            scope.launch {
                                dragOffsetY.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                            }
                        },
                        onVerticalDrag = { _, dragAmount ->
                            scope.launch {
                                val next = (dragOffsetY.value + dragAmount)
                                    .coerceIn(-maxUpDragPx, maxDownDragPx)
                                dragOffsetY.snapTo(next)
                            }
                        }
                    )
                }
                .clickable(onClick = onDismiss)
                .testTag("toast_connection_status")
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 220.dp, max = 380.dp)
                    .background(gradientOverlay),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PulsingConnectionIconBadge(
                            isConnected = current.isConnected,
                            accent = accent
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!current.isConnected) {
                        Surface(
                            onClick = onReconnect,
                            shape = RoundedCornerShape(999.dp),
                            color = accent.copy(alpha = if (isDark) 0.24f else 0.14f),
                            modifier = Modifier.testTag("btn_connection_toast_reconnect")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = stringResource(R.string.toast_wifi_action_reconnect),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                            }
                        }
                    }
                }

                // Smooth auto-dismiss progress bar along the bottom edge
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(accent.copy(alpha = 0.14f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                            .height(2.5.dp)
                            .background(accent)
                    )
                }
            }
        }
    }
}

@Composable
private fun PulsingConnectionIconBadge(
    isConnected: Boolean,
    accent: Color
) {
    val transition = rememberInfiniteTransition(label = "connection_toast_icon_pulse")
    val ringScale by transition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "connection_toast_ring_scale"
    )
    val ringAlpha by transition.animateFloat(
        initialValue = 0.65f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "connection_toast_ring_alpha"
    )

    Box(
        modifier = Modifier.size(40.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = accent.copy(alpha = ringAlpha),
                radius = (size.minDimension * 0.44f) * ringScale,
                style = Stroke(width = 2.dp.toPx())
            )
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.18f))
                .border(1.dp, accent.copy(alpha = 0.65f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            val iconDesc = if (isConnected) {
                stringResource(R.string.toast_wifi_connected_icon_desc)
            } else {
                stringResource(R.string.toast_wifi_disconnected_icon_desc)
            }
            Canvas(
                modifier = Modifier
                    .size(18.dp)
                    .semantics { contentDescription = iconDesc }
            ) {
                val minDim = size.minDimension
                val cx = size.width * 0.5f
                val cy = size.height * 0.80f
                val strokeWidth = (minDim * 0.115f).coerceAtLeast(1.6f)
                val arcAlpha = if (isConnected) 1f else 0.55f

                for (factor in floatArrayOf(0.29f, 0.51f, 0.73f)) {
                    val r = minDim * factor
                    drawArc(
                        color = accent.copy(alpha = arcAlpha),
                        startAngle = -132f,
                        sweepAngle = 84f,
                        useCenter = false,
                        topLeft = Offset(cx - r, cy - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
                drawCircle(
                    color = accent.copy(alpha = arcAlpha),
                    radius = (minDim * 0.085f).coerceAtLeast(1.5f),
                    center = Offset(cx, cy)
                )

                if (!isConnected) {
                    drawLine(
                        color = accent,
                        start = Offset(size.width * 0.16f, size.height * 0.16f),
                        end = Offset(size.width * 0.84f, size.height * 0.84f),
                        strokeWidth = strokeWidth * 1.15f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

internal fun buildConnectionToastSubtitle(
    isConnected: Boolean,
    motorName: String,
    ipAddress: String,
    connectedWithMotor: String,
    connectedWithDevice: String,
    connectedFallback: String,
    disconnectedWithMotor: String,
    disconnectedWithDevice: String,
    disconnectedFallback: String
): String {
    val cleanName = motorName.trim()
    val cleanIp = ipAddress.trim()
    return if (isConnected) {
        when {
            cleanName.isNotEmpty() -> connectedWithMotor
            cleanIp.isNotEmpty() -> connectedWithDevice
            else -> connectedFallback
        }
    } else {
        when {
            cleanName.isNotEmpty() -> disconnectedWithMotor
            cleanIp.isNotEmpty() -> disconnectedWithDevice
            else -> disconnectedFallback
        }
    }
}
