package com.sarama.autora.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.sarama.autora.MainActivity
import com.sarama.autora.R
import com.sarama.autora.WifiMotorApp
import com.sarama.autora.data.LiveMotorButtonSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MotorWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = (context.applicationContext as WifiMotorApp).repository
                val motor = repo.getSelectedMotorOnce()
                val settings = repo.getSettingsOnce()
                val title = motor?.name ?: context.getString(R.string.widget_title)
                val ipLabel = motor?.ipAddress?.takeIf { it.isNotBlank() } ?: settings.activeIp
                val activeSerial = motor?.serialNumber?.takeIf { it.isNotBlank() } ?: settings.deviceSerial
                val snap = repo.liveSnapshot.value
                val isCarMode = com.sarama.autora.data.VehicleMode.resolveEffective(
                    preferred = settings.vehicleMode,
                    motor = motor,
                    liveVehicleType = snap.detectedVehicleType,
                    deviceSerialFallback = settings.deviceSerial
                ) == com.sarama.autora.data.VehicleMode.CAR
                val showSeat = !isCarMode && (motor?.hasSeatActuator ?: false)

                updateWidgetIds(
                    context = context,
                    appWidgetManager = appWidgetManager,
                    appWidgetIds = appWidgetIds,
                    title = title,
                    ipLabel = ipLabel,
                    showSeatButton = showSeat,
                    snapshot = snap,
                    isCarMode = isCarMode
                )

                // Ensure live WebSocket stream is connected only when Hotspot is active or host identity is verified via /setup/info.
                val netSnap = repo.inspectLocalNetwork()
                val activePort = motor?.port ?: settings.activePort
                if (settings.autoReconnectEnabled &&
                    activeSerial.trim().length >= 6 &&
                    ipLabel.isNotBlank() &&
                    !repo.isWebSocketConnectedTo(ipLabel) &&
                    netSnap.hasLocalLan &&
                    (netSnap.isHotspotActive || repo.isGenuineSmartKeyModule(ipLabel, activePort, timeoutMs = 600))
                ) {
                    repo.connectWebSocket(ip = ipLabel, serialNumber = activeSerial.trim())
                }
            } catch (_: Throwable) {
                // Abaikan error transien agar refresh widget tidak memicu crash proses
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun hasActiveWidgets(context: Context): Boolean {
            val manager = runCatching { AppWidgetManager.getInstance(context) }.getOrNull() ?: return false
            val ids = runCatching {
                manager.getAppWidgetIds(ComponentName(context, MotorWidgetProvider::class.java))
            }.getOrNull() ?: return false
            return ids.isNotEmpty()
        }

        fun updateAllWidgetsNow(
            context: Context,
            title: String,
            ipLabel: String,
            showSeatButton: Boolean,
            snapshot: LiveMotorButtonSnapshot,
            isCarMode: Boolean = false,
            overrideStatusText: String? = null,
            overrideStatusColor: Int? = null
        ) {
            val manager = runCatching { AppWidgetManager.getInstance(context) }.getOrNull() ?: return
            val ids = runCatching {
                manager.getAppWidgetIds(ComponentName(context, MotorWidgetProvider::class.java))
            }.getOrNull() ?: return
            if (ids.isEmpty()) return

            updateWidgetIds(
                context = context,
                appWidgetManager = manager,
                appWidgetIds = ids,
                title = title,
                ipLabel = ipLabel,
                showSeatButton = showSeatButton,
                snapshot = snapshot,
                isCarMode = isCarMode,
                overrideStatusText = overrideStatusText,
                overrideStatusColor = overrideStatusColor
            )
        }

        private fun updateWidgetIds(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            title: String,
            ipLabel: String,
            showSeatButton: Boolean,
            snapshot: LiveMotorButtonSnapshot,
            isCarMode: Boolean = false,
            overrideStatusText: String? = null,
            overrideStatusColor: Int? = null
        ) {
            val hasLiveState = snapshot.updatedAtMs > 0L
            val isModeAman = hasLiveState && snapshot.lockModeAman && !snapshot.ignitionOn
            val runningLabel = if (isCarMode) "Mobil Hidup" else "Mesin Hidup"
            val (defaultText, defaultColor) = when {
                !hasLiveState -> "Siap Terhubung" to ContextCompat.getColor(context, R.color.widget_info)
                snapshot.ignitionOn && snapshot.engineStartedInCycle -> runningLabel to ContextCompat.getColor(context, R.color.widget_safe_accent)
                snapshot.ignitionOn -> "Kontak Menyala" to ContextCompat.getColor(context, R.color.widget_warning)
                snapshot.lockModeAman -> "Mode Aman" to ContextCompat.getColor(context, R.color.widget_safe_accent)
                else -> "Mode Normal" to ContextCompat.getColor(context, R.color.widget_info)
            }
            val finalStatus = overrideStatusText ?: defaultText
            val finalColor = overrideStatusColor ?: defaultColor

            appWidgetIds.forEach { widgetId ->
                updateSingleWidgetView(
                    context = context,
                    appWidgetManager = appWidgetManager,
                    appWidgetId = widgetId,
                    title = title,
                    status = finalStatus,
                    statusColor = finalColor,
                    isModeAman = isModeAman,
                    showSeatButton = showSeatButton
                )
            }
        }

        private fun updateSingleWidgetView(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            title: String,
            status: String,
            statusColor: Int,
            isModeAman: Boolean,
            showSeatButton: Boolean
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_motor_control).apply {
                setTextViewText(R.id.widget_motor_name, title)
                setTextViewText(R.id.widget_status_text, status)
                setTextColor(R.id.widget_status_text, statusColor)
                setViewVisibility(R.id.widget_btn_seat, if (showSeatButton) View.VISIBLE else View.GONE)

                // Dynamic Mode Aman / Mode Normal button state
                setInt(
                    R.id.widget_btn_security,
                    "setBackgroundResource",
                    if (isModeAman) R.drawable.bg_widget_btn_safe else R.drawable.bg_widget_btn_dark
                )
                setImageViewResource(
                    R.id.widget_security_icon,
                    if (isModeAman) R.drawable.ic_widget_shield_safe else R.drawable.ic_widget_shield_normal
                )
                setTextViewText(
                    R.id.widget_security_label,
                    context.getString(if (isModeAman) R.string.widget_mode_aman else R.string.widget_mode_normal)
                )
                setTextColor(
                    R.id.widget_security_label,
                    ContextCompat.getColor(
                        context,
                        if (isModeAman) R.color.widget_on_safe else R.color.widget_on_surface_variant
                    )
                )

                val launchIntent = PendingIntent.getActivity(
                    context,
                    100,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                setOnClickPendingIntent(R.id.widget_header, launchIntent)
                setOnClickPendingIntent(R.id.widget_motor_name, launchIntent)

                setOnClickPendingIntent(
                    R.id.widget_btn_on,
                    actionPendingIntent(context, MotorWidgetActionReceiver.ACTION_IGNITION_ON, 101)
                )
                setOnClickPendingIntent(
                    R.id.widget_btn_off,
                    actionPendingIntent(context, MotorWidgetActionReceiver.ACTION_IGNITION_OFF, 102)
                )
                setOnClickPendingIntent(
                    R.id.widget_btn_starter,
                    actionPendingIntent(context, MotorWidgetActionReceiver.ACTION_STARTER, 103)
                )
                setOnClickPendingIntent(
                    R.id.widget_btn_seat,
                    actionPendingIntent(context, MotorWidgetActionReceiver.ACTION_SEAT, 104)
                )
                setOnClickPendingIntent(
                    R.id.widget_btn_security,
                    actionPendingIntent(context, MotorWidgetActionReceiver.ACTION_TOGGLE_SECURITY, 105)
                )
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun actionPendingIntent(
            context: Context,
            action: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, MotorWidgetActionReceiver::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }
    }
}
