#pragma once

// ============================================================================
// HTTP REST API, UPDATE FIRMWARE OTA & HALAMAN PAIRING REMOTE RF
// ============================================================================

String jsonEscapeSimple(const String& src);

void sendStatusResponse() {
  lastConnectedActivityMs = millis();
  String titleVal = alarmTriggered ? String(F("2")) : buildStatusCode5Bit();
  String html;
  html.reserve(112);
  html += F("<!DOCTYPE html><html><head><title>");
  html += titleVal;
  html += F("</title></head><body><p>");
  html += titleVal;
  html += F("</p></body></html>");
  server.sendHeader(F("Connection"), F("close"));
  server.send(200, F("text/html"), html);
  updateBeepTimer(millis());
  updateSeinTimer(millis());
}

void handleHandshake() {
  if (!checkHttpAuthAllowed()) return;
  lastConnectedActivityMs = millis();
  String json = buildHandshakeJson();
  server.sendHeader(F("Connection"), F("close"));
  server.send(200, F("application/json"), json);
}

inline bool rejectIfInSetupApMode() {
  if (!inSetupApMode) return false;
  server.sendHeader(F("Connection"), F("close"));
  server.send(409, F("text/plain"), F("Perangkat dalam Mode Pengaturan Awal. Selesaikan pengaturan Hotspot HP terlebih dahulu."));
  return true;
}

static bool guardHttpActionCooldown(bool allowDuringStarterBusy = false) {
  static unsigned long lastHttpActMs = 0UL;
  static char lastHttpUri[48] = "";
  unsigned long now = millis();
  String uri = server.uri();
  bool isSameUri = (lastHttpUri[0] != '\0') && uri.equalsIgnoreCase(lastHttpUri);
  if (isSameUri && lastHttpActMs != 0UL && (unsigned long)(now - lastHttpActMs) < 100UL) {
    sendStatusResponse();
    return false; // Debounce per-endpoint identik (100ms) tanpa menahan tombol berbeda
  }
  if (!allowDuringStarterBusy && (dsPhase != DS_IDLE || starterPreDelayActive)) {
    sendStatusResponse();
    return false; // Transisi starter sedang aktif (senyap)
  }
  copySafeCString(lastHttpUri, sizeof(lastHttpUri), uri.c_str());
  lastHttpActMs = now;
  return true;
}

void handleStatus()         { if (!checkHttpAuthAllowed()) return; sendStatusResponse(); }
void handleKontakOn()       { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown()) return; actionKontakOn();       sendStatusResponse(); }
void handleKontakOff()      { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode()) return; actionKontakOff();      sendStatusResponse(); }
void handleLangsungHidup()  { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown()) return; actionLangsungHidup();  sendStatusResponse(); }
void handleModeAman()       { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode()) return; actionModeAman();       sendStatusResponse(); }
void handleModeNormal()     { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown()) return; actionModeNormal();     sendStatusResponse(); }
void handleSeinOn()         { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown()) return; actionSeinOn();         sendStatusResponse(); }
void handleSeinOff()        { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode()) return; actionSeinOff();        sendStatusResponse(); }
void handleHazardToggle()   { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown()) return; actionHazardToggle();   sendStatusResponse(); }
void handleStarterPress()   { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode()) return; actionStarterPress();   sendStatusResponse(); }
void handleStarterRelease() { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode()) return; actionStarterRelease(); sendStatusResponse(); }
void handleAutoStartOn()    { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return; actionAutoStartOn();    sendStatusResponse(); }
void handleAutoStartOff()   { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return; actionAutoStartOff();   sendStatusResponse(); }
void handleModeBunyi()      { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return; actionModeBunyi();      sendStatusResponse(); }
void handleModeSenyap()     { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return; actionModeSenyap();     sendStatusResponse(); }
void handleRemotOn()        { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return; actionRemotOn();        sendStatusResponse(); }
void handleRemotOff()       { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return; actionRemotOff();       sendStatusResponse(); }
void handleGetarOn()        { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return; actionGetarOn();        sendStatusResponse(); }
void handleGetarOff()       { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return; actionGetarOff();       sendStatusResponse(); }
void handleBengkelOn()      { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return; actionModeBengkelOn();  sendStatusResponse(); }
void handleBengkelOff()     { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return; actionModeBengkelOff(); sendStatusResponse(); }
void handlePemanasanStart() {
  if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown()) return;
  unsigned long durMs = WARMUP_DEFAULT_MS;
  if (server.hasArg("durasi")) {
    long sec = server.arg("durasi").toInt();
    if (sec > 0) durMs = (unsigned long)sec * 1000UL;
  }
  actionPemanasanStart(durMs);
  sendStatusResponse();
}
void handlePemanasanBatal() { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return; actionPemanasanBatal(); sendStatusResponse(); }
void handleJarakPlus()      { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return; actionJarakPlus();      sendStatusResponse(); }
void handleJarakMin()       { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return; actionJarakMin();       sendStatusResponse(); }
void handleCariMotor()      { if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return; actionCariMotor();      sendStatusResponse(); }

void handleSleep() {
  if (!checkHttpAuthAllowed() || rejectIfInSetupApMode()) return;
  if (kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
    server.sendHeader(F("Connection"), F("close"));
    server.send(409, F("application/json"), F("{\"ok\":false,\"message\":\"Matikan kontak dan mesin motor terlebih dahulu sebelum masuk Mode Hemat Daya.\"}"));
    return;
  }
  if (cfg.rfNormal == 0) {
    server.sendHeader(F("Connection"), F("close"));
    server.send(409, F("application/json"), F("{\"ok\":false,\"message\":\"Remote fisik belum didaftarkan. Daftarkan tombol Buka Kunci terlebih dahulu agar perangkat dapat dibangunkan dari Mode Hemat Daya.\"}"));
    return;
  }
  if (!cfg.modeAman) {
    cfg.modeAman = true;
    saveConfig();
  }
  flushConfigNow();
  allRelaysOffSafe();
  sendStatusResponse();
  sleepPending = true;
  sleepPendingAtMs = millis() + 80UL;
}

void handleStarterCalValues(int crankVal, int pumpVal) {
  if (!checkHttpAuthAllowed() || rejectIfInSetupApMode()) return;
  lastConnectedActivityMs = millis();
  if (crankVal >= 0 || pumpVal >= 0) {
    if (crankVal < 0) crankVal = (int)cfg.starterCrankMs;
    if (pumpVal < 0)  pumpVal  = (int)cfg.fuelPumpDelayMs;
    if (!actionSetStarterCalibration(
          (uint16_t)constrain(crankVal, (int)STARTER_CRANK_MIN_MS, (int)STARTER_CRANK_MAX_MS),
          (uint16_t)constrain(pumpVal, (int)FUEL_PUMP_MIN_MS, (int)FUEL_PUMP_MAX_MS))) {
      server.sendHeader(F("Connection"), F("close"));
      server.send(409, F("application/json"), F("{\"ok\":false,\"message\":\"Tunggu proses starter selesai terlebih dahulu.\"}"));
      return;
    }
  }
  char respBuf[160];
  snprintf_P(
    respBuf,
    sizeof(respBuf),
    PSTR("{\"ok\":true,\"starterCrankMs\":%u,\"fuelPumpDelayMs\":%u,\"a0Baseline\":%d}"),
    (unsigned int)cfg.starterCrankMs,
    (unsigned int)cfg.fuelPumpDelayMs,
    starterA0Baseline
  );
  server.sendHeader(F("Connection"), F("close"));
  server.send(200, F("application/json"), respBuf);
}

void handleStarterCal() {
  handleStarterCalValues(server.hasArg("crank") ? server.arg("crank").toInt() : -1,
                         server.hasArg("pump") ? server.arg("pump").toInt() : -1);
}

void handleDiag() {
  if (!checkHttpAuthAllowed()) return;
  lastConnectedActivityMs = millis();
  char codeBuf[6];
  formatStatusCode5Bit(codeBuf);
  const int d0Raw = digitalRead(PIN_VIBRATION_SENSOR);
  const int d2Raw = digitalRead(PIN_KONTAK_FISIK);
  const int a0Raw = analogRead(PIN_STARTER_FISIK);

  char respBuf[570];
  snprintf(
    respBuf,
    sizeof(respBuf),
    "{\"ok\":true,\"board\":\"ESP32-C3 SuperMini\",\"firmware\":\"" FIRMWARE_VERSION "\",\"uptimeMs\":%lu,\"status\":\"%s\",\"d0Raw\":%d,\"d2Raw\":%d,\"a0Raw\":%d,\"a0Base\":%d,\"battV\":%.2f,\"tempC\":%.1f,\"ble\":%s,\"modeAman\":%s,\"kontakOn\":%s,\"alarm\":%s,\"silent\":%s,\"vibOn\":%s,\"vibCanMonitor\":%s,\"vibArmed\":%s,\"vibInGrace\":%s,\"vibInQuiet\":%s,\"vibInCool\":%s,\"vibAudioBusy\":%s,\"vibRawActive\":%s,\"vibPulseCount\":%u,\"vibHighDurMs\":%lu}",
    millis(),
    codeBuf,
    d0Raw,
    d2Raw,
    a0Raw,
    starterA0Baseline,
    cachedBatteryVolts,
    cachedTempC,
    bleClientConnected ? "true" : "false",
    cfg.modeAman ? "true" : "false",
    kontakOn ? "true" : "false",
    alarmTriggered ? "true" : "false",
    cfg.silentMode ? "true" : "false",
    cfg.vibrationSensorOn ? "true" : "false",
    vibDiagCanMonitor ? "true" : "false",
    vibDiagArmed ? "true" : "false",
    vibDiagInGrace ? "true" : "false",
    vibDiagInQuiet ? "true" : "false",
    vibDiagInCool ? "true" : "false",
    vibDiagAudioBusy ? "true" : "false",
    vibDiagRawActive ? "true" : "false",
    (unsigned int)vibDiagPulseCount,
    vibDiagHighDurMs
  );
  server.sendHeader(F("Connection"), F("close"));
  server.send(200, F("application/json"), respBuf);
}

// --- Endpoint Update Firmware OTA ---
static const char BIKORA_OTA_SIGNATURE_STAMP[] PROGMEM __attribute__((used)) =
  BIKORA_OTA_MAGIC_MARKER "|" FIRMWARE_VERSION ";";

void scanOtaMagicMarkerChunk(const uint8_t* data, size_t len) {
  if (otaMagicMarkerMatched || data == nullptr || len == 0) return;
  static const char MARKER[] = BIKORA_OTA_MAGIC_MARKER;
  const size_t markerLen = sizeof(MARKER) - 1;
  for (size_t i = 0; i < len; i++) {
    char ch = (char)data[i];
    if (ch == MARKER[otaMarkerMatchPos]) {
      otaMarkerMatchPos++;
      if (otaMarkerMatchPos >= markerLen) {
        otaMagicMarkerMatched = true;
        return;
      }
    } else {
      otaMarkerMatchPos = (ch == MARKER[0]) ? 1 : 0;
    }
  }
}

void handleOtaInfo() {
  if (!checkHttpAuthAllowed()) return;
  lastConnectedActivityMs = millis();
  // Referensikan stamp agar linker selalu mempertahankan penanda identitas resmi di biner .bin
  char stampFirst = pgm_read_byte(BIKORA_OTA_SIGNATURE_STAMP);
  (void)stampFirst;
  server.sendHeader(F("Connection"), F("close"));
  server.send(200, F("application/json"), F("{\"ok\":true,\"ota\":true,\"md5Required\":true,\"md5Supported\":true,\"signatureGuard\":true,\"vehicleType\":\"motor\",\"board\":\"ESP32-C3 SuperMini\",\"firmware\":\"" FIRMWARE_VERSION "\"}"));
}

static uint8_t cekHttpHmac(const String& rawCmdPath, char freshNonce[33]);

void handleOtaUploadChunk() {
  HTTPUpload& upload = server.upload();
  if (upload.status == UPLOAD_FILE_START) {
    lastConnectedActivityMs = millis();
    otaUploadSeen = true;
    otaUpdateAuthorized = false;
    otaUpdateSucceeded = false;
    otaMagicMarkerMatched = false;
    otaMarkerMatchPos = 0;
    otaErrorMessage = "";

    if (isAuthLocked(millis())) {
      otaErrorMessage = "Terlalu banyak percobaan Kode Perangkat salah. Tunggu 20 detik.";
      return;
    }
#if HTTP_HMAC_REQUIRED
    {
      // Upload hanya sah bila MD5 firmware ditandatangani HMAC (path bertanda tangan: ota/<md5>)
      String signedMd5 = server.header("X-Firmware-MD5");
      signedMd5.trim();
      signedMd5.toLowerCase();
      char freshNonce[33];
      if (!isValidMd5Hex32(signedMd5) || cekHttpHmac(String(F("ota/")) + signedMd5, freshNonce) != 0) {
        otaErrorMessage = F("Autentikasi pembaruan gagal. Gunakan aplikasi Autora terbaru.");
        return;
      }
    }
#endif
    resetAuthFailures();

    if (inSetupApMode) {
      otaErrorMessage = "Selesaikan Mode Pengaturan Awal terlebih dahulu sebelum memperbarui perangkat.";
      return;
    }
    if (cfg.modeAman) {
      otaErrorMessage = "Nonaktifkan Mode Aman terlebih dahulu sebelum memperbarui perangkat.";
      return;
    }
    if (kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
      otaErrorMessage = "Matikan kontak dan mesin motor terlebih dahulu sebelum memperbarui perangkat.";
      return;
    }
    cachedBatteryVolts = readBatteryVoltageV();
    if (cachedBatteryVolts > 5.0f && cachedBatteryVolts < OTA_MIN_BATTERY_V) {
      otaErrorMessage = "Tegangan aki terlalu rendah (<11.6V). Isi aki terlebih dahulu sebelum memperbarui perangkat.";
      return;
    }

    String expectedMd5 = server.hasHeader("X-Firmware-MD5")
      ? server.header("X-Firmware-MD5")
      : (server.hasArg("md5") ? server.arg("md5") : "");
    expectedMd5.trim();
    expectedMd5.toLowerCase();
    if (expectedMd5.length() != 32 || !isValidMd5Hex32(expectedMd5)) {
      otaErrorMessage = "Verifikasi keamanan berkas pembaruan tidak valid.";
      return;
    }

    flushConfigNow();
    allRelaysOffSafe();
    WiFi.setSleep(false);
    wifiModemSleepActive = false;
    rfSwitch.disableReceive();
    otaUpdateAuthorized = true;

    if (!Update.begin(UPDATE_SIZE_UNKNOWN, U_FLASH)) {
      otaUpdateAuthorized = false;
      rfAttachReceiver();
      otaErrorMessage = "Memori perangkat tidak mencukupi (kode " + String(Update.getError()) + ").";
      return;
    }
    Update.setMD5(expectedMd5.c_str());
  } else if (upload.status == UPLOAD_FILE_WRITE) {
    if (otaUpdateAuthorized && !Update.hasError()) {
      yield();
      if (upload.totalSize == 0) {
        // Hanya terima biner ESP32-C3 murni (0xE9); tolak gzip agar penanda identitas tidak bisa dilewati
        bool validMagic = upload.currentSize >= 1 && (upload.buf[0] == 0xE9);
        if (!validMagic) {
          Update.abort();
          otaUpdateAuthorized = false;
          rfAttachReceiver();
          otaErrorMessage = "Berkas pembaruan tidak cocok dengan perangkat motor ini.";
          return;
        }
      }
      scanOtaMagicMarkerChunk(upload.buf, upload.currentSize);
      esp_task_wdt_reset();
      if (Update.write(upload.buf, upload.currentSize) != upload.currentSize) {
        otaErrorMessage = "Gagal menyimpan pembaruan ke perangkat (kode " + String(Update.getError()) + ").";
      }
    }
  } else if (upload.status == UPLOAD_FILE_END) {
    if (otaUpdateAuthorized) {
      if (otaErrorMessage.length() == 0 && upload.totalSize < 65536UL) {
        Update.abort();
        otaErrorMessage = "Berkas pembaruan tidak lengkap atau terlalu kecil (minimal 64 KB).";
      } else if (otaErrorMessage.length() == 0 && !otaMagicMarkerMatched) {
        Update.abort();
        otaErrorMessage = "Berkas pembaruan ditolak: bukan berkas resmi Autora Pro.";
      } else if (otaErrorMessage.length() == 0) {
        if (Update.end(true)) {
          otaUpdateSucceeded = true;
        } else {
          otaErrorMessage = "Verifikasi berkas pembaruan gagal (kode " + String(Update.getError()) + ").";
        }
      } else {
        Update.abort();
      }
      if (!otaUpdateSucceeded) {
        rfAttachReceiver();
      }
    }
  } else if (upload.status == UPLOAD_FILE_ABORTED) {
    otaUploadSeen = false;
    if (otaUpdateAuthorized) {
      Update.abort();
      otaUpdateAuthorized = false;
      otaMagicMarkerMatched = false;
      otaMarkerMatchPos = 0;
      rfAttachReceiver();
      otaErrorMessage = "Pengiriman pembaruan dibatalkan sebelum selesai.";
    }
  }
}

void handleOtaFinished() {
  server.sendHeader(F("Connection"), F("close"));
  bool authLockedNow = isAuthLocked(millis());
  bool seenUpload = otaUploadSeen;
  bool succeeded = seenUpload && otaUpdateSucceeded && !authLockedNow;
  String errMsg = otaErrorMessage;

  // Bersihkan state global OTA setelah request selesai agar tidak bocor ke request berikutnya
  otaUploadSeen = false;
  otaUpdateSucceeded = false;
  otaUpdateAuthorized = false;
  otaMagicMarkerMatched = false;
  otaMarkerMatchPos = 0;
  otaErrorMessage = "";

  if (authLockedNow) {
    server.send(429, F("application/json"), F("{\"ok\":false,\"message\":\"Terlalu banyak percobaan Kode Perangkat salah. Tunggu 20 detik.\"}"));
    return;
  }
  if (!seenUpload) {
    server.send(400, F("application/json"), F("{\"ok\":false,\"message\":\"Berkas pembaruan tidak ditemukan pada permintaan.\"}"));
    return;
  }
  if (succeeded) {
    server.send(200, F("application/json"), F("{\"ok\":true,\"message\":\"Perangkat motor berhasil diperbarui. Memulai ulang...\"}"));
    forceBeepCount(3); // 3x Beep Pendek tanda pembaruan selesai & perangkat akan restart
    otaRebootPending = true;
    otaRebootAtMs = millis() + 950UL; // Beri waktu 950ms agar 3x beep selesai berbunyi utuh sebelum restart
  } else {
    String finalErr = errMsg.length() > 0 ? errMsg : String(F("Pembaruan perangkat gagal."));
    int httpCode = (finalErr.indexOf(F("Autentikasi")) >= 0) ? 401 : (finalErr.indexOf(F("kontak")) >= 0 ||
                    finalErr.indexOf(F("Mode Aman")) >= 0 ||
                    finalErr.indexOf(F("Mode Normal")) >= 0 ||
                    finalErr.indexOf(F("Pengaturan Awal")) >= 0 ||
                    finalErr.indexOf(F("aki")) >= 0) ? 409 : 400;
    String json = F("{\"ok\":false,\"message\":\"");
    json += jsonEscapeSimple(finalErr);
    json += F("\"}");
    server.send(httpCode, F("application/json"), json);
  }
}

// --- Halaman Web Pairing 4 Tombol Remote RF (HTML di web_portal_html.h) ---

void handleRfPairPage() {
  if (!checkHttpAuthAllowed()) return;
  lastConnectedActivityMs = millis();
  server.sendHeader(F("Connection"), F("close"));
  server.send(200, "text/html", RF_PAIR_HTML);
}

void handleRfStateJson() {
  if (!checkHttpAuthAllowed()) return;
  unsigned long now = millis();
  lastConnectedActivityMs = now;
  int learnLeftSec = 0;
  if (rfLearnTarget != RF_LEARN_NONE && rfLearnStartedMs != 0) {
    unsigned long elapsed = elapsedSince(now, rfLearnStartedMs);
    if (elapsed < RF_LEARN_TIMEOUT_MS) {
      learnLeftSec = (int)((RF_LEARN_TIMEOUT_MS - elapsed + 999UL) / 1000UL);
    }
  }
  String json;
  json.reserve(240);
  json += F("{\"ok\":true,\"remoteOn\":");
  json += (cfg.remoteFisikOn ? F("true") : F("false"));
  json += F(",\"modeAman\":");
  json += (cfg.modeAman ? F("true") : F("false"));
  json += F(",\"kontakOn\":");
  json += ((kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) ? F("true") : F("false"));
  json += F(",\"learning\":");
  json += String((int)rfLearnTarget);
  json += F(",\"learnLeftSec\":");
  json += String(learnLeftSec);
  json += F(",\"lastSeen\":");
  json += String(lastSeenRfCode);
  json += F(",\"normal\":");
  json += String(cfg.rfNormal);
  json += F(",\"aman\":");
  json += String(cfg.rfAman);
  json += F(",\"beep\":");
  json += String(cfg.rfBeep);
  json += F(",\"startStop\":");
  json += String(cfg.rfStartStop);
  json += '}';
  server.sendHeader(F("Connection"), F("close"));
  server.send(200, F("application/json"), json);
}

void handleRfLearnSlot(int slot) {
  if (!checkHttpAuthAllowed()) return;
  unsigned long now = millis();
  lastConnectedActivityMs = now;
  if (cfg.modeAman) {
    setRfLearnMode(RF_LEARN_NONE, now);
    server.sendHeader(F("Connection"), F("close"));
    server.send(409, F("text/plain"), F("Nonaktifkan Mode Aman terlebih dahulu sebelum mendaftarkan remote."));
    return;
  }
  if (kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
    setRfLearnMode(RF_LEARN_NONE, now);
    server.sendHeader(F("Connection"), F("close"));
    server.send(409, F("text/plain"), F("Matikan kontak dan mesin motor terlebih dahulu sebelum pairing remote."));
    return;
  }
  switch (slot) {
    case 1: setRfLearnMode(RF_LEARN_AMAN, now);      break;
    case 2: setRfLearnMode(RF_LEARN_NORMAL, now);    break;
    case 3: setRfLearnMode(RF_LEARN_BEEP, now);      break;
    case 4: setRfLearnMode(RF_LEARN_STARTSTOP, now); break;
    default:
      setRfLearnMode(RF_LEARN_NONE, now);
      server.sendHeader(F("Connection"), F("close"));
      server.send(400, F("text/plain"), F("Slot remote harus antara 1 hingga 4."));
      return;
  }
  server.sendHeader(F("Connection"), F("close"));
  server.send(200, F("text/plain"), F("OK"));
}

void handleRfLearnWeb() { handleRfLearnSlot(server.hasArg("slot") ? server.arg("slot").toInt() : 0); }

void handleRfCancelWeb() {
  if (!checkHttpAuthAllowed()) return;
  setRfLearnMode(RF_LEARN_NONE, millis());
  server.sendHeader(F("Connection"), F("close"));
  server.send(200, F("text/plain"), F("OK"));
}

void handleRfClearWeb() {
  if (!checkHttpAuthAllowed()) return;
  if (cfg.modeAman) {
    server.sendHeader(F("Connection"), F("close"));
    server.send(409, F("text/plain"), F("Nonaktifkan Mode Aman terlebih dahulu sebelum menghapus kode remote."));
    return;
  }
  if (kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
    server.sendHeader(F("Connection"), F("close"));
    server.send(409, F("text/plain"), F("Matikan kontak dan mesin motor terlebih dahulu sebelum menghapus kode remote."));
    return;
  }
  setRfLearnMode(RF_LEARN_NONE, millis());
  cfg.rfNormal = cfg.rfAman = cfg.rfBeep = cfg.rfStartStop = 0;
  saveConfig();
  flushConfigNow();
  forceLongBeepCount(1); // 1x Beep Panjang (450ms) tanda seluruh kode remote RF dihapus
  server.sendHeader(F("Connection"), F("close"));
  server.send(200, F("text/plain"), F("OK"));
}

// --- Endpoint Provisioning WiFi Hotspot (HTML di web_portal_html.h) ---

String jsonEscapeSimple(const String& src) {
  String out;
  out.reserve(src.length() + 8);
  for (size_t i = 0; i < src.length(); i++) {
    char c = src[i];
    if (c == '\\' || c == '"') {
      out += '\\';
      out += c;
    } else if (c >= 0x20) {
      out += c;
    }
  }
  return out;
}

void handleSetupInfo() {
  if (!checkHttpNotLocked()) return;
  lastConnectedActivityMs = millis();
  char serialHint[16];
  formatMaskedSerialHint(serialHint, sizeof(serialHint));
  String apName = setupApSsid.length() > 0 ? setupApSsid : buildSetupApSsid();
  char tmpApPass[64];
  bool usesSerialPass = buildSetupApPassword(tmpApPass, sizeof(tmpApPass));

  String json;
  json.reserve(320);
  json += F("{\"ok\":true,\"device\":\"");
  json += DEVICE_NAME;
  json += F("\",\"vehicleType\":\"motor\",\"firmware\":\"" FIRMWARE_VERSION "\",\"setupMode\":");
  json += (inSetupApMode ? F("true") : F("false"));
  json += F(",\"provisioned\":");
  json += (cfg.wifiProvisioned ? F("true") : F("false"));
  json += F(",\"serialHint\":\"");
  json += serialHint;
#if !COMMERCIAL_LOCKED_SETUP_AP
  if (inSetupApMode) {
    // Saat COMMERCIAL_LOCKED_SETUP_AP = false (belum cetak stiker Serial per boks), tampilkan Serial utuh
    // saat Setup AP agar aplikasi Bikora mengisi Kode Perangkat secara otomatis tanpa kabel USB.
    json += F("\",\"deviceSerial\":\"");
    json += jsonEscapeSimple(String(activeSerialPrefix()));
  }
#endif
  json += F("\",\"requireSerial\":");
  json += (REQUIRE_SERIAL_LOCK ? F("true") : F("false"));
  json += F(",\"apSsid\":\"");
  json += jsonEscapeSimple(apName);
  json += F("\",\"apPassMode\":\"");
  json += (usesSerialPass ? F("serial") : F("default"));
  json += F("\",\"apIp\":\"192.168.4.1\"}");

  server.sendHeader(F("Connection"), F("close"));
  server.send(200, F("application/json"), json);
}

void handleSetupPortalPage() {
  if (!checkHttpNotLocked()) return;
  if (!inSetupApMode) {
    server.sendHeader(F("Connection"), F("close"));
    server.send(404, F("text/plain"), F("Akses ditolak / perintah tidak dikenali."));
    return;
  }
  lastConnectedActivityMs = millis();
  server.sendHeader(F("Connection"), F("close"));
  server.send(200, "text/html", SETUP_WIFI_HTML);
}

void handleSetupWifiSubmitInternal(bool authenticatedWithSerial) {
  if (authenticatedWithSerial) {
    if (!checkHttpAuthAllowed()) return;
  } else {
    if (!checkHttpNotLocked()) return;
  }
  lastConnectedActivityMs = millis();
  if (kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
    server.sendHeader(F("Connection"), F("close"));
    server.send(409, F("application/json"), F("{\"ok\":false,\"message\":\"Matikan kontak dan mesin motor terlebih dahulu sebelum mengubah WiFi Hotspot.\"}"));
    return;
  }

  String ssid = server.hasArg("ssid") ? server.arg("ssid") : "";
  String pass = server.hasArg("pass") ? server.arg("pass") : "";
  String newSerial = server.hasArg("newSerial") ? server.arg("newSerial") : "";
  ssid.trim();
  ssid.replace("\r", "");
  ssid.replace("\n", "");
  pass.replace("\r", "");
  pass.replace("\n", "");
  newSerial.trim();

  if (ssid.length() < 1 || ssid.length() > 32) {
    server.sendHeader(F("Connection"), F("close"));
    server.send(400, F("application/json"), F("{\"ok\":false,\"message\":\"Nama Hotspot HP harus 1 hingga 32 karakter.\"}"));
    return;
  }
  if (pass.length() > 0 && (pass.length() < 8 || pass.length() > 63)) {
    server.sendHeader(F("Connection"), F("close"));
    server.send(400, F("application/json"), F("{\"ok\":false,\"message\":\"Sandi Hotspot harus 8 hingga 63 karakter (atau kosongkan jika tanpa sandi).\"}"));
    return;
  }

  // Izinkan kustomisasi Serial Number saat berada di Mode Setup AP (192.168.4.1) jika pengguna mengisi Serial baru yang valid
  bool serialUpdated = false;
  if (inSetupApMode && newSerial.length() > 0 && !newSerial.equalsIgnoreCase(activeSerialPrefix())) {
    if (!isValidSerialString(newSerial.c_str())) {
      server.sendHeader(F("Connection"), F("close"));
      server.send(400, F("application/json"), F("{\"ok\":false,\"message\":\"Kode Perangkat wajib 8 hingga 20 huruf/angka tanpa spasi.\"}"));
      return;
    }
    copySafeCString(cfg.deviceSerial, sizeof(cfg.deviceSerial), newSerial.c_str());
    emergencyPinDirty = true;
    saveConfig();
    flushConfigNow();
    serialUpdated = true;
  }

  pendingWifiSsid = ssid;
  pendingWifiPass = pass;
  wifiSwitchPending = true;
  wifiActionPendingAtMs = millis() + 550UL;
  forceBeepCount(2); // 2x Beep Pendek (115ms) tanda konfigurasi Hotspot berhasil disimpan

  String json;
  json.reserve(220);
  json += F("{\"ok\":true,\"message\":\"Hotspot '");
  json += jsonEscapeSimple(ssid);
  json += F("' tersimpan! Nyalakan Hotspot HP Anda, lalu gunakan Pencarian Otomatis di aplikasi.\",\"mode\":\"STA\"}");

  server.sendHeader(F("Connection"), F("close"));
  server.send(200, F("application/json"), json);
  if (serialUpdated) {
    // Jika Serial Number ikut diubah saat Setup AP, simpan WiFi dan jadwalkan restart non-blocking (600ms)
    // agar 2x Beep Pendek (115ms ON / 120ms OFF / 115ms ON) selesai berbunyi utuh sebelum modul reboot.
    copySafeCString(cfg.wifiSsid, sizeof(cfg.wifiSsid), ssid.c_str());
    copySafeCString(cfg.wifiPass, sizeof(cfg.wifiPass), pass.c_str());
    cfg.wifiProvisioned = true;
    saveConfig();
    flushConfigNow();
    wifiSwitchPending = false;
    otaRebootPending = true;
    otaRebootAtMs = millis() + 600UL;
  }
}

void handleSetupWifiSubmit() {
  handleSetupWifiSubmitInternal(true);
}

void handleSetupResetWifi() {
  if (!checkHttpAuthAllowed()) return;
  lastConnectedActivityMs = millis();
  if (cfg.modeAman) {
    server.sendHeader(F("Connection"), F("close"));
    server.send(409, F("application/json"), F("{\"ok\":false,\"message\":\"Nonaktifkan Mode Aman terlebih dahulu sebelum mengatur ulang koneksi WiFi.\"}"));
    return;
  }
  if (kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
    server.sendHeader(F("Connection"), F("close"));
    server.send(409, F("application/json"), F("{\"ok\":false,\"message\":\"Matikan kontak dan mesin motor terlebih dahulu sebelum mengatur ulang koneksi WiFi.\"}"));
    return;
  }
  wifiSwitchPending = false;
  wifiResetPending = true;
  wifiActionPendingAtMs = millis() + 450UL;
  server.sendHeader(F("Connection"), F("close"));
  server.send(200, F("application/json"), F("{\"ok\":true,\"message\":\"Pengaturan Hotspot dihapus. Perangkat masuk Mode Pengaturan Awal...\",\"mode\":\"AP\"}"));
}

// Registrasi upload multipart OTA (WebServer hanya memanggil callback upload pada route POST eksplisit;
// GET /<SERIAL>ota & seluruh route GET/POST serial lain ditangani case-insensitive oleh server.onNotFound untuk hemat heap)
void registerOtaPostVariants(const char* serialActive) {
  if (strlen(serialActive) == 0) return;
  const char* suffixes[2] = { "ota", "/ota" };
  String variants[3];
  int vCount = 0;
  String exact(serialActive);
  variants[vCount++] = exact;
  String up = exact; up.toUpperCase();
  if (!up.equals(exact)) variants[vCount++] = up;
  String lo = exact; lo.toLowerCase();
  if (!lo.equals(exact) && !lo.equals(up)) variants[vCount++] = lo;
  for (int i = 0; i < vCount; i++) {
    for (int s = 0; s < 2; s++) {
      String path = String("/") + variants[i] + suffixes[s];
      server.on(path.c_str(), HTTP_POST, handleOtaFinished, handleOtaUploadChunk);
    }
  }
}

// --- Registrasi Route HTTP Server (hanya dipakai saat REQUIRE_SERIAL_LOCK == false; mode Serial Lock diproses lewat onNotFound) ---
void registerRoute(const char* cmdPath, void (*fn)()) {
  if (!REQUIRE_SERIAL_LOCK) {
    server.on(String("/") + cmdPath, HTTP_GET, fn);
  }
}

// --- HTTP + HMAC-SHA256 Anti-Replay (Ring-Buffer 8 Nonce + Rolling X-Next-Nonce) ---
static const uint8_t       HTTP_NONCE_SLOTS  = 8;
static const unsigned long HTTP_NONCE_TTL_MS = 60000UL;
struct HttpNonceSlot {
  char          nonce[33];
  unsigned long issuedAtMs;
};
static HttpNonceSlot httpNonceRing[HTTP_NONCE_SLOTS] = {};
static uint8_t       httpNonceWriteIdx = 0;

static void issueHttpNonce(char outHex[33]) {
  generateRandomNonceHex(outHex);
  uint8_t idx = httpNonceWriteIdx % HTTP_NONCE_SLOTS;
  httpNonceWriteIdx = (uint8_t)((idx + 1) % HTTP_NONCE_SLOTS);
  memcpy(httpNonceRing[idx].nonce, outHex, 33);
  httpNonceRing[idx].issuedAtMs = millis();
}

static void handleHttpAuthNonce() {
  unsigned long now = millis();
  if (isAuthLocked(now)) {
    server.sendHeader(F("Connection"), F("close"));
    server.send(429, F("application/json"), F("{\"error\":\"RATE_LIMITED\",\"message\":\"Tunggu 20 detik.\"}"));
    return;
  }
  static IPAddress lastNonceIp;
  static unsigned long lastNonceAtMs = 0;
  IPAddress callerIp = server.client().remoteIP();
  if (lastNonceAtMs != 0 && callerIp == lastNonceIp && elapsedSince(now, lastNonceAtMs) < 250UL) {
    server.sendHeader(F("Connection"), F("close"));
    server.send(429, F("application/json"), F("{\"error\":\"RATE_LIMITED\",\"message\":\"Terlalu cepat.\"}"));
    return;
  }
  lastNonceIp = callerIp;
  lastNonceAtMs = (now == 0) ? 1UL : now;
  char nonceHex[33];
  issueHttpNonce(nonceHex);
  server.sendHeader(F("Connection"), F("close"));
  server.sendHeader(F("X-Next-Nonce"), nonceHex);
  String body;
  body.reserve(64);
  body += F("{\"nonce\":\"");
  body += nonceHex;
  body += F("\"}");
  server.send(200, F("application/json"), body);
}

// Hasil verifikasi tanda tangan HTTP: 0=sah, 1=terkunci, 2=header kurang, 3=nonce tidak berlaku, 4=tanda tangan salah.
// Tidak mengirim respons, sehingga aman dipanggil dari callback upload OTA.
static uint8_t cekHttpHmac(const String& rawCmdPath, char freshNonce[33]) {
  freshNonce[0] = '\0';
  unsigned long now = millis();
  if (isAuthLocked(now)) {
    return 1;
  }
  const char* serialActive = activeSerialPrefix();
  if (!REQUIRE_SERIAL_LOCK || strlen(serialActive) == 0) {
    return 0;
  }
  String nonceStr = server.header("X-Auth-Nonce");
  String sigStr   = server.header("X-Auth-Sig");
  nonceStr.trim();
  sigStr.trim();
  if (nonceStr.length() != 32 || sigStr.length() != 64) {
    recordAuthFailure(now);
    return 2;
  }
  int matchedSlot = -1;
  for (uint8_t i = 0; i < HTTP_NONCE_SLOTS; i++) {
    if (httpNonceRing[i].nonce[0] != '\0' &&
        elapsedSince(now, httpNonceRing[i].issuedAtMs) <= HTTP_NONCE_TTL_MS &&
        constantTimeEqualsIgnoreCaseHex(httpNonceRing[i].nonce, nonceStr.c_str(), 32)) {
      matchedSlot = (int)i;
      break;
    }
  }
  if (matchedSlot < 0) {
    issueHttpNonce(freshNonce);
    return 3;
  }
  String normCmd = rawCmdPath;
  while (normCmd.startsWith("/")) normCmd.remove(0, 1);
  normCmd.trim();
  normCmd.toLowerCase();
  String msg = nonceStr;
  msg.toLowerCase();
  msg += ':';
  msg += normCmd;
  char expectedHex[65];
  computeHmacSha256HexUpperKey(serialActive, msg.c_str(), expectedHex);
  if (!constantTimeEqualsIgnoreCaseHex(sigStr.c_str(), expectedHex, 64)) {
    recordAuthFailure(now);
    return 4;
  }
  httpNonceRing[matchedSlot].nonce[0] = '\0';
  httpNonceRing[matchedSlot].issuedAtMs = 0;
  resetAuthFailures();
  issueHttpNonce(freshNonce);
  return 0;
}

static bool verifyAndConsumeHttpHmac(const String& rawCmdPath) {
  char freshNonce[33];
  const uint8_t res = cekHttpHmac(rawCmdPath, freshNonce);
  if (freshNonce[0] != '\0') server.sendHeader(F("X-Next-Nonce"), freshNonce);
  if (res == 0) return true;
  server.sendHeader(F("Connection"), F("close"));
  if (res == 1) {
    server.send(429, F("application/json"), F("{\"error\":\"RATE_LIMITED\",\"message\":\"Tunggu 20 detik.\"}"));
  } else if (res == 2) {
    server.send(401, F("application/json"), F("{\"error\":\"HMAC_REQUIRED\",\"message\":\"Header X-Auth-Nonce & X-Auth-Sig wajib valid.\"}"));
  } else if (res == 3) {
    server.send(401, F("application/json"), F("{\"error\":\"NONCE_INVALID\",\"message\":\"Nonce kedaluwarsa atau sudah terpakai.\"}"));
  } else {
    server.send(401, F("application/json"), F("{\"error\":\"HMAC_INVALID\",\"message\":\"Tanda tangan HMAC tidak valid.\"}"));
  }
  return false;
}

// POST setup/wifi/<digest>: digest = HMAC(Kode Perangkat, ssid \n pass \n newSerial) ikut ditandatangani sebagai bagian path,
// sehingga isi form tidak bisa diganti di tengah jalan.
static bool signedWifiBodyMatches(const String& digestHex) {
  if (digestHex.length() != 64) return false;
  String msg = server.arg("ssid");
  msg += '\n';
  msg += server.arg("pass");
  msg += '\n';
  msg += server.arg("newSerial");
  char expectedHex[65];
  computeHmacSha256HexUpperKey(activeSerialPrefix(), msg.c_str(), expectedHex);
  return constantTimeEqualsIgnoreCaseHex(digestHex.c_str(), expectedHex, 64);
}

// Utilitas bertanda tangan (pairing RF, kalibrasi, info OTA): parameter menjadi bagian path supaya ikut ditandatangani
static bool dispatchMotorSignedUtility(const String& subCmd) {
  if      (subCmd.equalsIgnoreCase("ota"))      { handleOtaInfo();     return true; }
  else if (subCmd.equalsIgnoreCase("rfstate"))  { handleRfStateJson(); return true; }
  else if (subCmd.equalsIgnoreCase("rfcancel")) { handleRfCancelWeb(); return true; }
  else if (subCmd.equalsIgnoreCase("rfclear"))  { handleRfClearWeb();  return true; }
  else if (startsWithIgnoreCase(subCmd, "rflearn/")) { handleRfLearnSlot(subCmd.substring(8).toInt()); return true; }
  else if (startsWithIgnoreCase(subCmd, "startercal/")) {
    String args = subCmd.substring(11);
    int sep = args.indexOf('/');
    if (sep <= 0) return false;
    handleStarterCalValues(args.substring(0, sep).toInt(), args.substring(sep + 1).toInt());
    return true;
  }
  return false;
}

// Status lengkap motor bisa melewati 900 karakter, jadi semua jalur HTTP memakai satu buffer 1280 yang sama.
static void kirimStatusJson() {
  static char statusJsonBuf[1280];
  if (formatWsStatusJson(statusJsonBuf, sizeof(statusJsonBuf), nullptr) == 0) {
    sendStatusResponse();
    return;
  }
  server.sendHeader(F("Connection"), F("close"));
  server.send(200, F("application/json"), statusJsonBuf);
}

static bool dispatchMotorHttpControlCmd(const String& subCmd) {
  if (subCmd.length() == 0 || subCmd.equalsIgnoreCase("sistem/status")) {
    // JSON lengkap (termasuk "warmup") agar aplikasi tahu pemanasan sudah diambil alih pengendara
    if (!checkHttpAuthAllowed()) return true;
    kirimStatusJson();
    return true;
  }
  else if (subCmd.equalsIgnoreCase("sistem/info"))                               { handleHandshake(); return true; }
  else if (subCmd.equalsIgnoreCase("sistem/diagnostik"))                         { handleDiag(); return true; }
  else if (subCmd.equalsIgnoreCase("kontak/on"))                                 { handleKontakOn(); return true; }
  else if (subCmd.equalsIgnoreCase("kontak/off"))                                { handleKontakOff(); return true; }
  else if (subCmd.equalsIgnoreCase("starter/tekan"))                             { handleStarterPress(); return true; }
  else if (subCmd.equalsIgnoreCase("starter/lepas"))                             { handleStarterRelease(); return true; }
  else if (subCmd.equalsIgnoreCase("mesin/start"))                               { handleLangsungHidup(); return true; }
  else if (subCmd.equalsIgnoreCase("mesin/stop"))                                { handleKontakOff(); return true; }
  else if (subCmd.equalsIgnoreCase("mesin/pemanasan"))                           { handlePemanasanStart(); return true; }
  else if (subCmd.equalsIgnoreCase("mesin/pemanasan/batal"))                     { handlePemanasanBatal(); return true; }
  else if (startsWithIgnoreCase(subCmd, "mesin/pemanasan/")) {
    if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown()) return true;
    long sec = subCmd.substring(16).toInt();
    unsigned long durMs = (sec > 0) ? ((unsigned long)sec * 1000UL) : WARMUP_DEFAULT_MS;
    actionPemanasanStart(durMs);
    sendStatusResponse();
    return true;
  }
  else if (subCmd.equalsIgnoreCase("keamanan/aman"))                             { handleModeAman(); return true; }
  else if (subCmd.equalsIgnoreCase("keamanan/normal"))                           { handleModeNormal(); return true; }
  else if (subCmd.equalsIgnoreCase("lampu/sein/on"))                             { handleSeinOn(); return true; }
  else if (subCmd.equalsIgnoreCase("lampu/sein/off"))                            { handleSeinOff(); return true; }
  else if (subCmd.equalsIgnoreCase("lampu/hazard"))                              { handleHazardToggle(); return true; }
  else if (subCmd.equalsIgnoreCase("fitur/proximity/on"))                        { handleAutoStartOn(); return true; }
  else if (subCmd.equalsIgnoreCase("fitur/proximity/off"))                       { handleAutoStartOff(); return true; }
  else if (subCmd.equalsIgnoreCase("fitur/proximity/jauh"))                      { handleJarakPlus(); return true; }
  else if (subCmd.equalsIgnoreCase("fitur/proximity/dekat"))                     { handleJarakMin(); return true; }
  else if (subCmd.equalsIgnoreCase("fitur/senyap/on"))                           { handleModeSenyap(); return true; }
  else if (subCmd.equalsIgnoreCase("fitur/senyap/off"))                          { handleModeBunyi(); return true; }
  else if (subCmd.equalsIgnoreCase("fitur/remote_rf/on"))                        { handleRemotOn(); return true; }
  else if (subCmd.equalsIgnoreCase("fitur/remote_rf/off"))                       { handleRemotOff(); return true; }
  else if (subCmd.equalsIgnoreCase("fitur/getar/on"))                            { handleGetarOn(); return true; }
  else if (subCmd.equalsIgnoreCase("fitur/getar/off"))                           { handleGetarOff(); return true; }
  else if (startsWithIgnoreCase(subCmd, "fitur/getar/level/")) {
    if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return true;
    int lv = subCmd.substring(18).toInt();
    if (lv >= 1 && lv <= 3) {
      actionSetGetarLevel((uint8_t)lv);
    }
    sendStatusResponse();
    return true;
  }
  else if (startsWithIgnoreCase(subCmd, "fitur/cutoff_begal/")) {
    if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return true;
    const long sec = subCmd.substring(19).toInt();
    if (subCmd.length() > 19 && isDigit(subCmd.charAt(19)) && validCutoffSec(sec)) actionSetCutoffBegalSec((uint8_t)sec);
    sendStatusResponse();
    return true;
  }
  else if (startsWithIgnoreCase(subCmd, "fitur/pinjam/")) {
    if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return true;
    if (setLoanHours(subCmd.substring(13).c_str())) { queueBeep(loanMin > 0 ? 2 : 1); broadcastWsStatus(); }
    kirimStatusJson();
    return true;
  }
  else if (startsWithIgnoreCase(subCmd, "fitur/anti_begal_kunci/")) {
    if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return true;
    int sec = subCmd.substring(23).toInt();
    if (sec == 0 || sec == 10 || sec == 15 || sec == 20) {
      actionSetAntiBegalKeySec((uint8_t)sec);
    }
    sendStatusResponse();
    return true;
  }
  else if (subCmd.equalsIgnoreCase("fitur/rf_tanpa_hp/on")) {
    if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return true;
    actionSetRfAllowNoPhone(true);
    kirimStatusJson();
    return true;
  }
  else if (subCmd.equalsIgnoreCase("fitur/rf_tanpa_hp/off")) {
    if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return true;
    actionSetRfAllowNoPhone(false);
    kirimStatusJson();
    return true;
  }
  else if (startsWithIgnoreCase(subCmd, "fitur/kalibrasi_aki/")) {
    if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return true;
    int mv = subCmd.substring(20).toInt();
    if (mv >= BATTERY_OFFSET_MV_MIN && mv <= BATTERY_OFFSET_MV_MAX) {
      actionSetBatOffsetMv((int16_t)mv);
      kirimStatusJson();
    } else {
      server.sendHeader(F("Connection"), F("close"));
      server.send(400, F("text/plain"), F("Offset kalibrasi aki harus antara -500 sampai +500 mV."));
    }
    return true;
  }
  else if (startsWithIgnoreCase(subCmd, "fitur/pin_darurat/set/")) {
    if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return true;
    String pinArg = subCmd.substring(22);
    pinArg.trim();
    if (pinArg.length() == 4 && actionSetEmergencyPin(pinArg.c_str())) {
      sendStatusResponse();
    } else {
      server.sendHeader(F("Connection"), F("close"));
      server.send(400, F("text/plain"), F("PIN darurat harus 4 digit angka 1-5."));
    }
    return true;
  }
  else if (subCmd.equalsIgnoreCase("fitur/pin_darurat/off")) {
    if (!checkHttpAuthAllowed() || rejectIfInSetupApMode() || !guardHttpActionCooldown(true)) return true;
    actionDisableEmergencyPin();
    sendStatusResponse();
    return true;
  }
  else if (subCmd.equalsIgnoreCase("fitur/bengkel/on"))                          { handleBengkelOn(); return true; }
  else if (subCmd.equalsIgnoreCase("fitur/bengkel/off"))                         { handleBengkelOff(); return true; }
  else if (subCmd.equalsIgnoreCase("pencarian/bunyi"))                           { handleCariMotor(); return true; }
  else if (subCmd.equalsIgnoreCase("daya/hemat"))                                { handleSleep(); return true; }
  else if (subCmd.equalsIgnoreCase("wifi/on")) {
    if (!checkHttpAuthAllowed() || rejectIfInSetupApMode()) return true;
    wifiParkPending = false;
    wakeWifiRadioOnDemand(millis());
    sendStatusResponse();
    return true;
  }
  else if (subCmd.equalsIgnoreCase("wifi/off")) {
    if (!checkHttpAuthAllowed() || rejectIfInSetupApMode()) return true;
    sendStatusResponse();
    wifiParkPending = true;
    wifiParkPendingAtMs = millis() + 80UL;
    return true;
  }
  return false;
}

void setupWebRoutes() {
  const char* serialActive = activeSerialPrefix();
  static const char* COLLECTED_HEADERS[] = { "X-Firmware-MD5", "X-Auth-Nonce", "X-Auth-Sig" };
  server.collectHeaders(COLLECTED_HEADERS, static_cast<size_t>(3));

  // Endpoint informasi provisioning (tanpa membocorkan plaintext Serial), Nonce HMAC & Portal Web Setup AP
  server.on("/setup/info", HTTP_GET, handleSetupInfo);
  server.on("/", HTTP_GET, handleSetupPortalPage);
  server.on("/auth/nonce", HTTP_GET, handleHttpAuthNonce);

  registerRoute("sistem/status",          handleStatus);
#if !HTTP_HMAC_REQUIRED
  registerRoute("kontak/on",              handleKontakOn);
  registerRoute("kontak/off",             handleKontakOff);
  registerRoute("starter/tekan",          handleStarterPress);
  registerRoute("starter/lepas",          handleStarterRelease);
  registerRoute("mesin/start",            handleLangsungHidup);
  registerRoute("mesin/stop",             handleKontakOff);
  registerRoute("keamanan/aman",          handleModeAman);
  registerRoute("keamanan/normal",        handleModeNormal);
  registerRoute("lampu/sein/on",          handleSeinOn);
  registerRoute("lampu/sein/off",         handleSeinOff);
  registerRoute("lampu/hazard",           handleHazardToggle);
  registerRoute("fitur/proximity/on",     handleAutoStartOn);
  registerRoute("fitur/proximity/off",    handleAutoStartOff);
  registerRoute("fitur/proximity/jauh",   handleJarakPlus);
  registerRoute("fitur/proximity/dekat",  handleJarakMin);
  registerRoute("fitur/senyap/on",        handleModeSenyap);
  registerRoute("fitur/senyap/off",       handleModeBunyi);
  registerRoute("fitur/remote_rf/on",     handleRemotOn);
  registerRoute("fitur/remote_rf/off",    handleRemotOff);
  registerRoute("fitur/getar/on",         handleGetarOn);
  registerRoute("fitur/getar/off",        handleGetarOff);
  registerRoute("fitur/bengkel/on",       handleBengkelOn);
  registerRoute("fitur/bengkel/off",      handleBengkelOff);
  registerRoute("mesin/pemanasan",        handlePemanasanStart);
  registerRoute("mesin/pemanasan/batal",  handlePemanasanBatal);
  registerRoute("pencarian/bunyi",        handleCariMotor);
  registerRoute("daya/hemat",             handleSleep);
#endif

  // Handshake kapabilitas & diagnostik live sensor (dilindungi Serial Lock)
  registerRoute("sistem/info",            handleHandshake);
  registerRoute("sistem/diagnostik",      handleDiag);

  // Pairing 4 Tombol Remote RF lewat Browser HP / Aplikasi (dilindungi Serial Lock)
  registerRoute("rf",             handleRfPairPage);
  registerRoute("rfstate",        handleRfStateJson);
  registerRoute("rflearn",        handleRfLearnWeb);
  registerRoute("rfcancel",       handleRfCancelWeb);
  registerRoute("rfclear",        handleRfClearWeb);
  registerRoute("startercal",     handleStarterCal);

  // Provisioning WiFi Hotspot (dilindungi Serial Lock, mendukung GET & POST lewat onNotFound)
  if (!REQUIRE_SERIAL_LOCK) {
    server.on("/startercal", HTTP_POST, handleStarterCal);
    server.on("/setup/wifi", HTTP_GET, handleSetupWifiSubmit);
    server.on("/setup/wifi", HTTP_POST, handleSetupWifiSubmit);
  }

  // Update Firmware OTA lewat WiFi (dilindungi Serial Lock, POST upload multipart eksplisit)
  if (!REQUIRE_SERIAL_LOCK) {
    server.on("/ota", HTTP_GET, handleOtaInfo);
    server.on("/ota", HTTP_POST, handleOtaFinished, handleOtaUploadChunk);
  }
#if HTTP_HMAC_REQUIRED
  // Kode Perangkat adalah kunci HMAC -> tidak boleh muncul di URL. Upload ditandatangani lewat header.
  server.on("/cmd/ota", HTTP_POST, handleOtaFinished, handleOtaUploadChunk);
  (void)serialActive;
#else
  registerOtaPostVariants(serialActive);
#endif

  server.onNotFound([]() {
    String uri = server.uri();
    if (uri.equalsIgnoreCase(F("/favicon.ico")) || uri.equalsIgnoreCase(F("/robots.txt"))) {
      server.send(404, F("text/plain"), F("Not found"));
      return;
    }

    String normUri = uri;
    while (normUri.startsWith("/")) normUri.remove(0, 1);
    normUri.replace("%20", " ");

    // 0) Pengaturan WiFi bertanda tangan: POST /cmd/setup/...
    if (server.method() == HTTP_POST && startsWithIgnoreCase(normUri, "cmd/setup/")) {
      String subCmd = normUri.substring(4);
      subCmd.trim();
      if (!verifyAndConsumeHttpHmac(subCmd)) return;
      if (subCmd.equalsIgnoreCase("setup/resetwifi")) { handleSetupResetWifi(); return; }
      if (startsWithIgnoreCase(subCmd, "setup/wifi/") && signedWifiBodyMatches(subCmd.substring(11))) {
        handleSetupWifiSubmitInternal(true);
        return;
      }
      server.sendHeader(F("Connection"), F("close"));
      server.send(400, F("application/json"), F("{\"ok\":false,\"message\":\"Permintaan pengaturan tidak valid.\"}"));
      return;
    }

    // 1) Jalur HTTP + HMAC-SHA256 Anti-Replay: GET /cmd/<perintah>
    if (server.method() == HTTP_GET && startsWithIgnoreCase(normUri, "cmd/")) {
      String subCmd = normUri.substring(4);
      while (subCmd.startsWith("/")) subCmd.remove(0, 1);
      subCmd.trim();
      if (!verifyAndConsumeHttpHmac(subCmd)) return;
      if (dispatchMotorSignedUtility(subCmd)) return;
      if (dispatchMotorHttpControlCmd(subCmd)) return;
      server.sendHeader(F("Connection"), F("close"));
      server.send(404, F("text/plain"), F("Perintah tidak dikenali."));
      return;
    }

    const char* activeSn = activeSerialPrefix();
    // 2) Fallback HTTP GET/POST case-insensitive untuk Serial Prefix (mis. srm... / SRM...)
    if ((server.method() == HTTP_GET || server.method() == HTTP_POST) && strlen(activeSn) > 0) {
      String prefix = String(activeSn);
      if (startsWithIgnoreCase(normUri, prefix)) {
        String subCmd = normUri.substring(prefix.length());
        while (subCmd.startsWith("/")) subCmd.remove(0, 1);
        subCmd.trim();
#if HTTP_HMAC_REQUIRED
        // Di jaringan Hotspot, URL berisi Kode Perangkat bisa disadap -> hanya diterima di Setup AP (WPA2 per unit)
        if (!inSetupApMode) {
          server.sendHeader(F("Connection"), F("close"));
          server.send(403, F("application/json"), F("{\"ok\":false,\"error\":\"HTTP_HMAC_REQUIRED\",\"message\":\"Perbarui aplikasi Autora: jalur lama tanpa tanda tangan sudah ditutup.\"}"));
          return;
        }
#endif
        if      (subCmd.equalsIgnoreCase("setup/wifi"))                                                  { handleSetupWifiSubmit(); return; }
        else if (subCmd.equalsIgnoreCase("setup/resetwifi"))                                             { handleSetupResetWifi(); return; }
        else if (subCmd.equalsIgnoreCase("startercal"))                                                  { handleStarterCal(); return; }
        else if (server.method() == HTTP_GET) {
          if      (subCmd.length() == 0 || subCmd.equalsIgnoreCase("sistem/status"))     { handleStatus(); return; }
          else if (subCmd.equalsIgnoreCase("sistem/info"))                               { handleHandshake(); return; }
          else if (subCmd.equalsIgnoreCase("sistem/diagnostik"))                         { handleDiag(); return; }
          else if (subCmd.equalsIgnoreCase("rf"))                                        { handleRfPairPage(); return; }
          else if (subCmd.equalsIgnoreCase("rfstate"))                                   { handleRfStateJson(); return; }
          else if (subCmd.equalsIgnoreCase("rflearn"))                                   { handleRfLearnWeb(); return; }
          else if (subCmd.equalsIgnoreCase("rfcancel"))                                  { handleRfCancelWeb(); return; }
          else if (subCmd.equalsIgnoreCase("rfclear"))                                   { handleRfClearWeb(); return; }
          else if (subCmd.equalsIgnoreCase("ota"))                                       { handleOtaInfo(); return; }
#if HTTP_HMAC_REQUIRED
          server.sendHeader(F("Connection"), F("close"));
          server.send(403, F("application/json"), F("{\"error\":\"HTTP_HMAC_REQUIRED\",\"message\":\"Gunakan jalur /cmd/<perintah> dengan HMAC-SHA256.\"}"));
          return;
#else
          if (dispatchMotorHttpControlCmd(subCmd)) return;
#endif
        }
      }
    }

#if !COMMERCIAL_LOCKED_SETUP_AP
    // Saat modul berada di Mode Setup AP (192.168.4.1) pada mode praktis (tanpa stiker Serial),
    // izinkan submit /setup/wifi langsung agar pengguna dapat menyimpan Hotspot sekaligus mengganti Serial tanpa USB.
    // Bila COMMERCIAL_LOCKED_SETUP_AP = true, submit wajib memakai prefix /<SERIAL>setup/wifi yang valid.
    if (inSetupApMode && (server.method() == HTTP_GET || server.method() == HTTP_POST)) {
      String cleanPath = uri;
      while (cleanPath.startsWith("/")) cleanPath.remove(0, 1);
      cleanPath.trim();
      if (cleanPath.equalsIgnoreCase("setup/wifi") || cleanPath.endsWith("setup/wifi")) {
        handleSetupWifiSubmitInternal(false);
        return;
      }
    }
#endif

    unsigned long now = millis();
    if (isAuthLocked(now)) {
      server.sendHeader(F("Connection"), F("close"));
      server.send(429, F("text/plain"), F("Terlalu banyak percobaan Kode Perangkat salah. Tunggu 20 detik."));
      return;
    }
    recordAuthFailure(now);
    server.sendHeader(F("Connection"), F("close"));
    server.send(404, F("text/plain"), F("Akses ditolak / perintah tidak dikenali."));
  });
  server.begin();
}
