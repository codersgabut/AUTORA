package id.sarama.autora.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import id.sarama.autora.data.GarageBackupCodec
import id.sarama.autora.data.GarageBackupDecodeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun GarageBackupSettingsCard(
    accentTint: Color,
    onRequestExportAuthorized: (() -> Unit) -> Unit,
    onExportGarageBackup: suspend (String) -> ByteArray,
    onRestoreGarageBackup: suspend (ByteArray, String) -> GarageBackupDecodeResult,
    onSuppressNextBackgroundLock: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showExportPasswordDialog by remember { mutableStateOf(false) }
    var pendingExportBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingRestoreBytes by remember { mutableStateOf<ByteArray?>(null) }
    var showRestorePasswordDialog by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val bytes = pendingExportBytes
        pendingExportBytes = null
        if (uri != null && bytes != null) {
            busy = true
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(bytes)
                            out.flush()
                        } ?: error("Output stream null")
                        true
                    }.getOrDefault(false)
                }
                busy = false
                Toast.makeText(
                    context,
                    if (ok) "Cadangan garasi terenkripsi (.autora) berhasil disimpan."
                    else "Gagal menyimpan berkas cadangan.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                val readResult = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            val out = java.io.ByteArrayOutputStream()
                            val chunk = ByteArray(8192)
                            var total = 0
                            while (true) {
                                val read = input.read(chunk)
                                if (read <= 0) break
                                total += read
                                if (total > GarageBackupCodec.MAX_BACKUP_BYTES) return@use null
                                out.write(chunk, 0, read)
                            }
                            out.toByteArray()
                        }
                    }.getOrNull()
                }
                busy = false
                if (readResult == null || !GarageBackupCodec.hasValidMagicHeader(readResult)) {
                    Toast.makeText(
                        context,
                        "Berkas bukan cadangan .autora yang valid atau ukurannya melebihi batas.",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    pendingRestoreBytes = readResult
                    showRestorePasswordDialog = true
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsSectionHeader("CADANGAN GARASI TERENKRIPSI")
        GroupedSettingsPanel {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsIconBadge(
                    icon = SettingsIcons.garageBackup,
                    contentDescription = "Cadangkan & Pulihkan Garasi",
                    tint = accentTint
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Cadangkan & Pulihkan Garasi",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Simpan profil kendaraan, pengingat servis/STNK, dan tema ke berkas .autora terenkripsi sandi. Kunci Ponsel anti-kloning & PIN aplikasi tidak pernah disertakan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        onRequestExportAuthorized {
                            showExportPasswordDialog = true
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("btn_backup_garage_export")
                ) {
                    Text("Cadangkan", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        onSuppressNextBackgroundLock()
                        openBackupLauncher.launch(arrayOf("*/*"))
                    },
                    enabled = !busy,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("btn_backup_garage_restore")
                ) {
                    Text("Pulihkan", maxLines = 1)
                }
            }
        }
    }

    if (showExportPasswordDialog) {
        var password by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        var errorMsg by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { if (!busy) showExportPasswordDialog = false },
            title = { Text("Sandi Cadangan .autora") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Berkas dienkripsi AES-256-GCM. Simpan sandi ini karena tidak dapat dipulihkan jika lupa. Kunci Ponsel anti-kloning tetap aman di perangkat ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; errorMsg = null },
                        label = { Text("Sandi Cadangan (min. 6 karakter)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it; errorMsg = null },
                        label = { Text("Ulangi Sandi") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                    errorMsg?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !busy,
                    onClick = {
                        when {
                            password.length < GarageBackupCodec.MIN_PASSWORD_LENGTH ->
                                errorMsg = "Sandi minimal ${GarageBackupCodec.MIN_PASSWORD_LENGTH} karakter."
                            password != confirm ->
                                errorMsg = "Konfirmasi sandi tidak cocok."
                            else -> {
                                busy = true
                                scope.launch {
                                    val bytes = runCatching { onExportGarageBackup(password) }.getOrNull()
                                    busy = false
                                    if (bytes == null) {
                                        errorMsg = "Gagal membuat cadangan terenkripsi."
                                    } else {
                                        showExportPasswordDialog = false
                                        pendingExportBytes = bytes
                                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                        onSuppressNextBackgroundLock()
                                        createBackupLauncher.launch("autora_garasi_$stamp.autora")
                                    }
                                }
                            }
                        }
                    }
                ) {
                    Text(if (busy) "Mengenkripsi..." else "Simpan Berkas")
                }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { showExportPasswordDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showRestorePasswordDialog) {
        var password by remember { mutableStateOf("") }
        var errorMsg by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = {
                if (!busy) {
                    showRestorePasswordDialog = false
                    pendingRestoreBytes = null
                }
            },
            title = { Text("Pulihkan Cadangan Garasi") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Masukkan sandi berkas .autora untuk memulihkan profil kendaraan dan tampilan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; errorMsg = null },
                        label = { Text("Sandi Cadangan") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                    errorMsg?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !busy,
                    onClick = {
                        val raw = pendingRestoreBytes ?: return@Button
                        if (password.isEmpty()) {
                            errorMsg = "Masukkan sandi cadangan."
                            return@Button
                        }
                        busy = true
                        scope.launch {
                            val result = onRestoreGarageBackup(raw, password)
                            busy = false
                            when (result) {
                                is GarageBackupDecodeResult.Success -> {
                                    showRestorePasswordDialog = false
                                    pendingRestoreBytes = null
                                    Toast.makeText(
                                        context,
                                        "Berhasil memulihkan ${result.payload.vehicles.size} profil kendaraan.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                                GarageBackupDecodeResult.WrongPasswordOrCorrupted ->
                                    errorMsg = "Sandi salah atau berkas cadangan rusak."
                                GarageBackupDecodeResult.InvalidFormat ->
                                    errorMsg = "Format berkas cadangan tidak dikenali."
                            }
                        }
                    }
                ) {
                    Text(if (busy) "Memulihkan..." else "Pulihkan")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        showRestorePasswordDialog = false
                        pendingRestoreBytes = null
                    }
                ) {
                    Text("Batal")
                }
            }
        )
    }
}
