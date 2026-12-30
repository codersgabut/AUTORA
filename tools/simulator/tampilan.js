// Tampilan simulator: panel kemudi, papan modul, remote, dan layar ponsel yang meniru aplikasi Autora.
// Semua reaksi datang dari firmware (sim.js); berkas ini hanya mengirim masukan dan melukis keadaan.
{
const $ = (i) => document.getElementById(i), modul = {}, hasil = {};
let u, jenis = 'motor', laju = 1, jeda = false, uji = null, antre = [], sisa = 0, tunggu = 0, lalu = 0, logN = -1, audio = null;
let kec = 0, rpm = 0, tab = 'kokpit', lembar = null, tutupBanner = false, rotiSampai = 0, parkir = null, kunciGambar = '', mesinSejak = 0;
const motor = () => jenis === 'motor';
const ik = (n, k = '') => `<svg class="ik" viewBox="0 0 ${IKON[n][0]}" ${k} aria-hidden="true">${IKON[n][1]}</svg>`;
const ikG = (n, x, y, s, id = '') => `<svg x="${x - s / 2}" y="${y - s / 2}" width="${s}" height="${s}" viewBox="0 0 ${IKON[n][0]}" ${id}>${IKON[n][1]}</svg>`;
function tulis(el, v) { if (el.textContent !== v) el.textContent = v; }
function setel(el, k, v) { v = String(v); if (el.getAttribute(k) !== v) el.setAttribute(k, v); }
function kls(el, k, v) { if (el.classList.contains(k) !== !!v) el.classList.toggle(k, !!v); }

function tahan(b, on, off) {
  const lepas = () => { if (b.classList.contains('tekan')) { b.classList.remove('tekan'); off(); } };
  b.addEventListener('pointerdown', (e) => { if (b.disabled) return; e.preventDefault(); b.focus?.({ preventScroll: true }); try { b.setPointerCapture(e.pointerId); } catch { /* penunjuk sudah lepas */ } b.classList.add('tekan'); on(); });
  for (const n of ['pointerup', 'pointercancel', 'lostpointercapture', 'blur']) b.addEventListener(n, lepas);
  b.addEventListener('keydown', (e) => { if (e.key !== ' ' && e.key !== 'Enter') return; e.preventDefault(); if (!e.repeat && !b.disabled) { b.classList.add('tekan'); on(); } });
  b.addEventListener('keyup', (e) => { if (e.key === ' ' || e.key === 'Enter') lepas(); });
  b.addEventListener('contextmenu', (e) => e.preventDefault());
}
function klik(b, f) { b.addEventListener('click', f); if (b.tagName !== 'BUTTON') b.addEventListener('keydown', (e) => { if (e.key === ' ' || e.key === 'Enter') { e.preventDefault(); f(e); } }); }
function batal() {
  if (!uji) return;
  uji = null; antre = []; u.ket = ''; for (const p of ['starterBtn', 'tombol', 'rf', 'getar', 'fob', 'asliStart']) u[p] = 0;
  tulis($('teksket'), 'Skenario dihentikan. Kendali di tangan Anda.'); daftar();
}

// ---------- adegan ----------
const CAHAYA = {
  motor: { foto: 'gambar/hero_motor_quadrant.webp', lampu: [[338, 189, 70], [284, 182, 42]], sein: [[368, 244, 34], [289, 230, 30], [637, 183, 34]], bunyi: [440, 60], },
  mobil: { foto: 'gambar/hero_car_champagne.webp', lampu: [[548, 270, 78], [729, 263, 44]], sein: [[590, 279, 34], [738, 268, 26], [342, 206, 24], [162, 215, 26]], bunyi: [420, 105] },
};
function buatAdegan() {
  const c = CAHAYA[jenis]; $('foto').setAttribute('href', c.foto);
  $('lampu').innerHTML = c.lampu.map(([x, y, r]) => `<circle cx="${x}" cy="${y}" r="${r}" fill="url(#gsorot)"/>`).join('');
  $('sein').innerHTML = c.sein.map(([x, y, r]) => `<circle cx="${x}" cy="${y}" r="${r}" fill="url(#gsein)"/>`).join('');
  const [x, y] = c.bunyi; $('bunyi').innerHTML = [30, 52, 74].map((r) => `<path d="M${x - r} ${y - r * .55}a${r} ${r} 0 0 0 0 ${r * 1.1}M${x + r} ${y - r * .55}a${r} ${r} 0 0 1 0 ${r * 1.1}"/>`).join('');
  kls($('adegan'), 'kebalik', !motor());
}

// ---------- panel instrumen ----------
const titik = (cx, cy, r, d) => [cx + r * Math.cos(d * Math.PI / 180), cy + r * Math.sin(d * Math.PI / 180)];
function jarum(id, cx, cy, r, maks, langkah, satuan) {
  let s = `<circle cx="${cx}" cy="${cy}" r="${r + 9}" fill="#0b1015" stroke="#5b656c" stroke-width="2"/>`;
  for (let v = 0; v <= maks; v += langkah / 2) { const d = 140 + v / maks * 260, b = v % langkah === 0, [a1, b1] = titik(cx, cy, r, d), [a2, b2] = titik(cx, cy, r - (b ? 10 : 5), d); s += `<path d="M${a1} ${b1}L${a2} ${b2}" stroke="#e8eef2" stroke-width="${b ? 2.4 : 1.2}"/>`; if (b) { const [tx, ty] = titik(cx, cy, r - 20, d); s += `<text x="${tx}" y="${ty + 4}" font-size="11" text-anchor="middle" fill="#dfe7ec">${v}</text>`; } }
  return s + `<text x="${cx}" y="${cy + r * .58}" font-size="11" text-anchor="middle" fill="#9fb0ba">${satuan}</text><g id="${id}" transform="rotate(140 ${cx} ${cy})"><path d="M${cx - 10} ${cy}L${cx + r - 9} ${cy}" stroke="#ff4a3d" stroke-width="3.4" stroke-linecap="round"/></g><circle cx="${cx}" cy="${cy}" r="8" fill="#252c31"/>`;
}
const LAMPU = { // simbol lampu dasbor: [warna, gambar 24x24]
  kiri: ['#22e36d', '<path fill="currentColor" d="M2 12l9-8v5h11v6H11v5z"/>'], kanan: ['#22e36d', '<path fill="currentColor" d="M22 12l-9-8v5H2v6h11v5z"/>'],
  aki: ['#ff4a3d', '<path fill="none" stroke="currentColor" stroke-width="2" d="M2 8h20v12H2zM5 8V5h4v3m6 0V5h4v3M5 14h4m6 0h4m-2-2v4"/>'],
  mesin: ['#ffb020', '<path fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round" d="M7 8h8l2 3h2v-2h3v9h-3v-2h-2l-2 3H8l-3-3H2V9h3zM8 5h6"/>'],
  immo: ['#ff4a3d', '<path fill="none" stroke="currentColor" stroke-width="2" d="M5 11h14v9H5zm3 0V8a4 4 0 0 1 8 0v3"/><circle cx="12" cy="15.5" r="1.6" fill="currentColor"/>'],
  rem: ['#ff4a3d', '<circle cx="12" cy="12" r="7" fill="none" stroke="currentColor" stroke-width="2"/><path stroke="currentColor" stroke-width="2" stroke-linecap="round" fill="none" d="M3 6a11 11 0 0 0 0 12M21 6a11 11 0 0 1 0 12M12 8.5v4.2m0 2.3v.2"/>'],
  pintu: ['#ff4a3d', '<path fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round" d="M8 3h8l1 7v10H7V10zM7 11L2 15m15-4l5 4"/>'],
  bt: ['#38bdf8', '<path fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round" d="M6 7l12 10-6 5V2l6 5L6 17"/>'],
};
const lamp = (n, x, y, s = 22) => `<g class="lampu" id="l-${n}" style="--c:${LAMPU[n][0]}"><svg x="${x - s / 2}" y="${y - s / 2}" width="${s}" height="${s}" viewBox="0 0 24 24">${LAMPU[n][1]}</svg></g>`;
function buatDasbor() {
  $('dasbor').innerHTML = motor()
    ? `<rect x="6" y="6" width="508" height="178" rx="26" fill="#0c1318" stroke="#48535a" stroke-width="2"/><rect x="62" y="22" width="396" height="146" rx="14" fill="#04070a"/><g id="lcd"><path d="M84 142q8-88 116-96h232" fill="none" stroke="#1a2a33" stroke-width="13"/><path id="rpmbar" d="M84 142q8-88 116-96h232" fill="none" stroke="#00d2ff" stroke-width="13" pathLength="100" stroke-dasharray="0 200"/><text id="kecteks" x="306" y="136" text-anchor="end" font-size="80" fill="#f4fbff">0</text><text x="316" y="136" font-size="17" fill="#9fb0ba">km/jam</text><text id="voltteks" x="446" y="76" text-anchor="end" font-size="17" fill="#cfe6f0"></text><text id="posteks" x="446" y="154" text-anchor="end" font-size="14" fill="#9fb0ba"></text><text x="112" y="154" font-size="13" fill="#9fb0ba">rpm</text></g>${lamp('kiri', 34, 40, 28)}${lamp('kanan', 486, 40, 28)}${lamp('mesin', 34, 82)}${lamp('aki', 34, 116)}${lamp('immo', 486, 82)}${lamp('bt', 486, 116)}`
    : `<rect x="4" y="4" width="512" height="182" rx="60" fill="#0c0f12" stroke="#5e5138" stroke-width="2"/><g id="lcd">${jarum('jrpm', 98, 96, 74, 8, 1, 'x1000 rpm')}${jarum('jkec', 422, 96, 74, 200, 40, 'km/jam')}<text id="kecteks" x="260" y="88" text-anchor="middle" font-size="42" fill="#fff8ea">0</text><text x="260" y="105" text-anchor="middle" font-size="12" fill="#bcb09b">km/jam</text><text id="voltteks" x="260" y="128" text-anchor="middle" font-size="15" fill="#e5c07b"></text><text id="posteks" x="260" y="176" text-anchor="middle" font-size="14" fill="#bcb09b"></text></g>${lamp('kiri', 208, 26, 24)}${lamp('kanan', 312, 26, 24)}${lamp('immo', 244, 26, 20)}${lamp('bt', 277, 26, 20)}${lamp('mesin', 204, 148, 21)}${lamp('aki', 232, 148, 21)}${lamp('rem', 260, 148, 21)}${lamp('pintu', 288, 148, 21)}`;
}

// ---------- kunci, tombol start, pedal ----------
const SUDUT = { OFF: 0, ACC: 40, ON: 80, START: 120 };
const posKunci = () => motor() ? (u.kunci ? 'ON' : 'OFF') : u.asliStart ? 'START' : u.asli ? 'ON' : u.asliAcc ? 'ACC' : 'OFF';
function putarKunci(p) { batal(); if (p !== posKunci()) u.say(`Kunci kontak diputar ke ${p}`); if (motor()) u.kunci = p === 'ON' ? 1 : 0; else { u.asliAcc = p === 'OFF' ? 0 : 1; u.asli = p === 'ON' || p === 'START' ? 1 : 0; u.asliStart = p === 'START' ? 1 : 0; } }
const SAKLAR = {
  motor: [['jalan', 'Tarik gas', '<path d="M6 26h30" stroke="#8b979e" stroke-width="5" stroke-linecap="round"/><g class="g" id="g-jalan"><rect x="17" y="17" width="25" height="18" rx="5" fill="#2b3238" stroke="#aab4ba" stroke-width="1.5"/><path d="M23 18v16m6-16v16m6-16v16" stroke="#aab4ba" stroke-width="1.5"/></g>']],
  mobil: [
    ['rem', 'Pedal rem', '<g class="g" id="g-rem"><path d="M24 2v18" stroke="#8b979e" stroke-width="5"/><rect x="9" y="18" width="30" height="16" rx="4" fill="#2b3238" stroke="#aab4ba" stroke-width="1.5"/><path d="M14 23h20M14 28h20" stroke="#aab4ba" stroke-width="2"/></g>'],
    ['jalan', 'Pedal gas', '<g class="g" id="g-jalan"><path d="M26 2v8" stroke="#8b979e" stroke-width="5"/><rect x="16" y="8" width="18" height="27" rx="4" fill="#2b3238" stroke="#aab4ba" stroke-width="1.5"/><path d="M20 14h10M20 20h10M20 26h10" stroke="#aab4ba" stroke-width="2"/></g>'],
    ['remTangan', 'Rem tangan', '<rect x="4" y="26" width="26" height="8" rx="3" fill="#2b3238" stroke="#aab4ba" stroke-width="1.5"/><g class="g" id="g-remTangan" style="transform-origin:13px 28px"><path d="M13 28h29" stroke="#c9d2d7" stroke-width="7" stroke-linecap="round"/><circle cx="43" cy="28" r="2.4" fill="#ff5a52"/></g>'],
    ['pintu', 'Pintu', '<path d="M7 34V17l7-12h12" fill="none" stroke="#8b979e" stroke-width="2.4"/><g class="g" id="g-pintu" style="transform-origin:12px 20px"><path d="M12 34V17l6-10h20v27z" fill="#2b3238" stroke="#c9d2d7" stroke-width="2" stroke-linejoin="round"/><path d="M17 17l4-7h14v7z" fill="#5d7c8c"/><path d="M29 22h5" stroke="#c9d2d7" stroke-width="2.4" stroke-linecap="round"/></g>'],
  ],
};
// Standar motor: hanya standar samping yang punya switch pemutus mesin. Standar tengah tidak terbaca modul maupun ECU.
const STANDAR = [['naik', 'Naik', 'Standar dinaikkan'], ['samping', 'Samping', 'Standar samping diturunkan'], ['tengah', 'Tengah', 'Motor di standar tengah']];
const posStandar = () => u.jagang ? 'samping' : u.tengah ? 'tengah' : 'naik';
function buatFisik() {
  const pos = motor() ? ['OFF', 'ON'] : ['OFF', 'ACC', 'ON', 'START'];
  const label = pos.map((p) => { const [x, y] = titik(100, 100, 88, SUDUT[p] - 90); return `<text x="${x}" y="${y + 5}" text-anchor="middle" font-size="15" font-weight="700" font-family="DM Sans,sans-serif" fill="var(--ink)" id="lb-${p}">${p}</text>`; }).join('');
  $('kontak').innerHTML = `<svg id="silinder" viewBox="${motor() ? '14 -2 184 176' : '20 -2 178 176'}" role="img" aria-label="Kunci kontak ${motor() ? '' : 'putar asli'}"><circle cx="100" cy="100" r="70" fill="#22282d"/><circle cx="100" cy="100" r="66" fill="#12161a" stroke="#98a3aa" stroke-width="3"/><circle cx="100" cy="100" r="50" fill="#aab3b8"/><circle cx="100" cy="100" r="45" fill="#5b646a"/><g id="putar"><circle cx="100" cy="100" r="40" fill="#c3cacf"/><path d="M92 58h16l6 14v60q0 26-14 26t-14-26V72z" fill="#14181b"/><path d="M96 66h8v44h-8z" fill="#8e999f"/><path d="M89 122q11 8 22 0" stroke="#3b444a" stroke-width="3" fill="none"/><path d="M100 57l-6 9h12z" fill="var(--ak)"/></g>${label}</svg><div id="posisi" role="group" aria-label="Posisi kunci kontak">${pos.map((p) => `<button id="kk-${p}">${p}</button>`).join('')}</div><p class="redup">${motor() ? 'Kunci kontak fisik' : 'Kunci putar asli. Tahan START'}</p>`;
  for (const p of pos) p === 'START' ? tahan($('kk-START'), () => putarKunci('START'), () => { if (u.asliStart) u.asliStart = 0; }) : klik($('kk-' + p), () => putarKunci(p));
  $('silinder').onclick = () => { const p = posKunci(), i = pos.indexOf(p), n = pos.filter((x) => x !== 'START'); putarKunci(n[(i + 1) % n.length]); };
  $('startbox').innerHTML = motor() ? `<button class="start merah" id="starter" aria-label="Tombol starter, tahan">${ik('motor_start')}STARTER</button><p class="redup">Saklar starter di setang. Tahan sampai mesin hidup</p>` : '<button class="start" id="starter" aria-label="Tombol start stop">ENGINE<br>START<br>STOP<i></i></button><p class="redup">Tanpa rem: ACC, ON, OFF. Dengan rem: mesin hidup. Rem tangan turun: tahan 2 detik untuk mematikan</p>';
  const pr = motor() ? 'starterBtn' : 'tombol'; tahan($('starter'), () => { batal(); u.say(motor() ? 'Tombol starter ditekan' : u.rem ? 'Injak rem, tombol start ditekan' : 'Tombol start ditekan tanpa rem'); u[pr] = 1; }, () => { u[pr] = 0; });
  $('saklar').innerHTML = SAKLAR[jenis].map(([k, n, g]) => `<button id="s-${k}" aria-pressed="false"><svg viewBox="0 0 48 40" aria-hidden="true">${g}</svg>${n}</button>`).join('');
  $('standar').hidden = !motor();
  for (const [k] of SAKLAR[jenis]) klik($('s-' + k), () => { batal(); u[k] = u[k] ? 0 : 1; u.say({ rem: ['Pedal rem dilepas', 'Pedal rem diinjak'], jalan: ['Gas dilepas', motor() ? 'Motor melaju' : 'Mobil melaju'], remTangan: ['Rem tangan diturunkan', 'Rem tangan ditarik'], pintu: ['Pintu ditutup', 'Pintu dibuka'] }[k][u[k]]); });
}

for (const [k, , t] of STANDAR) klik($('st-' + k), () => { batal(); if (posStandar() === k) return; u.jagang = k === 'samping' ? 1 : 0; u.tengah = k === 'tengah' ? 1 : 0; if (k !== 'naik') u.jalan = 0; u.say(t); });

// ---------- papan modul: letak relay mengikuti PCB V4.0 (motor) dan V4.3 (mobil) ----------
const PAPAN = {
  motor: { vb: '0 0 300 194', chip: [84, 86, 77, 96], rx: [6, 36, 20, 124], c1: [61, 109, 17], r: [[33, 4, 52, 66, 'K4', 'STANDAR', 4], [87, 4, 52, 66, 'K3', 'REM', 2], [142, 4, 52, 66, 'K2', 'START', 2], [197, 4, 52, 66, 'K1', 'KONTAK', 1], [183, 74, 66, 51, 'K5', 'SEIN', 8], [183, 128, 66, 51, 'K6', 'BEEP', 16]] },
  mobil: { vb: '0 0 300 219', chip: [228, 30, 57, 71], rx: [8, 43, 18, 86], c1: [45, 143, 13], r: [[43, 9, 39, 50, 'K2', 'ACC', 2], [85, 9, 39, 50, 'K1', 'IG1', 1], [127, 9, 39, 50, 'K8', 'IG2', 128], [169, 9, 39, 50, 'K3', 'START', 4], [43, 66, 39, 50, 'K4', 'UNLOCK', 8], [85, 66, 39, 50, 'K5', 'LOCK', 16], [127, 66, 39, 50, 'K6', 'SIRINE', 32], [169, 66, 39, 50, 'K7', 'SEIN', 64], [218, 132, 66, 40, 'IMMO', 'luar papan', 256]] },
};
function buatPapan() {
  const p = PAPAN[jenis], [, , w, h] = p.vb.split(' ').map(Number), fs = motor() ? 11 : 9;
  $('papan').setAttribute('viewBox', p.vb); $('judulpapan').textContent = motor() ? 'Modul motor V4.0' : 'Modul mobil V4.3';
  $('papan').innerHTML = `<rect width="${w}" height="${h}" rx="12" fill="#7c1d1d"/><path d="M12 ${h - 12}H${w - 40}M30 ${h - 22}H${w - 70}M${w * .3} ${h - 32}V${h * .62}M${w * .62} ${h - 22}V${h * .58}" stroke="#a83232" stroke-width="5" fill="none"/>${[[13, 13], [w - 13, 13], [13, h - 13], [w - 13, h - 13]].map(([x, y]) => `<circle cx="${x}" cy="${y}" r="6" fill="#12080a" stroke="#d9b45f" stroke-width="2"/>`).join('')}
<rect x="${p.rx[0]}" y="${p.rx[1]}" width="${p.rx[2]}" height="${p.rx[3]}" rx="2" fill="#0d3a24"/><circle id="ledrf" cx="${p.rx[0] + p.rx[2] / 2}" cy="${p.rx[1] + 14}" r="4" fill="#1c5237"/><circle cx="${p.c1[0]}" cy="${p.c1[1]}" r="${p.c1[2]}" fill="#1d2126" stroke="#aeb7bd" stroke-width="2"/>
<rect x="${p.chip[0]}" y="${p.chip[1]}" width="${p.chip[2]}" height="${p.chip[3]}" rx="4" fill="#14181c"/><rect x="${p.chip[0] + p.chip[2] / 2 - 9}" y="${motor() ? p.chip[1] + p.chip[3] - 12 : p.chip[1] - 3}" width="18" height="15" rx="3" fill="#b9c1c6"/><text x="${p.chip[0] + p.chip[2] / 2}" y="${p.chip[1] + p.chip[3] / 2 + 2}" text-anchor="middle" font-size="10">ESP32</text><text x="${p.chip[0] + p.chip[2] / 2}" y="${p.chip[1] + p.chip[3] / 2 + 14}" text-anchor="middle" font-size="10">C3</text><circle id="leddaya" cx="${p.chip[0] + 9}" cy="${p.chip[1] + p.chip[3] / 2 - 14}" r="3.4" fill="#333"/>
${p.r.map(([x, y, a, b, k, n], i) => `<g id="r${i}"><rect x="${x}" y="${y}" width="${a}" height="${b}" rx="3" fill="#1b5fa8" stroke="#0b2f58" stroke-width="1.5"/><rect x="${x + 3}" y="${y + 3}" width="${a - 6}" height="5" rx="2" fill="#4d92dc"/><text x="${x + a / 2}" y="${y + b / 2 - 1}" text-anchor="middle" font-size="${fs + 1}" style="fill:#fff">${k}</text><text x="${x + a / 2}" y="${y + b / 2 + fs + 1}" text-anchor="middle" font-size="${n.length > 7 ? fs : fs}" style="fill:#fff">${n}</text><circle id="rl${i}" cx="${x + a - 7}" cy="${y + b - 6}" r="3.6" fill="#0a2036"/></g>`).join('')}
${motor() ? '' : '<text x="96" y="166" font-size="11">AUTORA CAR PRO</text>'}`;
}

// ---------- remote & gangguan ----------
const FOB = {
  motor: { lama: [[1111, 'Kunci'], [2222, 'Buka'], [3333, 'Cari'], [4444, 'Mesin']], roll: [[1, 'Kunci'], [2, 'Buka'], [3, 'Cari'], [4, 'Mesin']] },
  mobil: { lama: [[1111, 'Kunci'], [2222, 'Buka'], [3333, 'Cari'], [4444, 'Mesin']], roll: [[1, 'Kunci'], [2, 'Buka'], [3, 'Cari'], [4, 'Mesin']] },
};
function buatRemote() {
  const f = FOB[jenis];
  $('fobs').innerHTML = `<div class="fob" id="foblama"><b>Remote biasa</b><i></i><div>${f.lama.map(([c, n]) => `<button id="rf-${c}">${n}</button>`).join('')}</div></div><div class="fob roll" id="fobroll"><b>Remote terenkripsi</b><i></i><div>${f.roll.map(([c, n]) => `<button id="ro-${c}">${n}</button>`).join('')}</div></div>`;
  for (const [c, n] of f.lama) tahan($('rf-' + c), () => { batal(); u.say('Remote biasa: ' + n); u.rf = c; }, () => { u.rf = 0; });
  for (const [c, n] of f.roll) tahan($('ro-' + c), () => { batal(); u.say('Remote terenkripsi: ' + n); u.tekanFob(c); }, () => { u.fob = 0; });
  $('ketfob').textContent = `Remote menggantikan ponsel. Tahan Mesin 3 detik untuk menghidupkan, tahan lagi untuk mematikan${motor() ? '' : ' (rem tangan harus aktif)'}. Remote biasa dan remote terenkripsi berfungsi sama, tetapi sinyal remote biasa bisa direkam orang lain. Bila khawatir, pilih Wajib dengan ponsel di Setelan.`;
  const g = [['getar', motor() ? 'Goyang motor' : 'Goyang mobil', 'h'], ...(motor() ? [] : [['jumper', 'Jumper kabel kontak', 't']]), ['aki', 'Cabut aki', 't'], ['restart', 'Restart modul', 'f'], ['rekam', 'Putar rekaman remote', 'f']];
  $('ganggu').innerHTML = g.map(([k, n]) => `<button id="x-${k}">${n}</button>`).join('');
  tahan($('x-getar'), () => { batal(); u.say(motor() ? 'Motor digoyang' : 'Mobil digoyang'); u.getar = 1; }, () => { u.getar = 0; });
  if (!motor()) klik($('x-jumper'), () => { batal(); u.jumper = u.jumper ? 0 : 1; });
  klik($('x-aki'), () => { batal(); u.daya ? u.cabutAki() : u.pasangAki(); });
  klik($('x-restart'), () => { batal(); if (u.daya) u.restartModul(); });
  klik($('x-rekam'), () => { batal(); u.rekaman ? u.putarRekaman() : u.say('Belum ada rekaman. Tekan tombol remote terenkripsi dulu'); });
  $('ketganggu').textContent = motor() ? 'Untuk meniru kunci T: kunci lewat aplikasi, jauhkan ponsel, lalu putar kunci kontak.' : 'Untuk meniru kunci duplikat: jauhkan ponsel, lalu putar kunci asli.';
}

// ---------- layar ponsel ----------
const RK = () => motor() ? 'Motor' : 'Mobil';
function roti(t) { $('roti').textContent = t; $('roti').hidden = false; rotiSampai = performance.now() + 2200; }
function kirim(cmd, nama) { batal(); if (!u.link) { roti(`${RK()} belum terhubung`); return false; } u.say('Aplikasi: ' + nama); u.perintah(cmd); roti(nama); cekTolak = /^(kontak\/off|mesin\/|starter\/tekan|keamanan\/aman)/.test(cmd) ? { t: u.waktu + 300, cmd } : null; return true; }
let cekTolak = null;
function sektor(cx, cy, r1, r2, d0, sw) { const a = 3.2, [x1, y1] = titik(cx, cy, r2, d0 + a), [x2, y2] = titik(cx, cy, r2, d0 + sw - a), [x3, y3] = titik(cx, cy, r1, d0 + sw - a), [x4, y4] = titik(cx, cy, r1, d0 + a); return `M${x1} ${y1}A${r2} ${r2} 0 0 1 ${x2} ${y2}L${x3} ${y3}A${r1} ${r1} 0 0 0 ${x4} ${y4}Z`; }
const hero = () => `<div class="jdl"><div><b>AUTORA ${RK().toUpperCase()}</b><small>${motor() ? 'Cyber Halo • ESP32-C3 Motor' : 'Executive Champagne • Kabin Mobil'}</small></div><button class="gt" id="gantikend" aria-label="Pindah ke ${motor() ? 'mobil' : 'motor'}">${ik(motor() ? 'vehicle_motor' : 'vehicle_car')}</button></div>
<div class="hero"><img src="${CAHAYA[jenis].foto}" alt=""><div style="top:8px"><span class="pil" id="p-aman"></span><span class="pil" id="p-mesin"></span></div><div style="bottom:8px"><span class="pil" id="p-hub"></span><span style="display:flex;gap:4px"><span class="pil pol" id="p-aki" style="color:#10e88a"></span><span class="pil pol" id="p-rem" style="color:#e5c07b"></span></span></div></div>`;
const barAman = (n, s) => `<button class="kart aman" id="b-aman">${ik('security_system')}<span><b>KEAMANAN & SISTEM</b><small id="aman-isi">${s}</small></span><em>${n} fitur ›</em></button>`;
const dock = () => `<div class="dock"><span><b id="tgl"></b><small id="parkirteks">Lokasi Parkir</small></span><button class="kecil" id="parkir">${parkir ? 'Hapus lokasi' : 'Simpan parkir'}</button></div>`;
function kokpitMotor() {
  const c = [170, 98], ps = (r1, r2, d, s) => sektor(...c, r1, r2, d, s), t = (d, r) => titik(...c, r, d);
  const [ax, ay] = t(235, 73), [nx, ny] = t(305, 73), [fx, fy] = t(174, 101), [wx, wy] = t(6, 101);
  return `${hero()}<div class="kokpit"><div class="sek">KONTROL UTAMA</div><svg id="halo" viewBox="0 0 340 176"><defs><linearGradient id="sy1"><stop offset="0" stop-color="#173147" stop-opacity="0"/><stop offset="1" stop-color="#1d4260"/></linearGradient><linearGradient id="sy2" x1="1" x2="0"><stop offset="0" stop-color="#173147" stop-opacity="0"/><stop offset="1" stop-color="#1d4260"/></linearGradient><linearGradient id="sg1"><stop offset="0" stop-color="#7dd3fc" stop-opacity="0"/><stop offset="1" stop-color="#7dd3fc"/></linearGradient><linearGradient id="sg2" x1="1" x2="0"><stop offset="0" stop-color="#7dd3fc" stop-opacity="0"/><stop offset="1" stop-color="#7dd3fc"/></linearGradient><radialGradient id="dial" cy=".35"><stop offset="0" stop-color="#17303f"/><stop offset="1" stop-color="#050b12"/></radialGradient></defs>
<g role="button" tabindex="0" id="h-aman" aria-label="Mode Aman"><path d="${ps(58, 88, 206, 58)}" stroke-width="2" stroke-linejoin="round"/>${ikG('motor_antitheft', ax, ay, 20)}<text x="4" y="18">MODE AMAN</text></g>
<g role="button" tabindex="0" id="h-siaga" aria-label="Mode Normal"><path d="${ps(58, 88, 276, 58)}" stroke-width="2" stroke-linejoin="round"/>${ikG('motor_ignition', nx, ny, 20)}<text x="336" y="18" text-anchor="end">MODE NORMAL</text></g>
<g role="button" tabindex="0" id="h-cari" aria-label="Cari Motor"><path d="${ps(58, 154, 150, 48)}" fill="url(#sy1)" stroke="url(#sg1)" stroke-width="1.6"/><g color="#00e5ff">${ikG('act_find_bike', fx, fy - 10, 21)}</g><text x="${fx - 4}" y="${fy + 16}" text-anchor="middle">CARI MOTOR</text></g>
<g role="button" tabindex="0" id="h-panas" aria-label="Panaskan"><path d="${ps(58, 154, -18, 48)}" fill="url(#sy2)" stroke="url(#sg2)" stroke-width="1.6"/><g color="#00e5ff" id="panas-ik">${ikG('quick_warmup', wx, wy - 10, 21)}</g><text x="${wx + 2}" y="${wy + 16}" text-anchor="middle" id="panas-t">PANASKAN</text></g>
<g role="button" tabindex="0" id="dial-m" aria-label="Kontak dan starter" style="touch-action:none"><circle cx="170" cy="98" r="50" fill="#0a1420" stroke="#475569" stroke-width="1.6"/><circle cx="170" cy="98" r="43" fill="url(#dial)"/><circle id="dc" cx="170" cy="98" r="42" fill="none" stroke-width="3.4"/><circle id="dtahan" cx="170" cy="98" r="47" fill="none" stroke="#00e676" stroke-width="4" stroke-linecap="round" pathLength="100" stroke-dasharray="0 200" transform="rotate(-90 170 98)"/><g id="dik1">${ikG('motor_start', 170, 88, 27)}</g><g id="dik2">${ikG('hud_power_off', 170, 88, 27)}</g><text id="dt" x="170" y="115" text-anchor="middle" style="font-weight:800"></text></g></svg>
<button class="kart auto" id="auto">${ik('act_autostart')}KEYLESS</button>${barAman(4, 'Getar, Senyap, Hemat Daya, Bengkel')}</div>${dock()}`;
}
const tk = (id, ikon, n, x = '') => `<button class="tk" id="${id}" ${x}>${ik(ikon)}<span>${n}</span></button>`;
function kokpitMobil() {
  let idx = ''; for (let i = 0; i < 60; i++) { const [a, b] = titik(67, 67, 57, i * 6), [c, d] = titik(67, 67, i % 15 ? i % 5 ? 54.5 : 52.5 : 50, i * 6); idx += `<path d="M${a} ${b}L${c} ${d}" stroke="#e5c07b" stroke-opacity="${i % 5 ? .45 : 1}" stroke-width="${i % 15 ? 1.1 : 2.2}"/>`; }
  const m = (s) => `style="--m:radial-gradient(circle 74px at ${s} 99.5%,#0000 98%,#000)"`, n = (s) => `style="--m:radial-gradient(circle 74px at ${s} .5%,#0000 98%,#000)"`, ka = 'calc(100% + 50px)', ki = '-50px';
  return `${hero()}<div class="kokpit"><div class="tele" id="tele"></div><div class="sek">AKSES CEPAT</div><div class="tiga">${tk('c-panas', 'quick_warmup', 'PANASKAN')}${tk('c-cari', 'car_siren', 'CARI MOBIL')}${tk('c-senyap', 'car_silent', 'SENYAP')}</div>
<div class="jam">${tk('c-kunci', 'car_lock', 'KUNCI PINTU', m(ka))}${tk('c-acc', 'car_climate', 'ACC / AUDIO', m(ki))}${tk('c-buka', 'car_unlock', 'BUKA PINTU', n(ka))}${tk('c-kontak', 'dial_contact', 'KONTAK', n(ki))}
<svg class="dial" id="dial-c" viewBox="0 0 134 134" role="button" tabindex="0" aria-label="Mesin, tekan dan tahan"><defs><radialGradient id="dl" cy=".3"><stop offset="0" stop-color="#2a251d"/><stop offset="1" stop-color="#09090b"/></radialGradient></defs><circle cx="67" cy="67" r="64" fill="#0d0c0b" stroke="#c59b5f" stroke-width="3"/>${idx}<circle cx="67" cy="67" r="46" fill="url(#dl)" stroke="#e5c07b" stroke-opacity=".6"/><circle id="dtahan" cx="67" cy="67" r="61" fill="none" stroke="#10e88a" stroke-width="4.5" stroke-linecap="round" pathLength="100" stroke-dasharray="0 200" transform="rotate(-90 67 67)"/><g id="dw">${ikG('car_start', 67, 50, 30)}</g><text id="dj" x="67" y="82">MESIN</text><text id="dt" x="67" y="96" style="font-size:9.5px;font-weight:700;fill:#c9bda6"></text></svg></div>
${barAman(2, 'Getar, Bengkel')}</div>${dock()}`;
}
const POTONG = [[0, 'Nonaktif'], [30, '30 detik'], [60, '1 menit'], [120, '2 menit'], [180, '3 menit']];
// Setelan keyless dan kunci: nama, keterangan, dan perintahnya sama dengan aplikasi (SettingsCarDeviceSection.kt)
const saklarHP = (id, ikon, n, k) => `<button class="jl" id="${id}" style="--ta:#10e88a" aria-pressed="false">${ik(ikon)}<span><b>${n}</b><small>${k}</small></span><i></i></button>`;
// Setelan dengan pilihan: baris hanya memuat nilai saat ini, pilihannya muncul di lembar bawah setelah diketuk
const barisPilih = (id, ikon, n) => `<button class="jl pil-l" id="${id}" aria-haspopup="dialog">${ik(ikon)}<span><b>${n}</b><small></small></span><i>›</i></button>`;
const opsi = (id, n, k, dipilih) => `<button class="jl opsi" id="${id}" aria-pressed="${!!dipilih}"><span><b>${n}</b>${k ? `<small>${k}</small>` : ''}</span><i>${dipilih ? '✓' : ''}</i></button>`;
const KEYLESS = [['Nonaktif', 'Motor hanya terbuka dan terkunci lewat aplikasi atau remote.'], ['Buka', 'Mendekat membuka kunci. Menjauh mengunci lagi.'], ['Buka & Nyalakan', 'Mendekat membuka kunci dan menyalakan mesin. Bila Anda sendiri yang mengunci, mesin tidak ikut menyala.']];
const tingkatKeyless = (s) => !s.dekat ? 0 : s.nyala ? 2 : 1, aksesRemote = (s) => !s.rfnp ? 0 : s.rfMin >= 65535 ? 2 : 1;
const teksJarak = (s) => { const m = Math.round(10 ** ((-58 - s.ambang) / 25)); return `Terbuka pada jarak kira-kira ${m < 1 ? 'kurang dari 1' : m} m (${s.ambang} dBm)`; };
// Jarak Buka dan uji standar samping hanya tampil bila Keyless aktif, sama seperti di aplikasi
const jarakBuka = (lanjut = '') => `<div id="k-lanjut">${barisPilih('b-jarak', 'set_jarak', 'Jarak Buka')}${lanjut}</div>`;
const keylessMotor = () => `<h3>Keyless Motor</h3>${barisPilih('b-keyless', 'set_keyless', 'Saat Anda Mendekat')}${jarakBuka(barisPilih('b-uji', 'set_mati_otomatis', 'Mesin Mati Otomatis'))}`;
const SAKLAR_MOBIL = [['m-dekat', 'proximity', 'dekat', 'set_keyless', 'Keyless Mobil', 'Membuka kunci saat ponsel mendekat dan mengunci saat menjauh'], ['m-rem', 'kunci_otomatis', 'kunciRem', 'set_kunci_rem', 'Kunci Otomatis Rem', 'Mengunci saat rem diinjak sesudah starter, membuka lagi saat mesin dimatikan'], ['m-acc', 'acc_tahan', 'accTahan', 'set_acc', 'ACC Tetap Hidup', 'Radio tetap hidup setelah mesin mati sampai pintu dibuka, paling lama 10 menit'], ['m-rt', 'buka_rem_tangan', 'bukaRT', 'set_rem_tangan', 'Buka Kunci Saat Rem Tangan', 'Rem tangan ditarik membuka kunci']];
const saklarMobil = (id) => { const [, , , i, n, k] = SAKLAR_MOBIL.find((x) => x[0] === id); return saklarHP(id, i, n, k); };
const fiturMobil = () => `<h3>Fitur kendaraan mobil</h3>${saklarMobil('m-dekat')}${jarakBuka()}${saklarMobil('m-rem')}${saklarMobil('m-acc')}`;
const UJI_STANDAR = ['Belum aktif. Ketuk untuk melakukan uji satu kali agar mesin dapat mati otomatis saat Anda tinggalkan.', 'Aktif. Saat Anda menjauh, motor berbunyi 5 detik lalu mesin mati, asalkan standar samping turun.', 'Sedang diuji. Jangan memutar gas atau menyentuh motor.', '', 'Mesin tidak mati saat diuji. Periksa sensor standar samping atau hubungi teknisi, lalu ketuk untuk menguji lagi.'];
const nilai = (id, t) => { const e = $(id); if (e) tulis(e.querySelector('small'), t); };
function lukisKeyless(s, on) {
  $('k-lanjut').hidden = !s.dekat; $('t-putus').hidden = on; const rf = $('t-rf'); rf.disabled = !on; kls(rf, 'on', s.rfOn); setel(rf, 'aria-pressed', !!s.rfOn); tulis(rf.querySelector('i'), s.rfOn ? 'ON' : 'OFF'); tulis(rf.querySelector('small'), s.rfOn ? `Diizinkan mengontrol ${RK().toLowerCase()}` : 'Diblokir sementara');
  nilai('b-jarak', teksJarak(s)); for (const b of document.querySelectorAll('.pil-l')) b.disabled = !on;
  if (!motor()) { for (const [id, , k] of SAKLAR_MOBIL) { const b = $(id); b.disabled = !on; kls(b, 'on', s[k]); setel(b, 'aria-pressed', !!s[k]); tulis(b.querySelector('i'), s[k] ? 'ON' : 'OFF'); } return; }
  nilai('b-keyless', KEYLESS[tingkatKeyless(s)][0]); nilai('b-uji', UJI_STANDAR[s.standarUji]); $('b-uji').disabled = !on || s.standarUji === 2;
}
// Pemberitahuan aplikasi untuk kejadian keyless, hanya bila ponsel masih tersambung saat kejadian terkirim
const KEJADIAN = { auto_on: 'Keyless: motor dinyalakan karena Anda mendekat', auto_off: 'Keyless: motor dimatikan dan dikunci karena Anda menjauh', leave_warn: 'Anda menjauh dan kontak motor masih menyala.', engine_left: 'Kontak motor masih menyala. Periksa motor Anda.', stand_ok: 'Uji berhasil. Mesin Mati Otomatis siap digunakan.', stand_fail: 'Mesin tidak mati saat diuji. Periksa sensor standar samping atau hubungi teknisi.' };
let kejLalu = null;
function kabarKeyless(s, on) {
  const kini = !on ? null : motor() ? String(s.kejNo) : s.src;
  if (kini !== null && kejLalu !== null && kini !== kejLalu) { const t = motor() ? KEJADIAN[s.kej] : s.src === 'door_open' && 'Pintu mobil masih terbuka, jadi mobil belum terkunci.'; if (t) { roti(t); rotiSampai += 2500; } }
  kejLalu = kini;
}
const HAL = {
  garasi: () => `<div class="hal"><h3>Garasi</h3><p>Kendaraan yang tersimpan di ponsel ini.</p>${['motor', 'mobil'].map((j) => `<button class="jl ${j === jenis ? 'on' : ''}" id="gr-${j}" style="--ta:var(--ak)">${ik('vehicle_' + (j === 'motor' ? 'motor' : 'car'))}<span><b>Autora ${j === 'motor' ? 'Motor' : 'Mobil'}</b><small>${j === 'motor' ? 'Modul V4.0' : 'Modul V4.3'}</small></span><i>${j === jenis ? 'Dipakai' : 'Pilih'}</i></button>`).join('')}</div>`,
  jaringan: () => '<div class="hal"><h3>Jaringan</h3><div class="jl" id="nj" style="--ta:#10e88a"><svg viewBox="0 0 24 24">' + LAMPU.bt[1] + '</svg><span><b>Bluetooth</b><small id="n-bt"></small></span><i id="n-st"></i></div><div class="jl">' + ik('net_wifi_ota') + '<span><b>Versi perangkat lunak</b><small id="n-ver"></small></span><i>Asli</i></div><p>Geser jarak ponsel di bawah gambar kendaraan untuk melihat koneksi putus dan tersambung lagi sendiri.</p><p><b>Sambungan otomatis.</b> Selalu aktif, juga saat aplikasi ditutup.</p></div>',
  // Urutan sama dengan aplikasi: Perangkat (keyless, remote), Keamanan (perlindungan, pinjam), lalu teknisi
  setelan: () => `<div class="hal"><p class="redup" id="t-putus">${RK()} belum terhubung. Setelan ${RK().toLowerCase()} baru bisa diubah setelah terhubung.</p>${motor() ? keylessMotor() : fiturMobil()}<h3>Remote</h3>${saklarHP('t-rf', 'set_remote', 'Remote Fisik', '')}${barisPilih('b-akses', 'set_remote_aman', 'Boleh tanpa ponsel')}<p id="t-roll"></p><h3>Perlindungan kendaraan</h3>${barisPilih('b-potong', 'set_potong', 'Matikan Mesin Saat Dirampas')}${barisPilih('b-pin', 'set_pin', `PIN Darurat Tombol ${motor() ? 'Starter' : 'Start'}`)}${motor() ? '' : `<button class="jl" id="t-rs" style="--ta:#10e88a">${ik('set_start_jauh')}<span><b>Start Jarak Jauh</b><small>Matikan untuk mobil manual tanpa sensor netral</small></span><i></i></button>`}<h3>Pinjam kendaraan</h3>${barisPilih('b-pinjam', 'set_pinjam', 'Mode Peminjaman')}<button class="kecil" id="t-kembali" hidden>Sudah kembali</button>${barisPilih('b-tamu', 'set_tamu', 'PIN Tamu')}${motor() ? '' : `<h3>Teknisi & Diagnostik</h3>${saklarMobil('m-rt')}`}</div>`,
  panduan: () => `<div class="hal"><h3>Panduan singkat</h3><p><b>Tombol tengah.</b> ${motor() ? 'Klik sekali untuk kontak ON, tahan untuk starter sampai mesin hidup, klik lagi untuk kontak OFF.' : 'Tahan MESIN 1 detik untuk menghidupkan, tahan lagi untuk mematikan. Rem tangan harus aktif.'}</p><p><b>${motor() ? 'Mode Aman.' : 'Kunci Pintu.'}</b> ${motor() ? 'Mengunci starter dan menyalakan alarm.' : 'Mengunci pintu dan menyiagakan alarm.'}</p><p><b>Ponsel mati.</b> Pakai remote. Bila memilih Wajib dengan ponsel: ${motor() ? 'tahan starter 4 detik, lalu ketuk PIN 2-3-1-4. Jeda sebentar di antara digit.' : 'injak rem dan tahan tombol start 3 detik, lepas, lalu ketuk PIN 2-3-1-4. Jeda sebentar di antara digit.'}</p><p><b>Meminjamkan.</b> Nyalakan Mode Peminjaman di Setelan, lalu beri remote atau PIN Tamu.</p></div>`,
};
const TUTUP = '<button class="kecil" id="q-tutup">Tutup</button>', NAMA_LEMBAR = { aman: 'Keamanan dan sistem', panas: 'Pemanas mesin', penuh: 'Aktifkan Buka dan Nyalakan', uji: 'Uji Standar Samping', keyless: 'Saat Anda Mendekat', jarak: 'Jarak Buka', akses: 'Boleh tanpa ponsel', potong: 'Matikan Mesin Saat Dirampas', pin: 'PIN Darurat', pinjam: 'Mode Peminjaman', tamu: 'PIN Tamu' };
const LEMBAR = {
  keyless: () => `<h3>Saat Anda Mendekat</h3>${KEYLESS.map(([n, k], i) => opsi('k-' + i, n, k, i === tingkatKeyless(u.s))).join('')}${TUTUP}`,
  jarak: () => `<h3>Jarak Buka</h3><p class="redup">Berdiri di titik kendaraan harus terbuka sambil membawa ponsel, lalu ketuk Kalibrasi. Bila masih kurang pas, geser sedikit dengan Lebih Dekat atau Lebih Jauh.</p><p id="k-jarak">${teksJarak(u.s)}</p><button class="kecil" id="k-kal">Kalibrasi</button><div class="baris"><button class="kecil" id="k-dekat">Lebih Dekat</button><button class="kecil" id="k-jauh">Lebih Jauh</button></div>${TUTUP}`,
  akses: () => { const a = aksesRemote(u.s); return `<h3>Boleh tanpa ponsel</h3>${opsi('rfm-2', 'Tanpa ponsel, selalu', `Remote menggantikan ponsel: membuka, menghidupkan, dan dibawa jalan. Siapa pun yang memegang remote bisa membawa ${RK().toLowerCase()}.`, a === 2)}${opsi('rfm-1', 'Tanpa ponsel, 6 jam', 'Sesudah itu kembali ke Wajib dengan ponsel.')}${opsi('rfm-0', 'Wajib dengan ponsel', 'Paling aman. Tombol Buka dan Mesin hanya bekerja saat ponsel Anda dekat. Bila ponsel mati, masukkan PIN Darurat.', a === 0)}${TUTUP}`; },
  potong: () => `<h3>Matikan Mesin Saat Dirampas</h3><p class="redup">${motor() ? 'Bila ponsel Anda hilang: sirene menyala, lalu mesin mati walau motor masih melaju.' : 'Bila pintu dibuka lalu ponsel Anda hilang: 30 detik peringatan, sirene, lalu mesin mati walau mobil masih melaju.'}</p><p class="awas">Bila sirene berbunyi saat Anda sendiri yang berkendara, segera menepi. Hubungkan ponsel, atau ${motor() ? 'matikan kontak' : 'tarik rem tangan, matikan mesin,'} dan masukkan PIN Darurat.</p>${POTONG.map(([d, n]) => opsi('po-' + d, d ? `${n} setelah sirene` : n, '', u.s.potong === d)).join('')}${TUTUP}`,
  pin: () => `<h3>PIN Darurat</h3><p class="redup">PIN contoh pemilik: 2-3-1-4. Dipakai saat ponsel mati. ${motor() ? 'Tahan tombol starter 4 detik, lalu ketuk PIN.' : 'Injak rem dan tahan tombol start 3 detik, lepas rem, lalu ketuk PIN.'}</p>${TUTUP}`,
  pinjam: () => `<h3>Mode Peminjaman</h3><p class="redup">Nyalakan sebelum orang lain membawa ${RK().toLowerCase()} Anda, supaya sirene tidak berbunyi dan mesin tidak mati di jalan. Tidak perlu bila peminjam memakai PIN Tamu.</p>${[[6, '6 jam'], [24, '1 hari'], [72, '3 hari']].map(([h, n]) => opsi('pj-' + h, `Pinjamkan ${n}`)).join('')}${TUTUP}`,
  tamu: () => `<h3>PIN Tamu</h3><p class="redup">Untuk meminjamkan kendaraan tanpa memberi tahu PIN Anda. PIN hangus sendiri.</p><button class="kecil" id="t-buat">${u.s.tamu ? 'Ganti' : 'Buat'} PIN Tamu 4-1-2-3, 6 jam</button>${u.s.tamu ? '<button class="kecil" id="t-cabut">Cabut</button>' : ''}${TUTUP}`,
  penuh: () => '<h3>Aktifkan Buka & Nyalakan?</h3><p class="redup">Mesin menyala sendiri saat Anda kembali ke motor. Motor yang Anda kunci sendiri hanya terbuka, mesinnya tidak ikut menyala.</p><p class="redup">Pakai hanya untuk motor matic, atau motor manual yang switch netralnya terpasang. Jangan dipakai di garasi tertutup karena gas buangnya beracun.</p><button class="kecil" id="k-ya">Aktifkan</button><button class="kecil" id="q-tutup">Batal</button>',
  uji: () => `<h3>Uji Standar Samping</h3><p class="redup">1. Parkir di tempat terbuka dengan gigi netral.<br>2. Turunkan standar samping, lalu nyalakan mesin dari aplikasi.<br>3. Tunggu sampai mesin langsam, lalu ketuk Mulai dalam 3 menit setelah mesin menyala.</p><p class="redup">Mesin seharusnya langsung mati. Jangan putar gas atau menyentuh motor selama kira-kira 15 detik.${u.s.kontakFw ? '' : ' <b>Kontak masih mati. Nyalakan mesin dulu.</b>'}</p><button class="kecil" id="k-uji-ya" ${u.s.kontakFw ? '' : 'disabled'}>Mulai</button><button class="kecil" id="q-tutup">Batal</button>`,
  aman: () => {
    const s = u.s, b = (id, ikon, n, k, on, w, l) => `<button class="jl ${on ? 'on' : ''}" id="${id}" style="--ta:${w}">${ik(ikon)}<span><b>${n}</b><small>${k}</small></span><i>${l || (on ? 'ON' : 'OFF')}</i></button>`;
    const getar = b('q-getar', 'act_shock', 'Sensor Getar', s.getar ? 'Aktif memantau guncangan saat Mode Aman' : 'Nonaktif sementara', s.getar, '#ff5a52'), umum = [b('q-senyap', 'act_silent', 'Mode Senyap', s.senyap ? 'Tanpa bunyi konfirmasi buzzer/sirene' : 'Bunyi konfirmasi normal', s.senyap, '#00d2ff')], akhir = [b('q-bengkel', 'util_workshop', 'Mode Bengkel', s.bengkel ? 'Aktif, alarm dinonaktifkan saat servis' : 'Nonaktif', s.bengkel, '#facc15')];
    return `<h3>Keamanan & Sistem ${RK()}</h3>` + (motor() ? [getar, ...umum, ...akhir] : [s.tamper ? `<div class="jl on" style="--ta:#ff5a52">${ik('dial_contact')}<span><b>Kontak Paksa Terdeteksi!</b><small>Alarm dan pemutus mesin aktif.</small></span><i>BAHAYA</i></div>` : '', getar, ...akhir]).join('') + '<button class="kecil" id="q-tutup">Tutup</button>';
  },
  panas: () => `<h3>Pemanas Mesin Otomatis</h3><p class="redup">${!motor() ? 'Mesin hidup lalu mati sendiri saat waktu selesai. Rem tangan harus aktif.' : u.s.standarUji === 1 ? 'Turunkan standar samping agar mesin mati saat waktu selesai.' : 'Uji Standar Samping belum lulus, jadi mesin mungkin tetap menyala setelah waktu selesai.'}</p><div class="baris">${[1, 2, 3, 5].map((m) => `<button class="kecil" id="pm-${m}">${m} menit</button>`).join('')}</div><button class="kecil" id="q-tutup">Batal</button>`,
};
function bukaLembar(n) { batal(); if (!u.link) { roti(`${RK()} belum terhubung`); return; } lembar = n; lukisLembar(true); }
let isiLembar = '';
function lukisLembar(paksa) {
  const L = $('lembar'); if (L.hidden !== !lembar) L.hidden = !lembar; if (!lembar) { isiLembar = ''; return; }
  const h = LEMBAR[lembar](); if (h === isiLembar && !paksa) return; const fokus = document.activeElement?.id; isiLembar = h; L.innerHTML = `<div role="dialog" aria-label="${NAMA_LEMBAR[lembar]}">${h}</div>`;
  const s = u.s, a = (id, f) => { const e = $(id); if (e) klik(e, f); }, sk = (id, k, v, n) => a(id, () => kirim(`fitur/${k}/${v ? 'off' : 'on'}`, `${n} ${v ? 'OFF' : 'ON'}`));
  a('k-ya', () => { lembar = null; kirim('fitur/keyless/penuh', 'Keyless Buka dan Nyalakan'); });
  a('k-uji-ya', () => { lembar = null; if (kirim('fitur/standar/uji', 'Uji Standar Samping')) cekTolak = { t: u.waktu + 300, uji: true }; });
  const pilih = (id, kini, f) => a(id, () => { lembar = null; if (!kini) f(); });
  const tk = tingkatKeyless(s), ar = aksesRemote(s);
  pilih('k-0', tk === 0, () => kirim('fitur/proximity/off', 'Keyless OFF')); pilih('k-1', tk === 1, () => kirim('fitur/keyless/buka', 'Keyless Buka')); pilih('k-2', tk === 2, () => bukaLembar('penuh'));
  a('k-dekat', () => kirim('fitur/proximity/dekat', 'Jarak Lebih Dekat')); a('k-jauh', () => kirim('fitur/proximity/jauh', 'Jarak Lebih Jauh')); a('k-kal', () => kirim('fitur/proximity/kalibrasi', 'Kalibrasi Jarak'));
  for (const [d, n] of POTONG) pilih('po-' + d, s.potong === d, () => kirim(`fitur/cutoff_begal/${d}`, d ? `Mesin mati ${n} setelah sirene` : 'Matikan mesin otomatis: Nonaktif'));
  pilih('rfm-0', ar === 0, () => kirim('fitur/rf_tanpa_hp/off', 'Remote wajib dengan ponsel')); pilih('rfm-1', false, () => kirim('fitur/rf_tanpa_hp/on/6', 'Remote tanpa ponsel, 6 jam')); pilih('rfm-2', ar === 2, () => kirim('fitur/rf_tanpa_hp/selalu', 'Remote tanpa ponsel, selalu'));
  for (const [h, n] of [[6, '6 jam'], [24, '1 hari'], [72, '3 hari']]) pilih('pj-' + h, false, () => kirim('fitur/pinjam/' + h, `Mode Peminjaman, ${n}`));
  pilih('t-buat', false, () => kirim('fitur/pin_tamu/set/4123/6', 'PIN Tamu dibuat')); pilih('t-cabut', false, () => kirim('fitur/pin_tamu/off', 'PIN Tamu dicabut'));
  a('q-tutup', () => { lembar = null; }); sk('q-getar', 'getar', s.getar, 'Sensor Getar'); sk('q-senyap', 'senyap', s.senyap, 'Mode Senyap'); sk('q-bengkel', 'bengkel', s.bengkel, 'Mode Bengkel');
  for (const m of [1, 2, 3, 5]) a('pm-' + m, () => { if (kirim(`mesin/pemanasan/${m * 60}`, `Panaskan ${m} menit`)) lembar = null; });
  if (fokus && $(fokus)) $(fokus).focus({ preventScroll: true });
}
let mTahan = 0, mTimer = 0, mLama = 2400;
function dialMotor(d) {
  let mode = '';
  tahan(d, () => {
    batal(); const s = u.s; mode = !s.kontakFw ? 'on' : s.mesinFw ? 'off' : 'siap';
    if (mode === 'siap' && u.link) mTimer = setTimeout(() => { mode = 'putar'; mLama = 2400; mTahan = performance.now(); kirim('starter/tekan', 'Starter (Tekan)'); }, 260);
  }, () => {
    clearTimeout(mTimer); mTahan = 0;
    if (mode === 'putar') { u.perintah('starter/lepas'); return; }
    mode === 'on' ? kirim('kontak/on', 'Kontak Motor ON') : kirim('kontak/off', 'Kontak Motor OFF');
  });
}
// Sama seperti tombol 4 remote: tahan 1 detik untuk menghidupkan dari kontak mati, tahan lagi untuk mematikan
function dialMobil(d) {
  let putar = false;
  tahan(d, () => {
    batal(); if (!u.link) { roti('Mobil belum terhubung'); return; }
    const { kontakFw, mesinFw } = u.s; putar = kontakFw && !mesinFw; mLama = putar ? 2400 : 1000; mTahan = performance.now();
    if (putar) { kirim('starter/tekan', 'Starter (Tekan)'); return; }
    mTimer = setTimeout(() => { mTahan = 0; mesinFw ? kirim('mesin/stop', 'Matikan Mesin Mobil') : kirim('mesin/start', 'Nyalakan Mesin Mobil'); }, 1000);
  }, () => { clearTimeout(mTimer); mTahan = 0; if (putar) { putar = false; u.perintah('starter/lepas'); } });
}
function buatHP() {
  kunciGambar = '';
  const nav = [['kokpit', 'Kokpit'], ['garasi', RK()], ['jaringan', 'Jaringan'], ['setelan', 'Setelan'], ['panduan', 'Panduan']], gb = { kokpit: '<path fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" d="M5 18a9 9 0 1 1 14 0M12 13l4-5"/><circle cx="12" cy="14" r="2" fill="currentColor"/>', setelan: '<path fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" d="M4 7h9m5 0h2M4 17h2m5 0h9"/><circle cx="15.5" cy="7" r="2.3" fill="none" stroke="currentColor" stroke-width="2"/><circle cx="8.500" cy="17" r="2.3" fill="none" stroke="currentColor" stroke-width="2"/>', panduan: '<path fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round" d="M12 6q-4-3-9-2v14q5-1 9 2 4-3 9-2V4q-5-1-9 2zm0 0v14"/>' };
  $('nav').innerHTML = nav.map(([k, n]) => `<button id="t-${k}" ${k === tab ? 'aria-current="page"' : ''}><svg viewBox="0 0 24 24" aria-hidden="true">${gb[k] || IKON[k === 'garasi' ? 'vehicle_' + (motor() ? 'motor' : 'car') : 'net_wifi_ota'][1]}</svg>${n}</button>`).join('');
  for (const [k] of nav) $('t-' + k).onclick = () => { tab = k; lembar = null; buatHP(); };
  $('muka').innerHTML = tab === 'kokpit' ? (motor() ? kokpitMotor() : kokpitMobil()) : HAL[tab](); $('muka').scrollTop = 0;
  const a = (id, f) => { const e = $(id); if (e) klik(e, f); };
  a('gantikend', () => mulai(motor() ? 'mobil' : 'motor')); a('gr-motor', () => mulai('motor')); a('gr-mobil', () => mulai('mobil'));
  a('b-aman', () => bukaLembar('aman')); a('parkir', () => { parkir = parkir ? null : new Date(); roti(parkir ? 'Lokasi parkir tersimpan' : 'Lokasi parkir dihapus'); buatHP(); });
  if (tab === 'kokpit') {
    if (motor()) {
      a('h-aman', () => kirim('keamanan/aman', 'Mode Aman')); a('h-siaga', () => kirim('keamanan/normal', 'Mode Normal')); a('h-cari', () => kirim('pencarian/bunyi', 'Cari Motor'));
      a('h-panas', () => u.s.panas ? kirim('mesin/pemanasan/batal', 'Batal Pemanasan') : bukaLembar('panas')); a('auto', () => kirim(`fitur/proximity/${u.s.dekat ? 'off' : 'on'}`, `Keyless ${u.s.dekat ? 'OFF' : 'ON'}`)); dialMotor($('dial-m'));
    } else {
      a('c-panas', () => u.s.panas ? kirim('mesin/pemanasan/batal', 'Batal Pemanasan Mobil') : bukaLembar('panas')); a('c-cari', () => u.s.alarm || u.s.remBunyi ? kirim('pencarian/sirine/off', 'Hentikan Alarm') : kirim('pencarian/bunyi', 'Cari Mobil')); a('c-senyap', () => kirim(`fitur/senyap/${u.s.senyap ? 'off' : 'on'}`, `Senyap Mobil ${u.s.senyap ? 'OFF' : 'ON'}`));
      a('c-kunci', () => kirim('pintu/kunci', 'Kunci Pintu')); a('c-buka', () => kirim('pintu/buka', 'Buka Pintu')); a('c-acc', () => u.s.acc ? kirim('ac/off', 'AC & Audio OFF') : kirim('ac/on', 'AC & Audio ON')); a('c-kontak', () => u.s.kontakFw ? kirim('kontak/off', 'Kontak Mobil OFF') : kirim('kontak/on', 'Kontak Mobil ON')); dialMobil($('dial-c'));
    }
  }
  for (const n of ['keyless', 'jarak', 'uji', 'akses', 'potong', 'pin', 'pinjam', 'tamu']) a('b-' + n, () => { if (n !== 'pinjam' || !u.s.pinjam) bukaLembar(n); });
  for (const [id, p, k, , n] of SAKLAR_MOBIL) a(id, () => kirim(`fitur/${p}/${u.s[k] ? 'off' : 'on'}`, `${n} ${u.s[k] ? 'OFF' : 'ON'}`));
  a('t-rf', () => kirim(`fitur/remote_rf/${u.s.rfOn ? 'off' : 'on'}`, `Remote Fisik ${u.s.rfOn ? 'OFF' : 'ON'}`));
  a('t-kembali', () => kirim('fitur/pinjam/0', 'Peminjaman selesai')); a('t-rs', () => kirim(`fitur/remote_start/${u.s.rs ? 'off' : 'on'}`, u.s.rs ? 'Matikan Start Jarak Jauh' : 'Izinkan Start Jarak Jauh'));
}
const sisaMnt = (m) => m >= 60 ? `${Math.floor(m / 60)} jam ${m % 60} menit` : `${m} menit`, mmss = (ms) => { const d = Math.max(0, Math.ceil(ms / 1000)); return `${Math.floor(d / 60)}:${String(d % 60).padStart(2, '0')}`; };
let sLama = null;
function lukisHP(sNyata) {
  // Aplikasi hanya tahu keadaan terakhir yang diterimanya selama tersambung
  if (u.link && sNyata.authed || !sLama) sLama = { s: { ...sNyata }, out: u.out, volt: u.volt, rt: u.remTangan, sir: u.sirine }; const { s, volt, rt, sir } = sLama, on = u.link;
  $('gelap').hidden = u.hpHidup; if (rotiSampai && performance.now() > rotiSampai) { $('roti').hidden = true; rotiSampai = 0; }
  const kini = new Date(); tulis($('jam'), kini.toLocaleTimeString('id-ID', { hour: '2-digit', minute: '2-digit' }).replace(':', '.')); const bk = on ? 'BT  82%' : '82%'; tulis($('barkanan'), bk);
  kls($('layar'), 'lepas', !on); $('putus').hidden = on || tab !== 'kokpit'; tulis($('putus'), `${RK()} belum terhubung`);
  kabarKeyless(s, on);
  if (cekTolak?.uji && u.waktu >= cekTolak.t) { if (s.standarUji !== 2) { roti('Uji ditolak perangkat. Mesin harus hidup dan motor tidak terkunci.'); rotiSampai += 2500; } cekTolak = null; }
  if (cekTolak && u.waktu >= cekTolak.t) { if (s.tolak && !(cekTolak.cmd === 'keamanan/aman' && s.aman)) { roti(s.tolak); rotiSampai += 2500; } cekTolak = null; }
  if (!s.alarm) tutupBanner = false; $('banner').hidden = !(on && s.alarm && !tutupBanner);
  if (!$('banner').hidden) tulis($('isibanner'), { vibration: 'Getaran terdeteksi pada kendaraan.', tamper_ig1: 'Kontak dipaksa hidup dari luar perangkat.' }[s.alasan] || 'Ada upaya akses ke kendaraan.');
  if (!on && lembar) lembar = null; lukisLembar();
  if (tab === 'jaringan') { tulis($('n-bt'), on ? `Tersambung, sinyal ${s.ble} dBm` : 'Mencari kendaraan…'); tulis($('n-st'), on ? 'Terhubung' : 'Putus'); kls($('nj'), 'on', on); tulis($('n-ver'), `${RK()} ${s.ver}`); }
  if (tab === 'setelan') { lukisKeyless(s, on); nilai('b-potong', s.potong ? `${POTONG.find(([d]) => d === s.potong)?.[1] || s.potong + ' detik'} setelah sirene` : 'Nonaktif'); nilai('b-pin', 'Aktif'); nilai('b-pinjam', s.pinjam ? `Aktif, selesai dalam ${sisaMnt(s.pinjam)}. Mesin tidak diputus saat Anda jauh.` : 'Nonaktif'); { const p = $('b-pinjam'); kls(p, 'on', s.pinjam); tulis(p.querySelector('i'), s.pinjam ? 'ON' : '›'); } $('t-kembali').hidden = !s.pinjam; $('t-kembali').disabled = !on; nilai('b-tamu', s.tamu ? `Aktif, hangus dalam ${sisaMnt(s.tamu)}` : 'Belum dibuat'); tulis($('t-roll'), `Remote terenkripsi terdaftar: ${s.roll} dari 2.`); nilai('b-akses', ['Wajib dengan ponsel', `Tanpa ponsel, sisa ${sisaMnt(s.rfMin)}`, 'Tanpa ponsel, selalu'][aksesRemote(s)]); const q = $('t-rs'); if (q) { kls(q, 'on', s.rs); tulis(q.querySelector('i'), s.rs ? 'ON' : 'OFF'); } }
  if (tab !== 'kokpit') return;
  const hidup = s.kontakFw || s.mesinFw, P = (id, t, w) => { const e = $(id); tulis(e, t); if (e.style.color !== w) e.style.color = w; };
  P('p-aman', s.bengkel ? 'MODE BENGKEL' : !motor() && s.terkunci ? 'PINTU TERKUNCI' : s.aman ? 'MODE AMAN AKTIF' : 'SISTEM SIAGA', s.bengkel ? 'rgb(250, 204, 21)' : s.aman || s.terkunci ? 'rgb(0, 210, 255)' : 'rgb(16, 232, 138)');
  P('p-mesin', hidup ? 'MESIN HIDUP' : 'MESIN MATI • AMAN', hidup ? 'rgb(16, 232, 138)' : 'rgb(255, 122, 108)'); P('p-hub', on ? 'TERHUBUNG' : 'TERPUTUS', on ? 'rgb(16, 232, 138)' : 'rgb(255, 122, 108)');
  tulis($('p-aki'), `AKI ${volt.toFixed(1)}V`); $('p-rem').hidden = motor(); tulis($('p-rem'), rt ? 'REM TANGAN' : 'REM LEPAS');
  tulis($('tgl'), kini.toLocaleDateString('id-ID', { weekday: 'long', day: 'numeric', month: 'long' })); tulis($('parkirteks'), parkir ? `Parkir disimpan ${parkir.toLocaleTimeString('id-ID', { hour: '2-digit', minute: '2-digit' })}` : 'Lokasi Parkir');
  const pil = [s.bengkel && 'BENGKEL', s.pinjam && 'DIPINJAMKAN', s.senyap && 'SENYAP', !s.rfOn && 'RF OFF'].filter(Boolean).join(' • '); tulis($('aman-isi'), pil || (motor() ? 'Getar, Senyap, RF, Bengkel' : 'Getar, Remote, Bengkel'));
  const isiTahan = mTahan ? Math.min(100, 8 + (performance.now() - mTahan) / mLama * 92) : 0; setel($('dtahan'), 'stroke-dasharray', `${isiTahan.toFixed(1)} 200`); setel($('dtahan'), 'opacity', mTahan ? 1 : 0);
  if (motor()) {
    const arc = (id, a, w) => { const g = $(id), p = g.firstElementChild; setel(p, 'fill', a ? w + '55' : '#101f2e'); setel(p, 'stroke', a ? w : '#334e68'); setel(g, 'color', a ? w : '#94a3b8'); const t = g.lastElementChild; if (t.style.fill !== (a ? w : '')) t.style.fill = a ? w : ''; };
    if (kunciGambar !== `${s.aman}`) { kunciGambar = `${s.aman}`; arc('h-aman', s.aman, '#00e5ff'); arc('h-siaga', !s.aman, '#10e88a'); }
    const st = mTahan ? 3 : !s.kontakFw ? 0 : s.mesinFw ? 2 : 1, w = ['#ff8a2b', '#ffb020', '#ff5252', '#10e88a'][st];
    setel($('dc'), 'stroke', w); tulis($('dt'), ['KONTAK ON', 'STARTER', 'KONTAK OFF', 'STARTER…'][st]); setel($('dik1'), 'color', st === 0 ? '#00e5ff' : w); setel($('dik2'), 'color', w); setel($('dik1'), 'display', st === 2 ? 'none' : ''); setel($('dik2'), 'display', st === 2 ? '' : 'none');
    kls($('auto'), 'on', s.dekat); tulis($('panas-t'), s.panas ? mmss(s.panas) : 'PANASKAN'); setel($('panas-ik'), 'color', s.panas ? '#ff9800' : '#00e5ff');
  } else {
    const T = (id, a, n, w) => { const e = $(id); kls(e, 'on', a); if (n) tulis(e.lastElementChild, n); if (w && e.style.getPropertyValue('--ta') !== w) e.style.setProperty('--ta', w); }, bunyi = s.alarm || s.remBunyi;
    T('c-panas', s.panas, s.panas ? mmss(s.panas) : 'PANASKAN'); T('c-cari', bunyi, bunyi ? 'HENTIKAN' : 'CARI MOBIL', bunyi ? '#f43f5e' : '#e5c07b'); T('c-senyap', s.senyap); T('c-kunci', s.terkunci); T('c-buka', !s.terkunci, '', '#10b981'); T('c-acc', s.acc); T('c-kontak', s.kontakFw);
    const w = mTahan ? '#10e88a' : s.kontakFw ? '#c59b5f' : '#e5c07b'; setel($('dw'), 'color', w); const siap = s.kontakFw && !s.mesinFw; tulis($('dj'), siap ? 'STARTER' : 'MESIN'); tulis($('dt'), siap ? mTahan ? 'MEMUTAR…' : 'TEKAN & TAHAN' : s.mesinFw ? 'TAHAN: MATI' : 'TAHAN: NYALA');
    const tl = [s.tamper && ['KONTAK PAKSA!', '#ff7a6c'], s.begal && [`HIJACK T${s.begal}`, '#ff7a6c'], !s.immo && s.aman && ['IMMO AKTIF', '#ffb35c'], s.hazard && ['HAZARD AKTIF', '#ffb35c'], rt && ['REM TANGAN', '#10e88a']].filter(Boolean).slice(0, 3).map(([t, c]) => `<span class="pil" style="color:${c}">${t}</span>`).join(''); if ($('tele').dataset.h !== tl) { $('tele').dataset.h = tl; $('tele').innerHTML = tl; }
  }
}

// ---------- jalannya simulasi ----------
function mulai(j) {
  jenis = j; uji = null; antre = []; u = new Kendaraan(j, modul[j]); PapanTampilan.pasang(u, j); logN = -1; kec = 0; rpm = 0; lembar = null; sLama = null; kunciGambar = ''; mTahan = 0; cekTolak = null; parkir = null; tutupBanner = false; kejLalu = null;
  document.body.className = j; setel($('pilih-motor'), 'aria-pressed', motor()); setel($('pilih-mobil'), 'aria-pressed', !motor());
  buatAdegan(); buatDasbor(); buatFisik(); buatPapan(); buatRemote(); buatHP(); daftar();
  $('juduluji').textContent = `Skenario ${j}`;
  $('teksket').textContent = motor() ? 'Motor siap dan ponsel pemilik tersambung. Putar kunci ke ON lalu tahan STARTER, atau pakai layar ponsel.' : 'Mobil siap dan ponsel pemilik tersambung. Putar kunci asli, atau injak rem lalu tekan ENGINE START.';
}
function daftar() {
  $('daftar').innerHTML = SKENARIO[jenis].map((s) => `<li><div><b>${s.nama}</b><small>${s.tanya}</small></div><div>${uji?.s === s ? '<span class="hasil">Berjalan…</span>' : `${s.id in hasil ? `<span class="hasil ${hasil[s.id] ? '' : 'gagal'}">${hasil[s.id] ? 'Ya, lulus' : 'Tidak, gagal'}</span> ` : ''}<button data-uji="${s.id}" id="uji-${s.id}" aria-label="Jalankan ${s.nama}">${s.id in hasil ? 'Ulangi' : 'Jalankan'}</button>`}</div></li>`).join('');
}
function jalankan(s) { const sisaAntre = antre; mulai(jenis); antre = sisaAntre; uji = { s, g: s.run(u) }; tunggu = 600; setJeda(false); daftar(); }
function langkahUji(ms) {
  if (!uji) return; tunggu -= ms;
  while (uji && tunggu <= 0) {
    const r = uji.g.next();
    if (!r.done) { tunggu += r.value; continue; }
    const s = uji.s; hasil[s.id] = !!r.value; uji = null; u.ket = ''; u.jalan = u.mesin ? u.jalan : 0;
    $('teksket').textContent = `${s.nama}: ${r.value ? 'lulus' : 'gagal'}. ${s.tanya} ${r.value ? 'Ya.' : 'Tidak.'}`;
    if (antre.length) jalankan(antre.shift()); else daftar();
  }
}
function setLaju(x) { laju = x; for (const b of document.querySelectorAll('[data-x]')) setel(b, 'aria-pressed', +b.dataset.x === x); }
function setJeda(x) { jeda = x; setel($('henti'), 'aria-pressed', x); }

function lukis(d) {
  const s = u.baca(), a = $('adegan'), m = motor(), o = u.out;
  if (u.jalan && !u.mesin) u.jalan = 0;
  // Kecepatan & putaran mesin hanya untuk tampilan; firmware tidak membacanya
  const dt = jeda ? 0 : d * Math.min(laju, 5) / 1000, tuju = u.jalan ? (m ? 45 : 60) : 0; kec += (tuju - kec) * Math.min(1, dt / (u.jalan ? 1.8 : .7)); if (kec < .4) kec = 0;
  const starter = !u.mesin && (u.starterRelay || u.asliStart), rt = u.mesin ? (m ? 1500 : 850) + kec * (m ? 95 : 34) : starter ? 280 : 0; rpm += (rt - rpm) * Math.min(1, dt / .18);
  kls(a, 'jalan', kec > 5 && !jeda); kls(a, 'getar', u.mesin && !jeda); kls(a, 'goyang', !!u.getar);
  setel($('bunyi'), 'opacity', u.sirine ? 1 : 0); setel($('sein'), 'opacity', u.sein ? 1 : 0);
  const pos = u.posisi, kontak = (pos === 'ON' || pos === 'START') && u.daya; setel($('lampu'), 'opacity', kontak ? (starter ? .35 : u.mesin ? 1 : .6) : 0); setel($('foto'), 'opacity', kontak ? 1 : .82);

  setel($('lcd'), 'opacity', kontak ? (starter ? .55 : 1) : .16); tulis($('kecteks'), String(Math.round(kec))); tulis($('voltteks'), kontak ? `${u.volt.toFixed(1)} V` : ''); tulis($('posteks'), u.daya ? pos : '');
  if (m) setel($('rpmbar'), 'stroke-dasharray', `${(rpm / 9000 * 100).toFixed(1)} 200`); else { setel($('jrpm'), 'transform', `rotate(${(140 + rpm / 8000 * 260).toFixed(1)} 98 96)`); setel($('jkec'), 'transform', `rotate(${(140 + kec / 200 * 260).toFixed(1)} 422 96)`); }
  const L = { kiri: u.sein, kanan: u.sein, mesin: kontak && !u.mesin, aki: kontak && !u.mesin, immo: u.daya && s.aman && Math.floor(u.waktu / 700) % 2 === 0, bt: u.link, rem: (kontak || pos === 'ACC') && u.remTangan, pintu: u.pintu && u.daya }; for (const k in L) { const e = $('l-' + k); if (e) kls(e, 'on', L[k]); }

  const pk = posKunci(), sd = `rotate(${SUDUT[pk]}deg)`; if ($('putar').style.transform !== sd) $('putar').style.transform = sd; for (const b of $('posisi').children) setel(b, 'aria-pressed', b.id === 'kk-' + pk);
  if (!m) { kls($('starter'), 'acc', (o & 3) && !u.mesin); kls($('starter'), 'run', u.mesin && u.daya); }
  for (const [k] of SAKLAR[jenis]) { setel($('s-' + k), 'aria-pressed', !!u[k]); const g = $('g-' + k), t = !u[k] ? 'none' : { rem: 'translateY(4px) scale(.94)', jalan: m ? 'rotate(-14deg)' : 'translateY(4px) scale(.94)', remTangan: 'rotate(-32deg)', pintu: 'scaleX(.55) skewY(16deg)' }[k]; if (g.style.transform !== t) g.style.transform = t; }
  const st = m ? posStandar() : 'naik'; $('s-jalan').disabled = !u.mesin || st !== 'naik'; $('s-jalan').title = !u.mesin ? 'Mesin belum hidup' : st !== 'naik' ? 'Naikkan standar dulu' : '';
  if (m) for (const [k] of STANDAR) setel($('st-' + k), 'aria-pressed', k === st);

  PAPAN[jenis].r.forEach((r, i) => { const n = o & r[6]; setel($('rl' + i), 'fill', n ? '#ff3b30' : '#0a2036'); setel($('r' + i).firstElementChild, 'fill', n ? '#2f8be6' : '#1b4c80'); });
  setel($('leddaya'), 'fill', !u.daya || u.bootSisa > 0 ? '#333' : u.link ? '#38bdf8' : '#ff3b30'); setel($('ledrf'), 'fill', u.rf || u.fob ? '#4dff9d' : '#1c5237'); tulis($('teksrelay'), !u.daya ? 'Modul tanpa daya' : `Relay aktif: ${PAPAN[jenis].r.filter((r) => o & r[6]).map((r) => r[4] === 'IMMO' ? 'IMMO' : r[5]).join(', ') || 'tidak ada'}`);
  kls($('foblama'), 'kirim', !!u.rf); kls($('fobroll'), 'kirim', !!u.fob); setel($('x-aki'), 'aria-pressed', !u.daya); if (!m) setel($('x-jumper'), 'aria-pressed', !!u.jumper);

  if (+$('jarak').value !== u.jarak) $('jarak').value = u.jarak; tulis($('nilaijarak'), !u.hpHidup ? 'Ponsel mati' : `Ponsel ${u.jarak} m, ${u.link ? 'tersambung' : 'terputus'}`);
  const r = [...(s.potongSisa > 0 && u.mesin ? [['Mesin mati dalam', mmss(s.potongSisa), 1]] : []), ['Mesin', u.mesin ? 'Hidup' : 'Mati'], ['Kontak', pos], ['Mode', !u.daya ? 'Tanpa daya' : s.begal ? 'Begal terdeteksi' : s.aman ? 'Terkunci' : 'Terbuka', s.begal], ['Sirene', u.sirine || (s.alarm && u.daya) ? 'Berbunyi' : 'Diam', u.sirine || (s.alarm && u.daya)]].map(([n, v, w]) => `<span>${n} <b class="${w ? 'awas' : ''}">${v}</b></span>`).join(''); if ($('ringkas').dataset.h !== r) { $('ringkas').dataset.h = r; $('ringkas').innerHTML = r; }
  if (u.ket) { tulis($('teksket'), u.ket); if (!uji) u.ket = ''; }
  lukisHP(s);
  const akhir = u.log[u.log.length - 1];
  if (akhir !== logN) { logN = akhir; const K = $('log'), bawah = K.scrollHeight - K.scrollTop - K.clientHeight < 40; K.replaceChildren(...u.log.slice(-120).map(([t, x, k]) => { const p = document.createElement('p'), w = document.createElement('time'), i = document.createElement('span'); w.textContent = `${(t / 1000).toFixed(1)} s`; i.textContent = x; p.className = k; p.append(w, i); return p; })); if (bawah) K.scrollTop = 1e6; }
  if (audio) { const w = audio.c.currentTime; audio.g.gain.setTargetAtTime(u.sirine && !jeda ? .06 : 0, w, .01); audio.mg.gain.setTargetAtTime(jeda ? 0 : u.mesin ? .05 : starter ? .07 : 0, w, .03); audio.mo.frequency.setTargetAtTime(u.mesin ? 26 + rpm / 55 : 19, w, .05); }
}
function bingkai(t) {
  const d = Math.min(t - lalu, 100); lalu = t;
  if (!jeda) { sisa += d * laju; while (sisa >= 20) { sisa -= 20; u.langkah(20); langkahUji(20); } }
  lukis(d); PapanTampilan.lukis(d); requestAnimationFrame(bingkai);
}
$('pilih-motor').onclick = () => mulai('motor'); $('pilih-mobil').onclick = () => mulai('mobil'); $('ulang').onclick = () => mulai(jenis); $('henti').onclick = () => setJeda(!jeda);
for (const b of document.querySelectorAll('[data-x]')) b.onclick = () => { setLaju(+b.dataset.x); setJeda(false); };
$('jarak').addEventListener('input', (e) => { batal(); u.jarak = +e.target.value; });
$('daya').onclick = $('nyala').onclick = () => { batal(); u.hpHidup = !u.hpHidup; u.say(u.hpHidup ? 'Ponsel pemilik dinyalakan' : 'Ponsel pemilik mati'); };
$('b-kunci').onclick = () => { tutupBanner = true; kirim('keamanan/aman', `Mode Aman${motor() ? '' : ' Mobil'}`); }; $('b-tutup').onclick = () => { tutupBanner = true; };
$('lembar').onclick = (e) => { if (e.target.id === 'lembar') lembar = null; }; addEventListener('keydown', (e) => { if (e.key === 'Escape') lembar = null; });
$('suara').onclick = () => { if (audio) { audio.c.close(); audio = null; } else { try { const c = new AudioContext(), bunyi = (t, f) => { const o = c.createOscillator(), g = c.createGain(); o.type = t; o.frequency.value = f; g.gain.value = 0; o.connect(g).connect(c.destination); o.start(); return [o, g]; }; const [, g] = bunyi('square', 1150), [mo, mg] = bunyi('sawtooth', 40); audio = { c, g, mo, mg }; } catch { audio = null; } } setel($('suara'), 'aria-pressed', !!audio); };
$('daftar').onclick = (e) => { const id = e.target.dataset?.uji; if (!id) return; antre = []; if (laju === 1) setLaju(5); jalankan(SKENARIO[jenis].find((s) => s.id === id)); $('panggung').scrollIntoView({ block: 'start', behavior: matchMedia('(prefers-reduced-motion:reduce)').matches ? 'auto' : 'smooth' }); };
$('semua').onclick = () => { setLaju(20); for (const s of SKENARIO[jenis]) delete hasil[s.id]; antre = SKENARIO[jenis].slice(1); jalankan(SKENARIO[jenis][0]); };

const biner = (b) => Uint8Array.from(atob(b), (c) => c.charCodeAt(0));
Promise.all([WebAssembly.compile(biner(FIRMWARE_MOTOR)), WebAssembly.compile(biner(FIRMWARE_MOBIL))]).then(([a, b]) => { modul.motor = a; modul.mobil = b; mulai('motor'); requestAnimationFrame((t) => { lalu = t; bingkai(t); }); }).catch((e) => { $('teksket').textContent = 'Firmware tidak bisa dimuat di browser ini: ' + e.message; });
}
