# PCB Autora Smart Key Controller — Motor `V4.0` / `AUTORA PRO V1.0` (`ESP32-C3`, Full 6-Relay, Box Hitam X1 `70 × 45 mm`)

Desain PCB produksi generasi baru **`PCB_MOTOR_ESP32C3_X1_V4.0`** *(nama seri: **`AUTORA PRO V1.0`** / `PRO-V1.0-ESP32C3-X1`)* berbasis **`ESP32-C3 SuperMini`** berukuran **`70,0 × 45,0 mm`** agar **langsung pas masuk ke Box Plastik Hitam X1 (`75 × 50 × 25 mm`)**, menggunakan **Full 6× Relay HKE 15A (0 MOSFET)** untuk keamanan korsleting maksimal, **2× dioda isolasi sein *on-board* `D11`/`D12` (`SS310`, 3A 100V)** sehingga kabel sein kiri (`SN-L`) & kanan (`SN-R`) langsung pasang tanpa dioda luar, **bidang tembaga lebar untuk `B_PLUS` (Bottom) dan `KONTAK_NO` (Top)**, **Buck Converter otomotif ultra-hemat TI `LMR14020SDDA` (marking `DB2SP`, `4–40 V`, `2 A`, `Iq = 40 µA`)**, **SMD `0805`** optimal **JLCPCB PCBA (45 part Bottom-only)** maupun rakit lokal Shopee/Tokopedia, serta **100% sinkron dengan firmware [`firmware/Sarama_SmartKey_ESP32C3/`](../../firmware/Sarama_SmartKey_ESP32C3/) (`v3.0.53`)**.

---

## Keunggulan Utama `AUTORA PRO V1.0` dibanding `V3.1-X1` (WeMos)
1. **Full 6-Relay Mekanis 15A (Tanpa MOSFET):**
   - Seluruh 6 kanal output (`K1 KONTAK`, `K2 STARTER`, `K3 REM`, `K4 STANDAR`, `K5 SEIN/HAZARD`, `K6 BEEP`) memakai relay mekanis `HKE CMA51H-S-DC12V-C` (15A) → **tahan korsleting beban eksternal** (tidak jebol saat kabel sein/sirine/klakson korslet ke bodi, cukup putus sekring luar 15A!).
   - Siap dikembangkan untuk **Multi-Modul (Motor & Mobil)** karena seluruh kanal sudah terisolasi penuh secara mekanis.
2. **BLE 5.0 + Wi-Fi:** Kontrol keyless harian lewat Bluetooth 5.0 (ponsel tidak perlu menyalakan Hotspot!), sangat irit aki (~3–10 mA di 12V), sementara Wi-Fi tetap tersedia untuk update OTA & fallback.
3. **Ringkas & 1-Side Bottom SMT (Hanya 45 Part Bottom PCBA!):**
   - Seluruh 5 jalur output (`GPIO5, 6, 7, 20, 21`) berada pada GPIO non-strapping → **bebas klik/glitch saat boot**, sehingga **tidak lagi membutuhkan** rangkaian *boot-safe* `Q1`/`R9`/`C7`/`D6`, optocoupler inverter `OK-BEEP` (`U5`), maupun MOSFET SMD (`Q1`/`Q2`).
   - Slot **`RX500` Direct-Plug** di sisi kiri (berdiri tegak tanpa kabel, tinggi `9 mm`) & **`ESP32-C3 SuperMini`** vertikal dengan port USB-C menghadap ke bawah (`1,54 mm` aman di dalam tepi PCB).
4. **Pembacaan Voltase Aki 12V Real-Time (`GPIO1` / ADC 12-bit):**
   - Pembagi tegangan presisi `220 kΩ` (`R17`) / `33 kΩ` (`R18`) + filter `100 nF` (`C12`) + klem ESD `BAT54S` (`D10`) langsung di `+12V` setelah `D2` (`SS310`), rasio `3/23` identik `100k/15k`, arus bocor hanya `~0,05 mA`.
5. **Ultra-Hemat Aki & Proteksi Otomotif 40V Penuh:**
   - Buck *SIMPLE SWITCHER®* **TI `LMR14020SDDA` / `LMR14020SDDAR`** (marking **`DB2SP`**, HSOIC-8 PowerPAD, `4–40 V`, `2 A`, **`Iq = 40 µA`**, `fSW ≈ 490 kHz` via `R11 51 kΩ`, output `5,30 V` via `R12 91 kΩ / R13 15 kΩ` → `D7 SS34` → `~4,98 V`), induktor `L1 10 µH 3A`, sekring SMD `2410` `2 A` (`F1`), anti aki terbalik 100V `SS310` (`D2`), kapasitor input `C2 10 µF / 50 V` (1206), TVS otomotif **`SMBJ18A`** (`D1`, 600W), dan sensor getar *on-board* `SW-420` berbaring + **`LMV358IDR`** (`U6`, drop-in `LMV358AIDR`, push-pull tanpa `R15`) + pembatas `R20 33 kΩ` + trimpot SMD `TC33X 50k` (`RV1`, rentang `0..1,99 V` bebas *dead-zone*) + LED `D8` dengan `R16 470 Ω`. LED daya `D3/R1/SJ1` dihapus (indikator daya langsung dari LED `PW` ESP32-C3).

---

## Pemetaan Pin Permanen `ESP32-C3 SuperMini` ↔ `firmware/Sarama_SmartKey_ESP32C3/config.h`

| Pin `ESP32-C3 SuperMini` | Fungsi | Driver / Rangkaian PCB | Logika |
| :---: | :--- | :--- | :---: |
| **`GPIO5`** | **`K1 KONTAK`** | `ULN2003ADR` IN2/OUT2 | Active-HIGH (Relay HKE 15A, `COM = B_PLUS`) |
| **`GPIO6`** | **`K2 STARTER` + `K3 REM`** | `ULN2003ADR` IN1+IN6/OUT1+OUT6 | Active-HIGH (2× Relay HKE 15A, Dry Contact) |
| **`GPIO7`** | **`K4 STANDAR`** | `ULN2003ADR` IN5/OUT5 | Active-HIGH (Relay HKE 15A, Dry Contact) |
| **`GPIO20`** | **`K5 SEIN/HAZARD`** | `ULN2003ADR` IN4/OUT4 | Active-HIGH (Relay HKE 15A, `COM = B_PLUS`, `NO` → dioda *on-board* `D11`/`D12` `SS310` → `SN-L` & `SN-R`) |
| **`GPIO21`** | **`K6 BEEP`** | `ULN2003ADR` IN3/OUT3 | Active-HIGH (Relay HKE 15A, `COM = B_PLUS`) |
| **`GPIO0`** *(ADC1_CH0)* | **Tombol Starter Stang** | `D5` `M7` + `R19` `470Ω` + `R4` `10k` pull-up `+3V3` + `C6` `100nF` | 12-bit: Diam >3200, Ditekan <1400 |
| **`GPIO1`** *(ADC1_CH1)* | **Sensor Voltase Aki 12V** | `R17` `220k` / `R18` `33k` + `C12` `100nF` + `D10` `BAT54S` | 12-bit calibrated (`battV` + kiprok `>14.8V`) |
| **`GPIO3`** | **Kunci Kontak Fisik (`IGN`)** | `U4` `PC817SC` (`OK-IN`) + `R3` `10k` pull-down | OFF=`LOW`, ON=`HIGH` |
| **`GPIO4`** | **Sensor Getar On-Board (`VIB`)** | `SW2` `SW-420` + `U6` `LMV358IDR` (push-pull) + `R20` `33k` + `RV1` `TC33X 50k` | Diam=`LOW`, Getar=`HIGH` *(IRQ + Wake)* |
| **`GPIO10`** | **Receiver RF 433 MHz (`JP1` Direct-Plug)** | Slot tancap langsung **RX500** (`1=GND, 2=DO, 3=DO, 4=+5V`) + pembagi `R5 2k2 / R6 3k3` | Hardware Interrupt *(tanpa kabel!)* |
| `GPIO2, 8, 9` | *Strapping / LED / BOOT* | Dibiarkan bebas (NC) | 100% aman saat boot/flash |

---

## Cara Pesan PCBA di JLCPCB (1-Side Bottom SMT, SMD `0805`) & Perakitan
1. Upload [`output/Autora_MOTOR_ESP32C3_X1_V4.0_Gerber_JLCPCB.zip`](output/Autora_MOTOR_ESP32C3_X1_V4.0_Gerber_JLCPCB.zip) (**2-Layer**, **1,6 mm**, **1 oz copper**, **70 × 45 mm**; `B_PLUS` dan `KONTAK_NO` memakai bidang tembaga lebar; perkiraan hitungan naik ±15 °C pada 10 A dan ±33 °C pada 15 A, belum diukur di papan fisik. Jalur `STR1/2` dan `REM1/2` minimal 0,7 mm: maksimal **3 A** per kanal).
2. Aktifkan **PCB Assembly → Bottom Side Only**, lalu upload [`output/Autora_MOTOR_ESP32C3_X1_V4.0_BOM_PCBA_SMT.csv`](output/Autora_MOTOR_ESP32C3_X1_V4.0_BOM_PCBA_SMT.csv) dan [`output/Autora_MOTOR_ESP32C3_X1_V4.0_CPL_PCBA_SMT.csv`](output/Autora_MOTOR_ESP32C3_X1_V4.0_CPL_PCBA_SMT.csv) (**45 komponen SMD (`0805` + `C2 1206` + `D10 BAT54S` + `D11/D12 SS310` + `R19 470Ω` + `R20 33kΩ`)** — 0 MOSFET!). *Selalu cek orientasi pin-1 IC/dioda di JLCPCB 3D PCBA preview sebelum checkout.*
3. Solder manual di sisi Top:
   - **6× Relay HKE `CMA51H-S-DC12V-C`**: 4 relay berjejer lurus di baris atas (`K4 STANDAR`, `K3 REM`, `K2 START`, `K1 KONTAK`) + 2 relay di sisi kanan-bawah (`K5 SEIN`, `K6 BEEP`).
   - **2×8 Female Header 2.54 mm** (untuk `ESP32-C3 SuperMini` di tengah-bawah, USB-C menghadap ke bawah; area antena keramik 2,4 GHz di sisi atas modul bebas copper pour).
   - **Elko `C1` (`330 µF/35 V`)**, **Kapsul `SW-420` (`SW2`, dipasang berbaring/horizontal)**, dan **tancap langsung modul RF 433 MHz `RX500`** ke slot `JP1` di sisi kiri (**tanpa kabel**, posisi berdiri sesuai kotak silkscreen `RX500`: **pin di ujung atas** `- GND` di atas, `DO`, `DO`, `+5V`, sedangkan badan IC & lubang `ANT` menjulur ke bawah).
4. **14 pad kabel sisi kanan** (sejajar lurus dengan relaynya, **0 pad GND ganda**, label silkscreen lengkap): `B+`, `GND`, `KON`, `IGN`, `STD1/2`, `STR1/2`, `REM1/2`, `SN-L`, `SN-R`, `+SIR`, `BTN1`.
   - **`SN-L` & `SN-R` (`COKLAT`, output `+12V` terisolasi):** sambungkan **langsung** ke `+` sein kiri (`SN-L`) dan `+` sein kanan (`SN-R`) — **tidak perlu dioda luar lagi** karena `D11` & `D12` (`SS310`, 3A 100V Schottky) sudah terpasang *on-board* di sisi Bottom.
   - **Tanpa pad GND ganda (`-SIR` & `BTN2` dihapus):** kutub negatif (`-`) sirine dan sisi massa tombol starter stang langsung terhubung ke jalur `GND` / massa rangka motor.
5. Flash firmware `firmware/Sarama_SmartKey_ESP32C3/Sarama_SmartKey_ESP32C3.ino` (`v3.0.53`, Board: `ESP32C3 Dev Module`, USB CDC On Boot: `Enabled`).
   - *Catatan produksi `GPIO21` (`K6 BEEP`)*: karena `GPIO21` adalah pin hardware `U0TXD` ROM bootloader, uji power-on/reset pada unit fisik; jika terdengar klik singkat pada sirine saat reboot, nonaktifkan pesan boot ROM via eFuse (`UART_PRINT_CONTROL`) saat flashing produksi.
   - *Catatan regenerasi KiCad*: setiap perubahan pada `tools/design.py` & `tools/gen_pcb.py` perlu diregenerasi dengan KiCad 7 + Freerouting (`gen_schematic.py` → `gen_pcb.py` → Freerouting `.dsn`/`.ses` → `gen_pcb.py --finish` → `export_outputs.py`) untuk memperbarui `.kicad_sch`, `.kicad_pcb`, Gerber, dan CPL. Hasil autoroute terakhir disimpan di `tools/*.ses`, jadi Freerouting hanya perlu diulang bila letak komponen atau net berubah.

---

## Panel Hemat Biaya 1×2 (1 Atas + 1 Bawah, `70 × 92 mm`, Mouse Bites)
Untuk menghemat biaya cetak (tetap masuk promo **`≤ 100 × 100 mm`** di JLCPCB: **pesan 5 panel = dapat 10 keping PCB**), tersedia versi panel 1×2 dengan **3 tab *breakaway* (5 mm)** + **30 lubang *mouse bites* NPTH `0,50 mm`** dan celah *routing* `2,0 mm` (seluruh **8 sudut bulat `R2 mm`** tetap utuh di kedua papan, `0` DRC error, `0` unconnected pads):
- **Gerber JLCPCB (1×2):** [`output/Autora_MOTOR_ESP32C3_X1_V4.0_Panel_1x2_Gerber_JLCPCB.zip`](output/Autora_MOTOR_ESP32C3_X1_V4.0_Panel_1x2_Gerber_JLCPCB.zip)
- **BOM & CPL PCBA SMT (90 part = 45 × 2, Bottom-only):** [`output/Autora_MOTOR_ESP32C3_X1_V4.0_Panel_1x2_BOM_PCBA_SMT.csv`](output/Autora_MOTOR_ESP32C3_X1_V4.0_Panel_1x2_BOM_PCBA_SMT.csv) & [`output/Autora_MOTOR_ESP32C3_X1_V4.0_Panel_1x2_CPL_PCBA_SMT.csv`](output/Autora_MOTOR_ESP32C3_X1_V4.0_Panel_1x2_CPL_PCBA_SMT.csv)
- **BOM Lengkap (2× Qty):** [`output/Autora_MOTOR_ESP32C3_X1_V4.0_Panel_1x2_BOM_JLCPCB.csv`](output/Autora_MOTOR_ESP32C3_X1_V4.0_Panel_1x2_BOM_JLCPCB.csv)
- **Pratinjau & Generator:** `output/Autora_MOTOR_ESP32C3_X1_V4.0_Panel_1x2_Top.png`, `output/Autora_MOTOR_ESP32C3_X1_V4.0_Panel_1x2_Bottom.png`, dan skrip regenerasi [`tools/gen_panel_1x2.py`](tools/gen_panel_1x2.py) (`drc_report_panel_1x2.txt`).
- **Pengaturan saat checkout JLCPCB:** *Different Design* = `1`, *Size* = `70 × 92 mm`, *Delivery Format* = **Single PCB** (karena panelisasi *mouse bites* sudah dibuat di dalam Gerber), *Qty* = `5` (hasil fisik = **10 PCB Motor ESP32-C3**). Jika memakai **PCB Assembly (PCBA)**, pilih **Bottom Side Only** lalu upload BOM & CPL versi `Panel_1x2`.

