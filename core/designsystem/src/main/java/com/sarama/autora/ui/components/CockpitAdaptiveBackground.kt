package com.sarama.autora.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import com.sarama.autora.data.rememberMotorPhotoBitmap
import java.io.File

@Composable
fun CockpitAdaptiveBackground(
    darkTheme: Boolean,
    customBackgroundPath: String = "",
    backgroundDimLevel: Float = 0.45f,
    modifier: Modifier = Modifier
) {
    val surfaceCanvas = MaterialTheme.colorScheme.background
    val primaryWash = MaterialTheme.colorScheme.primaryContainer
    val tertiaryWash = MaterialTheme.colorScheme.tertiaryContainer
    val customExists = remember(customBackgroundPath) {
        customBackgroundPath.isNotBlank() && File(customBackgroundPath).exists()
    }
    val customBitmap by rememberMotorPhotoBitmap(
        photoPath = customBackgroundPath,
        maxDimension = 1280,
        enabled = customExists
    )
    val hasCustomBg = customExists && customBitmap != null
    val dimFraction = backgroundDimLevel.coerceIn(0.15f, 0.85f)
    val customScrimBrush = remember(surfaceCanvas, hasCustomBg, dimFraction, darkTheme) {
        if (!hasCustomBg) {
            null
        } else if (darkTheme) {
            val topAlpha = (dimFraction * 0.78f).coerceIn(0.16f, 0.76f)
            val midAlpha = (dimFraction * 0.36f).coerceIn(0.08f, 0.56f)
            val botAlpha = (dimFraction * 0.82f).coerceIn(0.20f, 0.80f)
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to surfaceCanvas.copy(alpha = topAlpha),
                    0.48f to surfaceCanvas.copy(alpha = midAlpha),
                    1.0f to surfaceCanvas.copy(alpha = botAlpha)
                )
            )
        } else {
            val topAlpha = (dimFraction * 0.66f).coerceIn(0.14f, 0.70f)
            val midAlpha = (dimFraction * 0.28f).coerceIn(0.06f, 0.48f)
            val botAlpha = (dimFraction * 0.72f).coerceIn(0.18f, 0.74f)
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to surfaceCanvas.copy(alpha = topAlpha),
                    0.48f to surfaceCanvas.copy(alpha = midAlpha),
                    1.0f to surfaceCanvas.copy(alpha = botAlpha)
                )
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(surfaceCanvas)
    ) {
        Crossfade(
            targetState = if (hasCustomBg) customBackgroundPath else "material_you_tonal",
            animationSpec = tween(durationMillis = 220),
            label = "cockpit_adaptive_bg",
            modifier = Modifier.fillMaxSize()
        ) { stateKey ->
            val bitmap = customBitmap
            if (stateKey != "material_you_tonal" && bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val topCenter = Offset(size.width * 0.5f, size.height * 0.04f)
                    val bottomCorner = Offset(size.width * 0.88f, size.height * 0.90f)
                    val topRadius = size.minDimension * 0.90f
                    val bottomRadius = size.minDimension * 0.72f
                    val topBrush = Brush.radialGradient(
                        colors = listOf(
                            primaryWash.copy(alpha = if (hasCustomBg) 0.14f else if (darkTheme) 0.24f else 0.34f),
                            Color.Transparent
                        ),
                        center = topCenter,
                        radius = topRadius
                    )
                    val bottomBrush = Brush.radialGradient(
                        colors = listOf(
                            tertiaryWash.copy(alpha = if (hasCustomBg) 0.10f else if (darkTheme) 0.16f else 0.24f),
                            Color.Transparent
                        ),
                        center = bottomCorner,
                        radius = bottomRadius
                    )
                    onDrawBehind {
                        customScrimBrush?.let { drawRect(brush = it) }
                        drawCircle(brush = topBrush, center = topCenter, radius = topRadius)
                        drawCircle(brush = bottomBrush, center = bottomCorner, radius = bottomRadius)
                    }
                }
        )
    }
}
