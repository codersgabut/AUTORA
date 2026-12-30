// Tampilan papan PCB: gambar papan, keterangan komponen, dan putar ulang rekaman. Hitungan listriknya ada di papan.js.
const PapanTampilan = (() => {
  const $ = (i) => document.getElementById(i), aman = (t) => String(t).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const tulis = (e, v) => { if (e.textContent !== v) e.textContent = v; }, setel = (e, k, v) => { v = String(v); if (e.getAttribute(k) !== v) e.setAttribute(k, v); };
  const volt = (v) => v === null || v === undefined ? 'tergantung kendaraan' : typeof v === 'string' ? v : `${(Math.abs(v) < .005 ? 0 : v).toFixed(2).replace('.', ',')} V`;
  const koma = (v, d = 1) => v.toFixed(d).replace('.', ',');
  const { RELAY, KEJADIAN } = PapanPCB;

  // ---------- fungsi komponen dalam bahasa sehari-hari ----------
  const DAYA = {
    F1: 'Sekring 2 A. Memutus daya modul bila ada arus berlebih.', D2: 'Dioda pengaman aki terbalik. Arus hanya bisa masuk, jadi aki yang salah pasang tidak merusak modul.', D1: 'Pemotong lonjakan tegangan. Mulai bekerja sekitar 20 V.',
    C1: 'Penyimpan daya 12 V. Menahan modul tetap hidup beberapa milidetik saat aki turun.', U2: 'Penurun tegangan 12 V menjadi 5,3 V.', D9: 'Dioda jalur balik untuk penurun tegangan.', L1: 'Kumparan penurun tegangan.', C8: 'Kapasitor bantu pensaklaran U2.', C9: 'Membuat tegangan 5 V naik perlahan saat menyala.', R11: 'Menentukan frekuensi kerja U2.',
    R12: 'Bersama R13 menentukan tegangan 5,3 V.', R13: 'Bersama R12 menentukan tegangan 5,3 V.', C2: 'Perata tegangan 12 V di dekat U2.', C2B: 'Penyaring gangguan 12 V.', C3A: 'Perata tegangan 5 V.', C3B: 'Perata tegangan 5 V.', C3C: 'Perata tegangan 5 V sesudah D7.', D7: 'Mencegah daya USB mengalir balik ke penurun tegangan.', C4: 'Penyaring gangguan 5 V.', JP1: 'Soket penerima remote 433 MHz.',
  };
  const FUNGSI = {
    motor: { ...DAYA, U1: 'Otak modul. Menjalankan firmware, Bluetooth, dan Wi-Fi.', U3: 'Penguat arus. Mengubah sinyal 3,3 V dari ESP32 menjadi arus koil relay.', C13: 'Penyaring gangguan 5 V.', SW2: 'Sensor getar. Kontaknya membuka saat motor digoyang.', U6: 'Pembanding sinyal getar. Keluarannya HIGH saat ada getaran.', R20: 'Membatasi rentang setelan getar.', RV1: 'Pemutar kepekaan sensor getar.', R14: 'Menarik jalur sensor getar ke 3,3 V.', C10: 'Menyaring getaran sangat singkat.', C11: 'Penyaring daya U6.', R16: 'Pembatas arus lampu getar.', D8: 'Lampu hijau, menyala saat ada getaran.',
      U4: 'Pemisah sinyal kunci kontak. 12 V dari kunci tidak pernah menyentuh ESP32.', R2: 'Pembatas arus masukan kunci kontak.', D4: 'Pengaman bila kabel kunci mendapat tegangan terbalik.', R3: 'Membuat sinyal kunci LOW saat kontak OFF.', C5: 'Penyaring sinyal kunci kontak.', R17: 'Pembagi tegangan aki, sisi atas.', R18: 'Pembagi tegangan aki, sisi bawah.', C12: 'Penyaring pembacaan aki.', D10: 'Pengaman pin pembaca aki.', R5: 'Menurunkan sinyal remote ke 3,3 V.', R6: 'Menurunkan sinyal remote ke 3,3 V.',
      D5: 'Menahan 12 V dari kabel tombol starter agar tidak masuk ke ESP32.', R19: 'Pembatas arus pin tombol starter.', R4: 'Membuat tombol starter terbaca HIGH saat dilepas.', C6: 'Penyaring sinyal tombol starter.', J_BAT: 'Kabel merah ke aki 12 V.', J_KON: 'Kabel putih, keluaran kontak ke ECU.', J_IGN: 'Kabel pink dari rumah kunci kontak.', J_GND: 'Kabel hitam ke massa.', J_BTN1: 'Kabel kuning dari tombol starter stang.', J_BEEP: 'Kabel toska ke sirine.', J_SEIN: 'Kabel cokelat ke lampu sein.', J_STD1: 'Kabel hijau ke switch standar samping.', J_STD2: 'Kabel hijau ke switch standar samping.', J_REM1: 'Kabel biru ke switch rem.', J_REM2: 'Kabel biru ke switch rem.', J_STRT1: 'Kabel oranye ke bendik starter.', J_STRT2: 'Kabel oranye ke bendik starter.' },
    mobil: { ...DAYA, U1: 'Otak modul. Menjalankan firmware, Bluetooth, dan Wi-Fi.', U3A: 'Pengingat 8 relay. Menerima perintah dari ESP32 lewat 3 kabel.', U3B: 'Penguat arus koil untuk 8 relay.', U9: 'Penjaga saat menyala. Menahan semua relay tetap mati sampai firmware siap.', R31: 'Bersama C14 menentukan lama penahanan relay saat menyala.', C14: 'Bersama R31 menentukan lama penahanan relay saat menyala.', D17: 'Mengosongkan C14 dengan cepat saat daya hilang.', C13: 'Penyaring daya U3A.', R23: 'Menahan jalur data tetap HIGH saat boot.', R24: 'Menahan jalur clock tetap HIGH saat boot.', R32: 'Menahan jalur latch tetap LOW saat boot.',
      Q1: 'Saklar immobilizer luar (IMMO CUT).', R33: 'Menahan Q1 tetap mati saat boot.', PTC1: 'Sekring pulih sendiri untuk keluaran immobilizer.', D11: 'Meredam lonjakan dari koil relay luar.', J_VIB: 'Soket sensor getar.', J_PWR: 'Soket daya dan keluaran utama.', J_CL: 'Soket kunci pintu.', J_SENS: 'Soket sensor: rem, pintu, rem tangan, sirine, immobilizer, dan kontak.', J_BTN: 'Soket tombol start.', SW1: 'Tombol reset.', R1: 'Pembatas arus lampu daya.', D3: 'Lampu hijau tanda modul berdaya.',
      U8: 'Pemisah sinyal kontak IG1.', D13: 'Pengaman kabel kontak dari tegangan terbalik.', R37: 'Pembatas arus masukan kontak.', R38: 'Membuat sinyal kontak HIGH saat OFF.', C17: 'Penyaring sinyal kontak.', U4: 'Pemisah sinyal pedal rem.', D8: 'Pengaman kabel rem dari tegangan terbalik.', R16: 'Pembatas arus masukan rem.', R17: 'Membuat sinyal rem HIGH saat dilepas.', R18: 'Pembatas arus pin rem.', C11: 'Penyaring sinyal rem.', U5: 'Pemisah sinyal pintu.', D15: 'Pengaman kabel pintu.', R25: 'Pembatas arus masukan pintu.', R26: 'Membuat sinyal pintu HIGH saat tertutup.', R27: 'Pembatas arus pin pintu.', C12: 'Penyaring sinyal pintu.',
      U7: 'Pemisah sinyal rem tangan.', D16: 'Pengaman kabel rem tangan.', R28: 'Pembatas arus masukan rem tangan.', R29: 'Membuat sinyal rem tangan HIGH saat dilepas.', R30: 'Pembatas arus pin rem tangan.', C16: 'Penyaring sinyal rem tangan.', R35: 'Pembagi tegangan aki, sisi atas.', R36: 'Pembagi tegangan aki, sisi bawah.', C15: 'Penyaring pembacaan aki.', D14: 'Pengaman pin pembaca aki.', D5: 'Menahan 12 V dari kabel tombol start agar tidak masuk ke ESP32.', R4: 'Membuat tombol start terbaca HIGH saat dilepas.', R5: 'Pembatas arus pin tombol start.', C5: 'Penyaring sinyal tombol start.', R14: 'Menurunkan sinyal remote ke 3,3 V.', R15: 'Menurunkan sinyal remote ke 3,3 V.', C10: 'Penyaring sinyal remote.', R2: 'Pembatas arus pin sensor getar.', C6: 'Penyaring sinyal getar.' },
  };
  const NAMA = { GND: 'Massa', B_PLUS: 'Aki langsung', '+12V_F': 'Aki sesudah sekring', '+12V': '12 V modul', '+5V_BUCK': '5,3 V', '+5V': '5 V', '+3V3': '3,3 V', BATT_ADC: 'Pembaca aki', VBAT_ADC: 'Pembaca aki', A0_IN: 'Tombol starter', IGN_SENSE: 'Kunci kontak', IGN_SENS: 'Kontak IG1', IGN_IN: 'Kabel kunci kontak', IGN_SENSE_IN: 'Kabel IG1', VIB: 'Getaran', VIB_IN: 'Getaran', RF_DATA: 'Data remote', RF_OUT: 'Data remote (asli)', RF_IN: 'Data remote (asli)', BTN_SENS: 'Tombol start', REM_SENS: 'Pedal rem', DOOR_SENS: 'Pintu', HBK_IN: 'Rem tangan', REM_IN: 'Kabel rem', DOOR_IN: 'Kabel pintu', HBK_IN_EXT: 'Kabel rem tangan', SR_DATA: 'Data relay', SR_CLK: 'Clock relay', SR_LATCH: 'Latch relay', SR_OE: 'Penahan relay', SR_OE_RC: 'Waktu tunda relay', IMMO_DRV: 'Perintah immobilizer', IMMO_CUT_OUT: 'Kabel immobilizer', RESET_BTN: 'Tombol reset', STR_BTN: 'Kabel tombol starter', VIB_RAW: 'Sensor getar', VIB_SENS: 'Sensor getar', VIB_REF: 'Batas kepekaan getar', VIB_REF_TOP: 'Rentang kepekaan getar', VIB_LED: 'Lampu getar (masuk)', VIB_LED_L: 'Lampu getar (keluar)', BUCK_SW: 'Saklar penurun tegangan', BUCK_BOOT: 'Pendorong saklar U2', BUCK_SS: 'Kenaikan perlahan 5 V', BUCK_RT: 'Penentu frekuensi U2', BUCK_FB: 'Umpan balik 5 V', LED_PWR: 'Lampu daya', BTN_PROT: 'Tombol start sesudah D5', STR_D5: 'Tombol starter sesudah D5', REM_PROT: 'Rem sesudah pengaman', IGN_PROT: 'Kontak sesudah pengaman', IGN_LED_A: 'Masukan pemisah kontak', REM_LED_A: 'Masukan pemisah rem', DOOR_LED_A: 'Masukan pemisah pintu', HBK_LED_A: 'Masukan pemisah rem tangan', REM_RAW: 'Keluaran pemisah rem', DOOR_RAW: 'Keluaran pemisah pintu', HBK_RAW: 'Keluaran pemisah rem tangan', IMMO_DRAIN: 'Keluaran Q1', BTN_IN: 'Kabel tombol start' };
  const SALURAN = { KONTAK: 'kontak', STARTER: 'starter', REM: 'rem', STANDAR: 'standar', SEIN: 'sein', BEEP: 'sirine', BUZZER: 'sirine', ACC: 'ACC', UNLOCK: 'buka pintu', LOCK: 'kunci pintu', IG2: 'IG2', CL_UL: 'buka pintu', CL_LK: 'kunci pintu' };
  function namaJalur(n) { // nama jaringan di berkas PCB menjadi nama yang mudah dipahami
    if (NAMA[n]) return NAMA[n]; let m;
    if ((m = n.match(/^DRV_(\w+)$/)) && SALURAN[m[1]]) return `Perintah ${SALURAN[m[1]]}`;
    if ((m = n.match(/^K_(\w+)_L$/)) && SALURAN[m[1]]) return `Koil ${SALURAN[m[1]]}`;
    if ((m = n.match(/^(\w+)_(NO|OUT|COM|NC)$/)) && SALURAN[m[1]]) return `Kabel ${SALURAN[m[1]]}${m[2] === 'COM' ? ' (masuk)' : m[2] === 'NC' ? ' (saat relay lepas)' : ''}`;
    return n;
  }
  const GPIO = [5, 6, 7, 8, 9, 10, 20, 21, 0, 1, 2, 3, 4];
  const GRAFIK = { // [sinyal, nama, satuan, garis batas, keterangan batas]
    motor: { boot: [['+12V', '12 V modul', 'V'], ['+3V3', '3,3 V', 'V'], ['DRV_BEEP', 'GPIO21 (sirine)', 'V'], ['I_BEEP', 'Koil sirine K6', 'mA', 30, 'relay menarik'], ['I_SEIN', 'Koil sein K5', 'mA', 30, 'relay menarik'], ['I_STARTER', 'Koil starter K2', 'mA', 30, 'relay menarik']] },
    mobil: { boot: [['+12V', '12 V modul', 'V'], ['+3V3', '3,3 V', 'V'], ['SR_OE', 'Penahan relay (U9)', 'V', 1.6, 'di atas ini relay ditahan mati'], ['IMMO_DRV', 'Gerbang immobilizer Q1', 'V', 1.3, 'Q1 mulai aktif'], ['I_STARTER', 'Koil starter K3', 'mA', 30, 'relay menarik']] },
    starter: [['B_PLUS', 'Aki', 'V'], ['+5V', '5 V', 'V'], ['+3V3', '3,3 V', 'V', 3, 'ESP32 restart di bawah ini'], ['I_STARTER', 'Koil starter', 'mA', 5, 'relay lepas'], ['I_KONTAK', 'Koil kontak K1', 'mA', 5, 'relay lepas']],
    terbalik: [['B_PLUS', 'Kabel aki', 'V'], ['+12V', '12 V modul', 'V'], ['+3V3', '3,3 V', 'V']],
    lonjakan: [['B_PLUS', 'Kabel aki', 'V'], ['+12V', '12 V modul', 'V', 40, 'batas U2'], ['+5V', '5 V', 'V'], ['I_TVS', 'Arus D1', 'A']],
  };
  let jenis = 'motor', u, kait, muka = 'a', mode = 'langsung', buruk = 0, pilih = 'U1', siap = null, ms = 0, main = false, zoom = 1, elNet = {}, elRelay = {}, barisPin = [], S, N = {}, jejak = null;
  const papan = () => PAPAN_PCB[jenis], bagian = (r) => papan().bagian.find((b) => b.r === r);

  function kesimpulan() {
    const h = siap.h, e = mode;
    if (e === 'boot' && jenis === 'motor') return `Sirine berbunyi sesaat. GPIO21 langsung HIGH sebelum firmware berjalan, jadi relay K6 menarik sekitar 0,3 detik. Relay starter tetap diam.${buruk ? ' Pada komponen terburuk dan suhu 70 °C, relay sein K5 bisa ikut menarik.' : ''}`;
    if (e === 'boot') { const i = h.SR_OE.findIndex((v, k) => h.t[k] > 60 && v < 1.6), t = (h.t[i] - 20) / 1000; return `Semua relay tetap mati. U9 menahan relay selama ${koma(t, 2)} detik, sedangkan firmware siap pada 0,3 detik.${buruk ? ` Sisa waktunya hanya ${koma(t - .3, 2)} detik, jadi lama boot sebaiknya diukur di papan asli.` : ''}`; }
    if (e === 'starter') return buruk ? `Aki jatuh ke 4 V. Tegangan 3,3 V turun di bawah 3 V, ESP32 restart, dan starter lepas. Setelah boot, firmware menyalakan kontak lagi.${jenis === 'motor' ? ' Sirine berbunyi sesaat selama boot.' : ''}` : 'Aki turun ke 9,2 V. Tegangan 3,3 V tetap stabil, relay tetap menarik, dan modul tidak restart.';
    if (e === 'terbalik') return 'D2 menahan seluruh tegangan terbalik. Tegangan di dalam modul tetap sekitar 0 V, jadi modul tidak rusak.';
    return buruk ? `Lonjakan 35 V selama 0,4 detik dipotong menjadi ${koma(Math.max(...h['+12V']), 0)} V. U2 aman, tetapi D1 menyerap ${koma(h.energi, 0)} J, sedikit di atas perkiraan batasnya (${koma(h.batas, 0)} J). D1 bisa rusak dan modul mati.` : `Lonjakan 35 V selama 0,04 detik dipotong menjadi ${koma(Math.max(...h['+12V']), 0)} V. D1 menyerap ${koma(h.energi)} J dari perkiraan batas ${koma(h.batas)} J, jadi modul aman.`;
  }

  // ---------- gambar papan ----------
  const kelas = (v) => typeof v === 'string' ? 'p' : v === null || v === undefined ? 'n' : v < -.5 ? 'm' : v < .5 ? '0' : v < 2.4 ? '1' : v < 3.8 ? '3' : v < 6.5 ? '5' : v <= 17 ? '12' : 'x';
  function gambar() {
    const p = papan(), bw = muka === 'b', X = (x, w = 0) => bw ? p.w - x - w : x, svg = $('pcb-svg'); elNet = {}; elRelay = {};
    const net = (n) => `data-n="${aman(n)}"`, balik = bw ? `transform="translate(${p.w} 0) scale(-1 1)"` : '';
    let s = `<rect width="${p.w}" height="${p.h}" rx="2.2" class="alas"/><g ${balik}><g class="bidang">${p.bidang.filter((b) => b[1] === muka).map((b) => `<path ${net(b[0])} d="${b[2]}"/>`).join('')}</g><g class="jalur">${p.jalur.filter((j) => j[1] === muka).map((j) => `<path ${net(j[0])} stroke-width="${j[2]}" d="${j[3]}"/>`).join('')}</g>`;
    s += `<g class="via">${p.via.map((v) => `<circle ${net(v[0])} cx="${v[1]}" cy="${v[2]}" r="${v[3] / 2}"/>`).join('')}</g><g class="pad">${p.bagian.flatMap((b) => b.p.filter((q) => q[7].includes(muka)).map((q) => `<rect ${net(q[1] || '-')} x="${q[2] - q[4] / 2}" y="${q[3] - q[5] / 2}" width="${q[4]}" height="${q[5]}" rx="${q[6] ? Math.min(q[4], q[5]) / 2 : .15}"/>${q[8] ? `<circle class="bor" cx="${q[2]}" cy="${q[3]}" r="${q[8] / 2}"/>` : ''}`)).join('')}</g><g class="balik">${p.jalur.filter((j) => j[1] !== muka).map((j) => `<path ${net(j[0])} stroke-width="${Math.min(j[2], .5)}" d="${j[3]}"/>`).join('')}</g></g>`;
    const urut = p.bagian.filter((b) => b.s === muka).sort((a, b) => b.k[2] * b.k[3] - a.k[2] * a.k[3]);
    for (const b of urut) {
      const [x0, y, w, h] = b.k, x = X(x0, w), R = RELAY[jenis][b.r], jk = b.r.startsWith('J_') && b.p.length === 1, besar = Math.min(w, h) > 5, f = R ? 2.1 : besar ? 1.8 : Math.max(.85, Math.min(1.25, w / Math.max(b.r.length, 2) * 1.45)), hit = 1.2;
      s += `<g class="kmp${R ? ' relay' : ''}${b.r === 'U1' ? ' chip' : ''}${jk ? ' kabel' : ''}" data-r="${b.r}"><rect class="badan" x="${x}" y="${y}" width="${w}" height="${h}" rx="${jk ? w / 2 : .4}"/>`;
      if (R) s += `<rect class="tutup" x="${x + 1.4}" y="${y + 2.6}" width="${w - 2.8}" height="${h - 5.2}" rx=".6"/><circle class="led" cx="${w > h ? x + 3.2 : x + w / 2}" cy="${w > h ? y + h / 2 : y + h / 2 - 3}" r="1"/><text x="${x + w / 2}" y="${y + h / 2 + (w > h ? -.2 : .8)}" font-size="${f}">${b.r}</text><text class="ket" x="${x + w / 2}" y="${y + h / 2 + (w > h ? 2 : 3.2)}" font-size="1.7">${R[3]}</text>`;
      else if (jk) s += '';
      else s += `<text x="${x + w / 2}" y="${y + h / 2 + f * .35}" font-size="${f}"${!besar && h > w * 1.5 ? ` transform="rotate(-90 ${x + w / 2} ${y + h / 2})"` : ''}>${b.r === 'U1' ? 'ESP32-C3' : b.r}</text>`;
      s += `<rect class="sentuh" x="${x - (w < 2.4 ? hit / 2 : 0)}" y="${y - (h < 2.4 ? hit / 2 : 0)}" width="${w + (w < 2.4 ? hit : 0)}" height="${h + (h < 2.4 ? hit : 0)}"><title>${b.r}: ${aman(FUNGSI[jenis][b.r] || (R ? 'Relay ' + R[3] : b.v))}</title></rect></g>`;
    }
    svg.setAttribute('viewBox', `-1 -1 ${p.w + 2} ${p.h + 2}`); svg.innerHTML = s;
    for (const e of svg.querySelectorAll('[data-n]')) (elNet[e.dataset.n] ||= []).push(e);
    for (const e of svg.querySelectorAll('.relay')) elRelay[e.dataset.r] = e;
    for (const e of svg.querySelectorAll('.kmp')) e.onclick = () => pilihKomponen(e.dataset.r);
    jejak = null; tandai();
  }
  function tandai() { for (const e of $('pcb-svg').querySelectorAll('.kmp')) e.classList.toggle('dipilih', e.dataset.r === pilih); }
  function sorot(n) { jejak = jejak === n ? null : n; for (const k in elNet) for (const e of elNet[k]) e.classList.toggle('sorot', k === jejak); $('pcb-svg').classList.toggle('menyorot', !!jejak); for (const b of barisPin) b.tr.classList.toggle('sorot', b.n === jejak); }

  // ---------- keterangan komponen ----------
  function pilihKomponen(r, balik = true) {
    const b = bagian(r); if (!b) return; pilih = r; if (balik && b.s !== muka) { gantiMuka(b.s); return; }
    if (jejak) sorot(jejak); const R = RELAY[jenis][r];
    $('pcb-pilih').value = r; tulis($('pcb-nama'), r === 'U1' ? 'ESP32-C3 (U1)' : R ? `Relay ${R[3]} (${r})` : r); tulis($('pcb-nilai'), R ? 'HKE CMA51H, koil 12 V' : b.v);
    tulis($('pcb-fungsi'), R ? `${{ Kontak: 'Menghidupkan kontak motor.', Starter: 'Memutar starter.', Rem: 'Meniru switch rem saat starter jarak jauh. Menarik bersama K2.', Standar: 'Melewati switch standar samping.', Sein: 'Menyalakan lampu sein.', Sirine: 'Membunyikan sirine.', 'Kontak IG1': 'Menghidupkan kontak utama (IG1).', ACC: 'Menghidupkan ACC, misalnya radio.', 'Buka pintu': 'Membuka kunci pintu.', 'Kunci pintu': 'Mengunci pintu.', 'IG2 (AC)': 'Menghidupkan IG2 dan AC. Lepas saat starter berputar.' }[R[3]]}` : FUNGSI[jenis][r] || '');
    const pin = b.p.filter((p, i, a) => a.findIndex((q) => q[0] === p[0]) === i);
    $('pcb-pin').innerHTML = pin.map((p) => { const nm = p[1] && !/^unconnected/i.test(p[1]) ? p[1] : '', g = r === 'U1' && GPIO[p[0] - 1] !== undefined ? `GPIO${GPIO[p[0] - 1]}` : `Pin ${p[0]}`; return `<tr><td>${g}</td><td>${nm ? `<button data-net="${aman(nm)}">${aman(namaJalur(nm))}</button>` : '<span class="redup">tidak dipakai</span>'}</td><td class="v"></td></tr>`; }).join('');
    barisPin = [...$('pcb-pin').rows].map((tr, i) => ({ tr, n: pin[i][1], v: tr.lastElementChild, ada: !!tr.querySelector('button') }));
    for (const k of $('pcb-pin').querySelectorAll('button')) k.onclick = () => sorot(k.dataset.net);
    tandai(); lukis(0);
  }
  function gantiMuka(m) { muka = m; for (const x of 'ab') setel($('pcb-' + x), 'aria-pressed', x === m); gambar(); const b = bagian(pilih); if (b && b.s !== m) { pilih = jenis === 'motor' ? { a: 'U1', b: 'U3' }[m] : { a: 'U1', b: 'U3A' }[m]; } pilihKomponen(pilih, false); }

  // ---------- grafik rekaman ----------
  function grafik() {
    const h = siap.h, G = GRAFIK[jenis][mode] || GRAFIK[mode], T = h.t[h.t.length - 1], el = $('pcb-grafik'), kolom = el.clientWidth > 640 ? 2 : 1, L = Math.max(240, (el.clientWidth - 22 * (kolom - 1)) / kolom), t = 52, kiri = 8, W = L - kiri * 2, X = (v) => kiri + v / T * W;
    $('pcb-waktu').max = T;
    el.innerHTML = G.map(([n, nm, sat, bts, kb]) => {
      let lo = Math.min(0, ...h[n]), hi = Math.max(...h[n], .5); if (sat === 'mA') { lo = 0; hi = Math.max(hi, 60); } if (bts > hi) hi = bts * 1.08; if (hi - lo < 1) hi = lo + 1; const Y = (v) => t - 5 - (Math.max(lo, v) - lo) / (hi - lo) * (t - 12);
      return `<div class="lajur"><p><span>${nm}</span><output data-s="${n}" data-u="${sat}"></output></p><svg viewBox="0 0 ${L} ${t}" height="${t}" aria-hidden="true"><path class="nol" d="M${kiri} ${Y(0)}H${L - kiri}"/>${bts !== undefined ? `<path class="batas" d="M${kiri} ${Y(bts)}H${L - kiri}"/>` : ''}<path class="gel" d="M${h.t.map((v, i) => `${X(v).toFixed(1)} ${Y(h[n][i]).toFixed(1)}`).join('L')}"/><path class="kini" d="M0 0V${t}"/></svg>${bts !== undefined ? `<small>Garis putus-putus: ${koma(bts, bts % 1 ? 1 : 0)} ${sat}, ${kb}</small>` : ''}</div>`;
    }).join('');
    el.style.gridTemplateColumns = `repeat(${kolom},minmax(0,1fr))`; el.dataset.kiri = kiri; el.dataset.w = W; el.dataset.t = T; tulis($('pcb-putusan'), kesimpulan());
  }

  function pilihMode(e) {
    mode = e; main = false; for (const b of $('pcb-mode').children) setel(b, 'aria-pressed', b.dataset.e === e);
    const hidup = e === 'langsung'; $('pcb-atur').hidden = !hidup; $('pcb-rekam').hidden = hidup; $('pcb-tata').classList.toggle('putar', !hidup); $('pcb-svg').classList.toggle('rekaman', !hidup);
    tulis($('pcb-ket'), hidup ? 'Langsung dari firmware yang berjalan. Putar kunci, tekan tombol, atau pakai ponsel di atas, lalu lihat papannya.' : 'Rekaman simulasi rangkaian. Tidak dipengaruhi kendali di atas.');
    if (!hidup) { siap = PapanPCB.siapkan(jenis, e, buruk); ms = KEJADIAN[e].mulai; $('pcb-waktu').value = ms; grafik(); pilihKomponen(KEJADIAN[e].pilih[jenis]); if (!matchMedia('(prefers-reduced-motion:reduce)').matches) { ms = 0; main = true; } }
    lukis(0);
  }

  function lukis(d) {
    if (!u) return; const hidup = mode === 'langsung';
    if (!hidup) {
      const T = +$('pcb-grafik').dataset.t; if (main) { ms += d * T / 9000; if (ms >= T) { ms = T; main = false; } $('pcb-waktu').value = ms; }
      S = PapanPCB.keadaanRekaman(jenis, mode, buruk, siap, ms); tulis($('pcb-main'), main ? 'Jeda' : ms >= T ? 'Ulangi' : 'Putar'); tulis($('pcb-ms'), `${Math.round(ms)} dari ${T} milidetik`);
      const x = +$('pcb-grafik').dataset.kiri + ms / T * $('pcb-grafik').dataset.w; for (const k of $('pcb-grafik').querySelectorAll('.kini')) setel(k, 'transform', `translate(${x.toFixed(1)} 0)`);
      for (const o of $('pcb-grafik').querySelectorAll('output')) { const v = S.y(o.dataset.s), a = Math.abs(v) < (o.dataset.u === 'mA' ? .5 : .005) ? 0 : v; tulis(o, `${koma(a, o.dataset.u === 'mA' ? 0 : 2)} ${o.dataset.u}`); }
    } else S = PapanPCB.keadaanLangsung(u, kait);
    N = PapanPCB.jaringan(jenis, S);
    for (const n in elNet) { const k = kelas(n === '-' ? null : N[n]); if (elNet[n].k !== k) { elNet[n].k = k; for (const e of elNet[n]) e.dataset.v = k; } }
    for (const r in elRelay) elRelay[r].classList.toggle('on', !!S.tarik[r]);
    for (const b of barisPin) tulis(b.v, b.ada ? volt(N[b.n]) : '');
    const R = RELAY[jenis][pilih], st = $('pcb-status');
    if (R) { const perintah = S.drv[R[1]] > 2, i = S.koil?.[pilih] ?? (perintah ? Math.max(0, S.v12 - .72) / PapanPCB.R_KOIL * 1000 : 0); tulis(st, S.tarik[pilih] ? `Menarik. Arus koil ${Math.max(0, i).toFixed(0)} mA.` : perintah && S.v12 > 2 ? `Diperintah, tetapi tidak menarik. Koil hanya mendapat ${koma(Math.max(0, S.v12 - .72))} V.` : 'Lepas.'); setel(st, 'data-k', S.tarik[pilih] ? 'on' : perintah && S.v12 > 2 ? 'awas' : ''); }
    else { tulis(st, ''); setel(st, 'data-k', ''); }
    if (hidup) {
      const baca = u.daya ? u.x.aki() : 0; tulis($('pcb-nyata'), `${koma(u.daya ? u.volt : 0, 2)} V`); tulis($('pcb-baca'), u.daya && !(u.bootSisa > 0) ? `${koma(baca, 2)} V` : 'modul mati');
      tulis($('pcb-min'), `${koma(PapanPCB.koilMin(kait.T, buruk) + .72 + PapanPCB.vfD2(.094, kait.T))} V`);
    }
  }

  function pasang(kendaraan, j) {
    u = kendaraan; const ganti = j !== jenis || !kait; jenis = j; const T = kait?.T ?? 27; kait = new PapanPCB.Kait(j); kait.T = T; kait.buruk = buruk; u.papan = kait; u.akiDiam = +$('pcb-aki').value;
    if (!ganti && elNet.GND) return;
    pilih = 'U1'; muka = 'a'; tulis($('pcb-judul'), j === 'motor' ? 'Papan PCB motor V4.0' : 'Papan PCB mobil V4.3');
    $('pcb-pilih').innerHTML = [['a', 'Sisi atas'], ['b', 'Sisi bawah']].map(([s, n]) => `<optgroup label="${n}">${papan().bagian.filter((b) => b.s === s).sort((a, b) => a.r.localeCompare(b.r, 'id', { numeric: true })).map((b) => `<option value="${b.r}">${b.r}${RELAY[j][b.r] ? ' ' + RELAY[j][b.r][3] : ''} (${aman(b.v)})</option>`).join('')}</optgroup>`).join('');
    gantiMuka('a'); pilihMode(mode);
  }

  // ---------- kendali ----------
  $('pcb-mode').innerHTML = `<button data-e="langsung" aria-pressed="true">Langsung</button>${Object.entries(KEJADIAN).map(([k, e]) => `<button data-e="${k}" aria-pressed="false">${e.n}</button>`).join('')}`;
  $('pcb-mode').onclick = (e) => { if (e.target.dataset.e) pilihMode(e.target.dataset.e); };
  $('pcb-a').onclick = () => gantiMuka('a'); $('pcb-b').onclick = () => gantiMuka('b'); $('pcb-pilih').onchange = (e) => pilihKomponen(e.target.value);
  for (const b of [0, 1]) $('pcb-mutu' + b).onclick = () => { buruk = b; kait.buruk = b; for (const x of [0, 1]) setel($('pcb-mutu' + x), 'aria-pressed', x === b); if (mode !== 'langsung') pilihMode(mode); };
  $('pcb-besar').onclick = () => { zoom = zoom >= 3 ? 1 : zoom + 1; $('pcb-svg').style.width = `${zoom * 100}%`; tulis($('pcb-besar'), zoom === 1 ? 'Perbesar' : `${zoom}x`); };
  $('pcb-aki').oninput = (e) => { u.akiDiam = +e.target.value; tulis($('pcb-akiteks'), `${koma(u.akiDiam)} V`); }; $('pcb-suhu').oninput = (e) => { kait.T = +e.target.value; tulis($('pcb-suhuteks'), `${kait.T} °C`); };
  $('pcb-main').onclick = () => { if (!main && ms >= +$('pcb-grafik').dataset.t) ms = 0; main = !main; }; $('pcb-waktu').oninput = (e) => { main = false; ms = +e.target.value; };
  new ResizeObserver(() => { if (mode !== 'langsung' && siap) grafik(); }).observe($('pcb-grafik'));
  return { pasang, lukis };
})();
