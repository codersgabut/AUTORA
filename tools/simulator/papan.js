// Papan PCB interaktif. Gambar berasal dari berkas PCB asli (papan-data.js), rekaman kejadian dari ngspice (papan-gelombang.js),
// dan keadaan langsung dari firmware yang berjalan di sim.js. Tegangan langsung dihitung dengan rumus sederhana yang diuji
// terhadap ngspice di sumber/papan-uji.js.
const PapanPCB = (() => {
  const SATU = '+12V', BOOT_MS = 320;
  // Relay: bit keluaran firmware, jaringan penggerak, sisi koil, kontak bersama, dan kontak kerja
  const RELAY = {
    motor: { K1: [1, 'DRV_KONTAK', 'K_KONTAK_L', 'Kontak'], K2: [2, 'DRV_STARTER', 'K_STARTER_L', 'Starter'], K3: [2, 'DRV_STARTER', 'K_REM_L', 'Rem'], K4: [4, 'DRV_STANDAR', 'K_STANDAR_L', 'Standar'], K5: [8, 'DRV_SEIN', 'K_SEIN_L', 'Sein'], K6: [16, 'DRV_BEEP', 'K_BEEP_L', 'Sirine'] },
    mobil: { K1: [1, 'DRV_KONTAK', 'K_KONTAK_L', 'Kontak IG1'], K2: [2, 'DRV_ACC', 'K_ACC_L', 'ACC'], K3: [4, 'DRV_STARTER', 'K_STARTER_L', 'Starter'], K4: [8, 'DRV_UNLOCK', 'K_UNLOCK_L', 'Buka pintu'], K5: [16, 'DRV_LOCK', 'K_LOCK_L', 'Kunci pintu'], K6: [32, 'DRV_BUZZER', 'K_BUZZER_L', 'Sirine'], K7: [64, 'DRV_SEIN', 'K_SEIN_L', 'Sein'], K8: [128, 'DRV_IG2', 'K_IG2_L', 'IG2 (AC)'] },
  };

  // ---------- rumus listrik ----------
  const vfD2 = (a, T) => 0.0284 * Math.log(Math.max(a, 1e-4) / 1.5e-7) + 0.08 * a - 0.0012 * (T - 27);
  const koilMin = (T, buruk) => 7.2 * (1 + 0.00393 * (T + (buruk ? 40 : 0) - 23));       // 7,2 V pada 23 C; terburuk: koil sudah panas 40 K
  const V_ULN = 0.72, R_KOIL = 240, LEPAS_V = 1.2;
  function rel12(vb, n, T) { return Math.max(0, vb - vfD2(0.045 + n * 0.049, T)); }
  // Tegangan pada pin ADC. Terburuk: kedua resistor pembagi 1% ke arah berlawanan dan ADC +10 mV
  const adcAki = (v12, buruk) => buruk ? v12 * 33.33 / (217.8 + 33.33) + 0.01 : v12 * 33 / 253;

  // Semua jaringan dari satu keadaan listrik S. null = tergantung kendaraan atau tidak dihitung
  function jaringan(jenis, S) {
    const { vb, v12, v5, v33, T, tarik, drv, m } = S, on = v33 > 2.9, n = { GND: 0, B_PLUS: vb, '+12V_F': vb, '+12V': v12, '+5V': v5, '+3V3': v33 };
    n['+5V_BUCK'] = v5 > .3 ? v5 + .36 : v5; n.BUCK_SW = v5 > 3 ? 'berdenyut' : 0; n.BUCK_BOOT = v5 > 3 ? 'berdenyut' : 0; n.BUCK_FB = v5 > 4.5 ? .75 : 0; n.BUCK_RT = n.BUCK_SS = null;
    const H = (x) => x ? v33 : 0, opto = Math.max(0, 1.2 - .0015 * (T - 27)), d = Math.max(0, .55 - .002 * (T - 27)), rf = m.rf && on;
    for (const k in RELAY[jenis]) { const [, p, l] = RELAY[jenis][k]; n[p] = drv[p] ?? 0; n[l] = tarik[k] || n[p] > 2 ? Math.min(v12, V_ULN) : v12; if (S.koil?.[k] !== undefined) n[l] = v12 - S.koil[k] * R_KOIL / 1000; }
    n.RF_DATA = rf ? 'berdenyut' : 0;
    const B = (k) => tarik[k] ? vb : 0;
    if (jenis === 'motor') {
      Object.assign(n, { KONTAK_NO: B('K1'), SEIN_NO: B('K5'), BEEP_NO: B('K6'), STARTER_COM: null, STARTER_NO: null, REM_COM: null, REM_NO: null, STANDAR_COM: null, STANDAR_NO: null, RF_OUT: rf ? 'berdenyut' : 0 });
      n.IGN_IN = m.kunci ? vb : 0; n.IGN_LED_A = m.kunci && vb > 2 ? opto : 0; n.IGN_SENSE = m.kunci ? Math.max(0, v33 - .01) : 0;
      n.STR_BTN = m.starter ? 0 : null; n.STR_D5 = m.starter && on ? d : v33; n.A0_IN = m.starter && on ? d + .12 : v33; n.BATT_ADC = adcAki(v12, S.buruk);
      n.VIB_SENS = H(m.getar); n.VIB = H(m.getar); n.VIB_REF_TOP = v33 * 50 / 83; n.VIB_REF = v33 * 25 / 83; n.VIB_LED_L = m.getar && on ? .1 : v33; n.VIB_LED = m.getar && on ? 2 : v33;
    } else {
      const ig = m.ign ? vb : 0, L = (x) => x ? .02 : v33;
      Object.assign(n, { KONTAK_OUT: ig || B('K1'), ACC_OUT: m.acc ? vb : B('K2'), IG2_OUT: m.ign ? vb : B('K8'), STARTER_OUT: B('K3'), BUZZER_OUT: B('K6'), SEIN_OUT: B('K7') });
      for (const k of ['UL', 'LK']) for (const p of ['COM', 'NO', 'NC']) n[`CL_${k}_${p}`] = null;
      n.IGN_SENSE_IN = ig || B('K1'); const ada = n.IGN_SENSE_IN > 2; n.IGN_PROT = ada ? n.IGN_SENSE_IN - .7 : 0; n.IGN_LED_A = ada ? opto : 0; n.IGN_SENS = L(ada);
      n.REM_IN = m.rem ? vb : 0; n.REM_PROT = m.rem ? Math.max(0, vb - .7) : 0; n.REM_LED_A = m.rem ? opto : 0; n.REM_RAW = n.REM_SENS = L(m.rem);
      n.DOOR_IN = m.pintu ? 0 : vb; n.DOOR_LED_A = m.pintu ? opto : v12; n.DOOR_RAW = n.DOOR_SENS = L(m.pintu);
      n.HBK_IN_EXT = m.remTangan ? 0 : v5; n.HBK_LED_A = m.remTangan ? Math.min(v5, opto) : v5; n.HBK_RAW = n.HBK_IN = L(m.remTangan);
      n.BTN_IN = m.starter ? 0 : null; n.BTN_PROT = n.BTN_SENS = m.starter && on ? d : v33; n.VBAT_ADC = adcAki(v12, S.buruk); n.RF_IN = rf ? 'berdenyut' : 0;
      n.VIB_RAW = n.VIB_IN = H(m.getar); n.RESET_BTN = v33; n.LED_PWR = v5 > 3 ? 2 : 0;
      n.IMMO_DRV = S.immoV ?? H(tarik.IMMO); n.IMMO_DRAIN = n.IMMO_CUT_OUT = tarik.IMMO ? .05 : v12;
      n.SR_OE = S.oe ?? 0; n.SR_OE_RC = S.oerc ?? v33; n.SR_CLK = v33; n.SR_LATCH = S.oe === undefined ? v33 : 0; n.SR_DATA = H(S.oe !== undefined || n.DRV_KONTAK > 2);
    }
    return n;
  }

  // ---------- pengait ke sim.js: aki, akurasi sensor, dan relay yang benar-benar menarik ----------
  class Kait {
    constructor(jenis) { this.jenis = jenis; this.T = 27; this.buruk = 0; this.tarikan = {}; }
    v12(u) { return rel12(u.volt, Object.values(this.tarikan).filter(Boolean).length, this.T); }
    voltModul(u) { return adcAki(this.v12(u), this.buruk) * 253 / 33 + 0.37; }          // hw.h membalik rumus firmware dari nilai ini
    tarik(u, out) {
      let hasil = this.jenis === 'mobil' ? out & 256 : 0; this.perintah = out;
      const koil = this.v12(u) - V_ULN, min = koilMin(this.T, this.buruk);
      for (const k in RELAY[this.jenis]) { const [bit] = RELAY[this.jenis][k]; this.tarikan[k] = !!(out & bit) && koil >= (this.tarikan[k] ? LEPAS_V : min); if (this.tarikan[k]) hasil |= bit; }
      return hasil;
    }
  }

  function keadaanLangsung(u, kait) {
    const boot = u.bootSisa > 0, m = u.jenis === 'motor', vb = u.daya ? u.volt : 0, nyala = vb > 4, tarik = {}, drv = {}, cmd = u.daya && !boot ? kait.perintah || 0 : 0;
    for (const k in RELAY[u.jenis]) { const [bit, p] = RELAY[u.jenis][k]; tarik[k] = u.daya && !!(u.out & bit); drv[p] = nyala && (cmd & bit) ? 3.2 : 0; }
    if (boot && m) Object.assign(drv, { DRV_BEEP: 3.27, DRV_STARTER: .41, DRV_SEIN: .73 });
    if (!m) tarik.IMMO = u.daya && !!(u.out & 256);
    return { vb, v12: u.daya ? kait.v12(u) : 0, v5: nyala ? 4.94 : 0, v33: nyala ? 3.3 : 0, T: kait.T, buruk: kait.buruk, tarik, drv, m: { kunci: u.kunci, starter: m ? u.starterBtn : u.tombol, getar: u.sentakan, rf: u.rf || u.fob, ign: u.asli || u.jumper, acc: u.asliAcc, rem: u.rem, pintu: u.pintu, remTangan: u.remTangan } };
  }

  // ---------- rekaman ----------
  const KEJADIAN = {
    boot: { n: 'Modul baru menyala', pilih: { motor: 'K6', mobil: 'U9' }, mulai: 150 },
    starter: { n: 'Aki turun saat starter', pilih: { motor: 'K2', mobil: 'K3' }, mulai: 118 },
    terbalik: { n: 'Aki terbalik', pilih: { motor: 'D2', mobil: 'D2' }, mulai: 100 },
    lonjakan: { n: 'Lonjakan tegangan', pilih: { motor: 'D1', mobil: 'D1' }, mulai: 110 },
  };
  const rekaman = (jenis, e, b) => (GELOMBANG[jenis][e] || GELOMBANG[e])[b];
  const RK = { motor: { I_BEEP: ['K6'], I_STARTER: ['K2', 'K3'], I_SEIN: ['K5'], I_KONTAK: ['K1'] }, mobil: { I_STARTER: ['K3'], I_KONTAK: ['K1'] } };
  function siapkan(jenis, e, b) { // relay menarik pada 30 mA (7,2 V) dan baru lepas di bawah 5 mA
    const h = rekaman(jenis, e, b), tarik = {};
    for (const s in RK[jenis]) if (h[s]) { let a = false; const min = koilMin(b && e === 'boot' ? 70 : 27) / R_KOIL * 1000, deret = h[s].map((i) => (a = i > (a ? 5 : min))); for (const k of RK[jenis][s]) tarik[k] = deret; }
    return { h, tarik };
  }
  function indeks(t, x) { let i = 0; while (i < t.length - 1 && t[i + 1] <= x) i++; return i; }
  function keadaanRekaman(jenis, e, b, siap, ms) {
    const { h, tarik } = siap, i = indeks(h.t, ms), j = Math.min(i + 1, h.t.length - 1), f = j > i ? Math.min(1, Math.max(0, (ms - h.t[i]) / (h.t[j] - h.t[i]))) : 0, y = (n) => h[n] ? h[n][i] + (h[n][j] - h[n][i]) * f : undefined;
    const drv = {}, koil = {}, tk = {}; for (const n in h) if (n.startsWith('DRV_')) drv[n] = y(n);
    for (const s in RK[jenis]) if (h[s]) for (const k of RK[jenis][s]) { koil[k] = y(s); tk[k] = tarik[k][i]; }
    const start = e === 'starter'; if (jenis === 'mobil' && start) tk.IMMO = tk.K1;
    if (h.reset && jenis === 'motor' && ms > h.reset && ms < h.reset + 350 && y('+3V3') > 2.9) { drv.DRV_BEEP = 3.27; tk.K6 = true; } // chip restart: GPIO21 HIGH selama boot
    return { vb: y('B_PLUS'), v12: y('+12V'), v5: y('+5V'), v33: y('+3V3'), T: b && e === 'boot' ? 70 : 27, buruk: 0, tarik: tk, drv, koil, oe: y('SR_OE'), oerc: y('SR_OE_RC'), immoV: y('IMMO_DRV'), m: { kunci: start, remTangan: 1, rem: start }, y };
  }

  return { RELAY, KEJADIAN, BOOT_MS, SATU, R_KOIL, vfD2, koilMin, rel12, adcAki, jaringan, Kait, keadaanLangsung, siapkan, keadaanRekaman, rekaman };
})();
if (typeof module !== 'undefined') module.exports = PapanPCB;
