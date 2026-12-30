package id.sarama.autora.feature.car

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.ui.theme.ChakraPetchFamily
import id.sarama.autora.ui.theme.JetBrainsMonoFamily

// ============================================================================
// TEMA 7 (SIGNATURE): AVIATION HUD (Brushed Titanium + Fighter-Jet LED Toggles)
// ============================================================================
@Composable
internal fun CarAviationHudCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks,
    onOpenSecuritySheet: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    val isDark = palette.isDark
    val isGlass = palette.isGlassMode
    val alphaBase = if (isGlass) (if (isDark) 0.78f else 0.84f) else 1f
    val amber = palette.neonAmber
    val sky = palette.neonCyan
    val emerald = palette.neonGreen
    val crimson = palette.neonRed

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // 1. Top Fighter-Jet Toggle Pair: BUKA | KUNCI
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AviationToggleButton(
                label = "BUKA",
                subLabel = if (!state.doorsLocked) "TERBUKA" else "SIAGA",
                ledColor = emerald,
                isActive = !state.doorsLocked,
                isDark = isDark,
                isGlass = isGlass,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    callbacks.onUnlockDoors()
                },
                modifier = Modifier.weight(1f)
            )
            AviationToggleButton(
                label = "KUNCI",
                subLabel = if (state.doorsLocked) "TERKUNCI" else "SIAGA",
                ledColor = amber,
                isActive = state.doorsLocked,
                isDark = isDark,
                isGlass = isGlass,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    callbacks.onLockDoors()
                },
                modifier = Modifier.weight(1f)
            )
        }

        // 2. Center Console: (ACC + KONTAK) | Chrome Ice Push-Start Dial | (CARI + PANASKAN / SIRENE)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AviationCompactSwitch(
                    label = "ACC",
                    ledColor = sky,
                    isActive = state.acOn,
                    isDark = isDark,
                    isGlass = isGlass,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        callbacks.onToggleAcc()
                    }
                )
                AviationCompactSwitch(
                    label = "KONTAK",
                    ledColor = sky,
                    isActive = state.ignitionOn,
                    isDark = isDark,
                    isGlass = isGlass,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        callbacks.onToggleKontakOn()
                    }
                )
            }

            CarReferenceStarterDial(
                state = state,
                palette = palette,
                callbacks = callbacks,
                dialStyle = CarDialStyle.CHROME_ICE_RING,
                primaryAccent = amber,
                secondaryAccent = sky,
                dialSize = 114.dp
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AviationCompactSwitch(
                    label = "CARI MOBIL",
                    ledColor = sky,
                    isActive = false,
                    isDark = isDark,
                    isGlass = isGlass,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        callbacks.onFindCar()
                    }
                )
                if (state.sirenActive) {
                    AviationCompactSwitch(
                        label = "STOP SIRENE",
                        ledColor = crimson,
                        isActive = true,
                        isDark = isDark,
                        isGlass = isGlass,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            callbacks.onStopAlarm()
                        }
                    )
                } else {
                    AviationCompactSwitch(
                        label = if (state.warmUpRunning) formatCarWarmUpLabel(state.warmUpRemainingSeconds) else "PANASKAN",
                        ledColor = emerald,
                        isActive = state.warmUpRunning,
                        isDark = isDark,
                        isGlass = isGlass,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            callbacks.onOpenWarmUp()
                        }
                    )
                }
            }
        }

        // 3. Bottom Aviation System Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.verticalGradient(
                        if (isDark) listOf(Color(0xFF1E2630).copy(alpha = alphaBase), Color(0xFF121820).copy(alpha = alphaBase))
                        else listOf(Color(0xFFFFFFFF).copy(alpha = alphaBase), Color(0xFFE2E8F0).copy(alpha = alphaBase))
                    )
                )
                .drawBehind {
                    val lineCol = if (isDark) Color.White.copy(alpha = 0.03f) else Color(0xFF0F172A).copy(alpha = 0.04f)
                    var x = 0f
                    while (x < size.width) {
                        drawLine(lineCol, Offset(x, 0f), Offset(x, size.height), 1f)
                        x += 5.dp.toPx()
                    }
                }
                .border(
                    width = 1.dp,
                    color = amber.copy(alpha = if (isDark) 0.36f else 0.30f),
                    shape = RoundedCornerShape(10.dp)
                )
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenSecuritySheet()
                }
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "KEAMANAN & SISTEM",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) Color(0xFFFDE68A) else Color(0xFF78350F),
                    letterSpacing = 0.9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .width(20.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (state.vibrationSensorOn) emerald else amber.copy(alpha = 0.45f))
                )
            }
        }
    }
}

@Composable
private fun AviationToggleButton(
    label: String,
    subLabel: String,
    ledColor: Color,
    isActive: Boolean,
    isDark: Boolean,
    isGlass: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    val alphaBase = if (isGlass) (if (isDark) 0.78f else 0.84f) else 1f
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (isDark) listOf(Color(0xFF202935).copy(alpha = alphaBase), Color(0xFF121821).copy(alpha = alphaBase))
                    else listOf(Color(0xFFFFFFFF).copy(alpha = alphaBase), Color(0xFFE5EAF0).copy(alpha = alphaBase))
                )
            )
            .drawBehind {
                val stripe = if (isDark) Color.White.copy(alpha = 0.025f) else Color(0xFF0F172A).copy(alpha = 0.03f)
                var x = 0f
                while (x < size.width) {
                    drawLine(stripe, Offset(x, 0f), Offset(x, size.height), 1f)
                    x += 4.dp.toPx()
                }
            }
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) ledColor else (if (isDark) Color.White.copy(alpha = 0.16f) else Color(0xFFCBD5E1)),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = label,
                    fontFamily = ChakraPetchFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) Color.White else Color(0xFF0F172A),
                    maxLines = 1
                )
                Text(
                    text = subLabel,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) ledColor else (if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)),
                    maxLines = 1
                )
            }
            // Fighter-jet LED indicator bar
            Box(
                modifier = Modifier
                    .width(18.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isActive) ledColor else (if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1)))
            )
        }
    }
}

@Composable
private fun AviationCompactSwitch(
    label: String,
    ledColor: Color,
    isActive: Boolean,
    isDark: Boolean,
    isGlass: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    val alphaBase = if (isGlass) (if (isDark) 0.78f else 0.84f) else 1f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (isActive) {
                        listOf(ledColor.copy(alpha = if (isDark) 0.22f else 0.14f), ledColor.copy(alpha = if (isDark) 0.10f else 0.08f))
                    } else {
                        if (isDark) listOf(Color(0xFF1D2530).copy(alpha = alphaBase), Color(0xFF121821).copy(alpha = alphaBase))
                        else listOf(Color(0xFFFFFFFF).copy(alpha = alphaBase), Color(0xFFE9EEF5).copy(alpha = alphaBase))
                    }
                )
            )
            .border(
                width = if (isActive) 1.4.dp else 1.dp,
                color = if (isActive) ledColor else (if (isDark) Color.White.copy(alpha = 0.15f) else Color(0xFFCBD5E1)),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isActive) (if (isDark) Color.White else ledColor) else (if (isDark) Color(0xFFE2E8F0) else Color(0xFF1E293B)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Canvas(modifier = Modifier.width(24.dp).height(4.dp)) {
                drawLine(
                    color = if (isActive) ledColor else (if (isDark) Color(0xFF475569) else Color(0xFFCBD5E1)),
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = size.height
                )
            }
        }
    }
}
