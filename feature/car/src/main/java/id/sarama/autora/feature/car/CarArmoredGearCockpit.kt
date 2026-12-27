package id.sarama.autora.feature.car

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.core.designsystem.R
import id.sarama.autora.ui.theme.ChakraPetchFamily

/**
 * Palette tokens for the unified heavy industrial riveted armor cockpit shared by:
 * - Tema 2 (`GT_GRAND_TOURER`) -> Copper Armor (ref 1798359606263.jpg)
 * - Tema 6 (`DAYLIGHT_CRYSTAL`) -> Emerald Armor (ref 1798360706467.jpg)
 */
@Immutable
internal data class ArmoredGearPalette(
    val accent: Color,
    val glow: Color,
    val glowSecondary: Color,
    val plateTop: Color,
    val plateBottom: Color,
    val plateFrame: Color,
    val frameHighlight: Color,
    val bracketFillTop: Color,
    val bracketFillBottom: Color,
    val bracketRim: Color,
    val gearBezel: Color,
    val rivetTint: Color,
    val activeFillTop: Color,
    val activeFillBottom: Color,
    val activeContentTint: Color
)

/** Builds the swept concave riveted armor wing path hugging the central gear dial. */
private fun buildArmorWingPath(
    corner: CarQuadCorner,
    w: Float,
    h: Float,
    inset: Float = 0f
): Path {
    val l = inset
    val t = inset
    val r = w - inset
    val b = h - inset
    val iw = (r - l).coerceAtLeast(1f)
    val ih = (b - t).coerceAtLeast(1f)
    val cr = minOf(iw, ih) * 0.14f
    // Outer taper creates the sweeping armored fairing silhouette matching both references
    val outerTaper = iw * 0.085f
    // Inner concave sweep hugs the 12-tooth gear dial
    val innerSweep = iw * 0.16f
    val innerBell = iw * 0.095f

    return Path().apply {
        when (corner) {
            CarQuadCorner.TOP_LEFT -> {
                moveTo(l + outerTaper + cr, t)
                lineTo(r - cr * 0.6f, t + ih * 0.04f)
                quadraticTo(r, t + ih * 0.05f, r - innerBell * 0.15f, t + ih * 0.20f)
                quadraticTo(r - innerSweep, t + ih * 0.62f, r - innerSweep * 0.72f, b - cr * 0.5f)
                quadraticTo(r - innerSweep * 0.60f, b, r - innerSweep * 0.60f - cr, b)
                lineTo(l + cr, b)
                quadraticTo(l, b, l, b - cr)
                lineTo(l + outerTaper * 0.92f, t + cr)
                quadraticTo(l + outerTaper, t, l + outerTaper + cr, t)
            }
            CarQuadCorner.TOP_RIGHT -> {
                moveTo(l + cr * 0.6f, t + ih * 0.04f)
                lineTo(r - outerTaper - cr, t)
                quadraticTo(r - outerTaper, t, r - outerTaper * 0.92f, t + cr)
                lineTo(r, b - cr)
                quadraticTo(r, b, r - cr, b)
                lineTo(l + innerSweep * 0.60f + cr, b)
                quadraticTo(l + innerSweep * 0.60f, b, l + innerSweep * 0.72f, b - cr * 0.5f)
                quadraticTo(l + innerSweep, t + ih * 0.62f, l + innerBell * 0.15f, t + ih * 0.20f)
                quadraticTo(l, t + ih * 0.05f, l + cr * 0.6f, t + ih * 0.04f)
            }
            CarQuadCorner.BOTTOM_LEFT -> {
                moveTo(l + cr, t)
                lineTo(r - innerSweep * 0.60f - cr, t)
                quadraticTo(r - innerSweep * 0.60f, t, r - innerSweep * 0.72f, t + cr * 0.5f)
                quadraticTo(r - innerSweep, b - ih * 0.62f, r - innerBell * 0.15f, b - ih * 0.20f)
                quadraticTo(r, b - ih * 0.05f, r - cr * 0.6f, b - ih * 0.04f)
                lineTo(l + outerTaper + cr, b)
                quadraticTo(l + outerTaper, b, l + outerTaper * 0.92f, b - cr)
                lineTo(l, t + cr)
                quadraticTo(l, t, l + cr, t)
            }
            CarQuadCorner.BOTTOM_RIGHT -> {
                moveTo(l + innerSweep * 0.60f + cr, t)
                lineTo(r - cr, t)
                quadraticTo(r, t, r, t + cr)
                lineTo(r - outerTaper * 0.92f, b - cr)
                quadraticTo(r - outerTaper, b, r - outerTaper - cr, b)
                lineTo(l + cr * 0.6f, b - ih * 0.04f)
                quadraticTo(l, b - ih * 0.05f, l + innerBell * 0.15f, b - ih * 0.20f)
                quadraticTo(l + innerSweep, b - ih * 0.62f, l + innerSweep * 0.72f, t + cr * 0.5f)
                quadraticTo(l + innerSweep * 0.60f, t, l + innerSweep * 0.60f + cr, t)
            }
        }
        close()
    }
}

/** Draws a single machined phillips rivet dot at the specified point. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSingleRivet(
    center: Offset,
    radiusPx: Float,
    isDark: Boolean,
    rivetTint: Color
) {
    val baseFill = if (isDark) Color(0xFF4C5552) else Color(0xFF94A39D)
    val fill = lerp(baseFill, rivetTint, if (isDark) 0.58f else 0.44f)
    val shadow = if (isDark) Color(0xFF101212) else Color(0xFF3E4240)
    val hi = if (isDark) Color.White.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.78f)
    drawCircle(color = shadow.copy(alpha = 0.72f), radius = radiusPx + 0.65.dp.toPx(), center = Offset(center.x, center.y + 0.45.dp.toPx()))
    drawCircle(color = fill, radius = radiusPx, center = center)
    drawCircle(color = hi, radius = radiusPx, center = center, style = Stroke(width = 0.55.dp.toPx()))
    drawLine(
        color = shadow,
        start = Offset(center.x - radiusPx * 0.6f, center.y - radiusPx * 0.6f),
        end = Offset(center.x + radiusPx * 0.6f, center.y + radiusPx * 0.6f),
        strokeWidth = 0.75.dp.toPx()
    )
}

/**
 * Shared Copper Armor (Tema 2) & Emerald Armor (Tema 6) cockpit layout.
 * Features vertical riveted side bumper brackets with curved glowing energy slits,
 * 4 swept concave riveted armor wings flanking the 12-tooth notched gear starter dial,
 * and double-beveled riveted steel plates for AKSI CEPAT & KEAMANAN & SISTEM.
 */
@Composable
internal fun CarArmoredGearCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    armor: ArmoredGearPalette,
    callbacks: CarCockpitCallbacks
) {
    val isDark = palette.isDark
    val alertRed = if (isDark) Color(0xFFF43F5E) else Color(0xFFDC2626)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        CarTelemetryStatusStrip(
            state = state,
            palette = palette,
            onTurnOffHazard = { if (state.hazardOn) callbacks.onToggleHazard() }
        )

        CarCockpitSectionHeader(
            title = "KONTROL UTAMA",
            isDark = isDark,
            accent = armor.accent,
            showLines = false
        )

        // Central Hub: Side riveted brackets w/ glowing curved slits + 4 concave armor wings + giant gear dial
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(122.dp),
            contentAlignment = Alignment.Center
        ) {
            // Side riveted bumper brackets + curved neon energy slits
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val brW = 15.dp.toPx()
                val notchIn = 6.dp.toPx()
                val bevel = 2.dp.toPx()

                fun drawBracket(isLeft: Boolean) {
                    val path = Path().apply {
                        if (isLeft) {
                            moveTo(0f, 0f)
                            lineTo(brW + notchIn * 0.4f, 0f)
                            lineTo(brW, h * 0.22f)
                            quadraticTo(brW - notchIn * 0.55f, h * 0.50f, brW, h * 0.78f)
                            lineTo(brW + notchIn * 0.4f, h)
                            lineTo(0f, h)
                        } else {
                            moveTo(w, 0f)
                            lineTo(w - brW - notchIn * 0.4f, 0f)
                            lineTo(w - brW, h * 0.22f)
                            quadraticTo(w - brW + notchIn * 0.55f, h * 0.50f, w - brW, h * 0.78f)
                            lineTo(w - brW - notchIn * 0.4f, h)
                            lineTo(w, h)
                        }
                        close()
                    }
                    // Curved glowing energy slit tucked inside the bumper concave
                    val slitPath = Path().apply {
                        if (isLeft) {
                            moveTo(brW - 1.dp.toPx(), h * 0.25f)
                            quadraticTo(brW - notchIn * 0.72f, h * 0.50f, brW - 1.dp.toPx(), h * 0.75f)
                        } else {
                            moveTo(w - brW + 1.dp.toPx(), h * 0.25f)
                            quadraticTo(w - brW + notchIn * 0.72f, h * 0.50f, w - brW + 1.dp.toPx(), h * 0.75f)
                        }
                    }
                    drawPath(slitPath, armor.glow.copy(alpha = if (isDark) 0.28f else 0.22f), style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round))
                    drawPath(slitPath, armor.glow.copy(alpha = if (isDark) 0.78f else 0.65f), style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round))
                    drawPath(slitPath, lerp(armor.glow, Color.White, 0.45f), style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round))

                    // Bracket plate fill + raised bevel edge
                    drawPath(
                        path = path,
                        brush = Brush.verticalGradient(listOf(armor.bracketFillTop, armor.bracketFillBottom))
                    )
                    drawPath(
                        path = path,
                        color = armor.bracketRim,
                        style = Stroke(width = bevel)
                    )
                    drawPath(
                        path = path,
                        color = armor.frameHighlight,
                        style = Stroke(width = 0.75.dp.toPx())
                    )
                    // Top & bottom phillips rivets on each bracket
                    val rx = if (isLeft) brW * 0.45f else w - brW * 0.45f
                    drawSingleRivet(Offset(rx, 12.dp.toPx()), 2.1.dp.toPx(), isDark, armor.rivetTint)
                    drawSingleRivet(Offset(rx, h - 12.dp.toPx()), 2.1.dp.toPx(), isDark, armor.rivetTint)
                }

                drawBracket(isLeft = true)
                drawBracket(isLeft = false)
            }

            // 4 swept concave riveted wings inside the bumper brackets
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 17.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    CarArmorWingTile(
                        title = "KUNCI PINTU",
                        iconRes = R.drawable.ic_car_lock,
                        corner = CarQuadCorner.TOP_LEFT,
                        isActive = state.doorsLocked,
                        isDark = isDark,
                        armor = armor,
                        isGlassMode = palette.isGlassMode,
                        onClick = callbacks.onLockDoors,
                        modifier = Modifier.weight(1f).height(56.dp)
                    )
                    Spacer(modifier = Modifier.width(102.dp))
                    CarArmorWingTile(
                        title = "BUKA PINTU",
                        iconRes = R.drawable.ic_car_unlock,
                        corner = CarQuadCorner.TOP_RIGHT,
                        isActive = !state.doorsLocked,
                        isDark = isDark,
                        armor = armor,
                        isGlassMode = palette.isGlassMode,
                        onClick = callbacks.onUnlockDoors,
                        modifier = Modifier.weight(1f).height(56.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    CarArmorWingTile(
                        title = if (state.acOn) "AC/ACC ON" else "AC/ACC OFF",
                        iconRes = R.drawable.ic_car_climate,
                        corner = CarQuadCorner.BOTTOM_LEFT,
                        isActive = state.acOn,
                        isDark = isDark,
                        armor = armor,
                        isGlassMode = palette.isGlassMode,
                        onClick = callbacks.onToggleAcc,
                        modifier = Modifier.weight(1f).height(56.dp)
                    )
                    Spacer(modifier = Modifier.width(102.dp))
                    CarArmorWingTile(
                        title = if (state.ignitionOn) "KONTAK ON" else "KONTAK OFF",
                        iconRes = R.drawable.ic_dial_contact,
                        corner = CarQuadCorner.BOTTOM_RIGHT,
                        isActive = state.ignitionOn,
                        isDark = isDark,
                        armor = armor,
                        isGlassMode = palette.isGlassMode,
                        onClick = callbacks.onToggleKontakOn,
                        modifier = Modifier.weight(1f).height(56.dp)
                    )
                }
            }

            // Central 12-tooth notched metallic gear starter dial
            CarReferenceStarterDial(
                state = state,
                palette = palette,
                callbacks = callbacks,
                dialStyle = CarDialStyle.ARMOR_GEAR_RING,
                primaryAccent = armor.glow,
                secondaryAccent = armor.glowSecondary,
                bezelTint = armor.gearBezel,
                dialSize = 118.dp
            )
        }

        CarCockpitSectionHeader(
            title = "AKSI CEPAT",
            isDark = isDark,
            accent = armor.accent,
            showLines = false
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            CarArmorPlateTile(
                title = if (state.warmUpRunning) formatCarWarmUpLabel(state.warmUpRemainingSeconds) else "PANASKAN",
                iconRes = R.drawable.ic_quick_warmup,
                isActive = state.warmUpRunning,
                isDark = isDark,
                armor = armor,
                isGlassMode = palette.isGlassMode,
                fontSize = 8.3f,
                iconSize = 13.5.dp,
                onClick = callbacks.onOpenWarmUp,
                modifier = Modifier.weight(1f).height(42.dp)
            )
            CarArmorPlateTile(
                title = if (state.sirenActive) "STOP CARI" else "CARI MOBIL",
                iconRes = R.drawable.ic_car_siren,
                isActive = state.sirenActive,
                accentOverride = if (state.sirenActive) alertRed else null,
                isDark = isDark,
                armor = armor,
                isGlassMode = palette.isGlassMode,
                fontSize = 8.3f,
                iconSize = 13.5.dp,
                onClick = { if (state.sirenActive) callbacks.onSirenOff() else callbacks.onSirenOn() },
                modifier = Modifier.weight(1f).height(42.dp)
            )
            CarArmorPlateTile(
                title = "MODE SENYAP",
                iconRes = R.drawable.ic_car_silent,
                isActive = state.silenceModeOn,
                isDark = isDark,
                armor = armor,
                isGlassMode = palette.isGlassMode,
                fontSize = 8.0f,
                iconSize = 13.5.dp,
                onClick = callbacks.onToggleSilence,
                modifier = Modifier.weight(1f).height(42.dp)
            )
        }

        CarCockpitSectionHeader(
            title = "KEAMANAN & SISTEM",
            isDark = isDark,
            accent = armor.accent,
            showLines = false
        )
        val hijackActive = state.hijackStage > 0
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            CarArmorPlateTile(
                title = when {
                    hijackActive -> "BEGAL T${state.hijackStage}!"
                    state.antiBegalOn -> "ANTI-BEGAL"
                    else -> "BEGAL OFF"
                },
                iconRes = R.drawable.ic_car_shield,
                isActive = state.antiBegalOn || hijackActive,
                accentOverride = if (hijackActive) alertRed else null,
                isDark = isDark,
                armor = armor,
                horizontal = true,
                strongActiveFill = hijackActive,
                isGlassMode = palette.isGlassMode,
                fontSize = 9.0f,
                iconSize = 14.dp,
                onClick = callbacks.onToggleAntiBegal,
                modifier = Modifier.weight(1f).height(38.dp)
            )
            CarArmorPlateTile(
                title = when {
                    state.ignTamperActive -> "JUMPER!"
                    state.lockModeAman -> "MODE AMAN"
                    else -> "MODE NORMAL"
                },
                iconRes = if (state.ignTamperActive) R.drawable.ic_car_lock else R.drawable.ic_car_shield,
                isActive = state.ignTamperActive || state.lockModeAman,
                accentOverride = if (state.ignTamperActive) alertRed else null,
                isDark = isDark,
                armor = armor,
                horizontal = true,
                strongActiveFill = state.ignTamperActive,
                isGlassMode = palette.isGlassMode,
                fontSize = 8.9f,
                iconSize = 14.dp,
                onClick = callbacks.onToggleModeAman,
                modifier = Modifier.weight(1f).height(38.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            CarArmorPlateTile(
                title = "ALARM REM",
                iconRes = R.drawable.ic_car_brake_alarm,
                isActive = state.alarmBrakeOn,
                isDark = isDark,
                armor = armor,
                isGlassMode = palette.isGlassMode,
                fontSize = 8.2f,
                iconSize = 13.5.dp,
                onClick = callbacks.onToggleAlarmBrake,
                modifier = Modifier.weight(1f).height(42.dp)
            )
            CarArmorPlateTile(
                title = "REMOTE FISIK",
                iconRes = R.drawable.ic_util_rf,
                isActive = state.remoteRfOn,
                isDark = isDark,
                armor = armor,
                strongActiveFill = true,
                isGlassMode = palette.isGlassMode,
                fontSize = 7.9f,
                iconSize = 13.5.dp,
                onClick = callbacks.onToggleRemoteRf,
                modifier = Modifier.weight(1.04f).height(42.dp)
            )
            CarArmorPlateTile(
                title = "MODE BENGKEL",
                iconRes = R.drawable.ic_util_workshop,
                isActive = state.valetModeOn,
                isDark = isDark,
                armor = armor,
                isGlassMode = palette.isGlassMode,
                fontSize = 7.7f,
                iconSize = 13.5.dp,
                onClick = callbacks.onToggleValetMode,
                modifier = Modifier.weight(1.04f).height(42.dp)
            )
        }
    }
}

@Composable
private fun CarArmorWingTile(
    title: String,
    @DrawableRes iconRes: Int,
    corner: CarQuadCorner,
    isActive: Boolean,
    isDark: Boolean,
    armor: ArmoredGearPalette,
    isGlassMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.955f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "armor_wing_press"
    )
    val bgTop by animateColorAsState(
        targetValue = when {
            isActive && isDark -> lerp(armor.plateTop, armor.glow, 0.24f)
            isActive && !isDark -> lerp(armor.plateTop, armor.accent, 0.16f)
            isPressed -> lerp(armor.plateTop, armor.glow, 0.14f)
            isGlassMode -> armor.plateTop.copy(alpha = if (isDark) 0.78f else 0.85f)
            else -> armor.plateTop
        },
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "armor_wing_bg_top"
    )
    val bgBot by animateColorAsState(
        targetValue = when {
            isActive && isDark -> lerp(armor.plateBottom, armor.glow, 0.14f)
            isActive && !isDark -> lerp(armor.plateBottom, armor.accent, 0.10f)
            isGlassMode -> armor.plateBottom.copy(alpha = if (isDark) 0.70f else 0.80f)
            else -> armor.plateBottom
        },
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "armor_wing_bg_bot"
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            isActive || isPressed -> if (isDark) lerp(armor.glow, Color.White, 0.22f) else armor.accent
            isDark -> lerp(armor.accent, Color(0xFFDCE3DF), 0.18f)
            else -> lerp(Color(0xFF1F2925), armor.accent, 0.55f)
        },
        animationSpec = tween(160),
        label = "armor_wing_icon"
    )

    val outerShape = androidx.compose.foundation.shape.GenericShape { s, _ ->
        addPath(buildArmorWingPath(corner, s.width, s.height, inset = 0f))
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(outerShape)
            .drawBehind {
                val outerPath = buildArmorWingPath(corner, size.width, size.height, inset = 0.8.dp.toPx())
                val innerPath = buildArmorWingPath(corner, size.width, size.height, inset = 3.6.dp.toPx())

                // Metallic outer housing gradient
                drawPath(
                    path = outerPath,
                    brush = Brush.verticalGradient(listOf(armor.plateFrame, lerp(armor.plateFrame, Color.Black, 0.35f)))
                )
                // Inner armor panel fill
                clipPath(innerPath) {
                    drawRect(brush = Brush.verticalGradient(listOf(bgTop, bgBot)))
                }
                // Crisp metallic highlight + subtle accent rim
                drawPath(
                    path = outerPath,
                    color = if (isActive || isPressed) armor.glow.copy(alpha = 0.90f) else armor.frameHighlight,
                    style = Stroke(width = if (isActive || isPressed) 1.5.dp.toPx() else 1.dp.toPx())
                )
                drawPath(
                    path = innerPath,
                    color = armor.glow.copy(alpha = if (isActive) 0.72f else if (isDark) 0.28f else 0.24f),
                    style = Stroke(width = 0.9.dp.toPx())
                )

                // 4 inset corner phillips rivets matched to the swept wing geometry
                val rr = 1.65.dp.toPx()
                val pts = when (corner) {
                    CarQuadCorner.TOP_LEFT -> listOf(
                        Offset(size.width * 0.16f, 8.dp.toPx()),
                        Offset(size.width * 0.80f, 10.dp.toPx()),
                        Offset(size.width * 0.10f, size.height - 8.dp.toPx()),
                        Offset(size.width * 0.76f, size.height - 8.dp.toPx())
                    )
                    CarQuadCorner.TOP_RIGHT -> listOf(
                        Offset(size.width * 0.20f, 10.dp.toPx()),
                        Offset(size.width * 0.84f, 8.dp.toPx()),
                        Offset(size.width * 0.24f, size.height - 8.dp.toPx()),
                        Offset(size.width * 0.90f, size.height - 8.dp.toPx())
                    )
                    CarQuadCorner.BOTTOM_LEFT -> listOf(
                        Offset(size.width * 0.10f, 8.dp.toPx()),
                        Offset(size.width * 0.76f, 8.dp.toPx()),
                        Offset(size.width * 0.16f, size.height - 8.dp.toPx()),
                        Offset(size.width * 0.80f, size.height - 10.dp.toPx())
                    )
                    CarQuadCorner.BOTTOM_RIGHT -> listOf(
                        Offset(size.width * 0.24f, 8.dp.toPx()),
                        Offset(size.width * 0.90f, 8.dp.toPx()),
                        Offset(size.width * 0.20f, size.height - 10.dp.toPx()),
                        Offset(size.width * 0.84f, size.height - 8.dp.toPx())
                    )
                }
                pts.forEach { drawSingleRivet(it, rr, isDark, armor.rivetTint) }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(
                start = if (corner == CarQuadCorner.TOP_LEFT || corner == CarQuadCorner.BOTTOM_LEFT) 8.dp else 14.dp,
                end = if (corner == CarQuadCorner.TOP_LEFT || corner == CarQuadCorner.BOTTOM_LEFT) 14.dp else 8.dp,
                top = 4.dp,
                bottom = 4.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        val textColor = if (isDark) Color(0xFFF3F5F4) else Color(0xFF141816)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                fontFamily = ChakraPetchFamily,
                fontSize = 8.4.sp,
                lineHeight = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun CarArmorPlateTile(
    title: String,
    @DrawableRes iconRes: Int,
    isActive: Boolean,
    isDark: Boolean,
    armor: ArmoredGearPalette,
    accentOverride: Color? = null,
    horizontal: Boolean = false,
    strongActiveFill: Boolean = false,
    isGlassMode: Boolean = false,
    iconSize: Dp = 14.dp,
    fontSize: Float = 8.3f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = accentOverride ?: armor.accent
    val glow = accentOverride ?: armor.glow
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.955f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "armor_plate_press"
    )
    val popScale = remember { Animatable(1f) }
    var prev by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(isActive) {
        val old = prev
        prev = isActive
        if (old != null && old != isActive) {
            popScale.snapTo(0.935f)
            popScale.animateTo(1f, spring(dampingRatio = 0.56f, stiffness = 500f))
        }
    }

    val useStrongFill = isActive && strongActiveFill
    val bgTop by animateColorAsState(
        targetValue = when {
            useStrongFill && accentOverride != null -> lerp(accentOverride, Color.White, 0.14f)
            useStrongFill -> armor.activeFillTop
            isActive && isDark -> lerp(armor.plateTop, glow, 0.24f)
            isActive && !isDark -> lerp(armor.plateTop, accent, 0.18f)
            isPressed -> lerp(armor.plateTop, glow, 0.14f)
            isGlassMode -> armor.plateTop.copy(alpha = if (isDark) 0.78f else 0.86f)
            else -> armor.plateTop
        },
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "armor_plate_bg_top"
    )
    val bgBot by animateColorAsState(
        targetValue = when {
            useStrongFill && accentOverride != null -> lerp(accentOverride, Color.Black, 0.28f)
            useStrongFill -> armor.activeFillBottom
            isActive && isDark -> lerp(armor.plateBottom, glow, 0.12f)
            isActive && !isDark -> lerp(armor.plateBottom, accent, 0.12f)
            isGlassMode -> armor.plateBottom.copy(alpha = if (isDark) 0.70f else 0.80f)
            else -> armor.plateBottom
        },
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "armor_plate_bg_bot"
    )
    val contentTint by animateColorAsState(
        targetValue = when {
            useStrongFill -> armor.activeContentTint
            isActive || isPressed -> if (isDark) lerp(glow, Color.White, 0.22f) else accent
            isDark -> lerp(accent, Color(0xFFDDE3E0), 0.20f)
            else -> lerp(Color(0xFF1F2724), accent, 0.48f)
        },
        animationSpec = tween(160),
        label = "armor_plate_icon"
    )
    val textColor = when {
        useStrongFill -> armor.activeContentTint
        isDark -> Color(0xFFF3F5F4)
        else -> Color(0xFF121815)
    }
    val plateShape = androidx.compose.foundation.shape.RoundedCornerShape(9.dp)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = popScale.value * pressScale
                scaleY = popScale.value * pressScale
            }
            .clip(plateShape)
            .drawBehind {
                val crOuter = CornerRadius(9.dp.toPx(), 9.dp.toPx())
                val crInner = CornerRadius(6.5.dp.toPx(), 6.5.dp.toPx())
                val padIn = 2.4.dp.toPx()

                // Outer metallic bevel housing
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        if (useStrongFill) listOf(lerp(glow, Color.White, 0.28f), lerp(glow, Color.Black, 0.30f))
                        else listOf(armor.plateFrame, lerp(armor.plateFrame, Color.Black, 0.35f))
                    ),
                    cornerRadius = crOuter
                )
                // Inner beveled plate fill
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(bgTop, bgBot)),
                    topLeft = Offset(padIn, padIn),
                    size = Size(size.width - padIn * 2f, size.height - padIn * 2f),
                    cornerRadius = crInner
                )
                // Highlight rim & glowing accent groove
                drawRoundRect(
                    color = when {
                        useStrongFill -> Color.White.copy(alpha = 0.42f)
                        isActive || isPressed -> glow.copy(alpha = 0.90f)
                        else -> armor.frameHighlight
                    },
                    topLeft = Offset(0.6.dp.toPx(), 0.6.dp.toPx()),
                    size = Size(size.width - 1.2.dp.toPx(), size.height - 1.2.dp.toPx()),
                    cornerRadius = crOuter,
                    style = Stroke(width = if (isActive || isPressed) 1.3.dp.toPx() else 0.9.dp.toPx())
                )
                drawRoundRect(
                    color = when {
                        useStrongFill -> lerp(glow, Color.White, 0.55f).copy(alpha = 0.48f)
                        isActive -> glow.copy(alpha = 0.68f)
                        else -> glow.copy(alpha = if (isDark) 0.34f else 0.24f)
                    },
                    topLeft = Offset(padIn, padIn),
                    size = Size(size.width - padIn * 2f, size.height - padIn * 2f),
                    cornerRadius = crInner,
                    style = Stroke(width = 0.9.dp.toPx())
                )
                // 4 corner phillips rivets
                val rivetInsetX = 6.2.dp.toPx()
                val rivetInsetY = 6.2.dp.toPx()
                val rr = 1.6.dp.toPx()
                val rivetColor = if (useStrongFill) lerp(glow, Color.White, 0.35f) else armor.rivetTint
                drawSingleRivet(Offset(rivetInsetX, rivetInsetY), rr, isDark, rivetColor)
                drawSingleRivet(Offset(size.width - rivetInsetX, rivetInsetY), rr, isDark, rivetColor)
                drawSingleRivet(Offset(rivetInsetX, size.height - rivetInsetY), rr, isDark, rivetColor)
                drawSingleRivet(Offset(size.width - rivetInsetX, size.height - rivetInsetY), rr, isDark, rivetColor)
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        if (horizontal) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
            ) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = title,
                    tint = contentTint,
                    modifier = Modifier.size(iconSize)
                )
                Text(
                    text = title,
                    fontFamily = ChakraPetchFamily,
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize + 1.5f).sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = title,
                    tint = contentTint,
                    modifier = Modifier.size(iconSize)
                )
                Spacer(modifier = Modifier.height(1.5.dp))
                Text(
                    text = title,
                    fontFamily = ChakraPetchFamily,
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize + 1.3f).sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
