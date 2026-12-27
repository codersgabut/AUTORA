package id.sarama.autora.feature.car

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sarama.autora.core.designsystem.R
import id.sarama.autora.ui.theme.ChakraPetchFamily

/**
 * Opsi B OEM Drawer Trigger Bar for Car Cockpits.
 * Replaces 2 dense secondary rows with a single 48dp+ entry bar while surfacing
 * critical alerts (KONTAK PAKSA!, TAHAP X!) and active mode pills (BENGKEL / SENYAP / HIJACK OFF).
 */
@Composable
internal fun CarSecuritySystemBar(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    accent: Color,
    shape: Shape = RoundedCornerShape(14.dp),
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isDark = palette.isDark
    val hijackActive = state.hijackStage > 0
    val hasCritical = state.ignTamperActive || hijackActive
    val hasNotice = hasCritical || !state.antiBegalOn || state.valetModeOn || state.silenceModeOn || !state.remoteRfOn
    val bgAlpha = if (palette.isGlassMode) (if (isDark) 0.78f else 0.86f) else 1f
    val bgTop = (if (isDark) Color(0xFF0E1A28) else Color(0xFFFFFFFF)).copy(alpha = bgAlpha)
    val bgBot = (if (isDark) Color(0xFF09121D) else Color(0xFFF3F6FA)).copy(alpha = bgAlpha)
    val borderColor = when {
        hasCritical -> palette.neonRed.copy(alpha = 0.90f)
        !state.antiBegalOn -> palette.neonRed.copy(alpha = 0.55f)
        state.valetModeOn -> palette.neonGold.copy(alpha = 0.78f)
        state.silenceModeOn -> accent.copy(alpha = 0.55f)
        isDark -> Color(0xFF283A4E)
        else -> Color(0xFFCBD5E1)
    }

    val badgeTint = when {
        hasCritical -> palette.neonRed
        state.valetModeOn -> palette.neonGold
        else -> accent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
            .border(width = if (hasCritical || hasNotice) 1.3.dp else 1.dp, color = borderColor, shape = shape)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(badgeTint.copy(alpha = if (isDark) 0.16f else 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(
                    id = if (hasCritical) R.drawable.ic_car_lock else R.drawable.ic_car_shield
                ),
                contentDescription = "Keamanan & Sistem",
                tint = badgeTint,
                modifier = Modifier.size(16.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "KEAMANAN & SISTEM",
                fontFamily = ChakraPetchFamily,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val pills = buildList {
                if (state.ignTamperActive) add("KONTAK PAKSA!" to palette.neonRed)
                if (hijackActive) add("TAHAP ${state.hijackStage}!" to palette.neonRed)
                if (!state.antiBegalOn && !hijackActive) add("HIJACK OFF" to palette.neonRed)
                if (state.valetModeOn) add("BENGKEL" to palette.neonGold)
                if (state.silenceModeOn) add("SENYAP" to accent)
                if (!state.remoteRfOn) add("RF OFF" to palette.neonAmber)
            }
            if (pills.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    pills.take(3).forEach { (label, tint) ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(tint.copy(alpha = if (isDark) 0.20f else 0.14f))
                                .border(0.8.dp, tint.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = label,
                                fontFamily = ChakraPetchFamily,
                                fontSize = 8.5.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = tint,
                                maxLines = 1
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "Anti-Hijack, Mode Aman, Rem, RF, Bengkel",
                    fontSize = 9.5.sp,
                    lineHeight = 11.sp,
                    color = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "6 fitur",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = badgeTint,
                maxLines = 1
            )
            Text(
                text = "›",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = badgeTint
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CarSecuritySystemSheet(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = palette.isDark
    val hijackActive = state.hijackStage > 0
    val sheetBg = if (isDark) Color(0xFF0D1724) else Color(0xFFF8FAFC)
    val titleInk = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val subInk = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        contentColor = titleInk,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Keamanan & Sistem Mobil",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = titleInk
                )
                Text(
                    text = "Kontrol proteksi lanjutan tetap 1 ketukan dari kokpit utama.",
                    fontSize = 12.sp,
                    color = subInk
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            CarSheetToggleRow(
                iconRes = R.drawable.ic_car_shield,
                title = if (hijackActive) "Anti-Hijack (TAHAP ${state.hijackStage}!)" else "Anti-Hijack",
                subtitle = when {
                    hijackActive -> "Peringatan pembajakan aktif — ketuk untuk reset"
                    state.antiBegalOn -> "Aktif melindungi kendaraan saat mesin hidup"
                    else -> "Nonaktif (kurang disarankan)"
                },
                isActive = state.antiBegalOn || hijackActive,
                accent = if (hijackActive || !state.antiBegalOn) palette.neonRed else palette.neonCyan,
                isDark = isDark,
                onClick = callbacks.onToggleAntiBegal
            )
            CarSheetToggleRow(
                iconRes = if (state.ignTamperActive) R.drawable.ic_car_lock else R.drawable.ic_car_shield,
                title = when {
                    state.ignTamperActive -> "Kontak Paksa Terdeteksi!"
                    state.lockModeAman -> "Mode Aman"
                    else -> "Mode Siaga"
                },
                subtitle = when {
                    state.ignTamperActive -> "Indikasi jumper IG1 — alarm & immobilizer aktif"
                    state.lockModeAman -> "Alarm & True Immobilizer siaga penuh"
                    else -> "Kendaraan dalam mode siaga (terbuka)"
                },
                isActive = state.ignTamperActive || state.lockModeAman,
                pillLabel = if (state.lockModeAman) "AMAN" else "SIAGA",
                accent = if (state.ignTamperActive) palette.neonRed else palette.neonGreen,
                isDark = isDark,
                onClick = callbacks.onToggleModeAman
            )
            CarSheetToggleRow(
                iconRes = R.drawable.ic_car_brake_alarm,
                title = "Deteksi Rem",
                subtitle = if (state.alarmBrakeOn) "Aktif memantau injakan rem saat terkunci" else "Nonaktif",
                isActive = state.alarmBrakeOn,
                accent = palette.neonAmber,
                isDark = isDark,
                onClick = callbacks.onToggleAlarmBrake
            )
            CarSheetToggleRow(
                iconRes = R.drawable.ic_act_silent,
                title = "Mode Senyap",
                subtitle = if (state.silenceModeOn) "Tanpa bunyi konfirmasi buzzer/sirine" else "Bunyi konfirmasi normal",
                isActive = state.silenceModeOn,
                accent = palette.neonCyan,
                isDark = isDark,
                onClick = callbacks.onToggleSilence
            )
            CarSheetToggleRow(
                iconRes = R.drawable.ic_util_rf,
                title = "Remote Fisik 433 MHz",
                subtitle = if (state.remoteRfOn) "Diizinkan mengontrol mobil" else "Diblokir sementara",
                isActive = state.remoteRfOn,
                accent = palette.neonAmber,
                isDark = isDark,
                onClick = callbacks.onToggleRemoteRf
            )
            CarSheetToggleRow(
                iconRes = R.drawable.ic_util_workshop,
                title = "Mode Bengkel",
                subtitle = if (state.valetModeOn) "Aktif — alarm dinonaktifkan saat servis/cuci" else "Nonaktif",
                isActive = state.valetModeOn,
                accent = palette.neonGold,
                isDark = isDark,
                onClick = callbacks.onToggleValetMode
            )
        }
    }
}

@Composable
private fun CarSheetToggleRow(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    isActive: Boolean,
    accent: Color,
    isDark: Boolean,
    pillLabel: String? = null,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val rowShape = RoundedCornerShape(16.dp)
    val bg = when {
        isActive -> accent.copy(alpha = if (isDark) 0.14f else 0.10f)
        isDark -> Color(0xFF142233)
        else -> Color(0xFFFFFFFF)
    }
    val border = when {
        isActive -> accent.copy(alpha = 0.72f)
        isDark -> Color(0xFF23384E)
        else -> Color(0xFFE2E8F0)
    }
    val titleInk = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val subInk = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(rowShape)
            .background(bg)
            .border(width = if (isActive) 1.3.dp else 1.dp, color = border, shape = rowShape)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = if (isDark) 0.18f else 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = title,
                tint = if (isActive) accent else titleInk.copy(alpha = 0.78f),
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontFamily = ChakraPetchFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = titleInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = subInk,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(2.dp))
        val textLabel = pillLabel ?: if (isActive) "ON" else "OFF"
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(
                    when {
                        isActive -> accent
                        isDark -> Color(0xFF223244)
                        else -> Color(0xFFE2E8F0)
                    }
                )
                .padding(horizontal = 10.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = textLabel,
                fontFamily = ChakraPetchFamily,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isActive) {
                    if (isDark) Color(0xFF07111A) else Color(0xFFFFFFFF)
                } else {
                    if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
                },
                maxLines = 1
            )
        }
    }
}
