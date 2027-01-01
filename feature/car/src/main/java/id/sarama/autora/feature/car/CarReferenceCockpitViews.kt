package id.sarama.autora.feature.car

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
import id.sarama.autora.ui.theme.CarCockpitTheme

// ============================================================================
// 3 FLAGSHIP AUTORA CAR PRO COCKPIT THEMES (DARK + LIGHT MODE, PCB V4.3 X3)
// ============================================================================
// Tema 1 (EXECUTIVE_CHAMPAGNE) -> Executive Champagne     (Obsidian + Gold)
// Tema 2 (GT_GRAND_TOURER)     -> Copper Armor            (1798359606263.jpg)
// Tema 3 (MIDNIGHT_LOUNGE)     -> Cyan Quadrant Concave   (1798339816605.jpg)
// ============================================================================

@Composable
fun CarReferenceCockpitSection(
    carTheme: CarCockpitTheme,
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks
) {
    var showSecuritySheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        CarTelemetryStatusStrip(
            state = state,
            palette = palette
        )

        when (carTheme) {
            CarCockpitTheme.EXECUTIVE_CHAMPAGNE -> CarExecutiveChampagneCockpit(state, palette, callbacks) { showSecuritySheet = true }
            CarCockpitTheme.GT_GRAND_TOURER -> CarGrandTourerCockpit(state, palette, callbacks) { showSecuritySheet = true }
            CarCockpitTheme.MIDNIGHT_LOUNGE -> CarMidnightLoungeCockpit(state, palette, callbacks) { showSecuritySheet = true }
        }
    }

    if (showSecuritySheet) {
        CarSecuritySystemSheet(
            state = state,
            palette = palette,
            callbacks = callbacks,
            onDismiss = { showSecuritySheet = false }
        )
    }
}

private fun noopCarCallbacks() = CarCockpitCallbacks(
    onLockDoors = {},
    onUnlockDoors = {},
    onToggleAcc = {},
    onToggleKontakOn = {},
    onStartEngine = {},
    onStopEngine = {},
    onFindCar = {},
    onOpenWarmUp = {},
    onToggleSilence = {}
)

@androidx.compose.ui.tooling.preview.Preview(name = "Car Tema 1 Executive Champagne - Dark", showBackground = true)
@Composable
private fun CarTema1DarkPreview() {
    id.sarama.autora.ui.theme.WifiMotorTheme(
        darkTheme = true,
        isCarMode = true,
        carTheme = CarCockpitTheme.EXECUTIVE_CHAMPAGNE
    ) {
        Box(modifier = Modifier.background(MaterialTheme.colorScheme.background).padding(12.dp)) {
            CarReferenceCockpitSection(
                carTheme = CarCockpitTheme.EXECUTIVE_CHAMPAGNE,
                state = CarCockpitState(isConnected = true, doorsLocked = true),
                palette = CarCockpitPalette(
                    isDark = true,
                    neonCyan = Color(0xFF00D8FF),
                    neonAmber = Color(0xFFFF9800),
                    neonGreen = Color(0xFF10E88A),
                    neonRed = Color(0xFFF43F5E),
                    neonGold = Color(0xFFFACC15)
                ),
                callbacks = noopCarCallbacks()
            )
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(name = "Car Tema 2 Copper Armor - Dark", showBackground = true)
@Composable
private fun CarTema2DarkPreview() {
    id.sarama.autora.ui.theme.WifiMotorTheme(
        darkTheme = true,
        isCarMode = true,
        carTheme = CarCockpitTheme.GT_GRAND_TOURER
    ) {
        Box(modifier = Modifier.background(MaterialTheme.colorScheme.background).padding(12.dp)) {
            CarReferenceCockpitSection(
                carTheme = CarCockpitTheme.GT_GRAND_TOURER,
                state = CarCockpitState(isConnected = true, ignitionOn = true, doorsLocked = false),
                palette = CarCockpitPalette(
                    isDark = true,
                    neonCyan = Color(0xFF00E5FF),
                    neonAmber = Color(0xFFF59E0B),
                    neonGreen = Color(0xFF10E88A),
                    neonRed = Color(0xFFF43F5E),
                    neonGold = Color(0xFFFACC15)
                ),
                callbacks = noopCarCallbacks()
            )
        }
    }
}
