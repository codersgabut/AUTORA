# Panduan Instalasi & Wiring Teknisi — Autora SmartKey

**Hardware:**
- Motor Legacy (`ESP8266`): PCB Sarama Controller `2025_V3.0` / [`PCB_MOTOR_ESP8266_X1_V3.1`](../hardware/PCB_MOTOR_ESP8266_X1_V3.1/README.md) (WeMos D1 Mini, Box X1)
- Motor Produksi (`ESP32-C3`): [`PCB_MOTOR_ESP32C3_X1_V4.0`](../hardware/PCB_MOTOR_ESP32C3_X1_V4.0/README.md) (Full 6-Relay, Box X1)
- Mobil CAR PRO (`ESP32-C3`): [`PCB_MOBIL_ESP32C3_X3_V4.3`](../hardware/PCB_MOBIL_ESP32C3_X3_V4.3/README.md) (8-Relay + True Immobilizer, Box X3)

**Firmware:** `Sarama_SmartKey v3.1.9` *(ESP8266)* / `Sarama_SmartKey_ESP32C3 v3.0.44` *(Motor Box X1)* / `Sarama_CarSmartKey_ESP32C3 v3.0.40` *(Mobil Box X3)*  
**Target Kendaraan:** Yamaha NMAX 155, sepeda motor injeksi/karburator 12V umum, dan mobil 12V *(untuk pinout soket PCB `V4.0`/`V4.3`, lihat dokumentasi PCB masing-masing di atas)*

---

## 1. Pemetaan Pin PCB Motor ESP8266 (V3.0 / V3.1)

Seluruh pin permanen di bawah ini terdefinisi pada [`firmware/Sarama_SmartKey/config.h`](../firmware/Sarama_SmartKey/config.h):

| Pin Wemos | GPIO | Arah | Polaritas / Logika | Jalur PCB & Fungsi |
| :--- | :---: | :---: | :--- | :--- |
| **`D6`** | GPIO12 | Output | **Active-HIGH** (`HIGH` = ON) | `IC2 IN2/OUT2` → **Relay KONTAK** (suplai kelistrikan utama motor) |
| **`D5`** | GPIO14 | Output | **Active-HIGH** (`HIGH` = ON) | `IC2 IN1/OUT1` → **Relay STARTER + REM paralel** (koil rem paralel dgn starter di D5) |
| **`D7`** | GPIO13 | Output | **Active-HIGH** (`HIGH` = ON) | `IC2 IN5/OUT5` → **Relay STANDAR** (bypass switch standar samping saat kendali App/RF/SmartKey; **OFF** saat pakai kunci fisik di Mode Normal) |
| **`D3`** | GPIO0 | Output | **Active-HIGH** (`LOW` permanen) | `IC2 IN4/OUT4` → **Cadangan nonaktif** (fitur pembuka jok dihapus di `v3.1.9+`; ditahan `LOW` saat boot demi keamanan) |
| **`D4`** | GPIO2 | Output | **Active-LOW** (`HIGH` = Diam, `LOW` = Bunyi) | `OK-BEEP` → `IC2 IN3/OUT3` → **Relay BEEP / Sirene SFM-27** |
| **`D1`** | GPIO5 | Input (INT) | Digital | Header `JP1 Pin 3` → **Data Receiver RF 433 MHz** (EV1527 / PT2262) |
| **`D2`** | GPIO4 | Input | Active-HIGH (`LOW` = OFF, `HIGH` = ON) | `OK-IN` + pull-down `103A` (10k ke GND) → **Sensor Kunci Kontak Fisik** |
| **`D0`** | GPIO16 | Input | Active-HIGH (`INPUT_PULLDOWN_16`) | **Sensor Getar HW-072** (pin `DO` modul HW-072; `LOW` = diam, `HIGH` = getar) |
| **`A0`** | ADC | Analog | Diam `>900`, Ditekan `<350` | `D1` + `103B` (10k pull-up ELCO+) → **Tombol Starter Fisik Stang** (kabel kuning) |

> **Catatan Pin Boot-Strap ESP8266:**  
> Firmware sudah menginisialisasi `D4` (`HIGH`) dan `D3` (`LOW`) sebelum `pinMode(..., OUTPUT)` pada awal `setup()` agar tidak terjadi kedipan relay saat power-on. Jangan membebani `D3` (GPIO0) ke `LOW` atau `D4` (GPIO2) ke `LOW` secara eksternal saat boot agar ESP8266 tidak masuk mode flash/gagal boot.

---

## 2. Panduan Pemasangan Fisik pada Motor

### A. Catu Daya & Proteksi Kelistrikan
1. Ambil suplai **+12V Standby langsung dari aki** melalui **sekering (fuse) pengaman 5A–10A** sedekat mungkin ke kutub positif aki.
2. Pastikan regulator step-down **12V → 5V (minimal 2A, ripple rendah)** stabil saat tegangan aki turun (*voltage sag*) ketika dinamo starter memutar mesin.
3. Pasang kabel **Ground (GND)** langsung ke massa rangka atau kutub negatif aki dengan sambungan kuat (hindari ground longgar yang memicu reset ESP8266 saat starter).
4. **Dioda Flyback / Isolasi:** Pastikan PCB & relai sudah memiliki proteksi flyback untuk beban induktif (koil starter & sirene).

### B. Penyambungan Jalur Motor
- **Kontak (`D6`):** Potong/cabang jalur output kunci kontak sesuai skema relay pemutus sehingga di **Mode Aman**, memutar kunci kontak fisik **tidak** meneruskan tegangan ke ECU/pengapian, melainkan hanya terbaca oleh sensor `OK-IN` (`D2`) untuk memicu alarm.
- **Starter + Rem (`D5`):** Dihubungkan ke jalur tombol starter dan switch rem (untuk motor matic yang mewajibkan rem ditekan saat starter).
- **Bypass Standar Samping (`D7`):** Dihubungkan paralel dengan switch standar samping agar motor bisa dihidupkan jarak jauh (App/RF/Keyless) saat standar samping turun. Kabel ini **wajib** untuk fitur mematikan mesin yang ditinggal: modul melepas bypass, lalu switch standar samping asli yang mematikan mesin. Bypass juga lepas sendiri 3 menit setelah mesin menyala. Saat pengendara memakai **Kunci Kontak Fisik di Mode Normal**, firmware membiarkan `D7 = OFF` sehingga fungsi pengaman standar samping pabrik tetap 100% asli.
- **Tombol Starter Fisik (`A0`):** Sambungkan jalur sinyal tombol starter stang ke input ADC `A0` PCB. Saat boot, firmware otomatis mengkalibrasi nilai *baseline* `A0` (`calibrateStarterA0Baseline()`).
- **Antena Receiver RF 433 MHz (`D1`):** Pasang antena kawat lurus sepanjang **±17,3 cm** (λ/4 untuk 433,92 MHz) menjauh dari rangka besi tebal & kabel busi untuk jangkauan remote maksimal.

### C. Pemasangan & Penyetelan Sensor Getar HW-072 (`D0`)
1. Pasang modul **HW-072** (SW-420 + LM393) pada bagian rangka/bodi yang kaku (bukan di atas buzzer/sirene langsung dan bukan di bagian plastik yang mudah bergetar terkena angin).
2. Hubungkan `VCC` → 3.3V (disarankan agar level logika aman untuk GPIO16), `GND` → GND, dan `DO` → `D0` (GPIO16).
3. **Penyetelan Trimpot Biru HW-072 (`SW-420` + `LM393`):**
   - *Catatan polaritas LED HW-072:* LED indikator kedua (`开关` / `DO`) bersifat **Active-LOW** terhadap pin `DO` (menyala saat `DO = LOW / 0 V` diam, dan **berkedip padam** saat `DO = HIGH / 3,3 V` bergetar).
   - Dalam kondisi motor diam sempurna, putar trimpot biru ke arah **`+`** hingga **kedua LED menyala stabil** (verifikasi di `http://192.168.4.1/<SERIAL>/sistem/diagnostik` saat Mode Setup AP atau Serial `status`: `"d0Raw": 0` & `"vibArmed": true`).
   - Ketuk bodi/stang motor dengan tenaga sedang — pastikan LED kedua (`开关`) **berkedip padam** sesaat dan sirene 10 detik langsung menyala.
   - Atur kepekaan: putar sedikit ke **`-`** jika kurang peka *(berhenti sebelum LED kedua padam saat diam)*, atau ke **`+`** jika terlalu peka terhadap angin/getaran halus.
   - *Proteksi firmware:* Jika trimpot diputar terlalu jauh ke `-` hingga pin `D0` tertahan `HIGH` terus-menerus (LED kedua padam terus saat diam), firmware menahan alarm (tidak bunyi nonstop) dan mencetak peringatan di Serial Monitor (`[VIBRATION] Peringatan: Pin D0 tertahan aktif!`).

### D. Lokasi Penempatan Box Modul
- Tempatkan boks modul di area yang **kering/terlindung dari semprotan air cucian motor** (gunakan seal karet atau silicon sealant di celah masuk kabel).
- Jauhkan dari **koil pengapian, kabel busi, dan knalpot** (hindari interferensi EMI & panas berlebih).
- Jangan bungkus modul di dalam kotak logam tertutup rapat karena akan meredam sinyal WiFi 2.4 GHz dan RF 433 MHz.

---

## 3. Penyesuaian untuk Jenis Motor (Injeksi vs Karburator)

Tidak perlu memodifikasi firmware untuk jenis motor berbeda — cukup atur melalui aplikasi (**Setelan → Perangkat → Opsi Teknisi & Diagnostik → Setelan Starter & Pompa**) atau Serial Monitor (`starter set <crankMs> <pumpMs>`):

| Jenis Motor | Jeda Pompa Bensin (`fuelPumpDelayMs`) | Durasi Crank (`starterCrankMs`) |
| :--- | :---: | :---: |
| **Motor Injeksi Standar** (NMAX, Aerox, PCX, Vario, Beat, dll.) | `2000 – 2500 ms` *(default 2500 ms)* | `800 – 1200 ms` *(default 1000 ms)* |
| **Honda ACG / Starter Sangat Halus** | `2000 – 2500 ms` | `500 – 750 ms` |
| **Motor Karburator (Tanpa Pompa Elektrik)** | **`0 ms`** | `700 – 1200 ms` |

---

## 4. Pengujian Cepat Teknisi Setelah Pemasangan

1. Nyalakan aki → pastikan **tidak ada satu pun relay berkedip** saat modul menyala.
2. Pastikan Wi-Fi `Autora_Setup_XXXX` (motor) atau `Car_Setup_XXXX` (mobil) muncul, pasangkan dengan Hotspot ponsel test, dan verifikasi koneksi di aplikasi Autora.
3. Uji **Mode Normal** dengan **Kunci Kontak Asli**: kontak menyala, standar samping turun harus memutus mesin, tombol starter stang menyalakan mesin normal.
4. Uji **Mode Aman**:
   - Putar paksa kunci kontak asli → mesin **wajib tetap mati** dan sirene berbunyi 10 detik + notifikasi masuk ke ponsel.
   - Guncang motor setelah 3 detik → sirene sensor getar berbunyi 10 detik + notifikasi masuk ke ponsel.
   - Uji **3x klik starter stang** saat ponsel dekat (±1–2 m) → kontak ON (2x beep), tahan starter → mesin hidup, 3x klik lagi → mesin mati & terkunci aman.
   - Uji **saling menggantikan**: nyalakan dari aplikasi lalu matikan dari remote, dan sebaliknya; lalu matikan dengan 3x klik stang. Setiap kali, tombol di aplikasi harus ikut berubah dalam ±1 detik.
5. Jalankan **Uji Standar Samping** lewat *Setelan → Perangkat → Mesin Mati Otomatis* (aktifkan Keyless dulu supaya barisnya tampil; standar samping turun, gigi netral, mesin langsam). Sebelum uji ini lulus, motor tidak mematikan mesin yang ditinggal.
6. Uji **Remote Fisik 4 Tombol** (LOCK, UNLOCK, FINDER, START/STOP, serta masuk & bangun dari Mode Hemat Daya).
7. Sebelum diserahkan ke pembeli: lakukan **Reset WiFi** lewat Tombol 4 RF (3x cepat + tahan ke-4 saat Mode Normal & Kontak OFF hingga 4x beep) agar kredensial Hotspot bengkel terhapus bersih dan unit siap dipasangkan ke ponsel pembeli.

---

## Catatan Keselamatan Pemasangan (Wajib)

- **Mobil, kabel `HBK` (UNGU):** sambungkan ke switch **rem tangan**, bukan sensor Netral. Firmware menganggap `HBK` aktif sebagai bukti mobil berhenti; bila memakai Netral, meluncur dalam posisi netral bisa membuat mesin diputus.
- **Mobil manual, `HBK`:** pasang switch rem tangan dan switch Netral **secara seri** (`HBK` -> switch rem tangan -> switch Netral -> GND), sehingga `HBK` aktif hanya bila keduanya terpenuhi. Bila switch Netral tidak ada, matikan **Start Jarak Jauh** di Setelan -> Keamanan. Tanpa itu, mobil bisa melompat bila distart dengan gigi masuk.
- **Mesin mati otomatis saat dirampas** dalam keadaan **Mati** dari pabrik. Nyalakan hanya bila pembeli meminta, setelah diuji dengan ponsel pembeli sendiri. **Atur PIN Darurat sebelum serah terima**, karena ponsel yang mati di jalan juga memicunya pada motor.
- **Izin ponsel pembeli:** izinkan Bluetooth, notifikasi, dan pengecualian penghemat baterai untuk Autora. Uji dengan menutup aplikasi dan mematikan layar selama 10 menit; kendaraan harus tetap terhubung.
- **Mobil:** `IMMO_CUT` harus memutus **pompa bensin/ECU saja**. Jangan memutus daya power steering, ABS, atau airbag, karena relay ini bisa bekerja saat mobil melaju.
- **Mobil dengan kunci putar asli:** relay `K1` (IG1), `K2` (ACC), `K8` (IG2), dan `K3` (START) dipasang **paralel** dengan kabel kunci asli. Kabel `IGN_SENSE` disambung ke IG1 sisi mobil. Relay eksternal **`IMMO_CUT` wajib dipasang**, karena hanya itu yang mencegah kunci duplikat menghidupkan mesin.
- **Mesin yang dinyalakan lewat tombol/aplikasi harus dimatikan lewat tombol/aplikasi.** Memutar kunci asli ke OFF tidak mematikannya, karena relay modul masih menyuplai kontak. Beri tahu pembeli.
- **Mobil, `IMMO_CUT`:** relay eksternal lepas selama modul restart, sehingga pompa bensin/ECU ikut terputus sesaat. Ukur jedanya (lihat checklist QC) sebelum fitur ini dipasang di kendaraan pelanggan.
- **Suplai `+12V` modul:** ambil dari B+ dengan sambungan yang kokoh. Pemulihan setelah restart mengandalkan memori yang hilang bila daya terputus lama, jadi kabel longgar tetap bisa mematikan mesin.
- **3x beep saat berkendara** dapat berarti modul baru saja restart dan kontak dipulihkan. Periksa suplai daya, lalu lihat penyebab restart di aplikasi.
- **Sambungkan ponsel pembeli lebih dulu, lalu atur PIN Darurat** sebelum serah terima. Tanpa keduanya, ponsel yang mati membuat kendaraan tidak bisa dinyalakan (mobil) atau terkunci setelah kontak dimatikan (motor).
