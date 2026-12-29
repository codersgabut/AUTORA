package id.sarama.autora

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.sarama.autora.data.AppLockMethod
import id.sarama.autora.data.AppThemeMode
import id.sarama.autora.network.HapticHelper
import id.sarama.autora.ui.components.CockpitAdaptiveBackground
import id.sarama.autora.ui.components.PinLockOverlay
import id.sarama.autora.ui.components.SecureScreenEffect
import id.sarama.autora.ui.theme.CarCockpitTheme
import id.sarama.autora.ui.theme.MotorCockpitTheme
import id.sarama.autora.ui.theme.WifiMotorTheme
import id.sarama.autora.viewmodel.WifiMotorViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Immutable
private data class RootShellGate(
    val hasLoadedSettings: Boolean,
    val isPinUnlocked: Boolean,
    val isCarMode: Boolean,
    val themeMode: AppThemeMode,
    val motorTheme: MotorCockpitTheme,
    val carTheme: CarCockpitTheme,
    val customBackgroundPath: String,
    val backgroundDimLevel: Float
)

@Immutable
private data class PinLockSlice(
    val activeMotorName: String?,
    val isCarMode: Boolean,
    val hasPin: Boolean,
    val hasPattern: Boolean,
    val preferredLockMethod: AppLockMethod,
    val deviceAuthEnabled: Boolean,
    val failedAttempts: Int,
    val lockoutUntilElapsedMs: Long
)

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        HapticHelper.attachActivity(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        HapticHelper.attachActivity(this)
        enableEdgeToEdge()
        val repository = (application as WifiMotorApp).repository
        setContent {
            val viewModel: WifiMotorViewModel = viewModel(
                factory = WifiMotorViewModel.Factory(repository)
            )
            // Isolate shell/theme gate from fast telemetry updates (RSSI, voltage, timers)
            val gateFlow = remember(viewModel) {
                viewModel.uiState
                    .map { s ->
                        RootShellGate(
                            hasLoadedSettings = s.hasLoadedSettings,
                            isPinUnlocked = s.isPinUnlocked,
                            isCarMode = s.isCarMode,
                            themeMode = s.settings.themeMode,
                            motorTheme = s.settings.motorTheme,
                            carTheme = s.settings.carTheme,
                            customBackgroundPath = s.settings.customBackgroundPath,
                            backgroundDimLevel = s.settings.backgroundDimLevel
                        )
                    }
                    .distinctUntilChanged()
            }
            val initialGate = remember(viewModel) {
                val s = viewModel.uiState.value
                RootShellGate(
                    hasLoadedSettings = s.hasLoadedSettings,
                    isPinUnlocked = s.isPinUnlocked,
                    isCarMode = s.isCarMode,
                    themeMode = s.settings.themeMode,
                    motorTheme = s.settings.motorTheme,
                    carTheme = s.settings.carTheme,
                    customBackgroundPath = s.settings.customBackgroundPath,
                    backgroundDimLevel = s.settings.backgroundDimLevel
                )
            }
            val gate by gateFlow.collectAsStateWithLifecycle(initialValue = initialGate)

            val systemInDark = isSystemInDarkTheme()
            val effectiveDarkTheme = gate.themeMode.resolveIsDark(systemInDark)

            WifiMotorTheme(
                darkTheme = effectiveDarkTheme,
                isCarMode = gate.isCarMode,
                motorTheme = gate.motorTheme,
                carTheme = gate.carTheme
            ) {
                if (!gate.hasLoadedSettings) {
                    CockpitAdaptiveBackground(
                        darkTheme = effectiveDarkTheme,
                        customBackgroundPath = gate.customBackgroundPath,
                        backgroundDimLevel = gate.backgroundDimLevel
                    )
                } else if (!gate.isPinUnlocked) {
                    val lockFlow = remember(viewModel) {
                        viewModel.uiState
                            .map { s ->
                                PinLockSlice(
                                    activeMotorName = s.selectedMotor?.name,
                                    isCarMode = s.isCarMode,
                                    hasPin = s.settings.hasAppPin,
                                    hasPattern = s.settings.hasAppPattern,
                                    preferredLockMethod = s.settings.effectivePrimaryLockMethod,
                                    deviceAuthEnabled = s.settings.fingerprintUnlockEnabled,
                                    failedAttempts = s.lockFailedAttempts,
                                    lockoutUntilElapsedMs = s.lockoutUntilElapsedMs
                                )
                            }
                            .distinctUntilChanged()
                    }
                    val initialLock = remember(viewModel) {
                        val s = viewModel.uiState.value
                        PinLockSlice(
                            activeMotorName = s.selectedMotor?.name,
                            isCarMode = s.isCarMode,
                            hasPin = s.settings.hasAppPin,
                            hasPattern = s.settings.hasAppPattern,
                            preferredLockMethod = s.settings.effectivePrimaryLockMethod,
                            deviceAuthEnabled = s.settings.fingerprintUnlockEnabled,
                            failedAttempts = s.lockFailedAttempts,
                            lockoutUntilElapsedMs = s.lockoutUntilElapsedMs
                        )
                    }
                    val lockState by lockFlow.collectAsStateWithLifecycle(initialValue = initialLock)
                    SecureScreenEffect(enabled = true)
                    PinLockOverlay(
                        darkTheme = effectiveDarkTheme,
                        customBackgroundPath = gate.customBackgroundPath,
                        backgroundDimLevel = gate.backgroundDimLevel,
                        activeMotorName = lockState.activeMotorName,
                        isCarMode = lockState.isCarMode,
                        hasPin = lockState.hasPin,
                        hasPattern = lockState.hasPattern,
                        preferredLockMethod = lockState.preferredLockMethod,
                        deviceAuthEnabled = lockState.deviceAuthEnabled,
                        failedAttempts = lockState.failedAttempts,
                        lockoutUntilElapsedMs = lockState.lockoutUntilElapsedMs,
                        maxAttempts = WifiMotorViewModel.MAX_LOCK_ATTEMPTS,
                        onVerifyPin = viewModel::verifyAppPinAsync,
                        onVerifyPattern = viewModel::verifyAppPatternAsync,
                        onBiometricUnlocked = viewModel::unlockViaBiometric
                    )
                } else {
                    WifiMotorAppRoot(
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}
