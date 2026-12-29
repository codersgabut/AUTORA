# Remote Rolling Code: Pembelian, Pemrograman, dan Pendaftaran

Berlaku untuk Motor ESP8266 `v3.1.7`, Motor ESP32-C3 `v3.0.42`, Mobil ESP32-C3 `v3.0.38`, dan yang lebih baru.

## 1. Yang harus dibeli

| Syarat | Nilai |
| :--- | :--- |
| Chip | **HCS301** (atau HCS300) |
| Frekuensi | **433,92 MHz**, modulasi ASK/OOK |
| Tombol | 4 |
| Kondisi | **Blank**: belum diprogram, dan ada lubang/pad pemrograman |

**Pilihan hemat (motor dan mobil):** remote biasa 4 tombol 433,92 MHz. Fungsinya sama dengan rolling code. Ada dua jenis: **duplikator kosong** yang diisi sendiri dengan `tools/RF_Code_Generator_WeMos`, atau **EV1527** yang sudah punya kode dari pabrik. Keduanya didaftarkan lewat *Setelan -> Perangkat -> Remote -> Remote Biasa*. Sinyalnya bisa direkam orang lain; bila itu mengkhawatirkan, buat PIN Darurat dan pilih *Wajib dengan HP* (bagian 4). Lewati bagian 2 dan 3.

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

1. Sambungkan HP, buka **Mode Normal**, dan matikan kontak.
2. Buka **Setelan -> Perangkat -> Remote -> Remote Rolling Code -> Daftarkan**, lalu masukkan 16 karakter kunci.
3. Tekan tombol **KUNCI**, **BUKA**, **CARI**, dan **START** satu per satu. Modul berbunyi 1x tiap tombol dan 3x saat selesai.
4. Hapus remote lama: buka pendaftaran 4 tombol remote, lalu hapus kodenya. Remote lama masih bisa ditiru.

Maksimal 2 remote. Bunyi 1x panjang berarti gagal: kunci salah atau waktu 45 detik habis.

## 4. Fungsi tombol

Bawaannya **Tanpa HP, selalu**: remote menggantikan HP. Ubah di *Setelan -> Perangkat -> Remote -> Akses Remote*.

| Tombol | Fungsi | Tanpa HP (selalu, atau 6 jam, 1 hari, 3 hari) | Wajib dengan HP |
| :--- | :--- | :--- | :--- |
| 1 | Kunci | Selalu bisa | Selalu bisa |
| 2 | Buka | Bisa | HP harus dekat |
| 3 | Cari kendaraan | Selalu bisa | Selalu bisa |
| 4, tahan | Hidupkan mesin, **motor** | Bisa | HP harus dekat |
| 4, tahan | Hidupkan mesin, **mobil** | Bisa, saat rem tangan aktif | HP harus dekat dan rem tangan aktif |
| 4, tahan | Matikan mesin, **mobil** | Hanya saat rem tangan aktif | Hanya saat rem tangan aktif |
| 4, tahan | Matikan mesin, **motor** | Bisa | Bisa |

Remote biasa dan rolling code berfungsi sama persis di motor maupun mobil. Bedanya hanya keamanan sinyal: sinyal remote biasa bisa direkam lalu diputar ulang orang lain.

**Kapan memilih Wajib dengan HP:** bila remote pernah hilang, atau kendaraan sering diparkir di tempat rawan dan memakai remote biasa. Pilihan ini butuh PIN Darurat, supaya Anda tidak terkunci di luar saat HP mati.

**HP mati saat Wajib dengan HP:** masukkan PIN Darurat. Setelah itu semua tombol bekerja sampai kendaraan terkunci lagi.

- Motor: tahan tombol starter 4 detik, lalu ketuk 4 angka PIN. Pada ESP8266, setelah PIN benar motor juga bisa dinyalakan tanpa kunci asli: ketuk starter 3 kali cepat, lalu tahan.
- Mobil: injak rem, tahan tombol start 3 detik, lepas, lalu ketuk 4 angka PIN.

Selama kendaraan dalam **Mode Peminjaman**, remote tetap bisa membuka tanpa HP.

**Unit yang diperbarui dari versi lama:** bila PIN Darurat sudah pernah dibuat, pilihannya tetap Wajib dengan HP sampai Anda mengubahnya.

**Mobil:** mesin yang dihidupkan dengan tombol 4 tidak mati sendiri. Jangan menghidupkannya di garasi tertutup. Bila ingin mati sendiri, pakai *Panaskan* di aplikasi.

Motor tidak punya sensor kecepatan. Pengaman tombol 4 hanya lama tahan 2,4 detik, jadi beri tahu pembeli agar tidak menahannya saat melaju.

## 5. Batasannya

- Tidak bisa ditiru dengan perekam biasa. Namun pelaku dengan alat khusus masih mungkin mengacaukan sinyal sambil merekam kode yang belum terpakai.
- KeeLoq adalah teknologi lama. Kunci yang berbeda tiap set membatasi kerugian bila satu kunci bocor.
- Remote yang hilang harus dihapus dari aplikasi. Hapus semua, lalu daftarkan kembali yang masih ada.
- Bila kendaraan dinyalakan dengan remote dan HP pemilik tidak pernah tersambung selama perjalanan itu, anti-begal tidak bekerja. Bila HP sempat tersambung lalu hilang, anti-begal bekerja; nyalakan **Mode Peminjaman** sebelum memberikan remote kepada peminjam.
- Setelah anti-begal mengunci kendaraan, remote tidak bisa membukanya (perlu HP pemilik atau PIN). Buat PIN Darurat supaya ini aktif.
- Bila remote ditekan lebih dari 16 kali di luar jangkauan, tekan tombolnya dua kali.
