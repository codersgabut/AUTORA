package id.sarama.autora.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import id.sarama.autora.WifiMotorApp
import id.sarama.autora.data.MotorAction
import id.sarama.autora.data.VehicleMode
import id.sarama.autora.network.MotorAlertNotifier
import id.sarama.autora.network.MotorCommandResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Handles safe one-tap lock actions from high-priority notifications (e.g. Walk-Away Reminder).
 * Only ever sends LOCK / MODE AMAN commands — never unlocks or starts the engine.
 */
class NotificationQuickActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_LOCK_VEHICLE) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = (appContext as WifiMotorApp).repository
                val settings = repo.getSettingsOnce()
                val motor = repo.getSelectedMotorOnce()
                val isCarMode = VehicleMode.resolveEffective(
                    preferred = settings.vehicleMode,
                    motor = motor,
                    liveVehicleType = repo.liveSnapshot.value.detectedVehicleType,
                    deviceSerialFallback = settings.deviceSerial
                ) == VehicleMode.CAR
                val lockAction = if (isCarMode) MotorAction.CAR_MODE_AMAN else MotorAction.MODE_AMAN
                val res = repo.executeAction(
                    action = lockAction,
                    triggerHaptic = false,
                    allowMdnsFallback = true
                )
                if (res is MotorCommandResult.Success) {
                    MotorAlertNotifier.cancelWalkAwayAlert(appContext)
                }
            } catch (_: Throwable) {
                // Keep receiver resilient against transient background errors
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_LOCK_VEHICLE = "id.sarama.autora.action.NOTIF_LOCK_VEHICLE"
    }
}
