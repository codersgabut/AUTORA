# SOP Flashing & Checklist QC Produksi — Autora SmartKey

Dokumen ini menjadi standar kerja produksi **firmware resmi Autora** (`Sarama_SmartKey` ESP8266 `v3.0.22`, `Sarama_SmartKey_ESP32C3` Motor `v3.0.26`, `Sarama_CarSmartKey_ESP32C3` Mobil `v3.0.19`) agar setiap modul yang dikirim ke pembeli lulus pengujian kelistrikan, keamanan, dan koneksi.

---

## 1. Pengaturan Kompilasi & Flashing (Arduino IDE / `arduino-cli`)

### Library Wajib
1. `WebSockets` oleh Markus Sattler (`Links2004`)
2. `rc-switch` oleh `sui77`

### Pengaturan Board yang Disarankan
- **Board:** `LOLIN(WEMOS) D1 R2 & mini`
- **MMU:** **`16KB cache + 48KB IRAM`** (`mmu=4816`) — ruang IRAM jauh lebih lega (**69%** dibanding 94% pada default) dan sangat disarankan untuk produksi & OTA jangka panjang.
- **Erase Flash (untuk unit baru / reset total):** `All Flash Contents` agar sisa EEPROM lama benar-benar bersih sebelum Serial unik dibuat otomatis.

Perintah cepat via `arduino-cli`:
```bash
# Kompilasi & ekspor .bin produksi (disarankan MMU 4816)
arduino-cli compile --fqbn esp8266:esp8266:d1_mini:mmu=4816 --export-binaries firmware/Sarama_SmartKey

# Upload langsung ke Wemos D1 Mini via USB
arduino-cli upload -p /dev/ttyUSB0 --fqbn esp8266:esp8266:d1_mini:mmu=4816 firmware/Sarama_SmartKey
```

---

## 2. Saklar Mode Produksi di `config.h`

Di [`firmware/Sarama_SmartKey/config.h`](../firmware/Sarama_SmartKey/config.h) cukup atur **1 baris makro** (default produksi saat ini: **`true`**):

```cpp
#define COMMERCIAL_LOCKED_SETUP_AP true
```

| Nilai Saklar | Kondisi Penggunaan | Perilaku Unit |
| :--- | :--- | :--- |
| **`false`** *(khusus lab / bench non-stiker)* | Pemasangan mandiri tanpa stiker Serial per boks | Sandi Setup AP = `srmkey1234`, aplikasi Autora otomatis mengisi Serial saat ketuk *Cek Perangkat*, pengguna tetap bisa mengganti Serial (8–20 karakter). |
| **`true`** *(default produksi massal berstiker)* | Setiap boks/unit ditempel stiker/kartu Serial unik | Sandi Setup AP = **Serial unik unit itu sendiri** (13 karakter `SRM...`), endpoint `/setup/info` **tidak** mengirim plaintext Serial, dan submit `/setup/wifi` wajib memakai prefix Serial yang valid. |

### Alur Cetak Stiker (Saat Beralih ke `COMMERCIAL_LOCKED_SETUP_AP = true`)
1. Flash unit baru dengan `COMMERCIAL_LOCKED_SETUP_AP true` & `Erase Flash: All Flash Contents`.
2. Buka Serial Monitor (`115200 baud`) — unit otomatis membuat Serial unik (contoh: `SRM7A9C4E12B0`) dan menampilkannya saat boot (dalam Mode Normal).
3. Catat/cetak Serial tersebut ke stiker unit & kartu boks (`docs/KARTU_PANDUAN_CEPAT.html`).

---

## 3. Daftar Perintah Serial Monitor Produksi (`115200 baud`)

| Perintah | Fungsi | Catatan Keamanan |
| :--- | :--- | :--- |
| `help` | Tampilkan daftar perintah | Selalu aktif |
| `status` | Cek 5-bit status, D2, D0, kalibrasi starter, & baseline A0 | Selalu aktif |
| `wifi` | Cek mode WiFi, Serial, SSID, & IP | Serial & SSID disamarkan saat `Mode Aman` |
| `serial set <SN>` | Atur Serial manual (6–20 huruf/angka) lalu reboot | Ditolak saat `Mode Aman` / Kontak ON |
| `wifi set <SSID>\|<PASS>` | Simpan kredensial Hotspot langsung via USB | Ditolak saat `Mode Aman` / Kontak ON |
| `rf list` | Lihat 4 kode Remote RF tersimpan | Tersembunyi saat `Mode Aman` |
| `rf learn 1..4` | Rekam tombol 1 (LOCK), 2 (UNLOCK), 3 (FINDER), 4 (START) | Ditolak saat `Mode Aman` / Kontak ON |
| `rf clear` | Hapus seluruh kode remote RF | Ditolak saat `Mode Aman` / Kontak ON |
| `getar on` / `getar off` | Aktifkan / nonaktifkan Sensor Getar D0 | `getar off` ditolak saat `Mode Aman` |
| `starter set <crank> <pump>` | Kalibrasi crank (`400..2500`) & pompa (`0..4000`) ms | Ditolak saat `Mode Aman` / starter aktif |

---

## 4. Checklist QC Per Unit (Sebelum Masuk Boks)

Centang setiap poin di bawah ini untuk setiap modul yang selesai dirakit:

- [ ] **1. Uji Power-On Bersih:** Nyalakan daya 12V → pastikan tidak ada relay berkedip (`D3`, `D5`, `D6`, `D7` OFF; `D4` diam).
- [ ] **2. Uji Serial & A0 Baseline:** Buka Serial Monitor (`115200`) → ketik `status` → pastikan `A0 Base > 900`, `D2 Kontak: OFF`, `D0 Getar: LOW (ON)`.
- [ ] **3. Uji Setup AP & Provisioning:** Sambungkan HP QC ke `Bikora_Setup_XXXX` (ESP32-C3 Motor), `Moto_Setup_XXXX` (ESP8266 Motor), atau `Car_Setup_XXXX` (ESP32-C3 Mobil) → ketuk *Cek Perangkat* di aplikasi Autora → simpan Hotspot HP QC → dengar **2× beep pendek** → aplikasi terhubung via WebSocket (indikator hijau + RSSI tampil).
- [ ] **4. Uji 5 Relay Output:** Dari aplikasi, uji bertahap: **Kontak ON/OFF** (`D6` + `D7`), **Starter** (`D5`), **Buka Jok** (`D3` pulsa 1 dtk), **Cari Motor** (`D4` 3×3 beep).
- [ ] **5. Uji Mode Normal vs Mode Aman (D2):**
  - Mode Normal: beri sinyal HIGH ke `D2` → `D6` ON dan `D7` tetap OFF.
  - Mode Aman: beri sinyal HIGH ke `D2` → `D6` tetap OFF, sirine berbunyi 10 detik, dan notifikasi alarm muncul di HP QC.
- [ ] **6. Uji Sensor Getar HW-072 (D0):** Masuk Mode Aman, tunggu 4 detik (pastikan saat diam kedua LED HW-072 menyala stabil & `/diag` menunjukkan `"d0Raw":0, "vibArmed":true`), ketuk sensor HW-072 → pastikan LED kedua (`开关`) berkedip padam & sirine 10 detik menyala.
- [ ] **7. Uji Pairing Remote RF 4 Tombol *(jika paket dengan remote)*:** Daftarkan Tombol 1–4 lewat aplikasi → uji LOCK, UNLOCK, FINDER, tahan Tombol 4 (Start/Stop), tahan Tombol 1 (masuk Mode Hemat / WiFi OFF), dan tahan Tombol 2 (bangunkan WiFi).
- [ ] **8. Uji 3x Klik Starter Stang (A0):** Di Mode Aman dengan HP QC dekat, tekan tombol A0 3x cepat → kontak ON (2x beep); 3x cepat lagi → kontak OFF & Mode Aman (1x panjang).
- [ ] **9. Reset Wi-Fi Sebelum Kemas:** Pastikan Mode Normal & Kontak OFF → jalankan **Reset Wi-Fi** (Tombol 4 RF: 3× cepat + tahan ke-4 hingga **4× beep pendek**) agar Hotspot HP QC terhapus dan unit kembali bersih ke Mode Setup AP (`Bikora_Setup_XXXX` / `Moto_Setup_XXXX` / `Car_Setup_XXXX`).
- [ ] **10. Kelengkapan Boks:** Modul + harness kabel + (opsional Remote RF & sensor HW-072) + cetakan **[Kartu Panduan Cepat](KARTU_PANDUAN_CEPAT.html)** sudah masuk boks.
