#pragma once
#include <Arduino.h>
#include "config.h"
#include "crypto_auth.h"
#include "state_globals.h"
#include "car_storage.h"

// ============================================================================
// BUZZER (K6) & SEIN/HAZARD (K7) NON-BLOCKING ENGINE
// ============================================================================
void onCarBuzCutoffTimer() {
  setRelayPin(PIN_BUZZER, false);
  buzHardwareCutoffFired = true;
}

inline void disarmCarBuzCutoff() {
  buzCutoffTicker.detach();
  buzHardwareCutoffFired = false;
}

inline void armCarBuzCutoff(int durasiOn) {
  buzCutoffTicker.detach();
  buzHardwareCutoffFired = false;
  uint32_t safeMs = (durasiOn <= 0) ? 120U : (durasiOn > 500 ? 500U : (uint32_t)durasiOn);
  buzCutoffTicker.once_ms(safeMs, onCarBuzCutoffTimer);
}

void bip(int jumlah, int durasiOn = 120, int durasiOff = 180, bool force = false) {
  if (jumlah <= 0 || durasiOn <= 0) return;
  bool hijackAlarmActive = (hijackStage == HIJACK_SIREN || hijackStage == HIJACK_WAIT_BRAKE);
  if ((!force && cfg.modeSilent) || alarmPintuAktif || hijackAlarmActive) return;
  sirineManualAktif = false;
  disarmCarBuzCutoff();
  buzSisaBip     = jumlah;
  buzOnMs        = (durasiOn > 500) ? 500 : durasiOn;
  buzOffMs       = (durasiOff < 0) ? 0 : durasiOff;
  buzSedangNyala = true;
  buzTimer       = millis();
  setRelayPin(PIN_BUZZER, true);
  armCarBuzCutoff(buzOnMs);
}

void kedipSein(int jumlah) {
  if (hazardAktif || alarmPintuAktif) return;
  seinSisaKedip   = jumlah;
  seinSedangNyala = true;
  seinTimer       = millis();
  setRelayPin(PIN_SEIN, true);
}

inline void setCarLastAlarmReason(const char* reason) {
  if (reason == nullptr || reason[0] == '\0') return;
  strncpy(lastAlarmReason, reason, sizeof(lastAlarmReason) - 1);
  lastAlarmReason[sizeof(lastAlarmReason) - 1] = '\0';
}

void triggerAlarmPintu(unsigned long now, bool fromVibration, const char* explicitReason = nullptr) {
  disarmCarBuzCutoff();
  sirineManualAktif   = false;
  buzSisaBip          = 0;
  alarmPintuAktif     = true;
  alarmPintuStartedMs = now;
  buzSedangNyala      = true;
  buzTimer            = now;
  seinSedangNyala     = true;
  seinTimer           = now;
  if (fromVibration) {
    setCarLastAlarmReason(explicitReason != nullptr ? explicitReason : "vibration");
    if (alarmVibCycleCount < 255) {
      alarmVibCycleCount++;
      vibLastFullAlarmMs = now;
    }
  } else {
    setCarLastAlarmReason(explicitReason != nullptr ? explicitReason : "door");
  }
  vibWarnAwayAtMs = 0;
  setRelayPin(PIN_BUZZER, true);
  setRelayPin(PIN_SEIN, true);
  setModeAman(true);
  broadcastStatusAll();
}

void updateBuzzer() {
  unsigned long now = millis();
  bool hijackAlarmActive = (hijackStage == HIJACK_SIREN || hijackStage == HIJACK_WAIT_BRAKE);
  if (alarmPintuAktif || hijackAlarmActive) {
    disarmCarBuzCutoff();
    if (alarmPintuAktif && !hijackAlarmActive &&
        alarmPintuStartedMs != 0 && elapsedSince(now, alarmPintuStartedMs) >= ALARM_MAX_DURATION_MS) {
      alarmPintuAktif     = false;
      alarmPintuStartedMs = 0;
      sirineManualAktif   = false;
      buzSedangNyala      = false;
      setRelayPin(PIN_BUZZER, false);
      if (!hazardAktif) {
        seinSedangNyala = false;
        setRelayPin(PIN_SEIN, false);
      }
      SARAMA_LOGLN(F("[ALARM] Batas durasi 35 dtk tercapai -> sirine berhenti otomatis (Mode Aman tetap siaga)."));
      broadcastStatusAll();
      return;
    }
    if (buzSedangNyala && elapsedSince(now, buzTimer) >= 250) {
      setRelayPin(PIN_BUZZER, false);
      buzSedangNyala = false;
      buzTimer = now;
    } else if (!buzSedangNyala && elapsedSince(now, buzTimer) >= 120) {
      setRelayPin(PIN_BUZZER, true);
      buzSedangNyala = true;
      buzTimer = now;
    }
    return;
  }
  if (buzSisaBip <= 0) {
    if (sirineManualAktif) {
      if (buzHardwareCutoffFired || elapsedSince(now, sirineManualStartMs) >= SIRINE_MANUAL_MAX_MS) {
        disarmCarBuzCutoff();
        sirineManualAktif = false;
        buzSedangNyala = false;
        setRelayPin(PIN_BUZZER, false);
        broadcastStatusAll();
      }
      return;
    }
    if (buzSedangNyala || buzHardwareCutoffFired) {
      disarmCarBuzCutoff();
      buzSedangNyala = false;
    }
    setRelayPin(PIN_BUZZER, false);
    return;
  }
  if (buzSedangNyala && (buzHardwareCutoffFired || elapsedSince(now, buzTimer) >= (unsigned long)buzOnMs)) {
    disarmCarBuzCutoff();
    setRelayPin(PIN_BUZZER, false);
    buzSedangNyala = false;
    buzSisaBip--;
    buzTimer = now;
  } else if (!buzSedangNyala && buzSisaBip > 0 && elapsedSince(now, buzTimer) >= (unsigned long)buzOffMs) {
    buzSedangNyala = true;
    buzTimer = now;
    setRelayPin(PIN_BUZZER, true);
    armCarBuzCutoff(buzOnMs);
  }
}

void updateSein() {
  unsigned long now = millis();
  bool hijackAlarmActive = (hijackStage == HIJACK_SIREN || hijackStage == HIJACK_WAIT_BRAKE);
  if (hazardAktif || alarmPintuAktif || hijackAlarmActive) {
    unsigned long interval = (alarmPintuAktif || hijackAlarmActive) ? 260UL : 450UL;
    if (elapsedSince(now, seinTimer) >= interval) {
      seinSedangNyala = !seinSedangNyala;
      setRelayPin(PIN_SEIN, seinSedangNyala);
      seinTimer = now;
    }
    return;
  }
  if (seinSisaKedip <= 0) return;
  if (seinSedangNyala && elapsedSince(now, seinTimer) >= 240UL) {
    setRelayPin(PIN_SEIN, false);
    seinSedangNyala = false;
    seinSisaKedip--;
    seinTimer = now;
  } else if (!seinSedangNyala && seinSisaKedip > 0 && elapsedSince(now, seinTimer) >= 220UL) {
    setRelayPin(PIN_SEIN, true);
    seinSedangNyala = true;
    seinTimer = now;
  }
}

// ============================================================================
// FORMAT STATUS JSON & HANDSHAKE (SINKRON DENGAN BIKORA APP MULTI-MODUL)
// ============================================================================
uint8_t getCarStarterCooldownRemainingSec(unsigned long now);

String buildStatusJson(const char* ackId) {
  String json;
  json.reserve(960);
  json += "{\"type\":\"status\",\"protoVer\":2,\"stateSeq\":" + String((unsigned long)stateSeq) + ",\"src\":\"" + String(lastStateSource) + "\",\"wsAck\":true,";
  json += "\"vehicleType\":\"" VEHICLE_TYPE "\",";
  json += "\"device\":\"" + String(DEVICE_NAME) + "\",";
  json += "\"firmware\":\"" FIRMWARE_VERSION "\",";
  json += "\"kontak\":"          + String(kontakHidup ? "true" : "false") + ",";
  json += "\"ac\":"              + String(acHidup ? "true" : "false") + ",";
  json += "\"mesin\":"           + String((mesinHidup || engineDetectedByVolt) ? "true" : "false") + ",";
  json += "\"terkunci\":"        + String(pintuTerkunci ? "true" : "false") + ",";
  json += "\"sein\":"            + String(hazardAktif ? "true" : "false") + ",";
  json += "\"mode_aman\":"       + String(cfg.modeAman ? "true" : "false") + ",";
  json += "\"immobilizer\":"     + String(cfg.modeAman ? "true" : "false") + ",";
  json += "\"silent\":"          + String(cfg.modeSilent ? "true" : "false") + ",";
  json += "\"proximity\":"       + String(cfg.modeProximity ? "true" : "false") + ",";
  json += "\"auto_lock_rem\":"   + String(cfg.autoLockRem ? "true" : "false") + ",";
  json += "\"rf_aktif\":"        + String(cfg.remoteRFAktif ? "true" : "false") + ",";
  json += "\"rfAllowNoPhone\":"  + String(rfAllowNoPhone ? "true" : "false") + ",";
  json += "\"emergPinSet\":"     + String(emergencyPinEnabled ? "true" : "false") + ",";
  json += "\"alarm_pintu\":"     + String(alarmPintuAktif ? "true" : "false") + ",";
  json += "\"alarm_rem\":"       + String(alarmRemAktif ? "true" : "false") + ",";
  json += "\"alarm_rem_bunyi\":" + String(alarmRemBunyi ? "true" : "false") + ",";
  json += "\"bengkel\":"         + String(bengkelModeActive ? "true" : "false") + ",";
  json += "\"anti_begal\":"      + String(antiBegalAktif ? "true" : "false") + ",";
  json += "\"hijack_stage\":"    + String((int)hijackStage) + ",";
  json += "\"remote_start\":"    + String(remoteStartActive ? "true" : "false") + ",";
  json += "\"handbrake\":"       + String(handbrakeStable ? "true" : "false") + ",";
  json += "\"immo_cut\":"        + String(immoCutActive ? "true" : "false") + ",";
  json += "\"ign_sense\":"       + String(ignSenseStable ? "true" : "false") + ",";
  json += "\"ign_tamper\":"      + String(ignTamperActive ? "true" : "false") + ",";
  json += "\"vibLevel\":"        + String((unsigned int)vibSensitivityLevel) + ",";
  json += "\"starterCrankMs\":"  + String((unsigned int)cfg.durasiCrankMs) + ",";
  json += "\"fuelPumpDelayMs\":" + String((unsigned int)cfg.durasiEcuMs) + ",";
  json += "\"starterCooldownSec\":" + String((unsigned int)getCarStarterCooldownRemainingSec(millis())) + ",";
  json += "\"battV\":"           + String(cachedBatteryVolts, 2) + ",";
  json += "\"crankMinV\":"       + String(lastCrankMinVolts, 2) + ",";
  json += "\"tempC\":"           + String(cachedTempC, 1) + ",";
  json += "\"tempHigh\":"        + String(moduleTempHighActive ? "true" : "false") + ",";
  json += "\"lastAlarm\":\""     + String(lastAlarmReason) + "\",";
  json += "\"battLow\":"         + String(batteryLowActive ? "true" : "false") + ",";
  json += "\"battHigh\":"        + String(batteryOverchargeActive ? "true" : "false") + ",";
  json += "\"resetReason\":\""   + String(lastResetReasonCode) + "\",";
  json += "\"bootCount\":"       + String((unsigned long)deviceBootCount) + ",";
  json += "\"ble\":"             + String(bleClientConnected ? "true" : "false") + ",";
  json += "\"sta_terhubung\":"   + String(WiFi.status() == WL_CONNECTED ? "true" : "false") + ",";
  json += "\"rssi\":"            + String(WiFi.status() == WL_CONNECTED ? WiFi.RSSI() : bleLastRssi);
  if (ackId != nullptr && ackId[0] != '\0') {
    json += ",\"ackId\":\"" + String(ackId) + "\"";
  }
  json += "}";
  return json;
}

String buildCarHandshakeJson() {
  String json;
  json.reserve(640);
  json += F("{\"signal\":\"handshake\",\"protoVer\":2,\"device\":\"");
  json += DEVICE_NAME;
  json += F("\",\"target\":\"esp32c3_car\",\"pcb\":\"V4.3_X3\",\"mcu\":\"ESP32-C3\",\"vehicleType\":\"" VEHICLE_TYPE "\",\"board\":\"ESP32-C3 SuperMini (Car V4.3 X3)\",\"firmware\":\"" FIRMWARE_VERSION "\",\"wsAck\":true,\"wsChallengeAuth\":true,\"ble\":true,\"requireSerial\":");
  json += (REQUIRE_SERIAL_LOCK ? F("true") : F("false"));
  json += F(",\"provisioned\":");
  json += (cfg.wifiProvisioned ? F("true") : F("false"));
  json += F(",\"setupMode\":");
  json += (inSetupApMode ? F("true") : F("false"));
  json += F(",\"wsPort\":");
  json += String((unsigned int)WS_PORT);
  json += F(",\"capabilities\":{\"ignition\":true,\"starter\":true,\"seat\":false,\"alarm\":true,\"autoStart\":true,\"sleep\":false,\"silence\":true,\"remoteFisik\":true,\"vibrationSensor\":true,\"findMotor\":true,\"valet\":true,\"remoteStartCutoff\":true,\"antiBegal\":true,\"immoCut\":true,\"ignSense\":true,\"ota\":true,\"ble\":true,\"batteryAdc\":true},\"features\":[]}");
  return json;
}

void broadcastStatusAll() {
  bumpStateSeq();
  String payload = buildStatusJson();
  String ackPayload;
  bool hasAckTarget = (wsActiveReplyClient >= 0 && wsActiveReplyAckId != nullptr && wsActiveReplyAckId[0] != '\0');
  if (hasAckTarget) {
    ackPayload = buildStatusJson(wsActiveReplyAckId);
  }
  for (uint8_t i = 0; i < WEBSOCKETS_SERVER_CLIENT_MAX; i++) {
    if (wsClientAuthed[i]) {
      if (hasAckTarget && (int8_t)i == wsActiveReplyClient) {
        webSocket.sendTXT(i, ackPayload);
        wsAckReplySent = true;
      } else {
        webSocket.sendTXT(i, payload);
      }
    }
  }
  portENTER_CRITICAL(&bleMux);
  bleStatusNotifyPending = true;
  portEXIT_CRITICAL(&bleMux);
}

// ============================================================================
// AKSI KONTROL MOBIL (K1..K8 FULL RELAY + GEMBOK 2 IMMO_CUT + IGN_SENSE)
// ============================================================================
inline void syncHiddenImmoCutoff() {
  // Gembok 2 Fail-Secure NO (GPIO20): hanya tersambung saat tidak Mode Aman DAN kontak/mesin/starter aktif
  bool allowEngine = !cfg.modeAman && (kontakHidup || mesinHidup || startState != START_IDLE);
  digitalWrite(PIN_IMMO_CUT, allowEngine ? HIGH : LOW);
  immoCutActive = allowEngine;
}

void resetAntiBegalState(bool stopSirenAndHazard = true) {
  bool wasAlarmStage = (hijackStage == HIJACK_SIREN || hijackStage == HIJACK_WAIT_BRAKE);
  hijackStage                 = HIJACK_IDLE;
  hijackDoorOpenedDuringDrive = false;
  hijackStartedMs             = 0;
  hijackLastWarnBeepMs        = 0;
  hijackOverrideClicks        = 0;
  hijackOverrideFirstMs       = 0;
  hijackStopHoldStartMs       = 0;
  if (stopSirenAndHazard && wasAlarmStage && !alarmPintuAktif) {
    disarmCarBuzCutoff();
    buzSisaBip     = 0;
    buzSedangNyala = false;
    setRelayPin(PIN_BUZZER, false);
    if (!hazardAktif) {
      seinSedangNyala = false;
      setRelayPin(PIN_SEIN, false);
    }
  }
}

void setModeAman(bool aktif) {
  cfg.modeAman = aktif;
  if (aktif) {
    bengkelModeActive    = false;
    bengkelModeStartedMs = 0;
    remoteStartActive    = false;
    remoteStartEndAtMs   = 0;
    vibWarnAwayAtMs      = 0;
    emergencyPinTripActive = false;
    emergPinRearmAfterExit = false;
    emergPinRearmDoorSeen  = false;
    emergPinRearmSinceMs   = 0;
  } else {
    ignTamperActive        = false;
    vibWarnAwayAtMs        = 0;
    emergPinRearmAfterExit = false;
    emergPinRearmDoorSeen  = false;
    emergPinRearmSinceMs   = 0;
    emergPinEntryActive    = false;
    emergPinWaitEnterRelease = false;
    emergPinDigitIdx       = 0;
    emergPinCurrentClicks  = 0;
  }
  syncHiddenImmoCutoff();
  saveConfig();
  if (aktif) {
    flushConfigNow(); // Simpan Mode Aman instan ke EEPROM agar cabut-pasang aki tidak mengembalikan ke Mode Normal
  }
}

void mulaiPulsaPintu(uint8_t pin) {
  setRelayPin(PIN_BUKA, false);
  setRelayPin(PIN_KUNCI, false);
  setRelayPin(pin, true);
  pinPulsaAktif = pin;
  pulsaTimer    = millis();
}

void updatePulsaPintu() {
  if (pinPulsaAktif != 255 && elapsedSince(millis(), pulsaTimer) >= PULSA_PINTU_MS) {
    setRelayPin(pinPulsaAktif, false);
    pinPulsaAktif = 255;
  }
}

void aksiKunciPintu() {
  bool doorOpen          = (digitalRead(PIN_SENSOR) == LOW);
  pintuTerkunci          = true;
  alarmVibCycleCount     = 0;
  vibWarnAwayAtMs        = 0;
  vibLastFullAlarmMs     = 0;
  carAutoRelockArmed     = false;
  carAutoRelockStartedMs = 0;
  siapBukaProximity      = true;
  siapKunciProximity     = false;
  mulaiPulsaPintu(PIN_KUNCI);
  if (doorOpen) {
    // Peringatan OEM: 3x beep cepat (abaikan silent mode) bila pintu belum tertutup rapat saat dikunci manual
    bip(3, 60, 60, true);
    kedipSein(2);
    SARAMA_LOGLN(F("[LOCK] Peringatan: pintu masih terbuka saat dikunci!"));
  } else {
    bip(1, 180, 0);
    kedipSein(1);
  }
  broadcastStatusAll();
}

void aksiBukaPintu() {
  pintuTerkunci      = false;
  siapKunciProximity = true;
  siapBukaProximity  = false;
  alarmPintuAktif    = false;
  alarmPintuStartedMs = 0;
  alarmVibCycleCount = 0;
  vibWarnAwayAtMs    = 0;
  vibLastFullAlarmMs = 0;
  alarmRemAktif      = false;
  alarmRemBunyi      = false;
  sirineManualAktif  = false;
  if (!kontakHidup && !mesinHidup && !bengkelModeActive) {
    // OEM Re-Arm: jika 45 detik setelah Unlock pintu tidak dibuka & kontak tidak ON, kunci kembali otomatis
    carAutoRelockArmed     = true;
    carAutoRelockStartedMs = millis();
  } else {
    carAutoRelockArmed     = false;
    carAutoRelockStartedMs = 0;
  }
  disarmCarBuzCutoff();
  setRelayPin(PIN_BUZZER, false);
  if (!hazardAktif) setRelayPin(PIN_SEIN, false);
  mulaiPulsaPintu(PIN_BUKA);
  bip(2, 120, 180);
  kedipSein(2);
  broadcastStatusAll();
}

void aksiAcOn() {
  if (cfg.modeAman) {
    broadcastStatusAll();
    return;
  }
  acHidup         = true;
  alarmRemAktif   = false;
  alarmRemBunyi   = false;
  if (!kontakHidup) {
    countPushNonRem = 1;
    acOnlyStartedMs = millis();
  } else {
    acOnlyStartedMs = 0;
  }
  setRelayPin(PIN_AC, true);
  if (kontakHidup) {
    setRelayPin(PIN_IG2, true);
  }
  bip(1, 150, 0);
  broadcastStatusAll();
}

void aksiAcOff() {
  acHidup         = false;
  acOnlyStartedMs = 0;
  if (!kontakHidup) {
    countPushNonRem = 0;
  }
  setRelayPin(PIN_AC, false);
  setRelayPin(PIN_IG2, false);
  bip(1, 150, 0);
  broadcastStatusAll();
}

void aksiKontakOn() {
  if (cfg.modeAman) {
    broadcastStatusAll();
    return;
  }
  kontakHidup     = true;
  acHidup         = true;
  kontakOnSinceMs = millis();
  countPushNonRem = 2;
  alarmRemAktif   = false;
  alarmRemBunyi   = false;
  siapAlarmRem    = true;
  setRelayPin(PIN_KONTAK, true);
  setRelayPin(PIN_AC, true);
  setRelayPin(PIN_IG2, true);
  syncHiddenImmoCutoff();
  bip(2, 120, 180);
  broadcastStatusAll();
}

static unsigned long crankTimestamps[STARTER_COOLDOWN_MAX_CRANKS] = {0};
static uint8_t       crankTimestampCount = 0;
static unsigned long starterCooldownUntilMs = 0;

uint8_t getCarStarterCooldownRemainingSec(unsigned long now) {
  if (starterCooldownUntilMs == 0) return 0;
  if ((long)(now - starterCooldownUntilMs) >= 0) {
    starterCooldownUntilMs = 0;
    return 0;
  }
  unsigned long remMs = (unsigned long)(starterCooldownUntilMs - now);
  unsigned long sec = (remMs + 999UL) / 1000UL;
  return (uint8_t)(sec > 30UL ? 30UL : sec);
}

bool canSafelyCrankEngine(unsigned long now, bool allowManualReCrank = false) {
  if (cfg.modeAman || startState != START_IDLE || engineDetectedByVolt) {
    return false;
  }
  if (!allowManualReCrank && mesinHidup) {
    return false;
  }
  if (readBatteryVoltageV() >= BATTERY_ENGINE_RUNNING_V) {
    engineDetectedByVolt = true;
    SARAMA_LOGLN(F("[STARTER] Ditolak: Mesin terdeteksi sudah hidup (>=13.4V)!"));
    return false;
  }
  if (starterCooldownUntilMs != 0 && (long)(now - starterCooldownUntilMs) < 0) {
    SARAMA_LOGLN(F("[STARTER] Ditolak: Dinamo starter dalam masa jeda pendinginan 5 dtk."));
    bip(2, 60, 60, true);
    return false;
  }
  // Hitung jumlah crank dalam 20 detik terakhir
  uint8_t recent = 0;
  for (uint8_t i = 0; i < crankTimestampCount; i++) {
    if (elapsedSince(now, crankTimestamps[i]) <= STARTER_COOLDOWN_WINDOW_MS) {
      crankTimestamps[recent++] = crankTimestamps[i];
    }
  }
  crankTimestampCount = recent;
  if (crankTimestampCount >= STARTER_COOLDOWN_MAX_CRANKS) {
    starterCooldownUntilMs = now + STARTER_COOLDOWN_LOCK_MS;
    crankTimestampCount = 0;
    SARAMA_LOGLN(F("[STARTER] Batas 3x crank/20dtk tercapai -> jeda pendinginan 5 dtk!"));
    bip(3, 60, 60, true);
    return false;
  }
  crankTimestamps[crankTimestampCount++] = now;
  return true;
}

void aksiStartMesin(bool isRemoteStart, unsigned long cutoffMs, bool disarmModeAman) {
  unsigned long now = millis();
  if (isRemoteStart) {
#if REQUIRE_HANDBRAKE_REMOTE_START
    if (!handbrakeStable) {
      SARAMA_LOGLN(F("[REMOTE_START] Ditolak: Rem tangan/Netral (HBK) belum aktif!"));
      bip(3, 60, 60, true);
      broadcastStatusAll();
      return;
    }
#endif
    if (digitalRead(PIN_SENSOR) == LOW) {
      SARAMA_LOGLN(F("[REMOTE_START] Ditolak: Pintu mobil masih terbuka!"));
      bip(3, 60, 60, true);
      broadcastStatusAll();
      return;
    }
  }
  bool prevModeAman = cfg.modeAman;
  if (disarmModeAman && prevModeAman) {
    cfg.modeAman = false;
  }
  if (!canSafelyCrankEngine(now)) {
    if (disarmModeAman && prevModeAman) {
      cfg.modeAman = true;
    }
    broadcastStatusAll();
    return;
  }
  if (disarmModeAman && prevModeAman) {
    cfg.modeAman = true;
    setModeAman(false);
  }
  bool wasKontakOn = kontakHidup;
  kontakHidup     = true;
  acHidup         = false;
  kontakOnSinceMs = 0;
  alarmRemAktif   = false;
  alarmRemBunyi = false;
  siapAlarmRem  = true;
  if (isRemoteStart) {
    unsigned long safeCutoff = constrain(cutoffMs, REMOTE_START_MIN_MS, REMOTE_START_MAX_MS);
    remoteStartActive  = true;
    remoteStartEndAtMs = now + safeCutoff;
    if (!pintuTerkunci) {
      // Standar OEM: kunci pintu otomatis saat mesin dinyalakan jarak jauh tanpa pengemudi di kabin
      pintuTerkunci          = true;
      alarmVibCycleCount     = 0;
      carAutoRelockArmed     = false;
      carAutoRelockStartedMs = 0;
      mulaiPulsaPintu(PIN_KUNCI);
    }
    SARAMA_LOG(F("[REMOTE_START] Auto-cutoff OEM aktif: "));
    SARAMA_LOG(safeCutoff / 1000UL);
    SARAMA_LOGLN(F(" dtk."));
  } else {
    remoteStartActive  = false;
    remoteStartEndAtMs = 0;
  }

  setRelayPin(PIN_KONTAK, true);
  setRelayPin(PIN_AC, false);
  setRelayPin(PIN_IG2, false); // Matikan AC/IG2 saat cranking persis OEM!
  syncHiddenImmoCutoff();
  bip(2, 120, 180);
  kedipSein(2);

  if (wasKontakOn) {
    // Kontak/ECU sudah menyala sebelumnya -> langsung crank tanpa menunggu ulang jeda ECU
    crankBaselineVolts = readBatteryVoltageV();
    lastCrankMinVolts = 0.0f;
    smartCrankRiseTicks = 0;
    smartCrankRiseSinceMs = 0;
    setRelayPin(PIN_STARTER, true);
    startState = START_CRANKING;
  } else {
    startState = START_WAIT_ECU;
  }
  startTimer = now;
  broadcastStatusAll();
}

static bool manualCrankActive = false;

void aksiLepasStarter() {
  manualCrankActive = false;
  setRelayPin(PIN_STARTER, false);
  if (startState == START_CRANKING) {
    float liveV = readBatteryVoltageV();
    bool baselineValid = (crankBaselineVolts >= 9.0f && crankBaselineVolts < 14.5f);
    bool sagConfirmed = baselineValid &&
                        (lastCrankMinVolts > 4.0f) &&
                        (lastCrankMinVolts <= (crankBaselineVolts - BATTERY_CRANK_SAG_MIN_V));
    bool smartRiseMet = sagConfirmed &&
                        (liveV >= BATTERY_SMART_RISE_MIN_V) &&
                        (liveV >= (crankBaselineVolts + BATTERY_SMART_DELTA_V));
    if (liveV >= BATTERY_ENGINE_RUNNING_V || smartRiseMet) {
      cachedBatteryVolts = liveV;
      engineDetectedByVolt = true;
    }
    crankBaselineVolts = 0.0f;
    smartCrankRiseTicks = 0;
    smartCrankRiseSinceMs = 0;
    if (engineDetectedByVolt) {
      mesinHidup = true;
      startState = START_WAIT_AC;
      startTimer = millis();
    } else {
      mesinHidup = false;
      startState = START_IDLE;
      if (kontakHidup) {
        setRelayPin(PIN_AC, true);
        setRelayPin(PIN_IG2, true);
        acHidup = true;
      }
    }
  }
  broadcastStatusAll();
}

void updateStartMesin() {
  unsigned long now = millis();

  // OEM Remote-Start Auto-Cutoff (10 menit default bila pengemudi tidak kunjung takeover, termasuk bila mesin stall)
  if (remoteStartActive && (kontakHidup || mesinHidup) && startState == START_IDLE && (long)(now - remoteStartEndAtMs) >= 0) {
    remoteStartActive  = false;
    remoteStartEndAtMs = 0;
    SARAMA_LOGLN(F("[REMOTE_START] Batas waktu pemanasan habis tanpa takeover -> matikan mesin otomatis!"));
    aksiMatikanMesin(false);
    return;
  }

  if (startState == START_IDLE) return;

  if (startState == START_WAIT_ECU && elapsedSince(now, startTimer) >= cfg.durasiEcuMs) {
    setRelayPin(PIN_AC, false);
    setRelayPin(PIN_IG2, false);
    acHidup = false;
    manualCrankActive = false;
    crankBaselineVolts = readBatteryVoltageV();
    lastCrankMinVolts = 0.0f;
    smartCrankRiseTicks = 0;
    smartCrankRiseSinceMs = 0;
    setRelayPin(PIN_STARTER, true);
    startState = START_CRANKING;
    startTimer = now;
    broadcastStatusAll();
  } else if (startState == START_CRANKING) {
    unsigned long crankElapsed = elapsedSince(now, startTimer);
    bool engineFiredEarly = false;
    float liveV = readBatteryVoltageV();
    if (liveV > 4.0f && (lastCrankMinVolts < 0.5f || liveV < lastCrankMinVolts)) {
      lastCrankMinVolts = liveV;
    }
    if (crankElapsed >= SMART_CRANK_MIN_MS) {
      bool baselineValid = (crankBaselineVolts >= 9.0f && crankBaselineVolts < 14.5f);
      bool sagConfirmed = baselineValid &&
                          (lastCrankMinVolts > 4.0f) &&
                          (lastCrankMinVolts <= (crankBaselineVolts - BATTERY_CRANK_SAG_MIN_V));
      bool smartRiseMet = sagConfirmed &&
                          (liveV >= BATTERY_SMART_RISE_MIN_V) &&
                          (liveV >= (crankBaselineVolts + BATTERY_SMART_DELTA_V));
      if (liveV >= BATTERY_ENGINE_RUNNING_V) {
        cachedBatteryVolts = liveV;
        engineDetectedByVolt = true;
        engineFiredEarly = true;
        SARAMA_LOGLN(F("[STARTER] Mesin terdeteksi hidup (>=13.4V) -> cut-off starter otomatis!"));
      } else if (smartRiseMet) {
        if (smartCrankRiseSinceMs == 0) {
          smartCrankRiseSinceMs = now;
          smartCrankRiseTicks = 1;
        } else if (smartCrankRiseTicks < 255) {
          smartCrankRiseTicks++;
        }
        if (smartCrankRiseTicks >= SMART_CRANK_CONFIRM_TICKS &&
            elapsedSince(now, smartCrankRiseSinceMs) >= SMART_CRANK_HOLD_MS) {
          cachedBatteryVolts = liveV;
          engineDetectedByVolt = true;
          engineFiredEarly = true;
          SARAMA_LOGLN(F("[STARTER] Mesin terdeteksi hidup (smart charging dV) -> cut-off starter otomatis!"));
        }
      } else {
        smartCrankRiseTicks = 0;
        smartCrankRiseSinceMs = 0;
      }
    }
    unsigned long maxCrankMs = manualCrankActive ? DURASI_STARTER_MAX : cfg.durasiCrankMs;
    if (engineFiredEarly || crankElapsed >= maxCrankMs) {
      manualCrankActive = false;
      crankBaselineVolts = 0.0f;
      smartCrankRiseTicks = 0;
      smartCrankRiseSinceMs = 0;
      setRelayPin(PIN_STARTER, false);
      if (engineFiredEarly || engineDetectedByVolt || liveV >= BATTERY_ENGINE_RUNNING_V) {
        if (liveV >= BATTERY_ENGINE_RUNNING_V) {
          cachedBatteryVolts = liveV;
          engineDetectedByVolt = true;
        }
        mesinHidup = true;
        startState = START_WAIT_AC;
        startTimer = now;
      } else {
        // Crank selesai tanpa tanda mesin hidup: jangan kunci status mesinHidup=true
        mesinHidup = false;
        remoteStartActive = false;
        remoteStartEndAtMs = 0;
        kontakOnSinceMs = now;
        startState = START_IDLE;
        if (kontakHidup) {
          setRelayPin(PIN_AC, true);
          setRelayPin(PIN_IG2, true);
          acHidup = true;
        }
        SARAMA_LOGLN(F("[STARTER] Crank selesai tanpa kenaikan voltase mesin hidup -> tetap idle (bisa starter ulang / auto-OFF 3 mnt)."));
      }
      broadcastStatusAll();
    }
  } else if (startState == START_WAIT_AC && elapsedSince(now, startTimer) >= DURASI_AC_JEDA_MS) {
    setRelayPin(PIN_AC, true);
    setRelayPin(PIN_IG2, true); // Hidupkan kembali IG2/AC setelah mesin stabil!
    acHidup = true;
    startState = START_IDLE;
    broadcastStatusAll();
  }
}

void aksiCrankSaja() {
  unsigned long now = millis();
  if (!kontakHidup || !canSafelyCrankEngine(now, true)) {
    broadcastStatusAll();
    return;
  }
  kontakHidup     = true;
  acHidup         = false;
  kontakOnSinceMs = 0;
  manualCrankActive = true;
  setRelayPin(PIN_KONTAK, true);
  setRelayPin(PIN_AC, false);
  setRelayPin(PIN_IG2, false);
  crankBaselineVolts = readBatteryVoltageV();
  lastCrankMinVolts = 0.0f;
  smartCrankRiseTicks = 0;
  smartCrankRiseSinceMs = 0;
  setRelayPin(PIN_STARTER, true);
  syncHiddenImmoCutoff();
  startState = START_CRANKING;
  startTimer = now;
  broadcastStatusAll();
}

void aksiMatikanMesin(bool autoUnlockPintu, bool skipBeep) {
  bool sebelumnyaHidup  = mesinHidup;
  manualCrankActive     = false;
  startState            = START_IDLE;
  kontakHidup           = false;
  acHidup               = false;
  mesinHidup            = false;
  kontakOnSinceMs       = 0;
  vibWarnAwayAtMs       = 0;
  engineDetectedByVolt  = false;
  crankBaselineVolts    = 0.0f;
  smartCrankRiseTicks   = 0;
  smartCrankRiseSinceMs = 0;
  remoteStartActive     = false;
  remoteStartEndAtMs    = 0;
  countPushNonRem       = 0;
  countInjakRem         = 0;
  hijackDismissedThisTrip = false;
  resetAntiBegalState(true);

  setRelayPin(PIN_KONTAK, false);
  setRelayPin(PIN_AC, false);
  setRelayPin(PIN_IG2, false);
  setRelayPin(PIN_STARTER, false);
  syncHiddenImmoCutoff();

  bool wasEmergencyPinTrip = emergencyPinTripActive;
  if (wasEmergencyPinTrip) {
    emergencyPinTripActive = false;
  }

  if (wasEmergencyPinTrip && !cfg.modeAman) {
    // Jangan palsukan pintuTerkunci=true tanpa pulsa relay & jangan picu alarm saat pengemudi masih keluar;
    // kunci & aktifkan Mode Aman otomatis setelah pintu dibuka-tutup (atau 60 dtk idle).
    emergPinRearmAfterExit = true;
    emergPinRearmDoorSeen  = false;
    emergPinRearmSinceMs   = millis();
    SARAMA_LOGLN(F("[PIN DARURAT] Mesin mati -> pintu dibuka; Mode Aman & kunci otomatis aktif setelah keluar mobil."));
  }

  if (sebelumnyaHidup && autoUnlockPintu) {
    aksiBukaPintu();
  } else {
    if (!skipBeep) {
      bip(1, 200, 0);
    }
    broadcastStatusAll();
  }
}

void aksiModeBengkel(bool aktif) {
  if (aktif) {
    bengkelModeActive    = true;
    bengkelModeStartedMs = millis();
    disarmCarBuzCutoff();
    alarmPintuAktif     = false;
    alarmPintuStartedMs = 0;
    alarmRemAktif     = false;
    alarmRemBunyi     = false;
    siapAlarmRem      = true;
    if (!hazardAktif) {
      seinSisaKedip   = 0;
      seinSedangNyala = false;
      setRelayPin(PIN_SEIN, false);
    }
    resetAntiBegalState(true);
    if (cfg.modeAman) {
      cfg.modeAman = false;
      saveConfig();
    }
    syncHiddenImmoCutoff();
    bip(2, 100, 100);
    SARAMA_LOGLN(F("[BENGKEL] Mode Bengkel/Valet Mobil AKTIF (auto-nonaktif setelah 4 jam idle)."));
  } else {
    bengkelModeActive    = false;
    bengkelModeStartedMs = 0;
    bip(1, 120, 0);
    SARAMA_LOGLN(F("[BENGKEL] Mode Bengkel/Valet Mobil NONAKTIF."));
  }
  broadcastStatusAll();
}

void aksiPemanasanMobil(unsigned long cutoffMs = REMOTE_START_CUTOFF_MS) {
  unsigned long safeCutoff = constrain(cutoffMs, REMOTE_START_MIN_MS, REMOTE_START_MAX_MS);
  if (mesinHidup || engineDetectedByVolt) {
    // Mesin sudah menyala -> perpanjang/sinkronkan timer auto-cutoff tanpa crank ulang
    remoteStartActive  = true;
    remoteStartEndAtMs = millis() + safeCutoff;
    SARAMA_LOG(F("[REMOTE_START] Timer pemanasan diperbarui: "));
    SARAMA_LOG(safeCutoff / 1000UL);
    SARAMA_LOGLN(F(" dtk."));
    broadcastStatusAll();
    return;
  }
  aksiStartMesin(true, safeCutoff);
}

bool startCarRfLearnSlot(RfLearnSlot slot) {
  if (inSetupApMode || cfg.modeAman || kontakHidup || mesinHidup || startState != START_IDLE) {
    rfLearnSlot = RF_LEARN_NONE;
    broadcastStatusAll();
    return false;
  }
  rfMesinSeqCount  = 0;
  rfMesinLastSeqMs = 0;
  rfLearnSlot = slot;
  rfLearnStartMs = millis();
  bip(1, 120, 0, true);
  broadcastStatusAll();
  return true;
}

CarCmdStatus eksekusiPerintah(String cmd) {
  cmd.trim();
  if (cmd.equalsIgnoreCase("sistem/status")) {
    broadcastStatusAll();
    return CAR_CMD_OK;
  }

  static unsigned long lastCarCmdMs = 0UL;
  static char lastCarCmd[32] = "";
  unsigned long now = millis();
  bool isSafetyCmd = cmd.equalsIgnoreCase("mesin/stop") ||
                     cmd.equalsIgnoreCase("kontak/off") ||
                     cmd.equalsIgnoreCase("starter/tekan") ||
                     cmd.equalsIgnoreCase("starter/lepas") ||
                     cmd.equalsIgnoreCase("keamanan/aman") ||
                     cmd.equalsIgnoreCase("pencarian/sirine/off") ||
                     cmd.equalsIgnoreCase("mesin/pemanasan/batal");
  if (!isSafetyCmd) {
    bool isSameCmd = (lastCarCmd[0] != '\0') && cmd.equalsIgnoreCase(lastCarCmd);
    if (isSameCmd && lastCarCmdMs != 0UL && (unsigned long)(now - lastCarCmdMs) < 150UL) {
      broadcastStatusAll(); // Debounce per-perintah identik (150ms) tanpa menahan tombol berbeda
      return CAR_CMD_OK;
    }
    if (startState != START_IDLE) {
      if (startsWithIgnoreCase(cmd, "startercal ")) {
        return CAR_CMD_STARTER_BUSY;
      }
      broadcastStatusAll(); // Transisi starter sedang aktif (senyap tanpa beep error)
      return CAR_CMD_OK;
    }
    strncpy(lastCarCmd, cmd.c_str(), sizeof(lastCarCmd) - 1);
    lastCarCmd[sizeof(lastCarCmd) - 1] = '\0';
    lastCarCmdMs = now;
  }

  if      (cmd.equalsIgnoreCase("pintu/kunci"))             { aksiKunciPintu(); }
  else if (cmd.equalsIgnoreCase("pintu/buka"))              { aksiBukaPintu(); }
  else if (cmd.equalsIgnoreCase("bagasi/buka") || startsWithIgnoreCase(cmd, "aux/")) {
    // Opsi 1 True Immobilizer: GPIO20=IMMO_CUT, GPIO21=IGN_SENSE (AUX power window dinonaktifkan)
    broadcastStatusAll();
  }
  else if (cmd.equalsIgnoreCase("mesin/start"))             { aksiStartMesin(true); }
  else if (cmd.equalsIgnoreCase("mesin/pemanasan"))         { aksiPemanasanMobil(REMOTE_START_CUTOFF_MS); }
  else if (cmd.equalsIgnoreCase("mesin/pemanasan/batal"))   { remoteStartActive = false; remoteStartEndAtMs = 0; bip(1, 90, 0); broadcastStatusAll(); }
  else if (startsWithIgnoreCase(cmd, "mesin/pemanasan/") || startsWithIgnoreCase(cmd, "mesin/pemanasan ")) {
    long sec = cmd.substring(16).toInt();
    unsigned long durMs = (sec > 0) ? ((unsigned long)constrain(sec, 10L, 1800L) * 1000UL) : REMOTE_START_CUTOFF_MS;
    aksiPemanasanMobil(durMs);
  }
  else if (cmd.equalsIgnoreCase("mesin/stop"))              { aksiMatikanMesin(false); }
  else if (cmd.equalsIgnoreCase("starter/tekan"))           { aksiCrankSaja(); }
  else if (cmd.equalsIgnoreCase("starter/lepas"))           { aksiLepasStarter(); }
  else if (cmd.equalsIgnoreCase("kontak/on"))               { aksiKontakOn(); }
  else if (cmd.equalsIgnoreCase("kontak/off"))              { aksiMatikanMesin(false); }
  else if (cmd.equalsIgnoreCase("ac/on"))                   { aksiAcOn(); }
  else if (cmd.equalsIgnoreCase("ac/off"))                  { aksiAcOff(); }
  else if (cmd.equalsIgnoreCase("lampu/sein/on"))           { hazardAktif = true; seinTimer = millis(); setRelayPin(PIN_SEIN, true); seinSedangNyala = true; broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("lampu/sein/off"))          { hazardAktif = false; seinSisaKedip = 0; setRelayPin(PIN_SEIN, false); seinSedangNyala = false; broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("lampu/hazard"))            { hazardAktif = !hazardAktif; seinTimer = millis(); setRelayPin(PIN_SEIN, hazardAktif); seinSedangNyala = hazardAktif; broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("keamanan/aman")) {
    setModeAman(true);
    if (kontakHidup || mesinHidup || acHidup || startState != START_IDLE) {
      int8_t savedClient = wsActiveReplyClient;
      wsActiveReplyClient = -1;
      aksiMatikanMesin(false, true);
      wsActiveReplyClient = savedClient;
    }
    aksiKunciPintu();
  }
  else if (cmd.equalsIgnoreCase("keamanan/normal"))         { setModeAman(false); aksiBukaPintu(); }
  else if (cmd.equalsIgnoreCase("pencarian/sirine/on"))     { disarmCarBuzCutoff(); buzSisaBip = 0; buzSedangNyala = false; sirineManualAktif = true; sirineManualStartMs = millis(); setRelayPin(PIN_BUZZER, true); buzCutoffTicker.once_ms(SIRINE_MANUAL_MAX_MS, onCarBuzCutoffTimer); kedipSein(3); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("pencarian/sirine/off"))    { disarmCarBuzCutoff(); sirineManualAktif = false; setRelayPin(PIN_BUZZER, false); buzSisaBip = 0; buzSedangNyala = false; alarmPintuAktif = false; alarmPintuStartedMs = 0; alarmRemAktif = false; alarmRemBunyi = false; if (!hazardAktif) { seinSisaKedip = 0; seinSedangNyala = false; setRelayPin(PIN_SEIN, false); } broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/bengkel/on"))        { aksiModeBengkel(true); }
  else if (cmd.equalsIgnoreCase("fitur/bengkel/off"))       { aksiModeBengkel(false); }
  else if (cmd.equalsIgnoreCase("fitur/anti_begal/on"))     { antiBegalAktif = true; saveConfig(); bip(2); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/anti_begal/off"))    { antiBegalAktif = false; resetAntiBegalState(true); saveConfig(); bip(1); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/alarm_rem/on"))      { alarmRemAktif = true; broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/alarm_rem/off"))     { alarmRemAktif = false; alarmRemBunyi = false; siapAlarmRem = true; buzSisaBip = 0; broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/senyap/on"))         { cfg.modeSilent = true; saveConfig(); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/senyap/off"))        { cfg.modeSilent = false; saveConfig(); bip(1, 120, 0, true); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/kunci_otomatis/on")) { cfg.autoLockRem = true; saveConfig(); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/kunci_otomatis/off")){ cfg.autoLockRem = false; saveConfig(); broadcastStatusAll(); }
  else if (startsWithIgnoreCase(cmd, "fitur/getar/level/")) {
    int lv = cmd.substring(18).toInt();
    if (lv >= 1 && lv <= 3) {
      vibSensitivityLevel = (uint8_t)lv;
      saveConfig();
      bip((uint8_t)lv);
      broadcastStatusAll();
    } else {
      return CAR_CMD_UNKNOWN;
    }
  }
  else if (cmd.equalsIgnoreCase("fitur/remote_rf/on"))      { cfg.remoteRFAktif = true; saveConfig(); bip(2); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/remote_rf/off"))     { cfg.remoteRFAktif = false; saveConfig(); bip(1); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/rf_tanpa_hp/on"))    { rfAllowNoPhone = true; saveConfig(); flushConfigNow(); bip(2); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/rf_tanpa_hp/off"))   { rfAllowNoPhone = false; saveConfig(); flushConfigNow(); bip(1); broadcastStatusAll(); }
  else if (startsWithIgnoreCase(cmd, "fitur/pin_darurat/set/")) {
    String digits = cmd.substring(22);
    digits.trim();
    if (digits.length() != 4) return CAR_CMD_UNKNOWN;
    uint8_t parsed[4] = {0, 0, 0, 0};
    for (uint8_t i = 0; i < 4; i++) {
      char c = digits[i];
      if (c < '1' || c > '5') return CAR_CMD_UNKNOWN;
      parsed[i] = (uint8_t)(c - '0');
    }
    memcpy(emergencyPin, parsed, 4);
    emergencyPinEnabled = true;
    emergPinFailCount = 0;
    emergPinLockedUntilMs = 0;
    saveConfig();
    flushConfigNow();
    bip(2, 90, 90, true);
    SARAMA_LOGLN(F("[PIN DARURAT] PIN Darurat Hybrid 4 digit disimpan aman."));
    broadcastStatusAll();
  }
  else if (cmd.equalsIgnoreCase("fitur/pin_darurat/off")) {
    emergencyPinEnabled = false;
    memset(emergencyPin, 0, sizeof(emergencyPin));
    emergencyPinTripActive = false;
    emergPinEntryActive = false;
    emergPinWaitEnterRelease = false;
    emergPinDigitIdx = 0;
    emergPinCurrentClicks = 0;
    saveConfig();
    flushConfigNow();
    bip(1, 120, 0, true);
    SARAMA_LOGLN(F("[PIN DARURAT] PIN Darurat Hybrid dinonaktifkan."));
    broadcastStatusAll();
  }
  else if (cmd.equalsIgnoreCase("fitur/proximity/on"))      { cfg.modeProximity = true; saveConfig(); bip(2); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/proximity/off"))     { cfg.modeProximity = false; saveConfig(); bip(1); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/proximity/dekat"))   { cfg.rssiBuka = -60; cfg.rssiKunci = -68; saveConfig(); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/proximity/jauh"))    { cfg.rssiBuka = -65; cfg.rssiKunci = -78; saveConfig(); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("remote_rf/rekam/kunci"))   { startCarRfLearnSlot(RF_LEARN_KUNCI); }
  else if (cmd.equalsIgnoreCase("remote_rf/rekam/buka"))    { startCarRfLearnSlot(RF_LEARN_BUKA); }
  else if (cmd.equalsIgnoreCase("remote_rf/rekam/mesin"))   { startCarRfLearnSlot(RF_LEARN_MESIN); }
  else if (cmd.equalsIgnoreCase("remote_rf/rekam/aman"))    { startCarRfLearnSlot(RF_LEARN_AMAN); }
  else if (startsWithIgnoreCase(cmd, "startercal ")) {
    if (startState != START_IDLE) {
      return CAR_CMD_STARTER_BUSY;
    }
    String args = cmd.substring(11);
    args.trim();
    int sep = args.indexOf(' ');
    if (sep < 0) sep = args.indexOf(',');
    if (sep > 0) {
      int crankVal = args.substring(0, sep).toInt();
      int pumpVal  = args.substring(sep + 1).toInt();
      cfg.durasiCrankMs = (uint16_t)constrain(crankVal, 400, 2500);
      cfg.durasiEcuMs   = (uint16_t)constrain(pumpVal, 0, 4000);
      saveConfig();
      flushConfigNow();
      bip(1, 90, 0);
      broadcastStatusAll();
      return CAR_CMD_OK;
    }
    return CAR_CMD_UNKNOWN;
  } else {
    return CAR_CMD_UNKNOWN;
  }
  return CAR_CMD_OK;
}
