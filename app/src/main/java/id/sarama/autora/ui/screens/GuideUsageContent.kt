package id.sarama.autora.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.ui.graphics.vector.ImageVector

internal data class GuideTopic(
    val title: String,
    val detail: String
)

internal data class GuideCategory(
    val id: String,
    val number: String,
    val title: String,
    val summary: String,
    val icon: ImageVector,
    val topics: List<GuideTopic>,
    val showWifiAction: Boolean = false
)

internal val motorGuideCategories = listOf(
    GuideCategory(
        id = "koneksi",
        number = "01",
        title = "Koneksi & Pemasangan",
        summary = "Pasang perangkat baru, sambung otomatis, ganti HP & garasi",
        icon = Icons.Filled.WifiTethering,
        showWifiAction = true,
        topics = listOf(
            GuideTopic(
                title = "Pasang Perangkat Baru",
                detail = "Hubungkan Wi-Fi HP ke \"Autora_Setup_XXXX\" atau \"Bikora_Setup_XXXX\" (sandi di stiker). Buka Pengaturan Wi-Fi, ketuk Cek Perangkat, lalu simpan Nama & Sandi Hotspot HP."
            ),
            GuideTopic(
                title = "Sambung Otomatis",
                detail = "Cukup aktifkan Hotspot HP atau Bluetooth di dekat motor. Aplikasi akan tersambung otomatis dalam 3–5 detik."
            ),
            GuideTopic(
                title = "Ganti HP atau Hotspot",
                detail = "Saat terhubung (Mode Normal & kontak mati), buka Jaringan → Atur Ulang Koneksi. Jika tanpa HP lama, tekan Tombol 4 Remote 3× cepat lalu tahan ±2,5 detik."
            ),
            GuideTopic(
                title = "Garasi Multi-Kendaraan",
                detail = "Ketuk nama motor di pojok kiri atas untuk menambah kendaraan, berpindah profil, atau mengganti foto motor."
            )
        )
    ),
    GuideCategory(
        id = "kontrol",
        number = "02",
        title = "Kontrol Kokpit & Tampilan",
        summary = "Tombol tengah 1-tombol, mode harian, Mode Stang, parkir & 6 tema",
        icon = Icons.Filled.PowerSettingsNew,
        topics = listOf(
            GuideTopic(
                title = "Tombol Tengah 1-Tombol",
                detail = "1× klik untuk KONTAK ON → tekan & tahan untuk STARTER hingga mesin hidup lalu lepas → 1× klik lagi untuk KONTAK OFF."
            ),
            GuideTopic(
                title = "Mode Aman & Mode Normal",
                detail = "Mode Aman mengunci starter dan menyalakan alarm. Mode Normal membuka akses kendaraan agar siap dipakai."
            ),
            GuideTopic(
                title = "Auto-Start & Panaskan Mesin",
                detail = "Auto-Start menyalakan motor otomatis saat HP mendekat dan mematikan saat menjauh. Panaskan menyalakan mesin otomatis sesuai durasi timer."
            ),
            GuideTopic(
                title = "Mode Senyap & Cari Motor",
                detail = "Mode Senyap mematikan bunyi sirene/beep, namun lampu sein/hazard tetap berkedip sebagai isyarat. Cari Motor memicu sinyal lokasi di parkiran."
            ),
            GuideTopic(
                title = "Mode Bengkel",
                detail = "Aktifkan saat servis atau cuci motor agar kendaraan bisa dinyalakan dengan kunci fisik tanpa meninggalkan HP atau remote."
            ),
            GuideTopic(
                title = "Mode Stang, Melayang & Notifikasi",
                detail = "Aktifkan Mode Stang (tombol besar + pengaman tahan 1 detik) dan Tombol Melayang dari ikon header atas, atau tambahkan pintasan di Panel Notifikasi HP."
            ),
            GuideTopic(
                title = "Lokasi Parkir & 6 Tema Kokpit",
                detail = "Simpan titik parkir dan buka navigasi Google Maps dari dock bawah. Ketuk ikon palet untuk ganti 6 tema, atau atur latar galeri di Setelan."
            )
        )
    ),
    GuideCategory(
        id = "keamanan",
        number = "03",
        title = "Keamanan & Remote Fisik",
        summary = "Remote 4 tombol, Sensor Getar, Anti-Begal, Kunci Aplikasi & darurat",
        icon = Icons.Filled.Shield,
        topics = listOf(
            GuideTopic(
                title = "Remote Fisik 4 Tombol",
                detail = "T1: Mode Aman (2× cepat saat hidup = Anti-Begal, tahan 2–3 dtk = Hemat Daya) • T2: Mode Normal (tahan = Bangunkan HP) • T3: Cari Motor • T4: Hidup/Mati Mesin (tahan)."
            ),
            GuideTopic(
                title = "Daftarkan Remote Fisik",
                detail = "Tambah atau atur ulang 4 tombol remote tanpa kabel lewat Setelan → Daftarkan 4 Tombol Remote."
            ),
            GuideTopic(
                title = "Sensor Getar & Kunci Otomatis",
                detail = "Atur sensitivitas getar di Setelan. Jika Mode Normal tidak dinyalakan selama 45 detik, sistem mengunci kembali ke Mode Aman."
            ),
            GuideTopic(
                title = "Anti-Begal & Peringatan Anti-Lupa",
                detail = "Anti-Begal mengamankan motor dari kunci paksa/perampasan. Peringatan Anti-Lupa memberi notifikasi saat menjauh namun kontak masih ON."
            ),
            GuideTopic(
                title = "Kunci Aplikasi & Sidik Jari",
                detail = "Aktifkan PIN 4 digit, Pola 3×3, atau Sidik Jari di Setelan untuk mengunci aplikasi serta memverifikasi perintah starter."
            ),
            GuideTopic(
                title = "Starter Fisik 3× Klik (Darurat)",
                detail = "Saat HP pemilik dekat di Mode Aman, tekan tombol starter stang 3× cepat untuk Kontak ON, lalu tekan 1× lagi untuk starter. Tekan 3× cepat lagi untuk mematikan."
            )
        )
    ),
    GuideCategory(
        id = "perawatan",
        number = "04",
        title = "Hemat Daya & Perawatan",
        summary = "Mode Hemat Daya, setelan starter/pompa, pantauan aki & update OTA",
        icon = Icons.Filled.BatterySaver,
        topics = listOf(
            GuideTopic(
                title = "Aktifkan Mode Hemat Daya",
                detail = "Ketuk Hemat Daya di kokpit, tahan Tombol 1 Remote 2–3 detik (kontak mati), atau otomatis setelah 12 jam parkir. Wajib minimal 1 remote terdaftar."
            ),
            GuideTopic(
                title = "Bangunkan dari Hemat Daya",
                detail = "Tahan Tombol 2 Remote Fisik selama 2–3 detik hingga terdengar 2× bunyi pendek agar koneksi HP aktif kembali."
            ),
            GuideTopic(
                title = "Setelan Starter & Pompa",
                detail = "Sesuaikan durasi putar starter dan jeda pompa bensin sesuai karakter motor di Setelan → Setelan Starter & Pompa."
            ),
            GuideTopic(
                title = "Pantauan Aki & Suhu Modul",
                detail = "Tegangan aki dan suhu modul tampil langsung di kokpit, lengkap dengan peringatan otomatis jika aki lemah atau suhu tinggi."
            ),
            GuideTopic(
                title = "Kode Perangkat & Pembaruan (OTA)",
                detail = "Kode Perangkat tersimpan aman dan terkunci otomatis. Periksa pembaruan firmware & aplikasi secara nirkabel di tab Tentang → Periksa Pembaruan."
            )
        )
    )
)

internal val carGuideCategories = listOf(
    GuideCategory(
        id = "koneksi",
        number = "01",
        title = "Koneksi & Pemasangan",
        summary = "Pasang perangkat mobil, koneksi ganda, ganti HP & garasi",
        icon = Icons.Filled.WifiTethering,
        showWifiAction = true,
        topics = listOf(
            GuideTopic(
                title = "Pasang Perangkat Baru",
                detail = "Hubungkan Wi-Fi HP ke \"Car_Setup_XXXX\" (sandi di stiker). Buka Pengaturan Wi-Fi, ketuk Cek Perangkat, lalu simpan Nama & Sandi Hotspot HP."
            ),
            GuideTopic(
                title = "Sambung Otomatis",
                detail = "Aktifkan Hotspot HP atau Bluetooth di dekat mobil untuk koneksi ganda yang cepat dan stabil."
            ),
            GuideTopic(
                title = "Ganti HP atau Hotspot",
                detail = "Saat terhubung (Mode Normal & mesin mati), buka Jaringan → Atur Ulang Koneksi agar \"Car_Setup_XXXX\" aktif kembali."
            ),
            GuideTopic(
                title = "Garasi Multi-Kendaraan",
                detail = "Ketuk nama mobil di pojok kiri atas untuk menambah kendaraan, berpindah profil, atau mengganti foto mobil."
            )
        )
    ),
    GuideCategory(
        id = "kontrol",
        number = "02",
        title = "Kontrol Kabin & Tampilan",
        summary = "ACC/Kontak/Starter, Kunci Sentral, Menu Lainnya, parkir & 6 tema",
        icon = Icons.Filled.PowerSettingsNew,
        topics = listOf(
            GuideTopic(
                title = "ACC, Kontak ON & Starter",
                detail = "Nyalakan ACC atau Kontak ON terpisah, lalu tekan & tahan tombol Starter hingga mesin hidup (wajib rem tangan aktif & semua pintu tertutup)."
            ),
            GuideTopic(
                title = "Kunci Sentral & Mode Aman",
                detail = "Kunci/buka pintu otomatis sekaligus mengaktifkan perlindungan alarm dan True Immobilizer."
            ),
            GuideTopic(
                title = "Menu Lainnya",
                detail = "Akses Mode Senyap, Alarm Rem, Remote Fisik, dan Mode Bengkel dari popup Lainnya agar layar kabin tetap lega."
            ),
            GuideTopic(
                title = "Lokasi Parkir & 6 Tema Kabin",
                detail = "Simpan titik parkir mobil terpisah dari motor dengan navigasi Google Maps. Ganti 6 tema kabin lewat ikon palet atau latar galeri di Setelan."
            )
        )
    ),
    GuideCategory(
        id = "keamanan",
        number = "03",
        title = "Keamanan & Darurat",
        summary = "True Immobilizer, Anti-Begal, Sensor Pintu/Rem, PIN Darurat & Kunci Aplikasi",
        icon = Icons.Filled.Shield,
        topics = listOf(
            GuideTopic(
                title = "True Immobilizer & Anti-Begal",
                detail = "Memutus jalur bahan bakar/ECU saat Mode Aman atau sabotase daya, serta proteksi bertahap saat tombol Anti-Begal diaktifkan."
            ),
            GuideTopic(
                title = "Sensor Pintu, Rem & Getar",
                detail = "Alarm otomatis berbunyi jika pintu dibuka paksa, rem diinjak, atau bodi bergetar saat Mode Aman aktif."
            ),
            GuideTopic(
                title = "PIN Darurat Push Start",
                detail = "Jika HP habis baterai di Mode Aman: injak rem + tahan tombol Push Start 3 detik (1× bunyi panjang), lepas rem, lalu ketuk 4 digit PIN (angka 1–5)."
            ),
            GuideTopic(
                title = "Kunci Aplikasi & Anti-Lupa",
                detail = "Aktifkan PIN, Pola, atau Sidik Jari di Setelan untuk mengunci aplikasi serta peringatan otomatis saat menjauh dan kontak masih ON."
            )
        )
    ),
    GuideCategory(
        id = "perawatan",
        number = "04",
        title = "Hemat Daya & Perawatan",
        summary = "Hemat aki 12V, proteksi starter/alternator, pantauan aki & update OTA",
        icon = Icons.Filled.BatterySaver,
        topics = listOf(
            GuideTopic(
                title = "Mode Hemat Daya",
                detail = "Menjaga konsumsi arus aki 12V tetap minimal saat mobil diparkir dalam waktu lama."
            ),
            GuideTopic(
                title = "Proteksi Alternator & Starter",
                detail = "Memutus starter otomatis begitu mesin menyala dan memberi jeda pendinginan untuk menjaga dinamo starter."
            ),
            GuideTopic(
                title = "Pantauan Aki & Suhu Modul",
                detail = "Cek tegangan aki, drop tegangan saat crank, dan suhu modul langsung dari kokpit beserta peringatan otomatis."
            ),
            GuideTopic(
                title = "Kode Perangkat & Pembaruan (OTA)",
                detail = "Kode Perangkat terkunci otomatis setelah terhubung. Periksa pembaruan firmware & aplikasi di tab Tentang → Periksa Pembaruan."
            )
        )
    )
)
