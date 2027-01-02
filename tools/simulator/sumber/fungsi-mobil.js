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
  u = baru(); f(); s = u.baca(); cek(`Mesin lewat ${n}: hidup tanpa hitung mundur, pintu tidak ikut terkunci`, u.mesin && !s.panas && !s.remote && !s.terkunci); u.maju(12 * MENIT); cek(`Mesin lewat ${n}: masih hidup setelah 12 menit`, u.mesin);
  if (n === 'aplikasi') u.kirim('mesin/stop', 2000); else u.tahan(n === 'rolling code' ? 'rolling' : 'biasa', 4, 3000, 2000); cek(`Mesin lewat ${n}: mati saat diminta`, !u.mesin && !u.baca().aman);
  u = baru(); u.kirim('pintu/kunci', 3000); f(); s = u.baca(); const jalan = u.mesin && s.terkunci && !s.aman; if (n === 'aplikasi') u.kirim('mesin/stop', 2000); else u.tahan(n === 'rolling code' ? 'rolling' : 'biasa', 4, 3000, 2000); s = u.baca(); cek(`Mesin lewat ${n} dari terkunci, lalu dimatikan: terkunci lagi`, jalan && !u.mesin && s.aman && s.terkunci && u.pintuKunci, JSON.stringify([jalan, s.aman, s.terkunci]));
}
u = baru(); u.kirim('pintu/kunci', 3000); u.kirim('mesin/pemanasan/60', 9000); u.maju(62000); s = u.baca(); cek('Panaskan dari terkunci: mati sendiri dan terkunci lagi', !u.mesin && s.aman && s.terkunci);
u = baru(); u.kirim('mesin/start', 9000); s = u.kirim('mesin/pemanasan/60', 2000); cek('Panaskan dipasang saat mesin sudah hidup', u.mesin && s.panas > 0); u.kirim('mesin/pemanasan/batal'); u.maju(3 * MENIT); cek('Batas waktu dibatalkan: mesin tetap hidup', u.mesin && !u.baca().panas);
u = baru(); u.pintu = 1; u.maju(500); u.kirim('mesin/pemanasan/60', 5000); cek('Panaskan ditolak saat pintu terbuka', !u.mesin && /[Pp]intu/.test(u.baca().tolak));

// --- Hanya membawa remote: HP mati atau tertinggal ---
const tanpaHp = (atur) => { u = baru(); if (atur) u.kirim(atur); u.hpHidup = false; u.maju(40000); };
const masuk = () => { u.pintu = 1; u.maju(2500); u.pintu = 0; u.maju(1500); };
for (const j of ['biasa', 'rolling']) for (const [m, atur] of [['bawaan', null], ['tanpa PIN', 'fitur/pin_darurat/off'], ['Tanpa ponsel', 'fitur/rf_tanpa_hp/on']]) {
  const L = `Tanpa HP, remote ${j}, ${m}:`;
  tanpaHp(atur); u.tahan(j, 1, 300); s = u.baca(); const kunci = s.aman && s.terkunci; u.tahan(j, 2, 300); s = u.baca(); cek(`${L} tombol 1 mengunci, tombol 2 membuka`, kunci && !s.aman && !s.terkunci);
  masuk(); u.tahan(j, 4, 3000, 8000); u.rem = 1; s = u.maju(1500); cek(`${L} tombol 4 menghidupkan, rem diinjak, mesin tetap hidup`, u.mesin && !s.aman && !s.alarm, s.alasan);
  u.remTangan = 0; u.maju(500); u.rem = 0; u.jalan = 1; s = u.maju(20 * MENIT); cek(`${L} dikemudikan 20 menit`, u.mesin && !s.alarm && !s.begal); u.jalan = 0; u.rem = 1; u.maju(800); u.remTangan = 1; u.maju(800); u.rem = 0; u.tahan(j, 4, 3000, 2500); cek(`${L} tombol 4 mematikan saat parkir`, !u.mesin && !(u.out & R.IG1));
  tanpaHp(atur); u.tahan(j, 1, 300, 3000); u.tahan(j, 4, 3000, 8000); u.maju(8 * MENIT); const lama = u.mesin; u.tahan(j, 2, 300); masuk(); u.maju(4 * MENIT); u.rem = 1; s = u.maju(1500); cek(`${L} dihidupkan dari jauh saat terkunci, dibuka, lalu dikemudikan`, lama && u.mesin && !s.aman && !s.alarm, s.alasan);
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

// --- Akses remote: Wajib ponsel atau Tanpa ponsel (tanpa opsi waktu) ---
u = baru(); s = u.baca(); cek('PIN Darurat baru dibuat: remote tetap bisa tanpa HP', s.pin === 1 && s.rfnp === 1 && s.rfMin === 65535); u.lompat(80); u.cabutAki(); u.maju(500); u.pasangAki(); s = u.maju(3000); cek('Tanpa ponsel: tidak hangus setelah 80 jam dan aki dicabut', s.rfnp === 1 && s.rfMin === 65535);
u = baru(); s = u.kirim('fitur/rf_tanpa_hp/off'); cek('Pilih Wajib ponsel', !s.rfnp && s.rfMin === 0); s = u.kirim('fitur/rf_tanpa_hp/on/6'); cek('Perintah waktu fitur/rf_tanpa_hp/on/6 ditolak', !s.rfnp && s.rfMin === 0); s = u.kirim('fitur/rf_tanpa_hp/on'); cek('Pilih Tanpa ponsel (on)', s.rfnp === 1 && s.rfMin === 65535); s = u.kirim('fitur/rf_tanpa_hp/off'); cek('Kembali ke Wajib ponsel', !s.rfnp); s = u.kirim('fitur/rf_tanpa_hp/selalu'); cek('Pilih Tanpa ponsel (selalu)', s.rfnp === 1 && s.rfMin === 65535); s = u.kirim('fitur/rf_tanpa_hp/off'); s = u.kirim('fitur/pin_darurat/set/1234'); cek('Mengubah PIN tidak mengubah pilihan Wajib ponsel', !s.rfnp);

// --- Lampu, senyap, kunci otomatis ---
u = baru(); u.kirim('lampu/hazard', 3000); cek('Hazard berkedip', !!(u.pernah & R.SEIN) && u.baca().hazard); u.kirim('lampu/hazard', 1000); u.maju(2000); cek('Hazard mati', !(u.pernah & R.SEIN));
u = baru(); u.kirim('fitur/senyap/on'); u.kirim('pintu/kunci', 2000); cek('Senyap: mengunci tanpa bunyi', u.bunyiMs === 0); u.pintu = 1; s = u.maju(1500); cek('Senyap: alarm maling tetap berbunyi', s.alarm && u.bunyiMs > 0);
u = baru(); u.rem = 1; u.maju(300); u.tombol = 1; u.maju(200); u.tombol = 0; u.maju(7000); u.rem = 0; u.maju(400); u.ketukRem(); u.ketukRem(); cek('Kunci Otomatis: injak rem 2x saat mesin hidup mengunci pintu', u.baca().terkunci && u.mesin);
u = baru(); u.kirim('fitur/kunci_otomatis/off'); u.rem = 1; u.maju(300); u.tombol = 1; u.maju(200); u.tombol = 0; u.maju(7000); u.rem = 0; u.maju(400); u.ketukRem(); u.ketukRem(); u.ketukRem(); cek('Kunci Otomatis OFF: pintu tidak terkunci', !u.baca().terkunci);

// --- Mendekat, menjauh, ditinggal ---
u = baru(); u.kirim('fitur/proximity/on'); u.pintu = 1; u.maju(500); u.pintu = 0; u.jarak = 45; s = u.maju(20000); cek('Keyless: menjauh = terkunci', s.aman && s.terkunci); u.jarak = 1; s = u.maju(8000); cek('Keyless: mendekat = terbuka', !s.aman && !s.terkunci);
u = baru(); u.kirim('fitur/proximity/on'); u.kirim('pintu/kunci'); u.jarak = 1; s = u.maju(5000); const tetapDekat = !!s.aman && !!s.terkunci; u.jarak = 45; u.maju(20000); u.jarak = 1; s = u.maju(8000); cek('Keyless: dikunci manual tetap terkunci di dekat, lalu terbuka saat pergi & mendekat kembali', tetapDekat && !s.aman && !s.terkunci && !u.mesin, JSON.stringify([tetapDekat, s.aman, s.terkunci, u.mesin]));
{ // Keyless: buka-tutup berulang, pintu tidak dibuka, pintu masih terbuka, dan jalur hotspot
  const siap = () => { const k = baru(); k.kirim('fitur/proximity/on'); k.pintu = 1; k.maju(500); k.pintu = 0; k.maju(500); return k; };
  { const k = siap(); k.jarak = 45; k.maju(20000); k.jarak = 1; k.maju(8000); const buka = !k.baca().terkunci; k.maju(46000); const kunci = !!k.baca().terkunci; k.maju(3 * 60000); const diam = !!k.baca().terkunci; k.jarak = 45; k.maju(40000); k.jarak = 1; k.maju(8000);
    cek('Keyless: terbuka tetapi pintu tidak dibuka 45 detik = terkunci lagi, terbuka setelah benar-benar pergi', buka && kunci && diam && !k.baca().terkunci, JSON.stringify([buka, kunci, diam, k.baca().terkunci])); }
  { const k = siap(); let buka = 0, dulu = 0; for (let t = 0; t < 30 * 60; t++) { k.jarak = t % 60 < 30 ? 6 : 1; k.maju(1000); const s2 = k.baca().terkunci; if (dulu && !s2) buka++; dulu = s2; } cek('Keyless: sinyal naik turun 30 menit tidak buka-tutup berulang', buka <= 6, `terbuka ${buka}x`); }
  { const k = siap(); k.pintu = 1; k.maju(1000); k.jarak = 12; const a = k.maju(12000); const ingat = !a.terkunci && k.sumber.has('door_open'); k.pintu = 0; const b = k.maju(4000); cek('Keyless: ditinggal dengan pintu terbuka = diingatkan, terkunci setelah pintu ditutup', ingat && !!b.terkunci, JSON.stringify([ingat, b.terkunci, [...k.sumber]])); }
  { const k = siap(); k.hotspot = true; k.maju(2000); k.bluetooth = false; k.maju(8000); const tetap = !k.baca().terkunci; k.jarak = 45; k.maju(20000); const kunci = !!k.baca().terkunci; k.jarak = 1; k.maju(8000); cek('Keyless lewat hotspot saja: tetap terbuka di dekat, terkunci saat pergi, terbuka saat kembali', tetap && kunci && !k.baca().terkunci, JSON.stringify([tetap, kunci, k.baca().terkunci])); }
}
u = baru(); u.pintu = 1; u.maju(500); u.pintu = 0; u.jarak = 45; s = u.maju(125000); cek('Ditinggal tanpa dikunci: terkunci sendiri', s.aman && s.terkunci);
u = baru(); u.kirim('pintu/kunci'); u.kirim('pintu/buka'); s = u.maju(47000); cek('Dibuka tapi tidak dimasuki: terkunci lagi 45 detik', s.aman && s.terkunci);

// --- Mendaftarkan remote lewat Bluetooth ---
const tel = () => JSON.parse(u.teks(u.x.telemetri()) || '{}');
u = baru(); u.kirim('rfclear', 2000); let t = tel(); cek('Hapus kode remote', t.rfMask === 0, String(t.rfMask));
for (const [slot, bit] of [[1, 1], [2, 3], [3, 7], [4, 15]]) { u.kirim(`rflearn/${slot}`, 1000); const mulai = tel().rfLearn, seq = tel().rfSaveSeq; for (let i = 0; i < 2; i++) { u.rf = 7000 + slot; u.maju(400); u.rf = 0; u.maju(1500); } t = tel(); cek(`Rekam tombol ${slot} lewat Bluetooth`, mulai === slot && t.rfLearn === 0 && t.rfMask === bit && t.rfSaveSeq === seq + 1, JSON.stringify([mulai, t.rfLearn, t.rfMask, t.rfSaveSeq])); }
u.rf = 7003; u.maju(200); u.rf = 0; u.maju(2000); cek('Tombol hasil rekaman bekerja (Cari)', u.bunyiMs > 0 || !!(u.pernah & R.SEIN));
u.kirim('rflearn/1', 1000); u.kirim('rfcancel', 1000); cek('Batal rekam', tel().rfLearn === 0); u.kirim('rflearn/1', 17000); cek('Rekam berhenti sendiri 15 detik', tel().rfLearn === 0);
u.kirim('pintu/kunci'); u.kirim('rflearn/1', 800); cek('Rekam ditolak saat terkunci', tel().rfLearn === 0); u.kirim('rfclear', 1500); cek('Hapus kode ditolak saat terkunci', tel().rfMask === 15);
u = baru(); u.kirim('mesin/pemanasan/120', 9000); t = tel(); cek('Sisa pemanasan terkirim ke aplikasi', t.remote_start === true && t.warmupRemSec > 90 && t.warmupRemSec <= 120, String(t.warmupRemSec)); u.kirim('mesin/pemanasan/batal'); cek('Batal pemanasan: sisa waktu 0', tel().warmupRemSec === 0);

// --- Pengemudi masih di dalam saat mesin dimatikan: tidak boleh disambut sirine ---
const jalanTerkunci = () => { const k = baru(); k.kirim('pintu/buka'); k.pintu = 1; k.maju(2000); k.pintu = 0; k.maju(1000); k.kirim('mesin/start', 9000); k.ketukRem(); k.remTangan = 0; k.maju(3000); k.ketukRem(); k.ketukRem(); k.maju(3000); return k; };
const parkir = (k) => { k.remTangan = 1; k.maju(1000); };
const keluarMobil = (k, tunggu = 3000) => { k.maju(tunggu); k.pintu = 1; return k.maju(1500); };
for (const [nama, matikan] of [['remote biasa', (k) => k.tahan('biasa', 4, 3000, 3000)], ['rolling code', (k) => k.tahan('rolling', 4, 3000, 3000)], ['aplikasi', (k) => k.kirim('mesin/stop', 3000)], ['kontak OFF aplikasi', (k) => k.kirim('kontak/off', 3000)]]) {
  u = jalanTerkunci(); const terkunci = u.baca().terkunci; parkir(u); matikan(u); s = u.baca(); const mati = !u.mesin, terbuka = !s.terkunci && !u.pintuKunci; s = keluarMobil(u, 60000);
  cek(`Terkunci otomatis di jalan, dimatikan lewat ${nama}: pintu dibuka, keluar tanpa sirine`, terkunci && mati && terbuka && !s.alarm && !u.sirine, JSON.stringify([terkunci, mati, terbuka, s.alarm]));
}
u = baru(); u.kirim('pintu/buka'); u.pintu = 1; u.maju(2000); u.pintu = 0; u.maju(1000); u.asli = 1; u.asliStart = 1; u.maju(1500); u.asliStart = 0; u.maju(5000); u.ketukRem(); u.remTangan = 0; u.maju(2000); u.ketukRem(); u.ketukRem(); u.maju(2000); { const terkunci = u.baca().terkunci; parkir(u); u.asli = 0; u.maju(3000); s = keluarMobil(u); cek('Kunci asli diputar OFF: keluar tanpa sirine', terkunci && !s.terkunci && !s.alarm, JSON.stringify([terkunci, s.terkunci, s.alarm])); }
u = jalanTerkunci(); parkir(u); u.rem = 1; u.maju(300); u.tombol = 1; u.maju(300); u.tombol = 0; u.maju(300); u.rem = 0; s = keluarMobil(u, 90000); cek('Stop dengan tombol start, duduk 90 detik, keluar tanpa sirine', !u.mesin && !s.alarm && !s.aman, JSON.stringify([s.alarm, s.aman]));
u = jalanTerkunci(); u.pintu = 1; s = u.maju(1500); { const terbuka = !s.terkunci && u.mesin && !s.alarm; u.pintu = 0; u.maju(1000); u.ketukRem(); u.ketukRem(); s = u.maju(1500); cek('Pintu dibuka di jalan: status terbuka, lalu terkunci otomatis lagi', terbuka && s.terkunci && u.mesin, JSON.stringify([terbuka, s.terkunci])); }
u = jalanTerkunci(); u.pintu = 1; u.maju(100); u.pintu = 0; s = u.maju(1000); cek('Sakelar pintu bergetar sesaat tidak membuka status kunci', s.terkunci);
u = jalanTerkunci(); u.kirim('pintu/kunci'); parkir(u); u.tahan('rolling', 4, 3000, 3000); s = keluarMobil(u); cek('Dikunci dari dalam saat jalan, dimatikan remote: keluar tanpa sirine', !u.mesin && !s.alarm, String(s.alarm));
u = jalanTerkunci(); parkir(u); u.pintu = 1; u.maju(2000); u.pintu = 0; u.maju(1000); u.tahan('rolling', 1, 300, 1500); u.tahan('rolling', 4, 3000, 3000); s = u.baca(); { const tetap = !u.mesin && s.terkunci && u.pintuKunci; s = keluarMobil(u); cek('Dikunci dari luar saat mesin hidup: setelah dimatikan tetap terkunci dan dijaga', tetap && s.alarm, JSON.stringify([tetap, s.alarm])); }
u = jalanTerkunci(); parkir(u); u.kirim('keamanan/aman', 3000); s = u.baca(); cek('Mode Aman saat mesin hidup: mesin mati dan tetap terkunci', !u.mesin && s.aman && s.terkunci && u.pintuKunci);
u = baru(); u.kirim('pintu/kunci', 3000); u.tahan('rolling', 4, 3000, 8000); u.tahan('rolling', 4, 3000, 3000); s = u.baca(); cek('Hidup dari terkunci lalu dimatikan tanpa dinaiki: tetap terkunci', !u.mesin && s.aman && s.terkunci && u.pintuKunci);
// Perjalanan PIN Darurat: siap lagi setelah pengemudi keluar, bukan selagi ia masih duduk
const perjalananPin = () => { const k = baru(); k.kirim('fitur/pin_darurat/set/2314'); k.kirim('keamanan/aman', 3000); k.hpHidup = false; k.jarak = 45; k.maju(40000); k.rem = 1; k.maju(200); k.tombol = 1; k.maju(3400); k.tombol = 0; k.rem = 0; k.maju(900); for (const d of [2, 3, 1, 4]) { for (let i = 0; i < d; i++) { k.tombol = 1; k.maju(140); k.tombol = 0; k.maju(180); } k.maju(1700); } k.pintu = 1; k.maju(2000); k.pintu = 0; k.maju(1000); k.rem = 1; k.maju(300); k.tombol = 1; k.maju(300); k.tombol = 0; k.maju(7000); k.rem = 0; k.remTangan = 0; k.maju(3000); k.ketukRem(); k.ketukRem(); k.maju(2000); parkir(k); k.rem = 1; k.maju(300); k.tombol = 1; k.maju(300); k.tombol = 0; k.maju(300); k.rem = 0; return k; };
u = perjalananPin(); { const mati = !u.mesin; s = keluarMobil(u, 90000); cek('PIN Darurat: duduk 90 detik setelah mesin mati, keluar tanpa sirine', mati && !s.alarm && !s.aman, JSON.stringify([mati, s.alarm, s.aman])); u.pintu = 0; s = u.maju(6000); cek('PIN Darurat: setelah keluar, Mode Aman dan kunci aktif kembali', s.aman && s.terkunci); }
u = perjalananPin(); u.maju(590000); { const belum = !u.baca().aman; s = u.maju(20000); cek('PIN Darurat tanpa pintu dibuka: Mode Aman setelah 10 menit', belum && s.aman, JSON.stringify([belum, s.aman])); }

// --- Sakelar tersimpan ---
u = baru(); for (const c of ['fitur/anti_begal/off', 'fitur/alarm_rem/on', 'fitur/senyap/on', 'fitur/remote_rf/off', 'fitur/remote_start/off', 'fitur/proximity/on']) u.kirim(c, 400); u.maju(6000); u.cabutAki(); u.maju(500); u.pasangAki(); s = u.maju(3000);
cek('Semua sakelar tersimpan walau aki dicabut', !s.ab && s.remOn && s.senyap && !s.rfOn && !s.rs && s.dekat, JSON.stringify(s));

// --- Kunci otomatis saat rem diinjak, buka otomatis sesudah mesin mati ---
const hidupSiap = (cara = 'aplikasi') => { const k = baru(); k.kirim('pintu/buka'); k.pintu = 1; k.maju(2000); k.pintu = 0; k.maju(1000);
  if (cara === 'aplikasi') k.kirim('mesin/start', 9000); else if (cara === 'tombol') { k.rem = 1; k.maju(500); k.tombol = 1; k.maju(200); k.tombol = 0; k.maju(7000); k.rem = 0; k.maju(500); }
  else if (cara === 'kunci') { k.asli = 1; k.asliStart = 1; k.maju(1500); k.asliStart = 0; k.maju(5000); } else k.tahan(cara, 4, 3000, 8000);
  return k; };
const terkunciNyata = (k) => k.baca().terkunci === 1 && !!k.pintuKunci;
for (const cara of ['aplikasi', 'tombol', 'kunci', 'biasa', 'rolling']) {
  u = hidupSiap(cara); const sebelum = u.baca().terkunci; u.ketukRem(); cek(`Hidup lewat ${cara}: terkunci pada injakan rem pertama`, u.mesin && !sebelum && terkunciNyata(u), JSON.stringify([u.mesin, sebelum, u.baca().terkunci]));
}
u = hidupSiap('tombol'); cek('Rem yang ditahan saat menstarter tidak langsung mengunci', u.mesin && !u.baca().terkunci);
u = baru(); u.kirim('kontak/on', 2000); u.ketukRem(); u.ketukRem(); cek('Kontak ON tanpa starter: rem tidak mengunci', !u.baca().terkunci);
u = hidupSiap(); u.pintu = 1; u.maju(500); u.ketukRem(); const saatTerbuka = u.baca().terkunci; u.pintu = 0; u.maju(1000); u.ketukRem(); cek('Pintu masih terbuka: tidak mengunci; setelah ditutup, injakan berikutnya mengunci', !saatTerbuka && terkunciNyata(u));
u = baru(); u.kirim('fitur/kunci_otomatis/off'); u.kirim('mesin/start', 9000); u.ketukRem(); u.ketukRem(); u.ketukRem(); cek('Kunci Otomatis OFF: rem tidak mengunci', u.mesin && !u.baca().terkunci);
u = baru(); u.kirim('fitur/bengkel/on'); u.kirim('mesin/start', 9000); u.ketukRem(); u.ketukRem(); cek('Mode Bengkel: rem tidak mengunci', !u.baca().terkunci);

const CARA_MATI = [['remote biasa', (k) => { k.rf = 4444; }], ['rolling code', (k) => k.tekanFob(4)], ['aplikasi', (k) => k.perintah('mesin/stop')], ['kontak OFF', (k) => k.perintah('kontak/off')],
  ['tombol start', (k) => { k.rem = 1; k.maju(300); k.tombol = 1; k.maju(200); k.tombol = 0; k.rem = 0; }]];
const tungguMati = (k) => { let t = 0; while ((k.out & R.IG1) && t < 4000) { k.langkah(20); t += 20; } return !(k.out & R.IG1); };
for (const [nama, matikan] of CARA_MATI) {
  u = hidupSiap(); u.ketukRem(); const kunci = terkunciNyata(u);
  u.maju(100); let ms = -1, matiPada = -1; matikan(u);
  for (let t = 0; t < 8000; t += 20) { u.langkah(20); if (matiPada < 0 && !(u.out & R.IG1)) matiPada = t; if (matiPada >= 0 && (u.out & R.BUKA)) { ms = t - matiPada; break; } }
  u.rf = 0; u.fob = 0; u.maju(1500); cek(`Mati lewat ${nama}: pintu dibuka sekitar 1 detik sesudah mesin mati`, kunci && ms >= 800 && ms <= 1300 && !u.pintuKunci && !u.baca().terkunci && !u.baca().alarm, JSON.stringify([kunci, ms, u.pintuKunci]));
}
u = hidupSiap('kunci'); u.ketukRem(); { const kunci = terkunciNyata(u); u.asli = 0; u.maju(5000); cek('Kunci asli diputar OFF: pintu dibuka otomatis', kunci && !u.mesin && !u.pintuKunci && !u.baca().terkunci); }
u = hidupSiap(); u.ketukRem(); u.perintah('mesin/stop'); tungguMati(u); u.pintu = 1; s = u.maju(3000); cek('Pintu dibuka selama jeda: tanpa sirine', !s.alarm && !u.sirine);
u = hidupSiap(); u.ketukRem(); u.perintah('mesin/stop'); tungguMati(u); u.perintah('pintu/kunci'); s = u.maju(3000); cek('Dikunci lagi selama jeda: tetap terkunci', s.terkunci === 1 && u.pintuKunci, JSON.stringify([s.terkunci, u.pintuKunci]));
u = hidupSiap(); u.ketukRem(); u.kirim('pintu/buka'); u.ketukRem(); u.ketukRem(); const hormat = !u.baca().terkunci && !u.pintuKunci; u.pintu = 1; u.maju(2000); u.pintu = 0; u.maju(1000); u.ketukRem(); cek('Dibuka sengaja saat mesin hidup: tidak dikunci lagi sampai ada pintu dibuka', hormat && terkunciNyata(u), JSON.stringify([hormat, u.baca().terkunci]));
u = hidupSiap(); u.ketukRem(); u.tahan('biasa', 2, 300); u.ketukRem(); cek('Tombol 2 remote saat mesin hidup: tetap terbuka saat rem diinjak', !u.baca().terkunci);
u = hidupSiap(); u.ketukRem(); u.pintu = 1; u.maju(1500); u.pintu = 0; u.maju(1000); { u.perintah('mesin/stop'); u.pernah = 0; s = u.maju(4000); cek('Satu pintu sempat dibuka di jalan: saat mesin mati semua pintu tetap dibuka', !!(u.pernah & R.BUKA) && !u.pintuKunci && !s.alarm); }
u = hidupSiap(); u.pintu = 1; u.maju(2000); u.pintu = 0; u.maju(1000); u.tahan('rolling', 1, 300, 1500); { const kunci = terkunciNyata(u); u.perintah('mesin/stop'); s = u.maju(4000); cek('Dikunci dari luar saat mesin hidup: mesin mati, tetap terkunci', kunci && !u.mesin && s.terkunci === 1 && u.pintuKunci, JSON.stringify([kunci, s.terkunci])); }
u = hidupSiap(); u.ketukRem(); u.restartModul(); u.maju(5000); { const tetap = u.baca().terkunci === 1; u.perintah('mesin/stop'); s = u.maju(4000); cek('Modul restart saat terkunci: tetap dibuka otomatis saat mesin mati', tetap && !u.pintuKunci && !s.terkunci, JSON.stringify([tetap, u.pintuKunci])); }
u = hidupSiap(); u.remTangan = 0; u.maju(1000); u.pintu = 1; u.maju(1500); u.pintu = 0; u.maju(500); u.jarak = 45; u.jalan = 1; s = u.maju(8000); { const begal = s.begal > 0; u.ketukRem(); u.ketukRem(); cek('Anti-begal berjalan: rem tidak mengunci pintu', begal && !u.baca().terkunci, JSON.stringify([s.begal, u.baca().terkunci])); }
u = baru(); u.kirim('mesin/pemanasan/60', 9000); { const kunci = terkunciNyata(u); s = u.maju(2 * MENIT); cek('Panaskan habis waktu tanpa pengemudi: tetap terkunci', kunci && !u.mesin && s.terkunci === 1 && u.pintuKunci); }

// --- Fitur 3.0.38: peringatan pintu, buka saat rem tangan, ACC tertahan, pengisian lemah, pengingat servis ---
const stop = (k) => { k.perintah('mesin/stop'); return k.maju(3000); };
const injak = (k) => { k.rem = 1; k.maju(1000); const n = k.bunyiX; k.rem = 0; k.maju(400); return n; };
u = hidupSiap(); u.kirim('fitur/kunci_otomatis/off'); u.pintu = 1; u.maju(1000); { const sekali = injak(u), lagi = injak(u); u.pintu = 0; u.maju(800); const tutup = injak(u); u.pintu = 1; u.maju(800); const baru2 = injak(u);
  cek('Pintu terbuka saat mesin hidup: rem membunyikan peringatan sekali per pintu', u.mesin && sekali === 3 && lagi === 0 && tutup === 0 && baru2 === 3, `${sekali} ${lagi} ${tutup} ${baru2}`); }
u = hidupSiap(); u.pintu = 1; u.maju(800); u.rem = 1; u.maju(1000); cek('Peringatan pintu berbunyi pada injakan pertama', u.bunyiX === 3, `${u.bunyiX}`); u.rem = 0;
u = baru(); u.pintu = 1; u.maju(800); u.ketukRem(1000); cek('Mesin mati: rem dengan pintu terbuka tidak berbunyi', u.bunyiMs === 0, `${u.bunyiMs}`);

const tarik = (k) => { k.remTangan = 0; k.maju(1500); k.remTangan = 1; return k.maju(2500); };
u = hidupSiap(); u.remTangan = 0; u.maju(800); u.ketukRem(); u.remTangan = 1; s = u.maju(3000); cek('Buka Saat Rem Tangan bawaan OFF: tetap terkunci', s.terkunci === 1 && u.pintuKunci);
u = hidupSiap(); u.kirim('fitur/buka_rem_tangan/on'); u.remTangan = 0; u.maju(800); u.ketukRem(); { const kunci = terkunciNyata(u); u.remTangan = 1; u.maju(600); const belum = u.pintuKunci; s = u.maju(2000); cek('Rem tangan ditarik 1 detik: kunci dibuka, mesin tetap hidup', kunci && belum && !u.pintuKunci && !s.terkunci && u.mesin);
  u.ketukRem(); u.ketukRem(); cek('Selama rem tangan ditarik rem tidak mengunci lagi', !u.baca().terkunci); u.remTangan = 0; u.maju(800); u.ketukRem(); cek('Sesudah rem tangan dilepas, injakan rem mengunci lagi', terkunciNyata(u)); }
u = hidupSiap(); u.kirim('fitur/buka_rem_tangan/on'); u.pintu = 1; u.maju(1500); u.pintu = 0; u.maju(800); u.tahan('rolling', 1, 300, 1500); s = tarik(u); cek('Dikunci dari luar: rem tangan tidak membuka', s.terkunci === 1 && u.pintuKunci);

const aktifAcc = (cara) => { const k = hidupSiap(); k.kirim('fitur/acc_tahan/on'); k.ketukRem(); if (cara === 'tombol') { k.rem = 1; k.maju(300); k.tombol = 1; k.maju(200); k.tombol = 0; k.rem = 0; k.maju(3000); } else stop(k); return k; };
u = hidupSiap(); u.ketukRem(); stop(u); cek('ACC Tertahan bawaan OFF: ACC ikut mati', !(u.out & R.ACC) && !u.baca().acc);
for (const cara of ['aplikasi', 'tombol']) {
  u = aktifAcc(cara); s = u.baca(); cek(`Mati lewat ${cara}: ACC tetap hidup, kontak dan IG2 mati`, !u.mesin && (u.out & R.ACC) && !(u.out & (R.IG1 | R.IG2)) && s.acc === 1 && !s.kontakFw, JSON.stringify([u.mesin, u.out, s.acc]));
  u.pintu = 1; s = u.maju(2000); cek(`Mati lewat ${cara}: pintu dibuka memutus ACC tanpa alarm`, !(u.out & R.ACC) && !s.acc && !s.alarm);
}
u = aktifAcc(); u.maju(9 * MENIT); { const masih = !!(u.out & R.ACC); u.maju(2 * MENIT); cek('ACC tertahan mati sendiri sesudah 10 menit', masih && !(u.out & R.ACC)); }
u = aktifAcc(); u.kirim('pintu/kunci'); cek('Kunci dari luar memutus ACC tertahan', !(u.out & R.ACC) && u.baca().aman);
u = aktifAcc(); u.kirim('ac/off'); cek('Aplikasi ACC OFF memutus ACC tertahan', !(u.out & R.ACC));
u = aktifAcc(); u.kirim('mesin/start', 9000); cek('Starter ulang selagi ACC tertahan: mesin hidup, ACC kembali', u.mesin && (u.out & R.ACC)); u.maju(11 * MENIT); cek('Timer ACC lama tidak memutus ACC saat mesin hidup', u.mesin && (u.out & R.ACC));
u = hidupSiap(); u.kirim('fitur/acc_tahan/on'); u.ketukRem(); u.pintu = 1; u.maju(1500); u.pintu = 0; u.maju(800); stop(u); cek('Pengemudi sudah turun: ACC tidak ditahan', !(u.out & R.ACC));
u = baru(); u.kirim('fitur/acc_tahan/on'); u.kirim('mesin/pemanasan/60', 9000); u.maju(2 * MENIT); cek('Panaskan selesai: ACC tidak ditahan', !u.mesin && !(u.out & R.ACC));

const lemahkan = (k, v) => { const f = k.fisika.bind(k); k.lemah = v; k.fisika = (ms) => { f(ms); if (k.lemah && k.mesin) k.volt = k.lemah; }; };
u = hidupSiap(); u.remTangan = 0; u.maju(1000); lemahkan(u, 12.3); u.maju(2 * MENIT); { const belum = !u.baca().isiLemah; u.maju(2 * MENIT); const T = JSON.parse(u.teks(u.x.telemetri())); cek('Pengisian lemah 3 menit: peringatan', belum && T.isi_lemah === true, JSON.stringify([belum, T.isi_lemah, T.battV, u.mesin])); u.lemah = 13.9; u.maju(10000); cek('Tegangan pulih: peringatan hilang', !JSON.parse(u.teks(u.x.telemetri())).isi_lemah); }
u = hidupSiap(); u.maju(5 * MENIT); cek('Pengisian normal: tanpa peringatan', !JSON.parse(u.teks(u.x.telemetri())).isi_lemah);

// --- Batas 15 menit permanen untuk mesin yang dihidupkan dari luar, dan kalibrasi jarak ---
for (const cara of ['aplikasi', 'biasa', 'rolling']) { u = hidupSiap(cara); u.maju(13 * MENIT); const a = u.mesin; u.maju(3 * MENIT); cek(`Batas mesin (${cara}): hidup di menit 13, mati sesudah 15 menit`, a && !u.mesin, JSON.stringify([a, u.mesin])); }
u = hidupSiap(); u.maju(13.5 * MENIT); u.maju(60000); cek('Batas mesin: bip peringatan satu menit sebelumnya', u.mesin && u.bunyiX >= 3, String(u.bunyiX));
u = hidupSiap(); u.ketukRem(); u.remTangan = 0; u.maju(45 * MENIT); cek('Batas mesin: ada pengemudi, mesin tidak dimatikan', u.mesin);
u = baru(); u.kirim('fitur/proximity/on'); masuk(); u.jarak = 45; u.maju(20000); u.jarak = 3; s = u.maju(6000); { const buka3m = !s.terkunci; u.jarak = 45; u.maju(20000); u.jarak = 6; s = u.maju(6000); const tutup6m = !!s.terkunci; u.kirim('fitur/proximity/kalibrasi'); u.jarak = 45; u.maju(20000); u.jarak = 6; s = u.maju(6000); const buka6m = !s.terkunci; u.kirim('fitur/proximity/reset'); const rst = u.baca().ambang; cek('Kalibrasi & Reset Mobil: bawaan 3 m terbuka, 6 m belum membuka sebelum lalu membuka sesudah kalibrasi', buka3m && tutup6m && buka6m && rst === -75, JSON.stringify([buka3m, tutup6m, buka6m, rst])); }

// --- Regresi audit OEM: kunci saat pintu terbuka ---
u = baru(); u.pintu = 1; u.maju(500); u.kirim('pintu/kunci', 2000); const tanpaSirine = !u.baca().alarm; u.pintu = 0; u.maju(1000); u.pintu = 1; u.maju(1000); cek('Kunci saat pintu terbuka: tidak langsung sirene, aktif setelah ditutup lalu dibuka', tanpaSirine && !!u.baca().alarm, JSON.stringify([tanpaSirine, u.baca().alarm]));

// --- Kalibrasi tegangan aki ---
{
  const tel = (k) => JSON.parse(k.teks(k.x.telemetri()) || '{}'), V = (k) => +tel(k).battV;
  u = baru(); u.kirim('fitur/getar/level/2'); const awal = V(u); cek('Tegangan aki terbaca sesuai aki', Math.abs(awal - u.volt) < 0.05 && tel(u).batOffsetMv === 0, `${awal} dari ${u.volt}`);
  u.kirim('fitur/kalibrasi_aki/-150'); cek('Kalibrasi aki -0,15 V diterapkan', tel(u).batOffsetMv === -150 && Math.abs(V(u) - (awal - 0.15)) < 0.03, `${V(u)}`);
  for (const c of ['501', '-501', '', 'abc', '-', '12000']) u.kirim('fitur/kalibrasi_aki/' + c); cek('Kalibrasi aki tidak sah ditolak', tel(u).batOffsetMv === -150, `${tel(u).batOffsetMv}`);
  u.cabutAki(); u.maju(1000); u.pasangAki(); u.maju(3000); u.link = true; u.kirim('fitur/getar/level/2', 3000); cek('Kalibrasi aki bertahan setelah aki dilepas', tel(u).batOffsetMv === -150 && Math.abs(V(u) - (u.volt - 0.15)) < 0.05, `${tel(u).batOffsetMv} ${V(u)}`);
  u.kirim('fitur/kalibrasi_aki/0'); cek('Kalibrasi aki dikembalikan ke 0', tel(u).batOffsetMv === 0);
}

// --- Keamanan per perintah: tolak polos, MAC palsu, dan replay urutan lama ---
{
  const kirimMentah = (k, s) => { const b = new Uint8Array(k.x.memory.buffer, k.x.inbuf(), 256); b.fill(0); b.set(new TextEncoder().encode(s)); k.x.cmdRaw(); };
  u = baru();
  kirimMentah(u, 'pintu/kunci'); u.maju(500); const polosDitolak = !u.baca().terkunci;
  kirimMentah(u, 'sig:1:00000000000000000000000000000000:pintu/kunci'); u.maju(500); const palsuDitolak = !u.baca().terkunci;
  u.kirim('pintu/kunci', 800); const sahKunci = !!u.baca().terkunci;
  u.kirim('pintu/buka', 800); const sahBuka = !u.baca().terkunci;
  kirimMentah(u, 'sig:1:00000000000000000000000000000000:pintu/kunci'); u.maju(500); const replayDitolak = !u.baca().terkunci;
  u.kirim('pintu/kunci', 800); const lanjutSah = !!u.baca().terkunci;
  cek('cmdSig mobil: tolak perintah polos, MAC palsu, dan replay seq lama', polosDitolak && palsuDitolak && sahKunci && sahBuka && replayDitolak && lanjutSah, JSON.stringify([polosDitolak, palsuDitolak, sahKunci, sahBuka, replayDitolak, lanjutSah]));
}

// --- Pintar OEM A4: Starter adaptif belajar sendiri Mobil C3 ---
{
  u = baru();
  u.kirim('startercal/2000/2500');
  for (let i = 0; i < 3; i++) {
    u.kirim('mesin/start', 9000);
    u.kirim('mesin/stop', 1500);
  }
  const T1 = JSON.parse(u.teks(u.x.telemetri()));
  u.kirim('startercal/1200/2500');
  const T2 = JSON.parse(u.teks(u.x.telemetri()));
  cek('Mobil C3 starter adaptif belajar setelah 3x start & reset saat startercal', T1.learnedCrankMs > 0 && T2.learnedCrankMs === 0, JSON.stringify([T1.learnedCrankMs, T2.learnedCrankMs]));
}

// --- Pintar OEM A3: autoEvent auto_lock/auto_unlock mobil di state & telemetri BLE ---
{
  const tel = (k) => JSON.parse(k.teks(k.x.telemetri()) || '{}');
  u = baru();
  u.kirim('fitur/proximity/on');
  u.pintu = 1; u.maju(500); u.pintu = 0; u.maju(500);
  u.jarak = 45;
  u.maju(20000);
  const sLock = u.baca();
  const kunciOk = !!sLock.terkunci && sLock.kej === 'auto_lock' && sLock.kejNo >= 1;
  u.jarak = 1;
  u.maju(8000);
  const sUnlock = u.baca();
  const tUnlock = tel(u);
  const bukaOk = !sUnlock.terkunci &&
    sUnlock.kej === 'auto_unlock' &&
    sUnlock.kejNo > sLock.kejNo &&
    tUnlock.autoEvent === 'auto_unlock' &&
    Number(tUnlock.autoEventSeq) === sUnlock.kejNo;
  cek('Mobil C3 autoEvent auto_lock/auto_unlock di state & telemetri BLE', kunciOk && bukaOk, JSON.stringify([kunciOk, sLock.kej, sLock.kejNo, bukaOk, sUnlock.kej, sUnlock.kejNo, tUnlock.autoEvent, tUnlock.autoEventSeq]));
}

// --- Pintar OEM A1: anti-spike 1 sampel Wi-Fi RSSI mobil ---
{
  u = baru();
  u.kirim('fitur/proximity/on');
  u.pintu = 1; u.maju(500); u.pintu = 0; u.maju(500);
  u.hotspot = true; u.maju(2000);
  u.bluetooth = false; u.maju(8000);
  u.jarak = 45; u.maju(20000);
  const kunciOk = !!u.baca().terkunci;
  u.jarak = 18; u.maju(2000);
  u.x.wifi(1, -45); u.x.step(450); u.x.wifi(1, -92);
  u.maju(3000);
  const antiSpikeOk = !!u.baca().terkunci;
  u.jarak = 1; u.maju(8000);
  const bukaOk = !u.baca().terkunci;
  cek('Mobil C3 anti-spike 1 sampel Wi-Fi RSSI', kunciOk && antiSpikeOk && bukaOk, JSON.stringify([kunciOk, antiSpikeOk, bukaOk]));
}

// --- Mode Panic 30 detik (aplikasi & tahan tombol 3 remote) ---
{
  u = baru();
  u.hidupkan();
  u.kirim('keamanan/panic', 1000);
  const mulai = u.baca();
  const adaSein = !!(u.pernah & R.SEIN);
  const mesinTetap = u.mesin;
  const alasan = JSON.parse(u.teks(u.x.telemetri()) || '{}').lastAlarm;
  u.maju(15000);
  const masih15s = !!u.baca().alarm && !!u.sirine;
  u.maju(17000);
  const mati32s = !u.baca().alarm && !u.sirine;
  cek('Mobil C3 panic 30 dtk: sirine + hazard aktif, mesin tetap hidup, berhenti sendiri', !!mulai.alarm && adaSein && mesinTetap && alasan === 'panic' && masih15s && mati32s, JSON.stringify([mulai.alarm, adaSein, mesinTetap, alasan, masih15s, mati32s]));

  u = baru();
  u.kirim('keamanan/panic', 600);
  const a1 = !!u.baca().alarm;
  u.kirim('pintu/kunci', 600);
  const bKunci = !u.baca().alarm && !u.sirine;
  u.kirim('keamanan/panic', 600);
  const a2 = !!u.baca().alarm;
  u.kirim('pintu/buka', 600);
  const bBuka = !u.baca().alarm && !u.sirine;
  u.kirim('keamanan/panic', 600);
  const a3 = !!u.baca().alarm;
  u.kirim('pencarian/sirine/off', 600);
  const bStop = !u.baca().alarm && !u.sirine;
  cek('Mobil C3 panic dibatalkan 1x Kunci, Buka, atau Hentikan', a1 && bKunci && a2 && bBuka && a3 && bStop, JSON.stringify([a1, bKunci, a2, bBuka, a3, bStop]));

  u = baru();
  u.tahan('rolling', 3, 3200, 500);
  const t = JSON.parse(u.teks(u.x.telemetri()) || '{}');
  cek('Mobil C3 tahan tombol 3 remote ~2,8 dtk memicu Mode Panic', !!u.baca().alarm && t.lastAlarm === 'panic', JSON.stringify([u.baca().alarm, t.lastAlarm]));
}

// --- Hazard Otomatis Saat Pintu Dibuka (Mobil V4.3) ---
{
  const tel = (k) => JSON.parse(k.teks(k.x.telemetri()) || '{}');
  u = baru();
  const defaultOff = tel(u).hazard_pintu === false;
  u.kirim('kontak/on', 1000);
  u.pintu = 1; u.maju(1500);
  const diamSaatOff = !(u.pernah & R.SEIN);
  u.pintu = 0; u.maju(1000);

  u.kirim('fitur/hazard_pintu/on', 600);
  const flagOn = tel(u).hazard_pintu === true;
  u.pintu = 1; u.maju(1500);
  const kedipSaatBuka = !!(u.pernah & R.SEIN);
  u.pintu = 0; u.maju(1500);
  const berhentiSaatTutup = !(u.pernah & R.SEIN);

  // Jangan timpa hazard manual saat pintu dibuka lalu ditutup
  u.kirim('lampu/sein/on', 600);
  u.pintu = 1; u.maju(1200);
  u.pintu = 0; u.maju(1500);
  const manualTetap = !!(u.pernah & R.SEIN);
  u.kirim('lampu/sein/off', 600);

  // Persist setelah aki dicabut
  u.cabutAki(); u.maju(1000); u.pasangAki(); u.maju(3000); u.link = true;
  const tahanRestart = tel(u).hazard_pintu === true;

  u.kirim('fitur/hazard_pintu/off', 600);
  const flagOff = tel(u).hazard_pintu === false;
  u.kirim('kontak/on', 1000);
  u.pintu = 1; u.maju(1500);
  const matiSetelahOff = !(u.pernah & R.SEIN);
  cek(
    'Mobil C3 Hazard Otomatis Pintu: default OFF, kedip saat pintu buka (kontak ON), tidak timpa manual, simpan NVS',
    defaultOff && diamSaatOff && flagOn && kedipSaatBuka && berhentiSaatTutup && manualTetap && tahanRestart && flagOff && matiSetelahOff,
    JSON.stringify([defaultOff, diamSaatOff, flagOn, kedipSaatBuka, berhentiSaatTutup, manualTetap, tahanRestart, flagOff, matiSetelahOff])
  );
}

require('./remote.js')(baru, cek, 'mobil');

console.log(`fungsi mobil: ${jumlah} uji, ${gagal} gagal`); process.exit(gagal ? 1 : 0);
