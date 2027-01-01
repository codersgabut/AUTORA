package id.sarama.autora.feature.motor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import id.sarama.autora.ui.theme.MotorCockpitTheme

// ============================================================================
// 3 FLAGSHIP MOTOR COCKPIT THEMES (100% REFERENCE-FAITHFUL DEDICATED CANVAS)
// ============================================================================
// 1. MOTOSPORT_CYAN         -> Cyber Halo       (Busur Ganda + Sayap Radial + Dial 1-Tombol)
// 2. NMAX_TOURING_SLATE     -> Quadrant Gauge   (4 Kuadran Berlekuk + 40-Tick Gauge Dial)
// 3. STEALTH_NIGHT_OPS      -> Carbon Console   (Dek Carbon + LED Wing + Mode Sistem)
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
    var showSecuritySheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        when (motorTheme) {
            MotorCockpitTheme.MOTOSPORT_CYAN -> CyberHaloMotorCockpit(actions, palette) { showSecuritySheet = true }
            MotorCockpitTheme.NMAX_TOURING_SLATE -> QuadrantGaugeMotorCockpit(actions, palette) { showSecuritySheet = true }
            MotorCockpitTheme.STEALTH_NIGHT_OPS -> CarbonConsoleMotorCockpit(actions, palette) { showSecuritySheet = true }
        }
    }

    if (showSecuritySheet) {
        MotorSecuritySystemSheet(
            actions = actions,
            palette = palette,
            onDismiss = { showSecuritySheet = false }
        )
    }
}

// ============================================================================
// TEMA 1: CYBER HALO (Ref: 1796769817452.jpg — 1-Button Multi-Status Dial)
// ============================================================================
@Composable
private fun CyberHaloMotorCockpit(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette,
    onOpenSecuritySheet: () -> Unit = {}
) {
    val autoStartEditable = !actions.engineStarted
    val autoStartLit = actions.keylessOn && autoStartEditable

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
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

        MotorSecuritySystemBar(
            actions = actions,
            palette = palette,
            accent = palette.neonCyan,
            onClick = onOpenSecuritySheet
        )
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
