package com.sarama.autora.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.text.style.TextAlign
import com.sarama.autora.data.AppLockMethod
import com.sarama.autora.network.BiometricAuthHelper
import com.sarama.autora.network.NetworkValidator
import com.sarama.autora.ui.components.InfoKeyValueRow
import com.sarama.autora.ui.components.PatternGridIcon
import com.sarama.autora.ui.components.PatternLockPad
import com.sarama.autora.ui.components.PatternPadFeedback
import com.sarama.autora.ui.components.SaramaPageHeader
import com.sarama.autora.ui.components.SecureScreenEffect
import com.sarama.autora.viewmodel.WifiMotorUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasswordScreen(
    uiState: WifiMotorUiState,
    initialTab: AppLockMethod = AppLockMethod.PIN,
    onBack: () -> Unit,
    onSaveAppPin: (String, String, Boolean) -> Boolean,
    onSaveAppPattern: (String, Boolean) -> Boolean = { _, _ -> false },
    onVerifyOwnerPin: ((String, (Boolean) -> Unit) -> Unit)? = null,
    onVerifyOwnerPattern: ((String, (Boolean) -> Unit) -> Unit)? = null
) {
    SecureScreenEffect(enabled = true)
    val context = LocalContext.current
    val existingPin = uiState.settings.appPin
    val existingPattern = uiState.settings.appPattern
    val hasExistingPin = uiState.settings.hasAppPin
    val hasExistingPattern = uiState.settings.hasAppPattern
    val hasAnyCredential = uiState.settings.hasAnyAppLockCredential

    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }

    // PIN form state
    var pin1 by remember(existingPin) { mutableStateOf("") }
    var pin2 by remember(existingPin) { mutableStateOf("") }
    var showPin1 by remember { mutableStateOf(false) }
    var showPin2 by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf<String?>(null) }

    // Pattern form state (2-step: draw first -> confirm second)
    var firstPattern by remember(existingPattern) { mutableStateOf<String?>(null) }
    var confirmedPattern by remember(existingPattern) { mutableStateOf<String?>(null) }
    var patternStatusText by remember(existingPattern) { mutableStateOf<String?>(null) }
    var patternIsError by remember { mutableStateOf(false) }
    var patternFeedback by remember { mutableStateOf(PatternPadFeedback.NORMAL) }
    var patternResetNonce by remember { mutableIntStateOf(0) }

    var requireOnLaunch by remember(uiState.settings.requireAppPin, hasAnyCredential) {
        mutableStateOf(uiState.settings.requireAppPin || !hasAnyCredential)
    }
    var showDeleteConfirmDialog by remember { mutableStateOf<AppLockMethod?>(null) }
    var pendingVerifiedAction by remember { mutableStateOf<String?>(null) }

    fun resetPatternDraft() {
        firstPattern = null
        confirmedPattern = null
        patternStatusText = null
        patternIsError = false
        patternFeedback = PatternPadFeedback.NORMAL
        patternResetNonce++
    }

    fun commitPinUpdate() {
        val clean1 = pin1.trim()
        val clean2 = pin2.trim()
        val targetPin = if (hasExistingPin && clean1.isEmpty() && clean2.isEmpty()) existingPin else clean1
        if (onSaveAppPin(targetPin, targetPin, requireOnLaunch)) {
            pinError = null
            Toast.makeText(context, "PIN 4 digit tersimpan", Toast.LENGTH_SHORT).show()
            onBack()
        } else {
            pinError = "Gagal menyimpan PIN."
        }
    }

    fun commitPatternUpdate() {
        val targetPattern = confirmedPattern ?: if (hasExistingPattern) existingPattern else ""
        if (onSaveAppPattern(targetPattern, requireOnLaunch)) {
            patternIsError = false
            Toast.makeText(context, "Pola keamanan tersimpan", Toast.LENGTH_SHORT).show()
            onBack()
        } else {
            patternIsError = true
            patternStatusText = "Gagal menyimpan pola. Hubungkan minimal 4 titik."
        }
    }

    fun executePendingAction(actionType: String) {
        when (actionType) {
            "delete_pin" -> {
                pin1 = ""
                pin2 = ""
                onSaveAppPin("", "", false)
                Toast.makeText(context, "PIN aplikasi dihapus", Toast.LENGTH_SHORT).show()
            }
            "save_pin" -> commitPinUpdate()
            "delete_pattern" -> {
                resetPatternDraft()
                onSaveAppPattern("", false)
                Toast.makeText(context, "Pola aplikasi dihapus", Toast.LENGTH_SHORT).show()
            }
            "save_pattern" -> commitPatternUpdate()
        }
    }

    fun requestOwnerAuth(actionType: String, subtitle: String) {
        val hasPinOrPattern = uiState.settings.hasAppPin || uiState.settings.hasAppPattern
        val canUseDeviceBiometric = BiometricAuthHelper.isBiometricOrDeviceCredentialAvailable(context)
        val allowFingerprint = uiState.settings.fingerprintUnlockEnabled && canUseDeviceBiometric
        when {
            hasPinOrPattern && allowFingerprint -> {
                BiometricAuthHelper.authenticate(
                    context = context,
                    title = "Verifikasi Sidik Jari",
                    subtitle = subtitle,
                    negativeButtonText = "Pakai Kunci Lama",
                    onNegativeButton = { pendingVerifiedAction = actionType },
                    onSuccess = { executePendingAction(actionType) },
                    onError = { pendingVerifiedAction = actionType }
                )
            }
            hasPinOrPattern -> {
                pendingVerifiedAction = actionType
            }
            hasAnyCredential && canUseDeviceBiometric -> {
                BiometricAuthHelper.authenticateWithDeviceCredential(
                    context = context,
                    title = "Verifikasi Keamanan",
                    subtitle = subtitle,
                    onSuccess = { executePendingAction(actionType) },
                    onError = { msg ->
                        if (msg.isNotBlank()) {
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
            else -> {
                pendingVerifiedAction = actionType
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            GlassSubScreenTopBar(
                title = "Kunci Aplikasi",
                subtitle = "Atur PIN 4 digit atau Pola 3×3",
                backTestTag = "btn_back_password",
                isCarMode = uiState.isCarMode,
                isConnected = uiState.isModuleConnected,
                onBack = onBack
            )
        }
    ) { innerPadding ->
        val isDarkScreen = com.sarama.autora.ui.theme.isCockpitDarkTheme()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "lock_type_tabs") {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AppLockMethod.entries.forEachIndexed { idx, method ->
                            val selected = selectedTab == method
                            SegmentedButton(
                                selected = selected,
                                onClick = {
                                    selectedTab = method
                                    pinError = null
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = AppLockMethod.entries.size
                                ),
                                icon = {
                                    Icon(
                                        imageVector = if (method == AppLockMethod.PIN) Icons.Filled.Password else PatternGridIcon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("tab_lock_${method.name.lowercase()}")
                            ) {
                                Text(method.label, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                if (selectedTab == AppLockMethod.PIN) {
                    item(key = "pin_setup_card") {
                        val hasCustomBg = com.sarama.autora.ui.components.LocalHasCustomBackground.current
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = when {
                                hasCustomBg && isDarkScreen -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.76f)
                                hasCustomBg -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.84f)
                                isDarkScreen -> MaterialTheme.colorScheme.surfaceContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            tonalElevation = if (hasCustomBg) 0.dp else if (isDarkScreen) 1.dp else 0.dp,
                            shadowElevation = 0.dp,
                            border = androidx.compose.foundation.BorderStroke(
                                width = 1.dp,
                                color = when {
                                    hasCustomBg && isDarkScreen -> Color.White.copy(alpha = 0.16f)
                                    hasCustomBg -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    isDarkScreen -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)
                                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.52f)
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "PIN Keamanan 4 Digit",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = if (hasExistingPin) {
                                        "PIN 4 digit sudah tersimpan. Isi kolom di bawah jika ingin menggantinya."
                                    } else {
                                        "Buat PIN 4 digit untuk mengunci akses aplikasi."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (hasExistingPin) {
                                    InfoKeyValueRow(
                                        label = "Status PIN Saat Ini",
                                        value = "•••• (Aktif)"
                                    )
                                }
                                val isPin2Mismatch = pin2.length == 4 && pin1.isNotEmpty() && pin1 != pin2
                                val activePinError = pinError ?: if (isPin2Mismatch) "Konfirmasi PIN tidak cocok." else null
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        repeat(4) { idx ->
                                            val filled = idx < pin1.length
                                            val dotColor by animateColorAsState(
                                                targetValue = if (filled) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant
                                                },
                                                label = "pwd_dot_$idx"
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor)
                                            )
                                        }
                                    }
                                    if (pin1.length == 4 && pin1 == pin2) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "PIN cocok",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = pin1,
                                    onValueChange = {
                                        pin1 = it.filter { ch -> ch.isDigit() }.take(4)
                                        pinError = null
                                    },
                                    label = {
                                        Text(if (hasExistingPin) "PIN baru 4 digit (opsional)" else "Masukkan 4 digit angka")
                                    },
                                    isError = pinError != null && pin1.length != 4,
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { showPin1 = !showPin1 },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("btn_toggle_pin1_visibility")
                                        ) {
                                            Icon(
                                                imageVector = if (showPin1) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = if (showPin1) "Sembunyikan PIN" else "Tampilkan PIN"
                                            )
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    visualTransformation = if (showPin1) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("input_app_pin")
                                )
                                OutlinedTextField(
                                    value = pin2,
                                    onValueChange = {
                                        pin2 = it.filter { ch -> ch.isDigit() }.take(4)
                                        pinError = null
                                    },
                                    label = {
                                        Text(if (hasExistingPin) "Ulangi PIN baru 4 digit" else "Masukkan sekali lagi")
                                    },
                                    isError = isPin2Mismatch || (pinError != null && pin1 != pin2),
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { showPin2 = !showPin2 },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("btn_toggle_pin2_visibility")
                                        ) {
                                            Icon(
                                                imageVector = if (showPin2) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = if (showPin2) "Sembunyikan konfirmasi PIN" else "Tampilkan konfirmasi PIN"
                                            )
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    visualTransformation = if (showPin2) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("input_app_pin_confirm")
                                )
                                if (!activePinError.isNullOrBlank()) {
                                    Text(
                                        text = activePinError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.testTag("text_pin_error")
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Kunci saat aplikasi dibuka",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Switch(
                                        checked = requireOnLaunch,
                                        onCheckedChange = { requireOnLaunch = it },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("switch_pin_require_on_launch")
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val clean1 = pin1.trim()
                                            val clean2 = pin2.trim()
                                            when {
                                                !hasExistingPin && clean1.isEmpty() ->
                                                    pinError = "Masukkan PIN 4 digit terlebih dahulu."
                                                clean1.isNotEmpty() && clean1.length != 4 ->
                                                    pinError = "PIN harus tepat 4 digit angka."
                                                clean1 != clean2 ->
                                                    pinError = "Konfirmasi PIN tidak cocok."
                                                hasAnyCredential && (clean1.isNotEmpty() || (!requireOnLaunch && uiState.settings.requireAppPin)) -> {
                                                    requestOwnerAuth(
                                                        actionType = "save_pin",
                                                        subtitle = "Konfirmasi identitas pemilik sebelum mengubah setelan PIN."
                                                    )
                                                }
                                                else -> commitPinUpdate()
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_save_pin")
                                    ) {
                                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Simpan PIN")
                                    }
                                    if (hasExistingPin) {
                                        OutlinedButton(
                                            onClick = { showDeleteConfirmDialog = AppLockMethod.PIN },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_delete_pin")
                                        ) {
                                            Text("Hapus")
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item(key = "pattern_setup_card") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (isDarkScreen) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                            tonalElevation = if (isDarkScreen) 1.dp else 0.dp,
                            shadowElevation = 0.dp,
                            border = androidx.compose.foundation.BorderStroke(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkScreen) 0.34f else 0.52f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = PatternGridIcon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Pola Keamanan (3×3)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (hasExistingPattern) {
                                    val patternSummary = if (com.sarama.autora.data.LocalCryptoHelper.isHashedSecret(existingPattern)) {
                                        "Tersimpan (Terenkripsi)"
                                    } else {
                                        "Tersimpan (${existingPattern.split('-').count { it.isNotEmpty() }} titik)"
                                    }
                                    InfoKeyValueRow(
                                        label = "Status Pola Saat Ini",
                                        value = patternSummary
                                    )
                                }

                                val promptMessage = patternStatusText ?: when {
                                    confirmedPattern != null -> "Pola cocok! Ketuk Simpan Pola untuk mengaktifkan."
                                    firstPattern != null -> "Gambar ulang pola yang sama untuk konfirmasi."
                                    hasExistingPattern -> "Gambar pola baru (min. 4 titik) jika ingin mengganti."
                                    else -> "Hubungkan minimal 4 titik untuk membuat pola keamanan."
                                }
                                Text(
                                    text = promptMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when {
                                        patternIsError -> MaterialTheme.colorScheme.error
                                        confirmedPattern != null -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    fontWeight = if (confirmedPattern != null) FontWeight.SemiBold else FontWeight.Normal,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("text_pattern_setup_status")
                                )

                                PatternLockPad(
                                    onPatternCompleted = { drawn ->
                                        val count = drawn.split('-').count { it.isNotEmpty() }
                                        if (count < 4) {
                                            patternIsError = true
                                            patternStatusText = "Pola terlalu pendek, hubungkan minimal 4 titik."
                                            patternFeedback = PatternPadFeedback.ERROR
                                            patternResetNonce++
                                            return@PatternLockPad
                                        }
                                        val draft = firstPattern
                                        if (draft == null) {
                                            firstPattern = drawn
                                            confirmedPattern = null
                                            patternIsError = false
                                            patternStatusText = "Bagus! Sekarang gambar ulang pola yang sama."
                                            patternFeedback = PatternPadFeedback.NORMAL
                                            patternResetNonce++
                                        } else if (drawn == draft) {
                                            confirmedPattern = drawn
                                            patternIsError = false
                                            patternStatusText = "Pola cocok! Ketuk Simpan Pola di bawah."
                                            patternFeedback = PatternPadFeedback.SUCCESS
                                        } else {
                                            confirmedPattern = null
                                            patternIsError = true
                                            patternStatusText = "Pola tidak sama. Coba ulangi lagi."
                                            patternFeedback = PatternPadFeedback.ERROR
                                            patternResetNonce++
                                        }
                                    },
                                    feedbackState = patternFeedback,
                                    resetNonce = patternResetNonce,
                                    modifier = Modifier.size(248.dp),
                                    testTagName = "setup_pattern_pad"
                                )

                                if (firstPattern != null) {
                                    TextButton(
                                        onClick = { resetPatternDraft() },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("btn_reset_pattern_draft")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Gambar Ulang dari Awal")
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Kunci saat aplikasi dibuka",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Switch(
                                        checked = requireOnLaunch,
                                        onCheckedChange = { requireOnLaunch = it },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("switch_pattern_require_on_launch")
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            when {
                                                confirmedPattern == null && !hasExistingPattern -> {
                                                    patternIsError = true
                                                    patternStatusText = if (firstPattern == null) {
                                                        "Gambar pola minimal 4 titik terlebih dahulu."
                                                    } else {
                                                        "Gambar ulang pola untuk konfirmasi terlebih dahulu."
                                                    }
                                                }
                                                hasAnyCredential && (confirmedPattern != null || (!requireOnLaunch && uiState.settings.requireAppPin)) -> {
                                                    requestOwnerAuth(
                                                        actionType = "save_pattern",
                                                        subtitle = "Konfirmasi identitas pemilik sebelum menyimpan pola."
                                                    )
                                                }
                                                else -> commitPatternUpdate()
                                            }
                                        },
                                        enabled = confirmedPattern != null || hasExistingPattern,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_save_pattern")
                                    ) {
                                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Simpan Pola")
                                    }
                                    if (hasExistingPattern) {
                                        OutlinedButton(
                                            onClick = { showDeleteConfirmDialog = AppLockMethod.PATTERN },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_delete_pattern")
                                        ) {
                                            Text("Hapus")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    showDeleteConfirmDialog?.let { methodToDelete ->
        val label = if (methodToDelete == AppLockMethod.PIN) "PIN" else "Pola"
        val actionType = if (methodToDelete == AppLockMethod.PIN) "delete_pin" else "delete_pattern"
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = "Konfirmasi hapus $label",
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Hapus $label Aplikasi?") },
            text = {
                Text(
                    text = "Apakah Anda yakin ingin menghapus $label keamanan aplikasi?",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = null
                        requestOwnerAuth(
                            actionType = actionType,
                            subtitle = "Verifikasi pemilik untuk menghapus $label aplikasi."
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("btn_confirm_delete_pin")
                ) {
                    Text("Ya, Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = null }) {
                    Text("Batal")
                }
            }
        )
    }

    pendingVerifiedAction?.let { actionType ->
        val isDelete = actionType.startsWith("delete_")
        OwnerSecurityAuthGateDialog(
            featureName = if (isDelete) "Hapus Kunci Aplikasi" else "Ubah Kunci Aplikasi",
            actionButtonLabel = if (isDelete) "Verifikasi & Hapus" else "Verifikasi & Simpan",
            expectedPin = existingPin,
            expectedPattern = existingPattern,
            biometricLockEnabled = uiState.settings.fingerprintUnlockEnabled,
            preferredLockMethod = uiState.settings.effectivePrimaryLockMethod,
            failedAttempts = uiState.lockFailedAttempts,
            lockoutUntilElapsedMs = uiState.lockoutUntilElapsedMs,
            onVerifyPin = onVerifyOwnerPin,
            onVerifyPattern = onVerifyOwnerPattern,
            onVerified = {
                pendingVerifiedAction = null
                executePendingAction(actionType)
            },
            onOpenPinSettings = { pendingVerifiedAction = null },
            onDismiss = { pendingVerifiedAction = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SerialScreen(
    uiState: WifiMotorUiState,
    onBack: () -> Unit,
    onSaveSerial: (String) -> Boolean,
    onVerifyOwnerPin: ((String, (Boolean) -> Unit) -> Unit)? = null,
    onVerifyOwnerPattern: ((String, (Boolean) -> Unit) -> Unit)? = null
) {
    SecureScreenEffect(enabled = true)
    val context = LocalContext.current
    val effectiveActiveSerial = uiState.selectedMotor?.serialNumber?.takeIf { it.isNotBlank() }
        ?: uiState.settings.deviceSerial
    val hasSavedSerial = effectiveActiveSerial.trim().length >= 6
    val appPin = uiState.settings.appPin
    var serialInput by remember(effectiveActiveSerial) {
        mutableStateOf("")
    }
    var showSerial by remember { mutableStateOf(false) }
    var showSerialConfirmDialog by remember { mutableStateOf(false) }
    var showSerialAuthGate by remember { mutableStateOf(false) }
    val handshake = uiState.espHandshakeConfig

    fun commitSerialUpdate() {
        if (onSaveSerial(serialInput)) {
            onBack()
        }
    }

    fun requestSerialReplaceAuth() {
        val hasPinOrPattern = uiState.settings.hasAppPin || uiState.settings.hasAppPattern
        val canUseDeviceBiometric = BiometricAuthHelper.isBiometricOrDeviceCredentialAvailable(context)
        val allowFingerprint = uiState.settings.fingerprintUnlockEnabled && canUseDeviceBiometric
        when {
            hasPinOrPattern && allowFingerprint -> {
                BiometricAuthHelper.authenticate(
                    context = context,
                    title = "Verifikasi Ganti Kode Perangkat",
                    subtitle = "Konfirmasi sidik jari sebelum mengganti Kode Perangkat kendaraan.",
                    negativeButtonText = "Pakai Kunci Aplikasi",
                    onNegativeButton = { showSerialAuthGate = true },
                    onSuccess = { commitSerialUpdate() },
                    onError = { showSerialAuthGate = true }
                )
            }
            hasPinOrPattern -> showSerialAuthGate = true
            canUseDeviceBiometric -> {
                BiometricAuthHelper.authenticateWithDeviceCredential(
                    context = context,
                    title = "Verifikasi Ganti Kode Perangkat",
                    subtitle = "Konfirmasi kunci layar HP sebelum mengganti Kode Perangkat kendaraan.",
                    onSuccess = { commitSerialUpdate() },
                    onError = { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                )
            }
            else -> commitSerialUpdate()
        }
    }

    val isCar = uiState.isCarMode
    val vehicleLower = if (isCar) "mobil" else "motor"
    val isDarkSerial = com.sarama.autora.ui.theme.isCockpitDarkTheme()

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            GlassSubScreenTopBar(
                title = "Kode & Info Perangkat",
                subtitle = if (isCar) {
                    "Kunci akses perangkat Autora - Mobil"
                } else {
                    "Kunci akses perangkat Autora - Motor"
                },
                backTestTag = "btn_back_serial",
                isCarMode = isCar,
                isConnected = uiState.isModuleConnected,
                onBack = onBack
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    val bannerTint = MaterialTheme.colorScheme.tertiary
                    Surface(
                        color = bannerTint.copy(alpha = if (isDarkSerial) 0.14f else 0.10f),
                        shape = RoundedCornerShape(20.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            width = 1.dp,
                            color = bannerTint.copy(alpha = if (isDarkSerial) 0.35f else 0.30f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Informasi keamanan kode perangkat",
                                tint = bannerTint
                            )
                            Text(
                                text = "Kode Perangkat adalah kunci akses $vehicleLower Anda. Pastikan sesuai dengan stiker perangkat agar aplikasi dapat terhubung. Kode tersimpan dikunci agar tidak bisa disalin orang lain.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = if (isDarkSerial) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                        tonalElevation = if (isDarkSerial) 1.dp else 0.dp,
                        shadowElevation = 0.dp,
                        border = androidx.compose.foundation.BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkSerial) 0.34f else 0.52f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Kode Perangkat",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = if (hasSavedSerial) {
                                    "Kode aktif saat ini terkunci aman. Isi kode baru (minimal 6 karakter) hanya jika Anda mengganti perangkat $vehicleLower."
                                } else {
                                    "Masukkan Kode Perangkat (minimal 6 huruf/angka) yang tertera pada stiker perangkat $vehicleLower."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (hasSavedSerial) {
                                InfoKeyValueRow(
                                    label = "Kode Aktif Tersimpan",
                                    value = "${NetworkValidator.maskSerialNumber(effectiveActiveSerial)} (${effectiveActiveSerial.trim().length} karakter • Terkunci)"
                                )
                            }
                            OutlinedTextField(
                                value = serialInput,
                                onValueChange = { serialInput = it.filter { ch -> ch.isLetterOrDigit() }.uppercase().take(20) },
                                label = { Text(if (hasSavedSerial) "Kode Perangkat Baru" else "Kode Perangkat") },
                                placeholder = { Text(if (hasSavedSerial) "Ketik kode baru jika ingin mengganti" else "Minimal 6 huruf/angka") },
                                supportingText = {
                                    val len = serialInput.trim().length
                                    Text(
                                        when {
                                            len == 0 -> "Huruf atau angka tanpa spasi ($len/6 min)"
                                            len < 6 -> "Kurang ${6 - len} karakter lagi ($len/6)"
                                            else -> "Siap disimpan ($len karakter)"
                                        }
                                    )
                                },
                                trailingIcon = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                val pasted = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                                                    ?.filter { ch -> ch.isLetterOrDigit() }
                                                    ?.uppercase()
                                                    ?.take(20)
                                                    .orEmpty()
                                                if (pasted.isNotEmpty()) {
                                                    serialInput = pasted
                                                } else {
                                                    Toast.makeText(context, "Papan klip kosong atau kode tidak sesuai.", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("btn_paste_serial")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ContentPaste,
                                                contentDescription = "Tempel Kode Perangkat"
                                            )
                                        }
                                        IconButton(
                                            onClick = { showSerial = !showSerial },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("btn_toggle_serial_visibility")
                                        ) {
                                            Icon(
                                                imageVector = if (showSerial) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = if (showSerial) "Sembunyikan Kode Perangkat" else "Tampilkan Kode Perangkat"
                                            )
                                        }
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
                                    .testTag("input_device_serial")
                            )

                            val hasVerifiedHandshakeFw = handshake?.handshakeDetected == true &&
                                handshake.rawJson.isNotBlank() &&
                                handshake.firmwareVersion != "1.0" &&
                                handshake.firmwareVersion != "2.2.2-dev"
                            val firmwareInfoValue = when {
                                uiState.isModuleConnected && hasVerifiedHandshakeFw ->
                                    "v${handshake.firmwareVersion} (Terhubung)"
                                hasVerifiedHandshakeFw ->
                                    "v${handshake.firmwareVersion} (Terakhir terhubung)"
                                uiState.isModuleConnected && uiState.isSyncingHandshake ->
                                    "Memeriksa versi perangkat..."
                                uiState.isModuleConnected ->
                                    "Terhubung & Terverifikasi"
                                else ->
                                    "Terbaca otomatis saat $vehicleLower terhubung"
                            }
                            InfoKeyValueRow(
                                label = "Versi Perangkat",
                                value = firmwareInfoValue,
                                showDivider = false,
                                valueColor = if (uiState.isModuleConnected) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )

                            Button(
                                onClick = {
                                    if (hasSavedSerial) {
                                        showSerialConfirmDialog = true
                                    } else {
                                        commitSerialUpdate()
                                    }
                                },
                                enabled = serialInput.trim().length >= 6,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_save_serial")
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (hasSavedSerial) "Perbarui Kode Perangkat" else "Simpan Kode Perangkat")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSerialConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showSerialConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = "Konfirmasi ganti Kode Perangkat",
                    tint = MaterialTheme.colorScheme.tertiary
                )
            },
            title = { Text("Ganti Kode Perangkat?") },
            text = {
                Text(
                    text = "Pastikan Kode Perangkat baru sesuai dengan stiker pada perangkat di $vehicleLower Anda. Jika tidak cocok, aplikasi tidak dapat terhubung.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSerialConfirmDialog = false
                        requestSerialReplaceAuth()
                    },
                    modifier = Modifier.testTag("btn_confirm_replace_serial")
                ) {
                    Text("Ya, Perbarui")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSerialConfirmDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showSerialAuthGate) {
        OwnerSecurityAuthGateDialog(
            featureName = "Penggantian Kode Perangkat",
            actionButtonLabel = "Verifikasi & Simpan",
            expectedPin = appPin,
            expectedPattern = uiState.settings.appPattern,
            biometricLockEnabled = uiState.settings.fingerprintUnlockEnabled,
            preferredLockMethod = uiState.settings.effectivePrimaryLockMethod,
            failedAttempts = uiState.lockFailedAttempts,
            lockoutUntilElapsedMs = uiState.lockoutUntilElapsedMs,
            onVerifyPin = onVerifyOwnerPin,
            onVerifyPattern = onVerifyOwnerPattern,
            onVerified = {
                showSerialAuthGate = false
                commitSerialUpdate()
            },
            onOpenPinSettings = { showSerialAuthGate = false },
            onDismiss = { showSerialAuthGate = false }
        )
    }
}

@Composable
private fun GlassSubScreenTopBar(
    title: String,
    subtitle: String,
    backTestTag: String,
    isCarMode: Boolean? = null,
    isConnected: Boolean? = null,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FilledTonalIconButton(
                onClick = onBack,
                shape = CircleShape,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag(backTestTag)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Kembali"
                )
            }
            SaramaPageHeader(
                title = title,
                subtitle = subtitle,
                isCarMode = isCarMode,
                isConnected = isConnected,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
