# Autora — Sarama SmartKey IoT Automotive Ecosystem (Motor & Mobil)

Ekosistem kontrol dan diagnostik **Smart Key IoT sepeda motor & mobil** (100% lokal / offline) berbasis **BLE 5.0 Direct (tanpa Hotspot), Hotspot ponsel / Wi-Fi, WebSocket 2-arah (Port 81), HTTP REST HMAC-SHA256 (Port 80), dan Remote RF 433MHz**, terdiri dari:

- Aplikasi Android **Autora** (`id.sarama.autora`, **`v2.10.11`**)
- Firmware **Motor ESP32-C3 SuperMini** (`firmware/Sarama_SmartKey_ESP32C3`, **`v3.0.53`**)
- Firmware **Mobil CAR PRO ESP32-C3** (`firmware/Sarama_CarSmartKey_ESP32C3`, **`v3.0.46`**, PCB V4.3 X3)
- Firmware **Motor ESP8266 WeMos D1 Mini (Legacy / Maintenance)** (`firmware/Sarama_SmartKey`, **`v3.1.19`**)
- Desain **PCB KiCad produksi JLCPCB PCBA** (`PCB_MOTOR_ESP8266_X1_V3.1`, `PCB_MOTOR_ESP32C3_X1_V4.0`, dan `PCB_MOBIL_ESP32C3_X3_V4.3`)

---

## Struktur Proyek

```text
.
├── app/                                  # Aplikasi Android (Kotlin + Jetpack Compose + Room + DataStore + BLE 5.0)
│   └── src/
│       ├── main/java/id/sarama/autora/
│       │   ├── data/                     # Room DB, DataStore terenkripsi, PBKDF2 LocalCryptoHelper
│       │   ├── network/                  # BLE 5.0 GATT (MotorBleClient), WebSocket HMAC, HTTP/OTA MD5, mDNS/UDP/ARP
│       │   ├── service/                  # MotorDiscoveryService, WarmUp
│       │   ├── ui/                       # Kokpit Motor & Mobil (3+3 tema), Profil Kendaraan, Jaringan, Setelan
│       │   ├── viewmodel/                # State management & modular action/connection/OTA handlers
│       │   └── widget/                   # Widget layar utama
│       └── test/java/id/sarama/autora/  # Unit test protokol, keamanan, OTA, lokasi parkir & tema multi-kendaraan
├── firmware/
│   ├── Sarama_SmartKey_ESP32C3/          # Firmware Motor V4.0 ESP32-C3 SuperMini (BLE 5.0 + Wi-Fi + VBAT + Smart Crank)
│   ├── Sarama_CarSmartKey_ESP32C3/       # Firmware Mobil V4.3 X3 ESP32-C3 (8-Relay 74HC595 + IMMO_CUT/IGN_SENSE + VBAT)
│   ├── Sarama_SmartKey/                  # Firmware Motor Legacy ESP8266 Wemos D1 Mini (PCB V3.0 / V3.1, maintenance v3.1.19)
│   └── verify_protocol_sync.sh           # Skrip verifikasi otomatis sinkronisasi protokol & flag produksi ESP8266/ESP32-C3
├── hardware/
│   ├── PCB_MOBIL_ESP32C3_X3_V4.3/        # Flagship Mobil V4.3 Box X3 (8-Relay 15A + True Immobilizer + VBAT, JLCPCB PCBA)
│   ├── PCB_MOTOR_ESP32C3_X1_V4.0/        # Motor V4.0 ESP32-C3 (Box Hitam X1, JLCPCB PCBA)
│   └── PCB_MOTOR_ESP8266_X1_V3.1/        # Motor V3.1 Wemos D1 Mini (Box Hitam X1)
├── docs/                                 # Panduan Pengguna, Kartu Cepat, Panduan Teknisi, Checklist QC
└── .github/workflows/ci.yml              # CI & Release otomatis: Android APK, ESP32-C3 Motor/Car BIN, ESP8266 BIN
```

---

## Fitur Utama (`v2.10.11`)

### 1. Aplikasi Android (`Autora` — `id.sarama.autora`)
- **Multi-Kendaraan (Motor & Mobil):** Profil kendaraan terpisah, pindah kendaraan otomatis (BLE + Wi-Fi dengan penyelarasan mode Motor/Mobil otomatis), tema adaptif (3 gaya kokpit Motor + 3 gaya kokpit Mobil), dan isolasi penuh fitur khusus Motor maupun khusus Mobil.
- **Kokpit & Kontrol Cepat:** Kontak ON/OFF, Starter, Langsung Hidup, Keyless Motor (khusus Motor), Central Lock/Unlock, ACC/IG1/IG2, Hazard/Sirene, Mode Panic 30 detik, Hazard Otomatis Pintu (Mobil V4.3), Mode Aman/Normal, Mode Bengkel, Pemanasan Mesin (maks. 10 menit Motor / 15 menit Mobil), Riwayat Kesehatan Aki, Pil Kesehatan Kendaraan proaktif di kokpit (termasuk deteksi baterai remote terenkripsi lemah), Pengingat Ganti Oli/Servis & Pajak STNK per kendaraan, Mode Senyap Malam Otomatis (22.00–06.00, default mati), serta Catatan & Foto Lokasi Parkir terpisah Motor & Mobil (presisi GPS `<5m`, durasi parkir live, Bagikan Lokasi Google Maps, tersimpan otomatis saat dikunci).
- **Perintah Suara Pintar (Offline-First & Balasan TTS `id-ID`):** Tombol mikrofon di kokpit untuk kendali langsung Motor & Mobil **tanpa konfirmasi** pada perintah dasar, dilengkapi balasan ucapan Bahasa Indonesia kontekstual sesuai status real-time kendaraan. Verifikasi pemilik hanya diminta untuk tindakan penurun keamanan (Sensor Getar / Anti-Begal Mobil), pengaturan rahasia/privasi selalu diblokir ke Setelan, dan mematikan mesin hidup lewat suara ditolak demi keselamatan berkendara.
- **Cadangan & Pulihkan Garasi Terenkripsi (`.autora`):** Ekspor/impor profil kendaraan, jadwal servis/STNK, dan tema menggunakan AES-256-GCM + PBKDF2 tanpa menyertakan Kunci Ponsel maupun PIN aplikasi.
- **Keselamatan Transmisi Universal:** Pemilih transmisi **Matic / Manual** dengan konfirmasi posisi Netral pada remote start.
- **Auto Discovery Zero-Touch:** BLE 5.0 Direct (UUID Nordic UART seragam untuk Motor & Mobil), UDP Broadcast (`4210`), mDNS, dan pemindaian subnet/ARP lokal dengan validasi ketat IP privat RFC1918.
- **Akses Cepat:** Widget Layar Utama dan Notifikasi Interaktif (`+1 Menit` pemanasan mesin & `Kunci / Mode Aman` pada pengingat lupa kunci).
- **Keamanan Berlapis:**
  - PIN 4-digit & Pola 3×3 disimpan dalam bentuk **salted PBKDF2-HMAC-SHA256** (`LocalCryptoHelper`).
  - `deviceSerial` dienkripsi menggunakan **Android Keystore AES-256-GCM** dan selalu disamarkan (`••••XXXX`) di tampilan.
  - Kunci aplikasi selaras dengan keamanan perangkat bawaan Android (**BiometricPrompt** — Sidik Jari / Pengenalan Wajah sistem / Kunci Layar).
  - Autentikasi **HTTP & WebSocket Challenge-Response HMAC-SHA256** (nonce sekali pakai) + tanda tangan perintah per sesi.
  - **Verifikasi MD5 otomatis** pada unggahan firmware Wi-Fi OTA.

### 2. Firmware Motor ESP32-C3 (`Sarama_SmartKey_ESP32C3` — `v3.0.53`)
- **BLE 5.0 Direct (`Autora_XXXX`) + Wi-Fi + RF 433MHz** pada PCB `PCB_MOTOR_ESP32C3_X1_V4.0` (6-Relay 15A bebas boot-glitch).
- **Keyless Motor (3 pilihan OEM):** `Mati`, `Buka Mode Aman` (mendekat membuka Mode Aman; menjauh mengunci), dan `Buka dan Nyalakan` (mendekat membuka & menyalakan mesin, termasuk setelah dikunci manual). Menjauh mematikan mesin lewat switch standar samping asli setelah peringatan **4 detik** bila Uji Standar Samping sudah lulus, sehingga motor yang melaju tidak pernah mati karena jarak.
- **Smart Crank & Monitor Aki 12V (`VBAT`):** Auto-cutoff dinamo starter saat alternator mengisi (`>13,4 V`), proteksi cooldown dinamo (maks 3x crank/20 detik + bip umpan balik cooldown 5 detik), auto-OFF kontak idle 2 menit (hanya bila starter belum pernah diputar; setelah itu cukup bip pengingat), batas 5 siklus alarm getar penuh (reset 30 menit; alarm kunci D2 tanpa batas), peringatan aki lemah (`<11,6 V`), peringatan overcharge kiprok (`>14,8 V`), peringatan suhu modul (`≥80°C`), `lastAlarmReason`, serta verifikasi boot sehat / auto-rollback OTA.
- **Setup AP Produksi Terkunci (`COMMERCIAL_LOCKED_SETUP_AP = true`)** dengan timeout idle 10 menit dan proteksi brute-force Serial (lockout 20 detik setelah 6 gagal).

### 3. Firmware Mobil CAR PRO (`Sarama_CarSmartKey_ESP32C3` — `v3.0.46`)
- **PCB Flagship `V4.3_CarSmartKey_X3` (`#define PCB_V43_X3 1`):** 8× Relay 15A (`ON/IG1`, `ACC`, `IG2/AC`, `START`, `UNLOCK`, `LOCK`, `SIRINE`, `SEIN`) melalui `74HC595` + `ULN2803A` (0 boot-glitch).
- **Opsi 1 True Immobilizer:** `GPIO20` didedikasikan sebagai `IMMO_CUT` (*Fail-Secure NO* relay eksternal Fuel Pump/ECU) dan `GPIO21` sebagai `IGN_SENSE` (deteksi jumper paksa `+12V` pada `IG1` melalui optocoupler U8).
- **Input Sensor Mandiri (0 Shared ADC):** Rem Kaki (`U4`), Pintu (`U5`), Rem Tangan/Netral `HBK` (`U7`), Getar `SW-420` (`GPIO6`), dan `VBAT` (`220k/33k`).
- **PIN Darurat Hybrid & Proteksi Pintu:** Buka darurat Mode Aman lewat *injak rem + tahan Push Start 3 detik* lalu lepas rem dan ketuk 4 digit (1–5), tunda *BLE Auto-Lock* selama pintu terbuka, peringatan 3x bip saat kunci manual dengan pintu terbuka, batas mesin idle **15 menit**, peringatan suhu modul (`≥80°C`), `lastAlarmReason`, dan auto-rollback OTA.
- **Kunci Otomatis Rem:** terkunci pada injakan rem pertama sesudah starter (bila semua pintu tertutup), terbuka ±1 detik sesudah mesin dimatikan, menghormati buka kunci manual, dan tidak mengunci saat anti-begal berjalan.
- **Remote (2 pilihan izin tanpa opsi waktu):** `Wajib ponsel` atau `Tanpa ponsel`. Tombol 4 menghidupkan dan mematikan mesin hanya saat rem tangan aktif. Remote biasa punya izin sendiri (`rfBiasaTanpaHp`).

### 4. Firmware Motor ESP8266 Legacy (`Sarama_SmartKey` — `v3.1.19`, Maintenance)
- Branch pemeliharaan untuk PCB lama **Wemos D1 Mini (`PCB_V3.0` / `PCB_V3.1`)** tanpa BLE 5.0, dengan paritas protokol HTTP HMAC-SHA256, WebSocket `protoVer:2`, dan fitur keamanan yang sama dengan Motor ESP32-C3.
- **Fitur setara ESP32-C3:** remote rolling code HCS301, 2 pilihan izin remote (`Wajib ponsel` / `Tanpa ponsel`), Keyless 3 mode (`Mati`, `Buka Mode Aman`, `Buka dan Nyalakan`), dan tombol 4 untuk menghidupkan serta mematikan. Yang tidak ada: Bluetooth, sensor aki, dan sensor suhu.
- **Dua remote per jenis (ketiga firmware):** Utama dan Cadangan untuk remote biasa (`remote_biasa.h`) dan rolling code (`rolling_remote.h`), dihapus satu per satu.
- **Remote biasa punya izin sendiri (`rfBiasaTanpaHp`):** pada unit baru yang sudah punya PIN Darurat, Buka dan Mesin dari remote biasa hanya bekerja saat ponsel dekat, karena sinyalnya bisa direkam dan diputar ulang. Tanpa PIN Darurat remote tidak dibatasi. Unit lama yang remotenya sudah terdaftar tetap memakai aturan lamanya.
- **Penyimpanan tahan putus daya (`vault.h`):** setelan ditulis bergilir di 8 sektor flash dan yang lama baru dihapus setelah yang baru utuh. Tidak ada penulisan saat starter berputar. Data dari versi lama dipindahkan otomatis.
- **Wajib memakai pembagian flash `4MB (FS:2MB OTA:~1019KB)`** (bawaan `d1_mini`). Ujung area FS dipakai `vault.h`; tanpa area FS, penyimpanan kembali ke cara lama dan remote rolling code hilang saat restart.
- **Timer pemutus starter:** starter dilepas paling lama 1,2 detik setelah program tertahan jaringan.
- Default `COMMERCIAL_LOCKED_SETUP_AP = true` untuk mode produksi massal berstiker sesuai [`docs/CHECKLIST_QC_PRODUKSI.md`](docs/CHECKLIST_QC_PRODUKSI.md).

---

## Dokumentasi Produk & Produksi

- **[Buku Panduan Pengguna (Pembeli)](docs/PANDUAN_PENGGUNA.md)** — panduan pemasangan awal, mode kendaraan, Remote RF 4 tombol, fitur pintar, kamus bunyi buzzer, dan FAQ.
- **[Kartu Panduan Cepat (Siap Cetak Boks)](docs/KARTU_PANDUAN_CEPAT.html)** — kartu ringkas 1 halaman siap cetak A4/A5 untuk diselipkan di boks produk.
- **[Panduan Instalasi & Wiring Teknisi](docs/PANDUAN_INSTALASI_TEKNISI.md)** — skema pin PCB, penyetelan trimpot sensor getar, dan kalibrasi motor injeksi vs karburator.
- **[SOP Flashing & Checklist QC Produksi](docs/CHECKLIST_QC_PRODUKSI.md)** — panduan flash, saklar `COMMERCIAL_LOCKED_SETUP_AP`, dan langkah cek kualitas sebelum masuk boks.
- **[Detail PCB Flagship Mobil V4.3 X3](hardware/PCB_MOBIL_ESP32C3_X3_V4.3/README.md)** — pinout 4 soket Plug-and-Play (22 pin), BOM/CPL JLCPCB PCBA, dan catatan hardware.
- **[Detail PCB Motor V4.0 ESP32-C3 X1](hardware/PCB_MOTOR_ESP32C3_X1_V4.0/README.md)** — skematik, pinout, dan Gerber/PCBA JLCPCB.
- **[Detail PCB Motor V3.1 ESP8266 X1](hardware/PCB_MOTOR_ESP8266_X1_V3.1/README.md)** — skematik, wiring NMAX, dan Gerber/PCBA JLCPCB.

---

## Cara Build & Pengujian

### 1. Aplikasi Android
Membutuhkan **JDK 21** dan **Android SDK 36.1**.

```bash
# Jalankan seluruh unit test
./gradlew testDebugUnitTest

# Jalankan Android Lint
./gradlew lintDebug

# Build APK debug
./gradlew assembleDebug
```

### 2. Verifikasi Sinkronisasi Protokol & Flag Produksi ESP8266 / ESP32-C3
```bash
bash firmware/verify_protocol_sync.sh
```

### 3. Firmware ESP32-C3 Motor (`v3.0.53`) & Mobil (`v3.0.46`)
Library wajib di Arduino IDE / `arduino-cli`:
1. `WebSockets` (`2.7.2`, Markus Sattler / Links2004)
2. `rc-switch` (`2.6.4`, sui77)
3. `NimBLE-Arduino` (`2.2.3`)

Kompilasi melalui `arduino-cli` (**wajib `CDCOnBoot=cdc`** agar `GPIO20`/`GPIO21` bebas dari UART0):
```bash
arduino-cli core install esp32:esp32@3.1.1 --additional-urls https://espressif.github.io/arduino-esp32/package_esp32_index.json
arduino-cli lib install "WebSockets@2.7.2" "rc-switch@2.6.4" "NimBLE-Arduino@2.2.3"

# Motor ESP32-C3 (PCB V4.0 X1)
arduino-cli compile --fqbn esp32:esp32:esp32c3:CDCOnBoot=cdc,PartitionScheme=min_spiffs firmware/Sarama_SmartKey_ESP32C3

# Mobil CAR PRO ESP32-C3 (PCB V4.3 X3)
arduino-cli compile --fqbn esp32:esp32:esp32c3:CDCOnBoot=cdc,PartitionScheme=min_spiffs firmware/Sarama_CarSmartKey_ESP32C3
```

### 4. Firmware ESP8266 Legacy (`v3.1.19`)
```bash
arduino-cli core install esp8266:esp8266@3.1.2 --additional-urls https://arduino.esp8266.com/stable/package_esp8266com_index.json
arduino-cli lib install "WebSockets@2.7.2" "rc-switch@2.6.4"
arduino-cli compile --fqbn esp8266:esp8266:d1_mini:mmu=4816,xtal=160 firmware/Sarama_SmartKey
```
