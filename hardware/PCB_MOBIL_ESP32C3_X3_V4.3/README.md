# PCB Autora Car Smart Key Controller — AUTORA CAR PRO V4.3 X3 True Immobilizer (`ESP32-C3`, 8-Relay + `IMMO_CUT` + `IGN_SENSE` + `VBAT`, `94,0 × 68,5 mm`)

Desain PCB flagship khusus **Mobil** **`AUTORA CAR PRO V4.3 X3`** (`CAR-PRO-V4.3-X3`) berbasis **`ESP32-C3 SuperMini`** berukuran presisi **`94,0 × 68,5 mm`** dengan **4 coakan bulat sudut (`R = 7,5 mm`)** agar masuk penuh ke dalam **Box Hitam X3 (`100 × 75 × 35 mm`)** dengan mode pemasangan **SMD-Up / Relay-Down** — saat tutup Box X3 dibuka, hanya tampak sisi SMD yang super bersih, LED indikator `PWR`, dan tombol `SW1 RESET` SMD.

---

## Fitur Utama *True Immobilizer* (Opsi 1 — Fokus Keamanan Penuh)
- **8× Relay 15A Mandiri (`HKE CMA51H-S-DC12V-C`):** `K1 (ON/IG1)`, `K2 (ACC)`, `K8 (IG2/AC)`, `K3 (START)`, `K4 (UNLOCK)`, `K5 (LOCK)`, `K6 (SIRINE/KLAKSON)`, `K7 (SEIN/HAZARD)` via `74HC595D` + `ULN2803A` dengan **delay `/OE` Schmitt-trigger (`U9 SN74LVC1G14` + `R31 47k` + `C14 22µF` + `D17 1N4148W`, ~500–650 ms)** — **0 glitch klik relay saat power-up maupun brownout** tanpa mengorbankan 1 pun pin GPIO.
- **Gembok 2 — Dedicated `IMMO_CUT (-)` (`GPIO20`, 0-Glitch saat boot):**
  - Driver `Q1 AO3422` (55V 2,1A) + **proteksi arus lebih `PTC1` 500 mA hold / 30 V (`BHFUSE BSMD1206-050-30V`)** + Flyback `D11 M7` untuk menggerakkan **Relay Otomotif Eksternal 30A/40A (Normally Open)** yang disembunyikan di boks sekring / ruang mesin guna memutus seri jalur **Fuel Pump / ECU Main**.
  - Jika kabel `+12V` atau `GND` modul dilepas, Gembok 1 (`K1..K3, K8`) dan Gembok 2 (`IMMO_CUT`) sama-sama terbuka (**OPEN**) → mobil mati total walau kabel kolom setir di-*jumper*.
- **Deteksi Jumper Paksa — `IGN_SENSE (+12V)` (`GPIO21`, Optocoupler `U8 PC817SC`):**
  - Mendeteksi suntikan `+12V` ilegal pada kabel `IG1` sisi mobil saat Mode Aman / mesin mati → alarm langsung meraung & immobilizer terkunci permanen.
- **Sensor Voltase Aki (`VBAT`, `220k / 33k` + klem `D14 BAT54S` — hanya `0,05 mA`, identik Motor `V4.0`):** Bebas *clipping* ADC ESP32-C3 hingga `18 V` (`15,0 V = 1,96 V ADC`), Auto-Stop Cranking begitu alternator hidup (`>13,4 V`), monitor Voltase Aki real-time di aplikasi, dan peringatan aki lemah (`<11,6 V`).
- **Semua Input Sensor Mandiri (0 Shared ADC):** `REM` (`U4 PC817SC`, `GPIO3`), `PINTU` (`U5 PC817SC` + anti-reverse `D15`, `GPIO4`), `HBK / Netral` (`U7 PC817SC` + anti-reverse `D16`, `GPIO5`), `IGN_SENSE` (`U8 PC817SC`, `GPIO21`), dan `SW-420` Getar (`GPIO6`).

---

## 4 Soket Plug-and-Play Sisi Bawah (`22 Pin` — Standar Warna Kabel OEM)

### 1. `J_PWR` — Soket Power, Ignition & Sein (`VH 3.96 mm 7-Pin Siku`)
| Pin | Warna Kabel OEM | Fungsi | Relay / Sumber | Lebar Jalur |
| :-: | :--- | :--- | :--- | :-: |
| **1** | **MERAH** | Input `+12V` Aki *(via sekring luar 10A)* | Bus `B_PLUS` | Bidang tembaga *(leher tersempit ±2,1 mm)* |
| **2** | **HITAM** | **Ground / Massa Body** | `GND` *(Copper Pour Top & Bot)* | Solid Plane |
| **3** | **BIRU** | Output **ACC** *(Audio / Spion)* | `K2` (`74HC595` QB) | Bidang tembaga *(leher tersempit ±2 mm)* |
| **4** | **PUTIH** | Output **ON / IG1** *(ECU Mesin)* | `K1` (`74HC595` QA) | Bidang tembaga *(leher tersempit ±2 mm)* |
| **5** | **HIJAU** | Output **IG2 / AC** *(mati saat cranking persis OEM)* | `K8` (`74HC595` QH) | Bidang tembaga *(leher tersempit ±2 mm)* |
| **6** | **KUNING** | Output **START** *(Auto-Stop via VBAT)* | `K3` (`74HC595` QC) | Bidang tembaga *(leher tersempit ±2 mm)* |
| **7** | **COKLAT** | Output **SEIN / HAZARD (+12V)** | `K7` (`74HC595` QG) | Bidang tembaga *(leher tersempit ±2 mm)* |

> **Catatan batas arus:** pin `JST-VH 3.96 mm` (`J_PWR`) hanya **10 A per pin** (kabel AWG 16). Pin 1 (`B+`) membawa jumlah seluruh keluaran, jadi pasang **sekring luar 10 A** di dekat aki dan jaga total beban di bawah 10 A. Beban besar (blower AC, solenoid starter, lampu utama) wajib lewat **relay eksternal 30A**, bukan langsung dari `J_PWR`.
> Bidang tembaga ada di sisi **Top** (`POWER_ZONES` di `tools/design.py`). Perkiraan hitungan dari tembaga papan ini (1 oz, udara diam, belum diukur di papan fisik): naik ±19–34 °C saat satu keluaran memikul 10 A, dan ±21 °C saat hazard 8 A.

### 2. `J_CL` — Soket Central Lock Universal (`JST-XH 2.54 mm 6-Pin Siku`)
*(Rating `JST-XH` adalah **3 A kontinu**; sangat aman untuk trigger modul Central Lock / motor actuator pulsa singkat <0,6 detik. Jika aktuator aftermarket menarik >5 A, gunakan relay tambahan dekat pintu.)*
| Pin | Warna Kabel OEM | Fungsi | Relay |
| :-: | :--- | :--- | :--- |
| **1** | **ORANYE** | **UNLOCK — NC** | `K4` Pin 5 |
| **2** | **PUTIH** | **UNLOCK — COM** | `K4` Pin 3 |
| **3** | **KUNING** | **UNLOCK — NO** | `K4` Pin 4 |
| **4** | **ORANYE / HITAM** | **LOCK — NC** | `K5` Pin 5 |
| **5** | **PUTIH / HITAM** | **LOCK — COM** | `K5` Pin 3 |
| **6** | **KUNING / HITAM** | **LOCK — NO** | `K5` Pin 4 |

### 3. `J_SENS` — Soket Sensor, Sirine, Gembok 2 `IMMO_CUT` & `IGN_SENSE` (`JST-XH 2.54 mm 6-Pin Siku`)
| Pin | Warna Kabel OEM | Fungsi | Rangkaian & GPIO |
| :-: | :--- | :--- | :--- |
| **1** | **ORANYE** | Switch **REM KAKI** (`+12V`) | `D8 M7` seri `R16 2k2` → `U4 PC817C` → `GPIO3` (Active-LOW) |
| **2** | **BIRU** | Switch **PINTU** (`GND`) *(bisa paralel Kap Mesin via dioda)* | `U5 PC817C` + `D15 1N4148W` → `GPIO4` (Active-LOW) |
| **3** | **UNGU** | Switch **REM TANGAN / NETRAL (`HBK`)** (`GND`) | `U7 PC817C` (`R28 2k2` +5V) + `D16 1N4148W` → `GPIO5` (Active-LOW) |
| **4** | **PINK** | Output **`+12V` Sirine / Klakson** | `K6` (`74HC595` QF, maks 3 A lewat pin `JST-XH`; gunakan relay eksternal untuk klakson besar) |
| **5** | **ABU-ABU** | **`IMMO_CUT (-)` — Gembok 2 Fuel Pump / ECU** | `Q1 AO3422` (55V, `GPIO20`) + `PTC1 500mA/30V` + `D11 M7` → koil Relay Eksternal NO 30A |
| **6** | **HIJAU / PUTIH** | **`IGN_SENSE (+12V)` — Deteksi Jumper Paksa IG1** | `D13 M7` seri `R37 2k2` → `U8 PC817C` → `GPIO21` (Active-LOW) |

### 4. `J_BTN` — Soket Tombol Push Start-Stop (`JST-XH 2.54 mm 3-Pin Siku`)
| Pin | Warna Kabel OEM | Fungsi |
| :-: | :--- | :--- |
| **1** | **KUNING** | Signal Tombol Push Start-Stop (`D5 M7` + `10k` → `GPIO1`, Active-LOW ke GND) |
| **2** | **MERAH** | `+5V` LED Ring Tombol |
| **3** | **HITAM** | `GND` Tombol |

> **Catatan Instalasi Penting (Keamanan Kelistrikan):**
> - **Koil `+12V` Relay Eksternal `IMMO_CUT`:** Wajib diambil dari **`B+` konstan** (bukan `IG1`) agar saat kunci mati/alarm aktif tidak terjadi arus balik (*back-feed*) melewati dioda flyback `D11 (M7)` ke jalur utama `+12V` modul.
> - **Kabel `J_BTN` Pin 2 (`+5V` LED Ring):** Disarankan menambahkan sekring mini / PTC inline kecil (`100–250 mA`) di jalur kabel luar menuju tombol dasbor supaya korslet kabel tombol tidak menjatuhkan rel `+5V` modul.
> - **Sensor Getar `J_VIB` (`SW-420`):** Disuplai **`3,3 V`** dari modul; pastikan menggunakan modul `SW-420` berbasis komparator LM393 yang bekerja normal di `3,3 V` dan setel trimpot sensitivitas sesuai lokasi bodi mobil.

---

## Cara Pesan PCBA di JLCPCB (1-Side Bottom SMT, Opsi 1 True Immobilizer)
1. *(Jika baru menarik perubahan dari repo)* Regenerasi `.kicad_pcb`, Gerber, & CPL di mesin yang memiliki KiCad 7 + Freerouting:
   ```bash
   cd hardware/PCB_MOBIL_ESP32C3_X3_V4.3
   python3 tools/gen_schematic.py
   python3 tools/gen_pcb.py
   # Autoroute (Freerouting 1.9.0) hanya bila letak komponen/net berubah; hasil terakhir sudah disimpan di tools/*.ses.
   # Bila diulang, hapus tools/extra_wires.json (pelengkap khusus untuk hasil .ses yang tersimpan) lalu cek drc_report.txt.
   # java -jar freerouting.jar -de tools/Autora_MOBIL_ESP32C3_X3_V4.3.dsn -do tools/Autora_MOBIL_ESP32C3_X3_V4.3.ses -mp 60 -mt 0
   python3 tools/gen_pcb.py --finish tools/Autora_MOBIL_ESP32C3_X3_V4.3.ses
   python3 tools/export_outputs.py
   ```
2. Upload [`output/Autora_MOBIL_ESP32C3_X3_V4.3_Gerber_JLCPCB.zip`](output/Autora_MOBIL_ESP32C3_X3_V4.3_Gerber_JLCPCB.zip) (**2-Layer**, **1,6 mm**, **1 oz copper**, **94,0 × 68,5 mm**; arus besar lewat bidang tembaga lebar di sisi Top).
3. Aktifkan **PCB Assembly → Bottom Side Only**, upload [`output/Autora_MOBIL_ESP32C3_X3_V4.3_BOM_PCBA_SMT.csv`](output/Autora_MOBIL_ESP32C3_X3_V4.3_BOM_PCBA_SMT.csv) & [`output/Autora_MOBIL_ESP32C3_X3_V4.3_CPL_PCBA_SMT.csv`](output/Autora_MOBIL_ESP32C3_X3_V4.3_CPL_PCBA_SMT.csv) (**71 part SMD Bottom**, sudah termasuk buck ultra-hemat **`TI LMR14020SDDA` (`Iq = 40 µA`) + `L1 10 µH 3A`**, `74HC595D` + `U9 SN74LVC1G14` `/OE` 0-glitch, `ULN2803A`, `Q1 AO3422 55V`, `PTC1 500mA/30V`, `D2/D9 SS310 100V`, `C2 10uF/50V 1206`, `D14 BAT54S`, `D15/D16/D17 1N4148W`, `4× PC817SC`, dan `SW1 RESET` SMD 6×6 mm). **Selalu cek orientasi Pin-1 / polaritas di JLCPCB 3D Preview sebelum checkout.**
4. Solder manual sisi Top: **8× Relay `CMA51H-S-DC12V-C`**, `ESP32-C3 SuperMini` (`2×8` Female Header), `C1` (`330 µF/35 V`), `JP1` (`RX500`), `J_VIB` (`SW-420`), dan **4 soket siku bawah** (`J_PWR`, `J_CL`, `J_SENS`, `J_BTN`). *(Tanpa perlu elko THT `C3B` lagi karena `LMR14020SDDA` menggunakan `2× 22 µF` MLCC 0805 anti kering).*
5. **Firmware:** Pastikan `#define PCB_V43_X3 1` dan `BATTERY_DIVIDER_RATIO = (220.0f + 33.0f) / 33.0f` di [`firmware/Sarama_CarSmartKey_ESP32C3/config.h`](../../firmware/Sarama_CarSmartKey_ESP32C3/config.h) dan **WAJIB aktifkan `USB CDC On Boot: Enabled` (`CDCOnBoot=cdc`)** saat compile agar `GPIO20`/`GPIO21` (`IMMO_CUT`/`IGN_SENSE`) tidak dipakai oleh UART0.
   - *Catatan produksi `GPIO21` (`IGN_SENSE`) & `GPIO20` (`IMMO_CUT`):* kedua pin ini adalah `U0TXD`/`U0RXD` ROM bootloader. Saat produksi, disarankan menonaktifkan pesan boot ROM lewat eFuse `UART_PRINT_CONTROL` (agar `GPIO21` tidak beradu *push-pull* dengan keluaran optocoupler `U8` saat reset/power-on), serta menambahkan resistor seri **1k–4,7kΩ** di jalur `U8 → GPIO21` pada revisi PCB berikutnya.
