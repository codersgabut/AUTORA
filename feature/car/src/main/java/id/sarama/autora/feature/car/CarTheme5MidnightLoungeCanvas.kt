package id.sarama.autora.feature.car

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import id.sarama.autora.core.designsystem.R

/**
 * Tema 5 Mobil (Ref: 1798339816605.jpg) — CYAN QUADRANT CONCAVE (Hex-Cut EV Tech)
 * 4 kuadran berlekuk halus memeluk dial cyan multi-tick bercahaya, serta grid
 * oktagonal/chamfered untuk AKSI CEPAT & KEAMANAN & SISTEM.
 */
@Composable
internal fun CarMidnightLoungeCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks
) {
    val isDark = palette.isDark
    val cyan = if (isDark) Color(0xFF00E5FF) else Color(0xFF0284C7)
    val emerald = if (isDark) Color(0xFF10E88A) else Color(0xFF059669)
    val amber = if (isDark) Color(0xFFFF9800) else Color(0xFFD97706)
    val red = if (isDark) Color(0xFFF43F5E) else Color(0xFFDC2626)
    val yellow = if (isDark) Color(0xFFFACC15) else Color(0xFFCA8A04)
    val surfTop = if (isDark) Color(0xFF122330) else Color(0xFFF5FAFC)
    val surfBot = if (isDark) Color(0xFF0B1822) else Color(0xFFE6F1F5)
    val borderIdle = if (isDark) Color(0xFF28485A) else Color(0xFFB5CFDC)
    val octShape = carOctagonShape(0.11f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        CarTelemetryStatusStrip(
            state = state,
            palette = palette,
            onTurnOffHazard = { if (state.hazardOn) callbacks.onToggleHazard() }
        )

        // 4 Smooth Concave Quadrants hugging luminous Cyan dial
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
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
                        shape = carQuadrantHugShape(CarQuadCorner.TOP_LEFT),
                        isGlassMode = palette.isGlassMode,
                        iconSize = 16.dp,
                        fontSize = 9.0f,
                        onClick = callbacks.onLockDoors,
                        modifier = Modifier.weight(1f).height(55.dp)
                    )
                    Spacer(modifier = Modifier.width(114.dp))
                    CarRefTile(
                        title = "BUKA PINTU",
                        iconRes = R.drawable.ic_car_unlock,
                        accent = emerald,
                        isActive = !state.doorsLocked,
                        isDark = isDark,
                        surfaceTop = if (isDark) Color(0xFF0E2A2A) else Color(0xFFEDF9F4),
                        surfaceBottom = if (isDark) Color(0xFF091D1E) else Color(0xFFDCF2E9),
                        borderIdle = emerald.copy(alpha = if (isDark) 0.42f else 0.46f),
                        shape = carQuadrantHugShape(CarQuadCorner.TOP_RIGHT),
                        isGlassMode = palette.isGlassMode,
                        iconSize = 16.dp,
                        fontSize = 9.0f,
                        onClick = callbacks.onUnlockDoors,
                        modifier = Modifier.weight(1f).height(55.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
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
                        shape = carQuadrantHugShape(CarQuadCorner.BOTTOM_LEFT),
                        isGlassMode = palette.isGlassMode,
                        iconSize = 16.dp,
                        fontSize = 9.0f,
                        onClick = callbacks.onToggleAcc,
                        modifier = Modifier.weight(1f).height(55.dp)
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
                        shape = carQuadrantHugShape(CarQuadCorner.BOTTOM_RIGHT),
                        isGlassMode = palette.isGlassMode,
                        iconSize = 16.dp,
                        fontSize = 8.9f,
                        onClick = callbacks.onToggleKontakOn,
                        modifier = Modifier.weight(1f).height(55.dp)
                    )
                }
            }

            CarReferenceStarterDial(
                state = state,
                palette = palette,
                callbacks = callbacks,
                dialStyle = CarDialStyle.CYAN_QUAD_GLOW,
                primaryAccent = cyan,
                secondaryAccent = amber,
                dialSize = 114.dp
            )
        }

        CarCockpitSectionHeader(title = "AKSI CEPAT", isDark = isDark, accent = cyan, showLines = false)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            CarRefTile(
                title = if (state.warmUpRunning) formatCarWarmUpLabel(state.warmUpRemainingSeconds) else "PANASKAN",
                iconRes = R.drawable.ic_quick_warmup,
                accent = amber,
                isActive = state.warmUpRunning,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = octShape,
                isGlassMode = palette.isGlassMode,
                iconSize = 15.dp,
                fontSize = 8.6f,
                onClick = callbacks.onOpenWarmUp,
                modifier = Modifier.weight(1f).height(44.dp)
            )
            CarRefTile(
                title = if (state.sirenActive) "STOP CARI" else "CARI MOBIL",
                iconRes = R.drawable.ic_car_siren,
                accent = red,
                isActive = state.sirenActive,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = octShape,
                isGlassMode = palette.isGlassMode,
                iconSize = 15.dp,
                fontSize = 8.6f,
                onClick = { if (state.sirenActive) callbacks.onSirenOff() else callbacks.onSirenOn() },
                modifier = Modifier.weight(1f).height(44.dp)
            )
            CarRefTile(
                title = "MODE SENYAP",
                iconRes = R.drawable.ic_car_silent,
                accent = red,
                isActive = state.silenceModeOn,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = octShape,
                isGlassMode = palette.isGlassMode,
                iconSize = 15.dp,
                fontSize = 8.4f,
                onClick = callbacks.onToggleSilence,
                modifier = Modifier.weight(1f).height(44.dp)
            )
        }

        CarCockpitSectionHeader(title = "KEAMANAN & SISTEM", isDark = isDark, accent = cyan, showLines = false)
        val hijackActive = state.hijackStage > 0
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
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
                shape = octShape,
                activeFillAlpha = 0.36f,
                isGlassMode = palette.isGlassMode,
                iconSize = 15.dp,
                fontSize = 9.0f,
                onClick = callbacks.onToggleAntiBegal,
                modifier = Modifier.weight(1f).height(46.dp)
            )
            CarRefTile(
                title = when {
                    state.ignTamperActive -> "JUMPER!"
                    state.lockModeAman -> "MODE AMAN"
                    else -> "MODE NORMAL"
                },
                iconRes = if (state.ignTamperActive) R.drawable.ic_car_lock else R.drawable.ic_car_shield,
                accent = if (state.ignTamperActive) red else emerald,
                isActive = state.ignTamperActive || state.lockModeAman,
                isDark = isDark,
                surfaceTop = if (isDark) Color(0xFF0E2626) else Color(0xFFEDF9F4),
                surfaceBottom = if (isDark) Color(0xFF091B1C) else Color(0xFFDCF2E9),
                borderIdle = emerald.copy(alpha = if (isDark) 0.45f else 0.48f),
                shape = octShape,
                isGlassMode = palette.isGlassMode,
                iconSize = 15.dp,
                fontSize = 9.0f,
                onClick = callbacks.onToggleModeAman,
                modifier = Modifier.weight(1f).height(46.dp)
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            CarRefTile(
                title = "ALARM REM",
                iconRes = R.drawable.ic_car_brake_alarm,
                accent = amber,
                isActive = state.alarmBrakeOn,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = octShape,
                isGlassMode = palette.isGlassMode,
                iconSize = 15.dp,
                fontSize = 8.4f,
                onClick = callbacks.onToggleAlarmBrake,
                modifier = Modifier.weight(1f).height(44.dp)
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
                shape = octShape,
                activeFillAlpha = 0.44f,
                isGlassMode = palette.isGlassMode,
                iconSize = 15.dp,
                fontSize = 8.2f,
                onClick = callbacks.onToggleRemoteRf,
                modifier = Modifier.weight(1.04f).height(44.dp)
            )
            CarRefTile(
                title = "MODE BENGKEL",
                iconRes = R.drawable.ic_util_workshop,
                accent = yellow,
                isActive = state.valetModeOn,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = octShape,
                isGlassMode = palette.isGlassMode,
                iconSize = 15.dp,
                fontSize = 8.0f,
                onClick = callbacks.onToggleValetMode,
                modifier = Modifier.weight(1.04f).height(44.dp)
            )
        }
    }
}
