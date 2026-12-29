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
                detail = "Hubungkan Wi-Fi HP ke \"Autora_Setup_XXXX\" (unit lama: \"Bikora_Setup_XXXX\", sandi di stiker). Buka Pasangkan Perangkat di tab Jaringan, ketuk Cek Perangkat, lalu simpan Nama & Sandi Hotspot HP."
            ),
            GuideTopic(
                title = "Sambung Otomatis",
                detail = "Cukup aktifkan Hotspot HP atau Bluetooth (\"Autora_XXXX\") di dekat motor. Aplikasi terhubung otomatis dalam 3–5 detik lewat jalur tercepat (Wi-Fi atau Bluetooth)."
            ),
            GuideTopic(
                title = "Ganti HP atau Hotspot",
                detail = "Saat terhubung (Mode Normal & kontak mati), buka Jaringan → Atur Ulang Koneksi. Jika tanpa HP lama, tekan Tombol 4 Remote 3× cepat lalu tahan ±2,5 detik."
            ),
            GuideTopic(
                title = "Garasi Multi-Kendaraan",
                detail = "Ketuk nama motor di pojok kiri atas untuk menambah kendaraan, berpindah profil, mengganti foto, atau mengisi Kode Perangkat."
            )
        )
    ),
    GuideCategory(
        id = "kontrol",
        number = "02",
        title = "Kontrol Kokpit & Tampilan",
        summary = "Tombol tengah 1-tombol, mode harian, Mode Stang & 6 tema",
        icon = Icons.Filled.PowerSettingsNew,
        topics = listOf(
            GuideTopic(
                title = "Tombol Tengah 1-Tombol",
                detail = "1× klik untuk KONTAK ON → tekan & tahan untuk STARTER hingga mesin hidup lalu lepas → 1× klik lagi untuk KONTAK OFF. Kontak yang dibiarkan menyala tanpa mesin hidup otomatis mati setelah 2 menit."
            ),
            GuideTopic(
                title = "Mode Aman & Mode Normal",
                detail = "Mode Aman mengunci starter dan menyalakan alarm. Mode Normal membuka akses kendaraan agar siap dipakai."
            ),
            GuideTopic(
                title = "Auto-Start & Panaskan",
                detail = "Di Setelan pilih keyless: Nonaktif, Buka, atau Buka dan nyalakan. Saat Mode Normal dengan Auto-Start aktif, mendekat otomatis menyalakan mesin, sedangkan menjauh saat mesin hidup memberi peringatan bunyi 5 detik lalu mematikan mesin & mengunci otomatis (tidak berlaku bila dinyalakan kunci fisik, remote tanpa HP, Mode Bengkel, atau timer Panaskan). Saat motor dikunci manual di Mode Aman, mendekat hanya membuka kunci tanpa menyalakan mesin, lalu mengunci lagi bila tidak dipakai atau Anda pergi. Jangan dipakai di garasi tertutup. Panaskan menjalankan mesin sesuai durasi timer."
            ),
            GuideTopic(
                title = "Mode Senyap & Cari Motor",
                detail = "Mode Senyap hanya mematikan bunyi bip konfirmasi agar tidak mengganggu lingkungan parkir. Kedip lampu sein dan sirene alarm darurat tetap menyala otomatis. Cari Motor memicu isyarat lokasi di parkiran."
            ),
            GuideTopic(
                title = "Mode Bengkel",
                detail = "Aktifkan saat servis atau cuci motor agar kendaraan bisa dinyalakan dengan kunci fisik tanpa meninggalkan HP atau remote (mati otomatis setelah 4 jam kontak OFF)."
            ),
            GuideTopic(
                title = "Mode Stang, Melayang & Widget",
                detail = "Aktifkan Mode Stang (tombol besar + pengaman tahan 1 detik) dan Tombol Melayang dari ikon header atas, atau gunakan Widget Layar Utama & pintasan Panel Notifikasi HP."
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
        summary = "Remote 4 tombol, Anti-Replay, Sensor Getar, Anti-Begal & darurat",
        icon = Icons.Filled.Shield,
        topics = listOf(
            GuideTopic(
                title = "Remote Fisik 4 Tombol",
                detail = "T1: Mode Aman saat mesin mati (2× cepat saat mesin hidup = sirene 10 detik, mesin tidak diputus; tahan 2–3 detik saat kontak mati = Hemat Daya) • T2: Mode Normal (tahan = Bangunkan koneksi HP) • T3: Cari Motor • T4 (tahan 2–3 detik): Hidupkan & Matikan Mesin. Jangan ditahan saat motor melaju. Remote rolling code menggantikan HP. Remote biasa juga bisa, tetapi sinyalnya bisa disalin orang lain, jadi setelah PIN Darurat dibuat ia hanya membuka motor saat HP Anda dekat (bisa diubah)."
            ),
            GuideTopic(
                title = "Daftarkan Remote",
                detail = "Buka Setelan → Perangkat → Remote. Ada kartu berisi 16 karakter? Ketuk Remote Rolling Code. Tidak ada (misalnya Sonoff)? Ketuk Remote Biasa. Lalu ketuk Utama atau Cadangan. Aplikasi memandu 4 tombolnya satu per satu. Tiap jenis bisa 2 remote, dan masing-masing bisa dihapus sendiri."
            ),
            GuideTopic(
                title = "Remote Tanpa HP atau Wajib dengan HP (Anti-Replay)",
                detail = "Diatur per jenis lewat Boleh tanpa HP di Setelan → Perangkat → Remote. Wajib dengan HP artinya tombol Buka dan Mesin hanya bekerja saat HP Anda dekat. Bila HP mati, tahan tombol starter 4 detik lalu ketuk 4 angka PIN Darurat; setelah itu remote bekerja sampai motor terkunci lagi. Rolling code juga punya pilihan Tanpa HP sementara (6 jam, 1 hari, atau 3 hari)."
            ),
            GuideTopic(
                title = "Sensor Getar & Kunci Otomatis",
                detail = "Nyalakan atau matikan Sensor Getar di Kokpit → Keamanan & Sistem (mematikannya perlu verifikasi pemilik), dan atur sensitivitasnya di Setelan. Jika kontak tidak dinyalakan selama 45 detik setelah Mode Normal, sistem otomatis mengunci kembali ke Mode Aman."
            ),
            GuideTopic(
                title = "Anti-Begal & Peringatan Anti-Lupa",
                detail = "Jika HP Anda hilang dari jangkauan saat mesin hidup, sirene menyala dan motor terkunci begitu kontak dimatikan. Mesin juga bisa dimatikan otomatis di jalan bila Anda menyalakannya di Setelan → Anti-Begal. Bila sirene berbunyi saat Anda sendiri yang berkendara, segera menepi, lalu hubungkan HP atau masukkan PIN Darurat. Sebelum motor dibawa orang lain, nyalakan Mode Peminjaman. Peringatan Anti-Lupa memberi notifikasi saat menjauh namun kontak masih ON."
            ),
            GuideTopic(
                title = "Kunci Aplikasi & Keamanan HP",
                detail = "Aktifkan PIN 4 digit, Pola 3×3, atau Keamanan Bawaan HP di Setelan untuk mengunci aplikasi serta memverifikasi perintah sensitif."
            ),
            GuideTopic(
                title = "Starter Fisik 3× Klik (Darurat)",
                detail = "Saat HP pemilik dekat di Mode Aman, tekan tombol starter stang 3× cepat untuk Kontak ON, lalu tahan tombol starter untuk menghidupkan mesin. Tekan 3× cepat lagi untuk mematikan, juga bila motor dinyalakan dari aplikasi atau remote."
            )
        )
    ),
    GuideCategory(
        id = "perawatan",
        number = "04",
        title = "Hemat Daya & Perawatan",
        summary = "Mode Hemat Daya, starter/pompa, aki, diagnostik & OTA aman",
        icon = Icons.Filled.BatterySaver,
        topics = listOf(
            GuideTopic(
                title = "Aktifkan Mode Hemat Daya",
                detail = "Ketuk Hemat Daya di Kokpit → Keamanan & Sistem, atau tahan Tombol 1 Remote 2–3 detik saat Kontak OFF. Wi-Fi perangkat dimatikan, alarm tetap berjaga. Setelah lama diparkir, motor juga menghemat aki sendiri."
            ),
            GuideTopic(
                title = "Bangunkan dari Hemat Daya",
                detail = "Perangkat dengan Bluetooth: cukup mendekat, HP terhubung sendiri. Perangkat tanpa Bluetooth: putar kunci kontak ke ON atau tekan tombol starter sekali, lalu tunggu HP terhubung (motor tetap terkunci, mulai versi 3.1.0). Keduanya juga bisa dibangunkan dengan menahan Tombol 2 Remote selama 2–3 detik."
            ),
            GuideTopic(
                title = "Setelan Starter & Pompa",
                detail = "Sesuaikan durasi putar starter dan jeda pompa bensin sesuai karakter motor di Setelan → Perangkat → Setelan Starter & Pompa."
            ),
            GuideTopic(
                title = "Pantauan Aki, Suhu & Kalibrasi",
                detail = "Tegangan aki dan suhu modul tampil langsung di kokpit lengkap dengan peringatan otomatis. Pada Motor ESP32-C3, offset tegangan (−0,50 V s.d. +0,50 V) dapat disetel lewat Setelan → Perangkat → Opsi Teknisi & Diagnostik → Kalibrasi Tegangan Aki."
            ),
            GuideTopic(
                title = "Diagnostik & Riwayat Modul",
                detail = "Cek kejadian alarm terakhir, penyebab reset terakhir, dan jumlah boot modul di Setelan → Perangkat → Opsi Teknisi & Diagnostik untuk memudahkan pemantauan harian maupun pengecekan teknisi."
            ),
            GuideTopic(
                title = "Pembaruan Nirkabel (OTA) & Proteksi Aki",
                detail = "Kode Perangkat terkunci otomatis. Di tab Tentang, ketuk Periksa Pembaruan, lalu Perbarui Aplikasi atau Perbarui Firmware Perangkat. OTA otomatis ditahan jika tegangan aki di bawah 11,6 V agar modul aman."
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
                detail = "Hubungkan Wi-Fi HP ke \"Car_Setup_XXXX\" (sandi di stiker). Buka Pasangkan Perangkat di tab Jaringan, ketuk Cek Perangkat, lalu simpan Nama & Sandi Hotspot HP."
            ),
            GuideTopic(
                title = "Sambung Otomatis",
                detail = "Aktifkan Hotspot HP atau Bluetooth (\"Autora_XXXX\") di dekat mobil untuk koneksi ganda 2-arah yang cepat dan stabil."
            ),
            GuideTopic(
                title = "Ganti HP atau Hotspot",
                detail = "Saat terhubung (Mode Normal & mesin mati), buka Jaringan → Atur Ulang Koneksi agar \"Car_Setup_XXXX\" aktif kembali."
            ),
            GuideTopic(
                title = "Garasi Multi-Kendaraan",
                detail = "Ketuk nama mobil di pojok kiri atas untuk menambah kendaraan, berpindah profil, mengganti foto, atau mengisi Kode Perangkat."
            )
        )
    ),
    GuideCategory(
        id = "kontrol",
        number = "02",
        title = "Kontrol Kabin & Tampilan",
        summary = "ACC / Audio, Kontak/Starter, Kunci Sentral, parkir & 6 tema",
        icon = Icons.Filled.PowerSettingsNew,
        topics = listOf(
            GuideTopic(
                title = "Tombol Mesin, Kontak & ACC / Audio",
                detail = "Tahan tombol MESIN di tengah 1 detik untuk menghidupkan mobil, tahan lagi untuk mematikan, sama seperti Tombol 4 remote (rem tangan wajib aktif). Bisa juga bertahap: nyalakan KONTAK, lalu tekan & tahan STARTER sampai mesin hidup. Mesin yang dinyalakan dari jarak jauh otomatis mati setelah 30 menit bila tidak ada yang mengemudi; pakai Panaskan untuk timer khusus. Jangan menghidupkan mesin di garasi tertutup."
            ),
            GuideTopic(
                title = "Kunci Sentral & Mode Aman",
                detail = "Kunci/buka pintu otomatis sekaligus mengaktifkan alarm, True Immobilizer, peringatan pintu terbuka, serta kedip lampu sein konfirmasi."
            ),
            GuideTopic(
                title = "Fitur Harian & Setelan Mobil (OEM)",
                detail = "Kokpit → Keamanan & Sistem: Sensor Getar, Mode Senyap, Remote Fisik, dan Mode Bengkel. Setelan → Perangkat → Fitur Kendaraan Mobil: Keyless Mobil, Kunci Otomatis Rem, Jarak Buka, Buka Kunci Saat Rem Tangan, ACC Tetap Hidup, dan Pengingat Servis. Setelan → Keamanan: Anti-Begal, Start Jarak Jauh, dan Alarm Rem Parkir. Mode Bengkel mati otomatis setelah 4 jam mesin OFF."
            ),
            GuideTopic(
                title = "Lokasi Parkir & 6 Tema Kabin",
                detail = "Simpan titik parkir mobil terpisah dari motor dengan navigasi Google Maps. Ganti 6 tema kabin lewat ikon palet atau atur latar galeri di Setelan → Tampilan."
            )
        )
    ),
    GuideCategory(
        id = "keamanan",
        number = "03",
        title = "Keamanan & Darurat",
        summary = "True Immobilizer, Remote Anti-Replay, Sensor, PIN Darurat & Kunci App",
        icon = Icons.Filled.Shield,
        topics = listOf(
            GuideTopic(
                title = "True Immobilizer & Anti-Begal",
                detail = "Memutus jalur bahan bakar/ECU saat Mode Aman atau sabotase daya, serta proteksi bertahap saat Anti-Begal menyala di Setelan → Keamanan. Kunci putar asli dan tombol start hanya menghidupkan mesin bila HP pemilik di dekat mobil, mobil dibuka dengan remote, atau PIN Darurat dimasukkan. Mesin yang dinyalakan lewat tombol, remote, atau aplikasi dimatikan lewat salah satunya, bukan dengan kunci putar. Mobil yang ditinggal tanpa HP terkunci sendiri setelah 2 menit; bila Anda hanya membawa remote, alarm dan pemutus mesin tetap aktif sendiri, tetapi pintu tidak dikunci karena remote bisa tertinggal di dalam."
            ),
            GuideTopic(
                title = "Daftarkan Remote & Anti-Replay",
                detail = "T1: Kunci • T2: Buka • T3: Cari Mobil • T4 (tahan 2–3 dtk): Hidupkan & Matikan Mesin, hanya saat rem tangan aktif. Daftarkan di Setelan → Perangkat → Remote: ketuk jenis remotenya, lalu Utama atau Cadangan. Remote berkartu 16 karakter masuk Rolling Code; lainnya (misalnya Sonoff) masuk Remote Biasa. Rolling code menggantikan HP. Remote biasa bisa disalin orang lain, jadi setelah PIN Darurat dibuat ia hanya membuka mobil saat HP Anda dekat. Ubah lewat Boleh tanpa HP di tiap jenis."
            ),
            GuideTopic(
                title = "Sensor Pintu, Rem & Getar",
                detail = "Saat mobil terkunci: pintu dibuka paksa langsung membunyikan sirene. Benturan pertama memberi 2 bunyi pendek, benturan berikutnya dalam 10 detik membunyikan sirene penuh. Rem diinjak hanya berbunyi bila Alarm Rem Parkir dinyalakan di Setelan → Keamanan. Sensor Getar bisa dimatikan di Kokpit → Keamanan & Sistem setelah verifikasi pemilik."
            ),
            GuideTopic(
                title = "PIN Darurat Tombol Start",
                detail = "Jika HP habis baterai di Mode Aman: injak rem + tahan Tombol Start 3 detik (1× bunyi panjang), lepas rem, lalu ketuk 4 digit PIN (angka 1–5)."
            ),
            GuideTopic(
                title = "Kunci Aplikasi & Anti-Lupa",
                detail = "Aktifkan PIN, Pola, atau Keamanan Bawaan HP di Setelan untuk mengunci aplikasi serta peringatan otomatis saat menjauh dan kontak masih ON."
            )
        )
    ),
    GuideCategory(
        id = "perawatan",
        number = "04",
        title = "Hemat Daya & Perawatan",
        summary = "Hemat aki 12V, starter/alternator, diagnostik & OTA aman",
        icon = Icons.Filled.BatterySaver,
        topics = listOf(
            GuideTopic(
                title = "Hemat Aki Otomatis",
                detail = "Modul mobil menurunkan daya Wi-Fi dan Bluetooth sendiri saat mobil diparkir. Tidak ada tombol yang perlu ditekan."
            ),
            GuideTopic(
                title = "Setelan Starter & Proteksi Alternator",
                detail = "Sesuaikan durasi starter di Setelan. Sistem memutus starter otomatis begitu mesin menyala dan memberi jeda pendinginan dinamo starter."
            ),
            GuideTopic(
                title = "Pantauan Aki, Suhu & Diagnostik",
                detail = "Cek tegangan aki, drop tegangan saat crank, suhu modul, kejadian alarm terakhir, penyebab reset, dan jumlah boot langsung dari aplikasi."
            ),
            GuideTopic(
                title = "Pembaruan Nirkabel (OTA) & Proteksi Aki",
                detail = "Kode Perangkat terkunci otomatis setelah terhubung. Di tab Tentang, ketuk Periksa Pembaruan, lalu Perbarui Aplikasi atau Perbarui Firmware Perangkat. OTA otomatis ditahan jika tegangan aki di bawah 11,6 V."
            )
        )
    )
)
