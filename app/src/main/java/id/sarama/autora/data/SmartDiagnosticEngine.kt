package id.sarama.autora.data

import id.sarama.autora.network.ModuleTelemetryParser
import java.util.Locale

/** Tingkat keparahan item pada Diagnosis Pintar otomatis. */
enum class DiagnosticSeverity { OK, INFO, WARNING, CRITICAL }

/** Tindakan langsung satu ketukan yang ditawarkan Diagnosis Pintar. */
enum class DiagnosticAction {
    OPEN_BATTERY_EXEMPTION,
    OPEN_SCAN_NETWORK,
    MARK_OIL_CHANGED,
    MARK_STNK_PAID
}

data class DiagnosticItem(
    val title: String,
    val detail: String,
    val severity: DiagnosticSeverity,
    val actionLabel: String? = null,
    val action: DiagnosticAction? = null
)

data class DiagnosticInput(
    val isCar: Boolean,
    val isLive: Boolean,
    val hasBatteryAdc: Boolean,
    val batteryVolts: Float?,
    val crankHistory: List<Float>,
    val chargingWeak: Boolean,
    val overcharge: Boolean,
    val parasiticDrainVolts: Float?,
    val starterCooldownSeconds: Int,
    val carHandbrakeOn: Boolean,
    val carRemoteStartAllowed: Boolean,
    val autoStartEnabled: Boolean,
    val isBatteryExempt: Boolean,
    val moduleTempHigh: Boolean,
    val moduleResetReason: String?,
    val rollingRemoteBatteryLow: Boolean = false,
    val oilDaysRemaining: Int? = null,
    val oilNextDueLabel: String? = null,
    val stnkDaysRemaining: Int? = null,
    val stnkDueLabel: String? = null
)

/** Penjelas masalah otomatis berbasis telemetri lokal (100% offline, murni tanpa dependensi Android). */
object SmartDiagnosticEngine {
    fun diagnose(input: DiagnosticInput): List<DiagnosticItem> {
        val items = mutableListOf<DiagnosticItem>()
        val chargingPart = if (input.isCar) "alternator dan sabuk kipas" else "kiprok dan spul pengisian"

        if (input.hasBatteryAdc && input.overcharge) {
            items += DiagnosticItem(
                title = "Tegangan Pengisian Berlebih",
                detail = "Tegangan aki terlalu tinggi saat mesin hidup. Segera periksa $chargingPart agar aki dan kelistrikan aman.",
                severity = DiagnosticSeverity.CRITICAL
            )
        }
        if (input.hasBatteryAdc && input.chargingWeak) {
            items += DiagnosticItem(
                title = "Pengisian Aki Lemah",
                detail = "Tegangan aki tidak naik saat mesin hidup. Periksa $chargingPart sebelum aki habis di jalan.",
                severity = DiagnosticSeverity.CRITICAL
            )
        }
        if (input.hasBatteryAdc &&
            input.parasiticDrainVolts != null &&
            input.parasiticDrainVolts >= ModuleHealth.PARASITIC_WARN_DROP_V
        ) {
            val dropStr = String.format(Locale.US, "%.2f V", input.parasiticDrainVolts)
            items += DiagnosticItem(
                title = "Tegangan Aki Turun Saat Parkir",
                detail = "Tegangan aki turun $dropStr selama kendaraan diparkir. Periksa kondisi aki atau kemungkinan kebocoran arus.",
                severity = DiagnosticSeverity.WARNING
            )
        }
        if (input.hasBatteryAdc && ModuleHealth.isBatteryWeak(input.crankHistory)) {
            items += DiagnosticItem(
                title = "Aki Melemah Saat Starter",
                detail = "Rata-rata 3 starter terakhir turun di bawah 9,6 V. Pertimbangkan mengisi atau mengganti aki.",
                severity = DiagnosticSeverity.WARNING
            )
        }
        if (input.rollingRemoteBatteryLow) {
            items += DiagnosticItem(
                title = "Baterai Remote Terenkripsi Lemah",
                detail = "Segera ganti baterai remote terenkripsi agar tombol tetap responsif.",
                severity = DiagnosticSeverity.WARNING
            )
        }
        if (input.moduleTempHigh) {
            items += DiagnosticItem(
                title = "Suhu Perangkat Tinggi",
                detail = "Pastikan posisi perangkat jauh dari sumber panas mesin atau knalpot. Mesin tetap berjalan normal.",
                severity = DiagnosticSeverity.WARNING
            )
        }
        if (ModuleTelemetryParser.isWarningResetReason(input.moduleResetReason)) {
            val reasonLabel = ModuleTelemetryParser.formatResetReason(input.moduleResetReason)
                ?: input.moduleResetReason.orEmpty()
            items += DiagnosticItem(
                title = "Perangkat Sempat Restart Tidak Normal",
                detail = "Penyebab terakhir: $reasonLabel. Periksa kekencangan kabel aki dan jalur massa.",
                severity = DiagnosticSeverity.WARNING
            )
        }
        if (input.autoStartEnabled && !input.isBatteryExempt) {
            items += DiagnosticItem(
                title = "Penghemat Baterai Ponsel Aktif",
                detail = "Auto Buka / Kunci bisa terlambat saat layar ponsel mati. Izinkan Autora tanpa pembatasan baterai.",
                severity = DiagnosticSeverity.WARNING,
                actionLabel = "Matikan Pembatasan",
                action = DiagnosticAction.OPEN_BATTERY_EXEMPTION
            )
        }
        val oilDays = input.oilDaysRemaining
        if (oilDays != null && oilDays <= VehicleMaintenancePolicy.OIL_WARN_DAYS) {
            val dueSuffix = input.oilNextDueLabel?.let { " ($it)" }.orEmpty()
            val title = when {
                oilDays < 0 -> "Waktunya Ganti Oli (Lewat ${-oilDays} hari)"
                oilDays == 0 -> "Waktunya Ganti Oli Hari Ini"
                else -> "Pengingat Ganti Oli (H-$oilDays)"
            }
            items += DiagnosticItem(
                title = title,
                detail = "Jadwal ganti oli berkala jatuh tempo$dueSuffix. Ketuk tombol di bawah setelah servis selesai.",
                severity = DiagnosticSeverity.WARNING,
                actionLabel = "Tandai Sudah Ganti Oli",
                action = DiagnosticAction.MARK_OIL_CHANGED
            )
        }
        val stnkDays = input.stnkDaysRemaining
        if (stnkDays != null && stnkDays <= VehicleMaintenancePolicy.STNK_WARN_DAYS) {
            val dueSuffix = input.stnkDueLabel?.let { " ($it)" }.orEmpty()
            val title = when {
                stnkDays < 0 -> "Pajak STNK Lewat ${-stnkDays} Hari"
                stnkDays == 0 -> "Pajak STNK Jatuh Tempo Hari Ini"
                else -> "Pengingat Pajak STNK (H-$stnkDays)"
            }
            items += DiagnosticItem(
                title = title,
                detail = "Batas pembayaran pajak STNK$dueSuffix. Ketuk setelah lunas untuk menjadwalkan tahun berikutnya.",
                severity = DiagnosticSeverity.WARNING,
                actionLabel = "Tandai Pajak Lunas",
                action = DiagnosticAction.MARK_STNK_PAID
            )
        }
        if (input.starterCooldownSeconds > 0) {
            items += DiagnosticItem(
                title = "Pendinginan Dinamo Starter (${input.starterCooldownSeconds} dtk)",
                detail = "Tunggu hitungan selesai sebelum mencoba starter lagi agar dinamo awet.",
                severity = DiagnosticSeverity.INFO
            )
        }
        if (input.isCar && input.isLive && input.carRemoteStartAllowed && !input.carHandbrakeOn) {
            items += DiagnosticItem(
                title = "Rem Tangan Belum Aktif",
                detail = "Start Jarak Jauh dan Panaskan mewajibkan rem tangan ditarik demi keselamatan.",
                severity = DiagnosticSeverity.INFO
            )
        }
        if (!input.isLive) {
            items += DiagnosticItem(
                title = "Kendaraan Belum Terhubung",
                detail = "Aktifkan Hotspot ponsel atau Bluetooth di dekat kendaraan agar aplikasi terhubung otomatis.",
                severity = DiagnosticSeverity.INFO,
                actionLabel = "Cari Perangkat",
                action = DiagnosticAction.OPEN_SCAN_NETWORK
            )
        }
        if (items.isEmpty()) {
            items += DiagnosticItem(
                title = "Semua Sistem Normal",
                detail = "Koneksi, keamanan, dan perangkat siap digunakan.",
                severity = DiagnosticSeverity.OK
            )
        }
        return items
    }

    /** Item yang layak tampil proaktif sebagai lencana halus di Kokpit (hanya WARNING & CRITICAL). */
    fun proactiveCockpitAlerts(items: List<DiagnosticItem>): List<DiagnosticItem> =
        items.filter { it.severity == DiagnosticSeverity.CRITICAL || it.severity == DiagnosticSeverity.WARNING }
}
