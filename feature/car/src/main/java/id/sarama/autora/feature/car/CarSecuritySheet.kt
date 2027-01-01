package id.sarama.autora.feature.car

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import id.sarama.autora.core.designsystem.R
import id.sarama.autora.ui.components.SecurityPill
import id.sarama.autora.ui.components.SecuritySystemBar
import id.sarama.autora.ui.components.SecuritySystemSheet
import id.sarama.autora.ui.components.SecurityToggleRow

/**
 * Bar "Keamanan & Sistem" Mobil. Peringatan penting (kontak paksa, pembegalan) selalu tampil paling depan.
 * Anti-Begal, Alarm Rem Parkir, dan Remote Fisik hanya bisa diubah di Setelan.
 */
@Composable
internal fun CarSecuritySystemBar(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    accent: Color,
    shape: Shape = RoundedCornerShape(14.dp),
    onClick: () -> Unit
) {
    val hijackActive = state.hijackStage > 0
    val isCritical = state.ignTamperActive || hijackActive
    SecuritySystemBar(
        isDark = palette.isDark,
        isGlassMode = palette.isGlassMode,
        accent = if (state.valetModeOn) palette.neonGold else accent,
        alertColor = palette.neonRed.takeIf { isCritical },
        iconRes = if (isCritical) R.drawable.ic_car_siren else R.drawable.ic_security_system,
        hint = "Getar, Senyap, Bengkel",
        featureCount = 3,
        pills = buildList {
            if (state.ignTamperActive) add(SecurityPill("KONTAK PAKSA!", palette.neonRed))
            if (hijackActive) add(SecurityPill("BEGAL TAHAP ${state.hijackStage}!", palette.neonRed))
            if (!state.antiBegalOn && !hijackActive) add(SecurityPill("ANTI-BEGAL OFF", palette.neonRed))
            if (state.valetModeOn) add(SecurityPill("BENGKEL", palette.neonGold))
            if (state.rollingBatteryLow) add(SecurityPill("BATERAI REMOTE", palette.neonAmber))
            if (!state.vibrationSensorOn) add(SecurityPill("GETAR OFF", palette.neonAmber))
            if (!state.remoteRfOn) add(SecurityPill("REMOTE OFF", palette.neonAmber))
            if (state.silenceModeOn) add(SecurityPill("SENYAP", accent))
        },
        shape = shape,
        onClick = onClick
    )
}

@Composable
internal fun CarSecuritySystemSheet(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks,
    onDismiss: () -> Unit
) {
    val isDark = palette.isDark
    val isOnline = state.isConnected || state.isWebSocketConnected
    SecuritySystemSheet(
        title = "Keamanan & Sistem Mobil",
        subtitle = "Kontrol harian. Anti-Begal, Alarm Rem Parkir, dan Remote Fisik diatur di Setelan.",
        isDark = isDark,
        offlineNotice = if (!isOnline) {
            "Mobil belum terhubung. Hubungkan kendaraan terlebih dahulu untuk mengubah kontrol ini."
        } else null,
        onDismiss = onDismiss
    ) {
        if (state.hijackStage > 0) {
            // Modul membatalkan sendiri begitu HP pemilik ada di dekat mobil; tidak perlu mematikan Anti-Begal
            SecurityToggleRow(
                iconRes = R.drawable.ic_car_shield,
                title = "Anti-Begal bekerja (tahap ${state.hijackStage})",
                subtitle = "Bawa ponsel ini ke dekat mobil. Peringatan berhenti sendiri setelah ponsel dikenali.",
                isActive = true,
                pillLabel = "TAHAP ${state.hijackStage}",
                accent = palette.neonRed,
                isDark = isDark,
                onClick = null
            )
        }
        if (state.ignTamperActive) {
            SecurityToggleRow(
                iconRes = R.drawable.ic_dial_contact,
                title = "Upaya Menyalakan Paksa Terdeteksi",
                subtitle = "Kontak dinyalakan paksa. Alarm dan pemutus mesin aktif.",
                isActive = true,
                pillLabel = "BAHAYA",
                accent = palette.neonRed,
                isDark = isDark,
                onClick = null
            )
        }
        if (state.rollingBatteryLow) {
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
            subtitle = if (state.vibrationSensorOn) "Aktif memantau guncangan saat Mode Aman" else "Nonaktif sementara",
            isActive = state.vibrationSensorOn,
            enabled = isOnline,
            pillLabel = if (!isOnline) "Offline" else null,
            accent = palette.neonRed,
            isDark = isDark,
            onClick = callbacks.onToggleVibration
        )
        SecurityToggleRow(
            iconRes = R.drawable.ic_act_silent,
            title = "Mode Senyap",
            subtitle = if (state.silenceModeOn) {
                "Bunyi bip konfirmasi dimatikan; sein & sirene darurat tetap aktif"
            } else {
                "Bunyi bip konfirmasi aktif normal"
            },
            isActive = state.silenceModeOn,
            enabled = isOnline,
            pillLabel = if (!isOnline) "Offline" else null,
            accent = palette.neonCyan,
            isDark = isDark,
            onClick = callbacks.onToggleSilence
        )
        SecurityToggleRow(
            iconRes = R.drawable.ic_util_workshop,
            title = "Mode Bengkel",
            subtitle = if (state.valetModeOn) "Aktif — alarm dinonaktifkan saat servis" else "Nonaktif",
            isActive = state.valetModeOn,
            enabled = isOnline,
            pillLabel = if (!isOnline) "Offline" else null,
            accent = palette.neonGold,
            isDark = isDark,
            onClick = callbacks.onToggleValetMode
        )
    }
}
