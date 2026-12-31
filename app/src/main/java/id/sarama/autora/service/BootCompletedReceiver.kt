package id.sarama.autora.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import id.sarama.autora.WifiMotorApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Menyalakan ulang layanan Keyless & koneksi otomatis setelah HP restart atau aplikasi diperbarui.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val appContext = context.applicationContext
            val app = appContext as? WifiMotorApp ?: return
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val shouldStart = withTimeoutOrNull(4_000L) {
                        app.repository.getAllMotorsOnce().isNotEmpty() ||
                            app.repository.getSettingsOnce().deviceSerial.isNotBlank()
                    } ?: false
                    if (shouldStart) {
                        runCatching { MotorDiscoveryService.start(appContext) }
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
