package id.sarama.autora.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

/**
 * Penghemat baterai HP bisa menutup aplikasi di latar belakang. Sambungan ke kendaraan ikut putus, dan modul mengira
 * pemiliknya hilang.
 */
internal object BatteryExemption {
    private const val PREFS = "autora_battery_exemption"
    private const val KEY_ASKED = "asked"

    fun isExempt(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun shouldAsk(context: Context): Boolean = !isExempt(context) &&
        !context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ASKED, false)

    fun markAsked(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ASKED, true).apply()
    }

    @SuppressLint("BatteryLife") // Aplikasi menjaga sambungan ke perangkat pendamping (modul kendaraan)
    fun request(context: Context) {
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(direct) }.onFailure {
            val list = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(list) }
        }
    }
}

@Composable
internal fun BatteryExemptionDialog(onAllow: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Izinkan Autora tetap berjalan?") },
        text = {
            Text(
                "Penghemat baterai ponsel bisa menutup Autora saat layar mati. Sambungan ke kendaraan lalu putus, " +
                    "dan perangkat mengira Anda tidak ada. Pilih Izinkan supaya sambungan tetap terjaga."
            )
        },
        confirmButton = {
            Button(onClick = onAllow, modifier = Modifier.testTag("battery_exemption_allow")) { Text("Izinkan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Nanti") } }
    )
}
