// Uji setiap fungsi motor ESP32-C3 pada firmware asli: perintah aplikasi, tombol remote, kunci, starter stang, dan sensor.
const fs = require('fs'), path = require('path');
const { Kendaraan } = new Function('module', fs.readFileSync(path.join(__dirname, '../sim.js'), 'utf8') + ';return { Kendaraan }')({});
const modul = new WebAssembly.Module(fs.readFileSync(path.join(__dirname, 'motor.wasm')));
let gagal = 0, jumlah = 0;
const cek = (nama, ok, ket = '') => { jumlah++; if (!ok) gagal++; console.log(ok ? 'ok   ' : 'GAGAL', nama, ok ? '' : ket); };
const R = { KONTAK: 1, STARTER: 2, STANDAR: 4, SEIN: 8, SIRINE: 16 };

function baru() {
  const u = new Kendaraan('motor', modul);
  u.maju = (ms) => { u.pernah = 0; u.bunyiMs = 0; u.bunyiX = 0; u.sumber = new Set(); let p = 0; for (let t = 0; t < ms; t += 20) { u.langkah(20); u.pernah |= u.out; if (t % 100 === 0) u.sumber.add(u.baca().src); if (u.sirine) { u.bunyiMs += 20; if (!p) u.bunyiX++; } p = u.sirine; } return u.baca(); };
  u.kirim = (c, ms = 1500) => { u.perintah(c); return u.maju(ms); };
  u.tel = () => JSON.parse(u.teks(u.x.telemetri()) || '{}');
  u.tahan = (jenis, k, ms, lepas = 1500) => { if (jenis === 'biasa') u.rf = k * 1111; else u.tekanFob(k); const a = u.maju(ms); u.rf = 0; u.fob = 0; u.langkah(20); return lepas ? u.maju(lepas) : a; };
  u.klik = (n) => { for (let i = 0; i < n; i++) { u.starterBtn = 1; u.maju(120); u.starterBtn = 0; u.maju(160); } };
  return u;
}
let u, s;

// --- Tombol 4 remote ---
for (const j of ['biasa', 'rolling']) {
  for (const awal of [0, 1, 2]) {
    u = baru(); for (let i = 0; i < awal; i++) u.tahan(j, 4, 300, 600);
    u.tahan(j, 4, 3200, 8000); const hidup = u.mesin;
    for (let i = 0; i < awal; i++) u.tahan(j, 4, 300, 600);
    u.tahan(j, 4, 3200, 3000); cek(`Remote ${j}: ${awal} ketukan lalu tahan = hidup, lalu mati`, hidup && !u.mesin, `hidup=${hidup} mati=${!u.mesin}`);
  }
  u = baru(); u.kirim('keamanan/aman'); u.tahan(j, 4, 3200, 8000); cek(`Remote ${j}: menghidupkan dari terkunci`, u.mesin);
  u = baru(); u.tahan(j, 4, 3200, 0); u.maju(700); u.tahan(j, 4, 3500, 8000); cek(`Remote ${j}: sinyal terputus 0,7 detik saat ditahan tidak mematikan lagi`, u.mesin);
  u = baru(); u.tahan(j, 4, 400, 6000); cek(`Remote ${j}: ketukan singkat tidak menghidupkan`, !u.mesin && !(u.out & R.KONTAK));
  u = baru(); u.kirim('fitur/remote_rf/off'); u.tahan(j, 4, 3200, 6000); cek(`Remote ${j}: diabaikan saat Remote Fisik OFF`, !u.mesin);
  u = baru(); u.kirim('fitur/rf_tanpa_hp/off'); u.jarak = 45; u.maju(4000); u.tahan(j, 4, 3200, 0); cek(`Remote ${j}: ditolak saat Wajib dengan HP dan HP jauh, alasannya terkirim`, !u.mesin && u.sumber.has('rf_blocked'), [...u.sumber].join());
  u = baru(); u.tahan(j, 1, 200); s = u.baca(); cek(`Remote ${j}: tombol 1 mengunci`, !!s.aman); u.tahan(j, 2, 200); s = u.baca(); cek(`Remote ${j}: tombol 2 membuka`, !s.aman);
  u = baru(); u.tahan(j, 3, 200, 10000); cek(`Remote ${j}: tombol 3 Cari Motor 3 x 3`, u.bunyiX >= 8);
}

// --- Hanya membawa remote: HP mati atau tertinggal ---
for (const j of ['biasa', 'rolling']) for (const [m, atur] of [['bawaan', null], ['tanpa PIN', 'fitur/pin_darurat/off'], ['Tanpa HP 6 jam', 'fitur/rf_tanpa_hp/on/6']]) {
  const L = `Tanpa HP, remote ${j}, ${m}:`, mulai = () => { u = baru(); if (atur) u.kirim(atur); u.hpHidup = false; u.maju(40000); };
  mulai(); u.tahan(j, 1, 300); const kunci = !!u.baca().aman; u.tahan(j, 2, 300); cek(`${L} tombol 1 mengunci, tombol 2 membuka`, kunci && !u.baca().aman);
  u.tahan(j, 4, 3200, 8000); const hidup = u.mesin; u.jalan = 1; s = u.maju(25 * 60000); cek(`${L} tombol 4 menghidupkan, dikendarai 25 menit`, hidup && u.mesin && !s.alarm); u.jalan = 0; u.tahan(j, 4, 3200, 2500); cek(`${L} tombol 4 mematikan`, !u.mesin);
  mulai(); u.tahan(j, 1, 300, 3000); u.tahan(j, 4, 3200, 8000); cek(`${L} menghidupkan dari terkunci`, u.mesin); mulai(); u.tahan(j, 2, 300); u.kunci = 1; u.maju(800); u.starterBtn = 1; u.maju(1000); u.starterBtn = 0; u.maju(3000); s = u.maju(5 * 60000); cek(`${L} dibuka remote, dihidupkan kunci asli, jalan 5 menit`, u.mesin && !s.alarm);
}
u = baru(); s = u.baca(); cek('PIN Darurat baru dibuat: remote tetap bisa tanpa HP', s.pin === 1 && s.rfnp === 1 && s.rfMin === 65535); u.lompat(80); u.cabutAki(); u.maju(500); u.pasangAki(); s = u.maju(3000); cek('Tanpa HP selalu: tidak hangus setelah 80 jam dan aki dicabut', s.rfnp === 1 && s.rfMin === 65535);
u = baru(); u.kirim('fitur/rf_tanpa_hp/on/6'); u.lompat(7); s = u.maju(1000); cek('Tanpa HP 6 jam: kembali Wajib dengan HP', !s.rfnp && !s.rfMin); s = u.kirim('fitur/rf_tanpa_hp/selalu'); cek('Pilih Tanpa HP selalu', s.rfnp === 1 && s.rfMin === 65535); s = u.kirim('fitur/rf_tanpa_hp/off'); cek('Pilih Wajib dengan HP', !s.rfnp); s = u.kirim('fitur/pin_darurat/set/1234'); cek('Mengubah PIN tidak mengubah pilihan Wajib dengan HP', !s.rfnp);

// --- Kontak, starter, pemanasan ---
u = baru(); u.kirim('kontak/on'); cek('Kontak ON', !!(u.out & R.KONTAK)); u.kirim('starter/tekan', 1200); cek('Tahan STARTER: mesin hidup', u.mesin && !!(u.pernah & R.STARTER)); u.kirim('starter/lepas', 3000); cek('Starter lepas', !(u.out & R.STARTER)); u.kirim('kontak/off', 2000); cek('Kontak OFF mematikan mesin', !u.mesin && !(u.out & R.KONTAK));
u = baru(); u.kirim('mesin/start', 8000); cek('Langsung Hidup', u.mesin); u.kirim('mesin/stop', 2000); cek('Matikan mesin', !u.mesin);
u = baru(); u.kirim('keamanan/aman'); u.kirim('mesin/start', 8000); cek('Langsung Hidup dari terkunci', u.mesin && !u.baca().aman);
u = baru(); u.kirim('mesin/pemanasan/60', 9000); let t = u.tel(); cek('Pemanasan menyala dan sisa waktunya terkirim', u.mesin && t.warmup && t.warmupRemSec > 0, JSON.stringify([t.warmup, t.warmupRemSec])); u.maju(62000); cek('Pemanasan mati sendiri', !u.mesin);
u = baru(); u.kirim('mesin/pemanasan/60', 9000); u.kirim('mesin/pemanasan/batal'); u.maju(70000); cek('Batal pemanasan: mesin tetap hidup', u.mesin);
u = baru(); u.kunci = 1; u.maju(1000); u.starterBtn = 1; u.maju(1000); u.starterBtn = 0; u.maju(2500); s = u.baca(); cek('Kunci asli + starter stang: mesin hidup, status ikut', u.mesin && s.kontakFw && s.mesinFw); u.kunci = 0; u.maju(2000); cek('Kunci OFF: mesin mati, status ikut', !u.mesin && !u.baca().kontakFw);
u = baru(); u.kirim('keamanan/aman', 2500); u.klik(3); u.maju(2000); cek('Stang 3x saat terkunci: kontak menyala', !!(u.out & R.KONTAK)); u.starterBtn = 1; u.maju(1200); u.starterBtn = 0; u.maju(3000); cek('lalu starter stang: mesin hidup', u.mesin); u.klik(3); u.maju(2500); cek('Stang 3x lagi: mesin mati', !u.mesin);

// --- Sakelar: status harus kembali sesuai ---
for (const [n, on, off, k] of [['Sensor Getar', 'fitur/getar/on', 'fitur/getar/off', 'vibrationSensor'], ['Mode Senyap', 'fitur/senyap/on', 'fitur/senyap/off', 'silent'], ['Remote Fisik', 'fitur/remote_rf/on', 'fitur/remote_rf/off', 'remot'], ['Mode Bengkel', 'fitur/bengkel/on', 'fitur/bengkel/off', 'bengkel'], ['Auto-Start', 'fitur/proximity/on', 'fitur/proximity/off', 'autoStart'], ['Lampu Hazard', 'lampu/sein/on', 'lampu/sein/off', 'sein']])
  for (const kunci of [0, 1]) { u = baru(); if (kunci && n !== 'Mode Bengkel') u.kirim('keamanan/aman'); u.kirim(on); const a = u.tel()[k]; u.kirim(off); const b = u.tel()[k]; cek(`${n} ON/OFF${kunci ? ' saat terkunci' : ''}`, a === true && b === false, `${a} ${b}`); }
u = baru(); for (const c of ['fitur/getar/off', 'fitur/senyap/on', 'fitur/remote_rf/off', 'fitur/proximity/on', 'fitur/getar/level/3', 'fitur/anti_begal_kunci/20', 'fitur/cutoff_begal/120']) u.kirim(c, 400); u.maju(6000); u.cabutAki(); u.maju(500); u.pasangAki(); u.maju(3000); t = u.tel();
cek('Semua sakelar tersimpan walau aki dicabut', !t.vibrationSensor && t.silent && !t.remot && t.autoStart && t.vibLevel === 3 && t.antiBegalKeySec === 20 && t.cutSec === 120, JSON.stringify(t));
for (const [c, k, v] of [['fitur/getar/level/1', 'vibLevel', 1], ['fitur/anti_begal_kunci/10', 'antiBegalKeySec', 10], ['fitur/cutoff_begal/60', 'cutSec', 60], ['fitur/pinjam/6', 'loanMin', 360], ['fitur/rf_tanpa_hp/on/6', 'rfAllowNoPhone', true], ['fitur/pin_tamu/set/4123/6', 'guestPinMin', 360], ['startercal/900/1500', 'starterCrankMs', 900], ['fitur/kalibrasi_aki/120', 'batOffsetMv', 120]]) { u = baru(); u.kirim(c); const n = u.tel()[k]; cek(`Setelan ${c}`, n === v || (typeof v === 'number' && Math.abs(n - v) <= 1), `${n}`); }

// --- Sensor getar ---
const goyang = (ms) => { u.getar = 1; const r = u.maju(ms); u.getar = 0; return r; };
u = baru(); u.kirim('keamanan/aman', 5000); s = goyang(800); const x1 = u.maju(3500); s = goyang(3000); cek('Sensor Getar: benturan 1 peringatan, benturan 2 sirene', !x1.alarm && s.alarm); u.maju(12000); cek('Sirene berhenti sendiri', !u.baca().alarm);
u = baru(); u.kirim('fitur/getar/off'); u.kirim('keamanan/aman', 5000); s = goyang(6000); cek('Sensor Getar OFF: tidak ada sirene', !s.alarm);
u = baru(); u.kirim('keamanan/aman', 3000); u.jarak = 45; u.maju(6000); u.kunci = 1; s = u.maju(1500); cek('Kunci dipaksa saat terkunci: sirene, kontak tetap mati', s.alarm && !(u.out & R.KONTAK));

// --- Hemat Daya ---
for (const [n, siap] of [['dengan remote biasa', () => {}], ['hanya remote rolling', () => u.kirim('rfclear', 2000)], ['tanpa remote', () => { u.kirim('rfclear', 1500); u.kirim('rolling/hapus', 1500); }]]) {
  u = baru(); siap(); u.kirim('daya/hemat', 3000); s = u.baca(); cek(`Hemat Daya ${n}: masuk`, !!s.tidur && !!s.aman, JSON.stringify([s.tidur, s.aman])); u.kirim('keamanan/normal', 2500); s = u.baca(); cek(`Hemat Daya ${n}: bangun lewat aplikasi (Bluetooth)`, !s.tidur && !s.aman);
}
u = baru(); u.kirim('rfclear', 1500); u.tahan('rolling', 1, 3500, 2500); cek('Hemat Daya: tahan tombol 1 rolling', !!u.baca().tidur); u.tahan('rolling', 2, 3500, 2500); cek('Bangun: tahan tombol 2 rolling', !u.baca().tidur);
u = baru(); u.kirim('kontak/on'); u.kirim('daya/hemat', 2000); cek('Hemat Daya ditolak saat kontak ON', !u.baca().tidur && !!(u.out & R.KONTAK));

// --- Mendaftarkan remote lewat Bluetooth ---
u = baru(); u.kirim('rfclear', 2000); t = u.tel(); cek('Hapus kode remote', t.rfMask === 0, String(t.rfMask));
for (const [slot, bit] of [[1, 1], [2, 3], [3, 7], [4, 15]]) { u.kirim(`rflearn/${slot}`, 1000); const mulai = u.tel().rfLearn; for (let i = 0; i < 2; i++) { u.rf = 7000 + slot; u.maju(400); u.rf = 0; u.maju(1500); } t = u.tel(); cek(`Rekam tombol ${slot} lewat Bluetooth`, mulai === slot && t.rfLearn === 0 && t.rfMask === bit && t.rfSaveSeq === slot, JSON.stringify([mulai, t.rfLearn, t.rfMask, t.rfSaveSeq])); }
u.kirim('rflearn/1', 1000); u.kirim('rfcancel', 1000); cek('Batal rekam', u.tel().rfLearn === 0); u.kirim('rflearn/1', 17000); cek('Rekam berhenti sendiri 15 detik', u.tel().rfLearn === 0);
u.kirim('keamanan/aman'); u.kirim('rflearn/1', 800); cek('Rekam ditolak saat terkunci', u.tel().rfLearn === 0); u.kirim('rfclear', 1500); cek('Hapus kode ditolak saat terkunci', u.tel().rfMask === 15);

cek('Status muat dalam satu kiriman', u.teks(u.x.telemetri()).length < 1200, String(u.teks(u.x.telemetri()).length));

// --- Keyless tiga tingkat, 1A+2A, dan kalibrasi ---
const keyless = (atur) => { const k = baru(); k.kirim('fitur/proximity/on'); if (atur) k.kirim(atur); k.jarak = 45; k.maju(5 * 60000); const kunci = !!k.baca().aman; k.jarak = 1; k.maju(9000); return { k, kunci }; };
{ const { k, kunci } = keyless('fitur/keyless/buka'); cek('Keyless kunci dan buka: mendekat membuka tanpa menyalakan mesin', kunci && !k.baca().aman && !k.mesin, JSON.stringify([kunci, k.baca().aman, k.mesin])); k.cabutAki(); k.maju(500); k.pasangAki(); k.maju(3000); cek('Tingkat keyless tersimpan walau aki dicabut', k.tel().keylessStart === false); }
{ const { k, kunci } = keyless(); cek('Keyless penuh (bawaan): mendekat membuka dan menyalakan', kunci && !k.baca().aman && k.mesin && k.tel().keylessStart === true, JSON.stringify([kunci, k.baca().aman, k.mesin])); }
{
  const k = baru(); k.kirim('fitur/proximity/on'); k.kirim('mesin/start', 8000);
  const awalHidup = k.mesin; k.jarak = 18; k.maju(14000);
  const matiDanKunci = !k.mesin && !!k.baca().aman && !k.baca().alarm && k.bunyiX >= 8;
  k.maju(32000); k.jarak = 1; k.maju(9000);
  cek('Auto-Start 1A: menjauh saat hidup -> peringatan 5 dtk -> mati & kunci -> kembali hidup lagi', awalHidup && matiDanKunci && k.mesin && !k.baca().aman, JSON.stringify([awalHidup, matiDanKunci, k.mesin, k.baca().aman, k.bunyiX]));
}
{
  const k = baru(); k.kirim('fitur/proximity/on'); k.kirim('mesin/start', 8000);
  k.jarak = 18; k.maju(7500); const sempatWarn = k.mesin && k.bunyiX >= 3;
  k.jarak = 1; k.maju(6000);
  cek('Auto-Start 1A: kembali saat peringatan 5 dtk membatalkan auto-off', sempatWarn && k.mesin && !k.baca().aman && !k.sirine, JSON.stringify([sempatWarn, k.mesin, k.baca().aman, k.sirine]));
}
{
  const k = baru(); k.kirim('fitur/proximity/on');
  k.kunci = 1; k.maju(800); k.starterBtn = 1; k.maju(1000); k.starterBtn = 0; k.maju(2500);
  k.jarak = 18; k.maju(15000);
  cek('Auto-Start 1A: mesin kunci fisik tidak dimatikan oleh jarak', k.mesin && !k.baca().aman);
}
{
  const k = baru(); k.kirim('fitur/proximity/on'); k.kirim('mesin/pemanasan/60', 9000);
  k.jarak = 18; k.maju(15000);
  cek('Auto-Start 1A: pemanasan mesin tidak dimatikan oleh jarak', k.mesin && !k.baca().aman);
}
{
  const k = baru(); k.kirim('fitur/proximity/on'); k.kirim('keamanan/aman');
  k.maju(5000); const tetapTerkunciDekat = !!k.baca().aman && !k.mesin;
  k.jarak = 45; k.maju(10000); k.jarak = 1; k.maju(6000);
  const bukaTanpaStart = !k.baca().aman && !k.mesin;
  k.jarak = 45; k.maju(10000); const kunciUlang = !!k.baca().aman;
  k.maju(32000); k.jarak = 1; k.maju(9000);
  const tetap2A = !k.baca().aman && !k.mesin;
  k.maju(46000); const relock45 = !!k.baca().aman;
  k.maju(6000); const tidakLoop = !!k.baca().aman;
  cek('Auto-Start 2A: Mode Aman manual hanya buka kunci tanpa start & tidak eskalasi/loop', tetapTerkunciDekat && bukaTanpaStart && kunciUlang && tetap2A && relock45 && tidakLoop, JSON.stringify([tetapTerkunciDekat, bukaTanpaStart, kunciUlang, tetap2A, relock45, tidakLoop]));
}
u = baru(); u.kirim('fitur/keyless/buka'); u.jarak = 45; u.maju(5 * 60000); u.jarak = 3; u.maju(9000); { const tutup = !!u.baca().aman; u.kirim('fitur/proximity/kalibrasi'); u.jarak = 45; u.maju(5 * 60000); u.jarak = 3; u.maju(9000); cek('Kalibrasi motor: 3 meter tidak membuka sebelum, membuka sesudah', tutup && !u.baca().aman, JSON.stringify([tutup, u.baca().aman])); }

require('./remote.js')(baru, cek, 'motor');

console.log(`fungsi motor: ${jumlah} uji, ${gagal} gagal`); process.exit(gagal ? 1 : 0);
