# PCB Autora Car Smart Key Controller — AUTORA CAR PRO V4.3 X3 True Immobilizer (`ESP32-C3`, 8-Relay + `IMMO_CUT` + `IGN_SENSE` + `VBAT`, `94,0 × 68,5 mm`)

Desain PCB flagship khusus **Mobil** **`AUTORA CAR PRO V4.3 X3`** (`CAR-PRO-V4.3-X3`) berbasis **`ESP32-C3 SuperMini`** berukuran presisi **`94,0 × 68,5 mm`** dengan **4 coakan bulat sudut (`R = 7,5 mm`)** agar masuk penuh ke dalam **Box Hitam X3 (`100 × 75 × 35 mm`)** dengan mode pemasangan **SMD-Up / Relay-Down** — saat tutup Box X3 dibuka, hanya tampak sisi SMD yang super bersih, LED indikator `PWR`, dan tombol `SW1 RESET` SMD.

---

## Fitur Utama *True Immobilizer* (Opsi 1 — Fokus Keamanan Penuh)
- **8× Relay 15A Mandiri (`HKE CMA51H-S-DC12V-C`):** `K1 (ON/IG1)`, `K2 (ACC)`, `K8 (IG2/AC)`, `K3 (START)`, `K4 (UNLOCK)`, `K5 (LOCK)`, `K6 (SIRINE/KLAKSON)`, `K7 (SEIN/HAZARD)` via `74HC595D` + `ULN2803A` (dengan RC Power-On Reset `/MR` — **0 glitch relay saat boot**).
- **Gembok 2 — Dedicated `IMMO_CUT (-)` (`GPIO20`, 0-Glitch saat boot):**
  - Driver `Q1 AO3422` (55V 2,1A) + **proteksi arus lebih `PTC1` 500 mA / 30 V** + Flyback `D11 M7` untuk menggerakkan **Relay Otomotif Eksternal 30A/40A (Normally Open)** yang disembunyikan di boks sekring / ruang mesin guna memutus seri jalur **Fuel Pump / ECU Main**.
  - Jika kabel `+12V` atau `GND` modul dilepas, Gembok 1 (`K1..K3, K8`) dan Gembok 2 (`IMMO_CUT`) sama-sama terbuka (**OPEN**) → mobil mati total walau kabel kolom setir di-*jumper*.
- **Deteksi Jumper Paksa — `IGN_SENSE (+12V)` (`GPIO21`, Optocoupler `U8 PC817SC`):**
  - Mendeteksi suntikan `+12V` ilegal pada kabel `IG1` sisi mobil saat Mode Aman / mesin mati → alarm langsung meraung & immobilizer terkunci permanen.
- **Sensor Voltase Aki (`VBAT`, `100k / 22k` + klem `D14 BAT54S` — hanya `0,1 mA`):** Auto-Stop Cranking begitu alternator hidup (`>13,4 V`), monitor Voltase Aki real-time di aplikasi, dan peringatan aki lemah (`<11,6 V`).
- **Semua Input Sensor Mandiri (0 Shared ADC):** `REM` (`U4 PC817C`, `GPIO3`), `PINTU` (`U5 PC817C` + anti-reverse `D15`, `GPIO4`), `HBK / Netral` (`U7 PC817C` + anti-reverse `D16`, `GPIO5`), `IGN_SENSE` (`U8 PC817C`, `GPIO21`), dan `SW-420` Getar (`GPIO6`).

---

## 4 Soket Plug-and-Play Sisi Bawah (`22 Pin` — Standar Warna Kabel OEM)

### 1. `J_PWR` — Soket Power, Ignition & Sein (`VH 3.96 mm 7-Pin Siku`)
| Pin | Warna Kabel OEM | Fungsi | Relay / Sumber | Lebar Jalur |
| :-: | :--- | :--- | :--- | :-: |
| **1** | **MERAH** | Input `+12V` Aki *(via sekring luar 15–30A)* | Bus `B_PLUS` | `2,00 mm` *(1 oz + tebalkan timah/kawat)* |
| **2** | **HITAM** | **Ground / Massa Body** | `GND` *(Copper Pour Top & Bot)* | Solid Plane |
| **3** | **BIRU** | Output **ACC** *(Audio / Spion)* | `K2` (`74HC595` QB) | `2,00 mm` |
| **4** | **PUTIH** | Output **ON / IG1** *(ECU Mesin)* | `K1` (`74HC595` QA) | `2,00 mm` |
| **5** | **HIJAU** | Output **IG2 / AC** *(mati saat cranking persis OEM)* | `K8` (`74HC595` QH) | `2,00 mm` |
| **6** | **KUNING** | Output **START** *(Auto-Stop via VBAT)* | `K3` (`74HC595` QC) | `2,00 mm` |
| **7** | **COKLAT** | Output **SEIN / HAZARD (+12V)** | `K7` (`74HC595` QG) | `1,00 mm` |

> **Catatan Batas Arus Konektor & Jalur 1 oz:** Pin `JST-VH 3.96 mm` (`J_PWR`) memiliki rating kontinu **10 A/pin** dan jalur PCB **1 oz `2,00 mm`** aman kontinu hingga ~8–10 A. Untuk mobil dengan beban `IG1+IG2+ACC` total >10 A (atau starter langsung tanpa relay bawaan mobil), **tebalkan jalur `B_PLUS` & `KONTAK_OUT`/`IG2_OUT`/`STARTER_OUT` dengan timah/kawat tembaga tipis** dan pastikan output menggerakkan **relay beban bawaan mobil / relay eksternal 30A** (bukan langsung menarik arus kontinu >10 A lewat 1 pin `J_PWR`).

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
| **3** | **UNGU** | Switch **REM TANGAN / NETRAL (`HBK`)** (`GND`) | `U7 PC817C` (`R28 4k7` +5V) + `D16 1N4148W` → `GPIO5` (Active-LOW) |
| **4** | **PINK** | Output **`+12V` Sirine / Klakson** | `K6` (`74HC595` QF, maks 3 A lewat pin `JST-XH`; gunakan relay eksternal untuk klakson besar) |
| **5** | **ABU-ABU** | **`IMMO_CUT (-)` — Gembok 2 Fuel Pump / ECU** | `Q1 AO3422` (55V, `GPIO20`) + `PTC1 500mA/30V` + `D11 M7` → koil Relay Eksternal NO 30A |
| **6** | **HIJAU / PUTIH** | **`IGN_SENSE (+12V)` — Deteksi Jumper Paksa IG1** | `D13 M7` seri `R37 2k2` → `U8 PC817C` → `GPIO21` (Active-LOW) |

### 4. `J_BTN` — Soket Tombol Push Start-Stop (`JST-XH 2.54 mm 3-Pin Siku`)
| Pin | Warna Kabel OEM | Fungsi |
| :-: | :--- | :--- |
| **1** | **KUNING** | Signal Tombol Push Start-Stop (`D5 M7` + `10k` → `GPIO1`, Active-LOW ke GND) |
| **2** | **MERAH** | `+5V` LED Ring Tombol |
| **3** | **HITAM** | `GND` Tombol |

---

## Cara Pesan PCBA di JLCPCB (1-Side Bottom SMT, Opsi 1 True Immobilizer)
1. Upload [`output/Autora_MOBIL_ESP32C3_X3_V4.3_Gerber_JLCPCB.zip`](output/Autora_MOBIL_ESP32C3_X3_V4.3_Gerber_JLCPCB.zip) (**2-Layer**, **1,6 mm**, **1 oz copper**, **94,0 × 68,5 mm**; seluruh file `.kicad_sch`, `.kicad_pcb`, BOM, CPL, dan Gerber sudah diregenerasi & lolos DRC 0 error / 0 *unconnected*; jalur `POWER_HIGH` lebar `2,00 mm` — tebalkan dengan timah/kawat tembaga pada bus `B_PLUS` saat menyolder relay jika beban kontinu >8 A).
3. Aktifkan **PCB Assembly → Bottom Side Only**, upload [`output/Autora_MOBIL_ESP32C3_X3_V4.3_BOM_PCBA_SMT.csv`](output/Autora_MOBIL_ESP32C3_X3_V4.3_BOM_PCBA_SMT.csv) & [`output/Autora_MOBIL_ESP32C3_X3_V4.3_CPL_PCBA_SMT.csv`](output/Autora_MOBIL_ESP32C3_X3_V4.3_CPL_PCBA_SMT.csv) (**69 part SMD Bottom**, sudah termasuk buck ultra-hemat **`TI LMR14020SDDA` (`Iq = 40 µA`) + `L1 10 µH 3A`** identik dengan PCB Motor `V4.0`, `74HC595D`, `ULN2803A`, `Q1 AO3422 55V`, `PTC1 500mA/30V`, `D2/D9 SS310 100V`, `C2 10uF/50V 1206`, `D14 BAT54S`, `D15/D16 1N4148W`, `4× PC817SC`, dan `SW1 RESET` SMD).
4. Solder manual sisi Top: **8× Relay `CMA51H-S-DC12V-C`**, `ESP32-C3 SuperMini` (`2×8` Female Header), `C1` (`330 µF/35 V`), `JP1` (`RX500`), `J_VIB` (`SW-420`), dan **4 soket siku bawah** (`J_PWR`, `J_CL`, `J_SENS`, `J_BTN`). *(Tanpa perlu elko THT `C3B` lagi karena `LMR14020SDDA` menggunakan `2× 22 µF` MLCC 0805 anti kering).*
5. **Firmware:** Pastikan `#define PCB_V43_X3 1` di [`firmware/Sarama_CarSmartKey_ESP32C3/config.h`](../../firmware/Sarama_CarSmartKey_ESP32C3/config.h) dan **WAJIB aktifkan `USB CDC On Boot: Enabled` (`CDCOnBoot=cdc`)** saat compile agar `GPIO20`/`GPIO21` (`IMMO_CUT`/`IGN_SENSE`) tidak dipakai oleh UART0.
