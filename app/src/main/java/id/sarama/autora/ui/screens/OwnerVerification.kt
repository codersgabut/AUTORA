package id.sarama.autora.ui.screens

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import id.sarama.autora.network.BiometricAuthHelper
import id.sarama.autora.viewmodel.WifiMotorUiState

/** Satu tindakan yang hanya boleh dilakukan pemilik. */
internal class OwnerVerificationRequest(
    val featureName: String,
    val subtitle: String,
    val actionButtonLabel: String,
    val title: String = "Verifikasi $featureName",
    val onDismiss: () -> Unit = {},
    val onVerified: () -> Unit
)

/**
 * Pintu verifikasi pemilik yang sama untuk Kokpit, Setelan, dan Kode Perangkat: sidik jari, kunci HP,
 * atau PIN/Pola aplikasi. Hasilnya fungsi yang dipanggil saat pengguna meminta tindakan terlindungi.
 */
@Composable
internal fun rememberOwnerVerification(
    uiState: WifiMotorUiState,
    onVerifyPin: ((String, (Boolean) -> Unit) -> Unit)?,
    onVerifyPattern: ((String, (Boolean) -> Unit) -> Unit)?,
    onOpenPinSettings: () -> Unit
): (OwnerVerificationRequest) -> Unit {
    val context = LocalContext.current
    val settings = uiState.settings
    var pending by remember { mutableStateOf<OwnerVerificationRequest?>(null) }

    pending?.let { request ->
        OwnerSecurityAuthGateDialog(
            featureName = request.featureName,
            actionButtonLabel = request.actionButtonLabel,
            expectedPin = settings.appPin,
            expectedPattern = settings.appPattern,
            biometricLockEnabled = settings.fingerprintUnlockEnabled,
            preferredLockMethod = settings.effectivePrimaryLockMethod,
            failedAttempts = uiState.lockFailedAttempts,
            lockoutUntilElapsedMs = uiState.lockoutUntilElapsedMs,
            onVerifyPin = onVerifyPin,
            onVerifyPattern = onVerifyPattern,
            onVerified = {
                pending = null
                request.onVerified()
            },
            onOpenPinSettings = {
                pending = null
                request.onDismiss()
                onOpenPinSettings()
            },
            onDismiss = {
                pending = null
                request.onDismiss()
            }
        )
    }

    return { request ->
        BiometricAuthHelper.requestProtectedAccess(
            context = context,
            settings = settings,
            title = request.title,
            subtitle = request.subtitle,
            requireFallbackWhenNoCredential = true,
            onAuthorized = request.onVerified,
            onFallbackToAppLockDialog = { pending = request },
            onDeviceCredentialError = { msg ->
                request.onDismiss()
                if (msg.isNotBlank()) {
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}

/** Ganti Kode Perangkat dari Garasi maupun dari menu Kode Perangkat memakai syarat yang sama. */
internal fun serialChangeVerification(
    onDismiss: () -> Unit = {},
    onVerified: () -> Unit
) = OwnerVerificationRequest(
    featureName = "Penggantian Kode Perangkat",
    title = "Verifikasi Ganti Kode Perangkat",
    subtitle = "Konfirmasi pemilik sebelum mengganti Kode Perangkat kendaraan.",
    actionButtonLabel = "Verifikasi & Simpan",
    onDismiss = onDismiss,
    onVerified = onVerified
)
