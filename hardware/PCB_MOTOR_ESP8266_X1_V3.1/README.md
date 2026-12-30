# PCB Sarama Smart Key Controller — V3.1-X1-ECO (Box Hitam X1 `70 × 45 mm`, Hemat Aki + Sensor Getar On-Board)

Desain PCB produksi ultra-kompak **`V3.1-X1-ECO`** berukuran **`70,0 × 45,0 mm`** (4 coakan sudut `6,5 × 6,5 mm`) agar **langsung pas masuk ke dalam Box Plastik Hitam X1 (`75 × 50 × 25 mm`)** tanpa modul eksternal yang menggantung, dengan **4 optimasi hemat aki**, **sensor getar *on-board***, seluruh proteksi otomotif penuh, serta **100% kompatibel firmware `Sarama_SmartKey v3.1.10`** *(dan seri sebelumnya sejak `v3.0.0-sarama-ota`, [`firmware/Sarama_SmartKey/config.h`](../../firmware/Sarama_SmartKey/config.h) tanpa perubahan pin)*.

---

## Arsitektur 2-Sisi Hemat Aki (Tetap 1-Side Bottom SMT Murah di JLCPCB!)

- **Sisi Atas (`Top / F.Cu`) — Komponen Mekanis & THT (20 bagian):**
  - **6× Relay Otomotif HKE `CMA51H-S-DC12V-C`** (`12 VDC`, `15 A`, LCSC `C125689`) formasi huruf U: **4 relay di atas** (`K2 STARTER`, `K1 KONTAK`, `K6 BEEP`, `K5 Cadangan/nonaktif`) + **2 relay di samping** (`K3 REM` kiri, `K4 STANDAR` kanan).
  - **WeMos D1 Mini (`U1`)** dipasang horizontal di tengah-bawah dengan **kolong 100% kosong** (tidak perlu menumpuk modul `MP1584`!) dan **zona bebas tembaga khusus di bawah antena WiFi** (`ANT`, sisi kiri).
  - **Kapsul Sensor Getar `SW-420` (`SW2`)** dipasang berdiri di tepi kanan (`Ø 4,5 × 12 mm`, lebih pendek dari relay `13,9 mm`) — **menggantikan modul `HW-072` luar** sehingga seluruhnya masuk rapi di Box X1.
  - **Elko bulk `C1` (`330 µF / 35 V` radial `Ø 8 × 11,5 mm`)** berdiri di pojok kanan bawah (< tinggi relay `13,9 mm`).
  - **16 pad solder kabel motor zig-zag sisi kanan** (jalur **`B+` 15A** terhubung internal `2,4 mm` ke `K1 KONTAK` & `1,8 mm` ke `K6`/`K5`, termasuk pad `J_RST` eksternal — **tanpa jumper `+12V` di luar PCB!**) + header `JP1` 4-pin (`RF433 RX500`, `1=GND, 2=DO, 3=DO, 4=+5V`).
- **Sisi Bawah (`Bottom / B.Cu`) — 100% Komponen SMD Tipis (`≤ 3,5 mm`, 47 bagian SMT + jumper `SJ1`):**
  - **Buck Converter *Synchronous* Ultra-Hemat *On-Board*:** **TI `TPS54302DDCR`** (`SOT-23-6`, `4,5–28 V`, `3 A`, `Iq = 45 µA`, *Eco-Mode*, *Spread-Spectrum*, `C311983`) + **Induktor *Shielded* `10 µH 3 A`** (`C436542`, tinggi `3,0 mm`) menghasilkan **`5,18 V`** → melewati `D7 SS34` menjadi **`~4,88 V`** stabil untuk WeMos & RF433 (efisiensi beban ringan **~86%**, hemat `~1,5–2,5 mA` di aki dibanding `MP1584`!).
  - **Sensor Getar *On-Board* Nanopower (`~66 µA` — 60× lebih irit dari modul `HW-072`!):** Komparator *Push-Pull* **TI `TLV7031DBVR`** (`SOT-23-5`, **`315 nA`**, histeresis internal, `C2869832`) + **Trimpot SMD `100 kΩ` Bourns `TC33X-2-104E`** (`C719186`, label `SENS`) + pull-up `100 kΩ` (`R14`) + LED indikator getar `D8` (`VIB`, **0 mA saat diam**, berkedip hijau saat bergetar).
  - **Proteksi Otomotif Lengkap:** `F1` Sekring SMD `2410` `2 A` (`C5220732`) → `D2` `SS310` (anti aki terbalik **100 V**) → `D1` TVS `SMBJ15A` (`600 W`, `V_C = 24,4 V < 28 V` batas `TPS54302`) + `C2 10 µF/50 V` (`1206`) → `D7` `SS34` (anti arus balik USB saat *flashing*) + `3× 22 µF/25 V 0805 MLCC` (`C3A`/`C3B` di `+5V_BUCK`, `C3C` di `+5V`, anti kering panas mesin), serta filter RC `R17 1k / C12 100nF` pada pad `J_RST` eksternal.
  - **LED Daya Ekstra Hemat:** `R1 = 10 kΩ` (`~0,2 mA`) + *solder jumper* **`SJ1`** (terhubung bawaan untuk pengetesan; bisa diputus tipis pakai *cutter* agar `0,00 mA` total saat dipasang di motor).
  - **Driver & Input:** `U3` `ULN2003ADR` (pin 7 ke GND), `U4` `PC817SC` (`OK-IN`), `U5` `PC817SC` (`OK-BEEP` *emitter-follower* + `R8` *pull-down* GND), `Q1` `MMBT3904` (*boot-safe* `K5`/`D3`), `D5` `M7` (`A0`). *(Tombol `SW1` SMD dihapus; gunakan pinout `J_RST` di blok zig-zag kanan untuk reset eksternal.)*

### Pengecekan Tinggi Fisik di Box Hitam X1 (`~21 mm` Rongga Dalam)
- Tumpukan Relay (`13,9 mm`) + PCB (`1,6 mm`) + SMD Bottom maks (`3,5 mm`) = **`19,0 mm` (< `21 mm`)**.
- Tumpukan WeMos + Soket (`15,0 mm`, kolong kosong) + PCB (`1,6 mm`) + Induktor `L1` Bottom (`3,0 mm`) = **`19,6 mm` (< `21 mm`)**.
- Kapsul `SW-420` (`12,0 mm`) & Elko `C1` (`11,5 mm`): keduanya lebih pendek dari relay (`13,9 mm`).
- **Catatan Wajib:** Pangkas seluruh kaki solder THT di sisi Bottom rata (`≤ 1,5 mm`) agar PCB duduk rata di alas Box X1.

---

## Cara Cetak & Pasang SMD (Bottom PCBA) di JLCPCB

1. Unggah **`output/Autora_MOTOR_ESP8266_X1_V3.1_Gerber_JLCPCB.zip`** ke https://cart.jlcpcb.com/quote (`2-layer`, `70 × 45 mm` tarif promo, tebal `1,6 mm`, tembaga **`1 oz` standar**; seluruh file `.kicad_sch`, `.kicad_pcb`, BOM, CPL, dan Gerber sudah diregenerasi & lolos DRC 0 error / 0 *unconnected*; jalur `B_PLUS`/`KONTAK_NO` lebar `1,2 mm` — tambahkan penebalan timah atau kawat tembaga tipis pada jalur daya saat penyolderan relay untuk beban kontinu >5 A).
3. Aktifkan **PCB Assembly → Bottom Side ONLY** (tetap tarif 1-sisi murah — seluruh komponen SMD termasuk `TPS54302`, induktor `10 µH`, `TLV7031`, & trimpot `100 kΩ` terpasang otomatis pabrik!), lalu unggah:
   - **BOM:** `output/Autora_MOTOR_ESP8266_X1_V3.1_BOM_PCBA_SMT.csv`
   - **CPL:** `output/Autora_MOTOR_ESP8266_X1_V3.1_CPL_PCBA_SMT.csv`
   - **PENTING:** Selalu cek **3D Placement Preview** di JLCPCB (khususnya orientasi pin-1 `U2`/`U3`/`U4`/`U5`/`U6`, katoda `D1`–`D8`, `Q1`, dan `RV1`) sebelum *checkout*!
4. Setelah PCB tiba, teknisi cukup menyolder manual sisi Top: **soket WeMos**, **6× Relay HKE**, **Elko `C1`**, **kapsul `SW-420` (`SW2`)**, dan **header `JP1` 4-pin (`RX500`)**.

---

## Peta 16 Pad Kabel Keluar (Blok Zig-Zag Sisi Kanan — Lihat [`PANDUAN_WIRING_NMAX.md`](PANDUAN_WIRING_NMAX.md))

| Pad PCB | Posisi | Warna Skema | Sambungan di Motor |
| :---: | :--- | :---: | :--- |
| **`B+`** (`J_BAT`) | Dalam #1 | **Merah** | **`+12V` Aki langsung via Sekring Luar 15A** *(otomatis suplai PCB & `C` Relay KONTAK, K5, BEEP!)* |
| **`GND`** (`J_GND`) | Luar #1 | **Hitam** | **Negatif (`-`) Aki / Massa rangka** |
| **`KON`** (`J_KON`) | Dalam #2 | **Putih** | Output kontak arah **ECU / Kabel Body Motor** (`K1 KONTAK NO`) |
| **`IGN`** (`J_IGN`) | Luar #2 | **Pink** | Output **Rumah Kunci Kontak** |
| **`+SIR` / `-SIR`** | Dalam #3 / Luar #3 | **Toska / Hitam** | Sirine Aktif SFM-27 12V (`+` dari `K6`, `-` GND langsung dari PCB) |
| **`AUX`** *(silkscreen lama `J_JOK`)* | Dalam #4 | **Ungu** | **Cadangan nonaktif** (`K5 NO`, ditahan `LOW` di firmware `v3.1.9+`; biarkan kosong/isolasi) |
| **`STD2` / `STD1`** | Luar #4 / Dalam #5 | **Hijau** (2×) | **Paralel** 2 kabel **Switch Standar Samping** *(tanpa potong; wajib untuk fitur mematikan mesin yang ditinggal)* |
| **`STR2` / `STR1`** | Luar #5 / Dalam #6 | **Orange** (2×) | 2 ujung kabel starter arah **Body / ECU / Bendik** (`K2 STARTER C & NO`) |
| **`REM2` / `REM1`** | Luar #6 / Dalam #7 | **Biru** (2×) | **Paralel** 2 kabel **Switch Rem** *(tanpa potong; non-matic boleh kosong)* |
| **`BTN2` / `BTN1`** | Luar #7 / Dalam #8 | **Kuning** (2×) | 2 ujung kabel dari **Tombol Starter Stang** (`GND` & `A0`) |
| **`RST`** (`J_RST`) | Luar #8 | **Abu** *(opsional)* | Tombol **Reset Darurat** eksternal (hubungkan ke `BTN2`/`GND`) |
| **`RF`** (`JP1`) | Tepi kiri atas | **4-pin** | Receiver RF 433 MHz **`RX500`** (`1=GND, 2=DO, 3=DO, 4=+5V` + antena 17,3 cm) |
| **`SW2` (`VIB`)** | Tepi kanan tengah | *On-Board* | Kapsul `SW-420` berdiri di PCB (atur sensitivitas lewat trimpot **`SENS`** di Bottom) |

---

## Urutan Perakitan, Kalibrasi Sensor Getar & Tes Wajib

1. **Solder sisi Top:** Pasang & solder **soket female 2×8 WeMos**, **6× Relay HKE**, **Elko `C1`**, **kapsul `SW-420` (`SW2`)**, dan **header `JP1`**, lalu potong semua kaki bawah rata (`≤ 1,5 mm`).
2. **Tes buck `TPS54302` tanpa WeMos:** Beri `12 V` ke `B+` dan `GND` → pastikan LED daya `PWR` (`D3`, sisi bawah) menyala dan tegangan di pin **`5V`** soket WeMos terbaca **`4,80–4,95 V`**.
3. **Kalibrasi sensor getar *on-board*:** Pasang WeMos (`Sarama_SmartKey v3.1.10`), putar trimpot **`SENS`** (`RV1`, sisi bawah) dengan obeng mini hingga LED **`VIB`** (`D8`) **padam stabil saat diam**, lalu sentil bodi PCB → LED `VIB` harus berkedip hijau dan `D0` terbaca `HIGH`.
4. **Pemasangan di motor:** Ikat kencang Box Hitam X1 ke rangka/bodi kaku motor (jangan digantung di kabel) agar getaran tersalur ke `SW-420`, dan jauhkan sirine SFM-27 dari dinding box. *(Opsional: potong jumper tembaga `SJ1` di sebelah LED `PWR` jika ingin arus LED 0 mA total).*
