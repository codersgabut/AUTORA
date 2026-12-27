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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import id.sarama.autora.core.designsystem.R

/**
 * Tema 6 Mobil (Ref: 1798339886091.jpg) — TACTICAL ARMOR OVERLAND (Gunmetal + Emerald)
 * Plat baja berpaku keling 4 sudut (riveted armor), 4 saklar rocker mekanis
 * di kiri-kanan dial gunmetal emerald, serta grid plat armor berpaku keling.
 */
@Composable
internal fun CarDaylightCrystalCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks
) {
    val isDark = palette.isDark
    val emerald = if (isDark) Color(0xFF10E88A) else Color(0xFF059669)
    val amber = if (isDark) Color(0xFFF59E0B) else Color(0xFFD97706)
    val red = if (isDark) Color(0xFFF43F5E) else Color(0xFFDC2626)
    val yellow = if (isDark) Color(0xFFFACC15) else Color(0xFFCA8A04)
    val surfTop = if (isDark) Color(0xFF28322E) else Color(0xFFE6ECE9)
    val surfBot = if (isDark) Color(0xFF19201D) else Color(0xFFD0D9D5)
    val borderIdle = if (isDark) Color(0xFF45534D) else Color(0xFF9EB0A8)
    val plateShape = RoundedCornerShape(10.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        CarTelemetryStatusStrip(
            state = state,
            palette = palette,
            onTurnOffHazard = { if (state.hazardOn) callbacks.onToggleHazard() }
        )
        CarCockpitSectionHeader(title = "KONTROL UTAMA", isDark = isDark, accent = emerald, showLines = true)

        // 2x2 Riveted Armor Rocker Plates flanking heavy emerald gunmetal dial
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(114.dp),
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
                    CarArmorRockerTile(
                        title = "KUNCI\nPINTU",
                        iconRes = R.drawable.ic_car_lock,
                        secondaryIconRes = R.drawable.ic_car_unlock,
                        accent = emerald,
                        isActive = state.doorsLocked,
                        isDark = isDark,
                        isLeft = true,
                        onClick = callbacks.onLockDoors,
                        modifier = Modifier.weight(1f).height(53.dp)
                    )
                    Spacer(modifier = Modifier.width(120.dp))
                    CarArmorRockerTile(
                        title = "BUKA\nPINTU",
                        iconRes = R.drawable.ic_car_unlock,
                        secondaryIconRes = R.drawable.ic_car_lock,
                        accent = emerald,
                        isActive = !state.doorsLocked,
                        isDark = isDark,
                        isLeft = false,
                        onClick = callbacks.onUnlockDoors,
                        modifier = Modifier.weight(1f).height(53.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    CarArmorRockerTile(
                        title = if (state.acOn) "AC/ACC ON" else "AC/ACC OFF",
                        iconRes = R.drawable.ic_car_climate,
                        secondaryIconRes = R.drawable.ic_car_start,
                        accent = emerald,
                        isActive = state.acOn,
                        isDark = isDark,
                        isLeft = true,
                        onClick = callbacks.onToggleAcc,
                        modifier = Modifier.weight(1f).height(53.dp)
                    )
                    Spacer(modifier = Modifier.width(120.dp))
                    CarArmorRockerTile(
                        title = if (state.ignitionOn) "KONTAK ON" else "KONTAK OFF",
                        iconRes = R.drawable.ic_dial_contact,
                        secondaryIconRes = R.drawable.ic_car_start,
                        accent = emerald,
                        isActive = state.ignitionOn,
                        isDark = isDark,
                        isLeft = false,
                        onClick = callbacks.onToggleKontakOn,
                        modifier = Modifier.weight(1f).height(53.dp)
                    )
                }
            }

            CarReferenceStarterDial(
                state = state,
                palette = palette,
                callbacks = callbacks,
                dialStyle = CarDialStyle.ARMOR_EMERALD_BEZEL,
                primaryAccent = emerald,
                secondaryAccent = amber,
                dialSize = 114.dp
            )
        }

        CarCockpitSectionHeader(title = "AKSI CEPAT", isDark = isDark, accent = emerald, showLines = true)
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
                shape = plateShape,
                riveted = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 8.4f,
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
                shape = plateShape,
                riveted = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 8.4f,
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
                shape = plateShape,
                riveted = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 8.1f,
                onClick = callbacks.onToggleSilence,
                modifier = Modifier.weight(1f).height(44.dp)
            )
        }

        CarCockpitSectionHeader(title = "KEAMANAN & SISTEM", isDark = isDark, accent = emerald, showLines = true)
        val hijackActive = state.hijackStage > 0
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            CarRefTile(
                title = when {
                    hijackActive -> "BEGAL T${state.hijackStage}!"
                    state.antiBegalOn -> "ANTI-BEGAL"
                    else -> "BEGAL OFF"
                },
                iconRes = R.drawable.ic_car_shield,
                accent = if (hijackActive) red else emerald,
                isActive = state.antiBegalOn || hijackActive,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = plateShape,
                riveted = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 15.dp,
                fontSize = 9.0f,
                onClick = callbacks.onToggleAntiBegal,
                modifier = Modifier.weight(1f).height(44.dp)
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
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = plateShape,
                riveted = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 15.dp,
                fontSize = 9.0f,
                onClick = callbacks.onToggleModeAman,
                modifier = Modifier.weight(1f).height(44.dp)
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
                shape = plateShape,
                riveted = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 8.2f,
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
                shape = plateShape,
                riveted = true,
                activeFillAlpha = 0.48f,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 8.0f,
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
                shape = plateShape,
                riveted = true,
                isGlassMode = palette.isGlassMode,
                iconSize = 14.dp,
                fontSize = 7.8f,
                onClick = callbacks.onToggleValetMode,
                modifier = Modifier.weight(1.04f).height(44.dp)
            )
        }
    }
}
