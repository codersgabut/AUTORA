/*
 * ============================================================================
 * BIKORA RF433 — CODE GENERATOR & VERIFIER (Standalone Workbench Tool)
 * Board   : WeMos D1 Mini (ESP8266)
 * Library : rc-switch (install via Arduino Library Manager)
 * Web UI  : Hubungkan HP/Laptop ke Wi-Fi "BIKORA_RF_GEN" (sandi: bikora433)
 *           Lalu buka browser ke http://192.168.4.1
 *
 * WIRING (WeMos D1 Mini):
 *   5V -> FS1000A VCC + RX433 VCC + C1 100nF (+)
 *   G  -> FS1000A GND + RX433 GND + C1 100nF (-) + ujung bawah R2 (3.3k)
 *   D1 -> FS1000A ATAD/DATA (TX)
 *   D2 -> Titik tengah pembagi tegangan R1 (2.2k dari RX DATA) & R2 (3.3k ke GND)
 *   D4 -> LED onboard WeMos (otomatis berkedip saat memancar / verifikasi cocok)
 * ============================================================================
 */

#include <ESP8266WiFi.h>
#include <ESP8266WebServer.h>
#include <RCSwitch.h>
#include <bearssl/bearssl_hash.h>

// ===================== KONFIGURASI WAJIB DIISI SENDIRI ======================
// GANTI baris di bawah dengan KATA RAHASIA PERMANEN Anda sebelum upload!
// Jangan pernah dibagikan atau di-upload ke GitHub, dan simpan backup-nya.
#if __has_include("secrets.h")
#include "secrets.h"
#else
#error "Buat tools/RF_Code_Generator_WeMos/secrets.h yang mendefinisikan MASTER_SECRET (jangan di-commit ke Git)!"
#endif

// Wi-Fi Hotspot alat meja kerja
static const char* AP_SSID = "BIKORA_RF_GEN";
static const char* AP_PASS = "bikora433";
// ============================================================================

#define PIN_TX   D1           // GPIO5 -> FS1000A DATA (ATAD)
#define PIN_RX   D2           // GPIO4 <- RX433 DATA (via 2.2k / 3.3k)
#define PIN_LED  LED_BUILTIN  // D4 (GPIO2, Active-LOW pada WeMos D1 Mini)

static const uint32_t TX_DURATION_MS = 5000UL;
static const uint8_t  BTN_MASK[4]    = { 0x1, 0x2, 0x4, 0x8 };

ESP8266WebServer server(80);
RCSwitch rf;

// State generator & verifikasi
String   activeSerial = "";
uint32_t activeId20   = 0;
uint32_t btnCodes[4]  = { 0, 0, 0, 0 };
bool     verified[4]  = { false, false, false, false };

// State transmisi non-blocking
bool     txActive     = false;
int      txSlot       = -1;   // 0..3
uint32_t txStartMs    = 0;
uint32_t txLastSendMs = 0;

// State live monitor RX
uint32_t lastRxCode   = 0;
int      lastRxMatch  = -1;   // 0..3 jika cocok, -1 jika tidak cocok
uint32_t lastRxMs     = 0;
uint32_t ledOffMs     = 0;

// ----------------------------------------------------------------------------
// Hitung ID 20-bit unik deterministik via SHA-256(MASTER_SECRET + ":" + SERIAL)
// ----------------------------------------------------------------------------
uint32_t deriveId20(const String& serialClean) {
  String payload = String(MASTER_SECRET) + ":" + serialClean;
  uint8_t hash[32];
  br_sha256_context ctx;
  br_sha256_init(&ctx);
  br_sha256_update(&ctx, payload.c_str(), payload.length());
  br_sha256_out(&ctx, hash);

  uint32_t id20 = ((uint32_t)hash[0] << 12) |
                  ((uint32_t)hash[1] << 4)  |
                  ((uint32_t)hash[2] >> 4);
  if (id20 == 0) id20 = 1;
  return id20 & 0xFFFFFUL;
}

void setSerialAndGenerate(String raw) {
  raw.trim();
  raw.toUpperCase();
  String filtered = "";
  for (size_t i = 0; i < raw.length() && filtered.length() < 24; i++) {
    char c = raw[i];
    if ((c >= '0' && c <= '9') || (c >= 'A' && c <= 'Z') || c == '-' || c == '_') filtered += c;
  }
  raw = filtered;
  if (raw.length() == 0) return;

  activeSerial = raw;
  activeId20   = deriveId20(activeSerial);
  for (int i = 0; i < 4; i++) {
    btnCodes[i] = (activeId20 << 4) | BTN_MASK[i];
    verified[i] = false;
  }
  lastRxCode  = 0;
  lastRxMatch = -1;
}

void startTransmit(int slot) {
  if (slot < 0 || slot > 3 || activeId20 == 0) return;
  rf.disableReceive();
  txActive     = true;
  txSlot       = slot;
  txStartMs    = millis();
  txLastSendMs = 0;
  digitalWrite(PIN_LED, LOW); // LED ON (Active-LOW)
}

void stopTransmit() {
  txActive = false;
  txSlot   = -1;
  digitalWrite(PIN_LED, HIGH); // LED OFF
  rf.resetAvailable();
  rf.enableReceive(digitalPinToInterrupt(PIN_RX));
}

// ----------------------------------------------------------------------------
// Halaman Web Interface (Dark Mode — sama persis dengan visual mockup)
// ----------------------------------------------------------------------------
const char HTML_PAGE[] PROGMEM = R"rawliteral(
<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>Bikora RF433 — Code Generator &amp; Verifier</title>
<style>
  *{box-sizing:border-box;margin:0;padding:0}
  body{background:#0b1120;color:#f1f5f9;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif;padding:16px}
  .wrap{max-width:960px;margin:0 auto;background:#0f172a;border:1px solid #334155;border-radius:16px;padding:20px}
  .top{display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:18px}
  h1{font-size:20px;color:#f8fafc}
  .sub{font-size:13px;color:#94a3b8;margin-top:4px}
  .pill{font-size:12px;font-weight:700;padding:6px 12px;border-radius:999px;background:#064e3b;color:#6ee7b7;border:1px solid #10b981}
  .card{background:#1e293b;border:1.5px solid #334155;border-radius:14px;padding:16px;margin-bottom:16px}
  .card-head{display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:12px}
  .lock{font-size:12px;font-weight:700;padding:5px 11px;border-radius:999px;background:#172554;color:#93c5fd;border:1px solid #3b82f6}
  .row{display:flex;gap:10px;flex-wrap:wrap}
  input[type=text]{flex:1;min-width:200px;background:#0f172a;color:#f8fafc;border:2px solid #38bdf8;border-radius:10px;padding:12px 14px;font-size:20px;font-family:monospace;font-weight:700;text-transform:uppercase;outline:none}
  button{border:none;border-radius:10px;padding:12px 18px;font-size:14px;font-weight:700;color:#fff;cursor:pointer;transition:.15s}
  .btn-blue{background:#2563eb}.btn-blue:hover{background:#1d4ed8}
  .btn-gray{background:#334155}.btn-gray:hover{background:#475569}
  .btn-green{background:#15803d}.btn-green:hover{background:#166534}
  .btn-orange{background:#ea580c}
  .meta{font-size:12.5px;color:#cbd5e1;margin-top:10px}
  .meta b{color:#38bdf8}
  .grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(280px,1fr));gap:14px;margin-bottom:16px}
  .slot{background:#1e293b;border:2px solid #334155;border-radius:14px;padding:16px;transition:.2s}
  .slot.ok{background:#052e16;border-color:#22c55e}
  .slot.tx{background:#431407;border-color:#f97316}
  .slot-top{display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:10px}
  .slot-title{font-size:15px;font-weight:700}
  .badge{font-size:11px;font-weight:700;padding:4px 10px;border-radius:999px;background:#334155;color:#cbd5e1}
  .slot.ok .badge{background:#16a34a;color:#fff}
  .slot.tx .badge{background:#ea580c;color:#fff}
  .code{font-family:monospace;font-size:22px;font-weight:700;color:#38bdf8;margin-bottom:4px}
  .slot.ok .code{color:#4ade80}
  .slot.tx .code{color:#fb923c}
  .dec{font-size:12.5px;color:#cbd5e1;margin-bottom:12px}
  .slot-foot{display:flex;align-items:center;justify-content:space-between;gap:10px}
  .hint{font-size:12px;color:#94a3b8;line-height:1.35}
  .slot.ok .hint{color:#86efac}
  .slot.tx .hint{color:#fdba74}
  .rxbar{background:#0f172a;border:1.5px solid #38bdf8;border-radius:12px;padding:14px 16px;display:flex;align-items:center;gap:12px}
  .dot{width:12px;height:12px;border-radius:50%;background:#22c55e;flex-shrink:0}
  .rxtxt{font-size:13px;color:#cbd5e1;line-height:1.45}
  .rxtxt b{color:#4ade80}
</style>
</head>
<body>
<div class="wrap">
  <div class="top">
    <div>
      <h1>BIKORA RF433 — CODE GENERATOR &amp; VERIFIER</h1>
      <div class="sub">Isi remote duplikator kosong &amp; cek kecocokan 4 tombol otomatis dari Serial Unit motor</div>
    </div>
    <div class="pill">● Wi-Fi: BIKORA_RF_GEN</div>
  </div>

  <div class="card">
    <div class="card-head">
      <div style="font-weight:700;font-size:15px">1. Masukkan Serial Unit Motor</div>
      <div class="lock">Kata Rahasia: TERKUNCI PERMANEN</div>
    </div>
    <div class="row">
      <input type="text" id="serialIn" placeholder="Contoh: SRMBE7370B3" autocomplete="off">
      <button class="btn-blue" onclick="genSerial()">Generate 4 Kode</button>
      <button class="btn-gray" onclick="resetCheck()">Reset</button>
    </div>
    <div class="meta" id="idInfo">Masukkan Serial Unit lalu klik <b>Generate 4 Kode</b>.</div>
  </div>

  <div style="font-weight:700;font-size:15px;margin-bottom:4px">2. Empat Kolom Tombol Remote (Urutan Fisik 1 → 4)</div>
  <div class="sub" style="margin-bottom:12px">Klik "Pancar 5 dtk" lalu tempel remote kosong (&lt;2 cm dari FS1000A) &amp; tahan tombol fisik. Setelah isi, tekan tombol remote untuk cek otomatis.</div>

  <div class="grid" id="grid"></div>

  <div class="rxbar">
    <div class="dot" id="rxDot"></div>
    <div class="rxtxt">
      <div style="font-weight:700;color:#f1f5f9">LIVE MONITOR RX 433 MHz (Verifikasi Otomatis)</div>
      <div id="rxInfo">Menunggu sinyal remote...</div>
    </div>
  </div>
</div>

<script>
const NAMES = [
  "KOLOM 1 — LOCK (AMAN)",
  "KOLOM 2 — UNLOCK",
  "KOLOM 3 — FINDER",
  "KOLOM 4 — START/STOP"
];

function renderSlots(st) {
  const g = document.getElementById('grid');
  let html = '';
  for (let i = 0; i < 4; i++) {
    const code = st.codes[i] || 0;
    const hex = code ? ('0x' + code.toString(16).toUpperCase().padStart(6, '0')) : '—';
    const isTx = st.txActive && st.txSlot === i;
    const isOk = st.verified[i];
    const cls = isTx ? 'slot tx' : (isOk ? 'slot ok' : 'slot');
    const badge = isTx ? (`MEMANCAR ${st.txRemain} dtk`) : (isOk ? '✓ COCOK' : 'MENUNGGU');
    const btnCls = isTx ? 'btn-orange' : (isOk ? 'btn-green' : 'btn-blue');
    const btnTxt = isTx ? (`Memancarkan... (${st.txRemain}s)`) : (isOk ? 'Pancar Ulang (5 dtk)' : 'Pancar 5 dtk');
    const hint = isTx ? (`Tahan Tombol ${i+1}<br>di remote sekarang!`) : (isOk ? (`Terverifikasi RX!<br>Tombol ${i+1} OK`) : 'Belum diisi /<br>belum dites RX');
    const dis = (!code || st.txActive) ? 'disabled' : '';
    html += `
      <div class="${cls}">
        <div class="slot-top">
          <div class="slot-title">${NAMES[i]}</div>
          <div class="badge">${badge}</div>
        </div>
        <div class="code">${hex}</div>
        <div class="dec">Desimal: ${code || '—'}</div>
        <div class="slot-foot">
          <button class="${btnCls}" onclick="pancar(${i})" ${dis}>${btnTxt}</button>
          <div class="hint">${hint}</div>
        </div>
      </div>`;
  }
  g.innerHTML = html;

  if (st.serial) {
    const idHex = '0x' + st.id20.toString(16).toUpperCase().padStart(5, '0');
    const idEl = document.getElementById('idInfo');
    idEl.textContent = `Serial Aktif: ${st.serial} • ID 20-bit Unik: ${idHex} (SHA-256 Serial + Kata Rahasia)`;
  }

  const okCount = st.verified.filter(Boolean).length;
  const rxDot = document.getElementById('rxDot');
  rxDot.style.background = st.txActive ? '#f97316' : '#22c55e';
  if (st.lastRxCode) {
    const rxHex = '0x' + st.lastRxCode.toString(16).toUpperCase().padStart(6, '0');
    const matchTxt = (st.lastRxMatch >= 0)
      ? `<b>${rxHex} (${st.lastRxCode}) → COCOK ${NAMES[st.lastRxMatch]}</b>`
      : `<span style="color:#f87171;font-weight:700">${rxHex} (${st.lastRxCode}) → TIDAK COCOK serial ini</span>`;
    document.getElementById('rxInfo').innerHTML =
      `Sinyal terakhir: ${matchTxt} • Status: ${okCount} / 4 Tombol Terverifikasi`;
  } else {
    document.getElementById('rxInfo').innerHTML =
      `RX 433 MHz siap menerima... • Status: ${okCount} / 4 Tombol Terverifikasi`;
  }
}

async function poll() {
  try {
    const r = await fetch('/api/status');
    const st = await r.json();
    renderSlots(st);
  } catch (e) {}
}

async function genSerial() {
  const s = document.getElementById('serialIn').value.trim();
  if (!s) { alert('Masukkan Serial Unit dulu!'); return; }
  await fetch('/api/generate?serial=' + encodeURIComponent(s));
  poll();
}

async function pancar(slot) {
  await fetch('/api/tx?slot=' + slot);
  poll();
}

async function resetCheck() {
  await fetch('/api/reset');
  poll();
}

document.getElementById('serialIn').addEventListener('keydown', e => {
  if (e.key === 'Enter') genSerial();
});

poll();
setInterval(poll, 400);
</script>
</body>
</html>
)rawliteral";

// ----------------------------------------------------------------------------
// HTTP API Handlers
// ----------------------------------------------------------------------------
void handleRoot() {
  server.send_P(200, "text/html", HTML_PAGE);
}

void handleGenerate() {
  if (server.hasArg("serial")) {
    setSerialAndGenerate(server.arg("serial"));
  }
  server.send(200, "application/json", "{\"ok\":true}");
}

void handleTx() {
  if (server.hasArg("slot")) {
    startTransmit(server.arg("slot").toInt());
  }
  server.send(200, "application/json", "{\"ok\":true}");
}

void handleReset() {
  for (int i = 0; i < 4; i++) verified[i] = false;
  lastRxCode  = 0;
  lastRxMatch = -1;
  server.send(200, "application/json", "{\"ok\":true}");
}

void handleStatus() {
  uint32_t remain = 0;
  if (txActive) {
    uint32_t el = millis() - txStartMs;
    remain = (el < TX_DURATION_MS) ? ((TX_DURATION_MS - el + 999UL) / 1000UL) : 0;
  }
  String json = "{";
  json += "\"serial\":\"" + activeSerial + "\",";
  json += "\"id20\":" + String(activeId20) + ",";
  json += "\"codes\":[" + String(btnCodes[0]) + "," + String(btnCodes[1]) + "," +
                          String(btnCodes[2]) + "," + String(btnCodes[3]) + "],";
  json += "\"verified\":[" + String(verified[0] ? "true" : "false") + "," +
                             String(verified[1] ? "true" : "false") + "," +
                             String(verified[2] ? "true" : "false") + "," +
                             String(verified[3] ? "true" : "false") + "],";
  json += "\"txActive\":" + String(txActive ? "true" : "false") + ",";
  json += "\"txSlot\":" + String(txSlot) + ",";
  json += "\"txRemain\":" + String(remain) + ",";
  json += "\"lastRxCode\":" + String(lastRxCode) + ",";
  json += "\"lastRxMatch\":" + String(lastRxMatch);
  json += "}";
  server.send(200, "application/json", json);
}

// ----------------------------------------------------------------------------
// Setup & Main Loop
// ----------------------------------------------------------------------------
void setup() {
  Serial.begin(115200);
  pinMode(PIN_LED, OUTPUT);
  digitalWrite(PIN_LED, HIGH); // OFF

  rf.enableTransmit(PIN_TX);
  rf.setProtocol(1);
  rf.setPulseLength(350);
  rf.setRepeatTransmit(4);
  rf.enableReceive(digitalPinToInterrupt(PIN_RX));

  WiFi.mode(WIFI_AP);
  WiFi.softAP(AP_SSID, AP_PASS);
  Serial.println();
  Serial.print(F("[BIKORA RF GEN] Wi-Fi AP: "));
  Serial.print(AP_SSID);
  Serial.print(F(" | URL: http://"));
  Serial.println(WiFi.softAPIP());

  server.on("/",             handleRoot);
  server.on("/api/generate", handleGenerate);
  server.on("/api/tx",       handleTx);
  server.on("/api/reset",    handleReset);
  server.on("/api/status",   handleStatus);
  server.begin();
}

void loop() {
  server.handleClient();
  uint32_t now = millis();

  // 1. Mode Transmisi (pancar 5 detik non-blocking)
  if (txActive) {
    if (now - txStartMs >= TX_DURATION_MS) {
      stopTransmit();
    } else if (now - txLastSendMs >= 80UL) {
      txLastSendMs = now;
      rf.send(btnCodes[txSlot], 24);
      digitalWrite(PIN_LED, ((now / 150UL) % 2) ? HIGH : LOW);
      yield();
    }
    return;
  }

  // 2. Matikan LED kedip verifikasi setelah 250 ms
  if (ledOffMs != 0 && now >= ledOffMs) {
    digitalWrite(PIN_LED, HIGH);
    ledOffMs = 0;
  }

  // 3. Mode Receiver (verifikasi otomatis tombol remote)
  if (rf.available()) {
    uint32_t code = (uint32_t)rf.getReceivedValue();
    rf.resetAvailable();
    if (code != 0 && (code != lastRxCode || now - lastRxMs > 300UL)) {
      lastRxCode  = code;
      lastRxMs    = now;
      lastRxMatch = -1;
      for (int i = 0; i < 4; i++) {
        if (btnCodes[i] != 0 && code == btnCodes[i]) {
          verified[i] = true;
          lastRxMatch = i;
          digitalWrite(PIN_LED, LOW); // Kedip LED biru tanda cocok
          ledOffMs = now + 250UL;
          break;
        }
      }
      Serial.printf("[RX] 0x%06lX (%lu) -> match=%d\n", code, code, lastRxMatch);
    }
  }
}
