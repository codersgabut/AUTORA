package id.sarama.autora.feature.motor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.core.designsystem.R
import id.sarama.autora.ui.theme.ChakraPetchFamily
import id.sarama.autora.ui.theme.MotorCockpitTheme

// ============================================================================
// 6 FLAGSHIP MOTOR COCKPIT THEMES (100% REFERENCE-FAITHFUL DEDICATED CANVAS)
// ============================================================================
// 1. MOTOSPORT_CYAN         -> Cyber Halo       (Busur Ganda + Sayap Radial + Dial 1-Tombol)
// 2. BIKORA_RACING_AMBER    -> Turbine Wing     (3-Pod Sayap + Carbon Bridge + Shield 2x2)
// 3. NMAX_TOURING_SLATE     -> Quadrant Gauge   (4 Kuadran Berlekuk + 40-Tick Gauge Dial)
// 4. STEALTH_NIGHT_OPS      -> Carbon Console   (Dek Carbon + LED Wing + Mode Sistem)
// 5. GLOVE_TACTILE_HIGH_VIS -> Tactical Crown   (Mahkota 6 Tombol Neon + Perisai Besar)
// 6. RETRO_STREET_VOLT      -> Stealth Hex      (Konsol Heksagonal Titanium + Dial Reaktor)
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

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        when (motorTheme) {
            MotorCockpitTheme.MOTOSPORT_CYAN -> CyberHaloMotorCockpit(actions, palette)
            MotorCockpitTheme.BIKORA_RACING_AMBER -> TurbineWingMotorCockpit(actions, palette)
            MotorCockpitTheme.NMAX_TOURING_SLATE -> QuadrantGaugeMotorCockpit(actions, palette)
            MotorCockpitTheme.STEALTH_NIGHT_OPS -> CarbonConsoleMotorCockpit(actions, palette)
            MotorCockpitTheme.GLOVE_TACTILE_HIGH_VIS -> TacticalCrownMotorCockpit(actions, palette)
            MotorCockpitTheme.RETRO_STREET_VOLT -> StealthHexMotorCockpit(actions, palette)
        }
        if (state.hasSeatActuator) {
            val pillShape = RoundedCornerShape(99.dp)
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .alpha(if (state.isOnline) 1f else 0.50f)
                        .clip(pillShape)
                        .background(
                            palette.neonCyan.copy(alpha = if (palette.isDark) 0.14f else 0.11f)
                        )
                        .border(
                            width = 1.dp,
                            color = palette.neonCyan.copy(alpha = if (palette.isDark) 0.52f else 0.45f),
                            shape = pillShape
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = callbacks.onOpenSeat
                        )
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_act_seat),
                        contentDescription = "Buka Jok",
                        tint = palette.neonCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "BUKA JOK",
                        fontFamily = ChakraPetchFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (palette.isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

// ============================================================================
// TEMA 1: CYBER HALO (Ref: 1796769817452.jpg — 1-Button Multi-Status Dial)
// ============================================================================
@Composable
private fun CyberHaloMotorCockpit(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette
) {
    val autoStartEditable = !actions.engineStarted
    val autoStartLit = actions.keylessOn && autoStartEditable
    val powerSaveAllowed = !actions.ignitionOn && !actions.engineStarted

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        CockpitSectionHeader(title = "KONTROL UTAMA", palette = palette)

        CyberHaloRadialControlCluster(
            actions = actions,
            palette = palette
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
                iconRes = R.drawable.ic_act_shock,
                accent = palette.neonRed,
                isActive = actions.vibOn,
                palette = palette,
                onClick = actions.onToggleVibrationSensor,
                modifier = Modifier.weight(1f)
            )
            CyberHaloHorizontalStatusTile(
                title = "MODE SENYAP",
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
            CyberHaloCompactHorizontalTile(
                title = "HEMAT DAYA",
                iconRes = R.drawable.ic_act_batt_saver,
                accent = palette.neonRed,
                isActive = false,
                palette = palette,
                onClick = actions.onRequestPowerSave,
                modifier = Modifier
                    .weight(1f)
                    .alpha(if (powerSaveAllowed) 1f else 0.45f)
            )
            CyberHaloCompactHorizontalTile(
                title = "REMOTE FISIK",
                iconRes = R.drawable.ic_util_rf,
                accent = palette.neonAmber,
                isActive = actions.remoteRfOn,
                palette = palette,
                onClick = actions.onToggleRemoteRf,
                modifier = Modifier.weight(1f)
            )
            CyberHaloCompactHorizontalTile(
                title = "MODE BENGKEL",
                iconRes = R.drawable.ic_util_workshop,
                accent = palette.neonGold,
                isActive = actions.valetOn,
                palette = palette,
                onClick = actions.onToggleValetMode,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(name = "Tema 1 Cyber Halo - Dark", showBackground = true)
@Composable
private fun MotorCyberHaloDarkPreview() {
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
                state = MotorCockpitState(ignitionOn = false, lockModeAman = true),
                palette = MotorCockpitPalette(
                    isDark = true,
                    neonCyan = Color(0xFF00E5FF),
                    neonAmber = Color(0xFFFF9800),
                    neonGreen = Color(0xFF10E88A),
                    neonRed = Color(0xFFF43F5E),
                    neonGold = Color(0xFFFACC15)
                ),
                callbacks = noopMotorCallbacks()
            )
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(name = "Tema 2 Turbine Wing - Dark", showBackground = true)
@Composable
private fun MotorTurbineWingDarkPreview() {
    id.sarama.autora.ui.theme.WifiMotorTheme(
        darkTheme = true,
        isCarMode = false,
        motorTheme = MotorCockpitTheme.BIKORA_RACING_AMBER
    ) {
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(12.dp)
        ) {
            MotorReferenceCockpitSection(
                motorTheme = MotorCockpitTheme.BIKORA_RACING_AMBER,
                state = MotorCockpitState(ignitionOn = true, lockModeAman = false, batteryVolts = 12.8f, tempC = 29f, isOnline = true),
                palette = MotorCockpitPalette(
                    isDark = true,
                    neonCyan = Color(0xFF00E5FF),
                    neonAmber = Color(0xFFFF9800),
                    neonGreen = Color(0xFF10E88A),
                    neonRed = Color(0xFFE74C3C),
                    neonGold = Color(0xFFFACC15)
                ),
                callbacks = noopMotorCallbacks()
            )
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(name = "Tema 5 Tactical Crown - Dark", showBackground = true)
@Composable
private fun MotorTacticalCrownDarkPreview() {
    id.sarama.autora.ui.theme.WifiMotorTheme(
        darkTheme = true,
        isCarMode = false,
        motorTheme = MotorCockpitTheme.GLOVE_TACTILE_HIGH_VIS
    ) {
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(12.dp)
        ) {
            MotorReferenceCockpitSection(
                motorTheme = MotorCockpitTheme.GLOVE_TACTILE_HIGH_VIS,
                state = MotorCockpitState(ignitionOn = true, engineStartedInCycle = true, lockModeAman = false, batteryVolts = 12.8f, tempC = 29f),
                palette = MotorCockpitPalette(
                    isDark = true,
                    neonCyan = Color(0xFF00E5FF),
                    neonAmber = Color(0xFFFF9800),
                    neonGreen = Color(0xFF10E88A),
                    neonRed = Color(0xFFFF4D5A),
                    neonGold = Color(0xFFFACC15)
                ),
                callbacks = noopMotorCallbacks()
            )
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(name = "Tema 6 Stealth Hex - Dark", showBackground = true)
@Composable
private fun MotorStealthHexDarkPreview() {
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
                state = MotorCockpitState(ignitionOn = false, lockModeAman = true, batteryVolts = 12.7f, tempC = 30f, isOnline = true, isBleActive = true),
                palette = MotorCockpitPalette(
                    isDark = true,
                    neonCyan = Color(0xFF00E5FF),
                    neonAmber = Color(0xFFFF9800),
                    neonGreen = Color(0xFF10E88A),
                    neonRed = Color(0xFFFF4D5A),
                    neonGold = Color(0xFFFACC15)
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
    onIgnitionOff = {},
    onFindMotor = {},
    onOpenWarmUp = {},
    onToggleVibration = {},
    onToggleSilence = {},
    onToggleKeyless = {}
)
