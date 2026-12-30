# SOP Flashing & Checklist QC Produksi — Autora SmartKey

Berlaku untuk firmware berikut. Cocokkan versinya dengan `FIRMWARE_VERSION` di `config.h` sebelum produksi.

| Produk | Sketch | Versi | Hotspot Setup |
| :--- | :--- | :---: | :--- |
| Motor ESP32-C3 (Box X1) | `Sarama_SmartKey_ESP32C3` | `v3.0.45` | `Autora_Setup_XXXX` |
| Mobil ESP32-C3 (Box X3) | `Sarama_CarSmartKey_ESP32C3` | `v3.0.41` | `Car_Setup_XXXX` |
| Motor ESP8266 (pemeliharaan) | `Sarama_SmartKey` | `v3.1.10` | `Autora_Setup_XXXX` |

---

## 1. Flashing

1. Jalankan `bash firmware/verify_protocol_sync.sh`. Hasilnya wajib `ALL CHECKS PASSED`.
2. Pastikan `COMMERCIAL_LOCKED_SETUP_AP`, `REQUIRE_SERIAL_LOCK`, dan `HTTP_HMAC_REQUIRED` bernilai `true`.
3. Hapus seluruh flash untuk unit baru, lalu kompilasi dengan pustaka: `WebSockets` 2.7.2, `rc-switch` 2.6.4, dan `NimBLE-Arduino` 2.2.3 (hanya ESP32-C3).

```bash
# Motor / Mobil ESP32-C3. CDCOnBoot=cdc WAJIB karena GPIO20/21 dipakai relay & immobilizer
arduino-cli compile --fqbn esp32:esp32:esp32c3:CDCOnBoot=cdc,PartitionScheme=min_spiffs firmware/Sarama_SmartKey_ESP32C3
arduino-cli compile --fqbn esp32:esp32:esp32c3:CDCOnBoot=cdc,PartitionScheme=min_spiffs firmware/Sarama_CarSmartKey_ESP32C3

# Motor ESP8266
arduino-cli compile --fqbn esp8266:esp8266:d1_mini:mmu=4816,xtal=160 firmware/Sarama_SmartKey
```

## 2. Kode Perangkat & stiker

1. Buka Serial Monitor (`115200`) lalu restart unit. Kode tampil utuh di baris `SN:` selama Mode Normal.
   - Motor: `SRM` + 16 karakter (contoh `SRM7A9C4E12B05D31F8`, total 19).
   - Mobil: `CAR` + 16 karakter. Hanya tampil utuh **sebelum** Hotspot disimpan.
2. Cetak ke stiker unit dan kartu boks. Kode ini juga menjadi sandi Hotspot Setup.
3. Ketik ulang dari stiker untuk uji sambung, bukan dari layar komputer, supaya salah cetak ketahuan.
4. Jangan simpan foto stiker atau daftar Kode di tempat umum. Siapa pun yang memegang Kode dapat mengendalikan kendaraan.

---

## 3. QC semua produk

Catat nomor unit, versi firmware, tanggal, dan nama penguji.

- [ ] **Nyala bersih:** beri 12 V. Tidak ada relay berkedip atau sirene berbunyi. Ulangi 5 kali.
- [ ] **Arus parkir:** ukur setelah unit diam 15 menit dan bandingkan dengan batas yang ditetapkan. Batas: ______ mA.
- [ ] **Tegangan aki (ESP32-C3):** nilai di aplikasi selisih maksimal 0,2 V dari multimeter.
- [ ] **Setup:** sambung ke Hotspot Setup memakai Kode dari stiker, simpan Hotspot, dan aplikasi terhubung lewat Wi-Fi.
- [ ] **Bluetooth (ESP32-C3):** matikan Hotspot. Nyalakan minimal 2 unit bersamaan, dan pastikan aplikasi tersambung ke unit yang benar.
- [ ] **OTA:** perbarui sekali lewat aplikasi, tunggu 1 menit, lalu cek versinya. Jangan cabut daya selama 20 detik pertama, karena ESP32-C3 akan kembali ke versi lama.
- [ ] **Remote RF menggantikan ponsel (bila ada):** daftarkan remote Utama **sebelum** PIN Darurat dibuat, matikan ponsel, lalu uji: buka, hidupkan, matikan, kunci. Semuanya harus **bisa** untuk remote biasa maupun rolling code.
- [ ] **Remote Cadangan:** daftarkan remote kedua, lalu hapus yang Utama. Cadangan harus **tetap bekerja** dan Utama **tidak**. Daftarkan Utama lagi.
- [ ] **Remote biasa setelah ada PIN:** buat PIN Darurat, biarkan *Boleh tanpa ponsel* pada Remote Biasa mati, lalu matikan ponsel. Buka dan start dari remote biasa harus **ditolak**, sedangkan rolling code (Tanpa ponsel, selalu) **bisa**. Nyalakan *Boleh tanpa ponsel*: remote biasa harus **bisa**.
- [ ] **Wajib dengan ponsel:** buat PIN Darurat, pilih Wajib dengan ponsel di *Setelan → Perangkat → Remote → Remote Terenkripsi → Boleh tanpa ponsel*, lalu matikan ponsel. Buka dan start dari kedua jenis remote harus **ditolak**. Masukkan PIN Darurat: harus **bisa** sampai unit dikunci lagi. Kembalikan ke Tanpa ponsel, selalu.
- [ ] **Alarm getar:** kunci unit, tunggu 5 detik, ketuk 2 kali dalam 10 detik, dan sirene berbunyi.

## 4. QC tambahan motor

- [ ] Semua relay bekerja: Kontak, Starter + Rem, Standar, Sein (ESP32-C3), dan Bip.
- [ ] Mode Normal, kunci fisik ON: Kontak ON dan relay Standar tetap OFF.
- [ ] Mode Aman, kunci fisik ON: Kontak tetap OFF dan alarm berbunyi 10 detik.
- [ ] Mode Aman, ponsel dekat, ketuk starter 3 kali: Kontak ON. Ketuk 2 kali lalu tahan ±0,8 detik: Kontak OFF dan terkunci.
- [ ] Kontak ON dari aplikasi tanpa starter: mati sendiri setelah 2 menit.
- [ ] **Bangun dari Mode Hemat (ESP8266):** aktifkan Hemat dari aplikasi, tunggu 1 menit, lalu putar kunci kontak ON. Ponsel tersambung lagi dan unit **tetap terkunci**.
- [ ] **Data tahan putus daya (ESP8266):** daftarkan Hotspot dan remote, lalu cabut-pasang aki 10 kali, sebagian tepat saat menekan Kunci di aplikasi. Hotspot, remote, dan Kode Perangkat harus tetap ada.
- [ ] **Keyless dan mesin yang ditinggal (di tempat terbuka, gigi netral):**
  - **Uji Standar Samping:** standar samping turun, mesin langsam, ketuk **Mesin Mati Otomatis**, lalu Mulai. Mesin langsung mati. ESP32-C3 menampilkan lulus sendiri; ESP8266 bertanya, lalu jawab **Mesin Mati**.
  - **Buka & Hidupkan Mesin:** jangan tekan Kunci, bawa ponsel pergi 5 menit lalu kembali. Mesin menyala sendiri.
  - **Dikunci pemilik:** tekan Kunci sebelum pergi, lalu kembali. Motor terbuka dan mesin **tetap mati**.
  - **Standar samping turun, mesin hidup, ponsel menjauh:** buzzer 5 detik, mesin mati. ESP32-C3 lalu mematikan kontak dan terkunci tanpa sirene. Ulangi dan mendekat sebelum 5 detik: mesin tetap hidup.
  - **Standar tengah, mesin hidup, ponsel menjauh:** buzzer 5 detik, mesin **tetap hidup**, kontak tetap ON.
  - **Standar samping naik (roda belakang terangkat, dijaga dua orang), ponsel menjauh:** mesin **tidak boleh mati**. Bila mati, unit gagal QC.
- [ ] Remote biasa maupun rolling code, mesin hidup: tombol 1 ditekan singkat **tidak** mematikan mesin. Tombol 4 ditekan singkat juga tidak, dan ditahan 3 detik **mematikan**.

## 5. QC tambahan mobil

- [ ] Delapan relay bekerja: ON/IG1, ACC, IG2, START, UNLOCK, LOCK, Sirene, dan Sein.
- [ ] IG2/ACC mati selama starter berputar, lalu menyala lagi.
- [ ] Input rem kaki, pintu, dan rem tangan terbaca benar.
- [ ] Tahan tombol 4: mesin hidup dan **tidak mati sendiri** (tunggu 11 menit di tempat terbuka). Tahan lagi: mesin mati.
- [ ] Hidupkan dengan tombol 4 tanpa ponsel, buka pintu dengan tombol 2, injak rem, lepas rem tangan, dan jalan pelan. Mesin **tidak boleh mati**. Ulangi pada mobil manual.
- [ ] Tahan tombol MESIN di aplikasi 1 detik: mesin hidup. Tahan lagi: mesin mati.
- [ ] Start dari remote atau aplikasi **ditolak dengan alasan** saat rem tangan turun, dan saat mobil terkunci dengan pintu terbuka.
- [ ] Kontak ON, rem tangan turun: tombol STARTER di aplikasi **ditolak**.
- [ ] Mesin hidup, **rem tangan aktif**: tombol 4 remote dan aplikasi bisa mematikan mesin.
- [ ] Starter mesin, tutup semua pintu, injak rem sekali: pintu **terkunci**. Matikan lewat tombol 4: pintu **terbuka sekitar 1 detik** kemudian, lalu buka pintu dari dalam: **tidak boleh ada sirene**. Ulangi dengan tombol MESIN di aplikasi, tombol start, dan kunci asli.
- [ ] Mesin hidup, buka kunci dengan tombol 2, injak rem beberapa kali: pintu **tetap terbuka**. Buka lalu tutup satu pintu, injak rem: terkunci lagi.
- [ ] Mesin hidup, turun, kunci mobil dari luar, lalu matikan mesin dari remote: pintu **tetap terkunci**.
- [ ] Mesin hidup, **rem tangan turun**: tombol 4 remote, Kontak OFF, dan Mode Aman di aplikasi **ditolak**. Tombol start ditahan 2 detik tetap mematikan mesin.
- [ ] Start Jarak Jauh dimatikan di Setelan: start dari aplikasi dan remote RF **ditolak**, tombol start di mobil tetap bekerja.
- [ ] **Kunci asli, ponsel pemilik dekat:** ON lalu START, mesin hidup tanpa alarm. Kunci OFF, mesin mati.
- [ ] **Kunci asli ON + tombol start:** mesin hidup, tombol stop mematikan mesin, dan tombol start menghidupkannya lagi.
- [ ] **Kunci asli tanpa ponsel pemilik:** mesin **tidak hidup**, dan alarm berbunyi setelah 10 detik. Saat Mode Aman, alarm langsung berbunyi.
- [ ] `IMMO_CUT` aktif hanya saat kontak ON dan Mode Aman mati.
- [ ] Mode Aman, beri +12 V ke `IGN_SENSE`: alarm berbunyi.
- [ ] Remote start aktif, buka pintu dalam kondisi terkunci: mesin mati dan alarm berbunyi.
- [ ] Kontak ON, ketuk sensor getar berulang: alarm **tidak** berbunyi dan `IMMO_CUT` tetap aktif.

---

## 6. Uji per batch (keselamatan)

Ambil minimal 3 unit dari tiap batch dan tiap versi firmware. Satu unit gagal berarti batch ditahan.

- [ ] **Restart saat jalan:** nyalakan lewat aplikasi dengan suplai 13,9 V, lalu turunkan tegangan sesaat dengan catu daya sampai modul restart. Kontak harus kembali ON dan terdengar 3 bip.
- [ ] **Lama jeda:** ukur waktu kontak dan `IMMO_CUT` terputus dengan osiloskop. Hasil: kontak ______ ms, `IMMO_CUT` ______ ms. Tentukan batasnya dari uji kendaraan.
- [ ] **Starter tidak ikut pulih:** relay starter tidak pernah aktif setelah restart.
- [ ] **Daya dilepas 1 menit saat kontak ON:** setelah dipasang lagi, kontak harus tetap **OFF**.
- [ ] **Remote start / pemanasan lalu restart:** kontak harus tetap **OFF**.
- [ ] **Aki drop:** turunkan suplai ke 6 V selama 2 detik (meniru starter). Unit tidak boleh menggantung.
- [ ] **Panas:** nyala 4 jam di dalam boks tertutup pada suhu 60 °C, lalu ulangi QC singkat.

### Uji anti-begal & anti-maling (per batch)

- [ ] **Remote saat mesin hidup:** tekan LOCK singkat. Mesin **tidak boleh mati**.
- [ ] **Ponsel hilang saat mesin hidup:** matikan Bluetooth & Hotspot ponsel. Sirene menyala dan starter ditolak. Matikan kontak: unit terkunci.
- [ ] **Setelan bawaan:** *Matikan Mesin Saat Dirampas* harus **Nonaktif** pada unit baru.
- [ ] **Selalu aktif:** tab Jaringan dan Setelan tidak punya tombol untuk mematikan sambungan otomatis, sambungan latar belakang, atau Pengingat Kendaraan, dan notifikasi Autora tidak punya tombol Hentikan. Perbarui aplikasi di ponsel yang dulu mematikannya: ketiganya harus aktif lagi.
- [ ] **Lembar pilihan:** ketuk *Matikan Mesin Saat Dirampas* dan pilih 1 menit. Verifikasi pemilik diminta setelah memilih. Batalkan: nilai di baris **tidak berubah**. Ulangi dan verifikasi: baris menampilkan "1 menit setelah sirene". Ulangi untuk *Anti-Begal* (motor) dan *Sensitivitas Sensor Getar*.
- [ ] **Lembar dan kunci aplikasi:** buka salah satu lembar, tekan tombol Home, tunggu lewat Jeda Kunci Otomatis, lalu buka Autora. Layar kunci tampil **tanpa** lembar di atasnya.
- [ ] **Setelan bersyarat:** matikan Keyless: Jarak Keyless (motor) atau Jarak Auto Buka (mobil) hilang; Mesin Mati Otomatis di motor tetap tampil. Aktifkan lagi: baris jarak tampil kembali.
- [ ] **Aplikasi ditutup, tanpa Hotspot:** geser Autora dari daftar aplikasi dan matikan layar 10 menit dengan mesin hidup. Sambungan harus tetap ada. Lalu matikan-nyalakan Bluetooth ponsel tanpa membuka aplikasi: harus tersambung lagi dalam 1 menit.
- [ ] **Mesin mati otomatis (uji di tempat, standar tengah / rem tangan):** setel ke 1 menit, biarkan mesin hidup. Motor harus mati sekitar 75 detik setelah ponsel dimatikan, lalu terkunci. Mobil: buka-tutup pintu, bawa ponsel menjauh, dan mesin mati sekitar 90 detik kemudian dengan kontak tetap ON 1 menit.
- [ ] **Batal:** matikan Bluetooth ponsel 40 detik, lalu nyalakan lagi. Mesin **tidak boleh mati**.
- [ ] **Ponsel mati di jalan (motor):** saat sirene berbunyi, matikan kontak dan masukkan PIN Darurat. Mesin hidup lagi dan tidak diputus ulang
- [ ] **Remote rampasan:** setelah unit terkunci oleh anti-begal, tekan BUKA pada remote biasa dan rolling code. Harus ditolak (PIN Darurat sudah dibuat).
- [ ] **Mode Peminjaman:** nyalakan di aplikasi, hidupkan mesin, lalu jauhkan ponsel 3 menit. Sirene tidak berbunyi dan mesin tetap hidup.
- [ ] **Cabut aki saat sirene anti-begal berbunyi:** setelah dipasang lagi, unit harus terkunci.
- [ ] **Jarak ponsel (motor):** ketuk starter 3x dengan ponsel di 1 m (diterima) dan di 15 m (ditolak). Catat jarak batasnya: ______ m.
- [ ] **Mobil tanpa ponsel:** Mode Normal, bawa ponsel menjauh lebih dari 30 detik, rem + tombol start. Harus **ditolak**. Setelah 2 menit mobil terkunci sendiri.
- [ ] **Sirene saat PIN (mobil):** buka pintu paksa, lalu masuk mode PIN. Sirene harus **tetap berbunyi** sampai PIN benar.

- [ ] **PIN tamu:** buat 6 jam, buka kendaraan tanpa ponsel, lalu cabut dari aplikasi. PIN yang sama harus **ditolak**.
- [ ] **Remote rolling code (bila ada):** daftarkan, uji 4 tombol tanpa ponsel dari 1, 10, dan 30 meter. Catat jarak terjauh: ______ m.
- [ ] **Rekaman remote:** rekam satu tekan dengan alat perekam 433 MHz, lalu putar ulang. Remote rolling code harus **ditolak**.

> Kunci otomatis dan syarat ponsel baru aktif setelah unit pernah tersambung ke aplikasi. Jadi setelah QC, unit sudah mewajibkan ponsel: teknisi harus menyambungkan ponsel pembeli **sebelum** mencoba menyalakan kendaraan. **Jangan menghapus flash setelah stiker dicetak**, karena Kode Perangkat akan berubah dan stiker menjadi salah.

- [ ] **Saling menggantikan:** nyala dari aplikasi → mati dari remote; nyala dari remote → mati dari aplikasi; nyala dari aplikasi/remote → mati dengan 3x klik stang (motor) atau tombol start (mobil). Tombol di aplikasi ikut berubah dalam ±1 detik setiap kali.

---

## 7. Sebelum masuk boks

- [ ] Hapus kode remote RF milik penguji, lalu **Reset Wi-Fi** lewat aplikasi.
- [ ] Unit kembali memancarkan Hotspot Setup.
- [ ] Kode di stiker unit, kartu boks, dan catatan produksi sama.
- [ ] Isi boks: modul, kabel, remote (bila ada), kartu panduan, dan kartu garansi.

---

## 8. Perintah Serial Monitor (motor saja, `115200`)

| Perintah | Fungsi | Batasan |
| :--- | :--- | :--- |
| `help` / `status` | Daftar perintah / kondisi pin dan kalibrasi | Selalu aktif |
| `wifi` | Mode Wi-Fi, Kode, SSID, dan IP | Disamarkan saat Mode Aman |
| `serial set <SN>` | Ganti Kode (8–20 huruf/angka) lalu restart | Ditolak saat Mode Aman / Kontak ON |
| `wifi set <SSID>\|<PASS>` | Simpan Hotspot | Ditolak saat Mode Aman / Kontak ON |
| `rf list` / `rf learn 1..4` / `rf clear` | Lihat, rekam, atau hapus kode remote | Ditolak saat Mode Aman |
| `getar on` / `getar off` | Sensor getar | `getar off` ditolak saat Mode Aman |
| `starter set <crank> <pump>` | Kalibrasi starter `400..2500` ms dan pompa `0..4000` ms | Ditolak saat Mode Aman / starter aktif |

Firmware mobil tidak punya perintah Serial. Serial Monitor hanya menampilkan log dan Kode Perangkat.

## Uji fitur tambahan mobil (`v3.0.38`)

- [ ] Mesin hidup, satu pintu terbuka, rem diinjak: 3x bip pendek, sekali saja sampai pintu ditutup.
- [ ] Aktifkan Buka Kunci Saat Rem Tangan: tarik rem tangan, kunci terbuka setelah 1 detik. Lepas rem tangan, injak rem: terkunci lagi.
- [ ] Aktifkan ACC Tetap Hidup: matikan mesin, radio tetap hidup; buka pintu, radio mati.
- [ ] Ukur tegangan aki saat mesin idle dengan beban penuh. Harus di atas 12,5 V; bila tidak, peringatan pengisian akan salah bunyi.
- [ ] Pilih Pengingat Servis 100 jam: sisa jam tampil di aplikasi dan bertahan setelah aki dilepas.

## Uji keyless, jarak, dan batas mesin (motor v3.0.45 / v3.1.10, mobil v3.0.41)

- [ ] Motor pilihan **Buka Kunci Saja**: pergi lalu kembali, motor terbuka tanpa mesin menyala.
- [ ] Motor pilihan **Buka & Hidupkan Mesin**: pergi minimal 30 detik lalu kembali, mesin menyala (netral atau matic).
- [ ] Pilihan keyless dan hasil Uji Standar Samping tetap sama setelah aki dilepas.
- [ ] Motor terbuka karena didekati lalu tidak dipakai: terkunci lagi setelah 45 detik dan tidak buka-tutup sendiri selama ponsel tetap di sekitar motor.
- [ ] Uji jalan 15 menit dengan ponsel di saku atau bagasi: mesin dan kontak tidak pernah mati.
- [ ] Mobil: menjauh dengan satu pintu terbuka. Terdengar 3 bip, aplikasi memberi tahu, dan mobil terkunci setelah pintu ditutup.
- [ ] Motor: Panaskan 1 menit, standar samping turun, Uji Standar sudah lulus: mesin mati saat waktu habis (ESP32-C3: kontak ikut OFF; ESP8266: kontak tetap ON).
- [ ] Motor: Panaskan 1 menit di standar tengah, roda tidak menyentuh tanah: mesin tidak mati saat waktu habis, dengan uji lulus maupun belum.
- [ ] Kalibrasi jarak motor dan mobil: terbuka di titik kalibrasi, terkunci saat menjauh, diulang dengan ponsel di saku.
- [ ] Tegangan aki motor ESP32-C3 dan mobil: selisih dengan avometer di kutub aki paling besar 0,10 V. Bila lebih, kalibrasi di aplikasi, lepas aki, pasang lagi, dan pastikan nilainya tetap.
- [ ] Mobil: mesin dari tombol 4, ditinggal, mati pada menit ke-30 dengan bip di menit ke-29.
- [ ] Mobil: mesin dari tombol 4, lalu dikemudikan lebih dari 30 menit, mesin tidak mati.
- [ ] Aplikasi: lepas daya modul saat terkunci, pasang lagi, peringatan daya terputus muncul.
