package com.sarama.autora.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sarama.autora.network.HapticHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Safety guard card for sensitive actions (e.g. shutting off ignition while riding or opening seat).
 * When [requireHold] is true, user must press and hold for [holdDurationMs] while a smooth progress
 * fill sweeps across the button; releasing early cancels safely and invokes [onShortTapHint].
 */
@Composable
fun HoldToConfirmCard(
    requireHold: Boolean,
    onConfirm: () -> Unit,
    containerColor: Color,
    borderColor: Color,
    progressColor: Color,
    shape: Shape = MaterialTheme.shapes.large,
    borderWidth: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    holdDurationMs: Int = 750,
    isHardwareReady: Boolean = true,
    onShortTapHint: () -> Unit = {},
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(isHolding: Boolean, progress: Float) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var isHolding by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val latestOnConfirm by rememberUpdatedState(onConfirm)
    val latestOnShortTapHint by rememberUpdatedState(onShortTapHint)
    val latestHardwareReady by rememberUpdatedState(isHardwareReady)
    val effectiveRequireHold = requireHold && isHardwareReady

    val pressScaleState = animateFloatAsState(
        targetValue = if (isHardwareReady && (isHolding || isPressed)) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "hold_card_scale"
    )

    val interactionModifier = if (effectiveRequireHold) {
        Modifier.pointerInput(holdDurationMs) {
            detectTapGestures(
                onPress = {
                    isHolding = true
                    HapticHelper.vibrateTick(context, strong = false)
                    var confirmed = false
                    val animJob = scope.launch {
                        try {
                            progress.snapTo(0f)
                            progress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = holdDurationMs, easing = LinearEasing)
                            )
                            confirmed = true
                            HapticHelper.vibrateTick(context, strong = true)
                            latestOnConfirm()
                        } catch (_: CancellationException) {
                        }
                    }
                    var released = false
                    try {
                        released = tryAwaitRelease()
                    } finally {
                        isHolding = false
                        if (!confirmed) {
                            animJob.cancel()
                            scope.launch { progress.animateTo(0f, tween(140)) }
                            if (released) {
                                HapticHelper.vibrateTick(context, strong = false)
                                latestOnShortTapHint()
                            }
                        } else {
                            scope.launch { progress.snapTo(0f) }
                        }
                    }
                }
            )
        }
    } else {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = if (isHardwareReady) androidx.compose.material3.ripple() else null,
            onClick = {
                if (latestHardwareReady) {
                    HapticHelper.vibrateTick(context, strong = false)
                }
                latestOnConfirm()
            }
        )
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                val s = pressScaleState.value
                scaleX = s
                scaleY = s
            }
            .then(if (shadowElevation > 0.dp) Modifier.shadow(shadowElevation, shape) else Modifier)
            .clip(shape)
            .background(containerColor)
            .then(
                if (borderWidth > 0.dp && borderColor.alpha > 0f) {
                    Modifier.border(borderWidth, borderColor, shape)
                } else {
                    Modifier
                }
            )
            .then(interactionModifier)
    ) {
        if (effectiveRequireHold && progress.value > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                    .background(progressColor.copy(alpha = 0.28f))
            )
        }
        content(isHolding, progress.value)
    }
}
