package com.sarama.autora.feature.car

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sarama.autora.core.designsystem.R
import com.sarama.autora.ui.theme.CarCockpitTheme
import com.sarama.autora.ui.theme.ChakraPetchFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ============================================================================
// 6 FLAGSHIP BIKORA CAR PRO COCKPIT THEMES (DARK + LIGHT MODE, PCB V4.3 X3)
// ============================================================================
// 1. EXECUTIVE_CHAMPAGNE -> Quadrant Executive (4-Kuadran + Dial Krom)
// 2. GT_GRAND_TOURER     -> Turbine GT Wing    (Sayap Kiri-Kanan + Hex Grid)
// 3. NORDIC_CABIN_MIST   -> Nordic Radial Hub  (6-Petal Radial Hub)
// 4. URBAN_EV_MINIMAL    -> EV Minimal Console (Konsol Dasbor 3-Pod)
// 5. MIDNIGHT_LOUNGE     -> Midnight Arc HUD   (Twin Top Arcs + Side Fins)
// 6. DAYLIGHT_CRYSTAL    -> Crystal Shield     (Perisai Neon Lega)
// ============================================================================

@Composable
fun CarReferenceCockpitSection(
    carTheme: CarCockpitTheme,
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks
) {
    when (carTheme) {
        CarCockpitTheme.EXECUTIVE_CHAMPAGNE -> CarQuadrantCockpit(state, palette, callbacks)
        CarCockpitTheme.GT_GRAND_TOURER -> CarTurbineWingCockpit(state, palette, callbacks)
        CarCockpitTheme.NORDIC_CABIN_MIST -> CarRadialHubCockpit(state, palette, callbacks)
        CarCockpitTheme.URBAN_EV_MINIMAL -> CarConsoleCockpit(state, palette, callbacks)
        CarCockpitTheme.MIDNIGHT_LOUNGE -> CarArcHudCockpit(state, palette, callbacks)
        CarCockpitTheme.DAYLIGHT_CRYSTAL -> CarShieldCockpit(state, palette, callbacks)
    }
}

// ============================================================================
// CUSTOM AUTOMOTIVE SHAPES (CONCAVE CUTOUTS, WINGS, HEX, ARCS)
// ============================================================================

// ============================================================================
// 6 CAR PRO LAYOUTS (SEMUA UNIK, 0 DUPLIKASI, MUAT 1 LAYAR)
// ============================================================================

@Composable
private fun CarQuadrantCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(138.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(106.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CarPanelTile(
                    title = "KUNCI PINTU",
                    subtitle = "",
                    iconRes = R.drawable.ic_car_lock,
                    accent = palette.neonCyan,
                    isActive = state.doorsLocked,
                    palette = palette,
                    shape = carQuadrantShape(CarCutoutCorner.BOTTOM_END),
                    onClick = callbacks.onLockDoors,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
                Spacer(modifier = Modifier.width(108.dp))
                CarPanelTile(
                    title = "BUKA PINTU",
                    subtitle = "",
                    iconRes = R.drawable.ic_car_unlock,
                    accent = palette.neonGreen,
                    isActive = !state.doorsLocked,
                    palette = palette,
                    shape = carQuadrantShape(CarCutoutCorner.BOTTOM_START),
                    onClick = callbacks.onUnlockDoors,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
            }

            CarMetallicStarterDial(
                state = state,
                palette = palette,
                callbacks = callbacks,
                dialSize = 138.dp,
                showTicks = true
            )
        }

        CarDailyActionGrid(
            state = state,
            palette = palette,
            callbacks = callbacks,
            tileShape = RoundedCornerShape(13.dp)
        )
    }
}

@Composable
private fun CarTurbineWingCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(138.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CarPanelTile(
                    title = "KUNCI\nPINTU",
                    subtitle = "",
                    iconRes = R.drawable.ic_car_lock,
                    accent = palette.neonAmber,
                    isActive = state.doorsLocked,
                    palette = palette,
                    shape = carWingShape(isLeft = true),
                    onClick = callbacks.onLockDoors,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
                Spacer(modifier = Modifier.width(114.dp))
                CarPanelTile(
                    title = "BUKA\nPINTU",
                    subtitle = "",
                    iconRes = R.drawable.ic_car_unlock,
                    accent = palette.neonCyan,
                    isActive = !state.doorsLocked,
                    palette = palette,
                    shape = carWingShape(isLeft = false),
                    onClick = callbacks.onUnlockDoors,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
            }

            CarMetallicStarterDial(
                state = state,
                palette = palette,
                callbacks = callbacks,
                dialSize = 132.dp,
                showTicks = true,
                darkCenterOnLightMode = true
            )
        }

        CarDailyActionGrid(
            state = state,
            palette = palette,
            callbacks = callbacks,
            tileShape = carHexShape(0.11f)
        )
    }
}

@Composable
private fun CarRadialHubCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks
) {
    val isDark = palette.isDark
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val outerR = size.minDimension * 0.48f
                val ringColor = palette.neonCyan.copy(alpha = if (isDark) 0.55f else 0.42f)
                val accentRing = palette.neonGreen.copy(alpha = if (isDark) 0.48f else 0.36f)

                val hexPath = Path().apply {
                    for (i in 0 until 6) {
                        val angle = (i * 60.0 - 30.0) * PI / 180.0
                        val px = cx + (outerR * 1.18f * cos(angle)).toFloat()
                        val py = cy + (outerR * sin(angle)).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(path = hexPath, color = ringColor, style = Stroke(width = 2.dp.toPx()))

                val arcR = outerR * 1.38f
                drawArc(
                    color = accentRing,
                    startAngle = 148f,
                    sweepAngle = 64f,
                    useCenter = false,
                    topLeft = Offset(cx - arcR, cy - arcR),
                    size = Size(arcR * 2f, arcR * 2f),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = ringColor,
                    startAngle = -32f,
                    sweepAngle = 64f,
                    useCenter = false,
                    topLeft = Offset(cx - arcR, cy - arcR),
                    size = Size(arcR * 2f, arcR * 2f),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            CarMetallicStarterDial(
                state = state,
                palette = palette,
                callbacks = callbacks,
                dialSize = 98.dp,
                showTicks = false
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CarPanelTile(
                title = "KUNCI PINTU",
                subtitle = "",
                iconRes = R.drawable.ic_car_lock,
                accent = palette.neonCyan,
                isActive = state.doorsLocked,
                palette = palette,
                shape = carHexShape(0.14f),
                onClick = callbacks.onLockDoors,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
            )
            CarPanelTile(
                title = "BUKA PINTU",
                subtitle = "",
                iconRes = R.drawable.ic_car_unlock,
                accent = palette.neonGreen,
                isActive = !state.doorsLocked,
                palette = palette,
                shape = carHexShape(0.14f),
                onClick = callbacks.onUnlockDoors,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
            )
        }

        CarDailyActionGrid(
            state = state,
            palette = palette,
            callbacks = callbacks,
            tileShape = carHexShape(0.10f)
        )
    }
}

@Composable
private fun CarConsoleCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks
) {
    val isDark = palette.isDark
    val consoleShape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(94.dp)
                    .clip(consoleShape)
                    .background(
                        when {
                            palette.isGlassMode && isDark -> Color(0x660E1621)
                            palette.isGlassMode -> Color(0x88EBF2FA)
                            isDark -> Color(0xFF0E1621)
                            else -> Color(0xFFEBF2FA)
                        }
                    )
                    .border(
                        1.dp,
                        if (isDark) Color(0xFF28384D) else Color(0xFFCBD8E6),
                        consoleShape
                    )
                    .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CarPanelTile(
                    title = "KUNCI PINTU",
                    subtitle = "",
                    iconRes = R.drawable.ic_car_lock,
                    accent = palette.neonCyan,
                    isActive = state.doorsLocked,
                    palette = palette,
                    shape = RoundedCornerShape(14.dp),
                    onClick = callbacks.onLockDoors,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
                Spacer(modifier = Modifier.width(116.dp))
                CarPanelTile(
                    title = "BUKA PINTU",
                    subtitle = "",
                    iconRes = R.drawable.ic_car_unlock,
                    accent = palette.neonGreen,
                    isActive = !state.doorsLocked,
                    palette = palette,
                    shape = RoundedCornerShape(14.dp),
                    onClick = callbacks.onUnlockDoors,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
            }

            CarMetallicStarterDial(
                state = state,
                palette = palette,
                callbacks = callbacks,
                dialSize = 132.dp,
                showTicks = true
            )
        }

        CarDailyActionGrid(
            state = state,
            palette = palette,
            callbacks = callbacks,
            tileShape = RoundedCornerShape(13.dp)
        )
    }
}

@Composable
private fun CarArcHudCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks
) {
    val isDark = palette.isDark
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CarPanelTile(
                title = "KUNCI PINTU",
                subtitle = "",
                iconRes = R.drawable.ic_car_lock,
                accent = palette.neonCyan,
                isActive = state.doorsLocked,
                palette = palette,
                shape = carTopArcShape(isLeft = true),
                onClick = callbacks.onLockDoors,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
            )
            CarPanelTile(
                title = "BUKA PINTU",
                subtitle = "",
                iconRes = R.drawable.ic_car_unlock,
                accent = palette.neonGreen,
                isActive = !state.doorsLocked,
                palette = palette,
                shape = carTopArcShape(isLeft = false),
                onClick = callbacks.onUnlockDoors,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
            ) {
                val cy = size.height / 2f
                val cx = size.width / 2f
                val finColor = palette.neonAmber.copy(alpha = if (isDark) 0.55f else 0.40f)
                val edgePad = 8.dp.toPx()
                val dialClearance = 56.dp.toPx()
                val rayStroke = 1.5.dp.toPx()
                drawLine(
                    brush = Brush.horizontalGradient(listOf(Color.Transparent, finColor)),
                    start = Offset(edgePad, cy),
                    end = Offset((cx - dialClearance).coerceAtLeast(edgePad), cy),
                    strokeWidth = rayStroke
                )
                drawLine(
                    brush = Brush.horizontalGradient(listOf(finColor, Color.Transparent)),
                    start = Offset((cx + dialClearance).coerceAtMost(size.width - edgePad), cy),
                    end = Offset(size.width - edgePad, cy),
                    strokeWidth = rayStroke
                )
            }
            CarMetallicStarterDial(
                state = state,
                palette = palette,
                callbacks = callbacks,
                dialSize = 98.dp,
                showTicks = true
            )
        }

        CarDailyActionGrid(
            state = state,
            palette = palette,
            callbacks = callbacks,
            tileShape = RoundedCornerShape(13.dp)
        )
    }
}

@Composable
private fun CarShieldCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks
) {
    val isDark = palette.isDark
    val bracketColor = palette.neonCyan.copy(alpha = if (isDark) 0.55f else 0.42f)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val pad = 4.dp.toPx()
                    val arm = 18.dp.toPx()
                    val stroke = 2.2.dp.toPx()
                    drawLine(bracketColor, Offset(pad, pad + arm), Offset(pad, pad), stroke, StrokeCap.Round)
                    drawLine(bracketColor, Offset(pad, pad), Offset(pad + arm, pad), stroke, StrokeCap.Round)
                    drawLine(bracketColor, Offset(size.width - pad - arm, pad), Offset(size.width - pad, pad), stroke, StrokeCap.Round)
                    drawLine(bracketColor, Offset(size.width - pad, pad), Offset(size.width - pad, pad + arm), stroke, StrokeCap.Round)
                    drawLine(bracketColor, Offset(pad, size.height - pad - arm), Offset(pad, size.height - pad), stroke, StrokeCap.Round)
                    drawLine(bracketColor, Offset(pad, size.height - pad), Offset(pad + arm, size.height - pad), stroke, StrokeCap.Round)
                    drawLine(bracketColor, Offset(size.width - pad - arm, size.height - pad), Offset(size.width - pad, size.height - pad), stroke, StrokeCap.Round)
                    drawLine(bracketColor, Offset(size.width - pad, size.height - pad - arm), Offset(size.width - pad, size.height - pad), stroke, StrokeCap.Round)
                }

                CarMetallicStarterDial(
                    state = state,
                    palette = palette,
                    callbacks = callbacks,
                    dialSize = 138.dp,
                    showTicks = true
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CarPanelTile(
                    title = "KUNCI PINTU",
                    subtitle = "",
                    iconRes = R.drawable.ic_car_lock,
                    accent = palette.neonRed,
                    isActive = state.doorsLocked,
                    palette = palette,
                    shape = carHexShape(0.14f),
                    onClick = callbacks.onLockDoors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
                CarPanelTile(
                    title = "BUKA PINTU",
                    subtitle = "",
                    iconRes = R.drawable.ic_car_unlock,
                    accent = palette.neonCyan,
                    isActive = !state.doorsLocked,
                    palette = palette,
                    shape = carHexShape(0.14f),
                    onClick = callbacks.onUnlockDoors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }

        CarDailyActionGrid(
            state = state,
            palette = palette,
            callbacks = callbacks,
            tileShape = carHexShape(0.12f)
        )
    }
}
