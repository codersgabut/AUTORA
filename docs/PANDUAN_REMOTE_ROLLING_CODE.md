# Remote Terenkripsi (Rolling Code): Pembelian, Pemrograman, dan Pendaftaran

Berlaku untuk Motor ESP8266 `v3.1.8`, Motor ESP32-C3 `v3.0.43`, Mobil ESP32-C3 `v3.0.39`, dan yang lebih baru.

## 1. Yang harus dibeli

| Syarat | Nilai |
| :--- | :--- |
| Chip | **HCS301** (atau HCS300) |
| Frekuensi | **433,92 MHz**, modulasi ASK/OOK |
| Tombol | 4 |
| Kondisi | **Blank**: belum diprogram, dan ada lubang/pad pemrograman |

**Pilihan hemat (motor dan mobil):** remote biasa 4 tombol 433,92 MHz, misalnya Sonoff. Tombolnya sama dengan rolling code. Ada dua jenis: **duplikator kosong** yang diisi sendiri dengan `tools/RF_Code_Generator_WeMos`, atau **EV1527** yang sudah punya kode dari pabrik. Keduanya didaftarkan lewat *Setelan -> Perangkat -> Remote -> Remote Biasa*. Sinyalnya bisa direkam orang lain, jadi buat PIN Darurat: sesudah itu remote biasa hanya membuka kendaraan saat ponsel dekat (bagian 4). Lewati bagian 2 dan 3.

**Untuk rolling code, jangan beli:** remote EV1527/PT2262 ("fixed code" atau "learning code"), remote "duplicator/copy", remote 315 MHz, atau remote HCS301 yang sudah dikunci pabrik tanpa memberikan kuncinya.

Kalimat untuk pemasok:

> I need 4-button remotes, 433.92 MHz, genuine HCS301, **blank EEPROM with programming pads**. Or: please program each remote with my own 64-bit crypt key and unique serial, and send me the key list. Sample first.

## 2. Isi EEPROM tiap remote

| Bagian | Isi |
| :--- | :--- |
| `KEY_3..KEY_0` | 64-bit acak, **berbeda untuk tiap set**. Buat dengan `openssl rand -hex 8` |
| `SER_1..SER_0` | Nomor seri 28-bit, tidak boleh kembar |
| `SYNC` | `0000` |
| Discrimination | 10 bit terbawah nomor seri |
| Baud | 400 us (`BSL` = 0) |
| Envelope encryption, seed | Mati |

Kunci `0123456789ABCDEF` ditulis sebagai `KEY_3=0123`, `KEY_2=4567`, `KEY_1=89AB`, `KEY_0=CDEF`.

Cetak kunci di kartu remote. Siapa pun yang memegang kartu itu dapat membuat remote yang sama, jadi simpan terpisah dari kendaraan dan jangan difoto.

Firmware juga menerima remote yang diprogram pemasok dengan metode *normal learning*. Masukkan *manufacturer key* di kolom yang sama. Cara ini lebih lemah karena satu kunci dipakai banyak remote.

## 3. Pendaftaran di aplikasi

1. Sambungkan ponsel, buka **Mode Normal**, dan matikan kontak.
2. Buka **Setelan -> Perangkat -> Remote -> Remote Terenkripsi**, ketuk **Utama** (atau **Cadangan**), lalu masukkan 16 karakter kunci.
3. Tekan tombol **KUNCI**, **BUKA**, **CARI**, dan **START** satu per satu. Modul berbunyi 1x tiap tombol dan 3x saat selesai.
4. Bila tidak lagi memakai remote biasa, hapus: ketuk remote itu di Remote Biasa, lalu **Hapus remote ini**. Remote biasa masih bisa ditiru.

Maksimal 2 remote, dan masing-masing bisa dihapus sendiri. Bunyi 1x panjang berarti gagal: kunci salah atau waktu 45 detik habis.

## 4. Fungsi tombol

Bawaan rolling code: **Tanpa ponsel, selalu**, jadi remote menggantikan ponsel. Ubah di *Setelan -> Perangkat -> Remote -> Remote Terenkripsi -> Boleh tanpa ponsel*.

| Tombol | Fungsi | Tanpa ponsel (selalu, atau 6 jam, 1 hari, 3 hari) | Wajib dengan ponsel |
| :--- | :--- | :--- | :--- |
| 1 | Kunci | Selalu bisa | Selalu bisa |
| 2 | Buka | Bisa | Ponsel harus dekat |
| 3 | Cari kendaraan | Selalu bisa | Selalu bisa |
| 4, tahan | Hidupkan mesin, **motor** | Bisa | Ponsel harus dekat |
| 4, tahan | Hidupkan mesin, **mobil** | Bisa, saat rem tangan aktif | Ponsel harus dekat dan rem tangan aktif |
| 4, tahan | Matikan mesin, **mobil** | Hanya saat rem tangan aktif | Hanya saat rem tangan aktif |
| 4, tahan | Matikan mesin, **motor** | Bisa | Bisa |

**Remote biasa** punya tombol *Boleh tanpa ponsel* sendiri. Bawaannya mati pada unit baru, karena sinyalnya bisa direkam lalu diputar ulang orang lain: kolom *Wajib dengan ponsel* yang berlaku. Batas ini baru bekerja setelah **PIN Darurat dibuat**. Bila dinyalakan, remote biasa mengikuti pilihan rolling code.

**Kapan memilih Wajib dengan ponsel:** bila remote pernah hilang, atau kendaraan sering diparkir di tempat rawan. Pilihan ini berlaku untuk kedua jenis remote dan butuh PIN Darurat, supaya Anda tidak terkunci di luar saat ponsel mati.

**Ponsel mati saat Wajib dengan ponsel:** masukkan PIN Darurat. Setelah itu semua tombol bekerja sampai kendaraan terkunci lagi.

- Motor: tahan tombol starter 4 detik, lalu ketuk 4 angka PIN. Pada ESP8266, setelah PIN benar motor juga bisa dinyalakan tanpa kunci asli: ketuk starter 3 kali cepat, lalu tahan.
- Mobil: injak rem, tahan tombol start 3 detik, lepas, lalu ketuk 4 angka PIN.

Selama kendaraan dalam **Mode Peminjaman**, remote tetap bisa membuka tanpa ponsel.

**Unit yang diperbarui dari versi lama:** aturan lamanya tetap berlaku sampai Anda mengubahnya. Remote yang sudah terdaftar menjadi remote Utama.

**Mobil:** mesin yang dihidupkan dengan tombol 4 tidak mati sendiri. Jangan menghidupkannya di garasi tertutup. Bila ingin mati sendiri, pakai *Panaskan* di aplikasi.

Motor tidak punya sensor kecepatan. Pengaman tombol 4 hanya lama tahan 2,4 detik, jadi beri tahu pembeli agar tidak menahannya saat melaju.

## 5. Batasannya

- Tidak bisa ditiru dengan perekam biasa. Namun pelaku dengan alat khusus masih mungkin mengacaukan sinyal sambil merekam kode yang belum terpakai.
- KeeLoq adalah teknologi lama. Kunci yang berbeda tiap set membatasi kerugian bila satu kunci bocor.
- Remote yang hilang harus dihapus dari aplikasi. Hapus semua, lalu daftarkan kembali yang masih ada.
- Bila kendaraan dinyalakan dengan remote dan ponsel pemilik tidak pernah tersambung selama perjalanan itu, anti-begal tidak bekerja. Bila ponsel sempat tersambung lalu hilang, anti-begal bekerja; nyalakan **Mode Peminjaman** sebelum memberikan remote kepada peminjam.
- Setelah anti-begal mengunci kendaraan, remote tidak bisa membukanya (perlu ponsel pemilik atau PIN). Buat PIN Darurat supaya ini aktif.
- Bila remote ditekan lebih dari 16 kali di luar jangkauan, tekan tombolnya dua kali.
