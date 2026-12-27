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
 * Tema 1 Mobil (Ref: 1798335297132.jpg) — RADIAL CLUSTER (Cyan & Amber)
 * Dial multi-tick cyan/amber di tengah dikelilingi 5 pil satelit:
 * PANASKAN (atas), ACC & KONTAK (kiri-kanan atas), CARI MOBIL & MODE SENYAP (kiri-kanan bawah),
 * serta kartu berlekuk KUNCI PINTU & BUKA PINTU di kiri-kanan dial.
 */
@Composable
internal fun CarExecutiveChampagneCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks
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
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        CarTelemetryStatusStrip(
            state = state,
            palette = palette,
            onTurnOffHazard = { if (state.hazardOn) callbacks.onToggleHazard() }
        )
        CarCockpitSectionHeader(title = "RADIAL CLUSTER - KONTROL UTAMA", isDark = isDark, accent = cyan, showLines = false)

        // Top Satellite: PANASKAN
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
                fontSize = 9.2f,
                onClick = callbacks.onOpenWarmUp,
                modifier = Modifier.width(126.dp).height(30.dp)
            )
        }

        // Radial Hub: Dial + Upper Left/Right Satellites + Concave Door Cards + Lower Satellites
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Upper Satellite Row: ACC | KONTAK
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CarRefTile(
                        title = if (state.acOn) "AC/ACC ON" else "AC/ACC OFF",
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
                        modifier = Modifier.weight(1f).height(30.dp)
                    )
                    Spacer(modifier = Modifier.width(114.dp))
                    CarRefTile(
                        title = if (state.ignitionOn) "KONTAK ON" else "KONTAK OFF",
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
                        onClick = callbacks.onToggleKontakOn,
                        modifier = Modifier.weight(1f).height(30.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Middle Row: Concave KUNCI PINTU | dial gap | Concave BUKA PINTU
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
                        iconSize = 19.dp,
                        fontSize = 9.0f,
                        onClick = callbacks.onLockDoors,
                        modifier = Modifier.weight(1f).height(76.dp)
                    )
                    Spacer(modifier = Modifier.width(128.dp))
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
                        iconSize = 19.dp,
                        fontSize = 9.0f,
                        onClick = callbacks.onUnlockDoors,
                        modifier = Modifier.weight(1f).height(76.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Lower Satellite Row: CARI MOBIL | MODE SENYAP
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CarRefTile(
                        title = if (state.sirenActive) "STOP CARI" else "CARI MOBIL",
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
                        iconSize = 13.dp,
                        fontSize = 8.2f,
                        onClick = { if (state.sirenActive) callbacks.onSirenOff() else callbacks.onSirenOn() },
                        modifier = Modifier.weight(1f).height(30.dp)
                    )
                    Spacer(modifier = Modifier.width(114.dp))
                    CarRefTile(
                        title = "MODE SENYAP",
                        iconRes = R.drawable.ic_car_silent,
                        accent = red,
                        isActive = state.silenceModeOn,
                        isDark = isDark,
                        surfaceTop = surfTop,
                        surfaceBottom = surfBot,
                        borderIdle = borderIdle,
                        shape = pillShape,
                        horizontal = true,
                        isGlassMode = palette.isGlassMode,
                        iconSize = 13.dp,
                        fontSize = 8.0f,
                        onClick = callbacks.onToggleSilence,
                        modifier = Modifier.weight(1f).height(30.dp)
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
                dialSize = 122.dp
            )
        }

        CarCockpitSectionHeader(title = "KEAMANAN & SISTEM", isDark = isDark, accent = cyan, showLines = false)

        val hijackActive = state.hijackStage > 0
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CarRefTile(
                title = when {
                    hijackActive -> "BEGAL T${state.hijackStage}!"
                    state.antiBegalOn -> "ANTI-BEGAL"
                    else -> "BEGAL OFF"
                },
                iconRes = R.drawable.ic_car_shield,
                accent = if (hijackActive) red else cyan,
                isActive = state.antiBegalOn || hijackActive,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = rowShape,
                horizontal = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 15.dp,
                fontSize = 9.8f,
                onClick = callbacks.onToggleAntiBegal,
                modifier = Modifier.weight(1f).height(40.dp)
            )
            CarRefTile(
                title = when {
                    state.ignTamperActive -> "JUMPER!"
                    state.lockModeAman -> "MODE AMAN"
                    else -> "MODE NORMAL"
                },
                iconRes = if (state.ignTamperActive) R.drawable.ic_car_lock else R.drawable.ic_car_shield,
                accent = if (state.ignTamperActive) red else green,
                isActive = state.ignTamperActive || state.lockModeAman,
                isDark = isDark,
                surfaceTop = if (state.ignTamperActive) surfTop else if (isDark) Color(0xFF0E2626) else Color(0xFFEDF9F4),
                surfaceBottom = if (state.ignTamperActive) surfBot else if (isDark) Color(0xFF091B1C) else Color(0xFFDCF2E9),
                borderIdle = if (state.ignTamperActive) red.copy(alpha = 0.6f) else green.copy(alpha = if (isDark) 0.44f else 0.48f),
                shape = rowShape,
                horizontal = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 15.dp,
                fontSize = 9.8f,
                onClick = callbacks.onToggleModeAman,
                modifier = Modifier.weight(1f).height(40.dp)
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CarRefTile(
                title = "ALARM REM",
                iconRes = R.drawable.ic_car_brake_alarm,
                accent = amber,
                isActive = state.alarmBrakeOn,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = rowShape,
                horizontal = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 13.5.dp,
                fontSize = 8.4f,
                onClick = callbacks.onToggleAlarmBrake,
                modifier = Modifier.weight(1f).height(36.dp)
            )
            CarRefTile(
                title = "REMOTE FISIK",
                iconRes = R.drawable.ic_util_rf,
                accent = amber,
                isActive = state.remoteRfOn,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = rowShape,
                horizontal = true,
                activeFillAlpha = 0.42f,
                isGlassMode = palette.isGlassMode,
                iconSize = 13.5.dp,
                fontSize = 8.2f,
                onClick = callbacks.onToggleRemoteRf,
                modifier = Modifier.weight(1.06f).height(36.dp)
            )
            CarRefTile(
                title = "MODE BENGKEL",
                iconRes = R.drawable.ic_util_workshop,
                accent = if (isDark) Color(0xFFFACC15) else Color(0xFFCA8A04),
                isActive = state.valetModeOn,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = rowShape,
                horizontal = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 13.5.dp,
                fontSize = 8.0f,
                onClick = callbacks.onToggleValetMode,
                modifier = Modifier.weight(1.06f).height(36.dp)
            )
        }
    }
}
