package id.sarama.autora.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FirstRunSecuritySetupDialog(
    initialSafeHoldEnabled: Boolean,
    initialAlarmNotifEnabled: Boolean,
    onSaveSetup: (
        serial: String,
        pin: String,
        pinConfirm: String,
        requirePinOnLaunch: Boolean,
        safeHoldEnabled: Boolean,
        alarmNotifEnabled: Boolean
    ) -> String?,
    onSkip: () -> Unit,
    onCompleted: (alarmNotifEnabled: Boolean) -> Unit,
    onOpenWifiProvisioning: (() -> Unit)? = null
) {
    var currentStep by remember { mutableIntStateOf(0) }
    var serialInput by remember { mutableStateOf("") }
    var showSerial by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    var pinConfirmInput by remember { mutableStateOf("") }
    var showPinConfirm by remember { mutableStateOf(false) }
    var requirePinOnLaunch by remember { mutableStateOf(true) }
    var safeHoldEnabled by remember(initialSafeHoldEnabled) { mutableStateOf(initialSafeHoldEnabled) }
    var alarmNotifEnabled by remember(initialAlarmNotifEnabled) { mutableStateOf(initialAlarmNotifEnabled) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val stepTitles = listOf("1. Kode", "2. PIN", "3. Proteksi")

    fun validateStep(step: Int): String? {
        return when (step) {
            0 -> {
                val cleanSerial = serialInput.trim()
                if (cleanSerial.isNotEmpty() && cleanSerial.length < 6) {
                    "Kode Perangkat minimal 6 karakter (atau kosongkan jika ingin diatur nanti)."
                } else null
            }
            1 -> {
                when {
                    pinInput.isNotEmpty() && pinInput.length != 4 -> "PIN aplikasi harus tepat 4 digit angka."
                    pinInput.isNotEmpty() && pinInput != pinConfirmInput -> "Konfirmasi PIN tidak cocok."
                    else -> null
                }
            }
            else -> null
        }
    }

    Dialog(
        onDismissRequest = onSkip,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 520.dp)
                .heightIn(max = 680.dp)
                .testTag("dialog_first_run_security")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = "Setelan Keamanan Awal",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pengamanan Awal Aplikasi",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Langkah ${currentStep + 1} dari 3 • Siapkan kunci & proteksi kokpit.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(
                        progress = { (currentStep + 1) / 3f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        stepTitles.forEachIndexed { idx, label ->
                            val selected = currentStep == idx
                            val chipBg by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                label = "wizard_step_bg_$idx"
                            )
                            Surface(
                                color = chipBg,
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (idx > currentStep) {
                                            for (stepToCheck in currentStep until idx) {
                                                val err = validateStep(stepToCheck)
                                                if (err != null) {
                                                    currentStep = stepToCheck
                                                    errorMessage = err
                                                    return@clickable
                                                }
                                            }
                                        }
                                        errorMessage = null
                                        currentStep = idx
                                    }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedContent(
                        targetState = currentStep,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "wizard_step_content"
                    ) { step ->
                        when (step) {
                            0 -> {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Key,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Kode Perangkat Kendaraan",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = "Tanpa Kode Perangkat yang sesuai, aplikasi tidak dapat mengirim perintah ke kendaraan. Untuk unit baru, kosongkan dulu lalu ketuk \"Simpan & Pasangkan Perangkat\" agar kode terbaca otomatis.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedTextField(
                                            value = serialInput,
                                            onValueChange = {
                                                serialInput = it.filter { ch -> ch.isLetterOrDigit() }.uppercase().take(20)
                                                errorMessage = null
                                            },
                                            label = { Text("Kode Perangkat (min. 6 karakter)") },
                                            placeholder = { Text("Sesuai kartu atau stiker perangkat") },
                                            supportingText = {
                                                val len = serialInput.trim().length
                                                Text(
                                                    when {
                                                        len == 0 -> "Opsional sekarang, bisa diisi nanti di menu Setelan"
                                                        len < 6 -> "Kurang ${6 - len} karakter ($len/6)"
                                                        else -> "Valid ($len karakter siap digunakan)"
                                                    }
                                                )
                                            },
                                            trailingIcon = {
                                                IconButton(
                                                    onClick = { showSerial = !showSerial },
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("btn_first_run_toggle_serial")
                                                ) {
                                                    Icon(
                                                        imageVector = if (showSerial) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                        contentDescription = if (showSerial) "Sembunyikan Kode Perangkat" else "Tampilkan Kode Perangkat"
                                                    )
                                                }
                                            },
                                            visualTransformation = if (showSerial) VisualTransformation.None else PasswordVisualTransformation(),
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Text,
                                                capitalization = KeyboardCapitalization.Characters
                                            ),
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("input_first_run_serial")
                                        )
                                    }
                                }
                            }

                            1 -> {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Lock,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "PIN Aplikasi (4 Digit)",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                repeat(4) { idx ->
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (idx < pinInput.length) {
                                                                    MaterialTheme.colorScheme.primary
                                                                } else {
                                                                    MaterialTheme.colorScheme.outlineVariant
                                                                }
                                                            )
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "Mengunci aplikasi saat dibuka agar orang lain yang memegang HP tidak dapat menyalakan kendaraan.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedTextField(
                                            value = pinInput,
                                            onValueChange = {
                                                pinInput = it.filter { ch -> ch.isDigit() }.take(4)
                                                errorMessage = null
                                            },
                                            label = { Text("Buat PIN 4 digit (opsional)") },
                                            trailingIcon = {
                                                IconButton(
                                                    onClick = { showPin = !showPin },
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("btn_first_run_toggle_pin")
                                                ) {
                                                    Icon(
                                                        imageVector = if (showPin) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                        contentDescription = if (showPin) "Sembunyikan PIN" else "Tampilkan PIN"
                                                    )
                                                }
                                            },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                            visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("input_first_run_pin")
                                        )
                                        if (pinInput.isNotEmpty()) {
                                            OutlinedTextField(
                                                value = pinConfirmInput,
                                                onValueChange = {
                                                    pinConfirmInput = it.filter { ch -> ch.isDigit() }.take(4)
                                                    errorMessage = null
                                                },
                                                label = { Text("Ulangi PIN 4 digit") },
                                                trailingIcon = {
                                                    IconButton(
                                                        onClick = { showPinConfirm = !showPinConfirm },
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .testTag("btn_first_run_toggle_pin_confirm")
                                                    ) {
                                                        Icon(
                                                            imageVector = if (showPinConfirm) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                            contentDescription = if (showPinConfirm) "Sembunyikan konfirmasi PIN" else "Tampilkan konfirmasi PIN"
                                                        )
                                                    }
                                                },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                                visualTransformation = if (showPinConfirm) VisualTransformation.None else PasswordVisualTransformation(),
                                                singleLine = true,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("input_first_run_pin_confirm")
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Kunci saat aplikasi dibuka",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Switch(
                                                    checked = requirePinOnLaunch,
                                                    onCheckedChange = { requirePinOnLaunch = it },
                                                    modifier = Modifier.testTag("switch_first_run_require_pin")
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            else -> {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = "Proteksi Bawaan",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.TouchApp,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Pengaman Tahan Tombol",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                    Text(
                                                        text = "Tahan 1 detik untuk mematikan Kontak agar tidak tertekan tidak sengaja",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Switch(
                                                    checked = safeHoldEnabled,
                                                    onCheckedChange = { safeHoldEnabled = it },
                                                    modifier = Modifier.testTag("switch_first_run_safe_hold")
                                                )
                                            }
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.NotificationsActive,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Notifikasi Peringatan Mode Aman",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                    Text(
                                                        text = "Kirim notifikasi saat kunci kontak dipaksa ON di Mode Aman",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Switch(
                                                    checked = alarmNotifEnabled,
                                                    onCheckedChange = { alarmNotifEnabled = it },
                                                    modifier = Modifier.testTag("switch_first_run_alarm_notif")
                                                )
                                            }
                                        }
                                    }

                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        ReadinessSummaryChip(
                                            label = if (serialInput.trim().length >= 6) "Kode Siap" else "Kode Nanti",
                                            active = serialInput.trim().length >= 6
                                        )
                                        ReadinessSummaryChip(
                                            label = if (pinInput.length == 4) "PIN Aktif" else "Tanpa PIN",
                                            active = pinInput.length == 4
                                        )
                                        ReadinessSummaryChip(
                                            label = if (safeHoldEnabled) "Pengaman Tahan Tombol Aktif" else "Sentuh Cepat",
                                            active = safeHoldEnabled
                                        )
                                    }

                                    if (onOpenWifiProvisioning != null) {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "Unit baru atau ganti HP?",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "Setelah menyimpan setelan awal, Anda dapat langsung memasangkan perangkat kendaraan ke Hotspot HP Anda.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                FilledTonalButton(
                                                    onClick = {
                                                        val validationError = onSaveSetup(
                                                            serialInput,
                                                            pinInput,
                                                            pinConfirmInput,
                                                            requirePinOnLaunch,
                                                            safeHoldEnabled,
                                                            alarmNotifEnabled
                                                        )
                                                        if (validationError != null) {
                                                            errorMessage = validationError
                                                            when {
                                                                validationError.contains("Kode", ignoreCase = true) ||
                                                                    validationError.contains("Serial", ignoreCase = true) -> currentStep = 0
                                                                validationError.contains("PIN", ignoreCase = true) -> currentStep = 1
                                                            }
                                                        } else {
                                                            onCompleted(alarmNotifEnabled)
                                                            onOpenWifiProvisioning()
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(48.dp)
                                                        .testTag("btn_first_run_save_and_provision")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.WifiTethering,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text("Simpan & Pasangkan Perangkat")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentStep == 0) {
                        TextButton(
                            onClick = onSkip,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("btn_first_run_skip")
                        ) {
                            Text("Lewati Nanti")
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                errorMessage = null
                                currentStep = (currentStep - 1).coerceAtLeast(0)
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Kembali",
                                maxLines = 1,
                                softWrap = false,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (currentStep < 2) {
                        Button(
                            onClick = {
                                val err = validateStep(currentStep)
                                if (err != null) {
                                    errorMessage = err
                                } else {
                                    errorMessage = null
                                    currentStep += 1
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_first_run_next")
                        ) {
                            Text("Lanjut", maxLines = 1, softWrap = false)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        Button(
                            onClick = {
                                val validationError = onSaveSetup(
                                    serialInput,
                                    pinInput,
                                    pinConfirmInput,
                                    requirePinOnLaunch,
                                    safeHoldEnabled,
                                    alarmNotifEnabled
                                )
                                if (validationError != null) {
                                    errorMessage = validationError
                                    when {
                                        validationError.contains("Kode", ignoreCase = true) ||
                                            validationError.contains("Serial", ignoreCase = true) -> currentStep = 0
                                        validationError.contains("PIN", ignoreCase = true) -> currentStep = 1
                                    }
                                } else {
                                    onCompleted(alarmNotifEnabled)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_first_run_save")
                        ) {
                            Text(
                                text = "Simpan & Amankan",
                                maxLines = 1,
                                softWrap = false,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadinessSummaryChip(
    label: String,
    active: Boolean
) {
    Surface(
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (active) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
