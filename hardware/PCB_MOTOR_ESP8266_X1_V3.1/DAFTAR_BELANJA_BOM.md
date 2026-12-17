# Daftar Belanja Komponen (BOM) — PCB Sarama V3.1-X1-ECO (Box Hitam X1 `70 × 45 mm`)

Arsitektur **2-sisi hemat aki & hemat biaya**: seluruh **47 komponen SMD** (termasuk buck converter *synchronous* `TPS54302` + induktor *shielded* + sirkuit sensor getar nanopower `TLV7031` + trimpot `100 kΩ` + filter `J_RST`) berada di **Sisi Bawah (`Bottom`)** sehingga tetap memakai tarif **JLCPCB 1-Side SMT Assembly (Bottom Side Only)**, sedangkan sisi **Atas (`Top`)** murni komponen THT/modul yang mudah disolder di bengkel.

---

## Bagian A — 47 Komponen SMD Sisi Bawah (`output/Autora_MOTOR_ESP8266_X1_V3.1_BOM_PCBA_SMT.csv`)

| Ref | Qty | Nilai / Tipe | Paket SMD | Kode LCSC | Keterangan |
| :--- | :-: | :--- | :--- | :---: | :--- |
| `U2` | 1 | **TI `TPS54302DDCR`** | `SOT-23-6` | **`C311983`** | Buck *synchronous* `4,5–28V 3A`, `Iq=45µA` *Eco-Mode* (~86% beban ringan) |
| `L1` | 1 | **`10 µH` `3 A` Shielded** | `7,1 × 6,6 × 3 mm` | **`C436542`** | Induktor *molded alloy* `PSPMAA0603-100M-ANF` (rendah EMI, tipis 3 mm) |
| `U6` | 1 | **TI `TLV7031DBVR`** | `SOT-23-5` | **`C2869832`** | Komparator *nanopower* **`315 nA`** *Push-Pull* + histeresis (sensor getar `D0`) |
| `RV1` | 1 | **Bourns `TC33X-2-104E`** | `3,8 × 3,6 mm` | **`C719186`** | Trimpot SMD `100 kΩ` penyetel sensitivitas getar *on-board* |
| `F1` | 1 | **Sekring SMD 2A 250V** | `2410` (`6125`) | **`C5220732`** | Proteksi jalur logika/koil (kontak 15A langsung dari `B+`) |
| `D2` | 1 | **`SS310`** Schottky 3A 100V | `SMA` | **`C14996`** | Anti aki terbalik rating 100 V (margin lonjakan otomotif tinggi) |
| `D7` | 1 | **`SS34`** Schottky 3A 40V | `SMA` | **`C8678`** *(Basic)* | Anti balik USB 5V (`5,18V → ~4,88V`) |
| `D1` | 1 | **`SMBJ15A`** TVS 600W | `SMB` | **`C2688171`** | Pelindung wajib `TPS54302` (`V_C = 24,4V < 28V`) |
| `D5` | 1 | **`M7`** (`1N4007` SMD) | `SMA` | **`C95872`** *(Basic)* | Pengaman input tombol starter stang `A0` |
| `D4`, `D6` | 2 | **`1N4148W`** | `SOD-123` | **`C81598`** *(Basic)* | Proteksi `OK-IN` & *fast-discharge* driver `JOK` |
| `D3`, `D8` | 2 | **LED Hijau 430 mcd** | `0805` | **`C2297`** *(Basic)* | `D3` = indikator daya `PWR` (~0,2 mA); `D8` = indikator getar `VIB` (0 mA diam) |
| `U3` | 1 | **`ULN2003ADR`** | `SOIC-16` | **`C7512`** *(Basic)* | Driver 6 relay + dioda *flyback* internal |
| `U4`, `U5` | 2 | **`PC817SC`** | `SMDIP-4` | **`C20612450`** | Optocoupler `OK-IN` (`D2`) & `OK-BEEP` (`D4`) |
| `Q1` | 1 | **`MMBT3904`** NPN | `SOT-23` | **`C20526`** *(Basic)* | Driver *boot-safe* `JOK` (`D3`/GPIO0) |
| `SW1` | 1 | **Omron `B3U-3000P`** | Side SMD | **`C963349`** | Tombol `RESET` tekan samping di tepi kanan bawah |
| `C3A,C3B,C3C` | 3 | **`22 µF / 25 V` X5R MLCC** | `0805` | **`C45783`** *(Basic)* | Filter output `+5V_BUCK` (2×) & `+5V` (1×) anti kering panas mesin |
| `C2` | 1 | **`10 µF / 50 V` X7R/X5R MLCC** | **`1206`** | **`C13585`** | Kapasitor keramik input 50V `TPS54302` (aman clamping `SMBJ15A` ~24,4V) |
| `C7` | 1 | **`4,7 µF / 25 V` X5R MLCC** | `0805` | **`C1779`** *(Basic)* | Kapasitor tunda RC *boot-safe* `JOK` |
| `C2B,C4,C5,C6,C8,C10,C11,C12` | 8 | **`100 nF / 50 V` X7R** | `0805` | **`C49678`** *(Basic)* | Decoupling `VIN`/`+5V`/`+3V3`, *bootstrap* `C8`, filter sinyal & `J_RST` (`C12`) |
| `C9` | 1 | **`100 pF / 50 V` C0G** | `0805` | **`C1790`** *(Basic)* | Kapasitor *feedforward* umpan balik `TPS54302` |
| `R12`, `R14` | 2 | **`100 kΩ` 1%** | `0805` | **`C149504`** *(Basic)* | Feedback atas `TPS54302` (`R12`) & pull-up hemat daya `SW-420` (`R14`, 33 µA) |
| `R13` | 1 | **`13 kΩ` 1%** | `0805` | **`C17455`** *(Basic)* | Feedback bawah `TPS54302` (`0,596 × (1 + 100/13) = 5,18 V`) |
| `R1,R3,R4,R8` | 4 | **`10 kΩ` 1%** | `0805` | **`C17414`** *(Basic)* | `R1` LED daya (~0,2 mA), pull-down `D2`, pull-up `A0`, pull-down `OK-BEEP` |
| `R2` | 1 | **`4,7 kΩ` 1%** | `0805` | **`C17673`** *(Basic)* | Pembatas arus LED `OK-IN` (12V kunci kontak) |
| `R5`, `R16` | 2 | **`2,2 kΩ` 1%** | `0805` | **`C17520`** *(Basic)* | Pembagi atas `RF433` (`R5`) & resistor LED getar `D8` (`R16`) |
| `R6` | 1 | **`3,3 kΩ` 1%** | `0805` | **`C294703`** | Pembagi bawah `RF433` (→ ~2,8V) |
| `R7`, `R17` | 2 | **`1 kΩ` 1%** | `0805` | **`C17513`** *(Basic)* | Resistor LED `OK-BEEP` (`R7`) & seri proteksi/filter `J_RST` (`R17`) |
| `R9` | 1 | **`47 kΩ` 1%** | `0805` | **`C17713`** *(Basic)* | Resistor tunda RC *boot-safe* `JOK` |
| `R10` | 1 | **`1 MΩ` 1%** | `0805` | **`C17514`** *(Basic)* | *Bleeder* RC `JOK` |
| `R11` | 1 | **`470 Ω` 1%** | `0805` | **`C17710`** *(Basic)* | Kolektor `Q1` |

*(Plus `SJ1` jumper tembaga bawaan PCB di sisi Bottom — tanpa komponen, bisa diputus jika ingin LED `D3` 0 mA).*

---

## Bagian B — Komponen THT & Modul Sisi Atas (`Top` — Solder Manual Bengkel)

| Ref | Qty | Nama / Spesifikasi | Kode LCSC / Sumber | Catatan Tinggi Box X1 (`≤ 21 mm`) |
| :--- | :-: | :--- | :---: | :--- |
| `K1`–`K6` | 6 | **Relay HKE `CMA51H-S-DC12V-C`** (12V, 15A, SPDT) | `C125689` / Marketplace | Tinggi `13,9 mm` — potong kaki bawah rata `≤ 1,5 mm` |
| `U1` | 1 | **WeMos D1 Mini (ESP8266)** + 2× Female Header `1×8` | `C718237` / Marketplace | Total tinggi `~15 mm` (kolong sekarang 100% kosong!) |
| `C1` | 1 | **Elko `330 µF / 35 V` 105°C** Radial **`Ø 8 × 11,5 mm`** | `C3022296` / Toko lokal | **Wajib tinggi ≤ 12 mm & Ø 8 mm** (pitch kaki `3,5 mm`) |
| `SW2` | 1 | **Kapsul Sensor Getar `SW-420`** (silinder biru NC) | Marketplace (~Rp 1.500) | Berdiri `Ø 4,5 × 12 mm` (< `13,9 mm` relay; boleh cabut dari modul HW-072!) |
| `JP1` | 1 | **Pin Header `1×3` 2,54 mm** + **Receiver RF `SRX882`** | `C2337` / Marketplace | **`SRX882`** disarankan (`~2,5 mA` vs `RXB6` `~4,5 mA`) + antena kawat 17,3 cm |
| — | 1 | **Box Plastik Hitam X1** (`75 × 50 × 25 mm` luar) | Marketplace (~Rp 4.000) | Ikat kencang ke rangka/bodi kaku motor agar sensor getar bekerja optimal |
| — | 1 | **Rumah Sekring Kabel + Sekring Blade 15A** | Toko otomotif | Wajib dipasang di kabel **Merah (`B+`)** sedekat kutub `+` aki |
