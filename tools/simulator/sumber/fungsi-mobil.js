// Uji setiap fungsi mobil pada firmware asli: perintah aplikasi, tombol remote, dan sensor. Hasil dibaca dari relay.
const fs = require('fs'), path = require('path');
const { Kendaraan } = new Function('module', fs.readFileSync(path.join(__dirname, '../sim.js'), 'utf8') + ';return { Kendaraan }')({});
const modul = new WebAssembly.Module(fs.readFileSync(path.join(__dirname, 'car.wasm')));
let gagal = 0, jumlah = 0;
const cek = (nama, ok, ket = '') => { jumlah++; if (!ok) gagal++; console.log(ok ? 'ok   ' : 'GAGAL', nama, ok ? '' : ket); };
const R = { IG1: 1, ACC: 2, START: 4, BUKA: 8, KUNCI: 16, SIRINE: 32, SEIN: 64, IG2: 128, IMMO: 256 };

function baru() {
  const u = new Kendaraan('mobil', modul);
  u.maju = (ms) => { u.pernah = 0; u.bunyiMs = 0; u.bunyiX = 0; u.maksBunyi = 0; u.sumber = new Set(); let r = 0, p = 0; for (let t = 0; t < ms; t += 20) { u.langkah(20); u.pernah |= u.out; if (t % 100 === 0) u.sumber.add(u.baca().src); if (u.sirine) { u.bunyiMs += 20; r += 20; if (!p) u.bunyiX++; } else r = 0; p = u.sirine; u.maksBunyi = Math.max(u.maksBunyi, r); } return u.baca(); };
  u.kirim = (c, ms = 1500) => { u.perintah(c); return u.maju(ms); };
  u.tahan = (jenis, k, ms, lepas = 1500) => { if (jenis === 'biasa') u.rf = k * 1111; else u.tekanFob(k); const a = u.maju(ms); u.rf = 0; u.fob = 0; u.langkah(20); return lepas ? u.maju(lepas) : a; };
  u.ketukRem = (ms = 300) => { u.rem = 1; u.maju(ms); u.rem = 0; return u.maju(400); };
  u.hidupkan = () => { u.kirim('mesin/start', 9000); return u.mesin; };
  return u;
}
let u, s;

// --- Cari Mobil: pola bunyi dan sein harus sama persis dengan Cari Motor ---
const motorModul = new WebAssembly.Module(fs.readFileSync(path.join(__dirname, 'motor.wasm')));
const CARI = [['aplikasi', (k) => k.perintah('pencarian/bunyi')], ['remote biasa', (k) => { k.rf = 3333; }], ['rolling code', (k) => k.tekanFob(3)]];
function polaCari(k, mulai) {
  const catat = { sirine: [], sein: [] }, dulu = { sirine: false, sein: false }, sejak = {}; k.jalanMs(2000); mulai(k);
  for (let t = 0; t < 14000; t += 10) { if (t === 200) { k.rf = 0; k.fob = 0; } k.langkah(10); for (const n of ['sirine', 'sein']) if (k[n] !== dulu[n]) { if (sejak[n] !== undefined) catat[n].push(t - sejak[n]); sejak[n] = t; dulu[n] = k[n]; } }
  return JSON.stringify(catat);
}
for (const [n, f] of CARI) { const m = polaCari(new Kendaraan('motor', motorModul), f), c = polaCari(new Kendaraan('mobil', modul), f); cek(`Cari Mobil lewat ${n} = Cari Motor (3 set x 3 bunyi)`, c === m && JSON.parse(c).sirine.length === 17, `motor ${m} mobil ${c}`); }
u = baru(); u.perintah('pencarian/sirine/on'); u.maju(12000); cek('Cari Mobil dari aplikasi lama: 3 set x 3 bunyi', u.bunyiX === 9 && u.maksBunyi <= 140, `${u.bunyiX}x`);
u = baru(); u.kirim('fitur/senyap/on'); u.kirim('pencarian/bunyi', 12000); cek('Cari Mobil tetap berbunyi saat Mode Senyap', u.bunyiX === 9, `${u.bunyiX}x`);
u = baru(); u.kirim('pencarian/bunyi', 1500); u.kirim('pencarian/bunyi', 12000); cek('Cari Mobil ditekan dua kali tidak menumpuk', u.bunyiX === 6, `${u.bunyiX}x`);
u = baru(); u.kirim('pencarian/bunyi', 1000); s = u.kirim('pintu/kunci', 12000); cek('Mengunci menghentikan Cari Mobil', s.aman && u.bunyiX === 1, `${u.bunyiX}x`);
u = baru(); u.kirim('pencarian/bunyi', 1000); u.kirim('fitur/senyap/on', 100); u.kirim('pencarian/sirine/off', 12000); cek('Perintah hentikan memutus Cari Mobil', u.bunyiMs === 0, `${u.bunyiMs} ms`);
u = baru(); u.kirim('pintu/kunci', 4000); u.kirim('pencarian/bunyi', 12000); s = u.maju(2000); cek('Cari Mobil saat terkunci: tetap terkunci, tanpa alarm', s.aman && s.terkunci && !s.alarm);
u.perintah('pencarian/bunyi'); u.maju(1500); u.pintu = 1; s = u.maju(1000); cek('Pintu dibuka paksa saat Cari Mobil: sirene langsung', s.alarm);

// --- Tombol mesin remote ---
for (const j of ['biasa', 'rolling']) {
  for (const awal of [0, 1, 2]) {
    u = baru(); for (let i = 0; i < awal; i++) u.tahan(j, 4, 300, 600);
    u.tahan(j, 4, 3000, 8000); const hidup = u.mesin;
    for (let i = 0; i < awal; i++) u.tahan(j, 4, 300, 600);
    u.tahan(j, 4, 3000, 3000); cek(`Remote ${j}: ${awal} ketukan lalu tahan = hidup, lalu mati`, hidup && !u.mesin, `hidup=${hidup} mati=${!u.mesin}`);
  }
  u = baru(); u.kirim('pintu/kunci'); u.tahan(j, 4, 3000, 8000); cek(`Remote ${j}: menghidupkan dari terkunci`, u.mesin);
  u = baru(); u.tahan(j, 4, 3000, 0); u.maju(700); u.tahan(j, 4, 3500, 8000); cek(`Remote ${j}: sinyal terputus 0,7 detik saat ditahan tidak mematikan lagi`, u.mesin);
  u = baru(); u.tahan(j, 4, 400, 8000); cek(`Remote ${j}: ketukan singkat tidak menghidupkan`, !u.mesin && !(u.out & R.IG1));
  u = baru(); u.hidupkan(); u.ketukRem(); u.remTangan = 0; u.maju(500); u.tahan(j, 4, 3000, 3000); cek(`Remote ${j}: tidak mematikan saat rem tangan lepas`, u.mesin);
  u = baru(); u.remTangan = 0; u.maju(500); u.tahan(j, 4, 3000, 0); cek(`Remote ${j}: tidak menghidupkan saat rem tangan lepas, alasannya terkirim`, !u.mesin && u.sumber.has('rf_brake'));
  u = baru(); u.pintu = 1; u.maju(500); u.tahan(j, 4, 3000, 8000); cek(`Remote ${j}: menghidupkan walau pintu masih terbuka (mobil tidak terkunci)`, u.mesin && !u.baca().alarm);
  u = baru(); u.kirim('fitur/rf_tanpa_hp/off'); u.hpHidup = false; u.maju(40000); u.tahan(j, 2, 200, 0); const tolak2 = u.baca().src; u.maju(1500); u.tahan(j, 4, 3000, 0); cek(`Remote ${j}: ditolak saat Wajib dengan HP dan HP tidak ada, alasannya terkirim`, !u.mesin && tolak2 === 'rf_blocked' && u.sumber.has('rf_blocked'), tolak2);
  u = baru(); u.kirim('fitur/remote_rf/off'); u.tahan(j, 4, 3000, 6000); cek(`Remote ${j}: diabaikan saat Remote Fisik OFF`, !u.mesin);
  u = baru(); u.tahan(j, 1, 200); s = u.baca(); cek(`Remote ${j}: tombol 1 mengunci`, s.aman && s.terkunci && u.pintuKunci); u.tahan(j, 2, 200); s = u.baca(); cek(`Remote ${j}: tombol 2 membuka`, !s.aman && !s.terkunci && !u.pintuKunci);
}

// --- Kunci & buka dari aplikasi = remote ---
u = baru(); u.kirim('ac/on'); s = u.kirim('pintu/kunci'); cek('Aplikasi Kunci = Mode Aman, pintu terkunci, ACC mati', s.aman && s.terkunci && u.pintuKunci && !(u.out & R.ACC));
s = u.kirim('pintu/buka'); u.pintu = 1; s = u.maju(5000); cek('Aplikasi Buka lalu buka pintu: tanpa alarm', !s.aman && !s.alarm && !u.pintuKunci);
u = baru(); u.hidupkan(); u.kirim('pintu/buka'); s = u.kirim('pintu/kunci'); cek('Kunci saat mesin hidup: pintu terkunci, mesin tetap hidup', u.mesin && s.terkunci && !s.aman);

// --- Sensor getar ---
const goyang = (ms) => { u.getar = 1; const r = u.maju(ms); u.getar = 0; return r; };
for (const lv of [1, 2, 3]) {
  u = baru(); u.kirim(`fitur/getar/level/${lv}`); u.kirim('pintu/kunci', 4000); s = goyang(800); const x = u.maju(3500); const peringatan = !s.alarm && !x.alarm; s = goyang(1600);
  cek(`Sensor Getar level ${lv}: benturan 1 peringatan, benturan 2 sirene`, peringatan && s.alarm && s.alasan === 'vibration', JSON.stringify([peringatan, s.alarm]));
  u.maju(36000); cek(`Sensor Getar level ${lv}: sirene berhenti sendiri`, !u.baca().alarm && !u.sirine);
}
u = baru(); u.kirim('pintu/kunci', 4000); s = goyang(5000); cek('Digoyang terus: sirene penuh dalam 5 detik', s.alarm);
u.kirim('pencarian/sirine/off'); s = u.baca(); cek('Hentikan alarm dari aplikasi, tetap terkunci', !s.alarm && !u.sirine && s.aman);
u = baru(); s = u.kirim('fitur/getar/off'); cek('Sakelar Sensor Getar OFF diterima', !s.getar); u.kirim('pintu/kunci', 4000); s = goyang(6000); cek('Sensor Getar OFF: tidak ada sirene', !s.alarm && u.bunyiMs === 0);
u.maju(5000); u.cabutAki(); u.maju(500); u.pasangAki(); s = u.maju(3000); cek('Sensor Getar OFF tersimpan walau aki dicabut', !s.getar && s.aman); s = u.kirim('fitur/getar/on'); u.maju(2000); s = goyang(6000); cek('Sensor Getar ON lagi: sirene bekerja', s.alarm);
u = baru(); s = goyang(6000); cek('Goyangan saat terbuka diabaikan', !s.alarm && u.bunyiMs === 0);
u = baru(); u.hidupkan(); s = goyang(6000); cek('Goyangan saat mesin hidup diabaikan', !s.alarm && u.mesin);
u = baru(); u.kirim('fitur/bengkel/on'); s = goyang(6000); cek('Mode Bengkel: goyangan diabaikan', s.bengkel && !s.alarm);

// --- Pintu, rem, jumper ---
u = baru(); u.kirim('pintu/kunci', 3000); u.pintu = 1; s = u.maju(1000); cek('Pintu dibuka paksa: sirene langsung', s.alarm && s.alasan === 'door');
u = baru(); s = u.kirim('fitur/alarm_rem/on'); cek('Alarm Rem ON', s.remOn); u.kirim('pintu/buka'); u.kirim('kontak/on'); u.kirim('kontak/off'); cek('Alarm Rem tidak mati sendiri', u.baca().remOn);
u.rem = 1; u.maju(3000); cek('Alarm Rem: diam saat mobil terbuka', !u.baca().remBunyi); u.rem = 0; u.kirim('pintu/kunci', 3000); u.rem = 1; s = u.maju(3000); cek('Alarm Rem: berbunyi saat terkunci', s.remBunyi && u.bunyiX > 3 && s.alasan === 'brake');
u.rem = 0; s = u.maju(12000); cek('Alarm Rem: berhenti sendiri dan siaga lagi', !s.remBunyi && !u.sirine && s.remOn); u.rem = 1; s = u.maju(3000); s = u.kirim('pencarian/sirine/off'); cek('Alarm Rem: bisa dihentikan, sakelar tetap ON', !s.remBunyi && !u.sirine && s.remOn);
u = baru(); u.kirim('fitur/alarm_rem/on'); u.kirim('pintu/kunci', 3000); u.jarak = 45; u.maju(3000); u.rem = 1; u.maju(300); u.tombol = 1; s = u.maju(3400); cek('Alarm Rem tidak mengganggu PIN Darurat', !s.remBunyi && s.pinEntry); u.tombol = 0; u.rem = 0; u.maju(600);
for (const d of [2, 3, 1, 4]) { for (let i = 0; i < d; i++) { u.tombol = 1; u.maju(140); u.tombol = 0; u.maju(180); } u.maju(1700); } s = u.baca(); cek('PIN Darurat membuka mobil', !s.aman);
u = baru(); u.kirim('pintu/kunci', 3000); u.jumper = 1; s = u.maju(1500); cek('Jumper kontak: sirene, mesin tetap terputus', s.alarm && s.tamper && !(u.out & R.IMMO));

// --- Kontak, ACC, starter, pemanasan ---
u = baru(); u.kirim('ac/on'); cek('ACC ON', !!(u.out & R.ACC)); u.kirim('ac/off'); cek('ACC OFF', !(u.out & R.ACC));
u.kirim('kontak/on'); cek('Kontak ON', (u.out & (R.IG1 | R.ACC | R.IG2 | R.IMMO)) === (R.IG1 | R.ACC | R.IG2 | R.IMMO)); u.perintah('starter/tekan'); u.maju(1200); cek('Tahan STARTER: mesin hidup', u.mesin); u.kirim('starter/lepas', 4000); cek('Starter lepas, AC kembali', !(u.out & R.START) && !!(u.out & R.IG2));
u.kirim('kontak/off'); cek('Kontak OFF mematikan mesin', !u.mesin && !(u.out & (R.IG1 | R.IMMO)));
u = baru(); u.kirim('pintu/kunci'); u.kirim('kontak/on'); cek('Kontak ON dari keadaan terkunci', !!(u.out & R.IG1) && !u.baca().aman);
for (const c of ['mesin/start', 'mesin/pemanasan/60']) { u = baru(); u.kirim('pintu/kunci'); u.kirim(c, 9000); cek(`${c} dari keadaan terkunci`, u.mesin && u.baca().terkunci); }
u = baru(); u.kirim('mesin/pemanasan/60', 9000); cek('Pemanasan 1 menit menyala', u.mesin && u.baca().panas > 0); u.maju(62000); cek('Pemanasan mati sendiri', !u.mesin);
u = baru(); u.kirim('mesin/pemanasan/60', 9000); u.kirim('mesin/pemanasan/batal'); u.maju(70000); cek('Batal pemanasan: mesin tetap hidup', u.mesin);
u = baru(); u.kirim('fitur/remote_start/off'); u.kirim('mesin/start', 6000); cek('Start Jarak Jauh OFF menolak aplikasi', !u.mesin && /Setelan/.test(u.baca().tolak));
u = baru(); u.rem = 1; u.maju(300); u.tombol = 1; u.maju(200); u.tombol = 0; u.maju(7000); cek('Tombol start di mobil + rem: mesin hidup', u.mesin); u.tombol = 1; u.maju(200); u.tombol = 0; u.maju(2000); cek('Tombol start di mobil: mesin mati saat parkir', !u.mesin);

// --- Tombol Mesin (aplikasi & tombol 4) = nyala/mati biasa, bukan Panaskan ---
const MENIT = 60000;
for (const [n, f] of [['aplikasi', () => u.kirim('mesin/start', 9000)], ['remote biasa', () => u.tahan('biasa', 4, 3000, 8000)], ['rolling code', () => u.tahan('rolling', 4, 3000, 8000)]]) {
  u = baru(); f(); s = u.baca(); cek(`Mesin lewat ${n}: hidup tanpa hitung mundur, pintu tidak ikut terkunci`, u.mesin && !s.panas && !s.remote && !s.terkunci); u.maju(25 * MENIT); cek(`Mesin lewat ${n}: masih hidup setelah 25 menit`, u.mesin);
  if (n === 'aplikasi') u.kirim('mesin/stop', 2000); else u.tahan(n === 'rolling code' ? 'rolling' : 'biasa', 4, 3000, 2000); cek(`Mesin lewat ${n}: mati saat diminta`, !u.mesin && !u.baca().aman);
  u = baru(); u.kirim('pintu/kunci', 3000); f(); s = u.baca(); const jalan = u.mesin && s.terkunci && !s.aman; if (n === 'aplikasi') u.kirim('mesin/stop', 2000); else u.tahan(n === 'rolling code' ? 'rolling' : 'biasa', 4, 3000, 2000); s = u.baca(); cek(`Mesin lewat ${n} dari terkunci, lalu dimatikan: terkunci lagi`, jalan && !u.mesin && s.aman && s.terkunci && u.pintuKunci, JSON.stringify([jalan, s.aman, s.terkunci]));
}
u = baru(); u.kirim('pintu/kunci', 3000); u.kirim('mesin/pemanasan/60', 9000); u.maju(62000); s = u.baca(); cek('Panaskan dari terkunci: mati sendiri dan terkunci lagi', !u.mesin && s.aman && s.terkunci);
u = baru(); u.kirim('mesin/start', 9000); s = u.kirim('mesin/pemanasan/60', 2000); cek('Panaskan dipasang saat mesin sudah hidup', u.mesin && s.panas > 0); u.kirim('mesin/pemanasan/batal'); u.maju(3 * MENIT); cek('Batas waktu dibatalkan: mesin tetap hidup', u.mesin && !u.baca().panas);
u = baru(); u.pintu = 1; u.maju(500); u.kirim('mesin/pemanasan/60', 5000); cek('Panaskan ditolak saat pintu terbuka', !u.mesin && /[Pp]intu/.test(u.baca().tolak));

// --- Hanya membawa remote: HP mati atau tertinggal ---
const tanpaHp = (atur) => { u = baru(); if (atur) u.kirim(atur); u.hpHidup = false; u.maju(40000); };
const masuk = () => { u.pintu = 1; u.maju(2500); u.pintu = 0; u.maju(1500); };
for (const j of ['biasa', 'rolling']) for (const [m, atur] of [['bawaan', null], ['tanpa PIN', 'fitur/pin_darurat/off'], ['Tanpa HP 6 jam', 'fitur/rf_tanpa_hp/on/6']]) {
  const L = `Tanpa HP, remote ${j}, ${m}:`;
  tanpaHp(atur); u.tahan(j, 1, 300); s = u.baca(); const kunci = s.aman && s.terkunci; u.tahan(j, 2, 300); s = u.baca(); cek(`${L} tombol 1 mengunci, tombol 2 membuka`, kunci && !s.aman && !s.terkunci);
  masuk(); u.tahan(j, 4, 3000, 8000); u.rem = 1; s = u.maju(1500); cek(`${L} tombol 4 menghidupkan, rem diinjak, mesin tetap hidup`, u.mesin && !s.aman && !s.alarm, s.alasan);
  u.remTangan = 0; u.maju(500); u.rem = 0; u.jalan = 1; s = u.maju(20 * MENIT); cek(`${L} dikemudikan 20 menit`, u.mesin && !s.alarm && !s.begal); u.jalan = 0; u.rem = 1; u.maju(800); u.remTangan = 1; u.maju(800); u.rem = 0; u.tahan(j, 4, 3000, 2500); cek(`${L} tombol 4 mematikan saat parkir`, !u.mesin && !(u.out & R.IG1));
  tanpaHp(atur); u.tahan(j, 1, 300, 3000); u.tahan(j, 4, 3000, 8000); u.maju(12 * MENIT); const lama = u.mesin; u.tahan(j, 2, 300); masuk(); u.maju(8 * MENIT); u.rem = 1; s = u.maju(1500); cek(`${L} dihidupkan dari jauh saat terkunci, dibuka, lalu dikemudikan`, lama && u.mesin && !s.aman && !s.alarm, s.alasan);
}
tanpaHp(); u.tahan('biasa', 2, 300); masuk(); u.rem = 1; u.maju(300); u.tombol = 1; u.maju(200); u.tombol = 0; u.maju(7000); u.rem = 0; cek('Tanpa HP: tombol 2 lalu tombol start di mobil', u.mesin);
tanpaHp(); u.tahan('biasa', 4, 3000, 8000); u.remTangan = 0; u.maju(1000); u.jalan = 1; u.maju(30000); u.rem = 1; s = u.maju(2000); cek('Mobil manual: berangkat tanpa injak rem, lalu mengerem di jalan, mesin tetap hidup', u.mesin && !s.alarm, s.alasan);
tanpaHp('fitur/rf_tanpa_hp/off'); u.tahan('rolling', 1, 300, 3000); u.rem = 1; u.maju(200); u.tombol = 1; u.maju(3400); u.tombol = 0; u.rem = 0; u.maju(900); for (const d of [2, 3, 1, 4]) { for (let i = 0; i < d; i++) { u.tombol = 1; u.maju(140); u.tombol = 0; u.maju(180); } u.maju(1700); } u.tahan('rolling', 4, 3000, 8000); u.rem = 1; s = u.maju(1500); cek('Wajib dengan HP, HP mati: setelah PIN, tombol 4 bisa dipakai jalan', u.mesin && !s.alarm, s.alasan);
// Parkir tanpa HP: remote bisa tertinggal di kabin atau pengemudi masih duduk
const berhenti = () => { tanpaHp(); u.tahan('biasa', 2, 300); masuk(); u.tahan('biasa', 4, 3000, 8000); u.rem = 1; u.maju(800); u.rem = 0; u.jalan = 1; u.maju(60000); u.jalan = 0; u.tahan('biasa', 4, 3000, 2500); };
berhenti(); s = u.maju(5 * MENIT); cek('Tanpa HP, pengemudi masih duduk 5 menit: alarm tidak disiagakan', !s.aman && !u.mesin); s = u.maju(6 * MENIT); cek('Tanpa HP, 11 menit tidak ada yang keluar: disiagakan juga', !!s.aman);
berhenti(); masuk(); s = u.maju(125000); cek('Tanpa HP, pengemudi keluar: alarm & pemutus mesin aktif, pintu tidak dikunci (remote bisa tertinggal)', s.aman && !s.terkunci && !u.pintuKunci); u.maju(3000); u.pintu = 1; s = u.maju(1000); cek('lalu pintu dibuka tanpa remote: sirene', !!s.alarm); u.tahan('biasa', 2, 300); s = u.baca(); cek('tombol 2 menghentikan sirene dan membuka', !s.alarm && !s.aman && !u.sirine);
berhenti(); masuk(); u.tahan('biasa', 1, 300); s = u.maju(2000); cek('Tanpa HP: tombol 1 mengunci pintu', s.aman && u.pintuKunci);

// --- Mobil yang dihidupkan dari jauh tetap terlindungi ---
u = baru(); u.kirim('pintu/kunci', 3000); u.tahan('rolling', 4, 3000, 8000); u.hpHidup = false; u.maju(40000); u.pintu = 1; s = u.maju(1500); cek('Dihidupkan tombol 4, pintu dibobol: mesin mati dan sirene', !u.mesin && !!s.alarm && s.alasan === 'anti_hijack');
for (const [n, c] of [['Mesin', 'mesin/start'], ['Panaskan', 'mesin/pemanasan/300']]) for (const [cara, f] of [['menginjak rem', () => { u.rem = 1; }], ['melepas rem tangan', () => { u.remTangan = 0; }]]) { u = baru(); u.kirim('pintu/kunci', 3000); u.kirim(c, 9000); u.jarak = 45; u.maju(40000); const h = u.mesin; f(); s = u.maju(1500); cek(`${n} dari aplikasi, HP jauh, orang lain ${cara}: mesin mati dan terkunci`, h && !u.mesin && !!s.aman && s.alasan === 'anti_hijack'); }
u = baru(); u.kirim('mesin/pemanasan/300', 9000); u.jarak = 45; u.maju(40000); u.tahan('biasa', 2, 300); masuk(); u.rem = 1; s = u.maju(1500); cek('Panaskan dari aplikasi, lalu dibuka dan dikemudikan dengan remote saja', u.mesin && !s.panas && !s.alarm); u.rem = 0; u.remTangan = 0; u.jalan = 1; u.maju(6 * MENIT); cek('lalu tidak mati di jalan saat waktu Panaskan habis', u.mesin);
u = baru(); u.kirim('mesin/pemanasan/300', 9000); u.remTangan = 0; s = u.maju(1000); cek('Panaskan, pemilik langsung berangkat tanpa injak rem: hitung mundur batal', u.mesin && !s.panas); u.remTangan = 1; u.maju(6 * MENIT); cek('lalu mesin tetap hidup', u.mesin);
u = baru(); u.kirim('fitur/proximity/on'); masuk(); u.jarak = 45; u.maju(20000); const jauh = u.baca().terkunci; u.jarak = 5; u.tahan('rolling', 4, 3000, 8000); u.jarak = 1; s = u.maju(8000); cek('Keyless: mobil dihidupkan dari jauh, pintu tetap terbuka saat pemilik mendekat', jauh && u.mesin && !s.terkunci); u.jarak = 45; s = u.maju(20000); cek('Keyless: menjauh selagi mesin hidup tidak mengunci atau mematikan', u.mesin && !s.aman);
u = baru(); u.kirim('pintu/kunci', 3000); u.tahan('rolling', 4, 3000, 8000); u.restartModul(); s = u.maju(5000); cek('Modul restart sebelum dikemudikan: mesin mati, pintu tetap terkunci', !u.mesin && u.pintuKunci);

// --- Akses remote: Selalu, sementara, Wajib dengan HP ---
u = baru(); s = u.baca(); cek('PIN Darurat baru dibuat: remote tetap bisa tanpa HP', s.pin === 1 && s.rfnp === 1 && s.rfMin === 65535); u.lompat(80); u.cabutAki(); u.maju(500); u.pasangAki(); s = u.maju(3000); cek('Tanpa HP selalu: tidak hangus setelah 80 jam dan aki dicabut', s.rfnp === 1 && s.rfMin === 65535);
u = baru(); u.kirim('fitur/rf_tanpa_hp/on/6'); u.lompat(7); s = u.maju(1000); cek('Tanpa HP 6 jam: kembali Wajib dengan HP', !s.rfnp && !s.rfMin); s = u.kirim('fitur/rf_tanpa_hp/selalu'); cek('Pilih Tanpa HP selalu', s.rfnp === 1 && s.rfMin === 65535); s = u.kirim('fitur/rf_tanpa_hp/off'); cek('Pilih Wajib dengan HP', !s.rfnp); s = u.kirim('fitur/pin_darurat/set/1234'); cek('Mengubah PIN tidak mengubah pilihan Wajib dengan HP', !s.rfnp);

// --- Lampu, senyap, kunci otomatis ---
u = baru(); u.kirim('lampu/hazard', 3000); cek('Hazard berkedip', !!(u.pernah & R.SEIN) && u.baca().hazard); u.kirim('lampu/hazard', 1000); u.maju(2000); cek('Hazard mati', !(u.pernah & R.SEIN));
u = baru(); u.kirim('fitur/senyap/on'); u.kirim('pintu/kunci', 2000); cek('Senyap: mengunci tanpa bunyi', u.bunyiMs === 0); u.pintu = 1; s = u.maju(1500); cek('Senyap: alarm maling tetap berbunyi', s.alarm && u.bunyiMs > 0);
u = baru(); u.rem = 1; u.maju(300); u.tombol = 1; u.maju(200); u.tombol = 0; u.maju(7000); u.rem = 0; u.maju(400); u.ketukRem(); u.ketukRem(); cek('Kunci Otomatis: injak rem 2x saat mesin hidup mengunci pintu', u.baca().terkunci && u.mesin);
u = baru(); u.kirim('fitur/kunci_otomatis/off'); u.rem = 1; u.maju(300); u.tombol = 1; u.maju(200); u.tombol = 0; u.maju(7000); u.rem = 0; u.maju(400); u.ketukRem(); u.ketukRem(); u.ketukRem(); cek('Kunci Otomatis OFF: pintu tidak terkunci', !u.baca().terkunci);

// --- Mendekat, menjauh, ditinggal ---
u = baru(); u.kirim('fitur/proximity/on'); u.pintu = 1; u.maju(500); u.pintu = 0; u.jarak = 45; s = u.maju(20000); cek('Keyless: menjauh = terkunci', s.aman && s.terkunci); u.jarak = 1; s = u.maju(8000); cek('Keyless: mendekat = terbuka', !s.aman && !s.terkunci);
u = baru(); u.kirim('fitur/proximity/on'); u.kirim('pintu/kunci'); u.jarak = 45; u.maju(20000); u.jarak = 1; s = u.maju(8000); cek('Keyless: dikunci sendiri tidak terbuka otomatis', !!s.aman);
u = baru(); u.pintu = 1; u.maju(500); u.pintu = 0; u.jarak = 45; s = u.maju(125000); cek('Ditinggal tanpa dikunci: terkunci sendiri', s.aman && s.terkunci);
u = baru(); u.kirim('pintu/kunci'); u.kirim('pintu/buka'); s = u.maju(47000); cek('Dibuka tapi tidak dimasuki: terkunci lagi 45 detik', s.aman && s.terkunci);

// --- Mendaftarkan remote lewat Bluetooth ---
const tel = () => JSON.parse(u.teks(u.x.telemetri()) || '{}');
u = baru(); u.kirim('rfclear', 2000); let t = tel(); cek('Hapus kode remote', t.rfMask === 0, String(t.rfMask));
for (const [slot, bit] of [[1, 1], [2, 3], [3, 7], [4, 15]]) { u.kirim(`rflearn/${slot}`, 1000); const mulai = tel().rfLearn, seq = tel().rfSaveSeq; u.rf = 7000 + slot; u.maju(400); u.rf = 0; u.maju(1500); t = tel(); cek(`Rekam tombol ${slot} lewat Bluetooth`, mulai === slot && t.rfLearn === 0 && t.rfMask === bit && t.rfSaveSeq === seq + 1, JSON.stringify([mulai, t.rfLearn, t.rfMask, t.rfSaveSeq])); }
u.rf = 7003; u.maju(200); u.rf = 0; u.maju(2000); cek('Tombol hasil rekaman bekerja (Cari)', u.bunyiMs > 0 || !!(u.pernah & R.SEIN));
u.kirim('rflearn/1', 1000); u.kirim('rfcancel', 1000); cek('Batal rekam', tel().rfLearn === 0); u.kirim('rflearn/1', 17000); cek('Rekam berhenti sendiri 15 detik', tel().rfLearn === 0);
u.kirim('pintu/kunci'); u.kirim('rflearn/1', 800); cek('Rekam ditolak saat terkunci', tel().rfLearn === 0); u.kirim('rfclear', 1500); cek('Hapus kode ditolak saat terkunci', tel().rfMask === 15);
u = baru(); u.kirim('mesin/pemanasan/120', 9000); t = tel(); cek('Sisa pemanasan terkirim ke aplikasi', t.remote_start === true && t.warmupRemSec > 90 && t.warmupRemSec <= 120, String(t.warmupRemSec)); u.kirim('mesin/pemanasan/batal'); cek('Batal pemanasan: sisa waktu 0', tel().warmupRemSec === 0);

// --- Sakelar tersimpan ---
u = baru(); for (const c of ['fitur/anti_begal/off', 'fitur/alarm_rem/on', 'fitur/senyap/on', 'fitur/remote_rf/off', 'fitur/remote_start/off', 'fitur/proximity/on']) u.kirim(c, 400); u.maju(6000); u.cabutAki(); u.maju(500); u.pasangAki(); s = u.maju(3000);
cek('Semua sakelar tersimpan walau aki dicabut', !s.ab && s.remOn && s.senyap && !s.rfOn && !s.rs && s.dekat, JSON.stringify(s));

console.log(`fungsi mobil: ${jumlah} uji, ${gagal} gagal`); process.exit(gagal ? 1 : 0);
