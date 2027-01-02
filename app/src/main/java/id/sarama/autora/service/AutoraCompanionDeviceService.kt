package id.sarama.autora.service

import android.companion.AssociationInfo
import android.companion.CompanionDeviceService
import android.companion.DevicePresenceEvent
import android.os.Build
import androidx.annotation.RequiresApi

/**
 * Menerima sinyal bangun dari OS Android 12+ (`CompanionDeviceManager`) begitu modul BLE kendaraan
 * masuk jangkauan Bluetooth, walau proses aplikasi sempat dihentikan oleh penghemat baterai.
 */
@RequiresApi(Build.VERSION_CODES.S)
class AutoraCompanionDeviceService : CompanionDeviceService() {

    @RequiresApi(Build.VERSION_CODES.BAKLAVA)
    override fun onDevicePresenceEvent(event: DevicePresenceEvent) {
        when (event.event) {
            DevicePresenceEvent.EVENT_BLE_APPEARED,
            DevicePresenceEvent.EVENT_BT_CONNECTED,
            DevicePresenceEvent.EVENT_SELF_MANAGED_APPEARED -> {
                runCatching { MotorDiscoveryService.start(applicationContext) }
            }
        }
    }

    @Deprecated("Deprecated in Android 16; kept for Android 12-15")
    @Suppress("DEPRECATION")
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onDeviceAppeared(associationInfo: AssociationInfo) {
        runCatching { MotorDiscoveryService.start(applicationContext) }
    }

    @Deprecated("Deprecated in Android 16; kept for Android 12-15")
    @Suppress("DEPRECATION")
    override fun onDeviceAppeared(address: String) {
        runCatching { MotorDiscoveryService.start(applicationContext) }
    }

    @Deprecated("Deprecated in Android 16; kept for Android 12-15")
    @Suppress("DEPRECATION")
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onDeviceDisappeared(associationInfo: AssociationInfo) {
        // Deteksi menjauh tetap ditangani langsung oleh firmware kendaraan dan service aktif.
    }

    @Deprecated("Deprecated in Android 16; kept for Android 12-15")
    @Suppress("DEPRECATION")
    override fun onDeviceDisappeared(address: String) {
        // Tidak ada aksi saat keluar jangkauan.
    }
}
