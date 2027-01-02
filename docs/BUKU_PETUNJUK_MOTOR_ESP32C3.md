# Buku Petunjuk Pengguna — Autora Motor (Modul Bluetooth + Wi-Fi ESP32-C3)

**Sistem Keamanan & Kendali Pintar Sepeda Motor — Koneksi Ganda Bluetooth 5.0 & Wi-Fi**  
*Aplikasi Android `v2.10.8` • Firmware Motor ESP32-C3 `v3.0.52`*

---

## Selamat Datang

Terima kasih telah menggunakan **Autora Motor (Modul Bluetooth + Wi-Fi ESP32-C3)**. Perangkat ini menggabungkan keamanan anti-maling berlapis, pemantauan kesehatan aki real-time, dan kendali pintar **100% offline** tanpa kuota internet dan tanpa biaya langganan.

### Keunggulan Modul ESP32-C3 Motor
- **Koneksi Ganda Otomatis (Bluetooth 5.0 `Autora_XXXX` + Wi-Fi Hotspot 2,4 GHz):** untuk pemakaian harian cukup nyalakan **Bluetooth ponsel** — tidak wajib menyalakan Hotspot terus-menerus.
- **Wi-Fi Hemat Daya Otomatis:** Wi-Fi modul tidur sendiri setelah **10 menit** tanpa Hotspot (Bluetooth tetap siaga penuh). Saat butuh Hotspot atau pembaruan perangkat lunak, cukup bangunkan lewat tab **Jaringan**.
- **Bangun Otomatis dari Mode Hemat Daya:** cukup mendekat membawa ponsel dengan Bluetooth aktif.
- **Pemantauan Aki & Suhu Real-Time + Kalibrasi Tegangan Aki:** angka tegangan aki & suhu modul tampil langsung di kokpit, lengkap dengan peringatan aki lemah, pengisian berlebih, suhu tinggi, dan riwayat **Tegangan Starter**.
- **Pemutus Starter Pintar & Uji Standar Samping Otomatis:** modul membaca langsung status mesin hidup dari tegangan aki (mendukung motor injeksi maupun *smart charging*).
- **Kedip Lampu Sein & Hazard Otomatis:** konfirmasi buka/kunci/cari motor lewat sein, dan kedip hazard saat alarm/Anti-Begal.

### 4 Cara Mengendalikan Motor Anda
1. **Aplikasi Android Autora** (otomatis memilih Bluetooth atau Wi-Fi tercepat)
2. **Remote Fisik 4 Tombol (433 MHz)** (menggantikan ponsel meski ponsel mati)
3. **Tombol Starter Stang 3× Klik** (menyalakan motor cepat saat ponsel dekat)
4. **Kunci Kontak Asli Motor** (normal 100% di Mode Normal + *Handover Aman* saat berkendara)

---

## 1. Persiapan Ponsel Sebelum Memakai

- Ponsel Android minimal **Android 8.0 (Oreo)** dengan aplikasi **Autora `v2.10.8`** terpasang.
- Aktifkan **Bluetooth** (wajib untuk koneksi harian hemat baterai). Aktifkan **Hotspot 2,4 GHz** bila diperlukan untuk pemasangan awal atau pembaruan perangkat lunak.
- Izinkan **Lokasi / Perangkat di Sekitar** agar Android bisa menemukan Bluetooth **`Autora_XXXX`**.
- **Kecualikan Autora dari Penghemat Baterai** (izinkan berjalan di latar belakang) dan **jangan menekan "Paksa berhenti"**.

---

## 2. Pemasangan Pertama Kali

Langkah ini cukup dilakukan **1 kali** saat pemasangan unit baru.

1. Pastikan aki motor terpasang dan daya perangkat menyala. Modul memancarkan Wi-Fi sementara bernama **`Autora_Setup_XXXX`** *(menutup otomatis setelah 10 menit bila tidak dipakai)*.
2. Di ponsel, buka **Setelan Wi-Fi ponsel** → sambungkan ke **`Autora_Setup_XXXX`**:
   - Masukkan **sandi dari stiker/kartu** (atau **Kode Perangkat / Serial Number** unit).
   - Jika muncul pesan *"Wi-Fi tidak memiliki akses internet"*, pilih **Tetap Terhubung**.
3. Buka aplikasi **Autora** → tab **Jaringan** → **Pasangkan Perangkat**.
4. Ketuk **Cek Perangkat** agar Kode Perangkat terisi otomatis (atau atur sendiri 8–20 huruf/angka tanpa spasi; minimal 6 karakter untuk unit lama). **Catat dan simpan kode ini di tempat aman di rumah.**
5. Masukkan **Nama Hotspot Ponsel** dan **Sandi Hotspot Ponsel** (opsional namun sangat disarankan untuk jalur cadangan & pembaruan perangkat lunak), lalu ketuk **Simpan ke Perangkat**.
6. Perangkat berbunyi **2× pendek** tanda berhasil disimpan.
7. Aktifkan **Bluetooth** ponsel (dan/atau Hotspot ponsel), tunggu **3–5 detik**, lalu ketuk **Cari & Hubungkan** di tab **Jaringan**.

Untuk pemakaian harian selanjutnya, cukup aktifkan **Bluetooth ponsel** di dekat motor — Autora terhubung otomatis.

---

## 3. Mengenal 5 Menu Aplikasi

| Tab | Fungsi Utama |
| :--- | :--- |
| **Kokpit** | Kendali utama motor (tombol tengah 1-tombol, `MODE AMAN`, `MODE NORMAL`, `CARI MOTOR`, `PANASKAN`, `KEYLESS`), pantauan **Tegangan Aki & Suhu**, kartu **Lokasi Parkir GPS** (tersimpan otomatis saat dikunci & terpisah dari mobil), bar **`KEAMANAN & SISTEM`**, serta **3 Gaya Kokpit Motor**. |
| **Garasi** | Kelola multi-kendaraan, foto profil, pelat nomor, dan **Kode Perangkat**. |
| **Jaringan** | Status koneksi **Bluetooth & Wi-Fi**, tombol **Cari & Hubungkan**, **Bangunkan Wi-Fi** (3 menit untuk Hotspot/pembaruan), **Pasangkan Perangkat**, dan **Atur Ulang Koneksi**. |
| **Setelan** | 3 bagian: **Perangkat**, **Keamanan**, dan **Tampilan**. |
| **Panduan** | **Panduan** pemakaian dan **Tentang** (versi aplikasi, **Periksa Pembaruan**, **Perbarui Perangkat Lunak Kendaraan**, kontak resmi). |

> **Arti Warna Abu-Abu Saat Belum Terhubung:**  
> Saat motor **offline**, seluruh menu yang memerlukan koneksi ke perangkat motor (seperti *Keyless*, *Remote*, *Anti-Begal*, *PIN Darurat*, *Kunci Ponsel*, *Starter & Pompa*, *Kalibrasi Tegangan Aki*, tombol Wi-Fi di **Jaringan**, dan **Perbarui Perangkat Lunak Kendaraan**) tampil **abu-abu dan nonaktif**. Sakelar perangkat tampil posisi mati agar tidak membingungkan.  
> **Setelan Ponsel** (tab **Tampilan**, **Kunci Aplikasi**, **Sidik Jari**, **Catatan Kejadian**, **Garasi**, **Cari & Hubungkan**, dan **Perbarui Aplikasi**) **tetap aktif normal**.

### Tampilan & Pintasan
- **3 Gaya Kokpit Motor:** ubah di `Setelan → Tampilan → Gaya Kokpit Motor` (lengkap dengan pilihan tema gelap/terang).
- **Widget & Panel Notifikasi:** kontrol cepat langsung dari layar utama atau panel notifikasi ponsel tanpa membuka aplikasi.
- **Lokasi Parkir GPS:** simpan titik parkir motor secara terpisah dari mobil dan buka navigasi langsung lewat Google Maps.

---

## 4. Cara Pakai Sehari-hari

### A. Tombol Tengah 1-Tombol (di Kokpit)
1. **Ketuk 1×** → **`KONTAK ON`**.
2. **Tekan & tahan** → **`STARTER`** (starter otomatis terputus begitu mesin terbaca hidup dari tegangan aki).
3. **Ketuk 1× lagi** (atau tahan ±1 detik saat mesin hidup) → **`KONTAK OFF`** dan mesin mati.

> Kontak yang dibiarkan menyala tanpa mesin hidup selama **2 menit** otomatis dimatikan agar aki tidak tekor.

### B. Mode Normal vs Mode Aman
| Mode | Bunyi & Sein | Cara Kerja |
| :--- | :--- | :--- |
| **Mode Normal** | 2× pendek + kedip sein | Kunci kontak asli dan tombol starter stang bekerja **100% normal**. |
| **Mode Aman** | 1× pendek + kedip sein | Kunci kontak fisik **diblokir total**. Jika dipaksa ON: **sirene 10 detik + lampu hazard** dan peringatan masuk ke ponsel. Jika dibuka ke Mode Normal tanpa menyalakan kontak selama **45 detik**, motor otomatis mengunci kembali. |

**Handover Aman:** jika Anda menghidupkan motor lewat aplikasi lalu baterai ponsel hampir habis, putar **kunci kontak fisik ke ON** (minimal 1,5 detik setelah mesin hidup). Kendali berpindah aman ke kunci fisik (1× bip).

### C. Mode Senyap, Cari Motor & Mode Bengkel
- **Mode Senyap** (`Kokpit → KEAMANAN & SISTEM`): mematikan bip konfirmasi saja; **kedip sein dan sirene alarm darurat tetap menyala**.
- **Cari Motor**: **3×3 bip pendek + kedip sein** (jeda 3 detik).
- **Mode Bengkel** (`Kokpit → KEAMANAN & SISTEM`): dipakai saat servis/cuci motor; otomatis mati setelah **4 jam** kontak OFF.

### D. Pemanasan Mesin (`PANASKAN`)
- Pilih durasi **30 detik s.d. 10 menit** (bawaan **3 menit**). Penghitungan berjalan di dalam perangkat motor.
- Bila **Uji Standar Samping** sudah lulus dan standar samping turun, mesin dan kontak dimatikan otomatis saat waktu selesai.
- Selama standar samping naik (misalnya motor dipakai melaju), mesin tetap menyala aman.

---

## 5. Keyless Motor & Uji Standar Samping Otomatis

Buka **`Setelan → Perangkat → Keyless Motor → Mode Keyless`**:

| Pilihan | Saat Ponsel Mendekat | Saat Ponsel Menjauh |
| :--- | :--- | :--- |
| **Mati** | Tidak ada reaksi (manual lewat aplikasi, remote, atau kunci fisik) | Tidak ada reaksi |
| **Buka Mode Aman** | Motor membuka Mode Aman saja (mesin tetap mati) | Motor mengunci kembali ke Mode Aman |
| **Buka dan Nyalakan** | Motor langsung membuka & **menyalakan mesin** | Buzzer **4 detik** → melepas bypass standar samping (mesin mati & terkunci jika standar samping turun; tetap hidup saat melaju) |

- Pada pilihan **Buka dan Nyalakan**, bila motor sebelumnya dikunci manual, saat ponsel kembali motor **tetap langsung membuka dan menyalakan mesin**.
- **Standar samping naik** (saat melaju) = mesin **tidak pernah dimatikan karena jarak**.
- **Standar tengah:** mesin tetap menyala & aplikasi memberi pemberitahuan.
- **Terbuka tapi tidak dipakai:** mengunci kembali setelah **45 detik**.
- **Jarak Keyless:** atur di `Setelan → Perangkat → Jarak Keyless` (tampil saat aktif) → berdiri di titik ideal membawa ponsel → ketuk **Kalibrasi Otomatis (3 dtk)** (atau geser *Lebih Dekat* / *Lebih Jauh*).
- **Jangan** aktifkan **Buka dan Nyalakan** di garasi tertutup atau di dalam rumah.

### Uji Standar Samping (Otomatis Terbaca Tegangan Aki)
1. Parkir di tempat terbuka, gigi netral, **turunkan standar samping**.
2. Hidupkan mesin dari aplikasi hingga langsam.
3. Dalam 3 menit, ketuk **`Setelan → Perangkat → Mesin Mati Otomatis → Mulai`**.
4. Jangan memutar gas atau menyentuh motor selama **±15 detik**.
5. Karena modul ESP32-C3 membaca tegangan aki secara langsung, hasil uji (**Lulus / Belum**) terdeteksi **otomatis**.

---

## 6. Remote Fisik 4 Tombol (433 MHz)

| Tombol | Tekan 1× Singkat | Tekan & Tahan (±2,4 detik) | Kombinasi Khusus |
| :--- | :--- | :--- | :--- |
| **1 — Kunci** | Masuk **Mode Aman** (ditolak saat mesin hidup) | Kunci Mode Aman + **Mode Hemat Daya** (kontak OFF) | **2× cepat** saat mesin hidup = sirene 10 detik (mesin tidak diputus) |
| **2 — Buka** | Masuk **Mode Normal** | **Bangunkan Wi-Fi** (1× panjang) | — |
| **3 — Cari Motor** | **Cari Motor** (3×3 bip + kedip sein) | — | — |
| **4 — Mesin** | — | **Hidupkan / Matikan Mesin**. *Jangan ditahan saat motor melaju.* | **3× cepat + tahan ke-4 (±2,4 detik)** saat Mode Normal & kontak OFF = **Mode Setelan Awal** (4× pendek) |

### Jenis, Registrasi & Izin Remote
- **Remote Terenkripsi** (kartu 16 karakter): kode selalu berubah, aman dari penyalinan sinyal, bisa dipakai tanpa ponsel.
- **Remote Biasa** (mis. Sonoff): tanpa kartu kunci; setelah **PIN Darurat** dibuat, wajib bersama ponsel kecuali Anda mengubah izinnya.
- Masing-masing jenis menampung **2 remote** (**Utama** & **Cadangan**).
- Daftarkan atau hapus di **`Setelan → Perangkat → Remote`** (syarat: terhubung, Mode Normal, kontak OFF).
- Opsi **Boleh tanpa ponsel** hanya memiliki **2 pilihan** (tanpa opsi waktu):
  - **`Wajib ponsel`**: tombol Buka dan Mesin hanya bekerja saat ponsel Anda dekat (Kunci dan Cari selalu bekerja).
  - **`Tanpa ponsel`**: remote bekerja mandiri untuk membuka, menghidupkan, dan membawa kendaraan tanpa ponsel Anda di dekatnya.
- Matikan sakelar **Remote Fisik** untuk memblokir semua remote.

---

## 7. Keamanan Berlapis

### A. Kunci Aplikasi & Sidik Jari (`Setelan → Keamanan`)
- **PIN 4 digit**, **Pola 3×3**, dan/atau **Keamanan Bawaan Ponsel** (salah 5× → terkunci 30 detik).
- **Hidupkan Motor via Sidik Jari** di bagian `KUNCI APLIKASI` (tombol kontak & mesin tersembunyi saat mesin mati).

### B. Kunci Ponsel (Anti-Kloning)
- Modul mengunci otomatis ke **Ponsel Utama** (maksimal **2 ponsel: Utama & Cadangan**). Kode Perangkat saja ditolak oleh ponsel lain di **Bluetooth maupun Wi-Fi**.
- Ganti Ponsel Utama / tambah Cadangan lewat **`Setelan → Keamanan → Kunci Ponsel (Anti-Kloning)`** dari Ponsel Utama (**60 detik**), atau via **PIN Darurat Tombol Starter** di motor (**3 menit**).

### C. Anti-Begal & Kunci Tertinggal (`Setelan → Keamanan`)
- Koneksi Bluetooth/Wi-Fi hilang saat mesin hidup (**10 / 15 / 20 detik**, bawaan **15 detik**) → peringatan cepat, lalu **sirene + lampu hazard** menyala dan motor langsung terkunci permanen begitu kontak dimatikan.
- **Mesin tidak pernah diputus di tengah jalan** demi keselamatan berkendara.
- Bila sirene berbunyi saat Anda berkendara, **segera menepi** lalu hubungkan ponsel atau masukkan PIN Darurat.
- Motor ditinggal tanpa dikunci di Mode Normal otomatis mengunci dalam **1 menit**.

### D. PIN Darurat Tombol Starter
1. Atur **4 digit (angka 1–5)** di **`Setelan → Keamanan → PIN Darurat Tombol Starter`**.
2. Darurat (Mode Aman & kontak OFF): tahan tombol starter stang **4 detik** (1× bunyi panjang) → ketuk 4 digit PIN Anda.
3. Salah 3× → terkunci **5 menit → 15 menit → 60 menit** (tetap tersimpan walau aki dicabut).

### E. Sensor Getar & Starter Fisik 3× Klik
- **Sensor Getar:** jeda siaga 2,5 detik, filter 2 tahap anti-angin; nyala/mati di `Kokpit → KEAMANAN & SISTEM`, sensitivitas di `Setelan → Keamanan`.
- **Starter Fisik 3× Klik:** saat ponsel dekat (±1–4 m) di Mode Aman → tekan starter **3× cepat** (2× bip, kontak ON) → tunggu ±1 detik → **tahan starter** untuk menghidupkan mesin. Matikan & kunci: **2× ketuk lalu tahan ±1 detik** (auto-lock 60 detik bila tidak distarter).

---

## 8. Mode Hemat Daya, Wi-Fi On-Demand & Perawatan Aki

### A. Mode Hemat Daya (Bluetooth Tetap Aktif)
- **Aktifkan:** `Kokpit → KEAMANAN & SISTEM → Hemat Daya` atau tahan **Tombol 1 Remote ±2,4 detik** (kontak OFF).
- **Bangunkan:** **cukup mendekat dengan Bluetooth ponsel aktif** (otomatis terhubung!), atau tahan **Tombol 2 Remote ±2,4 detik**.
- **Wi-Fi Hemat Otomatis:** saat tidak memakai Hotspot selama **10 menit**, Wi-Fi modul tidur sendiri sementara Bluetooth tetap bekerja. Saat butuh Hotspot/pembaruan perangkat lunak, ketuk **`Jaringan → Bangunkan Wi-Fi`** (aktif selama **3 menit**).

### B. Pemantauan Aki, Suhu & Kalibrasi Tegangan Aki
Modul ESP32-C3 memantau kondisi kelistrikan secara otomatis:
- **Aki lemah:** peringatan saat tegangan **< 11,6 V** (ditahan 15 detik agar tidak salah picu saat starter).
- **Pengisian berlebih (kiprok):** peringatan saat mesin hidup di atas **14,8 V**.
- **Suhu modul tinggi:** peringatan di atas **80 °C** *(peringatan saja, mesin tetap normal)*.
- **Tegangan Starter:** riwayat 5 kali starter terakhir; muncul peringatan *"Aki melemah"* jika rata-rata 3 starter terakhir di bawah **9,6 V**.
- **Kalibrasi Tegangan Aki:** ukur kutub aki dengan avometer saat mesin mati. Jika angka di aplikasi berbeda tipis, sesuaikan di **`Setelan → Perangkat → Opsi Teknisi & Diagnostik → Kalibrasi Tegangan Aki`** (rentang **`−0,50 V` s.d. `+0,50 V`**).

### C. Setelan Starter & Pompa + Diagnostik
- **Setelan Starter & Pompa** (`Setelan → Perangkat → Opsi Teknisi & Diagnostik`): jeda pompa `0–4 detik` (bawaan 2,5 detik), durasi starter `0,4–2,5 detik` (bawaan 1,0 detik), pendinginan dinamo **5 detik** setelah 3× starter beruntun.
- **Diagnostik:** lihat **Diagnosis Pintar** (rangkuman kondisi aki, pembatasan baterai ponsel, saran perbaikan), kejadian alarm terakhir, dan riwayat nyala ulang perangkat.

### D. Pembaruan Nirkabel & Proteksi Aki
- Buka **`Panduan → Tentang → Periksa Pembaruan`** (internet diperlukan untuk mengunduh pembaruan aplikasi).
- Untuk memperbarui perangkat motor: pastikan **terhubung**, **Mode Normal**, dan **kontak OFF** → ketuk **Perbarui Perangkat Lunak Kendaraan**.
- **Proteksi Aki:** pembaruan otomatis **ditunda jika tegangan aki di bawah 11,6 V** agar modul tetap aman.

---

## 9. Ganti Ponsel atau Ganti Hotspot

- **Ponsel Utama masih ada:** `Setelan → Keamanan → Kunci Ponsel (Anti-Kloning)` (jendela **60 detik**).
- **Ponsel Utama hilang:** masukkan **PIN Darurat Tombol Starter** di motor (jendela **3 menit**).
- **Ubah Nama/Sandi Hotspot:** `Jaringan → Pasangkan Perangkat → Atur Ulang Koneksi` *(butuh koneksi Hotspot, Mode Normal, kontak OFF)*, atau tekan **Tombol 4 Remote 3× cepat + tahan ke-4 (±2,4 detik)** → bunyi **4× pendek**, lalu ulangi **Bagian 2**.

---

## 10. Kamus Cepat Bunyi Buzzer & Lampu Sein

| Pola Bunyi | Arti |
| :--- | :--- |
| **1× pendek + sein** | Kunci Mode Aman / Kontak / Starter / Siap rekam remote |
| **2× pendek + sein** | Buka Mode Normal / Terhubung / Kontak nyala (3× klik) / Remote atau Hotspot tersimpan |
| **3× pendek** | 3× klik ditolak (ponsel jauh) / Masuk Mode Hemat Daya / Pembaruan selesai |
| **1× panjang** | Koneksi terputus / Mati & kunci (2× ketuk tahan) / Bangun Wi-Fi / Semua remote dihapus |
| **3×3 pendek + sein** | Cari Motor |
| **4× pendek** | Masuk Mode Setelan Awal (`Autora_Setup_XXXX`) |
| **Bip cepat (4 detik)** | Peringatan ponsel terputus atau menjauh saat kontak/mesin ON |
| **Sirene 10 detik + hazard** | **ALARM!** Kunci kontak dipaksa ON atau getaran terdeteksi |

---

## 11. Solusi Kendala Sehari-hari (FAQ)

| Kendala | Penyebab & Solusi |
| :--- | :--- |
| **Tidak terhubung lewat Bluetooth** | Pastikan Bluetooth & izin *Perangkat di Sekitar* aktif, dan tidak menekan *Paksa berhenti*. Ketuk **Cari & Hubungkan** di tab **Jaringan**. |
| **Wi-Fi modul tampak mati** | Normal — Wi-Fi tidur otomatis setelah 10 menit tanpa Hotspot agar aki hemat (Bluetooth tetap aktif). Ketuk **Bangunkan Wi-Fi** di tab **Jaringan** jika perlu Hotspot/pembaruan. |
| **Pembaruan perangkat lunak ditunda** | Pastikan tegangan aki **≥ 11,6 V**, posisi **Mode Normal**, dan **kontak OFF**. |
| **Angka voltase beda tipis dari avometer** | Atur offset di `Setelan → Perangkat → Opsi Teknisi & Diagnostik → Kalibrasi Tegangan Aki`. |
| **Menu di Setelan tampil abu-abu** | Motor belum terhubung. Semua setelan milik motor otomatis dikunci abu-abu saat offline; **Setelan Ponsel** tetap normal. |
| **3× klik starter stang bunyi 3× pendek** | Ponsel pemilik terlalu jauh (> 4 m) atau Bluetooth/Hotspot ponsel belum aktif. |
| **Sensor getar terlalu sensitif** | Turunkan **Sensitivitas Sensor Getar** di `Setelan → Keamanan` atau matikan di `Kokpit → KEAMANAN & SISTEM`. |

---

## 12. Peringatan Keselamatan

- **Jangan** melepas aki, mematikan ponsel, atau menutup aplikasi saat pembaruan perangkat lunak berlangsung.
- **Jangan** memakai **Mode Keyless: Buka dan Nyalakan** di garasi tertutup atau di dalam rumah.
- **Jangan** menahan **Tombol 4 Remote** saat motor sedang melaju.
- Simpan **Kode Perangkat** dan **Remote Fisik** di tempat aman terpisah dari kendaraan.

---

## 13. Dukungan Resmi

- **Pengembang:** Ahmad Nurdin (**SaramaByteCraft — Autora**)
- **WhatsApp:** https://wa.me/62811361414
- **Telegram:** https://t.me/SaramaByteCraft
- **Email:** codersgabut@gmail.com
