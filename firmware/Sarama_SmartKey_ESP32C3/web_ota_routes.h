#pragma once

// ============================================================================
// HTTP: STATUS, PERINTAH BERTANDA TANGAN, PENDAFTARAN REMOTE, PORTAL SETUP & UPDATE OTA
// Hak akses diperiksa sekali di setupWebRoutes(); handler di bawah hanya mengerjakan tugasnya.
// ============================================================================

static void sendHttpText(int code, const __FlashStringHelper* text) {
  server.sendHeader(F("Connection"), F("close"));
  server.send(code, F("text/plain"), text);
}

// Status lengkap yang sama dengan jalur WebSocket dan Bluetooth
static void kirimStatusHttp() {
  static char buf[1280];
  lastConnectedActivityMs = millis();
  if (formatWsStatusJson(buf, sizeof(buf), nullptr, lastWifiRssi()) == 0) {
    sendHttpText(500, F("Status belum tersedia."));
    return;
  }
  server.sendHeader(F("Connection"), F("close"));
  server.send(200, F("application/json"), buf);
  updateBeepTimer(millis());
#if defined(ESP32)
  updateSeinTimer(millis());
#endif
}

void handleDiag() {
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
  sendHttpJson(200, respBuf);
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
  lastConnectedActivityMs = millis();
  // Referensikan stamp agar linker selalu mempertahankan penanda identitas resmi di biner .bin
  char stampFirst = pgm_read_byte(BIKORA_OTA_SIGNATURE_STAMP);
  (void)stampFirst;
  sendHttpJson(200, F("{\"ok\":true,\"ota\":true,\"md5Required\":true,\"md5Supported\":true,\"signatureGuard\":true,\"vehicleType\":\"motor\",\"board\":\"ESP32-C3 SuperMini\",\"firmware\":\"" FIRMWARE_VERSION "\"}"));
}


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

    if (isAuthLocked(httpPeerIp(), millis())) {
      otaErrorMessage = F("Terlalu banyak percobaan Kode Perangkat salah. Tunggu 20 detik.");
      return;
    }
    String expectedMd5;
    if (!otaUploadSah(expectedMd5)) {
      otaErrorMessage = F("Autentikasi pembaruan gagal. Gunakan aplikasi Autora terbaru.");
      return;
    }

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
  bool authLockedNow = isAuthLocked(httpPeerIp(), millis());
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

// --- Pendaftaran 4 Tombol Remote (dipakai aplikasi) ---

void handleRfStateJson() {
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
  sendHttpJson(200, json);
}

void handleRfLearnSlot(int slot) {
  unsigned long now = millis();
  lastConnectedActivityMs = now;
  if (cfg.modeAman) {
    setRfLearnMode(RF_LEARN_NONE, now);
    sendHttpText(409, F("Nonaktifkan Mode Aman terlebih dahulu sebelum mendaftarkan remote."));
    return;
  }
  if (kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
    setRfLearnMode(RF_LEARN_NONE, now);
    sendHttpText(409, F("Matikan kontak dan mesin motor terlebih dahulu sebelum pairing remote."));
    return;
  }
  switch (slot) {
    case 1: setRfLearnMode(RF_LEARN_AMAN, now);      break;
    case 2: setRfLearnMode(RF_LEARN_NORMAL, now);    break;
    case 3: setRfLearnMode(RF_LEARN_BEEP, now);      break;
    case 4: setRfLearnMode(RF_LEARN_STARTSTOP, now); break;
    default:
      setRfLearnMode(RF_LEARN_NONE, now);
      sendHttpText(400, F("Slot remote harus antara 1 hingga 4."));
      return;
  }
  sendHttpText(200, F("OK"));
}

void handleRfCancel() {
  setRfLearnMode(RF_LEARN_NONE, millis());
  sendHttpText(200, F("OK"));
}

void handleRfClear() {
  if (cfg.modeAman) {
    sendHttpText(409, F("Nonaktifkan Mode Aman terlebih dahulu sebelum menghapus kode remote."));
    return;
  }
  if (kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
    sendHttpText(409, F("Matikan kontak dan mesin motor terlebih dahulu sebelum menghapus kode remote."));
    return;
  }
  setRfLearnMode(RF_LEARN_NONE, millis());
  cfg.rfNormal = cfg.rfAman = cfg.rfBeep = cfg.rfStartStop = 0;
  saveConfig();
  flushConfigNow();
  forceLongBeepCount(1); // 1x Beep Panjang (450ms) tanda seluruh kode remote RF dihapus
  sendHttpText(200, F("OK"));
}

// --- Endpoint Provisioning WiFi Hotspot (HTML di web_portal_html.h) ---

void handleSetupInfo() {
  if (!checkHttpNotLocked()) return;
  lastConnectedActivityMs = millis();
  char serialHint[16];
  formatMaskedSerialHint(activeSerialPrefix(), serialHint, sizeof(serialHint));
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
  json += F("\",\"requireSerial\":");
  json += (REQUIRE_SERIAL_LOCK ? F("true") : F("false"));
  json += F(",\"apSsid\":\"");
  json += jsonEscapeSimple(apName);
  json += F("\",\"apPassMode\":\"");
  json += (usesSerialPass ? F("serial") : F("default"));
  json += F("\",\"apIp\":\"192.168.4.1\"}");

  sendHttpJson(200, json);
}

void handleSetupPortalPage() {
  if (!checkHttpNotLocked()) return;
  if (!inSetupApMode) {
    sendHttpText(404, F("Akses ditolak / perintah tidak dikenali."));
    return;
  }
  lastConnectedActivityMs = millis();
  server.sendHeader(F("Connection"), F("close"));
  server.send(200, "text/html", SETUP_WIFI_HTML);
}

void handleSetupWifiSubmit() {
  lastConnectedActivityMs = millis();
  if (kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
    sendHttpJson(409, F("{\"ok\":false,\"message\":\"Matikan kontak dan mesin motor terlebih dahulu sebelum mengubah WiFi Hotspot.\"}"));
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
    sendHttpJson(400, F("{\"ok\":false,\"message\":\"Nama Hotspot HP harus 1 hingga 32 karakter.\"}"));
    return;
  }
  if (pass.length() > 0 && (pass.length() < 8 || pass.length() > 63)) {
    sendHttpJson(400, F("{\"ok\":false,\"message\":\"Sandi Hotspot harus 8 hingga 63 karakter (atau kosongkan jika tanpa sandi).\"}"));
    return;
  }

  // Izinkan kustomisasi Serial Number saat berada di Mode Setup AP (192.168.4.1) jika pengguna mengisi Serial baru yang valid
  bool serialUpdated = false;
  if (inSetupApMode && newSerial.length() > 0 && !newSerial.equalsIgnoreCase(activeSerialPrefix())) {
    if (!isValidSerialString(newSerial.c_str())) {
      sendHttpJson(400, F("{\"ok\":false,\"message\":\"Kode Perangkat wajib 8 hingga 20 huruf/angka tanpa spasi.\"}"));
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

  sendHttpJson(200, json);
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

void handleSetupResetWifi() {
  lastConnectedActivityMs = millis();
  if (cfg.modeAman) {
    sendHttpJson(409, F("{\"ok\":false,\"message\":\"Nonaktifkan Mode Aman terlebih dahulu sebelum mengatur ulang koneksi WiFi.\"}"));
    return;
  }
  if (kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
    sendHttpJson(409, F("{\"ok\":false,\"message\":\"Matikan kontak dan mesin motor terlebih dahulu sebelum mengatur ulang koneksi WiFi.\"}"));
    return;
  }
  wifiSwitchPending = false;
  wifiResetPending = true;
  wifiActionPendingAtMs = millis() + 450UL;
  sendHttpJson(200, F("{\"ok\":true,\"message\":\"Pengaturan Hotspot dihapus. Perangkat masuk Mode Pengaturan Awal...\",\"mode\":\"AP\"}"));
}

// Utilitas yang hanya punya jalur HTTP. Parameter menjadi bagian path supaya ikut ditandatangani.
static bool layaniUtilitasHttp(const String& subCmd) {
  if      (subCmd.equalsIgnoreCase("sistem/diagnostik")) handleDiag();
  else if (subCmd.equalsIgnoreCase("ota"))               handleOtaInfo();
  else if (subCmd.equalsIgnoreCase("rfstate"))           handleRfStateJson();
  else if (subCmd.equalsIgnoreCase("rfcancel"))          handleRfCancel();
  else if (subCmd.equalsIgnoreCase("rfclear"))           handleRfClear();
  else if (startsWithIgnoreCase(subCmd, "rflearn/"))     handleRfLearnSlot(subCmd.substring(8).toInt());
  else return false;
  return true;
}

// Info dan status: boleh dibaca kapan pun, termasuk dari portal Setup
static bool layaniInfoHttp(const String& subCmd) {
  if (subCmd.equalsIgnoreCase("sistem/info")) {
    lastConnectedActivityMs = millis();
    sendHttpJson(200, buildHandshakeJson());
    return true;
  }
  if (subCmd.length() == 0 || subCmd.equalsIgnoreCase("sistem/status")) {
    kirimStatusHttp();
    return true;
  }
  return false;
}

// GET /cmd/<perintah> yang tanda tangannya sudah sah
static void layaniPerintahHttp(const String& subCmd) {
  if (layaniInfoHttp(subCmd) || layaniUtilitasHttp(subCmd)) return;
  if (inSetupApMode) {
    sendHttpText(409, F("Perangkat dalam Mode Pengaturan Awal. Selesaikan pengaturan Hotspot HP terlebih dahulu."));
    return;
  }
  const MotorCmdStatus hasil = jalankanPerintahMotor(subCmd, "http", -1);
  if (hasil == MOTOR_CMD_OK || hasil == MOTOR_CMD_STATUS) kirimStatusHttp();
  else sendHttpJson(hasil == MOTOR_CMD_UNKNOWN ? 404 : 409, motorCmdErrorJson(hasil));
}

void setupWebRoutes() {
  static const char* COLLECTED_HEADERS[] = { "X-Firmware-MD5", "X-Auth-Nonce", "X-Auth-Sig" };
  server.collectHeaders(COLLECTED_HEADERS, static_cast<size_t>(3));

  server.on("/setup/info", HTTP_GET, handleSetupInfo); // Tidak membocorkan Kode Perangkat utuh
  server.on("/", HTTP_GET, handleSetupPortalPage);
  server.on("/auth/nonce", HTTP_GET, handleHttpAuthNonce);
  server.on("/cmd/ota", HTTP_POST, handleOtaFinished, handleOtaUploadChunk);

  server.onNotFound([]() {
    String path = server.uri();
    if (path.equalsIgnoreCase(F("/favicon.ico")) || path.equalsIgnoreCase(F("/robots.txt"))) {
      sendHttpText(404, F("Not found"));
      return;
    }
    while (path.startsWith("/")) path.remove(0, 1);
    path.replace("%20", " ");

    // 1) Jalur utama, bertanda tangan HMAC: GET /cmd/<perintah> dan POST /cmd/setup/...
    if (startsWithIgnoreCase(path, "cmd/")) {
      String subCmd = path.substring(4);
      while (subCmd.startsWith("/")) subCmd.remove(0, 1);
      subCmd.trim();
      if (!verifyAndConsumeHttpHmac(subCmd)) return;
      if (server.method() == HTTP_GET) {
        layaniPerintahHttp(subCmd);
      } else if (subCmd.equalsIgnoreCase("setup/resetwifi")) {
        handleSetupResetWifi();
      } else if (startsWithIgnoreCase(subCmd, "setup/wifi/") && signedWifiBodyMatches(subCmd.substring(11))) {
        handleSetupWifiSubmit();
      } else {
        sendHttpJson(400, F("{\"ok\":false,\"message\":\"Permintaan pengaturan tidak valid.\"}"));
      }
      return;
    }

    // 2) Portal Setup di browser (Wi-Fi Autora_Setup_XXXX, sandi per unit): /<Kode Perangkat>/setup/...
    const char* serialActive = activeSerialPrefix();
    if (strlen(serialActive) > 0 && startsWithIgnoreCase(path, serialActive)) {
      if (!inSetupApMode) { // Di jaringan Hotspot, URL berisi Kode Perangkat bisa disadap
        sendHttpJson(403, F("{\"ok\":false,\"error\":\"HTTP_HMAC_REQUIRED\",\"message\":\"Perbarui aplikasi Autora: jalur lama tanpa tanda tangan sudah ditutup.\"}"));
        return;
      }
      if (!checkHttpNotLocked()) return;
      String subCmd = path.substring(strlen(serialActive));
      while (subCmd.startsWith("/")) subCmd.remove(0, 1);
      subCmd.trim();
      if (subCmd.equalsIgnoreCase("setup/wifi"))      { handleSetupWifiSubmit(); return; }
      if (subCmd.equalsIgnoreCase("setup/resetwifi")) { handleSetupResetWifi(); return; }
      if (server.method() == HTTP_GET && layaniInfoHttp(subCmd)) return;
    }

    if (!checkHttpNotLocked()) return;
    recordAuthFailure(httpPeerIp(), millis());
    sendHttpText(404, F("Akses ditolak / perintah tidak dikenali."));
  });
  server.begin();
}
