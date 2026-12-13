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
  if ((!force && cfg.modeSilent) || alarmPintuAktif) return;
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

void updateBuzzer() {
  unsigned long now = millis();
  if (alarmPintuAktif) {
    disarmCarBuzCutoff();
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
  if (hazardAktif || alarmPintuAktif) {
    unsigned long interval = alarmPintuAktif ? 260UL : 450UL;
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
String buildStatusJson(const char* ackId) {
  String json;
  json.reserve(640);
  json += "{\"type\":\"status\",\"wsAck\":true,";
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
  json += "\"alarm_pintu\":"     + String(alarmPintuAktif ? "true" : "false") + ",";
  json += "\"alarm_rem\":"       + String(alarmRemAktif ? "true" : "false") + ",";
  json += "\"alarm_rem_bunyi\":" + String(alarmRemBunyi ? "true" : "false") + ",";
  json += "\"bengkel\":"         + String(bengkelModeActive ? "true" : "false") + ",";
  json += "\"remote_start\":"    + String(remoteStartActive ? "true" : "false") + ",";
  json += "\"handbrake\":"       + String(handbrakeStable ? "true" : "false") + ",";
  json += "\"aux1On\":"          + String((aux1Latched || aux1OffAtMs != 0) ? "true" : "false") + ",";
  json += "\"aux2On\":"          + String((aux2Latched || aux2OffAtMs != 0) ? "true" : "false") + ",";
  json += "\"aux1Mode\":"        + String((int)cfg.aux1Mode) + ",";
  json += "\"aux1Trigger\":"     + String((int)cfg.aux1Trigger) + ",";
  json += "\"aux1BlockIgnOn\":"  + String(cfg.aux1BlockIgnOn ? "true" : "false") + ",";
  json += "\"aux2Mode\":"        + String((int)cfg.aux2Mode) + ",";
  json += "\"aux2Trigger\":"     + String((int)cfg.aux2Trigger) + ",";
  json += "\"aux2BlockIgnOn\":"  + String(cfg.aux2BlockIgnOn ? "true" : "false") + ",";
  json += "\"starterCrankMs\":"  + String((unsigned int)cfg.durasiCrankMs) + ",";
  json += "\"fuelPumpDelayMs\":" + String((unsigned int)cfg.durasiEcuMs) + ",";
  json += "\"battV\":"           + String(cachedBatteryVolts, 2) + ",";
  json += "\"crankMinV\":"       + String(lastCrankMinVolts, 2) + ",";
  json += "\"tempC\":"           + String(cachedTempC, 1) + ",";
  json += "\"battLow\":"         + String(batteryLowActive ? "true" : "false") + ",";
  json += "\"battHigh\":"        + String(batteryOverchargeActive ? "true" : "false") + ",";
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
  json.reserve(560);
  json += F("{\"signal\":\"handshake\",\"device\":\"");
  json += DEVICE_NAME;
  json += F("\",\"vehicleType\":\"" VEHICLE_TYPE "\",\"board\":\"ESP32-C3 SuperMini (Car V4.3 X3)\",\"firmware\":\"" FIRMWARE_VERSION "\",\"wsAck\":true,\"wsChallengeAuth\":true,\"ble\":true,\"requireSerial\":");
  json += (REQUIRE_SERIAL_LOCK ? F("true") : F("false"));
  json += F(",\"provisioned\":");
  json += (cfg.wifiProvisioned ? F("true") : F("false"));
  json += F(",\"setupMode\":");
  json += (inSetupApMode ? F("true") : F("false"));
  json += F(",\"wsPort\":");
  json += String((unsigned int)WS_PORT);
  json += F(",\"capabilities\":{\"ignition\":true,\"starter\":true,\"seat\":false,\"alarm\":true,\"autoStart\":true,\"sleep\":false,\"silence\":true,\"remoteFisik\":true,\"vibrationSensor\":true,\"findMotor\":true,\"valet\":true,\"remoteStartCutoff\":true,\"ota\":true,\"ble\":true,\"batteryAdc\":true},\"features\":[]}");
  return json;
}

void broadcastStatusAll() {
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
// AKSI KONTROL MOBIL (K1..K8 FULL RELAY + 2x AUX MOSFET)
// ============================================================================
void setModeAman(bool aktif) {
  cfg.modeAman = aktif;
  if (aktif) {
    bengkelModeActive  = false;
    remoteStartActive  = false;
    remoteStartEndAtMs = 0;
  }
  if (aktif) {
    if (aux1Latched) { digitalWrite(PIN_AUX1, LOW); aux1Latched = false; aux1OffAtMs = 0; }
    if (aux2Latched) { digitalWrite(PIN_AUX2, LOW); aux2Latched = false; aux2OffAtMs = 0; }
  }
  saveConfig();
}

static inline unsigned long nonZeroDeadlineMs(unsigned long durasiMs) {
  unsigned long dl = millis() + durasiMs;
  return (dl == 0UL) ? 1UL : dl;
}

void aksiPulseAux1(unsigned long durasiMs) {
  // Saling kunci (interlock): pastikan sinyal BUKA KACA (AUX2) mati sebelum TUTUP KACA aktif
  digitalWrite(PIN_AUX2, LOW);
  aux2Latched = false;
  aux2OffAtMs = 0;
  aux1Latched = false;
  digitalWrite(PIN_AUX1, HIGH);
  aux1OffAtMs = nonZeroDeadlineMs(durasiMs);
}

void aksiPulseAux2(unsigned long durasiMs) {
  // Saling kunci (interlock): pastikan sinyal TUTUP KACA (AUX1) mati sebelum BUKA KACA aktif
  digitalWrite(PIN_AUX1, LOW);
  aux1Latched = false;
  aux1OffAtMs = 0;
  aux2Latched = false;
  digitalWrite(PIN_AUX2, HIGH);
  aux2OffAtMs = nonZeroDeadlineMs(durasiMs);
}

void aksiTutupKaca(bool fromAutoTrigger) {
  // Standar OEM: blokir perintah power window jarak jauh saat kontak/mesin ON
  if (kontakHidup) {
    if (!fromAutoTrigger) bip(3, 60, 60);
    return;
  }
  aksiPulseAux1(AUX_WINDOW_PULSE_MS);
  if (!fromAutoTrigger) {
    bip(1, 90, 0);
  }
}

void aksiBukaKaca() {
  // Standar OEM: hanya manual, diblokir saat kontak/mesin ON atau Mode Aman aktif
  if (kontakHidup || cfg.modeAman) {
    bip(3, 60, 60);
    return;
  }
  aksiPulseAux2(AUX_WINDOW_PULSE_MS);
  bip(1, 90, 0);
}

void aksiBukaBagasi() {
  // Alias kompatibilitas ke jalur AUX1 (Tutup Kaca OEM)
  aksiTutupKaca(false);
  broadcastStatusAll();
}

void aksiJalankanAux(uint8_t ch, bool fromAutoTrigger) {
  if (ch == 1) {
    aksiTutupKaca(fromAutoTrigger);
  } else if (ch == 2) {
    if (!fromAutoTrigger) {
      aksiBukaKaca();
    }
  }
}

void triggerAuxByEvent(uint8_t triggerEvent) {
  // Standar OEM Permanen:
  // - Kunci Pintu (event 1) -> otomatis Tutup Kaca (AUX1)
  // - Buka Pintu (event 2) / Mesin Mati (event 3) -> TIDAK pernah menurunkan kaca otomatis (aman saat hujan)
  if (triggerEvent == 1) {
    aksiTutupKaca(true);
  }
}

void updateAuxOutputs() {
  unsigned long now = millis();
  bool changed = false;
  if (!aux1Latched && aux1OffAtMs != 0 && (long)(now - aux1OffAtMs) >= 0) {
    digitalWrite(PIN_AUX1, LOW);
    aux1OffAtMs = 0;
    changed = true;
  }
  if (!aux2Latched && aux2OffAtMs != 0 && (long)(now - aux2OffAtMs) >= 0) {
    digitalWrite(PIN_AUX2, LOW);
    aux2OffAtMs = 0;
    changed = true;
  }
  if (changed) broadcastStatusAll();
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
  pintuTerkunci          = true;
  carAutoRelockArmed     = false;
  carAutoRelockStartedMs = 0;
  siapBukaProximity      = true;
  siapKunciProximity     = false;
  mulaiPulsaPintu(PIN_KUNCI);
  triggerAuxByEvent(1); // Programmable AUX: Otomatis saat Kunci Pintu
  bip(1, 180, 0);
  kedipSein(1);
  broadcastStatusAll();
}

void aksiBukaPintu() {
  pintuTerkunci      = false;
  siapKunciProximity = true;
  siapBukaProximity  = false;
  alarmPintuAktif    = false;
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
  triggerAuxByEvent(2); // Programmable AUX: Otomatis saat Buka Pintu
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
  countPushNonRem = 2;
  alarmRemAktif   = false;
  alarmRemBunyi   = false;
  siapAlarmRem    = true;
  setRelayPin(PIN_KONTAK, true);
  setRelayPin(PIN_AC, true);
  setRelayPin(PIN_IG2, true);
  bip(2, 120, 180);
  broadcastStatusAll();
}

static unsigned long crankTimestamps[STARTER_COOLDOWN_MAX_CRANKS] = {0};
static uint8_t       crankTimestampCount = 0;
static unsigned long starterCooldownUntilMs = 0;

bool canSafelyCrankEngine(unsigned long now, bool allowManualReCrank = false) {
  if (cfg.modeAman || startState != START_IDLE || engineDetectedByVolt) {
    return false;
  }
  if (!allowManualReCrank && mesinHidup) {
    return false;
  }
  if (readBatteryVoltageV() >= BATTERY_ENGINE_RUNNING_V) {
    engineDetectedByVolt = true;
    Serial.println(F("[STARTER] Ditolak: Mesin terdeteksi sudah hidup (>=13.4V)!"));
    return false;
  }
  if (starterCooldownUntilMs != 0 && (long)(now - starterCooldownUntilMs) < 0) {
    Serial.println(F("[STARTER] Ditolak: Dinamo starter dalam masa jeda pendinginan 5 dtk."));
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
    Serial.println(F("[STARTER] Batas 3x crank/20dtk tercapai -> jeda pendinginan 5 dtk!"));
    return false;
  }
  crankTimestamps[crankTimestampCount++] = now;
  return true;
}

void aksiStartMesin(bool isRemoteStart, unsigned long cutoffMs) {
  unsigned long now = millis();
  if (!canSafelyCrankEngine(now)) {
    broadcastStatusAll();
    return;
  }
  bool wasKontakOn = kontakHidup;
  kontakHidup   = true;
  acHidup       = false;
  countPushRem  = 1;
  alarmRemAktif = false;
  alarmRemBunyi = false;
  siapAlarmRem  = true;
  if (isRemoteStart) {
    unsigned long safeCutoff = constrain(cutoffMs, REMOTE_START_MIN_MS, REMOTE_START_MAX_MS);
    remoteStartActive  = true;
    remoteStartEndAtMs = now + safeCutoff;
    Serial.print(F("[REMOTE_START] Auto-cutoff OEM aktif: "));
    Serial.print(safeCutoff / 1000UL);
    Serial.println(F(" dtk."));
  } else {
    remoteStartActive  = false;
    remoteStartEndAtMs = 0;
  }

  setRelayPin(PIN_KONTAK, true);
  setRelayPin(PIN_AC, false);
  setRelayPin(PIN_IG2, false); // Matikan AC/IG2 saat cranking persis OEM!
  bip(2, 120, 180);
  kedipSein(2);

  if (wasKontakOn) {
    // Kontak/ECU sudah menyala sebelumnya -> langsung crank tanpa menunggu ulang jeda ECU
    setRelayPin(PIN_STARTER, true);
    lastCrankMinVolts = 0.0f;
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
    mesinHidup = true;
    startState = START_WAIT_AC;
    startTimer = millis();
  }
  broadcastStatusAll();
}

void aksiMatikanMesin(bool autoUnlockPintu);

void updateStartMesin() {
  unsigned long now = millis();

  // OEM Remote-Start Auto-Cutoff (10 menit default bila pengemudi tidak kunjung takeover)
  if (remoteStartActive && mesinHidup && startState == START_IDLE && (long)(now - remoteStartEndAtMs) >= 0) {
    remoteStartActive  = false;
    remoteStartEndAtMs = 0;
    Serial.println(F("[REMOTE_START] Batas waktu pemanasan habis tanpa takeover -> matikan mesin otomatis!"));
    aksiMatikanMesin(false);
    return;
  }

  if (startState == START_IDLE) return;

  if (startState == START_WAIT_ECU && elapsedSince(now, startTimer) >= cfg.durasiEcuMs) {
    setRelayPin(PIN_AC, false);
    setRelayPin(PIN_IG2, false);
    acHidup = false;
    manualCrankActive = false;
    setRelayPin(PIN_STARTER, true);
    lastCrankMinVolts = 0.0f;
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
      if (liveV >= BATTERY_ENGINE_RUNNING_V) {
        cachedBatteryVolts = liveV;
        engineDetectedByVolt = true;
        engineFiredEarly = true;
        Serial.println(F("[STARTER] Mesin terdeteksi hidup (>=13.4V) -> cut-off starter otomatis!"));
      }
    }
    unsigned long maxCrankMs = manualCrankActive ? DURASI_STARTER_MAX : cfg.durasiCrankMs;
    if (engineFiredEarly || crankElapsed >= maxCrankMs) {
      manualCrankActive = false;
      setRelayPin(PIN_STARTER, false);
      mesinHidup = true;
      startState = START_WAIT_AC;
      startTimer = now;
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
  kontakHidup = true;
  acHidup     = false;
  manualCrankActive = true;
  setRelayPin(PIN_KONTAK, true);
  setRelayPin(PIN_AC, false);
  setRelayPin(PIN_IG2, false);
  setRelayPin(PIN_STARTER, true);
  lastCrankMinVolts = 0.0f;
  startState = START_CRANKING;
  startTimer = now;
  broadcastStatusAll();
}

void aksiMatikanMesin(bool autoUnlockPintu) {
  bool sebelumnyaHidup  = mesinHidup;
  bool sebelumnyaKontak = kontakHidup;
  manualCrankActive     = false;
  startState            = START_IDLE;
  kontakHidup           = false;
  acHidup               = false;
  mesinHidup            = false;
  engineDetectedByVolt  = false;
  remoteStartActive     = false;
  remoteStartEndAtMs    = 0;
  countPushNonRem       = 0;
  countPushRem          = 0;
  countInjakRem         = 0;

  setRelayPin(PIN_KONTAK, false);
  setRelayPin(PIN_AC, false);
  setRelayPin(PIN_IG2, false);
  setRelayPin(PIN_STARTER, false);
  if (sebelumnyaHidup || sebelumnyaKontak) {
    triggerAuxByEvent(3); // Programmable AUX: Otomatis saat Mesin Mati (Follow Me Home)
  }
  bip(1, 200, 0);

  if (sebelumnyaHidup && autoUnlockPintu) {
    aksiBukaPintu();
  } else {
    broadcastStatusAll();
  }
}

void aksiModeBengkel(bool aktif) {
  if (aktif) {
    bengkelModeActive = true;
    alarmPintuAktif   = false;
    alarmRemAktif     = false;
    alarmRemBunyi     = false;
    siapAlarmRem      = true;
    if (cfg.modeAman) {
      cfg.modeAman = false;
      saveConfig();
    }
    bip(2, 100, 100);
    Serial.println(F("[BENGKEL] Mode Bengkel/Valet Mobil AKTIF (proximity, alarm pintu/getar/rem nonaktif sementara)."));
  } else {
    bengkelModeActive = false;
    bip(1, 120, 0);
    Serial.println(F("[BENGKEL] Mode Bengkel/Valet Mobil NONAKTIF."));
  }
  broadcastStatusAll();
}

void aksiPemanasanMobil(unsigned long cutoffMs = REMOTE_START_CUTOFF_MS) {
  unsigned long safeCutoff = constrain(cutoffMs, REMOTE_START_MIN_MS, REMOTE_START_MAX_MS);
  if (mesinHidup || engineDetectedByVolt) {
    // Mesin sudah menyala -> perpanjang/sinkronkan timer auto-cutoff tanpa crank ulang
    remoteStartActive  = true;
    remoteStartEndAtMs = millis() + safeCutoff;
    Serial.print(F("[REMOTE_START] Timer pemanasan diperbarui: "));
    Serial.print(safeCutoff / 1000UL);
    Serial.println(F(" dtk."));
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
  rfLearnSlot = slot;
  rfLearnStartMs = millis();
  bip(1, 120, 0, true);
  broadcastStatusAll();
  return true;
}

void eksekusiPerintah(String cmd) {
  cmd.trim();
  if (cmd.equalsIgnoreCase("sistem/status")) {
    broadcastStatusAll();
    return;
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
      return;
    }
    if (startState != START_IDLE) {
      broadcastStatusAll(); // Transisi starter sedang aktif (senyap tanpa beep error)
      return;
    }
    strncpy(lastCarCmd, cmd.c_str(), sizeof(lastCarCmd) - 1);
    lastCarCmd[sizeof(lastCarCmd) - 1] = '\0';
    lastCarCmdMs = now;
  }

  if      (cmd.equalsIgnoreCase("pintu/kunci"))             { aksiKunciPintu(); }
  else if (cmd.equalsIgnoreCase("pintu/buka"))              { aksiBukaPintu(); }
  else if (cmd.equalsIgnoreCase("bagasi/buka"))             { aksiBukaBagasi(); }
  else if (cmd.equalsIgnoreCase("aux/1"))                   { aksiJalankanAux(1, false); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("aux/2"))                   { aksiJalankanAux(2, false); broadcastStatusAll(); }
  else if (cmd.startsWith("aux/cfg/")) {
    // Permanen OEM: AUX1 = Tutup Kaca (Auto saat LOCK), AUX2 = Buka Kaca (Manual)
    broadcastStatusAll();
  }
  else if (cmd.equalsIgnoreCase("aux/window_up"))           { aksiTutupKaca(false); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("aux/window_down"))         { aksiBukaKaca(); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("aux/window"))              { aksiBukaKaca(); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("mesin/start"))             { aksiStartMesin(true); }
  else if (cmd.equalsIgnoreCase("mesin/pemanasan"))         { aksiPemanasanMobil(REMOTE_START_CUTOFF_MS); }
  else if (cmd.equalsIgnoreCase("mesin/pemanasan/batal"))   { remoteStartActive = false; remoteStartEndAtMs = 0; bip(1, 90, 0); broadcastStatusAll(); }
  else if (startsWithIgnoreCase(cmd, "mesin/pemanasan/") || startsWithIgnoreCase(cmd, "mesin/pemanasan ")) {
    long sec = cmd.substring(16).toInt();
    unsigned long durMs = (sec > 0) ? ((unsigned long)sec * 1000UL) : REMOTE_START_CUTOFF_MS;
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
      aksiMatikanMesin(false);
      wsActiveReplyClient = savedClient;
    }
    aksiKunciPintu();
  }
  else if (cmd.equalsIgnoreCase("keamanan/normal"))         { setModeAman(false); aksiBukaPintu(); }
  else if (cmd.equalsIgnoreCase("pencarian/sirine/on"))     { disarmCarBuzCutoff(); buzSisaBip = 0; buzSedangNyala = false; sirineManualAktif = true; sirineManualStartMs = millis(); setRelayPin(PIN_BUZZER, true); buzCutoffTicker.once_ms(SIRINE_MANUAL_MAX_MS, onCarBuzCutoffTimer); kedipSein(3); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("pencarian/sirine/off"))    { disarmCarBuzCutoff(); sirineManualAktif = false; setRelayPin(PIN_BUZZER, false); buzSisaBip = 0; buzSedangNyala = false; alarmPintuAktif = false; alarmRemAktif = false; alarmRemBunyi = false; if (!hazardAktif) setRelayPin(PIN_SEIN, false); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/bengkel/on"))        { aksiModeBengkel(true); }
  else if (cmd.equalsIgnoreCase("fitur/bengkel/off"))       { aksiModeBengkel(false); }
  else if (cmd.equalsIgnoreCase("fitur/alarm_rem/on"))      { alarmRemAktif = true; broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/alarm_rem/off"))     { alarmRemAktif = false; alarmRemBunyi = false; siapAlarmRem = true; buzSisaBip = 0; broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/senyap/on"))         { cfg.modeSilent = true; saveConfig(); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/senyap/off"))        { cfg.modeSilent = false; saveConfig(); bip(1, 120, 0, true); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/kunci_otomatis/on")) { cfg.autoLockRem = true; saveConfig(); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/kunci_otomatis/off")){ cfg.autoLockRem = false; saveConfig(); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/remote_rf/on"))      { cfg.remoteRFAktif = true; saveConfig(); bip(2); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/remote_rf/off"))     { cfg.remoteRFAktif = false; saveConfig(); bip(1); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/proximity/on"))      { cfg.modeProximity = true; saveConfig(); bip(2); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/proximity/off"))     { cfg.modeProximity = false; saveConfig(); bip(1); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/proximity/dekat"))   { cfg.rssiBuka = -60; cfg.rssiKunci = -68; saveConfig(); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("fitur/proximity/jauh"))    { cfg.rssiBuka = -65; cfg.rssiKunci = -78; saveConfig(); broadcastStatusAll(); }
  else if (cmd.equalsIgnoreCase("remote_rf/rekam/kunci"))   { startCarRfLearnSlot(RF_LEARN_KUNCI); }
  else if (cmd.equalsIgnoreCase("remote_rf/rekam/buka"))    { startCarRfLearnSlot(RF_LEARN_BUKA); }
  else if (cmd.equalsIgnoreCase("remote_rf/rekam/mesin"))   { startCarRfLearnSlot(RF_LEARN_MESIN); }
  else if (cmd.equalsIgnoreCase("remote_rf/rekam/aman"))    { startCarRfLearnSlot(RF_LEARN_AMAN); }
  else if (startsWithIgnoreCase(cmd, "startercal ")) {
    String args = cmd.substring(11);
    args.trim();
    int sep = args.indexOf(' ');
    if (sep < 0) sep = args.indexOf(',');
    if (sep > 0 && startState == START_IDLE) {
      int crankVal = args.substring(0, sep).toInt();
      int pumpVal  = args.substring(sep + 1).toInt();
      cfg.durasiCrankMs = (uint16_t)constrain(crankVal, 400, 2500);
      cfg.durasiEcuMs   = (uint16_t)constrain(pumpVal, 0, 4000);
      saveConfig();
      flushConfigNow();
      bip(1, 90, 0);
    }
    broadcastStatusAll();
  } else {
    broadcastStatusAll();
  }
}
