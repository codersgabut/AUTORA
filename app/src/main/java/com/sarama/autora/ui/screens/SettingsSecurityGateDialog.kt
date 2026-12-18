package com.sarama.autora.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.sarama.autora.ui.theme.StatusDanger
import com.sarama.autora.ui.theme.StatusDangerLight
import com.sarama.autora.ui.theme.isCockpitDarkTheme
import androidx.compose.runtime.mutableIntStateOf
import com.sarama.autora.data.AppLockMethod
import com.sarama.autora.ui.components.PatternLockPad
import com.sarama.autora.ui.components.PatternPadFeedback
import com.sarama.autora.ui.components.SecureScreenEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun OwnerSecurityAuthGateDialog(
    featureName: String,
    actionButtonLabel: String,
    expectedPin: String,
    expectedPattern: String = "",
    biometricLockEnabled: Boolean = false,
    preferredLockMethod: AppLockMethod = AppLockMethod.PIN,
    failedAttempts: Int = 0,
    lockoutUntilElapsedMs: Long = 0L,
    maxAttempts: Int = 5,
    onVerifyPin: ((String, (Boolean) -> Unit) -> Unit)? = null,
    onVerifyPattern: ((String, (Boolean) -> Unit) -> Unit)? = null,
    onVerified: () -> Unit,
    onOpenPinSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    SecureScreenEffect(enabled = true)
    val isDark = isCockpitDarkTheme()
    val dangerTint = if (isDark) StatusDanger else StatusDangerLight
    val scope = rememberCoroutineScope()
    val hasAppPin = com.sarama.autora.data.LocalCryptoHelper.isValidStoredPin(expectedPin)
    val hasAppPattern = com.sarama.autora.data.LocalCryptoHelper.isValidStoredPattern(expectedPattern)
    val hasAnyCredential = hasAppPin || hasAppPattern
    var verifyMethod by remember(hasAppPin, hasAppPattern, preferredLockMethod) {
        mutableStateOf(
            when {
                preferredLockMethod == AppLockMethod.PATTERN && hasAppPattern -> AppLockMethod.PATTERN
                preferredLockMethod == AppLockMethod.PIN && hasAppPin -> AppLockMethod.PIN
                hasAppPattern -> AppLockMethod.PATTERN
                else -> AppLockMethod.PIN
            }
        )
    }
    var enteredPin by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }
    var patternFeedback by remember { mutableStateOf(PatternPadFeedback.NORMAL) }
    var patternResetNonce by remember { mutableIntStateOf(0) }
    var localFailedAttempts by remember { mutableIntStateOf(0) }
    var localLockoutUntilMs by remember { mutableStateOf(0L) }
    val effectiveLockoutUntilMs = maxOf(lockoutUntilElapsedMs, localLockoutUntilMs)
    val effectiveFailedAttempts = if (onVerifyPin != null || onVerifyPattern != null) failedAttempts else localFailedAttempts
    var lockoutRemainingSec by remember { mutableIntStateOf(0) }
    val isLockedOut = lockoutRemainingSec > 0 ||
        (effectiveLockoutUntilMs > 0L && android.os.SystemClock.elapsedRealtime() < effectiveLockoutUntilMs)

    LaunchedEffect(effectiveLockoutUntilMs) {
        if (effectiveLockoutUntilMs <= 0L) {
            lockoutRemainingSec = 0
            return@LaunchedEffect
        }
        while (true) {
            val remainingMs = effectiveLockoutUntilMs - android.os.SystemClock.elapsedRealtime()
            if (remainingMs <= 0L) {
                lockoutRemainingSec = 0
                localLockoutUntilMs = 0L
                authError = null
                break
            }
            lockoutRemainingSec = ((remainingMs + 999L) / 1000L).toInt()
            delay(250L)
        }
    }

    fun recordLocalFailureIfNeeded() {
        if (onVerifyPin == null && onVerifyPattern == null) {
            val next = localFailedAttempts + 1
            if (next >= maxAttempts) {
                localFailedAttempts = 0
                localLockoutUntilMs = android.os.SystemClock.elapsedRealtime() + 30_000L
            } else {
                localFailedAttempts = next
            }
        }
    }

    fun submitPinAttempt(digits: String) {
        if (isLockedOut || isVerifying || digits.length != 4) return
        isVerifying = true
        authError = null
        val finish: (Boolean) -> Unit = { valid ->
            isVerifying = false
            if (valid) {
                localFailedAttempts = 0
                localLockoutUntilMs = 0L
                onVerified()
            } else {
                recordLocalFailureIfNeeded()
                val remaining = (maxAttempts - (effectiveFailedAttempts + 1)).coerceAtLeast(0)
                authError = if (remaining > 0) {
                    "PIN 4 digit salah (sisa $remaining percobaan)."
                } else {
                    "Terlalu banyak percobaan salah. Tunggu 30 detik."
                }
                enteredPin = ""
            }
        }
        if (onVerifyPin != null) {
            onVerifyPin(digits, finish)
        } else {
            scope.launch {
                val valid = withContext(Dispatchers.Default) {
                    com.sarama.autora.data.LocalCryptoHelper.verifySecret(digits, expectedPin)
                }
                finish(valid)
            }
        }
    }

    fun submitPatternAttempt(drawn: String) {
        if (isLockedOut || isVerifying) return
        val nodeCount = drawn.split('-').count { it.isNotEmpty() }
        if (nodeCount < 4) {
            authError = "Hubungkan minimal 4 titik pola."
            patternFeedback = PatternPadFeedback.ERROR
            patternResetNonce++
            return
        }
        isVerifying = true
        authError = null
        val finish: (Boolean) -> Unit = { valid ->
            isVerifying = false
            if (valid) {
                localFailedAttempts = 0
                localLockoutUntilMs = 0L
                patternFeedback = PatternPadFeedback.SUCCESS
                onVerified()
            } else {
                recordLocalFailureIfNeeded()
                val remaining = (maxAttempts - (effectiveFailedAttempts + 1)).coerceAtLeast(0)
                authError = if (remaining > 0) {
                    "Pola salah (sisa $remaining percobaan)."
                } else {
                    "Terlalu banyak percobaan salah. Tunggu 30 detik."
                }
                patternFeedback = PatternPadFeedback.ERROR
                patternResetNonce++
            }
        }
        if (onVerifyPattern != null) {
            onVerifyPattern(drawn, finish)
        } else {
            scope.launch {
                val valid = withContext(Dispatchers.Default) {
                    com.sarama.autora.data.LocalCryptoHelper.verifySecret(drawn, expectedPattern)
                }
                finish(valid)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = "Verifikasi keamanan $featureName",
                tint = if (isLockedOut) dangerTint else MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                when {
                    !hasAnyCredential -> "Proteksi $featureName"
                    verifyMethod == AppLockMethod.PATTERN -> "Verifikasi Pola Pemilik"
                    else -> "Verifikasi PIN Pemilik"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (hasAnyCredential) {
                    if (hasAppPin && hasAppPattern) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            AppLockMethod.entries.forEach { method ->
                                val selected = verifyMethod == method
                                TextButton(
                                    onClick = {
                                        verifyMethod = method
                                        authError = null
                                        enteredPin = ""
                                        patternFeedback = PatternPadFeedback.NORMAL
                                        patternResetNonce++
                                    },
                                    enabled = !isVerifying,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(
                                        text = method.label,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (isLockedOut) {
                        Text(
                            text = "Terlalu banyak percobaan salah. Coba lagi dalam $lockoutRemainingSec detik.",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = dangerTint,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (verifyMethod == AppLockMethod.PATTERN && hasAppPattern) {
                        Text(
                            text = "Gambar pola keamanan untuk membuka $featureName.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        )
                        PatternLockPad(
                            onPatternCompleted = { drawn -> submitPatternAttempt(drawn) },
                            feedbackState = patternFeedback,
                            resetNonce = patternResetNonce,
                            enabled = !isLockedOut && !isVerifying,
                            modifier = Modifier
                                .size(210.dp)
                                .alpha(if (isLockedOut) 0.45f else 1f),
                            testTagName = "gate_pattern_pad"
                        )
                    } else {
                        Text(
                            text = "Masukkan PIN aplikasi 4 digit untuk membuka setelan $featureName.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = enteredPin,
                            onValueChange = { raw ->
                                if (isLockedOut || isVerifying) return@OutlinedTextField
                                val digits = raw.filter { it.isDigit() }.take(4)
                                enteredPin = digits
                                authError = null
                                if (digits.length == 4) {
                                    submitPinAttempt(digits)
                                }
                            },
                            enabled = !isLockedOut && !isVerifying,
                            label = { Text("PIN 4 Digit") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(
                                    onClick = { showPin = !showPin },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("btn_rf_gate_toggle_pin")
                                ) {
                                    Icon(
                                        imageVector = if (showPin) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (showPin) "Sembunyikan PIN" else "Tampilkan PIN"
                                    )
                                }
                            },
                            visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            isError = authError != null || isLockedOut,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_rf_pairing_pin")
                        )
                    }
                    if (!isLockedOut && !authError.isNullOrBlank()) {
                        Text(
                            text = authError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = dangerTint,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Text(
                        text = "Perangkat ini belum mengaktifkan kunci biometrik, PIN, maupun pola aplikasi. Demi keamanan maksimal, buat kunci aplikasi terlebih dahulu di menu Keamanan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenPinSettings()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("btn_rf_gate_setup_pin")
                    ) {
                        Text("Atur Kunci Aplikasi Sekarang")
                    }
                }
            }
        },
        confirmButton = {
            when {
                hasAnyCredential && verifyMethod == AppLockMethod.PIN && hasAppPin -> {
                    Button(
                        onClick = { submitPinAttempt(enteredPin) },
                        enabled = enteredPin.length == 4 && !isLockedOut && !isVerifying,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_rf_gate_verify_pin")
                    ) {
                        Text(if (isVerifying) "Memeriksa..." else actionButtonLabel)
                    }
                }
                !hasAnyCredential && biometricLockEnabled -> {
                    Button(
                        onClick = onOpenPinSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_rf_gate_setup_pin")
                    ) {
                        Text("Atur PIN / Pola")
                    }
                }
                !hasAnyCredential -> {
                    Button(
                        onClick = onVerified,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_rf_gate_continue")
                    ) {
                        Text("Lanjut Buka")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Batal")
            }
        }
    )
}

