// Uji keyless motor: Mati, Buka Mode Aman, dan Buka dan Nyalakan, termasuk standar samping & berkendara sinyal lemah.
module.exports = (baru, cek) => {
  const R = { KONTAK: 1, STANDAR: 4 };
  const J = JSON.stringify, MENIT = 60000;
  const siap = (tingkat = 'penuh') => { const k = baru(); k.kirim(`fitur/keyless/${tingkat}`); return k; };
  const lewatHotspot = (tingkat) => { const k = siap(tingkat); k.hotspot = true; k.maju(3000); k.bluetooth = false; k.maju(3000);
    const kirim = k.kirim; k.kirim = (c, ms) => { k.bluetooth = true; k.maju(2500); kirim(c, 500); k.bluetooth = false; return k.maju(ms || 1500); }; return k; }; // Perintah dikirim lewat Bluetooth sebentar, jaraknya dibaca dari hotspot
  const nyala = (k) => { k.kirim('mesin/start', 8000); return k.mesin; };
  const aman = (k) => !!k.baca().aman;
  const kontak = (k) => !!(k.out & R.KONTAK), bypass = (k) => !!(k.out & R.STANDAR);
  const lulusUji = (k) => { nyala(k); k.jagang = 1; k.kirim('fitur/standar/uji', 16000); const s = k.baca().standarUji; k.jagang = 0; k.maju(1500); return s === 1; };
  const kejadian = (k) => { k.bluetooth = true; k.maju(4000); return k.tel().autoEvent; };
  const pergi = (k, ms = 5 * MENIT, m = 45) => { k.jarak = m; k.maju(ms); }, pulang = (k, ms = 9000) => { k.jarak = 1; k.maju(ms); };

  // ---------- Tingkat keyless ----------
  { const k = baru(); cek('Keyless bawaan pabrik: Mati (tidak menyalakan mesin sendiri)', k.tel().keylessStart === false && k.tel().autoStart === false);
    k.kirim('fitur/proximity/on'); k.maju(6000); k.cabutAki(); k.maju(500); k.pasangAki(); k.maju(3000); cek('Bawaan tetap Buka Mode Aman setelah aki dicabut', k.tel().autoStart && k.tel().keylessStart === false);
    k.kirim('fitur/keyless/penuh'); k.maju(6000); k.cabutAki(); k.maju(500); k.pasangAki(); k.maju(3000); cek('Mode Buka dan Nyalakan bertahan setelah aki dicabut', k.tel().autoStart && k.tel().keylessStart === true); }
  for (const [nama, buat] of [['Bluetooth', siap], ['Hotspot', lewatHotspot]]) {
    { const k = buat('buka'); pergi(k); const kunci = aman(k); pulang(k); cek(`${nama}, Buka Mode Aman: pergi mengunci, kembali hanya membuka`, kunci && !aman(k) && !k.mesin && !kontak(k), J([kunci, aman(k), k.mesin])); }
    { const k = buat('penuh'); pergi(k); const kunci = aman(k); pulang(k); cek(`${nama}, Buka dan Nyalakan: kembali membuka dan menyalakan`, kunci && !aman(k) && k.mesin && kejadian(k) === 'auto_on', J([kunci, aman(k), k.mesin, kejadian(k)])); }
    { const k = buat('penuh'); k.kirim('keamanan/aman'); k.maju(8000); const tetap = aman(k); pergi(k); pulang(k); const hidup = !aman(k) && k.mesin;
      cek(`${nama}, Buka dan Nyalakan, dikunci manual: kembali langsung membuka & menyalakan mesin`, tetap && hidup, J([tetap, aman(k), k.mesin])); }
    { const k = buat('buka'); k.kirim('keamanan/aman'); pergi(k); pulang(k); const buka = !aman(k); k.maju(46000); const kunci = aman(k); k.maju(2 * MENIT); const diam = aman(k); pergi(k); pulang(k);
      cek(`${nama}, Buka Mode Aman, dikunci manual lalu tidak dipakai: terkunci lagi, tidak menyala`, buka && kunci && diam && !aman(k) && !k.mesin, J([buka, kunci, diam, aman(k), k.mesin])); }
  }
  { // Buka Mode Aman: Bluetooth membuka kunci manual, lalu hotspot yang menyusul tersambung tidak boleh menyalakan mesin
    const k = siap('buka'); k.kirim('keamanan/aman'); pergi(k); pulang(k); const buka = !aman(k); k.hotspot = true; let nyalaSendiri = false; for (let i = 0; i < 40; i++) { k.maju(1000); nyalaSendiri = nyalaSendiri || k.mesin || kontak(k); }
    cek('Buka Mode Aman, dikunci manual: hotspot yang menyusul tersambung tidak menyalakan mesin', buka && !nyalaSendiri, J([buka, nyalaSendiri])); }
  { const k = siap('penuh'); pergi(k); k.kunci = 1; k.maju(1500); const alarm = k.baca().alarm; k.kunci = 0; k.maju(15000); pulang(k); cek('Kunci kontak dicoba orang: pemilik kembali, terbuka tanpa menyala', alarm && !aman(k) && !k.mesin, J([alarm, aman(k), k.mesin])); }
  { const k = siap('penuh'); k.jarak = 45; k.maju(3000); const kunci = aman(k); k.jarak = 3; k.maju(8000); cek('Mode Buka dan Nyalakan: pergi sebentar (3 dtk) lalu kembali 3 m langsung menyala', kunci && !aman(k) && k.mesin, J([kunci, aman(k), k.mesin])); }
  { const k = siap('buka'); k.jarak = 45; k.maju(5000); const kunci = aman(k); k.jarak = 1; k.maju(4000); const belum = aman(k); k.maju(10000); cek('Mode Buka Mode Aman: pergi < 10 detik belum terbuka seketika', kunci && belum && !aman(k), J([kunci, belum, aman(k)])); }
  { const k = siap('penuh'); pergi(k); k.lompat(13); const tidur = !!k.baca().tidur; pulang(k); cek('Mode Hemat setelah 12 jam: kembali tetap terbuka', tidur && !k.baca().tidur && !aman(k), J([tidur, k.baca().tidur, aman(k)])); }

  // ---------- Buka-tutup berulang ----------
  { const k = siap('buka'); k.kirim('keamanan/aman'); let buka = 0, lama = 0, dulu = true;
    for (let t = 0; t < 30 * 60; t++) { k.jarak = t % 60 < 30 ? 10 : 2; k.maju(1000); const s = aman(k); if (dulu && !s) buka++; if (!s) lama++; dulu = s; }
    cek('Dikunci manual, sinyal naik turun 30 menit: tidak buka-tutup berulang', buka <= 1 && lama <= 60, `terbuka ${buka}x, ${lama} dtk`); }

  // ---------- Uji pemasangan standar samping ----------
  { const k = siap(); cek('Uji standar ditolak saat mesin mati', !k.kirim('fitur/standar/uji').mesinFw && k.tel().standTest === 0);
    nyala(k); k.jagang = 1; const s1 = k.kirim('fitur/standar/uji', 2500).standarUji; k.maju(14000); const lulus = k.baca().standarUji; const mati = !k.mesin && !kontak(k);
    k.maju(6000); k.cabutAki(); k.maju(500); k.pasangAki(); k.maju(3000);
    cek('Uji standar: standar turun mematikan mesin = lulus, kontak mati, tersimpan', s1 === 2 && lulus === 1 && mati && k.tel().standTest === 1, J([s1, lulus, mati, k.tel().standTest])); }
  { const k = siap(); nyala(k); k.jagang = 0; k.kirim('fitur/standar/uji', 8000); cek('Uji standar: standar naik = gagal, mesin tetap hidup', k.baca().standarUji === 4 && k.mesin && kontak(k), J([k.baca().standarUji, k.mesin])); }
  { const k = siap(); k.kabelStandar = false; nyala(k); k.jagang = 1; k.kirim('fitur/standar/uji', 8000); cek('Uji standar: kabel STD belum terpasang = gagal', k.baca().standarUji === 4 && k.mesin); }

  // ---------- Pemilik menjauh ----------
  for (const [nama, jauh] of [['sinyal melemah', 18], ['sinyal putus', 45]]) {
    const k = siap('penuh'); nyala(k); k.jagang = 1; k.jarak = jauh; k.maju(3000); const peringatan = k.mesin && k.bunyiX >= 3; k.maju(5000); const matiKunci = !k.mesin && !kontak(k) && aman(k) && !k.baca().alarm;
    k.jagang = 0; k.maju(4000); pulang(k); cek(`Mode Buka dan Nyalakan menjauh, standar samping turun, ${nama}: buzzer 4 dtk, mesin & kontak mati, terkunci, dekat nyala lagi`, peringatan && matiKunci && !aman(k) && k.mesin, J([peringatan, matiKunci, aman(k), k.mesin]));
  }
  for (const [nama, jauh] of [['sinyal melemah', 18], ['sinyal putus', 45]]) {
    const k = siap('penuh'); nyala(k); k.jagang = 0; k.jarak = jauh; k.maju(3000); const peringatan = k.mesin && k.bunyiX >= 3; k.maju(5000);
    const tetapHidup = k.mesin && kontak(k) && !aman(k) && !bypass(k) && (jauh >= 30 || kejadian(k) === 'engine_left');
    k.jagang = 1; k.maju(15000); const matiSaatParkir = !k.mesin && !kontak(k) && aman(k);
    k.jagang = 0; k.maju(2000); pulang(k);
    cek(`Mode Buka dan Nyalakan menjauh, standar samping NAIK, ${nama}: tetap hidup di jalan, terkunci saat standar turun, dekat nyala lagi`, peringatan && tetapHidup && matiSaatParkir && !aman(k) && k.mesin, J([peringatan, tetapHidup, matiSaatParkir, aman(k), k.mesin]));
  }
  { const k = siap('penuh'); nyala(k); k.jarak = 18; k.maju(3000); const sempat = k.mesin && k.bunyiX >= 3; pulang(k, 4000);
    cek('Mode Buka dan Nyalakan: kembali saat buzzer 4 dtk, mesin tetap hidup & kontak ON, buzzer berhenti', sempat && k.mesin && kontak(k) && !aman(k) && !k.sirine, J([sempat, k.mesin, kontak(k), aman(k), k.sirine])); }
  { const k = siap('penuh'); pergi(k); pulang(k); const hidupAwal = k.mesin && bypass(k); k.maju(5 * MENIT); k.jagang = 1; k.maju(5000); const tahanStandar = bypass(k) && k.mesin && kontak(k);
    k.jarak = 18; k.maju(9000); cek('Dinyalakan otomatis Mode Buka dan Nyalakan: lewat 5 menit standar samping turun tidak mematikan mesin, lalu menjauh tetap mati & terkunci', hidupAwal && tahanStandar && !k.mesin && !kontak(k) && aman(k), J([hidupAwal, tahanStandar, k.mesin, kontak(k), aman(k)])); }
  for (const [nama, jauh] of [['sinyal melemah', 18], ['sinyal putus', 45]]) {
    const k = siap('buka'); const lulus = lulusUji(k); nyala(k); k.jagang = 1; k.jarak = jauh; k.maju(5000); const peringatan = k.mesin && k.bunyiX >= 3; k.maju(16000); const matiKunci = !k.mesin && !kontak(k) && aman(k) && !k.baca().alarm;
    cek(`Mode Buka Mode Aman menjauh, standar samping turun, ${nama}: buzzer, mesin mati, terkunci, tanpa sirine`, lulus && peringatan && matiKunci, J([lulus, peringatan, matiKunci, aman(k), k.mesin]));
  }
  { const k = siap('buka'); const lulus = lulusUji(k); nyala(k); k.jagang = 1; k.jarak = 18; k.maju(5500); const sempat = k.mesin && k.bunyiX >= 3; pulang(k, 6000); cek('Mode Buka Mode Aman: kembali saat buzzer, mesin tetap hidup, buzzer berhenti', lulus && sempat && k.mesin && !aman(k) && !k.sirine); }
  { const k = siap('buka'); const lulus = lulusUji(k); nyala(k); k.jarak = 18; k.maju(60000); cek('Mode Buka Mode Aman menjauh, standar tengah: mesin tetap hidup, HP diberi tahu', lulus && k.mesin && kontak(k) && !aman(k) && kejadian(k) === 'engine_left', J([k.mesin, aman(k), kejadian(k)])); }
  { const k = siap('buka'); nyala(k); k.jagang = 1; k.jarak = 18; k.maju(30000); cek('Mode Buka Mode Aman, belum lulus uji: mesin tidak dimatikan jarak, HP diberi tahu', k.mesin && kontak(k) && kejadian(k) === 'engine_left', J([k.mesin, kejadian(k)])); }
  { const k = siap('penuh'); nyala(k); k.jagang = 1; k.jarak = 18; k.maju(9000); cek('Mode Buka dan Nyalakan, belum lulus uji: menjauh standar turun mati & terkunci setelah buzzer 4 dtk', !k.mesin && !kontak(k) && aman(k), J([k.mesin, kontak(k), aman(k)])); }
  { const k = siap(); k.kirim('kontak/on'); k.jarak = 18; k.maju(16000); cek('Kontak ON tanpa mesin: menjauh mematikan kontak dan mengunci', !kontak(k) && aman(k) && kejadian(k) === 'auto_off', J([kontak(k), aman(k), kejadian(k)])); }
  { const k = siap(); k.kunci = 1; k.maju(800); k.starterBtn = 1; k.maju(1000); k.starterBtn = 0; k.maju(2500); k.jarak = 18; k.maju(30000); cek('Mesin dari kunci fisik tidak disentuh oleh jarak', k.mesin && !aman(k)); }
  { const k = siap(); lulusUji(k); k.kirim('mesin/pemanasan/60', 9000); k.jagang = 1; k.jarak = 18; k.maju(30000); cek('Panaskan mesin tidak dimatikan oleh jarak', k.mesin && !aman(k)); }
  { const k = siap(); lulusUji(k); k.jarak = 18; k.maju(2000); k.kirim('keamanan/normal'); nyala(k); k.jagang = 1; k.maju(40000); cek('Dinyalakan dari jauh lewat aplikasi: tidak langsung dimatikan jarak', k.mesin && kontak(k), J([k.mesin, kontak(k)])); }

  // ---------- Berkendara: kontak tidak boleh putus ----------
  const kendarai = (atur, menit = 12, langkah = () => {}) => { const k = siap('buka'); lulusUji(k); nyala(k); k.jalan = 1; atur(k); let putus = 0; for (let t = 0; t < menit * 60; t++) { langkah(k, t); k.maju(1000); if (!kontak(k) || !k.mesin) putus++; } return { k, putus }; };
  for (const [nama, atur, langkah] of [
    ['sinyal lemah terus', (k) => { k.jarak = 18; }],
    ['sinyal naik turun', () => {}, (k, t) => { k.jarak = [1, 18, 6, 25, 14, 45, 3][Math.floor(t / 9) % 7]; }],
    ['Bluetooth lemah, hotspot kuat', (k) => { k.hotspot = true; }, (k, t) => { k.bluetooth = t % 40 < 20; }],
  ]) { const { k, putus } = kendarai(atur, 12, langkah); cek(`Mode Buka Mode Aman melaju 12 menit, ${nama}: kontak dan mesin tidak pernah putus`, putus === 0 && !aman(k), `putus ${putus} dtk`); }
  { const { k, putus } = kendarai((k) => { k.kirim('fitur/anti_begal_kunci/0'); k.hpHidup = false; }); cek('Mode Buka Mode Aman melaju 12 menit, HP mati, anti-begal OFF: mesin tidak putus', putus === 0 && !aman(k), `putus ${putus} dtk`); }
  { const k = siap(); lulusUji(k); nyala(k); const awal = bypass(k); k.maju(3 * MENIT + 5000); const lepas = !bypass(k) && k.mesin; k.jagang = 1; k.maju(3000); cek('Bypass standar lepas 3 menit setelah menyala: standar samping kembali seperti pabrik', awal && lepas && !k.mesin, J([awal, lepas, k.mesin])); }
  { // Regresi Bug #1: lewat 3 menit bypass sudah lepas; standar samping mematikan mesin, lalu menjauh wajib mematikan kontak & mengunci
    const k = siap(); lulusUji(k); nyala(k); k.maju(3 * MENIT + 5000); k.jagang = 1; k.maju(8000); const mesinMati = !k.mesin; k.jarak = 18; k.maju(16000);
    cek('Lewat 3 menit, standar turun mematikan mesin lalu menjauh: kontak OFF dan terkunci', mesinMati && !kontak(k) && aman(k), J([mesinMati, kontak(k), aman(k)])); }
  { // Regresi Bug #2: langsung menjauh tepat sesudah Buka dan Nyalakan tetap terdeteksi
    const k = siap('penuh'); lulusUji(k); pergi(k); pulang(k, 9000); const sempatHidup = k.mesin; k.jagang = 1; k.jarak = 18; k.maju(12000);
    cek('Langsung menjauh sesudah Buka dan Nyalakan: mesin mati, kontak OFF, terkunci', sempatHidup && !k.mesin && !kontak(k) && aman(k), J([sempatHidup, k.mesin, kontak(k), aman(k)])); }
  { const k = siap(); lulusUji(k); k.kirim('mesin/pemanasan/300', 9000); k.jagang = 1; k.maju(4 * MENIT); const hidup = k.mesin; k.maju(MENIT + 5000); k.maju(12000); cek('Panaskan 5 menit di standar samping: tetap hidup sampai waktunya, lalu kontak OFF', hidup && !k.mesin && !kontak(k), J([hidup, k.mesin, kontak(k)])); }
  for (const uji of [true, false]) { // Waktu pemanasan habis di jalan: mesin tidak boleh mati
    const k = siap(); if (uji) lulusUji(k); k.kirim('mesin/pemanasan/60', 9000); k.jalan = 1; let putus = 0; for (let t = 0; t < 4 * 60; t++) { k.maju(1000); if (!kontak(k) || !k.mesin) putus++; }
    cek(`Pemanasan habis saat melaju, ${uji ? 'lulus' : 'belum lulus'} uji: mesin tidak pernah putus`, putus === 0 && !k.tel().warmup, `putus ${putus} dtk`); }
  { const k = siap('buka'); k.kirim('mesin/pemanasan/60', 9000); k.jagang = 1; k.maju(53000); const buzzer = k.mesin && k.sirine !== undefined && k.bunyiX > 0; k.maju(8000); cek('Mode Buka Mode Aman, belum lulus uji, parkir di standar samping: buzzer, lalu standar samping mematikan mesin', buzzer && !k.mesin && kontak(k), J([buzzer, k.mesin, kontak(k)])); }
  { const k = siap('penuh'); k.kirim('mesin/pemanasan/60', 9000); k.jagang = 1; k.maju(60000); cek('Mode Buka dan Nyalakan, belum lulus uji, pemanasan habis di standar samping: langsung mati & kontak OFF', !k.mesin && !kontak(k), J([k.mesin, kontak(k)])); }
  { const k = siap(); lulusUji(k); k.kirim('mesin/pemanasan/60', 9000); k.maju(70000); cek('Pemanasan habis di standar tengah: mesin tetap hidup, sirine diam', k.mesin && kontak(k) && !k.sirine, J([k.mesin, kontak(k), k.sirine])); }
  { const k = siap(); lulusUji(k); nyala(k); k.maju(3 * MENIT + 5000); k.restartModul(); k.maju(3000); cek('Modul restart di jalan: kontak pulih, bypass tetap lepas', kontak(k) && k.mesin && !bypass(k), J([kontak(k), k.mesin, bypass(k)])); }
  { // Begal: HP hilang selagi motor dibawa. Sirine tidak boleh tertahan oleh pemeriksaan mesin mati
    const k = siap('buka'); lulusUji(k); nyala(k); k.hpHidup = false; k.maju(22000); cek('Mode Buka Mode Aman: motor dibawa orang, HP hilang, sirine tetap berbunyi', !!k.baca().alarm && k.mesin, J([k.baca().alarm, k.mesin])); }

  { const k = siap('buka'); pergi(k); k.jarak = 3; k.maju(5000); const buka3m = !aman(k);
    const k2 = siap('buka'); pergi(k2); k2.jarak = 6; k2.maju(5000); const tutup6m = aman(k2); k2.kirim('keamanan/normal'); k2.kirim('fitur/proximity/kalibrasi'); pergi(k2); k2.jarak = 6; k2.maju(5000);
    cek('Jarak default 3 m langsung terbuka; Kalibrasi 6 m tidak membuka sebelum, membuka sesudah', buka3m && tutup6m && !aman(k2), J([buka3m, tutup6m, aman(k2)]));
    k2.kirim('fitur/proximity/reset'); cek('Reset jarak bawaan mengembalikan ambang motor ke default 3 m (-72 -> -75 di telemetri)', k2.baca().ambang === -75, String(k2.baca().ambang)); }
};
