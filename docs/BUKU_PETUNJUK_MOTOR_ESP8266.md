# Buku Petunjuk Pengguna — Autora Motor (Modul Wi-Fi ESP8266)

**Sistem Keamanan & Kendali Pintar Sepeda Motor — Koneksi Wi-Fi Hotspot Lokal**  
*Aplikasi Android `v2.10.1` • Firmware Motor ESP8266 `v3.1.11`*

---

## Selamat Datang

Terima kasih telah menggunakan **Autora Motor (Modul Wi-Fi ESP8266)**. Perangkat ini membuat motor Anda memiliki keamanan anti-maling berlapis dan kendali pintar **100% offline** (tanpa kuota internet, tanpa server luar, dan tanpa biaya langganan).

### Ciri Khas Modul Wi-Fi (ESP8266)
- Terhubung langsung ke **Hotspot ponsel (Wi-Fi 2,4 GHz)** dengan respons cepat dua arah.
- **Tanpa Bluetooth** — jadi pastikan Hotspot ponsel aktif saat memakai aplikasi atau Keyless.
- **Tanpa sensor tegangan aki & suhu modul otomatis** (fitur *Kalibrasi Tegangan Aki* tidak tersedia di modul ini; tersedia di versi ESP32-C3).
- Dilengkapi **Mode Hemat Daya** khusus agar aki tetap awet saat motor diparkir lama.

### 4 Cara Mengendalikan Motor Anda
1. **Aplikasi Android Autora** (via Hotspot ponsel lokal)
2. **Remote Fisik 4 Tombol (433 MHz)** (bisa membuka, menghidupkan, dan dibawa jalan meski ponsel mati)
3. **Tombol Starter Stang 3× Klik** (pengganti cepat tanpa perlu mengeluarkan ponsel)
4. **Kunci Kontak Asli Motor** (berfungsi 100% normal di Mode Normal, plus *Handover Aman* saat berkendara)

---

## 1. Persiapan Ponsel Sebelum Memakai

Pastikan setelan ponsel berikut sudah siap:
- Ponsel Android minimal **Android 8.0 (Oreo)** dengan aplikasi **Autora `v2.10.1`** terpasang.
- **Pita Hotspot ponsel disetel ke 2,4 GHz** (wajib — pilih *2,4 GHz* / *Maksimalkan Kompatibilitas*, karena modul ini tidak mendukung 5 GHz).
- Matikan fitur *"Matikan Hotspot otomatis saat tidak ada perangkat terhubung"* di Setelan ponsel.
- **Kecualikan Autora dari Penghemat Baterai** (izinkan berjalan di latar belakang) dan **jangan menekan "Paksa berhenti"** agar sambungan otomatis & Anti-Begal bekerja normal.
- Siapkan **Remote Fisik 4 Tombol (433 MHz)** bila paket Anda menyertakannya.

---

## 2. Pemasangan Pertama Kali

Langkah ini cukup dilakukan **1 kali** saat pertama kali memakai unit baru (atau setelah mengganti ponsel/Hotspot).

1. Pastikan aki motor terpasang dan daya perangkat menyala. Perangkat baru otomatis memancarkan Wi-Fi bernama **`Autora_Setup_XXXX`** (unit lama: `Bikora_Setup_XXXX`).
   > Wi-Fi *Mode Setelan Awal* akan **menutup otomatis setelah 10 menit** jika tidak ada yang terhubung. Bila sudah tertutup, lepas-pasang daya perangkat untuk unit baru.
2. Di ponsel, buka **Setelan Wi-Fi ponsel** → sambungkan ke **`Autora_Setup_XXXX`**:
   - Masukkan **sandi dari stiker/kartu** (atau **Kode Perangkat / Serial Number** unit). Pada unit tanpa stiker terkunci, sandi bawaannya tertera pada panduan kotak.
   - Jika muncul pemberitahuan *"Wi-Fi tidak memiliki akses internet"*, pilih **Tetap Terhubung**.
3. Buka aplikasi **Autora** → ketuk tab **Jaringan** → **Pasangkan Perangkat**.
4. Ketuk **Cek Perangkat** agar Kode Perangkat terdeteksi otomatis. Anda boleh memakai kode bawaan atau mengubahnya (6–20 huruf/angka tanpa spasi). **Catat dan simpan kode ini di rumah, jangan di motor.**
5. Masukkan **Nama Hotspot Ponsel** dan **Sandi Hotspot Ponsel** (minimal 8 karakter, perhatikan huruf besar/kecil), lalu ketuk **Simpan ke Perangkat**.
6. Perangkat berbunyi **2× pendek** tanda berhasil disimpan.
7. Matikan Wi-Fi ponsel, nyalakan **Hotspot ponsel**, tunggu **3–5 detik**, lalu ketuk **Cari & Hubungkan** di tab **Jaringan**.

Untuk hari-hari berikutnya, cukup nyalakan Hotspot ponsel di dekat motor — Autora akan terhubung sendiri dalam beberapa detik.

---

## 3. Mengenal 5 Menu Aplikasi

Aplikasi Autora memiliki 5 tab utama yang seragam dan mudah dipahami:

| Tab | Fungsi Utama |
| :--- | :--- |
| **Kokpit** | Layar utama kendali motor: tombol tengah 1-tombol, `MODE AMAN`, `MODE NORMAL`, `CARI MOTOR`, `PANASKAN`, `KEYLESS`, kartu **Lokasi Parkir GPS**, bar **`KEAMANAN & SISTEM`**, serta pilihan **7 Gaya Kokpit Motor**. |
| **Garasi** | Kelola satu atau beberapa kendaraan: tambah/ubah profil, foto, pelat nomor, dan **Kode Perangkat**. Kode Perangkat hanya diisi atau diubah di sini. |
| **Jaringan** | Status sambungan Hotspot ponsel, tombol **Cari & Hubungkan**, **Pasangkan Perangkat**, dan **Atur Ulang Koneksi**. |
| **Setelan** | Dibagi 3 bagian: **Perangkat**, **Keamanan**, dan **Tampilan**. |
| **Panduan** | Berisi 2 halaman: **Panduan** (ringkasan penggunaan) dan **Tentang** (versi aplikasi, **Periksa Pembaruan**, **Perbarui Perangkat Lunak Kendaraan**, dan kontak resmi). |

> **Arti Warna Abu-Abu Saat Belum Terhubung:**  
> Saat motor **belum terhubung**, semua setelan yang membutuhkan koneksi ke perangkat motor (seperti *Keyless*, *Remote*, *Anti-Begal*, *PIN Darurat*, *Kunci Ponsel*, *Starter & Pompa*, tombol **Atur Ulang Koneksi**, dan **Perbarui Perangkat Lunak Kendaraan**) otomatis tampil **abu-abu dan terkunci**. Sakelar perangkat juga tampil dalam posisi mati agar tidak membingungkan.  
> Sementara itu, **Setelan Ponsel** (tab **Tampilan**, **Kunci Aplikasi**, **Sidik Jari**, **Catatan Kejadian**, **Garasi**, **Cari & Hubungkan**, dan **Perbarui Aplikasi**) **tetap aktif dan normal**.

### Fitur Kenyamanan Tambahan di Kokpit
- **7 Gaya Kokpit Motor:** Ketuk ikon palet di kokpit atau buka `Setelan → Tampilan → Gaya Kokpit Motor`. Anda juga bisa memasang foto latar dari galeri ponsel.
- **Mode Stang:** Tampilan tombol ekstra besar untuk dipakai saat ponsel di stang atau memakai sarung tangan (layar tetap menyala, tombol penting dilindungi tahan 1 detik).
- **Tombol Melayang, Widget & Pintasan Panel Notifikasi:** Kontrol cepat dari luar aplikasi (aktif dari ikon header kokpit atau `Setelan → Tampilan`).
- **Lokasi Parkir GPS:** Simpan titik parkir dengan 1 ketukan, lalu buka petunjuk arah di Google Maps.

---

## 4. Cara Pakai Sehari-hari

### A. Tombol Tengah 1-Tombol (di Kokpit)
1. **Ketuk 1×** → **`KONTAK ON`** (kelistrikan menyala).
2. **Tekan & tahan** → **`STARTER`** hingga mesin hidup, lalu lepas.
3. **Ketuk 1× lagi** (atau tahan ±1 detik saat mesin hidup) → **`KONTAK OFF`** dan mesin mati.

> Jika kontak dibiarkan menyala tanpa mesin hidup selama **2 menit**, perangkat otomatis mematikannya agar aki tidak tekor.

### B. Mode Normal vs Mode Aman
| Mode | Bunyi | Cara Kerja |
| :--- | :--- | :--- |
| **Mode Normal** | 2× pendek | Kunci kontak asli dan tombol starter stang berfungsi **100% seperti standar pabrik**. Motor tetap bisa dipakai walau ponsel tidak dibawa. |
| **Mode Aman** | 1× pendek | Kunci kontak fisik **diblokir total**. Jika kunci diputar paksa ke ON, **sirene berbunyi 10 detik** dan peringatan masuk ke ponsel. Jika motor dibuka ke Mode Normal tetapi kontak tidak dinyalakan dalam **45 detik**, motor otomatis mengunci kembali ke Mode Aman. |

**Handover Aman Saat Berkendara:**  
Jika Anda menghidupkan motor dari aplikasi lalu baterai ponsel hampir habis di jalan, cukup **putar kunci kontak fisik ke ON** (minimal 1,5 detik setelah mesin hidup). Perangkat memberi **1× bip** tanda kendali pindah ke kunci fisik, sehingga motor tetap menyala aman meski ponsel mati.

### C. Mode Senyap, Cari Motor & Mode Bengkel
- **Mode Senyap** (`Kokpit → KEAMANAN & SISTEM`): mematikan bunyi bip konfirmasi agar tidak mengganggu sekitar. **Sirene alarm darurat tetap berbunyi otomatis** bila ada bahaya.
- **Cari Motor**: membunyikan isyarat lokasi **3×3 bip pendek** (jeda 3 detik) agar motor mudah ditemukan di parkiran.
- **Mode Bengkel** (`Kokpit → KEAMANAN & SISTEM`): aktifkan saat servis atau cuci motor agar bisa dinyalakan dengan kunci fisik tanpa ponsel/remote. Otomatis mati sendiri setelah **4 jam** kontak OFF.

### D. Pemanasan Mesin (`PANASKAN`)
- Pilih durasi pemanasan dari **30 detik hingga 10 menit** (bawaan **3 menit**).
- Penghitungan waktu berjalan **di dalam perangkat motor**, jadi tetap lanjut walau ponsel menjauh atau aplikasi ditutup.
- Setelah **Uji Standar Samping** lulus dan standar samping turun, mesin mati otomatis saat waktu habis.
- **Catatan khusus modul Wi-Fi (ESP8266):** setelah mesin dimatikan otomatis karena timer selesai atau ditinggal menjauh, **kontak tetap ON** — aplikasi akan mengingatkan Anda untuk mematikannya.

---

## 5. Keyless Motor & Uji Standar Samping

Buka **`Setelan → Perangkat → Keyless Motor → Mode Keyless`** dan pilih salah satu:

| Pilihan | Saat Ponsel Mendekat | Saat Ponsel Menjauh |
| :--- | :--- | :--- |
| **Nonaktif** | Tidak ada reaksi otomatis | Tidak ada reaksi otomatis |
| **Buka Kunci Saja** | Motor membuka ke Mode Normal (mesin tetap mati) | Motor mengunci ke Mode Aman |
| **Buka & Hidupkan Mesin** | Motor membuka kunci **lalu menyalakan mesin** (1× tiap kedatangan) | Motor berbunyi 5 detik, lalu mesin mati *(bila standar samping turun)* dan terkunci |

- **Jika Anda mengunci motor sendiri** (lewat aplikasi/remote), saat kembali motor **hanya membuka kunci** — mesin tidak ikut menyala.
- **Aman saat berkendara:** selama standar samping **naik** (misalnya sedang melaju), mesin **tidak pernah dimatikan karena jarak**.
- **Standar tengah:** jika motor sedang di standar tengah (standar samping naik), mesin tetap hidup saat waktu habis dan aplikasi memberi peringatan.
- **Terbuka tapi tidak dipakai:** terkunci lagi setelah **45 detik**. Supaya tidak buka-tutup sendiri saat ponsel masih di rumah, motor baru terbuka otomatis lagi setelah Anda benar-benar menjauh dan terputus (atau ≥ 5 menit).
- **Kalibrasi Jarak Keyless:** buka `Setelan → Perangkat → Jarak Keyless` (tampil saat Keyless aktif), berdiri di jarak ideal sambil membawa ponsel di saku/tempat biasa, lalu ketuk **Kalibrasi**. Gunakan **Lebih Dekat** / **Lebih Jauh** bila perlu.
- **Peringatan Keselamatan:** **jangan** memakai *Buka & Hidupkan Mesin* jika motor diparkir di garasi tertutup atau di dalam rumah.

### Uji Standar Samping (Lakukan 1× Setelah Pemasangan)
Agar motor aman mematikan mesin saat ditinggal menjauh atau selesai **Pemanasan Mesin**:
1. Parkir di tempat terbuka, posisi gigi netral, **turunkan standar samping**.
2. Hidupkan mesin dari aplikasi dan tunggu mesin langsam.
3. Dalam 3 menit setelah mesin menyala, buka **`Setelan → Perangkat → Mesin Mati Otomatis → Mulai`**.
4. Jangan memutar gas atau menyentuh motor selama sekitar **15 detik** — mesin seharusnya langsung mati.
5. **Khusus modul Wi-Fi (ESP8266):** karena modul ini tidak membaca tegangan aki, aplikasi akan menanyakan *"Apakah mesin motor langsung mati saat standar samping turun?"*. Jawab jujur sesuai hasil di motor.

---

## 6. Remote Fisik 4 Tombol (433 MHz)

| Tombol | Tekan 1× Singkat | Tekan & Tahan (±2,4 detik) | Kombinasi Khusus |
| :--- | :--- | :--- | :--- |
| **1 — Kunci** | Masuk **Mode Aman** (ditolak saat mesin hidup) | Kunci Mode Aman + masuk **Mode Hemat Daya** (saat kontak OFF) | **2× cepat** saat mesin hidup = sirene darurat 10 detik (mesin tidak diputus) |
| **2 — Buka** | Masuk **Mode Normal** | **Bangunkan Wi-Fi** dari Mode Hemat Daya (1× panjang) | — |
| **3 — Cari Motor** | **Cari Motor** (3×3 bip pendek, tetap bekerja di Mode Hemat) | — | — |
| **4 — Mesin** | — | **Hidupkan / Matikan Mesin**. *Jangan ditahan saat motor melaju.* | **3× cepat + tahan ke-4 (±2,4 detik)** saat Mode Normal & kontak OFF = **Mode Setelan Awal** (4× pendek) |

### Dua Jenis Remote (Maksimal 2 Remote per Jenis: Utama & Cadangan)
| Jenis | Ciri Fisik | Keamanan & Penggunaan Tanpa Ponsel |
| :--- | :--- | :--- |
| **Remote Terenkripsi** | Dilengkapi **kartu berisi 16 karakter** | Kode berubah setiap ditekan (tidak bisa disalin). Bisa menggantikan ponsel. |
| **Remote Biasa** | Tanpa kartu kunci (mis. Sonoff) | Sinyal tetap bisa disalin orang lain, jadi setelah **PIN Darurat** dibuat, ia hanya membuka/menghidupkan motor saat ponsel Anda dekat (bisa diubah). |

### Cara Daftarkan & Hapus Remote
1. Pastikan motor **terhubung**, dalam **Mode Normal**, dan **kontak OFF**.
2. Buka **`Setelan → Perangkat → Remote`**.
3. Pilih **Remote Terenkripsi** (ketik 16 karakter dari kartu) atau **Remote Biasa**, lalu pilih slot **Utama** atau **Cadangan**.
4. Tekan ke-4 tombol remote sesuai panduan di layar (1× bip = tombol terbaca, 2× pendek = tersimpan).
5. **Remote hilang?** Ketuk slot remote tersebut → **Hapus remote ini** (remote satunya tetap aktif).
6. **Blokir sementara semua remote:** matikan sakelar **Remote Fisik** di `Setelan → Perangkat → Remote`.
7. **Atur izin tanpa ponsel:** pilih *Tanpa ponsel, selalu*, *Tanpa ponsel sementara* (6 jam / 1 hari / 3 hari — tampil setelah PIN Darurat aktif), atau *Wajib dengan ponsel* (paling aman).

---

## 7. Keamanan Berlapis

### A. Kunci Aplikasi & Sidik Jari (`Setelan → Keamanan`)
- Aktifkan **Kunci Aplikasi** dengan **PIN 4 digit**, **Pola 3×3**, dan/atau **Keamanan Bawaan Ponsel**.
- Atur **Jeda Kunci Otomatis** (*Langsung / 15 detik / 30 detik / 1 menit*).
- Salah memasukkan PIN/Pola **5× berturut-turut** mengunci layar selama **30 detik**.
- Tersedia juga **Hidupkan Motor via Sidik Jari** di bagian `KUNCI APLIKASI` (tombol kontak & mesin disembunyikan saat mesin mati hingga sidik jari cocok).
- Saat Kunci Aplikasi aktif, Widget, Panel Notifikasi, dan Tombol Melayang tidak bisa menghidupkan motor atau membuka kunci (hanya tombol darurat kunci/matikan yang bisa).

### B. Kunci Ponsel (Anti-Kloning)
- Modul otomatis mengunci ke **Ponsel Utama** saat pemasangan pertama (**maksimal 2 ponsel: Utama & Cadangan**).
- Meski orang lain tahu Kode Perangkat Anda, ponsel mereka **ditolak otomatis** oleh motor.
- Untuk mengganti Ponsel Utama atau menambah Ponsel Cadangan, buka **`Setelan → Keamanan → Kunci Ponsel (Anti-Kloning)`** dari Ponsel Utama (jendela terbuka **60 detik**).
- Bila Ponsel Utama hilang, masukkan **PIN Darurat Tombol Starter** di motor untuk membuka jendela ganti ponsel selama **3 menit**.

### C. Anti-Begal & Kunci Tertinggal (`Setelan → Keamanan`)
- Jika koneksi ponsel hilang saat mesin hidup (**10 / 15 / 20 detik**, bawaan **15 detik**): peringatan bunyi cepat 4 detik terakhir, lalu sirene menyala dan motor terkunci begitu kontak dimatikan.
- **Matikan Mesin Saat Dirampas** (bawaan **Mati**): bila diaktifkan (30 detik / 1 / 2 / 3 menit setelah sirene), mesin otomatis diputus. *Uji dulu di tempat sepi.*
- **Jika sirene berbunyi saat Anda sendiri yang berkendara, segera menepi.** Sambungkan kembali ponsel atau matikan kontak lalu masukkan **PIN Darurat**.
- Motor yang ditinggal tanpa dikunci di Mode Normal otomatis mengunci kembali setelah **1 menit** tanpa ponsel.
- *Catatan keselamatan:* bila terjadi perampasan, utamakan keselamatan jiwa Anda — jangan melawan.

### D. Mode Peminjaman & PIN Tamu (`Setelan → Keamanan`)
- **Mode Peminjaman** (6 jam / 1 hari / 3 hari): aktifkan saat motor dipinjam orang lain agar Anti-Begal tidak menyala saat peminjam menjauh dari Anda.
- **PIN Tamu** (6 jam / 1 hari / 3 hari): buat PIN sementara agar peminjam bisa membuka kunci; hangus otomatis saat waktunya habis.

### E. PIN Darurat Tombol Starter (`Setelan → Keamanan`)
Berguna jika ponsel mati baterai atau tertinggal saat motor di **Mode Aman**:
1. Atur PIN **4 digit (angka 1–5)** sejak awal di `Setelan → Keamanan → PIN Darurat Tombol Starter`.
2. Cara pakai darurat: pastikan kontak OFF, **tahan tombol starter stang 4 detik** hingga terdengar **1× bunyi panjang**.
3. Ketuk 4 digit PIN Anda satu per satu (misal digit `3` = ketuk 3× lalu tunggu sebentar).
4. **Salah 3× berturut-turut** mengunci input PIN selama **5 menit → 15 menit → 60 menit** (tidak terhapus walau aki dicabut).

### F. Sensor Getar Anti-Maling
- Siaga otomatis **2,5 detik** setelah masuk Mode Aman (tetap aktif saat Mode Hemat Daya).
- Menggunakan filter anti-angin & anti-senggolan ringan (butuh getaran berulang sebelum membunyikan sirene 10 detik + notifikasi).
- Nyalakan/matikan sementara di **`Kokpit → KEAMANAN & SISTEM → Sensor Getar`** (mematikan perlu verifikasi pemilik). Atur kepekaannya di **`Setelan → Keamanan → Sensitivitas Sensor Getar`**.

### G. Starter Fisik 3× Klik (Tanpa Buka Ponsel)
Saat motor di **Mode Aman** dan ponsel (dengan Hotspot aktif) ada di dekat motor (±1–4 meter):
1. Tekan tombol starter stang **3× cepat** → terdengar **2× bip pendek**, kontak menyala. *(Ditolak 3× bip pendek jika ponsel jauh.)*
2. Tunggu ±1 detik hingga pompa injeksi siap, lalu **tahan tombol starter** sampai mesin hidup.
3. Saat mesin hidup, ketukan singkat 1×/2×/3× **tidak memutar dinamo starter** (aman untuk gigi starter).
4. Untuk mematikan mesin & mengunci kembali: tekan tombol starter **2× ketuk lalu tahan ±1 detik** (1× bunyi panjang). Di aplikasi, tahan `KONTAK OFF` atau `MODE AMAN` ±1 detik.
5. Jika dalam **60 detik** setelah 3× klik motor tidak distarter, kontak mati & motor terkunci kembali.

---

## 8. Mode Hemat Daya / Hemat Aki (Khusus ESP8266)

Gunakan saat motor akan diparkir lama agar aki tetap awet. Saat aktif, **Wi-Fi modul dimatikan**, namun **Mode Aman, Alarm Kunci Paksa, Sensor Getar, dan Remote 433 MHz tetap aktif**.

- **Cara Mengaktifkan (kontak harus OFF):**
  1. Ketuk **`Kokpit → KEAMANAN & SISTEM → Hemat Daya`**, **atau**
  2. Tahan **Tombol 1 Remote** selama **±2,4 detik** (bunyi **3× pendek**).
- **Cara Membangunkan Wi-Fi:**
  1. **Putar kunci kontak ke ON**, atau **tekan tombol starter 1×** → tunggu ponsel terhubung *(motor tetap terkunci; bila ponsel tidak datang dalam 10 menit, modul kembali hemat daya)*, **atau**
  2. Tahan **Tombol 2 Remote** selama **±2,4 detik** (bunyi **1× panjang**).
- **Hemat Otomatis:** saat parkir lama tanpa ponsel, jeda pencarian Hotspot naik bertahap (12 detik setelah 1 jam, 18 detik setelah 2 jam, dan **60 detik setelah 12 jam**). Ponsel tetap bisa tersambung sendiri paling lama sekitar 1–2 menit.

---

## 9. Ganti Ponsel atau Ganti Hotspot

- **Ponsel Utama masih ada:** buka **`Setelan → Keamanan → Kunci Ponsel (Anti-Kloning)`** di Ponsel Utama → izinkan ganti ponsel (**60 detik**) → hubungkan dari ponsel baru memakai Kode Perangkat.
- **Ponsel Utama hilang:** masukkan **PIN Darurat Tombol Starter** di motor (jendela terbuka **3 menit**) → hubungkan dari ponsel baru.
- **Hanya ingin mengganti Nama/Sandi Hotspot:**
  1. Di aplikasi (Mode Normal & kontak OFF): **`Jaringan → Pasangkan Perangkat → Atur Ulang Koneksi`**.
  2. Tanpa aplikasi: di Mode Normal & kontak OFF, tekan **Tombol 4 Remote 3× cepat lalu tahan ke-4 (±2,5 detik)** → bunyi **4× pendek**.
  3. Jaringan **`Autora_Setup_XXXX`** aktif lagi selama 10 menit → ulangi **Bagian 2**.

---

## 10. Setelan Teknisi & Pembaruan Nirkabel

- **Setelan Starter & Pompa** (`Setelan → Perangkat → Opsi Teknisi & Diagnostik`):
  - **Jeda Pompa Bensin:** `0 detik` untuk karburator, bawaan `2,5 detik` untuk injeksi (0–4 detik).
  - **Durasi Starter:** bawaan `1,0 detik` (0,4–2,5 detik; bisa dikecilkan ke 0,5–0,7 detik untuk starter halus/ACG).
  - **Pendinginan Dinamo:** otomatis jeda **5 detik** setelah **3× starter berturut-turut** dalam 20 detik.
- **Pembaruan Aplikasi & Perangkat Lunak Kendaraan** (`Panduan → Tentang`):
  - Ketuk **Periksa Pembaruan** (butuh internet) → **Perbarui Aplikasi** jika ada versi baru.
  - Untuk memperbarui perangkat motor: pastikan **terhubung**, **Mode Normal**, dan **kontak OFF** → ketuk **Perbarui Perangkat Lunak Kendaraan**. Jangan mematikan daya atau menutup aplikasi selama proses berlangsung.

---

## 11. Kamus Cepat Bunyi Buzzer

| Pola Bunyi | Arti |
| :--- | :--- |
| **1× pendek** | Kunci Mode Aman / Kontak / Starter / Siap rekam remote |
| **2× pendek** | Buka Mode Normal / Hotspot terhubung / Kontak nyala (3× klik) / Remote atau Hotspot tersimpan |
| **3× pendek** | 3× klik ditolak (ponsel jauh) / Masuk Mode Hemat Daya / Pembaruan selesai |
| **1× panjang** | Hotspot terputus / Mati & kunci (2× ketuk tahan) / Bangun dari Mode Hemat / Semua kode remote dihapus |
| **3×3 pendek** *(jeda 3 dtk)* | Cari Motor |
| **4× pendek** | Masuk Mode Setelan Awal (`Autora_Setup_XXXX` aktif) |
| **Bip cepat (4–5 detik)** | Peringatan ponsel terputus atau Anda menjauh saat kontak/mesin ON |
| **Sirene 10 detik** | **ALARM!** Kunci kontak dipaksa ON atau getaran terdeteksi di Mode Aman |

---

## 12. Solusi Kendala Sehari-hari (FAQ)

| Kendala | Penyebab & Solusi |
| :--- | :--- |
| **Motor tidak mau tersambung ke Hotspot** | Pastikan pita Hotspot **2,4 GHz**, Nama & Sandi sama persis (besar/kecil huruf), lalu ketuk **Cari & Hubungkan** di tab **Jaringan**. Jika motor sedang Mode Hemat Daya, putar kunci kontak ke ON sekali atau tahan Tombol 2 Remote ±2,4 detik. |
| **Wi-Fi `Autora_Setup_XXXX` tidak muncul** | Mode Setelan Awal menutup otomatis setelah 10 menit. Lepas-pasang daya (unit baru) atau tekan Tombol 4 Remote 3× cepat + tahan ke-4 (Mode Normal & kontak OFF). |
| **Menu di Setelan tampil abu-abu** | Motor belum terhubung. Semua setelan milik motor otomatis dikunci abu-abu saat offline; **Setelan Ponsel** tetap aktif normal. |
| **3× klik starter stang berbunyi 3× pendek** | Ponsel pemilik di luar jangkauan (> 4 m) atau Hotspot belum aktif. Dekatkan ponsel lalu ulangi 3× klik cepat. |
| **Sensor getar terlalu sensitif** | Turunkan **Sensitivitas Sensor Getar** di `Setelan → Keamanan`, atau matikan sementara di `Kokpit → KEAMANAN & SISTEM`. Untuk setelan mekanis, teknisi dapat memutar trimpot biru pada sensor getar perlahan. |
| **Tombol Hemat Daya ditolak** | Matikan kontak dan mesin terlebih dahulu. |
| **Muncul *"Terkunci sementara 20 detik"*** | Kode Perangkat salah dimasukkan 6× berturut-turut. Tunggu 20 detik lalu periksa ulang kodenya di tab **Garasi**. |
| **Baterai ponsel habis di jalan** | Putar kunci kontak asli ke ON (*Handover Aman*) agar mesin tetap hidup. |

---

## 13. Peringatan Keselamatan

- **Jangan** melepas aki, mematikan ponsel, atau menutup aplikasi saat pembaruan perangkat lunak berlangsung.
- **Jangan** mengaktifkan *Keyless Buka & Hidupkan Mesin* di garasi tertutup atau di dalam rumah.
- **Jangan** menahan **Tombol 4 Remote** saat motor sedang melaju.
- Gunakan **Mode Stang** saat berkendara dengan ponsel terpasang di stang.
- Simpan **Kode Perangkat** dan **Remote Fisik** di tempat aman terpisah dari kendaraan.

---

## 14. Dukungan Resmi

- **Pengembang:** Ahmad Nurdin (**SaramaByteCraft — Autora**)
- **WhatsApp:** https://wa.me/62811361414
- **Telegram:** https://t.me/SaramaByteCraft
- **Email:** codersgabut@gmail.com
