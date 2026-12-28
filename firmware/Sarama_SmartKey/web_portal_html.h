#pragma once

// ============================================================================
// TEMPLATE HTML PORTAL WEB (PROGMEM) — SETUP HOTSPOT WIFI
// Dipisahkan dari web_ota_routes.h agar logika endpoint HTTP/OTA lebih ringkas.
// ============================================================================

// --- Halaman Web Pengaturan Hotspot HP (Tanpa Kabel) ---
const char SETUP_WIFI_HTML[] PROGMEM = R"rawliteral(
<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Pengaturan Hotspot — Autora SmartKey</title>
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
    <h1>Pengaturan Hotspot Autora SmartKey</h1>
    <p class="sub">Kode Perangkat terdeteksi otomatis, atau masukkan kode yang tertera pada stiker perangkat Anda (8-20 huruf/angka).</p>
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
  if(sn.length < 8 || sn.length > 20 || !/^[A-Za-z0-9]+$/.test(sn)){
    msg.className='msg err'; msg.textContent='Kode Perangkat wajib 8-20 huruf/angka tanpa spasi.'; return;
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
      msg.textContent = (j && j.message) ? j.message : 'Berhasil disimpan! Nyalakan Hotspot HP Anda dan buka aplikasi Autora.';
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
