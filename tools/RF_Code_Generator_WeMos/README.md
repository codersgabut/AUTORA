# BIKORA RF433 — Code Generator & Verifier (WeMos D1 Mini)

Alat meja kerja (standalone workbench tool) berbasis **WeMos D1 Mini (ESP8266)** untuk men-generate 4 kode unik remote RF 433 MHz secara deterministik dari Serial Unit motor/mobil, memancarkannya ke remote duplikator kosong, sekaligus memverifikasi hasil duplikasi secara otomatis.

## Isi Folder

- [`RF_Code_Generator_WeMos.ino`](./RF_Code_Generator_WeMos.ino) — Sketch Arduino IDE (nama folder sudah sesuai standar Arduino IDE).
- [`rf_generator_wiring.png`](./rf_generator_wiring.png) — Skematik wiring berwarna.
- [`rf_generator_webui.png`](./rf_generator_webui.png) — Tampilan Web Interface (`http://192.168.4.1`).

## Wiring WeMos D1 Mini (ESP8266)

| Pin WeMos | Koneksi |
| --- | --- |
| `5V` | `FS1000A (VCC)` + `MX-RM-5V / RX470 (VCC)` + `C1 100 nF (+)` |
| `G` | `FS1000A (GND)` + `MX-RM-5V / RX470 (GND)` + `C1 100 nF (-)` + ujung bawah `R2 (3.3k)` |
| `D1` | `FS1000A (ATAD / DATA)` (TX) |
| `D2` | Titik tengah pembagi tegangan `R1 (2.2k)` dari `RX DATA` & `R2 (3.3k)` ke `GND` |
| `D4` | LED biru onboard WeMos (otomatis berkedip saat memancar / verifikasi cocok) |

![Skematik Wiring RF433 Code Generator](./rf_generator_wiring.png)

## Langkah Upload (Arduino IDE)

1. Install library **`rc-switch`** melalui Arduino Library Manager.
2. Buka [`RF_Code_Generator_WeMos.ino`](./RF_Code_Generator_WeMos.ino) di Arduino IDE.
3. **WAJIB:** buat berkas `secrets.h` di folder yang sama, berisi satu baris `#define MASTER_SECRET "KATA-RAHASIA-ANDA"`. Tanpa berkas ini sketch tidak bisa dikompilasi. Berkas ini tidak ikut ke Git. Simpan backup kata rahasia tersebut dan jangan diubah lagi setelah produksi.
4. Pilih Board: **`LOLIN(WEMOS) D1 R2 & mini`**, lalu klik **Upload**.

## Cara Pakai

1. Colok WeMos ke charger HP / powerbank / laptop.
2. Hubungkan HP ke Wi-Fi **`BIKORA_RF_GEN`** (sandi default: `bikora433`).
3. Buka browser HP ke **`http://192.168.4.1`**.
4. Ketik Serial Unit motor (misal `SRMBE7370B3`) lalu klik **"Generate 4 Kode"**.
5. Klik **"Pancar 5 dtk"** pada Kolom 1–4 sambil menempelkan remote duplikator kosong (`< 2 cm`) dan menahan tombol fisik remote hingga LED remote berkedip cepat.
6. Setelah terisi, tekan tombol 1–4 pada remote untuk verifikasi otomatis (kolom menyala hijau **`COCOK`**).
7. Daftarkan ke modul lewat aplikasi: Mode Normal, kontak OFF, lalu **Setelan → Perangkat → Remote → Remote Biasa → Utama**. Ketuk **Mulai daftarkan**, lalu tekan tiap tombol remote 2 kali sesuai petunjuk di layar.

**Remote yang cocok:** remote duplikator/copy kosong 4 tombol, **433,92 MHz**, jenis *fixed code / learning code*. Remote EV1527 biasa sudah punya kode dari pabrik dan tidak bisa diisi (tetap bisa langsung didaftarkan). HCS301 kosong tidak bisa diisi dengan alat ini.

**Remote kedua (disarankan):** generate dengan akhiran, misalnya `SRMBE7370B3-2`, lalu daftarkan sebagai **Cadangan**. Dengan kode berbeda, tiap remote bisa dihapus sendiri bila hilang. Bila diisi dengan Serial yang sama, remote langsung berfungsi tanpa didaftarkan, tetapi keduanya hanya bisa dihapus bersamaan.

**Remote hilang:** hapus remote itu di aplikasi. Untuk penggantinya, generate dengan akhiran yang belum pernah dipakai, misalnya `SRMBE7370B3-3`, isi remote baru, lalu daftarkan.

![Tampilan Web UI RF433 Code Generator](./rf_generator_webui.png)
