package id.sarama.autora.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Satu ikon untuk satu fungsi di Setelan dan Jaringan. Fungsi yang sama di motor dan mobil memakai ikon yang sama;
 * fungsi yang berbeda tidak boleh berbagi ikon (dijaga oleh SettingsIconsTest).
 * Bentuk isi berasal dari Material Icons (Apache 2.0), kecuali pintu, remote berperisai, dan dua lampu rem.
 */
internal object SettingsIcons {
    // Tab
    /** Perangkat */
    val deviceTab: ImageVector by icon("deviceTab", fill = "M15 9H9v6h6V9zm-2 4h-2v-2h2v2zm8-2V9h-2V7c0-1.1-.9-2-2-2h-2V3h-2v2h-2V3H9v2H7c-1.1 0-2 .9-2 2v2H3v2h2v2H3v2h2v2c0 1.1.9 2 2 2h2v2h2v-2h2v2h2v-2h2c1.1 0 2-.9 2-2v-2h2v-2h-2v-2h2zm-4 6H7V7h10v10z")
    /** Keamanan */
    val securityTab: ImageVector get() = Icons.Filled.Shield
    /** Tampilan */
    val appearanceTab: ImageVector get() = Icons.Filled.Palette

    // Perangkat
    /** Keyless motor dan mobil */
    val keyless: ImageVector get() = Icons.Filled.Radar
    /** Jarak Keyless / Auto Buka */
    val openRange: ImageVector by icon("openRange", fill = "M21 6H3c-1.1 0-2 .9-2 2v8c0 1.1.9 2 2 2h18c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2zm0 10H3V8h2v4h2V8h2v4h2V8h2v4h2V8h2v4h2V8h2v8z")
    /** Mesin Mati Otomatis */
    val engineAutoOff: ImageVector by icon("engineAutoOff", fill = "M9 1h6v2H9zm4 7v2.17l6.98 6.98a8.963 8.963 0 0 0-.95-9.76l1.42-1.42c-.43-.51-.9-.99-1.41-1.41l-1.42 1.42a8.962 8.962 0 0 0-9.77-.96L10.83 8H13zM2.81 2.81 1.39 4.22l3.4 3.4a8.994 8.994 0 0 0 12.59 12.59l2.4 2.4 1.41-1.41L2.81 2.81z")
    /** Kunci Otomatis Rem */
    val brakeAutoLock: ImageVector by icon("brakeAutoLock", fill = "M20 3H10.2L4 9.8V21h7.5v-2H6v-7h12v1.2h2z M18 10H7.3l3.8-5H18z M19 17.2v-.7a2 2 0 0 0-4 0v.7a1 1 0 0 0-1 1V21a1 1 0 0 0 1 1h4a1 1 0 0 0 1-1v-2.8a1 1 0 0 0-1-1z M16 16.5a1 1 0 0 1 2 0v.7h-2z")
    /** ACC Tetap Hidup */
    val retainedAcc: ImageVector by icon("retainedAcc", fill = "M3.24 6.15C2.51 6.43 2 7.17 2 8v12a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V8c0-1.11-.89-2-2-2H8.3l8.26-3.34L15.88 1 3.24 6.15zM7 20c-1.66 0-3-1.34-3-3s1.34-3 3-3 3 1.34 3 3-1.34 3-3 3zm13-8h-2v-2h-2v2H4V8h16v4z")
    /** Pengingat Servis */
    val serviceReminder: ImageVector by icon("serviceReminder", fill = "M16.22 12c.68 0 1.22-.54 1.22-1.22 0-.67-.54-1.22-1.22-1.22S15 10.11 15 10.78c0 .68.55 1.22 1.22 1.22zm-9.66-1.22c0 .67.54 1.22 1.22 1.22S9 11.46 9 10.78c0-.67-.54-1.22-1.22-1.22s-1.22.55-1.22 1.22zM7.61 4 6.28 8h11.43l-1.33-4H7.61zm8.67-1s.54.01.92.54c.02.02.03.04.05.07.07.11.14.24.19.4.22.65 1.56 4.68 1.56 4.68v6.5c0 .45-.35.81-.78.81h-.44c-.43 0-.78-.36-.78-.81V14H7v1.19c0 .45-.35.81-.78.81h-.44c-.43 0-.78-.36-.78-.81v-6.5S6.34 4.67 6.55 4c.05-.16.12-.28.19-.4.03-.02.04-.04.06-.06.38-.53.92-.54.92-.54h8.56zM4 17.01h16V19h-7v3h-2v-3H4v-1.99z")
    /** Remote Fisik */
    val remoteSwitch: ImageVector get() = Icons.Filled.WifiTethering
    /** Remote Biasa */
    val basicRemote: ImageVector get() = Icons.Filled.SettingsRemote
    /** Remote Terenkripsi */
    val encryptedRemote: ImageVector by icon("encryptedRemote", fill = "M5 2h5a2 2 0 0 1 2 2v4.8L9.4 10v5.5c0 2.5 1 4.8 2.7 6.5H5a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2z M7.5 4.7a2 2 0 1 0 0 4 2 2 0 0 0 0-4z M16.5 9.4L11 11.8v3.7c0 3.1 2.3 5.9 5.5 6.7 3.2-.8 5.5-3.6 5.5-6.7v-3.7z M15.7 18.6l-2.3-2.3 1-1 1.3 1.3 2.9-2.9 1 1z")
    /** Opsi Teknisi & Diagnostik */
    val technician: ImageVector by icon("technician", fill = "m22 20.59-4.69-4.69A7.902 7.902 0 0 0 19 11c0-4.42-3.58-8-8-8-4.08 0-7.44 3.05-7.93 7h2.02C5.57 7.17 8.03 5 11 5c3.31 0 6 2.69 6 6s-2.69 6-6 6c-2.42 0-4.5-1.44-5.45-3.5H3.4C4.45 16.69 7.46 19 11 19c1.85 0 3.55-.63 4.9-1.69L20.59 22 22 20.59z M8.43 9.69 9.65 15h1.64l1.26-3.78.95 2.28h2V12h-1l-1.25-3h-1.54l-1.12 3.37L9.35 7H7.7l-1.25 4H1v1.5h6.55z")
    /** Setelan Starter & Pompa */
    val starterPump: ImageVector get() = Icons.Filled.Bolt
    /** Buka Kunci Saat Rem Tangan */
    val handbrakeUnlock: ImageVector by icon("handbrakeUnlock", stroke = "M12 5.8a6.2 6.2 0 1 0 0 12.4a6.2 6.2 0 1 0 0-12.4 M4.6 5a10 10 0 0 0 0 14 M19.4 5a10 10 0 0 1 0 14 M10.6 15V9h1.7a1.85 1.85 0 0 1 0 3.7h-1.7")
    /** Tegangan Starter */
    val starterVoltage: ImageVector get() = Icons.Filled.BatteryStd

    // Keamanan
    /** Kunci Aplikasi */
    val appLock: ImageVector by icon("appLock", fill = "M19 1H9c-1.1 0-2 .9-2 2v3h2V4h10v16H9v-2H7v3c0 1.1.9 2 2 2h10c1.1 0 2-.9 2-2V3c0-1.1-.9-2-2-2zm-8.2 10V9.5C10.8 8.1 9.4 7 8 7S5.2 8.1 5.2 9.5V11c-.6 0-1.2.6-1.2 1.2v3.5c0 .7.6 1.3 1.2 1.3h5.5c.7 0 1.3-.6 1.3-1.2v-3.5c0-.7-.6-1.3-1.2-1.3zm-1.3 0h-3V9.5c0-.8.7-1.3 1.5-1.3s1.5.5 1.5 1.3V11z")
    /** PIN aplikasi */
    val appPin: ImageVector by icon("appPin", fill = "M20 4H4c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zM7.64 15H6.49v-4.5l-.9.66-.58-.89L6.77 9h.87v6zm5.86 0H9.61v-1.02c1.07-1.07 1.77-1.77 2.13-2.15.4-.42.54-.69.54-1.06 0-.4-.31-.72-.81-.72-.52 0-.8.39-.9.72l-1.01-.42c.01-.02.18-.76 1-1.15.69-.33 1.48-.2 1.95.03.86.44.91 1.24.91 1.48 0 .64-.31 1.26-.92 1.86-.25.25-.72.71-1.4 1.39l.03.05h2.37V15zm5.25-.85c-.08.13-.56.85-1.76.85-.04 0-1.6.08-2.05-1.51l1.03-.41c.03.1.19.86 1.02.86.41 0 .89-.28.89-.77 0-.55-.48-.79-1.04-.79h-.5v-1h.46c.33 0 .88-.14.88-.72 0-.39-.31-.65-.75-.65-.5 0-.74.32-.85.64l-.99-.41C15.2 9.9 15.68 9 16.94 9c1.09 0 1.54.64 1.62.75.33.5.28 1.16.02 1.57-.15.22-.32.38-.52.48v.07c.28.11.51.28.68.52.37.52.33 1.27.01 1.76z")
    /** Keamanan Bawaan Ponsel */
    val phoneSecurity: ImageVector by icon("phoneSecurity", fill = "M17 1H7c-1.1 0-2 .9-2 2v18c0 1.1.9 2 2 2h10c1.1 0 2-.9 2-2V3c0-1.1-.9-2-2-2zm0 17H7V6h10v12zm-1-7.95-1.41-1.41-3.54 3.54-1.41-1.41-1.41 1.41L11.05 15 16 10.05z")
    /** Jeda Kunci Otomatis */
    val autoLockDelay: ImageVector by icon("autoLockDelay", fill = "m14.5 14.2 2.9 1.7-.8 1.3L13 15v-5h1.5v4.2zM22 14c0 4.41-3.59 8-8 8-2.02 0-3.86-.76-5.27-2H4c-1.15 0-2-.85-2-2V9c0-1.12.89-1.96 2-2v-.5C4 4.01 6.01 2 8.5 2c2.34 0 4.24 1.79 4.46 4.08.34-.05.69-.08 1.04-.08 4.41 0 8 3.59 8 8zM6 7h5v-.74A2.509 2.509 0 0 0 8.5 4 2.5 2.5 0 0 0 6 6.5V7zm14 7c0-3.31-2.69-6-6-6s-6 2.69-6 6 2.69 6 6 6 6-2.69 6-6z")
    /** Anti-Begal */
    val antiHijack: ImageVector by icon("antiHijack", fill = "M12 2 4 5v6.09c0 5.05 3.41 9.76 8 10.91 4.59-1.15 8-5.86 8-10.91V5l-8-3zm1 14h-2v-2h2v2zm0-4h-2V7h2v5z")
    /** Matikan Mesin Saat Dirampas */
    val engineCutoff: ImageVector get() = Icons.Filled.PowerSettingsNew
    /** PIN Darurat */
    val emergencyPin: ImageVector by icon("emergencyPin", fill = "M13.5 7h-3c-1.1 0-2 .9-2 2v6c0 1.1.9 2 2 2h3c1.1 0 2-.9 2-2V9c0-1.1-.9-2-2-2zm0 8h-3V9h3v6zM1 15h4v-2H3c-1.1 0-2-.9-2-2V9c0-1.1.9-2 2-2h4v2H3v2h2c1.1 0 2 .9 2 2v2c0 1.1-.9 2-2 2H1v-2zm16 0h4v-2h-2c-1.1 0-2-.9-2-2V9c0-1.1.9-2 2-2h4v2h-4v2h2c1.1 0 2 .9 2 2v2c0 1.1-.9 2-2 2h-4v-2z")
    /** Sensitivitas Sensor Getar */
    val vibrationLevel: ImageVector by icon("vibrationLevel", fill = "M7 18h2V6H7v12zm4 4h2V2h-2v20zm-8-8h2v-4H3v4zm12 4h2V6h-2v12zm4-8v4h2v-4h-2z")
    /** Start Jarak Jauh */
    val remoteStart: ImageVector by icon("remoteStart", fill = "M16.39 9H7.61c-.43 0-.81.28-.95.68l-1.66 5v6.81c0 .29.23.51.5.51h1c.28 0 .5-.22.5-.5V20h10v1.5c0 .28.22.5.5.5h1c.28 0 .5-.22.5-.5v-6.81l-1.66-5a1.01 1.01 0 0 0-.95-.69zm-8.61 9c-.68 0-1.22-.54-1.22-1.22s.54-1.22 1.22-1.22S9 16.11 9 16.78 8.46 18 7.78 18zm8.44 0c-.67 0-1.22-.54-1.22-1.22s.54-1.22 1.22-1.22 1.22.54 1.22 1.22S16.9 18 16.22 18zm-9.93-4 1.33-4h8.78l1.33 4H6.29zm4.54-11A3.01 3.01 0 0 0 8 1C6.34 1 5 2.34 5 4c0 1.65 1.34 3 3 3 1.3 0 2.41-.84 2.83-2H16v2h2V5h1V3h-8.17zM8 5c-.55 0-1-.45-1-1s.45-1 1-1 1 .45 1 1-.45 1-1 1z")
    /** Alarm Rem Parkir */
    val brakeAlarm: ImageVector by icon("brakeAlarm", stroke = "M12 5.8a6.2 6.2 0 1 0 0 12.4a6.2 6.2 0 1 0 0-12.4 M4.6 5a10 10 0 0 0 0 14 M19.4 5a10 10 0 0 1 0 14 M12 8.7v3.8 M12 15.2v.1")
    /** Hidupkan via Sidik Jari */
    val fingerprintStart: ImageVector get() = Icons.Filled.Fingerprint
    /** Mode Peminjaman */
    val lending: ImageVector by icon("lending", fill = "M16.48 10.41c-.39.39-1.04.39-1.43 0l-4.47-4.46-7.05 7.04-.66-.63a3 3 0 0 1 0-4.24l4.24-4.24a3 3 0 0 1 4.24 0L16.48 9c.39.39.39 1.02 0 1.41zm.7-2.12c.78.78.78 2.05 0 2.83-1.27 1.27-2.61.22-2.83 0l-3.76-3.76-5.57 5.57a.996.996 0 0 0 0 1.41c.39.39 1.02.39 1.42 0l4.62-4.62.71.71-4.62 4.62a.996.996 0 0 0 0 1.41c.39.39 1.02.39 1.42 0l4.62-4.62.71.71-4.62 4.62a.996.996 0 1 0 1.41 1.41l4.62-4.62.71.71-4.62 4.62a.996.996 0 1 0 1.41 1.41l8.32-8.34a3 3 0 0 0 0-4.24l-4.24-4.24a3.001 3.001 0 0 0-4.18-.06l4.47 4.47z")
    /** PIN Tamu */
    val guestPin: ImageVector by icon("guestPin", fill = "M15 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm-9-2V7H4v3H1v2h3v3h2v-3h3v-2H6zm9 4c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z")
    /** Catatan Kejadian */
    val eventLog: ImageVector by icon("eventLog", fill = "M13 3a9 9 0 0 0-9 9H1l3.89 3.89.07.14L9 12H6c0-3.87 3.13-7 7-7s7 3.13 7 7-3.13 7-7 7c-1.93 0-3.68-.79-4.94-2.06l-1.42 1.42A8.954 8.954 0 0 0 13 21a9 9 0 0 0 0-18zm-1 5v5l4.28 2.54.72-1.21-3.5-2.08V8H12z")

    // Tampilan
    /** Latar Belakang Aplikasi */
    val wallpaper: ImageVector get() = Icons.Filled.Wallpaper
    /** Gaya Kokpit */
    val cockpitStyle: ImageVector by icon(
        "cockpitStyle",
        fill = "M20.38 8.57l-1.23 1.85a8 8 0 0 1-.22 7.58H5.07A8 8 0 0 1 15.58 6.85l1.85-1.23A10 10 0 0 0 3.35 19a2 2 0 0 0 1.72 1h13.85a2 2 0 0 0 1.74-1 10 10 0 0 0-.27-10.44zm-9.79 6.84a2 2 0 0 0 2.83 0l5.66-8.49-8.49 5.66a2 2 0 0 0 0 2.83z"
    )
    /** Tema, saat gelap */
    val darkTheme: ImageVector get() = Icons.Filled.DarkMode
    /** Tema, saat terang */
    val lightTheme: ImageVector get() = Icons.Filled.BrightnessHigh
    /** Layar Tetap Menyala */
    val keepScreenOn: ImageVector by icon("keepScreenOn", fill = "M9 21c0 .5.4 1 1 1h4c.6 0 1-.5 1-1v-1H9v1zm3-19C8.1 2 5 5.1 5 9c0 2.4 1.2 4.5 3 5.7V17c0 .5.4 1 1 1h6c.6 0 1-.5 1-1v-2.3c1.8-1.3 3-3.4 3-5.7 0-3.9-3.1-7-7-7z")
    /** Posisi Menu */
    val menuPosition: ImageVector by icon("menuPosition", fill = "M16 20H2V4h14v16zm2-12h4V4h-4v4zm0 12h4v-4h-4v4zm0-6h4v-4h-4v4z")
    /** Getaran Sentuhan */
    val touchHaptic: ImageVector get() = Icons.Filled.TouchApp
    /** Tombol Pintas Panel Notifikasi */
    val quickTile: ImageVector get() = Icons.Filled.DashboardCustomize

    // Jaringan
    /** Sambungan Otomatis */
    val autoConnect: ImageVector get() = Icons.Filled.Sync

    /** Dipakai uji untuk memastikan tidak ada dua fungsi dengan ikon yang sama. */
    val byFunction: Map<String, ImageVector>
        get() = mapOf(
            "Perangkat" to deviceTab,
            "Keamanan" to securityTab,
            "Tampilan" to appearanceTab,
            "Keyless motor dan mobil" to keyless,
            "Jarak Keyless / Auto Buka" to openRange,
            "Mesin Mati Otomatis" to engineAutoOff,
            "Kunci Otomatis Rem" to brakeAutoLock,
            "ACC Tetap Hidup" to retainedAcc,
            "Pengingat Servis" to serviceReminder,
            "Remote Fisik" to remoteSwitch,
            "Remote Biasa" to basicRemote,
            "Remote Terenkripsi" to encryptedRemote,
            "Opsi Teknisi & Diagnostik" to technician,
            "Setelan Starter & Pompa" to starterPump,
            "Buka Kunci Saat Rem Tangan" to handbrakeUnlock,
            "Tegangan Starter" to starterVoltage,
            "Kunci Aplikasi" to appLock,
            "PIN aplikasi" to appPin,
            "Keamanan Bawaan Ponsel" to phoneSecurity,
            "Jeda Kunci Otomatis" to autoLockDelay,
            "Anti-Begal" to antiHijack,
            "Matikan Mesin Saat Dirampas" to engineCutoff,
            "PIN Darurat" to emergencyPin,
            "Sensitivitas Sensor Getar" to vibrationLevel,
            "Start Jarak Jauh" to remoteStart,
            "Alarm Rem Parkir" to brakeAlarm,
            "Hidupkan via Sidik Jari" to fingerprintStart,
            "Mode Peminjaman" to lending,
            "PIN Tamu" to guestPin,
            "Catatan Kejadian" to eventLog,
            "Latar Belakang Aplikasi" to wallpaper,
            "Gaya Kokpit" to cockpitStyle,
            "Tema, saat gelap" to darkTheme,
            "Tema, saat terang" to lightTheme,
            "Layar Tetap Menyala" to keepScreenOn,
            "Posisi Menu" to menuPosition,
            "Getaran Sentuhan" to touchHaptic,
            "Tombol Pintas Panel Notifikasi" to quickTile,
            "Sambungan Otomatis" to autoConnect
        )
}

private fun icon(name: String, fill: String? = null, stroke: String? = null): Lazy<ImageVector> = lazy {
    val black = SolidColor(Color.Black)
    ImageVector.Builder(
        name = "SettingsIcons.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        fill?.let { addPath(pathData = addPathNodes(it), fill = black, pathFillType = PathFillType.EvenOdd) }
        stroke?.let {
            addPath(
                pathData = addPathNodes(it),
                stroke = black,
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }.build()
}
