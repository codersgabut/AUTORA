# Buku Petunjuk Pengguna — Autora Mobil (Modul Bluetooth + Wi-Fi ESP32-C3)

**Sistem Keamanan, Kunci Sentral & Kendali Pintar Mobil — 100% Offline**  
*Aplikasi Android `v2.10.1` • Firmware Mobil ESP32-C3 `v3.0.42`*

---

## Selamat Datang

Terima kasih telah menggunakan **Autora Mobil (Modul Bluetooth + Wi-Fi ESP32-C3)**. Perangkat ini menghadirkan kenyamanan keyless mobil modern dan proteksi **True Immobilizer** secara **100% offline** — tanpa kuota internet, tanpa server luar, dan tanpa biaya langganan.

### Apa Saja yang Dikendalikan Modul Mobil?
- **8 Jalur Kelistrikan & Kunci Sentral:** Kontak (`IG1`), `IG2 / AC`, `ACC / Audio`, Starter, Buka Pintu, Kunci Pintu, Sirene, dan Lampu Sein.
- **True Immobilizer:** memutus jalur pompa bahan bakar/ECU saat mobil terkunci atau saat kabel kontak di-jumper paksa.
- **Sensor Lengkap:** Pintu, Rem Kaki, Rem Tangan/Netral, Sensor Getar, Tegangan Aki, dan Suhu Modul.
- **Koneksi Ganda:** **Bluetooth 5.0 (`Autora_XXXX`)** untuk pemakaian harian super hemat aki + **Wi-Fi Hotspot 2,4 GHz** untuk jalur cadangan dan pembaruan perangkat lunak.

---

## 1. Persiapan Ponsel Sebelum Memakai

- Ponsel Android minimal **Android 8.0 (Oreo)** dengan aplikasi **Autora `v2.10.1`** terpasang.
- Aktifkan **Bluetooth** (dan izin *Perangkat di Sekitar* / *Lokasi*). Siapkan juga **Hotspot 2,4 GHz** untuk pemasangan awal atau pembaruan perangkat lunak.
- **Kecualikan Autora dari Penghemat Baterai** (izinkan berjalan di latar belakang) dan **jangan menekan "Paksa berhenti"** agar sambungan otomatis & Anti-Begal bekerja penuh.

---

## 2. Pemasangan Pertama Kali

Langkah ini cukup dilakukan **1 kali** saat pertama kali memakai unit baru.

1. Pastikan aki mobil terpasang. Modul memancarkan Wi-Fi sementara bernama **`Car_Setup_XXXX`** *(menutup otomatis setelah 10 menit bila tidak dipakai)*.
2. Di ponsel, buka **Setelan Wi-Fi ponsel** → sambungkan ke **`Car_Setup_XXXX`**:
   - Masukkan **sandi dari stiker/kartu** (atau **Kode Perangkat / Serial Number** unit).
   - Bila muncul pesan *"Wi-Fi tidak memiliki akses internet"*, pilih **Tetap Terhubung**.
3. Buka aplikasi **Autora** → tab **Jaringan** → **Pasangkan Perangkat**.
4. Ketuk **Cek Perangkat** agar Kode Perangkat terisi otomatis (atau atur 6–20 huruf/angka tanpa spasi). **Simpan kode ini di rumah, jangan di dalam mobil.**
5. Masukkan **Nama Hotspot Ponsel** dan **Sandi Hotspot Ponsel**, lalu ketuk **Simpan ke Perangkat**.
6. Perangkat berbunyi **2× pendek** tanda berhasil disimpan.
7. Buka tab **Garasi**, lengkapi profil mobil Anda termasuk pilihan **Transmisi Kendaraan (Matik / Manual)** agar pengaman *Start Jarak Jauh* sesuai.
8. Aktifkan **Bluetooth** (dan/atau Hotspot), lalu ketuk **Cari & Hubungkan** di tab **Jaringan**.

Untuk pemakaian harian selanjutnya, cukup aktifkan **Bluetooth ponsel** saat mendekati mobil.

---

## 3. Mengenal 5 Menu Aplikasi

| Tab | Fungsi Utama |
| :--- | :--- |
| **Kokpit** | Kendali utama mobil: `BUKA PINTU`, `KUNCI PINTU`, `ACC / AUDIO`, `KONTAK`, tombol tengah **`MESIN`**, `PANASKAN`, `CARI MOBIL` / **`HENTIKAN`** (saat sirene bunyi), bar **`KEAMANAN & SISTEM`**, kartu **Lokasi Parkir GPS**, serta **7 Gaya Kokpit Mobil**. |
| **Garasi** | Kelola multi-kendaraan, foto, pelat nomor, pilihan transmisi (**Matik / Manual**), dan **Kode Perangkat**. |
| **Jaringan** | Status koneksi **Bluetooth & Wi-Fi**, **Cari & Hubungkan**, **Bangunkan Wi-Fi** / **Matikan Wi-Fi**, **Pasangkan Perangkat**, dan **Atur Ulang Koneksi**. |
| **Setelan** | 3 bagian: **Perangkat**, **Keamanan**, dan **Tampilan**. |
| **Panduan** | **Panduan** pemakaian dan **Tentang** (versi aplikasi, **Periksa Pembaruan**, **Perbarui Perangkat Lunak Kendaraan**, kontak resmi). |

> **Arti Warna Abu-Abu Saat Belum Terhubung:**  
> Saat mobil **belum terhubung**, semua setelan yang membutuhkan koneksi ke modul mobil (*Auto Buka / Kunci*, *Jarak Auto Buka*, *Kunci Otomatis Rem*, *ACC Tetap Hidup*, *Pengingat Servis*, *Remote*, *Anti-Begal*, *Start Jarak Jauh*, *Alarm Rem Parkir*, *PIN Darurat*, *Kunci Ponsel*, *Starter & Pompa*, *Kalibrasi Tegangan Aki*, tombol Wi-Fi di **Jaringan**, dan **Perbarui Perangkat Lunak Kendaraan**) otomatis tampil **abu-abu dan nonaktif**. Sakelar perangkat juga tampil posisi mati.  
> **Setelan Ponsel** (tab **Tampilan**, **Kunci Aplikasi**, **Sidik Jari**, **Catatan Kejadian**, **Garasi**, **Cari & Hubungkan**, dan **Perbarui Aplikasi**) **tetap aktif normal**.

---

## 4. Kontrol Harian Mobil

### A. Menghidupkan & Mematikan Mesin
- **1-Langkah (Cepat):** tahan tombol **`MESIN`** di tengah kokpit selama **1 detik** untuk menghidupkan mesin, dan tahan lagi untuk mematikan *(rem tangan wajib aktif)*.
- **Bertahap:** ketuk **`KONTAK`**, lalu tekan & tahan **`STARTER`** hingga mesin hidup (starter berhenti otomatis begitu mesin terbaca hidup).
- **Saat mobil melaju (rem tangan turun):** mematikan mesin lewat tombol fisik Start/Stop wajib **tahan 2 detik** agar aman dari sentuhan tidak sengaja.
- **Kunci putar asli vs jarak jauh:** mesin yang dihidupkan lewat tombol start, remote, atau aplikasi **harus dimatikan lewat salah satunya** (bukan dari kunci putar).
- **Mati Otomatis Saat Idle:**
  - **`KONTAK` tanpa mesin hidup:** mati otomatis setelah **3 menit**.
  - **`ACC / AUDIO` saja:** mati otomatis setelah **20 menit**.
  - **Batas Keamanan Mesin 30 Menit:** mesin yang dihidupkan dari tombol 4 remote atau aplikasi mati sendiri setelah **30 menit** bila rem tangan masih aktif dan belum ada yang mengemudi *(terdengar **3× bip peringatan** 1 menit sebelumnya)*.

### B. Pemanasan Mesin (`PANASKAN`)
- Pilih durasi **1–15 menit** (bawaan **10 menit**).
- Mesin mati otomatis saat waktu habis — **batal otomatis** bila pedal rem diinjak atau rem tangan dilepas untuk berkendara.
- **PERINGATAN KERAS:** jangan pernah menghidupkan mesin dari jarak jauh atau memakai **Panaskan** di garasi tertutup.

### C. Mode Senyap, Cari Mobil & Mode Bengkel
- **Mode Senyap** (`Kokpit → KEAMANAN & SISTEM`): mematikan bunyi bip konfirmasi saja; **kedip sein dan sirene alarm darurat tetap menyala**.
- **Cari Mobil**: **3×3 bip pendek + kedip sein**. Jika sirene sedang berbunyi, tombol berubah menjadi **`HENTIKAN`**.
- **Mode Bengkel** (`Kokpit → KEAMANAN & SISTEM`): aktifkan saat servis atau cuci mobil agar mobil bisa dinyalakan normal tanpa ponsel/remote; otomatis mati setelah **4 jam** mesin OFF.

---

## 5. Fitur Kenyamanan OEM Mobil (`Setelan → Perangkat`)

### A. Auto Buka / Kunci & Jarak Auto Buka
- **Mendekat:** pintu terbuka otomatis. *(Pintu yang Anda kunci sendiri secara manual tidak dibuka oleh jarak.)*
- **Menjauh:** pintu mengunci otomatis. Bila masih ada **pintu yang belum rapat**, mobil berbunyi **3×** dan aplikasi memberi tahu bahwa mobil belum terkunci.
- **Jarak Auto Buka** *(tampil saat aktif; bawaan: Dekat)*: berdiri di jarak ideal sambil membawa ponsel di tempat biasa → ketuk **Kalibrasi**, atau geser **Lebih Dekat** / **Lebih Jauh**.

### B. Kunci Otomatis Rem
- Setelah mesin hidup, pintu terkunci otomatis pada **injakan rem pertama** *(bila ada pintu belum rapat, terdengar **3× bip peringatan** dan penguncian menunggu hingga pintu tertutup)*.
- Saat mesin dimatikan, pintu **terbuka otomatis ±1 detik** kemudian.
- Jika Anda membuka kunci sendiri saat mesin hidup, mobil tidak menguncinya lagi sampai ada pintu yang dibuka.
- Mobil yang dikunci dari luar saat mesin hidup tetap terkunci saat mesin dimatikan.

### C. ACC Tetap Hidup
- Setelah mesin dimatikan oleh pengemudi, radio/audio tetap menyala hingga **pintu dibuka** (paling lama **10 menit**).

### D. Buka Kunci Saat Rem Tangan *(di `Opsi Teknisi & Diagnostik`)*
- Bawaan **Mati**. Jika aktif, menarik rem tangan selama **1 detik** akan membuka kunci pintu sementara mesin tetap hidup.
- **Peringatan:** **jangan** aktifkan bila kabel rem tangan disambungkan ke switch posisi **Netral** pada mobil matik.

### E. Pengingat Servis
- Hitungan otomatis berdasarkan jam mesin hidup: pilih **100**, **250**, atau **500 jam** (bawaan Nonaktif).
- Setelah servis selesai, buka baris tersebut lalu ketuk **Servis Selesai**.

---

## 6. Remote Fisik 4 Tombol (433 MHz)

| Tombol | Tekan 1× Singkat | Tekan & Tahan (±2 detik) | Kombinasi Khusus |
| :--- | :--- | :--- | :--- |
| **1 — Kunci** | Kunci pintu + aktifkan **Mode Aman** | — | — |
| **2 — Buka** | Buka pintu + **Mode Normal** | — | — |
| **3 — Cari Mobil** | **Cari Mobil** (3×3 bip + kedip sein) | — | — |
| **4 — Mesin** | — | **Hidupkan / Matikan Mesin** *(wajib rem tangan aktif)* | **3× cepat + tahan ke-4 (±2 detik)** saat Mode Normal & mesin mati = **Mode Setelan Awal** (`Car_Setup_XXXX`) |

### Jenis, Registrasi & Izin Remote
- **Remote Terenkripsi** (kartu **16 karakter**): kode berubah setiap ditekan, aman dari penyalinan sinyal, bisa menggantikan ponsel.
- **Remote Biasa** (mis. Sonoff): tanpa kartu kunci; setelah **PIN Darurat** dibuat, ia hanya bekerja saat ponsel Anda dekat (bisa diubah).
- Kapasitas: **2 remote per jenis** (**Utama** & **Cadangan**).
- Daftar / hapus di **`Setelan → Perangkat → Remote`** (syarat: terhubung, Mode Normal, mesin OFF).
- Opsi **Boleh tanpa ponsel**: *Tanpa ponsel, selalu*, *Tanpa ponsel sementara* (6 jam / 1 hari / 3 hari — setelah PIN Darurat dibuat), atau *Wajib dengan ponsel*.
- Matikan sakelar **Remote Fisik** untuk memblokir sementara semua remote.

---

## 7. Keamanan Berlapis Mobil

### A. True Immobilizer & Peringatan Kontak Paksa
- Memutus jalur pompa bahan bakar/ECU saat **Mode Aman** atau saat terdeteksi sabotase kabel kontak (**`KONTAK PAKSA!`**).
- Kunci putar asli dan tombol start hanya menyalakan mesin bila ponsel pemilik dekat, mobil dibuka dengan remote, atau **PIN Darurat** dimasukkan.
- **Kunci Otomatis Tanpa Ponsel:** mobil yang ditinggal tanpa ponsel terkunci otomatis setelah **2 menit**. Jika Anda hanya membawa **remote**, alarm dan pemutus mesin aktif otomatis tetapi **pintu tidak dikunci** agar remote tidak terkunci di dalam mobil.

### B. Anti-Begal Bertahap (3 Tahap) (`Setelan → Keamanan`)
Aktif bila **pintu dibuka saat mesin hidup, lalu ponsel pemilik hilang**:
- **Tahap 1 (0–30 detik):** bip peringatan di dalam mobil.
- **Tahap 2 (30–60 detik):** **sirene + lampu hazard penuh**.
- **Tahap 3:** mobil terkunci saat berhenti (rem tangan/Netral aktif **≥ 3 detik**). Bila Anda mengaktifkan opsi **Matikan Mesin Saat Dirampas**, bahan bakar diputus sambil **kontak tetap ON selama 60 detik** agar setir (power steering) dan rem tetap ringan saat Anda menepi.
- *Catatan:* ponsel yang sudah mati lebih dari 2 menit sebelum pintu dibuka tidak memicu Anti-Begal. Utamakan keselamatan jiwa — jangan melawan bila terjadi perampasan.

### C. Start Jarak Jauh & Alarm Rem Parkir (`Setelan → Keamanan`)
- **Start Jarak Jauh:** izin menghidupkan mesin dari aplikasi atau remote *(rem tangan wajib aktif)*. **Khusus mobil manual:** matikan fitur ini bila kabel rem tangan belum diseri dengan switch **Netral**, agar mobil tidak melompat saat gigi masuk.
- **Alarm Rem Parkir** *(opsional)*: membunyikan sirene jika pedal rem diinjak saat mobil terkunci *(ada jeda **1,5 detik** agar Anda tetap sempat masuk mode PIN Darurat)*.

### D. Sensor Pintu & Sensor Getar
- **Pintu dibuka paksa saat terkunci:** langsung membunyikan **sirene 35 detik** + hazard + notifikasi ke ponsel.
- **Sensor Getar:** benturan ke-1 memberi **2 bunyi pendek** peringatan; benturan ke-2 dalam **10 detik** memicu **sirene penuh 35 detik** (maksimal 3 siklus per sesi kunci agar aki tidak tekor).
- Matikan/nyalakan sementara Sensor Getar di **`Kokpit → KEAMANAN & SISTEM`** (atur sensitivitas di `Setelan → Keamanan`).

### E. PIN Darurat Tombol Start
Jika ponsel habis baterai saat mobil di **Mode Aman**:
1. Atur PIN **4 digit (angka 1–5)** sejak awal di **`Setelan → Keamanan → PIN Darurat Tombol Start`**.
2. Cara pakai darurat: **injak pedal rem + tahan Tombol Start 3 detik** hingga **1× bunyi panjang**.
3. **Lepas pedal rem**, lalu ketuk 4 digit PIN Anda (jeda antar digit maks 1,4 detik; batas diam 25 detik).
4. **Salah 3× berturut-turut** mengunci input PIN selama **5 menit → 15 menit → 60 menit** (tidak hilang walau aki dicabut).

### F. Kunci Aplikasi, Kunci Ponsel (Anti-Kloning), Peminjaman & PIN Tamu
- **Kunci Aplikasi (`Setelan → Keamanan`):** PIN 4 digit, Pola 3×3, Keamanan Bawaan Ponsel, dan **Hidupkan Mobil via Sidik Jari** (salah 5× → terkunci 30 detik).
- **Kunci Ponsel (Anti-Kloning):** mengunci otomatis ke **Ponsel Utama** (maksimal **2 ponsel: Utama & Cadangan**). Ganti/tambah lewat Ponsel Utama (**60 detik**) atau lewat **PIN Darurat Tombol Start** di mobil (**3 menit**).
- **Mode Peminjaman** & **PIN Tamu** (6 jam / 1 hari / 3 hari): aman saat mobil dipinjam keluarga/teman tanpa memicu Anti-Begal.

---

## 8. Hemat Aki Otomatis, Kalibrasi Aki & Perawatan

- **Hemat Daya Otomatis:** modul menurunkan daya Bluetooth & Wi-Fi sendiri saat mobil diparkir (**tidak perlu menekan tombol Hemat Daya**). Proteksi aki otomatis aktif di bawah **11,4 V** dan pulih di **12,0 V**.
- **Pemantauan Aki & Suhu Real-Time:**
  - **Aki lemah:** peringatan di bawah **11,6 V**.
  - **Pengisian aki lemah:** saat mesin hidup tetapi tegangan di bawah **12,5 V selama 3 menit** → bunyi 2× panjang + notifikasi *(periksa aki/alternator)*.
  - **Pengisian berlebih:** peringatan di atas **14,8 V**.
  - **Suhu modul tinggi:** peringatan di atas **80 °C** *(mesin tetap berjalan normal)*.
  - **Tegangan Starter:** riwayat 5 kali starter terakhir; peringatan *"Aki melemah"* jika rata-rata di bawah **9,6 V**.
- **Kalibrasi Tegangan Aki:** bandingkan angka di aplikasi dengan avometer saat mesin mati. Jika selisih tipis, sesuaikan di **`Setelan → Perangkat → Opsi Teknisi & Diagnostik → Kalibrasi Tegangan Aki`** (`−0,50 V` s.d. `+0,50 V`).
- **Setelan Starter & Pompa:** sesuaikan jeda pompa (`0–4 detik`) dan durasi starter (`0,4–2,5 detik`), lengkap dengan pendinginan dinamo **5 detik** setelah 3× starter beruntun.
- **Pembaruan Nirkabel:** buka **`Panduan → Tentang → Periksa Pembaruan`** untuk aplikasi, dan **Perbarui Perangkat Lunak Kendaraan** saat **terhubung, Mode Normal, dan mesin OFF**. Pembaruan **ditunda otomatis jika aki di bawah 11,6 V**.

---

## 9. Ganti Ponsel atau Ganti Hotspot

- **Ponsel Utama masih ada:** `Setelan → Keamanan → Kunci Ponsel (Anti-Kloning)` (**60 detik**).
- **Ponsel Utama hilang:** masukkan **PIN Darurat Tombol Start** di mobil (**3 menit**).
- **Ganti Nama/Sandi Hotspot:**
  1. Lewat aplikasi (terhubung Hotspot, Mode Normal, mesin OFF): **`Jaringan → Pasangkan Perangkat → Atur Ulang Koneksi`**.
  2. Tanpa aplikasi: tekan **Tombol 4 Remote 3× cepat + tahan ke-4 (±2 detik)** saat Mode Normal & mesin OFF → **`Car_Setup_XXXX`** aktif 10 menit → ulangi **Bagian 2**.

---

## 10. Kamus Cepat Bunyi Sirene / Buzzer & Sein

| Pola Bunyi | Arti |
| :--- | :--- |
| **1× pendek + sein** | Kunci pintu / Mode Aman |
| **2× pendek + sein** | Buka pintu / Mode Normal / Terhubung / Setelan tersimpan |
| **3× pendek** | Peringatan pintu belum rapat (saat menjauh / rem diinjak) / 1 menit sebelum batas 30 menit mesin |
| **1× panjang** | Siap input PIN Darurat / Koneksi terputus / Semua remote dihapus |
| **2× panjang** | Peringatan pengisian aki lemah (saat mesin hidup < 12,5 V) |
| **3×3 pendek + sein** | Cari Mobil |
| **4× pendek** | Masuk Mode Setelan Awal (`Car_Setup_XXXX`) |
| **Bip terus-menerus** | Anti-Begal Tahap 1 (peringatan awal sebelum sirene) |
| **Sirene penuh (35 detik) + hazard** | **ALARM!** Pintu dibuka paksa, benturan ke-2, rem diinjak (jika aktif), atau Anti-Begal Tahap 2 |

---

## 11. Solusi Kendala Sehari-hari (FAQ)

| Kendala | Penyebab & Solusi |
| :--- | :--- |
| **Start dari aplikasi/remote ditolak** | Pastikan **rem tangan aktif**, **Start Jarak Jauh** menyala di `Setelan → Keamanan`, dan mobil dalam **Mode Normal**. |
| **Pintu tidak terbuka otomatis saat mendekat** | Jarak bawaan disetel **Dekat**. Buka `Setelan → Perangkat → Jarak Auto Buka`, pilih **Lebih Jauh** atau lakukan **Kalibrasi**. Pastikan pintu sebelumnya tidak dikunci manual. |
| **Pintu tidak terkunci saat menjauh** | Cek apakah ada pintu yang belum rapat (mobil berbunyi 3×) atau Anda hanya membawa remote (sengaja tidak mengunci pintu agar remote tidak tertinggal di dalam). |
| **Menu di Setelan tampil abu-abu** | Mobil belum terhubung. Semua setelan milik mobil otomatis terkunci abu-abu saat offline; **Setelan Ponsel** tetap aktif normal. |
| **Pembaruan perangkat lunak ditunda** | Pastikan aki **≥ 11,6 V**, **Mode Normal**, dan **mesin OFF**. |
| **Muncul peringatan *"Pengisian lemah"*** | Periksa alternator/kiprok & kondisi aki di bengkel. |
| **Peringatan *"KONTAK PAKSA!"*** | Ada upaya menghidupkan kontak tanpa izin. Periksa kondisi mobil segera. |

---

## 12. Peringatan Keselamatan

- **Jangan** menghidupkan mesin jarak jauh atau **Panaskan** di garasi tertutup (gas buang beracun).
- **Mobil manual:** selalu pastikan gigi **Netral** dan **rem tangan aktif** sebelum memakai *Start Jarak Jauh*.
- **Jangan** melepas aki, mematikan ponsel, atau menutup aplikasi saat pembaruan perangkat lunak berlangsung.
- Simpan **Kode Perangkat** dan **Remote Fisik** di tempat aman terpisah dari mobil.

---

## 13. Dukungan Resmi

- **Pengembang:** Ahmad Nurdin (**SaramaByteCraft — Autora**)
- **WhatsApp:** https://wa.me/62811361414
- **Telegram:** https://t.me/SaramaByteCraft
- **Email:** codersgabut@gmail.com
