package com.sarama.autora.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.ui.graphics.vector.ImageVector

internal data class GuideStep(
    val id: String,
    val number: String,
    val title: String,
    val summary: String,
    val points: List<String>,
    val icon: ImageVector
)


internal val usageGuideSteps = listOf(
    GuideStep(
        id = "hotspot",
        number = "01",
        title = "Pasangkan Perangkat Baru & Hotspot HP",
        summary = "Hubungkan perangkat motor ke Hotspot HP dengan cepat tanpa kabel",
        icon = Icons.Filled.WifiTethering,
        points = listOf(
            "Untuk perangkat baru atau ganti HP: sambungkan Wi-Fi HP ke \"Bikora_Setup_XXXX\" atau \"Moto_Setup_XXXX\" (sesuai nama jaringan yang muncul) menggunakan sandi pada stiker perangkat. Mode Pengaturan Awal otomatis menutup demi keamanan jika tidak digunakan selama 10 menit.",
            "Ketuk tombol Buka Pengaturan Wi-Fi di bawah (atau lewat menu Jaringan → Pasangkan Perangkat / Ganti HP), lalu ketuk Cek Perangkat agar Kode Perangkat otomatis terisi di layar.",
            "Masukkan Nama & Sandi Hotspot HP lalu simpan. Untuk pemakaian harian, cukup aktifkan Hotspot HP (atau Bluetooth bagi varian yang mendukung) dan tunggu 3–5 detik hingga motor terhubung otomatis."
        )
    ),
    GuideStep(
        id = "autoscan",
        number = "02",
        title = "Pencarian Otomatis",
        summary = "Temukan dan sambungkan perangkat motor secara instan",
        icon = Icons.Filled.Radar,
        points = listOf(
            "Ketuk Cari Motor di halaman utama atau menu Jaringan untuk mendeteksi dan menyambungkan perangkat secara instan.",
            "Pencarian otomatis latar belakang akan langsung menyambungkan aplikasi begitu Hotspot HP atau Bluetooth aktif di dekat motor."
        )
    ),
    GuideStep(
        id = "serial",
        number = "03",
        title = "Kode Perangkat & Proteksi Pemilik",
        summary = "Kode unik per perangkat, terkunci rapat & dapat diperbarui nirkabel",
        icon = Icons.Filled.Key,
        points = listOf(
            "Setiap perangkat memiliki Kode Perangkat unik yang langsung terbaca saat pemasangan awal, atau dapat Anda ubah sendiri saat menyimpan Hotspot.",
            "Begitu motor tersambung, Kode Perangkat disembunyikan secara otomatis — jika ada percobaan salah berulang, akses otomatis terkunci sementara selama 20 detik.",
            "Pembaruan Perangkat: periksa dan pasang pembaruan perangkat secara nirkabel lewat menu Tentang → Periksa Pembaruan atau Setelan → Pembaruan Perangkat saat terhubung Hotspot HP."
        )
    ),
    GuideStep(
        id = "control",
        number = "04",
        title = "Kendali Harian & Remote Fisik",
        summary = "Kontak terpisah, Starter Tekan & Tahan, Peta Parkir, Mode Bengkel & Remote 4 Tombol",
        icon = Icons.Filled.PowerSettingsNew,
        points = listOf(
            "Starter Tekan & Tahan: nyalakan saklar KONTAK ON terlebih dahulu, lalu tekan dan tahan tombol bulat STARTER hingga mesin menyala dan lepaskan jari untuk berhenti memutar starter seketika. Untuk mematikan mesin, cukup ketuk KONTAK OFF.",
            "Pintasan Header Atas: akses cepat Mode Stang, Tombol Melayang, ganti Mode Motor/Mobil, dan 6 Tema Kokpit langsung dari pojok kanan atas.",
            "Peta Lokasi Parkir: lokasi parkir motor tersimpan terpisah dari mobil, lengkap dengan titik koordinat dan pintasan Navigasi Google Maps.",
            "Otomatis Dekat (Auto-Start): saat Mode Normal dan HP terhubung, cukup mendekat agar kontak menyala lalu mesin distarter otomatis; saat menjauh mesin mati otomatis.",
            "Starter Fisik 3x Klik (Mode Aman): tekan tombol starter stang 3x cepat saat HP pemilik dekat untuk menyalakan kontak, lalu tekan 1x lagi untuk starter. Tekan 3x cepat lagi saat mesin hidup untuk mematikan mesin & mengunci Mode Aman.",
            "Mode Bengkel: aktifkan saat menitipkan motor di bengkel atau tempat cuci agar motor dapat dinyalakan dengan kunci fisik tanpa harus meninggalkan HP atau remote Anda.",
            "Remote Fisik 4 Tombol:\n• Tombol 1: Kunci Mode Aman | 2× cepat saat mesin hidup = Sirene Anti-Begal (10 dtk) | tahan 2–3 dtk = Hemat Daya.\n• Tombol 2: Buka Mode Normal | tahan 2–3 dtk = Bangunkan Koneksi HP.\n• Tombol 3: Cari Motor.\n• Tombol 4: Hidup/Mati Mesin (tahan 2–3 dtk) | Ganti HP (3× cepat + tahan tombol ke-4).",
            "Pendaftaran 4 tombol remote fisik tersedia tanpa kabel di Setelan → Perangkat → Daftarkan 4 Tombol Remote."
        )
    ),
    GuideStep(
        id = "safety",
        number = "05",
        title = "Ganti HP, Kunci Otomatis & Hemat Daya",
        summary = "Atur ulang koneksi dari Aplikasi/Remote, kunci otomatis 45 detik & hemat aki",
        icon = Icons.Filled.BatterySaver,
        points = listOf(
            "Ganti HP / Ganti Hotspot (2 Cara): saat HP lama masih terhubung lewat Hotspot HP (Mode Normal & kontak mati), buka Jaringan → Pasangkan Perangkat / Ganti HP → Atur Ulang Koneksi. Jika HP lama tidak tersedia, tekan Tombol 4 Remote Fisik 3x cepat + tahan tombol ke-4 (±2,5 dtk) hingga terdengar 4x bunyi pendek agar \"Bikora_Setup_XXXX\" / \"Moto_Setup_XXXX\" aktif kembali.",
            "Kunci Otomatis 45 Detik: jika motor sudah dibuka ke Mode Normal namun kontak tidak dinyalakan selama 45 detik, sistem otomatis mengunci kembali ke Mode Aman.",
            "Mode Aman mengunci starter serta melindungi kunci kontak fisik dan getaran bodi dengan sirene alarm saat motor ditinggal parkir.",
            "Mode Hemat Daya: aktif lewat tombol Hemat Daya di kokpit, tahan Tombol 1 Remote Fisik 2–3 detik saat kontak mati, atau otomatis setelah 12 jam parkir. Syarat keamanan: minimal 1 tombol Remote Fisik wajib sudah terdaftar agar motor selalu dapat dibangunkan kembali.",
            "Bangun dari Mode Hemat Daya: tahan Tombol 2 Remote Fisik 2–3 detik hingga terdengar 2x bunyi pendek agar koneksi HP aktif kembali."
        )
    )
)

internal val carUsageGuideSteps = listOf(
    GuideStep(
        id = "hotspot",
        number = "01",
        title = "Pasangkan Perangkat Mobil & Hotspot HP",
        summary = "Hubungkan perangkat Autora - Mobil ke Hotspot HP atau Bluetooth dekat dengan cepat",
        icon = Icons.Filled.WifiTethering,
        points = listOf(
            "Untuk perangkat baru atau ganti HP: sambungkan Wi-Fi HP ke \"Car_Setup_XXXX\" menggunakan sandi pada stiker perangkat. Mode Pengaturan Awal otomatis menutup setelah 10 menit demi keamanan.",
            "Ketuk tombol Buka Pengaturan Wi-Fi di bawah (atau lewat menu Jaringan → Pasangkan Perangkat / Ganti HP), lalu ketuk Cek Perangkat agar Kode Perangkat otomatis terisi.",
            "Simpan Nama & Sandi Hotspot HP. Untuk pemakaian harian, aktifkan Hotspot HP atau Bluetooth agar mobil langsung terhubung otomatis."
        )
    ),
    GuideStep(
        id = "autoscan",
        number = "02",
        title = "Pencarian Otomatis & Koneksi Ganda",
        summary = "Deteksi perangkat mobil otomatis melalui Hotspot HP maupun Bluetooth jarak dekat",
        icon = Icons.Filled.Radar,
        points = listOf(
            "Ketuk Cari & Sambungkan Mobil di menu Jaringan untuk mendeteksi perangkat mobil secara instan.",
            "Saat berada di dekat mobil, koneksi langsung Hotspot HP dan Bluetooth jarak dekat menjaga respons tombol tetap cepat dan stabil."
        )
    ),
    GuideStep(
        id = "serial",
        number = "03",
        title = "Kode Perangkat & Proteksi Pemilik",
        summary = "Setiap perangkat mobil dilindungi kode unik dan pembaruan nirkabel",
        icon = Icons.Filled.Key,
        points = listOf(
            "Setiap perangkat mobil memiliki Kode Perangkat unik yang wajib cocok antara aplikasi dan perangkat kendaraan.",
            "Begitu tersambung, kode disembunyikan secara otomatis. Percobaan akses salah berulang akan mengunci akses sementara demi keamanan kendaraan.",
            "Pembaruan Perangkat: cek dan pasang pembaruan perangkat mobil secara nirkabel lewat menu Tentang → Periksa Pembaruan saat tersambung Hotspot HP."
        )
    ),
    GuideStep(
        id = "control",
        number = "04",
        title = "Kendali Harian Mobil",
        summary = "Kunci Sentral, ACC, Kontak ON, Starter Tekan & Tahan, Anti-Begal & True Immobilizer",
        icon = Icons.Filled.PowerSettingsNew,
        points = listOf(
            "True Immobilizer & Anti-Begal: sistem otomatis memutus jalur bahan bakar/ECU saat Mode Aman aktif atau daya perangkat dicabut, mendeteksi upaya sambung paksa kunci kontak, serta tombol ANTI-BEGAL melindungi mobil secara bertahap bila dirampas saat mesin menyala.",
            "ACC, Kontak ON & Starter Tekan & Tahan: nyalakan kelistrikan kabin (ACC) atau KONTAK ON secara terpisah, lalu tekan & tahan tombol bulat STARTER hingga mesin menyala. Starter jarak jauh mewajibkan rem tangan aktif (posisi netral) dan seluruh pintu tertutup.",
            "Menu LAINNYA: fitur Mode Senyap, Alarm Rem, Remote Fisik, dan Mode Bengkel tersusun rapi di popup LAINNYA agar kokpit tetap lega 1 layar.",
            "Peta Parkir Mobil & Navigasi: lokasi parkir mobil tercatat terpisah dari motor, lengkap dengan koordinat dan pintasan langsung ke Google Maps."
        )
    ),
    GuideStep(
        id = "safety",
        number = "05",
        title = "Ganti HP, Sensor Pintu/Rem & Hemat Daya",
        summary = "Atur ulang koneksi dari aplikasi, proteksi kabin aktif & hemat aki mobil",
        icon = Icons.Filled.BatterySaver,
        points = listOf(
            "PIN Darurat Hybrid (Push Start): jika HP habis baterai saat Mode Aman, injak rem + tahan tombol Push Start 3 detik (1× bunyi panjang), lalu lepas rem dan ketuk 4 digit PIN Anda (angka 1–5).",
            "Ganti HP / Ganti Hotspot: saat mobil terhubung lewat Hotspot HP (Mode Normal & mesin mati), buka Jaringan → Pasangkan Perangkat / Ganti HP → Atur Ulang Koneksi agar jaringan \"Car_Setup_XXXX\" aktif kembali.",
            "Mode Aman mengaktifkan alarm terhadap pembukaan pintu paksa, injakan rem, maupun getaran bodi saat mobil ditinggal parkir.",
            "Proteksi Alternator Otomatis memutus starter seketika begitu mesin terdeteksi menyala, serta melindungi dinamo starter dengan jeda pendinginan otomatis.",
            "Mode Hemat Daya menjaga konsumsi arus aki 12V tetap minimal saat mobil diparkir dalam waktu lama."
        )
    )
)

