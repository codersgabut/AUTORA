package id.sarama.autora.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import id.sarama.autora.network.LendingStatus
import id.sarama.autora.ui.components.SecureScreenEffect

internal val LENDING_HOUR_OPTIONS = listOf(6 to "6 jam", 24 to "1 hari", 72 to "3 hari")

internal val CUTOFF_OPTIONS = listOf(0 to "Nonaktif", 30 to "30 detik", 60 to "1 menit", 120 to "2 menit", 180 to "3 menit")

internal fun formatCutoffDuration(sec: Int): String = when (sec) {
    60 -> "1 menit"
    120 -> "2 menit"
    180 -> "3 menit"
    else -> "$sec detik"
}

/** Mesin dimatikan otomatis walau kendaraan masih melaju, dihitung sejak sirene anti-begal menyala. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CutoffSettingsSection(
    isCar: Boolean,
    isModuleConnected: Boolean,
    cutoffSec: Int,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle("Matikan Mesin Saat Dirampas")
        SectionBody(
            when {
                cutoffSec <= 0 && isCar -> "Nonaktif: mobil baru terkunci setelah berhenti dan rem tangan aktif."
                cutoffSec <= 0 -> "Nonaktif: motor baru terkunci setelah kontak dimatikan."
                isCar -> "Bila pintu dibuka lalu ponsel Anda hilang: 30 detik peringatan, sirene, lalu mesin mati ${formatCutoffDuration(cutoffSec)} kemudian walau mobil masih melaju."
                else -> "Bila ponsel Anda hilang: sirene menyala, lalu mesin mati ${formatCutoffDuration(cutoffSec)} kemudian walau motor masih melaju."
            }
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CUTOFF_OPTIONS.forEach { (sec, label) ->
                FilterChip(
                    selected = cutoffSec == sec,
                    enabled = isModuleConnected,
                    onClick = { if (cutoffSec != sec) onSelect(sec) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("cutoff_opt_$sec")
                )
            }
        }
        if (cutoffSec > 0) {
            Text(
                text = if (isCar) {
                    "Bila sirene berbunyi saat Anda sendiri yang menyetir, segera menepi. Hubungkan ponsel, atau tarik rem tangan, matikan mesin, dan masukkan PIN Darurat."
                } else {
                    "Ponsel mati, Bluetooth mati, atau aplikasi ditutup paksa juga memicu ini. Uji dulu di jalan sepi sebelum dipakai sehari-hari. Bila sirene berbunyi saat Anda berkendara, segera menepi. Hubungkan ponsel, atau matikan kontak dan masukkan PIN Darurat."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

internal fun formatRemainingMinutes(minutes: Int): String = when {
    minutes >= 1440 -> "${minutes / 1440} hari ${(minutes % 1440) / 60} jam"
    minutes >= 60 -> "${minutes / 60} jam ${minutes % 60} menit"
    else -> "$minutes menit"
}

/** Selama dipinjamkan, HP pemilik yang menjauh tidak dianggap perampasan. Kunci otomatis saat parkir tetap bekerja. */
@Composable
private fun LoanSection(
    isCar: Boolean,
    isModuleConnected: Boolean,
    lending: LendingStatus,
    loanMin: Int,
    iconTint: Color,
    onStartLoan: (Int) -> Unit,
    onEndLoan: () -> Unit
) {
    var hours by remember { mutableStateOf(6) }
    val vehicle = if (isCar) "Mobil" else "Motor"
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsIconBadge(
                icon = Icons.Filled.LockOpen,
                contentDescription = "Mode Peminjaman",
                tint = iconTint
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SectionTitle("Mode Peminjaman")
                SectionBody(
                    if (loanMin > 0) {
                        "Aktif, selesai dalam ${formatRemainingMinutes(loanMin)}. Anti-begal tidak bekerja sampai Anda mengakhirinya. $vehicle tetap terkunci sendiri saat parkir."
                    } else if (!isModuleConnected) {
                        "Hubungkan kendaraan untuk mengaktifkan Mode Peminjaman."
                    } else {
                        "Nyalakan sebelum orang lain membawa ${vehicle.lowercase()} Anda, supaya sirene tidak berbunyi dan mesin tidak mati di jalan. Tidak perlu bila peminjam memakai PIN Tamu."
                    }
                )
            }
        }
        if (loanMin > 0) {
            OutlinedButton(
                onClick = onEndLoan,
                enabled = isModuleConnected,
                modifier = Modifier.fillMaxWidth().testTag("loan_end")
            ) { Text("Sudah kembali") }
        } else {
            LendingHoursRow(
                selectedHours = hours,
                enabled = isModuleConnected,
                onSelect = { hours = it },
                tagPrefix = "loan_hours"
            )
            FilledTonalButton(
                onClick = { onStartLoan(hours) },
                enabled = isModuleConnected,
                modifier = Modifier.fillMaxWidth().testTag("loan_start")
            ) { Text("Pinjamkan") }
        }
        if (isModuleConnected && lending.guestPinMin <= 0 && lending.rollCount <= 0) {
            Text(
                text = "Peminjam butuh " + (if (lending.basicRemoteEqual) "remote yang sudah terdaftar" else "remote terenkripsi") +
                    " atau PIN Tamu (buat di bawah) untuk membuka kunci setelah parkir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Peminjaman & PIN Tamu. Tampil nonaktif bila modul belum terhubung agar fitur mudah ditemukan. */
@Composable
internal fun LendingSettingsSection(
    isCar: Boolean,
    isModuleConnected: Boolean,
    lending: LendingStatus,
    iconTint: Color,
    onStartLoan: (Int) -> Unit,
    onEndLoan: () -> Unit,
    onConfigureGuestPin: () -> Unit,
    onRevokeGuestPin: () -> Unit
) {
    lending.loanMin?.let { loanMin ->
        LoanSection(isCar, isModuleConnected, lending, loanMin, iconTint, onStartLoan, onEndLoan)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsIconBadge(
                icon = Icons.Filled.Key,
                contentDescription = "PIN Tamu",
                tint = iconTint
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SectionTitle("PIN Tamu")
                SectionBody(
                    when {
                        lending.guestPinMin > 0 ->
                            "Aktif, hangus dalam ${formatRemainingMinutes(lending.guestPinMin)}. Cara pakainya sama dengan PIN Darurat."
                        !isModuleConnected ->
                            "Hubungkan kendaraan untuk membuat PIN Tamu sementara."
                        else ->
                            "Untuk meminjamkan kendaraan tanpa memberi tahu PIN Anda. PIN hangus sendiri setelah 6 jam, 1 hari, atau 3 hari."
                    }
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = onConfigureGuestPin,
                enabled = isModuleConnected,
                modifier = Modifier.weight(1f).testTag("guest_pin_configure")
            ) { Text(if (lending.guestPinMin > 0) "Ganti PIN Tamu" else "Buat PIN Tamu") }
            if (lending.guestPinMin > 0) {
                OutlinedButton(
                    onClick = onRevokeGuestPin,
                    enabled = isModuleConnected,
                    modifier = Modifier.weight(1f).testTag("guest_pin_revoke")
                ) { Text("Cabut") }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun SectionBody(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
internal fun LendingHoursRow(
    selectedHours: Int,
    onSelect: (Int) -> Unit,
    enabled: Boolean = true,
    tagPrefix: String = "lending_hours"
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LENDING_HOUR_OPTIONS.forEach { (hours, label) ->
            FilterChip(
                selected = selectedHours == hours,
                enabled = enabled,
                onClick = { onSelect(hours) },
                label = { Text(label) },
                modifier = Modifier.testTag("${tagPrefix}_$hours")
            )
        }
    }
}

@Composable
internal fun GuestPinDialog(
    isModuleConnected: Boolean,
    onConfirm: (pin: String, hours: Int) -> Unit,
    onDismiss: () -> Unit
) {
    SecureScreenEffect(enabled = true)
    var pin by remember { mutableStateOf("") }
    var hours by remember { mutableStateOf(24) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat PIN Tamu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionBody("Pilih 4 angka dari 1 sampai 5, berbeda dari PIN Darurat Anda.")
                OutlinedTextField(
                    value = pin,
                    onValueChange = { input -> pin = input.filter { it in '1'..'5' }.take(4) },
                    label = { Text("PIN Tamu") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("guest_pin_field")
                )
                LendingHoursRow(selectedHours = hours, onSelect = { hours = it })
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(pin, hours) },
                enabled = isModuleConnected && pin.length == 4,
                modifier = Modifier.testTag("guest_pin_save")
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
