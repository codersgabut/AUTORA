package id.sarama.autora.feature.motor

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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
 * Opsi B OEM Drawer Trigger Bar for Motor Cockpits.
 * Replaces multi-row secondary toggles with a single spacious 48dp+ entry point
 * while surfacing contextual pills when a special mode (Bengkel / Senyap / RF OFF) is active.
 */
@Composable
internal fun MotorSecuritySystemBar(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette,
    accent: Color = palette.neonCyan,
    shape: RoundedCornerShape = RoundedCornerShape(14.dp),
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isDark = palette.isDark
    val bgAlpha = if (palette.isGlassMode) (if (isDark) 0.78f else 0.86f) else 1f
    val bgTop = (if (isDark) Color(0xFF0E1B2A) else Color(0xFFFFFFFF)).copy(alpha = bgAlpha)
    val bgBot = (if (isDark) Color(0xFF09131E) else Color(0xFFF3F7FB)).copy(alpha = bgAlpha)
    val hasAlert = actions.valetOn || !actions.remoteRfOn
    val borderColor = when {
        actions.valetOn -> palette.neonGold.copy(alpha = 0.78f)
        !actions.remoteRfOn -> palette.neonAmber.copy(alpha = 0.68f)
        actions.silentOn -> accent.copy(alpha = 0.55f)
        isDark -> Color(0xFF263B50)
        else -> Color(0xFFCBD5E1)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
            .border(width = if (hasAlert) 1.3.dp else 1.dp, color = borderColor, shape = shape)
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
                .background(accent.copy(alpha = if (isDark) 0.16f else 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_act_shock),
                contentDescription = "Keamanan & Sistem",
                tint = if (actions.valetOn) palette.neonGold else accent,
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
            val activePills = buildList {
                if (actions.valetOn) add("BENGKEL" to palette.neonGold)
                if (actions.silentOn) add("SENYAP" to accent)
                if (!actions.remoteRfOn) add("REMOTE OFF" to palette.neonAmber)
            }
            if (activePills.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    activePills.take(3).forEach { (label, tint) ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(tint.copy(alpha = if (isDark) 0.20f else 0.14f))
                                .border(0.8.dp, tint.copy(alpha = 0.60f), RoundedCornerShape(6.dp))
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
                    text = "Getar, Senyap, Hemat Daya, Remote, Bengkel",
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
                text = "5 fitur",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = "›",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MotorSecuritySystemSheet(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = palette.isDark
    val powerSaveAllowed = !actions.ignitionOn && !actions.engineStarted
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
                    text = "Keamanan & Sistem Motor",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = titleInk
                )
                Text(
                    text = "Kontrol keamanan dan sistem tambahan agar kokpit utama tetap ringkas.",
                    fontSize = 12.sp,
                    color = subInk
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            MotorSheetToggleRow(
                iconRes = R.drawable.ic_act_shock,
                title = "Sensor Getar",
                subtitle = if (actions.vibOn) "Aktif memantau guncangan saat Mode Aman" else "Nonaktif sementara",
                isActive = actions.vibOn,
                accent = palette.neonRed,
                isDark = isDark,
                onClick = actions.onToggleVibrationSensor
            )
            MotorSheetToggleRow(
                iconRes = R.drawable.ic_act_silent,
                title = "Mode Senyap",
                subtitle = if (actions.silentOn) "Tanpa bunyi konfirmasi sirene" else "Bunyi konfirmasi normal",
                isActive = actions.silentOn,
                accent = palette.neonCyan,
                isDark = isDark,
                onClick = actions.onToggleSilence
            )
            MotorSheetToggleRow(
                iconRes = R.drawable.ic_act_batt_saver,
                title = "Hemat Daya",
                subtitle = if (powerSaveAllowed) {
                    "Masuk mode hemat aki untuk parkir lama"
                } else {
                    "Matikan kontak & mesin terlebih dahulu"
                },
                isActive = false,
                enabled = powerSaveAllowed,
                actionLabel = "Aktifkan",
                accent = palette.neonAmber,
                isDark = isDark,
                onClick = {
                    onDismiss()
                    actions.onRequestPowerSave()
                }
            )
            MotorSheetToggleRow(
                iconRes = R.drawable.ic_util_rf,
                title = "Remote Fisik",
                subtitle = if (actions.remoteRfOn) "Diizinkan mengontrol motor" else "Diblokir sementara",
                isActive = actions.remoteRfOn,
                accent = palette.neonAmber,
                isDark = isDark,
                onClick = actions.onToggleRemoteRf
            )
            MotorSheetToggleRow(
                iconRes = R.drawable.ic_util_workshop,
                title = "Mode Bengkel",
                subtitle = if (actions.valetOn) "Aktif — alarm dinonaktifkan saat servis" else "Nonaktif",
                isActive = actions.valetOn,
                accent = palette.neonGold,
                isDark = isDark,
                onClick = actions.onToggleValetMode
            )
        }
    }
}

@Composable
private fun MotorSheetToggleRow(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    isActive: Boolean,
    accent: Color,
    isDark: Boolean,
    enabled: Boolean = true,
    actionLabel: String? = null,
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
            .alpha(if (enabled) 1f else 0.48f)
            .clip(rowShape)
            .background(bg)
            .border(width = if (isActive) 1.3.dp else 1.dp, color = border, shape = rowShape)
            .clickable(enabled = enabled) {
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
        val pillText = actionLabel ?: if (isActive) "Aktif" else "Nonaktif"
        val pillBg = when {
            actionLabel != null -> accent.copy(alpha = if (isDark) 0.22f else 0.14f)
            isActive -> accent
            isDark -> Color(0xFF223244)
            else -> Color(0xFFE2E8F0)
        }
        val pillInk = when {
            actionLabel != null -> accent
            isActive -> if (isDark) Color(0xFF07111A) else Color(0xFFFFFFFF)
            isDark -> Color(0xFFCBD5E1)
            else -> Color(0xFF475569)
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(pillBg)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = pillText,
                fontFamily = ChakraPetchFamily,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = pillInk,
                maxLines = 1
            )
        }
    }
}
