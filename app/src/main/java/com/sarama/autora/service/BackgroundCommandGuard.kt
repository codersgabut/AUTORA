package com.sarama.autora.service

import com.sarama.autora.data.AppSettings
import com.sarama.autora.data.LiveMotorButtonSnapshot
import com.sarama.autora.network.LocalNetworkSnapshot
import com.sarama.autora.data.MotorEntity
import com.sarama.autora.data.VehicleMode
import com.sarama.autora.data.WifiMotorRepository

internal data class ResolvedBackgroundContext(
    val motor: MotorEntity?,
    val settings: AppSettings,
    val activeSerial: String,
    val activeIp: String,
    val activePort: Int,
    val snapshot: LiveMotorButtonSnapshot,
    val isCarMode: Boolean,
    val isBleAuthed: Boolean,
    val isWsConnected: Boolean,
    val appLockEnforced: Boolean
)

/**
 * Guard & context resolver bersama untuk seluruh permukaan kontrol latar belakang
 * (Widget, Quick Settings Tile, dan Floating Control) agar aturan freshness,
 * resolusi kendaraan/mode, dan kepercayaan jaringan selalu konsisten.
 */
internal object BackgroundCommandGuard {
    suspend fun resolveContext(repo: WifiMotorRepository): ResolvedBackgroundContext {
        val motor = repo.getSelectedMotorOnce()
        val settings = repo.getSettingsOnce()
        val snap = repo.liveSnapshot.value
        val activeSerial = motor?.serialNumber?.takeIf { it.isNotBlank() } ?: settings.deviceSerial
        val activeIp = motor?.ipAddress?.takeIf { it.isNotBlank() } ?: settings.activeIp
        val activePort = motor?.port ?: settings.activePort
        val isCarMode = VehicleMode.resolveEffective(
            preferred = settings.vehicleMode,
            motor = motor,
            liveVehicleType = snap.detectedVehicleType,
            deviceSerialFallback = settings.deviceSerial
        ) == VehicleMode.CAR
        val bleAuthed = repo.isBleConnectedAndAuthed()
        val wsConnected = activeIp.isNotBlank() && repo.isWebSocketConnectedTo(activeIp)
        val appLockEnforced = settings.requireAppPin && settings.hasAnyAppLockCredential
        return ResolvedBackgroundContext(
            motor = motor,
            settings = settings,
            activeSerial = activeSerial,
            activeIp = activeIp,
            activePort = activePort,
            snapshot = snap,
            isCarMode = isCarMode,
            isBleAuthed = bleAuthed,
            isWsConnected = wsConnected,
            appLockEnforced = appLockEnforced
        )
    }

    fun isSnapshotFresh(
        repo: WifiMotorRepository,
        activeIp: String,
        snapshot: LiveMotorButtonSnapshot,
        nowMs: Long = System.currentTimeMillis(),
        ttlMs: Long = 30_000L
    ): Boolean {
        if (snapshot.updatedAtMs <= 0L) return false
        return repo.isBleConnectedAndAuthed() ||
            (activeIp.isNotBlank() && repo.isWebSocketConnectedTo(activeIp)) ||
            (nowMs - snapshot.updatedAtMs) < ttlMs
    }

    suspend fun isHostTrusted(
        repo: WifiMotorRepository,
        activeIp: String,
        activePort: Int,
        netSnap: LocalNetworkSnapshot = repo.inspectLocalNetwork()
    ): Boolean {
        if (repo.isBleConnectedAndAuthed()) return true
        if (activeIp.isNotBlank() && repo.isWebSocketConnectedTo(activeIp)) return true
        if (netSnap.isHotspotActive) return true
        return netSnap.hasLocalLan &&
            activeIp.isNotBlank() &&
            repo.isGenuineSmartKeyModule(activeIp, activePort, timeoutMs = 600)
    }

    fun isHardwareModeMismatch(isCarMode: Boolean, detectedVehicleType: String): Boolean {
        return (detectedVehicleType.equals("car", ignoreCase = true) && !isCarMode) ||
            (detectedVehicleType.equals("motor", ignoreCase = true) && isCarMode)
    }
}
