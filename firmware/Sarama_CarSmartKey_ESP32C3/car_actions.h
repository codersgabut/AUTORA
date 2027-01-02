#pragma once
#include <Arduino.h>
#include "config.h"
#include "crypto_auth.h"
#include "state_globals.h"
#include "car_storage.h"
#define ROLL_PIN   PIN_RF_RX
#define ROLL_RC    mySwitch
#define ROLL_PREFS carPrefs
#define ROLL_READY carNvsReady
#include "rolling_remote.h"
#define PASS_PREFS carPrefs
#define PASS_READY carNvsReady
#define PASS_MASK(i) emergPinMaskByte((uint8_t)((i) + 4))
#include "access_pass.h"
#define RFB_PREFS carPrefs
#define RFB_READY carNvsReady
#define RFB_UTAMA {&cfg.rfKunci, &cfg.rfBuka, &cfg.rfModeAman, &cfg.rfMesin}
#include "remote_biasa.h"
#define PHN_PREFS carPrefs
#define PHN_READY carNvsReady
#include "phone_keys.h"
#include "theft_guard.h"

void disconnectCarPhoneSlotClients(uint8_t targetSlot, int8_t exceptWsNum, bool exceptBle);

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

// Pemutus starter mandiri: tetap berjalan walau loop utama tertahan jaringan/NVS.
void onCarStarterGuardTimer() {
  const unsigned long t = millis();
  if ((long)(t - carStarterDeadlineMs) >= 0 || (unsigned long)(t - carLoopBeatMs) > STARTER_STALL_LIMIT_MS) {
    setRelayPin(PIN_STARTER, false);
    carStarterCutByGuard = true;
  }
}

inline void engageCarStarterGuard(unsigned long maxMs) {
  carLoopBeatMs        = millis();
  carStarterDeadlineMs = carLoopBeatMs + maxMs;
  carStarterCutByGuard = false;
  carStarterGuardTicker.attach_ms(50, onCarStarterGuardTimer);
}

inline void releaseCarStarterGuard() {
  carStarterGuardTicker.detach();
  carStarterCutByGuard = false;
}

// Bunyi lain (kunci, buka, starter, alarm) selalu menghentikan Cari Mobil
void bip(int jumlah, int durasiOn = 120, int durasiOff = 180, bool force = false) {
  cariSisaSet = 0;
  if (jumlah <= 0 || durasiOn <= 0) return;
  bool hijackAlarmActive = (hijackStage >= HIJACK_SIREN);
  if ((!force && cfg.modeSilent) || alarmPintuAktif || hijackAlarmActive) return;
  disarmCarBuzCutoff();
  buzSisaBip     = jumlah;
  buzOnMs        = (durasiOn > 500) ? 500 : durasiOn;
  buzOffMs       = (durasiOff < 0) ? 0 : durasiOff;
  buzSedangNyala = true;
  buzTimer       = millis();
  setRelayPin(PIN_BUZZER, true);
  armCarBuzCutoff(buzOnMs);
}

void kedipSein(int jumlah, unsigned long durasiOn = 240, unsigned long durasiOff = 220) {
  if (hazardAktif || alarmPintuAktif || doorHazardBlinking) return;
  seinOnMs        = durasiOn;
  seinOffMs       = durasiOff;
  seinSisaKedip   = jumlah;
  seinSedangNyala = true;
  seinTimer       = millis();
  setRelayPin(PIN_SEIN, true);
}

// Satu set Cari Mobil: 3 bunyi pendek + 3 kedip sein. Tetap berbunyi di Mode Senyap.
static void bunyikanSetCari(uint8_t sisaSet) {
  bip(3, 120, 120, true);
  kedipSein(3, 180, 180);
  cariSisaSet = sisaSet;
}

inline void setCarLastAlarmReason(const char* reason) {
  if (reason == nullptr || reason[0] == '\0') return;
  strncpy(lastAlarmReason, reason, sizeof(lastAlarmReason) - 1);
  lastAlarmReason[sizeof(lastAlarmReason) - 1] = '\0';
}

void triggerAlarmPintu(unsigned long now, bool fromVibration, const char* explicitReason = nullptr) {
  disarmCarBuzCutoff();
  cariSisaSet         = 0;
  buzSisaBip          = 0;
  panicAlarmActive    = false;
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
  bool hijackAlarmActive = (hijackStage >= HIJACK_SIREN);
  if (alarmPintuAktif || hijackAlarmActive) {
    disarmCarBuzCutoff();
    const unsigned long maxAlarmMs = panicAlarmActive ? PANIC_ALARM_MS : ALARM_MAX_DURATION_MS;
    if (alarmPintuAktif && !hijackAlarmActive &&
        alarmPintuStartedMs != 0 && elapsedSince(now, alarmPintuStartedMs) >= maxAlarmMs) {
      const bool pintuMasihDibobol = !panicAlarmActive &&
                                     (digitalRead(PIN_SENSOR) == LOW) &&
                                     (pintuTerkunci || cfg.modeAman) && !kontakHidup && !mesinHidup &&
                                     startState == START_IDLE && !bengkelModeActive && !pintuTungguTutup;
      if (pintuMasihDibobol) {
        alarmPintuStartedMs = (now == 0) ? 1UL : now;
      } else {
        const bool wasPanic = panicAlarmActive;
        alarmPintuAktif     = false;
        panicAlarmActive    = false;
        alarmPintuStartedMs = 0;
        buzSedangNyala      = false;
        setRelayPin(PIN_BUZZER, false);
        if (!hazardAktif && !doorHazardBlinking) {
          seinSedangNyala = false;
          setRelayPin(PIN_SEIN, false);
        }
        if (wasPanic) {
          SARAMA_LOGLN(F("[PANIC] Batas durasi 30 dtk tercapai -> sirine & hazard berhenti otomatis."));
        } else {
          SARAMA_LOGLN(F("[ALARM] Batas durasi 35 dtk tercapai -> sirine berhenti otomatis (Mode Aman tetap siaga)."));
        }
        broadcastStatusAll();
        return;
      }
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
    if (buzSedangNyala || buzHardwareCutoffFired) {
      disarmCarBuzCutoff();
      buzSedangNyala = false;
    }
    setRelayPin(PIN_BUZZER, false);
    if (cariSisaSet == 1) cariSisaSet = 0;
    else if (cariSisaSet > 1 && elapsedSince(now, buzTimer) >= FINDER_BURST_GAP_MS) bunyikanSetCari(cariSisaSet - 1); // buzTimer = akhir bunyi terakhir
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
  bool hijackAlarmActive = (hijackStage >= HIJACK_SIREN);
  if (hazardAktif || doorHazardBlinking || alarmPintuAktif || hijackAlarmActive) {
    unsigned long interval = (alarmPintuAktif || hijackAlarmActive) ? 260UL : 450UL;
    if (elapsedSince(now, seinTimer) >= interval) {
      seinSedangNyala = !seinSedangNyala;
      setRelayPin(PIN_SEIN, seinSedangNyala);
      seinTimer = now;
    }
    return;
  }
  if (seinSisaKedip <= 0) return;
  if (seinSedangNyala && elapsedSince(now, seinTimer) >= seinOnMs) {
    setRelayPin(PIN_SEIN, false);
    seinSedangNyala = false;
    seinSisaKedip--;
    seinTimer = now;
  } else if (!seinSedangNyala && seinSisaKedip > 0 && elapsedSince(now, seinTimer) >= seinOffMs) {
    setRelayPin(PIN_SEIN, true);
    seinSedangNyala = true;
    seinTimer = now;
  }
}

// ============================================================================
// FORMAT STATUS JSON & HANDSHAKE (SINKRON DENGAN BIKORA APP MULTI-MODUL)
// ============================================================================
uint8_t getCarStarterCooldownRemainingSec(unsigned long now);

// Sisa waktu Panaskan sebelum mesin dimatikan sendiri. Start biasa tidak punya batas waktu.
static uint16_t sisaPemanasanSec() {
  if (remoteStartEndAtMs == 0) return 0;
  const long sisaMs = (long)(remoteStartEndAtMs - millis());
  return sisaMs <= 0 ? 0 : (uint16_t)((sisaMs + 999L) / 1000L);
}

String buildStatusJson(const char* ackId) {
  String json;
  json.reserve(1480);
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
  json += "\"buka_rem_tangan\":" + String(bukaRemTanganAktif ? "true" : "false") + ",";
  json += "\"acc_tahan\":"       + String(accTahanAktif ? "true" : "false") + ",";
  json += "\"hazard_pintu\":"    + String(hazardPintuAktif ? "true" : "false") + ",";
  if (isiLemahAktif) json += "\"isi_lemah\":true,";
  json += "\"rf_aktif\":"        + String(cfg.remoteRFAktif ? "true" : "false") + ",";
  json += "\"rfAllowNoPhone\":"  + String(rfAllowNoPhone ? "true" : "false") + ",";
  json += "\"emergPinSet\":"     + String(emergencyPinEnabled ? "true" : "false") + ",";
  json += "\"rfNoPhoneMin\":"    + String((unsigned int)accessPass.rfMin) + ",";
  json += "\"rfSetara\":true,"; // Untuk aplikasi lama
  json += "\"rfBiasaBebas\":"    + String(rfBiasaTanpaHp ? "true" : "false") + ",";
  json += "\"rollMask\":"        + String((unsigned int)rollMask()) + ",";
  json += "\"rollCount\":"       + String((unsigned int)rollCount()) + ",";
  json += "\"rollLearn\":"       + String((unsigned int)rollLearnStep) + ",";
  json += "\"rollBattLow\":"     + String(rollBattLow ? "true" : "false") + ",";
  json += "\"rfMask\":"          + String((unsigned int)rfSlotMask()) + ",";
  json += "\"rfLearn\":"         + String((unsigned int)rfLearnSlot) + ",";
  json += "\"rfSaveSeq\":"       + String((unsigned int)rfSaveSeq) + ",";
  json += "\"phoneLock\":"       + String(phoneLockActive() ? "true" : "false") + ",";
  json += "\"phoneMask\":"       + String((unsigned int)phoneMask()) + ",";
  json += "\"phonePairMode\":"   + String((unsigned int)phoneActivePairMode(millis())) + ",";
  json += "\"phonePairRemSec\":" + String((unsigned int)phonePairRemainingSec(millis())) + ",";
  json += "\"alarm_pintu\":"     + String(alarmPintuAktif ? "true" : "false") + ",";
  json += "\"alarm_rem\":"       + String(alarmRemAktif ? "true" : "false") + ",";
  json += "\"alarm_rem_bunyi\":" + String(alarmRemBunyi ? "true" : "false") + ",";
  json += "\"bengkel\":"         + String(bengkelModeActive ? "true" : "false") + ",";
  json += "\"anti_begal\":"      + String(antiBegalAktif ? "true" : "false") + ",";
  json += "\"hijack_stage\":"    + String((int)hijackStage) + ",";
  json += "\"remote_start\":"    + String(remoteStartEndAtMs != 0 ? "true" : "false") + ","; // Panaskan sedang berjalan
  json += "\"warmupRemSec\":"    + String((unsigned int)sisaPemanasanSec()) + ",";
  json += "\"handbrake\":"       + String(handbrakeStable ? "true" : "false") + ",";
  json += "\"remote_start_izin\":" + String(remoteStartAllowed ? "true" : "false") + ",";
  json += "\"immo_cut\":"        + String(immoCutActive ? "true" : "false") + ",";
  json += "\"ign_sense\":"       + String(ignSenseStable ? "true" : "false") + ",";
  json += "\"kunci_asli\":"      + String(originalKeyActive ? "true" : "false") + ",";
  json += "\"ign_tamper\":"      + String(ignTamperActive ? "true" : "false") + ",";
  json += "\"vibrationSensor\":" + String(vibSensorOn ? "true" : "false") + ",";
  json += "\"vibLevel\":"        + String((unsigned int)vibSensitivityLevel) + ",";
  json += "\"starterCrankMs\":"  + String((unsigned int)cfg.durasiCrankMs) + ",";
  json += "\"learnedCrankMs\":"  + String((unsigned int)((learnedCrankCount >= 3) ? learnedCrankMs : 0U)) + ",";
  json += "\"fuelPumpDelayMs\":" + String((unsigned int)cfg.durasiEcuMs) + ",";
  json += "\"starterCooldownSec\":" + String((unsigned int)getCarStarterCooldownRemainingSec(millis())) + ",";
  json += "\"battV\":"           + String(cachedBatteryVolts, 2) + ",";
  json += "\"batOffsetMv\":"     + String((int)batOffsetMv) + ","; // Selalu dikirim: tanda bagi aplikasi bahwa modul mengenal kalibrasi aki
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
  json += "\"autoEvent\":\""     + String(lastAutoEvent) + "\",";
  json += "\"autoEventSeq\":"    + String((unsigned long)autoEventSeq) + ",";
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
  json += F(",\"capabilities\":{\"ignition\":true,\"starter\":true,\"alarm\":true,\"autoStart\":true,\"sleep\":false,\"silence\":true,\"remoteFisik\":true,\"vibrationSensor\":true,\"findMotor\":true,\"valet\":true,\"remoteStartCutoff\":true,\"antiBegal\":true,\"immoCut\":true,\"ignSense\":true,\"ota\":true,\"ble\":true,\"batteryAdc\":true,\"signedUtil\":true},\"features\":[]}");
  return json;
}

// Penjaga tombol di HP: sidik kondisi yang tampil di aplikasi. Bila berubah tanpa ada kiriman status (mis. alarm berhenti sendiri),
// status dikirim saat itu juga, siapa pun atau apa pun yang mengubahnya.
static uint32_t lastSentStateMark = 0;
static uint32_t stateMark() {
  const uint8_t v[] = {
    kontakHidup, acHidup, (uint8_t)(mesinHidup || engineDetectedByVolt), pintuTerkunci, hazardAktif, cfg.modeAman, cfg.modeSilent, cfg.modeProximity,
    cfg.autoLockRem, cfg.remoteRFAktif, rfAllowNoPhone, emergencyPinEnabled, alarmPintuAktif, alarmRemAktif, alarmRemBunyi, bengkelModeActive,
    antiBegalAktif, (uint8_t)hijackStage, remoteStartEndAtMs != 0, handbrakeStable, remoteStartAllowed, immoCutActive, ignSenseStable, originalKeyActive,
    ignTamperActive, vibSensitivityLevel, vibSensorOn, (uint8_t)accessPass.rfMin, (uint8_t)(accessPass.rfMin >> 8),
    rollMask(), rollLearnStep, rollBattLow, rfSlotMask(), (uint8_t)rfLearnSlot, rfSaveSeq, rfBiasaTanpaHp,
    bukaRemTanganAktif, accTahanAktif, hazardPintuAktif, isiLemahAktif
  };
  uint32_t h = 2166136261UL;
  for (uint8_t i = 0; i < sizeof(v); i++) h = (h ^ v[i]) * 16777619UL;
  return h;
}

void broadcastStatusAll() {
  bumpStateSeq();
  lastSentStateMark = stateMark();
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
  bool wasAlarmStage = (hijackStage >= HIJACK_SIREN);
  hijackStage                 = HIJACK_IDLE;
  hijackDoorOpenedDuringDrive = false;
  hijackStartedMs             = 0;
  hijackLastWarnBeepMs        = 0;
  hijackOverrideClicks        = 0;
  hijackOverrideFirstMs       = 0;
  hijackStopHoldStartMs       = 0;
  hijackDoorClosedMs          = 0;
  setHijackPersisted(false);
  syncHiddenImmoCutoff();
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
    startGrantUntilMs    = 0;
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

static void pulsaBukaPintu() {
  mulaiPulsaPintu(PIN_BUKA);
  bip(2, 120, 180);
  kedipSein(2);
}

void updatePulsaPintu() {
  if (bukaTertundaPadaMs != 0 && (long)(millis() - bukaTertundaPadaMs) >= 0) {
    bukaTertundaPadaMs = 0;
    if (!pintuTerkunci) pulsaBukaPintu(); // Dikunci lagi selama jeda: batal
  }
  if (pinPulsaAktif != 255 && elapsedSince(millis(), pulsaTimer) >= PULSA_PINTU_MS) {
    setRelayPin(pinPulsaAktif, false);
    pinPulsaAktif = 255;
  }
}

// oleh_menjauh=true menandai kunci otomatis proximity; kunci otomatis maupun manual boleh dibuka otomatis saat HP pergi cukup lama lalu mendekat kembali
void aksiKunciPintu(bool olehMenjauh) {
  bool doorOpen          = (digitalRead(PIN_SENSOR) == LOW);
  autoLockedByAway       = olehMenjauh;
  pintuTerkunci          = true;
  pintuTungguTutup       = doorOpen;
  pintuTutupDebounceMs   = 0;
  kunciDariDalam         = kontakHidup && !remoteStartActive && remSejakPintu;
  bukaSaatMatiPerlu      = kunciDariDalam; // Dikunci dari luar (pengemudi sudah turun) tidak dibuka otomatis
  tundaKunciOtomatis     = false;
  bukaTertundaPadaMs     = 0;
  alarmVibCycleCount     = 0;
  vibWarnAwayAtMs        = 0;
  vibLastFullAlarmMs     = 0;
  carAutoRelockArmed     = false;
  carAutoRelockStartedMs = 0;
  terbukaOlehJarak       = false;
  tungguPergiLama        = false;
  hpPergi                = false;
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

void aksiBukaPintu(unsigned long jedaPulsaMs) {
  amanSebelumStartLuar = false;
  pintuTerkunci      = false;
  pintuTungguTutup   = false;
  pintuTutupDebounceMs = 0;
  kunciDariDalam     = false;
  bukaSaatMatiPerlu  = false;
  autoLockedByAway   = false;
  terbukaOlehJarak   = false;
  tungguPergiLama    = false;
  hpPergi            = false;
  alarmPintuAktif    = false;
  panicAlarmActive   = false;
  alarmPintuStartedMs = 0;
  alarmVibCycleCount = 0;
  vibWarnAwayAtMs    = 0;
  vibLastFullAlarmMs = 0;
  alarmRemBunyi      = false;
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
  if (!hazardAktif && !doorHazardBlinking) setRelayPin(PIN_SEIN, false);
  // Status langsung "terbuka" supaya pintu yang dibuka selama jeda tidak dianggap dibobol
  if (jedaPulsaMs == 0) {
    bukaTertundaPadaMs = 0;
    pulsaBukaPintu();
  } else {
    bukaTertundaPadaMs = millis() + jedaPulsaMs;
    if (bukaTertundaPadaMs == 0) bukaTertundaPadaMs = 1;
  }
  broadcastStatusAll();
}

// Kunci / Buka / Cari: satu arti untuk aplikasi dan tombol 1 / 2 / 3 remote
void aksiKunciMobil() {
  if (panicAlarmActive) {
    panicAlarmActive    = false;
    alarmPintuAktif     = false;
    alarmPintuStartedMs = 0;
    disarmCarBuzCutoff();
    buzSisaBip          = 0;
    buzSedangNyala      = false;
    setRelayPin(PIN_BUZZER, false);
    if (!hazardAktif && !doorHazardBlinking) {
      seinSisaKedip   = 0;
      seinSedangNyala = false;
      setRelayPin(PIN_SEIN, false);
    }
  }
  if (!kontakHidup && !mesinHidup && startState == START_IDLE) {
    setModeAman(true);
    if (acHidup) {
      acHidup         = false;
      acOnlyStartedMs = 0;
      countPushNonRem = 0;
      setRelayPin(PIN_AC, false);
      setRelayPin(PIN_IG2, false);
    }
  } else {
    SARAMA_LOGLN(F("[LOCK] Kontak/mesin hidup -> hanya pintu yang dikunci, Mode Aman ditahan demi keselamatan."));
  }
  aksiKunciPintu();
}

void aksiBukaMobil() {
  const bool pintuTadiTerkunci = pintuTerkunci;
  setModeAman(false);
  aksiBukaPintu();
  if (kontakHidup) tundaKunciOtomatis = true;              // Sengaja dibuka saat jalan: hormati, seperti kunci otomatis pabrikan
  if (!pintuTadiTerkunci) carAutoRelockArmed = false;      // Pintunya memang tidak terkunci: bisa jadi pengemudinya sudah di dalam
  if (kontakHidup) driveAuthorized = true;                 // Mesin sudah menyala dan dibuka dengan sah: boleh langsung dikemudikan
  else if (!carOwnerNear()) grantCarStart(START_GRANT_MS); // Pemilik di dekat mobil tidak butuh izin sementara
}

void aksiCariMobil() {
  // Sedang berbunyi: tekan kedua diabaikan sampai selesai, sama seperti motor
  if (cariSisaSet == 0 && !alarmPintuAktif && hijackStage < HIJACK_SIREN) {
    alarmRemBunyi = false;
    if (carAutoRelockArmed) carAutoRelockStartedMs = millis();
    bunyikanSetCari(FINDER_TOTAL_BURSTS);
  }
  broadcastStatusAll();
}

void aksiPanicMobil() {
  unsigned long now = millis();
  disarmCarBuzCutoff();
  cariSisaSet         = 0;
  buzSisaBip          = 0;
  alarmRemBunyi       = false;
  panicAlarmActive    = true;
  alarmPintuAktif     = true;
  alarmPintuStartedMs = now;
  buzSedangNyala      = true;
  buzTimer            = now;
  seinSedangNyala     = true;
  seinTimer           = now;
  setCarLastAlarmReason("panic");
  setRelayPin(PIN_BUZZER, true);
  setRelayPin(PIN_SEIN, true);
  // Sengaja tidak memanggil setModeAman(true) agar mesin yang mungkin hidup tidak pernah diputus mendadak.
  SARAMA_LOGLN(F("[PANIC] Mode Panic Mobil AKTIF (30 dtk sirine + hazard penuh). Tekan Kunci/Buka untuk berhenti."));
  broadcastStatusAll();
}

void aksiHentikanAlarm() {
  disarmCarBuzCutoff();
  setRelayPin(PIN_BUZZER, false);
  cariSisaSet         = 0;
  buzSisaBip          = 0;
  buzSedangNyala      = false;
  alarmPintuAktif     = false;
  panicAlarmActive    = false;
  alarmPintuStartedMs = 0;
  alarmRemBunyi       = false;
  if (!hazardAktif && !doorHazardBlinking) {
    seinSisaKedip   = 0;
    seinSedangNyala = false;
    setRelayPin(PIN_SEIN, false);
  }
  broadcastStatusAll();
}

// ============================================================================
// KUNCI KONTAK ASLI (terpasang paralel dengan relay modul)
// ============================================================================
// Kunci asli dibaca lewat IGN_SENSE. Yang menentukan mesin boleh hidup tetap IMMO_CUT (pompa bensin/ECU).
static const unsigned long ORIGINAL_KEY_GRACE_MS = 10000UL; // Beri waktu HP pemilik tersambung sebelum dianggap maling
static const unsigned long ORIGINAL_KEY_OFF_MS   = 500UL;   // Kedipan IG1 sesaat (starter/kabel) tidak memutus mesin
static unsigned long originalKeyPendingMs = 0;

// Dipanggil sebelum modul menyalakan kontak: IG1 sudah bertegangan padahal K1 lepas = kunci asli yang menyuplai
static void adoptOriginalKeyIfOn() {
  if (!originalKeyActive && !kontakHidup && ignSenseStable && (relayShiftState & (1U << PIN_KONTAK)) == 0) originalKeyActive = true;
}

static void acceptOriginalKey(unsigned long now) {
  originalKeyPendingMs   = 0;
  originalKeyActive      = true;
  driveAuthorized        = true;
  kontakHidup            = true;
  acHidup                = true;
  engineCrankedThisCycle = true; // Starter diputar langsung oleh kunci, jadi mesin harus dianggap mungkin hidup
  lastCrankEndMs         = now;
  kontakOnSinceMs        = now;
  countPushNonRem        = 2;
  setStateSource("key");
  syncHiddenImmoCutoff();
  bip(1, 120, 0);
  SARAMA_LOGLN(F("[KUNCI ASLI] Kunci diterima -> pompa bensin/ECU tersambung."));
  broadcastStatusAll();
}

static void akhiriAccTahan() {
  accTahanSampaiMs = 0;
  acHidup          = false;
  acOnlyStartedMs  = 0;
  countPushNonRem  = 0;
  setRelayPin(PIN_AC, false);
  broadcastStatusAll();
}

void aksiAcOn() {
  if (cfg.modeAman) {
    broadcastStatusAll();
    return;
  }
  accTahanSampaiMs = 0; // Dinyalakan sengaja: berlaku batas ACC biasa
  acHidup         = true;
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
  accTahanSampaiMs = 0;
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
  adoptOriginalKeyIfOn();
  kontakHidup     = true;
  acHidup         = true;
  kontakOnSinceMs = millis();
  countPushNonRem = 2;
  alarmRemBunyi   = false;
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

unsigned long effectiveCarAutoCrankMs(bool isRetry) {
  unsigned long cfgCrank = constrain((unsigned long)cfg.durasiCrankMs, 400UL, 2500UL);
  if (isRetry || learnedCrankCount < 3 || learnedCrankMs < SMART_CRANK_MIN_MS) {
    return cfgCrank;
  }
  unsigned long adaptive = (unsigned long)learnedCrankMs + 350UL;
  return constrain(adaptive, 700UL, cfgCrank);
}

void recordCarLearnedCrankMs(uint16_t elapsedMs) {
  uint16_t maxCfg = (uint16_t)constrain((unsigned long)cfg.durasiCrankMs, 400UL, 2500UL);
  if (elapsedMs < SMART_CRANK_MIN_MS || elapsedMs > maxCfg) return;
  static uint16_t lastSavedMs = 0;
  if (learnedCrankCount == 0) {
    learnedCrankMs = elapsedMs;
    learnedCrankCount = 1;
  } else {
    learnedCrankMs = (uint16_t)(((unsigned long)learnedCrankMs * 3UL + (unsigned long)elapsedMs + 2UL) / 4UL);
    if (learnedCrankCount < 255) learnedCrankCount++;
  }
  if (learnedCrankCount <= 5 || abs((int)learnedCrankMs - (int)lastSavedMs) >= 40) {
    lastSavedMs = learnedCrankMs;
    persistCarLearnedCrank();
  }
}

// Satu-satunya jalan menandai mesin hidup: kedua flag wajib selalu naik bersama saat kontak ON
// agar alarm, anti-begal, tombol Start/Stop & timer remote start melihat status yang sama.
void tandaiMesinHidup() {
  engineDetectedByVolt = true;
  if (kontakHidup) mesinHidup = true;
}

// Mesin mungkin hidup: terdeteksi hidup, atau starter pernah berputar di siklus kontak ini.
inline bool mesinMungkinHidup() {
  return kontakHidup && (mesinHidup || engineDetectedByVolt || engineCrankedThisCycle);
}

// Mobil terbukti diam (rem tangan/Netral), belum ada yang mengemudikan, atau mesinnya memang belum hidup.
// Berlaku untuk tombol 4 remote dan aplikasi. Tombol start di mobil tetap bisa mematikan darurat (tahan 2 dtk).
static inline bool bolehMatikanDariLuar() {
  return !mesinMungkinHidup() || handbrakeStable || remoteStartActive || bengkelModeActive;
}

static void catatCrankDimulai() {
  engineCrankedThisCycle = true;
  float restV = readBatteryVoltageV();
  if (restV > 9.0f && restV < BATTERY_ENGINE_RUNNING_V && preCrankRestVolts < 9.0f) {
    preCrankRestVolts = restV;
  }
}

bool canSafelyCrankEngine(unsigned long now, bool allowManualReCrank = false) {
  carStartRejectReason = nullptr;
  if (cfg.modeAman) {
    carStartRejectReason = "Mode Aman masih aktif. Buka Mode Normal terlebih dahulu.";
    return false;
  }
  if (startState != START_IDLE) {
    carStartRejectReason = "Tunggu proses starter selesai terlebih dahulu.";
    return false;
  }
  if (engineDetectedByVolt) {
    carStartRejectReason = "Mesin sudah hidup.";
    return false;
  }
  if (!allowManualReCrank && mesinHidup) {
    carStartRejectReason = "Mesin sudah hidup.";
    return false;
  }
  if (readBatteryVoltageV() >= BATTERY_ENGINE_RUNNING_V) {
    carStartRejectReason = "Tegangan aki sedang tinggi (mesin sudah hidup atau aki sedang dicas).";
    tandaiMesinHidup();
    SARAMA_LOGLN(F("[STARTER] Ditolak: Mesin terdeteksi sudah hidup (>=13.4V)!"));
    return false;
  }
  if (starterCooldownUntilMs != 0 && (long)(now - starterCooldownUntilMs) < 0) {
    carStartRejectReason = "Dinamo starter sedang pendinginan. Tunggu 5 detik.";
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
    carStartRejectReason = "Dinamo starter sedang pendinginan. Tunggu 5 detik.";
    SARAMA_LOGLN(F("[STARTER] Batas 3x crank/20dtk tercapai -> jeda pendinginan 5 dtk!"));
    bip(3, 60, 60, true);
    return false;
  }
  crankTimestamps[crankTimestampCount++] = now;
  return true;
}

// Starter tanpa pengemudi di kursi (aplikasi / RF) hanya boleh berputar bila mobil pasti diam: rem tangan aktif (kabel HBK,
// pada mobil manual diseri dengan switch Netral). true = ditolak, alasannya sudah diisi.
static bool tolakStartJarakJauh() {
  if (!remoteStartAllowed) {
    carStartRejectReason = "Start jarak jauh dimatikan di Setelan. Gunakan tombol start di mobil.";
#if REQUIRE_HANDBRAKE_REMOTE_START
  } else if (!handbrakeStable) {
    carStartRejectReason = "Tarik rem tangan / posisikan Netral terlebih dahulu.";
#endif
  } else {
    return false;
  }
  SARAMA_LOG(F("[REMOTE_START] Ditolak: "));
  SARAMA_LOGLN(carStartRejectReason);
  bip(3, 60, 60, true);
  broadcastStatusAll();
  return true;
}

static void setBatasPanaskan(unsigned long now, unsigned long batasMs) {
  const unsigned long batas = constrain(batasMs, REMOTE_START_MIN_MS, REMOTE_START_MAX_MS);
  remoteStartEndAtMs = now + batas;
  if (remoteStartEndAtMs == 0) remoteStartEndAtMs = 1; // 0 berarti tanpa batas waktu
  SARAMA_LOG(F("[PANASKAN] Mesin mati sendiri setelah "));
  SARAMA_LOG(batas / 1000UL);
  SARAMA_LOGLN(F(" dtk."));
}

// Satu jalan untuk menghidupkan mesin:
// - tombol start di mobil: dariLuar = false.
// - tombol 4 remote dan tombol Mesin aplikasi: dariLuar = true, batasMs = 0. Mesin mati otomatis setelah 15 menit bila tidak ada yang mengemudi (standar OEM).
// - Panaskan: dariLuar = true dengan batasMs. Mesin mati sendiri bila tidak ada yang mengemudikan.
void aksiStartMesin(bool dariLuar, unsigned long batasMs, bool disarmModeAman) {
  unsigned long now = millis();
  carStartRejectReason = nullptr;
  if (dariLuar) {
    if (tolakStartJarakJauh()) return;
    // Mobil yang sedang dibuka pemiliknya boleh dihidupkan selagi pintunya terbuka, sama seperti dengan tombol start di mobil
    if ((batasMs != 0 || pintuTerkunci || cfg.modeAman) && digitalRead(PIN_SENSOR) == LOW) {
      carStartRejectReason = "Pintu mobil masih terbuka. Tutup pintu terlebih dahulu.";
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
  adoptOriginalKeyIfOn();
  bool wasKontakOn = kontakHidup;
  kontakHidup     = true;
  acHidup         = false;
  kontakOnSinceMs = 0;
  alarmRemBunyi = false;
  remoteStartActive    = dariLuar;
  amanSebelumStartLuar = dariLuar && prevModeAman;
  batasStartLuarDiingatkan = false;
  batasStartLuarAtMs   = (dariLuar && batasMs == 0) ? (now + START_LUAR_BATAS_MS) | 1UL : 0;
  if (dariLuar && batasMs != 0) {
    setBatasPanaskan(now, batasMs);
    if (!pintuTerkunci) {
      // Standar OEM: kunci pintu otomatis saat mesin dipanaskan tanpa pengemudi di kabin
      pintuTerkunci          = true;
      alarmVibCycleCount     = 0;
      carAutoRelockArmed     = false;
      carAutoRelockStartedMs = 0;
      mulaiPulsaPintu(PIN_KUNCI);
    }
  } else {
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
    carAutoRetryCount = 0;
    catatCrankDimulai();
    crankBaselineVolts = readBatteryVoltageV();
    lastCrankMinVolts = 0.0f;
    smartCrankRiseTicks = 0;
    smartCrankRiseSinceMs = 0;
    setRelayPin(PIN_STARTER, true);
    engageCarStarterGuard(cfg.durasiCrankMs + 400UL);
    startState = START_CRANKING;
  } else {
    carAutoRetryCount = 0;
    startState = START_WAIT_ECU;
  }
  startTimer = now;
  broadcastStatusAll();
}

static bool manualCrankActive = false;

void aksiLepasStarter() {
  manualCrankActive = false;
  carAutoRetryCount = 0;
  setRelayPin(PIN_STARTER, false);
  releaseCarStarterGuard();
  if (startState == START_CRANKING) {
    lastCrankEndMs = millis();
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
      tandaiMesinHidup();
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

  // Panaskan selesai dan tidak ada yang mengemudikan (termasuk bila mesin sudah mati sendiri)
  if (remoteStartEndAtMs != 0 && (kontakHidup || mesinHidup) && startState == START_IDLE && (long)(now - remoteStartEndAtMs) >= 0) {
    SARAMA_LOGLN(F("[PANASKAN] Waktu habis -> mesin dimatikan."));
    aksiMatikanMesin(false);
    return;
  }

  // Tombol 4 / aplikasi: mesin tidak dibiarkan menyala tanpa batas. Hanya berlaku selama belum ada pengemudi dan rem tangan aktif.
  if (batasStartLuarAtMs != 0 && remoteStartActive && remoteStartEndAtMs == 0 && handbrakeStable &&
      (kontakHidup || mesinHidup) && startState == START_IDLE) {
    const long sisa = (long)(batasStartLuarAtMs - now);
    if (sisa <= 0) {
      SARAMA_LOGLN(F("[START_LUAR] Batas 15 menit -> mesin dimatikan."));
      batasStartLuarAtMs = 0;
      aksiMatikanMesin(false);
      return;
    }
    if (!batasStartLuarDiingatkan && sisa <= (long)START_LUAR_PERINGATAN_MS) {
      batasStartLuarDiingatkan = true;
      bip(3, 200, 200);
    }
  }

  if (startState == START_IDLE) return;

  if (carStarterCutByGuard && startState == START_CRANKING) {
    manualCrankActive = false;
    crankBaselineVolts = 0.0f;
    carRetryBaselineVolts = 0.0f;
    carRetryMinVolts = 0.0f;
    smartCrankRiseTicks = 0;
    smartCrankRiseSinceMs = 0;
    setRelayPin(PIN_STARTER, false);
    releaseCarStarterGuard();
    startState = START_IDLE;
    if (kontakHidup && !cfg.modeAman) {
      setRelayPin(PIN_AC, true);
      setRelayPin(PIN_IG2, true);
      acHidup = true;
    }
    SARAMA_LOGLN(F("[STARTER] Guard timer mandiri memutus dinamo starter!"));
    broadcastStatusAll();
    return;
  }

#if REQUIRE_HANDBRAKE_REMOTE_START
  if ((startState == START_WAIT_ECU || startState == START_RETRY_WAIT) && remoteStartActive && !handbrakeStable) {
    SARAMA_LOGLN(F("[REMOTE_START] Rem tangan dilepas sebelum starter berputar -> dibatalkan."));
    aksiMatikanMesin(false);
    return;
  }
#endif

  if (startState == START_WAIT_ECU && elapsedSince(now, startTimer) >= cfg.durasiEcuMs) {
    setRelayPin(PIN_AC, false);
    setRelayPin(PIN_IG2, false);
    acHidup = false;
    manualCrankActive = false;
    catatCrankDimulai();
    crankBaselineVolts = readBatteryVoltageV();
    lastCrankMinVolts = 0.0f;
    smartCrankRiseTicks = 0;
    smartCrankRiseSinceMs = 0;
    setRelayPin(PIN_STARTER, true);
    engageCarStarterGuard(cfg.durasiCrankMs + 400UL);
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
        tandaiMesinHidup();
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
          tandaiMesinHidup();
          engineFiredEarly = true;
          SARAMA_LOGLN(F("[STARTER] Mesin terdeteksi hidup (smart charging dV) -> cut-off starter otomatis!"));
        }
      } else {
        smartCrankRiseTicks = 0;
        smartCrankRiseSinceMs = 0;
      }
    }
    unsigned long maxCrankMs = manualCrankActive ? DURASI_STARTER_MAX : effectiveCarAutoCrankMs(carAutoRetryCount > 0);
    if (engineFiredEarly || crankElapsed >= maxCrankMs) {
      const bool wasManualCrank = manualCrankActive;
      if (!wasManualCrank && engineFiredEarly) {
        recordCarLearnedCrankMs((uint16_t)crankElapsed);
      }
      const float savedBaselineV = crankBaselineVolts;
      const float savedMinV      = lastCrankMinVolts;
      lastCrankEndMs = now;
      manualCrankActive = false;
      crankBaselineVolts = 0.0f;
      smartCrankRiseTicks = 0;
      smartCrankRiseSinceMs = 0;
      setRelayPin(PIN_STARTER, false);
      releaseCarStarterGuard();
      const bool baselineValid = (savedBaselineV >= 9.0f && savedBaselineV <= 14.5f);
      const bool sagConfirmed  = baselineValid &&
                                 (savedMinV >= 5.0f) &&
                                 (savedMinV <= (savedBaselineV - BATTERY_CRANK_SAG_MIN_V));
      if (engineFiredEarly || engineDetectedByVolt || liveV >= BATTERY_ENGINE_RUNNING_V) {
        if (liveV >= BATTERY_ENGINE_RUNNING_V) {
          cachedBatteryVolts = liveV;
          tandaiMesinHidup();
        }
        carAutoRetryCount = 0;
        carRetryBaselineVolts = 0.0f;
        carRetryMinVolts = 0.0f;
        mesinHidup = true;
        startState = START_WAIT_AC;
        startTimer = now;
      } else if (!wasManualCrank && carAutoRetryCount == 0 && kontakHidup && !cfg.modeAman &&
                 (!remoteStartActive || handbrakeStable) &&
                 sagConfirmed &&
                 liveV >= 9.0f && liveV <= 14.5f &&
                 liveV < BATTERY_ENGINE_RUNNING_V &&
                 liveV < (savedBaselineV + BATTERY_ENGINE_DELTA_V)) {
        // Standar OEM: jika cold-crank pertama belum terdeteksi menyala, jeda 2,5 dtk lalu ulangi 1x otomatis
        carRetryBaselineVolts = savedBaselineV;
        carRetryMinVolts = savedMinV;
        startState = START_RETRY_WAIT;
        startTimer = now;
        SARAMA_LOGLN(F("[STARTER] Percobaan 1 belum menyala -> tunggu 2,5 dtk sebelum starter ulang otomatis."));
      } else {
        // Crank selesai tanpa bukti voltase. Alternator sering baru mengisi beberapa detik kemudian, jadi mesin
        // MUNGKIN hidup: timer remote start wajib tetap berjalan supaya auto-cutoff tidak pernah hilang.
        carRetryBaselineVolts = 0.0f;
        carRetryMinVolts = 0.0f;
        mesinHidup = false;
        kontakOnSinceMs = now;
        startState = START_IDLE;
        if (kontakHidup) {
          setRelayPin(PIN_AC, true);
          setRelayPin(PIN_IG2, true);
          acHidup = true;
        }
        SARAMA_LOGLN(F("[STARTER] Crank selesai, voltase belum membuktikan mesin hidup -> pantau pengisian aki."));
      }
      broadcastStatusAll();
    }
  } else if (startState == START_RETRY_WAIT) {
    float liveV = readBatteryVoltageV();
    if (!kontakHidup || cfg.modeAman || (remoteStartActive && !handbrakeStable) ||
        liveV < 5.0f || carRetryBaselineVolts < 9.0f || carRetryBaselineVolts > 14.5f) {
      carRetryBaselineVolts = 0.0f;
      carRetryMinVolts = 0.0f;
      startState = START_IDLE;
      if (kontakHidup && !cfg.modeAman) {
        setRelayPin(PIN_AC, true);
        setRelayPin(PIN_IG2, true);
        acHidup = true;
      }
      broadcastStatusAll();
      return;
    }
    const bool lateStartDetected = engineDetectedByVolt ||
                                   liveV >= BATTERY_ENGINE_RUNNING_V ||
                                   (carRetryBaselineVolts >= 9.0f &&
                                    liveV >= (carRetryBaselineVolts + BATTERY_ENGINE_DELTA_V)) ||
                                   (preCrankRestVolts > 9.0f &&
                                    liveV >= BATTERY_SMART_RISE_MIN_V &&
                                    liveV >= (preCrankRestVolts + BATTERY_SMART_DELTA_V));
    if (lateStartDetected) {
      cachedBatteryVolts = liveV;
      tandaiMesinHidup();
      carAutoRetryCount = 0;
      carRetryBaselineVolts = 0.0f;
      carRetryMinVolts = 0.0f;
      mesinHidup = true;
      startState = START_WAIT_AC;
      startTimer = now;
      SARAMA_LOGLN(F("[STARTER] Mesin menyala saat jeda retry -> batalkan starter ulang otomatis!"));
      broadcastStatusAll();
    } else if (elapsedSince(now, startTimer) >= 2500UL) {
      if (liveV < 9.0f || liveV > 14.5f) {
        carRetryBaselineVolts = 0.0f;
        carRetryMinVolts = 0.0f;
        startState = START_IDLE;
        if (kontakHidup && !cfg.modeAman) {
          setRelayPin(PIN_AC, true);
          setRelayPin(PIN_IG2, true);
          acHidup = true;
        }
        broadcastStatusAll();
      } else {
        carRetryBaselineVolts = 0.0f;
        carRetryMinVolts = 0.0f;
        carAutoRetryCount = 1;
        catatCrankDimulai();
        crankBaselineVolts = liveV;
        lastCrankMinVolts = 0.0f;
        smartCrankRiseTicks = 0;
        smartCrankRiseSinceMs = 0;
        setRelayPin(PIN_STARTER, true);
        engageCarStarterGuard(cfg.durasiCrankMs + 400UL);
        startState = START_CRANKING;
        startTimer = now;
        SARAMA_LOGLN(F("[STARTER] Cold-crank auto-retry (2/2)..."));
        broadcastStatusAll();
      }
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
  if (tolakStartJarakJauh()) return;
  if (!kontakHidup) carStartRejectReason = "Nyalakan kontak terlebih dahulu.";
  if (!kontakHidup || !canSafelyCrankEngine(now, true)) {
    broadcastStatusAll();
    return;
  }
  kontakHidup     = true;
  acHidup         = false;
  kontakOnSinceMs = 0;
  manualCrankActive = true;
  carAutoRetryCount = 0;
  carRetryBaselineVolts = 0.0f;
  carRetryMinVolts = 0.0f;
  catatCrankDimulai();
  setRelayPin(PIN_KONTAK, true);
  setRelayPin(PIN_AC, false);
  setRelayPin(PIN_IG2, false);
  crankBaselineVolts = readBatteryVoltageV();
  lastCrankMinVolts = 0.0f;
  smartCrankRiseTicks = 0;
  smartCrankRiseSinceMs = 0;
  setRelayPin(PIN_STARTER, true);
  engageCarStarterGuard(DURASI_STARTER_MAX + 400UL);
  syncHiddenImmoCutoff();
  startState = START_CRANKING;
  startTimer = now;
  broadcastStatusAll();
}

void aksiMatikanMesin(bool autoUnlockPintu, bool skipBeep) {
  bool sebelumnyaMungkinHidup = mesinMungkinHidup();
  const bool sedangDibegal    = (hijackStage != HIJACK_IDLE);
  const bool kunciLagi        = remoteStartActive && amanSebelumStartLuar && !cfg.modeAman; // Dihidupkan dari keadaan terkunci, lalu dimatikan tanpa dipakai
  // Pintu terkunci otomatis saat jalan lalu mesin dimatikan lewat remote, aplikasi, atau kunci asli: dibuka, supaya
  // pengemudi yang masih di dalam tidak disambut sirine saat membuka pintunya
  const bool bukaUntukPengemudi = bukaSaatMatiPerlu && !cfg.modeAman && !sedangDibegal;
  // ACC ditahan hanya bila pengemudi masih di kursinya (rem pernah diinjak sejak pintu terakhir dibuka) dan mesin benar hidup
  const bool tahanAcc = accTahanAktif && acHidup && kontakHidup && (mesinHidup || engineDetectedByVolt) && remSejakPintu &&
                        !cfg.modeAman && !sedangDibegal && !remoteStartActive && !bengkelModeActive && !batteryLowActive &&
                        digitalRead(PIN_SENSOR) != LOW;
  originalKeyActive           = false;
  originalKeyPendingMs        = 0;
  startGrantUntilMs           = 0;
  if (sedangDibegal && hijackStage != HIJACK_WARN) setRobberyLock(true);
  if (sedangDibegal) lastOwnerNearMs = 0;
  else if (driveAuthorized) grantCarStart(RESTART_GRANT_MS);
  driveAuthorized             = false;
  manualCrankActive     = false;
  carAutoRetryCount     = 0;
  carRetryBaselineVolts = 0.0f;
  carRetryMinVolts      = 0.0f;
  startState            = START_IDLE;
  kontakHidup           = false;
  acHidup               = tahanAcc;
  mesinHidup            = false;
  kontakOnSinceMs       = 0;
  vibWarnAwayAtMs       = 0;
  engineDetectedByVolt  = false;
  engineCrankedThisCycle = false;
  lastCrankEndMs        = 0;
  preCrankRestVolts     = 0.0f;
  crankBaselineVolts    = 0.0f;
  smartCrankRiseTicks   = 0;
  smartCrankRiseSinceMs = 0;
  remoteStartActive     = false;
  remoteStartEndAtMs    = 0;
  amanSebelumStartLuar  = false;
  countPushNonRem       = tahanAcc ? 1 : 0; // Sama dengan keadaan ACC: tekan tombol tanpa rem berikutnya = kontak ON
  accTahanSampaiMs      = 0;
  if (tahanAcc) {
    accTahanSampaiMs = millis() + ACC_TAHAN_MS;
    if (accTahanSampaiMs == 0) accTahanSampaiMs = 1;
  }
  isiLemahAktif         = false;
  remSejakPintu         = false;
  kunciDariDalam        = false;
  bukaSaatMatiPerlu     = false;
  tundaKunciOtomatis    = false;
  hijackDismissedThisTrip = false;
  ownerSeenThisTrip       = false;
  resetAntiBegalState(true);

  setRelayPin(PIN_KONTAK, false);
  setRelayPin(PIN_AC, tahanAcc);
  setRelayPin(PIN_IG2, false);
  setRelayPin(PIN_STARTER, false);
  releaseCarStarterGuard();
  syncHiddenImmoCutoff();

  bool wasEmergencyPinTrip = emergencyPinTripActive;
  if (wasEmergencyPinTrip) {
    emergencyPinTripActive = false;
  }

  if (wasEmergencyPinTrip && !cfg.modeAman) {
    // Jangan palsukan pintuTerkunci=true tanpa pulsa relay & jangan picu alarm saat pengemudi masih keluar;
    // kunci & aktifkan Mode Aman otomatis setelah pintu dibuka-tutup (atau 10 menit idle).
    emergPinRearmAfterExit = true;
    emergPinRearmDoorSeen  = false;
    emergPinRearmSinceMs   = millis();
    SARAMA_LOGLN(F("[PIN DARURAT] Mesin mati -> pintu dibuka; Mode Aman & kunci otomatis aktif setelah keluar mobil."));
  }

  if (kunciLagi) setModeAman(true); // Pintunya memang belum pernah dibuka

  if ((sebelumnyaMungkinHidup && autoUnlockPintu) || bukaUntukPengemudi) {
    aksiBukaPintu(BUKA_SETELAH_MATI_MS);
    if (!skipBeep) bip(1, 200, 0);
    carAutoRelockArmed     = false; // Pengemudi masih di dalam: jangan dikunci lagi 45 dtk kemudian
    carAutoRelockStartedMs = 0;
  } else {
    if (!skipBeep) {
      bip(1, 200, 0);
    }
    broadcastStatusAll();
  }
  if (sedangDibegal && !cfg.modeAman) {
    // Anti-begal belum dibatalkan HP pemilik: mesin yang sudah mati tidak boleh dihidupkan lagi
    setCarLastAlarmReason("anti_begal");
    setModeAman(true);
    broadcastStatusAll();
  }
}

void aksiModeBengkel(bool aktif) {
  if (aktif) {
    bengkelModeActive    = true;
    bengkelModeStartedMs = millis();
    disarmCarBuzCutoff();
    alarmPintuAktif     = false;
    panicAlarmActive    = false;
    alarmPintuStartedMs = 0;
    alarmRemBunyi     = false;
    if (!hazardAktif && !doorHazardBlinking) {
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

void aksiPemanasanMobil(unsigned long batasMs) {
  if (tolakStartJarakJauh()) return; // Batas waktunya akan mematikan mesin, jadi mobil wajib sedang parkir
  if (mesinHidup || engineDetectedByVolt) { // Mesin sudah menyala: cukup pasang atau perpanjang batas waktunya
    remoteStartActive = true;
    setBatasPanaskan(millis(), batasMs);
    broadcastStatusAll();
    return;
  }
  aksiStartMesin(true, batasMs, true);
}

bool startCarRfLearnSlot(RfLearnSlot slot) {
  if (inSetupApMode || cfg.modeAman || kontakHidup || mesinHidup || startState != START_IDLE) {
    rfLearnSlot = RF_LEARN_NONE;
    broadcastStatusAll();
    return false;
  }
  rfMesinSeqCount  = 0;
  rfMesinLastSeqMs = 0;
  rfMulaiRekam();
  rfLearnSlot = slot;
  rfLearnStartMs = millis();
  bip(1, 120, 0, true);
  broadcastStatusAll();
  return true;
}

// Jalankan aksi starter; bila ditolak, broadcast di dalamnya tidak boleh membawa ackId "sukses"
// supaya aplikasi menerima balasan error berikut alasannya, bukan status OK.
template <typename StartFn>
static CarCmdStatus jalankanStarterDenganAlasan(StartFn fn) {
  int8_t savedClient = wsActiveReplyClient;
  wsActiveReplyClient = -1;
  carStartRejectReason = nullptr;
  fn();
  wsActiveReplyClient = savedClient;
  return (carStartRejectReason != nullptr) ? CAR_CMD_REJECTED : CAR_CMD_OK;
}

String buildCarStartRejectedJson() {
  String j = "{\"type\":\"error\",\"ok\":false,\"code\":\"START_REJECTED\",\"message\":\"";
  j += String(carStartRejectReason != nullptr ? carStartRejectReason : "Starter ditolak.");
  j += "\"}";
  return j;
}

// Balasan penolakan yang sama untuk WebSocket, Bluetooth, dan HTTP
String buildCarCmdErrorJson(CarCmdStatus status) {
  switch (status) {
    case CAR_CMD_REJECTED:     return buildCarStartRejectedJson();
    case CAR_CMD_STARTER_BUSY: return F("{\"type\":\"error\",\"ok\":false,\"code\":\"STARTER_BUSY\",\"message\":\"Tunggu proses starter selesai terlebih dahulu.\"}");
    case CAR_CMD_INVALID:      return F("{\"type\":\"error\",\"ok\":false,\"code\":\"INVALID_VALUE\",\"message\":\"Isian tidak sesuai, atau mobil belum dalam Mode Normal dengan kontak OFF.\"}");
    default:                   return F("{\"type\":\"error\",\"ok\":false,\"code\":\"UNKNOWN_CMD\",\"message\":\"Perintah tidak dikenali.\"}");
  }
}

static CarCmdStatus matikanDariAplikasi() {
  return jalankanStarterDenganAlasan([]() {
    if (bolehMatikanDariLuar()) { aksiMatikanMesin(false); return; }
    carStartRejectReason = "Mobil mungkin sedang melaju. Tarik rem tangan dulu, atau tahan tombol start di mobil 2 detik.";
    bip(2, 60, 60, true);
    SARAMA_LOGLN(F("[APP] Matikan mesin ditolak: rem tangan belum aktif."));
  });
}

// Remote: false = Wajib ponsel, true = Tanpa ponsel (tanpa opsi waktu)
static void aturRemoteTanpaHp(bool boleh) {
  setRfNoPhoneEnabled(boleh);
  if (!boleh) cabutIzinRemoteBiasa();
  rfAllowNoPhone = boleh;
  saveConfig();
  flushConfigNow();
  bip(boleh ? 2 : 1);
  broadcastStatusAll();
}

CarCmdStatus eksekusiPerintah(String cmd, const char* source) {
  setStateSource(source); // Asal perintah tampil di aplikasi, jadi harus selalu diperbarui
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
                     cmd.equalsIgnoreCase("keamanan/panic") ||
                     cmd.equalsIgnoreCase("pencarian/sirine/off") ||
                     cmd.equalsIgnoreCase("mesin/pemanasan/batal");
  if (!isSafetyCmd) {
    bool isSameCmd = (lastCarCmd[0] != '\0') && cmd.equalsIgnoreCase(lastCarCmd);
    if (isSameCmd && lastCarCmdMs != 0UL && (unsigned long)(now - lastCarCmdMs) < 150UL) {
      broadcastStatusAll(); // Debounce per-perintah identik (150ms) tanpa menahan tombol berbeda
      return CAR_CMD_OK;
    }
    if (startState != START_IDLE) {
      if (startsWithIgnoreCase(cmd, "startercal")) {
        return CAR_CMD_STARTER_BUSY;
      }
      broadcastStatusAll(); // Transisi starter sedang aktif (senyap tanpa beep error)
      return CAR_CMD_OK;
    }
    copySafeCString(lastCarCmd, sizeof(lastCarCmd), cmd.c_str());
    lastCarCmdMs = now;
  }

  if      (cmd.equalsIgnoreCase("pintu/kunci"))             { aksiKunciMobil(); }
  else if (cmd.equalsIgnoreCase("pintu/buka") || cmd.equalsIgnoreCase("keamanan/normal")) { aksiBukaMobil(); }
  else if (cmd.equalsIgnoreCase("mesin/start"))             { return jalankanStarterDenganAlasan([]() { aksiStartMesin(true, 0, true); }); } // Sama dengan tombol 4: bisa dari keadaan terkunci, mati otomatis 15 menit bila belum dikemudikan
  else if (cmd.equalsIgnoreCase("mesin/pemanasan"))         { return jalankanStarterDenganAlasan([]() { aksiPemanasanMobil(REMOTE_START_CUTOFF_MS); }); }
  else if (cmd.equalsIgnoreCase("mesin/pemanasan/batal"))   { remoteStartEndAtMs = 0; bip(1, 90, 0); broadcastStatusAll(); } // Mesin tetap hidup
  else if (startsWithIgnoreCase(cmd, "mesin/pemanasan/") || startsWithIgnoreCase(cmd, "mesin/pemanasan ")) {
    long sec = cmd.substring(16).toInt();
    unsigned long durMs = (sec > 0) ? ((unsigned long)constrain(sec, 10L, 1800L) * 1000UL) : REMOTE_START_CUTOFF_MS;
    return jalankanStarterDenganAlasan([durMs]() { aksiPemanasanMobil(durMs); });
  }
  else if (cmd.equalsIgnoreCase("mesin/stop"))              { return matikanDariAplikasi(); }
  else if (cmd.equalsIgnoreCase("starter/tekan"))           { return jalankanStarterDenganAlasan([]() { aksiCrankSaja(); }); }
  else if (cmd.equalsIgnoreCase("starter/lepas"))           { aksiLepasStarter(); }
  else if (cmd.equalsIgnoreCase("kontak/on"))               { if (cfg.modeAman) setModeAman(false); aksiKontakOn(); }
  else if (cmd.equalsIgnoreCase("kontak/off"))              { return matikanDariAplikasi(); }
  else if (cmd.equalsIgnoreCase("ac/on"))                   { if (cfg.modeAman) setModeAman(false); aksiAcOn(); }
  else if (cmd.equalsIgnoreCase("ac/off"))                  { aksiAcOff(); }
  else if (cmd.equalsIgnoreCase("lampu/sein/on"))           { hazardAktif = true; seinTimer = millis(); setRelayPin(PIN_SEIN, true); seinSedangNyala = true; broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("lampu/sein/off"))          { hazardAktif = false; seinSisaKedip = 0; if (!doorHazardBlinking) { setRelayPin(PIN_SEIN, false); seinSedangNyala = false; } broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("lampu/hazard"))            { hazardAktif = !hazardAktif; seinTimer = millis(); const bool outOn = hazardAktif || doorHazardBlinking; setRelayPin(PIN_SEIN, outOn); seinSedangNyala = outOn; broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("keamanan/panic"))          { aksiPanicMobil(); }
  else if (cmd.equalsIgnoreCase("keamanan/aman")) {
    if (!bolehMatikanDariLuar()) { // Mode Aman memutus IMMO_CUT, jadi sama bahayanya dengan mematikan mesin
      return jalankanStarterDenganAlasan([]() {
        aksiKunciPintu();
        carStartRejectReason = "Mesin masih hidup dan rem tangan belum aktif. Pintu dikunci, Mode Aman ditunda.";
      });
    }
    setModeAman(true);
    if (kontakHidup || mesinHidup || acHidup || startState != START_IDLE) {
      int8_t savedClient = wsActiveReplyClient;
      wsActiveReplyClient = -1;
      aksiMatikanMesin(false, true);
      wsActiveReplyClient = savedClient;
    }
    aksiKunciPintu();
  }
  else if (cmd.equalsIgnoreCase("pencarian/bunyi") || cmd.equalsIgnoreCase("pencarian/sirine/on")) { aksiCariMobil(); } // "sirine/on" dari aplikasi lama
  else if (cmd.equalsIgnoreCase("pencarian/sirine/off"))    { aksiHentikanAlarm(); }
  else if (cmd.equalsIgnoreCase("fitur/bengkel/on"))        { aksiModeBengkel(true); }
  else if (cmd.equalsIgnoreCase("fitur/bengkel/off"))       { aksiModeBengkel(false); }
  else if (cmd.equalsIgnoreCase("fitur/anti_begal/on"))     { antiBegalAktif = true; saveConfig(); bip(2); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/anti_begal/off"))    { antiBegalAktif = false; resetAntiBegalState(true); saveConfig(); bip(1); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/remote_start/on"))   { remoteStartAllowed = true; saveConfig(); flushConfigNow(); bip(2); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/remote_start/off"))  { remoteStartAllowed = false; saveConfig(); flushConfigNow(); bip(1); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/alarm_rem/on"))      { alarmRemAktif = true; saveConfig(); flushConfigNow(); bip(2); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/alarm_rem/off"))     { if (alarmRemBunyi) aksiHentikanAlarm(); alarmRemAktif = false; saveConfig(); flushConfigNow(); bip(1); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/getar/on"))          { vibSensorOn = true; saveConfig(); flushConfigNow(); bip(2); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/getar/off"))         { vibSensorOn = false; saveConfig(); flushConfigNow(); bip(1); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/senyap/on"))         { cfg.modeSilent = true; saveConfig(); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/senyap/off"))        { cfg.modeSilent = false; saveConfig(); bip(1, 120, 0, true); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/buka_rem_tangan/on"))  { bukaRemTanganAktif = true; saveConfig(); bip(2); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/buka_rem_tangan/off")) { bukaRemTanganAktif = false; saveConfig(); bip(1); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/acc_tahan/on"))        { accTahanAktif = true; saveConfig(); bip(2); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/acc_tahan/off"))       { accTahanAktif = false; saveConfig(); bip(1); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/hazard_pintu/on"))     { hazardPintuAktif = true; saveConfig(); flushConfigNow(); bip(2); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/hazard_pintu/off"))    {
    hazardPintuAktif = false;
    doorHazardBlinking = false;
    if (!hazardAktif && !alarmPintuAktif && hijackStage < HIJACK_SIREN && seinSisaKedip <= 0) {
      seinSedangNyala = false;
      setRelayPin(PIN_SEIN, false);
    }
    saveConfig();
    flushConfigNow();
    bip(1);
    broadcastStatusAll();
  }
  else if (startsWithIgnoreCase(cmd, "fitur/kalibrasi_aki/")) { // Selisih avometer dan pembacaan modul dalam mV
    const char awal = cmd.charAt(20);
    const long mv = cmd.substring(20).toInt();
    if (!(isDigit(awal) || ((awal == '-' || awal == '+') && isDigit(cmd.charAt(21)))) ||
        mv < BATTERY_OFFSET_MV_MIN || mv > BATTERY_OFFSET_MV_MAX) return CAR_CMD_INVALID;
    batOffsetMv = (int16_t)mv;
    saveConfig();
    flushConfigNow();
    cachedBatteryVolts = readBatteryVoltageV();
    bip(1);
    broadcastStatusAll();
  }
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
      return CAR_CMD_INVALID;
    }
  }
  else if (cmd.equalsIgnoreCase("fitur/remote_rf/on"))      { cfg.remoteRFAktif = true; saveConfig(); bip(2); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/remote_rf/off"))     { cfg.remoteRFAktif = false; saveConfig(); bip(1); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/rf_tanpa_hp/on") ||
           cmd.equalsIgnoreCase("fitur/rf_tanpa_hp/selalu")) { aturRemoteTanpaHp(true); }
  else if (cmd.equalsIgnoreCase("fitur/rf_tanpa_hp/off"))    { aturRemoteTanpaHp(false); }
  // Remote biasa: izin sendiri, karena sinyalnya bisa direkam. Menyala berarti ikut izin "Tanpa HP".
  else if (cmd.equalsIgnoreCase("fitur/rf_biasa_tanpa_hp/on")) {
    aturRemoteBiasaTanpaHp(true);
    if (rfAllowNoPhone) { bip(2); broadcastStatusAll(); }
    else aturRemoteTanpaHp(true);
  }
  else if (cmd.equalsIgnoreCase("fitur/rf_biasa_tanpa_hp/off")) { aturRemoteBiasaTanpaHp(false); bip(1); broadcastStatusAll(); }
  else if (startsWithIgnoreCase(cmd, "rolling/daftar/")) {
    if (cfg.modeAman || kontakHidup || !rollStartLearn(cmd.substring(15).c_str(), now)) return CAR_CMD_INVALID;
    bip(1, 120, 0, true);
    broadcastStatusAll();
  }
  else if (cmd.equalsIgnoreCase("rolling/batal"))           { rollLearnStep = 0; broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("rolling/hapus") || startsWithIgnoreCase(cmd, "rolling/hapus/")) { // /1 = Utama, /2 = Cadangan
    if (!rollErase(cmd.length() > 13 ? cmd.c_str() + 14 : nullptr)) return CAR_CMD_INVALID;
    bip(1);
    broadcastStatusAll();
  }
  else if (cmd.equalsIgnoreCase("hp/izinkan/ganti")) {
    if (!phoneCallerIsPrimary() || cfg.modeAman || kontakHidup || mesinHidup || startState != START_IDLE) return CAR_CMD_INVALID;
    phoneOpenPairWindow(1, now);
    bip(2);
    broadcastStatusAll();
  }
  else if (cmd.equalsIgnoreCase("hp/izinkan/cadangan")) {
    if (!phoneCallerIsPrimary() || !phoneLockActive() || cfg.modeAman || kontakHidup || mesinHidup || startState != START_IDLE) return CAR_CMD_INVALID;
    phoneOpenPairWindow(2, now);
    bip(2);
    broadcastStatusAll();
  }
  else if (cmd.equalsIgnoreCase("hp/batal")) {
    if (!phoneCallerIsPrimary()) return CAR_CMD_INVALID;
    phoneCancelPairWindow();
    bip(1);
    broadcastStatusAll();
  }
  else if (cmd.equalsIgnoreCase("hp/hapus/2")) {
    if (!phoneCallerIsPrimary()) return CAR_CMD_INVALID;
    phoneRevokeBackup();
    disconnectCarPhoneSlotClients(2, -1, false);
    bip(1, 350, 0, true);
    broadcastStatusAll();
  }
  else if (cmd.equalsIgnoreCase("hp/lepas")) {
    if (!phoneCallerIsPrimary() || cfg.modeAman || kontakHidup || mesinHidup || startState != START_IDLE) return CAR_CMD_INVALID;
    phoneClearAll();
    bip(1, 350, 0, true);
    broadcastStatusAll();
  }
  else if (startsWithIgnoreCase(cmd, "fitur/pin_darurat/set/")) {
    String digits = cmd.substring(22);
    digits.trim();
    if (digits.length() != 4) return CAR_CMD_INVALID;
    uint8_t parsed[4] = {0, 0, 0, 0};
    for (uint8_t i = 0; i < 4; i++) {
      char c = digits[i];
      if (c < '1' || c > '5') return CAR_CMD_INVALID;
      parsed[i] = (uint8_t)(c - '0');
    }
    memcpy(emergencyPin, parsed, 4);
    pertahankanRemoteTanpaHp();
    emergencyPinEnabled = true;
    clearPinFailures();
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
  else if (cmd.equalsIgnoreCase("fitur/proximity/dekat"))   { cfg.rssiBuka = JARAK_DEKAT_BUKA; cfg.rssiKunci = JARAK_DEKAT_KUNCI; saveConfig(); bip(1); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/proximity/jauh"))    { cfg.rssiBuka = JARAK_JAUH_BUKA; cfg.rssiKunci = JARAK_JAUH_KUNCI; saveConfig(); bip(1); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/proximity/kalibrasi")) {
    // Pemilik berdiri di titik tempat pintu harus terbuka. Sinyal HP saat ini menjadi batas buka, batas kunci 10 dBm di bawahnya.
    const bool viaBle = bleClientConnected && bleClientAuthed && bleRssiSamples >= 1;
    const int r = viaBle ? (int)lroundf(bleRssiAvg)
                  : (WiFi.status() == WL_CONNECTED ? (int)WiFi.RSSI() : 0);
    if (r >= 0 || r <= -120) return CAR_CMD_INVALID;
    const int target = viaBle ? r : (r - 2);
    cfg.rssiBuka  = (int8_t)constrain(target, -86, -48);
    cfg.rssiKunci = (int8_t)(cfg.rssiBuka - 10);
    saveConfig(); bip(2); broadcastStatusAll();
  }
  else if (cmd.equalsIgnoreCase("fitur/proximity/reset")) {
    cfg.rssiBuka  = BLE_PROXIMITY_UNLOCK_RSSI;
    cfg.rssiKunci = BLE_PROXIMITY_LOCK_RSSI;
    saveConfig(); bip(2); broadcastStatusAll();
  }
  else if (startsWithIgnoreCase(cmd, "rflearn/")) {
    // Mendaftarkan remote biasa: rflearn/1..4 = Kunci, Buka, Cari, Mesin untuk remote Utama; 5..8 = remote Cadangan
    const long slot = cmd.substring(8).toInt();
    if (slot < 1 || slot > 8 || !startCarRfLearnSlot((RfLearnSlot)slot)) {
      rfLearnSlot = RF_LEARN_NONE;
      return CAR_CMD_INVALID;
    }
  }
  else if (cmd.equalsIgnoreCase("rfcancel"))                { rfLearnSlot = RF_LEARN_NONE; broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("rfclear") || startsWithIgnoreCase(cmd, "rfclear/")) { // /1 = Utama, /2 = Cadangan
    if (cfg.modeAman || kontakHidup || mesinHidup || !rfHapusRemote(cmd.length() > 7 ? cmd.c_str() + 8 : nullptr)) return CAR_CMD_INVALID;
    rfLearnSlot = RF_LEARN_NONE;
    saveConfig();
    flushConfigNow();
    bip(1, 350, 0, true);
    broadcastStatusAll();
  }
  else if (startsWithIgnoreCase(cmd, "startercal/") || startsWithIgnoreCase(cmd, "startercal ")) {
    if (startState != START_IDLE) {
      return CAR_CMD_STARTER_BUSY;
    }
    String args = cmd.substring(11);
    args.trim();
    int sep = args.indexOf('/');
    if (sep < 0) sep = args.indexOf(' ');
    if (sep < 0) sep = args.indexOf(',');
    if (sep > 0 && isDigit(args.charAt(0)) && isDigit(args.charAt(sep + 1))) {
      int crankVal = args.substring(0, sep).toInt();
      int pumpVal  = args.substring(sep + 1).toInt();
      cfg.durasiCrankMs = (uint16_t)constrain(crankVal, 400, 2500);
      cfg.durasiEcuMs   = (uint16_t)constrain(pumpVal, 0, 4000);
      learnedCrankMs = 0;
      learnedCrankCount = 0;
      persistCarLearnedCrank();
      saveConfig();
      flushConfigNow();
      bip(1, 90, 0);
      broadcastStatusAll();
      return CAR_CMD_OK;
    }
    return CAR_CMD_INVALID;
  } else if (cmd.equalsIgnoreCase("wifi/on")) {
    wifiParkPending = false;
    wakeCarWifiRadioOnDemand(millis());
    broadcastStatusAll();
  } else {
    return CAR_CMD_UNKNOWN;
  }
  return CAR_CMD_OK;
}
