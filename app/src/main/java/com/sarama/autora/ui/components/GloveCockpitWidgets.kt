package com.sarama.autora.ui.components

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.SystemClock
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarama.autora.ui.theme.JetBrainsMonoFamily
import com.sarama.autora.viewmodel.WarmUpTimerState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val COMPASS_THROTTLE_MS = 200L
private const val COMPASS_MIN_DELTA_DEG = 2

@Composable
internal fun SmartCockpitHudCard(
    warmUpTimer: WarmUpTimerState = WarmUpTimerState(),
    batteryVolts: Float? = null
) {
    val context = LocalContext.current
    val isDark = com.sarama.autora.ui.theme.isCockpitDarkTheme()
    val clockFormatter = remember { SimpleDateFormat("HH:mm", Locale.forLanguageTag("id-ID")) }
    var clockText by remember { mutableStateOf(clockFormatter.format(Date())) }
    var batteryPct by remember { mutableIntStateOf(readPhoneBatteryPercent(context)) }
    var headingDegrees by remember { mutableStateOf<Int?>(null) }

    // 1-second clock ticker + periodic phone battery readout
    LaunchedEffect(Unit) {
        var ticks = 0
        while (true) {
            clockText = clockFormatter.format(Date())
            if (ticks % 30 == 0) {
                batteryPct = readPhoneBatteryPercent(context)
            }
            delay(1000L)
            ticks += 1
        }
    }

    // Real compass heading via Android SensorManager (zero-allocation buffers + 200ms / 2° jitter throttle)
    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnetSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        val rotationMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)
        val lastAccel = FloatArray(3)
        val lastMagnet = FloatArray(3)
        var hasAccel = false
        var hasMagnet = false
        var lastPublishedAtMs = 0L
        var lastPublishedDeg = -1

        fun publishHeadingIfChanged(deg: Int) {
            val nowMs = SystemClock.elapsedRealtime()
            if (lastPublishedDeg < 0) {
                lastPublishedDeg = deg
                lastPublishedAtMs = nowMs
                headingDegrees = deg
                return
            }
            if (nowMs - lastPublishedAtMs < COMPASS_THROTTLE_MS) return
            val rawDiff = abs(deg - lastPublishedDeg)
            val angularDiff = minOf(rawDiff, 360 - rawDiff)
            if (angularDiff >= COMPASS_MIN_DELTA_DEG) {
                lastPublishedDeg = deg
                lastPublishedAtMs = nowMs
                headingDegrees = deg
            }
        }

        val remappedMatrix = FloatArray(9)
        fun computeRemappedAzimuthDeg(): Int {
            val rotation = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                runCatching { context.display.rotation }.getOrDefault(android.view.Surface.ROTATION_0)
            } else {
                @Suppress("DEPRECATION")
                (context.getSystemService(Context.WINDOW_SERVICE) as? android.view.WindowManager)?.defaultDisplay?.rotation
                    ?: android.view.Surface.ROTATION_0
            }
            val (axisX, axisY) = when (rotation) {
                android.view.Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                android.view.Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                android.view.Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
            val matrixToUse = if (axisX == SensorManager.AXIS_X && axisY == SensorManager.AXIS_Y) {
                rotationMatrix
            } else if (SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)) {
                remappedMatrix
            } else {
                rotationMatrix
            }
            SensorManager.getOrientation(matrixToUse, orientationAngles)
            return ((Math.toDegrees(orientationAngles[0].toDouble()) + 360.0) % 360.0).roundToInt() % 360
        }

        val listener = object : SensorEventListener {
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        publishHeadingIfChanged(computeRemappedAzimuthDeg())
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        if (event.values.size >= 3) {
                            System.arraycopy(event.values, 0, lastAccel, 0, 3)
                            hasAccel = true
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        if (event.values.size >= 3) {
                            System.arraycopy(event.values, 0, lastMagnet, 0, 3)
                            hasMagnet = true
                        }
                    }
                }
                if (rotationSensor == null && hasAccel && hasMagnet) {
                    if (SensorManager.getRotationMatrix(rotationMatrix, null, lastAccel, lastMagnet)) {
                        publishHeadingIfChanged(computeRemappedAzimuthDeg())
                    }
                }
            }
        }

        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else if (accelSensor != null && magnetSensor != null) {
            sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(listener, magnetSensor, SensorManager.SENSOR_DELAY_UI)
        }

        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    val compassText = headingDegrees?.let { deg ->
        "${azimuthToIndonesianDirection(deg)} ${deg}°"
    } ?: "--°"
    val battVoltText = batteryVolts?.takeIf { it > 1.0f }?.let { v ->
        String.format(Locale.US, "%.1fV", v)
    }
    val accent = MaterialTheme.colorScheme.primary
    val cardShape = RoundedCornerShape(22.dp)
    val bgBrush = if (isDark) {
        Brush.horizontalGradient(
            colors = listOf(Color(0xFF0E1826), Color(0xFF0B131E))
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(Color(0xFFFFFFFF), Color(0xFFF3F7FC))
        )
    }

    Surface(
        color = Color.Transparent,
        shape = cardShape,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (isDark) accent.copy(alpha = 0.28f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_smart_cockpit_hud")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgBrush)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Modern Compact Telemetry Strip: Clock, Compass, Vehicle Aki (V), Phone Battery (%)
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                HudMiniMetric(
                    icon = Icons.Filled.Schedule,
                    label = clockText,
                    tint = MaterialTheme.colorScheme.onSurface
                )
                HudMiniMetric(
                    icon = Icons.Filled.Explore,
                    label = compassText,
                    tint = MaterialTheme.colorScheme.secondary
                )
                if (battVoltText != null) {
                    val lowAki = batteryVolts < 11.8f
                    HudMiniMetric(
                        icon = Icons.Filled.Bolt,
                        label = "AKI $battVoltText",
                        tint = if (lowAki) MaterialTheme.colorScheme.error else accent
                    )
                }
                HudMiniMetric(
                    icon = Icons.Filled.BatteryStd,
                    label = if (batteryPct in 0..100) "HP $batteryPct%" else "HP --%",
                    tint = when {
                        batteryPct in 0..20 -> MaterialTheme.colorScheme.error
                        batteryPct in 21..45 -> accent
                        else -> MaterialTheme.colorScheme.tertiary
                    }
                )
            }

            if (warmUpTimer.isRunning) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hud_warmup_indicator"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = "Pemanas mesin sedang aktif",
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "PEMANAS MESIN AKTIF",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }
                        Text(
                            text = warmUpTimer.formattedRemaining,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = accent
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(accent.copy(alpha = if (isDark) 0.18f else 0.14f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction = warmUpTimer.progress.coerceIn(0.02f, 1f))
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(accent, MaterialTheme.colorScheme.tertiary)
                                    )
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HudMiniMetric(
    icon: ImageVector,
    label: String,
    tint: Color
) {
    Row(
        modifier = Modifier.padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
internal fun GloveStateChip(
    label: String,
    containerColor: Color,
    contentColor: Color? = null
) {
    val resolvedContentColor = contentColor
        ?: if (containerColor.luminance() > 0.44f) Color(0xFF0A141E) else Color.White
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 11.sp),
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.5.sp,
            color = resolvedContentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp)
        )
    }
}

private fun readPhoneBatteryPercent(context: Context): Int {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val prop = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
    if (prop in 0..100) return prop
    val intent = runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    return if (level >= 0 && scale > 0) (level * 100) / scale else -1
}

private val COMPASS_DIRECTIONS = arrayOf("U", "TL", "T", "TG", "S", "BD", "B", "BL")

private fun azimuthToIndonesianDirection(degrees: Int): String {
    val index = (((degrees + 22.5) % 360.0) / 45.0).toInt().coerceIn(0, 7)
    return COMPASS_DIRECTIONS[index]
}

@Composable
internal fun GloveRadarDot(
    dotColor: Color,
    shouldPulse: Boolean
) {
    val alphaState = if (shouldPulse) {
        val transition = rememberInfiniteTransition(label = "glove_radar_pulse")
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glove_radar_alpha"
        )
    } else {
        null
    }
    Box(
        modifier = Modifier
            .size(10.dp)
            .graphicsLayer { alpha = alphaState?.value ?: 0.85f }
            .clip(CircleShape)
            .background(dotColor)
    )
}

@Composable
internal fun GloveStarterOrbCanvas(
    isStarterLocked: Boolean,
    isStarterPressed: Boolean,
    ignitionOn: Boolean,
    starterAccent: Color,
    smartClickCount: Int = 0,
    isSmartProcessing: Boolean = false
) {
    val isSmartActive = smartClickCount > 0 || isSmartProcessing
    val smartPulse = if (isSmartActive) {
        val transition = rememberInfiniteTransition(label = "glove_smart_pulse_transition")
        val expansion = transition.animateFloat(
            initialValue = 0.95f,
            targetValue = 1.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(if (isSmartProcessing) 340 else 500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glove_smart_expansion"
        )
        val alphaVal = transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 0.85f,
            animationSpec = infiniteRepeatable(
                animation = tween(if (isSmartProcessing) 340 else 500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glove_smart_alpha"
        )
        expansion to alphaVal
    } else {
        null
    }

    val spinState = if (isStarterPressed || isSmartProcessing) {
        val transition = rememberInfiniteTransition(label = "glove_starter_spin_transition")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(if (isSmartProcessing) 550 else 850, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "glove_starter_spin"
        )
    } else {
        null
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val baseRadius = size.minDimension * 0.36f
        val pulseGlow = smartPulse?.second?.value
        val pulseExpansion = smartPulse?.first?.value ?: 1f
        val glowAlpha = when {
            isSmartActive -> (pulseGlow ?: 0.5f) * 0.85f
            isStarterLocked -> 0.08f
            isStarterPressed -> 0.54f
            // Static glow when riding with ignition ON to avoid continuous 60-120fps GPU redraws in Mode Stang
            ignitionOn -> 0.34f
            else -> 0.08f
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    starterAccent.copy(alpha = glowAlpha),
                    Color.Transparent
                ),
                center = center,
                radius = baseRadius * 1.55f * pulseExpansion
            )
        )
        if (smartPulse != null) {
            drawCircle(
                color = starterAccent.copy(alpha = (pulseGlow ?: 0.5f) * 0.70f),
                radius = baseRadius * pulseExpansion,
                style = Stroke(width = 3.5.dp.toPx())
            )
        }
        drawCircle(
            color = starterAccent.copy(
                alpha = when {
                    isSmartActive -> 0.90f
                    isStarterLocked -> 0.28f
                    ignitionOn || isStarterPressed -> 0.72f
                    else -> 0.25f
                }
            ),
            radius = baseRadius,
            style = Stroke(width = 4.dp.toPx())
        )
        if (isStarterPressed || isSmartProcessing) {
            drawArc(
                color = starterAccent,
                startAngle = spinState?.value ?: 0f,
                sweepAngle = if (isSmartProcessing) 150f else 110f,
                useCenter = false,
                topLeft = Offset(center.x - baseRadius, center.y - baseRadius),
                size = Size(baseRadius * 2f, baseRadius * 2f),
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}
