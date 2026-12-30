package id.sarama.autora.network

/**
 * Unified telemetry status JSON parser shared by WebSocket and BLE 5.0 GATT clients
 * to guarantee identical field parsing across both transports.
 */
internal object ModuleTelemetryParser {
    // Matches firmware BATTERY_LOW_WARN_V & BATTERY_OVERCHARGE_V (ESP32-C3 Motor & Car)
    const val BATTERY_LOW_WARN_V = 11.6f
    const val BATTERY_OVERCHARGE_WARN_V = 14.8f

    data class ParsedStatusPush(
        val statusCode: String,
        val statusPush: WsModuleEvent.StatusPush
    )

    fun parseStatusPush(
        jsonObj: Map<*, *>,
        rawPayload: String,
        ip: String,
        wsPort: Int,
        bleConnectedOverride: Boolean? = null
    ): ParsedStatusPush {
        val statusCode = (jsonObj["code"] as? String)?.trim()
            ?: jsonObj["code"]?.toString()?.trim().orEmpty()
        val parsedStatus = MotorHttpClient.parseModuleResponse(rawPayload)
            ?: statusCode.takeIf { it.isNotEmpty() }?.let { MotorHttpClient.parseModuleResponse(it) }
        val rssi = (jsonObj["rssi"] as? Number)?.toInt()
        val rssiThreshold = (jsonObj["rssiThreshold"] as? Number)?.toInt()
        val silentMode = jsonObj["silent"] as? Boolean
        val vibrationSensor = jsonObj["vibrationSensor"] as? Boolean
        val autoEvent = (jsonObj["autoEvent"] as? String)
            ?.trim()
            ?.lowercase()
            ?.takeIf { it.isNotEmpty() && it != "none" }
        val autoEventSeq = (jsonObj["autoEventSeq"] as? Number)?.toLong()
        val engineOn = (jsonObj["engineOn"] as? Boolean) ?: (jsonObj["mesin"] as? Boolean)
        val smartClicks = (jsonObj["smartClicks"] as? Number)?.toInt()
        val smartProcessing = jsonObj["smartProcessing"] as? Boolean
        val starterCrankMs = (jsonObj["starterCrankMs"] as? Number)?.toInt()
        val fuelPumpDelayMs = (jsonObj["fuelPumpDelayMs"] as? Number)?.toInt()
        val batteryVolts = (jsonObj["battV"] as? Number)?.toFloat()?.takeIf { it > 5.0f && it < 25.0f }
        val crankMinVolts = (jsonObj["crankMinV"] as? Number)?.toFloat()?.takeIf { it > 4.0f && it < 25.0f }
        val moduleTempC = (jsonObj["tempC"] as? Number)?.toFloat()?.takeIf { it > -30.0f && it < 140.0f && it != 0.0f }
        val batteryLow = jsonObj["battLow"] as? Boolean
        val batteryOvercharge = jsonObj["battHigh"] as? Boolean
        val bleConnected = bleConnectedOverride ?: (jsonObj["ble"] as? Boolean)
        val valetMode = jsonObj["bengkel"] as? Boolean
        val firmwareWarmup = (jsonObj["warmup"] as? Boolean) ?: (jsonObj["remote_start"] as? Boolean)
        val vibLevel = (jsonObj["vibLevel"] as? Number)?.toInt()?.takeIf { it in 1..3 }
        val antiBegalKeySec = (jsonObj["antiBegalKeySec"] as? Number)?.toInt()
            ?.takeIf { it == 0 || it == 10 || it == 15 || it == 20 }
        val rfAllowNoPhone = (jsonObj["rfAllowNoPhone"] as? Boolean) ?: (jsonObj["rf_tanpa_hp"] as? Boolean)
        val emergencyPinSet = jsonObj["emergPinSet"] as? Boolean
        val rollCount = (jsonObj["rollCount"] as? Number)?.toInt()
        val cutoffSec = (jsonObj["cutSec"] as? Number)?.toInt()
        val phoneLock = jsonObj["phoneLock"] as? Boolean
    val phoneMask = (jsonObj["phoneMask"] as? Number)?.toInt()
    val phonePairMode = (jsonObj["phonePairMode"] as? Number)?.toInt()
    val phonePairRemSec = (jsonObj["phonePairRemSec"] as? Number)?.toInt()
    val phoneAccess = if (phoneLock != null) {
        PhoneAccessStatus(
            supportsPhoneLock = true,
            phoneLock = phoneLock,
            phoneMask = phoneMask ?: 0,
            phonePairMode = phonePairMode ?: 0,
            phonePairRemSec = (phonePairRemSec ?: 0).coerceIn(0, 180)
        )
    } else null
    val lending = if (rollCount == null && cutoffSec == null) {
            null
        } else {
            LendingStatus(
                supportsPasses = rollCount != null,
                cutoffSec = cutoffSec,
                loanMin = (jsonObj["loanMin"] as? Number)?.toInt(),
                guestPinMin = (jsonObj["guestPinMin"] as? Number)?.toInt() ?: 0,
                rfNoPhoneMin = (jsonObj["rfNoPhoneMin"] as? Number)?.toInt() ?: 0,
                rollCount = rollCount ?: 0,
                rollLearn = (jsonObj["rollLearn"] as? Number)?.toInt() ?: 0,
                rollBattLow = jsonObj["rollBattLow"] as? Boolean ?: false,
                basicRemoteEqual = jsonObj["rfSetara"] as? Boolean ?: false,
                basicWithoutPhone = jsonObj["rfBiasaBebas"] as? Boolean,
                basicMask = (jsonObj["rfMask"] as? Number)?.toInt(),
                rollMask = (jsonObj["rollMask"] as? Number)?.toInt()
            )
        }
        // Hanya modul mobil 3.0.38+ yang mengirim ini; kolom servis dan pengisian dikirim bila berarti saja
        val carExtras = (jsonObj["buka_rem_tangan"] as? Boolean)?.let { bukaRemTangan ->
            CarExtras(
                unlockOnHandbrake = bukaRemTangan,
                retainedAcc = jsonObj["acc_tahan"] as? Boolean ?: false,
                chargingWeak = jsonObj["isi_lemah"] as? Boolean ?: false,
                serviceIntervalHours = (jsonObj["servisInterval"] as? Number)?.toInt() ?: 0,
                serviceRemainingHours = (jsonObj["servisSisa"] as? Number)?.toInt() ?: 0,
                engineHours = (jsonObj["jamMesin"] as? Number)?.toInt() ?: 0,
                serviceDue = jsonObj["servisPerlu"] as? Boolean ?: false,
                engineLimit = jsonObj["batas_mesin"] as? Boolean ?: true,
                batteryCalibration = jsonObj["batOffsetMv"] is Number
            )
        }
        val keylessStart = jsonObj["keylessStart"] as? Boolean
        val standTest = (jsonObj["standTest"] as? Number)?.toInt()?.let { StandTest.entries.getOrNull(it) }
        val physicalKeyOn = jsonObj["physicalKeyOn"] as? Boolean
        val moduleTempHigh = jsonObj["tempHigh"] as? Boolean
        val lastAlarmReason = (jsonObj["lastAlarm"] as? String)
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("none", ignoreCase = true) }
        val batOffsetMv = (jsonObj["batOffsetMv"] as? Number)?.toInt()?.coerceIn(-500, 500)
        val starterCooldownSec = (jsonObj["starterCooldownSec"] as? Number)?.toInt()?.coerceIn(0, 30)
        val resetReason = (jsonObj["resetReason"] as? String)
            ?.trim()
            ?.lowercase()
            ?.takeIf { it.isNotEmpty() }
        val bootCount = (jsonObj["bootCount"] as? Number)?.toInt()?.takeIf { it > 0 }
        val protoVer = (jsonObj["protoVer"] as? Number)?.toInt()?.takeIf { it > 0 }
        val stateSeq = (jsonObj["stateSeq"] as? Number)?.toLong()?.takeIf { it > 0L }
        val stateSource = (jsonObj["src"] as? String)
            ?.trim()
            ?.lowercase()
            ?.takeIf { it.isNotEmpty() }
        val warmupRemSec = (jsonObj["warmupRemSec"] as? Number)?.toInt()?.coerceIn(0, 900)

        return ParsedStatusPush(
            statusCode = statusCode,
            statusPush = WsModuleEvent.StatusPush(
                ip = ip,
                wsPort = wsPort,
                parsedStatus = parsedStatus,
                rssi = rssi,
                silentMode = silentMode,
                rawPayload = rawPayload,
                rssiThreshold = rssiThreshold,
                autoEvent = autoEvent,
                autoEventSeq = autoEventSeq,
                engineOn = engineOn,
                smartClicks = smartClicks,
                smartProcessing = smartProcessing,
                starterCrankMs = starterCrankMs,
                fuelPumpDelayMs = fuelPumpDelayMs,
                vibrationSensorOn = vibrationSensor,
                batteryVolts = batteryVolts,
                crankMinVolts = crankMinVolts,
                moduleTempC = moduleTempC,
                batteryLow = batteryLow,
                batteryOvercharge = batteryOvercharge,
                bleConnected = bleConnected,
                valetModeOn = valetMode,
                firmwareWarmupOn = firmwareWarmup,
                vibrationSensitivityLevel = vibLevel,
                antiBegalKeySec = antiBegalKeySec,
                rfAllowNoPhone = rfAllowNoPhone,
                emergencyPinSet = emergencyPinSet,
                lending = lending,
                phoneAccess = phoneAccess,
                carExtras = carExtras,
                keylessStart = keylessStart,
                standTest = standTest,
                physicalKeyOn = physicalKeyOn,
                moduleTempHigh = moduleTempHigh,
                lastAlarmReason = lastAlarmReason,
                batOffsetMv = batOffsetMv,
                starterCooldownSec = starterCooldownSec,
                resetReason = resetReason,
                bootCount = bootCount,
                protoVer = protoVer,
                stateSeq = stateSeq,
                stateSource = stateSource,
                warmupRemSec = warmupRemSec
            )
        )
    }

    fun formatResetReason(raw: String?): String? = when (raw?.trim()?.lowercase()) {
        "power_on" -> "Daya Hidup Normal"
        "brownout" -> "Drop Tegangan / Brownout"
        "wdt" -> "Watchdog (EMI / Hang)"
        "sw" -> "Restart Sistem / Pembaruan"
        "panic" -> "Crash Sistem"
        "ext" -> "Reset Eksternal"
        "other" -> "Reset Lainnya"
        else -> null
    }

    fun isWarningResetReason(raw: String?): Boolean = when (raw?.trim()?.lowercase()) {
        "brownout", "wdt", "panic" -> true
        else -> false
    }

    fun formatLastAlarmReason(raw: String?): String? = when (raw?.trim()?.lowercase()) {
        "door" -> "Pintu dibuka paksa"
        "brake" -> "Pedal rem diinjak saat terkunci"
        "vibration" -> "Getaran berulang"
        "tamper_ig1" -> "Jumper paksa +12V IG1"
        "tamper_key" -> "Paksa kunci fisik"
        "anti_hijack" -> "Anti-Begal saat mesin dihidupkan jarak jauh"
        "anti_begal" -> "Anti-Begal aktif"
        "panic" -> "Tombol Panic Anti-Begal"
        "low_batt_cutoff" -> "Aki kritis (Wi-Fi dihemat)"
        "temp_high" -> "Suhu perangkat tinggi"
        else -> null
    }
}

/**
 * Status akses sementara dari firmware (PIN tamu, remote tanpa HP, remote rolling code). Menit = sisa waktu.
 * [supportsPasses] false = firmware hanya melaporkan [cutoffSec] (motor ESP8266 sebelum 3.1.0).
 * [basicRemoteEqual] true = remote biasa berhak sama dengan rolling code (motor ESP8266 mulai 3.1.1, ESP32-C3 mulai 3.0.36).
 * [basicWithoutPhone] = remote biasa ikut izin "Tanpa HP" (motor ESP8266 mulai 3.1.8, motor ESP32-C3 mulai 3.0.43, mobil mulai 3.0.39).
 * null = firmware lama.
 * [basicMask] = tombol remote biasa yang terdaftar: bit 0..3 Utama, bit 4..7 Cadangan. [rollMask] = bit 0 Utama, bit 1 Cadangan.
 * [cutoffSec] = detik sejak sirine anti-begal sampai mesin dimatikan otomatis. 0 = mati, null = firmware lama.
 * [loanMin] = sisa menit "Sedang dipinjamkan" (anti-begal tidak memutus mesin). 0 = tidak dipinjamkan, null = tidak didukung.
 */
data class CarExtras(
    val unlockOnHandbrake: Boolean,
    val retainedAcc: Boolean,
    val chargingWeak: Boolean,
    val serviceIntervalHours: Int,
    val serviceRemainingHours: Int,
    val engineHours: Int,
    val serviceDue: Boolean,
    val engineLimit: Boolean = true,
    /** Firmware mobil yang mengenal kalibrasi tegangan aki. */
    val batteryCalibration: Boolean = true
)

data class PhoneAccessStatus(
    val supportsPhoneLock: Boolean = false,
    val phoneLock: Boolean = false,
    val phoneMask: Int = 0,
    val phonePairMode: Int = 0,
    val phonePairRemSec: Int = 0
) {
    val hasPrimary: Boolean get() = (phoneMask and 1) != 0
    val hasBackup: Boolean get() = (phoneMask and 2) != 0
    val pairedCount: Int get() = (if (hasPrimary) 1 else 0) + (if (hasBackup) 1 else 0)
}

data class LendingStatus(
    val supportsPasses: Boolean = true,
    val cutoffSec: Int? = null,
    val loanMin: Int? = null,
    val guestPinMin: Int = 0,
    val rfNoPhoneMin: Int = 0,
    val rollCount: Int = 0,
    val rollLearn: Int = 0,
    val rollBattLow: Boolean = false,
    val basicRemoteEqual: Boolean = false,
    val basicWithoutPhone: Boolean? = null,
    val basicMask: Int? = null,
    val rollMask: Int? = null
) {
    /** Firmware yang mengenal remote biasa Cadangan, hapus satu per satu, dan izin sendiri untuk remote biasa. */
    val supportsTwoBasicRemotes: Boolean get() = basicWithoutPhone != null

    /** [remote] 1 = Utama, 2 = Cadangan. Firmware lama hanya mengirim jumlahnya. */
    fun isRollingRegistered(remote: Int): Boolean =
        rollMask?.let { it and (1 shl (remote - 1)) != 0 } ?: (rollCount >= remote)
}

/** Nilai `rfNoPhoneMin` dari modul untuk "tanpa HP, selalu" (PASS_SELALU di access_pass.h). */
const val RF_NO_PHONE_ALWAYS_MIN = 65535

/** Kapan remote RF boleh membuka dan menghidupkan kendaraan. */
enum class RemoteAccess { ALWAYS, TEMPORARY, PHONE_REQUIRED }

/** Sama dengan aturan `rfTanpaHpBoleh` di modul: tanpa PIN Darurat, remote tidak pernah dibatasi supaya pemilik tidak terkunci di luar. */
fun remoteAccess(rfAllowNoPhone: Boolean, emergencyPinSet: Boolean, lending: LendingStatus?): RemoteAccess = when {
    rfAllowNoPhone && lending?.supportsPasses == true && lending.rfNoPhoneMin < RF_NO_PHONE_ALWAYS_MIN -> RemoteAccess.TEMPORARY
    rfAllowNoPhone -> RemoteAccess.ALWAYS
    !emergencyPinSet && lending?.basicRemoteEqual == true -> RemoteAccess.ALWAYS
    else -> RemoteAccess.PHONE_REQUIRED
}

/** Remote biasa mengikuti [remoteAccess], tetapi hanya bila izinnya sendiri menyala. Tanpa PIN Darurat tidak pernah dibatasi. */
fun basicRemoteAccess(rfAllowNoPhone: Boolean, emergencyPinSet: Boolean, lending: LendingStatus?): RemoteAccess =
    if (emergencyPinSet && lending?.basicWithoutPhone == false) {
        RemoteAccess.PHONE_REQUIRED
    } else {
        remoteAccess(rfAllowNoPhone, emergencyPinSet, lending)
    }

/** Hasil uji standar samping motor. Urutannya sama dengan angka "standTest" dari modul. */
enum class StandTest {
    NOT_TESTED,
    PASSED,
    RUNNING,

    /** Modul tanpa sensor tegangan: pemilik yang menjawab apakah mesin mati. */
    AWAITING_ANSWER,
    FAILED
}
