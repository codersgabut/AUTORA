package id.sarama.autora.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Menyalakan ulang layanan Keyless & koneksi otomatis setelah HP restart atau aplikasi diperbarui.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            runCatching { MotorDiscoveryService.start(context.applicationContext) }
        }
    }
}
