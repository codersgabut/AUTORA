package com.sarama.autora.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sarama.autora.network.HapticHelper
import com.sarama.autora.ui.theme.StatusOnline
import com.sarama.autora.ui.theme.StatusOnlineLight
import com.sarama.autora.ui.theme.isCockpitDarkTheme
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class PatternPadFeedback {
    NORMAL,
    ERROR,
    SUCCESS
}

/**
 * Crisp 3x3 Pattern Lock vector icon (9 dots with connected path) for settings & lock switcher.
 */
val PatternGridIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "PatternGridIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        val fill = SolidColor(Color.Black)
        val coords = listOf(5f, 12f, 19f)
        // Connecting line through top-left -> top-mid -> center -> bottom-right
        path(
            stroke = fill,
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(5f, 5f)
            lineTo(12f, 5f)
            lineTo(12f, 12f)
            lineTo(19f, 19f)
        }
        // 9 clean grid dots
        coords.forEach { cy ->
            coords.forEach { cx ->
                val r = 2.1f
                path(fill = fill) {
                    moveTo(cx - r, cy)
                    arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, cx + r, cy)
                    arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, cx - r, cy)
                    close()
                }
            }
        }
    }.build()
}

/**
 * Interactive 3x3 Android-style Pattern Lock Canvas.
 * Emits normalized pattern strings such as "0-1-2-5-8" (indices 0..8).
 */
@Composable
fun PatternLockPad(
    onPatternCompleted: (String) -> Unit,
    modifier: Modifier = Modifier,
    feedbackState: PatternPadFeedback = PatternPadFeedback.NORMAL,
    resetNonce: Int = 0,
    enabled: Boolean = true,
    testTagName: String = "pattern_lock_pad"
) {
    val context = LocalContext.current
    val isDark = isCockpitDarkTheme()
    val latestOnCompleted by rememberUpdatedState(onPatternCompleted)
    val latestEnabled by rememberUpdatedState(enabled)

    var selectedNodes by remember { mutableStateOf<List<Int>>(emptyList()) }
    var currentFinger by remember { mutableStateOf<Offset?>(null) }
    var isDragging by remember { mutableStateOf(false) }
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(resetNonce) {
        if (resetNonce > 0 && feedbackState != PatternPadFeedback.ERROR) {
            selectedNodes = emptyList()
            currentFinger = null
            isDragging = false
        }
    }

    LaunchedEffect(feedbackState, resetNonce) {
        if (feedbackState == PatternPadFeedback.ERROR) {
            currentFinger = null
            isDragging = false
            val offsets = listOf(-16f, 16f, -10f, 10f, -5f, 5f, 0f)
            offsets.forEach { target ->
                shakeOffset.animateTo(target, animationSpec = tween(durationMillis = 36))
            }
            delay(460L)
            if (!isDragging) {
                selectedNodes = emptyList()
                currentFinger = null
            }
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val successColor = if (isDark) StatusOnline else StatusOnlineLight
    val idleDotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.56f else 0.48f)
    val idleRingColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.16f else 0.14f)

    val activeColor: Color = if (isDragging) {
        primaryColor
    } else {
        when (feedbackState) {
            PatternPadFeedback.ERROR -> errorColor
            PatternPadFeedback.SUCCESS -> successColor
            PatternPadFeedback.NORMAL -> primaryColor
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
            .semantics {
                contentDescription = "Area gambar pola kunci 3 kali 3"
            }
            .testTag(testTagName)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down: PointerInputChange = awaitFirstDown(requireUnconsumed = false)
                        if (!latestEnabled) return@awaitEachGesture

                        val padWidth = size.width.toFloat()
                        val padHeight = size.height.toFloat()
                        if (padWidth <= 0f || padHeight <= 0f) return@awaitEachGesture

                        val centers = computeGridCenters(padWidth, padHeight)
                        val hitRadius = (minOf(padWidth, padHeight) / 3f) * 0.36f

                        val working = mutableListOf<Int>()
                        isDragging = true
                        currentFinger = down.position

                        fun trySelectAt(pos: Offset) {
                            val hit = centers.indexOfFirst { center ->
                                hypot(pos.x - center.x, pos.y - center.y) <= hitRadius
                            }
                            if (hit != -1 && hit !in working) {
                                val prev = working.lastOrNull()
                                if (prev != null) {
                                    val mid = intermediateNode(prev, hit)
                                    if (mid != null && mid !in working) {
                                        working.add(mid)
                                    }
                                }
                                working.add(hit)
                                selectedNodes = working.toList()
                                HapticHelper.vibrateTick(context, strong = false)
                            }
                        }

                        trySelectAt(down.position)
                        down.consume()

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            currentFinger = change.position
                            trySelectAt(change.position)
                            change.consume()
                        }

                        isDragging = false
                        currentFinger = null
                        if (working.isNotEmpty()) {
                            val patternStr = working.joinToString("-")
                            selectedNodes = working.toList()
                            latestOnCompleted(patternStr)
                        }
                    }
                }
        ) {
            val centers = computeGridCenters(size.width, size.height)
            val cellSize = minOf(size.width, size.height) / 3f
            val activeHaloRadius = cellSize * 0.25f
            val idleDotRadius = cellSize * 0.085f
            val activeDotRadius = cellSize * 0.115f

            // Clean Android 15/16 Material You connecting stroke
            if (selectedNodes.isNotEmpty()) {
                val path = Path().apply {
                    val first = centers[selectedNodes.first()]
                    moveTo(first.x, first.y)
                    for (i in 1 until selectedNodes.size) {
                        val pt = centers[selectedNodes[i]]
                        lineTo(pt.x, pt.y)
                    }
                    val finger = currentFinger
                    if (isDragging && finger != null) {
                        lineTo(finger.x, finger.y)
                    }
                }

                drawPath(
                    path = path,
                    color = activeColor.copy(alpha = 0.38f),
                    style = Stroke(
                        width = 8.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
                drawPath(
                    path = path,
                    color = activeColor,
                    style = Stroke(
                        width = 3.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            // 9 clean Material You grid dots (idle: solid minimal dots; active: soft tonal halo + bold core)
            centers.forEachIndexed { index, center ->
                val isSelected = index in selectedNodes
                if (isSelected) {
                    drawCircle(
                        color = activeColor.copy(alpha = 0.20f),
                        radius = activeHaloRadius,
                        center = center
                    )
                    drawCircle(
                        color = activeColor,
                        radius = activeDotRadius,
                        center = center
                    )
                } else {
                    drawCircle(
                        color = idleRingColor.copy(alpha = 0.35f),
                        radius = idleDotRadius * 1.45f,
                        center = center
                    )
                    drawCircle(
                        color = idleDotColor,
                        radius = idleDotRadius,
                        center = center
                    )
                }
            }
        }
    }
}

private fun computeGridCenters(width: Float, height: Float): List<Offset> {
    val cellW = width / 3f
    val cellH = height / 3f
    return List(9) { idx ->
        val row = idx / 3
        val col = idx % 3
        Offset(
            x = cellW * col + cellW / 2f,
            y = cellH * row + cellH / 2f
        )
    }
}

private fun intermediateNode(from: Int, to: Int): Int? {
    val r1 = from / 3
    val c1 = from % 3
    val r2 = to / 3
    val c2 = to % 3
    if ((r1 + r2) % 2 == 0 && (c1 + c2) % 2 == 0) {
        val midRow = (r1 + r2) / 2
        val midCol = (c1 + c2) / 2
        val mid = midRow * 3 + midCol
        if (mid != from && mid != to) return mid
    }
    return null
}
