# Buku Panduan Pengguna — Autora SmartKey

**Sistem Keamanan & Kendali Pintar Motor dan Mobil**  
*Aplikasi Android `v2.7.20` • Motor ESP8266 `v3.1.10` • Motor ESP32-C3 `v3.0.45` • Mobil `v3.0.41`*

---

## Selamat Datang

Terima kasih telah memilih **Autora SmartKey**. Produk ini mengubah sepeda motor Anda menjadi kendaraan dengan **keamanan anti-maling berlapis** dan **kendali pintar lokal (100% offline)** tanpa biaya langganan, tanpa server cloud, dan tanpa kuota internet.

Motor Anda dapat dikendalikan dengan 4 cara yang saling melengkapi:
1. **Aplikasi Android Autora** (via Hotspot ponsel lokal — respons instan 2 arah)
2. **Remote Fisik 4 Tombol (433 MHz)** (menggantikan ponsel: membuka, menghidupkan, dan dibawa jalan walau ponsel mati)
3. **Tombol Starter Stang 3x Klik** (fitur SmartKey terproteksi saat Mode Aman)
4. **Kunci Kontak Asli Motor** (berfungsi 100% standar pabrik di Mode Normal)

---

## 1. Persiapan Sebelum Menggunakan

Pastikan Anda sudah menyiapkan:
- Ponsel Android minimal **Android 8.0 (Oreo)** ke atas dengan aplikasi **Autora** terpasang.
- **Hotspot ponsel pada frekuensi 2.4 GHz** (wajib aktifkan opsi *2.4 GHz* / *Maksimalkan Kompatibilitas*, karena perangkat ESP8266 bekerja di 2.4 GHz).
- Disarankan menonaktifkan opsi *"Matikan Hotspot otomatis saat tidak ada perangkat terhubung"* pada pengaturan ponsel Anda agar motor cepat tersambung kembali.
- **Remote Fisik 4 Tombol (433 MHz)** jika paket Anda menyertakannya (sangat disarankan untuk cadangan darurat dan fitur Mode Hemat Aki).

---

## 2. Pemasangan Awal (Hubungkan Motor ke Hotspot Ponsel)

Langkah ini cukup dilakukan **1 kali saja** saat pertama kali memakai unit baru (atau saat Anda mengganti ponsel/Hotspot).

1. **Nyalakan daya perangkat motor** (aki motor terpasang). Perangkat baru akan memancarkan Wi-Fi sementara bernama **`Autora_Setup_XXXX`** (motor) atau **`Car_Setup_XXXX`** (mobil). Unit lama: `Bikora_Setup_XXXX` / `Moto_Setup_XXXX`.
   > **Catatan Keamanan:** Demi keamanan & hemat aki, Wi-Fi Setup akan menutup otomatis jika tidak ada perangkat tersambung selama **10 menit**. Jika sudah tertutup, matikan lalu nyalakan ulang daya perangkat (atau lakukan Reset Wi-Fi dari Remote RF bila sudah pernah dipakai).
2. Di ponsel Anda, buka **Pengaturan Wi-Fi** lalu sambungkan ke **`Autora_Setup_XXXX`** / **`Car_Setup_XXXX`**:
   - **Sandi bawaan:** `srmkey1234` *(atau gunakan **Serial Number** yang tertera pada stiker/kartu boks jika unit Anda memakai stiker Serial terkunci)*.
   - Jika ponsel memunculkan pesan *"Wi-Fi tidak memiliki akses internet"*, pilih **Tetap Terhubung**.
3. Buka aplikasi **Autora**, lalu masuk ke menu **Jaringan → Pasangkan Perangkat / Ganti Ponsel**.
4. Ketuk tombol **Cek Perangkat**:
   - **Kode Perangkat (Serial Number)** unit akan terdeteksi dan terisi otomatis di layar.
   - Anda dapat membiarkan kode bawaan tersebut atau menggantinya sesuai keinginan (**6 hingga 20 huruf/angka tanpa spasi**). Catat dan simpan kode ini di tempat aman!
5. Masukkan **Nama Hotspot Ponsel** dan **Sandi Hotspot Ponsel** Anda (minimal 8 karakter untuk WPA2), lalu ketuk **Simpan ke Perangkat**.
6. Perangkat akan berbunyi **2x pendek** sebagai tanda berhasil disimpan.
7. **Selesai!** Sekarang matikan Wi-Fi ponsel, nyalakan **Hotspot ponsel**, tunggu **3–5 detik**, lalu ketuk **Cari & Hubungkan** di menu Jaringan. Untuk hari-hari berikutnya, cukup nyalakan Hotspot ponsel dan aplikasi akan menyambung otomatis.

---

## 3. Mengamankan Aplikasi (Sangat Disarankan)

Agar orang lain yang meminjam ponsel Anda tidak bisa menghidupkan motor atau mengubah setelan:
1. Buka menu **Setelan → Keamanan**.
2. Nyalakan **Kunci Aplikasi**, lalu buat **PIN 4 Digit** dan/atau **Pola (3×3)**.
3. Opsional: aktifkan **Keamanan Bawaan Ponsel** (sidik jari, wajah, atau kunci layar ponsel).
4. Atur **Jeda Kunci Otomatis** (*Langsung / 15 detik / 30 detik / 1 menit*) sesuai kenyamanan.

> **Proteksi Anti-Tebak:** Jika PIN/Pola salah dimasukkan **5 kali berturut-turut**, akses otomatis terkunci selama **30 detik** (tetap berlaku meski aplikasi ditutup paksa).  
> Saat Kunci Aplikasi aktif, **Widget**, **Quick Settings Tile**, dan **Panel Melayang** otomatis memblokir perintah menyalakan motor dan membuka Mode Aman (hanya tombol darurat *Matikan* / *Mode Aman* yang tetap bisa diakses cepat).

---

## 4. Memahami 3 Mode Utama Motor

### A. Mode Normal (UNLOCK) — *2x Bip Pendek*
- **Kunci kontak asli motor** dan **tombol starter stang** bekerja **100% seperti standar pabrik** (switch standar samping asli tetap memutus mesin saat turun).
- Motor tetap bisa dinyalakan dengan kunci fisik meskipun ponsel tidak dibawa atau Wi-Fi dalam Mode Hemat.
- **Fitur Handover Aman Saat Berkendara:**  
  Jika Anda menyalakan motor dari ponsel/Aplikasi lalu di tengah perjalanan baterai ponsel hampir habis, cukup **putar kunci kontak fisik ke posisi ON** (setelah minimal 1,5 detik dari mesin menyala). Kendali otomatis berpindah ke kunci fisik (1x bip), sehingga motor **tetap menyala aman** walau ponsel mati.

### B. Mode Aman (LOCK / Anti-Maling) — *1x Bip Pendek*
- **Kunci kontak fisik diblokir total** — meski lubang kunci dibobol atau diputar paksa ke ON, kelistrikan dan starter tetap mati, lalu **sirene alarm berbunyi 10 detik** dan notifikasi peringatan darurat langsung masuk ke ponsel Anda.
- **Sensor Getar Anti-Maling (HW-072):**
  - Aktif otomatis saat parkir di Mode Aman (termasuk saat Mode Hemat Daya!).
  - Memiliki jeda aktivasi 2,5 detik setelah dikunci agar Anda sempat turun dari motor tanpa memicu alarm.
  - Dilengkapi filter anti-angin dan anti-senggolan halus (butuh getaran nyata/benturan berulang baru membunyikan sirene 10 detik + notifikasi ponsel).
  - Sensor getar dapat dinyalakan/dimatikan sementara lewat *Kokpit → Keamanan & Sistem → Sensor Getar* (misal saat motor diparkir di lokasi ramai/parkir berdesakan). Mematikannya perlu verifikasi pemilik.
- **Fitur SmartKey 3x Klik Starter Stang (Khusus Mode Aman):**
  Ingin menyalakan motor tanpa mengeluarkan ponsel dari saku?
  1. Pastikan Hotspot ponsel aktif dan ponsel berada **dekat motor (±1–4 meter)**.
  2. Tekan tombol starter fisik di stang **3x cepat** → jika ponsel pemilik terdeteksi dekat, kontak langsung menyala (**2x bip pendek**). *(Jika tidak ada ponsel pemilik di dekat motor, ditolak dengan **3x bip pendek**.)*
  3. Tunggu ±1 detik hingga pompa injeksi siap, lalu **tahan tombol starter** sebentar untuk menghidupkan mesin.
  4. Saat mesin sudah hidup, ketukan singkat 1x/2x/3x **tidak akan memutar dinamo starter** (aman untuk gigi starter; tahan lama ≥ 1 detik hanya untuk starter ulang darurat bila mesin mati mendadak).
  5. Untuk mematikan motor & langsung mengunci kembali ke Mode Aman saat mesin hidup, tekan tombol starter stang **2x ketuk lalu tahan ±0,8 detik** (**1x bip panjang**). Di layar aplikasi, tahan tombol **KONTAK OFF** atau **MODE AMAN** ±1 detik saat mesin hidup.
  6. Aturan 4 dan 5 juga berlaku bila motor dinyalakan dari **aplikasi atau remote** (tombol starter: **tahan** untuk memutar, bukan ketuk). Hanya bila dinyalakan dengan **kunci kontak asli**, tombol starter bekerja seperti pabrik dan motor dimatikan lewat kunci.
  > Jika kontak dinyalakan lewat 3x klik tetapi dalam **60 detik** tidak distarter, perangkat otomatis mematikan kontak & mengunci kembali agar aki tidak tekor.

### C. Mode Hemat Daya / Hemat Aki (Sleep) — *3x Bip Pendek*
Gunakan mode ini saat motor akan diparkir lama (misalnya menginap beberapa hari) agar aki motor tetap awet:
- Radio Wi-Fi perangkat **dimatikan total**, namun **Mode Aman, Alarm Kunci Paksa, Sensor Getar, dan Remote Fisik 433 MHz tetap aktif** menjaga motor.
- **2 Cara Masuk Mode Hemat Daya:**
  1. Ketuk tombol **Hemat** di aplikasi Autora *(syarat: kontak mati)*.
  2. Tekan & tahan **Tombol 1 (LOCK)** pada Remote Fisik selama **±2,4 detik** saat kontak mati.
- **Cara Membangunkan Wi-Fi Kembali:**  
  - Perangkat dengan Bluetooth (ESP32-C3): Bluetooth tetap aktif, jadi ponsel tersambung sendiri saat Anda mendekat.
  - Perangkat tanpa Bluetooth (ESP8266): **putar kunci kontak ke ON** atau **tekan tombol starter sekali**, lalu tunggu ponsel tersambung. Motor tetap terkunci. Bila ponsel tidak datang dalam 10 menit, perangkat hemat lagi.
  - Keduanya: tahan **Tombol 2 (UNLOCK)** pada Remote Fisik selama **±2,4 detik**.

> *Catatan:* Saat ditinggal parkir, perangkat juga menghemat aki sendiri. Pada ESP8266, jeda mencari Hotspot naik bertahap menjadi 8, 12, 18, lalu 60 detik setelah 12 jam. Ponsel tetap bisa tersambung sendiri, paling lama sekitar 1–2 menit. Bila nama Hotspot disembunyikan, bisa sampai 30 menit; putar kunci kontak agar lebih cepat.

---

## 5. Panduan Remote Fisik 4 Tombol (433 MHz)

### Fungsi Setiap Tombol

| Tombol | Tekan 1x Singkat | Tekan & Tahan (±2,4 detik) | Kombinasi Khusus |
| :--- | :--- | :--- | :--- |
| **1 — LOCK** | Kunci **Mode Aman** *(1x pendek; ditolak saat mesin hidup)* | Kunci Mode Aman + **Mode Hemat Daya** *(3x pendek, saat kontak mati)* | **2x cepat** saat mesin hidup = sirene 10 detik |
| **2 — UNLOCK** | Buka **Mode Normal** *(2x pendek)* | **Bangunkan Wi-Fi** dari Mode Hemat *(1x panjang)* | — |
| **3 — FINDER** | **Cari Motor** *(3×3 pendek, tetap jalan di Mode Hemat)* | — | — |
| **4 — START/STOP** | — | **Hidupkan / Matikan Mesin**. **Jangan ditahan saat motor melaju**, karena mesin akan mati. Berlaku untuk remote biasa dan remote terenkripsi | **3x cepat (tanpa bunyi) + tahan ke-4 (±2,4 detik)** saat Mode Normal & Kontak OFF = **Reset Wi-Fi / Ganti Ponsel** *(4x pendek)* |

**Di mobil:** Tombol 1 mengunci, Tombol 2 membuka, Tombol 3 Cari Mobil, dan Tombol 4 yang ditahan ±2 detik menghidupkan atau mematikan mesin selama **rem tangan aktif**. Mesin tidak mati sendiri, jadi **jangan menghidupkannya di garasi tertutup**. Bila ingin mati sendiri, pakai **Panaskan** di aplikasi.

**Buka dan kunci otomatis (mobil):**
- Sesudah mesin distarter, pintu terkunci pada **injakan rem pertama**. Bila masih ada pintu terbuka, terkunci pada injakan berikutnya setelah pintu ditutup.
- Saat mesin dimatikan lewat remote, aplikasi, tombol start, atau kunci asli, pintu terbuka otomatis **sekitar 1 detik** kemudian.
- Bila Anda membuka kunci sendiri saat mesin hidup (tombol 2 atau aplikasi), mobil tidak menguncinya lagi sampai ada pintu yang dibuka.
- Mobil yang dikunci dari luar saat mesin hidup tetap terkunci saat mesin dimatikan.
- Bisa dimatikan lewat **Kunci Otomatis Rem** di Setelan.

**Fitur tambahan mobil (perangkat lunak `v3.0.38`).** Tidak perlu perangkat atau kabel baru.
- **Peringatan pintu:** bila rem diinjak saat mesin hidup dan pintu belum rapat, terdengar 3x bip pendek.
- **Buka Kunci Saat Rem Tangan** (bawaan Mati, di *Setelan → Perangkat → Opsi Teknisi & Diagnostik*): rem tangan ditarik 1 detik membuka kunci, mesin tetap hidup. Selama rem tangan ditarik, rem kaki tidak mengunci lagi. Jangan aktifkan bila kabelnya tersambung ke posisi Netral pada mobil matik.
- **ACC Tetap Hidup** (bawaan Mati): sesudah mesin dimatikan oleh pengemudi, radio tetap hidup sampai pintu dibuka, paling lama 10 menit.
- **Peringatan pengisian aki:** bila mesin hidup tetapi tegangan di bawah 12,5 V selama 3 menit, perangkat berbunyi 2x panjang dan aplikasi memberi tahu. Batas ini belum dikalibrasi di mobil asli.
- **Pengingat Servis** (bawaan Nonaktif): ketuk, lalu pilih 100, 250, atau 500 jam mesin di Setelan. Sesudah servis, tekan **Servis Selesai**.

**Dua jenis remote.** Masing-masing bisa 2 buah: **Utama** dan **Cadangan**.

| Jenis | Cirinya | Tanpa ponsel |
| :--- | :--- | :--- |
| **Remote Terenkripsi** (rolling code) | Ada kartu berisi kunci 16 karakter | Bisa. Kodenya berubah terus, jadi tidak bisa disalin |
| **Remote Biasa** (misalnya Sonoff) | Tidak ada kartu kunci | Setelah PIN Darurat dibuat, hanya bekerja saat ponsel Anda dekat, karena sinyalnya bisa disalin orang lain. Bisa diubah |

### Cara Mendaftarkan (Pairing) Remote Fisik Lewat Aplikasi
1. Pastikan motor **terhubung**, dalam **Mode Normal (UNLOCK)**, dan **Kontak OFF**.
2. Buka **Setelan → Perangkat → Remote**, ketuk jenis remote Anda, lalu ketuk **Utama** (verifikasi pemilik terlebih dahulu).
3. **Remote Biasa:** ketuk **Mulai daftarkan**. Bila diminta membuat PIN Darurat, sebaiknya buat. Lalu tekan tiap tombol **2 kali** sesuai petunjuk: Kunci, Buka, Cari, Mesin. Perangkat berbunyi **1x** pada tekan pertama dan **2x pendek** saat tersimpan.
4. **Remote Terenkripsi:** ketik 16 karakter dari kartu, ketuk **Mulai daftarkan**, lalu tekan 4 tombol sesuai petunjuk.
5. Remote kedua: ulangi lewat **Cadangan**.

**Memblokir semua remote sementara:** matikan **Remote Fisik** di *Setelan → Perangkat → Remote*.

**Remote hilang?** Ketuk remote itu, lalu **Hapus remote ini**. Remote yang satunya tetap bekerja.

---

## 6. Fitur Pintar di Aplikasi Autora

**Cara mengubah setelan:** tiap baris menampilkan nilai yang sedang berlaku. Ketuk barisnya untuk membuka pilihan dari bawah layar, lalu ketuk pilihan yang diinginkan. Setelan keamanan meminta verifikasi pemilik setelah Anda memilih. Saat kendaraan tidak terhubung, pilihan tetap bisa dilihat tetapi belum bisa diubah.

### A. Anti-Begal & Kunci Otomatis
- **Ponsel hilang saat mesin hidup** (bawaan 15 detik, bisa 10 atau 20): sirene dan sein menyala, dan motor terkunci begitu kontak dimatikan. Mesin **tidak** diputus di jalan kecuali Anda menyalakannya.
- **Mesin mati otomatis di jalan (bawaan: Mati):** nyalakan di *Setelan → Keamanan → Matikan Mesin Saat Dirampas* (tampil saat Anti-Begal aktif). Pilihannya 30 detik, 1, 2, atau 3 menit setelah sirene. **Uji dulu di tempat sepi**, karena ponsel mati atau aplikasi ditutup paksa juga memicunya pada motor.
- **Bila sirene berbunyi saat Anda sendiri yang berkendara, SEGERA MENEPI.** Hitung mundur batal begitu ponsel tersambung lagi.
- **Menutup aplikasi tidak memutus sambungan.** Autora selalu menjaganya di latar belakang dan menyambung lagi sendiri; tidak ada tombol untuk mematikannya, karena kendaraan menganggap ponsel yang hilang sebagai perampasan. Setelah ponsel dimulai ulang, buka Autora satu kali. Izinkan Autora dikecualikan dari penghemat baterai, dan jangan memakai "Paksa berhenti".
- **Mobil:** aktif bila pintu dibuka saat mesin hidup lalu ponsel hilang. Ada 30 detik peringatan di kabin, lalu sirene. Mobil dikunci setelah berhenti dengan rem tangan aktif, atau diputus di jalan bila setelan di atas dinyalakan. Ponsel yang mati lebih dari 2 menit sebelum pintu dibuka tidak memicunya.
- **Begitu kontak dimatikan**, motor terkunci ke Mode Aman. Starter juga ditolak selama ponsel belum kembali. Mencabut aki tidak membatalkannya.
- **Ponsel mati atau hilang?** Menepi, matikan kontak, lalu masukkan **PIN Darurat**. Atur PIN ini sejak awal lewat *Setelan → Keamanan*.
- **Motor ditinggal tanpa dikunci:** terkunci sendiri setelah 1 menit tanpa ponsel di dekatnya.
- **PIN salah 3x:** terkunci 5 menit, lalu 15 menit, lalu 1 jam. Hitungannya tidak hilang walau aki dicabut.
- **Remote ikut dirampas:** setelah anti-begal mengunci kendaraan, remote tidak bisa membukanya. Perlu ponsel pemilik atau PIN. Ini hanya bekerja bila **PIN Darurat sudah dibuat**.
- **Kendaraan dipinjam:** nyalakan **Mode Peminjaman** (6 jam, 1 hari, atau 3 hari) di *Setelan → Keamanan* supaya mesin tidak mati saat peminjam menjauh dari Anda. Peminjam yang memakai PIN Tamu tidak memerlukannya.
- **Cara peminjam membuka kunci:** buat **PIN Tamu** (6 jam, 1 hari, atau 3 hari) di *Setelan → Keamanan*. PIN itu hangus sendiri. Bisa juga memberikan remote yang sudah terdaftar.
- **Boleh tanpa ponsel (*Setelan → Perangkat → Remote*):**
  - **Remote Biasa:** satu tombol nyala/mati. Bawaannya mati pada unit baru, dan baru berlaku setelah PIN Darurat dibuat. Menyalakannya juga membuat Remote Terenkripsi menjadi Tanpa ponsel, selalu.
  - **Remote Terenkripsi:** ketuk **Boleh tanpa ponsel**, lalu pilih salah satu berikut.
  - **Tanpa ponsel, selalu (bawaan):** remote menggantikan ponsel. Siapa pun yang memegang remote bisa membawa kendaraan.
  - **Tanpa ponsel, 6 jam / 1 hari / 3 hari:** sesudah itu kembali sendiri ke Wajib dengan ponsel. Tampil setelah PIN Darurat dibuat.
  - **Wajib dengan ponsel (paling aman):** berlaku juga untuk Remote Biasa, dan mematikan izinnya. Bila nanti Remote Terenkripsi diizinkan lagi, izin Remote Biasa harus Anda nyalakan sendiri. Buka dan Mesin dari remote hanya bekerja saat ponsel pemilik dekat. Kunci dan Cari selalu bekerja. **Ponsel mati?** Masukkan PIN Darurat; setelah itu remote bekerja sampai kendaraan terkunci lagi. Pilihan ini butuh PIN Darurat, supaya Anda tidak terkunci di luar.
  - Unit yang diperbarui dari versi lama tetap memakai aturan lamanya sampai Anda mengubahnya, dan remote yang sudah terdaftar menjadi remote Utama.
- **Lupa PIN:** pasang Autora di ponsel lain dan masukkan Kode Perangkat. Simpan kode itu di rumah, jangan di kendaraan.
- **Kendaraan diservis:** aktifkan **Mode Bengkel** di *Kokpit → Keamanan & Sistem*.
- **Bila dibegal, serahkan kendaraan dan jangan melawan.** Alat ini mempersulit pencurian, bukan menjamin kendaraan kembali.

### B. Keyless Motor (Mendekat & Menjauh)
Ketuk *Setelan → Perangkat → Keyless Motor → Mode Keyless*, lalu pilih **Nonaktif**, **Buka Kunci Saja**, atau **Buka & Hidupkan Mesin**. **Jarak Keyless** baru tampil setelah Keyless aktif.

- **Mendekat:** motor membuka kunci sendiri. Pada pilihan **Buka & Hidupkan Mesin**, mesin ikut menyala, satu kali untuk setiap kedatangan.
- **Bila Anda sendiri yang mengunci:** saat Anda kembali, motor hanya membuka kunci. Mesinnya tidak ikut menyala.
- **Menjauh saat mesin mati:** motor terkunci sendiri. Bila kontak masih ON tanpa mesin hidup, motor berbunyi 5 detik, lalu kontak mati dan motor terkunci.
- **Menjauh saat mesin hidup:** motor berbunyi 5 detik. Kembali mendekat membatalkannya. Bila Anda terus menjauh, mesin dimatikan **asalkan standar samping turun** dan uji di bawah sudah lulus.
- **Saat melaju, mesin tidak pernah dimatikan karena jarak**, karena standar samping sedang naik. Pemutusan mesin oleh **Anti-Begal** adalah setelan terpisah.
- **Bila motor memakai standar tengah**, mesin tetap hidup dan aplikasi memberi tahu Anda selama ponsel masih terhubung.
- **Terbuka tetapi tidak dipakai:** motor terkunci lagi setelah 45 detik. Supaya tidak buka-tutup sendiri di dekat rumah, motor baru terbuka lagi setelah ponsel pergi dan benar-benar terputus, atau setelah Anda pergi minimal 5 menit. Anda tetap bisa membukanya dari aplikasi atau remote.
- Tidak dimatikan saat menjauh: motor yang dinyalakan dengan kunci fisik atau remote tanpa ponsel, serta saat Mode Bengkel, Mode Peminjaman, Panaskan, atau sesi PIN.
- Mesin juga tidak menyala sendiri bila kunci kontak sempat diputar orang saat motor terkunci.
- **Layanan Autora harus tetap berjalan** di latar belakang (notifikasi Autora terlihat). Izinkan Autora berjalan tanpa batasan baterai.
- **Jangan pakai Buka & Hidupkan Mesin bila motor diparkir di garasi tertutup atau di dalam rumah.** Gas buang mesin beracun.

**Uji Standar Samping (sekali, setelah pemasangan)**

Motor hanya mematikan mesin yang Anda tinggalkan, atau yang selesai dipanaskan, setelah uji ini lulus. Keyless tidak perlu aktif untuk melakukannya.

1. Parkir di tempat terbuka dengan gigi netral.
2. Turunkan standar samping, lalu hidupkan mesin dari aplikasi.
3. Tunggu mesin langsam. Dalam 3 menit setelah mesin menyala, ketuk *Setelan → Perangkat → Mesin Mati Otomatis → Mulai*.
4. Mesin seharusnya langsung mati. Jangan putar gas atau menyentuh motor selama kira-kira 15 detik.

Perangkat ESP32-C3 membaca hasilnya sendiri dari tegangan aki. Perangkat ESP8266 tidak punya sensor itu, jadi aplikasi bertanya apakah mesinnya mati. Pada ESP8266, kontak juga tetap ON setelah mesin mati karena ditinggal, sehingga aplikasi mengingatkan Anda untuk mematikannya.

Bila mesin tidak mati, periksa kabel `STD1`/`STD2` dan switch standar samping, lalu uji lagi.

### C. Fitur Kenyamanan Lainnya
- **Mode Stang (Glove Mode):** Tampilan tombol ekstra besar untuk berkendara memakai sarung tangan; layar otomatis tetap menyala.
- **Timer Pemanas Mesin (Warm-Up):** Pilih durasi pemanasan (mis. 2–5 menit); perangkat di kendaraan yang menghitung waktunya, jadi tetap berjalan walau ponsel jauh atau aplikasi ditutup. Aplikasi menampilkan sisa waktunya dan memberi tahu hasilnya.
  - **Mobil:** mesin mati saat waktu habis, kecuali rem sudah diinjak atau rem tangan sudah dilepas.
  - **Motor, Uji Standar Samping sudah lulus:** mesin mati saat waktu habis **asalkan standar samping turun**. Di standar tengah, mesin tetap menyala. Pada ESP8266, kontak tetap ON setelah mesin mati, jadi matikan kontaknya dari aplikasi.
  - **Motor, uji belum lulus:** motor berbunyi 5 detik saat waktu habis, dan mesin mungkin tetap menyala. Periksa motornya. Lakukan uji di bagian B agar mesin bisa mati sendiri.
  - **Firmware motor lama (sebelum perubahan ini)** masih mematikan mesin saat waktu habis walau motor sedang dikendarai. Ketuk *Lanjut Tanpa Timer* atau tekan tombol starter sebelum berangkat.
- **Lokasi Parkir GPS:** Simpan lokasi motor saat parkir dengan 1 ketukan, lalu buka navigasi Google Maps saat mencari motor di parkiran luas (tetap menyimpan estimasi terbaik ≤ 40 m di area parkir tertutup/basement).
- **Setelan Starter & Pompa (*Setelan → Perangkat → Opsi Teknisi & Diagnostik*):**
  - Sesuaikan **Jeda Pompa Bensin** (`0 ms` untuk motor karburator, default `2500 ms` untuk motor injeksi) dan **Durasi Crank** (`400–2500 ms`, default `1000 ms` — bisa lebih singkat `500–700 ms` untuk starter ringan/ACG).
- **Garasi:** Simpan lebih dari satu motor atau mobil dengan nama, foto, dan Kode Perangkat masing-masing. Kode Perangkat hanya diisi dan diubah di sini.
- **Pembaruan Perangkat Lunak Nirkabel:** Buka *Panduan → Tentang → Perbarui Perangkat Lunak Kendaraan* (wajib **Terhubung**, **Mode Normal**, dan **Kontak OFF**).

---

## 7. Cara Ganti Ponsel atau Ganti Nama/Sandi Hotspot

Jika Anda ganti ponsel baru atau mengubah Nama/Sandi Hotspot:
1. Pastikan motor dalam **Mode Normal (UNLOCK)** dan **Kontak OFF**.
2. Pada **Remote Fisik Tombol 4**, tekan **3x cepat (tanpa bunyi)** lalu langsung **tekan & tahan tombol ke-4 selama ±2,5 detik**.
3. Perangkat berbunyi **4× pendek** — jaringan **`Autora_Setup_XXXX`** / **`Car_Setup_XXXX`** aktif kembali selama 10 menit.
4. Ikuti ulang **Bagian 2 (Pemasangan Awal)** menggunakan ponsel/Hotspot baru Anda.

---

## 8. Kamus Cepat Arti Bunyi Buzzer Motor

| Pola Bunyi Buzzer | Arti |
| :--- | :--- |
| **1x Pendek** | Kunci Mode Aman / Kontak / Starter / Siap Rekam Remote RF |
| **2x Pendek** | Buka Mode Normal / Hotspot ponsel Terhubung / Kontak Nyala (3x Klik) / Remote atau Hotspot Tersimpan |
| **3x Pendek** | 3x Klik Ditolak (ponsel jauh) / Masuk Mode Hemat Daya / Pembaruan Selesai |
| **1x Panjang** | Hotspot Terputus / Mati & Kunci via 2x Ketuk Tahan / Bangun Wi-Fi dari Mode Hemat / Semua Kode RF Dihapus |
| **3×3 Pendek** *(jeda 3 detik)* | Cari Motor atau Cari Mobil (Finder) |
| **4x Pendek** | Masuk Mode Setup AP (Siap Ganti Ponsel / Hotspot) |
| **Kedip Cepat (4–5 detik)** | Ponsel pemilik terputus (sirene segera menyala) atau Anda menjauh saat kontak masih ON (dekati motor untuk membatalkan) |
| **Sirene 10 Detik** | **ALARM!** Kunci kontak dipaksa ON atau Sensor Getar mendeteksi benturan saat Mode Aman |

---

## 9. Solusi Kendala Umum (FAQ)

| Kendala | Penyebab & Solusi |
| :--- | :--- |
| **Wi-Fi Setup AP tidak muncul** | Mode Setup AP menutup otomatis setelah 10 menit idle, atau unit sudah tersambung ke Hotspot lama. Lepas-pasang daya perangkat (untuk unit baru), atau lakukan **Reset Wi-Fi lewat Tombol 4 RF** (3× cepat + tahan ke-4 saat Mode Normal & Kontak OFF). |
| **Motor tidak tersambung ke Hotspot ponsel** | 1) Pastikan pita Hotspot ponsel di **2.4 GHz**.<br>2) Pastikan Nama & Sandi Hotspot sama persis (besar/kecil huruf berpengaruh).<br>3) Ketuk **Cari & Hubungkan** di menu Jaringan. Tombol itu mencari lewat Hotspot dan Bluetooth. Jika sebelumnya masuk **Mode Hemat Daya**, bangunkan dulu dengan memutar **kunci kontak ke ON** atau menahan **Tombol 2 RF ±2,4 detik**. |
| **3x klik starter stang bunyi 3x pendek & tidak menyala** | Ponsel pemilik terlalu jauh (> 4 meter) atau Hotspot ponsel belum menyala. Dekatkan ponsel ke motor dan pastikan Hotspot aktif, lalu ulangi 3x klik cepat. |
| **Alarm sensor getar terlalu sensitif** | Putar perlahan sekrup biru (trimpot) pada modul sensor getar **HW-072** berlawanan arah jarum jam hingga lampu LED `DO` padam saat motor diam. Anda juga bisa mematikan sensor getar sementara lewat tombol di aplikasi. |
| **Tombol "Hemat" ditolak aplikasi** | Matikan kontak dan mesin dulu. Pada perangkat lunak ESP8266 sebelum 3.1.0 dan ESP32-C3 sebelum 3.0.40, Tombol 2 Remote Fisik juga harus sudah terdaftar. |
| **Baterai ponsel hampir habis saat di jalan** | Putar **kunci kontak asli motor ke ON** (fitur Handover) agar kendali pindah ke kunci fisik sehingga motor tetap hidup saat ponsel mati. |
| **Pairing Remote RF atau Pembaruan ditolak** | Pastikan motor sudah di **Mode Normal (UNLOCK)** dan **Kontak/Mesin OFF** terlebih dahulu. |
| **Muncul pesan *"Terkunci sementara 20 detik"*** | Kode Perangkat (Serial) salah dimasukkan 6 kali berturut-turut. Tunggu 20 detik lalu periksa kembali Kode Perangkat di **Garasi** (tab Motor/Mobil → ubah kendaraan). |

---

## 10. Peringatan Keselamatan Penting

- **Jangan** melepas aki, mematikan ponsel, atau menutup aplikasi saat **pembaruan nirkabel** sedang berlangsung.
- Gunakan **Mode Stang (Glove Mode)** saat ponsel dipasang di holder stang.
- Selalu pastikan standar tengah/samping dalam posisi aman dan posisi tuas gas bebas sebelum menghidupkan mesin dari jarak jauh atau memakai **Keyless Buka & Hidupkan Mesin**.
- Simpan **Kode Perangkat (Serial Number)** dan **Remote Fisik** Anda di tempat yang aman sebagai cadangan darurat.

---

## 11. Layanan & Dukungan Resmi

Butuh bantuan pemasangan, kendala teknis, atau informasi pembaruan perangkat lunak? Hubungi tim resmi **Autora SmartKey (SaramaByteCraft)**:

- **Pengembang:** Ahmad Nurdin (SaramaByteCraft)
- **WhatsApp:** https://wa.me/62811361414
- **Telegram:** https://t.me/SaramaByteCraft
- **Email:** codersgabut@gmail.com

## Keyless dan jarak

**Motor** (Setelan → Perangkat → Keyless Motor):

| Pilihan | Saat ponsel menjauh | Saat ponsel mendekat |
| --- | --- | --- |
| Nonaktif | Tidak ada | Tidak ada |
| Buka Kunci Saja | Terkunci | Terbuka, mesin tetap mati |
| Buka & Hidupkan Mesin | Terkunci | Terbuka dan mesin menyala. Bila Anda sendiri yang mengunci, hanya terbuka |

Bila mesin masih hidup saat Anda menjauh, lihat bagian Keyless Motor di atas.

**Mobil (Auto Buka / Kunci):** mendekat membuka pintu, dan menjauh menguncinya lagi. Pintu yang Anda kunci sendiri tidak dibuka oleh jarak. Bila pintu masih terbuka saat Anda menjauh, mobil berbunyi 3 kali dan aplikasi memberi tahu bahwa mobil belum terkunci.

**Jarak (motor dan mobil):** buka *Setelan → Perangkat → Jarak Keyless* (motor) atau *Jarak Auto Buka* (mobil), berdiri di tempat kendaraan harus terbuka sambil membawa ponsel, lalu tekan **Kalibrasi**. Bila ponsel di saku membuat jaraknya tidak pas, ulangi dengan ponsel di tempat biasa Anda membawanya. Jarak bawaan mobil baru adalah **Dekat**; bila pintu tidak terbuka, pilih **Lebih Jauh** atau kalibrasi.

**Kalibrasi tegangan aki (motor ESP32-C3 dan mobil):** ukur tegangan di kutub aki dengan avometer saat mesin mati, lalu bandingkan dengan angka di aplikasi. Bila berbeda, buka *Setelan → Perangkat → Opsi Teknisi & Diagnostik → Kalibrasi Tegangan Aki* dan geser sebesar selisihnya (paling banyak 0,50 V). Kalibrasi motor yang sudah tersimpan tetap berlaku setelah pembaruan.

**Batas mesin 30 menit (mobil):** mesin yang dihidupkan dari tombol 4 atau aplikasi mati sendiri setelah 30 menit bila rem tangan masih aktif dan tidak ada yang mengemudi. Bip 3 kali terdengar satu menit sebelumnya. Batas ini selalu aktif.

**Peringatan di aplikasi:** "Daya perangkat terputus" berarti perangkat mati total setelah terakhir terlihat terkunci. "Aki melemah" muncul bila rata-rata tiga starter terakhir di bawah 9,6 V. Batas ini belum dikalibrasi di kendaraan.
