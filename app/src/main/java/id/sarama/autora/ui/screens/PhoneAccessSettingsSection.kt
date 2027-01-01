package id.sarama.autora.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.sarama.autora.network.PhoneAccessStatus

@Composable
internal fun PhoneAccessSettingsSection(
    isCar: Boolean,
    isModuleConnected: Boolean,
    isModeAman: Boolean,
    isKontakOrEngineOn: Boolean,
    phoneAccess: PhoneAccessStatus?,
    localPhoneSlot: Int,
    accentTint: Color,
    warningTint: Color,
    onReplacePrimary: () -> Unit,
    onAddBackup: () -> Unit,
    onCancelWindow: () -> Unit,
    onRevokeBackup: () -> Unit,
    onReleaseLock: () -> Unit
) {
    val vehicleLower = if (isCar) "mobil" else "motor"
    val supports = phoneAccess?.supportsPhoneLock == true
    val locked = phoneAccess?.phoneLock == true
    val pairMode = phoneAccess?.phonePairMode ?: 0
    val pairRem = phoneAccess?.phonePairRemSec ?: 0
    val hasBackup = phoneAccess?.hasBackup == true
    val pairedCount = phoneAccess?.pairedCount ?: 0
    val isBackupPhone = localPhoneSlot == 2
    val canManage = isModuleConnected && supports && !isBackupPhone
    val canOpenWindow = canManage && !isModeAman && !isKontakOrEngineOn

    val valueLabel = when {
        !isModuleConnected -> "Belum terhubung"
        !supports -> "Perbarui perangkat lunak"
        pairMode == 1 && pairRem > 0 -> "Ganti Ponsel Utama ($pairRem dtk)"
        pairMode == 2 && pairRem > 0 -> "Tambah Cadangan ($pairRem dtk)"
        locked -> "Aktif ($pairedCount/2 ponsel)"
        else -> "Siap aktif otomatis"
    }

    val description = buildString {
        when {
            !supports -> append("Perbarui perangkat lunak $vehicleLower agar kendaraan terkunci ke ponsel terdaftar (anti-kloning Kode Perangkat).")
            isBackupPhone -> append("Ponsel ini terdaftar sebagai Ponsel Cadangan. Hanya Ponsel Utama yang dapat mengganti atau mencabut akses ponsel.")
            locked && localPhoneSlot == 1 -> append("Ponsel ini: Utama. Kode Perangkat saja tidak bisa dipakai ponsel lain di Bluetooth maupun Wi-Fi.")
            locked -> append("Kunci Ponsel aktif ($pairedCount/2 ponsel terdaftar). Kode Perangkat saja ditolak oleh perangkat.")
            else -> append("Perangkat akan otomatis mengunci ke ponsel ini sebagai Ponsel Utama saat terhubung.")
        }
        if (locked && !isBackupPhone) {
            append("\n\nJika Ponsel Utama hilang: buka $vehicleLower memakai PIN Darurat untuk membuka jendela ganti ponsel selama 3 menit.")
        }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    SettingsSheetRow(
        title = "Kunci Ponsel (Anti-Kloning)",
        value = valueLabel,
        icon = Icons.Filled.Lock,
        iconTint = if (isModuleConnected && locked) accentTint else warningTint,
        testTag = "phone_lock_row",
        description = description,
        lockedNote = when {
            !isModuleConnected -> vehicleLockedNote(isCar, connected = false)
            !supports -> "Perbarui perangkat lunak terlebih dahulu untuk mengaktifkan fitur ini."
            isBackupPhone -> "Gunakan Ponsel Utama untuk mengatur daftar ponsel."
            isModeAman -> "Pindahkan ke Mode Normal terlebih dahulu untuk membuka jendela ganti ponsel."
            isKontakOrEngineOn -> "Matikan kontak dan mesin $vehicleLower terlebih dahulu."
            else -> null
        }
    ) { close ->
        if (pairMode != 0 && pairRem > 0 && canManage) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentTint.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (pairMode == 1) {
                            "Menunggu Ponsel Utama baru ($pairRem dtk)"
                        } else {
                            "Menunggu Ponsel Cadangan baru ($pairRem dtk)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Buka aplikasi Autora di ponsel baru dan hubungkan dengan Kode Perangkat sekarang.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            OutlinedButton(
                onClick = { close(onCancelWindow) },
                enabled = canManage,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_phone_pair_cancel")
            ) {
                Text("Batalkan Jendela Ganti Ponsel")
            }
        } else {
            FilledTonalButton(
                onClick = { close(onReplacePrimary) },
                enabled = canOpenWindow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_phone_replace_primary")
            ) {
                Text("Ganti Ponsel Utama (60 dtk)")
            }
            if (locked && !hasBackup) {
                FilledTonalButton(
                    onClick = { close(onAddBackup) },
                    enabled = canOpenWindow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_phone_add_backup")
                ) {
                    Text("Tambah Ponsel Cadangan (60 dtk)")
                }
            }
            if (hasBackup) {
                OutlinedButton(
                    onClick = { close(onRevokeBackup) },
                    enabled = canManage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_phone_revoke_backup")
                ) {
                    Text("Cabut Ponsel Cadangan")
                }
            }
            if (locked) {
                OutlinedButton(
                    onClick = { close(onReleaseLock) },
                    enabled = canOpenWindow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_phone_release_lock")
                ) {
                    Text("Lepas Kunci Ponsel (Jual/Serah Terima)")
                }
            }
        }
    }
}
