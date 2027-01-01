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
        iconRes = R.drawable.ic_security_system,
        hint = if (actions.supportsManualPowerSave) "Getar, Senyap, Hemat Daya, Bengkel" else "Getar, Senyap, Bengkel",
        featureCount = if (actions.supportsManualPowerSave) 4 else 3,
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
    val isOnline = actions.isOnline
    val powerSaveAllowed = isOnline && !actions.ignitionOn && !actions.engineStarted
    SecuritySystemSheet(
        title = "Keamanan & Sistem Motor",
        subtitle = "Kontrol harian. Anti-Begal dan Remote Fisik diatur di Setelan.",
        isDark = isDark,
        offlineNotice = if (!isOnline) {
            "Motor belum terhubung. Hubungkan kendaraan terlebih dahulu untuk mengubah kontrol ini."
        } else null,
        onDismiss = onDismiss
    ) {
        if (actions.rollingBatteryLow) {
            SecurityToggleRow(
                iconRes = R.drawable.ic_util_rf,
                title = "Baterai Remote Lemah",
                subtitle = "Segera ganti baterai remote terenkripsi sebelum habis",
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
            enabled = isOnline,
            pillLabel = if (!isOnline) "Offline" else null,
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
            enabled = isOnline,
            pillLabel = if (!isOnline) "Offline" else null,
            accent = palette.neonCyan,
            isDark = isDark,
            onClick = actions.onToggleSilence
        )
        if (actions.supportsManualPowerSave) {
            SecurityToggleRow(
                iconRes = R.drawable.ic_act_batt_saver,
                title = "Hemat Daya",
                subtitle = when {
                    !isOnline -> "Hubungkan motor terlebih dahulu"
                    powerSaveAllowed -> "Masuk mode hemat aki untuk parkir lama"
                    else -> "Matikan kontak & mesin terlebih dahulu"
                },
                isActive = false,
                enabled = powerSaveAllowed,
                actionLabel = if (!isOnline) "Offline" else "Aktifkan",
                accent = palette.neonAmber,
                isDark = isDark,
                onClick = {
                    onDismiss()
                    actions.onRequestPowerSave()
                }
            )
        }
        SecurityToggleRow(
            iconRes = R.drawable.ic_util_workshop,
            title = "Mode Bengkel",
            subtitle = if (actions.valetOn) "Aktif — alarm dinonaktifkan saat servis" else "Nonaktif",
            isActive = actions.valetOn,
            enabled = isOnline,
            pillLabel = if (!isOnline) "Offline" else null,
            accent = palette.neonGold,
            isDark = isDark,
            onClick = actions.onToggleValetMode
        )
    }
}
