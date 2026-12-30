#pragma once

// ============================================================================
// SERIAL MONITOR CLI PRODUKSI (PAIRING RF, KALIBRASI STARTER, WIFI & SERIAL)
// Dipisahkan dari inputs_rf_serial.h agar pembacaan sensor/RF lebih fokus.
// Default NONAKTIF pada build produksi (hemat Flash/RAM & keamanan port USB).
// Aktifkan saat bench-debugging dengan: #define SARAMA_ENABLE_SERIAL_CLI 1
// ============================================================================
#ifndef SARAMA_ENABLE_SERIAL_CLI
#define SARAMA_ENABLE_SERIAL_CLI 0
#endif

#if SARAMA_ENABLE_SERIAL_CLI

static char   serialCmdBuf[128];
static size_t serialCmdLen      = 0;
static bool   serialCmdOverflow = false;

void printRfList() {
  Serial.println(F("=== Kode Remote RF 433MHz ==="));
  Serial.print(F("1. LOCK (MODE AMAN)     : ")); Serial.println(cfg.rfAman);
  Serial.print(F("2. UNLOCK (MODE NORMAL) : ")); Serial.println(cfg.rfNormal);
  Serial.print(F("3. FINDER MOTOR (3x3)   : ")); Serial.println(cfg.rfBeep);
  Serial.print(F("4. START/STOP (TAHAN)   : ")); Serial.println(cfg.rfStartStop);
  for (uint8_t i = 0; i < 4; i++) { Serial.print(F("Remote Cadangan, tombol ")); Serial.print(i + 1); Serial.print(F(": ")); Serial.println(rfCadangan[i]); }
}

void handleSerialLine(String cmd) {
  cmd.trim();
  if (cmd.length() == 0) return;

  if (cmd.equalsIgnoreCase("help")) {
    Serial.println(F("Info      : status | wifi | rf list | rf clear | getar on | getar off"));
    Serial.println(F("Pairing   : rf learn 1 (Lock/Aman) | rf learn 2 (Unlock/Normal) | rf learn 3 (Finder) | rf learn 4 (Start/Stop & Reset WiFi)"));
    Serial.println(F("Kalibrasi : starter set <crankMs 400..2500> <pumpMs 0..4000>"));
    Serial.println(F("Produksi  : serial set <SN> | wifi set <SSID>|<PASS> | wifi reset | reboot"));
    return;
  }
  if (cmd.equalsIgnoreCase("getar on")) {
    actionGetarOn();
    Serial.println(F("[VIBRATION] Sensor Getar D0 diaktifkan (ON)."));
    return;
  }
  if (cmd.equalsIgnoreCase("getar off")) {
    if (cfg.modeAman) {
      Serial.println(F("[VIBRATION] Ditolak: Buka Mode Normal terlebih dahulu untuk menonaktifkan sensor getar."));
      return;
    }
    actionGetarOff();
    Serial.println(F("[VIBRATION] Sensor Getar D0 dinonaktifkan (OFF)."));
    return;
  }
  if (cmd.equalsIgnoreCase("status")) {
    Serial.print(F("Status 5-bit: "));
    Serial.println(buildStatusCode5Bit());
    Serial.print(F("D2 Kontak: "));
    Serial.print(readPhysicalKontakOn() ? F("ON") : F("OFF"));
    Serial.print(F(" | D0 Getar: "));
    Serial.print(digitalRead(PIN_VIBRATION_SENSOR) == HIGH ? F("HIGH") : F("LOW"));
    Serial.print(F(" ("));
    Serial.print(cfg.vibrationSensorOn ? F("ON") : F("OFF"));
    Serial.println(F(")"));
    Serial.print(F("Starter Crank: "));
    Serial.print(cfg.starterCrankMs);
    Serial.print(F("ms | Pompa: "));
    Serial.print(cfg.fuelPumpDelayMs);
    Serial.print(F("ms | A0 Base: "));
    Serial.println(starterA0Baseline);
    Serial.print(F("Free Heap: "));
    Serial.print(ESP.getFreeHeap());
    Serial.print(F(" B | Max Block: "));
    Serial.print(ESP.getMaxFreeBlockSize());
    Serial.print(F(" B | Reset: "));
    Serial.println(ESP.getResetReason());
    return;
  }
  if (startsWithIgnoreCase(cmd, "starter set ")) {
    if (cfg.modeAman) {
      Serial.println(F("[STARTER] Ditolak: Buka Mode Normal terlebih dahulu sebelum mengubah kalibrasi."));
      return;
    }
    String rest = cmd.substring(12);
    rest.trim();
    int sp = rest.indexOf(' ');
    if (sp <= 0) {
      Serial.println(F("[STARTER] Format: starter set <crankMs 400..2500> <pumpMs 0..4000>"));
      return;
    }
    int cVal = rest.substring(0, sp).toInt();
    int pVal = rest.substring(sp + 1).toInt();
    if (!actionSetStarterCalibration((uint16_t)constrain(cVal, (int)STARTER_CRANK_MIN_MS, (int)STARTER_CRANK_MAX_MS),
                                     (uint16_t)constrain(pVal, (int)FUEL_PUMP_MIN_MS, (int)FUEL_PUMP_MAX_MS))) {
      Serial.println(F("[STARTER] Ditolak: tunggu proses starter selesai terlebih dahulu."));
    }
    return;
  }
  if (cmd.equalsIgnoreCase("wifi")) {
    Serial.print(F("Mode   : ")); Serial.println(inSetupApMode ? F("SETUP AP") : F("CLIENT STA"));
    Serial.print(F("Serial : "));
    if (cfg.modeAman) {
      char maskedSn[16];
      formatMaskedSerialHint(activeSerialPrefix(), maskedSn, sizeof(maskedSn));
      Serial.print(maskedSn);
      Serial.println(F(" (Mode Aman — buka Mode Normal untuk lihat penuh)"));
    } else {
      Serial.println(activeSerialPrefix());
    }
    if (inSetupApMode) {
      char apPass[64];
      bool usesSerialPass = buildSetupApPassword(apPass, sizeof(apPass));
      Serial.print(F("AP     : ")); Serial.println(setupApSsid);
      Serial.print(F("Sandi  : "));
      if (cfg.modeAman && usesSerialPass) {
        Serial.println(F("*** (tersembunyi di Mode Aman)"));
      } else {
        Serial.print(apPass);
        Serial.println(usesSerialPass ? F(" (Serial Unit)") : F(" (Default)"));
      }
      Serial.println(F("IP AP  : 192.168.4.1"));
    } else {
      Serial.print(F("SSID   : "));
      if (cfg.modeAman) {
        Serial.println(F("(tersembunyi di Mode Aman)"));
      } else {
        Serial.println(activeWifiSsid());
      }
      Serial.print(F("Konek  : ")); Serial.println(WiFi.status() == WL_CONNECTED ? F("YA") : F("BELUM"));
      Serial.print(F("IP     : ")); Serial.println(WiFi.localIP());
    }
    return;
  }
  if (startsWithIgnoreCase(cmd, "wifi set ")) {
    if (cfg.modeAman || kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
      Serial.println(F("[WIFI] Ditolak: Buka Mode Normal & matikan Kontak terlebih dahulu."));
      return;
    }
    String rest = cmd.substring(9);
    int barIdx = rest.indexOf('|');
    String ssid = (barIdx >= 0) ? rest.substring(0, barIdx) : rest;
    String pass = (barIdx >= 0) ? rest.substring(barIdx + 1) : "";
    ssid.trim();
    if (ssid.length() < 1 || ssid.length() > 32) {
      Serial.println(F("[WIFI] SSID harus 1..32 karakter. Format: wifi set <SSID>|<PASS>"));
      return;
    }
    if (pass.length() > 0 && (pass.length() < 8 || pass.length() > 63)) {
      Serial.println(F("[WIFI] Password WPA2 harus 8..63 karakter (atau kosongkan)."));
      return;
    }
    applyProvisionedWifiCredentials(ssid, pass);
    forceBeepCount(2);
    return;
  }
  if (cmd.equalsIgnoreCase("wifi reset")) {
    if (cfg.modeAman || kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
      Serial.println(F("[WIFI] Ditolak: Buka Mode Normal & matikan Kontak terlebih dahulu."));
      return;
    }
    Serial.println(F("[WIFI] Menghapus pengaturan Hotspot & masuk Mode Pengaturan Awal (Setup AP)..."));
    enterWifiSetupApMode(true, true);
    return;
  }
  if (cmd.equalsIgnoreCase("reboot")) {
    if (cfg.modeAman || kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
      Serial.println(F("[SYSTEM] Ditolak: Buka Mode Normal & matikan Kontak terlebih dahulu."));
      return;
    }
    Serial.println(F("[SYSTEM] Memulai ulang perangkat..."));
    allRelaysOffSafe();
    flushConfigNow();
    delay(150);
    ESP.restart();
    return;
  }
  if (startsWithIgnoreCase(cmd, "serial set ")) {
    if (cfg.modeAman || kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
      Serial.println(F("[SERIAL] Ditolak: Buka Mode Normal & matikan Kontak terlebih dahulu."));
      return;
    }
    String nextSn = cmd.substring(11);
    nextSn.trim();
    if (!isValidSerialString(nextSn.c_str())) {
      Serial.println(F("[SERIAL] Format SN tidak valid (wajib 6..20 huruf/angka tanpa spasi)."));
      return;
    }
    copySafeCString(cfg.deviceSerial, sizeof(cfg.deviceSerial), nextSn.c_str());
    emergencyPinDirty = true;
    phoneClearAll();
    accessPassSave(); // Simpan ulang PIN Tamu dengan mask Kode Perangkat baru
    saveConfig();
    flushConfigNow();
    Serial.print(F("[SERIAL] Serial disimpan: "));
    Serial.println(activeSerialPrefix());
    Serial.println(F("[SERIAL] Restart modul agar rute baru aktif..."));
    delay(150);
    ESP.restart();
    return;
  }
  if (cmd.equalsIgnoreCase("rf list")) {
    if (cfg.modeAman) {
      Serial.println(F("[RF] Tersembunyi di Mode Aman — buka Mode Normal untuk melihat kode remote."));
      return;
    }
    printRfList();
    return;
  }
  if (cmd.equalsIgnoreCase("rf clear")) {
    if (cfg.modeAman || kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
      Serial.println(F("[RF] Ditolak: Buka Mode Normal & matikan Kontak terlebih dahulu."));
      return;
    }
    setRfLearnMode(RF_LEARN_NONE, millis());
    rfHapusRemote(nullptr);
    saveConfig();
    flushConfigNow();
    forceLongBeepCount(1); // 1x Beep Panjang (450ms) tanda seluruh kode remote RF dihapus
    Serial.println(F("[RF] Semua kode remote dihapus."));
    return;
  }
  if (startsWithIgnoreCase(cmd, "rf learn")) {
    if (cfg.modeAman || kontakOn || starterOn || starterPreDelayActive || dsPhase != DS_IDLE) {
      Serial.println(F("[RF] Ditolak: Buka Mode Normal & matikan Kontak terlebih dahulu sebelum pairing."));
      return;
    }
  }
  if (cmd.equalsIgnoreCase("rf learn 1") || cmd.equalsIgnoreCase("rf learn lock") || cmd.equalsIgnoreCase("rf learn aman"))     { setRfLearnMode(RF_LEARN_AMAN, millis());      Serial.println(F("Tekan TOMBOL 1 (LOCK / Mode Aman) DUA KALI dalam 15 dtk..."));         return; }
  if (cmd.equalsIgnoreCase("rf learn 2") || cmd.equalsIgnoreCase("rf learn unlock") || cmd.equalsIgnoreCase("rf learn normal")) { setRfLearnMode(RF_LEARN_NORMAL, millis());    Serial.println(F("Tekan TOMBOL 2 (UNLOCK / Mode Normal) DUA KALI dalam 15 dtk..."));     return; }
  if (cmd.equalsIgnoreCase("rf learn 3") || cmd.equalsIgnoreCase("rf learn finder") || cmd.equalsIgnoreCase("rf learn beep"))   { setRfLearnMode(RF_LEARN_BEEP, millis());      Serial.println(F("Tekan TOMBOL 3 (Finder Motor) DUA KALI dalam 15 dtk..."));             return; }
  if (cmd.equalsIgnoreCase("rf learn 4") || cmd.equalsIgnoreCase("rf learn start"))                                             { setRfLearnMode(RF_LEARN_STARTSTOP, millis()); Serial.println(F("Tekan TOMBOL 4 (Start/Matikan) DUA KALI dalam 15 dtk..."));             return; }
}

void processSerialCommand() {
  while (Serial.available() > 0) {
    char ch = (char)Serial.read();
    if (ch == '\r' || ch == '\n') {
      if (serialCmdOverflow) {
        serialCmdLen = 0;
        serialCmdOverflow = false;
        Serial.println(F("[SERIAL] Perintah terlalu panjang (maks 127 karakter) — dibatalkan."));
      } else if (serialCmdLen > 0) {
        serialCmdBuf[serialCmdLen] = '\0';
        String line(serialCmdBuf);
        serialCmdLen = 0;
        handleSerialLine(line);
      }
    } else if (!serialCmdOverflow) {
      if (serialCmdLen < sizeof(serialCmdBuf) - 1) {
        serialCmdBuf[serialCmdLen++] = ch;
      } else {
        serialCmdOverflow = true;
      }
    }
  }
}

#else

static inline void processSerialCommand() {}

#endif
