# Panduan Wiring PCB Sarama SmartKey — Autora V3.1 (Yamaha NMAX)

Panduan pengkabelan resmi untuk **PCB Sarama V3.1 X1 (`70 × 45 mm`, Box X1)** yang sudah disesuaikan dengan layout final:
- **16-pin blok zig-zag sisi kanan** (semua kabel keluar termasuk 1 pinout `RST` tunggal)
- **Header `JP1` 4-pin sisi kiri atas** (urutan 1:1 untuk modul RF 433 MHz **`RX500`**)
- **Sensor getar on-board `SW2`** (kapsul `SW-420` + komparator `TLV7031` + trimpot `RV1` 100k)
- **Skematik & gambar PCB**: lihat folder [`output/`](output/) (`Autora_MOTOR_ESP8266_X1_V3.1_Schematic.pdf`, `Top.png`, `Bottom.png`).

---

## 1. Peta 16 Pin Kabel Keluar — Blok Zig-Zag Sisi Kanan (Urut Atas → Bawah)

Lihat PCB dari **sisi atas (komponen)**. Ke-16 lubang tersusun zig-zag **8 kolom dalam** + **8 kolom luar**:

| No | Posisi | Label PCB | Warna Kabel | Ukuran Kabel | Sambungan & Fungsi di Yamaha NMAX |
|---:|---|---|---|---|---|
| 1 | Dalam #1 | **`B+`** | **MERAH** | `AWG 16` (`1,25 mm²`) | Ke kutub **`(+)` Aki 12V WAJIB lewat Rumah Sekring Luar 15A** *(pasang sedekat mungkin dengan aki)*. Satu kabel ini otomatis menyuplai PCB + common relay Kontak, Jok, & Sirine. |
| 2 | Luar #1 | **`GND`** | **HITAM** | `AWG 16–18` | Ke kutub **`(-)` Aki langsung** (atau baut rangka bersih bebas cat). |
| 3 | Dalam #2 | **`KON`** | **PUTIH** | `AWG 16` (`1,25 mm²`) | Ke **3 kaki KIRI** kotak sekring NMAX *(lihat Bagian 2)*. Output +12V kontak ke ECU & kelistrikan bodi. |
| 4 | Luar #2 | **`IGN`** | **PINK** | `AWG 22` | Ke **kaki KANAN urutan ke-3 dari bawah** kotak sekring NMAX *(deteksi kunci kontak fisik ON/OFF)*. |
| 5 | Dalam #3 | **`+SIR`** | **TOSKA** | `AWG 20–22` | Ke kutub **`(+)` Sirine SFM-27 12V**. |
| 6 | Luar #3 | **`-SIR`** | **HITAM** | `AWG 20–22` | Ke kutub **`(-)` Sirine SFM-27 12V** *(GND langsung dari PCB, bersebelahan dengan `+SIR`)*. |
| 7 | Dalam #4 | **`JOK`** | **UNGU** | `AWG 18–20` | **Cadangan nonaktif.** Fitur buka jok sudah dihapus dan pad ini tidak pernah aktif di firmware `v3.1.9+`. Biarkan kosong/isolasi. |
| 8 | Luar #4 | **`STD2`** | **HIJAU 2** | `AWG 20–22` | **Paralel** ke 2 kabel **switch standar samping** NMAX *(tanpa potong kabel asli; `STD1` & `STD2` bebas dibolak-balik)*. |
| 9 | Dalam #5 | **`STD1`** | **HIJAU 1** | `AWG 20–22` | Pasangan `STD2` (kontak kering relay `K4` untuk bypass standar saat starter via App/RF; juga wajib untuk fitur mematikan mesin yang ditinggal). |
| 10 | Luar #5 | **`STR2`** | **ORANGE 2** | `AWG 20` | Ke 2 jalur **tombol starter arah bendik/ECU** *(yang sudah dipisah dari saklar stang; `STR1` & `STR2` bebas dibolak-balik)*. |
| 11 | Dalam #6 | **`STR1`** | **ORANGE 1** | `AWG 20` | Pasangan `STR2` (kontak kering relay `K2` pemutar starter, otomatis aktif bareng relay rem `K3`). |
| 12 | Luar #6 | **`REM2`** | **BIRU 2** | `AWG 20–22` | **Paralel** ke 2 kabel **switch rem kiri/kanan** NMAX *(tanpa potong; `REM1` & `REM2` bebas dibolak-balik)*. |
| 13 | Dalam #7 | **`REM1`** | **BIRU 1** | `AWG 20–22` | Pasangan `REM2` (kontak kering relay `K3`, jadi starter via App/RF tidak perlu tarik tuas rem). |
| 14 | Luar #7 | **`BTN2`** | **KUNING 2** | `AWG 22` | Ke salah satu kaki **tombol starter fisik stang** *(sisi GND; harus sudah dipisah dari kabel bendik/ECU)*. |
| 15 | Dalam #8 | **`BTN1`** | **KUNING 1** | `AWG 22` | Ke kaki satunya **tombol starter fisik stang** *(input `A0` untuk fitur SmartKey 3× klik & starter fisik)*. |
| 16 | Luar #8 | **`RST`** | **ABU** *(opsional)* | `AWG 22–24` | *(Opsional)* Tombol **Reset Darurat** eksternal: pasang push-button antara **`RST`** dan **`BTN2` (`GND`)**. Jika tidak perlu, biarkan kosong. |

---

## 2. Sambungan ke Kotak Sekring Bawaan Yamaha NMAX (`PUTIH` & `PINK`)

1. **Cabut 3 sekring paling bawah** di kotak sekring NMAX:
   - Urutan ke-1 dari bawah: **`5A` (`TERMINAL`)**
   - Urutan ke-2 dari bawah: **`7,5A` (`HEAD`)**
   - Urutan ke-3 dari bawah: **`7,5A` (`IGNITION`)**
   *(Sekring lainnya biarkan tetap terpasang!)*
2. **WAJIB tes pakai tespen DC / multimeter** (ke-3 sekring dicabut, kunci kontak diputar **ON**):
   - **Kaki KANAN urutan ke-3 dari bawah** → wajib **`+12V`** saat kunci ON, dan **`0V`** saat kunci OFF.
   - **3 kaki KIRI** (urutan ke-1, 2, 3 dari bawah) → wajib **`0V`** (arah ECU/beban).
   *(Jika orientasi kotak sekring terbalik, patokan mutlak: **PINK = sisi +12V saat kontak ON**, **PUTIH = sisi 0V arah beban**.)*
3. **Sambung kabel `PINK` (`IGN`)** ke **kaki KANAN urutan ke-3 dari bawah** (`7,5A IGNITION`).
4. **Sambung kabel `PUTIH` (`KON`)** dicabangkan ke **3 kaki KIRI** (urutan ke-1, 2, 3 dari bawah).
   - **Sangat disarankan** memasang **sekring tancap mini** di masing-masing cabang (**`5A`**, **`7,5A`**, **`7,5A`**) agar proteksi tiap jalur tetap identik dengan standar pabrik.

---

## 3. Wiring Modul Internal (Sisi Kiri PCB)

### A. Header `JP1` — 4-Pin Modul RF 433 MHz `RX500` (Kiri Atas)
Urutan kaki **1:1 persis** dengan modul `RX500` (tanpa silang kabel, pakai kabel pita / Dupont 4-pin lurus ~3 cm lalu tempel rebah `RX500` di tutup dalam Box X1):
1. Pin 1 (atas, tanda **`-`**) → **`-`** (`GND`) `RX500`
2. Pin 2 (tengah, **`DO`**) → **`DO`** (`DATA`) `RX500`
3. Pin 3 (tengah, **`DO`**) → **`DO`** (`DATA`) `RX500`
4. Pin 4 (bawah, tanda **`+`**) → **`+`** (`+5V`) `RX500`
- Pad **`ANT`** `RX500`: pakai antena spiral 433 MHz bawaan atau kawat tembaga tunggal lurus **`17,3 cm`**.

### B. Kapsul Sensor Getar `SW2` (Label `VIB`, Kiri Bawah)
- Solder langsung **kapsul silinder `SW-420`** berdiri ke 2 lubang `SW2` (non-polaritas, boleh dibolak-balik).
- Kalibrasi sensitivitas: putar trimpot **`RV1` (`100kΩ`)** di sisi bawah PCB hingga **LED hijau `D8` padam saat diam** dan **berkedip saat motor/boks diketuk**.

---

## 4. Urutan Tes Aman Sebelum Dipasang Permanen
1. Pastikan **sekring luar 15A** pada kabel **MERAH (`B+`)** terpasang, dan **WeMos belum dipasang**.
2. Sambungkan **MERAH (`+`)** & **HITAM (`-`)** ke aki 12V → ukur pin `5V` di soket WeMos ≈ **`4,8 – 5,0 V`** dan LED daya hijau `D3` menyala.
3. Lepas aki → tancapkan **WeMos D1 Mini** ke female header (antena WiFi WeMos menghadap **kiri**, tepat di atas zona bebas tembaga `SARAMA SMARTKEY / AUTORA V3.1 - 2026`).
4. Sambungkan aki kembali → uji seluruh fitur (Kontak, Starter, Sirine, Remote RF, Sensor Getar) sebelum menutup Box X1.
5. *(Opsional hemat daya maksimal)*: setelah selesai tes, potong tipis **Solder Jumper `SJ1`** di sisi bawah PCB untuk mematikan LED daya `D3` (`0 mA` saat parkir).
