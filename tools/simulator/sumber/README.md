# Sumber simulator

Seluruh sketch ESP32-C3 (`setup()` dan `loop()` asli) dikompilasi ke WebAssembly. `hw.h` dan `core.inc` meniru perangkat kerasnya.

Buka `../index.html` di browser untuk memakai simulator. Setelah firmware diubah, jalankan `bash build.sh` untuk mengompilasi ulang dan menguji semua skenario (butuh `pip install ziglang` dan Node.js).

## Berkas tampilan

- `index.html`: susunan halaman dan gaya.
- `tampilan.js`: panel kemudi, papan modul, remote, dan layar HP yang meniru tema bawaan aplikasi (Cyber Halo dan Executive Champagne).
- `ikon.js` dan `gambar/`: ikon dan gambar kendaraan dari `core/designsystem`.
- `papan-tampilan.js`: gambar papan PCB, keterangan komponen, dan putar ulang rekaman.
- `papan.js`: hitungan tegangan papan dan relay yang benar-benar menarik.
- `papan-data.js`, `papan-gelombang.js`: hasil otomatis, jangan diubah dengan tangan.
- `sim.js`: dunia tiruan di sekeliling firmware dan daftar skenario.

`node sinkron.js <jumlah> <panjang> [n]` memberi urutan perintah acak dari aplikasi, remote, kunci, dan starter stang, lalu mencocokkan status terakhir di HP dengan kondisi nyata modul. Angka ketiga menghilangkan setiap potongan Bluetooth ke-n. Dijalankan otomatis oleh `build.sh`.

## Papan PCB

- `python papan.py` membuat `papan-data.js` dari berkas KiCad di `hardware`. Jalankan setelah desain PCB diubah.
- `python rangkaian.py <ngspice_con>` membuat `papan-gelombang.js` dari simulasi ngspice. Jalankan setelah rangkaian atau nilai komponen diubah.
- `node papan-uji.js` membandingkan rumus langsung dengan ngspice, memeriksa semua jaringan, dan menjalankan semua skenario pada kondisi normal dan terburuk. Dijalankan otomatis oleh `build.sh`.

Lama boot, model penurun tegangan, dan batas energi D1 masih perkiraan. Cocokkan dengan pengukuran di papan asli.
