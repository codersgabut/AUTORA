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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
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
 * memungkinkan kendali penuh (Kontak, Starter, Mode Aman, Cari Motor) tanpa Hotspot HP.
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

        internal data class BleCandidate(val address: String, val rssi: Int, val nameMatches: Boolean)

        /**
         * Semua modul (motor & mobil, milik sendiri maupun tetangga) memakai nama Autora_XXXX, jadi nama saja tidak
         * cukup untuk memilih. Urutan: alamat yang pernah berhasil untuk Kode ini, lalu yang bukan milik Kode lain,
         * lalu nama cocok, lalu sinyal terkuat. Alamat yang baru saja menolak Kode ini dilewati agar modulnya tidak terkunci.
         */
        internal fun orderCandidates(
            found: Collection<BleCandidate>,
            knownAddress: String?,
            ownedByOthers: Set<String>,
            recentlyRejected: Set<String>
        ): List<BleCandidate> = found
            .filter { it.address !in recentlyRejected }
            // Modul untuk Kode ini sudah dikenal: jangan mengganggu kendaraan lain milik sendiri dengan Kode yang salah
            .filter { knownAddress == null || it.address !in ownedByOthers }
            .sortedWith(
                compareByDescending<BleCandidate> { it.address.equals(knownAddress, ignoreCase = true) }
                    .thenBy { it.address in ownedByOthers }
                    .thenByDescending { it.nameMatches }
                    .thenByDescending { it.rssi }
            )

        private const val PREFS_NAME = "autora_ble_known"
        private const val MAX_CANDIDATES = 3
        private const val COLLECT_AFTER_FIRST_MS = 600L
        private const val REJECT_MEMORY_MS = 60_000L

        // Android diam-diam menghentikan hasil pindai bila aplikasi memulai lebih dari 5 pindaian dalam 30 detik
        private const val SCAN_WINDOW_MS = 30_000L
        private const val MAX_SCANS_PER_WINDOW = 4

        /** Berapa lama harus menunggu sebelum pindaian berikutnya boleh dimulai. */
        internal fun scanWaitMs(startedAtMs: List<Long>, nowMs: Long): Long {
            val recent = startedAtMs.filter { nowMs - it < SCAN_WINDOW_MS }.sorted()
            if (recent.size < MAX_SCANS_PER_WINDOW) return 0L
            return (recent[recent.size - MAX_SCANS_PER_WINDOW] + SCAN_WINDOW_MS - nowMs).coerceAtLeast(0L)
        }

        private val FRAME_STARTS = listOf("{\"type\":", "{\"signal\":")

        internal class BleJsonFrameBuffer {
            private val buffer = StringBuilder()

            fun clear() {
                buffer.setLength(0)
            }

            fun appendAndDrain(chunk: String): List<String> {
                if (chunk.isEmpty()) return emptyList()
                // Satu potongan hilang di udara membuat JSON lama tak pernah tertutup dan menahan status berikutnya.
                // Kiriman modul selalu diawali salah satu dari ini, jadi awal baru berarti sisa lama dibuang.
                if (buffer.isNotEmpty() && FRAME_STARTS.any { chunk.startsWith(it) }) buffer.setLength(0)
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
    @Volatile private var lastAuthRejected: Boolean = false
    @Volatile private var lastPhoneLocked: Boolean = false
    @Volatile private var sessionUsedAuth2: Boolean = false
    private var sessionUsesCmdSig: Boolean = false
    private var sessionSigningKey: String = ""
    private var sessionCmdSeq: Long = 0L
    @Volatile private var authTokenSent: Boolean = false
    @Volatile private var passiveWaitActive: Boolean = false
    private val scanStartedAtMs = ArrayDeque<Long>()
    private val rejectedUntilMs = java.util.concurrent.ConcurrentHashMap<String, Long>()

    private val knownPrefs by lazy { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    /** Kunci prefs berupa HMAC, sehingga Kode Perangkat tidak tersimpan sebagai teks biasa. */
    private fun knownKey(serial: String): String =
        ProtocolAuthUtils.computeHmacSha256HexUpperKey(serial, "ble-address").take(24)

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
        expectedNamePrefix: String? = null,
        scanMs: Long? = null
    ): Boolean {
        cancelPassiveConnect()
        return connectMutex.withLock {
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

            val serialKey = knownKey(serial)
            val knownAddress = knownPrefs.getString(serialKey, null)
            val ownedByOtherSerials = knownPrefs.all.filterKeys { it != serialKey }.values.mapNotNull { it as? String }.toSet()

            val found = java.util.concurrent.ConcurrentHashMap<String, BleCandidate>()
            val firstMatch = CompletableDeferred<Unit>()
            val knownSeen = CompletableDeferred<Unit>()
            val scanFailed = CompletableDeferred<Unit>()
            val scanCallback = object : ScanCallback() {
                private fun handleResult(result: ScanResult) {
                    val addr = result.device?.address?.takeIf { it.isNotBlank() } ?: return
                    val devName = result.scanRecord?.deviceName ?: runCatching { result.device?.name }.getOrNull()
                    val nameMatches = shouldAcceptScanDevice(devName, inferredPrefix)
                    if (!nameMatches && !devName.isNullOrBlank()) return
                    found[addr] = BleCandidate(addr, result.rssi, nameMatches)
                    if (addr.equals(knownAddress, ignoreCase = true)) knownSeen.complete(Unit)
                    if (nameMatches && addr !in ownedByOtherSerials) firstMatch.complete(Unit)
                }

                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    handleResult(result)
                }

                override fun onBatchScanResults(results: MutableList<ScanResult>) {
                    results.forEach { handleResult(it) }
                }

                override fun onScanFailed(errorCode: Int) {
                    scanFailed.complete(Unit)
                    knownSeen.complete(Unit)
                    firstMatch.complete(Unit)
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

            val scanTimeout = scanMs ?: (timeoutMs * 4L / 10L).coerceIn(1800L, 3200L)
            val scanWait = scanWaitMs(scanStartedAtMs.toList(), SystemClock.elapsedRealtime())
            if (scanWait > 0L) delay(scanWait)
            scanStartedAtMs.addLast(SystemClock.elapsedRealtime())
            while (scanStartedAtMs.size > MAX_SCANS_PER_WINDOW) scanStartedAtMs.removeFirst()
            try {
                scanner.startScan(filters, settings, scanCallback)
                withTimeoutOrNull(scanTimeout) {
                    if (knownAddress != null) {
                        knownSeen.await()
                    } else {
                        firstMatch.await()
                        delay(COLLECT_AFTER_FIRST_MS) // Beri waktu modul lain di sekitar ikut terlihat
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                return@withLock false
            } finally {
                runCatching { scanner.stopScan(scanCallback) }
            }
            if (scanFailed.isCompleted) return@withLock false

            val nowMs = SystemClock.elapsedRealtime()
            rejectedUntilMs.entries.removeAll { it.value <= nowMs }
            val rejectedForSerial = rejectedUntilMs.keys
                .filter { it.startsWith("$serialKey|") }
                .map { it.substringAfter('|') }
                .toSet()
            val candidates = orderCandidates(found.values, knownAddress, ownedByOtherSerials, rejectedForSerial)
                .take(MAX_CANDIDATES)
            val authTimeout = (timeoutMs - scanTimeout).coerceAtLeast(6500L)

            for (candidate in candidates) {
                if (connectAndAuthenticate(candidate.address, serial, authTimeout)) {
                    // Satu alamat hanya milik satu Kode (Kode bisa diganti saat Setup AP)
                    val staleKeys = knownPrefs.all.filter { it.key != serialKey && it.value == candidate.address }.keys
                    knownPrefs.edit().apply {
                        staleKeys.forEach { remove(it) }
                        putString(serialKey, candidate.address)
                    }.apply()
                    runCatching {
                        id.sarama.autora.service.CompanionPresenceManager.ensureObservingPresence(context, candidate.address)
                    }
                    return@withLock true
                }
                // Modul memutus sambungan tepat setelah menolak, jadi pesan UNAUTHORIZED bisa hilang di udara. Bila token sudah
                // terkirim, coba modul berikutnya; tetapi hanya penolakan eksplisit yang diingat.
                if (lastPhoneLocked) return@withLock false
                if (!lastAuthRejected && !authTokenSent) return@withLock false
                if (lastAuthRejected && !candidate.address.equals(knownAddress, ignoreCase = true)) {
                    rejectedUntilMs["$serialKey|${candidate.address}"] = SystemClock.elapsedRealtime() + REJECT_MEMORY_MS
                }
            }
            false
        }
    }

    /**
     * Memindai sekali untuk seluruh kendaraan BLE tersimpan di garasi dan menyambung ke kendaraan terdekat.
     * Mengembalikan ID kendaraan yang berhasil terautentikasi, atau `null` bila belum ada yang cocok.
     */
    @SuppressLint("MissingPermission")
    suspend fun scanAndConnectAny(
        candidates: List<Pair<Long, String>>,
        preferredId: Long?,
        timeoutMs: Long = 8500L,
        scanMs: Long? = null
    ): Long? {
        cancelPassiveConnect()
        return connectMutex.withLock {
            val cleanCandidates = candidates
                .mapNotNull { (id, serial) -> serial.trim().takeIf { it.length >= 6 }?.let { id to it } }
                .distinctBy { it.first }
            if (cleanCandidates.isEmpty()) return@withLock null
            if (isConnected && isAuthenticated) {
                return@withLock cleanCandidates.firstOrNull {
                    it.second.equals(activeSerial, ignoreCase = true)
                }?.first ?: preferredId
            }
            if (!isBluetoothReady() || !hasBlePermissions()) return@withLock null

            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return@withLock null
            val scanner = manager.adapter?.bluetoothLeScanner ?: return@withLock null

            val knownById = cleanCandidates.associate { (id, serial) ->
                id to getKnownAddress(serial)
            }
            val preferredKnownAddr = preferredId?.let { knownById[it] }
            val knownAddrToCandidate = buildMap<String, Pair<Long, String>> {
                cleanCandidates.forEach { pair ->
                    val addr = knownById[pair.first]
                    if (!addr.isNullOrBlank()) put(addr.uppercase(), pair)
                }
            }

            val found = java.util.concurrent.ConcurrentHashMap<String, BleCandidate>()
            val preferredSeen = CompletableDeferred<Unit>()
            val anyMatchSeen = CompletableDeferred<Unit>()
            val scanFailed = CompletableDeferred<Unit>()
            val scanCallback = object : ScanCallback() {
                private fun handleResult(result: ScanResult) {
                    val addr = result.device?.address?.takeIf { it.isNotBlank() } ?: return
                    val upperAddr = addr.uppercase()
                    val devName = result.scanRecord?.deviceName ?: runCatching { result.device?.name }.getOrNull()
                    val isKnownMatch = knownAddrToCandidate.containsKey(upperAddr)
                    val nameMatches = isKnownMatch || shouldAcceptScanDevice(devName, "Autora_")
                    if (!nameMatches && !devName.isNullOrBlank()) return
                    found[addr] = BleCandidate(addr, result.rssi, nameMatches)
                    if (preferredKnownAddr != null && addr.equals(preferredKnownAddr, ignoreCase = true)) {
                        preferredSeen.complete(Unit)
                    }
                    if (nameMatches) anyMatchSeen.complete(Unit)
                }

                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    handleResult(result)
                }

                override fun onBatchScanResults(results: MutableList<ScanResult>) {
                    results.forEach { handleResult(it) }
                }

                override fun onScanFailed(errorCode: Int) {
                    scanFailed.complete(Unit)
                    preferredSeen.complete(Unit)
                    anyMatchSeen.complete(Unit)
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

            val scanTimeout = scanMs ?: (timeoutMs * 4L / 10L).coerceIn(1800L, 3200L)
            val scanWait = scanWaitMs(scanStartedAtMs.toList(), SystemClock.elapsedRealtime())
            if (scanWait > 0L) delay(scanWait)
            scanStartedAtMs.addLast(SystemClock.elapsedRealtime())
            while (scanStartedAtMs.size > MAX_SCANS_PER_WINDOW) scanStartedAtMs.removeFirst()
            try {
                scanner.startScan(filters, settings, scanCallback)
                withTimeoutOrNull(scanTimeout) {
                    if (preferredKnownAddr != null && cleanCandidates.size == 1) {
                        kotlinx.coroutines.selects.select<Unit> {
                            preferredSeen.onAwait { }
                            anyMatchSeen.onAwait { delay(COLLECT_AFTER_FIRST_MS) }
                        }
                    } else if (preferredKnownAddr != null) {
                        kotlinx.coroutines.selects.select<Unit> {
                            preferredSeen.onAwait { delay(COLLECT_AFTER_FIRST_MS) }
                            anyMatchSeen.onAwait { delay(COLLECT_AFTER_FIRST_MS) }
                        }
                    } else {
                        anyMatchSeen.await()
                        delay(COLLECT_AFTER_FIRST_MS)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                return@withLock null
            } finally {
                runCatching { scanner.stopScan(scanCallback) }
            }
            if (scanFailed.isCompleted || found.isEmpty()) return@withLock null

            val authTimeout = (timeoutMs - scanTimeout).coerceAtLeast(6500L)
            val orderedByPreferred = cleanCandidates.sortedByDescending { it.first == preferredId }

            fun saveKnownAndObserve(serial: String, address: String) {
                val serialKey = knownKey(serial)
                val staleKeys = knownPrefs.all.filter { it.key != serialKey && it.value == address }.keys
                knownPrefs.edit().apply {
                    staleKeys.forEach { remove(it) }
                    putString(serialKey, address)
                }.apply()
                runCatching {
                    id.sarama.autora.service.CompanionPresenceManager.ensureObservingPresence(context, address)
                }
            }

            // 1. Utamakan kendaraan dengan MAC yang sudah dikenal: RSSI terkuat lebih dulu;
            //    preferredId diprioritaskan hanya bila selisih RSSI <= 6 dBm dari yang terkuat.
            val knownByRssi = found.values
                .mapNotNull { cand ->
                    val match = knownAddrToCandidate[cand.address.uppercase()] ?: return@mapNotNull null
                    cand to match
                }
                .sortedByDescending { it.first.rssi }
            val knownFound = if (preferredId != null && knownByRssi.size > 1) {
                val strongestRssi = knownByRssi.first().first.rssi
                val prefIndex = knownByRssi.indexOfFirst { it.second.first == preferredId }
                if (prefIndex > 0 && (strongestRssi - knownByRssi[prefIndex].first.rssi) <= 6) {
                    val prefItem = knownByRssi[prefIndex]
                    buildList(knownByRssi.size) {
                        add(prefItem)
                        knownByRssi.forEachIndexed { idx, item -> if (idx != prefIndex) add(item) }
                    }
                } else {
                    knownByRssi
                }
            } else {
                knownByRssi
            }
            for ((cand, owner) in knownFound) {
                if (connectAndAuthenticate(cand.address, owner.second, authTimeout)) {
                    saveKnownAndObserve(owner.second, cand.address)
                    return@withLock owner.first
                }
            }

            // 2. Fallback untuk perangkat Autora baru (belum ada MAC tersimpan): coba kandidat terkuat.
            val unknownCandidates = orderedByPreferred.filter { (_, serial) -> getKnownAddress(serial) == null }
            if (unknownCandidates.isEmpty()) return@withLock null
            val unknownFound = found.values
                .filter { cand -> !knownAddrToCandidate.containsKey(cand.address.uppercase()) && cand.nameMatches }
                .sortedByDescending { it.rssi }
                .take(MAX_CANDIDATES)
            val nowMs = SystemClock.elapsedRealtime()
            rejectedUntilMs.entries.removeAll { it.value <= nowMs }
            for (cand in unknownFound) {
                for ((vehicleId, serial) in unknownCandidates) {
                    val serialKey = knownKey(serial)
                    if (rejectedUntilMs.containsKey("$serialKey|${cand.address}")) continue
                    if (connectAndAuthenticate(cand.address, serial, authTimeout)) {
                        saveKnownAndObserve(serial, cand.address)
                        return@withLock vehicleId
                    }
                    if (lastAuthRejected) {
                        rejectedUntilMs["$serialKey|${cand.address}"] = SystemClock.elapsedRealtime() + REJECT_MEMORY_MS
                    }
                }
            }
            null
        }
    }

    fun getKnownAddress(serialNumber: String): String? {
        val serial = serialNumber.trim()
        if (serial.isBlank()) return null
        return knownPrefs.getString(knownKey(serial), null)?.takeIf { it.isNotBlank() }
    }

    fun hasKnownAddress(serialNumber: String): Boolean = getKnownAddress(serialNumber) != null

    /**
     * Membatalkan tunggu koneksi pasif (`autoConnect = true`) secara instan agar scan aktif tidak tertahan 30 detik.
     */
    fun cancelPassiveConnect() {
        if (passiveWaitActive) {
            passiveWaitActive = false
            disconnect()
        }
    }

    /**
     * Koneksi pasif berbasis hardware Bluetooth (`autoConnect = true`) pada MAC modul yang sudah dikenal.
     * Tetap bekerja walau layar HP mati / Android Doze tanpa scan aktif yang boros baterai.
     */
    @SuppressLint("MissingPermission")
    suspend fun connectPassive(serialNumber: String, timeoutMs: Long = 45_000L): Boolean = connectMutex.withLock {
        if (isConnected && isAuthenticated) return@withLock true
        if (!isBluetoothReady() || !hasBlePermissions()) return@withLock false
        val serial = serialNumber.trim()
        if (serial.isBlank()) return@withLock false
        val knownAddress = getKnownAddress(serial) ?: return@withLock false
        passiveWaitActive = true
        try {
            val ok = connectAndAuthenticate(knownAddress, serial, authTimeoutMs = timeoutMs, autoConnect = true)
            if (ok) {
                runCatching {
                    id.sarama.autora.service.CompanionPresenceManager.ensureObservingPresence(context, knownAddress)
                }
            }
            ok
        } finally {
            passiveWaitActive = false
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun connectAndAuthenticate(
        address: String,
        serial: String,
        authTimeoutMs: Long,
        autoConnect: Boolean = false
    ): Boolean {
        var ok = false
        try {
            disconnect()
            lastAuthRejected = false
            lastPhoneLocked = false
            sessionUsedAuth2 = false
            authTokenSent = false
            val authDeferred = CompletableDeferred<Boolean>()
            synchronized(lock) {
                pendingAuthDeferred = authDeferred
            }

            connectInternal(
                deviceAddress = address,
                serialNumber = serial,
                autoConnect = autoConnect,
                onStatusJson = { /* sudah diproses di handleIncomingBytes -> _events */ },
                onConnectionChanged = { connected, authed ->
                    if (connected && authed) {
                        authDeferred.complete(true)
                    } else if (!connected) {
                        authDeferred.complete(false)
                    }
                }
            )

            ok = withTimeoutOrNull(authTimeoutMs) { authDeferred.await() } == true
            return ok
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
        connectInternal(deviceAddress, serialNumber, onStatusJson, onConnectionChanged, autoConnect = false)
    }

    @SuppressLint("MissingPermission")
    private fun connectInternal(
        deviceAddress: String,
        serialNumber: String,
        onStatusJson: (String) -> Unit,
        onConnectionChanged: (connected: Boolean, authed: Boolean) -> Unit,
        autoConnect: Boolean = false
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
                        sessionUsesCmdSig = false
                        sessionSigningKey = ""
                        sessionCmdSeq = 0L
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
                        sessionUsesCmdSig = false
                        sessionSigningKey = ""
                        sessionCmdSeq = 0L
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
        val connectedGatt = runCatching {
            device.connectGatt(context, autoConnect, callback, BluetoothDevice.TRANSPORT_LE)
        }.getOrNull()
        if (connectedGatt == null) {
            isConnected = false
            isAuthenticated = false
            cmdChar = null
            gatt = null
            onConnectionChanged(false, false)
            return
        }
        gatt = connectedGatt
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
                    val hasPhoneLock = parsed.containsKey("phoneLock")
                    val phoneLock = parsed["phoneLock"] as? Boolean ?: false
                    val phonePairMode = (parsed["phonePairMode"] as? Number)?.toInt() ?: 0
                    val cmdSig = (parsed["cmdSig"] as? Boolean) == true
                    val existingKey = if (hasPhoneLock) {
                        id.sarama.autora.data.PhoneKeyManager.getExisting(context, activeSerial)
                    } else null
                    val sel = id.sarama.autora.data.PhoneKeyManager.selectChallengeReplyDetailed(
                        hasPhoneLockField = hasPhoneLock,
                        phoneLock = phoneLock,
                        phonePairMode = phonePairMode,
                        serial = activeSerial,
                        nonce = nonce,
                        existingKey = existingKey,
                        getOrCreateKey = {
                            id.sarama.autora.data.PhoneKeyManager.getOrCreate(context, activeSerial)
                        }
                    )
                    synchronized(lock) {
                        sessionUsedAuth2 = sel.usedAuth2
                        sessionUsesCmdSig = cmdSig
                        sessionSigningKey = if (cmdSig) ProtocolAuthUtils.deriveSessionKey(sel.signingKey, nonce) else ""
                        sessionCmdSeq = 0L
                    }
                    if (writeRaw(sel.replyCommand)) authTokenSent = true
                }
                continue
            }
            if (type == "phone_bound") {
                val slot = (parsed["slot"] as? Number)?.toInt() ?: 1
                if (activeSerial.isNotBlank()) {
                    id.sarama.autora.data.PhoneKeyManager.markEnrolled(context, activeSerial, slot)
                }
                continue
            }
        if (type == "error") {
            val errCode = parsed["code"]?.toString()?.trim().orEmpty()
            val errMsg = parsed["message"]?.toString()?.takeIf { it.isNotBlank() }
                ?: parsed["msg"]?.toString()?.takeIf { it.isNotBlank() }
                ?: errCode.takeIf { it.isNotBlank() }
                ?: "Perintah ditolak oleh perangkat via BLE."
            if (errCode.equals("PHONE_LOCKED", ignoreCase = true) && activeSerial.isNotBlank()) {
                if (sessionUsedAuth2) {
                    id.sarama.autora.data.PhoneKeyManager.markUnenrolled(context, activeSerial)
                }
                lastPhoneLocked = true
                _events.tryEmit(WsModuleEvent.Error("PHONE_LOCKED: $errMsg"))
            }
            val statusCode = when {
                errCode.equals("CMD_SIG_INVALID", ignoreCase = true) -> 401
                errCode.contains("phone_locked", ignoreCase = true) -> 403
                errCode.contains("auth", ignoreCase = true) ||
                    errCode.contains("unauth", ignoreCase = true) ||
                    errCode.contains("hmac", ignoreCase = true) -> 401
                errCode.contains("rate", ignoreCase = true) ||
                    errCode.contains("busy", ignoreCase = true) ||
                    errCode.contains("limit", ignoreCase = true) -> 429
                else -> 400
            }
            val cmdDeferredToFail = synchronized(lock) {
                if ((statusCode == 401 || statusCode == 403) && !errCode.equals("CMD_SIG_INVALID", ignoreCase = true)) {
                    if (errCode.equals("UNAUTHORIZED", ignoreCase = true)) lastAuthRejected = true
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
                if (sessionUsedAuth2 && activeSerial.isNotBlank()) {
                    id.sarama.autora.data.PhoneKeyManager.ensureEnrolledIfMissing(context, activeSerial)
                }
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
        val rawWirePayload = if (ackId != null) "$decoded|$ackId" else decoded

        val deferred = CompletableDeferred<MotorCommandResult?>()
        val wirePayload: String
        synchronized(lock) {
            pendingCmdDeferred?.complete(null)
            pendingCmdDeferred = deferred
            pendingCmdAckId = ackId
            pendingCmdStartedMs = SystemClock.elapsedRealtime()
            wirePayload = if (sessionUsesCmdSig && sessionSigningKey.isNotEmpty()) {
                val seq = ++sessionCmdSeq
                ProtocolAuthUtils.signSessionCommand(sessionSigningKey, seq, rawWirePayload)
            } else {
                rawWirePayload
            }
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
            sessionUsesCmdSig = false
            sessionSigningKey = ""
            sessionCmdSeq = 0L
        }
        failPendingDeferreds()
        val activeGatt = gatt
        gatt = null
        runCatching { activeGatt?.disconnect() }
        runCatching { activeGatt?.close() }
    }
}
