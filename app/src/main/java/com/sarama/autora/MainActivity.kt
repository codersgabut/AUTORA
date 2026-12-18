package com.sarama.autora

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sarama.autora.network.HapticHelper
import com.sarama.autora.ui.components.CockpitAdaptiveBackground
import com.sarama.autora.ui.components.PinLockOverlay
import com.sarama.autora.ui.components.SecureScreenEffect
import com.sarama.autora.ui.theme.WifiMotorTheme
import com.sarama.autora.viewmodel.WifiMotorViewModel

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
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            val systemInDark = isSystemInDarkTheme()
            val effectiveDarkTheme = uiState.settings.resolvedDarkTheme(systemInDark)

            WifiMotorTheme(
                darkTheme = effectiveDarkTheme,
                isCarMode = uiState.isCarMode,
                motorTheme = uiState.settings.motorTheme,
                carTheme = uiState.settings.carTheme
            ) {
                if (!uiState.hasLoadedSettings) {
                    CockpitAdaptiveBackground(
                        darkTheme = effectiveDarkTheme,
                        customBackgroundPath = uiState.settings.customBackgroundPath,
                        backgroundDimLevel = uiState.settings.backgroundDimLevel
                    )
                } else if (!uiState.isPinUnlocked) {
                    SecureScreenEffect(enabled = true)
                    PinLockOverlay(
                        darkTheme = effectiveDarkTheme,
                        customBackgroundPath = uiState.settings.customBackgroundPath,
                        backgroundDimLevel = uiState.settings.backgroundDimLevel,
                        activeMotorName = uiState.selectedMotor?.name,
                        isCarMode = uiState.isCarMode,
                        hasPin = uiState.settings.hasAppPin,
                        hasPattern = uiState.settings.hasAppPattern,
                        preferredLockMethod = uiState.settings.effectivePrimaryLockMethod,
                        deviceAuthEnabled = uiState.settings.fingerprintUnlockEnabled,
                        failedAttempts = uiState.lockFailedAttempts,
                        lockoutUntilElapsedMs = uiState.lockoutUntilElapsedMs,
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
