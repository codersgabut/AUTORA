// Uji papan PCB interaktif: rumus terhadap ngspice, cakupan jaringan, dan perilaku relay bersama firmware asli.
const fs = require('fs'), vm = require('vm');
const muat = (f, n) => vm.runInThisContext(fs.readFileSync(`${__dirname}/../${f}`, 'utf8') + `;globalThis.${n}=${n}`);
muat('papan-data.js', 'PAPAN_PCB'); muat('papan-gelombang.js', 'GELOMBANG');
const P = require('../papan.js'), { Kendaraan, SKENARIO } = require('../sim.js');
let ok = 0, gagal = 0; const uji = (n, b, x = '') => { b ? ok++ : gagal++; if (!b || process.argv.includes('-v')) console.log(b ? 'ok   ' : 'GAGAL', n, x); };

for (const a of GELOMBANG.acuan) {
  const v12 = a.vb - P.vfD2(a.I12, a.T);
  uji(`+12V pada ${a.T} C, ${a.vb} V, ${a.ma} mA`, Math.abs(v12 - a['+12V']) < .03, `${v12.toFixed(3)} / ${a['+12V']}`);
  uji(`ADC aki pada ${a.T} C, ${a.vb} V`, Math.abs(P.adcAki(a['+12V'], 0) - a.BATT_ADC) < .005);
}
const mod = {}; for (const [j, f] of [['motor', 'motor.wasm'], ['mobil', 'car.wasm']]) mod[j] = new WebAssembly.Module(fs.readFileSync(`${__dirname}/${f}`));
const baru = (j, buruk = 0, T = 27, aki = 12.6) => { const u = new Kendaraan(j, mod[j]); u.papan = new P.Kait(j); u.papan.buruk = buruk; u.papan.T = T; u.akiDiam = aki; u.jalanMs(1500); return u; };
// Batas yang diketahui: papan 70 C dan koil sudah panas 40 K butuh aki 10,7 V untuk menarik, sedangkan selama starter diputar aki tinggal 10,6 V.
// Sirine diam selama itu, tetapi mesin harus tetap terkunci dan sirine harus berbunyi lagi sesudah aki pulih.
const BATAS = { 'c-kuncit': (u, lulus) => { let s = 0; for (let i = 0; i < 100; i++) { u.jalanMs(20); s += u.sirine; }
  uji('mobil c-kuncit (terburuk 70 C): sirine diam hanya selama starter', !lulus && s > 20, `lulus=${lulus} sirine=${s}`); uji('mobil c-kuncit (terburuk 70 C): mesin tetap terkunci', !u.mesin && !(u.out & 256) && !!u.baca().aman); } };
for (const j of ['motor', 'mobil']) {
  const u = baru(j), pcb = new Set(PAPAN_PCB[j].bagian.flatMap((b) => b.p.map((p) => p[1])).filter((n) => n && !/^unconnected/i.test(n)));
  const cek = (nama, S) => { const n = P.jaringan(j, S), kurang = [...pcb].filter((k) => n[k] === undefined), cacat = Object.keys(n).filter((k) => typeof n[k] === 'number' && !Number.isFinite(n[k])); uji(`${j} ${nama}: semua jaringan terisi`, !kurang.length && !cacat.length, [...kurang, ...cacat].join()); };
  cek('langsung', P.keadaanLangsung(u, u.papan)); u.cabutAki(); u.jalanMs(200); cek('aki dicabut', P.keadaanLangsung(u, u.papan));
  for (const e in P.KEJADIAN) for (const b of [0, 1]) { const s = P.siapkan(j, e, b), T = s.h.t.at(-1); for (let ms = 0; ms <= T; ms += T / 25) cek(`${e} ${b} ${ms.toFixed(0)}`, P.keadaanRekaman(j, e, b, s, ms)); }
  // Setiap relay di papan harus dikenal, dan ada di berkas PCB
  uji(`${j}: daftar relay sama dengan PCB`, Object.keys(P.RELAY[j]).sort().join() === PAPAN_PCB[j].bagian.filter((b) => /^K\d/.test(b.r)).map((b) => b.r).sort().join());
  for (const k in P.RELAY[j]) uji(`${j} ${k}: koil terhubung ke ${P.RELAY[j][k][2]}`, PAPAN_PCB[j].bagian.find((b) => b.r === k).p.some((p) => p[1] === P.RELAY[j][k][2]));
  for (const [T, b] of [[27, 0], [70, 1]]) for (const s of SKENARIO[j]) { const v = baru(j, b, T), g = s.run(v); let r; while (!(r = g.next()).done) v.jalanMs(r.value); if (b && BATAS[s.id]) BATAS[s.id](v, r.value); else uji(`${j} skenario ${s.id} (${b ? 'terburuk 70 C' : 'normal'})`, r.value); }
}
{ // Aki lemah: firmware memerintah, tetapi koil tidak cukup tegangan
  const a = new P.Kait('motor'), u = baru('motor'); u.papan = a;
  u.volt = 12.6; uji('aki 12,6 V: K1 menarik', a.tarik(u, 1) === 1); u.volt = 9; uji('aki turun ke 9 V: K1 tetap menarik', a.tarik(u, 1) === 1);
  u.volt = 1.8; uji('aki 1,8 V: K1 lepas', a.tarik(u, 1) === 0); u.volt = 7.5; uji('aki 7,5 V: K1 tidak bisa menarik', a.tarik(u, 1) === 0);
}
{ const u = baru('motor'); u.restartModul(); u.jalanMs(100); uji('motor: sirine menarik saat boot', u.sirine); u.jalanMs(1500); uji('motor: sirine diam sesudah boot', !u.sirine);
  const v = baru('mobil'); v.restartModul(); v.jalanMs(100); uji('mobil: sirine diam saat boot', !v.sirine); }
for (const j of ['motor', 'mobil']) for (const aki of [11, 12.6, 13.2]) { const u = baru(j, 0, 27, aki); u.jalanMs(8000); uji(`${j}: aki ${aki} V terbaca benar`, Math.abs(u.x.aki() - u.volt) < .12, `${u.x.aki().toFixed(2)} / ${u.volt.toFixed(2)}`); }
console.log(`papan: ${ok + gagal} uji, ${gagal} gagal`); if (gagal) process.exitCode = 1;
