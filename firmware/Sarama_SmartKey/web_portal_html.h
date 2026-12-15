#pragma once

// ============================================================================
// TEMPLATE HTML PORTAL WEB (PROGMEM) — PAIRING REMOTE RF & SETUP HOTSPOT WIFI
// Dipisahkan dari web_ota_routes.h agar logika endpoint HTTP/OTA lebih ringkas.
// ============================================================================

// --- Halaman Web Pendaftaran 4 Tombol Remote Fisik ---
const char RF_PAIR_HTML[] PROGMEM = R"rawliteral(
<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Daftar Remote Fisik — Bikora SmartKey</title>
<style>
  body{font-family:system-ui,-apple-system,sans-serif;background:#0b1220;color:#f1f5f9;margin:0;padding:16px}
  .card{background:#151f32;border:1px solid #283750;border-radius:14px;padding:14px;margin-bottom:12px;max-width:460px;margin-inline:auto}
  h1{font-size:18px;margin:0 0 6px;color:#38bdf8}
  .sub{font-size:12px;color:#94a3b8;margin:0}
  .banner{padding:11px;border-radius:11px;font-weight:700;font-size:13px;text-align:center;margin:10px 0}
  .idle{background:#1e293b;color:#cbd5e1;border:1px solid #334155}
  .wait{background:#451a03;color:#fde68a;border:1px solid #f59e0b}
  .row{display:flex;align-items:center;justify-content:space-between;gap:10px;padding:10px 0;border-bottom:1px solid #24324a}
  .row:last-child{border-bottom:none}
  .name{font-size:14px;font-weight:700}
  .code{font-family:monospace;font-size:12px;color:#38bdf8;margin-top:2px}
  button{background:#0284c7;color:#fff;border:none;border-radius:10px;padding:8px 13px;font-size:12px;font-weight:700;cursor:pointer}
  button.warn{background:#b45309}
  button.err{background:#be123c}
  .foot{display:flex;gap:8px;margin-top:10px}
</style>
</head>
<body>
  <div class="card">
    <h1>Daftar 4 Tombol Remote Fisik</h1>
    <p class="sub">Pendaftaran remote secara nirkabel. Ketuk <b>Rekam</b>, lalu tekan tombol pada remote fisik Anda.</p>
    <div id="bn" class="banner idle">Memuat data remote...</div>
    <div style="font-size:12px;color:#94a3b8">Kode remote terakhir terbaca: <b id="lastCode" style="color:#34d399;font-family:monospace">-</b></div>
  </div>
  <div class="card">
    <div class="row"><div><div class="name">1. Kunci / Mode Aman (Tekan = Kunci &bull; 2x Cepat saat Mesin Hidup = Sirene Anti-Begal &bull; Tahan 2-3 dtk = Hemat Daya)</div><div id="c1" class="code">-</div></div><button onclick="learn(1)">Rekam</button></div>
    <div class="row"><div><div class="name">2. Buka / Mode Normal (Tekan = Buka &bull; Tahan 2-3 dtk = Bangunkan Koneksi HP)</div><div id="c2" class="code">-</div></div><button onclick="learn(2)">Rekam</button></div>
    <div class="row"><div><div class="name">3. Cari Motor (Bunyi Penanda)</div><div id="c3" class="code">-</div></div><button onclick="learn(3)">Rekam</button></div>
    <div class="row"><div><div class="name">4. Hidup / Mati Mesin (Tahan 2-3 dtk) &bull; Ganti HP (Tekan 3x Cepat + Tahan Tekanan ke-4)</div><div id="c4" class="code">-</div></div><button onclick="learn(4)">Rekam</button></div>
    <div class="foot">
      <button class="warn" style="flex:1" onclick="callApi('rfcancel')">Batal Rekam</button>
      <button class="err" style="flex:1" onclick="if(confirm('Hapus semua tombol remote tersimpan?'))callApi('rfclear')">Hapus Semua</button>
    </div>
  </div>
<script>
const base = location.pathname.replace(/rf$/i, '');
async function callApi(p){ try{ await fetch(base + p, {cache:'no-store'}); refresh(); }catch(e){} }
function learn(slot){ callApi('rflearn?slot=' + slot); }
async function refresh(){
  try{
    const r = await fetch(base + 'rfstate', {cache:'no-store'});
    const d = await r.json();
    document.getElementById('c1').textContent = d.aman ? ('Kode: ' + d.aman) : 'Belum disimpan';
    document.getElementById('c2').textContent = d.normal ? ('Kode: ' + d.normal) : 'Belum disimpan';
    document.getElementById('c3').textContent = d.beep ? ('Kode: ' + d.beep) : 'Belum disimpan';
    document.getElementById('c4').textContent = d.startStop ? ('Kode: ' + d.startStop) : 'Belum disimpan';
    document.getElementById('lastCode').textContent = d.lastSeen || '-';
    const bn = document.getElementById('bn');
    if(d.learning > 0){
      const labels = ['','Kunci / Mode Aman','Buka / Mode Normal','Cari Motor','Hidup / Mati Mesin'];
      bn.className = 'banner wait';
      const sec = (typeof d.learnLeftSec === 'number' && d.learnLeftSec > 0) ? (' (' + d.learnLeftSec + ' dtk)') : '';
      bn.textContent = 'MENUNGGU' + sec + ': Tekan tombol "' + labels[d.learning] + '" di remote fisik...';
    } else if(d.modeAman){
      bn.className = 'banner wait';
      bn.textContent = 'TERKUNCI: Nonaktifkan Mode Aman terlebih dahulu untuk mendaftarkan remote.';
    } else if(d.kontakOn){
      bn.className = 'banner wait';
      bn.textContent = 'KONTAK AKTIF: Matikan kontak & mesin motor terlebih dahulu untuk mendaftarkan remote.';
    } else {
      bn.className = 'banner idle';
      bn.textContent = 'Siap Merekam (Mode Normal) • Remote Fisik: ' + (d.remoteOn ? 'AKTIF' : 'NONAKTIF');
    }
  }catch(e){}
}
refresh();
setInterval(refresh, 750);
</script>
</body>
</html>
)rawliteral";

// --- Halaman Web Pengaturan Hotspot HP (Tanpa Kabel) ---
const char SETUP_WIFI_HTML[] PROGMEM = R"rawliteral(
<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Pengaturan Hotspot — Bikora SmartKey</title>
<style>
  body{font-family:system-ui,-apple-system,sans-serif;background:#0b1220;color:#f1f5f9;margin:0;padding:16px}
  .card{background:#151f32;border:1px solid #283750;border-radius:14px;padding:16px;max-width:440px;margin:12px auto}
  h1{font-size:18px;margin:0 0 6px;color:#38bdf8}
  .sub{font-size:12px;color:#94a3b8;margin:0 0 14px}
  .snbox{background:#0f172a;border:1px solid #0284c7;border-radius:10px;padding:10px 12px;margin-bottom:12px}
  .snlbl{font-size:11px;color:#94a3b8}
  .snval{font-family:monospace;font-size:16px;font-weight:800;color:#38bdf8;margin-top:2px}
  label{display:block;font-size:12px;font-weight:700;margin:10px 0 4px;color:#cbd5e1}
  input{width:100%;box-sizing:border-box;padding:10px 12px;border-radius:10px;border:1px solid #334155;background:#0f172a;color:#fff;font-size:14px}
  button{width:100%;margin-top:16px;background:#0284c7;color:#fff;border:none;border-radius:10px;padding:12px;font-size:14px;font-weight:700;cursor:pointer}
  .msg{margin-top:12px;font-size:13px;padding:10px;border-radius:10px;display:none}
  .ok{background:#064e3b;color:#6ee7b7;display:block}
  .err{background:#7f1d1d;color:#fecaca;display:block}
</style>
</head>
<body>
  <div class="card">
    <h1>Pengaturan Hotspot Bikora SmartKey</h1>
    <p class="sub">Kode Perangkat terdeteksi otomatis, atau masukkan kode yang tertera pada stiker perangkat Anda (6-20 huruf/angka).</p>
    <div class="snbox">
      <div class="snlbl">Kode Perangkat Aktif:</div>
      <div id="curSn" class="snval">Memuat...</div>
    </div>
    <label for="sn">Kode Perangkat (Bisa Diubah)</label>
    <input id="sn" placeholder="Contoh: SRM7A9C4E12" autocomplete="off">
    <label for="ssid">Nama Hotspot HP (2.4GHz)</label>
    <input id="ssid" placeholder="Nama Hotspot HP Anda">
    <label for="pass">Sandi Hotspot HP</label>
    <input id="pass" type="password" placeholder="Minimal 8 karakter (kosongkan jika tanpa sandi)">
    <button onclick="submitSetup()">Simpan &amp; Aktifkan Perangkat</button>
    <div id="msg" class="msg"></div>
  </div>
<script>
let activeSn = '';
async function loadInfo(){
  try{
    const r = await fetch('/setup/info', {cache:'no-store'});
    const d = await r.json();
    if(d && d.deviceSerial){
      activeSn = d.deviceSerial;
      document.getElementById('curSn').textContent = d.deviceSerial;
      const snInput = document.getElementById('sn');
      if(!snInput.value) snInput.value = d.deviceSerial;
    } else if(d && d.serialHint){
      document.getElementById('curSn').textContent = d.serialHint + ' (Isi sesuai stiker perangkat)';
    } else {
      document.getElementById('curSn').textContent = 'Isi sesuai stiker perangkat';
    }
  }catch(_){
    document.getElementById('curSn').textContent = 'Gagal membaca otomatis — isi manual';
  }
}
loadInfo();
async function submitSetup(){
  const sn = document.getElementById('sn').value.trim();
  const ssid = document.getElementById('ssid').value.trim();
  const pass = document.getElementById('pass').value;
  const msg = document.getElementById('msg');
  if(sn.length < 6 || sn.length > 20 || !/^[A-Za-z0-9]+$/.test(sn)){
    msg.className='msg err'; msg.textContent='Kode Perangkat wajib 6-20 huruf/angka tanpa spasi.'; return;
  }
  if(!ssid){ msg.className='msg err'; msg.textContent='Nama Hotspot HP wajib diisi.'; return; }
  if(pass.length > 0 && pass.length < 8){ msg.className='msg err'; msg.textContent='Sandi Hotspot minimal 8 karakter (atau kosongkan).'; return; }
  try{
    const authSn = activeSn || sn;
    const body = new URLSearchParams({ssid, pass, newSerial: sn});
    const r = await fetch('/' + encodeURIComponent(authSn) + 'setup/wifi', {method:'POST', body, cache:'no-store'});
    const txt = await r.text();
    let j = null; try{ j = JSON.parse(txt); }catch(_){}
    if(r.ok && (!j || j.ok)){
      msg.className='msg ok';
      msg.textContent = (j && j.message) ? j.message : 'Berhasil disimpan! Nyalakan Hotspot HP Anda dan buka aplikasi Bikora.';
    } else {
      msg.className='msg err';
      msg.textContent = (j && j.message) ? j.message : (txt || 'Gagal menyimpan pengaturan.');
    }
  }catch(e){
    msg.className='msg err';
    msg.textContent='Gagal menghubungi perangkat. Pastikan HP masih terhubung ke WiFi Pengaturan Awal.';
  }
}
</script>
</body>
</html>
)rawliteral";
