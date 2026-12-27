package id.sarama.autora.feature.car

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import id.sarama.autora.core.designsystem.R

/**
 * Tema 3 Mobil (Ref: 1798339804286.jpg) — TACTICAL TITANIUM RED (4-Wing Quad Access)
 * Header IMMEDIATE ACCESS, 4 sayap logam titanium berlekuk (2x2) di atas jembatan karbon
 * memeluk dial tachometer merah, serta grid miring ber-strip aksen merah.
 */
@Composable
internal fun CarNordicMistCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks
) {
    val isDark = palette.isDark
    val red = if (isDark) Color(0xFFFF3038) else Color(0xFFDC2626)
    val amber = if (isDark) Color(0xFFFF6B1A) else Color(0xFFD97706)
    val titanium = if (isDark) Color(0xFF9AA5B1) else Color(0xFF475569)
    val surfTop = if (isDark) Color(0xFF282E35) else Color(0xFFF3F6F9)
    val surfBot = if (isDark) Color(0xFF171C21) else Color(0xFFDFE5EC)
    val borderIdle = if (isDark) Color(0xFF535D68) else Color(0xFFAAB4BF)
    val skewShape = carParallelogramShape(0.08f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        CarTelemetryStatusStrip(
            state = state,
            palette = palette,
            onTurnOffHazard = { if (state.hazardOn) callbacks.onToggleHazard() }
        )
        CarCockpitSectionHeader(title = "IMMEDIATE ACCESS", isDark = isDark, accent = titanium, showLines = false)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(114.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val bh = 66.dp.toPx()
                val top = (size.height - bh) / 2f
                val bridge = Path().apply {
                    moveTo(0f, top)
                    lineTo(size.width, top)
                    lineTo(size.width, top + bh)
                    lineTo(0f, top + bh)
                    close()
                }
                drawCarCarbonWeave(bridge, isDark, Color(0xFF18191C))

                val cx = size.width / 2f
                val cy = size.height / 2f
                val arcR = 58.dp.toPx()
                drawArc(
                    red.copy(alpha = 0.85f), 146f, 68f, false,
                    Offset(cx - arcR, cy - arcR), Size(arcR * 2f, arcR * 2f),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    red.copy(alpha = 0.85f), -34f, 68f, false,
                    Offset(cx - arcR, cy - arcR), Size(arcR * 2f, arcR * 2f),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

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
                        accent = red,
                        isActive = state.doorsLocked,
                        isDark = isDark,
                        surfaceTop = surfTop,
                        surfaceBottom = surfBot,
                        borderIdle = borderIdle,
                        shape = carTacticalWingShape(CarQuadCorner.TOP_LEFT),
                        isGlassMode = palette.isGlassMode,
                        iconSize = 16.dp,
                        fontSize = 8.9f,
                        onClick = callbacks.onLockDoors,
                        modifier = Modifier.weight(1f).height(52.dp)
                    )
                    Spacer(modifier = Modifier.width(120.dp))
                    CarRefTile(
                        title = "BUKA PINTU",
                        iconRes = R.drawable.ic_car_unlock,
                        accent = red,
                        isActive = !state.doorsLocked,
                        isDark = isDark,
                        surfaceTop = surfTop,
                        surfaceBottom = surfBot,
                        borderIdle = borderIdle,
                        shape = carTacticalWingShape(CarQuadCorner.TOP_RIGHT),
                        isGlassMode = palette.isGlassMode,
                        iconSize = 16.dp,
                        fontSize = 8.9f,
                        onClick = callbacks.onUnlockDoors,
                        modifier = Modifier.weight(1f).height(52.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    CarRefTile(
                        title = if (state.acOn) "AC/ACC ON" else "AC/ACC OFF",
                        iconRes = R.drawable.ic_car_climate,
                        accent = red,
                        isActive = state.acOn,
                        isDark = isDark,
                        surfaceTop = surfTop,
                        surfaceBottom = surfBot,
                        borderIdle = borderIdle,
                        shape = carTacticalWingShape(CarQuadCorner.BOTTOM_LEFT),
                        isGlassMode = palette.isGlassMode,
                        iconSize = 16.dp,
                        fontSize = 8.9f,
                        onClick = callbacks.onToggleAcc,
                        modifier = Modifier.weight(1f).height(52.dp)
                    )
                    Spacer(modifier = Modifier.width(120.dp))
                    CarRefTile(
                        title = if (state.ignitionOn) "KONTAK ON" else "KONTAK OFF",
                        iconRes = R.drawable.ic_dial_contact,
                        accent = red,
                        isActive = state.ignitionOn,
                        isDark = isDark,
                        surfaceTop = surfTop,
                        surfaceBottom = surfBot,
                        borderIdle = borderIdle,
                        shape = carTacticalWingShape(CarQuadCorner.BOTTOM_RIGHT),
                        isGlassMode = palette.isGlassMode,
                        iconSize = 16.dp,
                        fontSize = 8.8f,
                        onClick = callbacks.onToggleKontakOn,
                        modifier = Modifier.weight(1f).height(52.dp)
                    )
                }
            }

            CarReferenceStarterDial(
                state = state,
                palette = palette,
                callbacks = callbacks,
                dialStyle = CarDialStyle.CARBON_TACH_CRIMSON,
                primaryAccent = red,
                secondaryAccent = amber,
                dialSize = 114.dp
            )
        }

        CarCockpitSectionHeader(title = "AKSI CEPAT", isDark = isDark, accent = titanium, showLines = false)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            CarRefTile(
                title = if (state.warmUpRunning) formatCarWarmUpLabel(state.warmUpRemainingSeconds) else "PANASKAN",
                iconRes = R.drawable.ic_quick_warmup,
                accent = red,
                isActive = state.warmUpRunning,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = skewShape,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 8.6f,
                onClick = callbacks.onOpenWarmUp,
                modifier = Modifier.weight(1f).height(42.dp)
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
                shape = skewShape,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 8.6f,
                onClick = { if (state.sirenActive) callbacks.onSirenOff() else callbacks.onSirenOn() },
                modifier = Modifier.weight(1f).height(42.dp)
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
                shape = skewShape,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 8.4f,
                onClick = callbacks.onToggleSilence,
                modifier = Modifier.weight(1f).height(42.dp)
            )
        }

        CarCockpitSectionHeader(title = "KEAMANAN & SISTEM", isDark = isDark, accent = titanium, showLines = false)
        val hijackActive = state.hijackStage > 0
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            CarRefTile(
                title = when {
                    hijackActive -> "BEGAL T${state.hijackStage}!"
                    state.antiBegalOn -> "ANTI-BEGAL"
                    else -> "BEGAL OFF"
                },
                iconRes = R.drawable.ic_car_shield,
                accent = red,
                isActive = state.antiBegalOn || hijackActive,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = skewShape,
                sideAccentEdge = red,
                skewedEdge = true,
                activeFillAlpha = 0.40f,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 9.0f,
                onClick = callbacks.onToggleAntiBegal,
                modifier = Modifier.weight(1f).height(42.dp)
            )
            CarRefTile(
                title = when {
                    state.ignTamperActive -> "JUMPER!"
                    state.lockModeAman -> "MODE AMAN"
                    else -> "MODE NORMAL"
                },
                iconRes = if (state.ignTamperActive) R.drawable.ic_car_lock else R.drawable.ic_car_shield,
                accent = if (state.ignTamperActive) red else titanium,
                isActive = state.ignTamperActive || state.lockModeAman,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = skewShape,
                sideAccentEdge = red,
                skewedEdge = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 9.0f,
                onClick = callbacks.onToggleModeAman,
                modifier = Modifier.weight(1f).height(42.dp)
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            CarRefTile(
                title = "ALARM REM",
                iconRes = R.drawable.ic_car_brake_alarm,
                accent = red,
                isActive = state.alarmBrakeOn,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = skewShape,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 8.4f,
                onClick = callbacks.onToggleAlarmBrake,
                modifier = Modifier.weight(1f).height(40.dp)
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
                shape = skewShape,
                activeFillAlpha = 0.44f,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 8.2f,
                onClick = callbacks.onToggleRemoteRf,
                modifier = Modifier.weight(1.04f).height(40.dp)
            )
            CarRefTile(
                title = "MODE BENGKEL",
                iconRes = R.drawable.ic_util_workshop,
                accent = titanium,
                isActive = state.valetModeOn,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = skewShape,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 8.0f,
                onClick = callbacks.onToggleValetMode,
                modifier = Modifier.weight(1.04f).height(40.dp)
            )
        }
    }
}
