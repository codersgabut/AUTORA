package id.sarama.autora.network

import androidx.compose.runtime.Immutable
import id.sarama.autora.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@Immutable
data class ModuleStatusBits(
    val rawTitle: String,
    val ignitionOn: Boolean,
    val lockModeAman: Boolean,
    val hasExtendedRemote: Boolean,
    val remoteOn: Boolean,
    val autoStartOn: Boolean,
    val triggerAlertVibration: Boolean,
    val vehicleType: String = "motor",
    val acOn: Boolean = false,
    val doorsLocked: Boolean = false,
    val hazardOn: Boolean = false,
    val hasHazardField: Boolean = false,
    val engineRunning: Boolean = false,
    val alarmDoor: Boolean = false,
    val alarmBrake: Boolean = false,
    val alarmBrakeRinging: Boolean = false,
    val handbrakeOn: Boolean = false,
    val autoLockRemOn: Boolean = false,
    val antiBegalOn: Boolean = true,
    val remoteStartAllowed: Boolean = true,
    val hijackStage: Int = 0,
    val immoCutActive: Boolean = false,
    val ignTamperActive: Boolean = false,
    val batteryVolts: Float = 0f,
    val vibrationSensitivityLevel: Int = 2,
    val antiBegalKeySec: Int = 0,
    val rfAllowNoPhone: Boolean = false,
    val emergencyPinSet: Boolean = false,
    val physicalKeyOn: Boolean = false,
    val moduleTempHigh: Boolean = false,
    val lastAlarmReason: String? = null,
    val batOffsetMv: Int? = null,
    val starterCooldownSec: Int = 0,
    val resetReason: String? = null,
    val bootCount: Int? = null,
    val stateSeq: Long? = null,
    val stateSource: String? = null,
    val warmupRemSec: Int? = null,
    /** Timer pemanasan di modul sedang berjalan; null bila status tidak memuat info pemanasan. */
    val warmupOn: Boolean? = null,
    val hasEngineField: Boolean = false
) {
    /** Kode alarm singkat "2" tidak membawa kondisi kontak & kunci. Status lengkap membawanya, jadi harus dipakai apa adanya. */
    val alarmHidesState: Boolean get() = triggerAlertVibration && !hasExtendedRemote
}

sealed class MotorCommandResult {
    data class Success(
        val statusCode: Int,
        val body: String,
        val parsedStatus: ModuleStatusBits?,
        val latencyMs: Long,
        val url: String,
        val rawBody: String = "",
        val parsedHandshake: EspHandshakeConfig? = null
    ) : MotorCommandResult()

    data class Failure(
        val message: String,
        val statusCode: Int = 0,
        val latencyMs: Long = 0L,
        val url: String = ""
    ) : MotorCommandResult() {
        /** Firmware lama yang belum mengenal perintah ini, bukan perintah yang ditolak atau sambungan yang putus. */
        val isUnknownCommand: Boolean
            get() = statusCode == 404 || (
                statusCode == 400 && (
                    message.contains("tidak dikenal", ignoreCase = true) ||
                        message.contains("unknown", ignoreCase = true)
                    )
                )

        fun toShortStatusMessage(offlineLabel: String = "Terputus"): String = when (statusCode) {
            401, 404 -> "Kode ditolak"
            429 -> "Terkunci 20 detik"
            else -> offlineLabel
        }
    }
}

sealed class EspHandshakeFetchResult {
    data class Detected(
        val config: EspHandshakeConfig,
        val latencyMs: Long,
        val url: String
    ) : EspHandshakeFetchResult()

    data class NotSupportedOrOffline(
        val message: String,
        val latencyMs: Long = 0L,
        val url: String = ""
    ) : EspHandshakeFetchResult()
}

sealed class OtaUploadResult {
    data class Success(
        val message: String,
        val latencyMs: Long
    ) : OtaUploadResult()

    data class Failure(
        val message: String,
        val statusCode: Int = 0
    ) : OtaUploadResult()
}

@Immutable
data class RfRemoteStateSnapshot(
    val remoteOn: Boolean = true,
    val modeAman: Boolean = false,
    val kontakOn: Boolean = false,
    val learningSlot: Int = 0,
    val learnRemainingSec: Int = 0,
    val lastSeenCode: Long = 0L,
    val codeLockAman: Long = 0L,
    val codeUnlockNormal: Long = 0L,
    val codeFinderBeep: Long = 0L,
    val codeStartStop: Long = 0L,
    /** Remote Cadangan dengan urutan yang sama: Kunci, Buka, Cari, Mesin. */
    val spareCodes: List<Long> = listOf(0L, 0L, 0L, 0L),
    /** Naik setiap kode tersimpan. null = firmware lama. */
    val saveSeq: Int? = null
) {
    /** Nomor 1..4 = remote Utama, 5..8 = remote Cadangan. */
    fun codeOf(slot: Int): Long = when (slot) {
        1 -> codeLockAman
        2 -> codeUnlockNormal
        3 -> codeFinderBeep
        4 -> codeStartStop
        in 5..8 -> spareCodes.getOrElse(slot - 5) { 0L }
        else -> 0L
    }

    /** [remote] 1 = Utama, 2 = Cadangan, null = keduanya. */
    fun withoutCodes(remote: Int?): RfRemoteStateSnapshot {
        val main = if (remote == 2) this else copy(codeLockAman = 0L, codeUnlockNormal = 0L, codeFinderBeep = 0L, codeStartStop = 0L)
        return if (remote == 1) main else main.copy(spareCodes = listOf(0L, 0L, 0L, 0L))
    }

    companion object {
        /**
         * Status biasa sudah memuat tombol yang terdaftar dan yang sedang direkam, jadi pendaftaran remote bisa lewat
         * Bluetooth. Kodenya sendiri tidak dikirim: nilainya diganti nomor penyimpanan supaya perekaman baru tetap terlihat.
         * null = firmware lama yang belum mengirimnya.
         */
        internal fun fromStatusJson(rawStatus: String, learnRemainingSec: (Int) -> Int = { 0 }): RfRemoteStateSnapshot? {
            val map = runCatching { SimpleJsonParser.parse(rawStatus) as? Map<*, *> }.getOrNull() ?: return null
            val mask = (map["rfMask"] as? Number)?.toInt() ?: return null
            val learning = (map["rfLearn"] as? Number)?.toInt()?.coerceIn(0, 8) ?: 0
            val savedCode = 1L + ((map["rfSaveSeq"] as? Number)?.toLong() ?: 0L)
            fun flag(vararg keys: String, default: Boolean) = keys.firstNotNullOfOrNull { map[it] as? Boolean } ?: default
            fun code(bit: Int) = if (mask and bit != 0) savedCode else 0L
            return RfRemoteStateSnapshot(
                remoteOn = flag("remot", "rf_aktif", default = true),
                modeAman = flag("modeAman", "mode_aman", default = false),
                kontakOn = flag("kontak", default = false),
                learningSlot = learning,
                learnRemainingSec = learnRemainingSec(learning),
                codeLockAman = code(1),
                codeUnlockNormal = code(2),
                codeFinderBeep = code(4),
                codeStartStop = code(8),
                spareCodes = listOf(code(16), code(32), code(64), code(128)),
                saveSeq = (map["rfSaveSeq"] as? Number)?.toInt()
            )
        }
    }
}

enum class RfLearnOutcome {
    SAVED,
    /** Tombolnya sudah milik remote yang satunya, jadi modul menolak menyimpannya. */
    USED_BY_OTHER_REMOTE,
    NO_SIGNAL,
    /** Kendaraan terkunci atau kontak menyala saat merekam. */
    INTERRUPTED
}

/** Hasil perekaman dari dua status berurutan. null = belum selesai atau memang tidak sedang merekam. */
internal fun rfLearnOutcome(prev: RfRemoteStateSnapshot, next: RfRemoteStateSnapshot): RfLearnOutcome? {
    val slot = prev.learningSlot
    if (slot !in 1..8 || next.learningSlot != 0) return null
    val newCode = next.codeOf(slot)
    val saved = newCode > 0L && if (prev.saveSeq != null && next.saveSeq != null) {
        next.saveSeq != prev.saveSeq
    } else {
        newCode != prev.codeOf(slot) || (next.lastSeenCode == newCode && next.lastSeenCode != prev.lastSeenCode)
    }
    return when {
        saved -> RfLearnOutcome.SAVED
        next.modeAman || next.kontakOn -> RfLearnOutcome.INTERRUPTED
        next.saveSeq != null && prev.learnRemainingSec > RF_LEARN_EARLY_STOP_SEC -> RfLearnOutcome.USED_BY_OTHER_REMOTE
        else -> RfLearnOutcome.NO_SIGNAL
    }
}

/** Perekaman yang berhenti dengan sisa waktu lebih dari ini berarti ditolak modul, bukan karena waktunya habis. */
private const val RF_LEARN_EARLY_STOP_SEC = 3

@Immutable
data class ProvisioningApInfo(
    val deviceName: String = "Sarama_SmartKey",
    val firmwareVersion: String = "",
    val setupMode: Boolean = false,
    val provisioned: Boolean = false,
    val serialHint: String = "",
    val deviceSerial: String = "",
    val requireSerial: Boolean = true,
    val apSsid: String = "",
    val apPassMode: String = "default",
    val apIp: String = "192.168.4.1"
)

sealed class ProvisionResult {
    data class Success(
        val message: String,
        val targetMode: String = ""
    ) : ProvisionResult()

    data class Failure(
        val message: String,
        val statusCode: Int = 0
    ) : ProvisionResult()
}

class MotorHttpClient(
    private val baseClient: OkHttpClient = createDefaultSharedClient(),
    private val context: android.content.Context? = null
) {
    private val timeoutClients = ConcurrentHashMap<Int, OkHttpClient>()

    private fun clientForTimeout(timeoutMs: Int): OkHttpClient {
        val safeTimeout = timeoutMs.coerceAtLeast(250)
        return timeoutClients.computeIfAbsent(safeTimeout) { ms ->
            baseClient.newBuilder()
                .connectTimeout(ms.toLong(), TimeUnit.MILLISECONDS)
                .readTimeout(ms.toLong(), TimeUnit.MILLISECONDS)
                .writeTimeout(ms.toLong(), TimeUnit.MILLISECONDS)
                .build()
        }
    }

    private val httpNonceCache = ConcurrentHashMap<String, String>()
    private val httpPhoneLockCache = ConcurrentHashMap<String, Boolean>()
    private val httpNonceLocks = ConcurrentHashMap<String, Mutex>()

    private fun isUtilityLegacyPath(cleanCmd: String): Boolean {
        val lower = cleanCmd.trim().lowercase(java.util.Locale.US)
        return lower == "sistem/info" ||
            lower == "sistem/diagnostik" ||
            lower == "ota" ||
            lower == "startercal" ||
            lower == "rf" ||
            lower.startsWith("rf") ||
            lower.startsWith("setup/")
    }

    /**
     * Parameter utilitas dipindahkan ke path (mis. rflearn?slot=2 -> rflearn/2, rfclear?slot=1 -> rfclear/1) karena hanya
     * path yang ikut ditandatangani HMAC.
     */
    internal fun toSignedPath(cleanCmd: String, queryParam: Pair<String, String>?): String =
        if (cleanCmd.lowercase(java.util.Locale.US) in setOf("rflearn", "rfclear") && queryParam?.first == "slot") {
            "${cleanCmd.lowercase(java.util.Locale.US)}/${queryParam.second.trim()}"
        } else {
            cleanCmd
        }

    /** Kode Perangkat hanya boleh dikirim lewat URL lama bila host terbukti modul Autora berfirmware lama. */
    private suspend fun isGenuineLegacyModule(ip: String, port: Int, timeoutMs: Int = 700): Boolean =
        fetchProvisioningInfo(ip = ip, port = port, timeoutMs = timeoutMs.coerceAtMost(700)).isSuccess

    internal fun computeHttpHmacHex(serial: String, nonce: String, cmdPath: String): String =
        Companion.computeHttpHmacHex(serial, nonce, cmdPath)

    private sealed interface NonceFetchResult {
        data class Ok(val nonce: String, val phoneLock: Boolean = false) : NonceFetchResult
        data object LegacyUnsupported : NonceFetchResult
        data class AuthOrServerFailure(val statusCode: Int, val latencyMs: Long) : NonceFetchResult
        data class NetworkFailure(val latencyMs: Long) : NonceFetchResult
    }

    private suspend fun fetchHttpNonce(client: OkHttpClient, ip: String, port: Int): NonceFetchResult {
        val first = fetchHttpNonceOnce(client, ip, port)
        // Modul membatasi 1 nonce per 250 ms per HP; permintaan beruntun cukup diulang sekali
        if (first is NonceFetchResult.AuthOrServerFailure && first.statusCode == 429) {
            delay(300L)
            return fetchHttpNonceOnce(client, ip, port)
        }
        return first
    }

    private fun fetchHttpNonceOnce(client: OkHttpClient, ip: String, port: Int): NonceFetchResult {
        val nonceUrl = HttpUrl.Builder()
            .scheme("http")
            .host(ip)
            .port(port)
            .addPathSegment("auth")
            .addPathSegment("nonce")
            .build()
        val req = Request.Builder()
            .url(nonceUrl)
            .get()
            .header("Connection", "close")
            .header("User-Agent", "Sarama_SmartKey-Android/${BuildConfig.VERSION_NAME}")
            .build()
        val startMs = System.currentTimeMillis()
        return try {
            client.newCall(req).execute().use { resp ->
                val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                if (resp.code == 404) return NonceFetchResult.LegacyUnsupported
                if (!resp.isSuccessful) {
                    return NonceFetchResult.AuthOrServerFailure(resp.code, latency)
                }
                val headerNonce = resp.header("X-Next-Nonce")?.trim().orEmpty()
                val bodyStr = runCatching { resp.peekBody(1024L).string().trim() }.getOrDefault("")
                val bodyJson = runCatching { JSONObject(bodyStr) }.getOrNull()
                val phoneLock = bodyJson?.optBoolean("phoneLock", false) ?: false
                if (headerNonce.length == 32) {
                    return NonceFetchResult.Ok(headerNonce, phoneLock = phoneLock)
                }
                val jsonNonce = bodyJson?.optString("nonce", "")?.trim().orEmpty()
                if (jsonNonce.length == 32) {
                    NonceFetchResult.Ok(jsonNonce, phoneLock = phoneLock)
                } else {
                    NonceFetchResult.AuthOrServerFailure(resp.code, latency)
                }
            }
        } catch (_: IOException) {
            NonceFetchResult.NetworkFailure((System.currentTimeMillis() - startMs).coerceAtLeast(1L))
        } catch (_: Exception) {
            NonceFetchResult.AuthOrServerFailure(0, (System.currentTimeMillis() - startMs).coerceAtLeast(1L))
        }
    }

    /**
     * Mengirim perintah kontrol melalui jalur HTTP + HMAC-SHA256 (/cmd/<perintah>) tanpa mengirim
     * plaintext Serial Number di URL. Mengembalikan null jika modul adalah firmware lama (404)
     * agar pemanggil otomatis fallback ke jalur legacy.
     */
    private suspend fun trySendHttpHmacCommand(
        client: OkHttpClient,
        cleanIp: String,
        port: Int,
        cleanSerial: String,
        cleanCmd: String,
        queryParam: Pair<String, String>? = null,
        postBody: RequestBody? = null
    ): MotorCommandResult? {
        val hostKey = "$cleanIp:$port"
        val hmacUrl = try {
            val b = HttpUrl.Builder()
                .scheme("http")
                .host(cleanIp)
                .port(port)
                .addPathSegment("cmd")
            cleanCmd.split("/").filter { it.isNotBlank() }.forEach { seg ->
                if (PERCENT_ENCODED_REGEX.containsMatchIn(seg)) {
                    b.addEncodedPathSegment(seg)
                } else {
                    b.addPathSegment(seg)
                }
            }
            if (queryParam != null && queryParam.first.isNotBlank()) {
                b.addQueryParameter(queryParam.first.trim(), queryParam.second.trim())
            }
            b.build()
        } catch (_: IllegalArgumentException) {
            return null
        }

        val hostMutex = httpNonceLocks.computeIfAbsent(hostKey) { Mutex() }
        hostMutex.withLock {
            var phoneLock = httpPhoneLockCache[hostKey] ?: false
            var nonce = httpNonceCache.remove(hostKey) ?: when (val fetched = fetchHttpNonce(client, cleanIp, port)) {
                is NonceFetchResult.Ok -> {
                    phoneLock = fetched.phoneLock
                    httpPhoneLockCache[hostKey] = fetched.phoneLock
                    fetched.nonce
                }
                NonceFetchResult.LegacyUnsupported -> return null
                is NonceFetchResult.AuthOrServerFailure -> return MotorCommandResult.Failure(
                    message = "Perangkat menolak sesi keamanan.",
                    statusCode = fetched.statusCode,
                    latencyMs = fetched.latencyMs,
                    url = hmacUrl.toString()
                )
                is NonceFetchResult.NetworkFailure -> return MotorCommandResult.Failure(
                    message = "Koneksi ke perangkat terputus: waktu sambung habis.",
                    latencyMs = fetched.latencyMs,
                    url = hmacUrl.toString()
                )
            }
            repeat(2) { attempt ->
                val boundKey = if (phoneLock && context != null) {
                    id.sarama.autora.data.PhoneKeyManager.getExisting(context, cleanSerial)
                } else null
                val (hdrNonce, hdrSig, hdrPhoneId) = buildSignedHttpHeaders(
                    cleanSerial = cleanSerial,
                    nonce = nonce,
                    cmdPath = cleanCmd,
                    phoneLock = phoneLock,
                    boundKey = boundKey
                )
                val request = Request.Builder()
                    .url(hmacUrl)
                    .apply { if (postBody != null) post(postBody) else get() }
                    .header("Connection", "close")
                    .header("User-Agent", "Sarama_SmartKey-Android/${BuildConfig.VERSION_NAME}")
                    .header("X-Auth-Nonce", hdrNonce)
                    .header("X-Auth-Sig", hdrSig)
                    .apply {
                        if (hdrPhoneId != null) {
                            header("X-Auth-Phone", hdrPhoneId)
                        }
                    }
                    .build()
                val startTime = System.currentTimeMillis()
                try {
                    client.newCall(request).execute().use { response ->
                        val latency = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                        response.header("X-Next-Nonce")?.trim()?.takeIf { it.length == 32 }?.let {
                            httpNonceCache[hostKey] = it
                        }
                        if (response.code == 404) {
                            // Host sudah memberi nonce /auth/nonce, jadi jangan bocorkan Serial via fallback URL lama
                            return MotorCommandResult.Failure(
                                message = "Perintah tidak didukung atau perangkat tidak cocok.",
                                statusCode = 404,
                                latencyMs = latency,
                                url = hmacUrl.toString()
                            )
                        }
                        if (response.code == 403 && context != null) {
                            val errBody = runCatching { response.peekBody(512L).string() }.getOrDefault("")
                            if (errBody.contains("PHONE_LOCKED", ignoreCase = true)) {
                                httpPhoneLockCache[hostKey] = true
                                phoneLock = true
                                if (boundKey == null) {
                                    // Request tadi memakai HMAC lama karena cache httpPhoneLockCache basi;
                                    // ulangi dengan X-Auth-Phone + auth2 tanpa menghapus kunci milik Ponsel Utama!
                                    if (attempt == 0 && id.sarama.autora.data.PhoneKeyManager.getExisting(context, cleanSerial) != null) {
                                        val fetchedRetry = fetchHttpNonce(client, cleanIp, port) as? NonceFetchResult.Ok
                                        val retryNonce = httpNonceCache.remove(hostKey) ?: fetchedRetry?.nonce
                                        if (retryNonce != null) {
                                            nonce = retryNonce
                                            return@repeat
                                        }
                                    }
                                } else {
                                    id.sarama.autora.data.PhoneKeyManager.markUnenrolled(context, cleanSerial)
                                }
                            }
                        }
                        if (response.code == 401 && attempt == 0) {
                            // Nonce mungkin kedaluwarsa/reset -> ambil nonce segar dari header atau /auth/nonce lalu coba 1x lagi
                            val fetchedRetry = fetchHttpNonce(client, cleanIp, port) as? NonceFetchResult.Ok
                            if (fetchedRetry != null) {
                                phoneLock = fetchedRetry.phoneLock
                                httpPhoneLockCache[hostKey] = fetchedRetry.phoneLock
                            }
                            val retryNonce = httpNonceCache.remove(hostKey) ?: fetchedRetry?.nonce
                            if (retryNonce != null) {
                                nonce = retryNonce
                                return@repeat
                            }
                        }
                        val rawBody = response.peekBody(MAX_RESPONSE_BYTES).string().trim()
                        val parsed = parseModuleResponse(rawBody)
                        val handshake = if (parsed == null || rawBody.indexOf('{') >= 0) {
                            EspHandshakeParser.detectAndParseJson(rawBody)
                        } else {
                            null
                        }
                        val summary = when {
                            handshake != null -> "Perangkat dikenali (${handshake.features.size} fitur)"
                            parsed != null -> "Terhubung"
                            else -> rawBody.take(120).ifEmpty { "Berhasil" }
                        }
                        return if (response.isSuccessful) {
                            if (boundKey != null && !boundKey.enrolled && context != null) {
                                id.sarama.autora.data.PhoneKeyManager.ensureEnrolledIfMissing(context, cleanSerial)
                            }
                            MotorCommandResult.Success(
                                statusCode = response.code,
                                body = summary,
                                parsedStatus = parsed,
                                latencyMs = latency,
                                url = hmacUrl.toString(),
                                rawBody = rawBody,
                                parsedHandshake = handshake
                            )
                        } else {
                        val parsedErrMsg = runCatching {
                            JSONObject(rawBody).optString("message").trim().takeIf { it.isNotBlank() }
                        }.getOrNull()
                        MotorCommandResult.Failure(
                            message = (parsedErrMsg ?: rawBody.take(160)).ifBlank { "Sesi keamanan ditolak, silakan hubungkan ulang." },
                            statusCode = response.code,
                            latencyMs = latency,
                            url = hmacUrl.toString()
                        )
                    }
                }
            } catch (e: IOException) {
                val failLatency = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                return MotorCommandResult.Failure(
                    message = "Koneksi ke perangkat terputus: waktu sambung habis.",
                    latencyMs = failLatency,
                    url = hmacUrl.toString()
                )
            }
        }
        return MotorCommandResult.Failure(
            message = "Sesi keamanan ditolak, silakan hubungkan ulang.",
            statusCode = 401,
            url = hmacUrl.toString()
        )
        }
    }

    suspend fun sendModuleCommand(
        ip: String,
        port: Int,
        serialNumber: String,
        encodedCommand: String,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS,
        queryParam: Pair<String, String>? = null
    ): MotorCommandResult = withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        if (!NetworkValidator.isValidIpv4(cleanIp)) {
            return@withContext MotorCommandResult.Failure("Alamat koneksi tidak valid.")
        }
        if (!NetworkValidator.isPrivateLanIp(cleanIp)) {
            return@withContext MotorCommandResult.Failure(
                "Demi keamanan, hanya koneksi jaringan lokal atau Hotspot ponsel yang diizinkan."
            )
        }
        if (!NetworkValidator.isValidPort(port)) {
            return@withContext MotorCommandResult.Failure("Setelan koneksi tidak valid.")
        }

        val cleanSerial = sanitizePathToken(serialNumber)
        val cleanCmd = sanitizeCommandPath(encodedCommand)
        if (cleanCmd.isBlank() || cleanCmd.contains("..") || cleanSerial.contains("..")) {
            return@withContext MotorCommandResult.Failure("Format perintah tidak valid.")
        }

        val client = clientForTimeout(timeoutMs)

        // Prioritaskan jalur HTTP + HMAC-SHA256 (/cmd/<perintah>) agar Serial tidak pernah muncul di URL
        if (cleanSerial.isNotBlank()) {
            val signedPath = toSignedPath(cleanCmd, queryParam)
            val hmacResult = trySendHttpHmacCommand(
                client = client,
                cleanIp = cleanIp,
                port = port,
                cleanSerial = cleanSerial,
                cleanCmd = signedPath,
                queryParam = if (signedPath == cleanCmd) queryParam else null
            )
            // Utilitas (pairing RF, OTA, kalibrasi) di firmware lama belum punya jalur bertanda tangan -> 404
            val utilityNeedsLegacy = isUtilityLegacyPath(cleanCmd) &&
                hmacResult is MotorCommandResult.Failure && hmacResult.statusCode == 404
            if (hmacResult != null && !utilityNeedsLegacy) {
                return@withContext hmacResult
            }
            // Jangan kirim plaintext Serial di URL lama sebelum host terbukti modul Autora asli
            if (!isGenuineLegacyModule(cleanIp, port, timeoutMs)) {
                return@withContext MotorCommandResult.Failure(
                    message = "Perangkat di jaringan tidak dikenali sebagai perangkat Autora.",
                    statusCode = 404
                )
            }
        }

        val finalUrl = try {
            val urlBuilder = HttpUrl.Builder()
                .scheme("http")
                .host(cleanIp)
                .port(port)
            if (cleanSerial.isNotBlank()) {
                urlBuilder.addPathSegment(cleanSerial)
            }
            cleanCmd.split("/").filter { it.isNotBlank() }.forEach { seg ->
                if (PERCENT_ENCODED_REGEX.containsMatchIn(seg)) {
                    urlBuilder.addEncodedPathSegment(seg)
                } else {
                    urlBuilder.addPathSegment(seg)
                }
            }
            if (queryParam != null && queryParam.first.isNotBlank()) {
                urlBuilder.addQueryParameter(queryParam.first.trim(), queryParam.second.trim())
            }
            urlBuilder.build()
        } catch (_: IllegalArgumentException) {
            return@withContext MotorCommandResult.Failure("Format alamat perintah tidak valid.")
        }

        val request = Request.Builder()
            .url(finalUrl)
            .get()
            .header("Connection", "close")
            .header("User-Agent", "Sarama_SmartKey-Android/${BuildConfig.VERSION_NAME}")
            .build()

        val startTime = System.currentTimeMillis()
        try {
            client.newCall(request).execute().use { response ->
                val latency = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                val rawBody = response.peekBody(MAX_RESPONSE_BYTES).string().trim()
                val parsed = parseModuleResponse(rawBody)
                val handshake = if (parsed == null || rawBody.indexOf('{') >= 0) {
                    EspHandshakeParser.detectAndParseJson(rawBody)
                } else {
                    null
                }
                val summary = when {
                    handshake != null -> "Perangkat dikenali (${handshake.features.size} fitur)"
                    parsed != null -> "Terhubung"
                    else -> rawBody.take(120).ifEmpty { "Berhasil" }
                }

                if (response.isSuccessful) {
                    MotorCommandResult.Success(
                        statusCode = response.code,
                        body = summary,
                        parsedStatus = parsed,
                        latencyMs = latency,
                        url = finalUrl.toString(),
                        rawBody = rawBody,
                        parsedHandshake = handshake
                    )
                } else {
                    val failureMessage = when (response.code) {
                        404 -> "Kode Perangkat tidak cocok"
                        409 -> runCatching {
                            org.json.JSONObject(rawBody).optString("message").trim()
                        }.getOrNull()?.takeIf { it.isNotBlank() }
                            ?: rawBody.take(180).ifBlank { "Kondisi keamanan perangkat belum terpenuhi." }
                        429 -> "Terlalu banyak percobaan Kode salah. Tunggu 20 detik."
                        else -> "Perangkat kendaraan tidak merespons dengan benar"
                    }
                    MotorCommandResult.Failure(
                        message = failureMessage,
                        statusCode = response.code,
                        latencyMs = latency,
                        url = finalUrl.toString()
                    )
                }
            }
        } catch (e: IOException) {
            val latency = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
            val reason = when {
                e.message?.contains("timeout", ignoreCase = true) == true ->
                    "Perangkat kendaraan tidak merespons — pastikan Hotspot ponsel aktif dan perangkat terhubung."
                e.message?.contains("ECONNREFUSED", ignoreCase = true) == true ->
                    "Koneksi ditolak — pastikan perangkat kendaraan aktif lalu coba cari ulang."
                e.message?.contains("ENETUNREACH", ignoreCase = true) == true ||
                    e.message?.contains("EHOSTUNREACH", ignoreCase = true) == true ->
                    "Perangkat kendaraan tidak terjangkau di jaringan saat ini."
                else -> "Belum terhubung ke perangkat kendaraan."
            }
            MotorCommandResult.Failure(
                message = reason,
                latencyMs = latency,
                url = finalUrl.toString()
            )
        }
    }

    /**
     * Probes ESP8266/ESP32 endpoints (/handshake, /capabilities, /config) for a handshake JSON
     * configuration string. Tries bare root paths and serial-prefixed paths.
     */
    suspend fun fetchEspHandshake(
        ip: String,
        port: Int,
        serialNumber: String,
        timeoutMs: Int = 1400
    ): EspHandshakeFetchResult = withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        if (!NetworkValidator.isPrivateLanIp(cleanIp)) {
            return@withContext EspHandshakeFetchResult.NotSupportedOrOffline("Alamat koneksi perangkat tidak valid.")
        }
        if (!NetworkValidator.isValidPort(port)) {
            return@withContext EspHandshakeFetchResult.NotSupportedOrOffline("Setelan koneksi tidak valid.")
        }

        val cleanSerial = sanitizePathToken(serialNumber)
        if (cleanSerial.length < 6) {
            return@withContext EspHandshakeFetchResult.NotSupportedOrOffline(
                "Masukkan Kode Perangkat yang cocok terlebih dahulu."
            )
        }
        val client = clientForTimeout(timeoutMs)
        when (
            val signed = trySendHttpHmacCommand(
                client = client,
                cleanIp = cleanIp,
                port = port,
                cleanSerial = cleanSerial,
                cleanCmd = "sistem/info"
            )
        ) {
            is MotorCommandResult.Success -> {
                val config = signed.parsedHandshake
                return@withContext if (config != null) {
                    EspHandshakeFetchResult.Detected(config = config, latencyMs = signed.latencyMs, url = signed.url)
                } else {
                    EspHandshakeFetchResult.NotSupportedOrOffline(
                        message = "Perangkat tidak mengirim daftar fitur.",
                        latencyMs = signed.latencyMs,
                        url = signed.url
                    )
                }
            }
            is MotorCommandResult.Failure -> if (signed.statusCode != 404) {
                return@withContext EspHandshakeFetchResult.NotSupportedOrOffline(
                    message = signed.message,
                    latencyMs = signed.latencyMs,
                    url = signed.url
                )
            }
            null -> Unit
        }
        if (!isGenuineLegacyModule(cleanIp, port, timeoutMs)) {
            return@withContext EspHandshakeFetchResult.NotSupportedOrOffline("Perangkat di jaringan bukan perangkat Autora.")
        }
        val candidatePaths = listOf(
            listOf(cleanSerial, "sistem", "info")
        )

        var lastUrl = ""
        var lastMessage = "Perangkat tidak mengirim daftar fitur."
        var lastLatency = 0L

        for (segments in candidatePaths) {
            val url = try {
                val b = HttpUrl.Builder()
                    .scheme("http")
                    .host(cleanIp)
                    .port(port)
                segments.forEach { b.addPathSegment(it) }
                b.build()
            } catch (_: IllegalArgumentException) {
                continue
            }
            lastUrl = url.toString()

            val request = Request.Builder()
                .url(url)
                .get()
                .header("Connection", "close")
                .header("User-Agent", "Sarama_SmartKey-Android/${BuildConfig.VERSION_NAME}")
                .build()

            val startTime = System.currentTimeMillis()
            try {
                client.newCall(request).execute().use { response ->
                    lastLatency = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                    if (response.isSuccessful) {
                        val rawBody = response.peekBody(MAX_RESPONSE_BYTES).string().trim()
                        val config = EspHandshakeParser.detectAndParseJson(rawBody)
                        if (config != null) {
                            return@withContext EspHandshakeFetchResult.Detected(
                                config = config,
                                latencyMs = lastLatency,
                                url = lastUrl
                            )
                        }
                    } else {
                        lastMessage = "Perangkat tidak merespons"
                    }
                }
            } catch (e: IOException) {
                lastLatency = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                lastMessage = "Perangkat tidak terjangkau."
                // If host itself timed out or refused connection, abort probing remaining paths immediately
                if (e.message?.contains("timeout", ignoreCase = true) == true ||
                    e.message?.contains("ECONNREFUSED", ignoreCase = true) == true
                ) {
                    break
                }
            }
        }

        EspHandshakeFetchResult.NotSupportedOrOffline(
            message = lastMessage,
            latencyMs = lastLatency,
            url = lastUrl
        )
    }

    suspend fun uploadOtaFirmware(
        ip: String,
        port: Int,
        serialNumber: String,
        firmwareBytes: ByteArray,
        fileName: String,
        onProgress: (Float) -> Unit = {}
    ): OtaUploadResult = withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        if (!NetworkValidator.isPrivateLanIp(cleanIp)) {
            return@withContext OtaUploadResult.Failure("Alamat koneksi perangkat tidak valid.")
        }
        if (!NetworkValidator.isValidPort(port)) {
            return@withContext OtaUploadResult.Failure("Setelan koneksi tidak valid.")
        }
        if (firmwareBytes.isEmpty()) {
            return@withContext OtaUploadResult.Failure("File pembaruan kosong.")
        }
        val isValidEspBinary = firmwareBytes[0] == 0xE9.toByte()
        if (!isValidEspBinary) {
            val isGzip = firmwareBytes.size >= 2 &&
                firmwareBytes[0] == 0x1F.toByte() &&
                firmwareBytes[1] == 0x8B.toByte()
            return@withContext OtaUploadResult.Failure(
                if (isGzip) {
                    "File kompresi .gz/.gzip tidak didukung. Ekstrak dan gunakan file .bin resmi."
                } else {
                    "File pembaruan tidak valid. Pastikan memakai file .bin resmi."
                }
            )
        }

        val firmwareMd5 = computeMd5Hex(firmwareBytes)
        val cleanSerial = sanitizePathToken(serialNumber)
        // Firmware baru: upload ke /cmd/ota, MD5 berkas ditandatangani HMAC. Firmware lama (404): jalur lama satu kali terakhir.
        val probeClient = clientForTimeout(DEFAULT_TIMEOUT_MS)
        val probe = trySendHttpHmacCommand(probeClient, cleanIp, port, cleanSerial, "ota")
        val useSignedUpload = probe is MotorCommandResult.Success
        if (probe is MotorCommandResult.Failure && probe.statusCode != 404) {
            return@withContext OtaUploadResult.Failure(message = probe.message, statusCode = probe.statusCode)
        }
        if (!useSignedUpload && !isGenuineLegacyModule(cleanIp, port)) {
            return@withContext OtaUploadResult.Failure("Perangkat di jaringan tidak dikenali sebagai perangkat Autora.")
        }
        val hostKey = "$cleanIp:$port"
        var otaNonce = ""
        var otaPhoneLock = false
        if (useSignedUpload) {
            val cachedNonce = httpNonceCache.remove(hostKey)
            if (cachedNonce != null) {
                otaNonce = cachedNonce
                otaPhoneLock = httpPhoneLockCache[hostKey] ?: false
            } else {
                val fetched = fetchHttpNonce(probeClient, cleanIp, port) as? NonceFetchResult.Ok
                    ?: return@withContext OtaUploadResult.Failure("Sesi keamanan pembaruan gagal dibuat. Coba lagi.")
                otaNonce = fetched.nonce
                otaPhoneLock = fetched.phoneLock
                httpPhoneLockCache[hostKey] = fetched.phoneLock
            }
        }
        val otaBoundKey = if (useSignedUpload && otaPhoneLock && context != null) {
            id.sarama.autora.data.PhoneKeyManager.getExisting(context, cleanSerial)
        } else null
        val url = try {
            HttpUrl.Builder()
                .scheme("http")
                .host(cleanIp)
                .port(port)
                .apply {
                    if (useSignedUpload) {
                        addPathSegment("cmd")
                        addPathSegment("ota")
                    } else {
                        addPathSegment("${cleanSerial}ota")
                        addQueryParameter("md5", firmwareMd5)
                    }
                }
                .build()
        } catch (_: IllegalArgumentException) {
            return@withContext OtaUploadResult.Failure("Alamat pembaruan tidak valid.")
        }

        val safeFileName = fileName.trim()
            .replace(Regex("""[^A-Za-z0-9._-]"""), "_")
            .ifBlank { "firmware.bin" }

        // IMPORTANT: ESP8266WebServer::_parseForm() expects browser-style multipart headers
        // (Content-Disposition + Content-Type + blank line) and breaks if OkHttp MultipartBody
        // appends an extra per-part Content-Length header (shifts binary stream by 2 bytes "\r\n",
        // causing Update.end(true) to fail magic-byte/checksum validation).
        val boundary = "----SaramaOtaBoundary${System.currentTimeMillis()}"
        val prefixBytes = (
            "--$boundary\r\n" +
                "Content-Disposition: form-data; name=\"firmware\"; filename=\"$safeFileName\"\r\n" +
                "Content-Type: application/octet-stream\r\n" +
                "\r\n"
            ).toByteArray(Charsets.UTF_8)
        val suffixBytes = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)
        val totalContentLength = prefixBytes.size.toLong() + firmwareBytes.size.toLong() + suffixBytes.size.toLong()
        val multipartMediaType = "multipart/form-data; boundary=$boundary".toMediaType()

        val rawMultipartBody = object : RequestBody() {
            override fun contentType() = multipartMediaType
            override fun contentLength(): Long = totalContentLength
            override fun writeTo(sink: BufferedSink) {
                sink.write(prefixBytes)
                val total = firmwareBytes.size.coerceAtLeast(1)
                var offset = 0
                val chunkSize = 4096
                while (offset < firmwareBytes.size) {
                    val count = minOf(chunkSize, firmwareBytes.size - offset)
                    sink.write(firmwareBytes, offset, count)
                    offset += count
                    val transferPct = (offset.toFloat() / total.toFloat()).coerceIn(0f, 1f) * 0.90f
                    onProgress(transferPct)
                }
                sink.write(suffixBytes)
                sink.flush()
                onProgress(0.95f)
            }
        }

        val request = Request.Builder()
            .url(url)
            .post(rawMultipartBody)
            .header("Connection", "close")
            .header("X-Firmware-MD5", firmwareMd5)
            .apply {
                if (useSignedUpload) {
                    val (hdrNonce, hdrSig, hdrPhoneId) = buildSignedHttpHeaders(
                        cleanSerial = cleanSerial,
                        nonce = otaNonce,
                        cmdPath = "ota/$firmwareMd5",
                        phoneLock = otaPhoneLock,
                        boundKey = otaBoundKey
                    )
                    header("X-Auth-Nonce", hdrNonce)
                    header("X-Auth-Sig", hdrSig)
                    if (hdrPhoneId != null) {
                        header("X-Auth-Phone", hdrPhoneId)
                    }
                }
            }
            .header("User-Agent", "Sarama_SmartKey-Android/${BuildConfig.VERSION_NAME}")
            .build()

        val otaClient = baseClient.newBuilder()
            .connectTimeout(5L, TimeUnit.SECONDS)
            .writeTimeout(60L, TimeUnit.SECONDS)
            .readTimeout(60L, TimeUnit.SECONDS)
            .build()

        val startTime = System.currentTimeMillis()
        try {
            otaClient.newCall(request).execute().use { response ->
                val latency = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                val rawBody = response.peekBody(MAX_RESPONSE_BYTES).string().trim()
                val jsonMessage = try {
                    JSONObject(rawBody).optString("message").takeIf { it.isNotBlank() }
                } catch (_: Exception) {
                    null
                }
                if (response.isSuccessful) {
                    onProgress(1f)
                    OtaUploadResult.Success(
                        message = jsonMessage ?: "Perangkat kendaraan berhasil diperbarui. Sedang memulai ulang...",
                        latencyMs = latency
                    )
                } else {
                    OtaUploadResult.Failure(
                        message = jsonMessage ?: "Pembaruan perangkat gagal.",
                        statusCode = response.code
                    )
                }
            }
        } catch (e: IOException) {
            val msg = when {
                e.message?.contains("timeout", ignoreCase = true) == true ->
                    "Waktu kirim habis saat memperbarui. Dekatkan ponsel ke perangkat."
                else ->
                    "Gagal mengirim pembaruan ke perangkat: koneksi terputus."
            }
            OtaUploadResult.Failure(message = msg)
        }
    }

    suspend fun fetchRfRemoteState(
        ip: String,
        port: Int,
        serialNumber: String,
        timeoutMs: Int = 1800
    ): Result<RfRemoteStateSnapshot> = withContext(Dispatchers.IO) {
        when (
            val res = sendModuleCommand(
                ip = ip,
                port = port,
                serialNumber = serialNumber,
                encodedCommand = "rfstate",
                timeoutMs = timeoutMs
            )
        ) {
            is MotorCommandResult.Success -> {
                try {
                    val obj = JSONObject(res.rawBody)
                    if (!obj.optBoolean("ok", true)) {
                        return@withContext Result.failure(IllegalStateException("Perangkat menolak permintaan status remote fisik."))
                    }
                    Result.success(
                        RfRemoteStateSnapshot(
                            remoteOn = obj.optBoolean("remoteOn", true),
                            modeAman = obj.optBoolean("modeAman", false),
                            kontakOn = obj.optBoolean("kontakOn", false),
                            learningSlot = obj.optInt("learning", 0),
                            learnRemainingSec = obj.optInt("learnLeftSec", 0).coerceIn(0, 30),
                            lastSeenCode = obj.optLong("lastSeen", 0L),
                            codeLockAman = obj.optLong("aman", 0L),
                            codeUnlockNormal = obj.optLong("normal", 0L),
                            codeFinderBeep = obj.optLong("beep", 0L),
                            codeStartStop = obj.optLong("startStop", 0L),
                            spareCodes = listOf("aman2", "normal2", "beep2", "startStop2").map { obj.optLong(it, 0L) },
                            saveSeq = if (obj.has("saveSeq")) obj.optInt("saveSeq") else null
                        )
                    )
                } catch (e: Exception) {
                    Result.failure(IllegalStateException("Data status remote fisik tidak valid."))
                }
            }
            is MotorCommandResult.Failure -> Result.failure(IllegalStateException(res.message))
        }
    }

    suspend fun sendRfPairingAction(
        ip: String,
        port: Int,
        serialNumber: String,
        subCommand: String,
        slot: Int? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val query = if (slot != null) "slot" to slot.toString() else null
        when (
            val res = sendModuleCommand(
                ip = ip,
                port = port,
                serialNumber = serialNumber,
                encodedCommand = subCommand,
                timeoutMs = 2000,
                queryParam = query
            )
        ) {
            is MotorCommandResult.Success -> Result.success(Unit)
            is MotorCommandResult.Failure -> Result.failure(IllegalStateException(res.message))
        }
    }

    suspend fun saveStarterCalibration(
        ip: String,
        port: Int,
        serialNumber: String,
        crankMs: Int,
        pumpDelayMs: Int,
        timeoutMs: Int = 2800
    ): Result<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        if (!NetworkValidator.isPrivateLanIp(cleanIp)) {
            return@withContext Result.failure(IllegalArgumentException("Alamat koneksi perangkat tidak valid."))
        }
        if (!NetworkValidator.isValidPort(port)) {
            return@withContext Result.failure(IllegalArgumentException("Setelan koneksi tidak valid."))
        }
        val cleanSerial = sanitizePathToken(serialNumber)
        if (cleanSerial.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("Atur Kode Perangkat terlebih dahulu."))
        }
        val safeCrank = crankMs.coerceIn(400, 2500)
        val safePump = pumpDelayMs.coerceIn(0, 4000)

        val signed = trySendHttpHmacCommand(
            client = clientForTimeout(timeoutMs),
            cleanIp = cleanIp,
            port = port,
            cleanSerial = cleanSerial,
            cleanCmd = "startercal/$safeCrank/$safePump"
        )
        if (signed is MotorCommandResult.Success) {
            return@withContext runCatching {
                val obj = JSONObject(signed.rawBody)
                obj.optInt("starterCrankMs", safeCrank).coerceIn(400, 2500) to
                    obj.optInt("fuelPumpDelayMs", safePump).coerceIn(0, 4000)
            }.recoverCatching { throw IllegalStateException("Respons kalibrasi perangkat tidak valid.") }
        }
        if (signed is MotorCommandResult.Failure && signed.statusCode != 404) {
            return@withContext Result.failure(IllegalStateException(signed.message))
        }
        if (!isGenuineLegacyModule(cleanIp, port, timeoutMs)) {
            return@withContext Result.failure(IllegalStateException("Perangkat di jaringan tidak dikenali sebagai perangkat Autora."))
        }

        val url = try {
            HttpUrl.Builder()
                .scheme("http")
                .host(cleanIp)
                .port(port)
                .addPathSegment("${cleanSerial}startercal")
                .addQueryParameter("crank", safeCrank.toString())
                .addQueryParameter("pump", safePump.toString())
                .build()
        } catch (_: IllegalArgumentException) {
            return@withContext Result.failure(IllegalArgumentException("Format perintah setelan tidak valid."))
        }

        val request = Request.Builder()
            .url(url)
            .get()
            .header("Connection", "close")
            .header("User-Agent", "Sarama_SmartKey-Android/${BuildConfig.VERSION_NAME}")
            .build()

        try {
            clientForTimeout(timeoutMs).newCall(request).execute().use { response ->
                val rawBody = response.peekBody(MAX_RESPONSE_BYTES).string().trim()
                if (response.isSuccessful) {
                    val parsedPair = try {
                        val obj = JSONObject(rawBody)
                        if (!obj.optBoolean("ok", true)) {
                            val msg = obj.optString("message").ifBlank { "Setelan ditolak perangkat." }
                            return@withContext Result.failure(IllegalStateException(msg))
                        }
                        val savedCrank = obj.optInt("starterCrankMs", safeCrank).coerceIn(400, 2500)
                        val savedPump = obj.optInt("fuelPumpDelayMs", safePump).coerceIn(0, 4000)
                        savedCrank to savedPump
                    } catch (_: Exception) {
                        return@withContext Result.failure(
                            IllegalStateException("Respons kalibrasi perangkat tidak valid.")
                        )
                    }
                    Result.success(parsedPair)
                } else {
                    val errMsg = when (response.code) {
                        404 -> "Perangkat belum mendukung fitur ini (perbarui perangkat dulu) atau Kode tidak cocok."
                        409 -> runCatching { JSONObject(rawBody).optString("message") }.getOrNull()
                            ?.takeIf { it.isNotBlank() } ?: "Tunggu proses starter selesai terlebih dahulu."
                        429 -> "Terlalu banyak percobaan Kode salah. Tunggu 20 detik."
                        else -> "Gagal menyimpan setelan ke perangkat."
                    }
                    Result.failure(IllegalStateException(errMsg))
                }
            }
        } catch (e: IOException) {
            val msg = if (e.message?.contains("timeout", ignoreCase = true) == true) {
                "Perangkat kendaraan tidak merespons — pastikan Hotspot ponsel aktif & terhubung."
            } else {
                "Gagal menghubungi perangkat kendaraan."
            }
            Result.failure(IllegalStateException(msg))
        }
    }

    suspend fun fetchProvisioningInfo(
        ip: String = "192.168.4.1",
        port: Int = 80,
        timeoutMs: Int = 1800
    ): Result<ProvisioningApInfo> = withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        if (!NetworkValidator.isPrivateLanIp(cleanIp)) {
            return@withContext Result.failure(IllegalArgumentException("Alamat pemasangan perangkat tidak valid."))
        }
        if (!NetworkValidator.isValidPort(port)) {
            return@withContext Result.failure(IllegalArgumentException("Setelan koneksi tidak valid."))
        }
        val url = try {
            HttpUrl.Builder()
                .scheme("http")
                .host(cleanIp)
                .port(port)
                .addPathSegment("setup")
                .addPathSegment("info")
                .build()
        } catch (_: IllegalArgumentException) {
            return@withContext Result.failure(IllegalArgumentException("Alamat pemasangan perangkat tidak valid."))
        }

        val request = Request.Builder()
            .url(url)
            .get()
            .header("Connection", "close")
            .header("User-Agent", "Sarama_SmartKey-Android/${BuildConfig.VERSION_NAME}")
            .build()

        try {
            clientForTimeout(timeoutMs).newCall(request).execute().use { response ->
                val rawBody = response.peekBody(MAX_RESPONSE_BYTES).string().trim()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Perangkat pemasangan tidak merespons.")
                    )
                }
                val parsed = parseProvisioningInfo(rawBody)
                    ?: return@withContext Result.failure(
                        IllegalStateException("Perangkat yang terhubung bukan perangkat Autora.")
                    )
                Result.success(parsed)
            }
        } catch (e: IOException) {
            val msg = when {
                e.message?.contains("timeout", ignoreCase = true) == true ->
                    "Perangkat belum terhubung. Pastikan Wi-Fi ponsel terhubung ke Autora_Setup_XXXX, Bikora_Setup_XXXX, atau Car_Setup_XXXX."
                else ->
                    "Tidak dapat menjangkau perangkat. Hubungkan Wi-Fi ponsel ke Autora_Setup_XXXX, Bikora_Setup_XXXX, atau Car_Setup_XXXX terlebih dahulu."
            }
            Result.failure(IllegalStateException(msg))
        }
    }

    suspend fun provisionModuleWifi(
        ip: String = "192.168.4.1",
        port: Int = 80,
        serialNumber: String,
        ssid: String,
        password: String,
        timeoutMs: Int = 4500,
        authSerial: String = serialNumber
    ): ProvisionResult = withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        val cleanSerial = sanitizePathToken(serialNumber)
        val cleanAuthSerial = sanitizePathToken(authSerial).takeIf { it.length >= 6 } ?: cleanSerial
        val cleanSsid = ssid.trim().replace("\r", "").replace("\n", "")
        val cleanPass = password.replace("\r", "").replace("\n", "")

        if (!NetworkValidator.isPrivateLanIp(cleanIp)) {
            return@withContext ProvisionResult.Failure("Alamat pemasangan perangkat tidak valid.")
        }
        if (!NetworkValidator.isValidPort(port)) {
            return@withContext ProvisionResult.Failure("Setelan koneksi tidak valid.")
        }
        if (cleanSerial.length < 6) {
            return@withContext ProvisionResult.Failure("Masukkan Kode Perangkat yang valid (minimal 6 karakter).")
        }
        if (cleanSsid.isEmpty() || cleanSsid.toByteArray(Charsets.UTF_8).size > 32) {
            return@withContext ProvisionResult.Failure("Nama Hotspot ponsel harus 1 hingga 32 karakter.")
        }
        val passBytesLen = cleanPass.toByteArray(Charsets.UTF_8).size
        if (passBytesLen in 1..7 || passBytesLen > 63) {
            return@withContext ProvisionResult.Failure("Sandi Hotspot minimal 8 karakter (atau kosongkan jika tanpa sandi).")
        }

        // Kode Perangkat hanya ikut di form bila memang diganti (di Setup AP), selain itu tidak perlu dikirim
        val formSerial = if (cleanSerial.equals(cleanAuthSerial, ignoreCase = true)) "" else cleanSerial
        val body = FormBody.Builder(Charsets.UTF_8)
            .add("ssid", cleanSsid)
            .add("pass", cleanPass)
            .add("newSerial", formSerial)
            .build()

        // Isi form diikat ke tanda tangan lewat digest di path
        val bodyDigest = ProtocolAuthUtils.computeHmacSha256HexUpperKey(
            cleanAuthSerial,
            "$cleanSsid\n$cleanPass\n$formSerial"
        )
        sendSignedSetup(cleanIp, port, cleanAuthSerial, "setup/wifi/$bodyDigest", body, timeoutMs)
            ?.let { return@withContext it }

        val url = try {
            HttpUrl.Builder()
                .scheme("http")
                .host(cleanIp)
                .port(port)
                .addPathSegment("${cleanAuthSerial}setup")
                .addPathSegment("wifi")
                .build()
        } catch (_: IllegalArgumentException) {
            return@withContext ProvisionResult.Failure("Format Kode Perangkat tidak valid.")
        }

        val request = Request.Builder()
            .url(url)
            .post(body)
            .header("Connection", "close")
            .header("User-Agent", "Sarama_SmartKey-Android/${BuildConfig.VERSION_NAME}")
            .build()

        try {
            clientForTimeout(timeoutMs).newCall(request).execute().use { response ->
                val rawBody = response.peekBody(MAX_RESPONSE_BYTES).string().trim()
                parseProvisionActionResult(rawBody, response.code)
            }
        } catch (e: IOException) {
            ProvisionResult.Failure(
                message = "Gagal mengirim setelan ke perangkat: koneksi terputus."
            )
        }
    }

    suspend fun resetModuleWifiToSetupAp(
        ip: String,
        port: Int,
        serialNumber: String,
        timeoutMs: Int = 3500
    ): ProvisionResult = withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        val cleanSerial = sanitizePathToken(serialNumber)
        if (!NetworkValidator.isPrivateLanIp(cleanIp)) {
            return@withContext ProvisionResult.Failure("Alamat koneksi perangkat tidak valid.")
        }
        if (!NetworkValidator.isValidPort(port)) {
            return@withContext ProvisionResult.Failure("Setelan koneksi tidak valid.")
        }
        if (cleanSerial.length < 6) {
            return@withContext ProvisionResult.Failure("Kode Perangkat harus valid untuk mereset setelan Hotspot.")
        }

        sendSignedSetup(cleanIp, port, cleanSerial, "setup/resetwifi", FormBody.Builder().build(), timeoutMs)
            ?.let { return@withContext it }

        val url = try {
            HttpUrl.Builder()
                .scheme("http")
                .host(cleanIp)
                .port(port)
                .addPathSegment("${cleanSerial}setup")
                .addPathSegment("resetwifi")
                .build()
        } catch (_: IllegalArgumentException) {
            return@withContext ProvisionResult.Failure("Format perintah reset tidak valid.")
        }

        val emptyBody = FormBody.Builder().build()
        val request = Request.Builder()
            .url(url)
            .post(emptyBody)
            .header("Connection", "close")
            .header("User-Agent", "Sarama_SmartKey-Android/${BuildConfig.VERSION_NAME}")
            .build()

        try {
            clientForTimeout(timeoutMs).newCall(request).execute().use { response ->
                val rawBody = response.peekBody(MAX_RESPONSE_BYTES).string().trim()
                parseProvisionActionResult(rawBody, response.code)
            }
        } catch (e: IOException) {
            ProvisionResult.Failure(
                message = "Gagal menghubungi perangkat: koneksi terputus."
            )
        }
    }

    /** null = firmware lama tanpa jalur setup bertanda tangan (modul asli), pemanggil boleh memakai jalur lama. */
    private suspend fun sendSignedSetup(
        cleanIp: String,
        port: Int,
        cleanSerial: String,
        signedPath: String,
        body: RequestBody,
        timeoutMs: Int
    ): ProvisionResult? {
        val res = trySendHttpHmacCommand(
            client = clientForTimeout(timeoutMs),
            cleanIp = cleanIp,
            port = port,
            cleanSerial = cleanSerial,
            cleanCmd = signedPath,
            postBody = body
        )
        return when {
            res is MotorCommandResult.Success -> parseProvisionActionResult(res.rawBody, res.statusCode)
            res is MotorCommandResult.Failure && res.statusCode != 404 -> ProvisionResult.Failure(
                message = if (res.statusCode == 401) "Kode Perangkat tidak cocok." else res.message,
                statusCode = res.statusCode
            )
            isGenuineLegacyModule(cleanIp, port, timeoutMs) -> null
            else -> ProvisionResult.Failure("Perangkat di jaringan tidak dikenali sebagai perangkat Autora.")
        }
    }

    private fun sanitizePathToken(raw: String): String = ProtocolAuthUtils.sanitizePathToken(raw)

    private fun sanitizeCommandPath(raw: String): String = ProtocolAuthUtils.sanitizeCommandPath(raw)

    companion object {
        const val DEFAULT_TIMEOUT_MS = 3200
        private const val MAX_RESPONSE_BYTES = 64L * 1024L

        fun computeMd5Hex(bytes: ByteArray): String = OtaFirmwareValidator.computeMd5Hex(bytes)

        internal fun computeHttpHmacHex(serial: String, nonce: String, cmdPath: String): String {
            val normCmd = cmdPath.trim().removePrefix("/").lowercase(java.util.Locale.US)
            val message = "${nonce.trim().lowercase(java.util.Locale.US)}:$normCmd"
            return ProtocolAuthUtils.computeHmacSha256HexUpperKey(serial, message)
        }

        internal fun buildSignedHttpHeaders(
            cleanSerial: String,
            nonce: String,
            cmdPath: String,
            phoneLock: Boolean,
            boundKey: id.sarama.autora.data.PhoneIdentityKey?
        ): Triple<String, String, String?> = if (phoneLock && boundKey != null) {
            Triple(
                nonce,
                id.sarama.autora.data.PhoneKeyManager.computeHttpAuth2Signature(boundKey, cleanSerial, nonce, cmdPath),
                boundKey.phoneId
            )
        } else {
            Triple(nonce, computeHttpHmacHex(cleanSerial, nonce, cmdPath), null)
        }

        fun createDefaultSharedClient(): OkHttpClient = OkHttpClient.Builder()
            .socketFactory(LocalSubnetSocketFactory())
            .connectionPool(ConnectionPool(2, 5L, TimeUnit.SECONDS))
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .build()
        private val PERCENT_ENCODED_REGEX = Regex("%[0-9A-Fa-f]{2}")
        private val TITLE_REGEX = Regex("<title>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        private val P_REGEX = Regex("<p>(.*?)</p>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

        fun parseProvisioningInfo(rawBody: String): ProvisioningApInfo? {
            if (!rawBody.startsWith("{")) return null
            return try {
                val obj = SimpleJsonParser.parse(rawBody) as? Map<*, *> ?: return null
                if ((obj["ok"] as? Boolean) != true) return null
                val device = (obj["device"] as? String).orEmpty()
                val isRecognized = device.contains("Bikora", ignoreCase = true) ||
                    device.contains("SmartKey", ignoreCase = true) ||
                    device.contains("Sarama", ignoreCase = true)
                if (!isRecognized) return null
                ProvisioningApInfo(
                    deviceName = device,
                    firmwareVersion = (obj["firmware"] as? String).orEmpty(),
                    setupMode = (obj["setupMode"] as? Boolean) == true,
                    provisioned = (obj["provisioned"] as? Boolean) == true,
                    serialHint = (obj["serialHint"] as? String).orEmpty(),
                    deviceSerial = (obj["deviceSerial"] as? String).orEmpty(),
                    requireSerial = (obj["requireSerial"] as? Boolean) ?: true,
                    apSsid = (obj["apSsid"] as? String).orEmpty(),
                    apPassMode = (obj["apPassMode"] as? String)?.ifBlank { "default" } ?: "default",
                    apIp = (obj["apIp"] as? String)?.ifBlank { "192.168.4.1" } ?: "192.168.4.1"
                )
            } catch (_: Exception) {
                null
            }
        }

        fun parseProvisionActionResult(rawBody: String, statusCode: Int): ProvisionResult {
            val obj = try {
                if (rawBody.startsWith("{")) SimpleJsonParser.parse(rawBody) as? Map<*, *> else null
            } catch (_: Exception) {
                null
            }
            val msg = (obj?.get("message") as? String)?.takeIf { it.isNotBlank() }
            val okFlag = (obj?.get("ok") as? Boolean) ?: true
            if (statusCode in 200..299 && okFlag) {
                return ProvisionResult.Success(
                    message = msg ?: "Setelan Hotspot perangkat berhasil diperbarui.",
                    targetMode = (obj?.get("mode") as? String).orEmpty()
                )
            }
            val errMsg = when (statusCode) {
                404 -> "Kode Perangkat tidak cocok."
                429 -> "Terlalu banyak percobaan Kode salah. Tunggu 20 detik."
                else -> msg ?: rawBody.take(180).ifBlank { "Gagal memproses setelan Hotspot." }
            }
            return ProvisionResult.Failure(message = errMsg, statusCode = statusCode)
        }

        fun parseModuleResponse(rawBody: String): ModuleStatusBits? {
            val trimmed = rawBody.trim()
            if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
                runCatching {
                    val map = SimpleJsonParser.parse(trimmed) as? Map<*, *> ?: return@runCatching
                    fun optStr(key: String): String = (map[key] as? String).orEmpty()
                    fun optBool(key: String, default: Boolean = false): Boolean = when (val v = map[key]) {
                        is Boolean -> v
                        is Number -> v.toInt() != 0
                        is String -> v.equals("true", ignoreCase = true) || v == "1"
                        else -> default
                    }
                    fun optBoolOr(vararg keys: String, default: Boolean = false): Boolean {
                        for (k in keys) {
                            if (map.containsKey(k)) return optBool(k, default)
                        }
                        return default
                    }
                    fun optFloat(key: String, default: Float = 0f): Float = when (val v = map[key]) {
                        is Number -> v.toFloat()
                        is String -> v.toFloatOrNull() ?: default
                        else -> default
                    }

                    val hasStructuredFields = map.containsKey("kontak") ||
                        map.containsKey("terkunci") ||
                        map.containsKey("ac")
                    val codeStr = optStr("code").trim()
                    if (hasStructuredFields) {
                        val isCar = optStr("vehicleType").equals("car", ignoreCase = true) ||
                            optStr("device").contains("Car", ignoreCase = true) ||
                            map.containsKey("terkunci") || map.containsKey("ac")
                        val alarmDoor = optBool("alarm_pintu", false)
                        val alarmBrakeArmed = optBool("alarm_rem", false)
                        val alarmBrakeTriggered = optBool("alarm_rem_bunyi", false)
                        val ignTamper = optBool("ign_tamper", false)
                        val hijackStage = (map["hijack_stage"] as? Number)?.toInt()
                            ?: (map["hijack_stage"] as? String)?.toIntOrNull()
                            ?: 0
                        val motorAlert = optBool("alert", false) || codeStr == "2"
                        return ModuleStatusBits(
                            rawTitle = codeStr.ifEmpty { "json" },
                            ignitionOn = optBool("kontak", false),
                            lockModeAman = optBoolOr("mode_aman", "modeAman", default = false),
                            hasExtendedRemote = true,
                            remoteOn = optBoolOr("rf_aktif", "remot", "remoteOn", default = true),
                            autoStartOn = optBoolOr("proximity", "autoStart", default = false),
                            triggerAlertVibration = alarmDoor || alarmBrakeTriggered || ignTamper || hijackStage > 0 || motorAlert,
                            vehicleType = if (isCar) "car" else "motor",
                            acOn = optBool("ac", false),
                            doorsLocked = optBool("terkunci", false),
                            hazardOn = optBool("sein", false),
                            hasHazardField = map.containsKey("sein"),
                            engineRunning = optBoolOr("mesin", "engineOn", default = false),
                            hasEngineField = map.containsKey("mesin") || map.containsKey("engineOn"),
                            alarmDoor = alarmDoor,
                            alarmBrake = alarmBrakeArmed,
                            alarmBrakeRinging = alarmBrakeTriggered,
                            handbrakeOn = optBool("handbrake", false),
                            autoLockRemOn = optBool("auto_lock_rem", false),
                            antiBegalOn = optBool("anti_begal", true),
                            remoteStartAllowed = optBool("remote_start_izin", true),
                            hijackStage = hijackStage,
                            immoCutActive = optBool("immo_cut", false),
                            ignTamperActive = ignTamper,
                            batteryVolts = optFloat("battV", 0f),
                            vibrationSensitivityLevel = ((map["vibLevel"] as? Number)?.toInt()
                                ?: (map["vibLevel"] as? String)?.toIntOrNull()
                                ?: 2).coerceIn(1, 3),
                            antiBegalKeySec = ((map["antiBegalKeySec"] as? Number)?.toInt()
                                ?: (map["antiBegalKeySec"] as? String)?.toIntOrNull()
                                ?: 0),
                            rfAllowNoPhone = optBoolOr("rfAllowNoPhone", "rf_tanpa_hp", default = false),
                            emergencyPinSet = optBool("emergPinSet", false),
                            physicalKeyOn = optBool("physicalKeyOn", false),
                            moduleTempHigh = optBool("tempHigh", false),
                            lastAlarmReason = optStr("lastAlarm").trim().takeIf { it.isNotEmpty() && !it.equals("none", ignoreCase = true) },
                            batOffsetMv = ((map["batOffsetMv"] as? Number)?.toInt()
                                ?: (map["batOffsetMv"] as? String)?.toIntOrNull())?.coerceIn(-500, 500),
                            starterCooldownSec = ((map["starterCooldownSec"] as? Number)?.toInt()
                                ?: (map["starterCooldownSec"] as? String)?.toIntOrNull()
                                ?: 0).coerceIn(0, 30),
                            resetReason = optStr("resetReason").trim().lowercase().takeIf { it.isNotEmpty() },
                            bootCount = ((map["bootCount"] as? Number)?.toInt()
                                ?: (map["bootCount"] as? String)?.toIntOrNull())?.takeIf { it > 0 },
                            stateSeq = ((map["stateSeq"] as? Number)?.toLong()
                                ?: (map["stateSeq"] as? String)?.toLongOrNull())?.takeIf { it > 0L },
                            stateSource = optStr("src").trim().lowercase().takeIf { it.isNotEmpty() },
                            warmupRemSec = ((map["warmupRemSec"] as? Number)?.toInt()
                                ?: (map["warmupRemSec"] as? String)?.toIntOrNull())?.coerceIn(0, 900),
                            warmupOn = (map["warmup"] as? Boolean) ?: (map["remote_start"] as? Boolean)
                        )
                    }
                    if (codeStr.isNotEmpty() && optStr("type").equals("status", ignoreCase = true)) {
                        return parseModuleResponse(codeStr)
                    }
                }
            }

            val titleMatch = TITLE_REGEX.find(rawBody)?.groupValues?.getOrNull(1)?.trim()
            val pMatch = P_REGEX.find(rawBody)?.groupValues?.getOrNull(1)?.trim()
            val title = titleMatch?.ifEmpty { null } ?: pMatch?.ifEmpty { null } ?: rawBody.trim()

            if (title == "2") {
                return ModuleStatusBits(
                    rawTitle = title,
                    ignitionOn = false,
                    lockModeAman = false,
                    hasExtendedRemote = false,
                    remoteOn = false,
                    autoStartOn = false,
                    triggerAlertVibration = true
                )
            }

            if (title.equals("satu", ignoreCase = true)) {
                return ModuleStatusBits(
                    rawTitle = title,
                    ignitionOn = true,
                    lockModeAman = false,
                    hasExtendedRemote = false,
                    remoteOn = false,
                    autoStartOn = false,
                    triggerAlertVibration = false
                )
            }

            if (title.equals("nol", ignoreCase = true)) {
                return ModuleStatusBits(
                    rawTitle = title,
                    ignitionOn = false,
                    lockModeAman = false,
                    hasExtendedRemote = false,
                    remoteOn = false,
                    autoStartOn = false,
                    triggerAlertVibration = false
                )
            }

            if ((title.length == 3 || title.length == 5) && title.all { it == '0' || it == '1' }) {
                val hasExtended = title.length == 5
                return ModuleStatusBits(
                    rawTitle = title,
                    ignitionOn = title[0] == '1',
                    lockModeAman = title[1] == '1',
                    hasExtendedRemote = hasExtended,
                    remoteOn = if (hasExtended) title[3] == '1' else false,
                    autoStartOn = if (hasExtended) title[4] == '1' else false,
                    triggerAlertVibration = false
                )
            }
            return null
        }

        fun parseRfAllowNoPhoneFromRawJson(rawBody: String): Boolean? {
            val trimmed = rawBody.trim()
            if (!trimmed.startsWith("{")) return null
            val map = runCatching { SimpleJsonParser.parse(trimmed) as? Map<*, *> }.getOrNull() ?: return null
            val raw = if (map.containsKey("rfAllowNoPhone")) {
                map["rfAllowNoPhone"]
            } else if (map.containsKey("rf_tanpa_hp")) {
                map["rf_tanpa_hp"]
            } else {
                return null
            }
            return when (raw) {
                is Boolean -> raw
                is String -> when {
                    raw.equals("true", ignoreCase = true) || raw == "1" -> true
                    raw.equals("false", ignoreCase = true) || raw == "0" -> false
                    else -> null
                }
                is Number -> when (raw.toInt()) {
                    1 -> true
                    0 -> false
                    else -> null
                }
                else -> null
            }
        }
    }
}
