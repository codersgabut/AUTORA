package id.sarama.autora.network

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * Klien BLE 5.0 GATT khusus modul Bikora V4.0 (ESP32-C3 SuperMini).
 * Menggunakan protokol Challenge-Response HMAC-SHA256 yang sama dengan WebSocket,
 * memungkinkan kendali penuh (Kontak, Starter, Jok, Mode Aman, Cari Motor) tanpa Hotspot HP.
 * Tidak pernah diaktifkan untuk modul WeMos D1 Mini (ESP8266).
 */
class MotorBleClient(private val context: Context) {

    companion object {
        const val BLE_HOST_LABEL = "BLE 5.0"
        val SERVICE_UUID: UUID = UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e")
        val CMD_CHAR_UUID: UUID = UUID.fromString("6e400002-b5a3-f393-e0a9-e50e24dcca9e")
        val STATUS_CHAR_UUID: UUID = UUID.fromString("6e400003-b5a3-f393-e0a9-e50e24dcca9e")
        private val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        fun decodeBleCommand(encodedCommand: String): String =
            encodedCommand.replace("%20", " ").trim()

        internal fun shouldAcceptScanDevice(devName: String?, expectedPrefix: String?): Boolean {
            if (expectedPrefix.isNullOrBlank()) return true
            if (devName.isNullOrBlank()) return false
            if (devName.startsWith(expectedPrefix, ignoreCase = true)) return true
            // Backward compatibility for existing modules flashed before Autora_ rename
            return expectedPrefix.equals("Autora_", ignoreCase = true) &&
                (devName.startsWith("Bikora_", ignoreCase = true) ||
                    devName.startsWith("SaramaCar_", ignoreCase = true))
        }

        internal class BleJsonFrameBuffer {
            private val buffer = StringBuilder()

            fun clear() {
                buffer.setLength(0)
            }

            fun appendAndDrain(chunk: String): List<String> {
                if (chunk.isEmpty()) return emptyList()
                buffer.append(chunk)
                if (buffer.length > 4096) {
                    val lastOpen = buffer.lastIndexOf("{")
                    if (lastOpen > 0) {
                        buffer.delete(0, lastOpen)
                    } else {
                        buffer.setLength(0)
                        return emptyList()
                    }
                }
                val complete = mutableListOf<String>()
                var scanStart = 0
                while (scanStart < buffer.length) {
                    val objStart = buffer.indexOf("{", scanStart)
                    if (objStart < 0) {
                        buffer.setLength(0)
                        scanStart = 0
                        break
                    }
                    var depth = 0
                    var inString = false
                    var escaped = false
                    var objEnd = -1
                    for (i in objStart until buffer.length) {
                        val ch = buffer[i]
                        if (escaped) {
                            escaped = false
                            continue
                        }
                        if (ch == '\\' && inString) {
                            escaped = true
                            continue
                        }
                        if (ch == '"') {
                            inString = !inString
                            continue
                        }
                        if (!inString) {
                            if (ch == '{') {
                                depth++
                            } else if (ch == '}') {
                                depth--
                                if (depth == 0) {
                                    objEnd = i
                                    break
                                }
                            }
                        }
                    }
                    if (objEnd >= objStart) {
                        complete.add(buffer.substring(objStart, objEnd + 1))
                        scanStart = objEnd + 1
                    } else {
                        scanStart = objStart
                        break
                    }
                }
                if (scanStart > 0) {
                    if (scanStart >= buffer.length) {
                        buffer.setLength(0)
                    } else {
                        buffer.delete(0, scanStart)
                    }
                }
                return complete
            }
        }

        fun computeHmacSha256HexUpperKey(serial: String, nonce: String): String =
            ProtocolAuthUtils.computeHmacSha256HexUpperKey(serial, nonce)

        internal fun shouldMatchBleStatusAck(
            expectedAck: String?,
            incomingAck: String?,
            supportsAckCorrelation: Boolean
        ): Boolean = when {
            expectedAck == null -> true
            supportsAckCorrelation -> incomingAck == expectedAck
            else -> incomingAck == null || incomingAck == expectedAck
        }
    }

    private val _events = MutableSharedFlow<WsModuleEvent>(
        replay = 0,
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events: SharedFlow<WsModuleEvent> = _events.asSharedFlow()

    private val lock = Any()
    private val connectMutex = Mutex()
    private val commandMutex = Mutex()
    private val incomingFrameBuffer = BleJsonFrameBuffer()
    @Volatile private var gatt: BluetoothGatt? = null
    @Volatile private var cmdChar: BluetoothGattCharacteristic? = null
    @Volatile private var activeSerial: String = ""
    private var pendingAuthDeferred: CompletableDeferred<Boolean>? = null
    private val bleAckCounter = java.util.concurrent.atomic.AtomicLong(1L)
    private var pendingCmdDeferred: CompletableDeferred<MotorCommandResult?>? = null
    private var pendingCmdAckId: String? = null
    private var bleSupportsAckCorrelation: Boolean = false
    private var pendingCmdStartedMs: Long = 0L

    @Volatile
    var isConnected: Boolean = false
        private set

    @Volatile
    var isAuthenticated: Boolean = false
        private set

    fun isBluetoothReady(): Boolean {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter = manager?.adapter ?: return false
        return adapter.isEnabled
    }

    fun hasBlePermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    /**
     * Memindai modul Bikora ESP32-C3 terdekat via BLE Service UUID lalu otomatis
     * menyambung dan melakukan autentikasi HMAC-SHA256.
     */
    @SuppressLint("MissingPermission")
    suspend fun scanAndConnect(
        serialNumber: String,
        timeoutMs: Long = 8500L,
        expectedNamePrefix: String? = null
    ): Boolean = connectMutex.withLock {
        if (isConnected && isAuthenticated) return@withLock true
        if (!isBluetoothReady() || !hasBlePermissions()) return@withLock false
        val serial = serialNumber.trim()
        if (serial.isBlank()) return@withLock false

        val inferredPrefix = expectedNamePrefix ?: when {
            serial.uppercase().startsWith("CAR") -> "Autora_"
            serial.uppercase().startsWith("SRM") -> "Autora_"
            else -> null
        }

        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return@withLock false
        val scanner = manager.adapter?.bluetoothLeScanner ?: return@withLock false

        val foundAddress = CompletableDeferred<String?>()
        var fallbackAddress: String? = null
        val scanCallback = object : ScanCallback() {
            private fun handleResult(result: ScanResult) {
                val addr = result.device?.address?.takeIf { it.isNotBlank() } ?: return
                val devName = result.scanRecord?.deviceName ?: runCatching { result.device?.name }.getOrNull()
                if (shouldAcceptScanDevice(devName, inferredPrefix)) {
                    foundAddress.complete(addr)
                } else if (devName.isNullOrBlank() && fallbackAddress == null) {
                    fallbackAddress = addr
                }
            }

            override fun onScanResult(callbackType: Int, result: ScanResult) {
                handleResult(result)
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { handleResult(it) }
            }

            override fun onScanFailed(errorCode: Int) {
                foundAddress.complete(null)
            }
        }

        val filters = listOf(
            ScanFilter.Builder()
                .setServiceUuid(ParcelUuid(SERVICE_UUID))
                .build()
        )
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        val scanTimeout = (timeoutMs * 4L / 10L).coerceIn(1800L, 3200L)
        val address = try {
            scanner.startScan(filters, settings, scanCallback)
            withTimeoutOrNull(scanTimeout) { foundAddress.await() } ?: fallbackAddress
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { scanner.stopScan(scanCallback) }
        }

        if (address.isNullOrBlank()) return@withLock false

        var ok = false
        try {
            disconnect()
            val authDeferred = CompletableDeferred<Boolean>()
            synchronized(lock) {
                pendingAuthDeferred = authDeferred
            }

            connectInternal(
                deviceAddress = address,
                serialNumber = serial,
                onStatusJson = { /* sudah diproses di handleIncomingBytes -> _events */ },
                onConnectionChanged = { connected, authed ->
                    if (connected && authed) {
                        authDeferred.complete(true)
                    } else if (!connected) {
                        authDeferred.complete(false)
                    }
                }
            )

            val authTimeout = (timeoutMs - scanTimeout).coerceAtLeast(6500L)
            ok = withTimeoutOrNull(authTimeout) { authDeferred.await() } == true
            ok
        } finally {
            if (!ok) {
                disconnect()
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(
        deviceAddress: String,
        serialNumber: String,
        onStatusJson: (String) -> Unit,
        onConnectionChanged: (connected: Boolean, authed: Boolean) -> Unit
    ) {
        if (!hasBlePermissions()) return
        disconnect()
        connectInternal(deviceAddress, serialNumber, onStatusJson, onConnectionChanged)
    }

    @SuppressLint("MissingPermission")
    private fun connectInternal(
        deviceAddress: String,
        serialNumber: String,
        onStatusJson: (String) -> Unit,
        onConnectionChanged: (connected: Boolean, authed: Boolean) -> Unit
    ) {
        if (!hasBlePermissions()) return
        activeSerial = serialNumber.trim()
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return
        val device = runCatching { manager.adapter?.getRemoteDevice(deviceAddress) }.getOrNull() ?: return

        synchronized(lock) {
            incomingFrameBuffer.clear()
        }
        val callback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                if (gatt !== g) return
                if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                    isConnected = true
                    isAuthenticated = false
                    synchronized(lock) {
                        incomingFrameBuffer.clear()
                        bleSupportsAckCorrelation = false
                    }
                    runCatching { g.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH) }
                    onConnectionChanged(true, false)
                    if (!g.requestMtu(512)) {
                        g.discoverServices()
                    }
                } else {
                    val wasConnected = isConnected || isAuthenticated
                    isConnected = false
                    isAuthenticated = false
                    cmdChar = null
                    gatt = null
                    runCatching { g.close() }
                    synchronized(lock) {
                        incomingFrameBuffer.clear()
                        bleSupportsAckCorrelation = false
                    }
                    failPendingDeferreds()
                    onConnectionChanged(false, false)
                    if (wasConnected) {
                        _events.tryEmit(WsModuleEvent.Disconnected("Koneksi Bluetooth terputus"))
                    }
                }
            }

            override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) {
                if (gatt !== g) return
                g.discoverServices()
            }

            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                if (gatt !== g) return
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    failPendingDeferreds()
                    return
                }
                val svc = g.getService(SERVICE_UUID) ?: run {
                    failPendingDeferreds()
                    return
                }
                cmdChar = svc.getCharacteristic(CMD_CHAR_UUID)
                val statusChar = svc.getCharacteristic(STATUS_CHAR_UUID) ?: run {
                    failPendingDeferreds()
                    return
                }
                g.setCharacteristicNotification(statusChar, true)
                val cccd = statusChar.getDescriptor(CCCD_UUID) ?: run {
                    failPendingDeferreds()
                    return
                }
                val writeStarted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    g.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == BluetoothStatusCodes.SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    @Suppress("DEPRECATION")
                    g.writeDescriptor(cccd)
                }
                if (!writeStarted) {
                    failPendingDeferreds()
                }
            }

            override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
                if (gatt !== g) return
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    writeRaw("hello")
                } else {
                    failPendingDeferreds()
                }
            }

            override fun onCharacteristicChanged(
                g: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray
            ) {
                if (gatt !== g) return
                handleIncomingBytes(value, onStatusJson, onConnectionChanged)
            }

            @Deprecated("Deprecated in API 33")
            override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                if (gatt !== g) return
                @Suppress("DEPRECATION")
                val value = characteristic.value ?: return
                handleIncomingBytes(value, onStatusJson, onConnectionChanged)
            }
        }
        gatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
        } else {
            device.connectGatt(context, false, callback)
        }
    }

    private fun handleIncomingBytes(
        bytes: ByteArray,
        onStatusJson: (String) -> Unit,
        onConnectionChanged: (connected: Boolean, authed: Boolean) -> Unit
    ) {
        val chunk = String(bytes, Charsets.UTF_8)
        if (chunk.isEmpty()) return
        val completeFrames = synchronized(lock) {
            incomingFrameBuffer.appendAndDrain(chunk)
        }
        for (text in completeFrames) {
            val parsed = runCatching { SimpleJsonParser.parse(text) as? Map<*, *> }.getOrNull() ?: continue
            val type = parsed["type"]?.toString()
            if (type == "challenge") {
                val nonce = parsed["nonce"]?.toString().orEmpty()
                if (nonce.isNotBlank() && activeSerial.isNotBlank()) {
                    val hmacHex = computeHmacSha256HexUpperKey(activeSerial, nonce)
                    writeRaw("auth:$hmacHex")
                }
                continue
            }
        if (type == "error") {
            val errCode = parsed["code"]?.toString()?.trim().orEmpty()
            val errMsg = parsed["message"]?.toString()?.takeIf { it.isNotBlank() }
                ?: parsed["msg"]?.toString()?.takeIf { it.isNotBlank() }
                ?: errCode.takeIf { it.isNotBlank() }
                ?: "Perintah ditolak oleh perangkat via BLE."
            val statusCode = when {
                errCode.contains("auth", ignoreCase = true) ||
                    errCode.contains("unauth", ignoreCase = true) ||
                    errCode.contains("hmac", ignoreCase = true) -> 401
                errCode.contains("rate", ignoreCase = true) ||
                    errCode.contains("busy", ignoreCase = true) ||
                    errCode.contains("limit", ignoreCase = true) -> 429
                else -> 400
            }
            val cmdDeferredToFail = synchronized(lock) {
                if (statusCode == 401 || statusCode == 403) {
                    isAuthenticated = false
                }
                pendingAuthDeferred?.complete(false)
                pendingAuthDeferred = null
                val d = pendingCmdDeferred
                pendingCmdDeferred = null
                pendingCmdAckId = null
                d
            }
            cmdDeferredToFail?.complete(
                MotorCommandResult.Failure(
                    message = errMsg,
                    statusCode = statusCode
                )
            )
            continue
        }
            if (type == "status") {
                val newlyAuthed = !isAuthenticated
                if (newlyAuthed) {
                    isAuthenticated = true
                    synchronized(lock) {
                        pendingAuthDeferred?.complete(true)
                        pendingAuthDeferred = null
                    }
                    onConnectionChanged(true, true)
                    _events.tryEmit(WsModuleEvent.Connected(BLE_HOST_LABEL, 0))
                }

                val parsedPush = ModuleTelemetryParser.parseStatusPush(
                    jsonObj = parsed,
                    rawPayload = text,
                    ip = BLE_HOST_LABEL,
                    wsPort = 0,
                    bleConnectedOverride = true
                )

                val incomingAckId = (parsed["ackId"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
                val incomingProtoVer = (parsed["protoVer"] as? Number)?.toInt() ?: 0
                val cmdDeferredToComplete: Pair<CompletableDeferred<MotorCommandResult?>, Long>? =
                    synchronized(lock) {
                        if (incomingAckId != null || incomingProtoVer >= 2) {
                            bleSupportsAckCorrelation = true
                        }
                        val d = pendingCmdDeferred
                        val expectedAck = pendingCmdAckId
                        val matches = shouldMatchBleStatusAck(expectedAck, incomingAckId, bleSupportsAckCorrelation)
                        if (d != null && matches) {
                            pendingCmdDeferred = null
                            pendingCmdAckId = null
                            d to (SystemClock.elapsedRealtime() - pendingCmdStartedMs).coerceAtLeast(1L)
                        } else {
                            null
                        }
                    }
                cmdDeferredToComplete?.let { (deferred, latencyMs) ->
                    deferred.complete(
                        MotorCommandResult.Success(
                            statusCode = 200,
                            body = parsedPush.statusCode.ifBlank { text },
                            parsedStatus = parsedPush.statusPush.parsedStatus,
                            latencyMs = latencyMs,
                            url = "ble://$BLE_HOST_LABEL",
                            rawBody = text
                        )
                    )
                }

                _events.tryEmit(parsedPush.statusPush)
                onStatusJson(text)
                continue
            }

            if (parsed["signal"]?.toString().equals("handshake", ignoreCase = true)) {
                val handshake = EspHandshakeParser.detectAndParseJson(text)
                if (handshake != null) {
                    val hsProtoVer = (parsed["protoVer"] as? Number)?.toInt() ?: 0
                    val cmdDeferredToComplete: Pair<CompletableDeferred<MotorCommandResult?>, Long>? =
                        synchronized(lock) {
                            if (hsProtoVer >= 2) {
                                bleSupportsAckCorrelation = true
                            }
                            val d = pendingCmdDeferred
                            if (d != null) {
                                pendingCmdDeferred = null
                                pendingCmdAckId = null
                                d to (SystemClock.elapsedRealtime() - pendingCmdStartedMs).coerceAtLeast(1L)
                            } else {
                                null
                            }
                        }
                    cmdDeferredToComplete?.let { (deferred, latencyMs) ->
                        deferred.complete(
                            MotorCommandResult.Success(
                                statusCode = 200,
                                body = "Perangkat dikenali (${handshake.features.size} fitur)",
                                parsedStatus = null,
                                latencyMs = latencyMs,
                                url = "ble://$BLE_HOST_LABEL",
                                rawBody = text,
                                parsedHandshake = handshake
                            )
                        )
                    }
                    _events.tryEmit(WsModuleEvent.HandshakePush(config = handshake, rawPayload = text))
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun sendCommand(command: String): Boolean {
        if (!isConnected || !isAuthenticated) return false
        return writeRaw(decodeBleCommand(command))
    }

    /**
     * Mengirim perintah kendali via BLE 5.0 GATT dan menunggu push status balasan dari ESP32-C3.
     */
    @SuppressLint("MissingPermission")
    suspend fun sendCommandAndAwaitStatus(
        encodedCommand: String,
        timeoutMs: Long = 2200L
    ): MotorCommandResult? = commandMutex.withLock {
        if (!isConnected || !isAuthenticated) return@withLock null
        val decoded = decodeBleCommand(encodedCommand)
        if (decoded.isBlank()) return@withLock null
        val attachAck = !decoded.equals("sistem/info", ignoreCase = true)
        val ackId = if (attachAck) "b${bleAckCounter.getAndIncrement()}" else null
        val wirePayload = if (ackId != null) "$decoded|$ackId" else decoded

        val deferred = CompletableDeferred<MotorCommandResult?>()
        synchronized(lock) {
            pendingCmdDeferred?.complete(null)
            pendingCmdDeferred = deferred
            pendingCmdAckId = ackId
            pendingCmdStartedMs = SystemClock.elapsedRealtime()
        }

        if (!writeRaw(wirePayload)) {
            synchronized(lock) {
                if (pendingCmdDeferred === deferred) {
                    pendingCmdDeferred = null
                    pendingCmdAckId = null
                }
            }
            return@withLock null
        }

        try {
            withTimeoutOrNull(timeoutMs) { deferred.await() }
        } finally {
            synchronized(lock) {
                if (pendingCmdDeferred === deferred) {
                    pendingCmdDeferred = null
                    pendingCmdAckId = null
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun writeRaw(payload: String): Boolean {
        if (!hasBlePermissions()) return false
        val g = gatt ?: return false
        val c = cmdChar ?: return false
        val bytes = payload.toByteArray(Charsets.UTF_8)
        val supportsDefaultWrite = (c.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
        val writeType = if (supportsDefaultWrite) {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            g.writeCharacteristic(c, bytes, writeType) ==
                android.bluetooth.BluetoothStatusCodes.SUCCESS
        } else {
            @Suppress("DEPRECATION")
            c.writeType = writeType
            @Suppress("DEPRECATION")
            c.value = bytes
            @Suppress("DEPRECATION")
            g.writeCharacteristic(c)
        }
    }

    private fun failPendingDeferreds() {
        synchronized(lock) {
            pendingAuthDeferred?.complete(false)
            pendingAuthDeferred = null
            pendingCmdDeferred?.complete(null)
            pendingCmdDeferred = null
            pendingCmdAckId = null
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        isConnected = false
        isAuthenticated = false
        cmdChar = null
        synchronized(lock) {
            incomingFrameBuffer.clear()
            bleSupportsAckCorrelation = false
        }
        failPendingDeferreds()
        val activeGatt = gatt
        gatt = null
        runCatching { activeGatt?.disconnect() }
        runCatching { activeGatt?.close() }
    }
}
