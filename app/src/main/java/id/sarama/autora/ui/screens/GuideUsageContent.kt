package id.sarama.autora.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Shield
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
        summary = "Pasang perangkat baru, sambung otomatis, ganti ponsel & garasi",
        icon = SettingsIcons.autoConnect,
        showWifiAction = true,
        topics = listOf(
            GuideTopic(
                title = "Pasang Perangkat Baru",
                detail = "Hubungkan Wi-Fi ponsel ke \"Autora_Setup_XXXX\" (sandi di stiker). Buka Pasangkan Perangkat di tab Jaringan, ketuk Cek Perangkat, lalu simpan Nama & Sandi Hotspot ponsel."
            ),
            GuideTopic(
                title = "Sambung Otomatis",
                detail = "Cukup aktifkan Hotspot ponsel atau Bluetooth (\"Autora_XXXX\") di dekat motor. Aplikasi terhubung otomatis dalam 3–5 detik lewat jalur tercepat (Wi-Fi atau Bluetooth). Sambungan ini selalu aktif, juga saat aplikasi ditutup. Setelah ponsel dimulai ulang, buka Autora satu kali."
            ),
            GuideTopic(
                title = "Ganti Ponsel atau Hotspot",
                detail = "Saat Kunci Ponsel aktif, buka Setelan → Keamanan → Kunci Ponsel dari Ponsel Utama (jendela 60 detik), atau masukkan PIN Darurat di motor (jendela 3 menit). Untuk mengubah Hotspot, buka Jaringan → Atur Ulang Koneksi (Mode Normal & kontak mati) atau tekan Tombol 4 Remote 3× cepat lalu tahan ±2,5 detik."
            ),
            GuideTopic(
                title = "Garasi Multi-Kendaraan",
                detail = "Buka tab Garasi atau ketuk nama motor di pojok kiri atas untuk menambah kendaraan, berpindah profil, mengganti foto, atau mengisi Kode Perangkat."
            )
        )
    ),
    GuideCategory(
        id = "kontrol",
        number = "02",
        title = "Kontrol Kokpit & Tampilan",
        summary = "Tombol tengah 1-tombol, mode harian, parkir & 3 gaya kokpit",
        icon = Icons.Filled.PowerSettingsNew,
        topics = listOf(
            GuideTopic(
                title = "Tombol Tengah 1-Tombol",
                detail = "1× klik untuk KONTAK ON → tahan ±0,5 detik untuk STARTER otomatis hingga mesin hidup (1× klik saat kontak ON untuk KONTAK OFF) → saat mesin hidup, tahan 1 detik untuk KONTAK OFF. Kontak yang dibiarkan menyala tanpa mesin hidup otomatis mati setelah 2 menit."
            ),
            GuideTopic(
                title = "Mode Aman & Mode Normal",
                detail = "Mode Aman mengunci starter dan menyalakan alarm. Mode Normal membuka akses kendaraan agar siap dipakai."
            ),
            GuideTopic(
                title = "Mode Keyless & Uji Standar",
                detail = "Atur di Setelan → Perangkat: Mati (manual lewat aplikasi, remote, atau kunci fisik), Buka Mode Aman (mendekat membuka Mode Aman saja; menjauh mengunci kembali), atau Buka dan Nyalakan (mendekat langsung membuka & menyalakan mesin; menjauh membunyikan buzzer 4 detik lalu melepas bypass standar samping—mesin mati & terkunci jika standar samping turun, tetap hidup saat melaju demi keselamatan). Lakukan Mesin Mati Otomatis (Uji Standar Samping) satu kali saat pemasangan awal. Jangan dipakai di garasi tertutup."
            ),
            GuideTopic(
                title = "Panaskan Mesin",
                detail = "Jalankan mesin sesuai durasi timer dari tombol Panaskan di kokpit. Mesin otomatis mati saat waktu habis bila tidak dikendarai."
            ),
            GuideTopic(
                title = "Mode Senyap, Cari Motor & Mode Panic",
                detail = "Mode Senyap hanya mematikan bunyi bip konfirmasi agar tidak mengganggu lingkungan parkir. Kedip lampu sein dan sirene alarm darurat tetap menyala otomatis. Aktifkan Senyap Otomatis Malam (22.00–06.00) di Setelan → Tampilan bila perlu. Ketuk singkat Cari Motor untuk isyarat lokasi; tahan ±2,5 detik untuk Mode Panic 30 detik (sirene + hazard penuh, mesin tetap hidup, hentikan lewat Kunci/Buka)."
            ),
            GuideTopic(
                title = "Mode Bengkel",
                detail = "Aktifkan saat servis atau cuci motor agar kendaraan bisa dinyalakan dengan kunci fisik tanpa meninggalkan ponsel atau remote (mati otomatis setelah 4 jam kontak OFF)."
            ),
            GuideTopic(
                title = "Widget Layar Utama",
                detail = "Gunakan Widget Layar Utama di layar depan ponsel untuk kontrol cepat tanpa membuka aplikasi."
            ),
            GuideTopic(
                title = "Lokasi Parkir & 3 Gaya Kokpit",
                detail = "Simpan titik parkir, catatan & foto area parkir, pantau lama parkir, bagikan lokasi, dan buka navigasi Google Maps dari kartu Lokasi Parkir di tengah kokpit; titik parkir juga tersimpan otomatis saat motor dikunci selama izin lokasi aktif. Saat Anda punya lebih dari satu kendaraan di Garasi, Autora otomatis berpindah ke profil yang terdeteksi. Atur tema gelap/terang dan 3 gaya kokpit di Setelan → Tampilan."
            ),
            GuideTopic(
                title = "Perintah Suara Pintar",
                detail = "Ketuk ikon mikrofon di pojok kanan atas kokpit untuk memerintah motor dengan suara Bahasa Indonesia (kunci, nyalakan, panaskan, cari motor, senyap, cek aki, parkir, atau jadwal oli/STNK). Perintah dasar dijalankan langsung tanpa konfirmasi lengkap dengan balasan ucapan suara; pengaturan privasi dan mematikan mesin hidup tetap dilindungi. Dapat diatur di Setelan → Tampilan."
            )
        )
    ),
    GuideCategory(
        id = "keamanan",
        number = "03",
        title = "Keamanan & Remote Fisik",
        summary = "Remote 4 tombol, Perlindungan Salin Sinyal, Sensor Getar, Anti-Begal & darurat",
        icon = Icons.Filled.Shield,
        topics = listOf(
            GuideTopic(
                title = "Remote Fisik 4 Tombol",
                detail = "T1: Mode Aman saat mesin mati (2× cepat saat mesin hidup = sirene 10 detik, mesin tidak diputus; tahan 2–3 detik saat kontak mati = Hemat Daya) • T2: Mode Normal (tahan = Bangunkan koneksi ponsel) • T3: Cari Motor (tahan ±2,8 detik = Mode Panic 30 detik) • T4 (tahan 2–3 detik): Hidupkan & Matikan Mesin. Jangan ditahan saat motor melaju. Remote terenkripsi menggantikan ponsel. Remote biasa juga bisa, tetapi sinyalnya bisa disalin orang lain, jadi setelah PIN Darurat dibuat ia hanya membuka motor saat ponsel Anda dekat (bisa diubah)."
            ),
            GuideTopic(
                title = "Daftarkan Remote",
                detail = "Buka Setelan → Perangkat → Remote. Ada kartu berisi 16 karakter? Ketuk Remote Terenkripsi. Tidak ada (misalnya Sonoff)? Ketuk Remote Biasa. Lalu ketuk Utama atau Cadangan. Aplikasi memandu 4 tombolnya satu per satu. Tiap jenis bisa 2 remote, dan masing-masing bisa dihapus sendiri."
            ),
            GuideTopic(
                title = "Remote Tanpa Ponsel & Perlindungan Salin Sinyal",
                detail = "Hanya ada dua pilihan di Setelan → Perangkat → Remote (tanpa opsi waktu): Wajib ponsel artinya tombol Buka dan Mesin di remote hanya bekerja saat ponsel Anda dekat (Kunci dan Cari selalu bekerja; bila ponsel mati, tahan tombol starter 4 detik lalu ketuk 4 angka PIN Darurat). Tanpa ponsel artinya remote bekerja mandiri untuk membuka, menghidupkan, dan membawa kendaraan tanpa ponsel Anda di dekatnya."
            ),
            GuideTopic(
                title = "Sensor Getar & Kunci Otomatis",
                detail = "Nyalakan atau matikan Sensor Getar di Kokpit → Keamanan & Sistem (mematikannya perlu verifikasi pemilik), dan atur sensitivitasnya di Setelan → Keamanan. Jika kontak tidak dinyalakan selama 45 detik setelah Mode Normal, sistem otomatis mengunci kembali ke Mode Aman."
            ),
            GuideTopic(
                title = "Anti-Begal & Pengingat Kendaraan",
                detail = "Jika ponsel Anda hilang dari jangkauan saat mesin hidup, sirene menyala dan motor langsung terkunci permanen begitu kontak dimatikan. Mesin tidak pernah diputus di tengah jalan demi keselamatan. Bila sirene berbunyi saat Anda sendiri yang berkendara, segera menepi, lalu hubungkan ponsel atau masukkan PIN Darurat. Pengingat Kendaraan selalu aktif: ponsel memberi notifikasi saat Anda menjauh dan kontak masih ON."
            ),
            GuideTopic(
                title = "Kunci Aplikasi & Cadangan Garasi",
                detail = "Aktifkan PIN 4 digit, Pola 3×3, atau Keamanan Bawaan Ponsel di Setelan → Keamanan untuk mengunci aplikasi serta memverifikasi perintah sensitif (termasuk Hidupkan Motor via Sidik Jari). Anda juga dapat mencadangkan & memulihkan profil garasi secara terenkripsi (.autora) dari Setelan → Keamanan tanpa menyertakan Kunci Ponsel maupun PIN aplikasi."
            ),
            GuideTopic(
                title = "Kunci Ponsel (Anti-Kloning)",
                detail = "Perangkat mengunci otomatis ke Ponsel Utama (maksimal 2 ponsel: Utama & Cadangan), sehingga Kode Perangkat saja ditolak oleh ponsel lain di Bluetooth maupun Wi-Fi. Untuk mengganti Ponsel Utama atau menambah Ponsel Cadangan, buka Setelan → Keamanan → Kunci Ponsel dari Ponsel Utama (jendela 60 detik). Jika Ponsel Utama hilang, masukkan PIN Darurat di motor untuk membuka jendela ganti ponsel selama 3 menit, atau atur ulang perangkat via Mode Setelan Awal."
            ),
            GuideTopic(
                title = "Starter Fisik 3× Klik (Darurat)",
                detail = "Saat ponsel pemilik dekat (Mode Aman atau baru dibuka Keyless), tekan tombol starter stang 3× cepat untuk Kontak ON, lalu tahan tombol starter untuk menghidupkan mesin. Saat mesin hidup, matikan lewat 2× ketuk lalu tahan (di layar aplikasi, tahan KONTAK OFF atau MODE AMAN ±1 detik)."
            )
        )
    ),
    GuideCategory(
        id = "perawatan",
        number = "04",
        title = "Hemat Daya & Perawatan",
        summary = "Mode Hemat Daya, oli/STNK, starter/pompa, aki & pembaruan aman",
        icon = Icons.Filled.BatterySaver,
        topics = listOf(
            GuideTopic(
                title = "Aktifkan Mode Hemat Daya",
                detail = "Pada motor tanpa Bluetooth, ketuk Hemat Daya di Kokpit → Keamanan & Sistem, atau tahan Tombol 1 Remote 2–3 detik saat Kontak OFF. Wi-Fi perangkat dimatikan, alarm tetap berjaga. Setelah lama diparkir, motor juga menghemat aki sendiri."
            ),
            GuideTopic(
                title = "Bangunkan dari Hemat Daya",
                detail = "Perangkat dengan Bluetooth: cukup mendekat, ponsel terhubung sendiri. Perangkat tanpa Bluetooth: putar kunci kontak ke ON atau tekan tombol starter sekali, lalu tunggu ponsel terhubung (motor tetap terkunci). Keduanya juga bisa dibangunkan dengan menahan Tombol 2 Remote selama 2–3 detik."
            ),
            GuideTopic(
                title = "Setelan Starter & Pompa",
                detail = "Sesuaikan durasi putar starter dan jeda pompa bensin sesuai karakter motor di Setelan → Perangkat → Opsi Teknisi & Diagnostik → Setelan Starter & Pompa. Pada perangkat dengan Bluetooth, Starter Adaptif belajar otomatis setelah 3× pemutusan starter berhasil agar putaran berikutnya lebih cepat dan aman; kalibrasi ulang akan mereset angka belajar ini."
            ),
            GuideTopic(
                title = "Pantauan Aki, Suhu & Kalibrasi",
                detail = "Tegangan aki dan suhu perangkat tampil langsung di kokpit lengkap dengan ringkasan Kesehatan Aki (Sehat, Mulai Lemah, atau Perlu Cek Aki). Pada perangkat dengan Bluetooth, sistem ikut mendeteksi indikasi kebocoran arus saat parkir lama, peringatan pengisian lemah (kiprok/spul) saat mesin hidup, serta offset tegangan (−0,50 V s.d. +0,50 V) di Setelan → Perangkat → Opsi Teknisi & Diagnostik → Kalibrasi Tegangan Aki."
            ),
            GuideTopic(
                title = "Diagnostik Pintar & Pengingat Oli/STNK",
                detail = "Catat tanggal ganti oli, interval bulan, jatuh tempo pajak STNK, dan catatan servis per kendaraan di tab Garasi; peringatan H-7/H-14 tampil di Diagnosis Pintar dan kartu kendaraan. Buka Setelan → Perangkat → Opsi Teknisi & Diagnostik untuk melihat Diagnosis Pintar, kejadian alarm terakhir, penyebab reset, dan jumlah boot, serta Kalibrasi Jarak 3 Detik saat Mode Keyless aktif."
            ),
            GuideTopic(
                title = "Pembaruan Nirkabel & Proteksi Aki",
                detail = "Kode Perangkat terkunci otomatis. Di tab Tentang, ketuk Periksa Pembaruan, lalu Perbarui Aplikasi atau Perbarui Perangkat Lunak Kendaraan. Pembaruan ditunda otomatis jika tegangan aki di bawah 11,6 V agar perangkat aman."
            )
        )
    )
)

internal val carGuideCategories = listOf(
    GuideCategory(
        id = "koneksi",
        number = "01",
        title = "Koneksi & Pemasangan",
        summary = "Pasang perangkat mobil, koneksi ganda, ganti ponsel & garasi",
        icon = SettingsIcons.autoConnect,
        showWifiAction = true,
        topics = listOf(
            GuideTopic(
                title = "Pasang Perangkat Baru",
                detail = "Hubungkan Wi-Fi ponsel ke \"Car_Setup_XXXX\" (sandi di stiker). Buka Pasangkan Perangkat di tab Jaringan, ketuk Cek Perangkat, lalu simpan Nama & Sandi Hotspot ponsel."
            ),
            GuideTopic(
                title = "Sambung Otomatis",
                detail = "Aktifkan Hotspot ponsel atau Bluetooth (\"Autora_XXXX\") di dekat mobil. Aplikasi terhubung sendiri dan sambungannya selalu aktif, juga saat aplikasi ditutup. Setelah ponsel dimulai ulang, buka Autora satu kali."
            ),
            GuideTopic(
                title = "Ganti Ponsel atau Hotspot",
                detail = "Saat Kunci Ponsel aktif, buka Setelan → Keamanan → Kunci Ponsel dari Ponsel Utama (jendela 60 detik), atau masukkan PIN Darurat Tombol Start di mobil (jendela 3 menit). Untuk mengubah Hotspot, buka Jaringan → Atur Ulang Koneksi (Mode Normal & mesin mati) agar \"Car_Setup_XXXX\" aktif kembali."
            ),
            GuideTopic(
                title = "Garasi Multi-Kendaraan",
                detail = "Buka tab Garasi atau ketuk nama mobil di pojok kiri atas untuk menambah kendaraan, berpindah profil, mengganti foto, atau mengisi Kode Perangkat."
            )
        )
    ),
    GuideCategory(
        id = "kontrol",
        number = "02",
        title = "Kontrol Kokpit & Tampilan",
        summary = "ACC / Audio, Kontak/Starter, Kunci Sentral, parkir & 3 gaya kokpit",
        icon = Icons.Filled.PowerSettingsNew,
        topics = listOf(
            GuideTopic(
                title = "Tombol Mesin, Kontak & ACC / Audio",
                detail = "Tahan tombol MESIN di tengah 1 detik untuk menghidupkan mobil secara otomatis (baik dari posisi OFF maupun Kontak ON), dan tahan lagi untuk mematikan, sama seperti Tombol 4 remote (rem tangan wajib aktif). Mesin yang dihidupkan dari jarak jauh otomatis mati setelah 15 menit bila tidak ada yang mengemudi; pakai Panaskan untuk timer khusus. Jangan menghidupkan mesin di garasi tertutup."
            ),
            GuideTopic(
                title = "Kunci Sentral & Mode Aman",
                detail = "Buka/kunci pintu otomatis sekaligus mengaktifkan alarm, True Immobilizer, peringatan pintu terbuka, serta kedip lampu sein konfirmasi. Bila pintu dibuka tanpa ada pintu yang benar-benar dibuka atau kontak dinyalakan dalam 45 detik, sistem otomatis mengunci kembali ke Mode Aman."
            ),
            GuideTopic(
                title = "Fitur Harian & Setelan Mobil (OEM)",
                detail = "Kokpit → Keamanan & Sistem: Sensor Getar, Mode Senyap, dan Mode Bengkel. Setelan → Perangkat: Auto Buka / Kunci, Jarak Auto Buka (tampil saat aktif), Kunci Otomatis Rem, ACC Tetap Hidup, Hazard Otomatis Pintu, dan Remote Fisik. Buka Kunci Saat Rem Tangan ada di Opsi Teknisi & Diagnostik. Setelan → Keamanan: Anti-Begal dan Start Jarak Jauh. Ketuk singkat Cari Mobil untuk isyarat lokasi; tahan ±2,5 detik untuk Mode Panic 30 detik (mesin tetap hidup, hentikan lewat Kunci/Buka). Mode Bengkel mati otomatis setelah 4 jam mesin OFF."
            ),
            GuideTopic(
                title = "Widget Layar Utama",
                detail = "Gunakan Widget Layar Utama di layar depan ponsel untuk kontrol cepat tanpa membuka aplikasi."
            ),
            GuideTopic(
                title = "Lokasi Parkir & 3 Gaya Kokpit",
                detail = "Simpan titik parkir mobil terpisah dari motor lengkap dengan catatan & foto area parkir, pantau lama parkir, bagikan lokasi, dan buka navigasi Google Maps dari kartu Lokasi Parkir di tengah kokpit; titik parkir juga tersimpan otomatis saat mobil dikunci selama izin lokasi aktif. Saat Anda punya lebih dari satu kendaraan di Garasi, Autora otomatis berpindah ke profil yang terdeteksi. Atur tema gelap/terang, Senyap Otomatis Malam, dan 3 gaya kokpit di Setelan → Tampilan."
            ),
            GuideTopic(
                title = "Perintah Suara Pintar",
                detail = "Ketuk ikon mikrofon di pojok kanan atas kokpit untuk memerintah mobil dengan suara Bahasa Indonesia (kunci/buka pintu, nyalakan mesin, panaskan, ACC/audio, hazard pintu, cari mobil, cek aki, parkir, atau jadwal oli/STNK). Perintah dasar dijalankan langsung tanpa konfirmasi lengkap dengan balasan ucapan suara; pengaturan privasi dan mematikan mesin hidup tetap dilindungi. Dapat diatur di Setelan → Tampilan."
            )
        )
    ),
    GuideCategory(
        id = "keamanan",
        number = "03",
        title = "Keamanan & Darurat",
        summary = "True Immobilizer, Remote Terenkripsi, Sensor, PIN Darurat & Kunci Aplikasi",
        icon = Icons.Filled.Shield,
        topics = listOf(
            GuideTopic(
                title = "True Immobilizer & Anti-Begal",
                detail = "Memutus jalur bahan bakar/ECU saat Mode Aman atau sabotase daya, serta proteksi bertahap saat Anti-Begal menyala di Setelan → Keamanan. Kunci putar asli dan tombol start hanya menghidupkan mesin bila ponsel pemilik di dekat mobil, mobil dibuka dengan remote, atau PIN Darurat dimasukkan. Mesin yang dihidupkan lewat tombol, remote, atau aplikasi dimatikan lewat salah satunya, bukan dengan kunci putar. Mobil yang ditinggal tanpa ponsel terkunci sendiri setelah 2 menit; bila Anda hanya membawa remote, alarm dan pemutus mesin tetap aktif sendiri, tetapi pintu tidak dikunci karena remote bisa tertinggal di dalam."
            ),
            GuideTopic(
                title = "Daftarkan Remote & Perlindungan Salin Sinyal",
                detail = "T1: Kunci • T2: Buka • T3: Cari Mobil (tahan ±2,8 detik = Mode Panic 30 detik) • T4 (tahan 2–3 detik): Hidupkan & Matikan Mesin, hanya saat rem tangan aktif. Daftarkan di Setelan → Perangkat → Remote: ketuk jenis remotenya, lalu Utama atau Cadangan. Remote berkartu 16 karakter masuk Remote Terenkripsi; lainnya (misalnya Sonoff) masuk Remote Biasa. Pilihan Boleh tanpa ponsel hanya ada dua (tanpa opsi waktu): Wajib ponsel (tombol Buka dan Mesin hanya bekerja saat ponsel Anda dekat; Kunci dan Cari selalu bekerja) atau Tanpa ponsel (remote bekerja mandiri tanpa ponsel Anda di dekatnya)."
            ),
            GuideTopic(
                title = "Sensor Pintu & Getar",
                detail = "Saat mobil terkunci: pintu dibuka paksa langsung membunyikan sirene. Benturan pertama memberi 2 bunyi pendek, benturan berikutnya dalam 10 detik membunyikan sirene penuh. Sensor Getar bisa dimatikan di Kokpit → Keamanan & Sistem setelah verifikasi pemilik."
            ),
            GuideTopic(
                title = "PIN Darurat Tombol Start",
                detail = "Jika ponsel habis baterai di Mode Aman: injak rem + tahan Tombol Start 3 detik (1× bunyi panjang), lepas rem, lalu ketuk 4 digit PIN (angka 1–5)."
            ),
            GuideTopic(
                title = "Kunci Aplikasi & Cadangan Garasi",
                detail = "Aktifkan PIN, Pola, atau Keamanan Bawaan Ponsel di Setelan → Keamanan untuk mengunci aplikasi (termasuk Hidupkan Mobil via Sidik Jari). Anda juga dapat mencadangkan & memulihkan profil garasi secara terenkripsi (.autora) dari Setelan → Keamanan tanpa menyertakan Kunci Ponsel maupun PIN aplikasi. Pengingat Kendaraan selalu aktif dan memberi notifikasi saat Anda menjauh dan kontak masih ON."
            ),
            GuideTopic(
                title = "Kunci Ponsel (Anti-Kloning)",
                detail = "Perangkat mengunci otomatis ke Ponsel Utama (maksimal 2 ponsel: Utama & Cadangan), sehingga Kode Perangkat saja ditolak oleh ponsel lain di Bluetooth maupun Wi-Fi. Untuk mengganti Ponsel Utama atau menambah Ponsel Cadangan, buka Setelan → Keamanan → Kunci Ponsel dari Ponsel Utama (jendela 60 detik). Jika Ponsel Utama hilang, masukkan PIN Darurat Tombol Start di mobil untuk membuka jendela ganti ponsel selama 3 menit, atau atur ulang perangkat via Mode Setelan Awal."
            )
        )
    ),
    GuideCategory(
        id = "perawatan",
        number = "04",
        title = "Hemat Daya & Perawatan",
        summary = "Hemat aki 12V, oli/STNK, starter/alternator & pembaruan aman",
        icon = Icons.Filled.BatterySaver,
        topics = listOf(
            GuideTopic(
                title = "Hemat Aki Otomatis",
                detail = "Perangkat mobil menurunkan daya Wi-Fi dan Bluetooth sendiri saat mobil diparkir. Tidak ada tombol yang perlu ditekan."
            ),
            GuideTopic(
                title = "Setelan Starter, Adaptif & Kalibrasi Jarak",
                detail = "Sesuaikan durasi starter di Setelan → Perangkat → Opsi Teknisi & Diagnostik. Sistem memutus starter otomatis begitu mesin menyala, memberi jeda pendinginan dinamo starter, dan belajar otomatis lewat Starter Adaptif setelah 3× pemutusan sukses (kalibrasi ulang mereset angka belajar). Saat Auto Buka / Kunci aktif, gunakan Kalibrasi Jarak 3 Detik untuk menyetel ambang jarak."
            ),
            GuideTopic(
                title = "Pantauan Aki, Pengingat Oli/STNK & Diagnosis Pintar",
                detail = "Catat tanggal ganti oli, interval bulan, jatuh tempo pajak STNK, dan catatan servis per mobil di tab Garasi (peringatan H-7/H-14 tampil di Diagnosis Pintar dan kartu mobil). Cek juga tegangan aki, Kesehatan Aki, kebocoran arus, pengisian lemah alternator, drop crank, suhu perangkat, kejadian alarm terakhir, penyebab reset, dan jumlah boot langsung dari aplikasi."
            ),
            GuideTopic(
                title = "Pembaruan Nirkabel & Proteksi Aki",
                detail = "Kode Perangkat terkunci otomatis setelah terhubung. Di tab Tentang, ketuk Periksa Pembaruan, lalu Perbarui Aplikasi atau Perbarui Perangkat Lunak Kendaraan. Pembaruan ditunda otomatis jika tegangan aki di bawah 11,6 V."
            )
        )
    )
)
