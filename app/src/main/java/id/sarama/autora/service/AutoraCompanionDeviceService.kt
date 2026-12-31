package id.sarama.autora.service

import android.companion.AssociationInfo
import android.companion.CompanionDeviceService
import android.os.Build
import androidx.annotation.RequiresApi

/**
 * Menerima sinyal bangun dari OS Android 12+ (`CompanionDeviceManager`) begitu modul BLE kendaraan
 * masuk jangkauan Bluetooth, walau proses aplikasi sempat dihentikan oleh penghemat baterai.
 */
@RequiresApi(Build.VERSION_CODES.S)
class AutoraCompanionDeviceService : CompanionDeviceService() {

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onDeviceAppeared(associationInfo: AssociationInfo) {
        runCatching { MotorDiscoveryService.start(applicationContext) }
    }

    @Suppress("DEPRECATION")
    override fun onDeviceAppeared(address: String) {
        runCatching { MotorDiscoveryService.start(applicationContext) }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onDeviceDisappeared(associationInfo: AssociationInfo) {
        // Deteksi menjauh tetap ditangani langsung oleh firmware kendaraan dan service aktif.
    }

    @Suppress("DEPRECATION")
    override fun onDeviceDisappeared(address: String) {
        // Tidak ada aksi saat keluar jangkauan.
    }
}
