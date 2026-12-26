package id.sarama.autora.feature.motor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import id.sarama.autora.core.designsystem.R
import id.sarama.autora.ui.theme.MotorCockpitTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ============================================================================
// 6 FLAGSHIP MOTOR COCKPIT THEMES (DARK + LIGHT MODE REFERENCE-FAITHFUL)
// ============================================================================
// 1. MOTOSPORT_CYAN        -> Cyber Halo        (Busur Ganda + Sayap Cari/Panaskan + Dial + Keyless Switch)
// 2. BIKORA_RACING_AMBER   -> Turbine Wing      (Sayap Kiri-Kanan + Hex Grid)
// 3. NMAX_TOURING_SLATE    -> Hexagon Orbital   (6-Petal Radial Hub)
// 4. STEALTH_NIGHT_OPS     -> Chrono Console    (Konsol Dasbor Carbon 3-Pod)
// 5. GLOVE_TACTILE_HIGH_VIS-> Cyber Arc HUD     (Twin Top Arcs + Side Fins)
// 6. RETRO_STREET_VOLT     -> Tactical Shield   (Perisai Berlekuk Neon Besar)
// ============================================================================

@Composable
fun MotorReferenceCockpitSection(
    motorTheme: MotorCockpitTheme,
    state: MotorCockpitState,
    palette: MotorCockpitPalette,
    callbacks: MotorCockpitCallbacks
) {
    val actions = MotorCockpitBindings(
        state = state,
        callbacks = callbacks
    )

    when (motorTheme) {
        MotorCockpitTheme.MOTOSPORT_CYAN -> CyberHaloMotorCockpit(actions, palette)
        MotorCockpitTheme.BIKORA_RACING_AMBER -> TurbineWingMotorCockpit(actions, palette)
        MotorCockpitTheme.NMAX_TOURING_SLATE -> HexagonOrbitalMotorCockpit(actions, palette)
        MotorCockpitTheme.STEALTH_NIGHT_OPS -> ChronoConsoleMotorCockpit(actions, palette)
        MotorCockpitTheme.GLOVE_TACTILE_HIGH_VIS -> CyberArcHudMotorCockpit(actions, palette)
        MotorCockpitTheme.RETRO_STREET_VOLT -> TacticalShieldMotorCockpit(actions, palette)
    }
}

private val UNIFIED_MOTOR_CONTROL_HEIGHT = 136.dp

// ============================================================================
// TEMA 1: CYBER HALO (Opsi 1 OEM: Busur Ganda + Sayap Cari/Panaskan + Dial)
// ============================================================================
@Composable
private fun CyberHaloMotorCockpit(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette
) {
    val autoStartEditable = !actions.engineStarted
    val autoStartLit = actions.keylessOn && autoStartEditable
    val powerSaveAllowed = !actions.ignitionOn && !actions.engineStarted
    val tileShape = RoundedCornerShape(12.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        CockpitSectionHeader(title = "KONTROL UTAMA", palette = palette)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(164.dp)
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(44.dp)
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CyberHaloArcPetalTile(
                    title = "MODE AMAN",
                    iconRes = R.drawable.ic_motor_antitheft,
                    accent = palette.neonCyan,
                    isActive = actions.lockAman,
                    isLeft = true,
                    palette = palette,
                    onClick = { actions.callbacks.onModeAman() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
                CyberHaloArcPetalTile(
                    title = "MODE NORMAL",
                    iconRes = R.drawable.ic_motor_ignition,
                    accent = palette.neonGreen,
                    isActive = !actions.lockAman,
                    isLeft = false,
                    palette = palette,
                    onClick = { actions.callbacks.onModeNormal() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
                    .height(100.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReferencePanelTile(
                    title = "CARI\nMOTOR",
                    subtitle = "",
                    iconRes = R.drawable.ic_act_find_bike,
                    accent = palette.neonCyan,
                    isActive = false,
                    palette = palette,
                    shape = curvedWingShape(isLeft = true),
                    onClick = { actions.callbacks.onFindMotor() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
                Spacer(modifier = Modifier.width(104.dp))
                ReferencePanelTile(
                    title = if (actions.warmUpRunning) "PANAS\n${actions.warmUpRemainingSeconds} dtk" else "PANASKAN",
                    subtitle = "",
                    iconRes = R.drawable.ic_quick_warmup,
                    accent = palette.neonAmber,
                    isActive = actions.warmUpRunning,
                    palette = palette,
                    shape = curvedWingShape(isLeft = false),
                    onClick = actions.onOpenWarmUpSheet,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
            }

            MetallicCenterStartDial(
                actions = actions,
                palette = palette,
                dialSize = 116.dp,
                showTicks = false,
                sleekRingStyle = true,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        MotorIgnitionSwitchBar(
            ignitionOn = actions.ignitionOn,
            palette = palette,
            shape = RoundedCornerShape(999.dp),
            onClick = { actions.callbacks.onToggleIgnition() },
            centeredPill = true
        )

        CyberHaloKeylessToggleCard(
            isActive = autoStartLit,
            enabled = autoStartEditable,
            palette = palette,
            onClick = { if (autoStartEditable) actions.onToggleAutoStart() }
        )

        CockpitSectionHeader(title = "KEAMANAN & SISTEM", palette = palette)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CyberHaloHorizontalStatusTile(
                title = "SENSOR GETAR",
                statusText = if (actions.vibOn) "Aktif" else "Nonaktif",
                iconRes = R.drawable.ic_act_shock,
                accent = palette.neonRed,
                isActive = actions.vibOn,
                palette = palette,
                onClick = actions.onToggleVibrationSensor,
                modifier = Modifier.weight(1f)
            )
            CyberHaloHorizontalStatusTile(
                title = "MODE SENYAP",
                statusText = if (actions.silentOn) "Senyap" else "Normal",
                iconRes = R.drawable.ic_act_silent,
                accent = palette.neonCyan,
                isActive = actions.silentOn,
                palette = palette,
                onClick = actions.onToggleSilence,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ReferencePanelTile(
                title = "HEMAT DAYA",
                subtitle = "",
                iconRes = R.drawable.ic_act_batt_saver,
                accent = palette.neonRed,
                isActive = false,
                palette = palette,
                shape = tileShape,
                onClick = actions.onRequestPowerSave,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 36.dp)
                    .alpha(if (powerSaveAllowed) 1f else 0.45f)
            )
            ReferencePanelTile(
                title = "REMOTE FISIK",
                subtitle = "",
                iconRes = R.drawable.ic_util_rf,
                accent = palette.neonAmber,
                isActive = actions.remoteRfOn,
                palette = palette,
                shape = tileShape,
                onClick = actions.onToggleRemoteRf,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 36.dp)
            )
            ReferencePanelTile(
                title = "MODE BENGKEL",
                subtitle = "",
                iconRes = R.drawable.ic_util_workshop,
                accent = palette.neonGold,
                isActive = actions.valetOn,
                palette = palette,
                shape = tileShape,
                onClick = actions.onToggleValetMode,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 36.dp)
            )
        }
    }
}

// ============================================================================
// TEMA 2: TURBINE WING (Sayap Kiri-Kanan + Sleek Dial + Hex Grid)
// ============================================================================
@Composable
private fun TurbineWingMotorCockpit(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        CockpitSectionHeader(title = "KONTROL UTAMA", palette = palette)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(UNIFIED_MOTOR_CONTROL_HEIGHT),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ReferencePanelTile(
                    title = "MODE\nAMAN",
                    subtitle = "",
                    iconRes = R.drawable.ic_motor_antitheft,
                    accent = palette.neonAmber,
                    isActive = actions.lockAman,
                    palette = palette,
                    shape = curvedWingShape(isLeft = true),
                    onClick = { actions.callbacks.onModeAman() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
                Spacer(modifier = Modifier.width(114.dp))
                ReferencePanelTile(
                    title = "MODE\nNORMAL",
                    subtitle = "",
                    iconRes = R.drawable.ic_motor_ignition,
                    accent = palette.neonCyan,
                    isActive = !actions.lockAman,
                    palette = palette,
                    shape = curvedWingShape(isLeft = false),
                    onClick = { actions.callbacks.onModeNormal() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
            }

            MetallicCenterStartDial(
                actions = actions,
                palette = palette,
                dialSize = 132.dp,
                showTicks = false,
                darkCenterOnLightMode = true,
                sleekRingStyle = true
            )
        }

        MotorDailyActionGrid3x3(
            actions = actions,
            palette = palette,
            tileShape = chamferedHexShape(0.11f)
        )
    }
}

// ============================================================================
// TEMA 3: HEXAGON ORBITAL (Cincin Radar Heksagon + Pod Keamanan Bawah Dial)
// ============================================================================
@Composable
private fun HexagonOrbitalMotorCockpit(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette
) {
    val isDark = palette.isDark
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        CockpitSectionHeader(title = "KONTROL UTAMA", palette = palette)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(UNIFIED_MOTOR_CONTROL_HEIGHT),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Glowing Hexagonal Orbital Ring framing the Center Dial
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val outerR = size.minDimension * 0.48f
                    val ringColor = palette.neonCyan.copy(alpha = if (isDark) 0.55f else 0.42f)
                    val accentRing = palette.neonGreen.copy(alpha = if (isDark) 0.48f else 0.36f)

                    // Outer hexagonal orbital frame
                    val hexPath = Path().apply {
                        for (i in 0 until 6) {
                            val angle = (i * 60.0 - 30.0) * PI / 180.0
                            val px = cx + (outerR * 1.18f * cos(angle)).toFloat()
                            val py = cy + (outerR * sin(angle)).toFloat()
                            if (i == 0) moveTo(px, py) else lineTo(px, py)
                        }
                        close()
                    }
                    drawPath(
                        path = hexPath,
                        color = ringColor,
                        style = Stroke(width = 2.dp.toPx())
                    )

                    // Left & Right orbital radar arcs flanking the hexagon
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

                MetallicCenterStartDial(
                    actions = actions,
                    palette = palette,
                    dialSize = 90.dp,
                    showTicks = false,
                    sleekRingStyle = true
                )
            }

            // Twin chamfered hexagonal security pods directly below the orbital dial
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ReferencePanelTile(
                    title = "MODE AMAN",
                    subtitle = "",
                    iconRes = R.drawable.ic_motor_antitheft,
                    accent = palette.neonCyan,
                    isActive = actions.lockAman,
                    palette = palette,
                    shape = chamferedHexShape(0.14f),
                    onClick = { actions.callbacks.onModeAman() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
                ReferencePanelTile(
                    title = "MODE NORMAL",
                    subtitle = "",
                    iconRes = R.drawable.ic_motor_ignition,
                    accent = palette.neonGreen,
                    isActive = !actions.lockAman,
                    palette = palette,
                    shape = chamferedHexShape(0.14f),
                    onClick = { actions.callbacks.onModeNormal() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
            }
        }

        MotorDailyActionGrid3x3(
            actions = actions,
            palette = palette,
            tileShape = chamferedHexShape(0.10f)
        )
    }
}

// ============================================================================
// TEMA 4: CHRONO CONSOLE (Carbon Dashboard 3-Pod + Sleek Dial)
// ============================================================================
@Composable
private fun ChronoConsoleMotorCockpit(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette
) {
    val isDark = palette.isDark
    val consoleShape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        CockpitSectionHeader(title = "KONTROL UTAMA", palette = palette)

        // Unified Dashboard Bar with Left/Right LED Wings + Center Dial
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(UNIFIED_MOTOR_CONTROL_HEIGHT),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(94.dp)
                    .clip(consoleShape)
                    .background(
                        when {
                            palette.isGlassMode && isDark -> Color(0x660B1623)
                            palette.isGlassMode -> Color(0x88EBF2FA)
                            isDark -> Color(0xFF0B1623)
                            else -> Color(0xFFEBF2FA)
                        }
                    )
                    .border(
                        1.dp,
                        if (isDark) Color(0xFF22364A) else Color(0xFFCBD8E6),
                        consoleShape
                    )
                    .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReferencePanelTile(
                    title = "MODE AMAN",
                    subtitle = "",
                    iconRes = R.drawable.ic_motor_antitheft,
                    accent = palette.neonCyan,
                    isActive = actions.lockAman,
                    palette = palette,
                    shape = RoundedCornerShape(14.dp),
                    onClick = { actions.callbacks.onModeAman() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
                Spacer(modifier = Modifier.width(116.dp))
                ReferencePanelTile(
                    title = "MODE NORMAL",
                    subtitle = "",
                    iconRes = R.drawable.ic_motor_ignition,
                    accent = palette.neonGreen,
                    isActive = !actions.lockAman,
                    palette = palette,
                    shape = RoundedCornerShape(14.dp),
                    onClick = { actions.callbacks.onModeNormal() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
            }

            MetallicCenterStartDial(
                actions = actions,
                palette = palette,
                dialSize = 132.dp,
                showTicks = false,
                sleekRingStyle = true
            )
        }

        MotorDailyActionGrid3x3(
            actions = actions,
            palette = palette,
            tileShape = RoundedCornerShape(14.dp)
        )
    }
}

// ============================================================================
// TEMA 5: CYBER ARC HUD (Twin Top Arcs + Sleek HUD Dial)
// ============================================================================
@Composable
private fun CyberArcHudMotorCockpit(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette
) {
    val isDark = palette.isDark
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        CockpitSectionHeader(title = "KONTROL UTAMA", palette = palette)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(UNIFIED_MOTOR_CONTROL_HEIGHT),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Twin Top Arcs directly above the compact Start Dial
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReferencePanelTile(
                    title = "MODE AMAN",
                    subtitle = "",
                    iconRes = R.drawable.ic_motor_antitheft,
                    accent = palette.neonCyan,
                    isActive = actions.lockAman,
                    palette = palette,
                    shape = topArcPetalShape(isLeft = true),
                    onClick = { actions.callbacks.onModeAman() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
                ReferencePanelTile(
                    title = "MODE NORMAL",
                    subtitle = "",
                    iconRes = R.drawable.ic_motor_ignition,
                    accent = palette.neonGreen,
                    isActive = !actions.lockAman,
                    palette = palette,
                    shape = topArcPetalShape(isLeft = false),
                    onClick = { actions.callbacks.onModeNormal() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
            }

            // Compact Center Dial flanked by subtle glowing HUD side fins
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                ) {
                    val cy = size.height / 2f
                    val cx = size.width / 2f
                    val finColor = palette.neonCyan.copy(alpha = if (isDark) 0.55f else 0.40f)
                    val edgePad = 8.dp.toPx()
                    val dialClearance = 54.dp.toPx()
                    val rayStroke = 1.5.dp.toPx()
                    // Left & Right HUD horizontal rays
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
                    // Left & Right curved bracket arcs
                    val arcSpan = 32.dp.toPx()
                    val bracketOffset = 82.dp.toPx()
                    val bracketStroke = 2.dp.toPx()
                    drawArc(
                        color = finColor,
                        startAngle = 140f,
                        sweepAngle = 80f,
                        useCenter = false,
                        topLeft = Offset(cx - bracketOffset, cy - arcSpan),
                        size = Size(arcSpan * 2f, arcSpan * 2f),
                        style = Stroke(width = bracketStroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = finColor,
                        startAngle = -40f,
                        sweepAngle = 80f,
                        useCenter = false,
                        topLeft = Offset(cx + bracketOffset - arcSpan * 2f, cy - arcSpan),
                        size = Size(arcSpan * 2f, arcSpan * 2f),
                        style = Stroke(width = bracketStroke, cap = StrokeCap.Round)
                    )
                }

                MetallicCenterStartDial(
                    actions = actions,
                    palette = palette,
                    dialSize = 90.dp,
                    showTicks = false,
                    sleekRingStyle = true
                )
            }
        }

        MotorDailyActionGrid3x3(
            actions = actions,
            palette = palette,
            tileShape = RoundedCornerShape(14.dp)
        )
    }
}

// ============================================================================
// TEMA 6: TACTICAL SHIELD (Split Asimetris: Dial Kiri + Keamanan Tumpuk Kanan)
// ============================================================================
@Composable
private fun TacticalShieldMotorCockpit(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette
) {
    val isDark = palette.isDark
    val bracketColor = palette.neonCyan.copy(alpha = if (isDark) 0.55f else 0.42f)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        CockpitSectionHeader(title = "KONTROL UTAMA", palette = palette)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(UNIFIED_MOTOR_CONTROL_HEIGHT),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Left: Oversized Dial framed by tactical corner reticle brackets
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
                    // Top-left bracket
                    drawLine(bracketColor, Offset(pad, pad + arm), Offset(pad, pad), stroke, StrokeCap.Round)
                    drawLine(bracketColor, Offset(pad, pad), Offset(pad + arm, pad), stroke, StrokeCap.Round)
                    // Top-right bracket
                    drawLine(bracketColor, Offset(size.width - pad - arm, pad), Offset(size.width - pad, pad), stroke, StrokeCap.Round)
                    drawLine(bracketColor, Offset(size.width - pad, pad), Offset(size.width - pad, pad + arm), stroke, StrokeCap.Round)
                    // Bottom-left bracket
                    drawLine(bracketColor, Offset(pad, size.height - pad - arm), Offset(pad, size.height - pad), stroke, StrokeCap.Round)
                    drawLine(bracketColor, Offset(pad, size.height - pad), Offset(pad + arm, size.height - pad), stroke, StrokeCap.Round)
                    // Bottom-right bracket
                    drawLine(bracketColor, Offset(size.width - pad - arm, size.height - pad), Offset(size.width - pad, size.height - pad), stroke, StrokeCap.Round)
                    drawLine(bracketColor, Offset(size.width - pad, size.height - pad - arm), Offset(size.width - pad, size.height - pad), stroke, StrokeCap.Round)
                }

                MetallicCenterStartDial(
                    actions = actions,
                    palette = palette,
                    dialSize = 130.dp,
                    showTicks = false,
                    sleekRingStyle = true
                )
            }

            // Right: Vertically stacked MODE AMAN & MODE NORMAL tactical shields
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ReferencePanelTile(
                    title = "MODE AMAN",
                    subtitle = "",
                    iconRes = R.drawable.ic_motor_antitheft,
                    accent = palette.neonRed,
                    isActive = actions.lockAman,
                    palette = palette,
                    shape = chamferedHexShape(0.14f),
                    onClick = { actions.callbacks.onModeAman() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
                ReferencePanelTile(
                    title = "MODE NORMAL",
                    subtitle = "",
                    iconRes = R.drawable.ic_motor_ignition,
                    accent = palette.neonCyan,
                    isActive = !actions.lockAman,
                    palette = palette,
                    shape = chamferedHexShape(0.14f),
                    onClick = { actions.callbacks.onModeNormal() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }

        MotorDailyActionGrid3x3(
            actions = actions,
            palette = palette,
            tileShape = chamferedHexShape(0.12f)
        )
    }
}


@androidx.compose.ui.tooling.preview.Preview(name = "Motor Quadrant - Dark", showBackground = true)
@Composable
private fun MotorQuadrantDarkPreview() {
    id.sarama.autora.ui.theme.WifiMotorTheme(
        darkTheme = true,
        isCarMode = false,
        motorTheme = MotorCockpitTheme.MOTOSPORT_CYAN
    ) {
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(12.dp)
        ) {
            MotorReferenceCockpitSection(
                motorTheme = MotorCockpitTheme.MOTOSPORT_CYAN,
                state = MotorCockpitState(hasSeatActuator = true, ignitionOn = false, lockModeAman = true),
                palette = MotorCockpitPalette(
                    isDark = true,
                    neonCyan = Color(0xFF00E5FF),
                    neonAmber = Color(0xFFFF9800),
                    neonGreen = Color(0xFF10B981),
                    neonRed = Color(0xFFF43F5E),
                    neonGold = Color(0xFFFACC15)
                ),
                callbacks = noopMotorCallbacks()
            )
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(name = "Motor Quadrant - Light", showBackground = true)
@Composable
private fun MotorQuadrantLightPreview() {
    id.sarama.autora.ui.theme.WifiMotorTheme(
        darkTheme = false,
        isCarMode = false,
        motorTheme = MotorCockpitTheme.MOTOSPORT_CYAN
    ) {
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(12.dp)
        ) {
            MotorReferenceCockpitSection(
                motorTheme = MotorCockpitTheme.MOTOSPORT_CYAN,
                state = MotorCockpitState(ignitionOn = true, lockModeAman = false),
                palette = MotorCockpitPalette(
                    isDark = false,
                    neonCyan = Color(0xFF007791),
                    neonAmber = Color(0xFFB45309),
                    neonGreen = Color(0xFF047857),
                    neonRed = Color(0xFFDC2626),
                    neonGold = Color(0xFFA16207)
                ),
                callbacks = noopMotorCallbacks()
            )
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(name = "Motor Tactical Split - Dark", showBackground = true)
@Composable
private fun MotorTacticalDarkPreview() {
    id.sarama.autora.ui.theme.WifiMotorTheme(
        darkTheme = true,
        isCarMode = false,
        motorTheme = MotorCockpitTheme.RETRO_STREET_VOLT
    ) {
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(12.dp)
        ) {
            MotorReferenceCockpitSection(
                motorTheme = MotorCockpitTheme.RETRO_STREET_VOLT,
                state = MotorCockpitState(ignitionOn = true, engineStartedInCycle = true, lockModeAman = false),
                palette = MotorCockpitPalette(
                    isDark = true,
                    neonCyan = Color(0xFF00E5FF),
                    neonAmber = Color(0xFFFF9800),
                    neonGreen = Color(0xFF10B981),
                    neonRed = Color(0xFFF43F5E),
                    neonGold = Color(0xFFFACC15)
                ),
                callbacks = noopMotorCallbacks()
            )
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(name = "Motor Tactical Split - Light", showBackground = true)
@Composable
private fun MotorTacticalLightPreview() {
    id.sarama.autora.ui.theme.WifiMotorTheme(
        darkTheme = false,
        isCarMode = false,
        motorTheme = MotorCockpitTheme.RETRO_STREET_VOLT
    ) {
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(12.dp)
        ) {
            MotorReferenceCockpitSection(
                motorTheme = MotorCockpitTheme.RETRO_STREET_VOLT,
                state = MotorCockpitState(ignitionOn = false, lockModeAman = true),
                palette = MotorCockpitPalette(
                    isDark = false,
                    neonCyan = Color(0xFF007791),
                    neonAmber = Color(0xFFB45309),
                    neonGreen = Color(0xFF047857),
                    neonRed = Color(0xFFDC2626),
                    neonGold = Color(0xFFA16207)
                ),
                callbacks = noopMotorCallbacks()
            )
        }
    }
}

private fun noopMotorCallbacks() = MotorCockpitCallbacks(
    onModeAman = {},
    onModeNormal = {},
    onToggleIgnition = {},
    onDirectStart = {},
    onIgnitionOff = {},
    onFindMotor = {},
    onOpenSeat = {},
    onToggleGloveMode = {},
    onOpenWarmUp = {},
    onToggleVibration = {},
    onToggleSilence = {},
    onToggleKeyless = {}
)
