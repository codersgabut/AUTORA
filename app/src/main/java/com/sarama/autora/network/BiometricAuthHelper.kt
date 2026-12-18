package com.sarama.autora.network

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.provider.Settings
import androidx.core.content.ContextCompat

enum class BiometricAvailability {
    READY,
    DEVICE_CREDENTIAL_ONLY,
    NOT_ENROLLED,
    UNAVAILABLE
}

enum class BiometricPromptMode {
    ANY,
    FINGERPRINT,
    FACE
}

data class BiometricCapabilities(
    val availability: BiometricAvailability,
    val hasFingerprintHardware: Boolean,
    val hasFaceHardware: Boolean
) {
    val canUseAnyBiometric: Boolean
        get() = availability == BiometricAvailability.READY ||
            availability == BiometricAvailability.DEVICE_CREDENTIAL_ONLY
}

object BiometricAuthHelper {

    private fun resolveActivityContext(context: Context): Context {
        var current = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return context
    }

    fun getCapabilities(context: Context): BiometricCapabilities {
        val pm = context.packageManager
        val hasFingerprint = pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        val hasFace = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            pm.hasSystemFeature(PackageManager.FEATURE_FACE)
        } else {
            false
        }
        return BiometricCapabilities(
            availability = checkAvailability(context),
            hasFingerprintHardware = hasFingerprint,
            hasFaceHardware = hasFace
        )
    }

    fun checkAvailability(context: Context): BiometricAvailability {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return BiometricAvailability.UNAVAILABLE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val manager = context.getSystemService(BiometricManager::class.java)
                ?: return BiometricAvailability.UNAVAILABLE
            val bioAuthenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
            val bioStatus = manager.canAuthenticate(bioAuthenticators)
            if (bioStatus == BiometricManager.BIOMETRIC_SUCCESS) {
                return BiometricAvailability.READY
            }
            val credAuthenticators = bioAuthenticators or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            val credStatus = manager.canAuthenticate(credAuthenticators)
            if (credStatus == BiometricManager.BIOMETRIC_SUCCESS) {
                return BiometricAvailability.DEVICE_CREDENTIAL_ONLY
            }
            return when (bioStatus) {
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NOT_ENROLLED
                else -> BiometricAvailability.UNAVAILABLE
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val manager = context.getSystemService(BiometricManager::class.java)
                ?: return BiometricAvailability.UNAVAILABLE
            @Suppress("DEPRECATION")
            return when (manager.canAuthenticate()) {
                BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.READY
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                    val kg = context.getSystemService(KeyguardManager::class.java)
                    if (kg?.isDeviceSecure == true) BiometricAvailability.DEVICE_CREDENTIAL_ONLY
                    else BiometricAvailability.NOT_ENROLLED
                }
                else -> BiometricAvailability.UNAVAILABLE
            }
        }
        // Android 9 (API 28)
        val hasFingerprint = context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        return if (hasFingerprint) BiometricAvailability.READY else BiometricAvailability.UNAVAILABLE
    }

    fun isBiometricAvailable(context: Context): Boolean {
        return checkAvailability(context) == BiometricAvailability.READY
    }

    fun isBiometricOrDeviceCredentialAvailable(context: Context): Boolean {
        val status = checkAvailability(context)
        return status == BiometricAvailability.READY ||
            status == BiometricAvailability.DEVICE_CREDENTIAL_ONLY
    }

    fun isStrongFingerprintAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val manager = context.getSystemService(BiometricManager::class.java) ?: return false
            return manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
                BiometricManager.BIOMETRIC_SUCCESS
        }
        return checkAvailability(context) == BiometricAvailability.READY
    }

    fun openBiometricEnrollSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(
                    Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK
                )
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure {
                val fallback = Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(fallback) }
            }
    }

    fun defaultSubtitleForMode(mode: BiometricPromptMode): String = when (mode) {
        BiometricPromptMode.FINGERPRINT -> "Tempelkan jari pada sensor sidik jari"
        BiometricPromptMode.FACE -> "Arahkan wajah ke kamera depan"
        BiometricPromptMode.ANY -> "Gunakan sidik jari atau pengenalan wajah"
    }

    fun authenticate(
        context: Context,
        title: String = "Buka Kunci Autora",
        subtitle: String? = null,
        mode: BiometricPromptMode = BiometricPromptMode.ANY,
        negativeButtonText: String = "Gunakan Kunci Lain",
        onNegativeButton: () -> Unit = {},
        onSuccess: () -> Unit,
        onAttemptFailed: (String) -> Unit = {},
        onError: (String) -> Unit
    ): CancellationSignal? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onError("Biometrik tidak didukung pada versi Android ini.")
            return null
        }

        val resolvedSubtitle = subtitle ?: defaultSubtitleForMode(mode)
        if (mode == BiometricPromptMode.FINGERPRINT) {
            if (!isStrongFingerprintAvailable(context)) {
                onError("Sensor sidik jari belum aktif atau belum didaftarkan di Pengaturan HP.")
                return null
            }
        } else {
            val availability = checkAvailability(context)
            if (availability == BiometricAvailability.DEVICE_CREDENTIAL_ONLY) {
                return authenticateWithDeviceCredential(
                    context = context,
                    title = title,
                    subtitle = "Gunakan kunci layar HP (sidik jari, wajah, atau pola)",
                    onSuccess = onSuccess,
                    onAttemptFailed = onAttemptFailed,
                    onError = onError
                )
            }
            if (availability == BiometricAvailability.NOT_ENROLLED) {
                onError("Sidik jari atau wajah belum didaftarkan di Pengaturan HP.")
                return null
            }
            if (availability != BiometricAvailability.READY) {
                onError("Biometrik tidak tersedia di perangkat ini.")
                return null
            }
        }

        val hostContext = resolveActivityContext(context)
        val cancellationSignal = CancellationSignal()
        val executor = ContextCompat.getMainExecutor(hostContext)

        val builder = BiometricPrompt.Builder(hostContext)
            .setTitle(title)
            .setSubtitle(resolvedSubtitle)
            .setNegativeButton(negativeButtonText, executor) { _, _ ->
                onNegativeButton()
            }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val allowedAuthenticators = if (mode == BiometricPromptMode.FINGERPRINT) {
                BiometricManager.Authenticators.BIOMETRIC_STRONG
            } else {
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            }
            builder.setAllowedAuthenticators(allowedAuthenticators)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setConfirmationRequired(false)
        }

        return try {
            val prompt = builder.build()
            prompt.authenticate(
                cancellationSignal,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        super.onAuthenticationSucceeded(result)
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        super.onAuthenticationError(errorCode, errString)
                        val isUserCancelled = errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED ||
                            errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                        if (!isUserCancelled) {
                            onError(errString?.takeIf { it.isNotBlank() }?.toString() ?: "Verifikasi biometrik dibatalkan.")
                        }
                    }

                    override fun onAuthenticationFailed() {
                        super.onAuthenticationFailed()
                        onAttemptFailed("Biometrik tidak dikenali, coba lagi atau masukkan PIN.")
                    }
                }
            )
            cancellationSignal
        } catch (e: Exception) {
            onError("Gagal membuka biometrik (${e.localizedMessage ?: "perangkat tidak merespons"}). Silakan pakai PIN.")
            null
        }
    }

    fun authenticateWithDeviceCredential(
        context: Context,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onAttemptFailed: (String) -> Unit = {},
        onError: (String) -> Unit
    ): CancellationSignal? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !isBiometricOrDeviceCredentialAvailable(context)) {
            if (isBiometricAvailable(context)) {
                return authenticate(
                    context = context,
                    title = title,
                    subtitle = subtitle,
                    negativeButtonText = "Batal",
                    onSuccess = onSuccess,
                    onAttemptFailed = onAttemptFailed,
                    onError = onError
                )
            }
            onError("Kunci layar / biometrik belum aktif di perangkat ini.")
            return null
        }

        val hostContext = resolveActivityContext(context)
        val cancellationSignal = CancellationSignal()
        val executor = ContextCompat.getMainExecutor(hostContext)

        val builder = BiometricPrompt.Builder(hostContext)
            .setTitle(title)
            .setSubtitle(subtitle)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            builder.setAllowedAuthenticators(authenticators)
        } else {
            @Suppress("DEPRECATION")
            builder.setDeviceCredentialAllowed(true)
        }
        builder.setConfirmationRequired(false)

        return try {
            val prompt = builder.build()
            prompt.authenticate(
                cancellationSignal,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        super.onAuthenticationSucceeded(result)
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        super.onAuthenticationError(errorCode, errString)
                        val isUserCancelled = errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED ||
                            errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                        if (!isUserCancelled) {
                            onError(errString?.takeIf { it.isNotBlank() }?.toString() ?: "Verifikasi perangkat gagal.")
                        }
                    }

                    override fun onAuthenticationFailed() {
                        super.onAuthenticationFailed()
                        onAttemptFailed("Verifikasi gagal, coba lagi.")
                    }
                }
            )
            cancellationSignal
        } catch (e: Exception) {
            onError("Gagal membuka verifikasi perangkat. Silakan pakai PIN.")
            null
        }
    }

    /**
     * Dispatcher tunggal untuk gerbang keamanan pemilik (Biometrik / Kunci Aplikasi / Kredensial HP)
     * agar seluruh screen (SettingsHub, PilihMotor, GuideAndAbout) memakai pohon keputusan yang konsisten.
     */
    fun requestProtectedAccess(
        context: Context,
        settings: com.sarama.autora.data.AppSettings?,
        title: String,
        subtitle: String,
        deviceCredentialSubtitle: String = subtitle,
        requireFallbackWhenNoCredential: Boolean = false,
        onAuthorized: () -> Unit,
        onFallbackToAppLockDialog: () -> Unit,
        onDeviceCredentialError: ((String) -> Unit)? = null
    ) {
        val hasPinOrPattern = settings != null && (settings.hasAppPin || settings.hasAppPattern)
        val hasAppLock = settings?.hasAnyAppLockCredential == true
        val canUseDeviceBiometric = isBiometricOrDeviceCredentialAvailable(context)
        val allowFingerprint = settings?.fingerprintUnlockEnabled == true && canUseDeviceBiometric
        when {
            hasPinOrPattern && allowFingerprint -> {
                authenticate(
                    context = context,
                    title = title,
                    subtitle = subtitle,
                    mode = BiometricPromptMode.FINGERPRINT,
                    negativeButtonText = "Pakai Kunci Aplikasi",
                    onNegativeButton = onFallbackToAppLockDialog,
                    onSuccess = onAuthorized,
                    onError = { onFallbackToAppLockDialog() }
                )
            }
            hasPinOrPattern -> {
                onFallbackToAppLockDialog()
            }
            (hasAppLock || requireFallbackWhenNoCredential) && canUseDeviceBiometric -> {
                authenticateWithDeviceCredential(
                    context = context,
                    title = title,
                    subtitle = deviceCredentialSubtitle,
                    onSuccess = onAuthorized,
                    onError = { msg ->
                        if (onDeviceCredentialError != null) {
                            onDeviceCredentialError(msg)
                        } else {
                            onFallbackToAppLockDialog()
                        }
                    }
                )
            }
            hasAppLock || requireFallbackWhenNoCredential -> {
                onFallbackToAppLockDialog()
            }
            else -> {
                onAuthorized()
            }
        }
    }
}
