# Sumber simulator

Seluruh sketch ESP32-C3 (`setup()` dan `loop()` asli) dikompilasi ke WebAssembly. `hw.h` dan `core.inc` meniru perangkat kerasnya.

Buka `../index.html` di browser untuk memakai simulator. Setelah firmware diubah, jalankan `bash build.sh` untuk mengompilasi ulang dan menguji semua skenario (butuh `pip install ziglang` dan Node.js).

## Berkas tampilan

- `index.html`: susunan halaman dan gaya.
- `tampilan.js`: panel kemudi, papan modul, remote, dan layar HP yang meniru tema bawaan aplikasi (Cyber Halo dan Executive Champagne).
- `ikon.js` dan `gambar/`: ikon dan gambar kendaraan dari `core/designsystem`.
- `sim.js`: dunia tiruan di sekeliling firmware dan daftar skenario.

`node sinkron.js <jumlah> <panjang> [n]` memberi urutan perintah acak dari aplikasi, remote, kunci, dan starter stang, lalu mencocokkan status terakhir di HP dengan kondisi nyata modul. Angka ketiga menghilangkan setiap potongan Bluetooth ke-n. Dijalankan otomatis oleh `build.sh`.
