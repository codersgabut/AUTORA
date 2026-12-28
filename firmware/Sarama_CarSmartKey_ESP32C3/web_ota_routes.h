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

static void sendHttpText(int code, const char* text) {
  server.sendHeader("Connection", "close");
  server.send(code, "text/plain", text);
}

static bool checkHttpNotLocked() {
  if (!isAuthLocked(httpPeerIp(), millis())) return true;
  sendHttpText(429, "Terlalu banyak percobaan Kode Perangkat salah. Tunggu 20 detik.");
  return false;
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

void handleCarSetupInfo() {
  if (!checkHttpNotLocked()) return;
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
  j += jsonEscapeSimple(String(apSsid));
  j += F("\",\"apPassMode\":\"");
  j += (usesSerialPass ? F("serial") : F("default"));
  j += F("\",\"apIp\":\"192.168.4.1\"}");
  sendHttpJson(200, j);
}

void handleSetupPage() {
  if (!inSetupApMode) {
    sendHttpText(403, "Halaman pengaturan hanya dapat diakses saat Mode Pengaturan Awal.");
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

void handleCarProvisionWifi() {
  if (kontakHidup || mesinHidup || startState != START_IDLE) {
    sendHttpJson(409, "{\"ok\":false,\"message\":\"Matikan kontak dan mesin mobil terlebih dahulu sebelum mengubah Hotspot HP.\"}");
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
    sendHttpJson(400, "{\"ok\":false,\"message\":\"Nama Hotspot HP harus 1 hingga 32 karakter.\"}");
    return;
  }
  if (pass.length() > 0 && (pass.length() < 8 || pass.length() > 63)) {
    sendHttpJson(400, "{\"ok\":false,\"message\":\"Sandi Hotspot harus 8 hingga 63 karakter (atau kosongkan jika tanpa sandi).\"}");
    return;
  }

  if (inSetupApMode && newSerial.length() > 0 && !newSerial.equalsIgnoreCase(cfg.deviceSerial)) {
    if (!isValidSerialString(newSerial.c_str())) {
      sendHttpJson(400, "{\"ok\":false,\"message\":\"Kode Perangkat wajib 8 hingga 20 huruf/angka tanpa spasi.\"}");
      return;
    }
    copySafeCString(cfg.deviceSerial, sizeof(cfg.deviceSerial), newSerial.c_str());
  }

  copySafeCString(cfg.ssid, sizeof(cfg.ssid), ssid.c_str());
  copySafeCString(cfg.pass, sizeof(cfg.pass), pass.c_str());
  cfg.wifiProvisioned = true;

  saveConfig();
  flushConfigNow();
  bip(2, 120, 120, true);
  kedipSein(2);

  String json = "{\"ok\":true,\"message\":\"Hotspot '" + jsonEscapeSimple(ssid) +
                "' tersimpan! Perangkat mobil akan memulai ulang dan menyambung ke Hotspot HP.\",\"mode\":\"STA\"}";
  sendHttpJson(200, json);
  otaRebootPending = true;
  otaRebootAtMs = millis() + 750UL;
}

void handleCarResetWifi() {
  if (cfg.modeAman || kontakHidup || mesinHidup || startState != START_IDLE) {
    sendHttpJson(409, "{\"ok\":false,\"message\":\"Nonaktifkan Mode Aman serta matikan kontak dan mesin mobil terlebih dahulu sebelum mengatur ulang Hotspot.\"}");
    return;
  }
  cfg.ssid[0] = '\0';
  cfg.pass[0] = '\0';
  cfg.wifiProvisioned = false;
  saveConfig();
  flushConfigNow();
  sendHttpJson(200, "{\"ok\":true,\"message\":\"Pengaturan Hotspot dihapus. Perangkat mobil masuk Mode Pengaturan Awal...\",\"mode\":\"AP\"}");
  bip(3, 150, 100, true);
  kedipSein(3);
  otaRebootPending = true;
  otaRebootAtMs = millis() + 950UL;
}

void handleCarRfStateJson() {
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
  sendHttpJson(200, json);
}

void handleCarRfLearn(int slot) {
  if (inSetupApMode) {
    rfLearnSlot = RF_LEARN_NONE;
    sendHttpText(409, "Selesaikan Mode Pengaturan Awal terlebih dahulu sebelum pairing remote.");
    return;
  }
  if (cfg.modeAman) {
    rfLearnSlot = RF_LEARN_NONE;
    sendHttpText(409, "Matikan Mode Aman terlebih dahulu sebelum pairing remote.");
    return;
  }
  if (kontakHidup || mesinHidup || startState != START_IDLE) {
    rfLearnSlot = RF_LEARN_NONE;
    sendHttpText(409, "Matikan kontak dan mesin terlebih dahulu sebelum pairing remote.");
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
      sendHttpText(400, "Slot remote harus antara 1 hingga 4.");
      return;
  }
  if (!startCarRfLearnSlot(targetSlot)) {
    sendHttpText(409, "Tidak dapat memulai pairing remote pada kondisi saat ini.");
    return;
  }
  sendHttpText(200, "OK");
}

void handleCarRfCancel() {
  rfLearnSlot = RF_LEARN_NONE;
  sendHttpText(200, "OK");
}

void handleCarRfClear() {
  if (cfg.modeAman || kontakHidup || mesinHidup || startState != START_IDLE) {
    sendHttpText(409, "Matikan kontak, mesin, dan Mode Aman terlebih dahulu sebelum menghapus kode remote.");
    return;
  }
  rfLearnSlot = RF_LEARN_NONE;
  cfg.rfKunci = cfg.rfBuka = cfg.rfMesin = cfg.rfModeAman = 0;
  saveConfig();
  flushConfigNow();
  bip(1, 350, 0, true);
  sendHttpText(200, "OK");
}

void handleCarOtaInfo() {
  char stampFirst = pgm_read_byte(CAR_OTA_SIGNATURE_STAMP);
  (void)stampFirst;
  sendHttpJson(200, "{\"ok\":true,\"ota\":true,\"md5Required\":true,\"md5Supported\":true,\"signatureGuard\":true,\"vehicleType\":\"" VEHICLE_TYPE "\",\"board\":\"ESP32-C3 SuperMini (Car V4.3 X3)\",\"firmware\":\"" FIRMWARE_VERSION "\"}");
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

    if (isAuthLocked(httpPeerIp(), millis())) {
      otaErrorMessage = "Terlalu banyak percobaan Kode Perangkat salah. Tunggu 20 detik.";
      return;
    }
    String expectedMd5;
    if (!otaUploadSah(expectedMd5)) {
      otaErrorMessage = "Autentikasi pembaruan gagal. Gunakan aplikasi Autora terbaru.";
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
    if (mesinHidup || kontakHidup || startState != START_IDLE) {
      otaErrorMessage = "Matikan kontak dan mesin mobil terlebih dahulu sebelum memperbarui perangkat.";
      return;
    }
    cachedBatteryVolts = readBatteryVoltageV();
    if (cachedBatteryVolts > 5.0f && cachedBatteryVolts < OTA_MIN_BATTERY_V) {
      otaErrorMessage = "Tegangan aki terlalu rendah (<11.6V). Isi aki terlebih dahulu sebelum memperbarui perangkat.";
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
  bool authLockedNow = isAuthLocked(httpPeerIp(), millis());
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
    server.send(code, "application/json", "{\"ok\":false,\"message\":\"" + jsonEscapeSimple(finalErr) + "\"}");
  }
}

// Utilitas yang hanya punya jalur HTTP. Parameter menjadi bagian path supaya ikut ditandatangani.
static bool layaniUtilitasHttp(const String& subCmd) {
  if      (subCmd.equalsIgnoreCase("ota"))           handleCarOtaInfo();
  else if (subCmd.equalsIgnoreCase("rfstate"))       handleCarRfStateJson();
  else if (subCmd.equalsIgnoreCase("rfcancel"))      handleCarRfCancel();
  else if (subCmd.equalsIgnoreCase("rfclear"))       handleCarRfClear();
  else if (startsWithIgnoreCase(subCmd, "rflearn/")) handleCarRfLearn(subCmd.substring(8).toInt());
  else return false;
  return true;
}

// Info dan status: boleh dibaca kapan pun, termasuk dari portal Setup
static bool layaniInfoHttp(const String& subCmd) {
  if (subCmd.equalsIgnoreCase("sistem/info")) {
    sendHttpJson(200, buildCarHandshakeJson());
    return true;
  }
  if (subCmd.length() == 0 || subCmd.equalsIgnoreCase("sistem/status")) {
    sendHttpJson(200, buildStatusJson());
    return true;
  }
  return false;
}

// GET /cmd/<perintah> yang tanda tangannya sudah sah
static void layaniPerintahHttp(const String& subCmd) {
  if (layaniInfoHttp(subCmd) || layaniUtilitasHttp(subCmd)) return;
  if (inSetupApMode) {
    sendHttpText(409, "Perangkat dalam Mode Pengaturan Awal. Selesaikan pengaturan Hotspot HP terlebih dahulu.");
    return;
  }
  const CarCmdStatus hasil = eksekusiPerintah(subCmd, "http");
  if (hasil == CAR_CMD_OK) sendHttpJson(200, buildStatusJson());
  else sendHttpJson(hasil == CAR_CMD_UNKNOWN ? 404 : 409, buildCarCmdErrorJson(hasil));
}

void daftarkanRoutes() {
  static const char* COLLECTED_HEADERS[] = { "X-Firmware-MD5", "X-Auth-Nonce", "X-Auth-Sig" };
  server.collectHeaders(COLLECTED_HEADERS, static_cast<size_t>(3));

  server.on("/", HTTP_GET, handleSetupPage);
  server.on("/setup/save", HTTP_POST, []() {
    if (!checkHttpNotLocked()) return;
    if (!inSetupApMode) {
      sendHttpJson(403, F("{\"ok\":false,\"message\":\"Hanya dapat diubah saat Mode Pengaturan Awal.\"}"));
      return;
    }
    handleCarProvisionWifi();
  });
  server.on("/setup/info", HTTP_GET, handleCarSetupInfo); // Tidak membocorkan Kode Perangkat utuh
  server.on("/auth/nonce", HTTP_GET, handleHttpAuthNonce);
  server.on("/cmd/ota", HTTP_POST, handleCarOtaFinished, handleCarOtaUploadChunk);

  server.onNotFound([]() {
    String path = server.uri();
    if (path.equalsIgnoreCase("/favicon.ico") || path.equalsIgnoreCase("/robots.txt")) {
      sendHttpText(404, "Not found");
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
        handleCarResetWifi();
      } else if (startsWithIgnoreCase(subCmd, "setup/wifi/") && signedWifiBodyMatches(subCmd.substring(11))) {
        handleCarProvisionWifi();
      } else {
        sendHttpJson(400, F("{\"ok\":false,\"message\":\"Permintaan pengaturan tidak valid.\"}"));
      }
      return;
    }

    // 2) Aplikasi lama di Mode Pengaturan Awal (Wi-Fi Car_Setup_XXXX, sandi per unit): /<Kode Perangkat>/setup/...
    if (strlen(cfg.deviceSerial) > 0 && startsWithIgnoreCase(path, cfg.deviceSerial)) {
      if (!inSetupApMode) { // Di jaringan Hotspot, URL berisi Kode Perangkat bisa disadap
        sendHttpJson(403, F("{\"ok\":false,\"error\":\"HTTP_HMAC_REQUIRED\",\"message\":\"Perbarui aplikasi Autora: jalur lama tanpa tanda tangan sudah ditutup.\"}"));
        return;
      }
      if (!checkHttpNotLocked()) return;
      String subCmd = path.substring(strlen(cfg.deviceSerial));
      while (subCmd.startsWith("/")) subCmd.remove(0, 1);
      subCmd.trim();
      if (subCmd.equalsIgnoreCase("setup/wifi"))      { handleCarProvisionWifi(); return; }
      if (subCmd.equalsIgnoreCase("setup/resetwifi")) { handleCarResetWifi(); return; }
      if (server.method() == HTTP_GET && layaniInfoHttp(subCmd)) return;
    }

    if (!checkHttpNotLocked()) return;
    recordAuthFailure(httpPeerIp(), millis());
    sendHttpText(404, "Akses ditolak / perintah tidak dikenali.");
  });
}
