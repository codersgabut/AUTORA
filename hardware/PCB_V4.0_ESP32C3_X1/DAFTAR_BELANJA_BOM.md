# Daftar Belanja & BOM — Bikora PRO V1.0 (`ESP32-C3-X1`, Full 6-Relay, `LMR14020SDDA`, SMD `0805`)

## A. Komponen SMD Bottom (JLCPCB PCBA Bottom-Only atau Rakit Lokal Shopee/Tokopedia — 42 Part SMD)

| Ref | Nilai / Tipe | Paket | Qty | LCSC | Keterangan |
| :--- | :--- | :--- | :---: | :--- | :--- |
| `U2` | **TI `LMR14020SDDA` / `LMR14020SDDAR`** *(Marking `DB2SP`)* | HSOIC-8 PowerPAD (`DDA`) | 1 | `C187824` | Buck 4–40 V 2 A ultra-hemat (**`Iq = 40 µA`**, internal compensation) |
| `L1` | **`10 µH 3A` Shielded Inductor** (`SRP7028A` / `CD75`) | 7,3×6,6 mm | 1 | `C436542` | Induktor buck (optimal ~490 kHz, *phase margin* 45°) |
| `U3` | `ULN2003ADR` | SOIC-16 | 1 | `C7512` | Driver 6× relay langsung Active-HIGH dari ESP32-C3 (`GPIO5,6,7,20,21`) |
| `U4` | `PC817SC` | SMDIP-4 (`W9.53mm`) | 1 | `C20612450` | Optocoupler sensor kunci kontak fisik (`OK-IN` → `GPIO3`) |
| `U6` | `LM393DR` / `LM393D` | SOIC-8 | 1 | `C7950` | Komparator dual sensor getar on-board (Ch1 → `GPIO4`, Ch2 → LED `D8`) |
| `RV1` | `100 kΩ` Trimpot SMD | `TC33X` / `3314` | 1 | `C719186` | Penyetel sensitivitas sensor getar (`SENS`) |
| `F1` | Sekring SMD `2A 250V` | `2410` (`6125`) | 1 | `C5220732` | Proteksi arus lebih jalur `+12V` logika/koil |
| `D1` | TVS **`SMBJ18A`** (600W 18VWM) | SMB | 1 | `C115342` | Proteksi lonjakan *load-dump* otomotif (`Vc = 29,2 V < 40 V`) |
| `D2, D7, D9` | Schottky **`SS34`** (3A 40V) | SMA | 3 | `C8678` | Anti aki terbalik (`D2`), anti arus balik USB (`D7`), *catch diode* `LMR14020` (`D9`) |
| `D4` | `1N4148W` | SOD-123 | 1 | `C81598` | Proteksi reverse LED optocoupler `OK-IN` |
| `D5` | `M7` (`1N4007` SMD) | SMA | 1 | `C95872` | Isolasi tegangan tinggi input starter stang `GPIO0` |
| `D3, D8` | LED Hijau Emerald | 0805 | 2 | `C2297` | Indikator daya 5V (`PWR`) & indikator getar (`VIB`) |
| `R1, R3, R4, R15` | `10 kΩ` 1% | 0805 | 4 | `C17414` | LED `PWR`, pull-down `OK-IN`, pull-up starter `GPIO0`, pull-up `LM393` (`GPIO4`) |
| `R2` | `4,7 kΩ` 1% | 0805 | 1 | `C17673` | Pembatas arus LED `OK-IN` 12V |
| `R5, R16` | `2,2 kΩ` 1% | 0805 | 2 | `C17520` | Pembagi atas data RF433 (`GPIO10`) & resistor LED getar `D8` |
| `R6` | `3,3 kΩ` 1% | 0805 | 1 | `C294703` | Pembagi bawah data RF433 (`GPIO10`) |
| `R11` | **`51 kΩ`** 1% | 0805 | 1 | `C17737` | Resistor frekuensi switching `RT` `LMR14020SDDA` (`fSW ≈ 490 kHz`) |
| `R12` | **`91 kΩ`** 1% | 0805 | 1 | `C17866` | Feedback atas `LMR14020SDDA` (`91k/15k` → `5,30 V` → `~4,98 V` setelah `D7`) |
| `R13, R18` | **`15 kΩ`** 1% | 0805 | 2 | `C17471` | Feedback bawah `LMR14020SDDA` (`R13`) & pembagi bawah ADC Aki (`R18`) |
| `R14, R17` | `100 kΩ` 1% | 0805 | 2 | `C149504` | Pull-up hemat daya `SW-420` (`R14`) & pembagi atas ADC Aki (`R17`) |
| `C2` | `10 µF / 25V` X5R MLCC | 0805 | 1 | `C15850` | Kapasitor keramik input `LMR14020SDDA` |
| `C3A, C3B, C3C` | `22 µF / 25V` X5R MLCC | 0805 | 3 | `C45783` | Output bulk MLCC `LMR14020SDDA` (`C3A, C3B`) + filter `+5V` setelah `D7` (`C3C`) |
| `C2B, C4, C5, C6, C8, C10, C11, C12` | `100 nF / 50V` X7R | 0805 | 8 | `C49678` | Bootstrap `LMR14020` (`C8`), decoupling `+12V/+5V/+3V3`, filter `GPIO0/1/3/SW-420` |
| `C9` | **`10 nF / 50V`** X7R | 0805 | 1 | `C1710` | Kapasitor *soft-start* `SS` `LMR14020SDDA` (`t_SS ≈ 2,5 ms`) |

*(Plus `SJ1` jumper tembaga bawaan PCB untuk pemutus opsional LED `PWR` agar 0 mA).*

## B. Komponen THT Top (Solder Manual / Lokal — Full 6 Relay Mekanis!)

| Ref | Komponen | Qty | Keterangan |
| :--- | :--- | :---: | :--- |
| `U1` | **`ESP32-C3 SuperMini`** + 2× Female Header 1×8 (`2,54 mm`) | 1 | Jarak antar baris pin `15,24 mm` (6×2,54 mm), USB-C menghadap bawah |
| `K1`–`K6` | Relay Otomotif **HKE `CMA51H-S-DC12V-C`** (12V SPDT 15A) | **6** | LCSC `C125689` (`KONTAK`, `STARTER`, `REM`, `STANDAR`, `JOK`, `BEEP`) |
| `C1` | Elko Radial `330 µF / 35V` Low-ESR (`Ø8 × 11,5 mm`) | 1 | Tinggi ≤12 mm < relay `13,9 mm` (anti brownout saat starter) |
| `SW2` | Kapsul Sensor Getar **`SW-420`** (`Ø4,6 × 12 mm`, NC) | 1 | Dipasang **berbaring/horizontal** di PCB (tinggi ~5 mm) |
| `JP1` | Pin Header 1×4 `2,54 mm` + Receiver RF 433 MHz **`RX500`** | 1 | Direct plug-in tanpa kabel (`1=GND, 2=DO, 3=DO, 4=+5V`) |
| Box | Box Plastik Hitam **X1** (`75 × 50 × 25 mm`) | 1 | Pas dengan PCB `70 × 45 mm` + 4 lubang mounting sudut `Ø5,0 mm` |
