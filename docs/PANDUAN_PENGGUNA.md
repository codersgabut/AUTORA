# Buku Petunjuk Penggunaan — Autora SmartKey

**Pilih Buku Petunjuk Sesuai Kendaraan & Modul Anda**  
*Aplikasi Android `v2.10.1` • Motor Wi-Fi (ESP8266) `v3.1.11` • Motor Bluetooth + Wi-Fi (ESP32-C3) `v3.0.46` • Mobil Bluetooth + Wi-Fi (ESP32-C3) `v3.0.42`*

Agar mudah dibaca dan tidak tercampur, buku petunjuk Autora sekarang dipisahkan per jenis kendaraan dan modul perangkat:

1. 🏍️ **[Buku Petunjuk Motor — Modul Wi-Fi (ESP8266)](./BUKU_PETUNJUK_MOTOR_ESP8266.md)** | **[PDF Cetak A4](./BUKU_PETUNJUK_MOTOR_ESP8266.pdf)**  
   *Untuk pengguna motor dengan koneksi Wi-Fi Hotspot ponsel (tanpa Bluetooth).*
2. 🏍️ **[Buku Petunjuk Motor — Modul Bluetooth + Wi-Fi (ESP32-C3)](./BUKU_PETUNJUK_MOTOR_ESP32C3.md)** | **[PDF Cetak A4](./BUKU_PETUNJUK_MOTOR_ESP32C3.pdf)**  
   *Untuk pengguna motor dengan koneksi Bluetooth 5.0 + Wi-Fi, pantauan aki & suhu, serta lampu sein/hazard.*
3. 🚗 **[Buku Petunjuk Mobil — Modul Bluetooth + Wi-Fi (ESP32-C3)](./BUKU_PETUNJUK_MOBIL_ESP32C3.md)** | **[PDF Cetak A4](./BUKU_PETUNJUK_MOBIL_ESP32C3.pdf)**  
   *Untuk pengguna mobil dengan kunci sentral, True Immobilizer, Auto Buka / Kunci, dan pantauan aki & suhu.*

---

## Modul Mana yang Saya Pakai?

Cocokkan label stiker kotak / menu **Panduan → Tentang** di aplikasi dengan tabel berikut:

| Fitur / Ciri | Motor Wi-Fi (ESP8266) | Motor Bluetooth + Wi-Fi (ESP32-C3) | Mobil Bluetooth + Wi-Fi (ESP32-C3) |
| :--- | :--- | :--- | :--- |
| **Kendaraan** | Motor | Motor | Mobil |
| **Versi Perangkat Lunak** | `v3.1.11` | `v3.0.46` | `v3.0.42` |
| **Wi-Fi Mode Setelan Awal** | `Autora_Setup_XXXX` *(lama: `Bikora_Setup_XXXX`)* | `Autora_Setup_XXXX` | `Car_Setup_XXXX` |
| **Koneksi Harian** | Hotspot ponsel (Wi-Fi 2,4 GHz) | **Bluetooth 5.0** + Hotspot Wi-Fi | **Bluetooth 5.0** + Hotspot Wi-Fi |
| **Bangun dari Mode Hemat Daya** | Putar kunci kontak ON / 1× starter / tahan Tombol 2 Remote | Cukup mendekat (Bluetooth) / tahan Tombol 2 Remote | Hemat aki otomatis (tanpa tombol) |
| **Pantauan Aki & Suhu Real-Time** | Tidak tersedia | Ya + **Kalibrasi Tegangan Aki** | Ya + **Kalibrasi Tegangan Aki** |
| **Uji Standar Samping** | Konfirmasi manual di aplikasi | Terdeteksi otomatis dari tegangan aki | Tidak berlaku (mobil) |
| **Lampu Sein & Hazard Otomatis** | Tidak | Ya | Ya |
| **True Immobilizer & Kunci Sentral** | — | — | Ya |
| **Kunci Ponsel (Anti-Kloning)** | Ya (maks. 2 ponsel) | Ya (maks. 2 ponsel) | Ya (maks. 2 ponsel) |
| **Remote Fisik 433 MHz** | Ya (Biasa & Terenkripsi, maks. 2/jenis) | Ya (Biasa & Terenkripsi, maks. 2/jenis) | Ya (Biasa & Terenkripsi, maks. 2/jenis) |

---

## Catatan Singkat Aplikasi Autora `v2.10.1`
- **5 Tab Seragam:** **Kokpit** • **Garasi** • **Jaringan** • **Setelan** • **Panduan**.
- **Aturan Warna Abu-Abu Saat Offline:** semua setelan yang memerlukan koneksi ke perangkat kendaraan otomatis tampil **abu-abu & nonaktif** saat belum terhubung, sedangkan **Setelan Ponsel** (Tema, Gaya Kokpit, Latar Belakang, Kunci Aplikasi, Sidik Jari, Catatan Kejadian, Garasi, Cari & Hubungkan, dan Perbarui Aplikasi) tetap aktif normal.
- **100% Offline Tanpa Biaya Langganan:** koneksi kendaraan berjalan langsung antara ponsel dan perangkat tanpa server luar. Internet hanya dibutuhkan saat mengecek pembaruan di **`Panduan → Tentang → Periksa Pembaruan`**.

---

## Dokumen Pendukung Lainnya
- [Panduan Instalasi Teknisi](./PANDUAN_INSTALASI_TEKNISI.md)
- [Panduan Remote Rolling Code](./PANDUAN_REMOTE_ROLLING_CODE.md)
- [Checklist QC Produksi](./CHECKLIST_QC_PRODUKSI.md)
- [Kartu Panduan Cepat (Cetak)](./KARTU_PANDUAN_CEPAT.html)

---

## Layanan & Dukungan Resmi
- **Pengembang:** Ahmad Nurdin (**SaramaByteCraft — Autora**)
- **WhatsApp:** https://wa.me/62811361414
- **Telegram:** https://t.me/SaramaByteCraft
- **Email:** codersgabut@gmail.com
