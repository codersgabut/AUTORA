package id.sarama.autora.service

import android.bluetooth.le.ScanFilter
import android.companion.AssociationInfo
import android.companion.AssociationRequest
import android.companion.BluetoothLeDeviceFilter
import android.companion.CompanionDeviceManager
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.os.Build

/**
 * Pembantu integrasi resmi Android 12+ `CompanionDeviceManager` agar chip Bluetooth OS membangunkan
 * Autora secara otomatis ketika kendaraan masuk jangkauan.
 */
object CompanionPresenceManager {

    fun isSupported(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_COMPANION_DEVICE_SETUP)
    }

    fun isAssociated(context: Context, macAddress: String?): Boolean {
        if (!isSupported(context)) return false
        val mac = macAddress?.trim()?.takeIf { it.isNotBlank() } ?: return false
        val cdm = context.getSystemService(Context.COMPANION_DEVICE_SERVICE) as? CompanionDeviceManager
            ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                cdm.myAssociations.any { info ->
                    info.deviceMacAddress?.toString().equals(mac, ignoreCase = true)
                }
            }.getOrDefault(false)
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                cdm.associations.any { it.equals(mac, ignoreCase = true) }
            }.getOrDefault(false)
        }
    }

    fun ensureObservingPresence(context: Context, macAddress: String?) {
        if (!isSupported(context)) return
        val mac = macAddress?.trim()?.takeIf { it.isNotBlank() } ?: return
        if (!isAssociated(context, mac)) return
        val cdm = context.getSystemService(Context.COMPANION_DEVICE_SERVICE) as? CompanionDeviceManager
            ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            @Suppress("DEPRECATION")
            runCatching { cdm.startObservingDevicePresence(mac) }
        }
    }

    fun requestAssociation(
        context: Context,
        macAddress: String,
        onIntentSender: (IntentSender) -> Unit,
        onAlreadyAssociated: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        if (!isSupported(context)) {
            onFailure("Perangkat ini belum mendukung bangun otomatis Bluetooth OS.")
            return
        }
        val cleanMac = macAddress.trim().uppercase()
        if (cleanMac.isBlank()) {
            onFailure("Hubungkan kendaraan melalui Bluetooth minimal sekali terlebih dahulu.")
            return
        }
        if (isAssociated(context, cleanMac)) {
            ensureObservingPresence(context, cleanMac)
            onAlreadyAssociated()
            return
        }
        val cdm = context.getSystemService(Context.COMPANION_DEVICE_SERVICE) as? CompanionDeviceManager
        if (cdm == null) {
            onFailure("Layanan perangkat pendamping tidak tersedia di ponsel ini.")
            return
        }

        val scanFilter = runCatching {
            ScanFilter.Builder().setDeviceAddress(cleanMac).build()
        }.getOrElse {
            onFailure("Alamat Bluetooth kendaraan tidak valid.")
            return
        }
        val deviceFilter = BluetoothLeDeviceFilter.Builder()
            .setScanFilter(scanFilter)
            .build()
        val request = AssociationRequest.Builder()
            .addDeviceFilter(deviceFilter)
            .setSingleDevice(true)
            .build()

        val callback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            object : CompanionDeviceManager.Callback() {
                override fun onAssociationPending(intentSender: IntentSender) {
                    onIntentSender(intentSender)
                }

                override fun onAssociationCreated(associationInfo: AssociationInfo) {
                    ensureObservingPresence(context, cleanMac)
                    onAlreadyAssociated()
                }

                override fun onFailure(error: CharSequence?) {
                    onFailure(error?.toString()?.takeIf { it.isNotBlank() } ?: "Gagal mengaktifkan perangkat pendamping.")
                }
            }
        } else {
            object : CompanionDeviceManager.Callback() {
                @Deprecated("Deprecated in API 33")
                override fun onDeviceFound(chooserLauncher: IntentSender) {
                    onIntentSender(chooserLauncher)
                }

                override fun onFailure(error: CharSequence?) {
                    onFailure(error?.toString()?.takeIf { it.isNotBlank() } ?: "Gagal mengaktifkan perangkat pendamping.")
                }
            }
        }

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                cdm.associate(request, context.mainExecutor, callback)
            } else {
                @Suppress("DEPRECATION")
                cdm.associate(request, callback, null)
            }
        }.onFailure { err ->
            onFailure(err.message ?: "Tidak dapat memulai pemasangan perangkat pendamping.")
        }
    }
}
