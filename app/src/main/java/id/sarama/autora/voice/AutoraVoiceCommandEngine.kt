package id.sarama.autora.voice

import id.sarama.autora.data.MotorAction
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Kategori hasil interpretasi suara untuk pewarnaan UI dan perilaku umpan balik.
 */
enum class VoiceOutcomeCategory {
    SUCCESS,
    INFO,
    NEEDS_OWNER_VERIFICATION,
    PRIVACY_BLOCKED,
    SAFETY_BLOCKED,
    UNAVAILABLE,
    NOT_UNDERSTOOD
}

/**
 * Profil ringkas kendaraan di Garasi untuk pencocokan perintah ganti kendaraan via suara.
 */
data class VoiceVehicleProfile(
    val id: Long,
    val name: String,
    val isCar: Boolean
)

/**
 * Snapshot skalar kondisi kendaraan aktif (murni JVM, tanpa ketergantungan Android).
 */
data class VoiceVehicleContext(
    val isCarMode: Boolean,
    val vehicleName: String,
    val isConnected: Boolean,
    val isHardwareMismatch: Boolean = false,
    val isEngineRunning: Boolean = false,
    val ignitionOn: Boolean = false,
    val lockModeAman: Boolean = false,
    val carDoorsLocked: Boolean = false,
    val carAcOn: Boolean = false,
    val carHandbrakeOn: Boolean = false,
    val carRemoteStartAllowed: Boolean = true,
    val carAntiBegalOn: Boolean = true,
    val silenceMode: Boolean = false,
    val vibrationSensorEnabled: Boolean = true,
    val valetModeEnabled: Boolean = false,
    val keylessEnabled: Boolean = false,
    val hasBatteryAdc: Boolean = true,
    val hasBle: Boolean = true,
    val batteryVolts: Float? = null,
    val chargingWeak: Boolean = false,
    val overcharge: Boolean = false,
    val moduleTempC: Float? = null,
    val moduleTempHigh: Boolean = false,
    val moduleRssi: Int? = null,
    val isBleActive: Boolean = false,
    val warmUpRunning: Boolean = false,
    val warmUpRemainingSeconds: Int = 0,
    val hasParkingSpot: Boolean = false,
    val parkingNote: String = "",
    val parkingAgeMinutes: Long? = null,
    val oilDaysRemaining: Long? = null,
    val oilDueLabel: String? = null,
    val stnkDaysRemaining: Long? = null,
    val stnkDueLabel: String? = null,
    val availableVehicles: List<VoiceVehicleProfile> = emptyList()
)

/**
 * Hasil perintah suara. Setiap varian selalu membawa [spokenReply] berbahasa Indonesia alami
 * yang disesuaikan dengan kendaraan aktif (Motor/Mobil) serta kondisi real-time.
 */
sealed class VoiceCommandOutcome {
    abstract val displayTitle: String
    abstract val displaySubtitle: String
    abstract val spokenReply: String
    abstract val category: VoiceOutcomeCategory

    data class ExecuteMotorAction(
        val action: MotorAction,
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val spokenReply: String,
        override val category: VoiceOutcomeCategory = VoiceOutcomeCategory.SUCCESS
    ) : VoiceCommandOutcome()

    data class StartWarmUp(
        val minutes: Int,
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val spokenReply: String,
        override val category: VoiceOutcomeCategory = VoiceOutcomeCategory.SUCCESS
    ) : VoiceCommandOutcome()

    data class ExtendWarmUp(
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val spokenReply: String,
        override val category: VoiceOutcomeCategory = VoiceOutcomeCategory.SUCCESS
    ) : VoiceCommandOutcome()

    data class CancelWarmUpKeepRunning(
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val spokenReply: String,
        override val category: VoiceOutcomeCategory = VoiceOutcomeCategory.SUCCESS
    ) : VoiceCommandOutcome()

    data class ToggleValetMode(
        val targetEnable: Boolean,
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val spokenReply: String,
        override val category: VoiceOutcomeCategory = VoiceOutcomeCategory.SUCCESS
    ) : VoiceCommandOutcome()

    data class ToggleSilenceMode(
        val targetEnable: Boolean,
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val spokenReply: String,
        override val category: VoiceOutcomeCategory = VoiceOutcomeCategory.SUCCESS
    ) : VoiceCommandOutcome()

    data class ToggleKeyless(
        val targetEnable: Boolean,
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val spokenReply: String,
        override val category: VoiceOutcomeCategory = VoiceOutcomeCategory.SUCCESS
    ) : VoiceCommandOutcome()

    data class CaptureParkingSpot(
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val spokenReply: String,
        override val category: VoiceOutcomeCategory = VoiceOutcomeCategory.SUCCESS
    ) : VoiceCommandOutcome()

    data class OpenParkingSheet(
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val spokenReply: String,
        override val category: VoiceOutcomeCategory = VoiceOutcomeCategory.INFO
    ) : VoiceCommandOutcome()

    data class SelectVehicle(
        val motorId: Long,
        val vehicleName: String,
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val spokenReply: String,
        override val category: VoiceOutcomeCategory = VoiceOutcomeCategory.SUCCESS
    ) : VoiceCommandOutcome()

    data class SwitchVehicleMode(
        val targetIsCar: Boolean,
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val spokenReply: String,
        override val category: VoiceOutcomeCategory = VoiceOutcomeCategory.SUCCESS
    ) : VoiceCommandOutcome()

    data class TriggerQuickReconnect(
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val spokenReply: String,
        override val category: VoiceOutcomeCategory = VoiceOutcomeCategory.INFO
    ) : VoiceCommandOutcome()

    data class RequiresOwnerVerification(
        val verificationTitle: String,
        val verificationSubtitle: String,
        val action: MotorAction,
        val verifiedSpokenReply: String,
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val spokenReply: String,
        override val category: VoiceOutcomeCategory = VoiceOutcomeCategory.NEEDS_OWNER_VERIFICATION
    ) : VoiceCommandOutcome()

    data class SpeakOnly(
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val spokenReply: String,
        override val category: VoiceOutcomeCategory
    ) : VoiceCommandOutcome()
}

/**
 * Mesin interpretasi perintah suara Bahasa Indonesia murni (offline, 100% lokal, tanpa dependensi Android).
 *
 * Aturan utama:
 * 1. Perintah dasar dijalankan langsung TANPA konfirmasi dengan balasan ucapan kontekstual.
 * 2. Tindakan yang menurunkan keamanan (matikan Sensor Getar / matikan Anti-Begal Mobil) wajib verifikasi pemilik.
 * 3. Pengaturan privasi/rahasia (PIN, Pola, Remote, Backup Garasi, Reset, Serial, Kunci Ponsel) selalu ditolak via suara.
 * 4. Mesin hidup TIDAK BOLEH dimatikan via suara demi keselamatan berkendara.
 */
object AutoraVoiceCommandEngine {

    private const val MIN_WARMUP_MINUTES = 1
    private const val MAX_WARMUP_MINUTES = 15
    private const val DEFAULT_MOTOR_WARMUP_MINUTES = 3
    private const val DEFAULT_CAR_WARMUP_MINUTES = 5

    private val OFF_KEYWORDS = setOf(
        "mati", "matikan", "matiin", "nonaktif", "nonaktifkan", "off", "tutup", "hentikan", "stop", "diam", "diamkan", "batal", "batalkan"
    )
    private val ON_KEYWORDS = setOf(
        "nyala", "nyalakan", "nyalain", "hidup", "hidupkan", "hidupin", "aktif", "aktifkan", "on", "buka", "pasang"
    )
    private val SWITCH_VERBS = setOf(
        "pindah", "ganti", "pilih", "pakai", "ubah"
    )

    private val INDONESIAN_NUMBERS = mapOf(
        "satu" to 1,
        "se" to 1,
        "dua" to 2,
        "tiga" to 3,
        "empat" to 4,
        "lima" to 5,
        "enam" to 6,
        "tujuh" to 7,
        "delapan" to 8,
        "sembilan" to 9,
        "sepuluh" to 10,
        "sebelas" to 11,
        "dua belas" to 12,
        "tiga belas" to 13,
        "empat belas" to 14,
        "lima belas" to 15
    )

    fun suggestedPhrases(isCarMode: Boolean): List<String> = if (isCarMode) {
        listOf(
            "Status mobil",
            "Kunci pintu",
            "Buka pintu",
            "Panaskan 5 menit",
            "Nyalakan ACC",
            "Cek aki",
            "Cari mobil",
            "Hazard pintu aktif"
        )
    } else {
        listOf(
            "Status motor",
            "Kunci motor",
            "Nyalakan mesin",
            "Panaskan 3 menit",
            "Cek aki",
            "Cari motor",
            "Dimana parkir",
            "Mode senyap"
        )
    }

    fun interpret(rawTranscript: String, ctx: VoiceVehicleContext): VoiceCommandOutcome {
        val normalized = normalize(rawTranscript)
        val kindWord = if (ctx.isCarMode) "mobil" else "motor"
        val name = ctx.vehicleName.ifBlank { if (ctx.isCarMode) "Mobil" else "Motor" }

        if (normalized.isBlank()) {
            return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Belum ada suara",
                displaySubtitle = "Ucapkan perintah seperti \"status $kindWord\"",
                spokenReply = "Saya belum mendengar perintah Anda. Silakan ucapkan perintah untuk $name.",
                category = VoiceOutcomeCategory.NOT_UNDERSTOOD
            )
        }

        val padded = " $normalized "
        val words = normalized.split(' ').filter { it.isNotEmpty() }.toSet()

        // 1. PRIORITAS PERTAMA: Blokir perintah privasi / rahasia agar selalu lewat Setelan dengan verifikasi pemilik
        if (isPrivacyOrSecretCommand(padded, words)) {
            return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Dibatasi demi Privasi",
                displaySubtitle = "Atur langsung di Setelan dengan verifikasi pemilik",
                spokenReply = "Pengaturan itu bersifat pribadi dan rahasia, jadi tidak bisa dijalankan lewat perintah suara. Silakan buka menu Setelan dengan verifikasi pemilik.",
                category = VoiceOutcomeCategory.PRIVACY_BLOCKED
            )
        }

        // 2. Bantuan & sapaan (selalu tersedia offline)
        if (isHelpOrGreeting(padded, words)) {
            return buildHelpOutcome(ctx, name)
        }

        // 3. Pindah kendaraan spesifik dari Garasi atau ganti Mode Motor / Mobil (tersedia offline)
        resolveVehicleOrModeSwitch(padded, words, ctx)?.let { return it }

        // 4. Lokasi Parkir (tersedia offline)
        if (isSaveParkingCommand(padded, words)) {
            return VoiceCommandOutcome.CaptureParkingSpot(
                displayTitle = "Simpan Lokasi Parkir",
                displaySubtitle = "Mencatat titik GPS untuk $name",
                spokenReply = "Siap, saya simpan titik parkir $name sekarang."
            )
        }
        if (isCheckParkingCommand(padded, words, isConnected = ctx.isConnected)) {
            return buildParkingCheckOutcome(ctx, name)
        }

        // 5. Pengingat Servis, Ganti Oli & Pajak STNK (tersedia offline)
        if (isMaintenanceQuery(padded, words)) {
            return buildMaintenanceOutcome(ctx, name)
        }

        // 6. Sambung ulang perangkat (tersedia offline)
        if (isReconnectCommand(padded, words)) {
            return if (ctx.isConnected) {
                VoiceCommandOutcome.SpeakOnly(
                    displayTitle = "Sudah Terhubung",
                    displaySubtitle = buildConnectionBadge(ctx),
                    spokenReply = "$name sudah terhubung dengan baik.",
                    category = VoiceOutcomeCategory.INFO
                )
            } else {
                VoiceCommandOutcome.TriggerQuickReconnect(
                    displayTitle = "Menyambungkan $name",
                    displaySubtitle = "Mencari perangkat via Wi-Fi / Bluetooth",
                    spokenReply = "Baik, saya coba sambungkan kembali ke $name."
                )
            }
        }

        // 7. Kueri Koneksi, Status, Aki, dan Suhu (responsif saat online maupun offline)
        if (isConnectionQuery(padded, words)) {
            return buildConnectionQueryOutcome(ctx, name)
        }
        if (isBatteryQuery(padded, words)) {
            return buildBatteryOutcome(ctx, name)
        }
        if (isTempQuery(padded, words)) {
            return buildTempOutcome(ctx, name)
        }
        if (isStatusQuery(padded, words)) {
            return buildStatusOutcome(ctx, name)
        }

        // --- Mulai di sini semua perintah membutuhkan koneksi & kesesuaian perangkat ---
        if (ctx.isHardwareMismatch) {
            val expectedWord = if (ctx.isCarMode) "mobil" else "motor"
            val oppositeWord = if (ctx.isCarMode) "motor" else "mobil"
            return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Mode Tidak Sesuai",
                displaySubtitle = "Perangkat terhubung berbeda dari mode $expectedWord",
                spokenReply = "Maaf, modul yang sedang terhubung tidak cocok dengan mode $expectedWord. Silakan pindah ke mode $oppositeWord terlebih dahulu.",
                category = VoiceOutcomeCategory.UNAVAILABLE
            )
        }

        if (!ctx.isConnected) {
            return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "$name Belum Terhubung",
                displaySubtitle = "Sambungkan perangkat untuk menjalankan perintah",
                spokenReply = "$name belum terhubung. Silakan sambungkan dulu, atau ucapkan sambungkan ulang.",
                category = VoiceOutcomeCategory.UNAVAILABLE
            )
        }

        // 8. GUARD KESELAMATAN JALAN RAYA: jangan pernah mematikan mesin hidup lewat suara
        if (isStopEngineOrIgnitionCommand(padded, words)) {
            return handleStopEngineOrIgnition(padded, words, ctx, name)
        }

        // 9. Tindakan yang menurunkan keamanan: wajib verifikasi pemilik (PIN/Pola/Biometrik)
        if (isVibrationSensorCommand(padded, words)) {
            return handleVibrationSensor(words, ctx, name)
        }
        if (isAntiBegalCommand(padded)) {
            return handleAntiBegal(words, ctx, name)
        }

        // 10. Panic Alarm & Hentikan Alarm
        if (isPanicAlarmCommand(padded, words)) {
            return VoiceCommandOutcome.ExecuteMotorAction(
                action = MotorAction.PANIC_ALARM,
                displayTitle = "Mode Panic Aktif",
                displaySubtitle = "Sirene & hazard darurat 30 detik",
                spokenReply = "Mode panik diaktifkan untuk $name. Sirene dan hazard menyala selama tiga puluh detik."
            )
        }
        if (isStopAlarmCommand(padded, words)) {
            val action = if (ctx.isCarMode) MotorAction.CAR_ALARM_STOP else MotorAction.MODE_NORMAL
            return VoiceCommandOutcome.ExecuteMotorAction(
                action = action,
                displayTitle = "Hentikan Alarm",
                displaySubtitle = action.label,
                spokenReply = if (ctx.isCarMode) {
                    "Siap, sirene alarm $name dihentikan."
                } else {
                    "Siap, alarm $name dihentikan dan beralih ke Mode Normal."
                }
            )
        }

        // 11. Pemanasan Mesin (Warm-Up)
        if (isWarmUpCommand(padded, words)) {
            return handleWarmUp(normalized, words, ctx, name)
        }

        // 12. Fitur khusus Mobil (isolasi tegas jika dipakai di Mode Motor)
        resolveCarSpecificCommand(padded, words, ctx, name)?.let { return it }

        // 13. Mode Senyap / Bersuara
        if (isSilenceCommand(padded, words)) {
            return handleSilenceMode(padded, words, name)
        }

        // 14. Mode Bengkel / Valet
        if (isValetCommand(padded, words)) {
            val targetEnable = resolveOnOffTarget(words, defaultWhenAmbiguous = !ctx.valetModeEnabled)
            return VoiceCommandOutcome.ToggleValetMode(
                targetEnable = targetEnable,
                displayTitle = if (targetEnable) "Mode Bengkel ON" else "Mode Bengkel OFF",
                displaySubtitle = if (targetEnable) "Kunci fisik dapat menyalakan $kindWord" else "Keamanan normal diaktifkan kembali",
                spokenReply = if (targetEnable) {
                    "Siap, Mode Bengkel untuk $name diaktifkan."
                } else {
                    "Siap, Mode Bengkel untuk $name dimatikan. Keamanan kembali normal."
                }
            )
        }

        // 15. Keyless / Auto Buka / Proximity
        if (isKeylessCommand(padded, words)) {
            val targetEnable = resolveOnOffTarget(words, defaultWhenAmbiguous = !ctx.keylessEnabled)
            val label = if (ctx.isCarMode) "Auto Buka / Kunci" else "Keyless"
            return VoiceCommandOutcome.ToggleKeyless(
                targetEnable = targetEnable,
                displayTitle = "$label ${if (targetEnable) "ON" else "OFF"}",
                displaySubtitle = if (targetEnable) "Aktif otomatis saat mendekat" else "Kendali kembali manual",
                spokenReply = if (targetEnable) {
                    "Siap, fitur $label untuk $name diaktifkan."
                } else {
                    "Siap, fitur $label untuk $name dimatikan."
                }
            )
        }

        // 16. Hemat Daya / Mode Tidur (khusus Motor tanpa Bluetooth saat kontak & mesin mati)
        if (isSleepCommand(padded, words)) {
            return handleSleepMode(ctx, name)
        }

        // 17. Cari Kendaraan / Klakson
        if (isFindVehicleCommand(padded, words)) {
            return VoiceCommandOutcome.ExecuteMotorAction(
                action = MotorAction.FIND_VEHICLE,
                displayTitle = "Cari ${if (ctx.isCarMode) "Mobil" else "Motor"}",
                displaySubtitle = "Membunyikan isyarat lokasi",
                spokenReply = "Baik, saya bunyikan isyarat lokasi untuk menemukan $name."
            )
        }

        // 18. Nyalakan Mesin / Starter
        if (isStartEngineCommand(padded, words)) {
            return handleStartEngine(ctx, name)
        }

        // 19. Nyalakan Kontak
        if (isIgnitionOnCommand(padded, words)) {
            val action = if (ctx.isCarMode) MotorAction.CAR_KONTAK_ON else MotorAction.IGNITION_ON
            return VoiceCommandOutcome.ExecuteMotorAction(
                action = action,
                displayTitle = action.label,
                displaySubtitle = "Mengaktifkan kelistrikan kontak",
                spokenReply = "Siap, kontak $name dinyalakan."
            )
        }

        // 20. Buka Kunci / Buka Pintu / Mode Normal
        if (isUnlockOrNormalCommand(padded, words)) {
            return handleUnlockOrNormal(words, ctx, name)
        }

        // 21. Kunci / Kunci Pintu / Mode Aman
        if (isLockOrSafeCommand(padded, words)) {
            return handleLockOrSafe(padded, ctx, name)
        }

        // Fallback tidak dikenali
        val examples = if (ctx.isCarMode) {
            "Coba ucapkan kunci pintu, nyalakan ACC, panaskan 5 menit, atau status mobil."
        } else {
            "Coba ucapkan kunci motor, nyalakan mesin, panaskan 3 menit, atau cek aki."
        }
        return VoiceCommandOutcome.SpeakOnly(
            displayTitle = "Perintah Belum Dikenali",
            displaySubtitle = examples,
            spokenReply = "Maaf, saya belum mengerti perintah itu. $examples",
            category = VoiceOutcomeCategory.NOT_UNDERSTOOD
        )
    }

    private fun normalize(raw: String): String =
        raw.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun hasAnyPhrase(padded: String, vararg phrases: String): Boolean =
        phrases.any { padded.contains(" $it ") }

    private fun isPrivacyOrSecretCommand(padded: String, words: Set<String>): Boolean {
        if (hasAnyPhrase(
                padded,
                "kata sandi",
                "pin darurat",
                "ganti pin",
                "ubah pin",
                "atur pin",
                "hapus pin",
                "hapus remote",
                "daftar remote",
                "daftarkan remote",
                "tambah remote",
                "pairing remote",
                "cadangkan garasi",
                "pulihkan garasi",
                "backup garasi",
                "restore garasi",
                "reset perangkat",
                "factory reset",
                "atur ulang perangkat",
                "hapus data",
                "nomor seri",
                "kode perangkat",
                "kunci aplikasi",
                "kunci ponsel",
                "ganti ponsel",
                "ponsel cadangan",
                "cabut ponsel",
                "lepas kunci ponsel"
            )
        ) {
            return true
        }
        return words.any { it in setOf("pin", "pola", "password", "sandi", "backup", "cadangkan", "restore", "pulihkan", "serial") }
    }

    private fun isHelpOrGreeting(padded: String, words: Set<String>): Boolean {
        if (hasAnyPhrase(
                padded,
                "bisa apa",
                "daftar perintah",
                "perintah apa",
                "cara pakai",
                "fitur apa",
                "selamat pagi",
                "selamat siang",
                "selamat sore",
                "selamat malam",
                "butuh bantuan",
                "menu bantuan"
            )
        ) {
            return true
        }
        return words.size <= 2 && words.any { it in setOf("halo", "hai", "hello", "autora", "bantuan", "help") }
    }

    private fun buildHelpOutcome(ctx: VoiceVehicleContext, name: String): VoiceCommandOutcome.SpeakOnly {
        return if (ctx.isCarMode) {
            VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Bantuan Asisten Mobil",
                displaySubtitle = "Kunci pintu, nyalakan mesin/ACC, hazard pintu, cek aki, parkir, oli & STNK",
                spokenReply = "Halo! Untuk $name, Anda bisa bilang kunci pintu, buka pintu, nyalakan mesin, panaskan 5 menit, nyalakan ACC, aktifkan hazard pintu, cari mobil, cek aki, lokasi parkir, atau jadwal oli dan STNK.",
                category = VoiceOutcomeCategory.INFO
            )
        } else {
            VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Bantuan Asisten Motor",
                displaySubtitle = "Kunci motor, nyalakan mesin, panaskan, cari motor, senyap, aki, parkir & oli",
                spokenReply = "Halo! Untuk $name, Anda bisa bilang kunci motor, buka kunci, nyalakan mesin, panaskan 3 menit, cari motor, mode senyap, cek aki, lokasi parkir, atau jadwal oli dan STNK.",
                category = VoiceOutcomeCategory.INFO
            )
        }
    }

    private fun resolveVehicleOrModeSwitch(
        padded: String,
        words: Set<String>,
        ctx: VoiceVehicleContext
    ): VoiceCommandOutcome? {
        // Hindari salah menangkap frasa perawatan seperti "kapan ganti oli Brio" sebagai pindah profil
        if (isMaintenanceQuery(padded, words) || words.any { it in setOf("oli", "stnk", "pajak") }) {
            return null
        }
        val hasSwitchVerb = words.any { it in SWITCH_VERBS } || padded.contains(" ke ")
        if (!hasSwitchVerb) return null

        // Cek pencocokan nama kendaraan spesifik dari Garasi lebih dulu (termasuk nama panggilan sebagian seperti "Brio" untuk "Honda Brio")
        val genericTokens = setOf("motor", "mobil", "autora", "sarama", "kendaraan", "mode")
        val matchedVehicle = ctx.availableVehicles
            .filter { it.name.isNotBlank() }
            .mapNotNull { profile ->
                val profileNorm = normalize(profile.name)
                if (profileNorm.isBlank()) return@mapNotNull null
                val score = when {
                    padded.contains(" $profileNorm ") -> 100 + profileNorm.length
                    else -> {
                        val pTokens = profileNorm.split(' ').filter { it.length >= 3 && it !in genericTokens }
                        val hits = pTokens.count { it in words }
                        when {
                            hits > 0 && hits == pTokens.size -> 60 + hits
                            hits > 0 -> 30 + hits
                            else -> 0
                        }
                    }
                }
                if (score > 0) profile to score else null
            }
            .maxByOrNull { it.second }
            ?.first

        if (matchedVehicle != null) {
            val typeLabel = if (matchedVehicle.isCar) "Mobil" else "Motor"
            return VoiceCommandOutcome.SelectVehicle(
                motorId = matchedVehicle.id,
                vehicleName = matchedVehicle.name,
                displayTitle = "Pindah ke ${matchedVehicle.name}",
                displaySubtitle = "Profil $typeLabel di Garasi",
                spokenReply = "Siap, berpindah ke profil $typeLabel ${matchedVehicle.name}."
            )
        }

        if (hasAnyPhrase(padded, "mode mobil", "ke mobil", "pilih mobil", "ganti mobil", "pakai mobil", "pindah mobil")) {
            return VoiceCommandOutcome.SwitchVehicleMode(
                targetIsCar = true,
                displayTitle = "Mode Mobil",
                displaySubtitle = "Beralih ke kokpit mobil",
                spokenReply = if (ctx.isCarMode) {
                    "Saat ini Anda sudah berada di Mode Mobil."
                } else {
                    "Siap, beralih ke Mode Mobil."
                }
            )
        }

        if (hasAnyPhrase(padded, "mode motor", "ke motor", "pilih motor", "ganti motor", "pakai motor", "pindah motor")) {
            return VoiceCommandOutcome.SwitchVehicleMode(
                targetIsCar = false,
                displayTitle = "Mode Motor",
                displaySubtitle = "Beralih ke kokpit motor",
                spokenReply = if (!ctx.isCarMode) {
                    "Saat ini Anda sudah berada di Mode Motor."
                } else {
                    "Siap, beralih ke Mode Motor."
                }
            )
        }

        return null
    }

    private fun isSaveParkingCommand(padded: String, words: Set<String>): Boolean =
        hasAnyPhrase(
            padded,
            "simpan parkir",
            "tandai parkir",
            "catat parkir",
            "parkir di sini",
            "parkir disini",
            "simpan lokasi parkir"
        ) || (words.contains("parkir") && words.any { it in setOf("simpan", "tandai", "catat") })

    private fun isCheckParkingCommand(
        padded: String,
        words: Set<String>,
        isConnected: Boolean
    ): Boolean {
        if (hasAnyPhrase(
                padded,
                "dimana parkir",
                "di mana parkir",
                "lokasi parkir",
                "cek parkir",
                "catatan parkir",
                "tempat parkir",
                "posisi parkir",
                "parkir dimana",
                "parkir di mana"
            ) || (words.contains("parkir") && words.any { it in setOf("dimana", "mana", "lokasi", "cek", "catatan", "lihat", "buka") })
        ) {
            return true
        }
        // Saat offline, "dimana motor/mobil" langsung membuka titik parkir tersimpan alih-alih gagal mencari klakson
        return !isConnected && hasAnyPhrase(
            padded,
            "dimana motor",
            "di mana motor",
            "dimana mobil",
            "di mana mobil",
            "dimana kendaraan",
            "di mana kendaraan"
        )
    }

    private fun buildParkingCheckOutcome(ctx: VoiceVehicleContext, name: String): VoiceCommandOutcome.OpenParkingSheet {
        if (!ctx.hasParkingSpot) {
            return VoiceCommandOutcome.OpenParkingSheet(
                displayTitle = "Parkir Belum Tersimpan",
                displaySubtitle = "Ketuk Simpan di panel Lokasi Parkir",
                spokenReply = "Belum ada titik parkir yang tersimpan untuk $name. Saya buka panel parkir agar Anda bisa menyimpannya."
            )
        }
        val ageText = formatParkingAge(ctx.parkingAgeMinutes)
        val noteText = ctx.parkingNote.trim().takeIf { it.isNotEmpty() }?.let { " Catatan: $it." }.orEmpty()
        return VoiceCommandOutcome.OpenParkingSheet(
            displayTitle = "Lokasi Parkir $name",
            displaySubtitle = buildString {
                if (ageText != null) append("Tersimpan $ageText") else append("Titik GPS tersedia")
                if (ctx.parkingNote.isNotBlank()) append(" • ${ctx.parkingNote.trim()}")
            },
            spokenReply = "Lokasi parkir $name tersimpan${ageText?.let { " $it" }.orEmpty()}.$noteText Saya buka panel parkir."
        )
    }

    private fun isMaintenanceQuery(padded: String, words: Set<String>): Boolean {
        // Biarkan "mode servis" / "servis mode" ditangani sebagai Mode Bengkel (Valet)
        if (hasAnyPhrase(padded, "mode servis", "servis mode")) return false
        return words.any { it in setOf("oli", "stnk", "pajak", "servis", "service") } ||
            hasAnyPhrase(padded, "ganti oli", "jadwal perawatan", "pengingat servis")
    }

    private fun buildMaintenanceOutcome(ctx: VoiceVehicleContext, name: String): VoiceCommandOutcome.SpeakOnly {
        val parts = mutableListOf<String>()
        val oilDays = ctx.oilDaysRemaining
        when {
            oilDays == null -> parts.add("jadwal ganti oli belum diatur")
            oilDays < 0L -> parts.add("ganti oli sudah lewat ${-oilDays} hari")
            oilDays == 0L -> parts.add("hari ini jadwal ganti oli")
            else -> parts.add("ganti oli tinggal $oilDays hari lagi${ctx.oilDueLabel?.let { ", sekitar $it" }.orEmpty()}")
        }
        val stnkDays = ctx.stnkDaysRemaining
        when {
            stnkDays == null -> parts.add("tanggal pajak STNK belum diatur")
            stnkDays < 0L -> parts.add("pajak STNK sudah lewat ${-stnkDays} hari")
            stnkDays == 0L -> parts.add("hari ini jatuh tempo pajak STNK")
            else -> parts.add("pajak STNK tinggal $stnkDays hari lagi${ctx.stnkDueLabel?.let { ", jatuh tempo $it" }.orEmpty()}")
        }
        val spoken = "Untuk $name, ${parts.joinToString(", dan ")}."
        return VoiceCommandOutcome.SpeakOnly(
            displayTitle = "Perawatan $name",
            displaySubtitle = parts.joinToString(" • ").replaceFirstChar { it.uppercase(Locale.ROOT) },
            spokenReply = spoken,
            category = VoiceOutcomeCategory.INFO
        )
    }

    private fun isReconnectCommand(padded: String, words: Set<String>): Boolean =
        hasAnyPhrase(padded, "sambung ulang", "hubungkan ulang", "konek ulang", "cari perangkat") ||
            words.any { it in setOf("sambungkan", "hubungkan", "konek", "connect", "reconnect") }

    private fun isConnectionQuery(padded: String, words: Set<String>): Boolean =
        hasAnyPhrase(padded, "cek sinyal", "cek koneksi", "apakah terhubung", "sudah terhubung", "status koneksi") ||
            words.any { it in setOf("sinyal", "koneksi", "terhubung", "nyambung") }

    private fun buildConnectionQueryOutcome(ctx: VoiceVehicleContext, name: String): VoiceCommandOutcome.SpeakOnly {
        if (!ctx.isConnected) {
            return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Tidak Terhubung",
                displaySubtitle = "Aktifkan Hotspot atau Bluetooth di dekat $name",
                spokenReply = "Saat ini $name belum terhubung. Pastikan Hotspot atau Bluetooth aktif di dekat kendaraan.",
                category = VoiceOutcomeCategory.INFO
            )
        }
        val linkText = if (ctx.hasBle && ctx.isBleActive) "Bluetooth dan Wi-Fi" else "Wi-Fi"
        val rssiText = ctx.moduleRssi?.let { rssi ->
            val quality = when {
                rssi >= -60 -> "sangat kuat"
                rssi >= -72 -> "kuat"
                rssi >= -82 -> "cukup"
                else -> "lemah"
            }
            " dengan sinyal $quality"
        }.orEmpty()
        return VoiceCommandOutcome.SpeakOnly(
            displayTitle = "Terhubung ($linkText)",
            displaySubtitle = ctx.moduleRssi?.let { "RSSI $it dBm" } ?: "Koneksi aktif",
            spokenReply = "$name terhubung melalui $linkText$rssiText.",
            category = VoiceOutcomeCategory.INFO
        )
    }

    private fun isBatteryQuery(padded: String, words: Set<String>): Boolean =
        words.any { it in setOf("aki", "baterai", "batre", "volt", "voltase", "tegangan") } ||
            hasAnyPhrase(padded, "cek aki", "daya aki", "kondisi aki", "kesehatan aki")

    private fun buildBatteryOutcome(ctx: VoiceVehicleContext, name: String): VoiceCommandOutcome.SpeakOnly {
        if (!ctx.isConnected) {
            return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Data Aki Offline",
                displaySubtitle = "Sambungkan $name untuk membaca tegangan aki",
                spokenReply = "$name sedang tidak terhubung, jadi tegangan aki belum bisa dibaca.",
                category = VoiceOutcomeCategory.UNAVAILABLE
            )
        }
        if (!ctx.hasBatteryAdc) {
            return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Sensor Aki Tidak Tersedia",
                displaySubtitle = "Modul ini tidak memiliki pembacaan tegangan aki",
                spokenReply = "Maaf, modul yang terpasang di $name belum mendukung pembacaan tegangan aki otomatis.",
                category = VoiceOutcomeCategory.INFO
            )
        }
        val volts = ctx.batteryVolts
            ?: return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Menunggu Data Aki",
                displaySubtitle = "Belum ada pembacaan tegangan terbaru",
                spokenReply = "Data tegangan aki $name belum diterima. Coba beberapa detik lagi.",
                category = VoiceOutcomeCategory.INFO
            )
        val spokenVolts = formatIndonesianDecimal(volts)
        val healthNote = when {
            ctx.overcharge -> "Perhatian, pengisian terdeteksi terlalu tinggi."
            ctx.chargingWeak && ctx.isEngineRunning -> "Perhatian, pengisian aki saat mesin hidup terdeteksi lemah."
            volts < 11.6f -> "Tegangan tergolong rendah, sebaiknya segera diperiksa atau diisi."
            volts < 12.2f -> "Aki mulai lemah."
            else -> "Kondisi aki sehat."
        }
        return VoiceCommandOutcome.SpeakOnly(
            displayTitle = "Aki ${String.format(Locale.US, "%.2f", volts)} V",
            displaySubtitle = healthNote,
            spokenReply = "Tegangan aki $name saat ini $spokenVolts volt. $healthNote",
            category = VoiceOutcomeCategory.INFO
        )
    }

    private fun isTempQuery(padded: String, words: Set<String>): Boolean =
        words.any { it in setOf("suhu", "temperatur", "derajat") } ||
            hasAnyPhrase(padded, "cek suhu", "berapa panas", "seberapa panas", "modul panas", "panas gak", "panas tidak")

    private fun buildTempOutcome(ctx: VoiceVehicleContext, name: String): VoiceCommandOutcome.SpeakOnly {
        if (!ctx.isConnected) {
            return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Data Suhu Offline",
                displaySubtitle = "Sambungkan $name untuk membaca suhu perangkat",
                spokenReply = "$name sedang tidak terhubung, jadi suhu perangkat belum bisa dibaca.",
                category = VoiceOutcomeCategory.UNAVAILABLE
            )
        }
        val temp = ctx.moduleTempC
            ?: return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Sensor Suhu Tidak Tersedia",
                displaySubtitle = "Belum ada data suhu dari perangkat",
                spokenReply = "Data suhu perangkat di $name belum tersedia.",
                category = VoiceOutcomeCategory.INFO
            )
        val rounded = temp.roundToInt()
        val note = if (ctx.moduleTempHigh) "Suhu tergolong tinggi, pastikan sirkulasi udara perangkat baik." else "Suhu dalam batas normal."
        return VoiceCommandOutcome.SpeakOnly(
            displayTitle = "Suhu $rounded°C",
            displaySubtitle = note,
            spokenReply = "Suhu perangkat $name saat ini $rounded derajat Celsius. $note",
            category = VoiceOutcomeCategory.INFO
        )
    }

    private fun isStatusQuery(padded: String, words: Set<String>): Boolean =
        hasAnyPhrase(
            padded,
            "cek status",
            "status motor",
            "status mobil",
            "status kendaraan",
            "kondisi motor",
            "kondisi mobil",
            "kondisi kendaraan",
            "cek motor",
            "cek mobil",
            "cek kendaraan",
            "gimana motor",
            "gimana mobil",
            "bagaimana kondisi"
        ) || words.any { it in setOf("status", "laporan", "ringkasan") }

    private fun buildStatusOutcome(ctx: VoiceVehicleContext, name: String): VoiceCommandOutcome.SpeakOnly {
        if (!ctx.isConnected) {
            val parkPart = if (ctx.hasParkingSpot) " Lokasi parkir terakhir tersimpan." else ""
            return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "$name Offline",
                displaySubtitle = "Belum terhubung ke modul kendaraan",
                spokenReply = "$name saat ini belum terhubung.$parkPart",
                category = VoiceOutcomeCategory.INFO
            )
        }

        val parts = mutableListOf<String>()
        if (ctx.isCarMode) {
            parts.add(if (ctx.carDoorsLocked || ctx.lockModeAman) "pintu terkunci" else "pintu terbuka")
            parts.add(if (ctx.isEngineRunning) "mesin hidup" else if (ctx.ignitionOn) "kontak menyala" else "mesin mati")
            if (ctx.carAcOn) parts.add("ACC aktif")
        } else {
            parts.add(if (ctx.lockModeAman) "terkunci dalam Mode Aman" else "dalam Mode Normal")
            parts.add(if (ctx.isEngineRunning) "mesin hidup" else if (ctx.ignitionOn) "kontak menyala" else "mesin mati")
        }
        if (ctx.warmUpRunning) {
            val mins = (ctx.warmUpRemainingSeconds + 59) / 60
            parts.add("pemanasan berjalan sekitar $mins menit lagi")
        }
        if (ctx.hasBatteryAdc && ctx.batteryVolts != null) {
            parts.add("aki ${formatIndonesianDecimal(ctx.batteryVolts)} volt")
        }
        ctx.moduleTempC?.let { t ->
            parts.add("suhu perangkat ${t.roundToInt()} derajat Celsius")
        }
        if (ctx.silenceMode) parts.add("Mode Senyap aktif")
        if (ctx.valetModeEnabled) parts.add("Mode Bengkel aktif")

        return VoiceCommandOutcome.SpeakOnly(
            displayTitle = "Status $name",
            displaySubtitle = parts.take(3).joinToString(" • ").replaceFirstChar { it.uppercase(Locale.ROOT) },
            spokenReply = "Status $name saat ini: ${parts.joinToString(", ")}.",
            category = VoiceOutcomeCategory.INFO
        )
    }

    private fun isStopEngineOrIgnitionCommand(padded: String, words: Set<String>): Boolean {
        if (hasAnyPhrase(
                padded,
                "matikan mesin",
                "matiin mesin",
                "stop mesin",
                "stop engine",
                "matikan motor",
                "matiin motor",
                "matikan mobil",
                "matiin mobil",
                "kontak off",
                "off kontak",
                "matikan kontak",
                "matiin kontak",
                "nonaktifkan kontak",
                "cabut kontak"
            )
        ) {
            return true
        }
        return words.any { it in setOf("mati", "matikan", "matiin", "stop", "off") } &&
            words.any { it in setOf("mesin", "kontak") }
    }

    private fun handleStopEngineOrIgnition(
        padded: String,
        words: Set<String>,
        ctx: VoiceVehicleContext,
        name: String
    ): VoiceCommandOutcome {
        if (ctx.isEngineRunning) {
            return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Dibatasi demi Keselamatan",
                displaySubtitle = "Tahan tombol kokpit atau pakai kunci fisik",
                spokenReply = "Demi keselamatan berkendara, mesin $name yang sedang hidup tidak bisa dimatikan lewat suara. Silakan tahan tombol kokpit atau gunakan kunci fisik.",
                category = VoiceOutcomeCategory.SAFETY_BLOCKED
            )
        }
        val askedIgnition = words.contains("kontak") || padded.contains(" kontak ")
        if (askedIgnition) {
            if (!ctx.ignitionOn) {
                return VoiceCommandOutcome.SpeakOnly(
                    displayTitle = "Kontak Sudah Mati",
                    displaySubtitle = name,
                    spokenReply = "Kontak $name sudah dalam kondisi mati.",
                    category = VoiceOutcomeCategory.INFO
                )
            }
            val action = if (ctx.isCarMode) MotorAction.CAR_KONTAK_OFF else MotorAction.IGNITION_OFF
            return VoiceCommandOutcome.ExecuteMotorAction(
                action = action,
                displayTitle = action.label,
                displaySubtitle = "Mematikan kontak $name",
                spokenReply = "Siap, kontak $name dimatikan."
            )
        }
        return VoiceCommandOutcome.SpeakOnly(
            displayTitle = "Mesin Sudah Mati",
            displaySubtitle = name,
            spokenReply = "Mesin $name saat ini sudah dalam kondisi mati.",
            category = VoiceOutcomeCategory.INFO
        )
    }

    private fun isVibrationSensorCommand(padded: String, words: Set<String>): Boolean =
        hasAnyPhrase(padded, "sensor getar", "getar off", "getar on") ||
            (words.contains("getar") && words.any { it in OFF_KEYWORDS || it in ON_KEYWORDS })

    private fun handleVibrationSensor(
        words: Set<String>,
        ctx: VoiceVehicleContext,
        name: String
    ): VoiceCommandOutcome {
        val targetEnable = resolveOnOffTarget(words, defaultWhenAmbiguous = !ctx.vibrationSensorEnabled)
        return if (targetEnable) {
            VoiceCommandOutcome.ExecuteMotorAction(
                action = MotorAction.VIBRATION_SENSOR_ON,
                displayTitle = "Sensor Getar ON",
                displaySubtitle = "Perlindungan getaran aktif",
                spokenReply = "Siap, sensor getar $name diaktifkan."
            )
        } else {
            VoiceCommandOutcome.RequiresOwnerVerification(
                verificationTitle = "Nonaktifkan Sensor Getar",
                verificationSubtitle = "Konfirmasi pemilik sebelum mematikan sensor getar $name",
                action = MotorAction.VIBRATION_SENSOR_OFF,
                verifiedSpokenReply = "Terverifikasi. Sensor getar $name dimatikan.",
                displayTitle = "Perlu Verifikasi Pemilik",
                displaySubtitle = "Mematikan sensor getar menurunkan keamanan",
                spokenReply = "Mematikan sensor getar menurunkan keamanan $name. Silakan verifikasi identitas pemilik terlebih dahulu."
            )
        }
    }

    private fun isAntiBegalCommand(padded: String): Boolean =
        hasAnyPhrase(padded, "anti begal", "antibegal")

    private fun handleAntiBegal(
        words: Set<String>,
        ctx: VoiceVehicleContext,
        name: String
    ): VoiceCommandOutcome {
        if (!ctx.isCarMode) {
            return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Atur di Setelan Motor",
                displaySubtitle = "Anti-Begal motor berada di Setelan → Keamanan",
                spokenReply = "Untuk motor $name, pengaturan Anti-Begal dikelola di menu Setelan Keamanan demi privasi dan keamanan Anda.",
                category = VoiceOutcomeCategory.PRIVACY_BLOCKED
            )
        }
        val targetEnable = resolveOnOffTarget(words, defaultWhenAmbiguous = !ctx.carAntiBegalOn)
        return if (targetEnable) {
            VoiceCommandOutcome.ExecuteMotorAction(
                action = MotorAction.CAR_ANTI_BEGAL_ON,
                displayTitle = "Anti-Begal ON",
                displaySubtitle = "Perlindungan Anti-Begal mobil aktif",
                spokenReply = "Siap, Anti-Begal untuk $name diaktifkan."
            )
        } else {
            VoiceCommandOutcome.RequiresOwnerVerification(
                verificationTitle = "Nonaktifkan Anti-Begal",
                verificationSubtitle = "Konfirmasi pemilik sebelum mematikan Anti-Begal $name",
                action = MotorAction.CAR_ANTI_BEGAL_OFF,
                verifiedSpokenReply = "Terverifikasi. Anti-Begal $name dimatikan.",
                displayTitle = "Perlu Verifikasi Pemilik",
                displaySubtitle = "Mematikan Anti-Begal menurunkan keamanan mobil",
                spokenReply = "Mematikan Anti-Begal bersifat sensitif bagi keamanan $name. Silakan verifikasi identitas pemilik terlebih dahulu."
            )
        }
    }

    private fun isPanicAlarmCommand(padded: String, words: Set<String>): Boolean =
        hasAnyPhrase(padded, "alarm darurat", "mode darurat", "mode panik", "mode panic", "tolong bunyikan", "bunyi darurat") ||
            words.any { it in setOf("panic", "panik", "darurat") }

    private fun isStopAlarmCommand(padded: String, words: Set<String>): Boolean =
        hasAnyPhrase(padded, "matikan alarm", "hentikan alarm", "stop alarm", "matikan sirine", "hentikan sirine", "diamkan alarm", "matikan sirene") ||
            (words.any { it in setOf("alarm", "sirine", "sirene") } && words.any { it in OFF_KEYWORDS })

    private fun isWarmUpCommand(padded: String, words: Set<String>): Boolean =
        words.any { it in setOf("panaskan", "panasin", "pemanasan", "warmup") } ||
            hasAnyPhrase(padded, "warm up", "hangatkan mesin")

    private fun handleWarmUp(
        normalized: String,
        words: Set<String>,
        ctx: VoiceVehicleContext,
        name: String
    ): VoiceCommandOutcome {
        if (words.any { it in setOf("tambah", "perpanjang", "lanjut", "lanjutkan") }) {
            return if (ctx.warmUpRunning) {
                VoiceCommandOutcome.ExtendWarmUp(
                    displayTitle = "Perpanjang Pemanasan",
                    displaySubtitle = "Menambah 1 menit timer pemanasan",
                    spokenReply = "Siap, pemanasan $name diperpanjang satu menit."
                )
            } else {
                VoiceCommandOutcome.SpeakOnly(
                    displayTitle = "Tidak Ada Pemanasan Aktif",
                    displaySubtitle = "Ucapkan \"panaskan mesin\" untuk memulai",
                    spokenReply = "Saat ini pemanasan $name belum berjalan.",
                    category = VoiceOutcomeCategory.INFO
                )
            }
        }
        if (words.any { it in setOf("batal", "batalkan", "hentikan", "stop", "matikan", "matiin") }) {
            return if (ctx.warmUpRunning) {
                VoiceCommandOutcome.CancelWarmUpKeepRunning(
                    displayTitle = "Batalkan Timer Pemanasan",
                    displaySubtitle = "Timer berhenti, mesin tetap hidup",
                    spokenReply = "Siap, timer pemanasan $name dibatalkan dan mesin tetap hidup."
                )
            } else {
                VoiceCommandOutcome.SpeakOnly(
                    displayTitle = "Tidak Ada Pemanasan Aktif",
                    displaySubtitle = name,
                    spokenReply = "Tidak ada timer pemanasan yang sedang aktif pada $name.",
                    category = VoiceOutcomeCategory.INFO
                )
            }
        }
        if (ctx.warmUpRunning) {
            val remainingMins = ((ctx.warmUpRemainingSeconds + 59) / 60).coerceAtLeast(1)
            return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Pemanasan Sedang Berjalan",
                displaySubtitle = "Sisa sekitar $remainingMins menit • ucapkan tambah atau batalkan pemanasan",
                spokenReply = "Pemanasan $name sudah berjalan dengan sisa sekitar $remainingMins menit. Ucapkan tambah pemanasan untuk memperpanjang atau batalkan pemanasan untuk menghentikan timer.",
                category = VoiceOutcomeCategory.INFO
            )
        }
        if (ctx.isCarMode && !ctx.carRemoteStartAllowed) {
            return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Start Jarak Jauh Nonaktif",
                displaySubtitle = "Aktifkan di Setelan → Keamanan",
                spokenReply = "Start jarak jauh untuk $name sedang dinonaktifkan di Setelan Keamanan, jadi pemanasan belum bisa dimulai.",
                category = VoiceOutcomeCategory.UNAVAILABLE
            )
        }
        val defaultMins = if (ctx.isCarMode) DEFAULT_CAR_WARMUP_MINUTES else DEFAULT_MOTOR_WARMUP_MINUTES
        val minutes = extractWarmUpMinutes(normalized, defaultMins)
        val handbrakeNote = if (ctx.isCarMode && !ctx.carHandbrakeOn) {
            " Pastikan rem tangan sudah terpasang."
        } else {
            ""
        }
        return VoiceCommandOutcome.StartWarmUp(
            minutes = minutes,
            displayTitle = "Panaskan $minutes Menit",
            displaySubtitle = "Timer pemanasan $name dimulai",
            spokenReply = "Siap, pemanasan mesin $name dimulai selama $minutes menit.$handbrakeNote"
        )
    }

    private fun extractWarmUpMinutes(normalized: String, defaultMinutes: Int): Int {
        // Cari angka digit terlebih dahulu (misal "panasin 7 menit" atau "panaskan 30 menit")
        val digitMatch = Regex("\\b(\\d{1,2})\\b").find(normalized)
        if (digitMatch != null) {
            val raw = digitMatch.groupValues[1].toIntOrNull()
            if (raw != null && raw > 0) {
                return raw.coerceIn(MIN_WARMUP_MINUTES, MAX_WARMUP_MINUTES)
            }
        }
        // Cek kata bilangan majemuk lebih panjang dulu ("dua belas" sebelum "dua")
        val padded = " $normalized "
        val sortedWords = INDONESIAN_NUMBERS.entries.sortedByDescending { it.key.length }
        for ((word, value) in sortedWords) {
            if (word == "se") {
                if (padded.contains(" semenit ")) return 1
            } else if (padded.contains(" $word ")) {
                return value.coerceIn(MIN_WARMUP_MINUTES, MAX_WARMUP_MINUTES)
            }
        }
        return defaultMinutes
    }

    private fun resolveCarSpecificCommand(
        padded: String,
        words: Set<String>,
        ctx: VoiceVehicleContext,
        name: String
    ): VoiceCommandOutcome? {
        // 1. Hazard Otomatis Saat Pintu Dibuka
        if (hasAnyPhrase(padded, "hazard pintu", "hazard otomatis", "lampu hazard pintu")) {
            if (!ctx.isCarMode) {
                return motorDoesNotHaveFeatureOutcome("Hazard Otomatis Pintu", name)
            }
            val on = resolveOnOffTarget(words, defaultWhenAmbiguous = true)
            return VoiceCommandOutcome.ExecuteMotorAction(
                action = if (on) MotorAction.CAR_DOOR_HAZARD_ON else MotorAction.CAR_DOOR_HAZARD_OFF,
                displayTitle = if (on) "Hazard Pintu ON" else "Hazard Pintu OFF",
                displaySubtitle = if (on) "Hazard menyala saat pintu dibuka" else "Hazard pintu otomatis dinonaktifkan",
                spokenReply = if (on) {
                    "Siap, hazard otomatis saat pintu dibuka diaktifkan pada $name."
                } else {
                    "Siap, hazard otomatis pintu dimatikan pada $name."
                }
            )
        }

        // 2. ACC Tetap Hidup (Retained ACC)
        if (hasAnyPhrase(padded, "acc tetap", "acc tahan", "audio tetap")) {
            if (!ctx.isCarMode) {
                return motorDoesNotHaveFeatureOutcome("ACC Tetap Hidup", name)
            }
            val on = resolveOnOffTarget(words, defaultWhenAmbiguous = true)
            return VoiceCommandOutcome.ExecuteMotorAction(
                action = if (on) MotorAction.CAR_RETAINED_ACC_ON else MotorAction.CAR_RETAINED_ACC_OFF,
                displayTitle = if (on) "ACC Tetap Hidup ON" else "ACC Tetap Hidup OFF",
                displaySubtitle = if (on) "Audio tetap hidup sebentar setelah mesin mati" else "ACC ikut mati bersama mesin",
                spokenReply = if (on) {
                    "Siap, fitur ACC tetap hidup diaktifkan untuk $name."
                } else {
                    "Siap, fitur ACC tetap hidup dimatikan untuk $name."
                }
            )
        }

        // 3. ACC / Audio
        if (words.any { it in setOf("acc", "audio", "radio", "headunit") } || hasAnyPhrase(padded, "head unit", "ac mobil")) {
            if (!ctx.isCarMode) {
                return motorDoesNotHaveFeatureOutcome("ACC dan Audio", name)
            }
            val on = resolveOnOffTarget(words, defaultWhenAmbiguous = !ctx.carAcOn)
            return VoiceCommandOutcome.ExecuteMotorAction(
                action = if (on) MotorAction.CAR_AC_ON else MotorAction.CAR_AC_OFF,
                displayTitle = if (on) "ACC / Audio ON" else "ACC / Audio OFF",
                displaySubtitle = if (on) "Menyalakan aksesori & audio mobil" else "Mematikan aksesori & audio mobil",
                spokenReply = if (on) {
                    "Siap, ACC dan audio $name dinyalakan."
                } else {
                    "Siap, ACC dan audio $name dimatikan."
                }
            )
        }

        // 4. Kunci Otomatis Rem (Auto-Lock Brake)
        if (hasAnyPhrase(padded, "kunci otomatis", "auto lock", "autolock", "kunci rem")) {
            if (!ctx.isCarMode) {
                return motorDoesNotHaveFeatureOutcome("Kunci Otomatis Rem", name)
            }
            val on = resolveOnOffTarget(words, defaultWhenAmbiguous = true)
            return VoiceCommandOutcome.ExecuteMotorAction(
                action = if (on) MotorAction.CAR_AUTOLOCK_ON else MotorAction.CAR_AUTOLOCK_OFF,
                displayTitle = if (on) "Kunci Otomatis ON" else "Kunci Otomatis OFF",
                displaySubtitle = if (on) "Pintu terkunci otomatis saat rem diinjak" else "Kunci otomatis rem dimatikan",
                spokenReply = if (on) {
                    "Siap, kunci otomatis rem diaktifkan untuk $name."
                } else {
                    "Siap, kunci otomatis rem dimatikan untuk $name."
                }
            )
        }

        // 5. Buka Kunci Saat Rem Tangan
        if (hasAnyPhrase(padded, "buka rem tangan", "rem tangan otomatis", "unlock rem tangan")) {
            if (!ctx.isCarMode) {
                return motorDoesNotHaveFeatureOutcome("Buka Kunci Saat Rem Tangan", name)
            }
            val on = resolveOnOffTarget(words, defaultWhenAmbiguous = true)
            return VoiceCommandOutcome.ExecuteMotorAction(
                action = if (on) MotorAction.CAR_HANDBRAKE_UNLOCK_ON else MotorAction.CAR_HANDBRAKE_UNLOCK_OFF,
                displayTitle = if (on) "Buka Rem Tangan ON" else "Buka Rem Tangan OFF",
                displaySubtitle = if (on) "Pintu terbuka saat rem tangan ditarik" else "Buka otomatis rem tangan dimatikan",
                spokenReply = if (on) {
                    "Siap, buka kunci otomatis saat rem tangan ditarik diaktifkan untuk $name."
                } else {
                    "Siap, buka kunci otomatis saat rem tangan dimatikan untuk $name."
                }
            )
        }

        return null
    }

    private fun motorDoesNotHaveFeatureOutcome(featureName: String, name: String): VoiceCommandOutcome.SpeakOnly =
        VoiceCommandOutcome.SpeakOnly(
            displayTitle = "Khusus Mode Mobil",
            displaySubtitle = "$featureName tidak tersedia di Mode Motor",
            spokenReply = "Fitur $featureName hanya tersedia untuk mobil. Saat ini Anda sedang berada di mode motor $name.",
            category = VoiceOutcomeCategory.UNAVAILABLE
        )

    private fun isSilenceCommand(padded: String, words: Set<String>): Boolean =
        hasAnyPhrase(padded, "mode senyap", "mode hening", "mode silent", "mode bersuara", "nyalakan suara", "suara bip") ||
            words.any { it in setOf("senyap", "hening", "silent", "bisu", "bersuara", "berisik") }

    private fun handleSilenceMode(
        padded: String,
        words: Set<String>,
        name: String
    ): VoiceCommandOutcome.ToggleSilenceMode {
        val wantsLoud = words.any { it in setOf("bersuara", "berisik") } ||
            hasAnyPhrase(padded, "nyalakan suara", "aktifkan suara", "hidupkan suara")
        val targetEnable = if (wantsLoud) {
            false
        } else {
            resolveOnOffTarget(words, defaultWhenAmbiguous = true)
        }
        return VoiceCommandOutcome.ToggleSilenceMode(
            targetEnable = targetEnable,
            displayTitle = if (targetEnable) "Mode Senyap ON" else "Mode Bersuara ON",
            displaySubtitle = if (targetEnable) "Bip konfirmasi hening, sirene tetap aktif" else "Bip konfirmasi diaktifkan kembali",
            spokenReply = if (targetEnable) {
                "Siap, Mode Senyap diaktifkan untuk $name. Bip konfirmasi dimatikan, tetapi sirene alarm darurat tetap aktif."
            } else {
                "Siap, Mode Bersuara diaktifkan kembali untuk $name."
            }
        )
    }

    private fun isValetCommand(padded: String, words: Set<String>): Boolean =
        words.any { it in setOf("bengkel", "valet") } ||
            hasAnyPhrase(padded, "mode servis", "servis mode")

    private fun isKeylessCommand(padded: String, words: Set<String>): Boolean =
        words.any { it in setOf("keyless", "proximity") } ||
            hasAnyPhrase(padded, "auto buka", "otomatis buka", "buka otomatis")

    private fun isSleepCommand(padded: String, words: Set<String>): Boolean =
        hasAnyPhrase(padded, "hemat daya", "mode tidur", "mode sleep") ||
            words.any { it in setOf("sleep", "tidurkan") }

    private fun handleSleepMode(ctx: VoiceVehicleContext, name: String): VoiceCommandOutcome {
        if (ctx.isCarMode || ctx.hasBle) {
            return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Hemat Daya Tidak Diperlukan",
                displaySubtitle = "Tersedia untuk modul motor Wi-Fi tanpa Bluetooth",
                spokenReply = "Mode hemat daya tidur hanya digunakan pada modul motor Wi-Fi tanpa Bluetooth. Perangkat $name sudah mengatur daya secara otomatis.",
                category = VoiceOutcomeCategory.INFO
            )
        }
        if (ctx.ignitionOn || ctx.isEngineRunning) {
            return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Kontak Masih Menyala",
                displaySubtitle = "Matikan kontak sebelum Hemat Daya",
                spokenReply = "Matikan kontak dan mesin $name terlebih dahulu sebelum mengaktifkan Mode Hemat Daya.",
                category = VoiceOutcomeCategory.SAFETY_BLOCKED
            )
        }
        return VoiceCommandOutcome.ExecuteMotorAction(
            action = MotorAction.SLEEP,
            displayTitle = "Mode Hemat Daya",
            displaySubtitle = "Wi-Fi dimatikan, alarm tetap berjaga",
            spokenReply = "Siap, $name masuk ke Mode Hemat Daya. Koneksi Wi-Fi akan istirahat sementara alarm tetap berjaga."
        )
    }

    private fun isFindVehicleCommand(padded: String, words: Set<String>): Boolean =
        hasAnyPhrase(padded, "cari motor", "cari mobil", "cari kendaraan", "bunyikan klakson", "di mana motor", "dimana motor", "di mana mobil", "dimana mobil") ||
            words.any { it in setOf("klakson", "find") }

    private fun isStartEngineCommand(padded: String, words: Set<String>): Boolean =
        hasAnyPhrase(
            padded,
            "nyalakan mesin",
            "hidupkan mesin",
            "nyalain mesin",
            "hidupin mesin",
            "start mesin",
            "start engine",
            "nyalakan motor",
            "hidupkan motor",
            "nyalain motor",
            "hidupin motor",
            "nyalakan mobil",
            "hidupkan mobil",
            "nyalain mobil",
            "hidupin mobil"
        ) || words.contains("starter")

    private fun handleStartEngine(ctx: VoiceVehicleContext, name: String): VoiceCommandOutcome {
        if (ctx.isEngineRunning) {
            return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Mesin Sudah Hidup",
                displaySubtitle = name,
                spokenReply = "Mesin $name sudah dalam kondisi hidup.",
                category = VoiceOutcomeCategory.INFO
            )
        }
        if (ctx.isCarMode && !ctx.carRemoteStartAllowed) {
            return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Start Jarak Jauh Nonaktif",
                displaySubtitle = "Aktifkan di Setelan → Keamanan",
                spokenReply = "Start jarak jauh untuk $name sedang dinonaktifkan di Setelan Keamanan.",
                category = VoiceOutcomeCategory.UNAVAILABLE
            )
        }
        val action = if (ctx.isCarMode) MotorAction.CAR_ENGINE_START else MotorAction.DIRECT_START
        val handbrakeNote = if (ctx.isCarMode && !ctx.carHandbrakeOn) {
            " Pastikan rem tangan sudah aktif."
        } else {
            ""
        }
        return VoiceCommandOutcome.ExecuteMotorAction(
            action = action,
            displayTitle = action.label,
            displaySubtitle = "Menghidupkan mesin $name",
            spokenReply = "Siap, menyalakan mesin $name.$handbrakeNote"
        )
    }

    private fun isIgnitionOnCommand(padded: String, words: Set<String>): Boolean =
        hasAnyPhrase(padded, "kontak on", "on kontak", "nyalakan kontak", "hidupkan kontak", "nyalain kontak", "buka kontak") ||
            (words.contains("kontak") && words.any { it in ON_KEYWORDS })

    private fun isUnlockOrNormalCommand(padded: String, words: Set<String>): Boolean =
        hasAnyPhrase(
            padded,
            "buka pintu",
            "buka kunci",
            "buka mobil",
            "buka motor",
            "buka kendaraan",
            "mode normal",
            "buka mode aman",
            "matikan mode aman",
            "nonaktifkan mode aman",
            "lepas kunci"
        ) || words.contains("unlock")

    private fun handleUnlockOrNormal(
        words: Set<String>,
        ctx: VoiceVehicleContext,
        name: String
    ): VoiceCommandOutcome.ExecuteMotorAction {
        return if (ctx.isCarMode) {
            val useDoorUnlock = words.any { it in setOf("pintu", "kunci", "unlock") }
            val action = if (useDoorUnlock) MotorAction.CAR_UNLOCK else MotorAction.CAR_MODE_NORMAL
            VoiceCommandOutcome.ExecuteMotorAction(
                action = action,
                displayTitle = action.label,
                displaySubtitle = if (useDoorUnlock) "Membuka kunci sentral $name" else "Beralih ke Mode Normal",
                spokenReply = if (useDoorUnlock) {
                    "Siap, pintu $name dibuka."
                } else {
                    "Siap, $name beralih ke Mode Normal."
                }
            )
        } else {
            val mentionedDoor = words.contains("pintu")
            VoiceCommandOutcome.ExecuteMotorAction(
                action = MotorAction.MODE_NORMAL,
                displayTitle = "Mode Normal",
                displaySubtitle = "Membuka kunci $name",
                spokenReply = if (mentionedDoor) {
                    "Motor tidak memiliki pintu, jadi saya buka kunci $name ke Mode Normal."
                } else {
                    "Siap, $name dibuka ke Mode Normal."
                }
            )
        }
    }

    private fun isLockOrSafeCommand(padded: String, words: Set<String>): Boolean =
        hasAnyPhrase(
            padded,
            "kunci pintu",
            "kunci mobil",
            "kunci motor",
            "kunci kendaraan",
            "mode aman",
            "amankan",
            "aktifkan keamanan"
        ) || words.any { it in setOf("lock", "kunci", "amankan") }

    private fun handleLockOrSafe(
        padded: String,
        ctx: VoiceVehicleContext,
        name: String
    ): VoiceCommandOutcome {
        if (!ctx.isCarMode && ctx.isEngineRunning) {
            return VoiceCommandOutcome.SpeakOnly(
                displayTitle = "Dibatasi demi Keselamatan",
                displaySubtitle = "Matikan mesin dulu sebelum Mode Aman",
                spokenReply = "Demi keselamatan, Mode Aman tidak bisa diaktifkan lewat suara saat mesin $name masih hidup. Silakan matikan mesin terlebih dahulu.",
                category = VoiceOutcomeCategory.SAFETY_BLOCKED
            )
        }
        return if (ctx.isCarMode) {
            val useSafeMode = padded.contains(" mode aman ")
            val action = if (useSafeMode) MotorAction.CAR_MODE_AMAN else MotorAction.CAR_LOCK
            VoiceCommandOutcome.ExecuteMotorAction(
                action = action,
                displayTitle = action.label,
                displaySubtitle = if (useSafeMode) "Mengaktifkan Mode Aman $name" else "Mengunci pintu sentral $name",
                spokenReply = if (useSafeMode) {
                    "Siap, $name diamankan dalam Mode Aman."
                } else {
                    "Siap, pintu $name dikunci."
                }
            )
        } else {
            VoiceCommandOutcome.ExecuteMotorAction(
                action = MotorAction.MODE_AMAN,
                displayTitle = "Mode Aman",
                displaySubtitle = "Mengunci & mengaktifkan alarm $name",
                spokenReply = "Siap, $name dikunci ke Mode Aman."
            )
        }
    }

    private fun resolveOnOffTarget(words: Set<String>, defaultWhenAmbiguous: Boolean): Boolean = when {
        words.any { it in OFF_KEYWORDS } -> false
        words.any { it in ON_KEYWORDS } -> true
        else -> defaultWhenAmbiguous
    }

    private fun buildConnectionBadge(ctx: VoiceVehicleContext): String =
        if (ctx.hasBle && ctx.isBleActive) "Wi-Fi & Bluetooth aktif" else "Wi-Fi aktif"

    private fun formatIndonesianDecimal(value: Float): String =
        String.format(Locale.US, "%.1f", value).replace('.', ',')

    private fun formatParkingAge(ageMinutes: Long?): String? {
        if (ageMinutes == null || ageMinutes < 0L) return null
        return when {
            ageMinutes < 1L -> "baru saja"
            ageMinutes < 60L -> "$ageMinutes menit yang lalu"
            ageMinutes < 24L * 60L -> {
                val hours = ageMinutes / 60L
                val remMins = ageMinutes % 60L
                if (remMins == 0L) "$hours jam yang lalu" else "$hours jam $remMins menit yang lalu"
            }
            else -> {
                val days = ageMinutes / (24L * 60L)
                "$days hari yang lalu"
            }
        }
    }
}
