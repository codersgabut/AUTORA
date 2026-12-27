package id.sarama.autora.feature.car

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import id.sarama.autora.core.designsystem.R

/**
 * Tema 1 Mobil — EXECUTIVE CHAMPAGNE (Obsidian Black + Brushed Champagne Gold)
 * Tata letak konsol limosin simetris dengan dial kronograf emas champagne di tengah,
 * tumpukan tombol vertikal kiri (KUNCI/BUKA PINTU) & kanan (AC/ACC & KONTAK),
 * bar utilitas tipis di atas (PANASKAN / CARI MOBIL / MODE SENYAP),
 * serta kartu keamanan berlapis trim emas hairline.
 */
@Composable
internal fun CarExecutiveChampagneCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks
) {
    val isDark = palette.isDark
    val gold = if (isDark) Color(0xFFE5C07B) else Color(0xFF9A6B26)
    val deepGold = if (isDark) Color(0xFFC59B5F) else Color(0xFF7A511A)
    val ivory = if (isDark) Color(0xFFF6E2B3) else Color(0xFF6B4716)
    val emerald = if (isDark) Color(0xFF10B981) else Color(0xFF047857)
    val alertRed = if (isDark) Color(0xFFF43F5E) else Color(0xFFDC2626)

    val surfTop = if (isDark) Color(0xFF1B1917) else Color(0xFFFDFBF7)
    val surfBot = if (isDark) Color(0xFF100F0E) else Color(0xFFEEE6DA)
    val borderIdle = if (isDark) Color(0xFF3E3526) else Color(0xFFD6C7AE)
    val slimShape = RoundedCornerShape(8.dp)
    val cardShape = RoundedCornerShape(10.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        CarTelemetryStatusStrip(
            state = state,
            palette = palette,
            onTurnOffHazard = { if (state.hazardOn) callbacks.onToggleHazard() }
        )

        CarCockpitSectionHeader(
            title = "EXECUTIVE • AKSES CEPAT",
            isDark = isDark,
            accent = gold,
            showLines = true
        )

        // Top slender luxury key strip: PANASKAN | CARI MOBIL | MODE SENYAP
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CarRefTile(
                title = if (state.warmUpRunning) formatCarWarmUpLabel(state.warmUpRemainingSeconds) else "PANASKAN",
                iconRes = R.drawable.ic_quick_warmup,
                accent = gold,
                isActive = state.warmUpRunning,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = slimShape,
                horizontal = true,
                activeFillAlpha = 0.30f,
                isGlassMode = palette.isGlassMode,
                iconSize = 13.dp,
                fontSize = 8.1f,
                onClick = callbacks.onOpenWarmUp,
                modifier = Modifier.weight(1f).height(34.dp)
            )
            CarRefTile(
                title = if (state.sirenActive) "STOP CARI" else "CARI MOBIL",
                iconRes = R.drawable.ic_car_siren,
                accent = if (state.sirenActive) alertRed else gold,
                isActive = state.sirenActive,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = slimShape,
                horizontal = true,
                activeFillAlpha = 0.32f,
                isGlassMode = palette.isGlassMode,
                iconSize = 13.dp,
                fontSize = 8.1f,
                onClick = { if (state.sirenActive) callbacks.onSirenOff() else callbacks.onSirenOn() },
                modifier = Modifier.weight(1f).height(34.dp)
            )
            CarRefTile(
                title = "MODE SENYAP",
                iconRes = R.drawable.ic_car_silent,
                accent = gold,
                isActive = state.silenceModeOn,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = slimShape,
                horizontal = true,
                activeFillAlpha = 0.30f,
                isGlassMode = palette.isGlassMode,
                iconSize = 13.dp,
                fontSize = 7.9f,
                onClick = callbacks.onToggleSilence,
                modifier = Modifier.weight(1.04f).height(34.dp)
            )
        }

        // Symmetrical Luxury Bridge: Left Doors Stack | Gold Watch Dial | Right Ignition Stack
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(128.dp),
            contentAlignment = Alignment.Center
        ) {
            // Subtle champagne-gold hairline divider beam running behind the dial
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cy = size.height / 2f
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            gold.copy(alpha = if (isDark) 0.48f else 0.42f),
                            ivory.copy(alpha = if (isDark) 0.72f else 0.50f),
                            gold.copy(alpha = if (isDark) 0.48f else 0.42f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(0f, cy),
                    end = Offset(size.width, cy),
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left stack: KUNCI PINTU / BUKA PINTU
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CarRefTile(
                        title = "KUNCI PINTU",
                        iconRes = R.drawable.ic_car_lock,
                        accent = gold,
                        isActive = state.doorsLocked,
                        isDark = isDark,
                        surfaceTop = surfTop,
                        surfaceBottom = surfBot,
                        borderIdle = borderIdle,
                        shape = carConcaveSideShape(isLeft = true, notchFraction = 0.14f),
                        sideAccentEdge = gold,
                        activeFillAlpha = 0.28f,
                        isGlassMode = palette.isGlassMode,
                        iconSize = 16.dp,
                        fontSize = 8.4f,
                        onClick = callbacks.onLockDoors,
                        modifier = Modifier.fillMaxWidth().height(56.dp)
                    )
                    CarRefTile(
                        title = "BUKA PINTU",
                        iconRes = R.drawable.ic_car_unlock,
                        accent = emerald,
                        isActive = !state.doorsLocked,
                        isDark = isDark,
                        surfaceTop = surfTop,
                        surfaceBottom = surfBot,
                        borderIdle = borderIdle,
                        shape = carConcaveSideShape(isLeft = true, notchFraction = 0.14f),
                        sideAccentEdge = if (!state.doorsLocked) emerald else deepGold,
                        activeFillAlpha = 0.26f,
                        isGlassMode = palette.isGlassMode,
                        iconSize = 16.dp,
                        fontSize = 8.4f,
                        onClick = callbacks.onUnlockDoors,
                        modifier = Modifier.fillMaxWidth().height(56.dp)
                    )
                }

                Spacer(modifier = Modifier.width(126.dp))

                // Right stack: AC/ACC ON/OFF & KONTAK ON/OFF
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CarRefTile(
                        title = if (state.acOn) "AC/ACC ON" else "AC/ACC OFF",
                        iconRes = R.drawable.ic_car_climate,
                        accent = gold,
                        isActive = state.acOn,
                        isDark = isDark,
                        surfaceTop = surfTop,
                        surfaceBottom = surfBot,
                        borderIdle = borderIdle,
                        shape = carConcaveSideShape(isLeft = false, notchFraction = 0.14f),
                        sideAccentEdge = gold,
                        activeFillAlpha = 0.28f,
                        isGlassMode = palette.isGlassMode,
                        iconSize = 16.dp,
                        fontSize = 8.4f,
                        onClick = callbacks.onToggleAcc,
                        modifier = Modifier.fillMaxWidth().height(56.dp)
                    )
                    CarRefTile(
                        title = if (state.ignitionOn) "KONTAK ON" else "KONTAK OFF",
                        iconRes = R.drawable.ic_dial_contact,
                        accent = deepGold,
                        isActive = state.ignitionOn,
                        isDark = isDark,
                        surfaceTop = surfTop,
                        surfaceBottom = surfBot,
                        borderIdle = borderIdle,
                        shape = carConcaveSideShape(isLeft = false, notchFraction = 0.14f),
                        sideAccentEdge = deepGold,
                        activeFillAlpha = 0.30f,
                        isGlassMode = palette.isGlassMode,
                        iconSize = 16.dp,
                        fontSize = 8.3f,
                        onClick = callbacks.onToggleKontakOn,
                        modifier = Modifier.fillMaxWidth().height(56.dp)
                    )
                }
            }

            // Centerpiece: Swiss Dress-Watch Champagne Gold Dial
            CarReferenceStarterDial(
                state = state,
                palette = palette,
                callbacks = callbacks,
                dialStyle = CarDialStyle.LUXURY_CHRONO_GOLD,
                primaryAccent = gold,
                secondaryAccent = deepGold,
                dialSize = 122.dp
            )
        }

        CarCockpitSectionHeader(
            title = "KEAMANAN & SISTEM",
            isDark = isDark,
            accent = gold,
            showLines = true
        )

        val hijackActive = state.hijackStage > 0
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LuxuryAccentCard(accent = if (hijackActive) alertRed else gold, isDark = isDark, modifier = Modifier.weight(1f)) {
                CarRefTile(
                    title = when {
                        hijackActive -> "BEGAL T${state.hijackStage}!"
                        state.antiBegalOn -> "ANTI-BEGAL"
                        else -> "BEGAL OFF"
                    },
                    iconRes = R.drawable.ic_car_shield,
                    accent = if (hijackActive) alertRed else gold,
                    isActive = state.antiBegalOn || hijackActive,
                    isDark = isDark,
                    surfaceTop = surfTop,
                    surfaceBottom = surfBot,
                    borderIdle = borderIdle,
                    shape = cardShape,
                    horizontal = true,
                    activeFillAlpha = 0.28f,
                    isGlassMode = palette.isGlassMode,
                    iconSize = 14.5.dp,
                    fontSize = 9.2f,
                    onClick = callbacks.onToggleAntiBegal,
                    modifier = Modifier.fillMaxWidth().height(40.dp)
                )
            }
            LuxuryAccentCard(accent = if (state.ignTamperActive) alertRed else emerald, isDark = isDark, modifier = Modifier.weight(1f)) {
                CarRefTile(
                    title = when {
                        state.ignTamperActive -> "JUMPER!"
                        state.lockModeAman -> "MODE AMAN"
                        else -> "MODE NORMAL"
                    },
                    iconRes = if (state.ignTamperActive) R.drawable.ic_car_lock else R.drawable.ic_car_shield,
                    accent = if (state.ignTamperActive) alertRed else emerald,
                    isActive = state.ignTamperActive || state.lockModeAman,
                    isDark = isDark,
                    surfaceTop = if (state.ignTamperActive) surfTop else if (isDark) Color(0xFF13201B) else Color(0xFFEDF7F2),
                    surfaceBottom = if (state.ignTamperActive) surfBot else if (isDark) Color(0xFF0C1512) else Color(0xFFDFEFE8),
                    borderIdle = if (state.ignTamperActive) alertRed.copy(alpha = 0.55f) else emerald.copy(alpha = if (isDark) 0.42f else 0.46f),
                    shape = cardShape,
                    horizontal = true,
                    activeFillAlpha = 0.28f,
                    isGlassMode = palette.isGlassMode,
                    iconSize = 14.5.dp,
                    fontSize = 9.2f,
                    onClick = callbacks.onToggleModeAman,
                    modifier = Modifier.fillMaxWidth().height(40.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CarRefTile(
                title = "ALARM REM",
                iconRes = R.drawable.ic_car_brake_alarm,
                accent = gold,
                isActive = state.alarmBrakeOn,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = slimShape,
                horizontal = true,
                activeFillAlpha = 0.28f,
                isGlassMode = palette.isGlassMode,
                iconSize = 13.5.dp,
                fontSize = 8.1f,
                onClick = callbacks.onToggleAlarmBrake,
                modifier = Modifier.weight(1f).height(38.dp)
            )
            CarRefTile(
                title = "REMOTE FISIK",
                iconRes = R.drawable.ic_util_rf,
                accent = deepGold,
                isActive = state.remoteRfOn,
                isDark = isDark,
                surfaceTop = if (state.remoteRfOn && isDark) Color(0xFF3E2E17) else surfTop,
                surfaceBottom = if (state.remoteRfOn && isDark) Color(0xFF281D0D) else surfBot,
                borderIdle = if (state.remoteRfOn) gold.copy(alpha = 0.85f) else borderIdle,
                shape = slimShape,
                horizontal = true,
                activeFillAlpha = 0.44f,
                isGlassMode = palette.isGlassMode,
                iconSize = 13.5.dp,
                fontSize = 7.9f,
                onClick = callbacks.onToggleRemoteRf,
                modifier = Modifier.weight(1.06f).height(38.dp)
            )
            CarRefTile(
                title = "MODE BENGKEL",
                iconRes = R.drawable.ic_util_workshop,
                accent = ivory,
                isActive = state.valetModeOn,
                isDark = isDark,
                surfaceTop = surfTop,
                surfaceBottom = surfBot,
                borderIdle = borderIdle,
                shape = slimShape,
                horizontal = true,
                activeFillAlpha = 0.28f,
                isGlassMode = palette.isGlassMode,
                iconSize = 13.5.dp,
                fontSize = 7.7f,
                onClick = callbacks.onToggleValetMode,
                modifier = Modifier.weight(1.06f).height(38.dp)
            )
        }
    }
}

/** Subtle luxury top champagne-gold hairline pin accent wrapping primary security cards. */
@Composable
private fun LuxuryAccentCard(
    accent: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .border(width = 0.6.dp, color = accent.copy(alpha = if (isDark) 0.20f else 0.18f), shape = shape)
    ) {
        content()
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(0.55f)
                .height(1.5.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, accent.copy(alpha = if (isDark) 0.85f else 0.72f), Color.Transparent)
                    )
                )
        )
    }
}
