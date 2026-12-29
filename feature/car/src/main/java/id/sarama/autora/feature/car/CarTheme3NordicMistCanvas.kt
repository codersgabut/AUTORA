package id.sarama.autora.feature.car

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import id.sarama.autora.core.designsystem.R

/**
 * Tema 3 Mobil (Ref: 1798335297132.jpg) — BLUEPRINT RADIAL (Cyan & Amber)
 * Standalone Radial Cluster: dial multi-tick cyan/amber di tengah dikelilingi 4 pil satelit simetris:
 * PANASKAN (atas), ACC / AUDIO & KONTAK (kiri-kanan atas), CARI MOBIL (bawah),
 * serta kartu berlekuk KUNCI PINTU & BUKA PINTU di kiri-kanan dial, dipadukan hero wireframe cyan.
 */
@Composable
internal fun CarNordicMistCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks,
    onOpenSecuritySheet: () -> Unit = {}
) {
    val isDark = palette.isDark
    val cyan = if (isDark) Color(0xFF00D8FF) else Color(0xFF0284C7)
    val amber = if (isDark) Color(0xFFFF9800) else Color(0xFFD97706)
    val green = if (isDark) Color(0xFF10E88A) else Color(0xFF059669)
    val red = if (isDark) Color(0xFFF43F5E) else Color(0xFFDC2626)
    val surfTop = if (isDark) Color(0xFF13222F) else Color(0xFFF7FBFE)
    val surfBot = if (isDark) Color(0xFF0C1822) else Color(0xFFE9F2F8)
    val borderIdle = if (isDark) Color(0xFF284154) else Color(0xFFC2D4E2)
    val pillShape = RoundedCornerShape(99.dp)
    val rowShape = RoundedCornerShape(10.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Top Satellite: PANASKAN (30.dp)
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CarRefTile(
                title = if (state.warmUpRunning) formatCarWarmUpLabel(state.warmUpRemainingSeconds) else "PANASKAN",
                iconRes = R.drawable.ic_quick_warmup,
                accent = amber,
                isActive = state.warmUpRunning,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = pillShape,
                horizontal = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 9.0f,
                onClick = callbacks.onOpenWarmUp,
                modifier = Modifier.width(142.dp).height(30.dp)
            )
        }

        // Symmetrical Radial Hub: Dial + Upper Left/Right Satellites + Concave Door Cards (106.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CarRefTile(
                        title = "ACC / AUDIO",
                        iconRes = R.drawable.ic_car_climate,
                        accent = cyan,
                        isActive = state.acOn,
                        isDark = isDark,
                        surfaceTop = surfTop,
                        surfaceBottom = surfBot,
                        borderIdle = borderIdle,
                        shape = pillShape,
                        horizontal = true,
                        isGlassMode = palette.isGlassMode,
                        iconSize = 13.dp,
                        fontSize = 8.0f,
                        onClick = callbacks.onToggleAcc,
                        modifier = Modifier.weight(1f).height(32.dp)
                    )
                    Spacer(modifier = Modifier.width(114.dp))
                    val carEngineOn = state.ignitionOn && state.engineStartedInCycle
                    CarRefTile(
                        title = if (carEngineOn) "KONTAK · TAHAN" else "KONTAK",
                        iconRes = R.drawable.ic_dial_contact,
                        accent = amber,
                        isActive = state.ignitionOn,
                        isDark = isDark,
                        surfaceTop = surfTop,
                        surfaceBottom = surfBot,
                        borderIdle = borderIdle,
                        shape = pillShape,
                        horizontal = true,
                        isGlassMode = palette.isGlassMode,
                        iconSize = 13.dp,
                        fontSize = 8.0f,
                        requiresHold = carEngineOn,
                        onClick = callbacks.onToggleKontakOn,
                        modifier = Modifier.weight(1f).height(32.dp)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CarRefTile(
                        title = "KUNCI PINTU",
                        iconRes = R.drawable.ic_car_lock,
                        accent = cyan,
                        isActive = state.doorsLocked,
                        isDark = isDark,
                        surfaceTop = surfTop,
                        surfaceBottom = surfBot,
                        borderIdle = borderIdle,
                        shape = carConcaveSideShape(isLeft = true, notchFraction = 0.16f),
                        isGlassMode = palette.isGlassMode,
                        iconSize = 18.dp,
                        fontSize = 8.9f,
                        onClick = callbacks.onLockDoors,
                        modifier = Modifier.weight(1f).height(70.dp)
                    )
                    Spacer(modifier = Modifier.width(120.dp))
                    CarRefTile(
                        title = "BUKA PINTU",
                        iconRes = R.drawable.ic_car_unlock,
                        accent = green,
                        isActive = !state.doorsLocked,
                        isDark = isDark,
                        surfaceTop = surfTop,
                        surfaceBottom = surfBot,
                        borderIdle = borderIdle,
                        shape = carConcaveSideShape(isLeft = false, notchFraction = 0.16f),
                        isGlassMode = palette.isGlassMode,
                        iconSize = 18.dp,
                        fontSize = 8.9f,
                        onClick = callbacks.onUnlockDoors,
                        modifier = Modifier.weight(1f).height(70.dp)
                    )
                }
            }

            CarReferenceStarterDial(
                state = state,
                palette = palette,
                callbacks = callbacks,
                dialStyle = CarDialStyle.RADIAL_SPLIT_TICKS,
                primaryAccent = cyan,
                secondaryAccent = amber,
                dialSize = 104.dp
            )
        }

        // Bottom Satellite: CARI MOBIL (30.dp)
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CarRefTile(
                title = if (state.sirenActive) "HENTIKAN" else "CARI MOBIL",
                iconRes = R.drawable.ic_car_siren,
                accent = red,
                isActive = state.sirenActive,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = pillShape,
                horizontal = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 9.0f,
                onClick = { if (state.sirenActive) callbacks.onStopAlarm() else callbacks.onFindCar() },
                modifier = Modifier.width(142.dp).height(30.dp)
            )
        }

        CarSecuritySystemBar(
            state = state,
            palette = palette,
            accent = cyan,
            shape = rowShape,
            onClick = onOpenSecuritySheet
        )
    }
}
