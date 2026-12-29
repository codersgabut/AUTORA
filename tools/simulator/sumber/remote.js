// Uji dua remote per jenis (Utama dan Cadangan) serta izin "Tanpa HP" untuk remote biasa. Dipakai fungsi-motor.js dan fungsi-mobil.js.
module.exports = (baru, cek, jenis) => {
  const motor = jenis === 'motor';
  let u, s, t;
  const tel = () => JSON.parse(u.teks(u.x.telemetri()) || '{}');
  const tekan = (kode, ms = 300, lepas = 1500) => { u.rf = kode; u.maju(ms); u.rf = 0; return u.maju(lepas); };
  const rekam = (nomor, kode, ms = 400) => { u.kirim(`rflearn/${nomor}`, 1000); tekan(kode, 300, 500); tekan(kode, ms); return tel(); };
  const terkunci = () => !!u.baca().aman;
  const tanpaHp = (...atur) => { u = baru(); for (const c of atur) u.kirim(c); u.hpHidup = false; u.maju(40000); };
  const IZIN_MATI = 'fitur/rf_biasa_tanpa_hp/off';

  // --- Remote biasa: Utama dan Cadangan ---
  u = baru(); let seq = tel().rfSaveSeq;
  for (let n = 5; n <= 8; n++) { t = rekam(n, 8000 + n); cek(`Cadangan: rekam tombol ${n - 4}`, t.rfLearn === 0 && t.rfMask === (15 | ((1 << (n - 4)) - 1) << 4) && t.rfSaveSeq === ++seq, JSON.stringify([t.rfLearn, t.rfMask, t.rfSaveSeq])); }
  tekan(8005); const kunci2 = terkunci(); tekan(8006); cek('Cadangan: tombol 1 mengunci, tombol 2 membuka', kunci2 && !terkunci());
  tekan(1111); const kunci1 = terkunci(); tekan(8006); cek('Dikunci Utama, dibuka Cadangan', kunci1 && !terkunci());
  tekan(8008, 3200, 8000); cek('Cadangan: tombol 4 ditahan menghidupkan', u.mesin); tekan(4444, 3200, 2500); cek('Utama: tombol 4 mematikan', !u.mesin);
  u.kirim('keamanan/normal'); u.restartModul(); u.maju(5000); cek('Cadangan tersimpan setelah modul restart', tel().rfMask === 255, String(tel().rfMask));
  u.kirim('keamanan/normal'); seq = tel().rfSaveSeq; t = rekam(6, 1111); cek('Tombol milik Utama ditolak untuk Cadangan', t.rfLearn === 0 && t.rfMask === 255 && t.rfSaveSeq === seq, JSON.stringify([t.rfMask, t.rfSaveSeq, seq])); cek('Penolakan tidak menjalankan tombolnya', !terkunci());
  t = rekam(1, 8005); cek('Tombol milik Cadangan ditolak untuk Utama', t.rfMask === 255 && t.rfSaveSeq === seq);
  t = rekam(5, 8006); cek('Tombol yang sama di satu remote pindah fungsi', t.rfMask === 255 - 32 && t.rfSaveSeq === seq + 1, String(t.rfMask));
  for (const c of ['rfclear/', 'rfclear/3', 'rfclear/12', 'rflearn/9', 'rflearn/0']) { u.kirim(c); cek(`Perintah salah tidak mengubah apa pun: ${c}`, tel().rfMask === 255 - 32 && tel().rfLearn === 0); }
  u.kirim('rfclear/2'); cek('Hapus Cadangan saja', tel().rfMask === 15); tekan(8006); tekan(8005); cek('Cadangan yang dihapus tidak bekerja lagi', !terkunci());
  t = rekam(5, 8005); u.kirim('rfclear/1'); cek('Hapus Utama saja', tel().rfMask === 16, String(tel().rfMask)); tekan(1111); const mati = !terkunci(); tekan(8005); cek('Utama terhapus tidak bekerja, Cadangan tetap bekerja', mati && terkunci());
  u.kirim('rfclear/2'); cek('Hapus satu remote ditolak saat terkunci', tel().rfMask === 16); u.kirim('keamanan/normal'); u.kirim('rfclear'); cek('Hapus semua dari aplikasi lama', tel().rfMask === 0);

  // --- Tombol yang masih ditekan setelah direkam ---
  u = baru(); rekam(1, 7001, 4000); cek('Tombol Kunci tetap ditekan setelah direkam: tidak mengunci', !terkunci()); tekan(7001); cek('Setelah dilepas, tombol itu bekerja', terkunci());
  u = baru(); u.kirim('rflearn/1', 1000); tekan(7001, 300, 500); u.rf = 7001; u.maju(600); u.perintah('rflearn/2'); u.maju(2000); t = tel(); cek('Tombol yang ditahan tidak terekam untuk fungsi berikutnya', t.rfLearn === 2 && (t.rfMask & 3) === 3, JSON.stringify([t.rfLearn, t.rfMask])); u.rf = 0; u.maju(900); tekan(7002, 300, 500); tekan(7002); cek('Tombol berikutnya terekam', tel().rfLearn === 0); tekan(7001); const k = terkunci(); tekan(7002); cek('Keduanya bekerja sesuai fungsinya', k && !terkunci());

  // --- Harus ditekan dua kali dengan kode yang sama ---
  const belum = (nama) => { t = tel(); cek(nama, t.rfLearn === 5 && t.rfMask === 15, JSON.stringify([t.rfLearn, t.rfMask])); };
  u = baru(); u.kirim('rflearn/5', 1000); tekan(8005); belum('Sekali tekan belum tersimpan'); tekan(8005); cek('Tekan kedua tersimpan', tel().rfLearn === 0 && tel().rfMask === 31);
  u = baru(); u.kirim('rflearn/5', 1000); tekan(8005, 5000); belum('Ditahan lama tetap dihitung satu tekan');
  u = baru(); u.kirim('rflearn/5', 1000); tekan(9999); tekan(8005); belum('Remote tetangga lewat sekali: tidak ada yang tersimpan'); tekan(8005); cek('Remote sendiri tersimpan', tel().rfMask === 31); tekan(9999); const asing = terkunci(); tekan(8005); cek('Yang tersimpan remote sendiri, bukan tetangga', !asing && terkunci());
  u = baru(); u.kirim('rflearn/5', 1000); tekan(8005); u.kirim('rfcancel'); u.kirim('rflearn/5', 1000); tekan(8005); belum('Tekan dari perekaman yang dibatalkan tidak ikut dihitung');
  u = baru(); u.kirim('rflearn/5', 1000); tekan(8005, 200, 300); tekan(8005, 200, 1500); cek('Dua tekan cepat diterima', tel().rfMask === 31);

  // --- Remote biasa tanpa izin "Tanpa HP" ---
  u = baru(); u.kirim(IZIN_MATI); t = tel(); cek('Izin remote biasa dimatikan, izin rolling tetap', t.rfBiasaBebas === false && t.rfAllowNoPhone === true); u.tahan('biasa', 1, 300); u.tahan('biasa', 2, 300); cek('HP dekat: remote biasa tetap membuka', !terkunci());
  tanpaHp(IZIN_MATI); u.tahan('biasa', 1, 300); cek('Tanpa izin, HP tidak ada: remote biasa tetap mengunci', terkunci()); u.tahan('biasa', 2, 300, 0); s = u.baca(); cek('Tanpa izin, HP tidak ada: remote biasa tidak membuka', s.aman && s.src === 'rf_blocked', s.src); u.tahan('biasa', 4, 3200, 6000); cek('Tanpa izin, HP tidak ada: remote biasa tidak menghidupkan', !u.mesin); u.tahan('rolling', 2, 300); cek('Rolling code tetap membuka', !terkunci());
  tanpaHp(IZIN_MATI, 'fitur/pin_darurat/off'); u.tahan('biasa', 1, 300); u.tahan('biasa', 2, 300); cek('PIN Darurat belum dibuat: remote biasa tetap membuka (tidak terdampar)', !terkunci());
  tanpaHp(IZIN_MATI, 'fitur/pinjam/6'); u.tahan('biasa', 1, 300); u.tahan('biasa', 2, 300); cek('Sedang dipinjamkan: remote biasa membuka', !terkunci());
  tanpaHp(IZIN_MATI, 'fitur/rf_tanpa_hp/off', 'fitur/rf_biasa_tanpa_hp/on'); u.tahan('biasa', 1, 300); u.tahan('biasa', 2, 300); s = u.baca(); cek('Izin remote biasa dinyalakan saat "Wajib dengan HP": keduanya jadi Tanpa HP selalu', !s.aman && s.rfnp === 1 && s.rfMin === 65535);
  if (motor) {
    tanpaHp(IZIN_MATI); u.tahan('rolling', 4, 3200, 8000); const hidup = u.mesin; u.maju(20000); u.tahan('biasa', 4, 3200, 2500); cek('Tanpa izin: rekaman tombol 4 tidak mematikan motor yang dikendarai', hidup && u.mesin); u.klik(2); u.starterBtn = 1; u.maju(1000); u.starterBtn = 0; u.maju(2000); cek('Pengendara tetap bisa mematikan dengan starter 2x lalu tahan', !u.mesin);
  }

  // --- "Wajib dengan HP" berlaku untuk kedua jenis, dan izin remote biasa tidak pernah menyala sendiri ---
  tanpaHp('fitur/rf_biasa_tanpa_hp/on', 'fitur/rf_tanpa_hp/off', 'fitur/rf_tanpa_hp/selalu'); t = tel(); cek('Setelah Wajib dengan HP, izin rolling tidak menyalakan izin remote biasa', t.rfBiasaBebas === false && t.rfAllowNoPhone === true, String(t.rfBiasaBebas)); u.tahan('biasa', 1, 300); u.tahan('biasa', 2, 300); cek('Remote biasa tetap tidak membuka, rolling membuka', terkunci() && (u.tahan('rolling', 2, 300), !terkunci()));
  u = baru(); u.kirim('fitur/rf_tanpa_hp/on/6'); cek('Tanpa HP 6 jam: remote biasa yang diizinkan ikut', tel().rfBiasaBebas === true); u.lompat(7); u.maju(1000); u.kirim('fitur/rf_tanpa_hp/on/6'); cek('Setelah hangus, izin remote biasa harus dinyalakan lagi', tel().rfBiasaBebas === false);
  u = baru(); u.kirim('rflearn/5', 1000); u.kirim('keamanan/aman'); cek('Mengunci membatalkan perekaman', tel().rfLearn === 0); tekan(9005); cek('Tombol asing saat terkunci tidak terekam', tel().rfMask === 15);
  if (motor) {
    for (const j of ['biasa', 'rolling']) { u = baru(); u.kirim('fitur/remote_rf/off'); u.kirim('daya/hemat', 5000); u.hpHidup = false; u.maju(20000); u.tahan(j, 2, 300); cek(`Remote Fisik OFF: remote ${j} tetap mati di Mode Hemat`, terkunci()); u.hpHidup = true; u.maju(20000); cek('dan sakelarnya tidak berubah', tel().remot === false); }
    for (const [j, sirine] of [['biasa', true], ['rolling', false]]) { u = baru(); u.kirim(IZIN_MATI); u.kirim('fitur/rf_tanpa_hp/on/6'); u.maju(3000); u.tahan(j, 4, 3200, 8000); const hidup = u.mesin; u.jalan = 1; u.maju(20000); u.hpHidup = false; u.maju(60000); cek(`Rolling dipinjamkan 6 jam, dihidupkan remote ${j}, HP hilang: ${sirine ? 'anti-begal bekerja' : 'tidak ada sirine'}`, hidup && (u.bunyiMs > 3000) === sirine, `hidup=${hidup} bunyi=${u.bunyiMs}`); }
  }

  // --- Unit lama dan unit baru setelah pembaruan firmware ---
  u = baru(); u.kirim(IZIN_MATI); u.x.lupaIzin(); u.restartModul(); u.maju(5000); cek('Unit lama dengan remote biasa: aturan lama dipertahankan', tel().rfBiasaBebas === true);
  u = baru(); u.kirim('rfclear'); u.x.lupaIzin(); u.restartModul(); u.maju(5000); cek('Unit tanpa remote biasa: memakai aturan baru', tel().rfBiasaBebas === false); u.kirim('keamanan/normal'); rekam(1, 7001); u.restartModul(); u.maju(5000); cek('Tetap aturan baru setelah remote pertama didaftarkan', tel().rfBiasaBebas === false && tel().rfMask === 1);

  // --- Rolling code: Utama dan Cadangan ---
  const daftar = (serial) => { const [hi, lo] = [0x13579BDF, 0x2468ACE1]; u.kirim('rolling/daftar/13579BDF2468ACE1', 500); [2, 4, 8, 1].forEach((b, i) => { for (let r = 0; r < 3; r++) { u.x.fob(hi, lo, serial, 50 + i, b, 400, 0); u.maju(120); } u.maju(700); }); u.maju(1500); };
  let hitung = 60; const fob2 = (b) => { u.x.fob(0x13579BDF, 0x2468ACE1, 0x0ABCDE1, ++hitung, b, 400, 0); u.maju(1500); };
  u = baru(); cek('Rolling: baru Utama', tel().rollMask === 1); daftar(0x0ABCDE1); t = tel(); cek('Rolling: Cadangan terdaftar', t.rollMask === 3 && t.rollCount === 2, String(t.rollMask)); fob2(2); const r2 = terkunci(); fob2(4); cek('Rolling Cadangan mengunci dan membuka', r2 && !terkunci());
  for (const c of ['rolling/hapus/', 'rolling/hapus/3']) { u.kirim(c); cek(`Perintah salah tidak menghapus: ${c}`, tel().rollMask === 3); }
  u.kirim('rolling/hapus/1'); cek('Rolling: hapus Utama saja', tel().rollMask === 2); u.tahan('rolling', 1, 300); const r1 = terkunci(); fob2(2); cek('Rolling Utama terhapus, Cadangan tetap bekerja', !r1 && terkunci());
  u.restartModul(); u.maju(5000); cek('Rolling: tetap setelah restart', tel().rollMask === 2); u.kirim('rolling/hapus'); cek('Rolling: hapus semua', tel().rollMask === 0);
  cek('Status muat dalam satu kiriman (dua remote)', u.teks(u.x.telemetri()).length < (motor ? 1230 : 1700), String(u.teks(u.x.telemetri()).length));
};
