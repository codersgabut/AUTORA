#pragma once
#include <Arduino.h>
#include <Update.h>
#include <esp_task_wdt.h>
#include "config.h"
#include "crypto_auth.h"
#include "state_globals.h"
#include "car_storage.h"
#include "car_actions.h"

// Penanda identitas & versi resmi tertanam di biner .bin untuk validasi OtaFirmwareValidator Android
static const char CAR_OTA_SIGNATURE_STAMP[] PROGMEM __attribute__((used)) =
  OTA_MAGIC_MARKER "|" FIRMWARE_VERSION ";";

static uint8_t cekCarHttpHmac(const String& rawCmdPath, char freshNonce[33]);

void kirimHttpStatus() {
  String payload = buildStatusJson();
  server.sendHeader("Connection", "close");
  server.send(200, "application/json", payload);
}

static bool   otaMarkerVerified  = false;
static size_t otaMarkerMatchPos  = 0;
static bool   otaUpdateSucceeded = false;
static String otaErrorMessage    = "";

static void scanCarOtaMagicMarkerChunk(const uint8_t* data, size_t len) {
  if (otaMarkerVerified || data == nullptr || len == 0) return;
  static const char MARKER[] = OTA_MAGIC_MARKER;
  const size_t markerLen = sizeof(MARKER) - 1;
  for (size_t i = 0; i < len; i++) {
    char ch = (char)data[i];
    if (ch == MARKER[otaMarkerMatchPos]) {
      otaMarkerMatchPos++;
      if (otaMarkerMatchPos >= markerLen) {
        otaMarkerVerified = true;
        return;
      }
    } else {
      otaMarkerMatchPos = (ch == MARKER[0]) ? 1 : 0;
    }
  }
}

static String jsonEscapeCar(const String& src) {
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

static String htmlEscapeCar(const String& src) {
  String out;
  out.reserve(src.length() + 12);
  for (size_t i = 0; i < src.length(); i++) {
    char c = src[i];
    if      (c == '&')  out += F("&amp;");
    else if (c == '<')  out += F("&lt;");
    else if (c == '>')  out += F("&gt;");
    else if (c == '"')  out += F("&quot;");
    else if (c == '\'') out += F("&#39;");
    else if (c >= 0x20) out += c;
  }
  return out;
}

inline bool checkCarHttpAllowed(bool blockInSetupAp = true, bool resetFailures = true) {
  unsigned long now = millis();
  if (isAuthLocked(now)) {
    server.sendHeader("Connection", "close");
    server.send(429, "text/plain", "Terlalu banyak percobaan gagal. Tunggu 20 detik.");
    return false;
  }
  if (resetFailures) {
    resetAuthFailures();
  }
  if (blockInSetupAp && inSetupApMode) {
    server.sendHeader("Connection", "close");
    server.send(409, "text/plain", "Perangkat dalam Mode Pengaturan Awal. Selesaikan pengaturan Hotspot HP terlebih dahulu.");
    return false;
  }
  return true;
}

void handleCarSetupInfo() {
  if (isAuthLocked(millis())) {
    server.sendHeader("Connection", "close");
    server.send(429, "text/plain", "Terlalu banyak percobaan gagal. Tunggu 20 detik.");
    return;
  }
  char serialHint[16];
  formatMaskedSerialHint(cfg.deviceSerial, serialHint, sizeof(serialHint));
  char apSsid[32];
  snprintf(apSsid, sizeof(apSsid), "%s%04X", SETUP_AP_PREFIX, (unsigned int)(getDeviceChipId32() & 0xFFFFU));
  bool usesSerialPass = (COMMERCIAL_LOCKED_SETUP_AP && strlen(cfg.deviceSerial) >= 8);

  String j;
  j.reserve(320);
  j += F("{\"ok\":true,\"device\":\"");
  j += DEVICE_NAME;
  j += F("\",\"vehicleType\":\"" VEHICLE_TYPE "\",\"firmware\":\"" FIRMWARE_VERSION "\",\"setupMode\":");
  j += (inSetupApMode ? F("true") : F("false"));
  j += F(",\"provisioned\":");
  j += (cfg.wifiProvisioned ? F("true") : F("false"));
  j += F(",\"serialHint\":\"");
  j += serialHint;
  j += F("\",\"requireSerial\":");
  j += (REQUIRE_SERIAL_LOCK ? F("true") : F("false"));
  j += F(",\"apSsid\":\"");
  j += jsonEscapeCar(String(apSsid));
  j += F("\",\"apPassMode\":\"");
  j += (usesSerialPass ? F("serial") : F("default"));
  j += F("\",\"apIp\":\"192.168.4.1\"}");
  server.sendHeader("Connection", "close");
  server.send(200, "application/json", j);
}

void handleSetupPage() {
  if (!inSetupApMode && REQUIRE_SERIAL_LOCK) {
    server.sendHeader("Connection", "close");
    server.send(403, "text/plain", "Halaman pengaturan hanya dapat diakses saat Mode Pengaturan Awal.");
    return;
  }
  String html = F("<!DOCTYPE html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'><title>Pengaturan Hotspot — AUTORA PRO</title></head><body style='font-family:sans-serif;max-width:420px;margin:20px auto;padding:0 16px'>");
  html += F("<h2>Pengaturan Hotspot &amp; Kode Perangkat AUTORA PRO</h2><form method='POST' action='/setup/save'>");
  html += F("Kode Perangkat (kosongkan jika tidak diubah):<br><input name='serial' placeholder='CAR...' style='width:100%;padding:8px'><br><br>");
  html += "Nama Hotspot HP:<br><input name='ssid' value='" + htmlEscapeCar(String(cfg.ssid)) + "' style='width:100%;padding:8px'><br><br>";
  html += F("Sandi Hotspot HP:<br><input name='pass' type='password' placeholder='Masukkan sandi hotspot' style='width:100%;padding:8px'><br><br>");
  html += F("<button type='submit' style='padding:10px 18px'>Simpan &amp; Aktifkan Perangkat</button></form></body></html>");
  server.sendHeader("Connection", "close");
  server.send(200, "text/html", html);
}

void handleCarProvisionWifi(bool requireSetupApOnly) {
  if (!checkCarHttpAllowed(false, !requireSetupApOnly)) return;
  if (requireSetupApOnly && !inSetupApMode && REQUIRE_SERIAL_LOCK) {
    server.sendHeader("Connection", "close");
    server.send(403, "application/json", "{\"ok\":false,\"message\":\"Hanya dapat diubah saat Mode Pengaturan Awal.\"}");
    return;
  }
  if (kontakHidup || mesinHidup || startState != START_IDLE) {
    server.sendHeader("Connection", "close");
    server.send(409, "application/json", "{\"ok\":false,\"message\":\"Matikan kontak dan mesin mobil terlebih dahulu sebelum mengubah Hotspot HP.\"}");
    return;
  }

  String ssid = server.hasArg("ssid") ? server.arg("ssid") : "";
  String pass = server.hasArg("pass") ? server.arg("pass") : "";
  String newSerial = server.hasArg("newSerial") ? server.arg("newSerial")
                   : (server.hasArg("serial") ? server.arg("serial") : "");
  ssid.trim();
  ssid.replace("\r", "");
  ssid.replace("\n", "");
  pass.replace("\r", "");
  pass.replace("\n", "");
  newSerial.trim();

  if (ssid.length() < 1 || ssid.length() > 32) {
    server.sendHeader("Connection", "close");
    server.send(400, "application/json", "{\"ok\":false,\"message\":\"Nama Hotspot HP harus 1 hingga 32 karakter.\"}");
    return;
  }
  if (pass.length() > 0 && (pass.length() < 8 || pass.length() > 63)) {
    server.sendHeader("Connection", "close");
    server.send(400, "application/json", "{\"ok\":false,\"message\":\"Sandi Hotspot harus 8 hingga 63 karakter (atau kosongkan jika tanpa sandi).\"}");
    return;
  }

  if (inSetupApMode && newSerial.length() > 0 && !newSerial.equalsIgnoreCase(cfg.deviceSerial)) {
    if (!isValidSerialString(newSerial.c_str())) {
      server.sendHeader("Connection", "close");
      server.send(400, "application/json", "{\"ok\":false,\"message\":\"Kode Perangkat wajib 8 hingga 20 huruf/angka tanpa spasi.\"}");
      return;
    }
    strncpy(cfg.deviceSerial, newSerial.c_str(), sizeof(cfg.deviceSerial) - 1);
    cfg.deviceSerial[sizeof(cfg.deviceSerial) - 1] = '\0';
  }

  strncpy(cfg.ssid, ssid.c_str(), sizeof(cfg.ssid) - 1);
  cfg.ssid[sizeof(cfg.ssid) - 1] = '\0';
  strncpy(cfg.pass, pass.c_str(), sizeof(cfg.pass) - 1);
  cfg.pass[sizeof(cfg.pass) - 1] = '\0';
  cfg.wifiProvisioned = true;

  saveConfig();
  flushConfigNow();
  bip(2, 120, 120, true);
  kedipSein(2);

  String json = "{\"ok\":true,\"message\":\"Hotspot '" + jsonEscapeCar(ssid) +
                "' tersimpan! Perangkat mobil akan memulai ulang dan menyambung ke Hotspot HP.\",\"mode\":\"STA\"}";
  server.sendHeader("Connection", "close");
  server.send(200, "application/json", json);
  otaRebootPending = true;
  otaRebootAtMs = millis() + 750UL;
}

void handleCarResetWifi() {
  if (!checkCarHttpAllowed(false)) return;
  if (cfg.modeAman || kontakHidup || mesinHidup || startState != START_IDLE) {
    server.sendHeader("Connection", "close");
    server.send(409, "application/json", "{\"ok\":false,\"message\":\"Nonaktifkan Mode Aman serta matikan kontak dan mesin mobil terlebih dahulu sebelum mengatur ulang Hotspot.\"}");
    return;
  }
  cfg.ssid[0] = '\0';
  cfg.pass[0] = '\0';
  cfg.wifiProvisioned = false;
  saveConfig();
  flushConfigNow();
  server.sendHeader("Connection", "close");
  server.send(200, "application/json", "{\"ok\":true,\"message\":\"Pengaturan Hotspot dihapus. Perangkat mobil masuk Mode Pengaturan Awal...\",\"mode\":\"AP\"}");
  bip(3, 150, 100, true);
  kedipSein(3);
  otaRebootPending = true;
  otaRebootAtMs = millis() + 950UL;
}

void handleCarHandshake() {
  if (!checkCarHttpAllowed(false)) return;
  String json = buildCarHandshakeJson();
  server.sendHeader("Connection", "close");
  server.send(200, "application/json", json);
}

void handleCarStarterCal(int crankVal, int pumpVal) {
  if (!checkCarHttpAllowed()) return;
  if (crankVal >= 0 || pumpVal >= 0) {
    if (startState != START_IDLE) {
      server.sendHeader("Connection", "close");
      server.send(409, "application/json", "{\"ok\":false,\"message\":\"Tunggu proses starter selesai terlebih dahulu.\"}");
      return;
    }
    if (crankVal < 0) crankVal = (int)cfg.durasiCrankMs;
    if (pumpVal < 0)  pumpVal  = (int)cfg.durasiEcuMs;
    cfg.durasiCrankMs = (uint16_t)constrain(crankVal, 400, 2500);
    cfg.durasiEcuMs   = (uint16_t)constrain(pumpVal, 0, 4000);
    saveConfig();
    flushConfigNow();
    bip(1, 90, 0);
    broadcastStatusAll();
  }
  char respBuf[160];
  snprintf(respBuf, sizeof(respBuf),
           "{\"ok\":true,\"starterCrankMs\":%u,\"fuelPumpDelayMs\":%u}",
           (unsigned int)cfg.durasiCrankMs,
           (unsigned int)cfg.durasiEcuMs);
  server.sendHeader("Connection", "close");
  server.send(200, "application/json", respBuf);
}

void handleCarRfStateJson() {
  if (!checkCarHttpAllowed(false)) return;
  unsigned long now = millis();
  int learnLeftSec = 0;
  if (rfLearnSlot != RF_LEARN_NONE && rfLearnStartMs != 0) {
    unsigned long elapsed = elapsedSince(now, rfLearnStartMs);
    if (elapsed < RF_LEARN_TIMEOUT_MS) {
      learnLeftSec = (int)((RF_LEARN_TIMEOUT_MS - elapsed + 999UL) / 1000UL);
    }
  }
  int uiSlot = 0;
  if      (rfLearnSlot == RF_LEARN_KUNCI) uiSlot = 1;
  else if (rfLearnSlot == RF_LEARN_BUKA)  uiSlot = 2;
  else if (rfLearnSlot == RF_LEARN_AMAN)  uiSlot = 3;
  else if (rfLearnSlot == RF_LEARN_MESIN) uiSlot = 4;

  String json;
  json.reserve(240);
  json += F("{\"ok\":true,\"remoteOn\":");
  json += (cfg.remoteRFAktif ? F("true") : F("false"));
  json += F(",\"modeAman\":");
  json += (cfg.modeAman ? F("true") : F("false"));
  json += F(",\"kontakOn\":");
  json += ((kontakHidup || mesinHidup || startState != START_IDLE) ? F("true") : F("false"));
  json += F(",\"learning\":");
  json += String(uiSlot);
  json += F(",\"learnLeftSec\":");
  json += String(learnLeftSec);
  json += F(",\"lastSeen\":");
  json += String(lastRfCode);
  json += F(",\"normal\":");
  json += String(cfg.rfBuka);
  json += F(",\"aman\":");
  json += String(cfg.rfKunci);
  json += F(",\"beep\":");
  json += String(cfg.rfModeAman);
  json += F(",\"startStop\":");
  json += String(cfg.rfMesin);
  json += '}';
  server.sendHeader("Connection", "close");
  server.send(200, "application/json", json);
}

void handleCarRfLearn(int slot) {
  if (!checkCarHttpAllowed()) return;
  if (inSetupApMode) {
    rfLearnSlot = RF_LEARN_NONE;
    server.sendHeader("Connection", "close");
    server.send(409, "text/plain", "Selesaikan Mode Pengaturan Awal terlebih dahulu sebelum pairing remote.");
    return;
  }
  if (cfg.modeAman) {
    rfLearnSlot = RF_LEARN_NONE;
    server.sendHeader("Connection", "close");
    server.send(409, "text/plain", "Matikan Mode Aman terlebih dahulu sebelum pairing remote.");
    return;
  }
  if (kontakHidup || mesinHidup || startState != START_IDLE) {
    rfLearnSlot = RF_LEARN_NONE;
    server.sendHeader("Connection", "close");
    server.send(409, "text/plain", "Matikan kontak dan mesin terlebih dahulu sebelum pairing remote.");
    return;
  }
  RfLearnSlot targetSlot = RF_LEARN_NONE;
  switch (slot) {
    case 1: targetSlot = RF_LEARN_KUNCI; break;
    case 2: targetSlot = RF_LEARN_BUKA;  break;
    case 3: targetSlot = RF_LEARN_AMAN;  break;
    case 4: targetSlot = RF_LEARN_MESIN; break;
    default:
      rfLearnSlot = RF_LEARN_NONE;
      server.sendHeader("Connection", "close");
      server.send(400, "text/plain", "Slot remote harus antara 1 hingga 4.");
      return;
  }
  if (!startCarRfLearnSlot(targetSlot)) {
    server.sendHeader("Connection", "close");
    server.send(409, "text/plain", "Tidak dapat memulai pairing remote pada kondisi saat ini.");
    return;
  }
  server.sendHeader("Connection", "close");
  server.send(200, "text/plain", "OK");
}

void handleCarRfCancel() {
  if (!checkCarHttpAllowed(false)) return;
  rfLearnSlot = RF_LEARN_NONE;
  server.sendHeader("Connection", "close");
  server.send(200, "text/plain", "OK");
}

void handleCarRfClear() {
  if (!checkCarHttpAllowed()) return;
  if (cfg.modeAman || kontakHidup || mesinHidup || startState != START_IDLE) {
    server.sendHeader("Connection", "close");
    server.send(409, "text/plain", "Matikan kontak, mesin, dan Mode Aman terlebih dahulu sebelum menghapus kode remote.");
    return;
  }
  rfLearnSlot = RF_LEARN_NONE;
  cfg.rfKunci = cfg.rfBuka = cfg.rfMesin = cfg.rfModeAman = 0;
  saveConfig();
  flushConfigNow();
  bip(1, 350, 0, true);
  server.sendHeader("Connection", "close");
  server.send(200, "text/plain", "OK");
}

void handleCarOtaInfo() {
  if (!checkCarHttpAllowed(false)) return;
  char stampFirst = pgm_read_byte(CAR_OTA_SIGNATURE_STAMP);
  (void)stampFirst;
  server.sendHeader("Connection", "close");
  server.send(200, "application/json",
              "{\"ok\":true,\"ota\":true,\"md5Required\":true,\"md5Supported\":true,\"signatureGuard\":true,\"vehicleType\":\"" VEHICLE_TYPE "\",\"board\":\"ESP32-C3 SuperMini (Car V4.3 X3)\",\"firmware\":\"" FIRMWARE_VERSION "\"}");
}

void handleCarOtaUploadChunk() {
  HTTPUpload& upload = server.upload();
  if (upload.status == UPLOAD_FILE_START) {
    otaUploadSeen = true;
    otaUpdateAuth = false;
    otaUpdateSucceeded = false;
    otaMarkerVerified = false;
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
      if (!isValidMd5Hex32(signedMd5) || cekCarHttpHmac(String("ota/") + signedMd5, freshNonce) != 0) {
        otaErrorMessage = "Autentikasi pembaruan gagal. Gunakan aplikasi Autora terbaru.";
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
    if (mesinHidup || kontakHidup || startState != START_IDLE) {
      otaErrorMessage = "Matikan kontak dan mesin mobil terlebih dahulu sebelum memperbarui perangkat.";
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
    if (!isValidMd5Hex32(expectedMd5)) {
      otaErrorMessage = "Verifikasi keamanan file pembaruan tidak valid.";
      return;
    }

    flushConfigNow();
    disarmCarBuzCutoff();
    portENTER_CRITICAL(&srMux);
    relayShiftState = 0x00;
    portEXIT_CRITICAL(&srMux);
    flushRelayShiftRegister();
    digitalWrite(PIN_IMMO_CUT, LOW);
    WiFi.setSleep(false);
    wifiModemSleepActive = false;
    mySwitch.disableReceive();
    otaUpdateAuth = true;
    if (!Update.begin(UPDATE_SIZE_UNKNOWN, U_FLASH)) {
      otaUpdateAuth = false;
      rfAttachReceiver();
      otaErrorMessage = "Memori perangkat tidak mencukupi (kode " + String(Update.getError()) + ").";
      return;
    }
    Update.setMD5(expectedMd5.c_str());
  } else if (upload.status == UPLOAD_FILE_WRITE) {
    if (otaUpdateAuth && !Update.hasError()) {
      yield();
      if (upload.totalSize == 0) {
        if (upload.currentSize < 1 || upload.buf[0] != 0xE9) {
          Update.abort();
          otaUpdateAuth = false;
          rfAttachReceiver();
          otaErrorMessage = "File pembaruan tidak cocok dengan perangkat mobil ini.";
          return;
        }
      }
      scanCarOtaMagicMarkerChunk(upload.buf, upload.currentSize);
      esp_task_wdt_reset();
      if (Update.write(upload.buf, upload.currentSize) != upload.currentSize) {
        otaErrorMessage = "Gagal menyimpan pembaruan ke perangkat (kode " + String(Update.getError()) + ").";
      }
    }
  } else if (upload.status == UPLOAD_FILE_END) {
    if (otaUpdateAuth) {
      if (otaErrorMessage.length() == 0 && upload.totalSize < 65536UL) {
        Update.abort();
        otaErrorMessage = "File pembaruan tidak lengkap atau terlalu kecil (minimal 64 KB).";
      } else if (otaErrorMessage.length() == 0 && !otaMarkerVerified) {
        Update.abort();
        otaErrorMessage = "File pembaruan ditolak: bukan file resmi AUTORA PRO.";
      } else if (otaErrorMessage.length() == 0) {
        if (Update.end(true)) {
          otaUpdateSucceeded = true;
        } else {
          otaErrorMessage = "Verifikasi file pembaruan gagal (kode " + String(Update.getError()) + ").";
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
    if (otaUpdateAuth) {
      Update.abort();
      otaUpdateAuth = false;
      otaMarkerVerified = false;
      otaMarkerMatchPos = 0;
      rfAttachReceiver();
      otaErrorMessage = "Pengiriman pembaruan dibatalkan sebelum selesai.";
    }
  }
}

void handleCarOtaFinished() {
  server.sendHeader("Connection", "close");
  bool authLockedNow = isAuthLocked(millis());
  bool seen = otaUploadSeen;
  bool ok = seen && otaUpdateSucceeded && !authLockedNow;
  String errMsg = otaErrorMessage;

  otaUploadSeen = false;
  otaUpdateSucceeded = false;
  otaUpdateAuth = false;
  otaMarkerVerified = false;
  otaMarkerMatchPos = 0;
  otaErrorMessage = "";

  if (authLockedNow) {
    server.send(429, "application/json", "{\"ok\":false,\"message\":\"Terlalu banyak percobaan Kode Perangkat salah. Tunggu 20 detik.\"}");
    return;
  }
  if (!seen) {
    server.send(400, "application/json", "{\"ok\":false,\"message\":\"File pembaruan tidak ditemukan pada permintaan.\"}");
    return;
  }
  if (ok) {
    server.send(200, "application/json", "{\"ok\":true,\"message\":\"Perangkat mobil berhasil diperbarui. Memulai ulang...\"}");
    bip(3, 120, 120, true);
    otaRebootPending = true;
    otaRebootAtMs = millis() + 850UL;
  } else {
    String finalErr = errMsg.length() > 0 ? errMsg : String("Pembaruan perangkat ditolak (file tidak valid atau gagal).");
    int code = (finalErr.indexOf("Autentikasi") >= 0) ? 401 : (finalErr.indexOf("kontak") >= 0 || finalErr.indexOf("Mode Normal") >= 0 || finalErr.indexOf("Mode Aman") >= 0 || finalErr.indexOf("Pengaturan Awal") >= 0 || finalErr.indexOf("aki") >= 0) ? 409 : 400;
    server.send(code, "application/json", "{\"ok\":false,\"message\":\"" + jsonEscapeCar(finalErr) + "\"}");
  }
}

#if !HTTP_HMAC_REQUIRED
static void registerCarSerialCaseOta(const char* serialActive) {
  if (!serialActive || strlen(serialActive) == 0) return;
  const char* suffixes[2] = { "ota", "/ota" };
  String variants[4];
  int vCount = 0;
  String exact(serialActive);
  variants[vCount++] = exact;
  String up = exact; up.toUpperCase();
  if (!up.equals(exact)) variants[vCount++] = up;
  String lo = exact; lo.toLowerCase();
  if (!lo.equals(exact) && !lo.equals(up)) variants[vCount++] = lo;
  if (lo.length() > 0 && lo[0] >= 'a' && lo[0] <= 'z') {
    String ti = lo;
    ti.setCharAt(0, (char)(ti[0] - 32));
    if (!ti.equals(exact) && !ti.equals(up) && !ti.equals(lo)) variants[vCount++] = ti;
  }
  for (int i = 0; i < vCount; i++) {
    for (int s = 0; s < 2; s++) {
      String path = String("/") + variants[i] + suffixes[s];
      server.on(path.c_str(), HTTP_GET, handleCarOtaInfo);
      server.on(path.c_str(), HTTP_POST, handleCarOtaFinished, handleCarOtaUploadChunk);
    }
  }
}

#endif

// --- HTTP + HMAC-SHA256 Anti-Replay (Ring-Buffer 8 Nonce + Rolling X-Next-Nonce) ---
static const uint8_t       CAR_HTTP_NONCE_SLOTS  = 8;
static const unsigned long CAR_HTTP_NONCE_TTL_MS = 60000UL;
struct CarHttpNonceSlot {
  char          nonce[33];
  unsigned long issuedAtMs;
};
static CarHttpNonceSlot carHttpNonceRing[CAR_HTTP_NONCE_SLOTS] = {};
static uint8_t          carHttpNonceWriteIdx = 0;

static void issueCarHttpNonce(char outHex[33]) {
  generateRandomNonceHex(outHex);
  uint8_t idx = carHttpNonceWriteIdx % CAR_HTTP_NONCE_SLOTS;
  carHttpNonceWriteIdx = (uint8_t)((idx + 1) % CAR_HTTP_NONCE_SLOTS);
  memcpy(carHttpNonceRing[idx].nonce, outHex, 33);
  carHttpNonceRing[idx].issuedAtMs = millis();
}

static void handleCarAuthNonce() {
  unsigned long now = millis();
  if (isAuthLocked(now)) {
    server.sendHeader("Connection", "close");
    server.send(429, "application/json", "{\"error\":\"RATE_LIMITED\",\"message\":\"Tunggu 20 detik.\"}");
    return;
  }
  static IPAddress lastNonceIp;
  static unsigned long lastNonceAtMs = 0;
  IPAddress callerIp = server.client().remoteIP();
  if (lastNonceAtMs != 0 && callerIp == lastNonceIp && elapsedSince(now, lastNonceAtMs) < 250UL) {
    server.sendHeader("Connection", "close");
    server.send(429, "application/json", "{\"error\":\"RATE_LIMITED\",\"message\":\"Terlalu cepat.\"}");
    return;
  }
  lastNonceIp = callerIp;
  lastNonceAtMs = (now == 0) ? 1UL : now;
  char nonceHex[33];
  issueCarHttpNonce(nonceHex);
  server.sendHeader("Connection", "close");
  server.sendHeader("X-Next-Nonce", nonceHex);
  server.send(200, "application/json", String("{\"nonce\":\"") + nonceHex + "\"}");
}

// Hasil verifikasi tanda tangan HTTP: 0=sah, 1=terkunci, 2=header kurang, 3=nonce tidak berlaku, 4=tanda tangan salah.
// Tidak mengirim respons, sehingga aman dipanggil dari callback upload OTA.
static uint8_t cekCarHttpHmac(const String& rawCmdPath, char freshNonce[33]) {
  freshNonce[0] = '\0';
  unsigned long now = millis();
  if (isAuthLocked(now)) {
    return 1;
  }
  if (!REQUIRE_SERIAL_LOCK || strlen(cfg.deviceSerial) == 0) {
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
  for (uint8_t i = 0; i < CAR_HTTP_NONCE_SLOTS; i++) {
    if (carHttpNonceRing[i].nonce[0] != '\0' &&
        elapsedSince(now, carHttpNonceRing[i].issuedAtMs) <= CAR_HTTP_NONCE_TTL_MS &&
        constantTimeEqualsHex(carHttpNonceRing[i].nonce, nonceStr.c_str(), 32)) {
      matchedSlot = (int)i;
      break;
    }
  }
  if (matchedSlot < 0) {
    issueCarHttpNonce(freshNonce);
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
  computeHmacSha256Hex(cfg.deviceSerial, msg.c_str(), expectedHex);
  if (!constantTimeEqualsHex(sigStr.c_str(), expectedHex, 64)) {
    recordAuthFailure(now);
    return 4;
  }
  carHttpNonceRing[matchedSlot].nonce[0] = '\0';
  carHttpNonceRing[matchedSlot].issuedAtMs = 0;
  resetAuthFailures();
  issueCarHttpNonce(freshNonce);
  return 0;
}

static bool verifyAndConsumeCarHttpHmac(const String& rawCmdPath) {
  char freshNonce[33];
  const uint8_t res = cekCarHttpHmac(rawCmdPath, freshNonce);
  if (freshNonce[0] != '\0') server.sendHeader("X-Next-Nonce", freshNonce);
  if (res == 0) return true;
  server.sendHeader("Connection", "close");
  if (res == 1) {
    server.send(429, "application/json", "{\"error\":\"RATE_LIMITED\",\"message\":\"Tunggu 20 detik.\"}");
  } else if (res == 2) {
    server.send(401, "application/json", "{\"error\":\"HMAC_REQUIRED\",\"message\":\"Header X-Auth-Nonce & X-Auth-Sig wajib valid.\"}");
  } else if (res == 3) {
    server.send(401, "application/json", "{\"error\":\"NONCE_INVALID\",\"message\":\"Nonce kedaluwarsa atau sudah terpakai.\"}");
  } else {
    server.send(401, "application/json", "{\"error\":\"HMAC_INVALID\",\"message\":\"Tanda tangan HMAC tidak valid.\"}");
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
  computeHmacSha256Hex(cfg.deviceSerial, msg.c_str(), expectedHex);
  return constantTimeEqualsHex(digestHex.c_str(), expectedHex, 64);
}

void daftarkanRoutes() {
  static const char* COLLECTED_HEADERS[] = { "X-Firmware-MD5", "X-Auth-Nonce", "X-Auth-Sig" };
  server.collectHeaders(COLLECTED_HEADERS, static_cast<size_t>(3));

  server.on("/", HTTP_GET, handleSetupPage);
  server.on("/setup/save", HTTP_POST, []() { handleCarProvisionWifi(true); });
  server.on("/setup/info", HTTP_GET, handleCarSetupInfo);
  server.on("/auth/nonce", HTTP_GET, handleCarAuthNonce);

  // Endpoint upload OTA
#if HTTP_HMAC_REQUIRED
  // Kode Perangkat adalah kunci HMAC -> tidak boleh muncul di URL. Upload ditandatangani lewat header.
  server.on("/cmd/ota", HTTP_POST, handleCarOtaFinished, handleCarOtaUploadChunk);
#else
  registerCarSerialCaseOta(cfg.deviceSerial);
#endif

  // Dispatcher utama case-insensitive untuk HTTP HMAC (/cmd/<perintah>) & utilitas serial-prefixed
  server.onNotFound([]() {
    String uri = server.uri();
    if (uri.equalsIgnoreCase("/favicon.ico") || uri.equalsIgnoreCase("/robots.txt")) {
      server.send(404, "text/plain", "Not found");
      return;
    }

    String normUri = uri;
    while (normUri.startsWith("/")) normUri.remove(0, 1);
    normUri.replace("%20", " ");

    // 1) Jalur HTTP + HMAC-SHA256 Anti-Replay: GET /cmd/<perintah>
    if (server.method() == HTTP_POST && startsWithIgnoreCase(normUri, "cmd/setup/")) {
      String subCmd = normUri.substring(4);
      subCmd.trim();
      if (!verifyAndConsumeCarHttpHmac(subCmd)) return;
      if (subCmd.equalsIgnoreCase("setup/resetwifi")) { handleCarResetWifi(); return; }
      if (startsWithIgnoreCase(subCmd, "setup/wifi/") && signedWifiBodyMatches(subCmd.substring(11))) {
        handleCarProvisionWifi(false);
        return;
      }
      server.sendHeader("Connection", "close");
      server.send(400, "application/json", "{\"ok\":false,\"message\":\"Permintaan pengaturan tidak valid.\"}");
      return;
    }

    if (server.method() == HTTP_GET && startsWithIgnoreCase(normUri, "cmd/")) {
      String subCmd = normUri.substring(4);
      while (subCmd.startsWith("/")) subCmd.remove(0, 1);
      subCmd.trim();
      if (!verifyAndConsumeCarHttpHmac(subCmd)) return;
      if (subCmd.length() == 0 || subCmd.equalsIgnoreCase("sistem/status")) {
        kirimHttpStatus();
        return;
      }
      if (subCmd.equalsIgnoreCase("sistem/info")) {
        handleCarHandshake();
        return;
      }
      // Utilitas (pairing RF, kalibrasi, info OTA): parameter menjadi bagian path supaya ikut ditandatangani
      if (subCmd.equalsIgnoreCase("ota"))      { handleCarOtaInfo();     return; }
      if (subCmd.equalsIgnoreCase("rfstate"))  { handleCarRfStateJson(); return; }
      if (subCmd.equalsIgnoreCase("rfcancel")) { handleCarRfCancel();    return; }
      if (subCmd.equalsIgnoreCase("rfclear"))  { handleCarRfClear();     return; }
      if (startsWithIgnoreCase(subCmd, "rflearn/")) { handleCarRfLearn(subCmd.substring(8).toInt()); return; }
      if (startsWithIgnoreCase(subCmd, "startercal/")) {
        String args = subCmd.substring(11);
        int sep = args.indexOf('/');
        if (sep <= 0) {
          server.sendHeader("Connection", "close");
          server.send(400, "application/json", "{\"ok\":false,\"message\":\"Format kalibrasi tidak valid.\"}");
          return;
        }
        handleCarStarterCal(args.substring(0, sep).toInt(), args.substring(sep + 1).toInt());
        return;
      }
      if (!checkCarHttpAllowed(true)) return;
      String effectiveCmd = subCmd;
      if (subCmd.equalsIgnoreCase("mesin/pemanasan") && server.hasArg("durasi")) {
        long sec = server.arg("durasi").toInt();
        if (sec > 0) {
          effectiveCmd = String("mesin/pemanasan/") + String(sec);
        }
      }
      CarCmdStatus cmdRes = eksekusiPerintah(effectiveCmd);
      if (cmdRes == CAR_CMD_STARTER_BUSY) {
        server.sendHeader("Connection", "close");
        server.send(409, "application/json", "{\"ok\":false,\"error\":\"STARTER_BUSY\",\"message\":\"Tunggu proses starter selesai terlebih dahulu.\"}");
        return;
      }
      if (cmdRes == CAR_CMD_REJECTED) {
        server.sendHeader("Connection", "close");
        server.send(409, "application/json", buildCarStartRejectedJson());
        return;
      }
      if (cmdRes == CAR_CMD_UNKNOWN) {
        server.sendHeader("Connection", "close");
        server.send(404, "text/plain", "Perintah tidak dikenali.");
        return;
      }
      kirimHttpStatus();
      return;
    }

    // 2) Jalur Serial-Prefixed (Setup, OTA, RF Web Portal, Discovery/Status; kontrol plaintext diblokir saat HTTP_HMAC_REQUIRED=true)
    String prefix(cfg.deviceSerial);
    if (prefix.length() > 0 && startsWithIgnoreCase(normUri, prefix)) {
      String subCmd = normUri.substring(prefix.length());
      while (subCmd.startsWith("/")) subCmd.remove(0, 1);
      subCmd.trim();

#if HTTP_HMAC_REQUIRED
      // Di jaringan Hotspot, URL berisi Kode Perangkat bisa disadap -> hanya diterima di Setup AP (WPA2 per unit)
      if (!inSetupApMode) {
        server.sendHeader("Connection", "close");
        server.send(403, "application/json", "{\"ok\":false,\"error\":\"HTTP_HMAC_REQUIRED\",\"message\":\"Perbarui aplikasi Autora: jalur lama tanpa tanda tangan sudah ditutup.\"}");
        return;
      }
#endif
      if (subCmd.equalsIgnoreCase("setup/wifi")) {
        handleCarProvisionWifi(false);
        return;
      }
      if (subCmd.equalsIgnoreCase("setup/resetwifi")) {
        handleCarResetWifi();
        return;
      }
      if (subCmd.equalsIgnoreCase("startercal")) {
        handleCarStarterCal(server.hasArg("crank") ? server.arg("crank").toInt() : -1,
                            server.hasArg("pump") ? server.arg("pump").toInt() : -1);
        return;
      }
      if (server.method() == HTTP_GET) {
        if (subCmd.length() == 0 || subCmd.equalsIgnoreCase("sistem/status")) {
          if (!checkCarHttpAllowed(false)) return;
          kirimHttpStatus();
          return;
        }
        if (subCmd.equalsIgnoreCase("sistem/info")) {
          handleCarHandshake();
          return;
        }
        if (subCmd.equalsIgnoreCase("ota")) {
          handleCarOtaInfo();
          return;
        }
        if (subCmd.equalsIgnoreCase("rfstate"))  { handleCarRfStateJson(); return; }
        if (subCmd.equalsIgnoreCase("rflearn"))  { handleCarRfLearn(server.arg("slot").toInt()); return; }
        if (subCmd.equalsIgnoreCase("rfcancel")) { handleCarRfCancel();    return; }
        if (subCmd.equalsIgnoreCase("rfclear"))  { handleCarRfClear();     return; }

#if HTTP_HMAC_REQUIRED
        server.sendHeader("Connection", "close");
        server.send(403, "application/json", "{\"error\":\"HTTP_HMAC_REQUIRED\",\"message\":\"Gunakan jalur /cmd/<perintah> dengan HMAC-SHA256.\"}");
        return;
#else
        if (!checkCarHttpAllowed()) return;
        eksekusiPerintah(subCmd);
        kirimHttpStatus();
        return;
#endif
      }
    }

    if (REQUIRE_SERIAL_LOCK) {
      recordAuthFailure(millis());
    }
    server.sendHeader("Connection", "close");
    server.send(404, "text/plain", "Perintah tidak dikenali atau Kode Perangkat tidak cocok.");
  });
}
