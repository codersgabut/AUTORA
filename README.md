# Bikora — Sarama SmartKey IoT Automotive Ecosystem (Motor & Mobil)

Ekosistem kontrol dan diagnostik **Smart Key IoT sepeda motor & mobil** (100% lokal / offline) berbasis **BLE 5.0 Direct (tanpa Hotspot), Hotspot HP / Wi-Fi, WebSocket 2-arah (Port 81), HTTP REST (Port 80), dan Remote RF 433MHz**, terdiri dari:

- Aplikasi Android **Bikora** (`com.sarama.motor`, **`v2.6.24`**)
- Firmware **Motor ESP32-C3 SuperMini** (`firmware/Sarama_SmartKey_ESP32C3`, **`v2.6.24`**)
- Firmware **Mobil BIKORA CAR PRO ESP32-C3** (`firmware/Sarama_CarSmartKey_ESP32C3`, **`v2.6.24`**, PCB V4.3 X3)
- Firmware **Motor ESP8266 WeMos D1 Mini (Legacy / Maintenance)** (`firmware/Sarama_SmartKey`, **`v2.6.5`**)
- Desain **PCB KiCad produksi JLCPCB PCBA** (`PCB_V3.1_X1`, `PCB_V4.0_ESP32C3_X1`, dan `PCB_V4.3_CarSmartKey_X3`)

---

## Struktur Proyek

```text
.
├── app/                                  # Aplikasi Android (Kotlin + Jetpack Compose + Room + DataStore + BLE 5.0)
│   └── src/
│       ├── main/java/com/sarama/motor/
│       │   ├── data/                     # Room DB, DataStore terenkripsi, PBKDF2 LocalCryptoHelper, AuxChannelConfig
│       │   ├── network/                  # BLE 5.0 GATT (MotorBleClient), WebSocket HMAC, HTTP/OTA MD5, mDNS/UDP/ARP
│       │   ├── service/                  # FloatingControlService (Wi-Fi & BLE), MotorDiscoveryService, QuickTile, WarmUp
│       │   ├── ui/                       # Kokpit Motor & Mobil, Mode Sarung Tangan, Profil Kendaraan, Jaringan, Setelan
│       │   ├── viewmodel/                # State management & modular action/connection/OTA/voice handlers
│       │   ├── voice/                    # Mesin perintah suara offline bahasa Indonesia
│       │   └── widget/                   # Widget layar utama
│       └── test/java/com/sarama/motor/   # Unit test protokol, keamanan, OTA, voice, & tema multi-kendaraan
├── firmware/
│   ├── Sarama_SmartKey_ESP32C3/          # Firmware Motor V4.0 ESP32-C3 SuperMini (BLE 5.0 + Wi-Fi + VBAT + Smart Crank)
│   ├── Sarama_CarSmartKey_ESP32C3/       # Firmware Mobil V4.3 X3 ESP32-C3 (8-Relay 74HC595 + 2x Programmable AUX + VBAT)
│   ├── Sarama_SmartKey/                  # Firmware Motor Legacy ESP8266 Wemos D1 Mini (PCB V3.0 / V3.1, maintenance v2.6.5)
│   └── verify_protocol_sync.sh           # Skrip verifikasi otomatis sinkronisasi protokol & flag produksi ESP32-C3
├── hardware/
│   ├── PCB_V4.3_CarSmartKey_X3/          # Flagship Mobil V4.3 Box X3 (8-Relay 15A + 2x AUX AO3400A + VBAT, JLCPCB PCBA)
│   ├── PCB_V4.0_ESP32C3_X1/              # Motor V4.0 ESP32-C3 (Box Hitam X1, JLCPCB PCBA)
│   └── PCB_V3.1_X1/                      # Motor V3.1 Wemos D1 Mini (Box Hitam X1)
├── docs/                                 # Panduan Pengguna, Kartu Cepat, Panduan Teknisi, Checklist QC
└── .github/workflows/ci.yml              # CI & Release otomatis: Android APK, ESP32-C3 Motor/Car BIN, ESP8266 BIN
```

---

## Fitur Utama (`v2.6.24`)

### 1. Aplikasi Android (`Bikora` — `com.sarama.motor`)
- **Multi-Kendaraan (Motor & Mobil):** Profil kendaraan terpisah, tema adaptif, dan kokpit khusus Motor maupun Mobil.
- **Kokpit & Kontrol Cepat:** Kontak ON/OFF, Starter, Langsung Hidup, Buka Jok (Motor), Central Lock/Unlock, ACC/IG1/IG2, Hazard/Sirine, Mode Aman/Normal, Mode Bengkel, Mode Sarung Tangan, Pemanasan Mesin, Perawatan Berkala, Riwayat Kesehatan Aki, dan Catatan Lokasi Parkir.
- **Programmable AUX1 & AUX2 (Mobil V4.3 X3):** Preset 1-klik (Buka Bagasi, Welcome Light, Auto-Tutup Kaca, dll.), pilihan mode output (pulsa/timer/toggle), pemicu otomatis, pengaman saat kontak ON, dan telemetri status live `AUX1`/`AUX2`.
- **Keselamatan Transmisi Universal:** Pemilih transmisi **Matic / Manual** dengan konfirmasi posisi Netral pada remote start, perintah suara, dan kontrol goyang (Shake).
- **Auto Discovery Zero-Touch:** BLE 5.0 Direct (UUID Nordic UART seragam untuk Motor & Mobil), UDP Broadcast (`4210`), mDNS, dan pemindaian subnet/ARP lokal dengan validasi ketat IP privat RFC1918.
- **Akses Cepat & Kontrol Alternatif:** Floating Control Overlay, Quick Settings Tile, Widget Layar Utama, Kontrol Goyang (Shake), dan Perintah Suara Offline Bahasa Indonesia.
- **Keamanan Berlapis:**
  - PIN 4-digit & Pola 3×3 disimpan dalam bentuk **salted PBKDF2-HMAC-SHA256** (`LocalCryptoHelper`).
  - `deviceSerial` dienkripsi menggunakan **Android Keystore AES-256-GCM**.
  - Kunci aplikasi selaras dengan keamanan perangkat bawaan Android (**BiometricPrompt** — Sidik Jari / Pengenalan Wajah sistem / Kunci Layar).
  - Autentikasi **WebSocket Challenge-Response HMAC-SHA256** (nonce sekali pakai).
  - **Verifikasi MD5 otomatis** pada unggahan firmware Wi-Fi OTA.

### 2. Firmware Motor ESP32-C3 (`Sarama_SmartKey_ESP32C3` — `v2.6.24`)
- **BLE 5.0 Direct (`Bikora_XXXX`) + Wi-Fi + RF 433MHz** pada PCB `PCB_V4.0_ESP32C3_X1` (6-Relay 15A bebas boot-glitch).
- **Smart Crank & Monitor Aki 12V (`VBAT`):** Auto-cutoff dinamo starter saat alternator mengisi (`>13,4 V`), proteksi cooldown dinamo (maks 3x crank/20 detik), peringatan aki lemah (`<11,6 V`), dan peringatan overcharge kiprok (`>14,8 V`).
- **Setup AP Produksi Terkunci (`COMMERCIAL_LOCKED_SETUP_AP = true`)** dengan timeout idle 10 menit dan proteksi brute-force Serial (lockout 20 detik setelah 6 gagal).

### 3. Firmware Mobil BIKORA CAR PRO (`Sarama_CarSmartKey_ESP32C3` — `v2.6.24`)
- **PCB Flagship `V4.3_CarSmartKey_X3` (`#define PCB_V43_X3 1`):** 8× Relay 15A (`ON/IG1`, `ACC`, `IG2/AC`, `START`, `UNLOCK`, `LOCK`, `SIRINE`, `SEIN`) melalui `74HC595` + `ULN2803A` (0 boot-glitch).
- **2× Output Programmable AUX Open-Drain `AO3400A`:** `AUX1` (`GPIO20` / Pin 5) dan `AUX2` (`GPIO21` / Pin 6). *(Catatan: `GPIO21` berbagi dengan `U0TXD` ROM bootloader sehingga memiliki pulsa boot ~50 ms; gunakan `AUX1` untuk beban sensitif seperti solenoid bagasi.)*
- **Input Sensor Mandiri (0 Shared ADC):** Rem Kaki (`U4`), Pintu (`U5`), Rem Tangan/Netral `HBK` (`U7`), Getar `SW-420` (`GPIO6`), dan `VBAT` (`100k/22k`).
- **Anti-Replay RF 433MHz (`RF_STATIC_ALLOW_UNLOCK_START = false`):** Remote RF statis hanya diizinkan untuk LOCK/Mode Aman kecuali BLE terautentikasi berada dekat.

### 4. Firmware Motor ESP8266 Legacy (`Sarama_SmartKey` — `v2.6.5`, Maintenance)
- Branch pemeliharaan untuk PCB lama **Wemos D1 Mini (`PCB_V3.0` / `PCB_V3.1`)** tanpa BLE 5.0.
- Default `COMMERCIAL_LOCKED_SETUP_AP = false` untuk mendukung pemasangan mandiri/DIY tanpa stiker Serial; ubah ke `true` untuk mode produksi massal berstiker sesuai [`docs/CHECKLIST_QC_PRODUKSI.md`](docs/CHECKLIST_QC_PRODUKSI.md).

---

## Dokumentasi Produk & Produksi

- **[Buku Panduan Pengguna (Pembeli)](docs/PANDUAN_PENGGUNA.md)** — panduan pemasangan awal, mode kendaraan, Remote RF 4 tombol, fitur pintar, kamus bunyi buzzer, dan FAQ.
- **[Kartu Panduan Cepat (Siap Cetak Boks)](docs/KARTU_PANDUAN_CEPAT.html)** — kartu ringkas 1 halaman siap cetak A4/A5 untuk diselipkan di boks produk.
- **[Panduan Instalasi & Wiring Teknisi](docs/PANDUAN_INSTALASI_TEKNISI.md)** — skema pin PCB, penyetelan trimpot sensor getar, dan kalibrasi motor injeksi vs karburator.
- **[SOP Flashing & Checklist QC Produksi](docs/CHECKLIST_QC_PRODUKSI.md)** — panduan flash, saklar `COMMERCIAL_LOCKED_SETUP_AP`, dan 10 langkah cek kualitas sebelum masuk boks.
- **[Detail PCB Flagship Mobil V4.3 X3](hardware/PCB_V4.3_CarSmartKey_X3/README.md)** — pinout 4 soket Plug-and-Play (22 pin), BOM/CPL JLCPCB PCBA, dan catatan hardware.
- **[Detail PCB Motor V4.0 ESP32-C3 X1](hardware/PCB_V4.0_ESP32C3_X1/README.md)** — skematik, pinout, dan Gerber/PCBA JLCPCB.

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

### 2. Verifikasi Sinkronisasi Protokol & Flag Produksi ESP32-C3
```bash
bash firmware/verify_protocol_sync.sh
```

### 3. Firmware ESP32-C3 Motor & Mobil (`v2.6.24`)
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

# Mobil BIKORA CAR PRO ESP32-C3 (PCB V4.3 X3)
arduino-cli compile --fqbn esp32:esp32:esp32c3:CDCOnBoot=cdc,PartitionScheme=min_spiffs firmware/Sarama_CarSmartKey_ESP32C3
```

### 4. Firmware ESP8266 Legacy (`v2.6.5`)
```bash
arduino-cli core install esp8266:esp8266@3.1.2 --additional-urls https://arduino.esp8266.com/stable/package_esp8266com_index.json
arduino-cli lib install "WebSockets@2.7.2" "rc-switch@2.6.4"
arduino-cli compile --fqbn esp8266:esp8266:d1_mini:mmu=4816 firmware/Sarama_SmartKey
```
