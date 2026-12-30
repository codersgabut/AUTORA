package id.sarama.autora.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import id.sarama.autora.WifiMotorApp
import id.sarama.autora.data.MotorAction
import id.sarama.autora.network.MotorCommandResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Quick Settings Tile in the Android notification pull-down shade.
 * Allows starting (langsung%20hidup) or shutting off (s1off) the motorcycle in one tap
 * without opening the app or enabling the floating overlay.
 */
class MotorQuickTileService : TileService() {

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> }
    )
    private var listenJob: kotlinx.coroutines.Job? = null
    private val isClickInFlight = AtomicBoolean(false)
    @Volatile private var lastTileClickAtMs = 0L

    override fun onStartListening() {
        super.onStartListening()
        if (qsTile == null) return
        listenJob?.cancel()
        listenJob = scope.launch {
            try {
            val repo = (application as WifiMotorApp).repository
            val settings = repo.getSettingsOnce()
            val motor = repo.getSelectedMotorOnce()
            val activeSerial = motor?.serialNumber?.takeIf { it.isNotBlank() } ?: settings.deviceSerial

            if (activeSerial.trim().length < 6) {
                withContext(Dispatchers.Main) {
                    val tile = qsTile ?: return@withContext
                    tile.state = Tile.STATE_INACTIVE
                    tile.label = "Autora"
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        tile.subtitle = "Atur Kode Perangkat"
                    }
                    tile.updateTile()
                }
                return@launch
            }

            val netSnap = repo.inspectLocalNetwork()
            val bleAuthed = repo.isBleConnectedAndAuthed()
            val activeIp = motor?.ipAddress?.takeIf { it.isNotBlank() } ?: settings.activeIp
            val activePort = motor?.port ?: settings.activePort
            val canProbeSavedHost = bleAuthed || (
                netSnap.hasLocalLan && (
                    netSnap.isHotspotActive ||
                        (activeIp.isNotBlank() && repo.isWebSocketConnectedTo(activeIp)) ||
                        (activeIp.isNotBlank() && repo.isGenuineSmartKeyModule(activeIp, activePort, timeoutMs = 600))
                    )
                )
            if (!canProbeSavedHost) {
                withContext(Dispatchers.Main) {
                    val tile = qsTile ?: return@withContext
                    tile.state = Tile.STATE_INACTIVE
                    tile.label = "Autora"
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        tile.subtitle = "Belum terhubung"
                    }
                    tile.updateTile()
                }
                return@launch
            }

            val result = repo.executeAction(
                action = MotorAction.STATUS,
                triggerHaptic = false,
                allowMdnsFallback = netSnap.isHotspotActive || bleAuthed
            )
            val snapBefore = repo.liveSnapshot.value
            val isCarMode = id.sarama.autora.data.VehicleMode.resolveEffective(
                preferred = settings.vehicleMode,
                motor = motor,
                liveVehicleType = snapBefore.detectedVehicleType,
                deviceSerialFallback = settings.deviceSerial
            ) == id.sarama.autora.data.VehicleMode.CAR
            withContext(Dispatchers.Main) {
                val tile = qsTile ?: return@withContext
                when (result) {
                    is MotorCommandResult.Success -> {
                        val parsed = result.parsedStatus
                        val isAlarmTriggered = parsed?.triggerAlertVibration == true
                        val isIgnitionOn = parsed?.alarmHidesState != true && parsed?.ignitionOn == true
                        val isLockedAman = parsed?.alarmHidesState == true || parsed?.lockModeAman == true
                        tile.state = if (isIgnitionOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                        tile.label = when {
                            isAlarmTriggered -> "Alarm Aktif"
                            isIgnitionOn -> if (isCarMode) "Mobil Hidup" else "Motor Hidup"
                            isLockedAman -> "Mode Aman"
                            else -> "Autora"
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            tile.subtitle = when {
                                isAlarmTriggered -> "Periksa Kendaraan!"
                                isIgnitionOn -> "Ketuk: Matikan"
                                isLockedAman -> "Terkunci Aman"
                                else -> "Ketuk: Hidupkan"
                            }
                        }
                    }
                    is MotorCommandResult.Failure -> {
                        tile.state = Tile.STATE_INACTIVE
                        tile.label = "Autora"
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            tile.subtitle = result.toShortStatusMessage("Belum terhubung")
                        }
                    }
                }
                tile.updateTile()
            }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Abaikan error sementara saat panel cepat dibuka
            }
        }
    }

    override fun onStopListening() {
        super.onStopListening()
        listenJob?.cancel()
        listenJob = null
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) {
            unlockAndRun { executeTileClick() }
        } else {
            executeTileClick()
        }
    }

    private fun executeTileClick() {
        val nowMs = System.currentTimeMillis()
        if (isClickInFlight.get() || (nowMs - lastTileClickAtMs) < 900L) return
        if (!isClickInFlight.compareAndSet(false, true)) return
        lastTileClickAtMs = nowMs

        val initialTile = qsTile ?: run {
            isClickInFlight.set(false)
            return
        }

        val repo = (application as WifiMotorApp).repository
        val snap = repo.liveSnapshot.value
        val snapFresh = snap.updatedAtMs > 0L && (nowMs - snap.updatedAtMs) < 30_000L
        val currentlyOn = initialTile.state == Tile.STATE_ACTIVE || (snapFresh && snap.ignitionOn)
        val previousState = initialTile.state

        if (currentlyOn && !id.sarama.autora.widget.MotorWidgetActionReceiver.confirmStopTap("tile", nowMs)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                initialTile.subtitle = "Ketuk lagi: mesin mati"
                initialTile.updateTile()
            }
            isClickInFlight.set(false)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            initialTile.subtitle = "Mengirim..."
            initialTile.updateTile()
        }

        scope.launch {
            try {
                val settings = repo.getSettingsOnce()
                val motor = repo.getSelectedMotorOnce()
                val isCarMode = id.sarama.autora.data.VehicleMode.resolveEffective(
                    preferred = settings.vehicleMode,
                    motor = motor,
                    liveVehicleType = snap.detectedVehicleType,
                    deviceSerialFallback = settings.deviceSerial
                ) == id.sarama.autora.data.VehicleMode.CAR
                val startAction = if (isCarMode) MotorAction.CAR_ENGINE_START else MotorAction.DIRECT_START
                val stopAction = if (isCarMode) MotorAction.CAR_ENGINE_STOP else MotorAction.IGNITION_OFF
                val actionToSend = if (currentlyOn) stopAction else startAction
                val isStarting = actionToSend == startAction
                val activeLabel = if (isCarMode) "Mobil Hidup" else "Motor Hidup"
                val activeSerial = motor?.serialNumber?.takeIf { it.isNotBlank() } ?: settings.deviceSerial
                if (activeSerial.trim().length < 6) {
                    withContext(Dispatchers.Main) {
                        val tile = qsTile ?: return@withContext
                        tile.state = Tile.STATE_INACTIVE
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            tile.subtitle = "Atur Kode Perangkat"
                        }
                        tile.updateTile()
                    }
                    return@launch
                }
                if (BackgroundCommandGuard.isHardwareModeMismatch(isCarMode, snap.detectedVehicleType)) {
                    withContext(Dispatchers.Main) {
                        val tile = qsTile ?: return@withContext
                        tile.state = previousState
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            tile.subtitle = "Mode tidak cocok"
                        }
                        tile.updateTile()
                    }
                    return@launch
                }

                if (isStarting && motor?.isManualTransmission == true) {
                    withContext(Dispatchers.Main) {
                        val tile = qsTile ?: return@withContext
                        tile.state = previousState
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            tile.subtitle = "Manual: Pakai Kokpit"
                        }
                        tile.updateTile()
                    }
                    return@launch
                }

                if (isStarting &&
                    (settings.fingerprintMotorControlEnabled || (settings.requireAppPin && settings.hasAnyAppLockCredential))
                ) {
                    withContext(Dispatchers.Main) {
                        val tile = qsTile ?: return@withContext
                        tile.state = previousState
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            tile.subtitle = if (settings.fingerprintMotorControlEnabled) {
                                "Gunakan Sidik Jari di Aplikasi"
                            } else {
                                "Buka Kunci di Aplikasi"
                            }
                        }
                        tile.updateTile()
                    }
                    return@launch
                }

                val activeIp = motor?.ipAddress?.takeIf { it.isNotBlank() } ?: settings.activeIp
                val activePort = motor?.port ?: settings.activePort
                val latestSnap = repo.liveSnapshot.value
                val latestFresh = BackgroundCommandGuard.isSnapshotFresh(
                    repo = repo,
                    activeIp = activeIp,
                    snapshot = latestSnap
                )
                if (isStarting &&
                    latestFresh &&
                    latestSnap.ignitionOn &&
                    latestSnap.engineStartedInCycle
                ) {
                    withContext(Dispatchers.Main) {
                        val tile = qsTile ?: return@withContext
                        tile.state = Tile.STATE_ACTIVE
                        tile.label = activeLabel
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            tile.subtitle = "Mesin sudah hidup"
                        }
                        tile.updateTile()
                    }
                    return@launch
                }

                val canSendDirect = BackgroundCommandGuard.isHostTrusted(
                    repo = repo,
                    activeIp = activeIp,
                    activePort = activePort
                )
                if (!canSendDirect) {
                    withContext(Dispatchers.Main) {
                        val tile = qsTile ?: return@withContext
                        tile.state = previousState
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            tile.subtitle = "Perangkat tidak ditemukan"
                        }
                        tile.updateTile()
                    }
                    return@launch
                }

                val result = repo.executeAction(
                    action = actionToSend,
                    triggerHaptic = true,
                    allowMdnsFallback = true
                )
                withContext(Dispatchers.Main) {
                    val tile = qsTile ?: return@withContext
                    when (result) {
                        is MotorCommandResult.Success -> {
                            val newOn = result.parsedStatus?.ignitionOn ?: isStarting
                            tile.state = if (newOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                            tile.label = if (newOn) activeLabel else "Autora"
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                tile.subtitle = if (newOn) "Kontak Aktif" else "Kontak Mati"
                            }
                        }
                        is MotorCommandResult.Failure -> {
                            // Preserve prior state so retrying a failed IGNITION_OFF never flips to DIRECT_START!
                            tile.state = previousState
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                tile.subtitle = result.toShortStatusMessage("Gagal — ketuk ulang")
                            }
                        }
                    }
                    tile.updateTile()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                withContext(Dispatchers.Main) {
                    runCatching {
                        val tile = qsTile ?: return@runCatching
                        tile.state = previousState
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            tile.subtitle = "Gagal — ketuk ulang"
                        }
                        tile.updateTile()
                    }
                }
            } finally {
                isClickInFlight.set(false)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        listenJob?.cancel()
        scope.cancel()
    }
}
