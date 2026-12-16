package com.sarama.autora.viewmodel

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive

/**
 * Handles Low Battery Safeguard (Handover to Physical Key & RF Remote):
 * - Periodically monitors phone battery level (every 45 seconds; background service uses event-driven ACTION_BATTERY_CHANGED).
 * - Only acts if bike is active/connected (isModuleConnected == true or ignitionOn == true).
 * - Disregarded if phone is currently charging (!isCharging).
 * - Alerts at threshold <= 10% (warning) and <= 5% (urgent handover).
 * - Resets threshold if battery recovers above 15% or starts charging.
 */
internal suspend fun WifiMotorViewModel.startBatterySafeguardLoop() {
    var lastAlertedThreshold = 0

    while (viewModelScope.isActive) {
        delay(45_000L)
        val (batteryPct, isCharging) = repository.getBatteryStatus()
        if (batteryPct <= 0) continue

        if (isCharging || batteryPct > 15) {
            lastAlertedThreshold = 0
            transientState.update {
                if (it.lowBatteryAlertMessage?.startsWith("Baterai HP tersisa") == true) {
                    it.copy(lowBatteryAlertMessage = null)
                } else {
                    it
                }
            }
            continue
        }

        val current = transientState.value
        val shouldMonitor = current.isModuleConnected || current.ignitionOn
        if (!shouldMonitor) continue

        val targetThreshold = when {
            batteryPct <= 5 -> 5
            batteryPct <= 10 -> 10
            else -> 0
        }

        if (targetThreshold > 0 && (lastAlertedThreshold == 0 || targetThreshold < lastAlertedThreshold)) {
            lastAlertedThreshold = targetThreshold
            val motor = repository.getSelectedMotorOnce()
            val motorName = motor?.name ?: "Bikora SmartKey"
            val hasSeat = motor?.hasSeatActuator ?: true
            val isIgnition = current.ignitionOn

            val alertText = if (isIgnition) {
                "Baterai HP tersisa $batteryPct%! Siapkan Remote Fisik (untuk membuka Mode Aman jika terkunci) dan Kunci Kontak Fisik agar kendaraan tetap dapat dioperasikan bila HP padam."
            } else {
                "Baterai HP tersisa $batteryPct%! Siapkan Remote Fisik untuk membuka Mode Aman dan Kunci Kontak Fisik sebelum HP padam."
            }

            val ttsText = if (isIgnition) {
                "Peringatan! Baterai ponsel tersisa $batteryPct persen. Siapkan remote fisik untuk membuka Mode Aman dan kunci kontak fisik jika ponsel padam."
            } else {
                "Peringatan! Baterai ponsel tersisa $batteryPct persen. Siapkan remote fisik untuk membuka Mode Aman dan kunci kontak fisik sebelum ponsel padam."
            }

            transientState.update {
                it.copy(
                    lowBatteryAlertMessage = alertText,
                    pendingTtsAnnouncement = ttsText
                )
            }

            repository.notifyLowBatterySafeguard(
                motorName = motorName,
                batteryPct = batteryPct,
                isIgnitionOn = isIgnition,
                hasSeat = hasSeat
            )
        }
    }
}
