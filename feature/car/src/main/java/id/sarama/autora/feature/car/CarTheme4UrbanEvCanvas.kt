package id.sarama.autora.feature.car

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import id.sarama.autora.core.designsystem.R

/**
 * Tema 4 Mobil (Ref: 1798339766483.jpg) — STEEL BLUE CONSOLE (Frosted Slate & Chrome)
 * Dock baja-biru memeluk kartu berlekuk KUNCI/BUKA PINTU & dial krom berbusur ice-blue,
 * bar ACC/KONTAK melengkung di bawah dial, serta grid rapi horizontal.
 */
@Composable
internal fun CarUrbanEvCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks
) {
    val isDark = palette.isDark
    val iceBlue = if (isDark) Color(0xFF4FD8FF) else Color(0xFF0284C7)
    val teal = if (isDark) Color(0xFF2DD4BF) else Color(0xFF0D9488)
    val amber = if (isDark) Color(0xFFF59E0B) else Color(0xFFD97706)
    val surfTop = if (isDark) Color(0xFF233240) else Color(0xFFF6F9FC)
    val surfBot = if (isDark) Color(0xFF15202B) else Color(0xFFE6EEF6)
    val borderIdle = if (isDark) Color(0xFF42596F) else Color(0xFFB5C7DA)
    val dockShape = RoundedCornerShape(18.dp)
    val rowShape = RoundedCornerShape(11.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        CarTelemetryStatusStrip(
            state = state,
            palette = palette,
            onTurnOffHazard = { if (state.hazardOn) callbacks.onToggleHazard() }
        )
        CarCockpitSectionHeader(title = "KONTROL UTAMA", isDark = isDark, accent = iceBlue, showLines = true)

        // Frosted Steel-Blue Dock + Chrome Dial + Twin Ice-Blue Arcs
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .clip(dockShape)
                    .background(
                        when {
                            palette.isGlassMode && isDark -> Color(0x52172330)
                            palette.isGlassMode -> Color(0x70E7EFF7)
                            isDark -> Color(0xFF172330)
                            else -> Color(0xFFE5EEF6)
                        }
                    )
                    .border(1.dp, borderIdle.copy(alpha = 0.72f), dockShape)
                    .padding(6.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CarRefTile(
                        title = "KUNCI PINTU",
                        iconRes = R.drawable.ic_car_lock,
                        accent = iceBlue,
                        isActive = state.doorsLocked,
                        isDark = isDark,
                        surfaceTop = surfTop,
                        surfaceBottom = surfBot,
                        borderIdle = borderIdle,
                        shape = carConcaveSideShape(isLeft = true, notchFraction = 0.16f),
                        isGlassMode = palette.isGlassMode,
                        iconSize = 18.dp,
                        fontSize = 9.0f,
                        onClick = callbacks.onLockDoors,
                        modifier = Modifier.weight(1f).height(74.dp)
                    )
                    Spacer(modifier = Modifier.width(120.dp))
                    CarRefTile(
                        title = "BUKA PINTU",
                        iconRes = R.drawable.ic_car_unlock,
                        accent = iceBlue,
                        isActive = !state.doorsLocked,
                        isDark = isDark,
                        surfaceTop = surfTop,
                        surfaceBottom = surfBot,
                        borderIdle = borderIdle,
                        shape = carConcaveSideShape(isLeft = false, notchFraction = 0.16f),
                        isGlassMode = palette.isGlassMode,
                        iconSize = 18.dp,
                        fontSize = 9.0f,
                        onClick = callbacks.onUnlockDoors,
                        modifier = Modifier.weight(1f).height(74.dp)
                    )
                }
            }

            Canvas(modifier = Modifier.matchParentSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val arcR = 57.dp.toPx()
                drawArc(
                    iceBlue.copy(alpha = 0.72f), 148f, 64f, false,
                    Offset(cx - arcR, cy - arcR), Size(arcR * 2f, arcR * 2f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    iceBlue.copy(alpha = 0.72f), -32f, 64f, false,
                    Offset(cx - arcR, cy - arcR), Size(arcR * 2f, arcR * 2f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            CarReferenceStarterDial(
                state = state,
                palette = palette,
                callbacks = callbacks,
                dialStyle = CarDialStyle.CHROME_ICE_RING,
                primaryAccent = iceBlue,
                secondaryAccent = amber,
                dialSize = 104.dp
            )
        }

        // Inner-curved split pill bar hugging lower rim of chrome dial
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 0.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CarRefTile(
                title = if (state.acOn) "AC/ACC ON" else "AC/ACC OFF",
                iconRes = R.drawable.ic_car_climate,
                accent = iceBlue,
                isActive = state.acOn,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = carSplitCurvedBarShape(isLeft = true),
                horizontal = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 8.9f,
                onClick = callbacks.onToggleAcc,
                modifier = Modifier.weight(1f).height(34.dp)
            )
            CarRefTile(
                title = if (state.ignitionOn) "KONTAK ON" else "KONTAK OFF",
                iconRes = R.drawable.ic_dial_contact,
                accent = iceBlue,
                isActive = state.ignitionOn,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = carSplitCurvedBarShape(isLeft = false),
                horizontal = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 8.9f,
                onClick = callbacks.onToggleKontakOn,
                modifier = Modifier.weight(1f).height(34.dp)
            )
        }

        CarCockpitSectionHeader(title = "AKSI CEPAT", isDark = isDark, accent = iceBlue, showLines = true)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CarRefTile(
                title = if (state.warmUpRunning) formatCarWarmUpLabel(state.warmUpRemainingSeconds) else "PANASKAN",
                iconRes = R.drawable.ic_quick_warmup,
                accent = iceBlue,
                isActive = state.warmUpRunning,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = rowShape,
                horizontal = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 8.5f,
                onClick = callbacks.onOpenWarmUp,
                modifier = Modifier.weight(1f).height(38.dp)
            )
            CarRefTile(
                title = if (state.sirenActive) "STOP CARI" else "CARI MOBIL",
                iconRes = R.drawable.ic_car_siren,
                accent = iceBlue,
                isActive = state.sirenActive,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = rowShape,
                horizontal = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 8.5f,
                onClick = { if (state.sirenActive) callbacks.onSirenOff() else callbacks.onSirenOn() },
                modifier = Modifier.weight(1f).height(38.dp)
            )
            CarRefTile(
                title = "MODE SENYAP",
                iconRes = R.drawable.ic_car_silent,
                accent = iceBlue,
                isActive = state.silenceModeOn,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = rowShape,
                horizontal = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 8.2f,
                onClick = callbacks.onToggleSilence,
                modifier = Modifier.weight(1f).height(38.dp)
            )
        }

        CarCockpitSectionHeader(title = "KEAMANAN & SISTEM", isDark = isDark, accent = iceBlue, showLines = true)
        val hijackActive = state.hijackStage > 0
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CarRefTile(
                title = when {
                    hijackActive -> "BEGAL T${state.hijackStage}!"
                    state.antiBegalOn -> "ANTI-BEGAL"
                    else -> "BEGAL OFF"
                },
                iconRes = R.drawable.ic_car_shield,
                accent = if (hijackActive) palette.neonRed else iceBlue,
                isActive = state.antiBegalOn || hijackActive,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = rowShape,
                horizontal = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 15.dp,
                fontSize = 9.4f,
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
                accent = if (state.ignTamperActive) palette.neonRed else teal,
                isActive = state.ignTamperActive || state.lockModeAman,
                isDark = isDark,
                surfaceTop = if (state.ignTamperActive) surfTop else if (isDark) Color(0xFF102A2E) else Color(0xFFECF9F7),
                surfaceBottom = if (state.ignTamperActive) surfBot else if (isDark) Color(0xFF0A1E22) else Color(0xFFD9F2EE),
                borderIdle = if (state.ignTamperActive) palette.neonRed.copy(alpha = 0.6f) else teal.copy(alpha = if (isDark) 0.44f else 0.48f),
                shape = rowShape,
                horizontal = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 15.dp,
                fontSize = 9.4f,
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
                iconSize = 14.dp,
                fontSize = 8.4f,
                onClick = callbacks.onToggleAlarmBrake,
                modifier = Modifier.weight(1f).height(38.dp)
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
                activeFillAlpha = 0.44f,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 8.2f,
                onClick = callbacks.onToggleRemoteRf,
                modifier = Modifier.weight(1.06f).height(38.dp)
            )
            CarRefTile(
                title = "MODE BENGKEL",
                iconRes = R.drawable.ic_util_workshop,
                accent = iceBlue,
                isActive = state.valetModeOn,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = rowShape,
                horizontal = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 8.0f,
                onClick = callbacks.onToggleValetMode,
                modifier = Modifier.weight(1.06f).height(38.dp)
            )
        }
    }
}
