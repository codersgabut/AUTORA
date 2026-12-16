package com.sarama.autora.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarama.autora.ui.theme.StatusOnline
import com.sarama.autora.ui.theme.StatusOnlineLight
import kotlinx.coroutines.launch

private val STATE_PILL_SHAPE = RoundedCornerShape(999.dp)

@Composable
fun SmartKeyClickProgressIndicator(
    clickCount: Int,
    isProcessing: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "smart_pill_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.40f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 320, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "smart_pill_pulse_alpha"
    )

    Surface(
        shape = STATE_PILL_SHAPE,
        color = accentColor.copy(alpha = if (isProcessing) 0.32f else 0.18f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(3.5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (step in 1..3) {
                val isLit = clickCount >= step
                val dotAlpha = when {
                    isProcessing -> pulseAlpha
                    isLit -> 1f
                    else -> 0.25f
                }
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = dotAlpha))
                )
            }
            Text(
                text = if (isProcessing) "MEMPROSES" else "$clickCount/3",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    letterSpacing = 0.5.sp
                ),
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1
            )
        }
    }
}

private enum class IgnitionIconVisualState {
    LOCKED,
    UNLOCKED_STANDBY,
    IGNITION_ON
}

@Composable
internal fun AnimatedIgnitionIconBadge(
    ignitionOn: Boolean,
    lockModeAman: Boolean,
    isHoldingOrTip: Boolean,
    activeContentColor: Color,
    isDark: Boolean,
    badgeSize: Dp = 32.dp,
    iconSize: Dp = 18.dp,
    cornerRadius: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    val visualState = when {
        ignitionOn -> IgnitionIconVisualState.IGNITION_ON
        lockModeAman -> IgnitionIconVisualState.LOCKED
        else -> IgnitionIconVisualState.UNLOCKED_STANDBY
    }

    val iconScale = remember { Animatable(1f) }
    val iconRotation = remember { Animatable(0f) }
    val haloProgress = remember { Animatable(1f) }
    var previousState by remember { mutableStateOf<IgnitionIconVisualState?>(null) }

    LaunchedEffect(visualState) {
        val prev = previousState
        previousState = visualState
        if (prev != null && prev != visualState) {
            launch {
                haloProgress.snapTo(0f)
                haloProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
                )
            }
            if (visualState == IgnitionIconVisualState.LOCKED) {
                launch {
                    iconScale.snapTo(0.84f)
                    iconScale.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                }
                launch {
                    iconRotation.snapTo(-14f)
                    iconRotation.animateTo(10f, tween(75))
                    iconRotation.animateTo(-5f, tween(65))
                    iconRotation.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                }
            } else {
                launch {
                    iconScale.snapTo(0.80f)
                    iconScale.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                launch {
                    iconRotation.snapTo(-24f)
                    iconRotation.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                }
            }
        }
    }

    val onlineTint = if (isDark) StatusOnline else StatusOnlineLight
    val badgeBg by animateColorAsState(
        targetValue = when {
            isHoldingOrTip -> activeContentColor.copy(alpha = 0.20f)
            visualState == IgnitionIconVisualState.IGNITION_ON -> activeContentColor.copy(alpha = 0.18f)
            visualState == IgnitionIconVisualState.LOCKED ->
                MaterialTheme.colorScheme.error.copy(alpha = if (isDark) 0.22f else 0.14f)
            else -> onlineTint.copy(alpha = if (isDark) 0.20f else 0.14f)
        },
        animationSpec = tween(260),
        label = "ignition_badge_bg"
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            isHoldingOrTip -> activeContentColor
            visualState == IgnitionIconVisualState.IGNITION_ON -> activeContentColor
            visualState == IgnitionIconVisualState.LOCKED -> MaterialTheme.colorScheme.error
            else -> onlineTint
        },
        animationSpec = tween(240),
        label = "ignition_icon_tint"
    )
    val haloColor = when (visualState) {
        IgnitionIconVisualState.LOCKED -> MaterialTheme.colorScheme.error
        IgnitionIconVisualState.UNLOCKED_STANDBY -> onlineTint
        IgnitionIconVisualState.IGNITION_ON -> activeContentColor
    }
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .size(badgeSize)
            .clip(shape)
            .background(badgeBg),
        contentAlignment = Alignment.Center
    ) {
        if (haloProgress.value < 0.99f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = haloProgress.value
                val radius = (size.minDimension * 0.24f) + (size.minDimension * 0.46f * p)
                drawCircle(
                    color = haloColor.copy(alpha = (1f - p) * 0.55f),
                    radius = radius,
                    style = Stroke(width = (2.2f * (1f - p * 0.5f)).dp.toPx())
                )
            }
        }
        AnimatedContent(
            targetState = visualState,
            transitionSpec = {
                (scaleIn(
                    initialScale = 0.62f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                ) + fadeIn(tween(180))) togetherWith (scaleOut(
                    targetScale = 0.62f,
                    animationSpec = tween(120)
                ) + fadeOut(tween(120)))
            },
            label = "ignition_icon_morph"
        ) { target ->
            Icon(
                imageVector = if (target == IgnitionIconVisualState.LOCKED) {
                    Icons.Filled.Lock
                } else {
                    Icons.Filled.PowerSettingsNew
                },
                contentDescription = when (target) {
                    IgnitionIconVisualState.LOCKED -> "Kontak terkunci Mode Aman"
                    IgnitionIconVisualState.IGNITION_ON -> "Matikan Kontak"
                    IgnitionIconVisualState.UNLOCKED_STANDBY -> "Nyalakan Kontak"
                },
                tint = iconTint,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        scaleX = iconScale.value
                        scaleY = iconScale.value
                        rotationZ = iconRotation.value
                    }
            )
        }
    }
}
