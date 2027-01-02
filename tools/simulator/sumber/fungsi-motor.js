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
for (const j of ['biasa', 'rolling']) for (const [m, atur] of [['bawaan', null], ['tanpa PIN', 'fitur/pin_darurat/off'], ['Tanpa ponsel', 'fitur/rf_tanpa_hp/on']]) {
  const L = `Tanpa HP, remote ${j}, ${m}:`, mulai = () => { u = baru(); if (atur) u.kirim(atur); u.hpHidup = false; u.maju(40000); };
  mulai(); u.tahan(j, 1, 300); const kunci = !!u.baca().aman; u.tahan(j, 2, 300); cek(`${L} tombol 1 mengunci, tombol 2 membuka`, kunci && !u.baca().aman);
  u.tahan(j, 4, 3200, 8000); const hidup = u.mesin; u.jalan = 1; s = u.maju(25 * 60000); cek(`${L} tombol 4 menghidupkan, dikendarai 25 menit`, hidup && u.mesin && !s.alarm); u.jalan = 0; u.tahan(j, 4, 3200, 2500); cek(`${L} tombol 4 mematikan`, !u.mesin);
  mulai(); u.tahan(j, 1, 300, 3000); u.tahan(j, 4, 3200, 8000); cek(`${L} menghidupkan dari terkunci`, u.mesin); mulai(); u.tahan(j, 2, 300); u.kunci = 1; u.maju(800); u.starterBtn = 1; u.maju(1000); u.starterBtn = 0; u.maju(3000); s = u.maju(5 * 60000); cek(`${L} dibuka remote, dihidupkan kunci asli, jalan 5 menit`, u.mesin && !s.alarm);
}
u = baru(); s = u.baca(); cek('PIN Darurat baru dibuat: remote tetap bisa tanpa HP', s.pin === 1 && s.rfnp === 1 && s.rfMin === 65535); u.lompat(80); u.cabutAki(); u.maju(500); u.pasangAki(); s = u.maju(3000); cek('Tanpa ponsel: tidak hangus setelah 80 jam dan aki dicabut', s.rfnp === 1 && s.rfMin === 65535);
u = baru(); s = u.kirim('fitur/rf_tanpa_hp/off'); cek('Pilih Wajib ponsel', !s.rfnp && s.rfMin === 0); s = u.kirim('fitur/rf_tanpa_hp/on/6'); cek('Perintah waktu fitur/rf_tanpa_hp/on/6 ditolak', !s.rfnp && s.rfMin === 0); s = u.kirim('fitur/rf_tanpa_hp/on'); cek('Pilih Tanpa ponsel (on)', s.rfnp === 1 && s.rfMin === 65535); s = u.kirim('fitur/rf_tanpa_hp/off'); cek('Kembali ke Wajib ponsel', !s.rfnp); s = u.kirim('fitur/rf_tanpa_hp/selalu'); cek('Pilih Tanpa ponsel (selalu)', s.rfnp === 1 && s.rfMin === 65535); s = u.kirim('fitur/rf_tanpa_hp/off'); s = u.kirim('fitur/pin_darurat/set/1234'); cek('Mengubah PIN tidak mengubah pilihan Wajib ponsel', !s.rfnp);

// --- Kontak, starter, pemanasan ---
u = baru(); u.kirim('kontak/on'); cek('Kontak ON', !!(u.out & R.KONTAK)); u.kirim('starter/tekan', 1200); cek('Tahan STARTER: mesin hidup', u.mesin && !!(u.pernah & R.STARTER)); u.kirim('starter/lepas', 3000); cek('Starter lepas', !(u.out & R.STARTER)); u.kirim('kontak/off', 2000); cek('Kontak OFF mematikan mesin', !u.mesin && !(u.out & R.KONTAK));
u = baru(); u.kirim('mesin/start', 8000); cek('Langsung Hidup', u.mesin); u.kirim('mesin/stop', 2000); cek('Matikan mesin', !u.mesin);
u = baru(); u.kirim('keamanan/aman'); u.kirim('mesin/start', 8000); cek('Langsung Hidup dari terkunci', u.mesin && !u.baca().aman);
u = baru(); u.kirim('mesin/pemanasan/60', 9000); let t = u.tel(); cek('Pemanasan menyala dan sisa waktunya terkirim', u.mesin && t.warmup && t.warmupRemSec > 0, JSON.stringify([t.warmup, t.warmupRemSec])); u.maju(62000); cek('Pemanasan habis, belum lulus Uji Standar: kontak tidak diputus', u.mesin && !!(u.out & R.KONTAK));
u = baru(); u.kirim('mesin/pemanasan/60', 9000); u.kirim('mesin/pemanasan/batal'); u.maju(70000); cek('Batal pemanasan: mesin tetap hidup', u.mesin);
u = baru(); u.kunci = 1; u.maju(1000); u.starterBtn = 1; u.maju(1000); u.starterBtn = 0; u.maju(2500); s = u.baca(); cek('Kunci asli + starter stang: mesin hidup, status ikut', u.mesin && s.kontakFw && s.mesinFw); u.kunci = 0; u.maju(2000); cek('Kunci OFF: mesin mati, status ikut', !u.mesin && !u.baca().kontakFw);
u = baru(); u.kirim('keamanan/aman', 2500); u.klik(3); u.maju(2000); cek('Stang 3x saat terkunci: kontak menyala', !!(u.out & R.KONTAK)); u.starterBtn = 1; u.maju(1200); u.starterBtn = 0; u.maju(3000); cek('lalu starter stang: mesin hidup', u.mesin); u.klik(3); u.maju(1500); cek('Stang 3x cepat saat hidup: mesin tetap hidup', u.mesin); u.klik(2); u.starterBtn = 1; u.maju(1000); u.starterBtn = 0; u.maju(2000); cek('Stang 2x + tahan: mesin mati', !u.mesin);

// --- Sakelar: status harus kembali sesuai ---
for (const [n, on, off, k] of [['Sensor Getar', 'fitur/getar/on', 'fitur/getar/off', 'vibrationSensor'], ['Mode Senyap', 'fitur/senyap/on', 'fitur/senyap/off', 'silent'], ['Remote Fisik', 'fitur/remote_rf/on', 'fitur/remote_rf/off', 'remot'], ['Mode Bengkel', 'fitur/bengkel/on', 'fitur/bengkel/off', 'bengkel'], ['Auto-Start', 'fitur/proximity/on', 'fitur/proximity/off', 'autoStart'], ['Lampu Hazard', 'lampu/sein/on', 'lampu/sein/off', 'sein']])
  for (const kunci of [0, 1]) { u = baru(); if (kunci && n !== 'Mode Bengkel') u.kirim('keamanan/aman'); u.kirim(on); const a = u.tel()[k]; u.kirim(off); const b = u.tel()[k]; cek(`${n} ON/OFF${kunci ? ' saat terkunci' : ''}`, a === true && b === false, `${a} ${b}`); }
u = baru(); for (const c of ['fitur/getar/off', 'fitur/senyap/on', 'fitur/remote_rf/off', 'fitur/proximity/on', 'fitur/getar/level/3', 'fitur/anti_begal_kunci/20']) u.kirim(c, 400); u.maju(6000); u.cabutAki(); u.maju(500); u.pasangAki(); u.maju(3000); t = u.tel();
cek('Semua sakelar tersimpan walau aki dicabut', !t.vibrationSensor && t.silent && !t.remot && t.autoStart && t.vibLevel === 3 && t.antiBegalKeySec === 20, JSON.stringify(t));
for (const [c, k, v] of [['fitur/getar/level/1', 'vibLevel', 1], ['fitur/anti_begal_kunci/10', 'antiBegalKeySec', 10], ['fitur/rf_tanpa_hp/on', 'rfAllowNoPhone', true], ['fitur/keyless/penuh', 'keylessStart', true], ['fitur/keyless/buka', 'keylessStart', false], ['startercal/900/1500', 'starterCrankMs', 900], ['fitur/kalibrasi_aki/120', 'batOffsetMv', 120]]) { u = baru(); u.kirim(c); const n = u.tel()[k]; cek(`Setelan ${c}`, n === v || (typeof v === 'number' && Math.abs(n - v) <= 1), `${n}`); }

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

// --- Regresi audit OEM ---
u = baru(); u.kirim('mesin/pemanasan/60', 9000); u.maju(53000); u.starterBtn = 1; u.maju(200); u.starterBtn = 0; u.maju(10000); cek('Pemanasan habis lalu dibatalkan tombol starter: mesin tetap hidup', u.mesin);
u = baru(); u.kirim('mesin/pemanasan/60', 9000); u.maju(53000); u.starterBtn = 1; u.maju(120); const crankSaatBatal = !!(u.x.outs() & R.STARTER); u.starterBtn = 0; u.maju(160); u.klik(2); u.maju(2000); cek('Batal pemanasan tidak bocor ke starter atau ketukan mati', u.mesin && !crankSaatBatal, JSON.stringify([u.mesin, crankSaatBatal]));
u = baru(); u.kirim('fitur/proximity/on'); u.jarak = 45; u.maju(40000); u.jarak = 1; u.maju(8000); const dibuka = !u.baca().aman; u.klik(3); u.maju(2000); cek('Keyless OEM lalu 3x starter: kontak menyala', dibuka && !!(u.out & R.KONTAK), JSON.stringify([dibuka, u.out]));
// #4 Mogok dengan aki > 12,5 V: engineOn ikut reset dan starter kembali diizinkan
u = baru(); u.kirim('kontak/on', 1500); u.x.volt(14.2); for (let t = 0; t < 3000; t += 20) u.x.step(20);
const sempatHidup = u.tel().engineOn === true;
u.x.volt(12.8); for (let t = 0; t < 7000; t += 20) u.x.step(20);
const resetSetelahMogok = u.tel().engineOn === false;
u.perintah('starter/tekan'); let crankUlang = false;
for (let t = 0; t < 600; t += 20) { u.x.step(20); if (u.x.outs() & R.STARTER) crankUlang = true; }
cek('Mogok aki >12,5 V: engineOn reset dan starter diizinkan', sempatHidup && resetSetelahMogok && crankUlang, JSON.stringify([sempatHidup, resetSetelahMogok, crankUlang]));
// #7 Kontak dari aplikasi + kick starter (12,9 V pengisian lemah): tidak mati setelah 2 menit
u = baru(); u.x.volt(12.4); u.kirim('kontak/on', 1500); u.x.volt(12.9);
for (let t = 0; t < 150000; t += 100) u.x.step(100);
cek('Kontak aplikasi + kick starter 12,9 V: tidak auto-off 2 menit', !!(u.x.outs() & R.KONTAK));
// #8 Hotspot tanpa verifikasi HMAC & ganti BSSID hotspot: ditolak sebagai bukti pemilik dekat
u = baru(); u.kirim('keamanan/aman', 2000); u.bluetooth = false; u.hotspot = false; u.maju(1000);
u.x.wifiRaw(1, -55); for (let t = 0; t < 500; t += 20) u.x.step(20);
for (let i = 0; i < 3; i++) { u.x.adc(0, 0); for (let t = 0; t < 120; t += 20) u.x.step(20); u.x.adc(0, 4000); for (let t = 0; t < 160; t += 20) u.x.step(20); }
const tolakTanpaHmac = !(u.x.outs() & R.KONTAK);
u.x.wifi(1, -55); for (let t = 0; t < 200; t += 20) u.x.step(20);
u.x.setBssid(0x77); for (let t = 0; t < 200; t += 20) u.x.step(20);
for (let i = 0; i < 3; i++) { u.x.adc(0, 0); for (let t = 0; t < 120; t += 20) u.x.step(20); u.x.adc(0, 4000); for (let t = 0; t < 160; t += 20) u.x.step(20); }
const tolakBssidBerubah = !(u.x.outs() & R.KONTAK);
cek('Hotspot tanpa HMAC / BSSID berubah: 3x starter ditolak', tolakTanpaHmac && tolakBssidBerubah, JSON.stringify([tolakTanpaHmac, tolakBssidBerubah]));
// #9 PIN salah melewati 254x tetap terkunci (cap 252 kelipatan 3)
u = baru(); const pinCap = u.x.ujiPinFailCap();
cek('PIN salah >254x: cap 252 dan tetap terkunci', pinCap === 252 && u.baca().pinLock > 0, JSON.stringify([pinCap, u.baca().pinLock]));

cek('Status muat dalam satu kiriman', u.teks(u.x.telemetri()).length < 1200, String(u.teks(u.x.telemetri()).length));

// --- Kalibrasi aki lama (kompensasi dioda 0,48 V) pindah satu kali ke kompensasi 0,37 V ---
{
  // Memori perangkat: 40 catatan x 274 byte (nama 12, panjang 2, isi 260)
  const ubah = (k, f) => { for (let i = 0; i < 40; i++) { const o = i * 274, n = String.fromCharCode(...k.nvsMati.slice(o, o + 12)).replace(/\0.*$/s, ''); f(n, o, k.nvsMati); } };
  const jadiLama = (k, mv) => { let ada = false; ubah(k, (n, o, d) => { if (n !== 'boffd') return; ada = true; if (mv === null) { d.fill(0, o, o + 274); return; } d[o + 4] = 0; new DataView(d.buffer, d.byteOffset).setInt16(o + 14, mv, true); }); return ada; };
  for (const [lama, harap] of [[0, 0], [120, 230], [-200, -90], [450, 500], [null, 0]]) {
    u = baru(); u.kirim('fitur/kalibrasi_aki/50'); u.cabutAki(); u.maju(500); const ada = jadiLama(u, lama); u.pasangAki(); u.link = true; u.kirim('fitur/getar/level/2', 3000); const satu = u.tel().batOffsetMv;
    u.cabutAki(); u.maju(500); u.pasangAki(); u.link = true; u.kirim('fitur/getar/level/2', 3000); const dua = u.tel().batOffsetMv;
    cek(`Kalibrasi aki lama ${lama === null ? 'belum ada' : lama + ' mV'} menjadi ${harap} mV, tidak bergeser lagi`, ada && satu === harap && dua === harap, `${ada} ${satu} ${dua}`);
  }
}

// --- Keamanan per perintah: tolak polos, MAC palsu, dan replay urutan lama ---
{
  const kirimMentah = (k, s) => { const b = new Uint8Array(k.x.memory.buffer, k.x.inbuf(), 256); b.fill(0); b.set(new TextEncoder().encode(s)); k.x.cmdRaw(); };
  u = baru();
  kirimMentah(u, 'kontak/on'); u.maju(500); const polosDitolak = !(u.out & R.KONTAK);
  kirimMentah(u, 'sig:1:00000000000000000000000000000000:kontak/on'); u.maju(500); const palsuDitolak = !(u.out & R.KONTAK);
  u.kirim('kontak/on', 600); const sahOn = !!(u.out & R.KONTAK);
  u.kirim('kontak/off', 600); const sahOff = !(u.out & R.KONTAK);
  kirimMentah(u, 'sig:1:00000000000000000000000000000000:kontak/on'); u.maju(500); const replayDitolak = !(u.out & R.KONTAK);
  u.kirim('kontak/on', 600); const lanjutSah = !!(u.out & R.KONTAK);
  cek('cmdSig motor: tolak perintah polos, MAC palsu, dan replay seq lama', polosDitolak && palsuDitolak && sahOn && sahOff && replayDitolak && lanjutSah, JSON.stringify([polosDitolak, palsuDitolak, sahOn, sahOff, replayDitolak, lanjutSah]));
}

// --- Pintar OEM A1 (Pengisian lemah Motor C3) & A4 (Starter adaptif belajar sendiri) ---
{
  u = baru();
  u.kirim('mesin/start', 8000);
  u.jagang = 0;
  const f = u.fisika.bind(u);
  u.lemah = 12.2;
  u.fisika = (ms) => { f(ms); if (u.lemah && u.mesin) u.volt = u.lemah; };
  u.maju(120000);
  const belum = !u.tel().isi_lemah;
  u.maju(120000);
  const aktif = u.tel().isi_lemah === true;
  u.lemah = 13.8;
  u.maju(10000);
  const pulih = u.tel().isi_lemah === false;
  cek('Motor C3 pengisian lemah 3 menit & pulih', belum && aktif && pulih, JSON.stringify([belum, aktif, pulih, u.tel().battV]));
}
{
  u = baru();
  u.kirim('startercal/2000/2000');
  for (let i = 0; i < 3; i++) {
    u.kirim('mesin/start', 8000);
    u.kirim('kontak/off', 1500);
  }
  const belajar = u.tel().learnedCrankMs;
  u.kirim('startercal/1200/2000');
  const reset = u.tel().learnedCrankMs;
  cek('Motor C3 starter adaptif belajar setelah 3x start & reset saat startercal', belajar > 0 && reset === 0, JSON.stringify([belajar, reset]));
}

// --- Mode Panic 30 detik (aplikasi & tahan tombol 3 remote) ---
{
  u = baru();
  u.kirim('keamanan/panic', 600);
  const mulai = u.baca();
  const adaSein = !!(u.pernah & R.SEIN);
  const alasan = u.tel().lastAlarm;
  u.maju(15000);
  const masih15s = !!u.baca().alarm && u.bunyiMs > 0;
  u.maju(17000);
  const mati32s = !u.baca().alarm && !u.sirine;
  cek('Motor C3 panic 30 dtk: sirine + sein aktif, tetap bunyi di 15 dtk, berhenti sendiri', !!mulai.alarm && adaSein && alasan === 'panic' && masih15s && mati32s, JSON.stringify([mulai.alarm, adaSein, alasan, masih15s, mati32s]));

  u = baru();
  u.kirim('mesin/start', 8000);
  u.kirim('keamanan/panic', 1000);
  const mesinTetap = u.mesin && !!u.baca().alarm;
  u.kirim('keamanan/normal', 600);
  const batalNormal = !u.baca().alarm && !u.sirine;
  u.kirim('keamanan/panic', 600);
  const aktifLagi = !!u.baca().alarm;
  u.kirim('keamanan/aman', 600);
  const batalAman = !u.baca().alarm && !u.sirine;
  cek('Motor C3 panic tidak mematikan mesin & dibatalkan 1x Kunci/Buka', mesinTetap && batalNormal && aktifLagi && batalAman, JSON.stringify([mesinTetap, batalNormal, aktifLagi, batalAman]));

  u = baru();
  u.tahan('rolling', 3, 3200, 500);
  cek('Motor C3 tahan tombol 3 remote ~2,8 dtk memicu Mode Panic', !!u.baca().alarm && u.tel().lastAlarm === 'panic', JSON.stringify([u.baca().alarm, u.tel().lastAlarm]));
}

require('./keyless.js')(baru, cek);
require('./remote.js')(baru, cek, 'motor');

console.log(`fungsi motor: ${jumlah} uji, ${gagal} gagal`); process.exit(gagal ? 1 : 0);
