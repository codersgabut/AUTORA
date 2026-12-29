package id.sarama.autora.feature.motor

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import id.sarama.autora.core.designsystem.R
import id.sarama.autora.ui.components.SecurityPill
import id.sarama.autora.ui.components.SecuritySystemBar
import id.sarama.autora.ui.components.SecuritySystemSheet
import id.sarama.autora.ui.components.SecurityToggleRow

/** Bar "Keamanan & Sistem" Motor: satu pintu ke sakelar tambahan supaya kokpit utama tetap ringkas. */
@Composable
internal fun MotorSecuritySystemBar(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette,
    accent: Color = palette.neonCyan,
    onClick: () -> Unit
) {
    SecuritySystemBar(
        isDark = palette.isDark,
        isGlassMode = palette.isGlassMode,
        accent = if (actions.valetOn) palette.neonGold else accent,
        iconRes = R.drawable.ic_act_shock,
        hint = "Getar, Senyap, Hemat Daya, Remote, Bengkel",
        featureCount = 5,
        pills = buildList {
            if (actions.valetOn) add(SecurityPill("BENGKEL", palette.neonGold))
            if (actions.rollingBatteryLow) add(SecurityPill("BATERAI REMOTE", palette.neonAmber))
            if (!actions.vibOn) add(SecurityPill("GETAR OFF", palette.neonAmber))
            if (!actions.remoteRfOn) add(SecurityPill("REMOTE OFF", palette.neonAmber))
            if (actions.silentOn) add(SecurityPill("SENYAP", accent))
        },
        onClick = onClick
    )
}

@Composable
internal fun MotorSecuritySystemSheet(
    actions: MotorCockpitBindings,
    palette: MotorCockpitPalette,
    onDismiss: () -> Unit
) {
    val isDark = palette.isDark
    val powerSaveAllowed = !actions.ignitionOn && !actions.engineStarted
    SecuritySystemSheet(
        title = "Keamanan & Sistem Motor",
        subtitle = "Kontrol tambahan agar kokpit utama tetap ringkas. Anti-Begal diatur di Setelan → Keamanan.",
        isDark = isDark,
        onDismiss = onDismiss
    ) {
        if (actions.rollingBatteryLow) {
            SecurityToggleRow(
                iconRes = R.drawable.ic_util_rf,
                title = "Baterai Remote Lemah",
                subtitle = "Segera ganti baterai remote rolling code sebelum habis",
                isActive = true,
                pillLabel = "GANTI",
                accent = palette.neonAmber,
                isDark = isDark,
                onClick = null
            )
        }
        SecurityToggleRow(
            iconRes = R.drawable.ic_act_shock,
            title = "Sensor Getar",
            subtitle = if (actions.vibOn) "Aktif memantau guncangan saat Mode Aman" else "Nonaktif sementara",
            isActive = actions.vibOn,
            accent = palette.neonRed,
            isDark = isDark,
            onClick = actions.onToggleVibrationSensor
        )
        SecurityToggleRow(
            iconRes = R.drawable.ic_act_silent,
            title = "Mode Senyap",
            subtitle = if (actions.silentOn) {
                "Bunyi bip konfirmasi dimatikan; sein & sirene darurat tetap aktif"
            } else {
                "Bunyi bip konfirmasi aktif normal"
            },
            isActive = actions.silentOn,
            accent = palette.neonCyan,
            isDark = isDark,
            onClick = actions.onToggleSilence
        )
        SecurityToggleRow(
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
        SecurityToggleRow(
            iconRes = R.drawable.ic_util_rf,
            title = "Remote Fisik",
            subtitle = if (actions.remoteRfOn) "Diizinkan mengontrol motor" else "Diblokir sementara",
            isActive = actions.remoteRfOn,
            accent = palette.neonAmber,
            isDark = isDark,
            onClick = actions.onToggleRemoteRf
        )
        SecurityToggleRow(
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
