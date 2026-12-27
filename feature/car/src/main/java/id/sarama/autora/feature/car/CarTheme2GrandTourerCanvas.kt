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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import id.sarama.autora.core.designsystem.R

/**
 * Tema 2 Mobil (Ref: 1798336972145.jpg) — CARBON CRIMSON RACING
 * Panel karbon KUNCI/BUKA PINTU di atas, dial tachometer merah dengan busur samping
 * dan sayap karbon ACC/KONTAK di kiri-kanan, serta baris parallelogram miring
 * untuk AKSI CEPAT & KEAMANAN & SISTEM.
 */
@Composable
internal fun CarGrandTourerCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks
) {
    val isDark = palette.isDark
    val crimson = if (isDark) Color(0xFFFF2A3C) else Color(0xFFDC2626)
    val amber = if (isDark) Color(0xFFFF6D1F) else Color(0xFFD97706)
    val silver = if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155)
    val surfTop = if (isDark) Color(0xFF1D1E22) else Color(0xFFF6F7F9)
    val surfBot = if (isDark) Color(0xFF101114) else Color(0xFFE7EAEF)
    val borderIdle = if (isDark) Color(0xFF3A3E46) else Color(0xFFBCC4CF)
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

        // Top carbon wing plates: KUNCI PINTU | BUKA PINTU
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CarRefTile(
                title = "KUNCI PINTU",
                iconRes = R.drawable.ic_car_lock,
                accent = crimson,
                isActive = state.doorsLocked,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = crimson.copy(alpha = if (isDark) 0.55f else 0.45f),
                shape = carChamferPlateShape(isLeft = true),
                carbonWeave = true,
                sideAccentEdge = crimson,
                isGlassMode = palette.isGlassMode,
                iconSize = 17.dp,
                fontSize = 9.5f,
                onClick = callbacks.onLockDoors,
                modifier = Modifier.weight(1f).height(46.dp)
            )
            CarRefTile(
                title = "BUKA PINTU",
                iconRes = R.drawable.ic_car_unlock,
                accent = crimson,
                isActive = !state.doorsLocked,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = crimson.copy(alpha = if (isDark) 0.55f else 0.45f),
                shape = carChamferPlateShape(isLeft = false),
                carbonWeave = true,
                sideAccentEdge = crimson,
                isGlassMode = palette.isGlassMode,
                iconSize = 17.dp,
                fontSize = 9.5f,
                onClick = callbacks.onUnlockDoors,
                modifier = Modifier.weight(1f).height(46.dp)
            )
        }

        // Center Carbon Bridge + Tachometer Dial + Side Red Arcs + ACC/KONTAK Wings
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(114.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val bh = 54.dp.toPx()
                val top = (size.height - bh) / 2f - 4.dp.toPx()
                val bridge = Path().apply {
                    moveTo(0f, top)
                    lineTo(size.width, top)
                    lineTo(size.width, top + bh)
                    lineTo(0f, top + bh)
                    close()
                }
                drawCarCarbonWeave(bridge, isDark, Color(0xFF1A1012))
                drawLine(
                    brush = Brush.horizontalGradient(listOf(Color.Transparent, crimson.copy(alpha = 0.55f), Color.Transparent)),
                    start = Offset(0f, top),
                    end = Offset(size.width, top),
                    strokeWidth = 1.dp.toPx()
                )

                val cx = size.width / 2f
                val cy = size.height / 2f
                val arcR = 62.dp.toPx()
                drawArc(
                    crimson, 146f, 68f, false,
                    Offset(cx - arcR, cy - arcR), Size(arcR * 2f, arcR * 2f),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    crimson, -34f, 68f, false,
                    Offset(cx - arcR, cy - arcR), Size(arcR * 2f, arcR * 2f),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                CarRefTile(
                    title = if (state.acOn) "AC/ACC ON" else "AC/ACC OFF",
                    iconRes = R.drawable.ic_car_climate,
                    accent = crimson,
                    isActive = state.acOn,
                    isDark = isDark,
                    surfaceTop = surfTop,
                    surfaceBottom = surfBot,
                    borderIdle = crimson.copy(alpha = if (isDark) 0.46f else 0.40f),
                    shape = carAngledWingShape(isLeft = true),
                    carbonWeave = true,
                    sideAccentEdge = crimson,
                    isGlassMode = palette.isGlassMode,
                    iconSize = 16.dp,
                    fontSize = 9.0f,
                    onClick = callbacks.onToggleAcc,
                    modifier = Modifier.weight(1f).height(52.dp)
                )
                Spacer(modifier = Modifier.width(126.dp))
                CarRefTile(
                    title = if (state.ignitionOn) "KONTAK ON" else "KONTAK OFF",
                    iconRes = R.drawable.ic_dial_contact,
                    accent = crimson,
                    isActive = state.ignitionOn,
                    isDark = isDark,
                    surfaceTop = surfTop,
                    surfaceBottom = surfBot,
                    borderIdle = crimson.copy(alpha = if (isDark) 0.46f else 0.40f),
                    shape = carAngledWingShape(isLeft = false),
                    carbonWeave = true,
                    sideAccentEdge = crimson,
                    isGlassMode = palette.isGlassMode,
                    iconSize = 16.dp,
                    fontSize = 8.8f,
                    onClick = callbacks.onToggleKontakOn,
                    modifier = Modifier.weight(1f).height(52.dp)
                )
            }

            CarReferenceStarterDial(
                state = state,
                palette = palette,
                callbacks = callbacks,
                dialStyle = CarDialStyle.CARBON_TACH_CRIMSON,
                primaryAccent = crimson,
                secondaryAccent = amber,
                dialSize = 112.dp
            )
        }

        CarCockpitSectionHeader(title = "AKSI CEPAT", isDark = isDark, accent = crimson, showLines = false)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            CarRefTile(
                title = if (state.warmUpRunning) formatCarWarmUpLabel(state.warmUpRemainingSeconds) else "PANASKAN",
                iconRes = R.drawable.ic_quick_warmup,
                accent = crimson,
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
                accent = crimson,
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
                accent = crimson,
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

        CarCockpitSectionHeader(title = "KEAMANAN & SISTEM", isDark = isDark, accent = crimson, showLines = false)
        val hijackActive = state.hijackStage > 0
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            CarRefTile(
                title = when {
                    hijackActive -> "BEGAL T${state.hijackStage}!"
                    state.antiBegalOn -> "ANTI-BEGAL"
                    else -> "BEGAL OFF"
                },
                iconRes = R.drawable.ic_car_shield,
                accent = crimson,
                isActive = state.antiBegalOn || hijackActive,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = skewShape,
                sideAccentEdge = crimson,
                skewedEdge = true,
                activeFillAlpha = 0.38f,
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
                accent = if (state.ignTamperActive) crimson else silver,
                isActive = state.ignTamperActive || state.lockModeAman,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = silver.copy(alpha = if (isDark) 0.78f else 0.70f),
                shape = skewShape,
                sideAccentEdge = if (state.ignTamperActive) crimson else silver,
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
                accent = crimson,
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
                accent = silver,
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
