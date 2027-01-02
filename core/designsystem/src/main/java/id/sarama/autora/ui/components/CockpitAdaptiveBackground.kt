package id.sarama.autora.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

@Composable
fun CockpitAdaptiveBackground(
    darkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val surfaceCanvas = MaterialTheme.colorScheme.background
    val primaryWash = MaterialTheme.colorScheme.primaryContainer
    val tertiaryWash = MaterialTheme.colorScheme.tertiaryContainer

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(surfaceCanvas)
    ) {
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
                            primaryWash.copy(alpha = if (darkTheme) 0.24f else 0.34f),
                            Color.Transparent
                        ),
                        center = topCenter,
                        radius = topRadius
                    )
                    val bottomBrush = Brush.radialGradient(
                        colors = listOf(
                            tertiaryWash.copy(alpha = if (darkTheme) 0.16f else 0.24f),
                            Color.Transparent
                        ),
                        center = bottomCorner,
                        radius = bottomRadius
                    )
                    onDrawBehind {
                        drawCircle(brush = topBrush, center = topCenter, radius = topRadius)
                        drawCircle(brush = bottomBrush, center = bottomCorner, radius = bottomRadius)
                    }
                }
        )
    }
}
